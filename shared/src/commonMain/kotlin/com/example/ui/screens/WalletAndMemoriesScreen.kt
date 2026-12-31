package com.example.ui.screens

import com.example.core.uikit.NumberKeys
import com.example.ui.features.PhotoViewer
import com.example.data.catalog.TimeCapsuleEntry
import com.example.core.platform.platformCurrentYear
import com.example.core.designsystem.ExpressiveConfirmDialog
import androidx.compose.material.icons.filled.MoreVert
import com.example.core.uikit.Bursts
import com.example.core.uikit.HeaderedScreen
import com.example.core.uikit.contentTop
import com.example.core.uikit.styledItem
import com.example.core.designsystem.cardGap
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.core.uikit.StyledSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.BudgetBreakdownBar
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.PlatformPhotoImage
import com.example.core.platform.fmt
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.rememberPlatformImagePicker
import com.example.data.models.ExpenseRecord
import com.example.data.models.TravelBudget
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.SaidText
import com.example.core.i18n.said
import com.example.domain.PhotoGroup
import com.example.domain.PhotoPlaces
import com.example.domain.Settlement
import com.example.ui.features.AddMyselfButton
import com.example.ui.features.EXPENSE_CATEGORIES
import com.example.ui.features.EditRowDialog
import com.example.domain.TripDay
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController

private fun said(text: String, language: AppLanguage) = SaidText.say(text, language)

