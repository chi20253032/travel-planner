package com.example.service

import android.util.Base64
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeReservationStatus
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ShioriPortableBundle(
    val version: Int = 3,
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val budget: TravelBudget? = null
)

data class ShioriMultiPortableBundle(
    val version: Int = 3,
    val plans: List<ShioriPortableBundle> = emptyList()
)

object CloudShareCodeManager {

    const val PREFIX = "SHIORI3:"
    const val MULTI_PREFIX = "SHIORI_MULTI3:"

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val bundleAdapter = moshi.adapter(ShioriPortableBundle::class.java)
    private val multiBundleAdapter = moshi.adapter(ShioriMultiPortableBundle::class.java)

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun encodeToShareString(bundle: ShioriPortableBundle): String {
        val json = bundleAdapter.toJson(bundle)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        return "$PREFIX$b64"
    }

    fun encodeMultiToShareString(bundles: List<ShioriPortableBundle>): String {
        if (bundles.size == 1) return encodeToShareString(bundles.first())
        val json = multiBundleAdapter.toJson(ShioriMultiPortableBundle(plans = bundles))
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        return "$MULTI_PREFIX$b64"
    }

    fun decodeFromShareString(
        input: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<ShioriPortableBundle> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = input.trim()
        require(trimmed.startsWith(PREFIX)) { strings.extra.shareErrInvalidPrefixFmt.format(PREFIX) }
        val b64 = trimmed.removePrefix(PREFIX)
        val compressed = Base64.decode(b64, Base64.DEFAULT)
        val json = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        bundleAdapter.fromJson(json) ?: error(strings.extra.shareErrDecodeFail)
    }

    fun decodeAnyFromShareString(
        input: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = input.trim()
        when {
            trimmed.startsWith(MULTI_PREFIX) -> {
                val b64 = trimmed.removePrefix(MULTI_PREFIX)
                val compressed = Base64.decode(b64, Base64.DEFAULT)
                val json = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val multi = multiBundleAdapter.fromJson(json) ?: error(strings.extra.shareErrDecodeFail)
                require(multi.plans.isNotEmpty()) { strings.extra.shareErrEmptyPlans }
                multi.plans
            }
            trimmed.startsWith(PREFIX) -> {
                listOf(decodeFromShareString(trimmed, language).getOrThrow())
            }
            else -> error(strings.extra.shareErrInvalidPrefixFmt.format("$PREFIX / $MULTI_PREFIX"))
        }
    }

    fun exportToJson(bundle: ShioriPortableBundle): String = bundleAdapter.indent("  ").toJson(bundle)

    fun exportMultiToJson(bundles: List<ShioriPortableBundle>): String =
        if (bundles.size == 1) exportToJson(bundles.first())
        else multiBundleAdapter.indent("  ").toJson(ShioriMultiPortableBundle(plans = bundles))

    fun importFromJson(
        json: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<ShioriPortableBundle> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        bundleAdapter.fromJson(json) ?: error(strings.extra.shareErrBadJson)
    }

    fun importAnyFromJson(
        json: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> = runCatching {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = json.trim()
        val multi = runCatching { multiBundleAdapter.fromJson(trimmed) }.getOrNull()
        if (multi != null && multi.plans.isNotEmpty()) {
            multi.plans
        } else {
            val single = bundleAdapter.fromJson(trimmed) ?: error(strings.extra.shareErrBadJson)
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
            appendLine("### Day $day")
            items.forEach { appendLine("- **${it.time}** ${it.activity} ${if (it.note.isNotBlank()) "(${it.note})" else ""}") }
        }
        appendLine()
        appendLine("## ${strings.extra.shareMdChecklist}")
        bundle.checklist.forEach { appendLine("- [${if (it.isChecked) "x" else " "}] ${it.name}") }
        if (bundle.foodPlans.isNotEmpty()) {
            appendLine()
            appendLine("## ${strings.extra.shareMdFood}")
            bundle.foodPlans.forEach { appendLine("- Day${it.day} ${strings.localizeMealType(it.mealType)}: ${it.restaurantName}") }
        }
    }

    fun exportMultiToMarkdown(
        bundles: List<ShioriPortableBundle>,
        language: AppLanguage = AppLanguage.JA
    ): String = bundles.joinToString("\n\n---\n\n") { exportToMarkdown(it, language) }

    suspend fun uploadToCloudRelay(
        bundle: ShioriPortableBundle,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> = uploadMultiToCloudRelay(listOf(bundle), language)

    suspend fun uploadMultiToCloudRelay(
        bundles: List<ShioriPortableBundle>,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        runCatching {
            val payload = encodeMultiToShareString(bundles)
            val req = Request.Builder()
                .url("https://paste.rs/")
                .post(payload.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.shareErrUploadFmt.format(resp.code))
                val url = resp.body?.string()?.trim().orEmpty()
                require(url.startsWith("http")) { "Unexpected response: $url" }
                url
            }
        }
    }

    suspend fun downloadFromCloudRelay(
        urlOrCode: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<ShioriPortableBundle> = withContext(Dispatchers.IO) {
        downloadAnyFromCloudRelay(urlOrCode, language).map { it.first() }
    }

    suspend fun downloadAnyFromCloudRelay(
        urlOrCode: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<List<ShioriPortableBundle>> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val trimmed = urlOrCode.trim()
        if (trimmed.startsWith(PREFIX) || trimmed.startsWith(MULTI_PREFIX)) {
            return@withContext decodeAnyFromShareString(trimmed, language)
        }
        runCatching {
            val targetUrl = if (trimmed.startsWith("http")) trimmed else "https://paste.rs/$trimmed"
            val req = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error(strings.extra.shareErrDownloadFmt.format(resp.code))
                val body = resp.body?.string().orEmpty()
                decodeAnyFromShareString(body, language).getOrThrow()
            }
        }
    }
}
