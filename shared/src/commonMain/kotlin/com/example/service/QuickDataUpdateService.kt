package com.example.service

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformHttpGetText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class QuickDataManifest(
    val schemaVersion: Int = 1,
    val dataRevision: String = "",
    val defaultAiModel: String = AiPresetsCatalog.DEFAULT_MODEL,
    val supportedAiModels: List<String> = emptyList(),
    val noticeJa: String = "",
    val noticeEn: String = "",
    val updatedAtIso: String = ""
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
        val sizeBytes: Long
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
        val remoteMissing: Boolean = false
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
    val shouldPersist: Boolean
)

/**
 * Lightweight, non-blocking remote data-patch checker inspired by quick in-app game data updates.
 * Fetches a small JSON manifest (`data-patch/manifest.json`) without reinstalling the APK/EXE,
 * validates the schema, reports actual transfer size & elapsed time, and falls back gracefully offline.
 */
object QuickDataUpdateService {
    const val MANIFEST_URL =
        "https://raw.githubusercontent.com/chi20253032/travel-planner/main/data-patch/manifest.json"
    const val BUNDLED_DATA_REVISION = "2026.12.21.1"
    private const val CHECK_TIMEOUT_MS = 4_500L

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
        onPhase: (QuickDataUpdatePhase) -> Unit = {}
    ): QuickDataUpdateOutcome {
        val effectiveRevision = currentRevision.ifBlank { BUNDLED_DATA_REVISION }
        val startedAt = platformCurrentTimeMillis()
        onPhase(QuickDataUpdatePhase.Checking(progress = 0.25f))

        return try {
            val httpResult = withTimeoutOrNull(CHECK_TIMEOUT_MS) {
                platformHttpGetText(MANIFEST_URL)
            }
            val elapsedMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)

            if (httpResult == null) {
                val fallback = QuickDataUpdatePhase.OfflineFallback(
                    revision = effectiveRevision,
                    elapsedMs = elapsedMs,
                    reason = "timeout"
                )
                onPhase(fallback)
                return QuickDataUpdateOutcome(
                    phase = fallback,
                    appliedRevision = effectiveRevision,
                    appliedSizeBytes = 0L,
                    appliedNotice = "",
                    shouldPersist = false
                )
            }

            val pair = httpResult.getOrElse { err ->
                val fallback = QuickDataUpdatePhase.OfflineFallback(
                    revision = effectiveRevision,
                    elapsedMs = elapsedMs,
                    reason = err.message.orEmpty().ifBlank { "network_error" }
                )
                onPhase(fallback)
                return QuickDataUpdateOutcome(
                    phase = fallback,
                    appliedRevision = effectiveRevision,
                    appliedSizeBytes = 0L,
                    appliedNotice = "",
                    shouldPersist = false
                )
            }

            val (statusCode, body) = pair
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
                    shouldPersist = false
                )
            }

            if (statusCode !in 200..299) {
                val fallback = QuickDataUpdatePhase.OfflineFallback(
                    revision = effectiveRevision,
                    elapsedMs = elapsedMs,
                    reason = "HTTP $statusCode"
                )
                onPhase(fallback)
                return QuickDataUpdateOutcome(
                    phase = fallback,
                    appliedRevision = effectiveRevision,
                    appliedSizeBytes = 0L,
                    appliedNotice = "",
                    shouldPersist = false
                )
            }

            val bytes = body.encodeToByteArray().size.toLong()
            val manifest = parseManifest(body)
            if (manifest == null) {
                val fallback = QuickDataUpdatePhase.OfflineFallback(
                    revision = effectiveRevision,
                    elapsedMs = elapsedMs,
                    reason = "invalid_manifest"
                )
                onPhase(fallback)
                return QuickDataUpdateOutcome(
                    phase = fallback,
                    appliedRevision = effectiveRevision,
                    appliedSizeBytes = 0L,
                    appliedNotice = "",
                    shouldPersist = false
                )
            }

            onPhase(
                QuickDataUpdatePhase.Downloading(
                    progress = 0.62f,
                    revision = manifest.dataRevision,
                    sizeBytes = bytes
                )
            )
            onPhase(
                QuickDataUpdatePhase.Applying(
                    progress = 0.88f,
                    revision = manifest.dataRevision
                )
            )
            val updated = isNewerOrDifferentRevision(effectiveRevision, manifest.dataRevision)
            val notice = manifest.localizedNotice(language)
            val totalMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)
            val done = QuickDataUpdatePhase.Completed(
                revision = manifest.dataRevision,
                sizeBytes = bytes,
                elapsedMs = totalMs,
                wasUpdated = updated,
                notice = notice
            )
            onPhase(done)
            QuickDataUpdateOutcome(
                phase = done,
                appliedRevision = manifest.dataRevision,
                appliedSizeBytes = bytes,
                appliedNotice = notice,
                shouldPersist = true
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val elapsedMs = (platformCurrentTimeMillis() - startedAt).coerceAtLeast(1L)
            val fallback = QuickDataUpdatePhase.OfflineFallback(
                revision = effectiveRevision,
                elapsedMs = elapsedMs,
                reason = e.message.orEmpty().ifBlank { "error" }
            )
            onPhase(fallback)
            QuickDataUpdateOutcome(
                phase = fallback,
                appliedRevision = effectiveRevision,
                appliedSizeBytes = 0L,
                appliedNotice = "",
                shouldPersist = false
            )
        }
    }
}
