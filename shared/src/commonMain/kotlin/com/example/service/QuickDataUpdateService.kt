package com.example.service

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformHttpGetText
import com.example.core.platform.platformSha256Hex
import kotlinx.coroutines.CancellationException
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
        val revision: String
    ) : QuickDataUpdatePhase
    data class Completed(
        val revision: String,
        val sizeBytes: Long,
        val elapsedMs: Long,
        val wasUpdated: Boolean,
        val notice: String = "",
        val remoteMissing: Boolean = false,
        val updatedPackCount: Int = 0,
        val rejectedPackCount: Int = 0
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
    val rejectedPackIds: List<String> = emptyList()
)

/**
 * Lightweight, non-blocking remote data-patch engine (v2).
 * Fetches `data-patch/manifest.json`, applies safe declarative SDUI theme updates for the update screen itself,
 * and differentially downloads only changed content packs verified via SHA-256 checksums.
 * Zero dynamic code loading — strictly declarative JSON data.
 */
object QuickDataUpdateService {
    const val BASE_URL =
        "https://raw.githubusercontent.com/chi20253032/travel-planner/main/data-patch/"
    const val MANIFEST_URL = "${BASE_URL}manifest.json"
    const val BUNDLED_DATA_REVISION = "2026.12.22.1"
    private const val CHECK_TIMEOUT_MS = 5_000L
    private const val PACK_TIMEOUT_MS = 6_000L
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

