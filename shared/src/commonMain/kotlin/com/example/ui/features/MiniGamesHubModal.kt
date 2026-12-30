package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.domain.QuizCard
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripQuiz
import com.example.ui.features.games.BedwarsGameCanvas
import com.example.ui.features.games.SlidePuzzleGame
import com.example.ui.features.games.TripBoardGame
import com.example.ui.features.games.TripQuizGame
import com.example.ui.state.TravelPlannerController

private class Game(val key: String, val glyph: String, val title: String, val about: String, val play: @Composable (onBack: () -> Unit) -> Unit)

/** Games for the ride. All of them work without a network, and the trip itself is in them where there is one. */
@Composable
fun MiniGamesHubModal(controller: TravelPlannerController? = null, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val state = controller?.uiState?.collectAsState()?.value
    val timeline = state?.timeline.orEmpty()
    val members = state?.members.orEmpty()
    val photos = state?.photos.orEmpty()
    val japanese = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA
    val stops = remember(timeline) { TripAnalyticsEngine.sortTimelineForDisplay(timeline).map { it.activity.trim() }.filter { it.isNotEmpty() }.distinct() }
    val aboutTrip = remember(timeline, japanese) { TripQuiz.ofTrip(timeline, japanese).size }
    var open by remember { mutableStateOf<String?>(null) }

    val tripQuiz = said("この旅のクイズ")
    val puzzle = said("スライドパズル")
    val withPhoto = said("旅の写真でも遊べます")
    val withNumbers = said("数字を順番に並べます")
    val games = buildList {
        add(Game("board", "dice", strings.extra.sugorokuTitle, said("家族みんなで順番に。旅の予定がマスになります")) { TripBoardGame(strings.extra.sugorokuTitle, members, stops, it) })
        if (aboutTrip > 0) add(Game("quiz_trip", "calendar", tripQuiz, said("予定から作った問題です")) { TripQuizGame(tripQuiz, { TripQuiz.ofTrip(timeline, japanese) }, it) })
        TripQuiz.Subject.entries.forEach { subject ->
            val name = "${said("クイズ")}：${if (japanese) subject.ja else subject.en}"
            add(Game("quiz_${subject.name}", subject.glyph, name, said("8問")) { TripQuizGame(name, { TripQuiz.of(subject, japanese) }, it) })
        }
        add(Game("quiz_local", "brain", strings.toolsGames.gameTabQuiz, said("5問")) {
            TripQuizGame(strings.toolsGames.gameTabQuiz, { strings.toolsGames.quizItems.map { q -> TripQuiz.mixed(QuizCard(q.question, q.options, q.correctIndex)) }.shuffled() }, it)
        })
        listOf(3, 4).forEach { side ->
            add(Game("puzzle_$side", "puzzle", "$puzzle $side×$side", if (photos.isEmpty()) withNumbers else withPhoto) { SlidePuzzleGame("$puzzle $side×$side", side, photos, it) })
        }
        add(Game("bedwars", "sword", strings.toolsGames.bedwarsTitle, said("橋をかけて、相手のベッドをこわしに行きます")) { BedwarsGameCanvas(onBack = it) })
    }

    ExpressiveDialogShell(wide = true, title = strings.toolsGames.gamesHubTitle, subtitle = said("移動中や待ち時間に、通信なしで遊べます"), emoji = "gamepad", onDismiss = onDismiss) {
        Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val game = games.find { it.key == open }
            if (game != null) game.play { open = null }
            else games.forEach { g ->
                LiquidGlassCard(cornerRadius = 20.dp, onClick = { open = g.key }, modifier = Modifier.testTag("game_${g.key}")) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CustomGlyphIcon(glyph = g.glyph, size = 28.dp)
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleSmall)
                            Text(g.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
