package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.bcp47Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object LocationService {
    private const val FIRST_FIX_MS = 8_000L
    private const val STILL_HERE_MS = 10 * 60_000L
    private const val GPS_SILENT_MS = 10_000L
    private const val NEW_NAME_METRES = 800f

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): UserLocationData = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        if (!hasLocationPermission(context)) {
            return@withContext UserLocationData(
                isLiveGps = false,
                addressName = strings.extra.locPermMissing,
                statusMessage = strings.extra.locPermMissing
            )
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext UserLocationData(
                addressName = strings.extra.locUnacquired,
                statusMessage = strings.extra.locProviderMissing
            )

        val bestLastKnown: Location? = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.getOrNull()
        }.maxByOrNull { it.time }

        val age = bestLastKnown?.let { System.currentTimeMillis() - it.time } ?: Long.MAX_VALUE
        // Indoors only the network answers and in the open only GPS may, so whichever comes first counts. Where one
        // was yesterday is not where one is: a meeting place would be kept there.
        val freshFix: Location? = if (age < 120_000L) bestLastKnown
        else withTimeoutOrNull(FIRST_FIX_MS) { fixes(lm).firstOrNull() } ?: bestLastKnown?.takeIf { age < STILL_HERE_MS }

        if (freshFix == null) {
            return@withContext UserLocationData(
                isLiveGps = false,
                addressName = strings.extra.locWaitingGps,
                statusMessage = strings.extra.locWaitingGps
            )
        }

        at(freshFix, reverseGeocodeSafe(context, freshFix.latitude, freshFix.longitude, language), language)
    }

    private fun at(fix: Location, name: String, language: AppLanguage) = UserLocationData(
        latitude = fix.latitude,
        longitude = fix.longitude,
        speedMetersPerSec = if (fix.hasSpeed()) fix.speed else 0f,
        bearingDegrees = if (fix.hasBearing()) fix.bearing else 0f,
        accuracyMeters = if (fix.hasAccuracy()) fix.accuracy else 0f,
        addressName = name,
        isLiveGps = true,
        statusMessage = AppLocalization.stringsFor(language).extra.locFixCompleteFmt.format(fix.provider ?: "GPS")
    )

    /** Every second where the phone is, for as long as someone listens. */
    fun follow(context: Context, language: AppLanguage): Flow<UserLocationData> {
        val lm = context.getSystemService(LocationManager::class.java)
        if (lm == null || !hasLocationPermission(context)) return emptyFlow()
        return flow {
            var satellites = 0L
            var named: Location? = null
            var name = ""
            fixes(lm).conflate().collect { fix ->
                // The network is hundreds of metres off, so it only steps in while GPS is silent.
                if (fix.provider == LocationManager.GPS_PROVIDER) satellites = SystemClock.elapsedRealtime()
                else if (SystemClock.elapsedRealtime() - satellites < GPS_SILENT_MS) return@collect
                val before = named
                if (before == null) name = offlineReverseGeocode(fix.latitude, fix.longitude, language)
                emit(at(fix, name, language))
                if (before == null || before.distanceTo(fix) > NEW_NAME_METRES) {
                    named = fix
                    name = reverseGeocodeSafe(context, fix.latitude, fix.longitude, language)
                    emit(at(fix, name, language))
                }
            }
        }.flowOn(Dispatchers.Default)
    }

    @SuppressLint("MissingPermission")
    private fun fixes(lm: LocationManager): Flow<Location> = callbackFlow {
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location)
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        val asked = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).count { provider ->
            runCatching {
                lm.isProviderEnabled(provider).also { if (it) lm.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper()) }
            }.getOrDefault(false)
        }
        if (asked == 0) close()
        awaitClose { runCatching { lm.removeUpdates(listener) } }
    }

    fun offlineReverseGeocode(
        lat: Double,
        lon: Double,
        language: AppLanguage = AppLanguage.JA
    ): String = TravelGeoMath.offlineReverseGeocode(lat, lon, language)

    private suspend fun reverseGeocodeSafe(
        context: Context,
        lat: Double,
        lon: Double,
        language: AppLanguage = AppLanguage.JA
    ): String {
        val offlineFallback = offlineReverseGeocode(lat, lon, language)
        if (!Geocoder.isPresent()) return offlineFallback
        val locale = AppLocalization.stringsFor(language).bcp47Locale()
        return withTimeoutOrNull(2500L) {
            runCatching {
                val geocoder = Geocoder(context, locale)
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { list ->
                        val addr = list.firstOrNull()
                        val joiner = if (AppLanguage.resolveEffective(language) == AppLanguage.JA ||
                            AppLanguage.resolveEffective(language) == AppLanguage.ZH_CN ||
                            AppLanguage.resolveEffective(language) == AppLanguage.ZH_TW
                        ) "" else ", "
                        val label = listOfNotNull(addr?.subLocality, addr?.locality, addr?.adminArea)
                            .let { parts ->
                                if (joiner.isEmpty()) parts.asReversed().joinToString("") else parts.joinToString(joiner)
                            }
                            .ifBlank { addr?.getAddressLine(0) ?: offlineFallback }
                        if (cont.isActive) cont.resume(label)
                    }
                }
            }.getOrDefault(offlineFallback)
        } ?: offlineFallback
    }

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
        TravelGeoMath.calculateDistanceKm(lat1, lon1, lat2, lon2)

    fun calculateBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float =
        TravelGeoMath.calculateBearingDegrees(lat1, lon1, lat2, lon2)
}
