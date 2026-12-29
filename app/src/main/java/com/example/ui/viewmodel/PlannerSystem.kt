package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticEntry
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.V61Translations
import com.example.core.uikit.UiActivity
import com.example.domain.SystemTripStatusUi
import com.example.optimize.AppOptimizer
import com.example.optimize.OptimizeState
import com.example.optimize.RestartConditions
import com.example.service.AppNotificationHelper
import com.example.service.AppUpdateManager
import com.example.service.AppUpdateUiState
import com.example.service.ExternalBrowserHelper
import com.example.service.GitHubReleaseInfo
import com.example.service.LiveUpdatesManager
import com.example.service.ObtainiumStatus
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.ShioriServerService
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuDiagnosticsSnapshot
import com.example.service.ShizukuManager
import com.example.service.web.ShioriSyncBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Updates, the live notification, the local server and Shizuku. */
abstract class PlannerSystem(application: Application) : PlannerBooklets(application) {
    override val diagnosticsLog: StateFlow<List<DiagnosticEntry>> = AppDiagnosticsLog.entries

    override val liveNotificationEnabled: StateFlow<Boolean> = LiveUpdatesManager.isLiveUpdateActive
    override val liveUpdatePromoted: StateFlow<Boolean> = LiveUpdatesManager.isPromotedEligible
    override val canPostPromotedLiveUpdates: StateFlow<Boolean> = LiveUpdatesManager.canPostPromoted
    override val isShioriServerRunning: StateFlow<Boolean> = ShioriServerService.isServiceRunning
    override val shioriServerUrl: StateFlow<String> = ShioriServerService.serverUrl
    override val shizukuState: StateFlow<ShizukuConnectionState> = ShizukuManager.state
    override val shizukuDiagnostics: StateFlow<ShizukuDiagnosticsSnapshot?> = ShizukuManager.diagnostics
    override val systemTripStatus: StateFlow<SystemTripStatusUi?> = ShizukuManager.systemTripStatus
    override val isShizukuToolBusy: StateFlow<Boolean> = ShizukuManager.isToolBusy
    override val appUpdateState: StateFlow<AppUpdateUiState> = AppUpdateManager.updateState
    private val _quickDataUpdatePhase = MutableStateFlow<QuickDataUpdatePhase>(QuickDataUpdatePhase.Idle)
    override val quickDataUpdatePhase: StateFlow<QuickDataUpdatePhase> = _quickDataUpdatePhase.asStateFlow()
    private var isQuickDataUpdating = false
    private var dataUpdateLoop: kotlinx.coroutines.Job? = null
    override val obtainiumStatus: StateFlow<ObtainiumStatus> = AppUpdateManager.obtainiumStatus
    override fun clearDiagnosticsLog() {
        AppDiagnosticsLog.clear()
        showToast(currentStrings().services.toastDiagnosticsCleared)
    }

    override fun toggleLiveNotification() {
        val s = currentStrings()
        val next = !LiveUpdatesManager.isLiveUpdateActive.value
        if (next) {
            if (!AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast(s.services.toastNotifPermRequired)
                return
            }
            viewModelScope.launch {
                val posted = refreshLiveNotificationIfActive(forcePublish = true)
                if (posted && LiveUpdatesManager.isAndroid16LiveUpdatesSupported() &&
                    !LiveUpdatesManager.canPostPromotedLiveUpdates(appContext)
                ) {
                    showToast(s.services.toastLiveUpdatesPromotedHint)
                }
            }
        } else {
            LiveUpdatesManager.cancelTripLiveUpdate(appContext)
            showToast(s.services.toastLiveUpdatesStopped)
        }
    }

    override fun toggleShioriServer() {
        if (ShioriServerService.isServiceRunning.value) {
            ShioriServerService.stop(appContext)
        } else {
            ShioriServerService.start(appContext)
        }
    }

    fun refreshShizukuStatus() {
        val lang = currentLanguage()
        ShizukuManager.refreshStatus(appContext, lang)
        AppUpdateManager.syncLockState(appContext, lang)
        LiveUpdatesManager.refreshPromotedPermissionState(appContext)
    }

    fun requestShizukuPermission(context: Context) {
        val msg = ShizukuManager.requestPermissionOrGuide(context, currentLanguage())
        showToast(msg)
    }

