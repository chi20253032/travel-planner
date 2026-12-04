package com.example.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.StatFs
import com.example.BuildConfig
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256DownloadUrl: String?
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object LockedRequiresShizuku : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val currentVersion: String, val latestTag: String) : AppUpdateUiState
    data class UpdateAvailable(val currentVersion: String, val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Downloading(val release: GitHubReleaseInfo, val progress: Float, val downloadedBytes: Long) : AppUpdateUiState
    data class Verifying(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class InstallingViaShizuku(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Installed(val release: GitHubReleaseInfo, val detail: String) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

object AppVersionComparator {
    private val NON_NUMERIC_PREFIX = Regex("^[vV]+")

    fun normalizeVersion(raw: String): String =
        raw.trim().replace(NON_NUMERIC_PREFIX, "").substringBefore('-').substringBefore('+')

    fun compare(versionA: String, versionB: String): Int {
        val partsA = normalizeVersion(versionA).split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = normalizeVersion(versionB).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val a = partsA.getOrElse(i) { 0 }
            val b = partsB.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun isNewer(remoteVersionOrTag: String, currentVersion: String): Boolean =
        compare(remoteVersionOrTag, currentVersion) > 0
}

/**
 * In-app updater backed by GitHub Releases API + SHA-256 verification.
 * Strictly gated so update check, download, and installation operate ONLY when Shizuku is connected.
 */
object AppUpdateManager {
    const val REPO_OWNER = "chi20253032"
    const val REPO_NAME = "travel-planner"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    @Volatile
    private var hasAutoCheckedThisSession = false

    fun syncLockState(context: Context, language: AppLanguage = AppLanguage.SYSTEM) {
        val shizukuState = ShizukuManager.refreshStatus(context, language)
        if (shizukuState !is ShizukuConnectionState.Connected) {
            _updateState.value = AppUpdateUiState.LockedRequiresShizuku
        } else if (_updateState.value is AppUpdateUiState.LockedRequiresShizuku) {
            _updateState.value = AppUpdateUiState.Idle
        }
    }

    suspend fun maybeAutoCheckForUpdates(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): AppUpdateUiState? {
        if (hasAutoCheckedThisSession) return null
        val shizuku = ShizukuManager.refreshStatus(context, language)
        if (shizuku !is ShizukuConnectionState.Connected) return null
        hasAutoCheckedThisSession = true
        return checkForUpdates(context, language)
    }

    suspend fun checkForUpdates(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): AppUpdateUiState = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val shizuku = ShizukuManager.refreshStatus(context, language)
        if (shizuku !is ShizukuConnectionState.Connected) {
            _updateState.value = AppUpdateUiState.LockedRequiresShizuku
            return@withContext AppUpdateUiState.LockedRequiresShizuku
        }

        _updateState.value = AppUpdateUiState.Checking
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FamilyTravelPlanner/${BuildConfig.VERSION_NAME}")
                .build()

            val body = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException(strings.extra.apkDownloadFailFmt.format(resp.code))
                }
                resp.body?.string().orEmpty()
            }

            val release = parseGitHubReleaseJson(body)
                ?: throw IllegalStateException(strings.extra.apkNoMatchingAssetErr)

            val currentVer = BuildConfig.VERSION_NAME
            val resultState = if (AppVersionComparator.isNewer(release.tagName, currentVer)) {
                AppDiagnosticsLog.info(
                    DiagnosticCategory.SYSTEM,
                    "Update available: v$currentVer -> ${release.tagName} (${release.apkFileName})"
                )
                AppUpdateUiState.UpdateAvailable(currentVersion = currentVer, release = release)
            } else {
                AppDiagnosticsLog.info(
                    DiagnosticCategory.SYSTEM,
                    "Up to date: v$currentVer / latest ${release.tagName}"
                )
                AppUpdateUiState.UpToDate(currentVersion = currentVer, latestTag = release.tagName)
            }
            _updateState.value = resultState
            resultState
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: strings.services.toastUpdateErrorFmt.format("API")
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Update check error: $msg")
            val errState = AppUpdateUiState.Error(msg)
            _updateState.value = errState
            errState
        }
    }

    suspend fun downloadAndInstallViaShizuku(
        context: Context,
        release: GitHubReleaseInfo,
        language: AppLanguage = AppLanguage.JA
    ): AppUpdateUiState = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val shizuku = ShizukuManager.refreshStatus(context, language)
        if (shizuku !is ShizukuConnectionState.Connected) {
            _updateState.value = AppUpdateUiState.LockedRequiresShizuku
            return@withContext AppUpdateUiState.LockedRequiresShizuku
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetApk = File(updatesDir, "travel-planner-$safeTag.apk")

        try {
            if (release.apkSizeBytes > 0L) {
                val availBytes = runCatching { StatFs(updatesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
                val neededBytes = release.apkSizeBytes + (20L * 1024L * 1024L)
                if (availBytes < neededBytes) {
                    val reqMb = (neededBytes / (1024L * 1024L)).coerceAtLeast(1L)
                    val freeMb = (availBytes / (1024L * 1024L)).coerceAtLeast(0L)
                    throw IllegalStateException(
                        V61Translations.apkInsufficientStorageFmt(language).format(reqMb, freeMb)
                    )
                }
            }
            _updateState.value = AppUpdateUiState.Downloading(release, progress = 0f, downloadedBytes = 0L)
            downloadFileWithProgress(
                url = release.apkDownloadUrl,
                destination = targetApk,
                expectedSize = release.apkSizeBytes,
                language = language
            ) { downloaded, total ->
                val ratio = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _updateState.value = AppUpdateUiState.Downloading(release, ratio, downloaded)
            }

            _updateState.value = AppUpdateUiState.Verifying(release)

            if (!release.sha256DownloadUrl.isNullOrBlank()) {
                val shaText = fetchSmallText(release.sha256DownloadUrl)
                val expectedHash = extractSha256Hex(shaText)
                if (expectedHash != null) {
                    val actualHash = computeSha256Hex(targetApk)
                    if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                        runCatching { targetApk.delete() }
                        throw IllegalStateException(strings.extra.apkSha256MismatchErr)
                    }
                    AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "APK SHA-256 OK: ${actualHash.take(16)}...")
                }
            }

            val archiveInfo = context.packageManager.getPackageArchiveInfo(
                targetApk.absolutePath,
                PackageManager.PackageInfoFlags.of(0)
            )
            if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
                runCatching { targetApk.delete() }
                throw IllegalStateException(
                    "${strings.extra.apkNoMatchingAssetErr} (${archiveInfo?.packageName ?: strings.services.updateUnknownSize})"
                )
            }

            _updateState.value = AppUpdateUiState.InstallingViaShizuku(release)
            val installResult = ShizukuManager.installApkPrivileged(
                context = context,
                apkFile = targetApk,
                expectedPackageName = context.packageName,
                language = language
            )
            val finalState = installResult.fold(
                onSuccess = { detail -> AppUpdateUiState.Installed(release, detail) },
                onFailure = { err ->
                    AppUpdateUiState.Error(err.message ?: strings.services.shizukuInstallFailFmt.format("Shizuku"))
                }
            )
            _updateState.value = finalState
            finalState
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: strings.services.toastUpdateErrorFmt.format("Exception")
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "In-app update failed: $msg")
            val errState = AppUpdateUiState.Error(msg)
            _updateState.value = errState
            errState
        } finally {
            runCatching { targetApk.delete() }
        }
    }

    private data class GhAssetDto(
        val name: String = "",
        @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
        val size: Long = 0L
    )

    private data class GhReleaseDto(
        @Json(name = "tag_name") val tagName: String = "",
        val name: String? = null,
        val body: String? = null,
        @Json(name = "html_url") val htmlUrl: String = "",
        @Json(name = "published_at") val publishedAt: String = "",
        val assets: List<GhAssetDto> = emptyList()
    )

    private val moshi: Moshi by lazy {
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    }

    internal fun parseGitHubReleaseJson(rawJson: String): GitHubReleaseInfo? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val dto = moshi.adapter(GhReleaseDto::class.java).fromJson(rawJson) ?: return null
            val tagName = dto.tagName.trim()
            if (tagName.isEmpty()) return null
            val releaseTitle = dto.name?.trim().orEmpty().ifBlank { tagName }
            val releaseNotes = dto.body?.trim().orEmpty()
            val htmlUrl = dto.htmlUrl.trim()
            val publishedAt = dto.publishedAt.trim()

            var apkUrl = ""
            var apkName = ""
            var apkSize = 0L
            var shaUrl: String? = null

            for (asset in dto.assets) {
                val name = asset.name.trim()
                val downloadUrl = asset.browserDownloadUrl.trim()
                val size = asset.size
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.startsWith("https://")) {
                    if (apkUrl.isEmpty() || name.equals("travel-planner.apk", ignoreCase = true)) {
                        apkUrl = downloadUrl
                        apkName = name
                        apkSize = size
                    }
                } else if (name.endsWith(".apk.sha256", ignoreCase = true) && downloadUrl.startsWith("https://")) {
                    shaUrl = downloadUrl
                }
            }
            if (apkUrl.isEmpty()) return null

            GitHubReleaseInfo(
                tagName = tagName,
                versionName = AppVersionComparator.normalizeVersion(tagName),
                releaseTitle = releaseTitle,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                sha256DownloadUrl = shaUrl
            )
        }.getOrNull()
    }

    internal fun extractSha256Hex(rawChecksumText: String): String? {
        val match = Regex("\\b([a-fA-F0-9]{64})\\b").find(rawChecksumText)
        return match?.groupValues?.getOrNull(1)?.lowercase()
    }

    internal fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatApkSizeLabel(sizeBytes: Long, language: AppLanguage = AppLanguage.JA): String {
        val strings = AppLocalization.stringsFor(language)
        if (sizeBytes <= 0L) return strings.services.updateUnknownSize
        val mb = sizeBytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) "%.1f MB".format(mb) else "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
    }

    private fun fetchSmallText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "FamilyTravelPlanner/${BuildConfig.VERSION_NAME}")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }

    private fun downloadFileWithProgress(
        url: String,
        destination: File,
        expectedSize: Long,
        language: AppLanguage = AppLanguage.JA,
        onProgress: (Long, Long) -> Unit
    ) {
        val strings = AppLocalization.stringsFor(language)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "FamilyTravelPlanner/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException(strings.extra.apkDownloadFailFmt.format(resp.code))
            }
            val body = resp.body ?: throw IllegalStateException(strings.extra.apkEmptyBodyErr)
            val total = body.contentLength().takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            var lastEmitMs = 0L
            body.byteStream().use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 120L) {
                            lastEmitMs = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, total)
        }
    }
}
