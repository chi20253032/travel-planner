package com.example.core.foundation

import androidx.compose.runtime.Immutable
import com.example.core.platform.PlatformAtomicLong
import com.example.core.platform.PlatformLock
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformFormatHms
import com.example.core.platform.withPlatformLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Type-safe domain operation result replacing untyped exceptions across repositories & services.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T, val fromCache: Boolean = false) : AppResult<T>
    data class Failure(
        val message: String,
        val cause: Throwable? = null,
        val isRetryable: Boolean = false
    ) : AppResult<Nothing>
}

enum class DiagnosticCategory(val label: String) {
    SYNC("同期"),
    API("API"),
    AI("AI"),
    SHIORI("しおり"),
    SYSTEM("基盤")
}

enum class DiagnosticSeverity(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR")
}

@Immutable
data class DiagnosticEntry(
    val id: Long,
    val timestampMs: Long,
    val category: DiagnosticCategory,
    val severity: DiagnosticSeverity,
    val message: String
) {
    fun formattedTime(): String = platformFormatHms(timestampMs)
}

/**
 * Thread-safe structured ring-buffer telemetry for diagnosing sync, API, AI, and print events.
 * Automatically redacts API keys, bearer tokens, and secret query parameters.
 */
object AppDiagnosticsLog {
    private const val MAX_ENTRIES = 80
    private val idGen = PlatformAtomicLong(1L)
    private val lock = PlatformLock()
    private val buffer = ArrayDeque<DiagnosticEntry>(MAX_ENTRIES)
    private val _entries = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    val entries: StateFlow<List<DiagnosticEntry>> = _entries.asStateFlow()

    private val secretPatterns = listOf(
        Regex("""AIza[0-9A-Za-z_\-]{12,}"""),
        Regex("""(?i)(bearer\s+)[A-Za-z0-9._\-]{10,}"""),
        Regex("""(?i)(key|api_key|token|secret)=([^&\s"']+)""")
    )

    fun redact(raw: String): String {
        var sanitized = raw
        sanitized = secretPatterns[0].replace(sanitized, "[REDACTED_KEY]")
        sanitized = secretPatterns[1].replace(sanitized, "$1[REDACTED_TOKEN]")
        sanitized = secretPatterns[2].replace(sanitized, "$1=[REDACTED]")
        return sanitized.take(260)
    }

    fun record(
        category: DiagnosticCategory,
        severity: DiagnosticSeverity = DiagnosticSeverity.INFO,
        message: String
    ) {
        val entry = DiagnosticEntry(
            id = idGen.getAndIncrement(),
            timestampMs = platformCurrentTimeMillis(),
            category = category,
            severity = severity,
            message = redact(message.trim())
        )
        withPlatformLock(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            _entries.value = buffer.toList().reversed()
        }
    }

    fun info(category: DiagnosticCategory, message: String) =
        record(category, DiagnosticSeverity.INFO, message)

    fun warn(category: DiagnosticCategory, message: String) =
        record(category, DiagnosticSeverity.WARN, message)

    fun error(category: DiagnosticCategory, message: String) =
        record(category, DiagnosticSeverity.ERROR, message)

    fun clear() {
        withPlatformLock(lock) {
            buffer.clear()
            _entries.value = emptyList()
        }
    }
}

/**
 * Resilient coroutine retry executor with exponential backoff.
 * Never swallows [CancellationException] and only retries transient network/server errors.
 */
object NetworkResilience {

    fun isTransientFailure(throwable: Throwable): Boolean {
        val typeName = throwable::class.simpleName.orEmpty()
        if (typeName.contains("IOException", ignoreCase = true) ||
            typeName.contains("Socket", ignoreCase = true) ||
            typeName.contains("UnknownHost", ignoreCase = true) ||
            typeName.contains("Timeout", ignoreCase = true)
        ) {
            return true
        }
        val msg = throwable.message.orEmpty()
        return msg.contains("HTTP 429", ignoreCase = true) ||
            msg.contains("HTTP 500", ignoreCase = true) ||
            msg.contains("HTTP 502", ignoreCase = true) ||
            msg.contains("HTTP 503", ignoreCase = true) ||
            msg.contains("HTTP 504", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true)
    }

    suspend fun <T> retryWithBackoff(
        maxAttempts: Int = 3,
        initialDelayMs: Long = 350L,
        maxDelayMs: Long = 2400L,
        factor: Double = 2.0,
        operationName: String = "network_call",
        shouldRetry: (Throwable) -> Boolean = ::isTransientFailure,
        block: suspend (attempt: Int) -> T
    ): Result<T> {
        val safeAttempts = maxAttempts.coerceIn(1, 5)
        var currentDelay = initialDelayMs.coerceAtLeast(0L)
        var lastError: Throwable? = null

        for (attempt in 1..safeAttempts) {
            try {
                return Result.success(block(attempt))
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                val canRetry = attempt < safeAttempts && shouldRetry(t)
                if (!canRetry) {
                    AppDiagnosticsLog.warn(
                        DiagnosticCategory.API,
                        "$operationName failed (attempt $attempt/$safeAttempts): ${t.message ?: t::class.simpleName ?: "Error"}"
                    )
                    break
                }
                AppDiagnosticsLog.info(
                    DiagnosticCategory.API,
                    "$operationName transient error on attempt $attempt, retrying in ${currentDelay}ms"
                )
                if (currentDelay > 0L) {
                    delay(currentDelay)
                }
                currentDelay = (currentDelay * factor).toLong().coerceAtMost(maxDelayMs)
            }
        }
        return Result.failure(lastError ?: IllegalStateException("$operationName failed"))
    }
}
