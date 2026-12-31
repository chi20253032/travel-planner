package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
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

/**
 * In-app updater backed by GitHub Releases API + SHA-256 verification.
 * - Automatically defers to Obtainium when installed to prevent update/installer conflicts.
 * - When Obtainium is NOT installed, checks GitHub Releases automatically even without Shizuku,
 *   and installs them itself: the phone asks once, or not at all when Shizuku is connected.
 */
object AppUpdateManager {
    const val REPO_OWNER = "chi20253032"
    const val REPO_NAME = "travel-planner"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private val OBTAINIUM_PACKAGES = listOf("dev.imranr.obtainium", "dev.imranr.obtainium.fdroid")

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

    private val _obtainiumStatus = MutableStateFlow(ObtainiumStatus())
    val obtainiumStatus: StateFlow<ObtainiumStatus> = _obtainiumStatus.asStateFlow()

    @Volatile
    private var hasAutoCheckedThisSession = false

    fun evaluateAutoUpdatePolicy(
        obtainiumInstalled: Boolean,
        autoCheckPref: Boolean,
        forceManual: Boolean
    ): AutoUpdateDecision = when {
        obtainiumInstalled && !forceManual -> AutoUpdateDecision.SKIP_MANAGED_BY_OBTAINIUM
        !autoCheckPref && !forceManual -> AutoUpdateDecision.SKIP_PREF_DISABLED
        else -> AutoUpdateDecision.RUN_AUTO_CHECK
    }

