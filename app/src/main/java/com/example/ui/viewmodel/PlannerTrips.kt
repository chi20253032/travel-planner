package com.example.ui.viewmodel

import com.example.domain.TripForecast
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.domain.TripDates
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.catalog.TripBlueprint
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.service.CalendarIntegrationHelper
import com.example.service.CurrencyRates
import com.example.service.ExternalBrowserHelper
import com.example.service.OfficialTravelApisService
import com.example.service.OsmPoiResult
import com.example.service.SharedTravelApisService
import com.example.service.UserLocationData
import com.example.service.WeatherForecastData
import com.example.service.WeatherService
import com.example.service.web.ShioriSyncBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private const val KEY_RATES = "currency_rates"
private const val KEY_FORECAST = "trip_forecast"

/** The days that were forecast last, also for the notices, which come with the app closed. */
internal fun savedForecast(context: android.content.Context): TripForecast? =
    context.getSharedPreferences("offline_copies", android.content.Context.MODE_PRIVATE).getString(KEY_FORECAST, null)
        ?.let { text -> runCatching { Json.decodeFromString<TripForecast>(text) }.getOrNull() }

/** Trips themselves, and what is known about where they go. */
abstract class PlannerTrips(application: Application) : PlannerFamily(application) {
    private val _homeWeather = MutableStateFlow<WeatherForecastData?>(null)
    private val _destWeather = MutableStateFlow<WeatherForecastData?>(null)
    private val _weatherError = MutableStateFlow<String?>(null)
    protected val _userLocation = MutableStateFlow(UserLocationData())
    private val _currencyRates = MutableStateFlow<CurrencyRates?>(null)
    private val _nearbyPois = MutableStateFlow<List<OsmPoiResult>>(emptyList())
    private val _isLoadingApis = MutableStateFlow(false)

    private val offlineStore get() = appContext.getSharedPreferences("offline_copies", android.content.Context.MODE_PRIVATE)
    override val homeWeather: StateFlow<WeatherForecastData?> = _homeWeather.asStateFlow()
    private val _tripForecast = MutableStateFlow<TripForecast?>(null)
    override val tripForecast: StateFlow<TripForecast?> = _tripForecast.asStateFlow()
    override val destWeather: StateFlow<WeatherForecastData?> = _destWeather.asStateFlow()
    override val weatherError: StateFlow<String?> = _weatherError.asStateFlow()
    override val userLocation: StateFlow<UserLocationData> = _userLocation.asStateFlow()
    override val currencyRates: StateFlow<CurrencyRates?> = _currencyRates.asStateFlow()
    override val nearbyPois: StateFlow<List<OsmPoiResult>> = _nearbyPois.asStateFlow()
    override val isLoadingApis: StateFlow<Boolean> = _isLoadingApis.asStateFlow()
    override fun selectPlan(planId: Int) {
        _selectedTravelId.value = planId
        viewModelScope.launch {
            ShioriSyncBridge.clearHistory(planId)
            settings.setActiveTravelId(planId)
            ShioriSyncBridge.notifyAppRevision()
            refreshWeather()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun refreshWeather(language: AppLanguage) {
        val targetLang = if (language == AppLanguage.SYSTEM && currentLanguage() != AppLanguage.SYSTEM) {
            currentLanguage()
        } else {
            language
        }
        viewModelScope.launch {
            val s = AppLocalization.stringsFor(targetLang)
            val fallbackCity = defaultCityQuery(targetLang)
            val plan = uiState.value.activePlan
            val homeName = plan?.homeLocation?.ifBlank { fallbackCity } ?: fallbackCity
            val destName = plan?.destinations?.ifBlank { fallbackCity } ?: fallbackCity

            refreshForecast(plan?.destinations.orEmpty(), targetLang)
            val hRes = WeatherService.fetchWeatherForLocation(appContext, homeName, targetLang)
            val dRes = WeatherService.fetchWeatherForLocation(appContext, destName, targetLang)
            // What an earlier trip left behind is not the weather of this one.
            _homeWeather.value = hRes.getOrNull() ?: _homeWeather.value?.takeIf { it.locationName == homeName.trim() }
            _destWeather.value = dRes.getOrNull() ?: _destWeather.value?.takeIf { it.locationName == destName.trim() }
            if (hRes.isFailure && dRes.isFailure) {
                _weatherError.value = s.services.weatherOfflineError
            } else {
                _weatherError.value = null
            }
        }
    }

    /** Kept on the device, so that the days of the trip are there without a network too. */
    private fun refreshForecast(place: String, language: AppLanguage) {
        val query = place.trim()
        if (_tripForecast.value?.place != query) {
            _tripForecast.value = savedForecast(appContext)?.takeIf { it.place == query }
        }
        if (query.isEmpty()) return
        viewModelScope.launch {
            SharedTravelApisService.fetchTripForecast(query, language).onSuccess {
                offlineStore.edit().putString(KEY_FORECAST, Json.encodeToString(it)).apply()
                if (uiState.value.activePlan?.destinations.orEmpty().trim() == query) _tripForecast.value = it
            }
        }
    }

    override fun refreshCurrencyRates() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            _isLoadingApis.value = true
            OfficialTravelApisService.fetchLiveCurrencyRates(lang)
                .onSuccess {
                    _currencyRates.value = it
                    offlineStore.edit().putString(KEY_RATES, Json.encodeToString(it)).apply()
                }
                .onFailure {
                    // Yesterday's rates are far better than none in a shop without reception.
                    val saved = offlineStore.getString(KEY_RATES, null)?.let { text -> runCatching { Json.decodeFromString<CurrencyRates>(text) }.getOrNull() }
                    if (saved != null) {
                        _currencyRates.value = saved
                        showToast(com.example.core.i18n.SaidText.say("電波がないため、${saved.date} のレートを表示しています", lang))
                    } else showToast(s.services.toastCurrencyErrorFmt.format(it.localizedMessage ?: it.message ?: ""))
                }
            _isLoadingApis.value = false
        }
    }

