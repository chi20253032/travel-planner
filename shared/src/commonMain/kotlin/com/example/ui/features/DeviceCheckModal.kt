package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SaidText as Text
import com.example.core.i18n.said
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformDeviceName
import com.example.core.platform.platformIsDesktopTarget
import com.example.core.platform.platformPinTripWidget
import com.example.core.platform.rememberPlatformTtsPlayer
import com.example.core.platform.rememberPlatformVoiceInput
import com.example.domain.Smoothness
import com.example.domain.TicketCode
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What only the real phone can answer. Kept while the app runs, because adding a widget leaves this screen. */
internal object DeviceCheck {
    enum class Step(val title: String) { SMOOTH("なめらかさ"), WIDGET("ウィジェット"), VOICE("音声"), CODE("QRコード") }

    val answers = mutableStateMapOf<Step, Boolean>()
    var smoothness by mutableStateOf<Smoothness?>(null)
    var heard by mutableStateOf("")

    /** A computer has no home screen to put a widget on. */
    val steps: List<Step> get() = if (platformIsDesktopTarget()) Step.entries - Step.WIDGET else Step.entries

    fun report(device: String): String = buildString {
        appendLine("家族旅行プランナー 実機チェック")
        appendLine(device)
        steps.forEach { step ->
            append(step.title).append("：").append(when (answers[step]) { true -> "よい"; false -> "うまくいかない"; null -> "まだ" })
            if (step == Step.SMOOTH) smoothness?.let { append("（毎秒${it.perSecond}コマ／画面${it.screen}Hz、抜けたコマ ${(it.missed * 10).toInt() / 10.0}%、最長${it.longestMs}ms）") }
            if (step == Step.VOICE && heard.isNotBlank()) append("（聞き取り「$heard」）")
            appendLine()
        }
    }.trim()
}