private fun photoHeading(group: PhotoGroup, strings: AppStrings): String {
    val day = group.day ?: return said("日時の分からない写真", strings.language)
    return listOfNotNull(TripDay.dayLabel(day, strings), group.stop?.activity).joinToString("　")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletAndMemoriesScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenModal: (ModalFeature) -> Unit = {}
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Budget&Settlement, 1=Photos, 2=Stamps&Bingo, 3=TimeCapsule

    // Expense inputs
    var expTitle by remember { mutableStateOf("") }
    var editingExpense by remember(state.activePlan?.id) { mutableStateOf<ExpenseRecord?>(null) }
    var openPhoto by remember(state.activePlan?.id) { mutableStateOf<Int?>(null) }
    openPhoto?.let { PhotoViewer(it, controller) { openPhoto = null } }
    var breaking by remember { mutableStateOf<TimeCapsuleEntry?>(null) }
    var opened by remember { mutableStateOf(emptySet<String>()) }
    breaking?.let { cap -> BreakSealDialog(cap, controller, onRead = { opened = opened + cap.id }) { breaking = null } }
    editingExpense?.let { EditRowDialog(it, state, controller) { editingExpense = null } }
    // The newest first, by the day it was paid and not by when it was written down.
    val spent = remember(state.expenses) { state.expenses.sortedWith(compareByDescending<ExpenseRecord> { it.date.trim() }.thenByDescending { it.id }) }
    var expAmount by remember { mutableStateOf("") }
    var paidBy by remember {
        mutableStateOf(
            state.members.firstOrNull()?.name
                ?: state.accounts.firstOrNull()?.username
                ?: strings.services.defaultSelfAuthor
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
    var otherCost by remember(budget.travelId, budget.otherCost) { mutableStateOf(budget.otherCost.toString()) }

    // Stamp & Capsule inputs
    var stampTitle by remember { mutableStateOf("") }
    var stampIcon by remember { mutableStateOf(CustomGlyphId.TRAVEL_TORII.key) }
    var capTitle by remember { mutableStateOf("") }
    var capMessage by remember { mutableStateOf("") }
    var capYear by remember { mutableStateOf("${platformCurrentYear() + 2}") }

    var splitAmong by remember { mutableStateOf(emptySet<String>()) } // empty = everyone
    val proposals by controller.pendingAiProposals.collectAsState()
    val reading by controller.isAiThinking.collectAsState()
    val offline by controller.isOffline.collectAsState()
    var receiptAsked by remember { mutableStateOf(false) }
    val pickReceipt = rememberPlatformImagePicker(maxItems = 1, includeBase64 = true) { picked ->
        val picture = picked.firstOrNull()?.base64Data
        if (picture != null) {
            receiptAsked = true
            controller.scanReceiptAndProposeExpense(picture)
        } else if (picked.isNotEmpty()) {
            controller.showToast(said("この写真は開けませんでした。別の写真で試してください", strings.language))
        }
    }
    // What was read goes into the form, so that it can be looked over and shared out before it counts.
    LaunchedEffect(proposals, receiptAsked) {
        val receipt = proposals.firstOrNull { it.type.equals("ADD_EXPENSE", ignoreCase = true) }
        if (receiptAsked && receipt != null) {
            expTitle = receipt.title
            expAmount = receipt.amount.takeIf { it > 0 }?.toString().orEmpty()
            expCategory = receipt.category
            receiptAsked = false
            controller.dismissPendingProposals()
        }
    }
    LaunchedEffect(subTab) { if (subTab == 1) controller.readPhotoDetails() }

    val pickPhotos = rememberPlatformImagePicker(
        maxItems = 40,
        includeBase64 = false
    ) { picked ->
        picked.forEach { controller.addPhotoUri(it.uriString) }
        if (picked.isNotEmpty()) controller.showToast(strings.wallet.toastPhotosAddedFmt.fmt(picked.size))
    }

    HeaderedScreen(modifier, header = {
                ExpressiveSegmentedGroup(
                    options = listOf(
                        strings.wallet.subTabBudget,
                        strings.wallet.subTabPhotos,
                        strings.wallet.subTabStamps,
                        strings.wallet.subTabCapsule
                    ),
                    selectedIndex = subTab,
                    onSelect = { subTab = it }
                )
            }) {

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.fillMaxSize(),
                label = "wallet_memories_subtab"
            ) { tab ->
                when (tab) {
                    0 -> {
                        val budgetScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = budgetScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            val plannedTotal = budget.transportCost + budget.accommodationCost + budget.foodCost + budget.souvenirCost + budget.otherCost
                            val actualTotal = state.settlementSummary.totalExpense
                            val ratio = if (plannedTotal > 0L) (actualTotal.toFloat() / plannedTotal.toFloat()).coerceIn(0f, 1f) else 0f

                            LiquidGlassCard(cornerRadius = 28.dp, strong = true, glowAccent = state.healthReport.isOverBudget) {
                                ExpressiveSectionHeader(
                                    title = strings.wallet.budgetSummaryTitle,
                                    subtitle = if (state.healthReport.isOverBudget) {
                                        strings.wallet.budgetOverFmt.fmt(actualTotal - plannedTotal)
                                    } else {
                                        strings.wallet.budgetRemainingFmt.fmt((plannedTotal - actualTotal).coerceAtLeast(0L))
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
                                        Text(strings.wallet.plannedBudgetLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AnimatedCounterText(
                                            targetValue = plannedTotal.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                            prefix = "¥",
                                            formatThousands = true,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.wallet.actualSpentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AnimatedCounterText(
                                            targetValue = actualTotal.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                            prefix = "¥",
                                            formatThousands = true,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (state.healthReport.isOverBudget) tokens.dangerColor else tokens.successColor
                                        )
                                    }
                                    if (state.healthReport.isOverBudget) {
                                        ExpressiveBadgeChip(strings.wallet.overBudgetBadge, glyph = "warn_amber", color = tokens.dangerColor, selected = true)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveWaveProgressBar(progress = ratio)
                                if (state.healthReport.budgetSegments.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(strings.wallet.budgetBalanceLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    BudgetBreakdownBar(segments = state.healthReport.budgetSegments)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = transCost,
                                        onValueChange = { transCost = it.filter { c -> c.isDigit() } },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.transportLabel) },
                                        singleLine = true,
                                        shape = styleShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveGlassTextField(
                                        value = accomCost,
                                        onValueChange = { accomCost = it.filter { c -> c.isDigit() } },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.lodgingLabel) },
                                        singleLine = true,
                                        shape = styleShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = foodCost,
                                        onValueChange = { foodCost = it.filter { c -> c.isDigit() } },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.foodLabel) },
                                        singleLine = true,
                                        shape = styleShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveGlassTextField(
                                        value = souvCost,
                                        onValueChange = { souvCost = it.filter { c -> c.isDigit() } },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.souvenirLabel) },
                                        singleLine = true,
                                        shape = styleShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveGlassTextField(
                                    value = otherCost,
                                    onValueChange = { otherCost = it.filter { c -> c.isDigit() } },
                                    keyboardOptions = NumberKeys,
                                    label = { Text(strings.localizeExpenseCategory("その他")) },
                                    singleLine = true,
                                    shape = styleShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("budget_other")
                                )
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = strings.wallet.updateBudgetBtn,
                                    onClick = {
                                        controller.updateBudget(
                                            budget.copy(
                                                transportCost = transCost.toLongOrNull() ?: 0L,
                                                accommodationCost = accomCost.toLongOrNull() ?: 0L,
                                                foodCost = foodCost.toLongOrNull() ?: 0L,
                                                souvenirCost = souvCost.toLongOrNull() ?: 0L,
                                                otherCost = otherCost.toLongOrNull() ?: 0L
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
                                    title = strings.wallet.splitBillTitle,
                                    subtitle = strings.wallet.splitBillSub,
                                    emoji = "coin"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = expTitle,
                                        onValueChange = { expTitle = it },
                                        label = { Text(strings.wallet.expenseTitleHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1.3f).testTag("expense_title_input")
                                    )
                                    ExpressiveGlassTextField(
                                        value = expAmount,
                                        onValueChange = { expAmount = it.filter { c -> c.isDigit() } },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.expenseAmountHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("expense_amount_input")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveTonalButton(
                                    text = said(if (receiptAsked && reading) "レシートを読んでいます…" else "レシートの写真から入れる", strings.language),
                                    icon = Icons.Default.AddPhotoAlternate,
                                    enabled = !(receiptAsked && reading),
                                    onClick = {
                                        if (offline) controller.showToast(said("電波がないため、レシートは読めません。金額を手で入れれば、すぐ記録できます", strings.language))
                                        else pickReceipt()
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("wallet_receipt_button")
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(strings.wallet.paidByLabel, style = MaterialTheme.typography.labelMedium)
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
                                AddMyselfButton(state, controller)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    EXPENSE_CATEGORIES.forEach { cat ->
                                        ExpressiveBadgeChip(
                                            text = strings.localizeExpenseCategory(cat),
                                            selected = expCategory == cat,
                                            onClick = { expCategory = cat }
                                        )
                                    }
                                }
                                if (state.members.size > 1) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(said("だれの分", strings.language), style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ExpressiveBadgeChip(
                                            text = said("全員", strings.language), selected = splitAmong.isEmpty(), onClick = { splitAmong = emptySet() },
                                            modifier = Modifier.testTag("split_everyone")
                                        )
                                        state.members.forEach { m ->
                                            ExpressiveBadgeChip(
                                                text = m.name, glyph = m.avatar, selected = m.name in splitAmong,
                                                onClick = { splitAmong = if (m.name in splitAmong) splitAmong - m.name else splitAmong + m.name },
                                                modifier = Modifier.testTag("split_${m.name}")
                                            )
                                        }
                                    }
                                    val people = splitAmong.size.takeIf { it > 0 } ?: state.members.size
                                    val whole = expAmount.toLongOrNull() ?: 0L
                                    if (whole > 0) {
                                        Text(
                                            said("1人あたり 約${(whole / people).formatGrouped()}円（${people}人）", strings.language),
                                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp).testTag("split_each")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = strings.wallet.recordExpenseBtn,
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        val amt = expAmount.toLongOrNull() ?: 0L
                                        if (expTitle.isNotBlank() && amt > 0L) {
                                            controller.addExpense(expTitle, amt, paidBy, splitAmong.joinToString(",").ifEmpty { "全員" }, expCategory)
                                            splitAmong = emptySet()
                                            expTitle = ""
                                            expAmount = ""
                                        } else {
                                            controller.showToast(strings.wallet.toastEnterExpense)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("add_expense_button")
                                )

                                if (state.settlementSummary.payments.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CustomGlyphIcon(glyph = "sparkles", size = 18.dp)
                                        Text(strings.wallet.settlementRouteLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    state.settlementSummary.payments.forEach { p ->
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                                            itemVerticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)
                                        ) {
                                            ExpressiveBadgeChip(
                                                text = strings.extra.walletSettlementArrowFmt.fmt(p.fromMember, p.toMember, p.amount.formatGrouped()),
                                                color = tokens.successColor,
                                                selected = true
                                            )
                                            ExpressiveTonalButton(
                                                text = said("渡した", strings.language), onClick = { controller.settlePayment(p) },
                                                modifier = Modifier.testTag("settled_${p.fromMember}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.expenses.isEmpty()) {
                            item(key = "exp_empty") {
                                ExpressiveEmptyState(
                                    glyph = "coin",
                                    title = strings.wallet.emptyExpenseTitle,
                                    subtitle = strings.wallet.emptyExpenseSub,
                                    actionLabel = com.example.core.i18n.said("レシートを撮って入れる"),
                                    onAction = pickReceipt
                                )
                            }
                        } else if (isWide) {
                            items(spent.chunked(2), key = { pair -> pair.joinToString("_") { "ex_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().then(styledItem()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { exp ->
                                        ExpenseItemCard(exp = exp, onEdit = { editingExpense = exp }, onDelete = { controller.deleteExpense(exp) }, modifier = Modifier.weight(1f))
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(spent, key = { "exp_${it.id}" }) { exp ->
                                ExpenseItemCard(exp = exp, onEdit = { editingExpense = exp }, onDelete = { controller.deleteExpense(exp) }, modifier = styledItem())
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = budgetScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    1 -> {
                        val photoScroll = rememberLazyListState()
                        val photoGroups = remember(state.activePlan, state.timeline, state.photos) {
                            PhotoPlaces.group(state.activePlan, state.timeline, state.photos)
                                .ifEmpty { if (state.photos.isEmpty()) emptyList() else listOf(PhotoGroup(null, null, state.photos)) }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = photoScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.wallet.photoAlbumTitle,
                                    subtitle = strings.wallet.photoAlbumSub,
                                    emoji = "camera"
                                )
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = strings.wallet.pickPhotosBtn,
                                    icon = Icons.Default.AddPhotoAlternate,
                                    onClick = pickPhotos,
                                    modifier = Modifier.fillMaxWidth().testTag("pick_photos_button")
                                )
                                Spacer(Modifier.height(8.dp))
                                ExpressiveTonalButton(
                                    text = said("旅の振り返りを見る", strings.language),
                                    onClick = { onOpenModal(ModalFeature.TripRecap) },
                                    modifier = Modifier.fillMaxWidth().testTag("trip_recap_button")
                                )
                            }
                        }

                        if (state.photos.isEmpty()) {
                            item(key = "photos_empty") {
                                ExpressiveEmptyState(
                                    glyph = "camera",
                                    title = strings.wallet.emptyPhotosTitle,
                                    subtitle = strings.wallet.emptyPhotosSub,
                                    actionLabel = strings.wallet.pickPhotosBtn,
                                    onAction = pickPhotos
                                )
                            }
                        }

                        val photoCols = if (isWide) 4 else 2
                        photoGroups.forEach { group ->
                        val groupKey = "${group.day}_${group.stop?.id}"
                        if (photoGroups.size > 1 || group.day != null) {
                            item(key = "ph_head_$groupKey") {
                                Text(
                                    text = photoHeading(group, strings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 6.dp).testTag("photo_heading")
                                )
                            }
                        }
                        items(
                            group.photos.chunked(photoCols),
                            key = { chunk -> chunk.joinToString("_") { p -> "ph_${p.id}" } }
                        ) { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth().then(styledItem()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                chunk.forEach { photo ->
                                    LiquidGlassCard(
                                        modifier = Modifier.weight(1f).testTag("photo_${photo.id}"),
                                        cornerRadius = 24.dp,
                                        contentPadding = PaddingValues(6.dp),
                                        onClick = { openPhoto = photo.id }
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(styleShape(18.dp))) {
                                            PlatformPhotoImage(
                                                uriString = photo.photoUri,
                                                contentDescription = strings.wallet.tripPhotoDesc,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            ExpressiveGlassIconButton(
                                                onClick = { controller.deletePhoto(photo) }, bursts = Bursts.CARD,
                                                tint = Color.White,
                                                containerColor = Color.Black.copy(alpha = 0.42f),
                                                modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.wallet.deletePhotoDesc, tint = Color.White)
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
                            }
                            PlatformLazyVerticalScrollbar(
                                state = photoScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    2 -> {
                        val bingoScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = bingoScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            val items = remember(state.prefs.bingoItems, strings.language) {
                                CatalogTranslationsC.localizedBingoItems(state.prefs.bingoItems, strings.language)
                            }
                            val completedSet = items.filter { it.isCompleted }.map { it.index }.toSet()
                            val lines = listOf(
                                listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
                                listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
                                listOf(0, 4, 8), listOf(2, 4, 6)
                            )
                            val bingoCount = lines.count { line -> line.all { completedSet.contains(it) } }

                            LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                                ExpressiveSectionHeader(
                                    title = strings.wallet.bingoTitle,
                                    subtitle = strings.wallet.bingoSubtitleFmt.fmt(bingoCount),
                                    emoji = "bingo"
                                )
                                Spacer(Modifier.height(10.dp))
                                items.chunked(3).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        row.forEach { cell ->
                                            StyledSurface(
                                                onClick = { controller.toggleBingoCell(cell.index) },
                                                shape = styleShape(20.dp),
                                                color = if (cell.isCompleted) {
                                                    tokens.successColor.copy(alpha = 0.22f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .heightIn(min = 96.dp)
                                                    .platformClickableCursor()
                                            ) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        CustomGlyphIcon(glyph = cell.emoji, size = 28.dp)
                                                        Text(
                                                            cell.title,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 6
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(title = strings.wallet.stampBookTitle, emoji = "stamp")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = stampTitle,
                                        onValueChange = { stampTitle = it },
                                        label = { Text(strings.wallet.stampSpotHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("stamp_title_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = strings.wallet.stampActionBtn,
                                        icon = Icons.Default.Verified,
                                        onClick = {
                                            if (stampTitle.isNotBlank()) {
                                                controller.addStamp(stampTitle, "観光", stampIcon, paidBy, "")
                                                stampTitle = ""
                                            } else {
                                                controller.showToast(strings.wallet.toastEnterStampSpot)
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
                                        ExpressiveBadgeChip(
                                            text = CatalogTranslations.localizedGlyphLabel(ic, strings.language),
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
                                modifier = styledItem()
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
                                            Text(strings.wallet.stampedByFmt.fmt(st.stampedByName), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    ExpressiveGlassIconButton(onClick = { controller.deleteStamp(st) }, bursts = Bursts.CARD, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.wallet.deleteStampDesc)
                                    }
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = bingoScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    else -> {
                        val capsuleScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = capsuleScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.wallet.capsuleTitle,
                                    subtitle = strings.wallet.capsuleSub,
                                    emoji = "capsule"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = capTitle,
                                        onValueChange = { capTitle = it },
                                        label = { Text(strings.wallet.capsuleTitleHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    ExpressiveGlassTextField(
                                        value = capYear,
                                        onValueChange = { capYear = it.filter { c -> c.isDigit() }.take(4) },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.wallet.capsuleYearHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveGlassTextField(
                                    value = capMessage,
                                    onValueChange = { capMessage = it },
                                    label = { Text(strings.wallet.capsuleMessageHint) },
                                    shape = styleShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                ExpressiveGradientButton(
                                    text = strings.wallet.capsuleSealBtn,
                                    onClick = {
                                        if (capTitle.isNotBlank() && capMessage.isNotBlank()) {
                                            controller.addTimeCapsule(capTitle, capYear.toIntOrNull() ?: (platformCurrentYear() + 2), paidBy, capMessage)
                                            capTitle = ""
                                            capMessage = ""
                                        } else {
                                            controller.showToast(strings.wallet.toastEnterCapsule)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        items(state.prefs.timeCapsules, key = { it.id }) { cap ->
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = styledItem()) {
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
                                    ExpressiveBadgeChip(strings.wallet.capsuleOpenYearFmt.fmt(cap.targetOpenYear), selected = true)
                                    ExpressiveGlassIconButton(onClick = { breaking = cap }, modifier = Modifier.size(48.dp).testTag("capsule_more_${cap.id}")) {
                                        Icon(Icons.Default.MoreVert, contentDescription = said("封を切る・削除", strings.language))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                val sealed = cap.targetOpenYear > platformCurrentYear() && cap.id !in opened
                                Text(
                                    if (sealed) said("${cap.targetOpenYear}年まで封をしています。あと${cap.targetOpenYear - platformCurrentYear()}年です", strings.language) else cap.message,
                                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("capsule_${cap.id}")
                                )
                                Text("by ${cap.author} (${cap.createdAt})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = capsuleScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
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
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    LiquidGlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.testTag("expense_${exp.id}"),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${exp.title} (${strings.localizeExpenseCategory(exp.category)})", style = MaterialTheme.typography.titleSmall)
                Text(strings.wallet.paidByFmt.fmt(exp.paidByMember, exp.amount), style = MaterialTheme.typography.bodySmall)
                val people = Settlement.namesOf(exp.splitForMembers)
                val rest = listOfNotNull(exp.date.trim().ifEmpty { null }, people.takeIf { it.isNotEmpty() && !Settlement.isRepayment(exp) }?.let { said("${it.joinToString("・")}の分", strings.language) })
                if (rest.isNotEmpty()) Text(rest.joinToString("  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExpressiveGlassIconButton(onClick = onEdit, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp).testTag("expense_edit_${exp.id}")) {
                Icon(Icons.Default.Edit, contentDescription = strings.extra.homeEditBtn, tint = MaterialTheme.colorScheme.primary)
            }
            ExpressiveGlassIconButton(onClick = onDelete, bursts = Bursts.CARD, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.wallet.deleteExpenseDesc, tint = tokens.dangerColor)
            }
        }
    }
}

@Composable
private fun BreakSealDialog(capsule: TimeCapsuleEntry, controller: TravelPlannerController, onRead: () -> Unit, onDone: () -> Unit) {
    val sealed = capsule.targetOpenYear > platformCurrentYear()
    ExpressiveConfirmDialog(
        onDismissRequest = onDone,
        emoji = "capsule",
        title = { Text(capsule.title) },
        text = {
            Text(
                if (sealed) said("${capsule.targetOpenYear}年まで開けない約束です。いま読むか、このカプセルを捨てることもできます。捨てると戻せません")
                else said("このカプセルを捨てると戻せません")
            )
        },
        confirmButton = {
            if (sealed) ExpressiveGradientButton(text = said("いま読む"), onClick = { onRead(); onDone() }, modifier = Modifier.testTag("capsule_read"))
            else ExpressiveTonalButton(text = LocalAppStrings.current.cancel, onClick = onDone)
        },
        dismissButton = {
            ExpressiveTonalButton(
                text = said("捨てる"), tint = LocalLiquidGlassTokens.current.dangerColor,
                onClick = { controller.deleteTimeCapsule(capsule); onDone() }, modifier = Modifier.testTag("capsule_delete")
            )
        }
    )
}
