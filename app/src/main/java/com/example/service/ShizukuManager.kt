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
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.domain.SystemTripStatusUi
import com.example.domain.TripModeEngine
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import com.example.shizuku.IShizukuUpdaterService
import com.example.shizuku.ShizukuUpdaterUserService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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

    private val _systemTripStatus = MutableStateFlow<SystemTripStatusUi?>(null)
    val systemTripStatus: StateFlow<SystemTripStatusUi?> = _systemTripStatus.asStateFlow()

    data class TripModeApplyResult(
        val snapshotJson: String,
        val summary: String,
        val appliedSettingsCount: Int,
        val warningCount: Int
    )

    @Volatile
    private var initialized = false
    @Volatile
    private var appContextRef: Context? = null
    @Volatile
    private var activeLanguage: AppLanguage = AppLanguage.SYSTEM

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        appContextRef?.let { refreshStatus(it, activeLanguage) }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        appContextRef?.let { refreshStatus(it, activeLanguage) }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_PERMISSION) {
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "Shizuku permission result: ${if (grantResult == PackageManager.PERMISSION_GRANTED) "GRANTED" else "DENIED"}"
            )
            appContextRef?.let { refreshStatus(it, activeLanguage) }
        }
    }

    fun initialize(context: Context, language: AppLanguage = activeLanguage) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        activeLanguage = language
        if (!initialized) {
            initialized = true
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            }
        }
        refreshStatus(appCtx, language)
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

    fun refreshStatus(
        context: Context,
        language: AppLanguage = activeLanguage
    ): ShizukuConnectionState {
        activeLanguage = language
        val strings = AppLocalization.stringsFor(language)
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val next: ShizukuConnectionState = runCatching {
            val installed = isShizukuAppInstalled(appCtx)
            val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
            if (!binderAlive) {
                if (installed) ShizukuConnectionState.NotRunning else ShizukuConnectionState.NotInstalled
            } else if (Shizuku.isPreV11()) {
                ShizukuConnectionState.Unsupported(strings.extra.shizukuUnsupportedOldApi)
            } else {
                val version = runCatching { Shizuku.getVersion() }.getOrDefault(11)
                val granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    ShizukuConnectionState.PermissionRequired(shizukuVersion = version)
                } else {
                    val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)
                    val label = when (uid) {
                        0 -> "Root (UID 0)"
                        2000 -> "ADB / Wireless (UID 2000)"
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
            ShizukuConnectionState.Unsupported(err.localizedMessage ?: strings.uiKit.shizukuStatusUnsupported)
        }
        _state.value = next
        if (next !is ShizukuConnectionState.Connected) {
            _diagnostics.value = null
            _systemTripStatus.value = null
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

    fun requestPermissionOrGuide(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): String {
        val strings = AppLocalization.stringsFor(language)
        val current = refreshStatus(context, language)
        return when (current) {
            is ShizukuConnectionState.Connected -> "${strings.shizukuConnectedBadge} (${current.privilegeLabel})"
            is ShizukuConnectionState.PermissionRequired -> {
                runCatching {
                    if (Shizuku.shouldShowRequestPermissionRationale()) {
                        openShizukuApp(context)
                        strings.services.shizukuPermFailGuide
                    } else {
                        Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
                        strings.shizukuBtnGrantPerm
                    }
                }.getOrElse { err ->
                    "${strings.services.toastShizukuPermFail}: ${err.localizedMessage ?: "-"}"
                }
            }
            is ShizukuConnectionState.NotRunning -> {
                openShizukuApp(context)
                strings.services.shizukuNotRunningGuide
            }
            is ShizukuConnectionState.NotInstalled -> {
                openShizukuDownloadPage(context)
                strings.extra.shizukuPkgNotFound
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
        language: AppLanguage = AppLanguage.JA,
        timeoutMs: Long = 15_000L,
        block: suspend (IShizukuUpdaterService, ShizukuConnectionState.Connected) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        userServiceMutex.withLock {
            val current = refreshStatus(context, language)
            if (current !is ShizukuConnectionState.Connected) {
                return@withLock Result.failure(
                    IllegalStateException(strings.services.toastUpdateRequiresShizuku)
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
                            IllegalStateException(strings.services.shizukuNotRunningGuide)
                        )
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    if (!connectedService.isCompleted) {
                        connectedService.completeExceptionally(
                            IllegalStateException(strings.services.toastUpdateAbortedShizuku)
                        )
                    }
                }
            }

            try {
                Shizuku.bindUserService(args, connection)
                val service = withTimeout(timeoutMs) { connectedService.await() }
                Result.success(block(service, current))
            } catch (e: TimeoutCancellationException) {
                // Shizuku did not answer. This is a failure to report, not a cancellation of the caller.
                Result.failure(IllegalStateException(strings.services.toastUpdateRequiresShizuku, e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: strings.services.toastShizukuDiagErrorFmt.format("Binder")
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Shizuku execution error: $msg")
                Result.failure(IllegalStateException(msg, e))
            } finally {
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            }
        }
    }

    suspend fun installApkPrivileged(
        context: Context,
        apkFile: File,
        expectedPackageName: String = context.packageName,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        if (!apkFile.exists() || apkFile.length() <= 1024L) {
            return Result.failure(IllegalArgumentException(strings.extra.apkEmptyBodyErr))
        }
        return withUserService(context, language) { service, current ->
            val uid = runCatching { service.serviceUid }.getOrDefault(current.uid)
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "Shizuku UserService connected (UID=$uid) -> APK install (${apkFile.length() / 1024}KB)"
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
                    val translated = translateInstallFailure(raw.removePrefix("ERR:"), language)
                    AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, translated)
                    Result.failure(IllegalStateException(translated))
                }
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun grantAllAppPermissionsViaShizuku(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            val missing = MANAGED_RUNTIME_PERMISSIONS.filter { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) {
                refreshLocalDiagnosticsOverlay(context)
                return Result.success(
                    strings.services.shizukuGrantedFmt.format(
                        MANAGED_RUNTIME_PERMISSIONS.size,
                        MANAGED_RUNTIME_PERMISSIONS.size
                    )
                )
            }
            withUserService(context, language) { service, _ ->
                service.grantAppPermissions(context.packageName, missing.toTypedArray())
            }.fold(
                onSuccess = { raw ->
                    refreshLocalDiagnosticsOverlay(context)
                    if (raw.startsWith("OK:")) {
                        val clean = strings.services.shizukuGrantedFmt.format(
                            countGrantedManagedPermissions(context),
                            MANAGED_RUNTIME_PERMISSIONS.size
                        )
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
        allowWhitelist: Boolean,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            withUserService(context, language) { service, _ ->
                service.setBatteryWhitelist(context.packageName, allowWhitelist)
            }.fold(
                onSuccess = { raw ->
                    refreshLocalDiagnosticsOverlay(context)
                    if (raw.startsWith("OK:")) {
                        val clean = if (allowWhitelist) {
                            strings.services.shizukuBatteryAdded
                        } else {
                            strings.services.shizukuBatteryRemoved
                        }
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

    suspend fun optimizeAppDexProfileViaShizuku(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 20_000L) { service, _ ->
                service.compileSpeedProfile(context.packageName)
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = strings.services.shizukuDexDone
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

    suspend fun fetchPrivilegedDiagnostics(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<ShizukuDiagnosticsSnapshot> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            withUserService(context, language) { service, _ ->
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
                            "Shizuku diagnostics updated (UID=${parsed.serviceUid}, dozeExempt=${parsed.batteryWhitelisted}, DEX=${parsed.dexCompileStatus})"
                        )
                        Result.success(parsed)
                    } else {
                        Result.failure(
                            IllegalStateException(
                                raw.removePrefix("ERR:").ifBlank { strings.services.toastShizukuDiagErrorFmt.format("Parse") }
                            )
                        )
                    }
                },
                onFailure = { Result.failure(it) }
            )
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun setStandbyBucketActiveViaShizuku(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            withUserService(context, language) { service, _ ->
                service.setAppStandbyBucketActive(context.packageName)
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = strings.services.shizukuBucketDone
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

    suspend fun trimSystemCachesViaShizuku(
        context: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> {
        val strings = AppLocalization.stringsFor(language)
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 25_000L) { service, _ ->
                service.trimSystemCachesForUpdate()
            }.fold(
                onSuccess = { raw ->
                    if (raw.startsWith("OK:")) {
                        val clean = strings.services.shizukuCacheDone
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

    suspend fun optimizeAllViaShizuku(
        context: Context,
        language: AppLanguage = activeLanguage
    ): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 28_000L) { service, _ ->
                val pkg = context.packageName
                val missing = MANAGED_RUNTIME_PERMISSIONS.filter { perm ->
                    ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
                }
                if (missing.isNotEmpty()) {
                    runCatching { service.grantAppPermissions(pkg, missing.toTypedArray()) }
                }
                val batteryRaw = runCatching { service.setBatteryWhitelist(pkg, true) }.getOrDefault("")
                val bucketRaw = runCatching { service.setAppStandbyBucketActive(pkg) }.getOrDefault("")
                val dexRaw = runCatching { service.compileSpeedProfile(pkg) }.getOrDefault("")
                val diagRaw = runCatching { service.getPrivilegedDiagnostics(pkg) }.getOrDefault("")

                val parsed = parseDiagnosticsPayload(
                    raw = diagRaw,
                    grantedCount = countGrantedManagedPermissions(context),
                    totalCount = MANAGED_RUNTIME_PERMISSIONS.size,
                    localBatteryWhitelist = isIgnoringBatteryOptimizations(context)
                )
                if (parsed != null) {
                    _diagnostics.value = parsed
                }
                val grantedNow = countGrantedManagedPermissions(context)
                val totalNow = MANAGED_RUNTIME_PERMISSIONS.size
                val batteryOk = batteryRaw.startsWith("OK:") || isIgnoringBatteryOptimizations(context)
                val bucketOk = bucketRaw.startsWith("OK:")
                val dexOk = dexRaw.startsWith("OK:")
                val summary = V61Translations.shizukuTuneUpSummaryFmt(language).format(
                    grantedNow,
                    totalNow,
                    if (batteryOk) "ON" else "-",
                    if (bucketOk) "ACTIVE" else "-",
                    if (dexOk) "OK" else "-"
                )
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, summary)
                summary
            }
        } finally {
            _isToolBusy.value = false
        }
    }

    /**
     * Applies a whole-phone Trip Mode preset via Shizuku while preserving the user's
     * exact original pre-trip settings snapshot (never overwrites an existing snapshot).
     */
    suspend fun activateTripModePreset(
        context: Context,
        preset: TripModePreset,
        existingSnapshotJson: String,
        language: AppLanguage = activeLanguage,
        look: TripLook = TripLook(),
        onSnapshotReady: suspend (String) -> Unit = {}
    ): Result<TripModeApplyResult> {
        if (preset == TripModePreset.OFF) {
            return restoreSystemFromTripSnapshot(context, existingSnapshotJson, language).map { summary ->
                TripModeApplyResult(
                    snapshotJson = "",
                    summary = summary,
                    appliedSettingsCount = 0,
                    warningCount = 0
                )
            }
        }
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 28_000L) { service, current ->
                val pkg = context.packageName
                val existing = TripModeEngine.decodeSnapshotJson(existingSnapshotJson)
                val fresh = TripModeEngine.parseSnapshotPayload(
                    runCatching { service.captureSystemTripSnapshot() }.getOrDefault("")
                )
                // Never change the phone without knowing how to put it back.
                val original = TripModeEngine.resolveOriginalSnapshot(existing, fresh, preset)
                    ?: error("端末の現在の設定を読み取れませんでした")
                val uiOnly = preset == TripModePreset.UI_ONLY
                check(!uiOnly || original.uiCaptured) { "端末の表示設定を読み取れませんでした" }
                // Saved before anything changes, so a killed process can still be restored.
                onSnapshotReady(TripModeEngine.encodeSnapshotJson(original))

                var warnings = 0
                if (!uiOnly) {
                    val missingPerms = MANAGED_RUNTIME_PERMISSIONS.filter { perm ->
                        ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missingPerms.isNotEmpty()) {
                        val permRaw = runCatching { service.grantAppPermissions(pkg, missingPerms.toTypedArray()) }.getOrDefault("")
                        if (!permRaw.startsWith("OK:")) warnings++
                    }
                    val batRaw = runCatching { service.setBatteryWhitelist(pkg, true) }.getOrDefault("")
                    if (!batRaw.startsWith("OK:") && !isIgnoringBatteryOptimizations(context)) warnings++
                    val bucketRaw = runCatching { service.setAppStandbyBucketActive(pkg) }.getOrDefault("")
                    if (!bucketRaw.startsWith("OK:")) warnings++
                }

                val specs = TripModeEngine.buildActivationCommands(preset, original, switching = existing != null, look = look)
                    .map { it.encode() }
                    .toTypedArray()
                val applyRaw = if (specs.isNotEmpty()) {
                    runCatching { service.applySystemSettingsBatch(specs) }.getOrDefault("ERR:settings")
                } else {
                    "OK:Applied 0"
                }
                val dndTarget = when {
                    !uiOnly -> preset.dndMode
                    existing != null && !existing.uiOnly -> TripModeEngine.resolveRestoreDndMode(original)
                    else -> null
                }
                if (dndTarget != null) {
                    val dndRaw = runCatching { service.setDndMode(dndTarget) }.getOrDefault("")
                    if (!dndRaw.startsWith("OK:")) warnings++
                }
                // From here only the look differs from the originals, so only the look is restored later.
                val finalSnapshot = if (uiOnly && applyRaw.startsWith("OK:") && !applyRaw.contains("skipped")) {
                    original.copy(uiOnly = true)
                } else {
                    original
                }
                val snapshotJson = TripModeEngine.encodeSnapshotJson(finalSnapshot)
                val appliedCount = Regex("Applied\\s+(\\d+)").find(applyRaw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                if (!applyRaw.startsWith("OK:")) warnings++

                val statusRaw = runCatching { service.getSystemTripStatus() }.getOrDefault("")
                TripModeEngine.parseStatusPayload(statusRaw)?.let { _systemTripStatus.value = it }

                val summary = if (AppLanguage.resolveEffective(language) == AppLanguage.JA) {
                    "旅行中モード「${preset.labelJa}」を端末全体に適用しました（設定${appliedCount}件 / UID ${current.uid}" +
                        (if (warnings > 0) " / 一部制限${warnings}件" else "") + "）"
                } else {
                    "Trip Mode '${preset.code}' applied system-wide ($appliedCount settings, UID ${current.uid}" +
                        (if (warnings > 0) ", $warnings skipped" else "") + ")"
                }
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, summary)
                TripModeApplyResult(
                    snapshotJson = snapshotJson,
                    summary = summary,
                    appliedSettingsCount = appliedCount,
                    warningCount = warnings
                )
            }
        } finally {
            _isToolBusy.value = false
        }
    }

    /**
     * Restores exact pre-trip device settings captured before Trip Mode was enabled.
     */
    suspend fun restoreSystemFromTripSnapshot(
        context: Context,
        snapshotJson: String,
        language: AppLanguage = activeLanguage
    ): Result<String> {
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 24_000L) { service, _ ->
                val snapshot = TripModeEngine.decodeSnapshotJson(snapshotJson)
                var restoredCount = 0
                var warnings = 0
                if (snapshot != null) {
                    val specs = TripModeEngine.buildRestoreCommands(snapshot).map { it.encode() }.toTypedArray()
                    if (specs.isNotEmpty()) {
                        val applyRaw = runCatching { service.applySystemSettingsBatch(specs) }.getOrDefault("ERR:restore")
                        restoredCount = Regex("Applied\\s+(\\d+)").find(applyRaw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                        if (!applyRaw.startsWith("OK:")) warnings++
                    }
                    if (!snapshot.uiOnly) {
                        val dndTarget = TripModeEngine.resolveRestoreDndMode(snapshot)
                        val dndRaw = runCatching { service.setDndMode(dndTarget) }.getOrDefault("")
                        if (!dndRaw.startsWith("OK:")) warnings++
                    }
                    // Keep the backup for a retry when nothing could be written.
                    check(specs.isEmpty() || restoredCount > 0) { "端末の設定を書き戻せませんでした" }
                } else {
                    val dndRaw = runCatching { service.setDndMode("off") }.getOrDefault("")
                    if (!dndRaw.startsWith("OK:")) warnings++
                }

                val statusRaw = runCatching { service.getSystemTripStatus() }.getOrDefault("")
                TripModeEngine.parseStatusPayload(statusRaw)?.let { _systemTripStatus.value = it }

                val summary = if (AppLanguage.resolveEffective(language) == AppLanguage.JA) {
                    if (snapshot != null) {
                        "スマホ設定を旅行前の状態に復元しました（復元${restoredCount}件" +
                            (if (warnings > 0) " / 一部制限${warnings}件" else "") + "）"
                    } else {
                        "旅行中モードを終了し、おやすみモードを通常へ戻しました"
                    }
                } else {
                    "Device settings restored ($restoredCount restored" +
                        (if (warnings > 0) ", $warnings skipped" else "") + ")"
                }
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, summary)
                summary
            }
        } finally {
            _isToolBusy.value = false
        }
    }

    suspend fun fetchSystemTripStatus(
        context: Context,
        language: AppLanguage = activeLanguage
    ): Result<SystemTripStatusUi> {
        _isToolBusy.value = true
        return try {
            withUserService(context, language = language, timeoutMs = 15_000L) { service, _ ->
                service.getSystemTripStatus()
            }.fold(
                onSuccess = { raw ->
                    val parsed = TripModeEngine.parseStatusPayload(raw)
                    if (parsed != null) {
                        _systemTripStatus.value = parsed
                        Result.success(parsed)
                    } else {
                        Result.failure(IllegalStateException(raw.removePrefix("ERR:").ifBlank { "Status unavailable" }))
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
            selinuxMode = map["selinux"].orEmpty().ifBlank { "unknown" },
            batteryWhitelisted = map["battery_whitelisted"]?.toBooleanStrictOrNull() ?: localBatteryWhitelist,
            installerPackage = map["installer"].orEmpty().ifBlank { "unknown" },
            dexCompileStatus = map["dex_status"].orEmpty().ifBlank { "unknown" },
            standbyBucket = map["standby_bucket"].orEmpty().ifBlank { "unknown" },
            grantedPermissionsCount = grantedCount,
            totalPermissionsCount = totalCount,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    internal fun translateInstallFailure(
        rawOutput: String,
        language: AppLanguage = AppLanguage.JA
    ): String {
        val normalized = rawOutput.trim()
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) {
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
        val strings = AppLocalization.stringsFor(eff)
        return when {
            normalized.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Signature mismatch (INSTALL_FAILED_UPDATE_INCOMPATIBLE)")
            normalized.contains("INSTALL_FAILED_VERSION_DOWNGRADE", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Version downgrade blocked (INSTALL_FAILED_VERSION_DOWNGRADE)")
            normalized.contains("INSTALL_FAILED_INSUFFICIENT_STORAGE", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Insufficient storage (INSTALL_FAILED_INSUFFICIENT_STORAGE)")
            normalized.contains("INSTALL_FAILED_USER_RESTRICTED", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Install restricted by device policy (INSTALL_FAILED_USER_RESTRICTED)")
            normalized.contains("INSTALL_PARSE_FAILED_NO_CERTIFICATES", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Unsigned or corrupt APK (INSTALL_PARSE_FAILED_NO_CERTIFICATES)")
            normalized.contains("INSTALL_FAILED_OLDER_SDK", ignoreCase = true) ->
                strings.services.shizukuInstallFailFmt.format("Android version below minSdk (INSTALL_FAILED_OLDER_SDK)")
            else -> normalized.ifBlank { strings.services.shizukuInstallFailFmt.format("Shizuku") }
        }
    }
}
