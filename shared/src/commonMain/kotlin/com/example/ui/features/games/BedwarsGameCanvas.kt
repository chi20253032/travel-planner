package com.example.ui.features.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.styleShape
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.core.platform.platformPlayHaptic
import com.example.domain.Bedwars
import com.example.domain.Bedwars.Happening
import com.example.domain.Bedwars.Level
import com.example.domain.Bedwars.Ware
import kotlin.random.Random

private val LEVELS = listOf(Level.EASY to "やさしい", Level.NORMAL to "ふつう", Level.HARD to "つよい")
private val WARES = listOf(Ware.WOOL to "羊毛4こ", Ware.COVER to "ベッドを囲む", Ware.SWORD to "鉄の剣", Ware.GEM_SWORD to "エメラルドの剣", Ware.ARMOR to "よろい")
private const val TICK_NANOS = 100_000_000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BedwarsGameCanvas(onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    var level by remember { mutableStateOf(Level.EASY) }
    var game by remember { mutableStateOf(Bedwars(level)) }
    var playing by remember { mutableStateOf(false) }
    // The game is no state of its own: a tick redraws what shows numbers, every frame only the picture.
    var tick by remember { mutableIntStateOf(0) }
    var part by remember { mutableFloatStateOf(0f) }
    var seconds by remember { mutableFloatStateOf(0f) }
    var news by remember { mutableStateOf("") }
    val keys = remember { FocusRequester() }

    fun start(with: Level) {
        level = with
        game = Bedwars(with, Random.nextInt())
        news = "鉄をためて羊毛を買い、橋をかけて赤いベッドへ"
        tick = 0
        playing = true
    }

    LaunchedEffect(game, playing) {
        if (!playing) return@LaunchedEffect
        runCatching { keys.requestFocus() }
        var last = withFrameNanos { it }
        var owed = 0L
        var told = 0
        while (game.winner == null) {
            val now = withFrameNanos { it }
            // Back from another app the game goes on where it was, instead of catching up.
            owed += (now - last).coerceIn(0L, 3 * TICK_NANOS)
            seconds += (now - last).coerceIn(0L, TICK_NANOS) / 1e9f
            last = now
            while (owed >= TICK_NANOS && game.winner == null) {
                owed -= TICK_NANOS
                game.tick()
                game.events.filter { it.tick > told }.forEach { e -> newsOf(e)?.let { news = it }; feel(e)?.let(::platformPlayHaptic) }
                told = game.ticks
                tick = game.ticks
            }
            part = owed / TICK_NANOS.toFloat()
        }
        // Long enough to see how it ended.
        val end = withFrameNanos { it }
        while (withFrameNanos { it } - end < 900_000_000L) part = (part + .12f)
        playing = false
    }

    fun order(give: () -> Boolean) {
        if (playing && game.winner == null) {
            if (give()) platformPlayHaptic("TICK")
            tick++
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "sword", size = 20.dp, contentDescription = strings.toolsGames.gameTabBedwars)
                Text(strings.toolsGames.gameTabBedwars, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveActionChip(strings.back, onClick = onBack, modifier = Modifier.testTag("bedwars_back_button"))
        }

        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.62f).clip(styleShape(24.dp))
                .focusRequester(keys)
                .onPreviewKeyEvent { e ->
                    val step = when (e.key) {
                        Key.DirectionLeft, Key.A -> -1 to 0
                        Key.DirectionRight, Key.D -> 1 to 0
                        Key.DirectionUp, Key.W -> 0 to -1
                        Key.DirectionDown, Key.S -> 0 to 1
                        Key.Spacebar -> 0 to 0
                        else -> return@onPreviewKeyEvent false
                    }
                    if (!playing) return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown) order { if (step == 0 to 0) game.strike() else game.walk(step.first, step.second) }
                    true
                }
                .focusable()
        ) {
            Canvas(
                modifier = Modifier.fillMaxSize().testTag("bedwars_field").pointerInput(game) {
                    detectTapGestures { at ->
                        val (x, y) = bedwarsTileAt(at, Size(size.width.toFloat(), size.height.toFloat()))
                        order { game.go(x, y); true }
                    }
                }
            ) {
                tick // read, so that an order shows at once
                drawBedwars(game, part, seconds)
            }
            if (!playing) Column(
                modifier = Modifier.fillMaxSize().background(Color(0xFF0B1230).copy(alpha = .62f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val won = game.winner
                Text(
                    said(when (won) { null -> "相手のベッドをこわしてから、落とすか倒すと勝ち"; true -> "勝ちました！"; false -> "負けました。もう一度？" }),
                    color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.testTag("bedwars_says")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LEVELS.forEach { (one, name) ->
                        ExpressiveGradientButton(text = said(name), onClick = { start(one) }, modifier = Modifier.testTag("bedwars_start_${one.name.lowercase()}"))
                    }
                }
            }
        }

        tick // the numbers below follow the game
        val me = game.blue
        LiquidGlassCard(cornerRadius = 22.dp) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(said("鉄") + " ${me.iron}", style = MaterialTheme.typography.titleSmall)
                Text(said("エメラルド") + " ${me.emerald}", style = MaterialTheme.typography.titleSmall)
                Text(said("羊毛") + " ${me.wool}", style = MaterialTheme.typography.titleSmall)
                Text(said("体力") + " ${me.hp.coerceAtLeast(0)}", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                said(
                    if (playing && me.gone > 0) "もどるまで あと${me.gone / 10 + 1}秒"
                    else news.ifEmpty { "行きたい所を指で押すと歩きます。穴の上には羊毛で橋をかけます。赤いベッドや相手を押すと、近づいて攻撃します" }
                ),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                Triple("left" to "左へ", Icons.AutoMirrored.Filled.KeyboardArrowLeft, -1 to 0), Triple("up" to "上へ", Icons.Default.KeyboardArrowUp, 0 to -1),
                Triple("down" to "下へ", Icons.Default.KeyboardArrowDown, 0 to 1), Triple("right" to "右へ", Icons.AutoMirrored.Filled.KeyboardArrowRight, 1 to 0)
            ).forEach { (name, icon, side) ->
                ExpressiveGlassIconButton(
                    onClick = { order { game.walk(side.first, side.second) } }, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("bedwars_${name.first}")
                ) { Icon(icon, contentDescription = said(name.second), tint = MaterialTheme.colorScheme.primary) }
            }
        }
        ExpressiveGradientButton(
            text = said("攻撃する"), onClick = { order { game.strike() } }, modifier = Modifier.fillMaxWidth().testTag("bedwars_attack")
        )
        Text(said("お店（自分の島にいるとき）"), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WARES.forEach { (ware, name) ->
                val wanted = game.wants(ware)
                ExpressiveBadgeChip(
                    text = said(name) + "　" + when { !wanted -> said("もうあります"); ware.iron > 0 -> said("鉄") + " ${ware.iron}"; else -> said("エメラルド") + " ${ware.emerald}" }, selected = playing && game.canBuy(ware),
                    onClick = {
                        order {
                            game.buy(ware).also { if (!it) news = if (!wanted) "もうあります" else if (me.x > 3) "お店は自分の島にあります" else "まだ足りません。石のかまどのそばにいると、鉄が早くたまります" }
                        }
                    },
                    modifier = Modifier.testTag("bedwars_buy_${ware.name.lowercase()}")
                )
            }
        }
    }
}

private fun newsOf(e: Bedwars.Event): String? = when (e.what) {
    Happening.BED_GONE -> if (e.blue) "青いベッドがこわされました。次に倒れたら終わりです" else "赤いベッドをこわしました！あとは相手を倒すだけ"
    Happening.BED_HIT -> if (e.blue) "ベッドがおそわれています！" else "囲いをこわしています"
    Happening.FELL -> if (e.blue) "落ちてしまいました" else "相手を落としました！"
    Happening.DIED -> if (e.blue) "やられました" else "相手を倒しました！"
    Happening.EMERALD -> if (e.blue) "エメラルドを拾いました" else "相手がエメラルドを拾いました"
    Happening.BACK -> if (e.blue) "もどってきました" else null
    else -> null
}

private fun feel(e: Bedwars.Event): String? = when (e.what) {
    Happening.HIT -> if (e.blue) "WARNING" else "HEAVY"
    Happening.BED_GONE, Happening.FELL, Happening.DIED -> "HEAVY"
    Happening.EMERALD -> if (e.blue) "SUCCESS" else null
    // Told from the side of who is out: the red one out is a win.
    Happening.WON -> "CELEBRATE"
    Happening.LOST -> "WARNING"
    else -> null
}
