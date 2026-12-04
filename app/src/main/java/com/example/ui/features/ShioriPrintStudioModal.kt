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
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.bcp47Locale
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

private data class AccentSwatch(val hex: String, val color: Color)

private val SHIORI_ACCENT_SWATCHES = listOf(
    AccentSwatch("#4F46E5", Color(0xFF4F46E5)),
    AccentSwatch("#BE123C", Color(0xFFBE123C)),
    AccentSwatch("#EA580C", Color(0xFFEA580C)),
    AccentSwatch("#2F6F4E", Color(0xFF2F6F4E)),
    AccentSwatch("#0284C7", Color(0xFF0284C7)),
    AccentSwatch("#1E293B", Color(0xFF1E293B))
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
    val strings = LocalAppStrings.current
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

    var activeTab by remember { mutableIntStateOf(if (initialAiMode) 1 else 0) }
    var previewSubTab by remember { mutableIntStateOf(0) }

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
        incMemoBingo,
        strings.language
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
            ),
            language = strings.language
        )
    }

    var currentMode by remember { mutableStateOf("TEMPLATE") }
    var currentHtml by remember { mutableStateOf(templateHtml) }
    var codeEditorBuffer by remember { mutableStateOf(templateHtml) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    fun pushHtmlUpdate(newHtml: String, mode: String, notice: String? = null) {
        val safe = ShioriHtmlSanitizer.sanitize(
            rawInput = newHtml,
            fallbackTitle = customCoverTitle.ifBlank { snapshot.plan.title },
            language = strings.language
        )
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

    LaunchedEffect(templateHtml, currentMode) {
        if (currentMode == "TEMPLATE") {
            currentHtml = templateHtml
            codeEditorBuffer = templateHtml
        }
    }

    val localizedPresets = remember(strings.language) {
        CatalogTranslations.localizedAiShioriStylePresets(strings.language)
    }
    var selectedAiPresetId by remember { mutableStateOf(localizedPresets.first().id) }
    var hasEditedAiPrompt by remember { mutableStateOf(false) }
    var aiStylePrompt by remember { mutableStateOf(localizedPresets.first().prompt) }
    LaunchedEffect(strings.language) {
        if (!hasEditedAiPrompt) {
            aiStylePrompt = localizedPresets.firstOrNull { it.id == selectedAiPresetId }?.prompt
                ?: localizedPresets.first().prompt
        }
    }
    var aiRefinePrompt by remember { mutableStateOf("") }
    var aiErrorMessage by remember { mutableStateOf<String?>(null) }

    val codeStats = remember(currentHtml) { ShioriHtmlSanitizer.inspectStats(currentHtml) }
    val activeTitle = customCoverTitle.ifBlank { snapshot.plan.title }
    val localizedTemplateTitle = CatalogTranslations.localizedShioriTemplateTitle(selectedTemplate.id, strings.language)
    val localizedPaperTitle = CatalogTranslations.localizedShioriPaperLabel(paperSize.id, strings.language)

    ExpressiveDialogShell(
        title = strings.modals.shioriStudioTitle,
        subtitle = if (currentMode == "AI_CODED") {
            strings.modals.shioriStudioAiSubFmt.format(codeStats.lineCount, codeStats.svgCount)
        } else {
            strings.modals.shioriStudioTplSubFmt.format(localizedTemplateTitle, localizedPaperTitle, codeStats.lineCount)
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
            ExpressiveSegmentedGroup(
                options = listOf(
                    strings.modals.shioriTabTemplate,
                    strings.modals.shioriTabAiCode,
                    strings.modals.shioriTabPreview
                ),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                scrollable = false,
                modifier = Modifier.testTag("shiori_studio_tabs")
            )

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
                    0 -> {
                        LiquidGlassCard(cornerRadius = 24.dp, strong = true, modifier = Modifier.testTag("shiori_studio_mode_template")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.modals.shioriTemplateSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (currentMode != "TEMPLATE") {
                                    ExpressiveBadgeChip(
                                        text = strings.modals.shioriBackToTemplate,
                                        selected = true,
                                        onClick = {
                                            currentMode = "TEMPLATE"
                                            currentHtml = templateHtml
                                            codeEditorBuffer = templateHtml
                                            statusNotice = strings.modals.shioriModeTpl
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
                                    val tplTitle = CatalogTranslations.localizedShioriTemplateTitle(tpl.id, strings.language)
                                    val tplSub = CatalogTranslations.localizedShioriTemplateSubtitle(tpl.id, strings.language)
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
                                                statusNotice = tplTitle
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
                                                    text = tplTitle,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = tplSub,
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
                            Text(strings.modals.shioriPaperSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShioriPaperSize.entries.forEach { size ->
                                    ExpressiveBadgeChip(
                                        text = CatalogTranslations.localizedShioriPaperLabel(size.id, strings.language),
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
                                    Text(strings.modals.shioriInkSaverTitle, style = MaterialTheme.typography.titleSmall)
                                    Text(strings.modals.shioriInkSaverSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text(strings.modals.shioriAccentLabel, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                SHIORI_ACCENT_SWATCHES.forEachIndexed { idx, swatch ->
                                    val picked = accentHex.equals(swatch.hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(if (picked) 38.dp else 32.dp)
                                            .clip(CircleShape)
                                            .background(swatch.color)
                                            .clickable {
                                                accentHex = swatch.hex
                                                currentMode = "TEMPLATE"
                                                strings.modals.shioriSwatches.getOrNull(idx)?.let { statusNotice = it }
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
                                label = { Text(strings.modals.shioriCoverTitleHint) },
                                placeholder = { Text(strings.extra.modalShioriTitlePlaceholder) },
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
                                label = { Text(strings.modals.shioriTaglineHint) },
                                placeholder = { Text(strings.extra.modalShioriTaglinePlaceholder) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        LiquidGlassCard(cornerRadius = 24.dp) {
                            Text(strings.modals.shioriIncludeSections, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveBadgeChip("${strings.extra.modalShioriSecTimeline} (${snapshot.timeline.size})", glyph = "calendar", selected = incTimeline, onClick = { incTimeline = !incTimeline; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("${strings.extra.modalShioriSecFood} (${snapshot.foodPlans.size})", glyph = "food_bento", selected = incFood, onClick = { incFood = !incFood; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip("${strings.extra.modalShioriSecChecklist} (${snapshot.checklist.size})", glyph = "backpack", selected = incPacking, onClick = { incPacking = !incPacking; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip(strings.extra.modalShioriSecBudget, glyph = "wallet", selected = incBudget, onClick = { incBudget = !incBudget; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip(strings.extra.modalShioriSecEmergency, glyph = "shield", selected = incCrowdSafety, onClick = { incCrowdSafety = !incCrowdSafety; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip(strings.collab.subTabFamily, glyph = "avatar_family", selected = incMembers, onClick = { incMembers = !incMembers; currentMode = "TEMPLATE" })
                                ExpressiveBadgeChip(strings.wallet.bingoTitle, glyph = "bingo", selected = incMemoBingo, onClick = { incMemoBingo = !incMemoBingo; currentMode = "TEMPLATE" })
                            }
                            Spacer(Modifier.height(10.dp))
                            ExpressiveTonalButton(
                                text = strings.modals.shioriCheckPreviewBtn,
                                icon = Icons.Default.Visibility,
                                onClick = {
                                    previewSubTab = 0
                                    activeTab = 2
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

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
                                    Text(strings.modals.shioriAiStudioTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        strings.modals.shioriAiStudioSubFmt.format(GeminiService.MODEL_DISPLAY_NAME),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveStatPill(
                                    label = strings.modals.shioriStatLines,
                                    value = strings.modals.shioriStatLinesFmt.format(codeStats.lineCount),
                                    glyph = "code_spark",
                                    modifier = Modifier.weight(1f)
                                )
                                ExpressiveStatPill(
                                    label = strings.modals.shioriStatSvg,
                                    value = strings.modals.shioriStatSvgFmt.format(codeStats.svgCount),
                                    accent = MaterialTheme.colorScheme.secondary,
                                    glyph = "palette",
                                    modifier = Modifier.weight(1f)
                                )
                                ExpressiveStatPill(
                                    label = strings.modals.shioriStatCss,
                                    value = if (codeStats.hasPrintMediaCss) strings.modals.shioriStatCssOpt else strings.modals.shioriStatCssStd,
                                    accent = tokens.successColor,
                                    glyph = "check_shield",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(strings.modals.shioriPresetTitle, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                localizedPresets.forEach { preset ->
                                    ExpressiveBadgeChip(
                                        text = "${preset.label} [${preset.badge}]",
                                        glyph = "sparkles",
                                        selected = selectedAiPresetId == preset.id,
                                        onClick = {
                                            selectedAiPresetId = preset.id
                                            aiStylePrompt = preset.prompt
                                            hasEditedAiPrompt = false
                                        },
                                        modifier = Modifier.testTag("ai_shiori_preset_${preset.id}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = aiStylePrompt,
                                onValueChange = {
                                    aiStylePrompt = it
                                    hasEditedAiPrompt = true
                                },
                                label = { Text(strings.modals.shioriPromptLabel) },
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
                                        text = CatalogTranslations.localizedShioriPaperLabel(size.id, strings.language),
                                        selected = paperSize == size,
                                        onClick = { paperSize = size }
                                    )
                                }
                                ExpressiveBadgeChip(
                                    text = if (inkSaver) strings.modals.shioriInkSaverOn else strings.modals.shioriInkSaverColor,
                                    selected = inkSaver,
                                    onClick = { inkSaver = !inkSaver }
                                )
                            }
                            Spacer(Modifier.height(10.dp))

                            if (isGeneratingAi) {
                                ExpressiveLoadingPulse(strings.modals.shioriGenerating)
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
                                text = if (isGeneratingAi) strings.modals.shioriGenerating else strings.modals.shioriGenerateBtn,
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

                        LiquidGlassCard(cornerRadius = 24.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.modals.shioriRefineTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row {
                                    IconButton(
                                        onClick = {
                                            val prev = undoStack.removeLastOrNull()
                                            if (prev != null) {
                                                redoStack.add(currentHtml)
                                                currentHtml = prev
                                                codeEditorBuffer = prev
                                                statusNotice = strings.undoDesc
                                            }
                                        },
                                        enabled = undoStack.isNotEmpty(),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undoDesc)
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = redoStack.removeLastOrNull()
                                            if (next != null) {
                                                undoStack.add(currentHtml)
                                                currentHtml = next
                                                codeEditorBuffer = next
                                                statusNotice = strings.redoDesc
                                            }
                                        },
                                        enabled = redoStack.isNotEmpty(),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = strings.redoDesc)
                                    }
                                }
                            }
                            Text(
                                strings.modals.shioriRefineSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                strings.modals.shioriQuickRefines.forEach { quickRefine ->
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
                                    label = { Text(strings.modals.shioriRefineHint) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f).testTag("shiori_ai_refine_input")
                                )
                                ExpressiveTonalButton(
                                    text = if (isGeneratingAi) strings.modals.shioriRefining else strings.modals.shioriRefineBtn,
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

                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("shiori_studio_mode_preview"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpressiveSegmentedGroup(
                                options = listOf(
                                    strings.modals.shioriSubPreview,
                                    strings.modals.shioriSubCode,
                                    strings.modals.shioriSubSavedFmt.format(state.prefs.savedShioriEditions.size)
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
                                                    text = strings.modals.shioriSandboxBadge,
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
                                            unavailableMessage = strings.modals.shioriWebViewUnavailable,
                                            language = strings.language,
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
                                            Text(strings.modals.shioriCodeEditorTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            ExpressiveBadgeChip(
                                                text = strings.copy,
                                                onClick = {
                                                    ClipboardUtils.copyText(context, strings.modals.shioriCodeEditorTitle, codeEditorBuffer)
                                                    viewModel.showToast(strings.modals.btToastCopiedCode)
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
                                                text = strings.modals.shioriApplyCodeBtn,
                                                icon = Icons.Default.Visibility,
                                                onClick = {
                                                    pushHtmlUpdate(codeEditorBuffer, "AI_CODED", strings.modals.shioriApplyCodeBtn)
                                                    previewSubTab = 0
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ExpressiveTonalButton(
                                                text = strings.copy,
                                                icon = Icons.Default.ContentCopy,
                                                onClick = {
                                                    ClipboardUtils.copyText(context, strings.modals.shioriCodeEditorTitle, codeEditorBuffer)
                                                    viewModel.showToast(strings.modals.btToastCopiedCode)
                                                }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    if (state.prefs.savedShioriEditions.isEmpty()) {
                                        ExpressiveEmptyState(
                                            glyph = "book_open",
                                            title = strings.modals.shioriSavedEmptyTitle,
                                            subtitle = strings.modals.shioriSavedEmptySub
                                        )
                                    } else {
                                        val fmt = remember(strings.language) { SimpleDateFormat("MM/dd HH:mm", strings.bcp47Locale()) }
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
                                                            text = "${if (edition.mode == "AI_CODED") strings.modals.shioriModeAi else strings.modals.shioriModeTpl} | ${fmt.format(Date(edition.updatedAt))}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        ExpressiveBadgeChip(
                                                            text = strings.modals.shioriOpenBtn,
                                                            selected = true,
                                                            onClick = {
                                                                pushHtmlUpdate(edition.htmlContent, edition.mode, edition.title)
                                                                previewSubTab = 0
                                                            }
                                                        )
                                                        IconButton(
                                                            onClick = { viewModel.deleteShioriEdition(edition.id) },
                                                            modifier = Modifier.size(48.dp)
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = strings.home.deleteDesc, tint = tokens.dangerColor)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveGradientButton(
                    text = strings.modals.shioriPrintBtn,
                    icon = Icons.Default.Print,
                    onClick = {
                        ShioriPrintManager.printHtmlBooklet(
                            context = context,
                            jobName = activeTitle,
                            rawHtml = currentHtml,
                            paperSize = paperSize,
                            monochrome = inkSaver,
                            language = strings.language,
                            onStatus = { msg -> viewModel.showToast(msg) }
                        )
                    },
                    modifier = Modifier.weight(1.25f).testTag("shiori_print_button")
                )
                ExpressiveTonalButton(
                    text = strings.modals.shioriShareHtmlBtn,
                    icon = Icons.Default.Share,
                    onClick = {
                        ShioriPrintManager.shareHtmlBookletFile(
                            context = context,
                            title = activeTitle,
                            rawHtml = currentHtml,
                            language = strings.language,
                            onStatus = { msg -> viewModel.showToast(msg) }
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("shiori_share_html_button")
                )
                ExpressiveTonalButton(
                    text = strings.modals.shioriSaveBtn,
                    icon = Icons.Default.BookmarkAdd,
                    tint = tokens.successColor,
                    onClick = {
                        viewModel.saveShioriEdition(
                            title = activeTitle,
                            mode = currentMode,
                            stylePrompt = if (currentMode == "AI_CODED") aiStylePrompt else localizedTemplateTitle,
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
    unavailableMessage: String,
    language: com.example.core.i18n.AppLanguage,
    modifier: Modifier = Modifier
) {
    val safeHtml = remember(html, language) {
        ShioriHtmlSanitizer.sanitize(html, language = language)
    }
    var initError by remember { mutableStateOf<String?>(null) }

    if (initError != null) {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = unavailableMessage,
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
                    initError = err.localizedMessage ?: unavailableMessage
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
