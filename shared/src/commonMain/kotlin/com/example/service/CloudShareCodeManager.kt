package com.example.service

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeReservationStatus
import com.example.core.platform.fmt
import com.example.core.platform.platformBase64Decode
import com.example.core.platform.platformBase64Encode
import com.example.core.platform.platformGzipCompress
import com.example.core.platform.platformGzipDecompress
import com.example.core.platform.platformHttpGetText
import com.example.core.platform.platformHttpPostText
import com.example.core.platform.platformLock
import com.example.core.platform.platformRandomBytes
import com.example.core.platform.platformUnlock
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.shared.AppBuildInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ShioriPortableBundle(
    val version: Int = 3,
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val budget: TravelBudget? = null
)

@Serializable
data class ShioriMultiPortableBundle(
    val version: Int = 3,
    val plans: List<ShioriPortableBundle> = emptyList()
)

object CloudShareCodeManager {

    const val PREFIX = "SHIORI3:"
    const val MULTI_PREFIX = "SHIORI_MULTI3:"

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /** The code within a message that was pasted whole, also when the mail broke it into lines. */
    private fun codeIn(input: String): String {
        val prefix = listOf(MULTI_PREFIX, PREFIX).firstOrNull { it in input } ?: return input.trim()
        val rest = input.substringAfter(prefix).trimStart()
        fun isCode(c: Char) = c.code < 128 && c.isLetterOrDigit() || c in "+/="
        val lines = rest.lines().map { it.trim() }
        if (lines[0].any { !isCode(it) }) return prefix + rest.takeWhile(::isCode)
        // Only a line as long as mails break them goes on in the next one.
        var used = 1
        while (used < lines.size && lines[used - 1].length in 60..100 && lines[used].isNotEmpty() && lines[used].all(::isCode)) used++
        return prefix + lines.take(used).joinToString("")
    }

    fun encodeToShareString(bundle: ShioriPortableBundle): String {
        val json = compactJson.encodeToString(bundle)
        val compressed = platformGzipCompress(json.encodeToByteArray())
        val b64 = platformBase64Encode(compressed, noWrap = true)
        return "$PREFIX$b64"
    }

    fun encodeMultiToShareString(bundles: List<ShioriPortableBundle>): String {
        if (bundles.size == 1) return encodeToShareString(bundles.first())
        val json = compactJson.encodeToString(ShioriMultiPortableBundle(plans = bundles))
        val compressed = platformGzipCompress(json.encodeToByteArray())
        val b64 = platformBase64Encode(compressed, noWrap = true)
        return "$MULTI_PREFIX$b64"
    }

    fun decodeFromShareString(
        input: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<ShioriPortableBundle> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = codeIn(input)
        require(trimmed.startsWith(PREFIX)) { strings.extra.shareErrInvalidPrefixFmt.fmt(PREFIX) }
        val b64 = trimmed.removePrefix(PREFIX)
        val compressed = platformBase64Decode(b64)
        val json = platformGzipDecompress(compressed).decodeToString()
        compactJson.decodeFromString<ShioriPortableBundle>(json)
    }

    fun decodeAnyFromShareString(
        input: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = codeIn(input)
        when {
            trimmed.startsWith(MULTI_PREFIX) -> {
                val b64 = trimmed.removePrefix(MULTI_PREFIX)
                val compressed = platformBase64Decode(b64)
                val json = platformGzipDecompress(compressed).decodeToString()
                val multi = compactJson.decodeFromString<ShioriMultiPortableBundle>(json)
                require(multi.plans.isNotEmpty()) { strings.extra.shareErrEmptyPlans }
                multi.plans
            }
            trimmed.startsWith(PREFIX) -> {
                listOf(decodeFromShareString(trimmed, language).getOrThrow())
            }
            else -> error(strings.extra.shareErrInvalidPrefixFmt.fmt("$PREFIX / $MULTI_PREFIX"))
        }
    }

    fun exportToJson(bundle: ShioriPortableBundle): String = prettyJson.encodeToString(bundle)

    fun exportMultiToJson(bundles: List<ShioriPortableBundle>): String =
        if (bundles.size == 1) exportToJson(bundles.first())
        else prettyJson.encodeToString(ShioriMultiPortableBundle(plans = bundles))

    fun importAnyFromJson(
        json: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = json.trim()
        val multi = runCatching { compactJson.decodeFromString<ShioriMultiPortableBundle>(trimmed) }.getOrNull()
        if (multi != null && multi.plans.isNotEmpty()) {
            multi.plans
        } else {
            val single = runCatching { compactJson.decodeFromString<ShioriPortableBundle>(trimmed) }
                .getOrElse { error(strings.extra.shareErrBadJson) }
            listOf(single)
        }
    }

