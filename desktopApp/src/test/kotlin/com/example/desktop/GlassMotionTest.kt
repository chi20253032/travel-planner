package com.example.desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import com.example.core.uikit.GlassContentScope
import androidx.compose.ui.draw.drawBehind
import com.example.core.uikit.dyedGlass
import com.example.core.uikit.nightDye
import com.example.core.uikit.solveDye
import com.example.core.uikit.solveGlassTint
import com.example.core.uikit.lightAngle
import com.example.core.uikit.gray
import com.example.core.designsystem.contrastRatio
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.prefs.ExpressiveThemeId
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveCircularWavyProgress
import com.example.core.uikit.ExpressiveConfirmDialog
import com.example.core.uikit.ExpressiveDirectionalTabContent
import com.example.core.uikit.ExpressiveGlassDropdownItem
import com.example.core.uikit.ExpressiveGlassDropdownMenu
import com.example.core.uikit.ExpressiveGlassSnackbarHost
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.core.uikit.LocalOverlayHost
import com.example.core.uikit.OverlayHostState
import com.example.data.prefs.UiStyle
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Liquid Glass on its own moves like glass. Each test also leaves its frames as one picture. */
class GlassMotionTest {
    private val out = File("build/ui-styles").apply { mkdirs() }

    private class Film(val scene: Stage, val width: Int, val height: Int) {
        var now = 0L
        val shots = mutableListOf<Image>()

        fun run(frames: Int, every: Int = 0) = repeat(frames) {
            now += 16_000_000L
            val image = scene.render(now)
            if (every > 0 && it % every == 0) shots += image
        }

        fun touch(type: PointerEventType, x: Float, y: Float) =
            scene.sendPointerEvent(type, Offset(x, y), timeMillis = now / 1_000_000, type = PointerType.Touch)

        fun tap(x: Float, y: Float) {
            touch(PointerEventType.Press, x, y)
            run(2)
            touch(PointerEventType.Release, x, y)
        }
    }

    private fun film(name: String, width: Int, height: Int, content: @Composable () -> Unit, play: Film.() -> Unit) {
        val scene = Stage(width, height, Density(1f)) {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO, isDark = false, oledBlack = false, fontScale = 1f,
                uiStyle = UiStyle.fromCode("LIQUID"), appLanguage = AppLanguage.JA
            ) { AuroraFlowBackground { content() } }
        }
        try {
            val film = Film(scene, width, height)
            runCatching { film.play() }.also {
            if (film.shots.isNotEmpty()) {
                val columns = minOf(film.shots.size, 6)
                val rows = (film.shots.size + columns - 1) / columns
                val sheet = Surface.makeRasterN32Premul(columns * width, rows * height)
                film.shots.forEachIndexed { i, shot -> sheet.canvas.drawImage(shot, (i % columns * width).toFloat(), (i / columns * height).toFloat()) }
                File(out, "motion_$name.png").writeBytes(sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            }.getOrThrow()
        } finally {
            scene.close()
        }
    }

    /** The dialog opens from the button and runs back to it, though what it was about is gone at once. */
    @Test
    fun dialogGrowsOutOfTheButtonAndRunsBackWithoutItsData() {
        val item = mutableStateOf<String?>(null)
        var host: OverlayHostState? = null
        var composedAfterClosing = 0
        film("dialog", 330, 420, {
            host = LocalOverlayHost.current
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard { Text("カードの見出し") }
                ExpressiveTonalButton("この予定を消す", { item.value = "姫路城" })
            }
            item.value?.let { name -> ExpressiveConfirmDialog(
                onDismissRequest = { item.value = null },
                title = { Text("消しますか？") },
                text = {
                    if (item.value == null) composedAfterClosing++
                    Text(name)
                },
                confirmButton = { ExpressiveGradientButton("消す", { item.value = null }) },
                dismissButton = { ExpressiveTonalButton("やめる", { item.value = null }) }
            ) }
        }) {
            run(60)
            tap(70f, 100f)
            run(48, every = 4)
            assertEquals("姫路城", item.value)
            item.value = null
            run(24, every = 2)
            // Open it again while the glass is still on its way back.
            item.value = "淀川"
            run(60)
            assertTrue(host!!.dismissTop())
            assertEquals(null, item.value)
            run(3)
            assertFalse("closing glass cannot be closed twice", host!!.dismissTop())
            run(90)
            // Once in the very frame it closes in, for each of the two closings, and never again.
            assertTrue("composed $composedAfterClosing times without its data", composedAfterClosing <= 2)
            assertFalse(host!!.dismissTop())
        }
    }

