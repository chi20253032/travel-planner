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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class UserLocationData(
    val latitude: Double = 34.7172,
    val longitude: Double = 135.4852,
    val speedMetersPerSec: Float = 0f,
    val bearingDegrees: Float = 0f,
    val accuracyMeters: Float = 0f,
    val addressName: String = "位置情報未取得",
    val isLiveGps: Boolean = false,
    val statusMessage: String = "GPS未取得"
) {
    val speedKmh: Float get() = (speedMetersPerSec * 3.6f).coerceAtLeast(0f)
}

object LocationService {

    private data class OfflineLandmark(
        val jaName: String,
        val enName: String,
        val lat: Double,
        val lon: Double,
        val radiusKm: Double
    ) {
        fun localized(language: AppLanguage): String =
            if (AppLanguage.resolveEffective(language) == AppLanguage.JA) jaName else enName
    }

    private val offlineLandmarks = listOf(
        OfflineLandmark("大阪市淀川区・淀川河川敷周辺", "Yodogawa Riverside, Osaka", 34.7172, 135.4852, 4.0),
        OfflineLandmark("大阪市北区・梅田エリア", "Umeda, Kita-ku, Osaka", 34.7025, 135.4960, 4.5),
        OfflineLandmark("大阪市中央区・難波エリア", "Namba, Chuo-ku, Osaka", 34.6669, 135.5003, 5.0),
        OfflineLandmark("大阪市此花区・大阪ベイエリア", "Osaka Bay Area", 34.6654, 135.4323, 5.5),
        OfflineLandmark("京都市下京区・京都駅周辺", "Kyoto Station Area", 34.9858, 135.7588, 7.0),
        OfflineLandmark("東京都千代田区・東京駅周辺", "Tokyo Station Area", 35.6812, 139.7671, 8.0),
        OfflineLandmark("東京都新宿区・新宿エリア", "Shinjuku, Tokyo", 35.6896, 139.7006, 7.0),
        OfflineLandmark("神奈川県足柄下郡・箱根エリア", "Hakone, Kanagawa", 35.2324, 139.1069, 14.0),
        OfflineLandmark("静岡県熱海市・熱海エリア", "Atami, Shizuoka", 35.0962, 139.0717, 10.0),
        OfflineLandmark("千葉県浦安市・舞浜ベイエリア", "Maihama Bay, Chiba", 35.6329, 139.8804, 6.0),
        OfflineLandmark("札幌市中央区・札幌駅周辺", "Sapporo Station Area", 43.0687, 141.3508, 12.0),
        OfflineLandmark("福岡市博多区・博多駅周辺", "Hakata Station Area, Fukuoka", 33.5897, 130.4207, 10.0)
    )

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
    ): String {
        val strings = AppLocalization.stringsFor(language)
        val match = offlineLandmarks
            .map { it to calculateDistanceKm(lat, lon, it.lat, it.lon) }
            .filter { it.second <= it.first.radiusKm }
            .minByOrNull { it.second }
        return match?.first?.localized(language) ?: strings.extra.locLatLonFmt.format(lat, lon)
    }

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

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = (sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2))
            .coerceIn(0.0, 1.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun calculateBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = Math.toDegrees(atan2(y, x))
        return ((theta + 360.0) % 360.0).toFloat()
    }
}