    fun exportToMarkdown(
        bundle: ShioriPortableBundle,
        language: AppLanguage = AppLanguage.JA
    ): String = buildString {
        val strings = AppLocalization.stringsFor(language)
        appendLine("# ${bundle.plan.title}")
        appendLine("- ${strings.extra.shareMdDest}: ${bundle.plan.destinations}")
        appendLine("- ${strings.extra.shareMdDates}: ${bundle.plan.startDateString.ifBlank { bundle.plan.year }} (${bundle.plan.days})")
        appendLine("- ${strings.extra.shareMdTransport}: ${bundle.plan.transport}")
        appendLine("- ${strings.extra.shareMdLodging}: ${bundle.plan.accommodation} (${strings.localizeReservationStatus(bundle.plan.reservationStatus)})")
        if (bundle.plan.memo.isNotBlank()) appendLine("- ${strings.extra.shareMdMemo}: ${bundle.plan.memo}")
        appendLine()
        appendLine("## ${strings.extra.shareMdTimeline}")
        bundle.timeline.groupBy { it.day }.entries.sortedBy { it.key }.forEach { (day, items) ->
            appendLine("### ${strings.itinerary.dayLabelFmt.fmt(day)}")
            com.example.domain.TripAnalyticsEngine.sortTimelineForDisplay(items).forEach {
                appendLine(("- " + (if (it.time.isBlank()) "" else "**${it.time}** ") + it.activity + (if (it.note.isBlank()) "" else " (${it.note})")))
            }
        }
        appendLine()
        appendLine("## ${strings.extra.shareMdChecklist}")
        bundle.checklist.forEach { appendLine("- [${if (it.isChecked) "x" else " "}] ${it.name}") }
        if (bundle.foodPlans.isNotEmpty()) {
            appendLine()
            appendLine("## ${strings.extra.shareMdFood}")
            com.example.domain.MealGuard.inOrder(bundle.foodPlans).forEach { appendLine("- ${strings.itinerary.dayLabelFmt.fmt(it.day)} ${strings.localizeMealType(it.mealType)}: ${it.restaurantName}") }
        }
    }

    fun exportMultiToMarkdown(
        bundles: List<ShioriPortableBundle>,
        language: AppLanguage = AppLanguage.JA
    ): String = bundles.joinToString("\n\n---\n\n") { exportToMarkdown(it, language) }

    suspend fun uploadMultiToCloudRelay(
        bundles: List<ShioriPortableBundle>,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        return runCatching {
            val (payload, key) = locked(encodeMultiToShareString(bundles))
            val (code, body) = platformHttpPostText(
                url = "https://paste.rs/",
                body = payload,
                userAgent = "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (code !in 200..299) error(strings.extra.shareErrUploadFmt.fmt(code))
            val url = body.trim()
            require(url.startsWith("http")) { "Unexpected response: $url" }
            "$url#$key"
        }
    }

    suspend fun downloadAnyFromCloudRelay(
        urlOrCode: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = codeIn(urlOrCode)
        if (trimmed.startsWith(PREFIX) || trimmed.startsWith(MULTI_PREFIX)) {
            return decodeAnyFromShareString(trimmed, language)
        }
        return runCatching {
            val link = LINK.find(trimmed)?.value ?: "https://paste.rs/$trimmed"
            // What stands behind the # stays on this device: a browser and a server never pass it on.
            val targetUrl = link.substringBefore('#')
            val (code, body) = platformHttpGetText(
                url = targetUrl,
                userAgent = "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
            ).getOrThrow()
            if (code !in 200..299) error(strings.extra.shareErrDownloadFmt.fmt(code))
            decodeAnyFromShareString(unlocked(body.trim(), link.substringAfter('#', "")) ?: error(strings.extra.shareErrDecodeFail), language).getOrThrow()
        }
    }

    private val LINK = Regex("""https?://[^\s<>"「」（）]+""")
    private const val LOCKED = "SHIORI_LOCKED1:"

    /**
     * The text as it is left on the server, and the key to it, which only the link holds. The server is open to all and
     * its addresses are short enough to be guessed; a trip with its hotel and its dates is nobody's business.
     */
    fun locked(text: String): Pair<String, String> {
        val key = platformRandomBytes(16)
        return LOCKED + platformBase64Encode(platformLock(text.encodeToByteArray(), key), noWrap = true) to
            platformBase64Encode(key, noWrap = true).trimEnd('=').replace('+', '-').replace('/', '_')
    }

    /** Null without the right key. What an earlier version left there is not locked and is read as it is. */
    fun unlocked(text: String, key: String): String? {
        if (!text.startsWith(LOCKED)) return text
        return runCatching {
            val bytes = platformBase64Decode(key.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) })
            platformUnlock(platformBase64Decode(text.removePrefix(LOCKED)), bytes)?.decodeToString()
        }.getOrNull()
    }
}
