package com.example.core.platform

import androidx.compose.ui.text.font.FontFamily
import com.example.shared.AppBuildInfo

expect val isDesktopPlatform: Boolean

expect fun platformCurrentTimeMillis(): Long

expect fun platformUuid(): String

expect fun platformDefaultLanguageTag(): String

expect fun platformCurrentYear(): Int

expect fun platformCurrentDateIso(): String

expect fun platformAddDaysIsoDate(daysToAdd: Long): String

expect fun platformDaysBetweenIsoDate(startDateIso: String): Long?

expect fun platformFormatDateYmdHm(timestampMs: Long): String

expect fun platformFormatDateMdHm(timestampMs: Long): String

expect fun platformUrlEncode(text: String): String

expect class PlatformLock()

expect inline fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T

expect class PlatformAtomicLong(initialValue: Long = 0L) {
    fun getAndIncrement(): Long
    fun get(): Long
}

expect fun platformFormatHms(timestampMs: Long): String

expect fun platformFormatPattern(pattern: String, vararg args: Any?): String

expect fun platformFormatIntGrouped(value: Long): String

expect fun platformFormatDecimal(value: Double, decimals: Int = 1): String

expect fun platformGzipCompress(bytes: ByteArray): ByteArray

expect fun platformGzipDecompress(bytes: ByteArray): ByteArray

expect fun platformBase64Encode(bytes: ByteArray, noWrap: Boolean = true): String

expect fun platformBase64Decode(text: String): ByteArray

expect fun platformSha256Hex(text: String): String

expect fun platformCopyToClipboard(label: String, text: String)

expect fun platformOpenExternalUrl(url: String)

expect fun platformPlayHaptic(patternKey: String)

expect suspend fun platformHttpPostText(
    url: String,
    body: String,
    userAgent: String = "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
): Result<Pair<Int, String>>

expect suspend fun platformHttpGetText(
    url: String,
    userAgent: String = "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}"
): Result<Pair<Int, String>>

expect fun provideRoundedAppFontFamily(): FontFamily

expect fun provideDisplayLatinFontFamily(): FontFamily

fun String.fmt(vararg args: Any?): String = platformFormatPattern(this, *args)

fun Int.formatGrouped(): String = platformFormatIntGrouped(this.toLong())

fun Long.formatGrouped(): String = platformFormatIntGrouped(this)

fun Float.formatDecimal(decimals: Int = 1): String = platformFormatDecimal(this.toDouble(), decimals)

fun Double.formatDecimal(decimals: Int = 1): String = platformFormatDecimal(this, decimals)

/** A file of `data-patch/` as it was when this version of the app was built, or null. */
expect fun platformBundledData(path: String): String?
