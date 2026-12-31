package com.example.service

import com.example.data.models.TravelPlan
import com.example.domain.StopPlaces
import com.example.domain.asPlace
import com.example.domain.NearbyPlaces
import com.example.domain.TripForecast
import androidx.compose.runtime.Immutable
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.NetworkResilience
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.weatherForCode
import com.example.core.platform.fmt
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformHttpGetText
import com.example.core.platform.platformUrlEncode
import com.example.data.models.TimelineItem
import com.example.shared.AppBuildInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.double
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
@Immutable
data class WeatherForecastData(
    val locationName: String,
    val temperatureCelsius: Double,
    val maxTempCelsius: Double,
    val minTempCelsius: Double,
    val precipitationProbPercent: Int,
    val weatherCode: Int,
    val description: String,
    val emoji: String,
    val updatedAtEpochMs: Long = platformCurrentTimeMillis(),
    val isFromCache: Boolean = false
)

@Serializable
@Immutable
data class UserLocationData(
    val latitude: Double = NOWHERE_LAT,
    val longitude: Double = NOWHERE_LON,
    val speedMetersPerSec: Float = 0f,
    val bearingDegrees: Float = 0f,
    val accuracyMeters: Float = 0f,
    val addressName: String = "位置情報未取得",
    val isLiveGps: Boolean = false,
    val statusMessage: String = "GPS未取得"
) {
    val speedKmh: Float get() = (speedMetersPerSec * 3.6f).coerceAtLeast(0f)
    /** False while nothing is known, so that no distance is worked out from a place where nobody is. A computer knows its home at least. */
    val isKnown: Boolean get() = isLiveGps || latitude != NOWHERE_LAT || longitude != NOWHERE_LON

    companion object {
        private const val NOWHERE_LAT = 34.7172
        private const val NOWHERE_LON = 135.4852
    }
}

@Serializable
@Immutable
data class WikipediaSummary(
    val title: String,
    val extract: String,
    val pageUrl: String,
    val thumbnailUrl: String = ""
)

@Serializable
@Immutable
data class OsmPoiResult(
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val addressOrNote: String,
    /** From the point that was asked about; -1 where that is not known. */
    val metres: Int = -1
)

@Serializable
@Immutable
data class CurrencyRates(
    val base: String = "JPY",
    val usdRate: Double,
    val eurRate: Double,
    val krwRate: Double,
    val twdRate: Double,
    val date: String
) {
    companion object {
        /** One entry for each currency. A rate that is missing is an error: a made-up one would be paid for in a shop. */
        fun parse(entries: JsonArray): CurrencyRates {
            val rows = entries.map { it.jsonObject }
            fun word(row: JsonObject, key: String) = row[key]?.jsonPrimitive?.content.orEmpty()
            fun rate(currency: String) = rows.first { word(it, "quote").equals(currency, ignoreCase = true) }.getValue("rate").jsonPrimitive.double.also { require(it > 0) }
            return CurrencyRates("JPY", rate("USD"), rate("EUR"), rate("KRW"), rate("TWD"), rows.minOf { word(it, "date") })
        }
    }
}

@Serializable
@Immutable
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

@Serializable
@Immutable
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

@Serializable
@Immutable
data class TaxiProviderQuote(
    val providerId: String,
    val displayName: String,
    val vehicleType: String,
    val estimatedFareJpy: Long,
    val estimatedMinutes: Int,
    val areaNote: String,
    val packageName: String,
    val isAppInstalled: Boolean,
    val deepLinkUrl: String,
    val webFallbackUrl: String
)

@Serializable
@Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256DownloadUrl: String?
)

@Immutable
data class ObtainiumStatus(
    val isInstalled: Boolean = false,
    val packageName: String? = null,
    val isInstallerSource: Boolean = false
)

