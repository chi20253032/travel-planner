package com.example.ui.screens

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.service.GeminiService
import com.example.ui.viewmodel.TravelViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConciergeScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onOpenShioriStudio: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val isThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val pendingProposals by viewModel.pendingAiProposals.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current

    var prompt by remember { mutableStateOf("") }
    var attachedImageBase64 by remember { mutableStateOf<String?>(null) }
    var showSettingsAndMemory by remember { mutableStateOf(false) }

    var memoryKey by remember { mutableStateOf("") }
    var memoryValue by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("画像を読み込めませんでした")
                val bytes = stream.use { it.readBytes() }
                if (bytes.size > 6 * 1024 * 1024) {
                    viewModel.showToast("画像サイズが大きすぎます (6MB以下を選択してください)")
                } else {
                    attachedImageBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    viewModel.showToast("写真をAI解析用に添付しました")
                }
            }.onFailure {
                viewModel.showToast("画像の読み込みに失敗しました: ${it.localizedMessage ?: "不明なエラー"}")
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LiquidGlassCard(cornerRadius = 28.dp, strong = true, glowAccent = true) {
                    ExpressiveSectionHeader(
                        title = "Gemini AI 旅ナビコンシェルジュ",
                        subtitle = "Firebase AI Logic · ${GeminiService.MODEL_DISPLAY_NAME} (APIキー不要)",
                        emoji = "sparkles"
                    ) {
                        ExpressiveBadgeChip(
                            text = if (showSettingsAndMemory) "閉じる" else "AI設定・メモリ",
                            glyph = "settings",
                            selected = showSettingsAndMemory,
                            onClick = { showSettingsAndMemory = !showSettingsAndMemory },
                            modifier = Modifier.testTag("ai_settings_toggle")
                        )
                    }

                    if (showSettingsAndMemory) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AI緊急キルスイッチ（通信停止）", style = MaterialTheme.typography.titleSmall, color = tokens.dangerColor)
                            Switch(
                                checked = state.prefs.aiKillSwitchActive,
                                onCheckedChange = {
                                    viewModel.updateAiConfig(state.prefs.aiModel, state.prefs.aiPersona, state.prefs.aiTemperature, it)
                                }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("ペルソナ選択:", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("優しい家族コンシェルジュ", "子連れ安全プロフェッショナル", "グルメ＆穴場ハンター", "関西弁ガイド").forEach { p ->
                                ExpressiveBadgeChip(
                                    text = p,
                                    selected = state.prefs.aiPersona == p,
                                    onClick = { viewModel.updateAiConfig(state.prefs.aiModel, p, state.prefs.aiTemperature, state.prefs.aiKillSwitchActive) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("創造性 (Temperature): ${"%.1f".format(state.prefs.aiTemperature)}", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = state.prefs.aiTemperature,
                            onValueChange = { viewModel.updateAiConfig(state.prefs.aiModel, state.prefs.aiPersona, it, state.prefs.aiKillSwitchActive) },
                            valueRange = 0f..1.3f
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("家族長期メモリ (AIが毎回参照)", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = memoryKey,
                                onValueChange = { memoryKey = it },
                                label = { Text("項目 (例: 好物)") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = memoryValue,
                                onValueChange = { memoryValue = it },
                                label = { Text("内容") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            ExpressiveTonalButton(
                                text = "保存",
                                onClick = {
                                    if (memoryKey.isNotBlank() && memoryValue.isNotBlank()) {
                                        viewModel.addAgentMemory("FAMILY_PREFERENCE", memoryKey, memoryValue)
                                        memoryKey = ""
                                        memoryValue = ""
                                    } else {
                                        viewModel.showToast("項目と内容の両方を入力してください")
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
                                IconButton(onClick = { viewModel.deleteAgentMemory(mem) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "記憶削除", tint = tokens.dangerColor)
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
                            title = "AIコードで「旅のしおり」を自動デザイン",
                            subtitle = "画像生成ではなくHTML5/CSS3/SVGを直接コーディングして印刷・PDF出力",
                            emoji = "code_spark"
                        )
                        Spacer(Modifier.height(8.dp))
                        ExpressiveGradientButton(
                            text = "AIコードしおり工房を開く",
                            icon = Icons.Default.Code,
                            onClick = onOpenShioriStudio,
                            modifier = Modifier.fillMaxWidth().testTag("ai_tab_open_shiori_studio_btn")
                        )
                    }
                }
            }

            // Quick Magic Prompt Chips (Categorized & Context-Aware)
            item {
                LiquidGlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(14.dp)) {
                    ExpressiveSectionHeader(
                        title = "ワンタップAI相談プリセット",
                        subtitle = "現在の旅行プラン（準備度 ${state.healthReport.readinessScore}%）を踏まえて自動提案",
                        emoji = "sparkles"
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("雨天屋内プラン", "weather_rain", "雨でも子どもが楽しめる屋内中心の代替旅程を提案して"),
                            Triple("持ち物漏れ診断", "backpack", "この旅の必須持ち物と忘れがちな子連れアイテムをリストアップして"),
                            Triple("子連れグルメ3選", "food_bento", "現地の子連れOKおすすめランチを3つ提案して"),
                            Triple("休憩込み時間割", "calendar", "おむつ・授乳休憩を含めた無理のない1日の時間割を作って"),
                            Triple("予算最適化アドバイス", "wallet", "現在の予算と日程で満足度を上げる節約＆配分のコツを教えて")
                        ).forEach { (chipLabel, glyphKey, promptText) ->
                            ExpressiveBadgeChip(
                                text = chipLabel,
                                glyph = glyphKey,
                                selected = false,
                                onClick = {
                                    if (isThinking) {
                                        viewModel.showToast("AIが回答生成中です。完了までお待ちください")
                                    } else {
                                        viewModel.sendAiPrompt(promptText)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Pending DB Action Confirmation Card
            if (pendingProposals.isNotEmpty()) {
                item {
                    LiquidGlassCard(cornerRadius = 26.dp, strong = true, glowAccent = true) {
                        ExpressiveSectionHeader(
                            title = "AIからのしおり反映提案 (${pendingProposals.size}件)",
                            subtitle = "承認すると自動で重複チェックしてDBへ登録されます",
                            emoji = "sparkles"
                        )
                        Spacer(Modifier.height(6.dp))
                        pendingProposals.forEach { prop ->
                            Text("• [${prop.type}] ${prop.title} ${if (prop.note.isNotBlank()) "(${prop.note})" else ""}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveGradientButton(
                                text = "しおりへ一括反映",
                                icon = Icons.Default.Check,
                                onClick = { viewModel.applyAiProposals(pendingProposals) },
                                modifier = Modifier.weight(1f)
                            )
                            ExpressiveTonalButton(
                                text = "見送る",
                                icon = Icons.Default.Close,
                                tint = tokens.dangerColor,
                                onClick = { viewModel.dismissPendingProposals() }
                            )
                        }
                    }
                }
            }

            // Chat History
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
                            text = if (bubble.isUser) "あなた" else "AI旅ナビ",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (bubble.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        if (!bubble.isUser) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ExpressiveBadgeChip(
                                    text = if (bubble.isLiveApi) "Live Gemini" else "オフライン通知",
                                    glyph = "sparkles",
                                    color = if (bubble.isLiveApi) tokens.successColor else tokens.warningColor
                                )
                                IconButton(
                                    onClick = {
                                        ClipboardUtils.copyText(context, "AI回答", bubble.text)
                                        viewModel.showToast("AIの回答をコピーしました")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "回答をコピー")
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
                        ExpressiveLoadingPulse("${GeminiService.MODEL_DISPLAY_NAME} が回答を生成中...")
                    }
                }
            }

            // Composer Bar
            item {
                LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                    if (attachedImageBase64 != null) {
                        ExpressiveBadgeChip("写真添付中 (マルチモーダル解析ON)", glyph = "camera", color = tokens.successColor, selected = true)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "写真を添付", tint = MaterialTheme.colorScheme.primary)
                        }
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("AIに相談・旅程リクエスト...") },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                        )
                        ExpressiveGradientButton(
                            text = "送信",
                            icon = Icons.AutoMirrored.Filled.Send,
                            enabled = !isThinking,
                            onClick = {
                                viewModel.sendAiPrompt(prompt, attachedImageBase64)
                                prompt = ""
                                attachedImageBase64 = null
                            },
                            modifier = Modifier.testTag("ai_send_button")
                        )
                    }
                }
            }
        }
    }
}
