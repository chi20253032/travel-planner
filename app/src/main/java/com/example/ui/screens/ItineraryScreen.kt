package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.TimelineSpineNode
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.TimelineItem
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItineraryScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Timeline, 1=Shinkansen, 2=AttractionHeight
    var dayFilter by remember { mutableIntStateOf(0) } // 0=All
    var searchQuery by remember { mutableStateOf("") }

    var inputDay by remember { mutableStateOf("1") }
    var inputTime by remember { mutableStateOf("10:30") }
    var inputActivity by remember { mutableStateOf("") }
    var inputNote by remember { mutableStateOf("") }

    var editingItem by remember { mutableStateOf<TimelineItem?>(null) }

    var selectedCar by remember { mutableIntStateOf(11) }
    val seatAssignments = remember { mutableStateMapOf<String, String>() }
    val activePlanRouteJson = state.activePlan?.routeJson.orEmpty()
    val activePlanIdForSeats = state.activePlan?.id ?: -1
    LaunchedEffect(activePlanIdForSeats, activePlanRouteJson) {
        val parsed = com.example.service.web.ShioriSyncBridge.parseShinkansenSeats(activePlanRouteJson)
        seatAssignments.clear()
        seatAssignments.putAll(parsed)
    }
    var activeSeatMember by remember {
        mutableStateOf(
            state.members.firstOrNull()?.name
                ?: state.accounts.firstOrNull()?.username
                ?: "自分"
        )
    }

    LaunchedEffect(state.members) {
        if (state.members.isNotEmpty() && state.members.none { it.name == activeSeatMember }) {
            activeSeatMember = state.members.first().name
        }
    }

    var childHeightCm by remember { mutableFloatStateOf(105f) }

    val filteredTimeline = remember(state.timeline, dayFilter, searchQuery) {
        state.timeline.filter { item ->
            (dayFilter == 0 || item.day == dayFilter) &&
                (searchQuery.isBlank() ||
                    item.activity.contains(searchQuery, ignoreCase = true) ||
                    item.note.contains(searchQuery, ignoreCase = true))
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSegmentedGroup(
                        options = listOf("タイムライン", "新幹線ファミリー席", "身長＆ライド判定"),
                        selectedIndex = subTab,
                        onSelect = { subTab = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ExpressiveTonalButton(
                            text = "時刻順に自動整列",
                            icon = Icons.AutoMirrored.Filled.Sort,
                            tint = if (!state.healthReport.isChronologicallySorted) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            onClick = { viewModel.autoSortTimelineChronologically() },
                            modifier = Modifier.testTag("timeline_autosort_button")
                        )
                        ExpressiveTonalButton(
                            text = "地図ルート",
                            icon = Icons.Default.Map,
                            onClick = { onOpenModal(ModalFeature.InteractiveMap) }
                        )
                        ExpressiveTonalButton(
                            text = "タクシー配車",
                            icon = Icons.Default.LocalTaxi,
                            onClick = { onOpenModal(ModalFeature.TaxiDispatch) }
                        )
                        ExpressiveTonalButton(
                            text = "車載GPS HUD",
                            icon = Icons.Default.DirectionsCar,
                            onClick = { onOpenModal(ModalFeature.DriverHud) }
                        )
                    }
                }
            }

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "itinerary_subtab"
            ) { tab ->
                when (tab) {
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "タイムラインを追加",
                                    subtitle = "タップで編集・Undo/Redo対応・重複チェック",
                                    emoji = "calendar"
                                ) {
                                    ExpressiveTonalButton(
                                        text = "雨天屋内ルート化",
                                        icon = Icons.Default.Umbrella,
                                        tint = tokens.warningColor,
                                        onClick = { viewModel.applyRainyDayReroute() }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = inputDay,
                                        onValueChange = { inputDay = it.filter { c -> c.isDigit() }.take(2) },
                                        label = { Text("Day") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.width(80.dp)
                                    )
                                    OutlinedTextField(
                                        value = inputTime,
                                        onValueChange = { inputTime = it },
                                        label = { Text("時刻") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.width(110.dp)
                                    )
                                    OutlinedTextField(
                                        value = inputActivity,
                                        onValueChange = { inputActivity = it },
                                        label = { Text("予定タイトル") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("timeline_activity_input")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = inputNote,
                                        onValueChange = { inputNote = it },
                                        label = { Text("メモ・持ち物・子連れ注意点") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveGradientButton(
                                        text = "追加",
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (inputActivity.isBlank()) {
                                                viewModel.showToast("予定タイトルを入力してください")
                                            } else {
                                                viewModel.addTimelineItem(
                                                    day = (inputDay.toIntOrNull() ?: 1).coerceIn(1, 99),
                                                    time = inputTime,
                                                    activity = inputActivity,
                                                    note = inputNote
                                                )
                                                inputActivity = ""
                                                inputNote = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("timeline_add_button")
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    label = { Text("予定を検索...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                val dynamicDays = remember(state.timeline) {
                                    val maxDay = (state.timeline.maxOfOrNull { it.day } ?: 3).coerceAtLeast(3)
                                    (1..maxDay).toList()
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ExpressiveBadgeChip(
                                        text = "すべて (${state.timeline.size})",
                                        selected = dayFilter == 0,
                                        onClick = { dayFilter = 0 }
                                    )
                                    dynamicDays.forEach { d ->
                                        val count = state.timeline.count { it.day == d }
                                        ExpressiveBadgeChip(
                                            text = "Day $d ($count)",
                                            selected = dayFilter == d,
                                            onClick = { dayFilter = d }
                                        )
                                    }
                                }
                            }
                        }

                        if (state.healthReport.overlapIssues.isNotEmpty() || !state.healthReport.isChronologicallySorted) {
                            item(key = "tl_diagnostics_banner") {
                                LiquidGlassCard(
                                    cornerRadius = 24.dp,
                                    strong = true,
                                    glowAccent = state.healthReport.overlapIssues.isNotEmpty(),
                                    modifier = Modifier.animateItem()
                                ) {
                                    ExpressiveSectionHeader(
                                        title = if (state.healthReport.overlapIssues.isNotEmpty()) {
                                            "行程スマート診断: 重複・タイト移動 ${state.healthReport.overlapIssues.size}件"
                                        } else {
                                            "行程の並び順を時刻順に整列できます"
                                        },
                                        subtitle = state.healthReport.overlapIssues.firstOrNull()?.let {
                                            "Day${it.day}: ${it.firstLabel} ⇄ ${it.secondLabel} (${if (it.isExactCollision) "同時刻重複" else "間隔${it.gapMinutes}分"})"
                                        } ?: "Day・時刻順にきれいに整理します（Undo対応）",
                                        emoji = "warn_amber"
                                    ) {
                                        ExpressiveBadgeChip(
                                            text = "時刻順整列",
                                            glyph = "calendar",
                                            color = tokens.warningColor,
                                            selected = true,
                                            onClick = { viewModel.autoSortTimelineChronologically() }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredTimeline.isEmpty()) {
                            item(key = "tl_empty") {
                                ExpressiveEmptyState(
                                    glyph = "calendar",
                                    title = "予定がまだありません",
                                    subtitle = "上のフォームから予定を追加するか、ホームの「ブループリント」から自動作成できます。",
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        val conflictIds = state.healthReport.overlapIssues.flatMap { listOf(it.firstId, it.secondId) }.toSet()

                        if (isWide) {
                            items(filteredTimeline.chunked(2), key = { pair -> "tl_pair_${pair.first().id}" }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { item ->
                                        TimelineItemCard(
                                            item = item,
                                            dangerColor = tokens.dangerColor,
                                            hasConflict = conflictIds.contains(item.id),
                                            modifier = Modifier.weight(1f),
                                            onEdit = { editingItem = item },
                                            onDelete = { viewModel.deleteTimelineItem(item) }
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(filteredTimeline.size, key = { idx -> "tl_${filteredTimeline[idx].id}" }) { idx ->
                                val item = filteredTimeline[idx]
                                Row(
                                    modifier = Modifier.fillMaxWidth().animateItem(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TimelineSpineNode(
                                        isFirst = idx == 0,
                                        isLast = idx == filteredTimeline.lastIndex,
                                        hasConflict = conflictIds.contains(item.id)
                                    )
                                    TimelineItemCard(
                                        item = item,
                                        dangerColor = tokens.dangerColor,
                                        hasConflict = conflictIds.contains(item.id),
                                        modifier = Modifier.weight(1f),
                                        onEdit = { editingItem = item },
                                        onDelete = { viewModel.deleteTimelineItem(item) }
                                    )
                                }
                            }
                        }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "新幹線 号車・ファミリー座席プランナー",
                                    subtitle = "11号車多目的室・大型おむつトイレ・特大荷物席をチェック",
                                    emoji = "travel_shinkansen"
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TravelCatalogs.shinkansenCars.forEach { car ->
                                        ExpressiveBadgeChip(
                                            text = "${car.carNumber}号車",
                                            glyph = if (car.hasMultiPurposeRoom) "star" else null,
                                            selected = selectedCar == car.carNumber,
                                            onClick = { selectedCar = car.carNumber }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val carInfo = TravelCatalogs.shinkansenCars.find { it.carNumber == selectedCar }
                                carInfo?.let { c ->
                                    LiquidGlassCard(cornerRadius = 22.dp, strong = true) {
                                        Text("${c.carNumber}号車 (${c.carType})", style = MaterialTheme.typography.titleMedium)
                                        Text(c.highlightNote, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (c.hasMultiPurposeRoom) ExpressiveBadgeChip("多目的室あり", glyph = "baby", color = tokens.successColor)
                                            if (c.hasWheelchairStrollerSpace) ExpressiveBadgeChip("ベビーカー特大席", glyph = "travel_train", color = MaterialTheme.colorScheme.primary)
                                            if (c.hasDiaperChangingToilet) ExpressiveBadgeChip("おむつ交換台トイレ", glyph = "baby")
                                            if (c.hasPowerOutletAllSeats) ExpressiveBadgeChip("全席コンセント", glyph = "bolt")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("配置するメンバーを選択して下の座席をタップ:", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.members.forEach { m ->
                                        ExpressiveBadgeChip(
                                            text = m.name,
                                            glyph = m.avatar,
                                            selected = activeSeatMember == m.name,
                                            onClick = { activeSeatMember = m.name }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val cols = listOf("A", "B", "C", "|", "D", "E")
                                (1..5).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${row}番", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
                                        cols.forEach { col ->
                                            if (col == "|") {
                                                Text("通路", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
                                            } else {
                                                val key = "${selectedCar}_$row$col"
                                                val occupant = seatAssignments[key]
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (occupant != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                        )
                                                        .clickable {
                                                            if (occupant == activeSeatMember) seatAssignments.remove(key)
                                                            else seatAssignments[key] = activeSeatMember
                                                            viewModel.updateShinkansenSeats(seatAssignments.toMap())
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = occupant?.take(3) ?: "$row$col",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "お子様身長＆乗れるライド判定",
                                    subtitle = "実寸スライダーで単独OK / 同伴OK / チャイルドスイッチを即判定",
                                    emoji = "travel_park"
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("お子様の身長: ${childHeightCm.roundToInt()} cm", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Slider(
                                    value = childHeightCm,
                                    onValueChange = { childHeightCm = it },
                                    valueRange = 70f..150f
                                )
                            }
                        }
                        items(TravelCatalogs.attractions, key = { it.id }) { att ->
                            val h = childHeightCm.roundToInt()
                            val (statusLabel, statusGlyph) = when {
                                h >= att.minHeightSoloCm -> "おひとりで乗車OK (${att.minHeightSoloCm}cm〜)" to "check_green"
                                h >= att.minHeightWithAdultCm -> "保護者同伴で乗車OK (${att.minHeightWithAdultCm}cm〜)" to "avatar_family"
                                else -> "身長不足 (あと${att.minHeightWithAdultCm - h}cm)" to "warn_amber"
                            }
                            val statusColor = when {
                                h >= att.minHeightSoloCm -> tokens.successColor
                                h >= att.minHeightWithAdultCm -> MaterialTheme.colorScheme.primary
                                else -> tokens.warningColor
                            }
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.animateItem()) {
                                Text("${att.name} [${att.parkCategory}]", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExpressiveBadgeChip(statusLabel, glyph = statusGlyph, color = statusColor, selected = true)
                                    ExpressiveBadgeChip("目安待ち ${att.currentWaitMinutes}分")
                                    if (att.supportsBabySwitch) ExpressiveBadgeChip("交代利用OK", glyph = "sync")
                                    if (att.supportsStrollerInLine) ExpressiveBadgeChip("ベビーカー列OK", glyph = "baby")
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("狙い目: ${att.bestTimeSlot}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(att.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        var editDay by remember(item.id) { mutableStateOf(item.day.toString()) }
        var editTime by remember(item.id) { mutableStateOf(item.time) }
        var editActivity by remember(item.id) { mutableStateOf(item.activity) }
        var editNote by remember(item.id) { mutableStateOf(item.note) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("スケジュールを編集") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editDay,
                            onValueChange = { editDay = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Day") },
                            singleLine = true,
                            modifier = Modifier.width(80.dp)
                        )
                        OutlinedTextField(
                            value = editTime,
                            onValueChange = { editTime = it },
                            label = { Text("時刻") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = editActivity,
                        onValueChange = { editActivity = it },
                        label = { Text("予定タイトル") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_timeline_activity_input")
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("メモ・集合場所") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTimelineItem(
                            item.copy(
                                day = (editDay.toIntOrNull() ?: item.day).coerceIn(1, 99),
                                time = editTime.ifBlank { item.time },
                                activity = editActivity,
                                note = editNote
                            )
                        )
                        editingItem = null
                    },
                    modifier = Modifier.testTag("edit_timeline_save_button")
                ) {
                    Text("保存する")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("キャンセル")
                }
            }
        )
    }
}

@Composable
private fun TimelineItemCard(
    item: TimelineItem,
    dangerColor: Color,
    hasConflict: Boolean = false,
    modifier: Modifier,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 24.dp,
        glowAccent = hasConflict,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveBadgeChip("Day${item.day} ${item.time}", selected = true)
                        if (hasConflict) {
                            ExpressiveBadgeChip("時刻注意", glyph = "warn_amber", color = dangerColor, selected = true)
                        }
                    }
                    Text(item.activity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (item.note.isNotBlank()) {
                        Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp).testTag("timeline_edit_${item.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "予定を編集", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp).testTag("timeline_delete_${item.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "予定を削除", tint = dangerColor)
                }
            }
        }
    }
}