    override fun searchNearbyPois(category: String, near: Pair<Double, Double>?) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            _isLoadingApis.value = true
            val loc = _userLocation.value
            val dest = uiState.value.activePlan?.destinations
            val coords = near ?: if (loc.isLiveGps) {
                loc.latitude to loc.longitude
            } else if (!dest.isNullOrBlank()) {
                OfficialTravelApisService.geocodePlaceNominatim(dest, lang).getOrNull() ?: (loc.latitude to loc.longitude)
            } else {
                loc.latitude to loc.longitude
            }
            OfficialTravelApisService.searchNearbyPoisOverpass(coords.first, coords.second, category, lang)
                .onSuccess {
                    _nearbyPois.value = it
                    showToast(s.services.toastOsmFoundFmt.format(it.size))
                }
                .onFailure { showToast(s.services.toastOsmErrorFmt.format(it.localizedMessage ?: it.message ?: "")) }
            _isLoadingApis.value = false
        }
    }

    // Travel Plan CRUD
    override fun createTravelPlan(
        title: String,
        destinations: String,
        days: String,
        transport: String,
        accommodation: String,
        reservationStatus: String,
        startDateString: String,
        homeLocation: String,
        memo: String
    ) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val start = TripDates.tidy(startDateString)
        viewModelScope.launch {
            val newId = repo.dao.insertTravelPlan(
                TravelPlan(
                    title = title.ifBlank { s.services.defaultPlanTitle },
                    destinations = destinations.ifBlank { s.services.defaultPlanDest },
                    year = start.take(4).takeIf { TripDates.isDate(start) } ?: java.time.LocalDate.now().year.toString(),
                    days = days.ifBlank { s.services.defaultPlanDays },
                    transport = transport.ifBlank { s.services.defaultPlanUnset },
                    accommodation = accommodation.ifBlank { s.services.defaultPlanUnset },
                    reservationStatus = reservationStatus,
                    memo = memo,
                    startDateString = start,
                    homeLocation = homeLocation.ifBlank { defaultStationName(lang) }
                )
            ).toInt()
            repo.dao.insertBudget(TravelBudget(travelId = newId))
            selectPlan(newId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleCloudSync(newId)
            showToast(s.services.toastPlanCreated)
        }
    }

    override fun updateTravelPlan(plan: TravelPlan) {
        markPlanDirty(plan.id)
        val start = TripDates.tidy(plan.startDateString)
        val tidy = plan.copy(startDateString = start, year = if (TripDates.isDate(start)) start.take(4) else plan.year)
        viewModelScope.launch {
            repo.dao.updateTravelPlan(tidy.copy(updatedAt = System.currentTimeMillis()))
            ShioriSyncBridge.notifyAppRevision()
            refreshWeather()
            scheduleCloudSync(plan.id)
            showToast(currentStrings().services.toastPlanUpdated)
        }
    }

    override fun updateShinkansenSeats(seats: Map<String, String>) {
        val plan = uiState.value.activePlan ?: return
        val updatedRouteJson = ShioriSyncBridge.withShinkansenSeats(plan.routeJson, seats)
        if (updatedRouteJson == plan.routeJson) return
        markPlanDirty(plan.id)
        viewModelScope.launch {
            repo.dao.updateTravelPlan(plan.copy(routeJson = updatedRouteJson, updatedAt = System.currentTimeMillis()))
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(plan.id)
        }
    }

    override fun createPlanFromBlueprint(bp: TripBlueprint) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            val home = uiState.value.activePlan?.homeLocation?.ifBlank { defaultStationName(lang) } ?: defaultStationName(lang)
            val newId = repo.createPlanFromBlueprint(bp, home, lang)
            selectPlan(newId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleCloudSync(newId)
            showToast(s.services.toastBlueprintCreatedFmt.format(bp.title))
        }
    }

    override fun deleteTravelPlan(plan: TravelPlan) {
        viewModelScope.launch {
            repo.deleteTravelPlanCascade(plan)
            val remaining = repo.ensureSeededDefaults()
            _selectedTravelId.value = remaining
            settings.setActiveTravelId(remaining)
            setTripUnsynced(plan.syncId, false)
            ShioriSyncBridge.notifyAppRevision()
            AppHapticsManager.play(appContext, HapticPattern.HEAVY)
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastPlanDeletedFmt.format(plan.title))
        }
    }

    override fun resolveTimelineCoordinatesForPlan() {
        val travelId = resolveActiveTravelId() ?: return
        val lang = currentLanguage()
        val destHint = uiState.value.activePlan?.destinations.orEmpty()
        viewModelScope.launch {
            val current = repo.getTimeline(travelId).first()
            var updatedAny = false
            current.forEach { item ->
                if (item.latitude == null || item.longitude == null) {
                    val query = listOf(item.activity, destHint).filter { it.isNotBlank() }.joinToString(" ")
                    val coords = SharedTravelApisService.quickGeocodeOrNull(query, lang)
                    if (coords != null) {
                        repo.dao.updateTimelineItem(item.copy(latitude = coords.first, longitude = coords.second))
                        updatedAny = true
                    }
                }
            }
            if (updatedAny) {
                ShioriSyncBridge.notifyAppRevision()
                scheduleCloudSync(travelId)
            }
        }
    }

    override fun addTripToCalendar(plan: TravelPlan): Boolean {
        return CalendarIntegrationHelper.launchAddToGoogleCalendar(
            appContext, plan,
            days = com.example.domain.TripDay.length(plan, uiState.value.timeline.filter { it.travelId == plan.id }),
            language = currentLanguage()
        )
    }

    override fun launchExternalMapNavigation(
        lat: Double,
        lon: Double,
        destinationQuery: String,
        turnByTurn: Boolean
    ): Boolean {
        val encoded = Uri.encode(destinationQuery.ifBlank { "$lat,$lon" })
        if (turnByTurn) {
            val navOk = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (navOk) return true
        }
        val geoOk = runCatching {
            val geoUri = if (lat != 0.0 || lon != 0.0) {
                Uri.parse("geo:$lat,$lon?q=$encoded")
            } else {
                Uri.parse("geo:0,0?q=$encoded")
            }
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (geoOk) return true
        return ExternalBrowserHelper.launchSystemBrowser(
            appContext,
            "https://www.google.com/maps/search/?api=1&query=$encoded"
        )
    }

    override fun openInRespectingBrowser(
        title: String,
        url: String,
        onOpenInApp: (String, String) -> Unit
    ) {
        ExternalBrowserHelper.openUrl(
            context = appContext,
            title = title,
            url = url,
            prefs = uiState.value.prefs,
            onOpenInApp = onOpenInApp,
            onFeedback = { msg -> showToast(msg) },
            language = currentLanguage()
        )
    }

    private fun defaultCityQuery(lang: AppLanguage): String =
        if (AppLanguage.resolveEffective(lang) == AppLanguage.JA) "東京" else "Tokyo"

    private fun defaultStationName(lang: AppLanguage): String =
        if (AppLanguage.resolveEffective(lang) == AppLanguage.JA) "東京駅" else "Tokyo Station"
}
