package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodAndShoppingScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nearbyPois by viewModel.nearbyPois.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Meals & Delivery, 1=Ekiben & Souvenirs, 2=Smart Packing
    var restaurantInput by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("昼食") }
    var foodNote by remember { mutableStateOf("") }

    val selectedAllergens = remember { mutableStateListOf<String>() }
    val sevenAllergens = listOf("卵", "乳", "小麦", "そば", "落花生", "えび", "かに")
    var regionFilter by remember { mutableStateOf("すべて") }

    var newCheckItem by remember { mutableStateOf("") }
    var packingFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Unchecked, 2=Checked

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
            LiquidGlassCard(cornerRadius = 28.dp) {
                ExpressiveSegmentedGroup(
                    options = listOf("お食事・デリバリー", "駅弁・SA・銘菓図鑑", "スマート持ち物"),
                    selectedIndex = subTab,
                    onSelect = { subTab = it }
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.fillMaxSize(),
                label = "food_goods_subtab"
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
                                    title = "お食事＆アレルゲン安全ガード",
                                    subtitle = "7大アレルゲン選択で安全な食事計画・周辺グルメ検索",
                                    emoji = "food_bento"
                                ) {
                                    val reservedCount = state.foodPlans.count { it.isReserved }
                                    ExpressiveBadgeChip(
                                        text = "予約済 $reservedCount/${state.foodPlans.size}",
                                        color = if (state.foodPlans.isNotEmpty() && reservedCount == state.foodPlans.size) tokens.successColor else MaterialTheme.colorScheme.primary,
                                        selected = state.foodPlans.isNotEmpty()
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sevenAllergens.forEach { al ->
                                        val isPicked = selectedAllergens.contains(al)
                                        ExpressiveBadgeChip(
                                            text = al,
                                            glyph = if (isPicked) "warn_amber" else null,
                                            color = tokens.warningColor,
                                            selected = isPicked,
                                            onClick = {
                                                if (isPicked) selectedAllergens.remove(al)
                                                else selectedAllergens.add(al)
                                            }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = restaurantInput,
                                        onValueChange = { restaurantInput = it },
                                        label = { Text("お店・メニュー名") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("food_restaurant_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = "追加",
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (restaurantInput.isNotBlank()) {
                                                val noteWithAllergen = buildString {
                                                    if (foodNote.isNotBlank()) append(foodNote)
                                                    if (selectedAllergens.isNotEmpty()) {
                                                        if (isNotEmpty()) append(" / ")
                                                        append("注意アレルゲン: ${selectedAllergens.joinToString(",")}")
                                                    }
                                                }
                                                viewModel.addFoodPlan(1, mealType, restaurantInput, "12:00", false, noteWithAllergen, 0L)
                                                restaurantInput = ""
                                                foodNote = ""
                                            } else {
                                                viewModel.showToast("お店・メニュー名を入力してください")
                                            }
                                        },
                                        modifier = Modifier.testTag("food_add_button")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                val mealTypes = listOf("朝食", "昼食", "夕食", "おやつ")
                                ExpressiveSegmentedGroup(
                                    options = mealTypes,
                                    selectedIndex = mealTypes.indexOf(mealType).coerceAtLeast(0),
                                    onSelect = { mealType = mealTypes[it] },
                                    scrollable = false
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = foodNote,
                                    onValueChange = { foodNote = it },
                                    label = { Text("キッズ席・離乳食・備考") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Real Delivery & Restaurant Search Launchers
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "実サービス・グルメ検索＆デリバリー起動",
                                    subtitle = "本物のUber Eats・出前館・食べログ・周辺OSM検索へ接続",
                                    emoji = "travel_car"
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveTonalButton(
                                        text = "周辺飲食店を取得",
                                        icon = Icons.Default.Search,
                                        onClick = { viewModel.searchNearbyPois("food") }
                                    )
                                    ExpressiveTonalButton(
                                        text = "Uber Eats を開く",
                                        icon = Icons.Default.OpenInBrowser,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("Uber Eats", "https://www.ubereats.com/jp")) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "出前館を開く",
                                        icon = Icons.Default.OpenInBrowser,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("出前館", "https://demae-can.com/")) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "食べログ検索",
                                        icon = Icons.Default.Restaurant,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("食べログ", "https://tabelog.com/")) }
                                    )
                                }

                                if (nearbyPois.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    nearbyPois.take(4).forEach { poi ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(poi.name, style = MaterialTheme.typography.titleSmall)
                                                Text(poi.addressOrNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            ExpressiveBadgeChip("予定に追加", glyph = "pin", onClick = {
                                                viewModel.addFoodPlan(1, mealType, poi.name, "12:30", false, poi.addressOrNote, 0L)
                                                viewModel.showToast("「${poi.name}」を食事プランに追加しました")
                                            })
                                        }
                                    }
                                }
                            }
                        }

                        if (state.foodPlans.isEmpty()) {
                            item(key = "food_empty") {
                                ExpressiveEmptyState(
                                    glyph = "food_bento",
                                    title = "お食事プランはまだありません",
                                    subtitle = "上の入力欄や「駅弁・SA・銘菓図鑑」からタップで追加できます"
                                )
                            }
                        } else if (isWide) {
                            items(state.foodPlans.chunked(2), key = { pair -> pair.joinToString("_") { "fd_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().animateItem(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { food ->
                                        FoodPlanItemCard(
                                            food = food,
                                            onToggle = { viewModel.toggleFoodReserved(food) },
                                            onDelete = { viewModel.deleteFoodPlan(food) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(state.foodPlans, key = { "food_${it.id}" }) { food ->
                                FoodPlanItemCard(
                                    food = food,
                                    onToggle = { viewModel.toggleFoodReserved(food) },
                                    onDelete = { viewModel.deleteFoodPlan(food) },
                                    modifier = Modifier.animateItem()
                                )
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
                                    title = "ご当地駅弁・SAグルメ・お土産図鑑",
                                    subtitle = "アレルゲン＆子どもウケ度つき。タップで食事リストへ保存",
                                    emoji = "food_bento"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("すべて", "関東・箱根", "関西・京都", "北海道・東北").forEach { reg ->
                                        ExpressiveBadgeChip(reg, selected = regionFilter == reg, onClick = { regionFilter = reg })
                                    }
                                }
                            }
                        }

                        val filtered = TravelCatalogs.regionalGourmets.filter {
                            (regionFilter == "すべて" || it.region == regionFilter) &&
                                selectedAllergens.none { al -> it.allergens.contains(al) }
                        }

                        if (isWide) {
                            items(filtered.chunked(2), key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().animateItem(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { item ->
                                        RegionalGourmetCard(
                                            item = item,
                                            onAdd = {
                                                viewModel.addFoodPlan(1, "昼食", item.name, "", false, item.stationOrSpot, item.priceYen.toLong())
                                                viewModel.showToast("「${item.name}」を追加しました")
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                RegionalGourmetCard(
                                    item = item,
                                    onAdd = {
                                        viewModel.addFoodPlan(1, "昼食", item.name, "", false, item.stationOrSpot, item.priceYen.toLong())
                                        viewModel.showToast("「${item.name}」を追加しました")
                                    },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            val done = state.checklist.count { it.isChecked }
                            val total = state.checklist.size.coerceAtLeast(1)
                            val pct = if (state.checklist.isNotEmpty()) (done * 100 / state.checklist.size) else 0
                            LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                                ExpressiveSectionHeader(
                                    title = "スマート持ち物チェックリスト",
                                    subtitle = "完了 $done / ${state.checklist.size} アイテム",
                                    emoji = "backpack"
                                ) {
                                    AnimatedCounterText(
                                        targetValue = pct,
                                        suffix = "%",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (pct == 100 && state.checklist.isNotEmpty()) tokens.successColor else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveWaveProgressBar(progress = done.toFloat() / total)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExpressiveBadgeChip("すべて (${state.checklist.size})", selected = packingFilter == 0, onClick = { packingFilter = 0 })
                                    ExpressiveBadgeChip("未チェック (${state.checklist.size - done})", color = tokens.warningColor, selected = packingFilter == 1, onClick = { packingFilter = 1 })
                                    ExpressiveBadgeChip("完了済 ($done)", color = tokens.successColor, selected = packingFilter == 2, onClick = { packingFilter = 2 })
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newCheckItem,
                                        onValueChange = { newCheckItem = it },
                                        label = { Text("持ち物を追加") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("checklist_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = "追加",
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (newCheckItem.isNotBlank()) {
                                                viewModel.addChecklistItem(newCheckItem)
                                                newCheckItem = ""
                                            } else {
                                                viewModel.showToast("持ち物名を入力してください")
                                            }
                                        },
                                        modifier = Modifier.testTag("checklist_add_button")
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("状況別ワンタップ補充:", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("乳幼児", "温泉", "花火・夏", "基本セット").forEach { preset ->
                                        ExpressiveTonalButton(
                                            text = "+ $preset",
                                            onClick = { viewModel.generateSmartChecklistTemplate(preset) }
                                        )
                                    }
                                }
                            }
                        }

                        val displayedChecklist = state.checklist.filter {
                            when (packingFilter) {
                                1 -> !it.isChecked
                                2 -> it.isChecked
                                else -> true
                            }
                        }

                        if (displayedChecklist.isEmpty()) {
                            item(key = "chk_empty") {
                                ExpressiveEmptyState(
                                    glyph = "backpack",
                                    title = if (state.checklist.isEmpty()) "持ち物リストは空です" else "このフィルターに該当する項目はありません",
                                    subtitle = if (state.checklist.isEmpty()) "上のワンタップ補充ボタンで一括作成できます" else "すべての持ち物がパッキング完了です！"
                                )
                            }
                        } else if (isWide) {
                            items(displayedChecklist.chunked(2), key = { pair -> pair.joinToString("_") { "c_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().animateItem(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { item ->
                                        ChecklistItemCard(
                                            item = item,
                                            onToggle = { viewModel.toggleChecklistItem(item) },
                                            onDelete = { viewModel.deleteChecklistItem(item) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(displayedChecklist, key = { "chk_${it.id}" }) { item ->
                                ChecklistItemCard(
                                    item = item,
                                    onToggle = { viewModel.toggleChecklistItem(item) },
                                    onDelete = { viewModel.deleteChecklistItem(item) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodPlanItemCard(
    food: FoodPlan,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveBadgeChip("Day${food.day} ${food.mealType}", selected = true)
                    ExpressiveBadgeChip(
                        if (food.isReserved) "予約済" else "未予約",
                        color = if (food.isReserved) tokens.successColor else tokens.warningColor
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(food.restaurantName, style = MaterialTheme.typography.titleMedium)
                if (food.note.isNotBlank()) {
                    Text(food.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "削除", tint = tokens.dangerColor)
            }
        }
    }
}

@Composable
private fun RegionalGourmetCard(
    item: com.example.data.catalog.RegionalSouvenirGourmet,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(cornerRadius = 24.dp, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveBadgeChip("${item.category} | ${item.region}", glyph = "food_bento", selected = true)
            Text("¥${"%,d".format(item.priceYen)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        Text(item.name, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CustomGlyphIcon(glyph = "pin", size = 14.dp)
            Text("${item.stationOrSpot} ｜ 賞味期限目安 ${item.shelfLifeDays}日", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(4.dp))
        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("アレルゲン: ${item.allergens.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = tokens.warningColor)
            ExpressiveTonalButton(text = "プランに追加", onClick = onAdd)
        }
    }
}

@Composable
private fun ChecklistItemCard(
    item: ChecklistItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (item.isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "チェック切替",
                    tint = if (item.isChecked) tokens.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                    color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "削除", tint = tokens.dangerColor)
            }
        }
    }
}
