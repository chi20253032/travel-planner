package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeAiProposalType
import com.example.core.i18n.localizePersona
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.rememberPlatformImagePicker
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveGlassIconButton
import com.example.core.uikit.ExpressiveGlassSlider
import com.example.core.uikit.ExpressiveGlassSwitch
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard
import com.example.service.AiPresetsCatalog
import com.example.ui.state.TravelPlannerController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConciergeScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenShioriStudio: (() -> Unit)? = null
) {
    val state by controller.uiState.collectAsState()
    val messages by controller.aiMessages.collectAsState()
    val isThinking by controller.isAiThinking.collectAsState()
    val pendingProposals by controller.pendingAiProposals.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var prompt by remember { mutableStateOf("") }
    var attachedImageBase64 by remember { mutableStateOf<String?>(null) }
    var showSettingsAndMemory by remember { mutableStateOf(false) }

    var memoryKey by remember { mutableStateOf("") }
    var memoryValue by remember { mutableStateOf("") }

    val pickImage = rememberPlatformImagePicker(
        maxItems = 1,
        includeBase64 = true
    ) { picked ->
        val first = picked.firstOrNull()
        val b64 = first?.base64Data
        if (!b64.isNullOrBlank()) {
            attachedImageBase64 = b64
            controller.showToast(strings.aiPhotoAttachedBadge)
        } else if (first != null) {
            controller.showToast(strings.uiKit.shizukuErrorPrefix + " < 6 MB")
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LiquidGlassCard(cornerRadius = 28.dp, strong = true, glowAccent = true) {
                    ExpressiveSectionHeader(
                        title = strings.aiTitle,
                        subtitle = strings.aiSubtitle,
                        emoji = "sparkles"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveGlassIconButton(
                                onClick = { controller.clearAiChatHistory() },
                                enabled = !isThinking,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(48.dp).testTag("ai_reset_chat_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = strings.aiResetChat, tint = MaterialTheme.colorScheme.secondary)
                            }
                            ExpressiveBadgeChip(
                                text = if (showSettingsAndMemory) strings.aiSettingsClose else strings.aiSettingsOpen,
                                glyph = "settings",
                                selected = showSettingsAndMemory,
                                onClick = { showSettingsAndMemory = !showSettingsAndMemory },
                                modifier = Modifier.testTag("ai_settings_toggle")
                            )
                        }
                    }

                    if (showSettingsAndMemory) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.aiKillSwitch, style = MaterialTheme.typography.titleSmall, color = tokens.dangerColor)
                            ExpressiveGlassSwitch(
                                checked = state.prefs.aiKillSwitchActive,
                                onCheckedChange = {
                                    controller.updateAiConfig(state.prefs.aiModel, state.prefs.aiPersona, state.prefs.aiTemperature, it)
                                }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(strings.aiPersonaLabel, style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("優しい家族コンシェルジュ", "子連れ安全プロフェッショナル", "グルメ＆穴場ハンター", "関西弁ガイド").forEach { p ->
                                ExpressiveBadgeChip(
                                    text = strings.localizePersona(p),
                                    selected = state.prefs.aiPersona == p,
                                    onClick = { controller.updateAiConfig(state.prefs.aiModel, p, state.prefs.aiTemperature, state.prefs.aiKillSwitchActive) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${strings.aiCreativityLabel}: ${state.prefs.aiTemperature.formatDecimal(1)}", style = MaterialTheme.typography.labelMedium)
                        ExpressiveGlassSlider(
                            value = state.prefs.aiTemperature,
                            onValueChange = { controller.updateAiConfig(state.prefs.aiModel, state.prefs.aiPersona, it, state.prefs.aiKillSwitchActive) },
                            valueRange = 0f..1.3f
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(strings.aiMemoryTitle, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveGlassTextField(
                                value = memoryKey,
                                onValueChange = { memoryKey = it },
                                label = { Text(strings.aiMemoryKeyHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                            ExpressiveGlassTextField(
                                value = memoryValue,
                                onValueChange = { memoryValue = it },
                                label = { Text(strings.aiMemoryValHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            ExpressiveTonalButton(
                                text = strings.save,
                                onClick = {
                                    if (memoryKey.isNotBlank() && memoryValue.isNotBlank()) {
                                        controller.addAgentMemory("FAMILY_PREFERENCE", memoryKey, memoryValue)
                                        memoryKey = ""
                                        memoryValue = ""
                                    } else {
                                        controller.showToast("${strings.aiMemoryKeyHint} / ${strings.aiMemoryValHint}")
                                    }
                                }
                            )
                        }
                        state.agentMemories.forEach { mem ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("• ${mem.memoryKey}: ${mem.memoryValue}", style = MaterialTheme.typography.bodySmall)
                                ExpressiveGlassIconButton(onClick = { controller.deleteAgentMemory(mem) }, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.close, tint = tokens.dangerColor)
                                }
                            }
                        }
                    }
                }
            }

            if (onOpenShioriStudio != null) {
                item(key = "ai_coded_shiori_launch_card") {
                    LiquidGlassCard(cornerRadius = 26.dp, strong = true, glowAccent = true) {
                        ExpressiveSectionHeader(
                            title = strings.aiShioriCardTitle,
                            subtitle = strings.aiShioriCardSubtitle,
                            emoji = "code_spark"
                        )
                        Spacer(Modifier.height(8.dp))
                        ExpressiveGradientButton(
                            text = strings.aiShioriOpenBtn,
                            icon = Icons.Default.Code,
                            onClick = onOpenShioriStudio,
                            modifier = Modifier.fillMaxWidth().testTag("ai_tab_open_shiori_studio_btn")
                        )
                    }
                }
            }

            // 6 Quick One-Tap AI Agent Workflows
            item {
                LiquidGlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(14.dp)) {
                    ExpressiveSectionHeader(
                        title = strings.aiQuickPresetsTitle,
                        subtitle = strings.aiQuickPresetsSubtitleTemplate.fmt(state.healthReport.readinessScore),
                        emoji = "sparkles"
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple(strings.aiPresetRainTitle, "weather_rain", strings.aiPresetRainPrompt),
                            Triple(strings.aiPresetPackingTitle, "backpack", strings.aiPresetPackingPrompt),
                            Triple(strings.aiPresetFoodTitle, "food_bento", strings.aiPresetFoodPrompt),
                            Triple(strings.aiPresetScheduleTitle, "calendar", strings.aiPresetSchedulePrompt),
                            Triple(strings.aiPresetBudgetTitle, "wallet", strings.aiPresetBudgetPrompt),
                            Triple(strings.aiPresetPhraseTitle, "globe", strings.aiPresetPhrasePrompt)
                        ).forEach { (chipLabel, glyphKey, promptText) ->
                            ExpressiveBadgeChip(
                                text = chipLabel,
                                glyph = glyphKey,
                                selected = false,
                                onClick = {
                                    if (isThinking) {
                                        controller.showToast(strings.aiThinkingLabel)
                                    } else {
                                        controller.sendAiPrompt(promptText)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Pending DB Action Proposals with Per-Item & Batch Apply
            if (pendingProposals.isNotEmpty()) {
                item {
                    LiquidGlassCard(cornerRadius = 26.dp, strong = true, glowAccent = true) {
                        ExpressiveSectionHeader(
                            title = strings.aiProposalsTitleTemplate.fmt(pendingProposals.size),
                            subtitle = strings.aiProposalsSubtitle,
                            emoji = "sparkles"
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pendingProposals.forEach { prop ->
                                val amountSuffix = if (prop.amount > 0L) " · ¥${prop.amount.formatGrouped()}" else ""
                                val noteSuffix = if (prop.note.isNotBlank()) " (${prop.note})" else ""
                                val proposalShape = RoundedCornerShape(16.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(proposalShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.50f))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), proposalShape)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "[${strings.localizeAiProposalType(prop.type)}] ${prop.title}$amountSuffix",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (noteSuffix.isNotBlank()) {
                                                Text(
                                                    text = prop.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        ExpressiveTonalButton(
                                            text = strings.aiApplySingleBtn,
                                            icon = Icons.Default.Add,
                                            onClick = { controller.applySingleAiProposal(prop) }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveGradientButton(
                                text = strings.aiApplyAllBtn,
                                icon = Icons.Default.Check,
                                onClick = { controller.applyAiProposals(pendingProposals) },
                                modifier = Modifier.weight(1f).testTag("ai_apply_all_proposals_button")
                            )
                            ExpressiveTonalButton(
                                text = strings.dismiss,
                                icon = Icons.Default.Close,
                                tint = tokens.dangerColor,
                                onClick = { controller.dismissPendingProposals() }
                            )
                        }
                    }
                }
            }

            // Multi-turn Streaming Chat History
            items(messages, key = { it.id }) { bubble ->
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    strong = bubble.isUser,
                    glowAccent = bubble.isUser,
                    modifier = Modifier.animateItem()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (bubble.isUser) strings.aiUserLabel else strings.aiAssistantLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (bubble.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        if (!bubble.isUser) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ExpressiveBadgeChip(
                                    text = if (bubble.isLiveApi) strings.aiLiveBadge else strings.aiOfflineBadge,
                                    glyph = "sparkles",
                                    color = if (bubble.isLiveApi) tokens.successColor else tokens.warningColor
                                )
                                ExpressiveGlassIconButton(
                                    onClick = {
                                        platformCopyToClipboard(strings.aiAssistantLabel, bubble.text)
                                        controller.showToast(strings.copy)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = strings.copy)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(bubble.text, style = MaterialTheme.typography.bodyLarge)
                }
            }

            if (isThinking) {
                item {
                    LiquidGlassCard(cornerRadius = 22.dp) {
                        ExpressiveLoadingPulse("${AiPresetsCatalog.MODEL_DISPLAY_NAME} · ${strings.aiThinkingLabel}")
                    }
                }
            }

            // Composer Bar
            item {
                LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                    if (attachedImageBase64 != null) {
                        ExpressiveBadgeChip(strings.aiPhotoAttachedBadge, glyph = "camera", color = tokens.successColor, selected = true)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveGlassIconButton(
                            onClick = pickImage,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = strings.aiPhotoAttachedBadge, tint = MaterialTheme.colorScheme.primary)
                        }
                        ExpressiveGlassTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text(strings.aiPromptLabel) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                        )
                        ExpressiveGradientButton(
                            text = strings.aiSendBtn,
                            icon = Icons.AutoMirrored.Filled.Send,
                            enabled = !isThinking,
                            onClick = {
                                controller.sendAiPrompt(prompt, attachedImageBase64)
                                prompt = ""
                                attachedImageBase64 = null
                            },
                            modifier = Modifier.testTag("ai_send_button")
                        )
                    }
                }
            }
        }
        PlatformLazyVerticalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}
