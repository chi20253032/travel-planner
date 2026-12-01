package com.example.ui.features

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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.service.AppUpdateManager
import com.example.service.AppUpdateUiState
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuConnectionState
import com.example.ui.viewmodel.TravelViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShizukuUpdaterCard(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLiquidGlassTokens.current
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
        cornerRadius = 24.dp,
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
                        text = "Shizuku パワースイート ＆ 自動更新",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "現在: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ExpressiveBadgeChip(
                text = if (isShizukuConnected) "Shizuku連携済" else "未連携",
                color = if (isShizukuConnected) tokens.successColor else tokens.warningColor,
                selected = isShizukuConnected
            )
        }

        Spacer(Modifier.height(10.dp))

        val statusSummary = when (val s = shizukuState) {
            is ShizukuConnectionState.Connected ->
                "Shizuku v${s.shizukuVersion} と連携中 (${s.privilegeLabel})。権限一括付与・省電力除外・AOT高速化・アプリ内サイレント更新がすべて解放されています。"
            is ShizukuConnectionState.PermissionRequired ->
                "Shizuku (v${s.shizukuVersion}) が起動中です。「Shizuku権限を連携」をタップして許可してください。"
            is ShizukuConnectionState.NotRunning ->
                "Shizuku アプリは導入済みですがサービスが停止中です。Shizuku を起動してから再確認してください。"
            is ShizukuConnectionState.NotInstalled ->
                "Shizuku が未導入です。パワーツールおよびアプリ内アップデートは Shizuku 連携時のみ利用可能です。"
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
                is ShizukuConnectionState.Connected -> "連携状態を再確認"
                is ShizukuConnectionState.PermissionRequired -> "Shizuku権限を連携"
                is ShizukuConnectionState.NotRunning -> "Shizukuを起動"
                is ShizukuConnectionState.NotInstalled -> "Shizukuを入手"
                is ShizukuConnectionState.Unsupported -> "Shizukuを再確認"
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
                text = "再スキャン",
                icon = Icons.Default.Refresh,
                onClick = { viewModel.refreshShizukuStatus() },
                modifier = Modifier.testTag("shizuku_refresh_button")
            )
            if (isLiveUpdateSupported) {
                ExpressiveTonalButton(
                    text = if (canPostPromoted) "Android 16 昇格通知: 許可済" else "Android 16 昇格通知を設定",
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
                modifier = Modifier.fillMaxWidth().testTag("inapp_updater_locked_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Shizuku連携ロック",
                        tint = tokens.warningColor
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shizuku 特権ツール ＆ アプリ内アップデートは連携時のみ有効",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Shizuku 連携を完了すると、ワンタップ権限付与・バッテリー最適化除外・AOT高速化・実機診断・GitHub Releases アプリ内更新がすべて解放されます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Super-Strengthened Shizuku Power Tools Panel
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, tokens.successColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("shizuku_power_tools_panel")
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
                            text = "Shizuku 特権パワーツール",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.successColor
                        )
                        ExpressiveBadgeChip(
                            text = shizukuDiag?.let { "UID ${it.serviceUid} / ${it.selinuxMode}" } ?: "診断待機",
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
                                text = "権限: ${diag.grantedPermissionsCount}/${diag.totalPermissionsCount}",
                                color = if (diag.grantedPermissionsCount >= diag.totalPermissionsCount) tokens.successColor else tokens.warningColor,
                                selected = diag.grantedPermissionsCount >= diag.totalPermissionsCount
                            )
                            ExpressiveBadgeChip(
                                text = if (diag.batteryWhitelisted) "省電力除外: ON" else "省電力除外: OFF",
                                color = if (diag.batteryWhitelisted) tokens.successColor else tokens.warningColor,
                                selected = diag.batteryWhitelisted
                            )
                            ExpressiveBadgeChip(
                                text = "DEX: ${diag.dexCompileStatus}",
                                color = MaterialTheme.colorScheme.primary
                            )
                            ExpressiveBadgeChip(
                                text = "導入元: ${diag.installerPackage}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (isShizukuToolBusy) {
                        ExpressiveLoadingPulse("Shizuku 特権コマンドを実行中...")
                    }

                    val batteryWhitelisted = shizukuDiag?.batteryWhitelisted == true
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveTonalButton(
                            text = "権限を一括自動付与",
                            icon = Icons.Default.VerifiedUser,
                            tint = tokens.successColor,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.grantAllPermissionsViaShizuku() },
                            modifier = Modifier.testTag("shizuku_grant_all_perms_button")
                        )
                        ExpressiveTonalButton(
                            text = if (batteryWhitelisted) "省電力除外を解除" else "省電力から除外 (常駐安定)",
                            icon = Icons.Default.BatteryChargingFull,
                            tint = if (batteryWhitelisted) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.setBatteryOptimizationWhitelistViaShizuku(!batteryWhitelisted) },
                            modifier = Modifier.testTag("shizuku_battery_whitelist_button")
                        )
                        ExpressiveTonalButton(
                            text = "AOT高速化 (speed-profile)",
                            icon = Icons.Default.Speed,
                            tint = MaterialTheme.colorScheme.secondary,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.optimizeAppDexViaShizuku() },
                            modifier = Modifier.testTag("shizuku_optimize_dex_button")
                        )
                        ExpressiveTonalButton(
                            text = "実機診断を更新",
                            icon = Icons.Default.Bolt,
                            enabled = !isShizukuToolBusy && !isUpdateBusy,
                            onClick = { viewModel.refreshShizukuDiagnostics() },
                            modifier = Modifier.testTag("shizuku_refresh_diagnostics_button")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // In-App Updater Section — Strictly enabled ONLY when Shizuku is connected
            when (val u = updateState) {
                is AppUpdateUiState.Checking -> {
                    ExpressiveLoadingPulse("GitHub Releases の最新バージョンを確認中...")
                }
                is AppUpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${u.release.tagName} をダウンロード中... ${(u.progress * 100).toInt()}% (${AppUpdateManager.formatApkSizeLabel(u.downloadedBytes)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ExpressiveWaveProgressBar(progress = u.progress)
                    }
                }
                is AppUpdateUiState.Verifying -> {
                    ExpressiveLoadingPulse("${u.release.tagName} の SHA-256 ハッシュとパッケージ署名を検証中...")
                }
                is AppUpdateUiState.InstallingViaShizuku -> {
                    ExpressiveLoadingPulse("Shizuku 権限で ${u.release.tagName} をインストール中...")
                }
                is AppUpdateUiState.UpToDate -> {
                    Text(
                        text = "最新バージョンです (現在: v${u.currentVersion} / 公開最新: ${u.latestTag})",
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
                            Text(
                                text = "新バージョン利用可能: ${u.release.tagName} (${AppUpdateManager.formatApkSizeLabel(u.release.apkSizeBytes)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (u.release.releaseNotes.isNotBlank()) {
                                Text(
                                    text = u.release.releaseNotes.take(220),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExpressiveGradientButton(
                                text = "Shizukuで ${u.release.tagName} へアップデート",
                                icon = Icons.Default.SystemUpdate,
                                enabled = !isUpdateBusy && !isShizukuToolBusy,
                                onClick = { viewModel.installAppUpdateViaShizuku(u.release) },
                                modifier = Modifier.fillMaxWidth().testTag("shizuku_install_update_button")
                            )
                        }
                    }
                }
                is AppUpdateUiState.Installed -> {
                    Text(
                        text = "${u.release.tagName} の更新を適用しました (${u.detail})",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.successColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                is AppUpdateUiState.Error -> {
                    Text(
                        text = "エラー: ${u.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.dangerColor
                    )
                }
                else -> Unit
            }

            Spacer(Modifier.height(8.dp))
            ExpressiveGradientButton(
                text = if (isUpdateBusy) "アップデート処理中..." else "GitHub Releases で更新を確認",
                icon = Icons.Default.CloudDownload,
                enabled = !isUpdateBusy && !isShizukuToolBusy,
                onClick = { viewModel.checkForAppUpdate() },
                modifier = Modifier.fillMaxWidth().testTag("shizuku_check_update_button")
            )
        }
    }
}
