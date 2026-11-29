package com.example.service

import android.util.Base64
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

    fun decodeFromShareString(input: String): Result<ShioriPortableBundle> = runCatching {
        val trimmed = input.trim()
        require(trimmed.startsWith(PREFIX)) { "共有コードは「$PREFIX」で始まる必要があります。" }
        val b64 = trimmed.removePrefix(PREFIX)
        val compressed = Base64.decode(b64, Base64.DEFAULT)
        val json = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        bundleAdapter.fromJson(json) ?: error("共有データの解析に失敗しました。")
    }

    fun decodeAnyFromShareString(input: String): Result<List<ShioriPortableBundle>> = runCatching {
        val trimmed = input.trim()
        when {
            trimmed.startsWith(MULTI_PREFIX) -> {
                val b64 = trimmed.removePrefix(MULTI_PREFIX)
                val compressed = Base64.decode(b64, Base64.DEFAULT)
                val json = GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val multi = multiBundleAdapter.fromJson(json) ?: error("複数プラン共有データの解析に失敗しました。")
                require(multi.plans.isNotEmpty()) { "共有データ内に旅行プランが含まれていません。" }
                multi.plans
            }
            trimmed.startsWith(PREFIX) -> {
                listOf(decodeFromShareString(trimmed).getOrThrow())
            }
            else -> error("共有コードは「$PREFIX」または「$MULTI_PREFIX」で始まる必要があります。")
        }
    }

    fun exportToJson(bundle: ShioriPortableBundle): String = bundleAdapter.indent("  ").toJson(bundle)

    fun exportMultiToJson(bundles: List<ShioriPortableBundle>): String =
        if (bundles.size == 1) exportToJson(bundles.first())
        else multiBundleAdapter.indent("  ").toJson(ShioriMultiPortableBundle(plans = bundles))

    fun importFromJson(json: String): Result<ShioriPortableBundle> = runCatching {
        bundleAdapter.fromJson(json) ?: error("JSON形式が正しくありません。")
    }

    fun importAnyFromJson(json: String): Result<List<ShioriPortableBundle>> = runCatching {
        val trimmed = json.trim()
        val multi = runCatching { multiBundleAdapter.fromJson(trimmed) }.getOrNull()
        if (multi != null && multi.plans.isNotEmpty()) {
            multi.plans
        } else {
            val single = bundleAdapter.fromJson(trimmed) ?: error("JSON形式が正しくありません。")
            listOf(single)
        }
    }

    fun exportToMarkdown(bundle: ShioriPortableBundle): String = buildString {
        appendLine("# ${bundle.plan.title}")
        appendLine("- 目的地: ${bundle.plan.destinations}")
        appendLine("- 日程: ${bundle.plan.startDateString.ifBlank { bundle.plan.year }} (${bundle.plan.days})")
        appendLine("- 交通: ${bundle.plan.transport}")
        appendLine("- 宿泊: ${bundle.plan.accommodation} (${bundle.plan.reservationStatus})")
        if (bundle.plan.memo.isNotBlank()) appendLine("- メモ: ${bundle.plan.memo}")
        appendLine()
        appendLine("## タイムライン")
        bundle.timeline.groupBy { it.day }.entries.sortedBy { it.key }.forEach { (day, items) ->
            appendLine("### Day $day")
            items.forEach { appendLine("- **${it.time}** ${it.activity} ${if (it.note.isNotBlank()) "(${it.note})" else ""}") }
        }
        appendLine()
        appendLine("## 持ち物リスト")
        bundle.checklist.forEach { appendLine("- [${if (it.isChecked) "x" else " "}] ${it.name}") }
        if (bundle.foodPlans.isNotEmpty()) {
            appendLine()
            appendLine("## 食事プラン")
            bundle.foodPlans.forEach { appendLine("- Day${it.day} ${it.mealType}: ${it.restaurantName}") }
        }
    }

    fun exportMultiToMarkdown(bundles: List<ShioriPortableBundle>): String =
        bundles.joinToString("\n\n---\n\n") { exportToMarkdown(it) }

    suspend fun uploadToCloudRelay(bundle: ShioriPortableBundle): Result<String> =
        uploadMultiToCloudRelay(listOf(bundle))

    suspend fun uploadMultiToCloudRelay(bundles: List<ShioriPortableBundle>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = encodeMultiToShareString(bundles)
            val req = Request.Builder()
                .url("https://paste.rs/")
                .post(payload.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("クラウドアップロードに失敗しました (HTTP ${resp.code})")
                val url = resp.body?.string()?.trim().orEmpty()
                require(url.startsWith("http")) { "予期しない応答: $url" }
                url
            }
        }
    }

    suspend fun downloadFromCloudRelay(urlOrCode: String): Result<ShioriPortableBundle> = withContext(Dispatchers.IO) {
        downloadAnyFromCloudRelay(urlOrCode).map { it.first() }
    }

    suspend fun downloadAnyFromCloudRelay(urlOrCode: String): Result<List<ShioriPortableBundle>> = withContext(Dispatchers.IO) {
        val trimmed = urlOrCode.trim()
        if (trimmed.startsWith(PREFIX) || trimmed.startsWith(MULTI_PREFIX)) {
            return@withContext decodeAnyFromShareString(trimmed)
        }
        runCatching {
            val targetUrl = if (trimmed.startsWith("http")) trimmed else "https://paste.rs/$trimmed"
            val req = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "FamilyTravelPlanner/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("クラウド取得に失敗しました (HTTP ${resp.code})")
                val body = resp.body?.string().orEmpty()
                decodeAnyFromShareString(body).getOrThrow()
            }
        }
    }
}
