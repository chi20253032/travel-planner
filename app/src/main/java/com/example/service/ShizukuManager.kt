package com.example.service

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.shizuku.IShizukuUpdaterService
import com.example.shizuku.ShizukuUpdaterUserService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import java.io.File

sealed interface ShizukuConnectionState {
    data object NotInstalled : ShizukuConnectionState
    data object NotRunning : ShizukuConnectionState
    data class PermissionRequired(val shizukuVersion: Int) : ShizukuConnectionState
    data class Connected(
        val uid: Int,
        val shizukuVersion: Int,
        val privilegeLabel: String
    ) : ShizukuConnectionState
    data class Unsupported(val reason: String) : ShizukuConnectionState
}

data class ShizukuDiagnosticsSnapshot(
    val serviceUid: Int = -1,
    val selinuxMode: String = "未計測",
    val batteryWhitelisted: Boolean = false,
    val installerPackage: String = "未計測",
    val dexCompileStatus: String = "未計測",
    val standbyBucket: String = "unknown",
    val grantedPermissionsCount: Int = 0,
    val totalPermissionsCount: Int = 6,
    val updatedAtMs: Long = 0L
)

/**
 * Full Shizuku v13.1.5 Power Suite manager.
 * Provides mutex-serialized UserService execution for:
 * - Silent APK self-update (Shizuku-connected only)
 * - 1-tap runtime permission auto-grant (GPS, Notifications, Bluetooth)
 * - Doze battery optimization whitelist (keeps LAN Web Shiori & Live Updates alive)
 * - ART speed-profile AOT compilation
 * - Live privileged diagnostics snapshot
 */
object ShizukuManager {
    const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"
    const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"
    private const val REQUEST_CODE_PERMISSION = 5101
    private const val USER_SERVICE_TAG = "travel_planner_shizuku_updater"

    val MANAGED_RUNTIME_PERMISSIONS: List<String> = listOf(
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.BLUETOOTH_ADVERTISE
    )

    private val userServiceMutex = Mutex()

    private val _state = MutableStateFlow<ShizukuConnectionState>(ShizukuConnectionState.NotInstalled)
    val state: StateFlow<ShizukuConnectionState> = _state.asStateFlow()

    private val _diagnostics = MutableStateFlow<ShizukuDiagnosticsSnapshot?>(null)
    val diagnostics: StateFlow<ShizukuDiagnosticsSnapshot?> = _diagnostics.asStateFlow()

    private val _isToolBusy = MutableStateFlow(false)
    val isToolBusy: StateFlow<Boolean> = _isToolBusy.asStateFlow()

