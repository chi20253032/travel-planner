package com.example.service

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformHttpGetText
import com.example.core.platform.platformSha256Hex
import kotlinx.coroutines.CancellationException
import com.example.core.platform.platformBundledData
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class QuickDataManifest(
    val schemaVersion: Int = 1,
    val dataRevision: String = "",
    val minAppVersion: String = "",
    val defaultAiModel: String = AiPresetsCatalog.DEFAULT_MODEL,
    val supportedAiModels: List<String> = emptyList(),
    val noticeJa: String = "",
    val noticeEn: String = "",
    val updatedAtIso: String = "",
    val updateScreen: UpdateScreenThemeConfig? = null,
    val packs: List<RemotePackDescriptor> = emptyList()
) {
    fun localizedNotice(language: AppLanguage): String = when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> noticeJa.ifBlank { noticeEn }
        else -> noticeEn.ifBlank { noticeJa }
    }
}

@Immutable
sealed interface QuickDataUpdatePhase {
    data object Idle : QuickDataUpdatePhase
    data class Checking(val progress: Float = 0.22f) : QuickDataUpdatePhase
    data class Downloading(
        val progress: Float = 0.58f,
        val revision: String,
        val sizeBytes: Long,
        val activePackId: String = "",
        val completedCount: Int = 0,
        val totalCount: Int = 0
    ) : QuickDataUpdatePhase
    data class Applying(
        val progress: Float = 0.86f,
        val revision: String,
        val changedPacks: Int = 0
    ) : QuickDataUpdatePhase
    data class Completed(
        val revision: String,
        val sizeBytes: Long,
        val elapsedMs: Long,
        val wasUpdated: Boolean,
        val notice: String = "",
        val remoteMissing: Boolean = false,
        val updatedPackCount: Int = 0,
        val rejectedPackCount: Int = 0,
        val unreachablePackCount: Int = 0,
        val needsAppUpdate: Boolean = false,
        val changes: Map<String, Int> = emptyMap()
    ) : QuickDataUpdatePhase
    data class OfflineFallback(
        val revision: String,
        val elapsedMs: Long,
        val reason: String
    ) : QuickDataUpdatePhase
}

data class QuickDataUpdateOutcome(
    val phase: QuickDataUpdatePhase,
    val appliedRevision: String,
    val appliedSizeBytes: Long,
    val appliedNotice: String,
    val shouldPersist: Boolean,
    val appliedSduiThemeJson: String = "",
    val appliedContentBundle: RemoteContentBundle = RemoteContentBundle(),
    val updatedPackIds: List<String> = emptyList(),
    val rejectedPackIds: List<String> = emptyList(),
    val unreachablePackIds: List<String> = emptyList()
)

/**
 * Lightweight, non-blocking remote data-patch engine (v2).
 * Fetches `data-patch/manifest.json`, applies safe declarative SDUI theme updates for the update screen itself,
 * and differentially downloads only changed content packs verified via SHA-256 checksums.
 * Packs are fetched side by side, tried again on a bad line, and replace what is there only when they are whole.
 * Zero dynamic code loading — strictly declarative JSON data.
 */
object QuickDataUpdateService {
    const val BASE_URL =
        "https://raw.githubusercontent.com/chi20253032/travel-planner/main/data-patch/"
    const val MANIFEST_URL = "${BASE_URL}manifest.json"
    const val BUNDLED_DATA_REVISION = "2026.12.25.1"
    private const val CHECK_TIMEOUT_MS = 5_000L
    private const val PACK_TIMEOUT_MS = 6_000L
    private const val ATTEMPTS = 3
    private const val RETRY_DELAY_MS = 400L
    private const val MAX_PACK_BYTES = 512 * 1024

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun parseManifest(rawJson: String): QuickDataManifest? = runCatching {
        val parsed = jsonParser.decodeFromString<QuickDataManifest>(rawJson)
        if (parsed.schemaVersion <= 0 || parsed.dataRevision.isBlank()) null else parsed
    }.getOrNull()

