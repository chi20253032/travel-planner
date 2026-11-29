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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlin.math.roundToInt

data class RealDeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempCelsius: Float,
    val networkLabel: String,
    val networkDownstreamMbps: Float,
    val jvmUsedMb: Float,
    val jvmMaxMb: Float,
    val nativeHeapMb: Float,
    val internalFreeGb: Float,
    val rxTotalMb: Float,
    val txTotalMb: Float
)

data class MoonAndSkyReport(
    val moonAgeDays: Double,
    val illuminationPercent: Int,
    val phaseName: String,
    val phaseEmoji: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val cloudCoverPercent: Int?,
    val stargazingScore: String,
    val isFromNetwork: Boolean
)

object DeviceTelemetryAndAstronomyEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    fun collectDeviceTelemetry(context: Context): RealDeviceTelemetry {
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
            cap == null -> "オフライン（圏外）"
            cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi 接続"
            cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                if (cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "モバイル通信 (オンライン)"
                else "モバイル通信 (混雑/制限あり)"
            }
            cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "有線LAN"
            else -> "ネットワーク接続"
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

    fun calculateMoonPhase(date: LocalDate = LocalDate.now(ZoneOffset.UTC)): Pair<Double, Int> {
        val year = date.year
        val month = date.monthValue
        val day = date.dayOfMonth

        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5

        val synodicMonth = 29.53058867
        val refNewMoonJd = 2451550.1
        val cycles = (jd - refNewMoonJd) / synodicMonth
        val fraction = cycles - floor(cycles)
        val moonAge = fraction * synodicMonth
        val illumination = ((1.0 - kotlin.math.cos(2.0 * Math.PI * fraction)) * 50.0).roundToInt().coerceIn(0, 100)
        return moonAge to illumination
    }

    fun describeMoonPhase(moonAge: Double): Pair<String, String> = when {
        moonAge < 1.8 -> "新月（星空観察に最適！）" to "moon_new"
        moonAge < 6.4 -> "三日月" to "moon_crescent"
        moonAge < 8.4 -> "上弦の月" to "moon_first_quarter"
        moonAge < 13.8 -> "十三夜〜小望月" to "moon_waxing_gibbous"
        moonAge < 15.8 -> "満月" to "moon_full"
        moonAge < 21.2 -> "更待月・寝待月" to "moon_waning_gibbous"
        moonAge < 23.2 -> "下弦の月" to "moon_last_quarter"
        else -> "有明の月" to "moon_waning_crescent"
    }

    suspend fun fetchSkyReport(lat: Double, lon: Double): MoonAndSkyReport = withContext(Dispatchers.IO) {
        val (age, illum) = calculateMoonPhase()
        val (name, emoji) = describeMoonPhase(age)

        val apiResult = runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=cloud_cover" +
                "&daily=sunrise,sunset" +
                "&timezone=Asia%2FTokyo&forecast_days=1"
            val req = Request.Builder().url(url).header("User-Agent", "FamilyTravelPlanner/3.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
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
                cloud == null -> "標準"
                cloud <= 25 && illum <= 40 -> "最高（雲少×暗夜）"
                cloud <= 35 -> "良好（天体観察におすすめ）"
                cloud <= 70 -> "やや雲多め"
                else -> "曇天（屋内プラネタリウム推奨）"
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
                sunriseTime = "オフライン",
                sunsetTime = "オフライン",
                cloudCoverPercent = null,
                stargazingScore = "オフライン（月齢のみ計算済）",
                isFromNetwork = false
            )
        }
    }
}
