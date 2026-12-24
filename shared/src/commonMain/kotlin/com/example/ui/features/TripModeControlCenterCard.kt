package com.example.ui.features

import com.example.core.designsystem.styleShape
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.isDesktopPlatform
import com.example.domain.AuditSeverity
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformFormatHms
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripAutoMode
import com.example.domain.TripReminders
import com.example.domain.TripBrightnessTheme
import com.example.domain.TripColor
import com.example.domain.TripTextSize
import com.example.domain.tripLook
import kotlinx.coroutines.delay
import com.example.domain.TripModeEngine
import com.example.domain.TripModePreset
import com.example.service.ShizukuConnectionState
import com.example.ui.state.TravelPlannerController

/**
 * Compact live bar displayed on HomeDashboardScreen when Trip Mode is active
 * (or offers 1-tap launch when ready for tomorrow's trip).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripModeLiveBanner(
    controller: TravelPlannerController,
    onOpenControlCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val shizukuState by controller.shizukuState.collectAsState()
    val isBusy by controller.isShizukuToolBusy.collectAsState()
    val tokens = LocalLiquidGlassTokens.current

    val enabled = state.prefs.tripModeEnabled
    val preset = TripModePreset.fromCode(state.prefs.tripModePreset)
    val isShizukuConnected = shizukuState is ShizukuConnectionState.Connected
    val hasSnapshot = state.prefs.tripModeSnapshotJson.isNotBlank()

    val tightBuffers = remember(state.timeline, state.prefs.expDepartureBufferRadar) {
        if (state.prefs.expDepartureBufferRadar) TripModeEngine.findTightBuffers(state.timeline) else emptyList()
    }

    var nowMs by remember { mutableStateOf(platformCurrentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = platformCurrentTimeMillis()
        }
    }
    val progress = remember(state.activePlan, state.timeline, nowMs) {
        TripAutoMode.progressLabel(
            plan = state.activePlan,
            timeline = state.timeline,
            nowMinutes = TripAnalyticsEngine.parseTimeMinutes(platformFormatHms(nowMs)) ?: 0
        )
    }

    LiquidGlassCard(
        cornerRadius = 26.dp,
        strong = enabled,
        glowAccent = enabled,
        modifier = modifier.testTag("trip_mode_live_banner"),
        onClick = onOpenControlCenter
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustomGlyphIcon(
                    glyph = if (enabled) preset.glyph else "travel_plane",
                    size = 24.dp
                )
                Column {
                    Text(
                        text = if (enabled) "旅行中モード ON — ${if (state.prefs.tripSmartMode) "おまかせ・" else ""}${preset.labelJa}" else "旅行中モード（スマホ全体＋アプリ統合）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            enabled && progress != null -> progress
                            enabled && preset == TripModePreset.UI_ONLY -> "見た目だけ旅行仕様です。明るさ・通知・電池の設定は変えていません"
                            enabled && isShizukuConnected -> "Shizuku連携中：画面・通知・省電力を最適化中"
                            enabled -> "アプリ内モード稼働中（Shizuku接続で端末全体も最適化）"
                            isShizukuConnected -> "Shizuku準備完了！出発時に1タップでスマホ全体を旅行モードへ"
                            else -> "出発前チェック・省電力ガラス・画面常時点灯をまとめて管理"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            ExpressiveBadgeChip(
                text = if (enabled) "ON" else "開始",
                color = if (enabled) tokens.successColor else MaterialTheme.colorScheme.primary,
                selected = enabled,
                onClick = {
                    if (isBusy) return@ExpressiveBadgeChip
                    if (enabled) {
                        controller.deactivateTripModeAndRestore()
                    } else {
                        controller.startTripMode()
                    }
                },
                modifier = Modifier.testTag("trip_mode_quick_toggle")
            )
        }

        if (enabled || tightBuffers.isNotEmpty() || hasSnapshot) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (enabled) {
                    ExpressiveTonalButton(
                        text = "おまかせ",
                        enabled = !isBusy,
                        tint = if (state.prefs.tripSmartMode) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.setTripSmartMode(!state.prefs.tripSmartMode) },
                        modifier = Modifier.testTag("trip_mode_banner_smart")
                    )
                    ExpressiveTonalButton(
                        text = "屋外満喫",
                        enabled = !isBusy,
                        tint = if (preset == TripModePreset.OUTDOOR_ACTIVE) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.activateTripModePreset(TripModePreset.OUTDOOR_ACTIVE) },
                        modifier = Modifier.testTag("trip_mode_banner_outdoor")
                    )
                    ExpressiveTonalButton(
                        text = "移動バランス",
                        enabled = !isBusy,
                        tint = if (preset == TripModePreset.TRANSIT_BALANCED) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.activateTripModePreset(TripModePreset.TRANSIT_BALANCED) },
                        modifier = Modifier.testTag("trip_mode_banner_balanced")
                    )
                    ExpressiveTonalButton(
                        text = "電池温存",
                        enabled = !isBusy,
                        tint = if (preset == TripModePreset.BATTERY_SAVER) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.activateTripModePreset(TripModePreset.BATTERY_SAVER) },
                        modifier = Modifier.testTag("trip_mode_banner_saver")
                    )
                }
                if (enabled) {
                    ExpressiveTonalButton(
                        text = "夜・宿",
                        enabled = !isBusy,
                        tint = if (preset == TripModePreset.NIGHT_REST) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.activateTripModePreset(TripModePreset.NIGHT_REST) },
                        modifier = Modifier.testTag("trip_mode_banner_night")
                    )
                    ExpressiveTonalButton(
                        text = "見た目だけ",
                        enabled = !isBusy,
                        tint = if (preset == TripModePreset.UI_ONLY) tokens.successColor else MaterialTheme.colorScheme.primary,
                        onClick = { controller.activateTripModePreset(TripModePreset.UI_ONLY) },
                        modifier = Modifier.testTag("trip_mode_banner_ui_only")
                    )
                }
                if (tightBuffers.isNotEmpty()) {
                    val first = tightBuffers.first()
                    ExpressiveActionChip(
                        text = "乗換タイト ${tightBuffers.size}件 (+15分)",
                        glyph = "bolt",
                        color = tokens.warningColor,
                        selected = true,
                        onClick = {
                            controller.shiftRemainingTimelineToday(first.day, first.fromTimeMinutes, 15)
                        },
                        modifier = Modifier.testTag("trip_mode_tight_buffer_shift")
                    )
                }
                if (hasSnapshot && !enabled) {
                    ExpressiveTonalButton(
                        text = "設定を元に戻す",
                        icon = Icons.Default.Restore,
                        tint = tokens.warningColor,
                        enabled = !isBusy,
                        onClick = { controller.deactivateTripModeAndRestore() },
                        modifier = Modifier.testTag("trip_mode_banner_restore")
                    )
                }
            }
        }
    }
}

/**
 * Full Trip Mode Control Center card (shared KMP) with:
 * - Shizuku whole-phone preset selector + snapshot restore guarantee
 * - Live device status metrics (battery, timeout, brightness, DND, low-power, storage)
 * - Experimental (Beta) opt-in toggles
 * - Pre-trip readiness audit & 1-tap auto-repair
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripModeControlCenterCard(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val shizukuState by controller.shizukuState.collectAsState()
    val systemStatus by controller.systemTripStatus.collectAsState()
    val isBusy by controller.isShizukuToolBusy.collectAsState()
    val tokens = LocalLiquidGlassTokens.current

    val enabled = state.prefs.tripModeEnabled
    val activePreset = TripModePreset.fromCode(state.prefs.tripModePreset)
    val isShizukuConnected = shizukuState is ShizukuConnectionState.Connected
    val hasSnapshot = state.prefs.tripModeSnapshotJson.isNotBlank()

    val audit = remember(state.activePlan, state.timeline, state.checklist, state.foodPlans) {
        TripModeEngine.runPreTripReadinessAudit(
            plan = state.activePlan,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans
        )
    }

    LiquidGlassCard(
        cornerRadius = 28.dp,
        strong = true,
        glowAccent = enabled,
        modifier = modifier.testTag("trip_mode_control_center_card")
    ) {
        ExpressiveSectionHeader(
            title = "旅行中モード Control Center",
            subtitle = if (isShizukuConnected) {
                "Shizukuでスマホ全体とアプリを最適化（いつでも旅行前へ自動復元）"
            } else {
                "アプリ内旅行モード＆出発前安定化ツール"
            },
            emoji = if (enabled) activePreset.glyph else "travel_plane"
        ) {
            ExpressiveBadgeChip(
                text = if (enabled) "稼働中" else "待機中",
                color = if (enabled) tokens.successColor else MaterialTheme.colorScheme.secondary,
                selected = enabled
            )
        }

        Spacer(Modifier.height(12.dp))

        // Master Action Button
        ExpressiveGradientButton(
            text = when {
                isBusy -> "処理中..."
                enabled -> "旅行中モードを終了して元に戻す"
                state.prefs.tripSmartMode || state.prefs.tripAutoPreset.isBlank() -> "旅行中モードをONにする（おまかせ）"
                else -> "旅行中モードをONにする（${TripAutoMode.autoPreset(state.prefs).labelJa}）"
            },
            icon = if (enabled) Icons.Default.Restore else Icons.Default.PowerSettingsNew,
            enabled = !isBusy,
            onClick = {
                if (enabled) {
                    controller.deactivateTripModeAndRestore()
                } else {
                    controller.startTripMode()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("trip_mode_master_toggle")
        )

        Spacer(Modifier.height(10.dp))

        // Preset selector
        Text(
            text = "プリセット切替（元のスマホ設定は上書きせず安全に保持）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveBadgeChip(
                text = "おまかせ",
                glyph = "sparkles",
                color = if (state.prefs.tripSmartMode) tokens.successColor else MaterialTheme.colorScheme.primary,
                selected = state.prefs.tripSmartMode,
                onClick = { if (!isBusy) controller.setTripSmartMode(!(enabled && state.prefs.tripSmartMode)) },
                modifier = Modifier.testTag("trip_mode_smart")
            )
            listOf(
                TripModePreset.OUTDOOR_ACTIVE to "trip_mode_preset_outdoor",
                TripModePreset.TRANSIT_BALANCED to "trip_mode_preset_balanced",
                TripModePreset.BATTERY_SAVER to "trip_mode_preset_saver",
                TripModePreset.NIGHT_REST to "trip_mode_preset_night",
                TripModePreset.UI_ONLY to "trip_mode_preset_ui_only"
            ).forEach { (preset, tag) ->
                val isSelected = enabled && activePreset == preset
                ExpressiveBadgeChip(
                    text = preset.labelJa,
                    glyph = preset.glyph,
                    color = if (isSelected) tokens.successColor else MaterialTheme.colorScheme.primary,
                    selected = isSelected,
                    onClick = {
                        if (!isBusy) controller.activateTripModePreset(preset)
                    },
                    modifier = Modifier.testTag(tag)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (state.prefs.tripSmartMode || !enabled) {
                "おまかせ：移動の予定中は「移動バランス」、22時〜6時は「夜・宿」、電池20%以下は「電池温存」、それ以外は「屋外満喫」に自動で切り替えます"
            } else {
                activePreset.subtitleJa
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))
        TripModeToggleRow(
            title = "旅行の日程に合わせて自動でオン／オフ",
            subtitle = "出発日に「${if (state.prefs.tripSmartMode) "おまかせ" else TripAutoMode.autoPreset(state.prefs).labelJa}」でオン、最終日の翌日にオフ。手動でオフにした旅行では再開しません（予約状況が「検討中」のプランは対象外）",
            checked = state.prefs.tripAutoMode,
            onCheckedChange = { controller.setTripAutoMode(it) },
            testTag = "trip_auto_mode_switch"
        )
        TripModeToggleRow(
            title = "旅行中に予定をお知らせ",
            subtitle = "日程の間だけ、朝に今日の予定、各予定の${TripReminders.LEAD_MINUTES}分前、夜に翌日の予定を通知します（パソコン版はアプリを開いている間だけ）",
            checked = state.prefs.tripReminders,
            onCheckedChange = { controller.setTripReminders(it) },
            testTag = "trip_reminders_switch"
        )
        TripModeToggleRow(
            title = "アプリの見た目も旅行仕様にする",
            subtitle = "旅行中モードの間だけ、下で選んだ色・文字サイズ・明暗で表示します",
            checked = state.prefs.tripAppTheme,
            onCheckedChange = { controller.setTripAppTheme(it) },
            testTag = "trip_app_theme_switch"
        )

        Spacer(Modifier.height(10.dp))
        val look = state.prefs.tripLook
        TripLookRow("旅行カラー", TripColor.entries, look.color, { it.labelJa }, isBusy, "trip_color") {
            controller.setTripLook(look.copy(color = it))
        }
        TripLookRow("文字の大きさ", TripTextSize.entries, look.textSize, { it.labelJa }, isBusy, "trip_text") {
            controller.setTripLook(look.copy(textSize = it))
        }
        TripLookRow("明暗", TripBrightnessTheme.entries, look.theme, { it.labelJa }, isBusy, "trip_theme") {
            controller.setTripLook(look.copy(theme = it))
        }
        if (!isDesktopPlatform) {
            ExpressiveTonalButton(
                text = "クイック設定にボタンを追加",
                onClick = { controller.requestTripModeTile() },
                modifier = Modifier.testTag("trip_mode_add_tile")
            )
        }

        if (!isDesktopPlatform) {
            Spacer(Modifier.height(12.dp))
            val panelShape = styleShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.52f), panelShape)
                    .border(
                        1.dp,
                        if (isShizukuConnected) tokens.successColor.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        panelShape
                    )
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Shizuku連携ステータス",
                                tint = if (isShizukuConnected) tokens.successColor else tokens.warningColor
                            )
                            Text(
                                text = if (isShizukuConnected) "スマホ全体制御: Shizuku接続済み" else "スマホ全体制御: Shizuku未接続",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (isShizukuConnected) {
                            ExpressiveTonalButton(
                                text = "更新",
                                icon = Icons.Default.Refresh,
                                enabled = !isBusy,
                                onClick = { controller.refreshSystemTripStatus() },
                                modifier = Modifier.testTag("trip_mode_status_refresh")
                            )
                        }
                    }

                    if (systemStatus != null) {
                        val st = systemStatus!!
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (st.batteryPercent >= 0) {
                                ExpressiveBadgeChip(
                                    text = "電池 ${st.batteryPercent}%${if (st.isCharging) "⚡" else ""}",
                                    color = if (st.batteryPercent <= 20) tokens.warningColor else tokens.successColor
                                )
                            }
                            if (st.screenOffTimeoutMs > 0) {
                                ExpressiveBadgeChip("消灯 ${st.screenOffTimeoutMs / 1000}秒")
                            }
                            if (st.screenBrightness > 0) {
                                ExpressiveBadgeChip("輝度 ${st.screenBrightness}/255")
                            }
                            if (st.dndMode != "unknown") {
                                ExpressiveBadgeChip("通知 ${st.dndMode}")
                            }
                            if (st.windowAnimScale.isNotBlank()) {
                                ExpressiveBadgeChip("アニメ ${st.windowAnimScale}x")
                            }
                            ExpressiveBadgeChip(
                                text = if (st.lowPower) "省電力 ON" else "省電力 OFF",
                                color = if (st.lowPower) tokens.warningColor else MaterialTheme.colorScheme.secondary
                            )
                            if (st.freeStorageMb > 0) {
                                ExpressiveBadgeChip("空き ${st.freeStorageMb / 1024}GB")
                            }
                        }
                    } else if (isShizukuConnected) {
                        Text(
                            text = "「更新」またはプリセット適用で電池・輝度・消灯時間・通知モード・空き容量を取得します",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "下のShizukuカードから接続すると、スマホ全体の色・文字サイズ・ダーク表示・輝度・画面消灯・アニメ速度・通知集中・省電力モード・権限＆Doze保護まで一括で切り替え＆自動復元できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (hasSnapshot) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "旅行前の設定バックアップを安全に保持中",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.successColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            ExpressiveTonalButton(
                                text = "元に戻す",
                                icon = Icons.Default.Restore,
                                tint = tokens.warningColor,
                                enabled = !isBusy,
                                onClick = { controller.deactivateTripModeAndRestore() },
                                modifier = Modifier.testTag("trip_mode_restore_btn")
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Experimental (Beta) toggles
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "実験的機能",
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "実験的機能 (Beta)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TripModeToggleRow(
                title = "省電力ガラスモード",
                subtitle = "背景の流れるグラデーションアニメーションを停止し、旅行中の電池消費と発熱を抑えます",
                checked = state.prefs.expLowPowerGlass,
                onCheckedChange = { controller.setExpLowPowerGlass(it) },
                testTag = "exp_low_power_glass_switch"
            )
            TripModeToggleRow(
                title = "出発バッファ・遅延リプル検知",
                subtitle = "20分未満のタイトな乗換・予定間隔を自動検知し、ホームで1タップ+15分シフトを提案します",
                checked = state.prefs.expDepartureBufferRadar,
                onCheckedChange = { controller.setExpDepartureBufferRadar(it) },
                testTag = "exp_departure_radar_switch"
            )
            if (!isDesktopPlatform) {
                TripModeToggleRow(
                    title = "旅行中モード時は画面常時点灯",
                    subtitle = "アプリ表示中のみスリープを防止（マップや旅程の確認に便利）",
                    checked = state.prefs.tripKeepScreenOn,
                    onCheckedChange = { controller.setTripKeepScreenOn(it) },
                    testTag = "trip_keep_screen_on_switch"
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Pre-trip Readiness Audit
        val auditShape = styleShape(18.dp)
        val auditTint = when (audit.badge) {
            "READY" -> tokens.successColor
            "NEEDS_FIX" -> tokens.warningColor
            else -> MaterialTheme.colorScheme.primary
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(auditShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f), auditShape)
                .border(1.dp, auditTint.copy(alpha = 0.35f), auditShape)
                .padding(12.dp)
                .testTag("trip_preflight_audit_panel")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (audit.badge == "READY") Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = "出発前ヘルスチェック",
                            tint = auditTint
                        )
                        Column {
                            Text(
                                text = "明日の旅行前ヘルスチェック",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "スコア ${audit.score}/100 ・ 持ち物 ${audit.checklistDone}/${audit.checklistTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpressiveBadgeChip(
                        text = when (audit.badge) {
                            "READY" -> "準備OK"
                            "NEEDS_FIX" -> "要修復"
                            else -> "要確認"
                        },
                        color = auditTint,
                        selected = true
                    )
                }

                audit.issues.take(4).forEach { issue ->
                    val issueColor = when (issue.severity) {
                        AuditSeverity.OK -> tokens.successColor
                        AuditSeverity.FIXABLE -> tokens.warningColor
                        AuditSeverity.WARN -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "• ${issue.title}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = issueColor
                        )
                        Text(
                            text = "  ${issue.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressiveTonalButton(
                        text = "再診断",
                        icon = Icons.Default.BatteryChargingFull,
                        onClick = { controller.runPreTripAuditAndRepair(autoRepair = false) },
                        modifier = Modifier.testTag("trip_preflight_check_btn")
                    )
                    ExpressiveTonalButton(
                        text = if (audit.hasAutoRepairableIssues) "自動修復して整える" else "重複・順序チェック実行",
                        icon = Icons.Default.Build,
                        tint = if (audit.hasAutoRepairableIssues) tokens.warningColor else tokens.successColor,
                        onClick = { controller.runPreTripAuditAndRepair(autoRepair = true) },
                        modifier = Modifier.testTag("trip_preflight_repair_btn")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> TripLookRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    isBusy: Boolean,
    testTag: String,
    onSelect: (T) -> Unit
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            ExpressiveBadgeChip(
                text = label(option),
                color = if (option == selected) LocalLiquidGlassTokens.current.successColor else MaterialTheme.colorScheme.primary,
                selected = option == selected,
                onClick = { if (!isBusy && option != selected) onSelect(option) },
                modifier = Modifier.testTag("${testTag}_${option.name.lowercase()}")
            )
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun TripModeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ExpressiveGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
