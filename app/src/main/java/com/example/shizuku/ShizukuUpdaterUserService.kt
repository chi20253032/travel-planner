package com.example.shizuku

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.annotation.Keep
import com.example.domain.TripModeEngine
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService running in ADB shell (UID 2000) or Root (UID 0) context.
 * All privileged actions strictly validate inputs against fixed allowlists to prevent shell injection.
 */
@Keep
class ShizukuUpdaterUserService : IShizukuUpdaterService.Stub {

    @Suppress("unused")
    constructor() : super()

    @Suppress("unused")
    constructor(@Suppress("UNUSED_PARAMETER") context: Context?) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun getServiceUid(): Int = Process.myUid()

    override fun installApkFromFd(
        apkFd: ParcelFileDescriptor?,
        apkSizeBytes: Long,
        expectedPackageName: String?
    ): String {
        if (apkFd == null) {
            return "ERR:Invalid APK file descriptor"
        }
        if (apkSizeBytes <= 1024L || apkSizeBytes > MAX_APK_SIZE_BYTES) {
            runCatching { apkFd.close() }
            return "ERR:APK size out of allowed range ($apkSizeBytes bytes)"
        }
        val safePkg = expectedPackageName?.trim().orEmpty()
        if (safePkg.isEmpty() || !PACKAGE_NAME_REGEX.matches(safePkg)) {
            runCatching { apkFd.close() }
            return "ERR:Invalid target package name"
        }

        var process: java.lang.Process? = null
        return try {
            process = ProcessBuilder(
                "cmd",
                "package",
                "install",
                "-r",
                "-i",
                "com.android.shell",
                "-S",
                apkSizeBytes.toString()
            )
                .redirectErrorStream(true)
                .start()

            var writeError: IOException? = null
            var totalCopied = 0L
            ParcelFileDescriptor.AutoCloseInputStream(apkFd).use { input ->
                try {
                    process.outputStream.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            totalCopied += read
                        }
                        output.flush()
                    }
                } catch (ioe: IOException) {
                    // Capture broken pipe without hiding PackageManager's actual stdout/stderr message
                    writeError = ioe
                }
            }

