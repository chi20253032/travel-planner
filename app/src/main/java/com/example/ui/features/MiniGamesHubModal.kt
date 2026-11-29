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
import com.example.ui.features.games.BedwarsGameCanvas
import com.example.ui.features.games.DiceAndShopArcadeGame
import com.example.ui.features.games.SlidePuzzleMiniGame
import com.example.ui.features.games.TravelQuizMiniGame

private enum class GameEngineType { BEDWARS, QUIZ, PUZZLE, ARCADE }

private data class MiniGameItem(
    val id: Int,
    val title: String,
    val category: String,
    val glyph: String,
    val engine: GameEngineType
)

@Composable
fun MiniGamesHubModal(onDismiss: () -> Unit) {
    val catalog = remember {
        val list = mutableListOf(
            MiniGameItem(1, "2D Hive Bedwars (ベッド防衛バトル)", "バトル", "sword", GameEngineType.BEDWARS),
            MiniGameItem(2, "日本全国・旅トリビアクイズ", "クイズ", "brain", GameEngineType.QUIZ),
            MiniGameItem(3, "3×3 スライドパズル", "パズル", "puzzle", GameEngineType.PUZZLE),
            MiniGameItem(4, "家族お出かけスゴロク＆商店", "ボード", "dice", GameEngineType.ARCADE)
        )
        val themes = listOf("新幹線", "温泉", "ご当地グルメ", "花火大会", "動物園", "水族館", "北海道", "京都", "沖縄", "箱根", "キャンプ", "宇宙")
        var idx = 5
        themes.forEach { t ->
            list.add(MiniGameItem(idx++, "${t}マスタークイズ", "クイズ", "brain", GameEngineType.QUIZ))
            list.add(MiniGameItem(idx++, "${t}ナンバーパズル", "パズル", "puzzle", GameEngineType.PUZZLE))
            list.add(MiniGameItem(idx++, "${t}すごろくアドベンチャー", "ボード", "dice", GameEngineType.ARCADE))
        }
        list
    }

    var search by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf("すべて") }
    var activeGame by remember { mutableStateOf<MiniGameItem?>(null) }

    ExpressiveDialogShell(
        title = "ファミリー移動中ミニゲームハブ",
        subtitle = "オフライン完全動作・待ち時間退屈ゼロコレクション",
        emoji = "gamepad",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val running = activeGame
            if (running != null) {
                when (running.engine) {
                    GameEngineType.BEDWARS -> BedwarsGameCanvas(onBack = { activeGame = null })
                    GameEngineType.QUIZ -> TravelQuizMiniGame(running.title, onBack = { activeGame = null })
                    GameEngineType.PUZZLE -> SlidePuzzleMiniGame(running.title, onBack = { activeGame = null })
                    GameEngineType.ARCADE -> DiceAndShopArcadeGame(running.title, onBack = { activeGame = null })
                }
            } else {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("ゲーム検索 (${catalog.size}タイトル)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("すべて", "バトル", "クイズ", "パズル", "ボード").forEach { c ->
                        ExpressiveBadgeChip(c, selected = catFilter == c, onClick = { catFilter = c })
                    }
                }
                val filtered = catalog.filter {
                    (catFilter == "すべて" || it.category == catFilter) &&
                        (search.isBlank() || it.title.contains(search, ignoreCase = true))
                }
                filtered.forEach { g ->
                    LiquidGlassCard(cornerRadius = 20.dp, onClick = { activeGame = g }) {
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
                            ExpressiveBadgeChip(g.category, selected = g.id == 1)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
