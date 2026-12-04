package com.example.ui.features

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.data.prefs.ExpressiveThemeId
import com.example.ui.features.games.BedwarsGameCanvas
import com.example.ui.features.games.DiceAndShopArcadeGame
import com.example.ui.features.games.SlidePuzzleMiniGame
import com.example.ui.features.games.TravelQuizMiniGame

private enum class GameEngineType { BEDWARS, QUIZ, PUZZLE, ARCADE }

private data class MiniGameItem(
    val id: Int,
    val title: String,
    val categoryKey: String,
    val categoryLabel: String,
    val glyph: String,
    val engine: GameEngineType
)

@Composable
fun MiniGamesHubModal(onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val catalog = remember(strings.language) {
        val quizCat = strings.toolsGames.gameTabQuiz
        val puzzleCat = strings.extra.modalGamesTabSlidePuzzle
        val boardCat = strings.extra.modalGamesTabSugoroku
        val battleCat = strings.toolsGames.gameTabBedwars

        val list = mutableListOf(
            MiniGameItem(1, strings.toolsGames.bedwarsTitle, "BATTLE", battleCat, "sword", GameEngineType.BEDWARS),
            MiniGameItem(2, strings.toolsGames.gameTabQuiz, "QUIZ", quizCat, "brain", GameEngineType.QUIZ),
            MiniGameItem(3, strings.extra.puzzleTitle, "PUZZLE", puzzleCat, "puzzle", GameEngineType.PUZZLE),
            MiniGameItem(4, strings.extra.sugorokuTitle, "BOARD", boardCat, "dice", GameEngineType.ARCADE)
        )
        val themedTopics = listOf(
            strings.toolsGames.vrSceneFuji,
            strings.toolsGames.vrSceneAtami,
            strings.toolsGames.vrSceneArashiyama,
            strings.toolsGames.vrSceneStarry
        ) + ExpressiveThemeId.entries.map { CatalogTranslations.localizedThemeName(it, strings.language) }

        var idx = 5
        themedTopics.forEach { topic ->
            list.add(MiniGameItem(idx++, "$topic · $quizCat", "QUIZ", quizCat, "brain", GameEngineType.QUIZ))
            list.add(MiniGameItem(idx++, "$topic · $puzzleCat", "PUZZLE", puzzleCat, "puzzle", GameEngineType.PUZZLE))
            list.add(MiniGameItem(idx++, "$topic · $boardCat", "BOARD", boardCat, "dice", GameEngineType.ARCADE))
        }
        list
    }

    var search by remember { mutableStateOf("") }
    var catFilterKey by remember { mutableStateOf("ALL") }
    var activeGameId by remember { mutableStateOf<Int?>(null) }

    val activeGame = catalog.firstOrNull { it.id == activeGameId }
    val categoryTabs = listOf(
        "ALL" to strings.toolsGames.mapFilterAll,
        "BATTLE" to strings.toolsGames.gameTabBedwars,
        "QUIZ" to strings.toolsGames.gameTabQuiz,
        "PUZZLE" to strings.extra.modalGamesTabSlidePuzzle,
        "BOARD" to strings.extra.modalGamesTabSugoroku
    )

    ExpressiveDialogShell(
        title = strings.toolsGames.gamesHubTitle,
        subtitle = strings.toolsGames.gamesHubSub,
        emoji = "gamepad",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeGame != null) {
                when (activeGame.engine) {
                    GameEngineType.BEDWARS -> BedwarsGameCanvas(onBack = { activeGameId = null })
                    GameEngineType.QUIZ -> TravelQuizMiniGame(activeGame.title, onBack = { activeGameId = null })
                    GameEngineType.PUZZLE -> SlidePuzzleMiniGame(activeGame.title, onBack = { activeGameId = null })
                    GameEngineType.ARCADE -> DiceAndShopArcadeGame(activeGame.title, onBack = { activeGameId = null })
                }
            } else {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("${strings.searchBadge} (${catalog.size})") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoryTabs.forEach { (key, label) ->
                        ExpressiveBadgeChip(label, selected = catFilterKey == key, onClick = { catFilterKey = key })
                    }
                }
                val filtered = catalog.filter {
                    (catFilterKey == "ALL" || it.categoryKey == catFilterKey) &&
                        (search.isBlank() || it.title.contains(search, ignoreCase = true))
                }
                filtered.forEach { g ->
                    LiquidGlassCard(cornerRadius = 20.dp, onClick = { activeGameId = g.id }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CustomGlyphIcon(glyph = g.glyph, size = 20.dp)
                                Text(g.title, style = MaterialTheme.typography.titleSmall)
                            }
                            ExpressiveBadgeChip(g.categoryLabel, selected = g.id == 1)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