    fun formatBytes(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> {
            val tenths = ((bytes * 10L) / 1024L)
            "${tenths / 10}.${tenths % 10} KB"
        }
        else -> {
            val tenths = ((bytes * 10L) / (1024L * 1024L))
            "${tenths / 10}.${tenths % 10} MB"
        }
    }

    fun isNewerOrDifferentRevision(currentRevision: String, remoteRevision: String): Boolean {
        val cleanCur = currentRevision.trim()
        val cleanRem = remoteRevision.trim()
        if (cleanRem.isBlank()) return false
        if (cleanCur.isBlank() || cleanCur == "bundled") return true
        return cleanRem != cleanCur
    }

    /** Compares dotted numbers; what is not a number counts as 0. */
    fun compareVersions(a: String, b: String): Int {
        fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val x = parts(a)
        val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val order = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (order != 0) return order
        }
        return 0
    }

    /** How long to wait for the next check nobody asked for: hours after a good one, minutes after a failed one. */
    fun nextAutoCheckDelayMs(failuresInARow: Int): Long = when (failuresInARow) {
        0 -> 6 * 60 * 60_000L
        1 -> 5 * 60_000L
        2 -> 15 * 60_000L
        else -> 60 * 60_000L
    }

    /** True while the phase is worth a screen of its own. A check that finds nothing new passes unseen. */
    fun isWorthShowing(phase: QuickDataUpdatePhase, manual: Boolean): Boolean = manual || when (phase) {
        is QuickDataUpdatePhase.Downloading -> phase.totalCount > 0
        is QuickDataUpdatePhase.Completed -> phase.updatedPackCount > 0
        is QuickDataUpdatePhase.Applying -> phase.changedPacks > 0
        else -> false
    }

    /** One file, tried again when the line was bad and not when the answer was a clear no. */
    private suspend fun fetch(url: String, timeoutMs: Long, httpFetcher: suspend (String) -> Result<Pair<Int, String>>): Result<Pair<Int, String>> {
        var last: Result<Pair<Int, String>> = Result.failure(IllegalStateException("timeout"))
        for (attempt in 0 until ATTEMPTS) {
            if (attempt > 0) delay(RETRY_DELAY_MS * attempt * attempt)
            last = withTimeoutOrNull(timeoutMs) { httpFetcher(url) } ?: Result.failure(IllegalStateException("timeout"))
            val code = last.getOrNull()?.first ?: continue
            if (code != 408 && code != 429 && code < 500) return last
        }
        return last
    }

    private sealed interface PackResult {
        class Ready(val body: String, val size: Long, val content: Any) : PackResult
        data object Unreachable : PackResult
        data object Damaged : PackResult
    }

    private suspend fun fetchPack(descriptor: RemotePackDescriptor, httpFetcher: suspend (String) -> Result<Pair<Int, String>>): PackResult {
        val url = BASE_URL + descriptor.path.trim()
        if (!descriptor.isValidSha256()) return PackResult.Damaged
        // Shortly after a release the server may still hand out the old file; its address with the checksum is new to it.
        for (address in listOf(url, "$url?v=${descriptor.sha256.trim().take(12)}")) {
            val (code, body) = fetch(address, PACK_TIMEOUT_MS, httpFetcher).getOrNull() ?: return PackResult.Unreachable
            if (code !in 200..299) return PackResult.Unreachable
            val size = body.encodeToByteArray().size.toLong()
            if (size !in 1..MAX_PACK_BYTES) return PackResult.Damaged
            if (!platformSha256Hex(body).equals(descriptor.sha256.trim(), ignoreCase = true)) continue
            val content = runCatching { decodePack(descriptor.id, body) }.getOrNull() ?: return PackResult.Damaged
            return PackResult.Ready(body, size, content)
        }
        return PackResult.Damaged
    }

    /** The pack without entries nobody could use, or null when nothing is left: that never replaces what is there. */
    private fun decodePack(id: String, body: String): Any? = when (id) {
        RemotePackIds.TEMPLATES -> jsonParser.decodeFromString<RemoteTemplatesPack>(body).let { pack ->
            pack.copy(
                blueprints = pack.blueprints.filter { it.id.isNotBlank() && it.title.isNotBlank() }.distinctBy { it.id },
                packingPresets = pack.packingPresets.filter { it.id.isNotBlank() && it.items.isNotEmpty() }.distinctBy { it.id }
            )
        }.takeIf { it.blueprints.isNotEmpty() || it.packingPresets.isNotEmpty() }
        RemotePackIds.SEASONAL_SPOTS -> jsonParser.decodeFromString<RemoteSeasonalSpotsPack>(body).let { pack ->
            pack.copy(spots = pack.spots.filter { it.id.isNotBlank() && it.name.isNotBlank() }.distinctBy { it.id })
        }.takeIf { it.spots.isNotEmpty() }
        RemotePackIds.SHIORI_AI_PROMPTS -> jsonParser.decodeFromString<RemoteShioriAiPromptsPack>(body)
            .takeIf { it.shioriPrompts.isNotEmpty() || it.planScripts.isNotEmpty() }
        RemotePackIds.NOTICES -> jsonParser.decodeFromString<RemoteNoticesPack>(body)
        else -> null
    }

    /** How many entries of a pack are new or have changed. */
    private fun <T> fresh(before: List<T>, now: List<T>): Int = (now.toSet() - before.toSet()).size

    suspend fun checkAndApply(
        currentRevision: String,
        language: AppLanguage,
        existingThemeJson: String = "",
        existingBundle: RemoteContentBundle = RemoteContentBundle(),
        appVersion: String = AppBuildInfo.APP_VERSION_NAME,
        httpFetcher: suspend (String) -> Result<Pair<Int, String>> = { platformHttpGetText(it) },
        onPhase: (QuickDataUpdatePhase) -> Unit = {}
    ): QuickDataUpdateOutcome {
        val effectiveRevision = currentRevision.ifBlank { BUNDLED_DATA_REVISION }
        val startedAt = platformCurrentTimeMillis()
        fun elapsed() = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)
        fun offline(reason: String) = offlineOutcome(effectiveRevision, existingThemeJson, existingBundle, elapsed(), reason, onPhase)
        fun unchanged(done: QuickDataUpdatePhase.Completed): QuickDataUpdateOutcome {
            onPhase(done)
            return QuickDataUpdateOutcome(
                phase = done,
                appliedRevision = done.revision,
                appliedSizeBytes = 0L,
                appliedNotice = "",
                shouldPersist = false,
                appliedSduiThemeJson = existingThemeJson,
                appliedContentBundle = existingBundle
            )
        }
        onPhase(QuickDataUpdatePhase.Checking(progress = 0.22f))

        return try {
            val (statusCode, body) = fetch(MANIFEST_URL, CHECK_TIMEOUT_MS, httpFetcher).getOrElse { err ->
                if (err is CancellationException) throw err
                return offline(err.message.orEmpty().ifBlank { "network_error" })
            }
            val shownRevision = effectiveRevision.takeIf { it != "bundled" } ?: BUNDLED_DATA_REVISION
            if (statusCode == 404) {
                return unchanged(QuickDataUpdatePhase.Completed(shownRevision, 0L, elapsed(), wasUpdated = false, remoteMissing = true))
            }
            if (statusCode !in 200..299) return offline("HTTP $statusCode")
            val manifest = parseManifest(body) ?: return offline("invalid_manifest")

            // Data made for a newer app stays where it is until the app itself has been updated.
            if (manifest.minAppVersion.isNotBlank() && compareVersions(appVersion, manifest.minAppVersion) < 0) {
                return unchanged(QuickDataUpdatePhase.Completed(shownRevision, 0L, elapsed(), wasUpdated = false, needsAppUpdate = true))
            }
            // A server that lags behind must not take newer data away again.
            if (existingBundle.hasAnyContent() && compareVersions(manifest.dataRevision, effectiveRevision) < 0) {
                return unchanged(QuickDataUpdatePhase.Completed(shownRevision, 0L, elapsed(), wasUpdated = false))
            }

            var totalBytes = body.encodeToByteArray().size.toLong()
            val nextThemeJson = manifest.updateScreen
                ?.let { DataUpdateCodec.encodeTheme(it.sanitized()) }
                ?.takeIf { it.isNotBlank() }
                ?: existingThemeJson

            val packsToFetch = manifest.packs.filter {
                it.id in RemotePackIds.ALL && it.revision.isNotBlank() && it.isSafeRelativePath()
            }.distinctBy { it.id }.filter { desc ->
                val known = existingBundle.packStatuses[desc.id]?.sha256.orEmpty()
                existingBundle.packRevisions[desc.id] != desc.revision || (known.isNotEmpty() && !known.equals(desc.sha256.trim(), ignoreCase = true))
            }

            var finished = 0
            fun downloading(pack: String) = onPhase(
                QuickDataUpdatePhase.Downloading(
                    progress = 0.40f + 0.40f * (if (packsToFetch.isEmpty()) 1f else finished.toFloat() / packsToFetch.size),
                    revision = manifest.dataRevision,
                    sizeBytes = totalBytes,
                    activePackId = pack,
                    completedCount = finished,
                    totalCount = packsToFetch.size
                )
            )
            downloading("")

            // All at once: the wait is that of the slowest pack, not the sum of all.
            val gate = Mutex()
            val results = coroutineScope {
                packsToFetch.map { descriptor ->
                    async {
                        val result = fetchPack(descriptor, httpFetcher)
                        gate.withLock {
                            finished++
                            if (result is PackResult.Ready) totalBytes += result.size
                            downloading(descriptor.id)
                        }
                        descriptor to result
                    }
                }.awaitAll()
            }

            val rejectedPackIds = results.filter { it.second is PackResult.Damaged }.map { it.first.id }
            val unreachablePackIds = results.filter { it.second is PackResult.Unreachable }.map { it.first.id }
            val changes = mutableMapOf<String, Int>()
            var bundle = existingBundle
            results.forEach { (descriptor, result) ->
                if (result !is PackResult.Ready) return@forEach
                changes[descriptor.id] = when (val content = result.content) {
                    is RemoteTemplatesPack -> {
                        val n = fresh(bundle.templates.blueprints, content.blueprints) + fresh(bundle.templates.packingPresets, content.packingPresets)
                        bundle = bundle.copy(templates = content)
                        n
                    }
                    is RemoteSeasonalSpotsPack -> {
                        val n = fresh(bundle.seasonalSpots.spots, content.spots)
                        bundle = bundle.copy(seasonalSpots = content)
                        n
                    }
                    is RemoteShioriAiPromptsPack -> {
                        val n = fresh(bundle.shioriAiPrompts.shioriPrompts, content.shioriPrompts) + fresh(bundle.shioriAiPrompts.planScripts, content.planScripts)
                        bundle = bundle.copy(shioriAiPrompts = content)
                        n
                    }
                    is RemoteNoticesPack -> {
                        val n = fresh(bundle.notices.notices, content.notices)
                        bundle = bundle.copy(notices = content)
                        n
                    }
                    else -> 0
                }
                bundle = bundle.copy(
                    packRevisions = bundle.packRevisions + (descriptor.id to descriptor.revision),
                    packStatuses = bundle.packStatuses + (descriptor.id to RemotePackStatus(
                        descriptor.id, descriptor.revision, result.size, verifiedSha256 = true, sha256 = descriptor.sha256.trim().lowercase()
                    ))
                )
            }
            if (changes.isNotEmpty()) bundle = bundle.copy(lastChanges = changes)

            onPhase(QuickDataUpdatePhase.Applying(progress = 0.90f, revision = manifest.dataRevision, changedPacks = changes.size))

            // The new revision counts as reached only once every part of it is here; the rest is fetched next time.
            val complete = rejectedPackIds.isEmpty() && unreachablePackIds.isEmpty()
            val revision = if (complete) manifest.dataRevision else shownRevision
            val updated = (complete && isNewerOrDifferentRevision(effectiveRevision, manifest.dataRevision)) ||
                changes.isNotEmpty() ||
                nextThemeJson != existingThemeJson
            val notice = manifest.localizedNotice(language)
            val done = QuickDataUpdatePhase.Completed(
                revision = revision,
                sizeBytes = totalBytes,
                elapsedMs = elapsed(),
                wasUpdated = updated,
                notice = notice,
                updatedPackCount = changes.size,
                rejectedPackCount = rejectedPackIds.size,
                unreachablePackCount = unreachablePackIds.size,
                changes = changes
            )
            onPhase(done)
            QuickDataUpdateOutcome(
                phase = done,
                appliedRevision = revision,
                appliedSizeBytes = totalBytes,
                appliedNotice = notice,
                shouldPersist = true,
                appliedSduiThemeJson = nextThemeJson,
                appliedContentBundle = bundle,
                updatedPackIds = changes.keys.toList(),
                rejectedPackIds = rejectedPackIds,
                unreachablePackIds = unreachablePackIds
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            offline(e.message.orEmpty().ifBlank { "error" })
        }
    }

    /**
     * What came with the app itself, for a first start without a connection or right after an app update.
     * Returns null when the data already here is as new.
     */
    suspend fun applyBundled(
        currentRevision: String,
        language: AppLanguage,
        existingThemeJson: String,
        existingBundle: RemoteContentBundle,
        read: (String) -> String? = ::platformBundledData
    ): QuickDataUpdateOutcome? {
        val manifest = read("manifest.json")?.let(::parseManifest) ?: return null
        if (existingBundle.hasAnyContent() && compareVersions(currentRevision, manifest.dataRevision) >= 0) return null
        return checkAndApply(currentRevision, language, existingThemeJson, existingBundle, httpFetcher = { url ->
            val text = read(url.removePrefix(BASE_URL).substringBefore('?'))
            if (text == null) Result.failure(IllegalStateException("not bundled")) else Result.success(200 to text)
        }).takeIf { it.shouldPersist }
    }

    /** What to tell somebody who has asked for a check. */
    fun summary(outcome: QuickDataUpdateOutcome, language: AppLanguage): String {
        val ja = AppLanguage.resolveEffective(language) == AppLanguage.JA
        val main = when (val p = outcome.phase) {
            is QuickDataUpdatePhase.Completed -> when {
                p.needsAppUpdate -> if (ja) "新しいデータにはアプリ本体の更新が必要です" else "The new data needs a newer version of the app"
                p.wasUpdated -> if (ja) "データを更新しました (${p.revision} · ${formatBytes(p.sizeBytes)})" else "Data updated (${p.revision} · ${formatBytes(p.sizeBytes)})"
                else -> if (ja) "最新データです (${p.revision})" else "Data is up to date (${p.revision})"
            }
            is QuickDataUpdatePhase.OfflineFallback -> if (ja) "つながらないため、今あるデータを使います (${p.revision})" else "No connection, using the data at hand (${p.revision})"
            else -> ""
        }
        val damaged = outcome.rejectedPackIds.size
        val missing = outcome.unreachablePackIds.size
        return buildString {
            append(main)
            if (damaged > 0) append(if (ja) "。壊れていた${damaged}件は使わず、前のデータのままです" else ". $damaged damaged, previous data kept")
            if (missing > 0) append(if (ja) "。取得できなかった${missing}件は、あとで自動で取り直します" else ". $missing not reached, retried later")
        }
    }

    private fun offlineOutcome(
        effectiveRevision: String,
        existingThemeJson: String,
        existingBundle: RemoteContentBundle,
        elapsedMs: Long,
        reason: String,
        onPhase: (QuickDataUpdatePhase) -> Unit
    ): QuickDataUpdateOutcome {
        val fallback = QuickDataUpdatePhase.OfflineFallback(
            revision = effectiveRevision,
            elapsedMs = elapsedMs,
            reason = reason
        )
        onPhase(fallback)
        return QuickDataUpdateOutcome(
            phase = fallback,
            appliedRevision = effectiveRevision,
            appliedSizeBytes = 0L,
            appliedNotice = "",
            shouldPersist = false,
            appliedSduiThemeJson = existingThemeJson,
            appliedContentBundle = existingBundle
        )
    }
}
