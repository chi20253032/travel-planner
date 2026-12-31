package com.example.desktop

import com.example.service.GitHubReleaseInfo
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

/** The installed Windows app replaces itself: it fetches the installer, checks it, starts it and makes room. */
object DesktopUpdater {
    private const val APP_EXE = "FamilyTravelPlanner.exe"

    fun isInstalledIn(dir: Path): Boolean = Files.isRegularFile(dir.resolve(APP_EXE)) && Files.isDirectory(dir.resolve("app"))

    /** Not from a jar, and not where the family has no right to write. */
    fun canReplaceItself(own: Path = DesktopInstallerOps.detectOwnAppImageDir()): Boolean =
        DesktopInstallerOps.isWindows() && isInstalledIn(own) && Files.isWritable(own)

    suspend fun fetchInstaller(release: GitHubReleaseInfo, into: Path, onProgress: (Long, Long) -> Unit): Path = withContext(Dispatchers.IO) {
        if (!release.apkFileName.endsWith(".exe", ignoreCase = true)) throw IOException("この版には、Windows用のファイルがありません")
        Files.createDirectories(into)
        val target = into.resolve("FamilyTravelPlanner-Setup.exe")
        val digest = MessageDigest.getInstance("SHA-256")
        open(release.apkDownloadUrl).let { conn ->
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
            var done = 0L
            var told = 0L
            conn.inputStream.use { input ->
                Files.newOutputStream(target).use { out ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        val now = System.nanoTime() / 1_000_000
                        if (now - told > 120) {
                            told = now
                            onProgress(done, total)
                        }
                    }
                }
            }
            onProgress(done, total)
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        val stated = release.sha256DownloadUrl?.let { url -> open(url).inputStream.use { it.readBytes().decodeToString() } }
            ?.let { Regex("\\b[a-fA-F0-9]{64}\\b").find(it)?.value?.lowercase() }
        // An installer runs with all the rights of the family: without its checksum it is not started.
        if (stated != actual) {
            Files.deleteIfExists(target)
            throw IOException("届いたファイルが壊れているようです。もう一度試してください")
        }
        target
    }

    fun installerCommand(installer: Path, own: Path): List<String> =
        listOf(installer.toAbsolutePath().toString(), "--update", "--install-dir", own.toAbsolutePath().toString())

    private fun open(url: String): HttpURLConnection {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("User-Agent", "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}")
        if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
        return conn
    }

    /** Windows lets nobody write to a program that runs; elsewhere this is never true. */
    fun isInUse(dir: Path): Boolean = listOf(APP_EXE, "app/app.jar", "runtime/bin/java.dll", "runtime/bin/server/jvm.dll")
        .map(dir::resolve).filter(Files::isRegularFile).any { file ->
            runCatching { FileChannel.open(file, StandardOpenOption.WRITE).close() }.isFailure
        }

    /** Waits for the app to close; false when it still runs after [limitMs]. */
    fun waitUntilClosed(dir: Path, limitMs: Long): Boolean {
        val end = System.nanoTime() + limitMs * 1_000_000
        while (isInUse(dir)) {
            if (System.nanoTime() > end) return false
            Thread.sleep(250)
        }
        return true
    }

    /** Parts of the version before that the new one does not have; only inside the folders of the app itself. */
    fun removeLeftovers(source: Path, installed: Path) {
        for (part in listOf("app", "runtime")) {
            val root = installed.resolve(part)
            if (!Files.isDirectory(root) || !Files.isDirectory(source.resolve(part))) continue
            Files.walk(root).use { all ->
                all.filter { Files.isRegularFile(it) && !Files.exists(source.resolve(installed.relativize(it))) }.toList()
            }.forEach { runCatching { Files.deleteIfExists(it) } }
        }
    }

    fun launch(dir: Path) {
        val exe = dir.resolve(APP_EXE).toFile()
        if (exe.exists()) ProcessBuilder(exe.absolutePath).directory(exe.parentFile).start()
    }
}