/** Goes through, one after the other, what no test at a desk can find out. */
@Composable
fun DeviceCheckModal(onDismiss: () -> Unit) {
    val tokens = LocalLiquidGlassTokens.current
    val done = DeviceCheck.answers.size
    ExpressiveDialogShell(title = said("実機チェック"), subtitle = said("このスマホで動きを順に確かめます"), emoji = "settings", onDismiss = onDismiss) {
        Column(
            Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).testTag("device_check"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SmoothStep()
            if (DeviceCheck.Step.WIDGET in DeviceCheck.steps) WidgetStep()
            VoiceStep()
            CodeStep()
            val bad = DeviceCheck.answers.count { !it.value }
            Text(
                when {
                    done < DeviceCheck.steps.size -> "${done}件まで確かめました"
                    bad == 0 -> "すべて問題ありません"
                    else -> "うまくいかないものが${bad}件あります"
                },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (bad > 0) tokens.warningColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("device_check_sum")
            )
            ExpressiveGradientButton(
                text = said("結果をコピー"), icon = Icons.Default.ContentCopy, enabled = done > 0,
                onClick = { platformCopyToClipboard("device-check", DeviceCheck.report(platformDeviceName())) },
                modifier = Modifier.fillMaxWidth().testTag("device_check_copy")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepCard(step: DeviceCheck.Step, what: String, asks: String?, content: @Composable () -> Unit) {
    val tokens = LocalLiquidGlassTokens.current
    val answer = DeviceCheck.answers[step]
    LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth().testTag("check_${step.name.lowercase()}")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${DeviceCheck.steps.indexOf(step) + 1}. ${said(step.title)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(what, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
            if (asks != null) {
                Text(asks, style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveBadgeChip(
                        text = said("よい"), selected = answer == true, color = tokens.successColor,
                        onClick = { DeviceCheck.answers[step] = true }, modifier = Modifier.testTag("check_${step.name.lowercase()}_yes")
                    )
                    ExpressiveBadgeChip(
                        text = said("うまくいかない"), selected = answer == false, color = tokens.warningColor,
                        onClick = { DeviceCheck.answers[step] = false }, modifier = Modifier.testTag("check_${step.name.lowercase()}_no")
                    )
                }
            }
        }
    }
}

/** A list of cards scrolls by itself while the time between the pictures is taken. */
@Composable
private fun SmoothStep() {
    val tokens = LocalLiquidGlassTokens.current
    var runs by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val found = DeviceCheck.smoothness
    LaunchedEffect(runs) {
        if (!runs) return@LaunchedEffect
        val gaps = ArrayList<Long>(1200)
        coroutineScope {
            val scrolling = launch {
                repeat(6) { list.animateScrollBy(if (it % 2 == 0) 1100f else -1100f, androidx.compose.animation.core.tween(800)) }
            }
            var last = withFrameNanos { it }
            // The very first pictures still build the list.
            val start = last + 250_000_000L
            while (scrolling.isActive) {
                val now = withFrameNanos { it }
                if (now > start) gaps += now - last
                last = now
            }
        }
        DeviceCheck.smoothness = Smoothness.of(gaps)
        DeviceCheck.smoothness?.let { DeviceCheck.answers[DeviceCheck.Step.SMOOTH] = it.grade != Smoothness.Grade.ROUGH }
        runs = false
    }
    StepCard(DeviceCheck.Step.SMOOTH, "カードの一覧を5秒ほど自動で動かして、コマの抜けを数えます", null) {
        if (runs) LazyColumn(state = list, userScrollEnabled = false, modifier = Modifier.fillMaxWidth().height(230.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(40) { LiquidGlassCard(cornerRadius = 22.dp, glowAccent = it % 4 == 0) { Text("${it + 1}", style = MaterialTheme.typography.titleLarge); Text("なめらかさを測っています") } }
        }
        found?.takeIf { !runs }?.let {
            Text(
                when (it.grade) {
                    Smoothness.Grade.SMOOTH -> "なめらかです"
                    Smoothness.Grade.FAIR -> "ときどき引っかかります"
                    Smoothness.Grade.ROUGH -> "引っかかりが目立ちます"
                },
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = if (it.grade == Smoothness.Grade.ROUGH) tokens.warningColor else MaterialTheme.colorScheme.primary
            )
            Text("毎秒${it.perSecond}コマ（画面は${it.screen}Hz）・抜けたコマ ${(it.missed * 10).toInt() / 10.0}%", style = MaterialTheme.typography.bodyMedium)
        }
        ExpressiveTonalButton(
            text = said(if (found == null) "測る" else "もう一度測る"), icon = Icons.Default.Speed, enabled = !runs,
            onClick = { runs = true }, modifier = Modifier.fillMaxWidth().testTag("check_smooth_run")
        )
    }
}

@Composable
private fun WidgetStep() {
    var asked by remember { mutableStateOf<Boolean?>(null) }
    StepCard(DeviceCheck.Step.WIDGET, "旅の予定をホーム画面に置きます", "ホーム画面に、旅の予定が正しく出ましたか？") {
        ExpressiveTonalButton(
            text = said("ホーム画面に追加"), icon = Icons.Default.Widgets,
            onClick = { asked = platformPinTripWidget() }, modifier = Modifier.fillMaxWidth().testTag("check_widget_run")
        )
        if (asked == false) Text(
            "ここからは追加できません。ホーム画面を長押しして、ウィジェットの一覧から選んでください",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun VoiceStep() {
    val strings = LocalAppStrings.current
    var problem by remember { mutableStateOf("") }
    val speaker = rememberPlatformTtsPlayer(strings.language) { problem = it }
    val listen = rememberPlatformVoiceInput(onHeard = { DeviceCheck.heard = it; problem = "" }, onUnavailable = { problem = "このスマホでは音声入力を使えません" })
    StepCard(DeviceCheck.Step.VOICE, "読み上げを聞いて、同じように話しかけます", "読み上げが聞こえて、話した言葉がそのまま出ましたか？") {
        ExpressiveTonalButton(
            text = said("読み上げを聞く"), icon = Icons.AutoMirrored.Filled.VolumeUp,
            onClick = { if (!speaker.speak(com.example.core.i18n.SaidText.say("3時にカフェ", strings.language), 1f)) problem = "読み上げの準備ができていません。少し待ってからもう一度押してください" },
            modifier = Modifier.fillMaxWidth().testTag("check_voice_speak")
        )
        if (listen != null) ExpressiveTonalButton(
            text = said("話しかける"), icon = Icons.Default.Mic, onClick = listen,
            modifier = Modifier.fillMaxWidth().testTag("check_voice_listen")
        )
        if (DeviceCheck.heard.isNotBlank()) Text("聞き取った言葉：${DeviceCheck.heard}", style = MaterialTheme.typography.titleMedium)
        if (problem.isNotBlank()) Text(problem, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CodeStep() {
    var shown by remember { mutableStateOf(false) }
    StepCard(DeviceCheck.Step.CODE, "予約のQRコードと同じ描き方で出します", "ほかのスマホのカメラで読んで「TABI 2027」と出ましたか？") {
        if (shown) TicketCodeImage(TicketCode("QR_CODE", "TABI 2027").toString(), Modifier.width(220.dp))
        else ExpressiveTonalButton(
            text = said("QRコードを出す"), icon = Icons.Default.QrCode2, onClick = { shown = true },
            modifier = Modifier.fillMaxWidth().testTag("check_code_run")
        )
    }
}
