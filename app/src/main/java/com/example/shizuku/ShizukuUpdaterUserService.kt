package com.example.shizuku

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.annotation.Keep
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
                "ERR:Disconnected during APK stream (${writeError?.localizedMessage ?: "Broken pipe"})"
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

    private fun validatePackageName(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isNotEmpty() && PACKAGE_NAME_REGEX.matches(trimmed)) trimmed else null
    }

    private fun runCommand(command: List<String>, timeoutSeconds: Long): Pair<Int, String> {
        var process: java.lang.Process? = null
        return try {
            process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()
            val text = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText().trim()
            }
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                -1 to "timeout (${timeoutSeconds}s)"
            } else {
                process.exitValue() to text
            }
        } catch (e: Exception) {
            -1 to (e.localizedMessage ?: e.javaClass.simpleName)
        } finally {
            runCatching { process?.destroy() }
        }
    }

    companion object {
        private const val MAX_APK_SIZE_BYTES = 250L * 1024L * 1024L
        private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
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
