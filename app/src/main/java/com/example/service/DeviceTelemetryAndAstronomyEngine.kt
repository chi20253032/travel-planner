package com.example.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object DeviceTelemetryAndAstronomyEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    fun collectDeviceTelemetry(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): RealDeviceTelemetry {
        val strings = AppLocalization.stringsFor(language)
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val cap = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.getNetworkCapabilities(cm.activeNetwork)
        }.getOrNull()
        val networkLabel = when {
            cap == null -> strings.extra.netOfflineChip
            cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> strings.extra.netWifiChip
            cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                if (cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    strings.extra.netCellularOkChip
                } else {
                    strings.extra.netCellularSlowChip
                }
            }
            cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> strings.extra.netEthernetChip
            else -> strings.extra.netOtherChip
        }
        val downstreamMbps = (cap?.linkDownstreamBandwidthKbps ?: 0) / 1000f

        val runtime = Runtime.getRuntime()
        val jvmUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024f * 1024f)
        val jvmMaxMb = runtime.maxMemory() / (1024f * 1024f)
        val nativeHeapMb = runCatching { Debug.getNativeHeapAllocatedSize() / (1024f * 1024f) }.getOrDefault(0f)

        val freeGb = runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            (statFs.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
        }.getOrDefault(0f)

        val uid = context.applicationInfo.uid
        val rxBytes = runCatching {
            TrafficStats.getUidRxBytes(uid).let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }
        }.getOrDefault(0L)
        val txBytes = runCatching {
            TrafficStats.getUidTxBytes(uid).let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }
        }.getOrDefault(0L)

        return RealDeviceTelemetry(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempCelsius = tempC,
            networkLabel = networkLabel,
            networkDownstreamMbps = downstreamMbps,
            jvmUsedMb = jvmUsedMb,
            jvmMaxMb = jvmMaxMb,
            nativeHeapMb = nativeHeapMb,
            internalFreeGb = freeGb,
            rxTotalMb = rxBytes / (1024f * 1024f),
            txTotalMb = txBytes / (1024f * 1024f)
        )
    }

    fun calculateMoonPhase(date: LocalDate = LocalDate.now(ZoneOffset.UTC)): Pair<Double, Int> =
        SharedAstronomyEngine.calculateMoonPhase(date.toString())

    fun describeMoonPhase(
        moonAge: Double,
        language: AppLanguage = AppLanguage.JA
    ): Pair<String, String> = SharedAstronomyEngine.describeMoonPhase(moonAge, language)

    suspend fun fetchSkyReport(
        lat: Double,
        lon: Double,
        language: AppLanguage = AppLanguage.JA
    ): MoonAndSkyReport = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val (age, illum) = calculateMoonPhase()
        val (name, emoji) = describeMoonPhase(age, language)

        val apiResult = runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=cloud_cover" +
                "&daily=sunrise,sunset" +
                "&timezone=auto&forecast_days=1"
            val req = Request.Builder().url(url).header("User-Agent", "FamilyTravelPlanner/6.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.weatherHttpErrorFmt.format(resp.code))
                val json = JSONObject(resp.body.string().ifBlank { "{}" })
                val cloud = json.optJSONObject("current")?.optInt("cloud_cover", 40)
                val daily = json.optJSONObject("daily")
                val sunrise = daily?.optJSONArray("sunrise")?.optString(0, "")?.substringAfter("T") ?: "--:--"
                val sunset = daily?.optJSONArray("sunset")?.optString(0, "")?.substringAfter("T") ?: "--:--"
                Triple(sunrise, sunset, cloud)
            }
        }.getOrNull()

        if (apiResult != null) {
            val cloud = apiResult.third
            val score = when {
                cloud == null -> strings.services.stargazeFair
                cloud <= 25 && illum <= 40 -> strings.services.stargazeExcellent
                cloud <= 35 -> strings.services.stargazeGood
                cloud <= 70 -> strings.services.stargazeFair
                else -> strings.services.stargazeCloudy
            }
            MoonAndSkyReport(
                moonAgeDays = age,
                illuminationPercent = illum,
                phaseName = name,
                phaseEmoji = emoji,
                sunriseTime = apiResult.first,
                sunsetTime = apiResult.second,
                cloudCoverPercent = cloud,
                stargazingScore = score,
                isFromNetwork = true
            )
        } else {
            MoonAndSkyReport(
                moonAgeDays = age,
                illuminationPercent = illum,
                phaseName = name,
                phaseEmoji = emoji,
                sunriseTime = strings.services.networkOffline,
                sunsetTime = strings.services.networkOffline,
                cloudCoverPercent = null,
                stargazingScore = strings.services.networkOffline,
                isFromNetwork = false
            )
        }
    }
}
