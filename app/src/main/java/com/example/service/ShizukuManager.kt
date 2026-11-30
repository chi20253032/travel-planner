package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import android.os.ParcelFileDescriptor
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

/**
 * Full Shizuku v13.1.5 integration manager.
 * Handles package detection, binder lifecycle listeners, permission requests,
 * and privileged UserService binding for in-app self-updates.
 */
object ShizukuManager {
    const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"
    const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"
    private const val REQUEST_CODE_PERMISSION = 5101
    private const val USER_SERVICE_TAG = "travel_planner_shizuku_updater"

    private val _state = MutableStateFlow<ShizukuConnectionState>(ShizukuConnectionState.NotInstalled)
    val state: StateFlow<ShizukuConnectionState> = _state.asStateFlow()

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
        return next
    }

    /**
     * Requests Shizuku permission if binder is alive, opens Shizuku app if stopped,
     * or opens the official Shizuku download page if not installed.
     */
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
     * Binds ShizukuUpdaterUserService, streams the verified APK via ParcelFileDescriptor,
     * and unbinds cleanly when finished.
     */
    suspend fun installApkPrivileged(
        context: Context,
        apkFile: File,
        expectedPackageName: String = context.packageName
    ): Result<String> = withContext(Dispatchers.IO) {
        val current = refreshStatus(context)
        if (current !is ShizukuConnectionState.Connected) {
            return@withContext Result.failure(
                IllegalStateException("Shizukuが未連携のためアプリ内アップデートを実行できません")
            )
        }
        if (!apkFile.exists() || apkFile.length() <= 1024L) {
            return@withContext Result.failure(
                IllegalArgumentException("ダウンロード済みAPKファイルが無効です")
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
                    connectedService.completeExceptionally(IllegalStateException("Shizuku UserServiceのBinder取得に失敗しました"))
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!connectedService.isCompleted) {
                    connectedService.completeExceptionally(IllegalStateException("Shizuku UserServiceが切断されました"))
                }
            }
        }

        try {
            Shizuku.bindUserService(args, connection)
            val service = withTimeout(15_000L) { connectedService.await() }
            val uid = runCatching { service.serviceUid }.getOrDefault(current.uid)
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "Shizuku UserService接続完了 (UID=$uid) -> APKインストール開始 (${apkFile.length() / 1024}KB)"
            )
            val resultMessage = ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                service.installApkFromFd(pfd, apkFile.length(), expectedPackageName)
            }
            if (resultMessage.startsWith("OK:")) {
                val clean = resultMessage.removePrefix("OK:")
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, clean)
                Result.success(clean)
            } else {
                val err = resultMessage.removePrefix("ERR:")
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, err)
                Result.failure(IllegalStateException(err))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Shizuku経由インストールに失敗しました"
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Shizukuインストールエラー: $msg")
            Result.failure(IllegalStateException(msg, e))
        } finally {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
    }
}
