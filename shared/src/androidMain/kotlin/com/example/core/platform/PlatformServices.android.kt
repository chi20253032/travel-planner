package com.example.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object PlatformAndroidBridge {
    private var contextRef: WeakReference<Context> = WeakReference(null)
    @Volatile
    var roundedFontFamilyProvider: (() -> FontFamily)? = null
    @Volatile
    var displayFontFamilyProvider: (() -> FontFamily)? = null
    @Volatile
    var hapticCallback: ((String) -> Unit)? = null
    @Volatile
    var googleSignInHandler: (() -> Unit)? = null
    @Volatile
    var computerSignInHandler: (() -> Unit)? = null

    fun bindContext(context: Context) {
        contextRef = WeakReference(context.applicationContext ?: context)
    }

    fun contextOrNull(): Context? = contextRef.get()
}

actual val isDesktopPlatform: Boolean = false

actual fun platformCurrentTimeMillis(): Long = System.currentTimeMillis()

actual fun platformUuid(): String = UUID.randomUUID().toString()

actual fun platformDefaultLanguageTag(): String = Locale.getDefault().toLanguageTag()

actual fun platformCurrentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

actual fun platformCurrentDateIso(): String = LocalDate.now().toString()

actual fun platformAddDaysIsoDate(daysToAdd: Long): String = LocalDate.now().plusDays(daysToAdd).toString()

actual fun platformDaysBetweenIsoDate(startDateIso: String): Long? = runCatching {
    if (startDateIso.isBlank()) return@runCatching null
    val start = LocalDate.parse(com.example.domain.TripDates.kept(startDateIso) ?: return@runCatching null)
    ChronoUnit.DAYS.between(LocalDate.now(), start)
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
    Base64.encodeToString(bytes, if (noWrap) Base64.NO_WRAP else Base64.DEFAULT)

actual fun platformBase64Decode(text: String): ByteArray =
    Base64.decode(text, Base64.DEFAULT)

actual fun platformSha256Hex(text: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

actual fun platformCopyToClipboard(label: String, text: String) {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

actual fun platformOpenExternalUrl(url: String) {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }
}

actual fun platformPlayHaptic(patternKey: String) {
    PlatformAndroidBridge.hapticCallback?.invoke(patternKey)
}

actual suspend fun platformHttpPostText(
    url: String,
    body: String,
    userAgent: String
): Result<Pair<Int, String>> = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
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
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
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

actual fun platformBundledData(path: String): String? = runCatching {
    PlatformAndroidBridge.contextOrNull()?.assets?.open(path)?.use { it.readBytes().decodeToString() }
}.getOrNull()

actual fun provideRoundedAppFontFamily(): FontFamily =
    runCatching { PlatformAndroidBridge.roundedFontFamilyProvider?.invoke() }.getOrNull() ?: FontFamily.SansSerif

actual fun provideDisplayLatinFontFamily(): FontFamily =
    runCatching { PlatformAndroidBridge.displayFontFamilyProvider?.invoke() }.getOrNull() ?: FontFamily.SansSerif
