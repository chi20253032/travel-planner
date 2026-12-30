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
import java.time.LocalDate
import kotlin.math.roundToInt

object DeviceTelemetryAndAstronomyEngine {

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

    fun calculateMoonPhase(date: LocalDate = LocalDate.now()): Pair<Double, Int> =
        SharedAstronomyEngine.calculateMoonPhase(date.toString())

    fun describeMoonPhase(
        moonAge: Double,
        language: AppLanguage = AppLanguage.JA
    ): Pair<String, String> = SharedAstronomyEngine.describeMoonPhase(moonAge, language)

    suspend fun fetchSkyReport(
        lat: Double,
        lon: Double,
        language: AppLanguage = AppLanguage.JA
    ): MoonAndSkyReport = withContext(Dispatchers.IO) { SharedAstronomyEngine.fetchSkyReport(lat, lon, language) }
}
