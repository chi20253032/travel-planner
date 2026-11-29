package com.example.ui.features.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern

@Composable
fun TravelQuizMiniGame(gameTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val questions = remember(gameTitle) {
        listOf(
            Triple("日本の都道府県の中で、温泉源泉数がもっとも多いのは？", listOf("大分県", "静岡県", "群馬県"), 0),
            Triple("新幹線で多目的室（授乳・体調不良時優先）が多く配置されている号車は？", listOf("1号車", "11号車", "16号車"), 1),
            Triple("花火大会や大規模イベントで電波が繋がらない時に使える方角確認手段は？", listOf("端末の磁気コンパス＋オフラインGPS", "クラウド自動同期", "SMS連打"), 0),
            Triple("子どもの急な発熱や受診判断を夜間に相談できる日本の短縮ダイヤルは？", listOf("#7119", "#8000", "#9110"), 1)
        )
    }
    var qIdx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    val current = questions[qIdx % questions.size]

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "brain", size = 20.dp, contentDescription = "クイズ")
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip("戻る", onClick = onBack, modifier = Modifier.testTag("quiz_back_button"))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "問題 ${qIdx + 1} / ${questions.size} ｜ スコア: $score 点",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(current.first, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        current.second.forEachIndexed { idx, opt ->
            ExpressiveTonalButton(
                text = opt,
                onClick = {
                    if (idx == current.third) {
                        score += 100
                        feedbackCorrect = true
                        feedback = "正解！ +100点"
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else {
                        feedbackCorrect = false
                        feedback = "残念！ 正解は「${current.second[current.third]}」"
                        AppHapticsManager.play(context, HapticPattern.WARNING)
                    }
                    qIdx = (qIdx + 1) % questions.size
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .testTag("quiz_option_$idx")
            )
        }
        if (feedback.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomGlyphIcon(
                    glyph = if (feedbackCorrect == true) "check_green" else "alert_red",
                    size = 18.dp
                )
                Text(feedback, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun SlidePuzzleMiniGame(gameTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val board = remember { mutableStateListOf(1, 2, 3, 4, 5, 6, 7, 0, 8) }
    var moves by remember { mutableIntStateOf(0) }
    val solved = board.toList() == listOf(1, 2, 3, 4, 5, 6, 7, 8, 0)

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "puzzle", size = 20.dp, contentDescription = "パズル")
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip("戻る", onClick = onBack, modifier = Modifier.testTag("puzzle_back_button"))
        }
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "手数: $moves ${if (solved) "・クリア！" else ""}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (solved) {
                CustomGlyphIcon(glyph = "trophy", size = 18.dp, contentDescription = "クリア")
            }
        }
        Spacer(Modifier.height(8.dp))
        (0..2).forEach { r ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..2).forEach { c ->
                    val idx = r * 3 + c
                    val value = board[idx]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (value == 0) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            )
                            .testTag("puzzle_tile_${r}_$c")
                            .clickable(enabled = value != 0) {
                                val emptyIdx = board.indexOf(0)
                                val er = emptyIdx / 3
                                val ec = emptyIdx % 3
                                if (kotlin.math.abs(er - r) + kotlin.math.abs(ec - c) == 1) {
                                    board[emptyIdx] = value
                                    board[idx] = 0
                                    moves++
                                    val nowSolved = board.toList() == listOf(1, 2, 3, 4, 5, 6, 7, 8, 0)
                                    AppHapticsManager.play(
                                        context,
                                        if (nowSolved) HapticPattern.CELEBRATE else HapticPattern.TICK
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (value != 0) Text("$value", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        ExpressiveTonalButton(
            text = "シャッフルして再挑戦",
            onClick = {
                val shuffled = listOf(1, 2, 3, 4, 5, 6, 7, 0, 8).toMutableList()
                repeat(15) {
                    val e = shuffled.indexOf(0)
                    val er = e / 3; val ec = e % 3
                    val neighbors = listOfNotNull(
                        if (er > 0) (er - 1) * 3 + ec else null,
                        if (er < 2) (er + 1) * 3 + ec else null,
                        if (ec > 0) er * 3 + (ec - 1) else null,
                        if (ec < 2) er * 3 + (ec + 1) else null
                    )
                    val pick = neighbors.random()
                    shuffled[e] = shuffled[pick]
                    shuffled[pick] = 0
                }
                board.clear()
                board.addAll(shuffled)
                moves = 0
            },
            modifier = Modifier.fillMaxWidth().testTag("puzzle_shuffle_button")
        )
    }
}

@Composable
fun DiceAndShopArcadeGame(gameTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val tokens = LocalLiquidGlassTokens.current
    var coins by remember { mutableIntStateOf(500) }
    var distanceGoal by remember { mutableIntStateOf(30) }
    var lastRoll by remember { mutableIntStateOf(0) }
    var eventMsg by remember { mutableStateOf("サイコロを振って観光地ゴールを目指そう！") }

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "dice", size = 20.dp, contentDescription = "スゴロク")
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip("戻る", onClick = onBack, modifier = Modifier.testTag("dice_back_button"))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CustomGlyphIcon(glyph = "coin", size = 16.dp)
            Text(
                "旅コイン: $coins ｜ ゴールまで残り: ${distanceGoal}マス",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (lastRoll > 0) {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomGlyphIcon(glyph = "dice", size = 22.dp)
                Text("出目: $lastRoll", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(eventMsg, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGradientButton(
                text = "サイコロを振る",
                onClick = {
                    val roll = (1..6).random()
                    lastRoll = roll
                    distanceGoal = (distanceGoal - roll).coerceAtLeast(0)
                    coins += roll * 50
                    if (distanceGoal == 0) {
                        coins += 500
                        eventMsg = "ゴール到着！家族お土産ボーナス +500コイン獲得！"
                        AppHapticsManager.play(context, HapticPattern.CELEBRATE)
                    } else {
                        eventMsg = "ご当地駅弁を発見して +${roll * 50}コイン！"
                        AppHapticsManager.play(context, HapticPattern.CLICK)
                    }
                },
                modifier = Modifier.weight(1f).testTag("dice_roll_button")
            )
            ExpressiveTonalButton(
                text = "リセット",
                tint = tokens.warningColor,
                onClick = {
                    distanceGoal = 30
                    lastRoll = 0
                    eventMsg = "新しい旅スゴロクスタート！"
                },
                modifier = Modifier.testTag("dice_reset_button")
            )
        }
    }
}
