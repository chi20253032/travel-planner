package com.example.core.platform

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

actual val isDesktopPlatform: Boolean = true

/** The time the app goes by; a test sets it to live through a trip. */
object DesktopClock {
    @Volatile
    var millis: () -> Long = System::currentTimeMillis
    fun now(): java.time.LocalDateTime = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis()), java.time.ZoneId.systemDefault())
}

actual fun platformCurrentTimeMillis(): Long = DesktopClock.millis()

actual fun platformUuid(): String = UUID.randomUUID().toString()

actual fun platformDefaultLanguageTag(): String = Locale.getDefault().toLanguageTag()

actual fun platformCurrentYear(): Int = DesktopClock.now().toLocalDate().year

actual fun platformCurrentDateIso(): String = DesktopClock.now().toLocalDate().toString()

actual fun platformAddDaysIsoDate(daysToAdd: Long): String = DesktopClock.now().toLocalDate().plusDays(daysToAdd).toString()

actual fun platformDaysBetweenIsoDate(startDateIso: String): Long? = runCatching {
    if (startDateIso.isBlank()) return@runCatching null
    val start = LocalDate.parse(com.example.domain.TripDates.kept(startDateIso) ?: return@runCatching null)
    ChronoUnit.DAYS.between(DesktopClock.now().toLocalDate(), start)
}.getOrNull()

actual fun platformFormatDateYmdHm(timestampMs: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(timestampMs))

actual fun platformFormatDateMdHm(timestampMs: Long): String =
    SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(timestampMs))

actual fun platformUrlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")

actual class PlatformLock

actual inline fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T = synchronized(lock, block)

actual class PlatformAtomicLong actual constructor(initialValue: Long) {
    private val delegate = AtomicLong(initialValue)
    actual fun getAndIncrement(): Long = delegate.getAndIncrement()
    actual fun get(): Long = delegate.get()
}

actual fun platformFormatHms(timestampMs: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.JAPAN).format(Date(timestampMs))

actual fun platformFormatPattern(pattern: String, vararg args: Any?): String =
    String.format(Locale.US, pattern, *args)

actual fun platformFormatIntGrouped(value: Long): String =
    String.format(Locale.US, "%,d", value)

actual fun platformFormatDecimal(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals.coerceIn(0, 6)}f", value)

actual fun platformGzipCompress(bytes: ByteArray): ByteArray {
    val bos = ByteArrayOutputStream()
    GZIPOutputStream(bos).use { it.write(bytes) }
    return bos.toByteArray()
}

actual fun platformGzipDecompress(bytes: ByteArray): ByteArray =
    GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }

actual fun platformBase64Encode(bytes: ByteArray, noWrap: Boolean): String =
    Base64.getEncoder().encodeToString(bytes)

actual fun platformBase64Decode(text: String): ByteArray =
    Base64.getMimeDecoder().decode(text)

actual fun platformSha256Hex(text: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

actual fun platformCopyToClipboard(label: String, text: String) {
    runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }
}

actual fun platformOpenExternalUrl(url: String) {
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        }
    }
}

actual fun platformPlayHaptic(patternKey: String) {
    // Desktop mouse/keyboard has no hardware vibration actuator.
}

actual suspend fun platformHttpPostText(
    url: String,
    body: String,
    userAgent: String
): Result<Pair<Int, String>> = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            setRequestProperty("User-Agent", userAgent)
        }
        conn.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        code to text
    }
}

actual suspend fun platformHttpGetText(
    url: String,
    userAgent: String
): Result<Pair<Int, String>> = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", userAgent)
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        code to text
    }
}

private val desktopRoundedFontFamily: FontFamily by lazy {
    loadDesktopFontFamily("font/m_plus_rounded_1c.ttf", "m_plus_rounded_1c")
}

private val desktopDisplayFontFamily: FontFamily by lazy {
    loadDesktopFontFamily("font/plus_jakarta_sans.ttf", "plus_jakarta_sans")
}

private fun loadDesktopFontFamily(resourcePath: String, identity: String): FontFamily {
    val bytes = runCatching {
        val cl = Thread.currentThread().contextClassLoader ?: PlatformAndroidBridgeHelper::class.java.classLoader
        cl?.getResourceAsStream(resourcePath)?.use { it.readBytes() }
    }.getOrNull() ?: return FontFamily.SansSerif

    return runCatching {
        FontFamily(
            Font(identity = "${identity}_regular", data = bytes, weight = FontWeight.Normal, style = FontStyle.Normal),
            Font(identity = "${identity}_medium", data = bytes, weight = FontWeight.Medium, style = FontStyle.Normal),
            Font(identity = "${identity}_bold", data = bytes, weight = FontWeight.Bold, style = FontStyle.Normal)
        )
    }.getOrDefault(FontFamily.SansSerif)
}

private object PlatformAndroidBridgeHelper

actual fun provideRoundedAppFontFamily(): FontFamily = desktopRoundedFontFamily

actual fun provideDisplayLatinFontFamily(): FontFamily = desktopDisplayFontFamily

actual fun platformBundledData(path: String): String? = runCatching {
    PlatformAndroidBridgeHelper::class.java.classLoader?.getResourceAsStream("data-patch/$path")?.use { it.readBytes().decodeToString() }
}.getOrNull()
