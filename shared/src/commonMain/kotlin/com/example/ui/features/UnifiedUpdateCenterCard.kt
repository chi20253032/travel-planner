package com.example.ui.features

import com.example.core.designsystem.titleWeight
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import com.example.core.uikit.ExpressiveGlassDivider
import androidx.compose.material3.MaterialTheme
import com.example.core.uikit.StyledSurface
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.i18n.SaidText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformFormatDateYmdHm
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.isDesktopPlatform
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.service.AppUpdateUiState
import com.example.service.DataUpdateCodec
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.RemotePackIds
import com.example.shared.AppBuildInfo
import com.example.ui.state.TravelPlannerController

/**
 * Unified Update Center combining lightweight differential Data Updates (SDUI theme + 4 SHA-256 packs)
 * and App Body Updates (Android APK/Shizuku/Obtainium or Desktop Windows releases) in a single card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedUpdateCenterCard(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val dataPhase by controller.quickDataUpdatePhase.collectAsState()
    val appUpdateState by controller.appUpdateState.collectAsState()
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val language = strings.language
    val isJa = AppLanguage.resolveEffective(language) == AppLanguage.JA
    val isDesktop = isDesktopPlatform

    val sduiTheme = remember(state.prefs.dataUpdateSduiJson) {
        DataUpdateCodec.decodeTheme(state.prefs.dataUpdateSduiJson)
    }
    val contentBundle = remember(state.prefs.cachedDataPacksJson) {
        DataUpdateCodec.decodeBundle(state.prefs.cachedDataPacksJson)
    }

    val isDataBusy = dataPhase is QuickDataUpdatePhase.Checking ||
        dataPhase is QuickDataUpdatePhase.Downloading ||
        dataPhase is QuickDataUpdatePhase.Applying
    val isAppBusy = appUpdateState is AppUpdateUiState.Checking ||
        appUpdateState is AppUpdateUiState.Downloading ||
        appUpdateState is AppUpdateUiState.Verifying ||
        appUpdateState is AppUpdateUiState.InstallingViaShizuku
    val isAnyBusy = isDataBusy || isAppBusy

    val rev = state.prefs.dataRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
    val updatedText = if (state.prefs.lastDataUpdateAt > 0L) {
        platformFormatDateYmdHm(state.prefs.lastDataUpdateAt)
    } else {
        if (isJa) "未確認" else "Not checked"
    }

    LiquidGlassCard(cornerRadius = 28.dp, strong = true, modifier = modifier.testTag("unified_update_center_card")) {
        ExpressiveSectionHeader(
            title = if (isJa) "アップデートセンター" else "Update Center",
            subtitle = if (isJa) {
                "軽量データ更新（画面着せ替え・パック）とアプリ本体更新をまとめて管理"
            } else {
                "Manage quick data updates (SDUI theme & packs) and app updates in one place"
            },
            emoji = "sparkles"
        )
        Spacer(Modifier.height(10.dp))

        // Summary status pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveBadgeChip(
                text = "App v${AppBuildInfo.APP_VERSION_NAME}",
                glyph = "check_shield",
                selected = true
            )
            ExpressiveBadgeChip(
                text = "Data Rev. $rev",
                glyph = "sparkles",
                color = tokens.successColor
            )
            ExpressiveBadgeChip(
                text = if (isJa) "最終: $updatedText" else "Last: $updatedText",
                glyph = "calendar"
            )
        }

        Spacer(Modifier.height(12.dp))
        ExpressiveGradientButton(
            text = when {
                isAnyBusy -> if (isJa) "更新を確認中..." else "Checking Updates..."
                else -> if (isJa) "データ＋アプリを一括確認" else "Check Data & App Updates"
            },
            icon = if (isAnyBusy) Icons.Default.CloudDownload else Icons.Default.Refresh,
            enabled = !isAnyBusy,
            onClick = {
                controller.runQuickDataUpdate(manual = true)
                controller.checkForAppUpdate(forceIgnoreObtainium = false)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("unified_update_check_btn")
        )

        // SECTION 1: Data Update + SDUI Theme Controls
        Spacer(Modifier.height(14.dp))
        ExpressiveGlassDivider()
        Spacer(Modifier.height(12.dp))

        Text(
            text = if (isJa) "データ更新（本体再インストール不要）" else "Quick Data Update (No Reinstall)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isJa) {
                "更新画面テーマ: ${sduiTheme.themeId} · ${sduiTheme.resolveLayout().name} / ${sduiTheme.resolveMotif().name}"
            } else {
                "Update Screen: ${sduiTheme.themeId} · ${sduiTheme.resolveLayout().name} / ${sduiTheme.resolveMotif().name}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isDataBusy) {
            val p = when (val ph = dataPhase) {
                is QuickDataUpdatePhase.Checking -> ph.progress
                is QuickDataUpdatePhase.Downloading -> ph.progress
                is QuickDataUpdatePhase.Applying -> ph.progress
                else -> 0f
            }
            Spacer(Modifier.height(8.dp))
            ExpressiveWaveProgressBar(progress = p, height = 10.dp)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveTonalButton(
                text = if (isJa) "画面をプレビュー" else "Preview Screen",
                icon = Icons.Default.Palette,
                onClick = { controller.previewSduiUpdateScreen() },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sdui_preview_btn")
            )
            ExpressiveTonalButton(
                text = if (isJa) "データのみ確認" else "Data Only",
                icon = Icons.Default.Refresh,
                enabled = !isDataBusy,
                onClick = { controller.runQuickDataUpdate(manual = true) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("quick_data_update_btn")
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = if (isJa) "更新画面を標準デザインに戻す" else "Use Default Update Screen",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isJa) "配信テーマを使わずシンプルな表示で固定します" else "Override remote SDUI theme with default glass card",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveGlassSwitch(
                checked = state.prefs.useDefaultUpdateScreen,
                onCheckedChange = { controller.setUseDefaultUpdateScreen(it) },
                modifier = Modifier.testTag("sdui_reset_default_toggle")
            )
        }

        // Delivered pack status badges
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RemotePackIds.ALL.forEach { packId ->
                val status = contentBundle.packStatuses[packId]
                val label = when (packId) {
                    RemotePackIds.TEMPLATES -> if (isJa) "テンプレ" else "Templates"
                    RemotePackIds.SEASONAL_SPOTS -> if (isJa) "季節スポット" else "Spots"
                    RemotePackIds.SHIORI_AI_PROMPTS -> if (isJa) "AI/しおり" else "AI/Shiori"
                    RemotePackIds.NOTICES -> if (isJa) "お知らせ" else "Notices"
                    else -> packId
                }
                val suffix = if (status != null) {
                    " ✓ ${QuickDataUpdateService.formatBytes(status.sizeBytes)}"
                } else {
                    if (isJa) " 未取得" else " -"
                }
                ExpressiveBadgeChip(
                    text = "$label$suffix",
                    selected = status?.verifiedSha256 == true,
                    color = if (status?.verifiedSha256 == true) tokens.successColor else MaterialTheme.colorScheme.outline
                )
            }
        }

        if (contentBundle.lastChanges.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = (if (isJa) "前回の更新で増えたもの: " else "Last update: ") + dataChangesText(contentBundle.lastChanges, isJa),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Remote notices
        val remoteNotices = contentBundle.notices.notices
        if (remoteNotices.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            remoteNotices.take(2).forEach { notice ->
                StyledSurface(
                    shape = styleShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = notice.localizedTitle(language),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = notice.localizedBody(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (state.prefs.dataUpdateNotice.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.prefs.dataUpdateNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Quick actions for delivered templates & seasonal spots
        if (contentBundle.templates.blueprints.isNotEmpty() || contentBundle.seasonalSpots.spots.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isJa) "配信コンテンツを使う" else "Use Delivered Content",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            var showAllContent by remember { mutableStateOf(false) }
            val spots = remember(contentBundle) {
                contentBundle.spotsFor(platformCurrentDateIso().split('-').getOrNull(1)?.toIntOrNull() ?: 1)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                contentBundle.templates.blueprints.take(if (showAllContent) 24 else 2).forEach { bp ->
                    ExpressiveTonalButton(
                        text = bp.title.take(18),
                        icon = Icons.Default.Add,
                        onClick = { controller.createPlanFromRemoteTemplate(bp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("remote_blueprint_${bp.id}")
                    )
                }
                contentBundle.templates.packingPresets.take(if (showAllContent) 24 else 2).forEach { preset ->
                    ExpressiveTonalButton(
                        text = preset.label,
                        icon = Icons.Default.Add,
                        onClick = { controller.applyRemotePackingPreset(preset.items, preset.label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("remote_packing_${preset.id}")
                    )
                }
                spots.take(if (showAllContent) 60 else 3).forEach { spot ->
                    ExpressiveTonalButton(
                        text = if (isJa) "行きたい追加: ${spot.name.take(10)}" else "Add: ${spot.name.take(10)}",
                        icon = Icons.Default.Add,
                        onClick = { controller.addRemoteSeasonalSpotToWish(spot) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("remote_spot_${spot.id}")
                    )
                }
                ExpressiveTonalButton(
                    text = if (showAllContent) (if (isJa) "たたむ" else "Show less") else (if (isJa) "すべて見る" else "Show all"),
                    icon = Icons.Default.Refresh,
                    onClick = { showAllContent = !showAllContent },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("remote_show_all")
                )
            }
        }

        // SECTION 2: App Body Update (GitHub Releases / Shizuku / Obtainium / Desktop)
        Spacer(Modifier.height(14.dp))
        ExpressiveGlassDivider()
        Spacer(Modifier.height(12.dp))

        Text(
            text = if (isDesktop) {
                if (isJa) "アプリ本体更新（Windows版 / GitHub Releases）" else "App Update (Windows / GitHub Releases)"
            } else {
                if (isJa) "アプリ本体更新（Android APK / Shizuku・Obtainium）" else "App Update (Android APK / Shizuku・Obtainium)"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))

        when (val upd = appUpdateState) {
            is AppUpdateUiState.Idle -> Text(
                text = if (isJa) "現在 v${AppBuildInfo.APP_VERSION_NAME} を使用中。「一括確認」で最新版をチェックできます。"
                else "Running v${AppBuildInfo.APP_VERSION_NAME}. Tap Check Updates above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is AppUpdateUiState.Checking -> {
                ExpressiveWaveProgressBar(progress = 0.45f, height = 8.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isJa) "GitHub Releases を確認中..." else "Checking GitHub Releases...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is AppUpdateUiState.UpToDate -> Text(
                text = if (isJa) "アプリ本体は最新です (${upd.latestTag})" else "App is up to date (${upd.latestTag})",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.successColor,
                fontWeight = FontWeight.SemiBold
            )
            is AppUpdateUiState.ManagedByObtainium -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isJa) "Obtainium による更新管理が有効です" else "Updates are managed by Obtainium",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExpressiveTonalButton(
                    text = if (isJa) "Obtainium を開く" else "Open Obtainium",
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = { controller.openObtainiumApp() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("unified_open_obtainium_btn")
                )
            }
            is AppUpdateUiState.UpdateAvailable -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isJa) "最新版 ${upd.release.tagName} が利用可能です（現在 v${upd.currentVersion}）"
                    else "New version ${upd.release.tagName} available (current v${upd.currentVersion})",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.successColor,
                    fontWeight = titleWeight()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = if (isJa) "更新をインストール" else "Install Update",
                        icon = Icons.Default.SystemUpdate,
                        onClick = { controller.installAppUpdate(upd.release) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("unified_install_app_update_btn")
                    )
                    ExpressiveTonalButton(
                        text = if (isJa) "リリース詳細" else "Release Notes",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { controller.openUpdateReleasePage(upd.release) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("unified_release_notes_btn")
                    )
                }
            }
            is AppUpdateUiState.Downloading -> {
                ExpressiveWaveProgressBar(progress = upd.progress.coerceIn(0f, 1f), height = 8.dp)
                Text(
                    text = if (isJa) "ダウンロード中... ${(upd.progress * 100).toInt()}%"
                    else "Downloading... ${(upd.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            is AppUpdateUiState.Verifying -> Text(
                text = if (isJa) "APK / ハッシュを検証中..." else "Verifying package...",
                style = MaterialTheme.typography.bodySmall
            )
            is AppUpdateUiState.InstallingViaShizuku -> Text(
                text = if (isJa) "Shizuku 経由でインストール中..." else "Installing via Shizuku...",
                style = MaterialTheme.typography.bodySmall
            )
            is AppUpdateUiState.Installed -> Text(
                text = if (isJa) "更新完了: ${upd.release.tagName}" else "Installed: ${upd.release.tagName}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.successColor
            )
            is AppUpdateUiState.LockedRequiresShizuku -> Text(
                text = if (isJa) "サイレント更新には Shizuku の接続が必要です" else "Shizuku connection required for silent install",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.warningColor
            )
            is AppUpdateUiState.Error -> Text(
                text = upd.message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.dangerColor
            )
        }
    }
}
