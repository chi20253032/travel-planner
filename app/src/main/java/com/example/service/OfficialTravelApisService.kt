package com.example.service

import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The open services of the web, off the main thread. What they say is read in one place for all devices. */
object OfficialTravelApisService {
    suspend fun fetchWikipediaSummary(query: String, language: AppLanguage = AppLanguage.JA): Result<WikipediaSummary> =
        withContext(Dispatchers.IO) { SharedTravelApisService.fetchWikipediaSummary(query, language) }

    suspend fun geocodePlaceNominatim(query: String, language: AppLanguage = AppLanguage.JA): Result<Pair<Double, Double>> =
        withContext(Dispatchers.IO) { SharedTravelApisService.geocodePlaceNominatim(query, language) }

    suspend fun searchNearbyPoisOverpass(
        lat: Double,
        lon: Double,
        categoryFilter: String = "all",
        language: AppLanguage = AppLanguage.JA
    ): Result<List<OsmPoiResult>> = withContext(Dispatchers.IO) { SharedTravelApisService.searchNearbyPoisOverpass(lat, lon, categoryFilter, language) }

    suspend fun fetchLiveCurrencyRates(language: AppLanguage = AppLanguage.JA): Result<CurrencyRates> =
        withContext(Dispatchers.IO) { SharedTravelApisService.fetchLiveCurrencyRates(language) }
}
