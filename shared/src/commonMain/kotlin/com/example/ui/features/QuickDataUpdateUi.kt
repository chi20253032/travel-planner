package com.example.ui.features

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformFormatDateYmdHm
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.delay

@Composable
fun QuickDataUpdateStartupOverlay(
    phase: QuickDataUpdatePhase,
    currentRevision: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val isJa = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA
    val visible = phase !is QuickDataUpdatePhase.Idle

    LaunchedEffect(phase) {
        when (phase) {
            is QuickDataUpdatePhase.Completed -> {
                delay(if (phase.wasUpdated) 1300L else 650L)
                onDismiss()
            }
            is QuickDataUpdatePhase.OfflineFallback -> {
                delay(850L)
                onDismiss()
            }
            else -> Unit
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val progress = when (phase) {
            is QuickDataUpdatePhase.Idle -> 0f
            is QuickDataUpdatePhase.Checking -> phase.progress
            is QuickDataUpdatePhase.Downloading -> phase.progress
            is QuickDataUpdatePhase.Applying -> phase.progress
            is QuickDataUpdatePhase.Completed -> 1f
            is QuickDataUpdatePhase.OfflineFallback -> 1f
        }
        val title = when (phase) {
            is QuickDataUpdatePhase.Completed -> if (phase.wasUpdated) {
                if (isJa) "データ更新完了" else "Data Updated"
            } else {
                if (isJa) "データは最新です" else "Data Up to Date"
            }
            is QuickDataUpdatePhase.OfflineFallback -> if (isJa) "オフラインモード" else "Offline Cache Active"
            else -> if (isJa) "データ更新チェック" else "Checking Data Update"
        }
        val statusText = when (phase) {
            is QuickDataUpdatePhase.Checking -> if (isJa) "軽量データマニフェストを確認中..." else "Checking lightweight data manifest..."
            is QuickDataUpdatePhase.Downloading -> if (isJa) {
                "差分データを取得中 (${QuickDataUpdateService.formatBytes(phase.sizeBytes)})..."
            } else {
                "Downloading patch (${QuickDataUpdateService.formatBytes(phase.sizeBytes)})..."
            }
            is QuickDataUpdatePhase.Applying -> if (isJa) "データを反映しています..." else "Applying data update..."
            is QuickDataUpdatePhase.Completed -> when {
                phase.remoteMissing -> if (isJa) "同梱データで起動します" else "Using bundled data"
                phase.wasUpdated -> if (isJa) {
                    "${QuickDataUpdateService.formatBytes(phase.sizeBytes)} · ${phase.elapsedMs}ms で更新しました"
                } else {
                    "Updated ${QuickDataUpdateService.formatBytes(phase.sizeBytes)} in ${phase.elapsedMs}ms"
                }
                else -> if (isJa) {
                    "確認完了 (${phase.elapsedMs}ms)"
                } else {
                    "Verified in ${phase.elapsedMs}ms"
                }
            }
            is QuickDataUpdatePhase.OfflineFallback -> if (isJa) {
                "通信できないためローカルデータを使用します"
            } else {
                "Using cached local data"
            }
            is QuickDataUpdatePhase.Idle -> ""
        }
        val revisionLabel = when (phase) {
            is QuickDataUpdatePhase.Downloading -> phase.revision
            is QuickDataUpdatePhase.Applying -> phase.revision
            is QuickDataUpdatePhase.Completed -> phase.revision
            is QuickDataUpdatePhase.OfflineFallback -> phase.revision
            else -> currentRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
        }
        val noticeText = (phase as? QuickDataUpdatePhase.Completed)?.notice.orEmpty()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable { onDismiss() }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                cornerRadius = 28.dp,
                strong = true,
                glowAccent = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .testTag("quick_data_update_overlay")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveBadgeChip(
                        text = "Rev. $revisionLabel",
                        glyph = "sparkles",
                        selected = phase is QuickDataUpdatePhase.Completed,
                        color = if (phase is QuickDataUpdatePhase.OfflineFallback) tokens.warningColor else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                ExpressiveWaveProgressBar(
                    progress = progress,
                    height = 10.dp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (noticeText.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.tapToSkip,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickDataUpdateCard(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val phase by controller.quickDataUpdatePhase.collectAsState()
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val isJa = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA

    val isBusy = phase is QuickDataUpdatePhase.Checking ||
        phase is QuickDataUpdatePhase.Downloading ||
        phase is QuickDataUpdatePhase.Applying
    val progress = when (val currentPhase = phase) {
        is QuickDataUpdatePhase.Checking -> currentPhase.progress
        is QuickDataUpdatePhase.Downloading -> currentPhase.progress
        is QuickDataUpdatePhase.Applying -> currentPhase.progress
        is QuickDataUpdatePhase.Completed -> 1f
        else -> 0f
    }
    val rev = state.prefs.dataRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
    val updatedText = if (state.prefs.lastDataUpdateAt > 0L) {
        platformFormatDateYmdHm(state.prefs.lastDataUpdateAt)
    } else {
        if (isJa) "未確認" else "Not checked yet"
    }

    LiquidGlassCard(cornerRadius = 28.dp, modifier = modifier.testTag("quick_data_update_card")) {
        ExpressiveSectionHeader(
            title = if (isJa) "クイックデータ更新" else "Quick Data Update",
            subtitle = if (isJa) {
                "アプリ再インストール不要で軽量設定・案内データを即反映"
            } else {
                "Fast lightweight config & notice refresh without reinstalling"
            },
            emoji = "sparkles"
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveBadgeChip(
                text = "Rev. $rev",
                glyph = "check_shield",
                selected = true
            )
            ExpressiveBadgeChip(
                text = if (isJa) "最終確認: $updatedText" else "Last: $updatedText",
                glyph = "calendar"
            )
            if (state.prefs.lastDataUpdateBytes > 0L) {
                ExpressiveBadgeChip(
                    text = QuickDataUpdateService.formatBytes(state.prefs.lastDataUpdateBytes),
                    glyph = "sparkles",
                    color = tokens.successColor
                )
            }
        }
        if (state.prefs.dataUpdateNotice.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.prefs.dataUpdateNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isBusy) {
            Spacer(Modifier.height(10.dp))
            ExpressiveWaveProgressBar(progress = progress, height = 10.dp)
        }
        Spacer(Modifier.height(10.dp))
        ExpressiveTonalButton(
            text = if (isBusy) {
                if (isJa) "確認中..." else "Checking..."
            } else {
                if (isJa) "今すぐデータ更新を確認" else "Check Data Update"
            },
            icon = if (isBusy) Icons.Default.CloudDownload else Icons.Default.Refresh,
            enabled = !isBusy,
            onClick = { controller.runQuickDataUpdate(manual = true) },
            modifier = Modifier.fillMaxWidth().testTag("quick_data_update_btn")
        )
    }
}
