package com.example.ui.features.games

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.styleShape
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SaidText
import com.example.core.i18n.said
import com.example.core.platform.PlatformPhotoImage
import com.example.core.platform.fmt
import com.example.core.platform.platformPlayHaptic
import com.example.data.models.Member
import com.example.data.models.TravelPhoto
import com.example.domain.QuizCard
import com.example.domain.SlideBoard
import com.example.domain.TripBoard
import com.example.domain.TripQuiz
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun GameHead(glyph: String, title: String, backTag: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        CustomGlyphIcon(glyph = glyph, size = 20.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        ExpressiveActionChip(LocalAppStrings.current.back, onClick = onBack, modifier = Modifier.testTag(backTag))
    }
}

/** One question at a time; the answer and its reason stay until the next one is asked for. */
@Composable
fun TripQuizGame(title: String, deal: () -> List<QuizCard>, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    var cards by remember { mutableStateOf(deal()) }
    var at by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<Int?>(null) }
    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        GameHead("brain", title, "quiz_back_button", onBack)
        val card = cards.getOrNull(at)
        if (card == null) {
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CustomGlyphIcon(glyph = if (right * 2 >= cards.size) "trophy" else "star", size = 56.dp)
                Text("$right / ${cards.size}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("quiz_score"))
                Text(
                    when {
                        right == cards.size -> said("全問正解！すごい！")
                        right * 2 >= cards.size -> said("よくできました！")
                        else -> said("もう一度やると、もっと答えられます")
                    },
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
                )
                ExpressiveGradientButton(
                    text = said("もう一度あそぶ"), onClick = { cards = deal(); at = 0; right = 0; chosen = null },
                    modifier = Modifier.testTag("quiz_again")
                )
            }
            return@LiquidGlassCard
        }
        Text(
            said("${at + 1}問目") + " / ${cards.size}　${strings.toolsGames.quizScoreFmt.fmt(right, cards.size)}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)
        )
        Text(card.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp).testTag("quiz_question"))
        val answered = chosen
        card.options.forEachIndexed { i, option ->
            ExpressiveTonalButton(
                text = when { answered == null -> option; i == card.right -> "○ $option"; i == answered -> "× $option"; else -> option },
                tint = when { answered == null -> MaterialTheme.colorScheme.primary; i == card.right -> tokens.successColor; i == answered -> tokens.dangerColor; else -> MaterialTheme.colorScheme.outline },
                onClick = {
                    if (chosen == null) {
                        chosen = i
                        if (i == card.right) right++
                        platformPlayHaptic(if (i == card.right) "SUCCESS" else "WARNING")
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("quiz_option_$i")
            )
        }
        if (answered != null) {
            Text(
                said(if (answered == card.right) "正解！" else "ざんねん！"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (answered == card.right) tokens.successColor else tokens.dangerColor, modifier = Modifier.padding(top = 8.dp)
            )
            if (card.why.isNotBlank()) Text(card.why, style = MaterialTheme.typography.bodyMedium)
            ExpressiveGradientButton(
                text = said(if (at == cards.lastIndex) "結果を見る" else "次の問題"),
                onClick = { at++; chosen = null },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("quiz_next")
            )
        }
    }
}

/** Numbers, or a photo of the trip cut into tiles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlidePuzzleGame(title: String, side: Int, photos: List<TravelPhoto>, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    var board by remember { mutableStateOf(SlideBoard.mixed(side)) }
    var moves by remember { mutableIntStateOf(0) }
    var photo by remember { mutableStateOf(photos.firstOrNull()) }
    val picture = rememberGraphicsLayer()
    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        GameHead("puzzle", title, "puzzle_back_button", onBack)
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (board.isSolved) strings.extra.puzzleSolvedBanner.fmt(moves) else strings.extra.puzzleMovesFmt.fmt(moves),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("puzzle_says")
            )
            if (board.isSolved) CustomGlyphIcon(glyph = "trophy", size = 18.dp)
        }
        if (photos.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                ExpressiveBadgeChip(said("数字"), selected = photo == null, onClick = { photo = null }, modifier = Modifier.testTag("puzzle_numbers"))
                photos.take(6).forEachIndexed { i, it ->
                    ExpressiveBadgeChip(said("写真") + " ${i + 1}", selected = photo == it, onClick = { photo = it }, modifier = Modifier.testTag("puzzle_photo_$i"))
                }
            }
        }
        BoxWithConstraints(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f).align(Alignment.CenterHorizontally)
                .clip(styleShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)).testTag("puzzle_board")
        ) {
            val cell = constraints.maxWidth.toFloat() / side
            // The photo is drawn once, off the screen, and every tile shows its part of it.
            photo?.let {
                PlatformPhotoImage(it.photoUri, null, Modifier.fillMaxSize().drawWithContent { picture.record { this@drawWithContent.drawContent() } })
            }
            val tile = with(androidx.compose.ui.platform.LocalDensity.current) { cell.toDp() }
            (0 until side * side).forEach { value ->
                // The gap closes when all is right, so that the photo is whole.
                if (value == 0 && !(board.isSolved && photo != null)) return@forEach
                val index = board.tiles.indexOf(value)
                key(value) {
                    val x by animateFloatAsState((index % side) * cell, spring(0.8f, Spring.StiffnessMediumLow))
                    val y by animateFloatAsState((index / side) * cell, spring(0.8f, Spring.StiffnessMediumLow))
                    val home = if (value == 0) side * side - 1 else value - 1
                    val whole = board.isSolved && photo != null
                    val says = "$value"
                    Box(
                        Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(tile)
                            .padding(if (whole) 0.dp else 2.dp).clip(styleShape(if (whole) 0.dp else 14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (photo == null) 0.24f else 0.1f))
                            .testTag("puzzle_tile_$value").semantics { contentDescription = says }
                            .clickable(enabled = !board.isSolved) {
                                board.pressed(index)?.let { next ->
                                    board = next
                                    moves++
                                    platformPlayHaptic(if (next.isSolved) "CELEBRATE" else "TICK")
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (photo != null) {
                            Canvas(Modifier.fillMaxSize()) {
                                val edge = (cell - size.width) / 2
                                clipRect {
                                    translate(-(home % side) * cell - edge, -(home / side) * cell - edge) { drawLayer(picture) }
                                }
                            }
                            if (!whole) {
                                Text(
                                    says, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        } else Text(says, style = if (side > 3) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        ExpressiveTonalButton(
            text = strings.extra.puzzleShuffleBtn, onClick = { board = SlideBoard.mixed(side); moves = 0 },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("puzzle_shuffle_button")
        )
    }
}

private val PIECES = listOf(Color(0xFF2563EB), Color(0xFFDC2626), Color(0xFF059669), Color(0xFFD97706), Color(0xFF7C3AED), Color(0xFFDB2777))

private class Piece(val name: String, val glyph: String)

/** The family on one board, in turns; the stops of the trip stand on it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripBoardGame(title: String, members: List<Member>, stops: List<String>, onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val guests = listOf(said("赤チーム"), said("青チーム"))
    val family = remember(members) {
        members.take(6).map { Piece(it.name, it.avatar) }.ifEmpty { guests.map { Piece(it, "star") } }
    }
    val playing = remember(family) { mutableStateListOf<Int>().apply { addAll(family.indices) } }
    val pieces = playing.sorted().map { it to family[it] }
    var board by remember(playing.toList()) { mutableStateOf(TripBoard(pieces.map { it.second.name })) }
    var shown by remember(playing.toList()) { mutableStateOf(board.at) }
    var dice by remember { mutableIntStateOf(0) }
    var says by remember(playing.toList()) { mutableStateOf(strings.extra.sugorokuSub) }
    var busy by remember { mutableStateOf(false) }
    // Stops of the trip on the squares between the events.
    val places = remember(stops) {
        val free = (1 until TripBoard.GOAL).filter { TripBoard.eventAt(it) == null }
        val use = stops.take(free.size)
        use.mapIndexed { i, name -> free[i * free.size / use.size.coerceAtLeast(1)] to name }.toMap()
    }
    val all = said("みんなゴール！")

    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
        GameHead("dice", title, "dice_back_button", onBack)
        if (family.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                family.forEachIndexed { i, piece ->
                    ExpressiveBadgeChip(
                        piece.name, glyph = piece.glyph, color = PIECES[i], selected = i in playing,
                        onClick = { if (!busy) { if (i !in playing) playing += i else if (playing.size > 1) playing -= i } },
                        modifier = Modifier.testTag("dice_player_$i")
                    )
                }
            }
        }
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().align(Alignment.CenterHorizontally).testTag("dice_board"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (0..4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..4).forEach { column ->
                        // The way winds: every second row runs back.
                        val square = row * 5 + if (row % 2 == 0) column else 4 - column
                        Square(square, TripBoard.stepAt(square), square in places, Modifier.weight(1f)) {
                            pieces.forEachIndexed { turn, (i, piece) ->
                                if (shown.getOrNull(turn) == square) {
                                    Box(
                                        Modifier.size(if (pieces.size > 4) 18.dp else 22.dp).background(PIECES[i], CircleShape).padding(2.dp)
                                            .semantics { contentDescription = piece.name },
                                        contentAlignment = Alignment.Center
                                    ) { CustomGlyphIcon(glyph = piece.glyph, size = if (pieces.size > 4) 13.dp else 17.dp) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Dice(dice)
            Text(says, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).testTag("dice_says"))
        }
        val now = pieces.getOrNull(board.turn)
        ExpressiveGradientButton(
            text = when {
                board.isOver -> said("もう一度あそぶ")
                pieces.size > 1 && now != null -> "${now.second.name}：${strings.extra.sugorokuRollBtn}"
                else -> strings.extra.sugorokuRollBtn
            },
            enabled = !busy,
            onClick = {
                if (board.isOver) {
                    board = TripBoard(pieces.map { it.second.name }); shown = board.at; dice = 0; says = strings.extra.sugorokuSub
                } else scope.launch {
                    busy = true
                    val turn = board.turn
                    val name = pieces[turn].second.name
                    repeat(6) { dice = (1..6).random(); platformPlayHaptic("TICK"); delay(70) }
                    val roll = (1..6).random()
                    dice = roll
                    delay(220)
                    val landed = board.land(roll)
                    suspend fun walk(to: Int) {
                        while (shown[turn] != to) {
                            shown = shown.mapIndexed { i, v -> if (i == turn) v + if (to > v) 1 else -1 else v }
                            platformPlayHaptic("TICK")
                            delay(150)
                        }
                    }
                    walk(landed.at[turn])
                    val square = landed.at[turn]
                    TripBoard.eventAt(square)?.let { says = strings.extra.sugorokuEvents.getOrNull(it).orEmpty() }
                        ?: places[square]?.let { says = SaidText.say("「$it」に着いた！", strings.language) }
                        ?: run { says = strings.extra.sugorokuStepFmt.fmt(square) }
                    if (TripBoard.stepAt(square) != 0) delay(450)
                    val settled = landed.settle()
                    walk(settled.at[turn])
                    if (turn in settled.home) says = if (settled.isOver && pieces.size > 1) all else SaidText.say("${name}がゴール！", strings.language)
                    platformPlayHaptic(if (turn in settled.home) "CELEBRATE" else "CLICK")
                    board = settled
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("dice_roll_button")
        )
        if (board.home.isNotEmpty() && pieces.size > 1) {
            Column(Modifier.padding(top = 10.dp).testTag("dice_order"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                board.home.forEachIndexed { place, turn ->
                    Text(said("${place + 1}位") + "　${pieces[turn].second.name}", style = MaterialTheme.typography.titleMedium, fontWeight = if (place == 0) FontWeight.Bold else null)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Square(square: Int, step: Int, isPlace: Boolean, modifier: Modifier, pieces: @Composable () -> Unit) {
    val tokens = LocalLiquidGlassTokens.current
    val color = when {
        square == TripBoard.GOAL -> tokens.warningColor
        step > 0 -> tokens.successColor
        step < 0 -> tokens.dangerColor
        isPlace -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    Box(modifier.aspectRatio(1f).clip(styleShape(12.dp)).background(color.copy(alpha = 0.2f)).padding(3.dp)) {
        when {
            square == TripBoard.GOAL -> CustomGlyphIcon(glyph = "trophy", size = 20.dp, modifier = Modifier.align(Alignment.TopEnd))
            step != 0 -> Text(if (step > 0) "+$step" else "$step", style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd))
            isPlace -> CustomGlyphIcon(glyph = "pin", size = 14.dp, modifier = Modifier.align(Alignment.TopEnd))
        }
        Text(if (square == 0) said("出発") else "$square", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(1.dp)) { pieces() }
    }
}

/** A die with its eyes, as big as a thumb. */
@Composable
private fun Dice(value: Int) {
    val says = if (value == 0) said("サイコロ") else "$value"
    Canvas(Modifier.size(52.dp).clip(styleShape(14.dp)).background(Color.White).testTag("dice_face").semantics { contentDescription = says }) {
        fun eye(x: Float, y: Float) = drawCircle(if (value == 1) Color(0xFFDC2626) else Color(0xFF1E293B), size.width * if (value == 1) 0.14f else 0.085f, androidx.compose.ui.geometry.Offset(size.width * x, size.height * y))
        if (value % 2 == 1) eye(0.5f, 0.5f)
        if (value >= 2) { eye(0.27f, 0.27f); eye(0.73f, 0.73f) }
        if (value >= 4) { eye(0.73f, 0.27f); eye(0.27f, 0.73f) }
        if (value == 6) { eye(0.27f, 0.5f); eye(0.73f, 0.5f) }
    }
}
