package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.bcp47Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object LocationService {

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

        val isRecent = bestLastKnown != null && (System.currentTimeMillis() - bestLastKnown.time) < 120_000L
        val freshFix: Location? = if (isRecent) {
            bestLastKnown
        } else {
            val activeProvider = when {
                runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) -> LocationManager.GPS_PROVIDER
                runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (activeProvider != null) {
                withTimeoutOrNull(4500L) {
                    requestSingleFix(lm, activeProvider)
                } ?: bestLastKnown
            } else {
                bestLastKnown
            }
        }

        if (freshFix == null) {
            return@withContext UserLocationData(
                isLiveGps = false,
                addressName = strings.extra.locWaitingGps,
                statusMessage = strings.extra.locWaitingGps
            )
        }

        val resolvedName = reverseGeocodeSafe(context, freshFix.latitude, freshFix.longitude, language)
        UserLocationData(
            latitude = freshFix.latitude,
            longitude = freshFix.longitude,
            speedMetersPerSec = if (freshFix.hasSpeed()) freshFix.speed else 0f,
            bearingDegrees = if (freshFix.hasBearing()) freshFix.bearing else 0f,
            accuracyMeters = if (freshFix.hasAccuracy()) freshFix.accuracy else 0f,
            addressName = resolvedName,
            isLiveGps = true,
            statusMessage = strings.extra.locFixCompleteFmt.format(freshFix.provider ?: "GPS")
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            runCatching {
                lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation {
                runCatching { lm.removeUpdates(listener) }
            }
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
