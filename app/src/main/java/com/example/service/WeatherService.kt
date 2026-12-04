package com.example.service

import android.content.Context
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.NetworkResilience
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.weatherForCode
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WeatherForecastData(
    val locationName: String,
    val temperatureCelsius: Double,
    val maxTempCelsius: Double,
    val minTempCelsius: Double,
    val precipitationProbPercent: Int,
    val weatherCode: Int,
    val description: String,
    val emoji: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val isFromCache: Boolean = false
)

object WeatherService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(WeatherForecastData::class.java)

    suspend fun fetchWeatherForLocation(
        context: Context,
        queryLocation: String,
        fallbackLat: Double = 35.6812,
        fallbackLon: Double = 139.7671,
        language: AppLanguage = AppLanguage.JA
    ): Result<WeatherForecastData> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val prefs = context.getSharedPreferences("weather_offline_cache", Context.MODE_PRIVATE)
        val cleanQuery = queryLocation.trim().ifBlank { strings.extra.modalWikiDefaultQuery }

        val networkResult = NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 300L,
            operationName = "open_meteo_$cleanQuery"
        ) {
            val coords = geocodeQuery(cleanQuery) ?: (fallbackLat to fallbackLon)
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${coords.first}&longitude=${coords.second}" +
                "&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
                "&timezone=auto&forecast_days=1"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.weatherHttpErrorFmt.format(resp.code))
                val body = resp.body?.string() ?: error(strings.services.weatherOfflineError)
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val daily = json.getJSONObject("daily")
                val temp = current.getDouble("temperature_2m")
                val code = current.getInt("weather_code")
                val maxT = daily.getJSONArray("temperature_2m_max").optDouble(0, temp)
                val minT = daily.getJSONArray("temperature_2m_min").optDouble(0, temp)
                val rain = daily.getJSONArray("precipitation_probability_max").optInt(0, 0)
                val (desc, emoji) = interpretWmoCode(code, language)

                WeatherForecastData(
                    locationName = cleanQuery,
                    temperatureCelsius = temp,
                    maxTempCelsius = maxT,
                    minTempCelsius = minT,
                    precipitationProbPercent = rain,
                    weatherCode = code,
                    description = desc,
                    emoji = emoji,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    isFromCache = false
                )
            }
        }

        if (networkResult.isSuccess) {
            val data = networkResult.getOrThrow()
            prefs.edit().putString("cache_$cleanQuery", adapter.toJson(data)).apply()
            AppDiagnosticsLog.info(DiagnosticCategory.API, "Weather fetched: $cleanQuery (${data.temperatureCelsius}C)")
            return@withContext Result.success(data)
        }

        val cachedJson = prefs.getString("cache_$cleanQuery", null)
        if (!cachedJson.isNullOrBlank()) {
            val cached = runCatching { adapter.fromJson(cachedJson) }.getOrNull()
            if (cached != null) {
                val (localizedDesc, localizedIcon) = interpretWmoCode(cached.weatherCode, language)
                AppDiagnosticsLog.info(DiagnosticCategory.API, "Using cached weather: $cleanQuery")
                return@withContext Result.success(
                    cached.copy(
                        description = localizedDesc,
                        emoji = localizedIcon,
                        isFromCache = true
                    )
                )
            }
        }

        Result.failure(networkResult.exceptionOrNull() ?: IllegalStateException(strings.services.weatherOfflineError))
    }

    private fun geocodeQuery(query: String): Pair<Double, Double>? {
        val known = mapOf(
            "東京" to (35.6812 to 139.7671),
            "Tokyo" to (35.6812 to 139.7671),
            "箱根" to (35.2324 to 139.1069),
            "Hakone" to (35.2324 to 139.1069),
            "熱海" to (35.0962 to 139.0717),
            "Atami" to (35.0962 to 139.0717),
            "大阪" to (34.6937 to 135.5023),
            "Osaka" to (34.6937 to 135.5023),
            "淀川" to (34.7172 to 135.4852),
            "京都" to (35.0116 to 135.7681),
            "Kyoto" to (35.0116 to 135.7681),
            "舞浜" to (35.6329 to 139.8804),
            "札幌" to (43.0618 to 141.3545),
            "Sapporo" to (43.0618 to 141.3545),
            "福岡" to (33.5902 to 130.4017),
            "Fukuoka" to (33.5902 to 130.4017),
            "那覇" to (26.2124 to 127.6809),
            "Naha" to (26.2124 to 127.6809)
        )
        known.entries.firstOrNull { query.contains(it.key, ignoreCase = true) }?.let { return it.value }

        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val arr = org.json.JSONArray(resp.body?.string() ?: "[]")
                if (arr.length() == 0) return null
                val obj = arr.getJSONObject(0)
                obj.getString("lat").toDouble() to obj.getString("lon").toDouble()
            }
        }.getOrNull()
    }

    fun interpretWmoCode(
        code: Int,
        language: AppLanguage = AppLanguage.JA
    ): Pair<String, String> {
        val strings = AppLocalization.stringsFor(language)
        val desc = strings.weatherForCode(code)
        val icon = when (code) {
            0 -> "weather_sun"
            1, 2 -> "weather_partly"
            3 -> "weather_cloud"
            45, 48 -> "weather_fog"
            51, 53, 55, 56, 57 -> "weather_rain"
            61, 63, 65, 66, 67 -> "weather_rain"
            71, 73, 75, 77 -> "weather_snow"
            80, 81, 82 -> "weather_rain"
            85, 86 -> "weather_snow"
            95, 96, 99 -> "weather_thunder"
            else -> "weather_partly"
        }
        return desc to icon
    }
}
