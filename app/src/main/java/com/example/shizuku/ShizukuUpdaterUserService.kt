package com.example.shizuku

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService running in ADB shell (UID 2000) or Root (UID 0) context.
 * Streams an already-verified APK over a read-only ParcelFileDescriptor into `cmd package install -r -S`,
 * avoiding both deprecated Shizuku.newProcess and SELinux issues with private app cache paths.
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
            return "ERR:APKファイルディスクリプタが無効です"
        }
        if (apkSizeBytes <= 1024L || apkSizeBytes > MAX_APK_SIZE_BYTES) {
            runCatching { apkFd.close() }
            return "ERR:APKサイズが許容範囲外です ($apkSizeBytes bytes)"
        }
        val safePkg = expectedPackageName?.trim().orEmpty()
        if (safePkg.isEmpty() || !PACKAGE_NAME_REGEX.matches(safePkg)) {
            runCatching { apkFd.close() }
            return "ERR:対象パッケージ名が不正です"
        }

        var process: java.lang.Process? = null
        return try {
            process = ProcessBuilder(
                "cmd",
                "package",
                "install",
                "-r",
                "-S",
                apkSizeBytes.toString()
            )
                .redirectErrorStream(true)
                .start()

            ParcelFileDescriptor.AutoCloseInputStream(apkFd).use { input ->
                process.outputStream.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var totalCopied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        totalCopied += read
                    }
                    output.flush()
                    if (totalCopied != apkSizeBytes) {
                        return "ERR:APK転送バイト数が一致しません (期待=$apkSizeBytes, 実際=$totalCopied)"
                    }
                }
            }

            val outputText = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8)).use { reader ->
                reader.readText().trim()
            }
            val finished = process.waitFor(120, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "ERR:パッケージインストールがタイムアウトしました"
            }
            val exitCode = process.exitValue()
            if (exitCode == 0 && outputText.contains("Success", ignoreCase = true)) {
                "OK:Shizuku権限(UID ${Process.myUid()})でインストール完了 ($outputText)"
            } else {
                "ERR:インストール失敗 (exit=$exitCode): ${outputText.ifBlank { "詳細不明" }}"
            }
        } catch (e: Exception) {
            "ERR:Shizukuインストール中に例外発生: ${e.localizedMessage ?: e.javaClass.simpleName}"
        } finally {
            runCatching { apkFd.close() }
            runCatching { process?.destroy() }
        }
    }

    companion object {
        private const val MAX_APK_SIZE_BYTES = 250L * 1024L * 1024L
        private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    }
}