    fun detectObtainium(context: Context): ObtainiumStatus {
        val pm = context.packageManager
        val installedPkg = OBTAINIUM_PACKAGES.firstOrNull { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            }.isSuccess
        }
        val installerPkg = runCatching {
            val src = pm.getInstallSourceInfo(context.packageName)
            src.installingPackageName ?: src.initiatingPackageName
        }.getOrNull()
        val status = ObtainiumStatus(
            isInstalled = installedPkg != null,
            packageName = installedPkg,
            isInstallerSource = installerPkg != null && installerPkg in OBTAINIUM_PACKAGES
        )
        _obtainiumStatus.value = status
        return status
    }

    fun openObtainiumApp(context: Context): Boolean {
        val status = detectObtainium(context)
        val pkg = status.packageName ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun syncLockState(context: Context, language: AppLanguage = AppLanguage.SYSTEM) {
        ShizukuManager.refreshStatus(context, language)
        val obtainium = detectObtainium(context)
        val current = _updateState.value
        val isActiveFlow = current is AppUpdateUiState.Checking ||
            current is AppUpdateUiState.UpdateAvailable ||
            current is AppUpdateUiState.UpToDate ||
            current is AppUpdateUiState.Downloading ||
            current is AppUpdateUiState.Verifying ||
            current is AppUpdateUiState.InstallingViaShizuku ||
            current is AppUpdateUiState.AskingToInstall ||
            current is AppUpdateUiState.Installed ||
            (current as? AppUpdateUiState.Error)?.release != null
        if (obtainium.isInstalled) {
            if (!isActiveFlow) {
                _updateState.value = AppUpdateUiState.ManagedByObtainium(
                    packageName = obtainium.packageName ?: OBTAINIUM_PACKAGES.first(),
                    isInstallerSource = obtainium.isInstallerSource
                )
            }
        } else if (current is AppUpdateUiState.ManagedByObtainium || current is AppUpdateUiState.LockedRequiresShizuku) {
            _updateState.value = AppUpdateUiState.Idle
        }
    }

    suspend fun maybeAutoCheckForUpdates(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): AppUpdateUiState? {
        val obtainium = detectObtainium(context)
        val decision = evaluateAutoUpdatePolicy(
            obtainiumInstalled = obtainium.isInstalled,
            autoCheckPref = true,
            forceManual = false
        )
        if (decision == AutoUpdateDecision.SKIP_MANAGED_BY_OBTAINIUM) {
            val managed = AppUpdateUiState.ManagedByObtainium(
                packageName = obtainium.packageName ?: OBTAINIUM_PACKAGES.first(),
                isInstallerSource = obtainium.isInstallerSource
            )
            _updateState.value = managed
            return managed
        }
        if (hasAutoCheckedThisSession) return null
        val result = checkForUpdates(context, language, forceIgnoreObtainium = false)
        if (result !is AppUpdateUiState.Error) {
            hasAutoCheckedThisSession = true
        }
        return result
    }

    suspend fun checkForUpdates(
        context: Context,
        language: AppLanguage = AppLanguage.JA,
        forceIgnoreObtainium: Boolean = false
    ): AppUpdateUiState = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val obtainium = detectObtainium(context)
        val decision = evaluateAutoUpdatePolicy(
            obtainiumInstalled = obtainium.isInstalled,
            autoCheckPref = true,
            forceManual = forceIgnoreObtainium
        )
        if (decision == AutoUpdateDecision.SKIP_MANAGED_BY_OBTAINIUM) {
            val managed = AppUpdateUiState.ManagedByObtainium(
                packageName = obtainium.packageName ?: OBTAINIUM_PACKAGES.first(),
                isInstallerSource = obtainium.isInstallerSource
            )
            _updateState.value = managed
            return@withContext managed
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
                resp.body.string()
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

    /** Fetches [release] and installs it: silently where Shizuku is connected, otherwise the phone asks once. */
    suspend fun downloadAndInstall(
        context: Context,
        release: GitHubReleaseInfo,
        language: AppLanguage = AppLanguage.JA
    ): AppUpdateUiState = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        var targetApk: File? = null
        try {
            targetApk = downloadChecked(context, release, language)
            _updateState.value = AppUpdateUiState.InstallingViaShizuku(release)
            val silent = if (ShizukuManager.refreshStatus(context, language) is ShizukuConnectionState.Connected) {
                ShizukuManager.installApkPrivileged(
                    context = context,
                    apkFile = targetApk,
                    expectedPackageName = context.packageName,
                    language = language
                ).getOrNull()
            } else null
            if (silent != null) {
                _updateState.value = AppUpdateUiState.Installed(release, silent)
            } else {
                // The answer of the phone comes to InstallResultReceiver and from there to the functions below.
                pendingRelease = release
                PackageInstall.start(context, targetApk)
            }
            _updateState.value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: strings.services.toastUpdateErrorFmt.format(e.javaClass.simpleName)
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "In-app update failed: $msg")
            AppUpdateUiState.Error(msg, release).also { _updateState.value = it }
        } finally {
            targetApk?.let { runCatching { it.delete() } }
        }
    }

    @Volatile
    private var pendingRelease: GitHubReleaseInfo? = null

    /** The phone wants to ask first; [question] is its own screen. */
    internal fun onInstallQuestion(context: Context, question: Intent) {
        val release = pendingRelease ?: return
        installQuestion = question
        _updateState.value = AppUpdateUiState.AskingToInstall(release)
        askAgain(context)
    }

    @Volatile
    private var installQuestion: Intent? = null

    /** Shows the question of the phone once more; false when there is none to show. */
    fun askAgain(context: Context): Boolean {
        val question = installQuestion ?: return false
        return runCatching {
            context.startActivity(Intent(question).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    internal fun onInstallEnded(result: PackageInstall.Result) {
        val release = pendingRelease ?: return
        installQuestion = null
        _updateState.value = when (result) {
            PackageInstall.Result.DONE -> AppUpdateUiState.Installed(release, "")
            // Saying no is not a failure: the offer stays.
            PackageInstall.Result.DECLINED -> AppUpdateUiState.UpdateAvailable(BuildConfig.VERSION_NAME, release)
            else -> AppUpdateUiState.Error(result.words, release)
        }
    }

    /** The APK of [release], complete, unchanged and signed by the same hand as this app. */
    private fun downloadChecked(context: Context, release: GitHubReleaseInfo, language: AppLanguage): File {
        val strings = AppLocalization.stringsFor(language)
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }
        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetApk = File(updatesDir, "travel-planner-$safeTag.apk")
        try {
            if (release.apkSizeBytes > 0L) {
                val availBytes = runCatching { StatFs(updatesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
                // Once here, once with the installer, once installed.
                val neededBytes = release.apkSizeBytes * 3 + (20L * 1024L * 1024L)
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

            val sha256Url = release.sha256DownloadUrl
            if (!sha256Url.isNullOrBlank()) {
                val expectedHash = extractSha256Hex(fetchSmallText(sha256Url))
                if (expectedHash != null) {
                    val actualHash = computeSha256Hex(targetApk)
                    if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                        throw IllegalStateException(strings.extra.apkSha256MismatchErr)
                    }
                    AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "APK SHA-256 OK: ${actualHash.take(16)}...")
                }
            }

            val archiveInfo = context.packageManager.getPackageArchiveInfo(
                targetApk.absolutePath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
            if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
                throw IllegalStateException(
                    "${strings.extra.apkNoMatchingAssetErr} (${archiveInfo?.packageName ?: strings.services.updateUnknownSize})"
                )
            }
            val theirs = signers(archiveInfo)
            val mine = signers(
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            )
            if (theirs.isNotEmpty() && mine.isNotEmpty() && theirs.none { it in mine }) {
                throw IllegalStateException(PackageInstall.Result.OTHER_SIGNER.words)
            }
            return targetApk
        } catch (e: Exception) {
            runCatching { targetApk.delete() }
            throw e
        }
    }

    private fun signers(info: PackageInfo): Set<String> =
        info.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
            .orEmpty().map { it.toCharsString() }.toSet()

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
            if (!resp.isSuccessful) "" else resp.body.string()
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
            val body = resp.body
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
