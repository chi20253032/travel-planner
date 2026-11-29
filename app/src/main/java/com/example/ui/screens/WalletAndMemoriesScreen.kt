package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.BudgetBreakdownBar
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.data.models.ExpenseRecord
import com.example.data.models.TravelBudget
import com.example.ui.viewmodel.TravelViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletAndMemoriesScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Budget&Settlement, 1=Photos, 2=Stamps&Bingo, 3=TimeCapsule

    // Expense inputs
    var expTitle by remember { mutableStateOf("") }
    var expAmount by remember { mutableStateOf("") }
    var paidBy by remember {
        mutableStateOf(
            state.members.firstOrNull()?.name
                ?: state.accounts.firstOrNull()?.username
                ?: "自分"
        )
    }
    var expCategory by remember { mutableStateOf("飲食") }

    LaunchedEffect(state.members) {
        if (state.members.isNotEmpty() && state.members.none { it.name == paidBy }) {
            paidBy = state.members.first().name
        }
    }

    // Budget inputs keyed by active plan + costs
    val budget = state.budget ?: TravelBudget(travelId = state.activePlan?.id ?: 0)
    var transCost by remember(budget.travelId, budget.transportCost) { mutableStateOf(budget.transportCost.toString()) }
    var accomCost by remember(budget.travelId, budget.accommodationCost) { mutableStateOf(budget.accommodationCost.toString()) }
    var foodCost by remember(budget.travelId, budget.foodCost) { mutableStateOf(budget.foodCost.toString()) }
    var souvCost by remember(budget.travelId, budget.souvenirCost) { mutableStateOf(budget.souvenirCost.toString()) }

    // Stamp & Capsule inputs
    var stampTitle by remember { mutableStateOf("") }
    var stampIcon by remember { mutableStateOf(CustomGlyphId.TRAVEL_TORII.key) }
    var capTitle by remember { mutableStateOf("") }
    var capMessage by remember { mutableStateOf("") }
    var capYear by remember { mutableStateOf("2028") }

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.addPhotoUri(uri.toString())
        }
        if (uris.isNotEmpty()) viewModel.showToast("${uris.size}枚の写真を追加しました！")
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
            LiquidGlassCard(cornerRadius = 28.dp) {
                ExpressiveSegmentedGroup(
                    options = listOf("予算・割り勘", "写真", "スタンプ・ビンゴ", "カプセル"),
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
                label = "wallet_memories_subtab"
            ) { tab ->
                when (tab) {
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            val plannedTotal = budget.transportCost + budget.accommodationCost + budget.foodCost + budget.souvenirCost + budget.otherCost
                            val actualTotal = state.settlementSummary.totalExpense
                            val ratio = if (plannedTotal > 0L) (actualTotal.toFloat() / plannedTotal.toFloat()).coerceIn(0f, 1f) else 0f

                            LiquidGlassCard(cornerRadius = 28.dp, strong = true, glowAccent = state.healthReport.isOverBudget) {
                                ExpressiveSectionHeader(
                                    title = "旅の予算 vs 実支出サマリー",
                                    subtitle = if (state.healthReport.isOverBudget) {
                                        "予算超過中！ ¥${"%,d".format(actualTotal - plannedTotal)} オーバー"
                                    } else {
                                        "残り予算目安 ¥${"%,d".format((plannedTotal - actualTotal).coerceAtLeast(0L))}"
                                    },
                                    emoji = "wallet"
                                ) {
                                    ExpressiveCircularWavyProgress(
                                        progress = ratio,
                                        size = 48.dp,
                                        color = if (state.healthReport.isOverBudget || ratio > 0.9f) tokens.dangerColor else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("予定予算", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AnimatedCounterText(
                                            targetValue = plannedTotal.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                            prefix = "¥",
                                            formatThousands = true,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("実支出合計", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AnimatedCounterText(
                                            targetValue = actualTotal.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                            prefix = "¥",
                                            formatThousands = true,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (state.healthReport.isOverBudget) tokens.dangerColor else tokens.successColor
                                        )
                                    }
                                    if (state.healthReport.isOverBudget) {
                                        ExpressiveBadgeChip("予算超過", glyph = "warn_amber", color = tokens.dangerColor, selected = true)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveWaveProgressBar(progress = ratio)
                                if (state.healthReport.budgetSegments.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("カテゴリ別予算バランス", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    BudgetBreakdownBar(segments = state.healthReport.budgetSegments)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = transCost,
                                        onValueChange = { transCost = it.filter { c -> c.isDigit() } },
                                        label = { Text("交通費") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = accomCost,
                                        onValueChange = { accomCost = it.filter { c -> c.isDigit() } },
                                        label = { Text("宿泊費") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = foodCost,
                                        onValueChange = { foodCost = it.filter { c -> c.isDigit() } },
                                        label = { Text("食費") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = souvCost,
                                        onValueChange = { souvCost = it.filter { c -> c.isDigit() } },
                                        label = { Text("お土産") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = "予算を更新",
                                    onClick = {
                                        viewModel.updateBudget(
                                            budget.copy(
                                                transportCost = transCost.toLongOrNull() ?: 0L,
                                                accommodationCost = accomCost.toLongOrNull() ?: 0L,
                                                foodCost = foodCost.toLongOrNull() ?: 0L,
                                                souvenirCost = souvCost.toLongOrNull() ?: 0L
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("update_budget_button")
                                )
                            }
                        }

                        // Multi-member Split-Bill Expense Entry & Settlement Calculator
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "立替記録＆最小送金 割り勘精算",
                                    subtitle = "誰が誰にいくら渡せば完璧に精算できるか自動計算",
                                    emoji = "coin"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = expTitle,
                                        onValueChange = { expTitle = it },
                                        label = { Text("内容 (例: 昼食代)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1.3f).testTag("expense_title_input")
                                    )
                                    OutlinedTextField(
                                        value = expAmount,
                                        onValueChange = { expAmount = it.filter { c -> c.isDigit() } },
                                        label = { Text("金額(円)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("expense_amount_input")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("立て替えた人:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.members.forEach { m ->
                                        ExpressiveBadgeChip(
                                            text = m.name,
                                            glyph = m.avatar,
                                            selected = paidBy == m.name,
                                            onClick = { paidBy = m.name }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("飲食", "交通", "宿泊", "観光", "お土産").forEach { cat ->
                                        ExpressiveBadgeChip(cat, selected = expCategory == cat, onClick = { expCategory = cat })
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = "立替を記録する",
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        val amt = expAmount.toLongOrNull() ?: 0L
                                        if (expTitle.isNotBlank() && amt > 0L) {
                                            viewModel.addExpense(expTitle, amt, paidBy, "全員", expCategory)
                                            expTitle = ""
                                            expAmount = ""
                                        } else {
                                            viewModel.showToast("内容と1円以上の金額を入力してください")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("add_expense_button")
                                )

                                if (state.settlementSummary.payments.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CustomGlyphIcon(glyph = "sparkles", size = 18.dp)
                                        Text("おすすめ精算ルート:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    state.settlementSummary.payments.forEach { p ->
                                        ExpressiveBadgeChip(
                                            text = "${p.fromMember} → ${p.toMember} : ¥${"%,d".format(p.amount)}",
                                            color = tokens.successColor,
                                            selected = true,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (state.expenses.isEmpty()) {
                            item(key = "exp_empty") {
                                ExpressiveEmptyState(
                                    glyph = "coin",
                                    title = "立替記録はまだありません",
                                    subtitle = "上のフォームから支出を追加すると自動で最小送金精算ルートを計算します"
                                )
                            }
                        } else if (isWide) {
                            items(state.expenses.chunked(2), key = { pair -> pair.joinToString("_") { "ex_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().animateItem(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { exp ->
                                        ExpenseItemCard(exp = exp, onDelete = { viewModel.deleteExpense(exp) }, modifier = Modifier.weight(1f))
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(state.expenses, key = { "exp_${it.id}" }) { exp ->
                                ExpenseItemCard(exp = exp, onDelete = { viewModel.deleteExpense(exp) }, modifier = Modifier.animateItem())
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
                                    title = "旅の写真フォトアルバム",
                                    subtitle = "権限不要のAndroid公式フォトピッカーで安全に追加",
                                    emoji = "camera"
                                )
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = "写真を選ぶ（権限不要ピッカー）",
                                    icon = Icons.Default.AddPhotoAlternate,
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("pick_photos_button")
                                )
                            }
                        }

                        if (state.photos.isEmpty()) {
                            item(key = "photos_empty") {
                                ExpressiveEmptyState(
                                    glyph = "camera",
                                    title = "まだ旅の写真がありません",
                                    subtitle = "権限不要のフォトピッカーから家族の思い出アルバムを作成できます"
                                )
                            }
                        }

                        val photoCols = if (isWide) 4 else 2
                        items(
                            state.photos.chunked(photoCols),
                            key = { chunk -> chunk.joinToString("_") { p -> "ph_${p.id}" } }
                        ) { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth().animateItem(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                chunk.forEach { photo ->
                                    LiquidGlassCard(
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 24.dp,
                                        contentPadding = PaddingValues(6.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp))) {
                                            AsyncImage(
                                                model = photo.photoUri,
                                                contentDescription = "旅の写真",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            IconButton(
                                                onClick = { viewModel.deletePhoto(photo) },
                                                modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "写真削除", tint = Color.White)
                                            }
                                        }
                                    }
                                }
                                repeat((photoCols - chunk.size).coerceAtLeast(0)) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    2 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            val items = state.prefs.bingoItems
                            val completedSet = items.filter { it.isCompleted }.map { it.index }.toSet()
                            val lines = listOf(
                                listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
                                listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
                                listOf(0, 4, 8), listOf(2, 4, 6)
                            )
                            val bingoCount = lines.count { line -> line.all { completedSet.contains(it) } }

                            LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                                ExpressiveSectionHeader(
                                    title = "家族トラベル 3×3 ビンゴ",
                                    subtitle = "現在 $bingoCount ビンゴ達成！タップでクリア記録",
                                    emoji = "bingo"
                                )
                                Spacer(Modifier.height(10.dp))
                                items.chunked(3).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        row.forEach { cell ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(96.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(
                                                        if (cell.isCompleted) tokens.successColor.copy(alpha = 0.24f)
                                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                    )
                                                    .clickable { viewModel.toggleBingoCell(cell.index) }
                                                    .padding(8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    CustomGlyphIcon(glyph = cell.emoji, size = 28.dp)
                                                    Text(
                                                        cell.title,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 2
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(title = "旅の記念デジタルスタンプ帳", emoji = "stamp")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = stampTitle,
                                        onValueChange = { stampTitle = it },
                                        label = { Text("駅・スポット名") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("stamp_title_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = "押印",
                                        icon = Icons.Default.Verified,
                                        onClick = {
                                            if (stampTitle.isNotBlank()) {
                                                viewModel.addStamp(stampTitle, "観光地", stampIcon, paidBy, "思い出の記録")
                                                stampTitle = ""
                                            } else {
                                                viewModel.showToast("駅・スポット名を入力してください")
                                            }
                                        },
                                        modifier = Modifier.testTag("stamp_add_button")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CustomGlyphs.stampIconKeys.forEach { ic ->
                                        val info = CustomGlyphs.resolve(ic)
                                        ExpressiveBadgeChip(
                                            text = info.label,
                                            glyph = ic,
                                            selected = stampIcon == ic,
                                            onClick = { stampIcon = ic }
                                        )
                                    }
                                }
                            }
                        }

                        items(state.stamps, key = { "st_${it.id}" }) { st ->
                            LiquidGlassCard(
                                cornerRadius = 22.dp,
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.animateItem()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CustomGlyphIcon(glyph = st.stampIcon, size = 30.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(st.title, style = MaterialTheme.typography.titleMedium, color = tokens.dangerColor)
                                            Text("押印: ${st.stampedByName}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteStamp(st) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "スタンプ削除")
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
                                    title = "未来への旅タイムカプセル",
                                    subtitle = "数年後に家族みんなで読み返すメッセージを保存",
                                    emoji = "capsule"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = capTitle,
                                        onValueChange = { capTitle = it },
                                        label = { Text("タイトル") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = capYear,
                                        onValueChange = { capYear = it.filter { c -> c.isDigit() }.take(4) },
                                        label = { Text("開封年") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = capMessage,
                                    onValueChange = { capMessage = it },
                                    label = { Text("未来の家族へのメッセージ") },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = "タイムカプセルを封印",
                                    onClick = {
                                        if (capTitle.isNotBlank() && capMessage.isNotBlank()) {
                                            viewModel.addTimeCapsule(capTitle, capYear.toIntOrNull() ?: 2028, paidBy, capMessage)
                                            capTitle = ""
                                            capMessage = ""
                                        } else {
                                            viewModel.showToast("タイトルとメッセージを入力してください")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        items(state.prefs.timeCapsules, key = { it.id }) { cap ->
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.animateItem()) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        CustomGlyphIcon(glyph = "capsule", size = 20.dp)
                                        Text(cap.title, style = MaterialTheme.typography.titleMedium)
                                    }
                                    ExpressiveBadgeChip("${cap.targetOpenYear}年 開封予定", selected = true)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(cap.message, style = MaterialTheme.typography.bodyMedium)
                                Text("by ${cap.author} (${cap.createdAt})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseItemCard(
    exp: ExpenseRecord,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${exp.title} (${exp.category})", style = MaterialTheme.typography.titleSmall)
                Text("支払: ${exp.paidByMember} ｜ ¥${"%,d".format(exp.amount)}", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "支出削除", tint = tokens.dangerColor)
            }
        }
    }
}