    fun refreshShizukuDiagnostics() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededDiag)
            return
        }
        viewModelScope.launch {
            val result = ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
            result.fold(
                onSuccess = { snap ->
                    showToast(
                        s.services.toastShizukuDiagUpdatedFmt.format(
                            snap.serviceUid,
                            snap.grantedPermissionsCount,
                            snap.totalPermissionsCount
                        )
                    )
                },
                onFailure = { err ->
                    showToast(s.services.toastShizukuDiagErrorFmt.format(err.message ?: s.services.syncErrorShort))
                }
            )
        }
    }

    fun grantAllPermissionsViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededPerm)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.grantAllAppPermissionsViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    refreshLocation(lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuPermFail)
                }
            )
        }
    }

    fun setBatteryOptimizationWhitelistViaShizuku(allowWhitelist: Boolean) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededBattery)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.setBatteryOptimizationWhitelistViaShizuku(appContext, allowWhitelist, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuBatteryFail)
                }
            )
        }
    }

    /** Everything the app is in the middle of that a restart would cut off. */
    fun restartConditions(typing: Boolean): RestartConditions {
        val prefs = uiState.value.prefs
        val appUpdate = appUpdateState.value
        val dataUpdate = quickDataUpdatePhase.value
        return RestartConditions(
            typing = typing,
            somethingOpen = UiActivity.featureOpen || UiActivity.hasOpenOverlay,
            busy = isAiThinking.value || isGeneratingAiShiori.value || isFamilySyncBusy.value || isCloudBackupBusy.value ||
                isLoadingApis.value || isQuickDataUpdating || isShizukuToolBusy.value || googleAuthState.value.isBusy ||
                toastEvent.value != null ||
                appUpdate is AppUpdateUiState.Checking || appUpdate is AppUpdateUiState.Downloading ||
                appUpdate is AppUpdateUiState.Verifying || appUpdate is AppUpdateUiState.InstallingViaShizuku ||
                (dataUpdate !is QuickDataUpdatePhase.Idle && dataUpdate !is QuickDataUpdatePhase.Completed),
            // These live in memory only. (Trips waiting for a connection are on the disk and are sent after a restart, too.)
            unsaved = canUndoTimeline.value || canRedoTimeline.value || canUndoPlanScript.value || aiMessages.value.any { it.isUser },
            travelling = prefs.tripModeEnabled,
            serving = isShioriServerRunning.value,
            millisSinceTouch = UiActivity.millisSinceTouch
        )
    }

    /** Waits until all that has been written is really on the disk. Returns false if that cannot be said. */
    suspend fun flushEverything(): Boolean = runCatching {
        kotlinx.coroutines.withTimeout(5_000L) {
            // Both queue up behind whatever is still being written.
            db.withTransaction { }
            settings.settle()
        }
    }.isSuccess

    fun optimizeAppDexViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededDex)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (AppOptimizer.run(appContext, byHand = true) == OptimizeState.DONE) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                showToast(s.services.shizukuDexDone)
            } else {
                showToast(s.services.toastShizukuDexFail)
            }
        }
    }

    fun setStandbyBucketActiveViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededBucket)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.setStandbyBucketActiveViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuBucketFail)
                }
            )
        }
    }

    fun trimCachesViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededCache)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.trimSystemCachesViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuCacheFail)
                }
            )
        }
    }

    fun runShizukuFullTuneUp() {
        val lang = currentLanguage()
        if (!ShizukuManager.isConnected()) {
            showToast(V61Translations.shizukuTuneUpNeeded(lang))
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.optimizeAllViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    refreshLocation(lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: currentStrings(lang).services.toastShizukuDiagErrorFmt.format("TuneUp"))
                }
            )
        }
    }

    fun formatShizukuDiagnosticsReport(): String? {
        val snap = shizukuDiagnostics.value ?: return null
        return ShizukuManager.formatDiagnosticsReport(snap, com.example.BuildConfig.VERSION_NAME)
    }

    override fun checkForAppUpdate(forceIgnoreObtainium: Boolean) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            val result = AppUpdateManager.checkForUpdates(
                context = appContext,
                language = lang,
                forceIgnoreObtainium = forceIgnoreObtainium
            )
            when (result) {
                is AppUpdateUiState.UpdateAvailable -> showToast(s.services.toastUpdateAvailableFmt.format(result.release.tagName))
                is AppUpdateUiState.UpToDate -> showToast(s.services.toastUpToDateFmt.format(result.latestTag))
                is AppUpdateUiState.ManagedByObtainium -> showToast(V61Translations.obtainiumManagedTitle(lang))
                is AppUpdateUiState.Error -> showToast(result.message)
                else -> Unit
            }
        }
    }

    override fun runQuickDataUpdate(manual: Boolean) {
        if (!manual && dataUpdateLoop?.isActive == true) return
        if (manual) {
            viewModelScope.launch { updateData(manual = true) }
            return
        }
        // Keeps looking on its own while the app is open, and soon again after a failed try.
        dataUpdateLoop = viewModelScope.launch {
            var failures = 0
            while (true) {
                failures = if (updateData(manual = false)) 0 else failures + 1
                kotlinx.coroutines.delay(QuickDataUpdateService.nextAutoCheckDelayMs(failures))
            }
        }
    }

    private suspend fun saveDataUpdate(outcome: com.example.service.QuickDataUpdateOutcome, checked: Boolean) {
        settings.setDataUpdateBundle(
            revision = outcome.appliedRevision,
            updatedAtMs = if (checked) System.currentTimeMillis() else settings.stateFlow.first().lastDataUpdateAt,
            sizeBytes = outcome.appliedSizeBytes,
            notice = outcome.appliedNotice,
            sduiThemeJson = outcome.appliedSduiThemeJson,
            cachedPacksJson = com.example.service.DataUpdateCodec.encodeBundle(outcome.appliedContentBundle)
        )
        ShioriSyncBridge.notifyAppRevision()
    }

    /** Returns false when it has to be tried again soon. */
    private suspend fun updateData(manual: Boolean): Boolean {
        if (isQuickDataUpdating) return true
        isQuickDataUpdating = true
        try {
            val lang = currentLanguage()
            settings.stateFlow.first().let { now ->
                QuickDataUpdateService.applyBundled(
                    now.dataRevision, lang, now.dataUpdateSduiJson,
                    com.example.service.DataUpdateCodec.decodeBundle(now.cachedDataPacksJson)
                )?.let { saveDataUpdate(it, checked = false) }
            }
            val prefs = settings.stateFlow.first()
            val outcome = QuickDataUpdateService.checkAndApply(
                currentRevision = prefs.dataRevision,
                language = lang,
                existingThemeJson = prefs.dataUpdateSduiJson,
                existingBundle = com.example.service.DataUpdateCodec.decodeBundle(prefs.cachedDataPacksJson),
                onPhase = { phase -> if (QuickDataUpdateService.isWorthShowing(phase, manual)) _quickDataUpdatePhase.value = phase }
            )
            if (outcome.shouldPersist) saveDataUpdate(outcome, checked = true)
            if (manual) showToast(QuickDataUpdateService.summary(outcome, lang))
            else if (outcome.phase !is QuickDataUpdatePhase.Completed) _quickDataUpdatePhase.value = QuickDataUpdatePhase.Idle
            return outcome.phase is QuickDataUpdatePhase.Completed && outcome.unreachablePackIds.isEmpty()
        } finally {
            isQuickDataUpdating = false
        }
    }

    override fun dismissQuickDataUpdate() {
        _quickDataUpdatePhase.value = QuickDataUpdatePhase.Idle
    }

    override fun setUseDefaultUpdateScreen(useDefault: Boolean) {
        viewModelScope.launch {
            settings.setUseDefaultUpdateScreen(useDefault)
            showToast(if (useDefault) "更新画面を標準デザインに戻しました" else "配信テーマの着せ替えを有効にしました")
        }
    }

    override fun previewSduiUpdateScreen() {
        if (isQuickDataUpdating) return
        val rev = uiState.value.prefs.dataRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
        viewModelScope.launch {
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Checking(progress = 0.25f)
            kotlinx.coroutines.delay(500L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Downloading(
                progress = 0.62f,
                revision = rev,
                sizeBytes = 6728L,
                activePackId = "templates",
                completedCount = 2,
                totalCount = 4
            )
            kotlinx.coroutines.delay(700L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Applying(progress = 0.90f, revision = rev)
            kotlinx.coroutines.delay(550L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Completed(
                revision = rev,
                sizeBytes = 6728L,
                elapsedMs = 420L,
                wasUpdated = true,
                notice = uiState.value.prefs.dataUpdateNotice.ifBlank { "更新画面テーマのプレビュー再生です" },
                updatedPackCount = 4
            )
        }
    }

    override fun openObtainiumApp() = openObtainiumApp(appContext)

    fun openObtainiumApp(context: Context = appContext) {
        val opened = AppUpdateManager.openObtainiumApp(context)
        if (!opened) {
            showToast(V61Translations.obtainiumManagedTitle(currentLanguage()))
        }
    }

    override fun installAppUpdate(release: GitHubReleaseInfo) {
        installAppUpdateViaShizuku(release)
    }

    override fun openUpdateReleasePage(release: GitHubReleaseInfo) {
        ExternalBrowserHelper.launchSystemBrowser(appContext, release.htmlUrl)
    }

    fun installAppUpdateViaShizuku(release: GitHubReleaseInfo) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            AppUpdateManager.syncLockState(appContext, lang)
            showToast(s.services.toastUpdateRequiresShizuku)
            return
        }
        val current = AppUpdateManager.updateState.value
        if (current is AppUpdateUiState.Downloading ||
            current is AppUpdateUiState.Verifying ||
            current is AppUpdateUiState.InstallingViaShizuku
        ) {
            return
        }
        viewModelScope.launch {
            val result = AppUpdateManager.downloadAndInstallViaShizuku(appContext, release, lang)
            when (result) {
                is AppUpdateUiState.Installed -> showToast(s.services.toastUpdateInstalledFmt.format(release.tagName))
                is AppUpdateUiState.Error -> showToast(s.services.toastUpdateErrorFmt.format(result.message))
                is AppUpdateUiState.LockedRequiresShizuku -> showToast(s.services.toastUpdateAbortedShizuku)
                else -> Unit
            }
        }
    }
}