    suspend fun checkAndApply(
        currentRevision: String,
        language: AppLanguage,
        existingThemeJson: String = "",
        existingBundle: RemoteContentBundle = RemoteContentBundle(),
        httpFetcher: suspend (String) -> Result<Pair<Int, String>> = { platformHttpGetText(it) },
        onPhase: (QuickDataUpdatePhase) -> Unit = {}
    ): QuickDataUpdateOutcome {
        val effectiveRevision = currentRevision.ifBlank { BUNDLED_DATA_REVISION }
        val startedAt = platformCurrentTimeMillis()
        onPhase(QuickDataUpdatePhase.Checking(progress = 0.22f))

        return try {
            val httpResult = withTimeoutOrNull(CHECK_TIMEOUT_MS) {
                httpFetcher(MANIFEST_URL)
            }
            val elapsedMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)

            if (httpResult == null) {
                return offlineOutcome(effectiveRevision, existingThemeJson, existingBundle, elapsedMs, "timeout", onPhase)
            }

            val (statusCode, body) = httpResult.getOrElse { err ->
                return offlineOutcome(
                    effectiveRevision,
                    existingThemeJson,
                    existingBundle,
                    elapsedMs,
                    err.message.orEmpty().ifBlank { "network_error" },
                    onPhase
                )
            }

            if (statusCode == 404) {
                val done = QuickDataUpdatePhase.Completed(
                    revision = effectiveRevision.takeIf { it != "bundled" } ?: BUNDLED_DATA_REVISION,
                    sizeBytes = 0L,
                    elapsedMs = elapsedMs,
                    wasUpdated = false,
                    notice = "",
                    remoteMissing = true
                )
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

            if (statusCode !in 200..299) {
                return offlineOutcome(effectiveRevision, existingThemeJson, existingBundle, elapsedMs, "HTTP $statusCode", onPhase)
            }

            var totalBytes = body.encodeToByteArray().size.toLong()
            val manifest = parseManifest(body)
                ?: return offlineOutcome(effectiveRevision, existingThemeJson, existingBundle, elapsedMs, "invalid_manifest", onPhase)

            val nextThemeJson = manifest.updateScreen
                ?.let { DataUpdateCodec.encodeTheme(it.sanitized()) }
                ?.takeIf { it.isNotBlank() }
                ?: existingThemeJson

            val safePacks = manifest.packs.filter {
                it.id in RemotePackIds.ALL && it.revision.isNotBlank() && it.isSafeRelativePath()
            }
            val packsToFetch = safePacks.filter { desc ->
                existingBundle.packRevisions[desc.id] != desc.revision
            }

            onPhase(
                QuickDataUpdatePhase.Downloading(
                    progress = 0.40f,
                    revision = manifest.dataRevision,
                    sizeBytes = totalBytes,
                    completedCount = 0,
                    totalCount = packsToFetch.size
                )
            )

            val updatedPackIds = mutableListOf<String>()
            val rejectedPackIds = mutableListOf<String>()
            val nextRevisions = existingBundle.packRevisions.toMutableMap()
            val nextStatuses = existingBundle.packStatuses.toMutableMap()
            var nextTemplates = existingBundle.templates
            var nextSpots = existingBundle.seasonalSpots
            var nextPrompts = existingBundle.shioriAiPrompts
            var nextNotices = existingBundle.notices

            packsToFetch.forEachIndexed { index, descriptor ->
                val packUrl = BASE_URL + descriptor.path.trim()
                val packRes = withTimeoutOrNull(PACK_TIMEOUT_MS) {
                    httpFetcher(packUrl)
                }
                val pair = packRes?.getOrNull()
                if (pair == null || pair.first !in 200..299) {
                    rejectedPackIds += descriptor.id
                } else {
                    val packBody = pair.second
                    val byteArray = packBody.encodeToByteArray()
                    val packSize = byteArray.size.toLong()
                    val sizeOk = packSize in 1..MAX_PACK_BYTES
                    val hashMatches = if (descriptor.isValidSha256()) {
                        platformSha256Hex(packBody).equals(descriptor.sha256.trim(), ignoreCase = true)
                    } else {
                        false
                    }
                    if (!sizeOk || !hashMatches) {
                        rejectedPackIds += descriptor.id
                    } else {
                        val applied = when (descriptor.id) {
                            RemotePackIds.TEMPLATES -> runCatching {
                                jsonParser.decodeFromString<RemoteTemplatesPack>(packBody)
                            }.getOrNull()?.also { nextTemplates = it } != null
                            RemotePackIds.SEASONAL_SPOTS -> runCatching {
                                jsonParser.decodeFromString<RemoteSeasonalSpotsPack>(packBody)
                            }.getOrNull()?.also { nextSpots = it } != null
                            RemotePackIds.SHIORI_AI_PROMPTS -> runCatching {
                                jsonParser.decodeFromString<RemoteShioriAiPromptsPack>(packBody)
                            }.getOrNull()?.also { nextPrompts = it } != null
                            RemotePackIds.NOTICES -> runCatching {
                                jsonParser.decodeFromString<RemoteNoticesPack>(packBody)
                            }.getOrNull()?.also { nextNotices = it } != null
                            else -> false
                        }
                        if (applied) {
                            totalBytes += packSize
                            updatedPackIds += descriptor.id
                            nextRevisions[descriptor.id] = descriptor.revision
                            nextStatuses[descriptor.id] = RemotePackStatus(
                                id = descriptor.id,
                                revision = descriptor.revision,
                                sizeBytes = packSize,
                                verifiedSha256 = true
                            )
                        } else {
                            rejectedPackIds += descriptor.id
                        }
                    }
                }
                val fraction = if (packsToFetch.isEmpty()) 0.78f else {
                    0.40f + 0.40f * ((index + 1).toFloat() / packsToFetch.size.toFloat())
                }
                onPhase(
                    QuickDataUpdatePhase.Downloading(
                        progress = fraction,
                        revision = manifest.dataRevision,
                        sizeBytes = totalBytes,
                        activePackId = descriptor.id,
                        completedCount = index + 1,
                        totalCount = packsToFetch.size
                    )
                )
            }

            onPhase(
                QuickDataUpdatePhase.Applying(
                    progress = 0.90f,
                    revision = manifest.dataRevision
                )
            )

            val updatedBundle = RemoteContentBundle(
                packRevisions = nextRevisions,
                packStatuses = nextStatuses,
                templates = nextTemplates,
                seasonalSpots = nextSpots,
                shioriAiPrompts = nextPrompts,
                notices = nextNotices
            )
            val themeChanged = nextThemeJson != existingThemeJson
            val updated = isNewerOrDifferentRevision(effectiveRevision, manifest.dataRevision) ||
                updatedPackIds.isNotEmpty() ||
                themeChanged
            val notice = manifest.localizedNotice(language)
            val totalMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)
            val done = QuickDataUpdatePhase.Completed(
                revision = manifest.dataRevision,
                sizeBytes = totalBytes,
                elapsedMs = totalMs,
                wasUpdated = updated,
                notice = notice,
                updatedPackCount = updatedPackIds.size,
                rejectedPackCount = rejectedPackIds.size
            )
            onPhase(done)
            QuickDataUpdateOutcome(
                phase = done,
                appliedRevision = manifest.dataRevision,
                appliedSizeBytes = totalBytes,
                appliedNotice = notice,
                shouldPersist = true,
                appliedSduiThemeJson = nextThemeJson,
                appliedContentBundle = updatedBundle,
                updatedPackIds = updatedPackIds,
                rejectedPackIds = rejectedPackIds
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val elapsedMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)
            offlineOutcome(
                effectiveRevision,
                existingThemeJson,
                existingBundle,
                elapsedMs,
                e.message.orEmpty().ifBlank { "error" },
                onPhase
            )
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
