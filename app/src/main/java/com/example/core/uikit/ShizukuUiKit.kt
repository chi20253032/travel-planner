package com.example.core.uikit

import com.example.core.designsystem.styleShape
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
import com.example.service.AppUpdateManager
import com.example.service.AppUpdateUiState
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuConnectionState
import com.example.ui.viewmodel.TravelViewModel

/**
 * Unified UI Kit Shizuku v13.1.5 Power Suite & Shizuku-only Self-Updater card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShizukuPowerUpdaterCard(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val shizukuDiag by viewModel.shizukuDiagnostics.collectAsStateWithLifecycle()
    val isShizukuToolBusy by viewModel.isShizukuToolBusy.collectAsStateWithLifecycle()
    val updateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val obtainiumStatus by viewModel.obtainiumStatus.collectAsStateWithLifecycle()
    val canPostPromoted by viewModel.canPostPromotedLiveUpdates.collectAsStateWithLifecycle()
    val isLiveUpdateSupported = LiveUpdatesManager.isAndroid16LiveUpdatesSupported()

    LaunchedEffect(Unit) {
        viewModel.refreshShizukuStatus()
        AppUpdateManager.syncLockState(context, strings.language)
    }

    val isShizukuConnected = shizukuState is ShizukuConnectionState.Connected
    val isUpdateBusy = updateState is AppUpdateUiState.Checking ||
        updateState is AppUpdateUiState.Downloading ||
        updateState is AppUpdateUiState.Verifying ||
        updateState is AppUpdateUiState.InstallingViaShizuku

    LiquidGlassCard(
        cornerRadius = 26.dp,
        strong = true,
        glowAccent = isShizukuConnected,
        modifier = modifier.testTag("shizuku_updater_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                CustomGlyphIcon(glyph = "check_shield", size = 22.dp)
                Column {
                    Text(
                        text = strings.shizukuTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ExpressiveBadgeChip(
                text = if (isShizukuConnected) strings.shizukuConnectedBadge else strings.shizukuDisconnectedBadge,
                color = if (isShizukuConnected) tokens.successColor else tokens.warningColor,
                selected = isShizukuConnected
            )
        }

        Spacer(Modifier.height(10.dp))

        val optimized by com.example.optimize.AppOptimizer.state.collectAsStateWithLifecycle()
        ExpressiveBadgeChip(
            text = com.example.optimize.optimizeStateText(optimized),
            color = when (optimized) {
                com.example.optimize.OptimizeState.DONE -> tokens.successColor
                com.example.optimize.OptimizeState.FAILED -> tokens.warningColor
                else -> MaterialTheme.colorScheme.primary
            },
            selected = optimized == com.example.optimize.OptimizeState.DONE,
            modifier = Modifier.testTag("optimize_state")
        )
        Spacer(Modifier.height(8.dp))

        val ui = strings.uiKit
        val statusSummary = when (val s = shizukuState) {
            is ShizukuConnectionState.Connected ->
                ui.shizukuSummaryConnectedFmt.format(s.shizukuVersion, s.uid) + " (${s.privilegeLabel})"
            is ShizukuConnectionState.PermissionRequired ->
                ui.shizukuSummaryPermRequiredFmt.format(s.shizukuVersion)
            is ShizukuConnectionState.NotRunning ->
                ui.shizukuSummaryNotRunningFmt.format(strings.shizukuBtnStartApp)
            is ShizukuConnectionState.NotInstalled ->
                ui.shizukuSummaryNotInstalled
            is ShizukuConnectionState.Unsupported -> s.reason.ifBlank { ui.shizukuSummaryUnsupported }
        }

        Text(
            text = statusSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val primaryLabel = when (shizukuState) {
                is ShizukuConnectionState.Connected -> strings.shizukuBtnRecheck
                is ShizukuConnectionState.PermissionRequired -> strings.shizukuBtnGrantPerm
                is ShizukuConnectionState.NotRunning -> strings.shizukuBtnStartApp
                is ShizukuConnectionState.NotInstalled -> strings.shizukuBtnInstallApp
                is ShizukuConnectionState.Unsupported -> strings.shizukuBtnRecheck
            }
            ExpressiveTonalButton(
                text = primaryLabel,
                icon = Icons.Default.Security,
                tint = if (isShizukuConnected) tokens.successColor else MaterialTheme.colorScheme.primary,
                onClick = {
                    if (isShizukuConnected) {
                        viewModel.refreshShizukuStatus()
                        viewModel.refreshShizukuDiagnostics()
                    } else {
                        viewModel.requestShizukuPermission(context)
                    }
                },
                modifier = Modifier.testTag("shizuku_connect_button")
            )
            ExpressiveTonalButton(
                text = strings.shizukuBtnRescan,
                icon = Icons.Default.Refresh,
                onClick = { viewModel.refreshShizukuStatus() },
                modifier = Modifier.testTag("shizuku_refresh_button")
            )
            if (isLiveUpdateSupported) {
                ExpressiveTonalButton(
                    text = if (canPostPromoted) strings.shizukuAndroid16PermOn else strings.shizukuAndroid16PermOff,
                    icon = Icons.Default.NotificationsActive,
                    tint = if (canPostPromoted) tokens.successColor else tokens.warningColor,
                    onClick = { LiveUpdatesManager.openPromotedNotificationSettings(context) },
                    modifier = Modifier.testTag("android16_live_update_settings_button")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!isShizukuConnected) {
            val lockedShape = styleShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(lockedShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f), lockedShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, lockedShape)
                    .testTag("inapp_updater_locked_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = strings.shizukuDisconnectedBadge,
                        tint = tokens.warningColor
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.shizukuLockedTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.shizukuLockedBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val toolsShape = styleShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(toolsShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f), toolsShape)
                    .border(1.dp, tokens.successColor.copy(alpha = 0.35f), toolsShape)
                    .testTag("shizuku_power_tools_panel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.shizukuToolsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.successColor
                        )
                        ExpressiveBadgeChip(
                            text = shizukuDiag?.let { "UID ${it.serviceUid} / ${it.selinuxMode}" } ?: ui.shizukuReadyChip,
                            color = tokens.successColor,
                            selected = shizukuDiag != null
                        )
                    }

                    shizukuDiag?.let { diag ->
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExpressiveBadgeChip(
                                text = "${ui.shizukuPermPrefix} ${diag.grantedPermissionsCount}/${diag.totalPermissionsCount}",
                                color = if (diag.grantedPermissionsCount >= diag.totalPermissionsCount) tokens.successColor else tokens.warningColor,
                                selected = diag.grantedPermissionsCount >= diag.totalPermissionsCount
                            )
                            ExpressiveBadgeChip(
                                text = if (diag.batteryWhitelisted) ui.shizukuDozeExempt else ui.shizukuDozeRestricted,
                                color = if (diag.batteryWhitelisted) tokens.successColor else tokens.warningColor,
                                selected = diag.batteryWhitelisted
                            )
                            ExpressiveBadgeChip(
                                text = "${ui.shizukuBucketPrefix} ${diag.standbyBucket}",
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            ExpressiveBadgeChip(
                                text = "${ui.shizukuDexPrefix} ${diag.dexCompileStatus}",
                                color = MaterialTheme.colorScheme.primary
                            )
                            ExpressiveBadgeChip(
                                text = "${ui.shizukuInstallerPrefix} ${diag.installerPackage}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (isShizukuToolBusy) {
                        ExpressiveLoadingPulse(ui.shizukuExecutingBusy)
                    }

                    ExpressiveGradientButton(
                        text = V61Translations.shizukuFullTuneUpBtn(strings.language),
                        icon = Icons.Default.AutoAwesome,
                        enabled = !isShizukuToolBusy && !isUpdateBusy,
                        onClick = { viewModel.runShizukuFullTuneUp() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shizuku_full_tuneup_button")
                    )

                    val batteryWhitelisted = shizukuDiag?.batteryWhitelisted == true
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveTonalButton(
                            text = strings.shizukuGrantAllBtn,
                            icon = Icons.Default.VerifiedUser,
                            tint = tokens.successColor,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.grantAllPermissionsViaShizuku() },
                            modifier = Modifier.testTag("shizuku_grant_all_perms_button")
                        )
                        ExpressiveTonalButton(
                            text = if (batteryWhitelisted) strings.shizukuBatteryWhitelistOnBtn else strings.shizukuBatteryWhitelistOffBtn,
                            icon = Icons.Default.BatteryChargingFull,
                            tint = if (batteryWhitelisted) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.setBatteryOptimizationWhitelistViaShizuku(!batteryWhitelisted) },
                            modifier = Modifier.testTag("shizuku_battery_whitelist_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.shizukuStandbyActiveBtn,
                            icon = Icons.Default.PowerSettingsNew,
                            tint = tokens.successColor,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.setStandbyBucketActiveViaShizuku() },
                            modifier = Modifier.testTag("shizuku_standby_active_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.shizukuOptimizeDexBtn,
                            icon = Icons.Default.Speed,
                            tint = MaterialTheme.colorScheme.secondary,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.optimizeAppDexViaShizuku() },
                            modifier = Modifier.testTag("shizuku_optimize_dex_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.shizukuTrimCachesBtn,
                            icon = Icons.Default.CleaningServices,
                            tint = MaterialTheme.colorScheme.tertiary,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.trimCachesViaShizuku() },
                            modifier = Modifier.testTag("shizuku_trim_caches_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.shizukuRefreshDiagBtn,
                            icon = Icons.Default.Bolt,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.refreshShizukuDiagnostics() },
                            modifier = Modifier.testTag("shizuku_refresh_diagnostics_button")
                        )
                        if (shizukuDiag != null) {
                            ExpressiveTonalButton(
                                text = strings.shizukuCopyDiagBtn,
                                icon = Icons.Default.ContentCopy,
                                enabled = !isShizukuToolBusy,
                                onClick = {
                                    val report = viewModel.formatShizukuDiagnosticsReport()
                                    if (report != null) {
                                        ClipboardUtils.copyText(context, ui.shizukuDiagNoteTitle, report)
                                        viewModel.showToast(ui.shizukuDiagCopiedToast)
                                    }
                                },
                                modifier = Modifier.testTag("shizuku_copy_diag_button")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.shizukuAutoCheckLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGlassSwitch(
                            checked = uiState.prefs.shizukuAutoCheckUpdates,
                            onCheckedChange = { viewModel.setShizukuAutoCheckUpdates(it) },
                            modifier = Modifier.testTag("shizuku_auto_check_switch")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        // App Updater section: Always available unless deferred to Obtainium (Conflict Guard)
        if (obtainiumStatus.isInstalled && updateState is AppUpdateUiState.ManagedByObtainium) {
            val obtainiumShape = styleShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(obtainiumShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), obtainiumShape)
                    .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), obtainiumShape)
                    .testTag("obtainium_conflict_guard_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = V61Translations.obtainiumManagedTitle(strings.language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveBadgeChip(
                            text = obtainiumStatus.packageName ?: "Obtainium",
                            color = tokens.successColor,
                            selected = true
                        )
                    }
                    Text(
                        text = V61Translations.obtainiumManagedBody(strings.language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveGradientButton(
                            text = V61Translations.obtainiumOpenBtn(strings.language),
                            icon = Icons.Default.SystemUpdate,
                            onClick = { viewModel.openObtainiumApp(context) },
                            modifier = Modifier.testTag("obtainium_open_button")
                        )
                        ExpressiveTonalButton(
                            text = V61Translations.obtainiumOverrideCheckBtn(strings.language),
                            icon = Icons.Default.CloudDownload,
                            onClick = { viewModel.checkForAppUpdate(forceIgnoreObtainium = true) },
                            modifier = Modifier.testTag("obtainium_override_check_button")
                        )
                    }
                }
            }
        } else {
            val updaterShape = styleShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(updaterShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f), updaterShape)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), updaterShape)
                    .testTag("app_auto_updater_panel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!obtainiumStatus.isInstalled) {
                        ExpressiveBadgeChip(
                            text = V61Translations.noObtainiumAutoCheckBadge(strings.language),
                            color = MaterialTheme.colorScheme.primary,
                            selected = uiState.prefs.shizukuAutoCheckUpdates
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.shizukuAutoCheckLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGlassSwitch(
                            checked = uiState.prefs.shizukuAutoCheckUpdates,
                            onCheckedChange = { viewModel.setShizukuAutoCheckUpdates(it) },
                            modifier = Modifier.testTag("shizuku_auto_check_switch")
                        )
                    }

                    when (val u = updateState) {
                        is AppUpdateUiState.Checking -> {
                            ExpressiveLoadingPulse(ui.shizukuCheckingReleases)
                        }
                        is AppUpdateUiState.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = ui.shizukuDownloadingFmt.format(
                                        u.release.tagName,
                                        (u.progress * 100).toInt(),
                                        AppUpdateManager.formatApkSizeLabel(u.downloadedBytes, strings.language)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                ExpressiveWaveProgressBar(progress = u.progress)
                            }
                        }
                        is AppUpdateUiState.Verifying -> {
                            ExpressiveLoadingPulse(ui.shizukuVerifyingFmt.format(u.release.tagName))
                        }
                        is AppUpdateUiState.InstallingViaShizuku -> {
                            ExpressiveLoadingPulse(ui.shizukuInstallingFmt.format(u.release.tagName))
                        }
                        is AppUpdateUiState.UpToDate -> {
                            Text(
                                text = ui.shizukuUpToDateFmt.format(u.currentVersion, u.latestTag),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.successColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        is AppUpdateUiState.UpdateAvailable -> {
                            val availShape = styleShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(availShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), availShape)
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), availShape)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${u.release.tagName} (${AppUpdateManager.formatApkSizeLabel(u.release.apkSizeBytes, strings.language)})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (u.release.sha256DownloadUrl != null) {
                                            ExpressiveBadgeChip(
                                                text = ui.shizukuSha256Verified,
                                                color = tokens.successColor,
                                                selected = true
                                            )
                                        }
                                    }
                                    if (u.release.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = u.release.releaseNotes.take(240),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isShizukuConnected) {
                                        ExpressiveGradientButton(
                                            text = "${strings.shizukuInstallUpdatePrefix} ${u.release.tagName}",
                                            icon = Icons.Default.SystemUpdate,
                                            enabled = !isUpdateBusy && !isShizukuToolBusy,
                                            onClick = { viewModel.installAppUpdateViaShizuku(u.release) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("shizuku_install_update_button")
                                        )
                                    } else {
                                        ExpressiveGradientButton(
                                            text = "${V61Translations.downloadApkBrowserBtn(strings.language)} (${u.release.tagName})",
                                            icon = Icons.Default.OpenInBrowser,
                                            enabled = !isUpdateBusy,
                                            onClick = {
                                                val url = u.release.apkDownloadUrl.ifBlank { u.release.htmlUrl }
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("browser_download_update_button")
                                        )
                                        Text(
                                            text = V61Translations.homeUpdateActionHint(strings.language),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        is AppUpdateUiState.Installed -> {
                            Text(
                                text = "${u.release.tagName} (${u.detail})",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.successColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        is AppUpdateUiState.Error -> {
                            Text(
                                text = "${ui.shizukuErrorPrefix} ${u.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.dangerColor
                            )
                        }
                        else -> Unit
                    }

                    ExpressiveGradientButton(
                        text = if (isUpdateBusy) strings.shizukuCheckingUpdatesBtn else strings.shizukuCheckUpdatesBtn,
                        icon = Icons.Default.CloudDownload,
                        enabled = !isUpdateBusy && !isShizukuToolBusy,
                        onClick = { viewModel.checkForAppUpdate(forceIgnoreObtainium = obtainiumStatus.isInstalled) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shizuku_check_update_button")
                    )
                }
            }
        }
    }
}