    @Volatile
    private var initialized = false
    @Volatile
    private var appContextRef: Context? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        appContextRef?.let { refreshStatus(it) }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        appContextRef?.let { refreshStatus(it) }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_PERMISSION) {
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "Shizuku権限リクエスト結果: ${if (grantResult == PackageManager.PERMISSION_GRANTED) "許可" else "拒否"}"
            )
            appContextRef?.let { refreshStatus(it) }
        }
    }

    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (!initialized) {
            initialized = true
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            }
        }
        refreshStatus(appCtx)
    }

    fun isConnected(): Boolean = _state.value is ShizukuConnectionState.Connected

    fun isShizukuAppInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(
                SHIZUKU_PACKAGE_NAME,
                PackageManager.PackageInfoFlags.of(0)
            )
            true
        }.getOrDefault(false)
    }

    fun countGrantedManagedPermissions(context: Context): Int {
        return MANAGED_RUNTIME_PERMISSIONS.count { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
    }

    fun refreshStatus(context: Context): ShizukuConnectionState {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val next: ShizukuConnectionState = runCatching {
            val installed = isShizukuAppInstalled(appCtx)
            val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
            if (!binderAlive) {
                if (installed) ShizukuConnectionState.NotRunning else ShizukuConnectionState.NotInstalled
            } else if (Shizuku.isPreV11()) {
                ShizukuConnectionState.Unsupported("Shizuku v11未満には非対応です。最新版へ更新してください。")
            } else {
                val version = runCatching { Shizuku.getVersion() }.getOrDefault(11)
                val granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    ShizukuConnectionState.PermissionRequired(shizukuVersion = version)
                } else {
                    val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)
                    val label = when (uid) {
                        0 -> "Root権限 (UID 0)"
                        2000 -> "ADB / ワイヤレスデバッグ (UID 2000)"
                        else -> "UID $uid"
                    }
                    ShizukuConnectionState.Connected(
                        uid = uid,
                        shizukuVersion = version,
                        privilegeLabel = label
                    )
                }
            }
        }.getOrElse { err ->
            ShizukuConnectionState.Unsupported(err.localizedMessage ?: "Shizuku状態を確認できません")
        }
        _state.value = next
        if (next !is ShizukuConnectionState.Connected) {
            _diagnostics.value = null
        } else {
            val existing = _diagnostics.value
            val grantedNow = countGrantedManagedPermissions(appCtx)
            val batteryNow = isIgnoringBatteryOptimizations(appCtx)
            if (existing != null) {
                _diagnostics.value = existing.copy(
                    grantedPermissionsCount = grantedNow,
                    batteryWhitelisted = batteryNow
                )
            }
        }
        return next
    }

    fun requestPermissionOrGuide(context: Context): String {
        val current = refreshStatus(context)
        return when (current) {
            is ShizukuConnectionState.Connected -> "Shizukuと連携済みです (${current.privilegeLabel})"
            is ShizukuConnectionState.PermissionRequired -> {
                runCatching {
                    if (Shizuku.shouldShowRequestPermissionRationale()) {
                        openShizukuApp(context)
                        "Shizukuアプリ内の「許可済みアプリ」から本アプリを許可してください"
                    } else {
                        Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
                        "Shizukuの権限許可ダイアログを表示しました"
                    }
                }.getOrElse { err ->
                    "Shizuku権限要求に失敗: ${err.localizedMessage ?: "不明なエラー"}"
                }
            }
            is ShizukuConnectionState.NotRunning -> {
                openShizukuApp(context)
                "Shizukuを起動してください（ワイヤレスデバッグ等で開始後に再確認）"
            }
            is ShizukuConnectionState.NotInstalled -> {
                openShizukuDownloadPage(context)
                "Shizukuが未導入です。公式ダウンロードページを開きました"
            }
            is ShizukuConnectionState.Unsupported -> current.reason
        }
    }

    fun openShizukuApp(context: Context): Boolean {
        return runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE_NAME)
                ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun openShizukuDownloadPage(context: Context) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Thread-safe, mutex-serialized execution helper for binding and unbinding ShizukuUpdaterUserService.
     */
    private suspend fun <T> withUserService(
        context: Context,
        timeoutMs: Long = 15_000L,
        block: (IShizukuUpdaterService, ShizukuConnectionState.Connected) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        userServiceMutex.withLock {
            val current = refreshStatus(context)
            if (current !is ShizukuConnectionState.Connected) {
                return@withLock Result.failure(
                    IllegalStateException("Shizukuが未連携のため特権コマンドを実行できません")
                )
            }

            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, ShizukuUpdaterUserService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("shizuku_updater")
                .tag(USER_SERVICE_TAG)
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)

            val connectedService = CompletableDeferred<IShizukuUpdaterService>()
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val iface = service?.let { IShizukuUpdaterService.Stub.asInterface(it) }
                    if (iface != null) {
                        connectedService.complete(iface)
                    } else {
                        connectedService.completeExceptionally(
                            IllegalStateException("Shizuku UserServiceのBinder取得に失敗しました")
                        )
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    if (!connectedService.isCompleted) {
                        connectedService.completeExceptionally(
                            IllegalStateException("Shizuku UserServiceが切断されました")
                        )
                    }
                }
            }

            try {
                Shizuku.bindUserService(args, connection)
                val service = withTimeout(timeoutMs) { connectedService.await() }
                Result.success(block(service, current))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Shizuku特権サービスの呼び出しに失敗しました"
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Shizuku実行エラー: $msg")
                Result.failure(IllegalStateException(msg, e))
            } finally {
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            }
        }
    }

    suspend fun installApkPrivileged(
        context: Context,
        apkFile: File,
        expectedPackageName: String = context.packageName
    ): Result<String> {
        if (!apkFile.exists() || apkFile.length() <= 1024L) {
            return Result.failure(IllegalArgumentException("ダウンロード済みAPKファイルが無効です"))
        }
        return withUserService(context) { service, current ->
            val uid = runCatching { service.serviceUid }.getOrDefault(current.uid)
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "Shizuku UserService接続完了 (UID=$uid) -> APKインストール開始 (${apkFile.length() / 1024}KB)"
            )
            ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                service.installApkFromFd(pfd, apkFile.length(), expectedPackageName)
            }
        }.fold(
            onSuccess = { raw ->
                if (raw.startsWith("OK:")) {
                    val clean = raw.removePrefix("OK:")
                    AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                    Result.success(clean)
                } else {
                    val translated = translateInstallFailure(raw.removePrefix("ERR:"))
                    AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, translated)
                    Result.failure(IllegalStateException(translated))
                }
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun grantAllAppPermissionsViaShizuku(context: Context): Result<String> {
        _isToolBusy.value = true
        return try {
            val missing = MANAGED_RUNTIME_PERMISSIONS.filter { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) {
                refreshLocalDiagnosticsOverlay(context)
                return Result.success("すべての主要権限 (${MANAGED_RUNTIME_PERMISSIONS.size}件) はすでに許可済みです")
            }
            withUserService(context) { service, _ ->
                service.grantAppPermissions(context.packageName, missing.toTypedArray())
            }.fold(
                onSuccess = { raw ->
                    refreshLocalDiagnosticsOverlay(context)
                    if (raw.startsWith("OK:")) {
                        val clean = raw.removePrefix("OK:")
                        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                        Result.success(clean)
                    } else {
                        val err = raw.removePrefix("ERR:")
                        AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                        Result.failure(IllegalStateException(err))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun setBatteryOptimizationWhitelistViaShizuku(
        context: Context,
        allowWhitelist: Boolean
    ): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context) { service, _ ->
                service.setBatteryWhitelist(context.packageName, allowWhitelist)
            }.fold(
                onSuccess = { raw ->
                    refreshLocalDiagnosticsOverlay(context)
                    if (raw.startsWith("OK:")) {
                        val clean = raw.removePrefix("OK:")
                        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                        Result.success(clean)
                    } else {
                        val err = raw.removePrefix("ERR:")
                        AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                        Result.failure(IllegalStateException(err))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun optimizeAppDexProfileViaShizuku(context: Context): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context, timeoutMs = 20_000L) { service, _ ->
                service.compileSpeedProfile(context.packageName)
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = raw.removePrefix("OK:")
                        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                        Result.success(clean)
                    } else {
                        val err = raw.removePrefix("ERR:")
                        AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                        Result.failure(IllegalStateException(err))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun fetchPrivilegedDiagnostics(context: Context): Result<ShizukuDiagnosticsSnapshot> {
        _isToolBusy.value = true
        return try {
            withUserService(context) { service, _ ->
                service.getPrivilegedDiagnostics(context.packageName)
            }.fold(
                onSuccess = { raw ->
                    val parsed = parseDiagnosticsPayload(
                        raw = raw,
                        grantedCount = countGrantedManagedPermissions(context),
                        totalCount = MANAGED_RUNTIME_PERMISSIONS.size,
                        localBatteryWhitelist = isIgnoringBatteryOptimizations(context)
                    )
                    if (parsed != null) {
                        _diagnostics.value = parsed
                        AppDiagnosticsLog.info(
                            DiagnosticCategory.SYSTEM,
                            "Shizuku実機診断完了 (UID=${parsed.serviceUid}, 省電力除外=${parsed.batteryWhitelisted}, DEX=${parsed.dexCompileStatus})"
                        )
                        Result.success(parsed)
                    } else {
                        Result.failure(IllegalStateException(raw.removePrefix("ERR:").ifBlank { "診断結果の解析に失敗しました" }))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun setStandbyBucketActiveViaShizuku(context: Context): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context) { service, _ ->
                service.setAppStandbyBucketActive(context.packageName)
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = raw.removePrefix("OK:")
                        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                        _diagnostics.value = _diagnostics.value?.copy(
                            standbyBucket = "10 (active)",
                            updatedAtMs = System.currentTimeMillis()
                        )
                        Result.success(clean)
                    } else {
                        val err = raw.removePrefix("ERR:")
                        AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                        Result.failure(IllegalStateException(err))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun trimSystemCachesViaShizuku(context: Context): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context, timeoutMs = 25_000L) { service, _ ->
                service.trimSystemCachesForUpdate()
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = raw.removePrefix("OK:")
                        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                        Result.success(clean)
                    } else {
                        val err = raw.removePrefix("ERR:")
                        AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                        Result.failure(IllegalStateException(err))
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    fun formatDiagnosticsReport(snapshot: ShizukuDiagnosticsSnapshot, appVersion: String): String = buildString {
        appendLine("Family Travel Planner v$appVersion — Shizuku Diagnostics")
        appendLine("UID: ${snapshot.serviceUid}")
        appendLine("SELinux: ${snapshot.selinuxMode}")
        appendLine("Permissions: ${snapshot.grantedPermissionsCount}/${snapshot.totalPermissionsCount}")
        appendLine("Battery Whitelisted: ${snapshot.batteryWhitelisted}")
        appendLine("Standby Bucket: ${snapshot.standbyBucket}")
        appendLine("DEX Status: ${snapshot.dexCompileStatus}")
        append("Installer: ${snapshot.installerPackage}")
    }

    private fun refreshLocalDiagnosticsOverlay(context: Context) {
        val current = _diagnostics.value ?: return
        _diagnostics.value = current.copy(
            grantedPermissionsCount = countGrantedManagedPermissions(context),
            totalPermissionsCount = MANAGED_RUNTIME_PERMISSIONS.size,
            batteryWhitelisted = isIgnoringBatteryOptimizations(context),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    internal fun parseDiagnosticsPayload(
        raw: String,
        grantedCount: Int,
        totalCount: Int,
        localBatteryWhitelist: Boolean
    ): ShizukuDiagnosticsSnapshot? {
        if (!raw.startsWith("OK:")) return null
        val map = raw.removePrefix("OK:")
            .split('|')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
        return ShizukuDiagnosticsSnapshot(
            serviceUid = map["uid"]?.toIntOrNull() ?: -1,
            selinuxMode = map["selinux"].orEmpty().ifBlank { "不明" },
            batteryWhitelisted = map["battery_whitelisted"]?.toBooleanStrictOrNull() ?: localBatteryWhitelist,
            installerPackage = map["installer"].orEmpty().ifBlank { "未記録" },
            dexCompileStatus = map["dex_status"].orEmpty().ifBlank { "不明" },
            standbyBucket = map["standby_bucket"].orEmpty().ifBlank { "unknown" },
            grantedPermissionsCount = grantedCount,
            totalPermissionsCount = totalCount,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    internal fun translateInstallFailure(rawOutput: String): String {
        val normalized = rawOutput.trim()
        return when {
            normalized.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE", ignoreCase = true) ->
                "署名が一致しないため上書きできません（デバッグ版から公式リリース版へ切り替える場合は一度アンインストールが必要です）"
            normalized.contains("INSTALL_FAILED_VERSION_DOWNGRADE", ignoreCase = true) ->
                "現在のバージョンより古いAPKのためダウングレードインストールはブロックされました"
            normalized.contains("INSTALL_FAILED_INSUFFICIENT_STORAGE", ignoreCase = true) ->
                "端末の空き容量が不足しています。ストレージを確保してから再試行してください"
            normalized.contains("INSTALL_FAILED_USER_RESTRICTED", ignoreCase = true) ->
                "端末の制限ポリシーまたは開発者オプション（USB経由インストール制限）により拒否されました"
            normalized.contains("INSTALL_PARSE_FAILED_NO_CERTIFICATES", ignoreCase = true) ->
                "APKに有効な署名が含まれていません（破損または未署名ファイル）"
            normalized.contains("INSTALL_FAILED_OLDER_SDK", ignoreCase = true) ->
                "お使いのAndroidバージョンはこのリリースのminSdkを満たしていません"
            else -> normalized.ifBlank { "Shizuku経由インストールに失敗しました" }
        }
    }
}
