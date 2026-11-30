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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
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
    val updateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val isLiveUpdateSupported = LiveUpdatesManager.isAndroid16LiveUpdatesSupported()
    val canPostPromoted = LiveUpdatesManager.canPostPromotedLiveUpdates(context)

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
                        text = "Shizuku連携 ＆ アプリ内アップデート",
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
                "Shizuku v${s.shizukuVersion} と正常に連携中 (${s.privilegeLabel})。GitHub Releases からのアプリ内サイレントアップデートが利用できます。"
            is ShizukuConnectionState.PermissionRequired ->
                "Shizuku (v${s.shizukuVersion}) が起動中です。「Shizuku権限を連携」をタップして許可してください。"
            is ShizukuConnectionState.NotRunning ->
                "Shizuku アプリは導入済みですがサービスが停止中です。Shizuku を起動してから再確認してください。"
            is ShizukuConnectionState.NotInstalled ->
                "Shizuku が未導入です。アプリ内アップデートは Shizuku 連携時のみ利用可能です。"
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
                        viewModel.showToast("Shizuku 連携状態を再確認しました")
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

        // In-App Updater Section — Strictly enabled ONLY when Shizuku is connected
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
                            text = "アプリ内アップデートは Shizuku 連携時のみ有効",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "上のボタンから Shizuku の権限連携を完了すると、GitHub Releases からの自動ダウンロード・SHA-256検証・アプリ内更新が解放されます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            when (val u = updateState) {
                is AppUpdateUiState.Checking -> {
                    ExpressiveLoadingPulse("GitHub Releases の最新バージョンを確認中...")
                }
                is AppUpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${u.release.tagName} をダウンロード中... ${(u.progress * 100).toInt()}% (${u.downloadedBytes / 1024}KB)",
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
                                text = "新バージョン利用可能: ${u.release.tagName} (${u.release.apkSizeBytes / (1024 * 1024)}MB)",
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
                                enabled = !isUpdateBusy,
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
                enabled = !isUpdateBusy,
                onClick = { viewModel.checkForAppUpdate() },
                modifier = Modifier.fillMaxWidth().testTag("shizuku_check_update_button")
            )
        }
    }
}
