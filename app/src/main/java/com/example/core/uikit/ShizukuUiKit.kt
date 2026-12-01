package com.example.core.uikit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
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
    val canPostPromoted by viewModel.canPostPromotedLiveUpdates.collectAsStateWithLifecycle()
    val isLiveUpdateSupported = LiveUpdatesManager.isAndroid16LiveUpdatesSupported()

    LaunchedEffect(Unit) {
        viewModel.refreshShizukuStatus()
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

        val statusSummary = when (val s = shizukuState) {
            is ShizukuConnectionState.Connected ->
                "Shizuku v${s.shizukuVersion} (${s.privilegeLabel}) — Permissions, Doze Whitelist, Active Bucket, Cache Trim, AOT, Diagnostics & In-App Updater unlocked."
            is ShizukuConnectionState.PermissionRequired ->
                "Shizuku v${s.shizukuVersion} is running. Tap '${strings.shizukuBtnGrantPerm}' to authorize."
            is ShizukuConnectionState.NotRunning ->
                "Shizuku is installed but not running. Start Shizuku via Wireless Debugging or Root, then rescan."
            is ShizukuConnectionState.NotInstalled ->
                "Shizuku is not installed. Power tools and in-app GitHub Releases updates require Shizuku."
            is ShizukuConnectionState.Unsupported -> s.reason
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
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, tokens.successColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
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
                            text = shizukuDiag?.let { "UID ${it.serviceUid} / ${it.selinuxMode}" } ?: "Ready",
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
                                text = "Perm: ${diag.grantedPermissionsCount}/${diag.totalPermissionsCount}",
                                color = if (diag.grantedPermissionsCount >= diag.totalPermissionsCount) tokens.successColor else tokens.warningColor,
                                selected = diag.grantedPermissionsCount >= diag.totalPermissionsCount
                            )
                            ExpressiveBadgeChip(
                                text = if (diag.batteryWhitelisted) "Doze: Exempt" else "Doze: Restricted",
                                color = if (diag.batteryWhitelisted) tokens.successColor else tokens.warningColor,
                                selected = diag.batteryWhitelisted
                            )
                            ExpressiveBadgeChip(
                                text = "Bucket: ${diag.standbyBucket}",
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            ExpressiveBadgeChip(
                                text = "DEX: ${diag.dexCompileStatus}",
                                color = MaterialTheme.colorScheme.primary
                            )
                            ExpressiveBadgeChip(
                                text = "Installer: ${diag.installerPackage}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (isShizukuToolBusy) {
                        ExpressiveLoadingPulse("Executing Shizuku privileged command...")
                    }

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
                                        ClipboardUtils.copyText(context, "Shizuku Diagnostics", report)
                                        viewModel.showToast("Shizuku diagnostics report copied")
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
                        Switch(
                            checked = uiState.prefs.shizukuAutoCheckUpdates,
                            onCheckedChange = { viewModel.setShizukuAutoCheckUpdates(it) },
                            modifier = Modifier.testTag("shizuku_auto_check_switch")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when (val u = updateState) {
                is AppUpdateUiState.Checking -> {
                    ExpressiveLoadingPulse("Checking GitHub Releases...")
                }
                is AppUpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${u.release.tagName} ${(u.progress * 100).toInt()}% (${AppUpdateManager.formatApkSizeLabel(u.downloadedBytes)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ExpressiveWaveProgressBar(progress = u.progress)
                    }
                }
                is AppUpdateUiState.Verifying -> {
                    ExpressiveLoadingPulse("Verifying ${u.release.tagName} SHA-256 & signature...")
                }
                is AppUpdateUiState.InstallingViaShizuku -> {
                    ExpressiveLoadingPulse("Installing ${u.release.tagName} via Shizuku...")
                }
                is AppUpdateUiState.UpToDate -> {
                    Text(
                        text = "Up to date (v${u.currentVersion} / Latest ${u.latestTag})",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.successColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                is AppUpdateUiState.UpdateAvailable -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "${u.release.tagName} (${AppUpdateManager.formatApkSizeLabel(u.release.apkSizeBytes)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (u.release.sha256DownloadUrl != null) {
                                    ExpressiveBadgeChip(
                                        text = "SHA-256 Verified",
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
                            ExpressiveGradientButton(
                                text = "${strings.shizukuInstallUpdatePrefix} ${u.release.tagName}",
                                icon = Icons.Default.SystemUpdate,
                                enabled = !isUpdateBusy && !isShizukuToolBusy,
                                onClick = { viewModel.installAppUpdateViaShizuku(u.release) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("shizuku_install_update_button")
                            )
                        }
                    }
                }
                is AppUpdateUiState.Installed -> {
                    Text(
                        text = "${u.release.tagName} installed (${u.detail})",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.successColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                is AppUpdateUiState.Error -> {
                    Text(
                        text = "Error: ${u.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.dangerColor
                    )
                }
                else -> Unit
            }

            Spacer(Modifier.height(8.dp))
            ExpressiveGradientButton(
                text = if (isUpdateBusy) strings.shizukuCheckingUpdatesBtn else strings.shizukuCheckUpdatesBtn,
                icon = Icons.Default.CloudDownload,
                enabled = !isUpdateBusy && !isShizukuToolBusy,
                onClick = { viewModel.checkForAppUpdate() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shizuku_check_update_button")
            )
        }
    }
}
