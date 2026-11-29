package com.example.ui.features

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveStatPill
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.service.GeminiService
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintManager
import com.example.service.shiori.ShioriPrintOptions
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AccentSwatch(val name: String, val hex: String, val color: Color)

private val SHIORI_ACCENT_SWATCHES = listOf(
    AccentSwatch("インディゴ", "#4F46E5", Color(0xFF4F46E5)),
    AccentSwatch("茜レッド", "#BE123C", Color(0xFFBE123C)),
    AccentSwatch("サンセット", "#EA580C", Color(0xFFEA580C)),
    AccentSwatch("抹茶グリーン", "#2F6F4E", Color(0xFF2F6F4E)),
    AccentSwatch("スカイシアン", "#0284C7", Color(0xFF0284C7)),
    AccentSwatch("モノクロ墨", "#1E293B", Color(0xFF1E293B))
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShioriPrintStudioModal(
    viewModel: TravelViewModel,
    initialAiMode: Boolean = false,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isGeneratingAi by viewModel.isGeneratingAiShiori.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val snapshot = remember(
        state.activePlan,
        state.timeline,
        state.checklist,
        state.foodPlans,
        state.wishPlaces,
        state.members,
        state.roomAllocations,
        state.stickyNotes,
        state.budget,
        state.expenses,
        state.settlementSummary,
        state.prefs.bingoItems,
        state.prefs.customRendezvousSpots
    ) {
        viewModel.buildActiveShioriSnapshot()
    }

    // 0 = Template Studio, 1 = AI Code Shiori Studio, 2 = Preview / Code / Saved Library
    var activeTab by remember { mutableIntStateOf(if (initialAiMode) 1 else 0) }
    // Sub-tab inside Tab 2: 0 = Live Print Preview, 1 = HTML/CSS/SVG Code Inspector, 2 = Saved Library
    var previewSubTab by remember { mutableIntStateOf(0) }

    // Template options
    var selectedTemplate by remember { mutableStateOf(ShioriBookletTemplate.MAGAZINE_A4) }
    var paperSize by remember { mutableStateOf(ShioriPaperSize.A4_PORTRAIT) }
    var accentHex by remember { mutableStateOf(selectedTemplate.defaultAccentHex) }
    var customCoverTitle by remember(state.activePlan?.id) {
        mutableStateOf(state.prefs.shioriCustomTitle.ifBlank { state.activePlan?.title ?: "" })
    }
    var customTagline by remember { mutableStateOf("") }
    var inkSaver by remember { mutableStateOf(false) }
    var incTimeline by remember { mutableStateOf(true) }
    var incFood by remember { mutableStateOf(true) }
    var incPacking by remember { mutableStateOf(true) }
    var incBudget by remember { mutableStateOf(true) }
    var incCrowdSafety by remember { mutableStateOf(true) }
    var incMembers by remember { mutableStateOf(true) }
    var incMemoBingo by remember { mutableStateOf(true) }

    val templateHtml = remember(
        snapshot,
        selectedTemplate,
        paperSize,
        accentHex,
        customCoverTitle,
        customTagline,
        inkSaver,
        incTimeline,
        incFood,
        incPacking,
        incBudget,
        incCrowdSafety,
        incMembers,
        incMemoBingo
    ) {
        ShioriPrintBookletEngine.generateHtml(
            snapshot = snapshot,
            options = ShioriPrintOptions(
                template = selectedTemplate,
                paperSize = paperSize,
                accentColorHex = accentHex,
                customCoverTitle = customCoverTitle,
                customTagline = customTagline,
                inkSaverMonochrome = inkSaver,
                includeTimeline = incTimeline,
                includeFoodAndAllergens = incFood,
                includePackingChecklist = incPacking,
                includeBudgetAndSplit = incBudget,
                includeCrowdSafetySpots = incCrowdSafety,
                includeMembersAndRooms = incMembers,
                includeMemoAndBingo = incMemoBingo
            )
        )
    }

    // Active HTML state (can be template-built, AI-coded, manually edited, or loaded from library)
    var currentMode by remember { mutableStateOf("TEMPLATE") } // "TEMPLATE" or "AI_CODED"
    var currentHtml by remember { mutableStateOf(templateHtml) }
    var codeEditorBuffer by remember { mutableStateOf(templateHtml) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Revision history for Undo / Redo (especially handy for AI-coded iterations & manual edits)
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    fun pushHtmlUpdate(newHtml: String, mode: String, notice: String? = null) {
        val safe = ShioriHtmlSanitizer.sanitize(newHtml, customCoverTitle.ifBlank { snapshot.plan.title })
        if (currentHtml.isNotBlank() && currentHtml != safe) {
            undoStack.add(currentHtml)
            if (undoStack.size > 16) undoStack.removeAt(0)
            redoStack.clear()
        }
        currentHtml = safe
        codeEditorBuffer = safe
        currentMode = mode
        statusNotice = notice
    }

    // Keep template HTML live when in TEMPLATE mode
    LaunchedEffect(templateHtml, currentMode) {
        if (currentMode == "TEMPLATE") {
            currentHtml = templateHtml
            codeEditorBuffer = templateHtml
        }
    }

    // AI Code Studio state
    var selectedAiPresetId by remember { mutableStateOf(GeminiService.AI_SHIORI_STYLE_PRESETS.first().id) }
    var aiStylePrompt by remember { mutableStateOf(GeminiService.AI_SHIORI_STYLE_PRESETS.first().prompt) }
    var aiRefinePrompt by remember { mutableStateOf("") }
    var aiErrorMessage by remember { mutableStateOf<String?>(null) }

    val codeStats = remember(currentHtml) { ShioriHtmlSanitizer.inspectStats(currentHtml) }
    val activeTitle = customCoverTitle.ifBlank { snapshot.plan.title }

    ExpressiveDialogShell(
        title = "しおり印刷・AIコード製本スタジオ",
        subtitle = if (currentMode == "AI_CODED") {
            "AIコード設計モード | ${codeStats.lineCount}行 / SVG ${codeStats.svgCount}点"
        } else {
            "${selectedTemplate.title} | ${paperSize.label} | ${codeStats.lineCount}行"
        },
        emoji = if (activeTab == 1) "code_spark" else "printer",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Studio Mode Switcher
            ExpressiveSegmentedGroup(
                options = listOf("テンプレート製本", "AIコードしおり", "プレビュー・保存庫"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                scrollable = false,
                modifier = Modifier.testTag("shiori_studio_tabs")
            )

            // Scrollable Studio Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!statusNotice.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.successColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tokens.successColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CustomGlyphIcon(glyph = "check_green", size = 16.dp)
                            Text(
                                text = statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                when (activeTab) {
                    // =========================================================
                    // TAB 0: 6-Template Offline Booklet Print Studio
                    // =========================================================
                    0 -> {
                        LiquidGlassCard(cornerRadius = 24.dp, strong = true, modifier = Modifier.testTag("shiori_studio_mode_template")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("デザインテンプレート (6種・オフライン即時生成)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (currentMode != "TEMPLATE") {
                                    ExpressiveBadgeChip(
                                        text = "テンプレに戻す",
                                        selected = true,
                                        onClick = {
                                            currentMode = "TEMPLATE"
                                            currentHtml = templateHtml
                                            codeEditorBuffer = templateHtml
                                            statusNotice = "テンプレート製本に切り替えました"
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShioriBookletTemplate.entries.forEach { tpl ->
                                    val selected = tpl == selectedTemplate && currentMode == "TEMPLATE"
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth(0.48f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable {
                                                selectedTemplate = tpl
                                                accentHex = tpl.defaultAccentHex
                                                if (tpl == ShioriBookletTemplate.MINIMAL_INK_SAVER) {
                                                    inkSaver = true
                                                } else if (tpl == ShioriBookletTemplate.POCKET_A5) {
                                                    paperSize = ShioriPaperSize.A5_BOOKLET
                                                }
                                                currentMode = "TEMPLATE"
                                                statusNotice = "「${tpl.title}」レイアウトを適用しました"
                                            }
                                            .testTag("shiori_template_${tpl.id}"),
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                CustomGlyphIcon(glyph = tpl.badgeGlyph, size = 18.dp)
                                                Text(
                                                    text = tpl.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = tpl.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        LiquidGlassCard(cornerRadius = 24.dp) {
                            Text("用紙サイズ・印刷モード・表紙カスタマイズ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShioriPaperSize.entries.forEach { size ->
                                    ExpressiveBadgeChip(
                                        text = size.label,
                                        glyph = "printer",
                                        selected = paperSize == size,
                                        onClick = {
                                            paperSize = size
                                            currentMode = "TEMPLATE"
                                        },
                                        modifier = Modifier.testTag("shiori_paper_${size.id}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("省インク・モノクロ印刷最適モード", style = MaterialTheme.typography.titleSmall)
                                    Text("背景の濃い塗りを抑え、白黒プリンタでもくっきり印刷", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = inkSaver,
                                    onCheckedChange = {
                                        inkSaver = it
                                        currentMode = "TEMPLATE"
                                    },
                                    modifier = Modifier.testTag("shiori_inksaver_switch")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("表紙アクセントカラー", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                SHIORI_ACCENT_SWATCHES.forEach { swatch ->
                                    val picked = accentHex.equals(swatch.hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(if (picked) 38.dp else 32.dp)
                                            .clip(CircleShape)
                                            .background(swatch.color)
                                            .clickable {
                                                accentHex = swatch.hex
                                                currentMode = "TEMPLATE"
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (picked) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customCoverTitle,
                                onValueChange = {
                                    customCoverTitle = it
                                    currentMode = "TEMPLATE"
                                },
                                label = { Text("表紙タイトル (空欄時はプラン名)") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().testTag("shiori_cover_title_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customTagline,
                                onValueChange = {
                                    customTagline = it
                                    currentMode = "TEMPLATE"
                                },
                                label = { Text("サブタイトル / ひとこと (任意)") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        LiquidGlassCard(cornerRadius = 24.dp) {
                            Text("しおりに含めるセクション", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveBadgeChip("行程表 (${snapshot.timeline.size})", glyph = "calendar", selected = incTimeline, onClick = { incTimeline = !incTimeline; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("グルメ・アレルギー (${snapshot.foodPlans.size})", glyph = "food_bento", selected = incFood, onClick = { incFood = !incFood; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("持ち物 (${snapshot.checklist.size})", glyph = "backpack", selected = incPacking, onClick = { incPacking = !incPacking; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("予算・割り勘", glyph = "wallet", selected = incBudget, onClick = { incBudget = !incBudget; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("混雑時合流スポット", glyph = "shield", selected = incCrowdSafety, onClick = { incCrowdSafety = !incCrowdSafety; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("メンバー・部屋割り", glyph = "avatar_family", selected = incMembers, onClick = { incMembers = !incMembers; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("付箋メモ＆ビンゴ", glyph = "bingo", selected = incMemoBingo, onClick = { incMemoBingo = !incMemoBingo; currentMode = "TEMPLATE" })
                            }
                            Spacer(Modifier.height(10.dp))
                            ExpressiveTonalButton(
                                text = "印刷プレビューを確認する",
                                icon = Icons.Default.Visibility,
                                onClick = {
                                    previewSubTab = 0
                                    activeTab = 2
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // =========================================================
                    // TAB 1: AI-Coded Shiori Studio (HTML5 + CSS3 + inline SVG)
                    // =========================================================
                    1 -> {
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            strong = true,
                            glowAccent = true,
                            modifier = Modifier.testTag("shiori_studio_mode_ai")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CustomGlyphIcon(glyph = "code_spark", size = 26.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("AIコード生成しおり工房 (画像生成ではなくHTML/CSS/SVG)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${GeminiService.MODEL_DISPLAY_NAME} が実データを組み込んだ印刷用HTML5 + @media print CSS + インラインSVGコードを直接コーディングします。文字が潰れず、PDF印刷・HTML保存・コード編集が可能です。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveStatPill(
                                    label = "コード行数",
                                    value = "${codeStats.lineCount}行",
                                    glyph = "code_spark",
                                    modifier = Modifier.weight(1f)
                                )
                                ExpressiveStatPill(
                                    label = "SVG図版",
                                    value = "${codeStats.svgCount}点",
                                    accent = MaterialTheme.colorScheme.secondary,
                                    glyph = "palette",
                                    modifier = Modifier.weight(1f)
                                )
                                ExpressiveStatPill(
                                    label = "印刷CSS",
                                    value = if (codeStats.hasPrintMediaCss) "最適化済" else "標準",
                                    accent = tokens.successColor,
                                    glyph = "check_shield",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("スタイルプリセットを選択 (タップで指示文に反映)", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GeminiService.AI_SHIORI_STYLE_PRESETS.forEach { preset ->
                                    ExpressiveBadgeChip(
                                        text = "${preset.label} [${preset.badge}]",
                                        glyph = "sparkles",
                                        selected = selectedAiPresetId == preset.id,
                                        onClick = {
                                            selectedAiPresetId = preset.id
                                            aiStylePrompt = preset.prompt
                                        },
                                        modifier = Modifier.testTag("ai_shiori_preset_${preset.id}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = aiStylePrompt,
                                onValueChange = { aiStylePrompt = it },
                                label = { Text("AIへのデザイン・組版・SVGコード指示") },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().testTag("shiori_ai_prompt_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShioriPaperSize.entries.forEach { size ->
                                    ExpressiveBadgeChip(
                                        text = size.label,
                                        selected = paperSize == size,
                                        onClick = { paperSize = size }
                                    )
                                }
                                ExpressiveBadgeChip(
                                    text = if (inkSaver) "省インクON" else "カラー版",
                                    selected = inkSaver,
                                    onClick = { inkSaver = !inkSaver }
                                )
                            }
                            Spacer(Modifier.height(10.dp))

                            if (isGeneratingAi) {
                                ExpressiveLoadingPulse("${GeminiService.MODEL_DISPLAY_NAME} がHTML5 / CSS3 / SVGしおりをコーディング中...")
                            }

                            if (!aiErrorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = tokens.dangerColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, tokens.dangerColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                ) {
                                    Text(
                                        text = aiErrorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.dangerColor,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            ExpressiveGradientButton(
                                text = if (isGeneratingAi) "コード生成中..." else "AIにコードでしおりを書かせる",
                                icon = Icons.Default.AutoAwesome,
                                enabled = !isGeneratingAi,
                                onClick = {
                                    aiErrorMessage = null
                                    scope.launch {
                                        val res = viewModel.generateAiCodedShiori(
                                            stylePrompt = aiStylePrompt,
                                            paperSize = paperSize,
                                            inkSaver = inkSaver
                                        )
                                        if (res.errorMessage != null) {
                                            aiErrorMessage = res.errorMessage
                                        } else if (res.html.isNotBlank()) {
                                            pushHtmlUpdate(res.html, "AI_CODED", res.summary)
                                            previewSubTab = 0
                                            activeTab = 2
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("shiori_ai_generate_button")
                            )
                        }

                        // Iterative AI Code Refinement + Undo/Redo Card
                        LiquidGlassCard(cornerRadius = 24.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("さらにAIでコード修正 (リファイン)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row {
                                    IconButton(
                                        onClick = {
                                            val prev = undoStack.removeLastOrNull()
                                            if (prev != null) {
                                                redoStack.add(currentHtml)
                                                currentHtml = prev
                                                codeEditorBuffer = prev
                                                statusNotice = "ひとつ前のしおりコードへ戻しました"
                                            }
                                        },
                                        enabled = undoStack.isNotEmpty(),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "コードを元に戻す")
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = redoStack.removeLastOrNull()
                                            if (next != null) {
                                                undoStack.add(currentHtml)
                                                currentHtml = next
                                                codeEditorBuffer = next
                                                statusNotice = "しおりコードをやり直しました"
                                            }
                                        },
                                        enabled = redoStack.isNotEmpty(),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "コードをやり直す")
                                    }
                                }
                            }
                            Text(
                                "現在プレビュー中のHTML/CSS/SVGコードを元に、色味・文字サイズ・SVG図解・段組みをAIがピンポイント修正します。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "文字を全体的に15%大きくしてシニアも見やすく",
                                    "表紙に季節感あるSVGイラストを追加して豪華に",
                                    "2ページ以内に収まるようコンパクト2段組に調整",
                                    "緊急連絡カードと集合スポットを一番目立つ枠にして"
                                ).forEach { quickRefine ->
                                    ExpressiveBadgeChip(
                                        text = quickRefine,
                                        onClick = { aiRefinePrompt = quickRefine }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = aiRefinePrompt,
                                    onValueChange = { aiRefinePrompt = it },
                                    label = { Text("修正したい点を入力...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f).testTag("shiori_ai_refine_input")
                                )
                                ExpressiveTonalButton(
                                    text = if (isGeneratingAi) "修正中..." else "AI修正",
                                    icon = Icons.Default.Code,
                                    enabled = !isGeneratingAi,
                                    onClick = {
                                        aiErrorMessage = null
                                        scope.launch {
                                            val res = viewModel.refineAiCodedShiori(currentHtml, aiRefinePrompt)
                                            if (res.errorMessage != null) {
                                                aiErrorMessage = res.errorMessage
                                            } else if (res.html.isNotBlank()) {
                                                pushHtmlUpdate(res.html, "AI_CODED", res.summary)
                                                aiRefinePrompt = ""
                                                previewSubTab = 0
                                                activeTab = 2
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("shiori_ai_refine_button")
                                )
                            }
                        }
                    }

                    // =========================================================
                    // TAB 2: Live Sandboxed Preview / Code Editor / Saved Library
                    // =========================================================
                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("shiori_studio_mode_preview"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpressiveSegmentedGroup(
                                options = listOf(
                                    "印刷プレビュー",
                                    "HTML/SVGコード",
                                    "保存庫 (${state.prefs.savedShioriEditions.size})"
                                ),
                                selectedIndex = previewSubTab,
                                onSelect = { previewSubTab = it },
                                scrollable = false
                            )

                            when (previewSubTab) {
                                0 -> {
                                    LiquidGlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                CustomGlyphIcon(glyph = "check_shield", size = 16.dp)
                                                Text(
                                                    text = "安全サンドボックス表示 (JS/外部通信遮断済)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.successColor
                                                )
                                            }
                                            Text(
                                                text = "${codeStats.byteSize / 1024}KB / SVG:${codeStats.svgCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        SandboxedShioriPreviewWebView(
                                            html = currentHtml,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(340.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                        )
                                    }
                                }

                                1 -> {
                                    LiquidGlassCard(cornerRadius = 24.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("HTML5 / CSS3 / SVG ソースコード", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            ExpressiveBadgeChip(
                                                text = "コピー",
                                                onClick = {
                                                    ClipboardUtils.copyText(context, "しおりHTMLコード", codeEditorBuffer)
                                                    viewModel.showToast("しおりHTMLコードをコピーしました")
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = codeEditorBuffer,
                                            onValueChange = { codeEditorBuffer = it },
                                            textStyle = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp
                                            ),
                                            minLines = 10,
                                            maxLines = 14,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("shiori_code_editor")
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ExpressiveGradientButton(
                                                text = "編集コードをプレビューへ反映",
                                                icon = Icons.Default.Visibility,
                                                onClick = {
                                                    pushHtmlUpdate(codeEditorBuffer, "AI_CODED", "手編集コードをサニタイズして反映しました")
                                                    previewSubTab = 0
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ExpressiveTonalButton(
                                                text = "コピー",
                                                icon = Icons.Default.ContentCopy,
                                                onClick = {
                                                    ClipboardUtils.copyText(context, "しおりHTML", codeEditorBuffer)
                                                    viewModel.showToast("HTMLコードをコピーしました")
                                                }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    if (state.prefs.savedShioriEditions.isEmpty()) {
                                        ExpressiveEmptyState(
                                            glyph = "book_open",
                                            title = "保存済みのしおりはまだありません",
                                            subtitle = "下の「保存」ボタンから、お気に入りのテンプレート版やAIコード設計しおりをいつでも再利用できるよう保管できます。"
                                        )
                                    } else {
                                        val fmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN) }
                                        state.prefs.savedShioriEditions.forEach { edition ->
                                            LiquidGlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            CustomGlyphIcon(
                                                                glyph = if (edition.mode == "AI_CODED") "code_spark" else "book_open",
                                                                size = 18.dp
                                                            )
                                                            Text(
                                                                text = edition.title,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(
                                                            text = "${if (edition.mode == "AI_CODED") "AIコード設計" else "テンプレート製本"} | ${fmt.format(Date(edition.updatedAt))}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        ExpressiveBadgeChip(
                                                            text = "開く",
                                                            selected = true,
                                                            onClick = {
                                                                pushHtmlUpdate(edition.htmlContent, edition.mode, "保存済み「${edition.title}」を読み込みました")
                                                                previewSubTab = 0
                                                            }
                                                        )
                                                        IconButton(
                                                            onClick = { viewModel.deleteShioriEdition(edition.id) },
                                                            modifier = Modifier.size(48.dp)
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = "保存しおり削除", tint = tokens.dangerColor)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Persistent Bottom Print / Share / Save Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveGradientButton(
                    text = "印刷 / PDF",
                    icon = Icons.Default.Print,
                    onClick = {
                        ShioriPrintManager.printHtmlBooklet(
                            context = context,
                            jobName = activeTitle,
                            rawHtml = currentHtml,
                            paperSize = paperSize,
                            monochrome = inkSaver,
                            onStatus = { msg -> viewModel.showToast(msg) }
                        )
                    },
                    modifier = Modifier.weight(1.25f).testTag("shiori_print_button")
                )
                ExpressiveTonalButton(
                    text = "HTML共有",
                    icon = Icons.Default.Share,
                    onClick = {
                        ShioriPrintManager.shareHtmlBookletFile(
                            context = context,
                            title = activeTitle,
                            rawHtml = currentHtml,
                            onStatus = { msg -> viewModel.showToast(msg) }
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("shiori_share_html_button")
                )
                ExpressiveTonalButton(
                    text = "保存",
                    icon = Icons.Default.BookmarkAdd,
                    tint = tokens.successColor,
                    onClick = {
                        viewModel.saveShioriEdition(
                            title = activeTitle,
                            mode = currentMode,
                            stylePrompt = if (currentMode == "AI_CODED") aiStylePrompt else selectedTemplate.title,
                            htmlContent = currentHtml
                        )
                    },
                    modifier = Modifier.testTag("shiori_save_edition_button")
                )
            }
        }
    }
}

@Composable
private fun SandboxedShioriPreviewWebView(
    html: String,
    modifier: Modifier = Modifier
) {
    val safeHtml = remember(html) { ShioriHtmlSanitizer.sanitize(html) }
    var initError by remember { mutableStateOf<String?>(null) }

    if (initError != null) {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "この環境ではWebViewプレビューを表示できません（印刷・HTML共有・コード表示は利用可能です）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        AndroidView(
            factory = { ctx ->
                runCatching {
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        }
                    }
                }.getOrElse { err ->
                    initError = err.localizedMessage ?: "プレビュー初期化不可"
                    android.widget.FrameLayout(ctx)
                }
            },
            update = { view ->
                val webView = view as? WebView ?: return@AndroidView
                if (webView.tag != safeHtml) {
                    webView.tag = safeHtml
                    webView.loadDataWithBaseURL("https://shiori.local/", safeHtml, "text/html", "UTF-8", null)
                }
            },
            onRelease = { view ->
                (view as? WebView)?.let { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.destroy()
                    }
                }
            },
            modifier = modifier
        )
    }
}
