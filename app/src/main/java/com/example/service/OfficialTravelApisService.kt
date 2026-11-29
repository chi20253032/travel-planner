package com.example.service

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.NetworkResilience
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WikipediaSummary(
    val title: String,
    val extract: String,
    val pageUrl: String,
    val thumbnailUrl: String = ""
)

data class OsmPoiResult(
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val addressOrNote: String
)

data class CurrencyRates(
    val base: String = "JPY",
    val usdRate: Double,
    val eurRate: Double,
    val krwRate: Double,
    val twdRate: Double,
    val date: String
)

object OfficialTravelApisService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWikipediaSummary(query: String): Result<WikipediaSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query.trim().ifBlank { "箱根町" }
            val encoded = URLEncoder.encode(clean, "UTF-8")

            // First try direct summary endpoint
            val directReq = Request.Builder()
                .url("https://ja.wikipedia.org/api/rest_v1/page/summary/$encoded")
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()

            client.newCall(directReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val extract = json.optString("extract", "")
                    if (extract.isNotBlank()) {
                        return@runCatching WikipediaSummary(
                            title = json.optString("title", clean),
                            extract = extract,
                            pageUrl = json.optJSONObject("content_urls")
                                ?.optJSONObject("mobile")?.optString("page", "") ?: "https://ja.wikipedia.org/wiki/$encoded",
                            thumbnailUrl = json.optJSONObject("thumbnail")?.optString("source", "") ?: ""
                        )
                    }
                }
            }

            // Search fallback on Wikipedia opensearch
            val searchReq = Request.Builder()
                .url("https://ja.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&format=json")
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()

            val bestTitle = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Wikipedia検索に失敗しました (HTTP ${resp.code})")
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val titles = arr.optJSONArray(1)
                if (titles != null && titles.length() > 0) titles.getString(0) else error("該当する記事が見つかりません")
            }

            val secondEncoded = URLEncoder.encode(bestTitle, "UTF-8")
            val summaryReq = Request.Builder()
                .url("https://ja.wikipedia.org/api/rest_v1/page/summary/$secondEncoded")
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()

            client.newCall(summaryReq).execute().use { resp ->
                if (!resp.isSuccessful) error("記事の取得に失敗しました (HTTP ${resp.code})")
                val json = JSONObject(resp.body?.string() ?: "{}")
                WikipediaSummary(
                    title = json.optString("title", bestTitle),
                    extract = json.optString("extract", "概要文が取得できませんでした。"),
                    pageUrl = json.optJSONObject("content_urls")
                        ?.optJSONObject("mobile")?.optString("page", "") ?: "https://ja.wikipedia.org/wiki/$secondEncoded",
                    thumbnailUrl = json.optJSONObject("thumbnail")?.optString("source", "") ?: ""
                )
            }
        }
    }

    suspend fun geocodePlaceNominatim(query: String): Result<Pair<Double, Double>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1&accept-language=ja")
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("ジオコーディング失敗 (HTTP ${resp.code})")
                val arr = JSONArray(resp.body?.string() ?: "[]")
                if (arr.length() == 0) error("座標が見つかりませんでした: $query")
                val obj = arr.getJSONObject(0)
                obj.getString("lat").toDouble() to obj.getString("lon").toDouble()
            }
        }
    }

    suspend fun searchNearbyPoisOverpass(
        lat: Double,
        lon: Double,
        categoryFilter: String = "all"
    ): Result<List<OsmPoiResult>> = withContext(Dispatchers.IO) {
        NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 400L,
            operationName = "overpass_$categoryFilter"
        ) {
            val radius = 2500
            val queryBody = when (categoryFilter) {
                "food" -> """
                    [out:json][timeout:10];
                    (
                      node["amenity"~"restaurant|cafe|fast_food"](around:$radius,$lat,$lon);
                    );
                    out body 18;
                """.trimIndent()
                "care" -> """
                    [out:json][timeout:10];
                    (
                      node["amenity"~"toilets|pharmacy|clinic|hospital|baby_hatch"](around:$radius,$lat,$lon);
                      node["changing_table"="yes"](around:$radius,$lat,$lon);
                    );
                    out body 18;
                """.trimIndent()
                else -> """
                    [out:json][timeout:10];
                    (
                      node["tourism"~"attraction|museum|viewpoint|theme_park|hotel"](around:$radius,$lat,$lon);
                      node["amenity"~"restaurant|cafe|toilets"](around:$radius,$lat,$lon);
                    );
                    out body 20;
                """.trimIndent()
            }

            val encoded = URLEncoder.encode(queryBody, "UTF-8")
            val req = Request.Builder()
                .url("https://overpass-api.de/api/interpreter?data=$encoded")
                .header("User-Agent", "FamilyTravelPlanner/5.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Overpass APIエラー (HTTP ${resp.code})")
                val root = JSONObject(resp.body?.string() ?: "{}")
                val elements = root.optJSONArray("elements") ?: JSONArray()
                val results = mutableListOf<OsmPoiResult>()
                for (i in 0 until elements.length()) {
                    val el = elements.getJSONObject(i)
                    val tags = el.optJSONObject("tags") ?: continue
                    val name = tags.optString("name:ja", tags.optString("name", "")).trim()
                    if (name.isBlank()) continue
                    val cat = tags.optString("tourism", tags.optString("amenity", "スポット"))
                    val noteParts = listOfNotNull(
                        tags.optString("cuisine").takeIf { it.isNotBlank() }?.let { "料理: $it" },
                        tags.optString("changing_table").takeIf { it == "yes" }?.let { "おむつ交換台あり" },
                        tags.optString("wheelchair").takeIf { it == "yes" }?.let { "バリアフリー対応" },
                        tags.optString("opening_hours").takeIf { it.isNotBlank() }?.let { "営業: $it" }
                    )
                    results.add(
                        OsmPoiResult(
                            name = name,
                            category = cat,
                            latitude = el.getDouble("lat"),
                            longitude = el.getDouble("lon"),
                            addressOrNote = noteParts.joinToString(" / ").ifBlank { "OpenStreetMap実データ" }
                        )
                    )
                }
                AppDiagnosticsLog.info(DiagnosticCategory.API, "Overpass POI取得成功: ${results.size}件 ($categoryFilter)")
                results
            }
        }
    }

    suspend fun fetchLiveCurrencyRates(): Result<CurrencyRates> = withContext(Dispatchers.IO) {
        NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 300L,
            operationName = "frankfurter_currency"
        ) {
            val req = Request.Builder()
                .url("https://api.frankfurter.app/latest?from=JPY&to=USD,EUR,KRW")
                .header("User-Agent", "FamilyTravelPlanner/5.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("為替APIエラー (HTTP ${resp.code})")
                val json = JSONObject(resp.body?.string() ?: "{}")
                val rates = json.getJSONObject("rates")
                val usd = rates.optDouble("USD", 0.0065)
                AppDiagnosticsLog.info(DiagnosticCategory.API, "為替レート取得成功 (${json.optString("date", "")})")
                CurrencyRates(
                    base = "JPY",
                    usdRate = usd,
                    eurRate = rates.optDouble("EUR", 0.0060),
                    krwRate = rates.optDouble("KRW", 9.0),
                    twdRate = usd * 32.0, // Derived cross rate via live USD
                    date = json.optString("date", "")
                )
            }
        }
    }
}