enum class AutoUpdateDecision {
    SKIP_MANAGED_BY_OBTAINIUM,
    SKIP_PREF_DISABLED,
    RUN_AUTO_CHECK
}

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object LockedRequiresShizuku : AppUpdateUiState
    data class ManagedByObtainium(val packageName: String, val isInstallerSource: Boolean) : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val currentVersion: String, val latestTag: String) : AppUpdateUiState
    data class UpdateAvailable(val currentVersion: String, val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Downloading(val release: GitHubReleaseInfo, val progress: Float, val downloadedBytes: Long) : AppUpdateUiState
    data class Verifying(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class InstallingViaShizuku(val release: GitHubReleaseInfo) : AppUpdateUiState
    /** The phone itself asks now whether the update may be installed. */
    data class AskingToInstall(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Installed(val release: GitHubReleaseInfo, val detail: String) : AppUpdateUiState
    /** With [release] it can be tried again, or fetched with the browser. */
    data class Error(val message: String, val release: GitHubReleaseInfo? = null) : AppUpdateUiState
}

sealed interface ShizukuConnectionState {
    data object NotInstalled : ShizukuConnectionState
    data object NotRunning : ShizukuConnectionState
    data class PermissionRequired(val shizukuVersion: Int) : ShizukuConnectionState
    data class Connected(
        val uid: Int,
        val shizukuVersion: Int,
        val privilegeLabel: String
    ) : ShizukuConnectionState
    data class Unsupported(val reason: String) : ShizukuConnectionState
}

@Immutable
data class ShizukuDiagnosticsSnapshot(
    val serviceUid: Int = -1,
    val selinuxMode: String = "-",
    val batteryWhitelisted: Boolean = false,
    val installerPackage: String = "-",
    val dexCompileStatus: String = "-",
    val standbyBucket: String = "unknown",
    val grantedPermissionsCount: Int = 0,
    val totalPermissionsCount: Int = 6,
    val updatedAtMs: Long = 0L
)

@Immutable
data class BtPeerDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean
)

sealed interface BtSyncStatus {
    data object Idle : BtSyncStatus
    data object Scanning : BtSyncStatus
    data object HostingServer : BtSyncStatus
    data class Transferring(val peerName: String) : BtSyncStatus
    data class Success(val message: String, val receivedPayload: String? = null) : BtSyncStatus
    data class Error(val message: String) : BtSyncStatus
}

@Serializable
enum class CheckInStateCode {
    SAFE,
    MOVING,
    RESTING,
    ARRIVED,
    NEED_HELP
}

@Serializable
@Immutable
data class FamilyGroupMemberUi(
    val uid: String = "",
    val name: String = "",
    val role: String = "家族",
    val avatar: String = "avatar_fox",
    val checkInState: String = CheckInStateCode.SAFE.name,
    val checkInNote: String = "",
    val checkInArea: String = "",
    val checkInAtMs: Long = 0L
)

@Immutable
data class FamilyGroupUi(
    val id: String = "",
    val inviteCode: String = "",
    val name: String = "",
    val members: List<FamilyGroupMemberUi> = emptyList()
)

@Immutable
data class FamilyChatEntryUi(
    val id: String = "",
    val senderName: String = "",
    val text: String = "",
    val isImportant: Boolean = false
)

@Immutable
data class FamilyNotificationEventUi(
    val id: String,
    val title: String,
    val body: String,
    val category: String = "SYNC",
    val isAlert: Boolean = false,
    val timestampMs: Long = platformCurrentTimeMillis()
)

@Immutable
data class SyncConflictDiffUi(
    val localTimelineCount: Int = 0,
    val remoteTimelineCount: Int = 0,
    val localChecklistCount: Int = 0,
    val remoteChecklistCount: Int = 0,
    val localExpenseCount: Int = 0,
    val remoteExpenseCount: Int = 0,
    val remoteHighlights: List<String> = emptyList()
)

@Immutable
data class TimelineRouteLeg(
    val fromTitle: String,
    val toTitle: String,
    val distanceKm: Double,
    val estimatedMinutes: Int
)

object AppVersionComparator {
    private val NON_NUMERIC_PREFIX = Regex("^[vV]+")

    fun normalizeVersion(raw: String): String =
        raw.trim().replace(NON_NUMERIC_PREFIX, "").substringBefore('-').substringBefore('+')

    fun compare(versionA: String, versionB: String): Int {
        val partsA = normalizeVersion(versionA).split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = normalizeVersion(versionB).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val a = partsA.getOrElse(i) { 0 }
            val b = partsB.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun isNewer(remoteVersionOrTag: String, currentVersion: String): Boolean =
        compare(remoteVersionOrTag, currentVersion) > 0
}

object TravelGeoMath {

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

    fun toRadians(deg: Double): Double = deg * PI / 180.0

    fun toDegrees(rad: Double): Double = rad * 180.0 / PI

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
        return match?.first?.localized(language) ?: strings.extra.locLatLonFmt.fmt(lat, lon)
    }

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = toRadians(lat2 - lat1)
        val dLon = toRadians(lon2 - lon1)
        val a = (sin(dLat / 2).pow(2) +
            cos(toRadians(lat1)) * cos(toRadians(lat2)) * sin(dLon / 2).pow(2))
            .coerceIn(0.0, 1.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun calculateBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = toRadians(lat1)
        val phi2 = toRadians(lat2)
        val dLambda = toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = toDegrees(atan2(y, x))
        return ((theta + 360.0) % 360.0).toFloat()
    }

    fun computeTimelineRouteLegs(
        timeline: List<TimelineItem>,
        dayFilter: Int? = null
    ): List<TimelineRouteLeg> {
        val grouped = timeline
            .filter { dayFilter == null || dayFilter <= 0 || it.day == dayFilter }
            .filter { it.latitude != null && it.longitude != null }
            .sortedWith(com.example.domain.TripAnalyticsEngine.TIMELINE_DISPLAY_COMPARATOR)
            .groupBy { it.day }

        val legs = mutableListOf<TimelineRouteLeg>()
        grouped.values.forEach { dayStops ->
            for (i in 0 until dayStops.size - 1) {
                val a = dayStops[i]
                val b = dayStops[i + 1]
                val lat1 = a.latitude ?: continue
                val lon1 = a.longitude ?: continue
                val lat2 = b.latitude ?: continue
                val lon2 = b.longitude ?: continue
                val distKm = calculateDistanceKm(lat1, lon1, lat2, lon2)
                val estMinutes = if (distKm > 0.8) {
                    ((distKm / 24.0) * 60.0).roundToInt().coerceAtLeast(3)
                } else {
                    ((distKm / 4.5) * 60.0).roundToInt().coerceAtLeast(2)
                }
                legs.add(
                    TimelineRouteLeg(
                        fromTitle = a.activity.ifBlank { a.time },
                        toTitle = b.activity.ifBlank { b.time },
                        distanceKm = distKm,
                        estimatedMinutes = estMinutes
                    )
                )
            }
        }
        return legs
    }
}

object SharedTaxiCatalog {

    /** The apps that send a taxi in Japan, with a rough fare for [distanceKm]; [to] is where the ride ends, if that is known. */
    fun buildQuotes(
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage = AppLanguage.JA,
        to: Pair<Double, Double>? = null,
        isAppInstalled: (String) -> Boolean = { false }
    ): List<TaxiProviderQuote> {
        val strings = AppLocalization.stringsFor(language)
        val km = distanceKm.coerceIn(1.0, 120.0)
        val seat = if (hasChildSeat) 500L else 0L
        val minutes = (km / 26.0 * 60.0).roundToInt().coerceIn(5, 180)
        // Only Uber takes a destination along, and it goes by the place: the name is for the eye.
        val dropOff = listOfNotNull(
            to?.let { "dropoff%5Blatitude%5D=${it.first}" }, to?.let { "dropoff%5Blongitude%5D=${it.second}" },
            "dropoff%5Bnickname%5D=${platformUrlEncode(destination)}"
        ).joinToString("&")
        fun quote(id: String, name: String, base: Int, perKm: Int, wait: Int, app: String, link: String, web: String) = TaxiProviderQuote(
            providerId = id,
            displayName = name,
            vehicleType = if (hasChildSeat) strings.extra.taxiVehicleChildSeat else strings.extra.taxiVehicleStandard,
            estimatedFareJpy = base + (km * perKm).roundToInt() + seat,
            estimatedMinutes = minutes + wait,
            areaNote = strings.extra.taxiAreaRegional,
            packageName = app,
            isAppInstalled = isAppInstalled(app),
            deepLinkUrl = link,
            webFallbackUrl = web
        )
        return listOf(
            quote("GO", strings.extra.taxiGoName, 500, 410, 0, "com.dena.automotive.taxibell", "", "https://go.goinc.jp/"),
            quote("Uber", strings.extra.taxiUberName, 550, 430, 2, "com.ubercab", "uber://?action=setPickup&pickup=my_location&$dropOff", "https://m.uber.com/ul/?action=setPickup&pickup=my_location&$dropOff"),
            quote("S.RIDE", strings.extra.taxiSrideName, 500, 410, 1, "jp.sride.userapp", "", "https://www.sride.jp/jp/"),
            quote("DiDi", strings.extra.taxiDidiName, 480, 395, 1, "com.didiglobal.passenger", "", "https://didimobility.co.jp/")
        )
    }
}

object SharedTravelApisService {

    private val jsonParser = Json { ignoreUnknownKeys = true }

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

    suspend fun quickGeocodeOrNull(query: String, language: AppLanguage): Pair<Double, Double>? {
        StopPlaces.known(query)?.let { return it }
        val none = AppLocalization.stringsFor(language).extra.wikiNotFound
        for ((i, words) in StopPlaces.questions(query).withIndex()) {
            if (i > 0) kotlinx.coroutines.delay(1_100)
            val answer = geocodePlaceNominatim(words, language)
            answer.getOrNull()?.let { return it }
            // Without a network the next question gets no answer either.
            if (answer.exceptionOrNull()?.message != none) break
        }
        return StopPlaces.TOWNS.entries.firstOrNull { query.contains(it.key, ignoreCase = true) }?.value
    }

    /** One question a second, as the free service asks of everybody. */
    suspend fun findStops(stops: List<TimelineItem>, plan: TravelPlan, language: AppLanguage): Result<StopPlaces.Found> = runCatching {
        val none = AppLocalization.stringsFor(language).extra.wikiNotFound
        var asked = false
        StopPlaces.find(stops, plan.destinations, plan.accommodation) { words ->
            if (asked) kotlinx.coroutines.delay(1_100)
            asked = true
            geocodePlaceNominatim(words, language).getOrElse { if (it.message == none) null else throw it }
        }
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }

    suspend fun fetchWeatherForLocation(
        queryLocation: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<WeatherForecastData> {
        val strings = AppLocalization.stringsFor(language)
        val cleanQuery = queryLocation.trim().ifBlank { strings.extra.modalWikiDefaultQuery }
        return NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 300L,
            operationName = "open_meteo_$cleanQuery"
        ) {
            // The weather of another town under this name would be worse than none.
            val coords = quickGeocodeOrNull(cleanQuery, language) ?: error(strings.services.weatherOfflineError)
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${coords.first}&longitude=${coords.second}" +
                "&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
                "&timezone=auto&forecast_days=1"
            val (code, body) = platformHttpGetText(url, "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}").getOrThrow()
            if (code !in 200..299) error(strings.extra.weatherHttpErrorFmt.fmt(code))
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val current = root["current"]?.jsonObject ?: JsonObject(emptyMap())
            val daily = root["daily"]?.jsonObject ?: JsonObject(emptyMap())
            val temp = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: error(strings.services.weatherOfflineError)
            val wmo = current["weather_code"]?.jsonPrimitive?.intOrNull ?: error(strings.services.weatherOfflineError)
            val maxT = daily["temperature_2m_max"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.doubleOrNull ?: temp
            val minT = daily["temperature_2m_min"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.doubleOrNull ?: temp
            val rain = daily["precipitation_probability_max"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.intOrNull ?: 0
            val (desc, emoji) = interpretWmoCode(wmo, language)
            WeatherForecastData(
                locationName = cleanQuery,
                temperatureCelsius = temp,
                maxTempCelsius = maxT,
                minTempCelsius = minT,
                precipitationProbPercent = rain,
                weatherCode = wmo,
                description = desc,
                emoji = emoji,
                updatedAtEpochMs = platformCurrentTimeMillis(),
                isFromCache = false
            )
        }
    }

    /** The next days where the trip goes, with how likely rain is in each hour. */
    suspend fun fetchTripForecast(place: String, language: AppLanguage = AppLanguage.JA): Result<TripForecast> {
        val query = place.asPlace().ifEmpty { return Result.failure(IllegalStateException("no place yet")) }
        return NetworkResilience.retryWithBackoff(maxAttempts = 2, initialDelayMs = 300L, operationName = "open_meteo_days") {
            val (lat, lon) = quickGeocodeOrNull(query, language) ?: error("unknown place")
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&hourly=precipitation_probability&timezone=auto&forecast_days=${TripForecast.REACH}"
            val (code, body) = platformHttpGetText(url, "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}").getOrThrow()
            if (code !in 200..299) error("HTTP $code")
            TripForecast.parse(query, jsonParser.parseToJsonElement(body).jsonObject, platformCurrentTimeMillis()).also { if (it.days.isEmpty()) error("no days") }
        }
    }

    suspend fun fetchWikipediaSummary(
        query: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<WikipediaSummary> {
        val strings = AppLocalization.stringsFor(language)
        val sub = strings.services.wikiLangSubdomain
        return runCatching {
            val clean = query.trim().ifBlank { strings.extra.modalWikiDefaultQuery }
            // An encoded blank is "+", which is a plus in the path of an address.
            val encoded = platformUrlEncode(clean).replace("+", "%20")
            // The whole introduction instead of its first lines; first by its name, then by what the page is about.
            listOf("titles=$encoded", "generator=search&gsrlimit=1&gsrsearch=$encoded").forEach { asked ->
                val answer = platformHttpGetText(
                    "https://$sub.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&prop=extracts%7Cpageimages%7Cpageprops%7Cinfo" +
                        "&exintro=1&explaintext=1&inprop=url&ppprop=disambiguation&piprop=thumbnail&pithumbsize=640&redirects=1&$asked",
                    "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
                ).getOrNull()
                if (answer != null && answer.first in 200..299) readWikiPage(answer.second)?.let { return@runCatching it }
            }
            val directRes = platformHttpGetText(
                "https://$sub.wikipedia.org/api/rest_v1/page/summary/$encoded",
                "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrNull()
            if (directRes != null && directRes.first in 200..299) {
                val obj = jsonParser.parseToJsonElement(directRes.second).jsonObject
                val extract = obj["extract"]?.jsonPrimitive?.content.orEmpty()
                if (extract.isNotBlank()) {
                    return@runCatching WikipediaSummary(
                        title = obj["title"]?.jsonPrimitive?.content ?: clean,
                        extract = extract,
                        pageUrl = obj["content_urls"]?.jsonObject?.get("mobile")?.jsonObject?.get("page")?.jsonPrimitive?.content
                            ?: "https://$sub.wikipedia.org/wiki/$encoded",
                        thumbnailUrl = obj["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content.orEmpty()
                    )
                }
            }

            val (searchCode, searchBody) = platformHttpGetText(
                "https://$sub.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=1&format=json",
                "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (searchCode !in 200..299) error(strings.extra.wikiFetchFailFmt.fmt(searchCode))
            val searchArr = jsonParser.parseToJsonElement(searchBody).jsonArray
            val titlesArr = searchArr.getOrNull(1)?.jsonArray
            val bestTitle = titlesArr?.firstOrNull()?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: error(strings.extra.wikiNotFound)
            val secondEncoded = platformUrlEncode(bestTitle).replace("+", "%20")
            val (sumCode, sumBody) = platformHttpGetText(
                "https://$sub.wikipedia.org/api/rest_v1/page/summary/$secondEncoded",
                "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (sumCode !in 200..299) error(strings.extra.wikiFetchFailFmt.fmt(sumCode))
            val obj = jsonParser.parseToJsonElement(sumBody).jsonObject
            WikipediaSummary(
                title = obj["title"]?.jsonPrimitive?.content ?: bestTitle,
                extract = obj["extract"]?.jsonPrimitive?.content ?: strings.extra.wikiNoExtract,
                pageUrl = obj["content_urls"]?.jsonObject?.get("mobile")?.jsonObject?.get("page")?.jsonPrimitive?.content
                    ?: "https://$sub.wikipedia.org/wiki/$secondEncoded",
                thumbnailUrl = obj["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content.orEmpty()
            )
        }
    }

    /** The one page in an answer of Wikipedia; null where there is none, or only a list of things of that name. */
    fun readWikiPage(body: String): WikipediaSummary? = runCatching {
        val page = jsonParser.parseToJsonElement(body).jsonObject["query"]!!.jsonObject["pages"]!!.jsonArray.first().jsonObject
        fun word(name: String) = page[name]?.jsonPrimitive?.content.orEmpty().trim()
        if (page["pageprops"]?.jsonObject?.containsKey("disambiguation") == true) return null
        WikipediaSummary(
            title = word("title"),
            extract = word("extract").ifEmpty { return null },
            pageUrl = word("fullurl"),
            thumbnailUrl = page["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content.orEmpty()
        )
    }.getOrNull()

    suspend fun geocodePlaceNominatim(
        query: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<Pair<Double, Double>> {
        val strings = AppLocalization.stringsFor(language)
        return runCatching {
            val place = query.asPlace().ifEmpty { error(strings.extra.wikiNotFound) }
            val encoded = platformUrlEncode(place)
            val acceptLang = strings.services.osmAcceptLanguage
            val (code, body) = platformHttpGetText(
                "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1&accept-language=$acceptLang",
                "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (code !in 200..299) error(strings.extra.osmApiErrorFmt.fmt(code))
            val arr = jsonParser.parseToJsonElement(body).jsonArray
            if (arr.isEmpty()) error(strings.extra.wikiNotFound)
            val obj = arr.first().jsonObject
            val lat = obj["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: error(strings.extra.wikiNotFound)
            val lon = obj["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: error(strings.extra.wikiNotFound)
            lat to lon
        }
    }

    suspend fun searchNearbyPoisOverpass(
        lat: Double,
        lon: Double,
        categoryFilter: String = "all",
        language: AppLanguage = AppLanguage.JA
    ): Result<List<OsmPoiResult>> {
        val strings = AppLocalization.stringsFor(language)
        return NetworkResilience.retryWithBackoff(maxAttempts = 2, initialDelayMs = 400L, operationName = "overpass_$categoryFilter") {
            var found = emptyList<OsmPoiResult>()
            for (metres in NearbyPlaces.RINGS_METRES) {
                val (code, body) = platformHttpGetText(
                    "https://overpass-api.de/api/interpreter?data=${platformUrlEncode(NearbyPlaces.question(categoryFilter, lat, lon, metres))}",
                    "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
                ).getOrThrow()
                // What the narrow ring gave is better than nothing.
                if (code !in 200..299) { if (found.isEmpty()) error(strings.extra.osmApiErrorFmt.fmt(code)) else break }
                found = NearbyPlaces.read(jsonParser.parseToJsonElement(body).jsonObject, lat, lon, language)
                if (found.size >= NearbyPlaces.SHOWN) break
            }
            AppDiagnosticsLog.info(DiagnosticCategory.API, "Overpass POI success: ${found.size} ($categoryFilter)")
            found
        }
    }

    suspend fun fetchLiveCurrencyRates(
        language: AppLanguage = AppLanguage.JA
    ): Result<CurrencyRates> {
        val strings = AppLocalization.stringsFor(language)
        return NetworkResilience.retryWithBackoff(
            maxAttempts = 2,
            initialDelayMs = 300L,
            operationName = "frankfurter_currency"
        ) {
            val (code, body) = platformHttpGetText(
                "https://api.frankfurter.dev/v2/rates?base=jpy&quotes=usd,eur,krw,twd",
                "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (code !in 200..299) error(strings.extra.fxErrorFmt.fmt(code))
            CurrencyRates.parse(jsonParser.parseToJsonElement(body).jsonArray)
                .also { AppDiagnosticsLog.info(DiagnosticCategory.API, "FX rates updated (${it.date})") }
        }
    }
}

object SharedAstronomyEngine {

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun calculateMoonPhase(isoDate: String = platformCurrentDateIso()): Pair<Double, Int> {
        val parts = isoDate.split('-')
        var y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        var m = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1

        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5

        // The evening of that day (21:00 in Japan). Counting whole months from one new moon is up to 14 hours off,
        // so the unevenness of the moon's way is taken in; this comes within the hour.
        val t = (jd + 0.5 - 2451545.0) / 36525.0
        fun angle(at0: Double, perCentury: Double): Double = (at0 + perCentury * t).mod(360.0) * PI / 180.0
        val d = angle(297.8501921, 445267.1114034)
        val sun = angle(357.5291092, 35999.0502909)
        val moon = angle(134.9633964, 477198.8675055)
        val fromSun = (d * 180.0 / PI + 6.289 * sin(moon) - 2.100 * sin(sun) + 1.274 * sin(2 * d - moon) +
            0.658 * sin(2 * d) + 0.214 * sin(2 * moon) + 0.110 * sin(d)).mod(360.0)
        val moonAge = fromSun / 360.0 * 29.53058867
        val illumination = ((1.0 - cos(fromSun * PI / 180.0)) * 50.0).roundToInt().coerceIn(0, 100)
        return moonAge to illumination
    }

    fun describeMoonPhase(
        moonAge: Double,
        language: AppLanguage = AppLanguage.JA
    ): Pair<String, String> {
        val s = AppLocalization.stringsFor(language).services
        return when {
            moonAge < 1.8 || moonAge > 28.2 -> s.moonNew to "moon_new"
            moonAge < 6.4 -> s.moonCrescent to "moon_crescent"
            moonAge < 8.4 -> s.moonFirstQuarter to "moon_first_quarter"
            moonAge < 13.8 -> s.moonWaxingGibbous to "moon_waxing_gibbous"
            moonAge < 15.8 -> s.moonFull to "moon_full"
            moonAge < 21.2 -> s.moonWaningGibbous to "moon_waning_gibbous"
            moonAge < 23.2 -> s.moonLastQuarter to "moon_last_quarter"
            else -> s.moonWaningCrescent to "moon_waning_crescent"
        }
    }

    suspend fun fetchSkyReport(
        lat: Double,
        lon: Double,
        language: AppLanguage = AppLanguage.JA
    ): MoonAndSkyReport {
        val strings = AppLocalization.stringsFor(language)
        val (age, illum) = calculateMoonPhase()
        val (name, emoji) = describeMoonPhase(age, language)

        val apiResult = runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&hourly=cloud_cover" +
                "&daily=sunrise,sunset" +
                "&timezone=auto&forecast_days=1"
            val (code, body) = platformHttpGetText(url, "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}").getOrThrow()
            if (code !in 200..299) error(strings.extra.weatherHttpErrorFmt.fmt(code))
            val json = jsonParser.parseToJsonElement(body).jsonObject
            // The stars come out in the evening: the clouds of the afternoon say nothing about them.
            val cloud = json["hourly"]?.jsonObject?.get("cloud_cover")?.jsonArray?.drop(20)?.take(4)
                ?.mapNotNull { it.jsonPrimitive.intOrNull }?.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            val daily = json["daily"]?.jsonObject
            val sunrise = daily?.get("sunrise")?.jsonArray?.firstOrNull()?.jsonPrimitive?.content?.substringAfter("T") ?: "--:--"
            val sunset = daily?.get("sunset")?.jsonArray?.firstOrNull()?.jsonPrimitive?.content?.substringAfter("T") ?: "--:--"
            Triple(sunrise, sunset, cloud)
        }.getOrNull()

        return if (apiResult != null) {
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
