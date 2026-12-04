package com.example.service

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.NetworkResilience
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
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

    suspend fun fetchWikipediaSummary(
        query: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<WikipediaSummary> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val sub = strings.services.wikiLangSubdomain
        runCatching {
            val clean = query.trim().ifBlank { strings.extra.modalWikiDefaultQuery }
            val encoded = URLEncoder.encode(clean, "UTF-8")

            val directReq = Request.Builder()
                .url("https://$sub.wikipedia.org/api/rest_v1/page/summary/$encoded")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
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
                                ?.optJSONObject("mobile")?.optString("page", "") ?: "https://$sub.wikipedia.org/wiki/$encoded",
                            thumbnailUrl = json.optJSONObject("thumbnail")?.optString("source", "") ?: ""
                        )
                    }
                }
            }

            val searchReq = Request.Builder()
                .url("https://$sub.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&format=json")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()

            val bestTitle = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.wikiFetchFailFmt.format(resp.code))
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val titles = arr.optJSONArray(1)
                if (titles != null && titles.length() > 0) titles.getString(0) else error(strings.extra.wikiNotFound)
            }

            val secondEncoded = URLEncoder.encode(bestTitle, "UTF-8")
            val summaryReq = Request.Builder()
                .url("https://$sub.wikipedia.org/api/rest_v1/page/summary/$secondEncoded")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()

            client.newCall(summaryReq).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.wikiFetchFailFmt.format(resp.code))
                val json = JSONObject(resp.body?.string() ?: "{}")
                WikipediaSummary(
                    title = json.optString("title", bestTitle),
                    extract = json.optString("extract", strings.extra.wikiNoExtract),
                    pageUrl = json.optJSONObject("content_urls")
                        ?.optJSONObject("mobile")?.optString("page", "") ?: "https://$sub.wikipedia.org/wiki/$secondEncoded",
                    thumbnailUrl = json.optJSONObject("thumbnail")?.optString("source", "") ?: ""
                )
            }
        }
    }

    suspend fun geocodePlaceNominatim(
        query: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<Pair<Double, Double>> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val acceptLang = strings.services.osmAcceptLanguage
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1&accept-language=$acceptLang")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.osmApiErrorFmt.format(resp.code))
                val arr = JSONArray(resp.body?.string() ?: "[]")
                if (arr.length() == 0) error(strings.extra.wikiNotFound)
                val obj = arr.getJSONObject(0)
                obj.getString("lat").toDouble() to obj.getString("lon").toDouble()
            }
        }
    }

    suspend fun searchNearbyPoisOverpass(
        lat: Double,
        lon: Double,
        categoryFilter: String = "all",
        language: AppLanguage = AppLanguage.JA
    ): Result<List<OsmPoiResult>> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val langTag = "name:${strings.services.wikiLangSubdomain}"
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
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.osmApiErrorFmt.format(resp.code))
                val root = JSONObject(resp.body?.string() ?: "{}")
                val elements = root.optJSONArray("elements") ?: JSONArray()
                val results = mutableListOf<OsmPoiResult>()
                for (i in 0 until elements.length()) {
                    val el = elements.getJSONObject(i)
                    val tags = el.optJSONObject("tags") ?: continue
                    val name = tags.optString(
                        langTag,
                        tags.optString("name:en", tags.optString("name", ""))
                    ).trim()
                    if (name.isBlank()) continue
                    val cat = tags.optString("tourism", tags.optString("amenity", "attraction"))
                    val noteParts = listOfNotNull(
                        tags.optString("cuisine").takeIf { it.isNotBlank() }
                            ?.let { strings.extra.osmNoteCuisineFmt.format(it) },
                        tags.optString("changing_table").takeIf { it == "yes" }
                            ?.let { strings.extra.osmNoteChangingTable },
                        tags.optString("wheelchair").takeIf { it == "yes" }
                            ?.let { strings.extra.osmNoteWheelchair },
                        tags.optString("opening_hours").takeIf { it.isNotBlank() }
                            ?.let { strings.extra.osmNoteHoursFmt.format(it) }
                    )
                    results.add(
                        OsmPoiResult(
                            name = name,
                            category = cat,
                            latitude = el.getDouble("lat"),
                            longitude = el.getDouble("lon"),
                            addressOrNote = noteParts.joinToString(" / ").ifBlank { strings.extra.osmNoteDefault }
                        )
                    )
                }
                AppDiagnosticsLog.info(DiagnosticCategory.API, "Overpass POI success: ${results.size} ($categoryFilter)")
                results
            }
        }
    }

    suspend fun fetchLiveCurrencyRates(
        language: AppLanguage = AppLanguage.JA
    ): Result<CurrencyRates> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 300L,
            operationName = "frankfurter_currency"
        ) {
            val req = Request.Builder()
                .url("https://api.frankfurter.app/latest?from=JPY&to=USD,EUR,KRW")
                .header("User-Agent", "FamilyTravelPlanner/6.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.fxErrorFmt.format(resp.code))
                val json = JSONObject(resp.body?.string() ?: "{}")
                val rates = json.getJSONObject("rates")
                val usd = rates.optDouble("USD", 0.0065)
                AppDiagnosticsLog.info(DiagnosticCategory.API, "FX rates updated (${json.optString("date", "")})")
                CurrencyRates(
                    base = "JPY",
                    usdRate = usd,
                    eurRate = rates.optDouble("EUR", 0.0060),
                    krwRate = rates.optDouble("KRW", 9.0),
                    twdRate = usd * 32.0,
                    date = json.optString("date", "")
                )
            }
        }
    }
}
