package com.example.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AdaptiveBentoPair
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveStatPill
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.haptics.HapticPattern
import com.example.data.catalog.TravelCatalogs
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareAndSafetyScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current

    var newMemberName by remember { mutableStateOf("") }
    var newMemberRole by remember { mutableStateOf("子ども") }
    var newBathTypeName by remember { mutableStateOf("") }
    var bathTimerRunning by remember { mutableStateOf(false) }
    var bathSecondsLeft by remember { mutableIntStateOf(15 * 60) }

    val scope = rememberCoroutineScope()
    var activeToneGenerator by remember { mutableStateOf<ToneGenerator?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activeToneGenerator?.stopTone()
                activeToneGenerator?.release()
            }
            activeToneGenerator = null
        }
    }

    LaunchedEffect(bathTimerRunning) {
        while (bathTimerRunning && bathSecondsLeft > 0) {
            delay(1000L)
            bathSecondsLeft--
        }
        if (bathTimerRunning && bathSecondsLeft <= 0) {
            bathTimerRunning = false
            viewModel.triggerHaptic(HapticPattern.CELEBRATE)
            runCatching {
                activeToneGenerator?.release()
                val tg = ToneGenerator(AudioManager.STREAM_ALARM, 80)
                activeToneGenerator = tg
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
                scope.launch {
                    delay(850L)
                    runCatching { tg.release() }
                    if (activeToneGenerator === tg) activeToneGenerator = null
                }
            }
            viewModel.showToast("お風呂タイマー完了！のぼせる前に上がって水分補給しましょう")
        }
    }

    val hydrationProgress = (state.prefs.hydrationMl.toFloat() / state.prefs.hydrationTargetMl.coerceAtLeast(1))
        .coerceIn(0f, 1f)
    val bathTypes = state.prefs.customBathTypes.ifEmpty { listOf("内湯", "露天") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Safety Command Bento Strip
            item(key = "care_kpi_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressiveStatPill(
                        label = "水分達成",
                        value = "${(hydrationProgress * 100).toInt()}%",
                        accent = Color(0xFF06B6D4),
                        glyph = "water",
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveStatPill(
                        label = "参加家族",
                        value = "${state.members.size}名",
                        accent = tokens.successColor,
                        glyph = "avatar_family",
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveStatPill(
                        label = "健康手帳",
                        value = "${state.prefs.childPassports.size}件",
                        accent = MaterialTheme.colorScheme.secondary,
                        glyph = "medical",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 1 & 2. Offline Crowd Mode + Hydration Wave Monitor (Responsive 2-Column Bento on Wide)
            item(key = "care_guardian") {
                AdaptiveBentoPair(
                    isWide = isWide,
                    first = { cardMod ->
                        LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true, modifier = cardMod.animateItem()) {
                            ExpressiveSectionHeader(
                                title = "混雑時モード（オフライン防衛・合流レーダー）",
                                subtitle = "お祭り・テーマパーク・大型駅の圏外時も磁気コンパス＆GPS座標・SOSホイッスルが単独稼働",
                                emoji = "shield"
                            )
                            Spacer(Modifier.height(10.dp))
                            ExpressiveGradientButton(
                                text = "混雑時モードを起動",
                                icon = Icons.Default.Shield,
                                gradientColors = listOf(Color(0xFFDC2626), Color(0xFF9333EA)),
                                onClick = { onOpenModal(ModalFeature.CrowdGuardian) },
                                modifier = Modifier.fillMaxWidth().testTag("care_open_crowd_guardian")
                            )
                        }
                    },
                    second = { cardMod ->
                        LiquidGlassCard(cornerRadius = 28.dp, modifier = cardMod.animateItem()) {
                            ExpressiveSectionHeader(
                                title = "熱中症＆水分補給ウェーブ",
                                subtitle = "目標 ${state.prefs.hydrationTargetMl} ml",
                                emoji = "water"
                            ) {
                                AnimatedCounterText(
                                    targetValue = state.prefs.hydrationMl,
                                    suffix = " ml",
                                    formatThousands = true,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF06B6D4)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ExpressiveWaveProgressBar(
                                progress = hydrationProgress,
                                height = 18.dp,
                                gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF3B82F6))
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveTonalButton(text = "+150ml", icon = Icons.Default.WaterDrop, onClick = { viewModel.addHydration(150) })
                                ExpressiveTonalButton(text = "+350ml", icon = Icons.Default.WaterDrop, onClick = { viewModel.addHydration(350) })
                                ExpressiveTonalButton(text = "リセット", tint = tokens.warningColor, onClick = { viewModel.resetHydration() })
                            }
                        }
                    }
                )
            }

            // 3. Dynamic Onsen Tracker (+1/-1 & Custom Bath Types) & Bath Timer
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(
                        title = "温泉トラッカー＆のぼせ防止タイマー",
                        subtitle = "お風呂の種類の追加・削除、+1/-1カウント調整に対応",
                        emoji = "travel_onsen"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val mins = bathSecondsLeft / 60
                        val secs = bathSecondsLeft % 60
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveCircularWavyProgress(
                                progress = (bathSecondsLeft / (15f * 60f)).coerceIn(0f, 1f),
                                size = 48.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "残り ${"%02d:%02d".format(mins, secs)}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveGradientButton(
                                text = if (bathTimerRunning) "一時停止" else "15分開始",
                                icon = Icons.Default.Timer,
                                onClick = {
                                    viewModel.triggerHaptic(HapticPattern.TICK)
                                    bathTimerRunning = !bathTimerRunning
                                }
                            )
                            ExpressiveTonalButton(
                                text = "15分リセット",
                                onClick = {
                                    bathTimerRunning = false
                                    bathSecondsLeft = 15 * 60
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("登録済みのお風呂タイプ (${bathTypes.size}種):", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bathTypes.forEach { bType ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    Text(bType, style = MaterialTheme.typography.labelLarge)
                                    if (bathTypes.size > 1) {
                                        IconButton(
                                            onClick = { viewModel.deleteBathType(bType) },
                                            modifier = Modifier.size(48.dp).testTag("delete_bath_type_$bType")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "${bType}を削除",
                                                modifier = Modifier.size(16.dp),
                                                tint = tokens.dangerColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newBathTypeName,
                            onValueChange = { newBathTypeName = it },
                            label = { Text("お風呂の種類を追加 (例: 貸切風呂・足湯・サウナ)") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f).testTag("bath_type_input")
                        )
                        ExpressiveTonalButton(
                            text = "種類追加",
                            icon = Icons.Default.Add,
                            onClick = {
                                if (newBathTypeName.isNotBlank()) {
                                    viewModel.addBathType(newBathTypeName)
                                    newBathTypeName = ""
                                } else {
                                    viewModel.showToast("お風呂の種類名を入力してください")
                                }
                            },
                            modifier = Modifier.testTag("add_bath_type_button")
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (state.members.isEmpty()) {
                        Text(
                            text = "下の「参加メンバー管理」でメンバーを追加すると入浴回数を記録できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.members.forEach { member ->
                        val onsen = state.onsenPlans.find { it.memberCode == member.code }
                        val parsed = onsen?.parsedBathCounts(bathTypes) ?: bathTypes.associateWith { 0 }
                        val total = parsed.values.sum()
                        LiquidGlassCard(
                            cornerRadius = 20.dp,
                            strong = true,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CustomGlyphIcon(glyph = member.avatar, size = 20.dp)
                                    Text(member.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                ExpressiveBadgeChip("合計 ${total}回", selected = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                bathTypes.forEach { bType ->
                                    val count = parsed[bType] ?: 0
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("$bType: $count", style = MaterialTheme.typography.labelLarge)
                                            ExpressiveBadgeChip(
                                                text = "-1",
                                                color = tokens.dangerColor,
                                                onClick = { viewModel.adjustOnsenCount(member.code, bType, -1) },
                                                modifier = Modifier.testTag("onsen_minus_${member.code}_$bType")
                                            )
                                            ExpressiveBadgeChip(
                                                text = "+1",
                                                color = tokens.successColor,
                                                selected = true,
                                                onClick = { viewModel.adjustOnsenCount(member.code, bType, +1) },
                                                modifier = Modifier.testTag("onsen_plus_${member.code}_$bType")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Pediatric Health Passports & Emergency Calls (#8000 / 119)
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(
                        title = "子ども健康パスポート＆救急ホットライン",
                        subtitle = "体重・平熱・常備薬メモ＆ワンタップ電話発信",
                        emoji = "medical"
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveTonalButton(
                            text = "小児救急 #8000",
                            icon = Icons.Default.Call,
                            tint = tokens.warningColor,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:#8000")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    viewModel.showToast("電話アプリを起動できませんでした")
                                }
                            }
                        )
                        ExpressiveTonalButton(
                            text = "緊急通報 119",
                            icon = Icons.Default.LocalHospital,
                            tint = tokens.dangerColor,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:119")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    viewModel.showToast("電話アプリを起動できませんでした")
                                }
                            }
                        )
                        ExpressiveTonalButton(
                            text = "授乳室/薬局検索",
                            onClick = {
                                viewModel.searchNearbyPois("care")
                                onOpenModal(ModalFeature.InteractiveMap)
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (state.prefs.childPassports.isEmpty()) {
                        Text(
                            text = "お子様の健康パスポートはまだ登録されていません。必要に応じてメンバー追加後に記録できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.prefs.childPassports.forEach { p ->
                        LiquidGlassCard(cornerRadius = 20.dp, strong = true, modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${p.memberName} (${p.ageLabel} / ${p.weightKg}kg)", style = MaterialTheme.typography.titleMedium)
                                    Text("平熱 ${p.normalTempC}℃ | 最新 ${"%.1f".format(p.latestTempC)}℃", style = MaterialTheme.typography.bodySmall)
                                    Text("薬: ${p.regularMedications} / アレルギー: ${p.allergiesNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ExpressiveBadgeChip("-0.2°", onClick = { viewModel.updateChildTemp(p.memberName, p.latestTempC - 0.2f) })
                                    ExpressiveBadgeChip("+0.2°", onClick = { viewModel.updateChildTemp(p.memberName, p.latestTempC + 0.2f) })
                                }
                            }
                        }
                    }
                }
            }

            // 5. Pediatric Triage Guide Cards
            if (isWide) {
                items(TravelCatalogs.triageGuides.chunked(2), key = { it.first().id }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { guide ->
                            TriageGuideCard(guide = guide, tokens = tokens, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                items(TravelCatalogs.triageGuides, key = { it.id }) { guide ->
                    TriageGuideCard(guide = guide, tokens = tokens, modifier = Modifier.fillMaxWidth().animateItem())
                }
            }

            // 6. Family Members Manager
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(title = "参加メンバー管理", emoji = "avatar_family")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newMemberName,
                            onValueChange = { newMemberName = it },
                            label = { Text("メンバー名") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGradientButton(
                            text = "追加",
                            icon = Icons.Default.Add,
                            onClick = {
                                if (newMemberName.isNotBlank()) {
                                    viewModel.addMember(newMemberName, newMemberRole, "avatar_member", "#6366F1")
                                    newMemberName = ""
                                } else {
                                    viewModel.showToast("メンバー名を入力してください")
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("パパ", "ママ", "子ども", "祖父母", "友人").forEach { r ->
                            ExpressiveBadgeChip(r, selected = newMemberRole == r, onClick = { newMemberRole = r })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (state.members.isEmpty()) {
                        Text(
                            text = "メンバーがまだいません。上の入力欄から参加メンバーを追加してください。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.members.forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CustomGlyphIcon(glyph = m.avatar, size = 20.dp)
                                Text("${m.name} (${m.role})", style = MaterialTheme.typography.bodyLarge)
                            }
                            IconButton(onClick = { viewModel.deleteMember(m) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "メンバー削除", tint = tokens.dangerColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TriageGuideCard(
    guide: com.example.data.catalog.PediatricTriageGuide,
    tokens: com.example.core.designsystem.LiquidGlassTokens,
    modifier: Modifier
) {
    val uColor = when (guide.urgencyCode) {
        2 -> tokens.dangerColor
        1 -> tokens.warningColor
        else -> tokens.successColor
    }
    LiquidGlassCard(cornerRadius = 24.dp, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CustomGlyphIcon(glyph = guide.emoji, size = 26.dp, contentDescription = guide.symptomTitle)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(guide.symptomTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                ExpressiveBadgeChip(guide.urgencyLevel, color = uColor, selected = true)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("確認ポイント:", style = MaterialTheme.typography.labelLarge)
        guide.checkPoints.forEach { cp -> Text("• $cp", style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(6.dp))
        Text("今すぐの対処:", style = MaterialTheme.typography.labelLarge)
        guide.immediateActions.forEach { act ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CustomGlyphIcon(glyph = "check_green", size = 14.dp)
                Text(act, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
