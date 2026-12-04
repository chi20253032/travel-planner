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
import com.example.core.i18n.LocalAppStrings

@Composable
fun TravelQuizMiniGame(gameTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val questions = strings.toolsGames.quizItems
    if (questions.isEmpty()) return
    var qIdx by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var answeredCount by remember { mutableIntStateOf(0) }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    var lastAnswerLabel by remember { mutableStateOf("") }
    val current = questions[qIdx % questions.size]

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "brain", size = 20.dp, contentDescription = strings.toolsGames.gameTabQuiz)
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip(strings.back, onClick = onBack, modifier = Modifier.testTag("quiz_back_button"))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${qIdx + 1} / ${questions.size} | ${strings.toolsGames.quizScoreFmt.format(score, questions.size * 100)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(current.question, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        current.options.forEachIndexed { idx, opt ->
            ExpressiveTonalButton(
                text = opt,
                onClick = {
                    val correctOpt = current.options.getOrElse(current.correctIndex) { "" }
                    if (idx == current.correctIndex) {
                        score += 100
                        feedbackCorrect = true
                        lastAnswerLabel = "+100 ($correctOpt)"
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else {
                        feedbackCorrect = false
                        lastAnswerLabel = correctOpt
                        AppHapticsManager.play(context, HapticPattern.WARNING)
                    }
                    answeredCount += 1
                    qIdx = (qIdx + 1) % questions.size
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .testTag("quiz_option_$idx")
            )
        }
        if (feedbackCorrect != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomGlyphIcon(
                    glyph = if (feedbackCorrect == true) "check_green" else "alert_red",
                    size = 18.dp
                )
                Text(
                    if (answeredCount >= questions.size) "${strings.toolsGames.quizFinishedTitle} · $lastAnswerLabel" else lastAnswerLabel,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun SlidePuzzleMiniGame(gameTitle: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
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
                CustomGlyphIcon(glyph = "puzzle", size = 20.dp, contentDescription = strings.extra.modalGamesTabSlidePuzzle)
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip(strings.back, onClick = onBack, modifier = Modifier.testTag("puzzle_back_button"))
        }
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (solved) strings.extra.puzzleSolvedBanner.format(moves) else strings.extra.puzzleMovesFmt.format(moves),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (solved) {
                CustomGlyphIcon(glyph = "trophy", size = 18.dp, contentDescription = strings.extra.puzzleTitle)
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
            text = strings.extra.puzzleShuffleBtn,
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
    val strings = LocalAppStrings.current
    var position by remember { mutableIntStateOf(0) }
    var turns by remember { mutableIntStateOf(0) }
    var lastRoll by remember { mutableIntStateOf(0) }
    var eventIndex by remember { mutableIntStateOf(-1) }
    val goalTiles = 24
    val isFinished = position >= goalTiles

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "dice", size = 20.dp, contentDescription = strings.extra.modalGamesTabSugoroku)
                Text(gameTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveBadgeChip(strings.back, onClick = onBack, modifier = Modifier.testTag("dice_back_button"))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CustomGlyphIcon(glyph = "coin", size = 16.dp)
            Text(
                strings.extra.sugorokuStepFmt.format(position),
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
                Text(strings.toolsGames.diceCurrentResultFmt.format("$lastRoll"), style = MaterialTheme.typography.headlineSmall)
            }
        }
        Spacer(Modifier.height(4.dp))
        val eventText = when {
            isFinished -> strings.extra.sugorokuGoalTitleFmt.format(turns)
            eventIndex in strings.extra.sugorokuEvents.indices -> strings.extra.sugorokuEvents[eventIndex]
            else -> strings.extra.sugorokuSub
        }
        Text(eventText, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGradientButton(
                text = strings.extra.sugorokuRollBtn,
                onClick = {
                    if (isFinished) {
                        position = 0
                        turns = 0
                    }
                    val roll = (1..6).random()
                    lastRoll = roll
                    turns += 1
                    position = (position + roll).coerceAtMost(goalTiles)
                    if (position >= goalTiles) {
                        AppHapticsManager.play(context, HapticPattern.CELEBRATE)
                    } else {
                        val events = strings.extra.sugorokuEvents
                        eventIndex = if (events.isNotEmpty()) roll % events.size else -1
                        AppHapticsManager.play(context, HapticPattern.CLICK)
                    }
                },
                modifier = Modifier.weight(1f).testTag("dice_roll_button")
            )
            ExpressiveTonalButton(
                text = strings.extra.sugorokuRestartBtn,
                tint = tokens.warningColor,
                onClick = {
                    position = 0
                    turns = 0
                    lastRoll = 0
                    eventIndex = -1
                },
                modifier = Modifier.testTag("dice_reset_button")
            )
        }
    }
}