    @Test
    fun menuGrowsOutOfItsButton() {
        val open = mutableStateOf(false)
        var chosen = ""
        film("menu", 330, 300, {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Box {
                    ExpressiveTonalButton("メニュー", { open.value = true })
                    ExpressiveGlassDropdownMenu(open.value, { open.value = false }) {
                        listOf("編集", "複製", "共有").forEach { name ->
                            ExpressiveGlassDropdownItem({ Text(name) }, { chosen = name; open.value = false })
                        }
                    }
                }
            }
        }) {
            run(60)
            tap(60f, 40f)
            run(36, every = 3)
            run(40)
            tap(80f, 150f)
            run(18, every = 3)
            run(60)
            assertTrue("a menu item was hit", chosen.isNotEmpty())
            assertFalse(open.value)
        }
    }

    /** The lens glides on a tap, follows a pull, and lets a refused choice go back. */
    @Test
    fun segmentLensGlidesAndCanBePulled() {
        val index = mutableIntStateOf(0)
        var refuse = false
        film("segments", 330, 90, {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                // Equal cells: Japanese text comes from the system's own font, whose width differs from one to the next.
                ExpressiveSegmentedGroup(listOf("タイムライン", "席", "身長"), index.intValue, { if (!refuse) index.intValue = it }, scrollable = false)
            }
        }) {
            run(60, every = 59)
            tap(165f, 45f)
            assertEquals(1, index.intValue)
            run(36, every = 3)
            run(40)
            touch(PointerEventType.Press, 165f, 45f)
            for (step in 1..16) {
                run(1, every = if (step % 2 == 0) 1 else 0)
                touch(PointerEventType.Move, 165f - step * 8f, 45f)
            }
            assertEquals("nothing is chosen before the finger lifts", 1, index.intValue)
            touch(PointerEventType.Release, 37f, 45f)
            run(12, every = 3)
            assertEquals(0, index.intValue)
            run(60)
            refuse = true
            tap(165f, 45f)
            run(60, every = 59)
            assertEquals(0, index.intValue)
        }
    }

    /** What is chosen far to the right is scrolled into view. */
    @Test
    fun chosenSegmentIsKeptInView() {
        val index = mutableIntStateOf(0)
        film("segments_long", 330, 90, {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                ExpressiveSegmentedGroup(List(8) { "とても長い項目$it" }, index.intValue, { index.intValue = it })
            }
        }) {
            run(60, every = 59)
            index.intValue = 6
            run(30, every = 5)
            run(60, every = 59)
            index.intValue = 0
            run(120, every = 119)
        }
    }

    @Test
    fun screensChangeFocusInsteadOfSliding() {
        val tab = mutableIntStateOf(0)
        film("tabs", 330, 260, {
            ExpressiveDirectionalTabContent(tab.intValue, { it }) { t ->
                Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    repeat(3) { LiquidGlassCard { Text("画面${t + 1} カード$it") } }
                }
            }
        }) {
            run(60, every = 59)
            tab.intValue = 1
            run(33, every = 3)
            tab.intValue = 0
            run(6)
            tab.intValue = 1
            run(90)
        }
    }

    @Test
    fun feedbackIsGlass() {
        val state = SnackbarHostState()
        val fill = mutableStateOf(0.2f)
        film("feedback", 330, 330, {
            LaunchedEffect(Unit) { state.showSnackbar("保存しました", "元に戻す") }
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard {
                    ExpressiveLoadingPulse("読み込み中")
                    ExpressiveWaveProgressBar(fill.value)
                    ExpressiveCircularWavyProgress(fill.value)
                }
                ExpressiveBadgeChip("押す", onClick = {})
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { ExpressiveGlassSnackbarHost(state) }
        }) {
            run(20, every = 4)
            fill.value = 0.7f
            touch(PointerEventType.Press, 40f, 230f)
            run(28, every = 4)
            touch(PointerEventType.Release, 40f, 230f)
            state.currentSnackbarData!!.dismiss()
            run(24, every = 4)
            run(60)
            assertEquals(null, state.currentSnackbarData)
        }
    }

    /** Held text rises into the loupe, which goes when the finger lifts; scrolling never calls it. */
    @Test
    fun loupeShowsWhatIsHeld() {
        var clicks = 0
        film("loupe", 330, 330, {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard { repeat(8) { Text("宿の部屋割りと持ち物の一覧 $it") } }
                ExpressiveBadgeChip("押す", onClick = { clicks++ })
            }
        }) {
            run(60, every = 59)
            touch(PointerEventType.Press, 120f, 160f)
            run(45) // held long enough for the loupe
            run(60, every = 12)
            touch(PointerEventType.Move, 180f, 170f)
            run(12, every = 6)
            touch(PointerEventType.Release, 180f, 170f)
            run(40, every = 39)
            assertEquals(0, clicks)
        }
    }

    /** Glass takes just as much tint as the brightness behind it asks for, and words stay readable everywhere. */
    @Test
    fun tintFollowsWhatIsBehind() {
        for (dark in listOf(false, true)) {
            val color = if (dark) Color(0xFF1D1F2B) else Color.White
            val ink = if (dark) Color(0xFFE6E8F5) else Color(0xFF14172B)
            var last = -1f
            for (step in 0..20) {
                val light = if (dark) step / 20f else 1f - step / 20f
                val behind = gray(light)
                val tint = solveGlassTint(color, ink, listOf(behind), 0.16f, 7f, 0.01f)
                assertTrue("unreadable in front of $light, dark=$dark", contrastRatio(ink, tint.compositeOver(behind)) >= 7f)
                assertTrue("harder to read in front of, yet clearer", tint.alpha >= last - 0.001f)
                last = tint.alpha
            }
            assertEquals("easy to read in front of: nearly clear", 0.16f, solveGlassTint(color, ink, listOf(gray(if (dark) 0f else 1f)), 0.16f, 7f, 0.01f).alpha, 0.01f)
        }
    }

    /** Red glass before green stays red, where a veil of red would turn brown, and white words can be read on it anywhere. */
    @Test
    fun dyedGlassKeepsItsColor() {
        val behind = listOf(Color.White, Color(0xFF59D9D9), Color(0xFFFAE0ED), Color(0xFF8C99FA), Color(0xFF101223))
        for (color in listOf(Color(0xFF4338CA), Color(0xFFDC2626), Color(0xFF059669), Color(0xFFBE185D))) {
            val dye = solveDye(color, Color.White, behind, 4.5f)!!
            for (b in behind) {
                val seen = dyedGlass(dye, b)
                assertTrue("unreadable: $color before $b", contrastRatio(Color.White, seen) >= 4.5f)
                fun purity(c: Color) = 1f - minOf(c.red, c.green, c.blue) / maxOf(c.red, c.green, c.blue)
                if (b != behind.last()) assertTrue("muddy: $color before $b", purity(seen) >= purity(color.copy(alpha = 0.62f).compositeOver(b)))
            }
        }
        assertEquals(null, solveDye(Color(0xFFE8EAF6), Color(0xFF14172B), behind, 4.5f))
    }

    /** At night too: deep colors with white words, not a pale veil. */
    @Test
    fun dyedGlassIsDeepAtNight() {
        val behind = listOf(Color(0xFF0B5F4A), Color(0xFF7A1F57), Color(0xFF0B1FB0), Color(0xFF05060C), Color(0xFF9CA3AF))
        for (color in listOf(Color(0xFFC0C1FF), Color(0xFFFFB4AB), Color(0xFF7EDCB0), Color(0xFFFFB1C8), Color(0xFFFFB960))) {
            val deep = nightDye(color, Color(0xFF1B1B4B))!!
            val dye = solveDye(deep, Color.White, behind, 4.5f, night = true)!!
            for (b in behind) {
                val seen = dyedGlass(dye, b)
                assertTrue("unreadable: $color before $b", contrastRatio(Color.White, seen) >= 4.5f)
                assertTrue("pale: $color before $b", 1f - minOf(seen.red, seen.green, seen.blue) / maxOf(seen.red, seen.green, seen.blue) > 0.5f)
            }
            assertEquals("deep already", null, nightDye(deep, Color.White))
        }
        assertEquals("gray is no color", null, nightDye(Color(0xFFE3E2E9), Color(0xFF1B1B1F)))
    }

    @Test
    fun lightWandersWithTheTilt() {
        assertEquals(45f, lightAngle(0f, 0f), 0.01f)
        assertEquals(45f, lightAngle(0f, 1f), 0.01f)
        assertTrue(lightAngle(0.5f, 0.8f) > 60f)
        assertTrue(lightAngle(-0.5f, 0.8f) < 30f)
    }

    /** What glass refracts is painted once for each frame it changes in, and not at all while it stands still. */
    @Test
    fun contentUnderGlassIsPaintedOnce() {
        var paints = 0
        val moved = mutableIntStateOf(0)
        film("once", 330, 330, {
            GlassContentScope(Modifier.fillMaxSize(), bars = { LiquidGlassCard { Text("上のガラス") } }) { recorded ->
                Box(recorded.fillMaxSize().drawBehind { moved.intValue; paints++ })
            }
        }) {
            run(60)
            paints = 0
            run(20)
            assertEquals("nothing has changed", 0, paints)
            repeat(10) {
                moved.intValue++
                run(1)
            }
            assertEquals(10, paints)
        }
    }

    /** A tap sends rings through the glass, a new color runs through it from the finger, and then all is still. */
    @Test
    fun tapMovesTheSurfaceAndDyesIt() {
        val on = mutableStateOf(false)
        film("tap", 330, 200, {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(16.dp)) {
                ExpressiveBadgeChip("家族で行きたい場所を選ぶ", selected = on.value, onClick = { on.value = !on.value })
                LiquidGlassCard(onClick = {}) { repeat(3) { Text("姫路城と淀川の花火を見に行く $it") } }
            }
        }) {
            run(90)
            val rest = scene.render(now).peekPixels()!!.buffer.bytes
            tap(60f, 40f)
            run(54, every = 3)
            assertTrue(on.value)
            tap(60f, 40f)
            run(150)
            assertEquals(false, on.value)
            assertTrue("nothing may stay bent", rest.contentEquals(scene.render(now).peekPixels()!!.buffer.bytes))
            tap(120f, 140f)
            run(54, every = 3)
        }
    }

    /** The lens of the bar and the knob of a switch are drawn out on their way and come to rest where they belong. */
    @Test
    fun barAndSwitchFlow() {
        val tab = mutableStateOf(com.example.ui.navigation.MainTab.entries.first())
        val on = mutableStateOf(false)
        film("bar", 390, 150, {
            Column(Modifier.fillMaxSize().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                com.example.core.uikit.ExpressiveGlassSwitch(on.value, { on.value = it })
                com.example.core.uikit.AppBottomNavigation(tab.value, { tab.value = it })
            }
        }) {
            run(60, every = 59)
            tab.value = com.example.ui.navigation.MainTab.entries[3]
            on.value = true
            run(60, every = 3)
            run(60)
            touch(PointerEventType.Press, 200f, 100f)
            for (step in 1..12) {
                run(1, every = if (step % 2 == 0) 1 else 0)
                touch(PointerEventType.Move, 200f + step * 10f, 100f)
            }
            touch(PointerEventType.Release, 320f, 100f)
            run(30, every = 3)
            assertEquals(5, tab.value.ordinal)
        }
    }

    /** While one reads on, the bar is one drop around the chosen tab; a touch opens it again. */
    @Test
    fun barDrawsTogetherIntoADropAndOpens() {
        val tabs = com.example.ui.navigation.MainTab.entries
        val tab = mutableStateOf(tabs[2])
        val small = mutableStateOf(false)
        film("bar_drop", 390, 110, {
            Box(Modifier.fillMaxSize().padding(8.dp)) {
                com.example.core.uikit.AppBottomNavigation(tab.value, { tab.value = it }, small = small.value, onGrow = { small.value = false })
            }
        }) {
            run(40, every = 39)
            small.value = true
            run(40, every = 3)
            run(40)
            // Where another tab was, there is nothing to hit any more.
            tap(350f, 50f)
            run(5)
            assertEquals(tabs[2], tab.value)
            assertTrue(small.value)
            tap(150f, 50f)
            run(40, every = 3)
            assertFalse(small.value)
            run(20)
            tap(350f, 50f)
            run(2)
            assertEquals(tabs[6], tab.value)
        }
    }

    /** Two buttons side by side run together under the finger and are apart again afterwards. */
    @Test
    fun neighborsRunTogetherAndTear() {
        film("neighbors", 330, 120, {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                LiquidGlassCard {
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGradientButton("保存する", { })
                        ExpressiveTonalButton("やめる", { })
                    }
                }
            }
        }) {
            run(60, every = 59)
            touch(PointerEventType.Press, 80f, 60f)
            run(30, every = 3)
            touch(PointerEventType.Release, 80f, 60f)
            run(40, every = 3)
        }
    }

    /** A pressed card becomes the dialog itself; what is deleted breaks into drops. */
    @Test
    fun cardBecomesItsDialogAndBursts() {
        val open = mutableStateOf(false)
        val there = mutableStateOf(true)
        var host: OverlayHostState? = null
        film("card_dialog", 330, 420, {
            host = LocalOverlayHost.current
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard(onClick = { open.value = true }) { Text("姫路城へ行く"); Text("10:30 入城口に集合") }
                if (there.value) LiquidGlassCard {
                    androidx.compose.foundation.layout.Row {
                        Text("たこ焼き 1,200円", Modifier.weight(1f))
                        com.example.core.uikit.ExpressiveGlassIconButton({ there.value = false }, bursts = com.example.core.uikit.Bursts.CARD) { Text("消") }
                    }
                }
            }
            if (open.value) ExpressiveConfirmDialog(
                onDismissRequest = { open.value = false },
                title = { Text("姫路城へ行く") },
                text = { Text("くわしい予定") },
                confirmButton = { ExpressiveGradientButton("閉じる", { open.value = false }) }
            )
        }) {
            run(60)
            tap(80f, 50f)
            run(40, every = 3)
            assertTrue(open.value)
            run(30, every = 29)
            assertTrue(host!!.dismissTop())
            run(40, every = 4)
            assertFalse(open.value)
            tap(272f, 153f)
            run(48, every = 3)
            assertFalse(there.value)
        }
    }

    /** A card is carried under the finger and changes places on its way. */
    @Test
    fun cardIsCarriedToAnotherPlace() {
        val order = mutableStateOf(listOf("一", "二", "三", "四"))
        film("carry", 300, 330, {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(order.value.size, key = { order.value[it] }) { index ->
                    val name = order.value[index]
                    fun move(by: Int) { order.value = order.value.toMutableList().apply { removeAt(index); add(index + by, name) } }
                    val lift = com.example.core.uikit.rememberLiftedItem(index, order.value.size, { move(-1) }, { move(1) })
                    LiquidGlassCard(modifier = lift.above.then(lift.item)) {
                        Box(lift.handle.padding(6.dp)) { Text(name + "番目の予定") }
                    }
                }
            }
        }) {
            run(60, every = 59)
            touch(PointerEventType.Press, 60f, 45f)
            run(45) // held long enough to be lifted
            run(5)
            for (step in 1..36) {
                touch(PointerEventType.Move, 60f, 45f + step * 5f)
                run(1, every = if (step % 3 == 0) 1 else 0)
            }
            assertEquals("一", order.value[2])
            touch(PointerEventType.Release, 60f, 225f)
            run(30, every = 5)
        }
    }

    /** Pulled past its top, the screen lets a drop out of the bar, which tears off and turns while it refreshes. */
    @Test
    fun shellIsPulledToRefreshAndItsBarShrinks() {
        val dir = java.nio.file.Files.createTempDirectory("shell")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        film("shell", 411, 860, { com.example.ui.screens.MainShellScreen(controller, com.example.ui.state.PlannerWidthClass.COMPACT) }) {
            run(90, every = 89)
            touch(PointerEventType.Press, 200f, 300f)
            for (step in 1..30) {
                touch(PointerEventType.Move, 200f, 300f + step * 14f)
                run(1, every = if (step % 6 == 0) 1 else 0)
            }
            touch(PointerEventType.Release, 200f, 720f)
            run(30, every = 6)
            run(60)
            touch(PointerEventType.Press, 200f, 700f)
            for (step in 1..30) {
                touch(PointerEventType.Move, 200f, 700f - step * 14f)
                run(1, every = if (step % 10 == 0) 1 else 0)
            }
            touch(PointerEventType.Release, 200f, 280f)
            run(60, every = 12)
        }
    }

    /** On a phone "undo" and "redo" once squeezed the name of the trip out of the bar at the top. */
    @Test
    fun phoneHeaderKeepsTheNameOfTheTrip() {
        val dir = java.nio.file.Files.createTempDirectory("header")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        controller.setAppLanguage(AppLanguage.JA, false)
        controller.createTravelPlan("瀬戸内 家族旅行", "淡路島", "2泊3日", "", "", "", java.time.LocalDate.now().plusDays(12).toString(), "", "")
        listOf("09:00", "10:00").forEach { controller.addTimelineItem(1, it, "予定", "") }
        controller.undoTimeline()
        assertTrue(controller.canUndoTimeline.value && controller.canRedoTimeline.value)
        for (style in listOf("LIQUID", "ORIGINAL", "M3E")) {
            val scene = Stage(411, 860, Density(1f)) {
                FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, false, false, 1f, uiStyle = UiStyle.fromCode(style), appLanguage = AppLanguage.JA) {
                    com.example.ui.screens.MainShellScreen(controller, com.example.ui.state.PlannerWidthClass.COMPACT)
                }
            }
            try {
                for (frame in 0..60) scene.render(frame * 16_000_000L)
                fun all(node: androidx.compose.ui.semantics.SemanticsNode): List<androidx.compose.ui.semantics.SemanticsNode> = listOf(node) + node.children.flatMap(::all)
                val top = scene.semanticsOwners.flatMap { all(it.unmergedRootSemanticsNode) }.filter { it.boundsInRoot.height > 0f && it.boundsInRoot.bottom < 80f }
                fun text(part: String) = top.first { node ->
                    node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty().any { it.text.contains(part) }
                }.boundsInRoot
                assertTrue("$style: the name has room: ${text("瀬戸内")}", text("瀬戸内").width > 60f)
                assertTrue("$style: the days stay on one line: ${text("12")}", text("12").height < 26f)
            } finally {
                scene.close()
            }
        }
    }

    /** The name of the day in the plan lies on no card: at night it was black on a dark wallpaper. */
    @Test
    fun wordsOnTheWallpaperCanBeRead() {
        for (style in listOf("LIQUID", "ORIGINAL", "M3E")) for (dark in listOf(false, true)) {
            var ink = Color.Unspecified
            var behind = Color.Unspecified
            val scene = Stage(200, 200, Density(1f)) {
                FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, dark, false, 1f, uiStyle = UiStyle.fromCode(style), appLanguage = AppLanguage.JA) {
                    ink = androidx.compose.material3.LocalContentColor.current
                    behind = androidx.compose.material3.MaterialTheme.colorScheme.background
                }
            }
            try {
                scene.render(0).close()
                assertTrue("$style dark=$dark: $ink on $behind", contrastRatio(ink, behind) >= 7f)
            } finally {
                scene.close()
            }
        }
    }

    /** A window in the task bar stands still, whatever the look: nothing on it has moved seconds later. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun aWindowThatIsPutAwayStandsStill() {
        val controller = DesktopPlannerController(java.nio.file.Files.createTempDirectory("ftp_still").resolve("planner_state.json"))
        val busy = mutableListOf<String>()
        for (style in listOf("LIQUID", "ORIGINAL", "M3E")) {
            val stage = Stage(1200, 800, Density(1f)) {
                FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, false, false, 1f, uiStyle = UiStyle.fromCode(style), appLanguage = AppLanguage.JA) {
                    com.example.ui.screens.MainShellScreen(controller, com.example.ui.state.PlannerWidthClass.EXPANDED)
                }
            }
            try {
                var now = 0L
                fun run(frames: Int): ByteArray {
                    repeat(frames - 1) { now += 100_000_000L; stage.render(now).close() }
                    now += 100_000_000L
                    val image = stage.render(now)
                    return try { image.peekPixels()!!.buffer.bytes } finally { image.close() }
                }
                run(60)
                com.example.core.uikit.UiActivity.putAway = true
                run(60)
                val first = run(1)
                val away = (1..6).count {
                    val later = run(7)
                    // Where it moved, for whoever has to look for it.
                    val spots = later.indices.filter { later[it] != first[it] }.map { it / 4 }
                    if (spots.isNotEmpty()) println("STILL $style moved x ${spots.minOf { it % 1200 }}..${spots.maxOf { it % 1200 }}, y ${spots.min() / 1200}..${spots.max() / 1200}")
                    spots.isNotEmpty()
                }
                println("STILL $style: $away of 6 pictures differ while put away")
                if (away > 0) busy += "$style $away"
            } finally {
                com.example.core.uikit.UiActivity.putAway = false
                stage.close()
            }
        }
        assertEquals(emptyList<String>(), busy)
    }
}
