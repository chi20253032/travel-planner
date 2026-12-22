package com.example.ui.features

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformCopyToClipboard
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveGlassIconButton
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard
import com.example.service.AiPresetsCatalog
import com.example.service.PlanScriptDryRunReport
import com.example.service.PlanScriptEngine
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

/**
 * Compact launch card shown in the AI Concierge screen so users can open the
 * sandboxed AI Code Execution & Verification Plan Editor with one tap.
 */
@Composable
fun PlanScriptStudioLaunchCard(
    controller: TravelPlannerController,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isJa = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA
    val canUndo by controller.canUndoPlanScript.collectAsState()

    LiquidGlassCard(cornerRadius = 26.dp, strong = true, glowAccent = true, modifier = modifier) {
        ExpressiveSectionHeader(
            title = if (isJa) "AIコード実行＆プラン全編集スタジオ" else "AI Code & Full Plan Editor",
            subtitle = if (isJa) {
                "アプリ内AIや外部AIが書いたJSONスクリプトを安全に検証・実行・確認して、プランのどこでも一括変更できます"
            } else {
                "Safely run & verify scripts from in-app or external AI to modify any part of your trip plan"
            },
            emoji = "code_spark"
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveGradientButton(
                text = if (isJa) "スタジオを開く" else "Open Studio",
                icon = Icons.Default.Code,
                onClick = onOpenStudio,
                modifier = Modifier.weight(1f).testTag("plan_script_open_btn")
            )
            if (canUndo) {
                ExpressiveTonalButton(
                    text = if (isJa) "直前を戻す" else "Undo",
                    icon = Icons.AutoMirrored.Filled.Undo,
                    onClick = {
                        if (controller.undoLastPlanScript()) {
                            controller.showToast(if (isJa) "直前のスクリプト実行を取り消しました" else "Reverted last script run")
                        }
                    },
                    modifier = Modifier.testTag("plan_script_quick_undo_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScriptStudioModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val canUndo by controller.canUndoPlanScript.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val isJa = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA
    val scope = rememberCoroutineScope()

    var aiInstruction by remember { mutableStateOf("") }
    var scriptText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var generateError by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<PlanScriptDryRunReport?>(null) }
    var appliedBanner by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isJa) "AIコード実行・検証・全編集スタジオ" else "AI Code Runner & Verifier",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${AiPresetsCatalog.displayNameFor(state.prefs.aiModel)} · " +
                                if (isJa) "サンドボックス検証実行（元に戻す対応）" else "Sandboxed dry-run & undo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpressiveGlassIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("plan_script_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.close)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: In-app AI Agent Code Generation
                    LiquidGlassCard(cornerRadius = 22.dp, strong = true, glowAccent = true) {
                        Text(
                            text = if (isJa) "1. アプリ内AIエージェントにコード作成＋検証を依頼" else "1. Ask In-App AI to Write & Verify Script",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        ExpressiveGlassTextField(
                            value = aiInstruction,
                            onValueChange = { aiInstruction = it },
                            label = {
                                Text(
                                    if (isJa) "例：2日目の予定を30分遅らせて、雨天対策の室内スポットと持ち物を追加し、検証して"
                                    else "e.g., Shift Day 2 by +30m, add rainy-day spot & umbrella, and verify"
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("plan_script_instruction_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        ExpressiveGradientButton(
                            text = if (isJa) "AIでコード生成＆自動検証" else "Generate & Verify",
                            icon = Icons.Default.AutoAwesome,
                            enabled = !isGenerating && aiInstruction.isNotBlank(),
                            onClick = {
                                isGenerating = true
                                generateError = null
                                appliedBanner = null
                                scope.launch {
                                    val result = controller.generatePlanScriptWithAi(aiInstruction.trim())
                                    isGenerating = false
                                    result.onSuccess { generatedJson ->
                                        scriptText = generatedJson
                                        report = controller.dryRunPlanScript(generatedJson)
                                    }.onFailure { err ->
                                        generateError = err.message ?: if (isJa) "コード生成に失敗しました" else "Script generation failed"
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("plan_script_ai_generate_btn")
                        )
                        if (isGenerating) {
                            Spacer(Modifier.height(6.dp))
                            ExpressiveLoadingPulse(
                                if (isJa) "スクリプトを作成しています..." else "Generating script..."
                            )
                        }
                        if (generateError != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = generateError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.dangerColor
                            )
                        }
                    }

                    // Section 2: External AI Prompt & Code Editor
                    LiquidGlassCard(cornerRadius = 22.dp, strong = false) {
                        Text(
                            text = if (isJa) "2. スクリプト編集・外部AI（ChatGPT/Claude等）連携" else "2. Script Editor & External AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isJa) {
                                "変更可能: プラン本体 / タイムライン / 持ち物 / グルメ / 行きたい場所 / 出費 / 予算 / メンバー / 部屋割り / 付箋 / 温泉 / スタンプ / チャット / AI記憶 / 設定"
                            } else {
                                "Editable: plan, timeline, checklist, food, wish, expense, budget, member, room, sticky, onsen, stamp, chat, memory, prefs"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpressiveTonalButton(
                                text = if (isJa) "外部AI用プロンプトをコピー" else "Copy Prompt for External AI",
                                icon = Icons.Default.ContentCopy,
                                onClick = {
                                    val snap = controller.buildPlanScriptSnapshot()
                                    val promptText = PlanScriptEngine.buildExternalAiPromptTemplate(
                                        snapshot = snap,
                                        userRequest = aiInstruction.ifBlank {
                                            if (isJa) "（ここに変更したい内容を書いてください）" else "(Describe your desired edits here)"
                                        }
                                    )
                                    platformCopyToClipboard("PlanScript Prompt", promptText)
                                    controller.showToast(
                                        if (isJa) "現在のプラン情報付きプロンプトをコピーしました"
                                        else "Copied schema + plan prompt to clipboard"
                                    )
                                },
                                modifier = Modifier.testTag("plan_script_copy_prompt_btn")
                            )
                            ExpressiveTonalButton(
                                text = if (isJa) "サンプル挿入" else "Insert Sample",
                                icon = Icons.Default.Code,
                                onClick = {
                                    val snap = controller.buildPlanScriptSnapshot()
                                    scriptText = PlanScriptEngine.sampleScriptJson(snap)
                                    report = controller.dryRunPlanScript(scriptText)
                                    appliedBanner = null
                                },
                                modifier = Modifier.testTag("plan_script_insert_sample_btn")
                            )
                            val remoteScripts = remember(state.prefs.cachedDataPacksJson) {
                                com.example.service.DataUpdateCodec.decodeBundle(state.prefs.cachedDataPacksJson)
                                    .shioriAiPrompts.planScripts
                            }
                            remoteScripts.forEach { preset ->
                                ExpressiveBadgeChip(
                                    text = "${preset.badge.ifBlank { "配信" }}: ${preset.title}",
                                    glyph = "sparkles",
                                    color = tokens.successColor,
                                    onClick = {
                                        scriptText = preset.scriptJson
                                        report = controller.dryRunPlanScript(scriptText)
                                        appliedBanner = null
                                    },
                                    modifier = Modifier.testTag("plan_script_remote_${preset.id}")
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = scriptText,
                            onValueChange = {
                                scriptText = it
                                appliedBanner = null
                            },
                            label = { Text(if (isJa) "PlanScript JSON（<plan_script>タグ付き貼り付けOK）" else "PlanScript JSON") },
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            minLines = 8,
                            maxLines = 16,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp)
                                .testTag("plan_script_editor")
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpressiveTonalButton(
                                text = if (isJa) "検証（ドライラン）" else "Dry-Run & Verify",
                                icon = Icons.Default.Verified,
                                enabled = scriptText.isNotBlank(),
                                onClick = {
                                    appliedBanner = null
                                    report = controller.dryRunPlanScript(scriptText)
                                },
                                modifier = Modifier.testTag("plan_script_verify_btn")
                            )
                            ExpressiveGradientButton(
                                text = if (isJa) "実行してプランに適用" else "Execute & Apply",
                                icon = Icons.Default.PlayArrow,
                                enabled = scriptText.isNotBlank(),
                                onClick = {
                                    val result = controller.applyPlanScript(scriptText)
                                    report = result
                                    appliedBanner = if (result.errors.isEmpty() && result.hasChanges) {
                                        if (isJa) "${result.diffs.size} 件の変更を適用し、検証を完了しました。"
                                        else "Applied ${result.diffs.size} change(s) and verified."
                                    } else if (result.errors.isNotEmpty()) {
                                        null
                                    } else {
                                        if (isJa) "変更対象はありませんでした。" else "No changes detected."
                                    }
                                },
                                modifier = Modifier.testTag("plan_script_apply_btn")
                            )
                            ExpressiveTonalButton(
                                text = if (isJa) "元に戻す" else "Undo Last Run",
                                icon = Icons.AutoMirrored.Filled.Undo,
                                enabled = canUndo,
                                onClick = {
                                    if (controller.undoLastPlanScript()) {
                                        appliedBanner = if (isJa) "直前の実行前の状態に復元しました。" else "Restored plan before last run."
                                        controller.showToast(appliedBanner!!)
                                    }
                                },
                                modifier = Modifier.testTag("plan_script_undo_btn")
                            )
                        }
                        if (appliedBanner != null) {
                            Spacer(Modifier.height(8.dp))
                            ExpressiveBadgeChip(
                                text = appliedBanner.orEmpty(),
                                glyph = "check",
                                selected = true,
                                color = tokens.successColor
                            )
                        }
                    }

                    // Section 3: Execution & Verification Report
                    val currentReport = report
                    if (currentReport != null) {
                        LiquidGlassCard(cornerRadius = 22.dp, strong = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isJa) "3. 実行・検証レポート" else "3. Execution & Verification Report",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                ExpressiveBadgeChip(
                                    text = if (currentReport.allPassed) {
                                        if (isJa) "検証合格" else "VERIFIED"
                                    } else {
                                        if (isJa) "要確認" else "CHECK NEEDED"
                                    },
                                    glyph = if (currentReport.allPassed) "check" else "sparkles",
                                    selected = true,
                                    color = if (currentReport.allPassed) tokens.successColor else tokens.dangerColor
                                )
                            }
                            if (currentReport.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = currentReport.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (currentReport.errors.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                currentReport.errors.forEach { err ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = tokens.dangerColor, modifier = Modifier.size(18.dp))
                                        Text(err, style = MaterialTheme.typography.bodySmall, color = tokens.dangerColor)
                                    }
                                }
                            }

                            if (currentReport.integrityWarnings.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                currentReport.integrityWarnings.forEach { warn ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = tokens.warningColor, modifier = Modifier.size(18.dp))
                                        Text(warn, style = MaterialTheme.typography.bodySmall, color = tokens.warningColor)
                                    }
                                }
                            }

                            if (currentReport.diffs.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (isJa) "変更差分 (${currentReport.diffs.size}件):" else "Diffs (${currentReport.diffs.size}):",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    currentReport.diffs.forEach { diff ->
                                        val shape = RoundedCornerShape(12.dp)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(shape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                                                .padding(8.dp)
                                        ) {
                                            Column {
                                                Text(
                                                    text = "[${diff.action}] ${diff.target} · ${diff.summary}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (diff.before.isNotBlank() || diff.after.isNotBlank()) {
                                                    Text(
                                                        text = "${diff.before.ifBlank { "(新規)" }} -> ${diff.after.ifBlank { "(なし)" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (currentReport.assertionResults.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (isJa) "検証チェック (${currentReport.assertionResults.count { it.passed }}/${currentReport.assertionResults.size} 合格):"
                                    else "Assertions (${currentReport.assertionResults.count { it.passed }}/${currentReport.assertionResults.size} passed):",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    currentReport.assertionResults.forEach { ar ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (ar.passed) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (ar.passed) tokens.successColor else tokens.dangerColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "[${if (ar.passed) "PASS" else "FAIL"}] ${ar.target}.${ar.condition}: ${ar.message}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (ar.passed) MaterialTheme.colorScheme.onSurface else tokens.dangerColor
                                            )
                                        }
                                    }
                                }
                            }

                            if (currentReport.operationLogs.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (isJa) "実行ログ (${currentReport.operationLogs.size}件):" else "Execution Log:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                currentReport.operationLogs.forEach { log ->
                                    Text(
                                        text = "#${log.index} [${log.status}] ${log.target}.${log.op}: ${log.message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (log.status) {
                                            "ERROR" -> tokens.dangerColor
                                            "SKIPPED" -> tokens.warningColor
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