            val outputText = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText().trim()
            }
            val finished = process.waitFor(120, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "ERR:Package installation timed out"
            }
            val exitCode = process.exitValue()
            if (exitCode == 0 && outputText.contains("Success", ignoreCase = true) && totalCopied == apkSizeBytes) {
                "OK:Installed with Shizuku privilege (UID ${Process.myUid()}) ($outputText)"
            } else if (outputText.isNotBlank()) {
                "ERR:Install failed (exit=$exitCode): $outputText"
            } else if (writeError != null) {
                "ERR:Disconnected during APK stream (${writeError.localizedMessage ?: "Broken pipe"})"
            } else if (totalCopied != apkSizeBytes) {
                "ERR:Transferred APK byte count mismatch (expected=$apkSizeBytes, actual=$totalCopied)"
            } else {
                "ERR:Install failed (exit=$exitCode): Unknown error"
            }
        } catch (e: Exception) {
            "ERR:Exception during Shizuku install: ${e.localizedMessage ?: e.javaClass.simpleName}"
        } finally {
            runCatching { apkFd.close() }
            runCatching { process?.destroy() }
        }
    }

    override fun grantAppPermissions(
        targetPackageName: String?,
        permissions: Array<out String>?
    ): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val requested = permissions?.filterNotNull().orEmpty()
        if (requested.isEmpty()) {
            return "ERR:No permissions specified to grant"
        }

        var grantedCount = 0
        val failed = mutableListOf<String>()
        for (rawPerm in requested) {
            val perm = rawPerm.trim()
            if (perm !in ALLOWED_RUNTIME_PERMISSIONS) {
                failed.add("$perm(not allowed)")
                continue
            }
            val (code, out) = runCommand(listOf("pm", "grant", safePkg, perm), timeoutSeconds = 15L)
            if (code == 0) {
                grantedCount++
            } else {
                val shortPerm = perm.substringAfterLast('.')
                failed.add("$shortPerm(${out.ifBlank { "exit=$code" }})")
            }
        }

        return if (failed.isEmpty()) {
            "OK:Granted $grantedCount permission(s) via Shizuku (UID ${Process.myUid()})"
        } else if (grantedCount > 0) {
            "OK:Granted $grantedCount permission(s) / skipped: ${failed.joinToString(", ")}"
        } else {
            "ERR:Permission grant failed: ${failed.joinToString(", ")}"
        }
    }

    override fun setBatteryWhitelist(targetPackageName: String?, allowWhitelist: Boolean): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val arg = if (allowWhitelist) "+$safePkg" else "-$safePkg"
        val (code, out) = runCommand(listOf("dumpsys", "deviceidle", "whitelist", arg), timeoutSeconds = 15L)
        return if (code == 0) {
            val action = if (allowWhitelist) "Added to battery optimization whitelist" else "Removed from battery optimization whitelist"
            "OK:$action (${out.ifBlank { "UID ${Process.myUid()}" }})"
        } else {
            "ERR:Battery whitelist update failed (exit=$code): ${out.ifBlank { "Unknown error" }}"
        }
    }

    override fun compileSpeedProfile(targetPackageName: String?): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val (code, out) = runCommand(
            listOf("cmd", "package", "compile", "-m", "speed-profile", "-f", safePkg),
            timeoutSeconds = 90L
        )
        return if (code == 0 && !out.contains("Error", ignoreCase = true)) {
            "OK:AOT speed-profile compilation completed (${out.ifBlank { "Success" }})"
        } else {
            "ERR:AOT optimization failed (exit=$code): ${out.ifBlank { "Unknown error" }}"
        }
    }

    override fun compileEverything(targetPackageName: String?): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val (code, out) = runCommand(listOf("cmd", "package", "compile", "-m", "speed", "-f", safePkg), timeoutSeconds = 300L)
        val status = compiledStatus(safePkg)
        return if (code == 0 && (status == "speed" || status == "everything")) "OK:$status"
        else "ERR:Compilation not confirmed (exit=$code, status=$status): ${out.ifBlank { "no message" }}"
    }

    override fun getCompiledStatus(targetPackageName: String?): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        return "OK:${compiledStatus(safePkg)}"
    }

    private fun compiledStatus(safePkg: String): String {
        val (_, out) = runCommand(listOf("dumpsys", "package", safePkg), timeoutSeconds = 12L)
        return Regex("\\[status=([^\\]]+)]").find(out)?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "unknown" }
    }

    override fun getPrivilegedDiagnostics(targetPackageName: String?): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val uid = Process.myUid()
        val (_, selinuxOut) = runCommand(listOf("getenforce"), timeoutSeconds = 5L)
        val selinux = selinuxOut.lines().firstOrNull()?.trim().orEmpty().ifBlank { "unknown" }

        val (_, idleOut) = runCommand(listOf("dumpsys", "deviceidle", "whitelist"), timeoutSeconds = 10L)
        val batteryWhitelisted = idleOut.lines().any { line ->
            line.contains(",$safePkg,", ignoreCase = false) || line.endsWith(",$safePkg")
        }

        val (_, pkgOut) = runCommand(listOf("dumpsys", "package", safePkg), timeoutSeconds = 12L)
        val installer = pkgOut.lines()
            .firstOrNull { it.trim().startsWith("installerPackageName=") }
            ?.substringAfter("installerPackageName=")
            ?.trim()
            .orEmpty()
            .ifBlank { "unrecorded" }

        val dexFilter = Regex("\\[status=([^\\]]+)]").find(pkgOut)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()
            .ifBlank { "unknown" }

        val (bucketCode, bucketOut) = runCommand(listOf("am", "get-standby-bucket", safePkg), timeoutSeconds = 5L)
        val standbyBucket = if (bucketCode == 0) {
            bucketOut.lines().firstOrNull()?.trim().orEmpty().ifBlank { "unknown" }
        } else {
            "unknown"
        }

        return "OK:uid=$uid|selinux=$selinux|battery_whitelisted=$batteryWhitelisted|installer=$installer|dex_status=$dexFilter|standby_bucket=$standbyBucket"
    }

    override fun setAppStandbyBucketActive(targetPackageName: String?): String {
        val safePkg = validatePackageName(targetPackageName)
            ?: return "ERR:Invalid target package name"
        val (code, out) = runCommand(listOf("am", "set-standby-bucket", safePkg, "active"), timeoutSeconds = 10L)
        return if (code == 0) {
            "OK:App Standby Bucket set to ACTIVE (UID ${Process.myUid()})"
        } else {
            "ERR:Failed to set standby bucket (exit=$code): ${out.ifBlank { "Unknown error" }}"
        }
    }

    override fun trimSystemCachesForUpdate(): String {
        val (code, out) = runCommand(listOf("pm", "trim-caches", "512M"), timeoutSeconds = 20L)
        return if (code == 0) {
            "OK:Reclaimable OS caches trimmed (512M target, UID ${Process.myUid()})"
        } else {
            "ERR:Cache trim failed (exit=$code): ${out.ifBlank { "Unknown error" }}"
        }
    }

    override fun captureSystemTripSnapshot(): String {
        val keys = listOf(
            "system" to "screen_off_timeout",
            "system" to "screen_brightness",
            "system" to "screen_brightness_mode",
            "global" to "window_animation_scale",
            "global" to "transition_animation_scale",
            "global" to "animator_duration_scale",
            "global" to "low_power",
            "secure" to "location_mode",
            "global" to "zen_mode",
            "system" to "font_scale",
            "secure" to THEME_OVERLAY_KEY
        )
        val entries = mutableListOf<String>()
        var uiReadable = true
        for ((ns, key) in keys) {
            val (code, out) = runCommand(listOf("settings", "get", ns, key), timeoutSeconds = 5L)
            if (code == 0) {
                val cleaned = out.lines().firstOrNull()?.trim().orEmpty()
                if (cleaned.isNotEmpty() && !cleaned.equals("null", ignoreCase = true)) {
                    entries.add("$key=$cleaned")
                }
            } else if (key == "font_scale" || key == THEME_OVERLAY_KEY) {
                uiReadable = false
            }
        }
        val (nightCode, nightOut) = runCommand(listOf("cmd", "uimode", "night"), timeoutSeconds = 5L)
        val night = nightOut.lines().firstOrNull().orEmpty().substringAfter("Night mode:", "").trim()
        if (nightCode == 0 && night.isNotEmpty()) entries.add("night=$night")
        if (uiReadable) entries.add("ui_captured=1")
        return if (entries.isNotEmpty()) {
            "OK:${entries.joinToString("|")}"
        } else {
            "ERR:Could not read device settings snapshot"
        }
    }

    override fun applySystemSettingsBatch(specs: Array<out String>?): String {
        val requested = specs?.filterNotNull().orEmpty()
        if (requested.isEmpty()) {
            return "ERR:No settings specified"
        }
        if (requested.size > MAX_BATCH_SETTINGS) {
            return "ERR:Too many settings in batch (${requested.size})"
        }
        var applied = 0
        val failed = mutableListOf<String>()
        for (rawSpec in requested) {
            val parsed = parseAllowlistedSpec(rawSpec)
            if (parsed == null) {
                failed.add("rejected(${rawSpec.take(40)})")
                continue
            }
            val (ns, key, value) = parsed
            val command = when {
                ns == "uimode" -> listOf("cmd", "uimode", "night", value)
                value == TripModeEngine.UNSET_VALUE -> listOf("settings", "delete", ns, key)
                else -> listOf("settings", "put", ns, key, value)
            }
            val (code, out) = runCommand(command, timeoutSeconds = 6L)
            if (code == 0) {
                applied++
            } else {
                failed.add("$key(${out.lines().firstOrNull().orEmpty().ifBlank { "exit=$code" }})")
            }
        }
        return if (applied > 0 && failed.isEmpty()) {
            "OK:Applied $applied setting(s) via Shizuku (UID ${Process.myUid()})"
        } else if (applied > 0) {
            "OK:Applied $applied / skipped: ${failed.joinToString(", ")}"
        } else {
            "ERR:Failed to apply settings: ${failed.joinToString(", ")}"
        }
    }

    override fun setDndMode(mode: String?): String {
        val safeMode = mode?.trim()?.lowercase().orEmpty()
        if (safeMode !in ALLOWED_DND_MODES) {
            return "ERR:Disallowed DND mode"
        }
        val (code, out) = runCommand(listOf("cmd", "notification", "set_dnd", safeMode), timeoutSeconds = 8L)
        return if (code == 0) {
            "OK:DND=$safeMode"
        } else {
            "ERR:DND change failed (exit=$code): ${out.lines().firstOrNull().orEmpty().ifBlank { "Unsupported" }}"
        }
    }

    override fun getSystemTripStatus(): String {
        val uid = Process.myUid()
        val (_, batteryOut) = runCommand(listOf("dumpsys", "battery"), timeoutSeconds = 6L)
        val batteryLines = batteryOut.lines()
        val batteryPct = batteryLines
            .firstOrNull { it.trim().startsWith("level:") }
            ?.substringAfter("level:")
            ?.trim()
            ?.toIntOrNull() ?: -1
        val charging = batteryLines.any { line ->
            val t = line.trim()
            (t.startsWith("AC powered:") || t.startsWith("USB powered:") || t.startsWith("Wireless powered:")) &&
                t.endsWith("true", ignoreCase = true)
        }

        val (_, dfOut) = runCommand(listOf("df", "-k", "/data"), timeoutSeconds = 6L)
        val freeMb = dfOut.lines().drop(1).firstOrNull()
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.getOrNull(3)
            ?.toLongOrNull()
            ?.div(1024L) ?: -1L

        val readSetting = { ns: String, key: String ->
            val (code, out) = runCommand(listOf("settings", "get", ns, key), timeoutSeconds = 4L)
            if (code == 0) out.lines().firstOrNull()?.trim().orEmpty().ifBlank { "null" } else "null"
        }

        val timeout = readSetting("system", "screen_off_timeout")
        val brightness = readSetting("system", "screen_brightness")
        val brightnessMode = readSetting("system", "screen_brightness_mode")
        val winScale = readSetting("global", "window_animation_scale")
        val lowPower = readSetting("global", "low_power")
        val zenMode = readSetting("global", "zen_mode")
        val locMode = readSetting("secure", "location_mode")

        return "OK:uid=$uid|battery_pct=$batteryPct|charging=$charging|free_mb=$freeMb|screen_off_timeout=$timeout|screen_brightness=$brightness|screen_brightness_mode=$brightnessMode|window_animation_scale=$winScale|low_power=$lowPower|zen_mode=$zenMode|location_mode=$locMode"
    }

    private fun parseAllowlistedSpec(encoded: String): Triple<String, String, String>? {
        val colonIdx = encoded.indexOf(':')
        val eqIdx = encoded.indexOf('=')
        if (colonIdx <= 0 || eqIdx <= colonIdx + 1 || eqIdx >= encoded.lastIndex) return null
        val ns = encoded.substring(0, colonIdx).trim().lowercase()
        val key = encoded.substring(colonIdx + 1, eqIdx).trim().lowercase()
        val value = encoded.substring(eqIdx + 1).trim()
        if (value.isEmpty() || value.equals("null", ignoreCase = true)) return null
        val valid = when (ns) {
            "system" -> when (key) {
                "screen_off_timeout" -> value.toIntOrNull()?.let { it in 15_000..1_800_000 } == true
                "screen_brightness" -> value.toIntOrNull()?.let { it in 1..255 } == true
                "screen_brightness_mode" -> value == "0" || value == "1"
                "font_scale" -> TripModeEngine.validateSystemSetting(ns, key, value)
                else -> false
            }
            "global" -> when (key) {
                "window_animation_scale",
                "transition_animation_scale",
                "animator_duration_scale" -> value.toFloatOrNull()?.let { !it.isNaN() && !it.isInfinite() && it in 0.0f..2.0f } == true
                "low_power" -> value == "0" || value == "1"
                else -> false
            }
            "uimode" -> TripModeEngine.validateSystemSetting(ns, key, value)
            "secure" -> when (key) {
                THEME_OVERLAY_KEY -> TripModeEngine.validateSystemSetting(ns, key, value)
                "location_mode" -> value.toIntOrNull()?.let { it in 0..3 } == true
                else -> false
            }
            else -> false
        }
        return if (valid) Triple(ns, key, value) else null
    }

    private fun validatePackageName(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isNotEmpty() && PACKAGE_NAME_REGEX.matches(trimmed)) trimmed else null
    }

    private fun runCommand(command: List<String>, timeoutSeconds: Long): Pair<Int, String> {
        var process: java.lang.Process? = null
        return try {
            val started = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()
            process = started
            val outputBuilder = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(started.inputStream, Charsets.UTF_8)).use { reader ->
                        val buf = CharArray(2048)
                        while (outputBuilder.length < MAX_COMMAND_OUTPUT_CHARS) {
                            val n = reader.read(buf)
                            if (n <= 0) break
                            val remaining = MAX_COMMAND_OUTPUT_CHARS - outputBuilder.length
                            outputBuilder.append(buf, 0, minOf(n, remaining))
                        }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }

            val finished = started.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                started.destroyForcibly()
                readerThread.join(500L)
                -1 to "timeout (${timeoutSeconds}s)"
            } else {
                readerThread.join(1_000L)
                started.exitValue() to outputBuilder.toString().trim()
            }
        } catch (e: Exception) {
            -1 to (e.localizedMessage ?: e.javaClass.simpleName)
        } finally {
            runCatching { process?.destroy() }
        }
    }

    companion object {
        private const val MAX_APK_SIZE_BYTES = 250L * 1024L * 1024L
        private const val THEME_OVERLAY_KEY = TripModeEngine.THEME_OVERLAY_KEY
        private const val MAX_BATCH_SETTINGS = 16
        private const val MAX_COMMAND_OUTPUT_CHARS = 64 * 1024
        private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
        private val ALLOWED_DND_MODES = setOf("off", "priority", "alarms", "none")
        private val ALLOWED_RUNTIME_PERMISSIONS = setOf(
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_ADVERTISE"
        )
    }
}
