package com.example.ui.viewmodel

import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import android.app.Application
import android.net.ConnectivityManager
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.service.AppUpdateManager
import com.example.service.AutoUpdateDecision
import com.example.service.GeminiService
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuManager
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.AiChatBubble
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import com.example.domain.TripDay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The phone app. Every part is a layer of its own and only knows the ones below it: PlannerBase < PlannerBackup < PlannerSync < PlannerFamily < PlannerTrips < PlannerAssistant < PlannerSettings < PlannerRecords < PlannerBooklets < PlannerSystem < PlannerTripMode < TravelViewModel. */
class TravelViewModel(application: Application) : PlannerTripMode(application) {
    init {
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                runCatching { keepDailyCopy() }
                delay(30 * 60_000L)
            }
        }
        initFirebaseObserversIfAvailable()
        observeTripAutoMode()
        observeWidget()
        observeTripReminders()
        observeNetworkForPendingPushes()
        viewModelScope.launch {
            settings.stateFlow.collect { prefs ->
                AppHapticsManager.syncEnabled(prefs.hapticsEnabled)
            }
        }
        viewModelScope.launch {
            ShioriSyncBridge.events.collect { event ->
                when (event) {
                    is ShioriSyncBridge.WebMutationEvent.PlanSelected -> {
                        if (event.planId > 0) {
                            _selectedTravelId.value = event.planId
                            refreshWeather()
                            refreshLiveNotificationIfActive()
                        }
                    }
                    is ShioriSyncBridge.WebMutationEvent.TripChanged -> {
                        scheduleCloudSync(event.planId.takeIf { it > 0 })
                        refreshLiveNotificationIfActive()
                    }
                    is ShioriSyncBridge.WebMutationEvent.GlobalChanged -> {
                        scheduleFullCloudAutoBackup()
                    }
                }
            }
        }
        viewModelScope.launch {
            val defaultId = repo.ensureSeededDefaults()
            val savedPrefs = settings.stateFlow.first()
            val initLang = AppLanguage.fromCode(savedPrefs.appLanguageCode)
            val initStrings = AppLocalization.stringsFor(initLang)
            if (_aiMessages.value.size == 1 && !_aiMessages.value.first().isUser) {
                _aiMessages.value = listOf(
                    AiChatBubble(
                        isUser = false,
                        text = initStrings.services.greetingAiChat,
                        isLiveApi = GeminiService.hasValidApiKey()
                    )
                )
            }
            if (!_googleAuthState.value.isSignedIn) {
                _syncStatusLabel.value = if (familySyncRepo.isAvailable()) {
                    initStrings.services.syncSignInHint
                } else {
                    initStrings.services.syncLocalOnly
                }
            }
            ShizukuManager.initialize(appContext, initLang)
            AppUpdateManager.syncLockState(appContext, initLang)
            val obtainium = AppUpdateManager.detectObtainium(appContext)
            if (AppUpdateManager.evaluateAutoUpdatePolicy(
                    obtainiumInstalled = obtainium.isInstalled,
                    autoCheckPref = savedPrefs.shizukuAutoCheckUpdates,
                    forceManual = false
                ) == AutoUpdateDecision.RUN_AUTO_CHECK
            ) {
                viewModelScope.launch {
                    AppUpdateManager.maybeAutoCheckForUpdates(appContext, initLang)
                }
            }

            val latestPlans = repo.allTravelPlans.first()
            val currentSelected = _selectedTravelId.value
            val resolvedId = when {
                currentSelected > 0 -> currentSelected
                savedPrefs.activeTravelId > 0 && latestPlans.any { it.id == savedPrefs.activeTravelId } -> savedPrefs.activeTravelId
                else -> defaultId
            }
            if (_selectedTravelId.value <= 0) {
                _selectedTravelId.value = resolvedId
                settings.setActiveTravelId(resolvedId)
            }
            settings.setShioriConfig(
                savedPrefs.shioriTemplateId,
                savedPrefs.shioriThemeColor,
                savedPrefs.shioriCustomTitle,
                savedPrefs.shioriStickersCsv
            )
            refreshLocation(initLang)
            refreshWeather(initLang)
        }
        LiveUpdatesManager.refreshPromotedPermissionState(appContext)
        // Another trip, or the same one going somewhere else, has another weather.
        viewModelScope.launch {
            uiState.map { state -> state.activePlan?.let { it.destinations.trim() to it.homeLocation.trim() } }
                .filterNotNull().distinctUntilChanged().drop(1).collect { refreshWeather() }
        }
        viewModelScope.launch {
            ShizukuManager.state.collect { state ->
                val lang = currentLanguage()
                AppUpdateManager.syncLockState(appContext, lang)
                if (state is ShizukuConnectionState.Connected) {
                    val savedPrefs = settings.stateFlow.first()
                    val resolvedLang = AppLanguage.fromCode(savedPrefs.appLanguageCode)
                    if (ShizukuManager.diagnostics.value == null) {
                        ShizukuManager.fetchPrivilegedDiagnostics(appContext, resolvedLang)
                    }
                    val obt = AppUpdateManager.detectObtainium(appContext)
                    if (savedPrefs.shizukuAutoCheckUpdates && !obt.isInstalled) {
                        AppUpdateManager.maybeAutoCheckForUpdates(appContext, resolvedLang)
                    }
                }
            }
        }
        // What comes next also changes when nobody touches anything: with the clock.
        viewModelScope.launch(Dispatchers.Default) {
            LiveUpdatesManager.noticeWhatIsShown(appContext)
            var shown: String? = null
            while (true) {
                if (LiveUpdatesManager.isLiveUpdateActive.value) {
                    val state = uiState.value
                    val next = TripDay.upcoming(state.activePlan, state.timeline).let { "${state.activePlan?.id}:${it?.id}" }
                    if (next != shown && refreshLiveNotificationIfActive()) shown = next
                }
                delay(60_000L)
            }
        }
        viewModelScope.launch {
            LiveUpdatesManager.canPostPromoted.collect { canPromote ->
                if (canPromote && LiveUpdatesManager.isLiveUpdateActive.value && !LiveUpdatesManager.isPromotedEligible.value) {
                    refreshLiveNotificationIfActive(forcePublish = true)
                }
            }
        }
        viewModelScope.launch {
            uiState
                .map { s ->
                    Triple(
                        s.activePlan?.id to s.activePlan?.title,
                        s.checklist.count { it.isChecked } to s.checklist.size,
                        s.timeline.map { "${it.day}:${it.time}:${it.activity}" }
                    )
                }
                .distinctUntilChanged()
                .collect {
                    if (LiveUpdatesManager.isLiveUpdateActive.value) {
                        refreshLiveNotificationIfActive()
                    }
                }
        }
    }

    override fun onCleared() {
        networkCallback?.let { cb ->
            runCatching { appContext.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        }
        authStateListener?.let { listener ->
            runCatching { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
        }
        super.onCleared()
    }
}
