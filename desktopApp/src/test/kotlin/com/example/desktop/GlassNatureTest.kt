package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AuroraFlowBackground
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.uikit.BudgetBreakdownBar
import com.example.core.uikit.GlassSky
import com.example.core.uikit.LiquidGlassCard
import com.example.core.uikit.LocalGlassSky
import com.example.core.uikit.LocalFlowingLight
import com.example.core.uikit.LocalGlassLight
import com.example.core.uikit.slosh
import com.example.core.uikit.TabScreens
import com.example.core.uikit.TabWay
import com.example.core.uikit.UiActivity
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.domain.BudgetCategorySegment
import com.example.ui.features.InteractiveMapModal
import com.example.ui.screens.ItineraryScreen
import com.example.ui.screens.MainShellScreen
import com.example.ui.state.PlannerWidthClass
import com.example.ui.navigation.MainTab
import java.io.File
import java.nio.file.Files
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The glass of 27.0.0: light of the hour and the weather, water in the cards, cards that run together, and drops. */
class GlassNatureTest {
    private val out = File("build/ui-nature").apply { mkdirs() }

    private class Film(val stage: Stage) {
        // It is internal to the shared code, so its name on the JVM has an ending.
        private val touched = UiActivity::class.java.methods.first { it.name.startsWith("touched") }
        var now = 0L
        val shots = mutableListOf<Image>()

        /**
         * Weather rests once nobody has touched the screen for half a minute by the real clock:
         * a slow computer needs longer than that for these few pictures.
         */
        var somebodyIsHere = false
        fun run(frames: Int, every: Int = 0, millis: Long = 16) = repeat(frames) {
            if (somebodyIsHere) touched.invoke(UiActivity)
            now += millis * 1_000_000L
            val image = stage.render(now)
            if (every > 0 && it % every == 0) shots += image else image.close()
        }

        fun touch(type: PointerEventType, at: Offset) = stage.sendPointerEvent(type, at, now / 1_000_000, PointerType.Touch)

        fun drag(from: Offset, by: Offset, frames: Int, every: Int = 0) = repeat(frames) {
            touch(PointerEventType.Move, from + by * ((it + 1f) / frames))
            run(1, if (every > 0 && it % every == 0) 1 else 0)
        }

        fun all(): List<SemanticsNode> = stage.semanticsOwners.flatMap { owner ->
            fun under(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::under)
            under(owner.unmergedRootSemanticsNode)
        }

        fun placed(what: (SemanticsNode) -> Boolean): Rect? = all().firstOrNull(what)?.boundsInRoot
        fun word(words: String) = placed { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { words in it.text } }

        fun save(file: File) {
            val w = shots.first().width; val h = shots.first().height
            val columns = minOf(shots.size, 6)
            val sheet = Surface.makeRasterN32Premul(columns * w, (shots.size + columns - 1) / columns * h)
            shots.forEachIndexed { i, shot -> sheet.canvas.drawImage(shot, (i % columns * w).toFloat(), (i / columns * h).toFloat()) }
            file.writeBytes(sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }

    private fun film(name: String, wide: Int, high: Int, dark: Boolean = false, sky: GlassSky = GlassSky.NONE, content: @Composable () -> Unit, play: Film.() -> Unit) {
        val stage = Stage(wide, high, Density(1f)) {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO, isDark = dark, oledBlack = false, fontScale = 1f,
                uiStyle = UiStyle.fromCode("LIQUID"), appLanguage = AppLanguage.JA
            ) { CompositionLocalProvider(LocalGlassSky provides sky) { AuroraFlowBackground { content() } } }
        }
        try {
            val film = Film(stage)
            val result = runCatching { film.play() }
            if (film.shots.isNotEmpty()) film.save(File(out, "$name.png"))
            result.getOrThrow()
        } finally {
            stage.close()
        }
    }

    private fun Image.dots(): IntArray = Bitmap().also { it.allocN32Pixels(width, height); readPixels(it) }.let { b -> IntArray(width * height) { b.getColor(it % width, it / width) } }

    /** How many dots of two pictures differ clearly. */
    private fun changed(a: Image, b: Image, within: (Int, Int) -> Boolean = { _, _ -> true }): Int {
        val x = a.dots(); val y = b.dots()
        return x.indices.count { i -> within(i % a.width, i / a.width) && listOf(0, 8, 16).sumOf { s -> kotlin.math.abs((x[i] shr s and 255) - (y[i] shr s and 255)) } > 12 }
    }

    /** The box around all dots that differ clearly. */
    private fun where(a: Image, b: Image): Rect {
        val x = a.dots(); val y = b.dots()
        val at = x.indices.filter { i -> listOf(0, 8, 16).sumOf { s -> kotlin.math.abs((x[i] shr s and 255) - (y[i] shr s and 255)) } > 12 }
        if (at.isEmpty()) return Rect.Zero
        return Rect(at.minOf { it % a.width }.toFloat(), (at.min() / a.width).toFloat(), at.maxOf { it % a.width }.toFloat(), (at.max() / a.width).toFloat())
    }

    private fun planner(): DesktopPlannerController {
        val dir = Files.createTempDirectory("ftp_nature")
        return DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
    }

    @Test
    fun theLightFollowsTheHourAndTheWeather() {
        assertEquals("at noon light is white", 0f, GlassSky.of(12 * 60, 0).strength)
        val evening = GlassSky.of(18 * 60, 0)
        assertTrue("warm in the evening", evening.light.red > evening.light.blue + 0.2f)
        val night = GlassSky.of(23 * 60, 0)
        assertTrue("cool at night", night.light.blue > night.light.red + 0.1f)
        assertTrue("from the other side than in the morning", GlassSky.of(6 * 60, 0).angle < 20f && evening.angle > 70f)
        assertTrue(GlassSky.of(12 * 60, 61).rain && !GlassSky.of(12 * 60, 3).rain)
        assertTrue("snow and the ice of it", GlassSky.of(12 * 60, 73).let { it.snow && it.ice && !it.rain })
        assertTrue("a clear morning below zero", GlassSky.of(6 * 60, 0, -2.0).ice && !GlassSky.of(6 * 60, 0, 4.0).ice)
        assertTrue("fog", GlassSky.of(12 * 60, 45).fog && !GlassSky.of(12 * 60, 3).fog)
        assertTrue("stars come out in a clear night only", GlassSky.of(23 * 60, 0).stars == 1f && GlassSky.of(12 * 60, 0).stars == 0f && GlassSky.of(23 * 60, 3).stars == 0f)
        var last = GlassSky.of(0, null)
        for (minute in 10..1440 step 10) {
            val next = GlassSky.of(minute, null)
            assertTrue("no jump at $minute", kotlin.math.abs(next.strength - last.strength) < 0.16f && kotlin.math.abs(next.angle - last.angle) < 8f)
            last = next
        }
    }

    @Test
    fun theWholeScreenTakesUpTheLight() {
        val shots = mutableListOf<Image>()
        for (dark in listOf(false, true)) for ((minute, weather) in listOf(720 to 0, 380 to 0, 1070 to 0, 1380 to 0, 720 to 61, 720 to 3)) {
            film("sky_one", 330, 600, dark, GlassSky.of(minute, weather), {
                Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    LiquidGlassCard { Text("首里城へ行く"); Text("10:00 出発") }
                    LiquidGlassCard(glowAccent = true) { Text("雨のときは水族館") }
                }
            }) { run(70); run(1, 1); shots += this.shots.first() }
        }
        val w = 330; val h = 600
        val sheet = Surface.makeRasterN32Premul(w * 6, h * 2)
        shots.forEachIndexed { i, shot -> sheet.canvas.drawImage(shot, (i % 6 * w).toFloat(), (i / 6 * h).toFloat()) }
        File(out, "sky.png").writeBytes(sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
        for (row in 0..1) for (i in 1..5) assertTrue("light $row/$i shows", changed(shots[row * 6], shots[row * 6 + i]) > w * h / 6)
    }

    @Test
    fun waterInTheCardsSwaysAfterAScrollAndLiesStillAgain() = film("sway", 330, 560, content = {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(14) { LiquidGlassCard { Text("予定 ${it + 1}"); Text("水がゆれるカード"); Text("10:00"); Text("メモ") } }
        }
    }) {
        run(90)
        val from = Offset(165f, 430f)
        touch(PointerEventType.Press, from)
        drag(from, Offset(0f, -250f), 10, every = 3)
        touch(PointerEventType.Release, from + Offset(0f, -250f))
        run(60, every = 6)
        run(260)
        run(1, 1)
        val rest = shots.last()
        run(20)
        run(1, 1)
        assertEquals("still again", 0, changed(rest, shots.last()))
    }

    @Test
    fun aCardCarriedAwayPullsWaterBehindIt() {
        val controller = planner()
        controller.createTravelPlan("沖縄旅行", "那覇", "2日", "飛行機", "", "予約済み", "2027-05-01", "東京", "")
        listOf("09:00" to "朝市", "10:00" to "首里城", "13:00" to "海").forEach { (time, what) -> controller.addTimelineItem(1, time, what, "") }
        film("carry", 411, 1150, content = { ItineraryScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }) {
            run(120)
            val card = checkNotNull(word("首里城"))
            val handle = checkNotNull(placed { n -> n.boundsInRoot.center.y in card.top - 30f..card.bottom + 30f && n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { "つまんで" in it } }).center
            touch(PointerEventType.Press, handle)
            run(60)
            run(1, 1)
            val lifted = shots.last()
            drag(handle, Offset(0f, 14f), 10, every = 4)
            drag(handle + Offset(0f, 14f), Offset(0f, 30f), 20, every = 3)
            assertTrue("the water moves with it", changed(lifted, shots.last()) > 200)
            touch(PointerEventType.Release, handle + Offset(0f, 44f))
            run(48, every = 12)
        }
    }

    @Test
    fun aPressedCardWidensIntoItsScreenAndTheScreenGoesBackIntoIt() {
        val controller = planner()
        controller.createTravelPlan("沖縄旅行", "那覇", "2日", "飛行機", "", "予約済み", "2027-05-01", "東京", "")
        film("widen", 411, 1200, content = { MainShellScreen(controller, PlannerWidthClass.COMPACT) }) {
            run(150)
            run(1, 1)
            val before = shots.last()
            val button = checkNotNull(placed { it.config.getOrNull(SemanticsProperties.TestTag) == "progress_strip_ai_fix_btn" })
            val at = Offset(button.center.x, button.top + 10f)
            touch(PointerEventType.Press, at)
            run(6)
            touch(PointerEventType.Release, at)
            run(48, every = 4)
            assertTrue("the other screen is there", all().any { it.config.getOrNull(SemanticsProperties.TestTag) == "nav_tab_ai_concierge" && it.config.getOrNull(SemanticsProperties.Selected) == true })
            assertTrue(changed(before, shots.last()) > 100_000)
        }
    }

    /** As with the back gesture of the phone, which the desktop does not have. */
    @Test
    fun aScreenGoesBackIntoTheCardItCameFrom() {
        var tab by mutableStateOf(MainTab.HOME)
        var way = TabWay.CARD
        film("back", 380, 640, content = {
            TabScreens(tab, null, { way }) { shown ->
                if (shown == MainTab.HOME) LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(12) { LiquidGlassCard(onClick = { tab = MainTab.ITINERARY }) { Text("カード ${it + 1}"); Text("おすと広がる") } }
                } else Column(Modifier.fillMaxSize().padding(16.dp)) { LiquidGlassCard { Text("しおり"); Text("朝市・首里城・海") } }
            }
        }) {
            run(80)
            val from = Offset(190f, 500f)
            touch(PointerEventType.Press, from)
            drag(from, Offset(0f, -240f), 8)
            touch(PointerEventType.Release, from + Offset(0f, -240f))
            run(240)
            run(1, 1)
            val home = shots.last()
            val card = checkNotNull(word("カード 8"))
            touch(PointerEventType.Press, card.center)
            run(5)
            touch(PointerEventType.Release, card.center)
            run(60, every = 6)
            run(120)
            assertTrue("the next screen", word("朝市") != null)
            way = TabWay.BACK
            tab = MainTab.HOME
            run(60, every = 6)
            run(240)
            run(1, 1)
            val again = checkNotNull(word("カード 8"))
            assertEquals("home is where it was", card.top, again.top, 1f)
            assertTrue("and looks as before", changed(home, shots.last()) < 400)
        }
    }

    @Test
    fun rainRunsDownTheWindowBehindTheCards() {
        for (dark in listOf(false, true)) film(if (dark) "rain_dark" else "rain", 411, 860, dark, GlassSky.of(720, 63), {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(220.dp)) {
                LiquidGlassCard { Text("首里城へ行く"); Text("10:00 出発") }
                LiquidGlassCard(glowAccent = true) { Text("雨のときは水族館"); Text("傘を忘れずに") }
            }
        }) {
            somebodyIsHere = true
            run(60)
            run(1, 1)
            val before = shots.last()
            val words = checkNotNull(word("首里城"))
            run(75, every = 15)
            run(1, 1)
            assertTrue("drops have moved", changed(before, shots.last()) > 400)
            assertEquals("nothing is painted anew on a card", 0, changed(before, shots.last()) { x, y -> x.toFloat() in words.left..words.right && y.toFloat() in words.top..words.bottom })
        }
    }

    @Composable
    private fun TwoCards() = Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(220.dp)) {
        LiquidGlassCard { Text("首里城へ行く"); Text("10:00 出発") }
        LiquidGlassCard(glowAccent = true) { Text("雪のときは水族館"); Text("手袋を忘れずに") }
    }

    @Test
    fun snowFallsBehindTheCardsAndIceGrowsFromTheFrame() {
        for (dark in listOf(false, true)) film(if (dark) "snow_dark" else "snow", 411, 860, dark, GlassSky.of(if (dark) 1380 else 720, 73), { TwoCards() }) {
            somebodyIsHere = true
            // The picture of the ice is made beside the screen.
            repeat(20) { run(6); Thread.sleep(120) }
            run(1, 1)
            val before = shots.last()
            val words = checkNotNull(word("首里城"))
            run(60, every = 12)
            run(1, 1)
            assertTrue("flakes have moved", changed(before, shots.last()) > 400)
            assertEquals("nothing is painted anew on a card", 0, changed(before, shots.last()) { x, y -> x.toFloat() in words.left..words.right && y.toFloat() in words.top..words.bottom })
        }
    }

    @Test
    fun aFingerWipesTheFoggedWindowAndItFogsAgain() {
        for (dark in listOf(false, true)) film(if (dark) "fog_dark" else "fog", 411, 860, dark, GlassSky.of(if (dark) 1380 else 720, 45), { TwoCards() }) {
            run(60)
            run(1, 1)
            val fogged = shots.last()
            var at = Offset(60f, 180f)
            touch(PointerEventType.Press, at)
            for (to in listOf(Offset(340f, 215f), Offset(80f, 255f), Offset(330f, 295f))) {
                drag(at, to - at, 40)
                at = to
            }
            touch(PointerEventType.Release, at)
            run(1, 1)
            assertTrue("it is clear where the finger was", changed(fogged, shots.last()) > 12_000)
            // Nothing is asked of the time in between, so it goes by in fewer pictures.
            run(38, every = 19, millis = 64)
            run(270, millis = 64)
            run(1, 1)
            assertTrue("and has nearly closed again", changed(fogged, shots.last()) < 4_000)
            run(120, millis = 64)
            run(1, 1)
            // The rims of the cards may catch the light a little differently once nobody has touched them for long.
            assertEquals("and then lies still as before, not at ${where(fogged, shots.last())}", 0, changed(fogged, shots.last()) { _, y -> y in 110..300 })
            assertTrue("nor has the rest changed", changed(fogged, shots.last()) < 400)
        }
    }

    /** What the weather on the window costs beside a clear day, in milliseconds of this computer for each frame. */
    @Test
    fun theWeatherWeighsLittle() {
        val cost = listOf("clear" to 0, "rain" to 63, "snow" to 73, "fog" to 45, "night" to 0).associate { (name, code) ->
            var millis = 0.0
            film("weight_$name", 411, 860, name == "night", GlassSky.of(if (name == "night") 1380 else 720, code), { TwoCards() }) {
                repeat(10) { run(8); Thread.sleep(60) }
                val taken = (0 until 90).map { val from = System.nanoTime(); run(1); (System.nanoTime() - from) / 1e6 }
                millis = taken.sorted().drop(9).dropLast(18).average()
            }
            name to millis
        }
        println("WEIGHT " + cost.entries.joinToString { "${it.key} ${"%.1f".format(it.value)} ms" })
        File(out, "weight.txt").writeText(cost.toString())
    }

    @Test
    fun starsStandInAClearNight() {
        film("stars", 411, 860, true, GlassSky.of(1380, 0), { TwoCards() }) {
            run(60)
            run(1, 1)
            val clear = shots.last()
            film("stars_none", 411, 860, true, GlassSky.of(1380, 0).copy(stars = 0f), { TwoCards() }) { run(60); run(1, 1); assertTrue("stars show", changed(clear, shots.last()) > 150) }
        }
    }

    @Test
    fun aTiltSetsTheWaterAslantUntilItHasFoundItsLevel() {
        assertEquals(0f, slosh(45f, 45f))
        assertEquals("too little to see", 0f, slosh(46f, 45f))
        assertTrue(slosh(70f, 45f) > 0.8f && slosh(20f, 45f) < -0.8f)
        var light by mutableStateOf(45f)
        var water by mutableStateOf(45f)
        film("tilt", 330, 420, content = {
            CompositionLocalProvider(LocalGlassLight provides { light }, LocalFlowingLight provides { water }) {
                Column(Modifier.padding(16.dp)) { LiquidGlassCard { repeat(7) { Text("傾けると水が寄る") } } }
            }
        }) {
            run(80)
            run(1, 1)
            val level = shots.last()
            light = 72f
            run(4)
            run(1, 1)
            assertTrue("aslant", changed(level, shots.last()) > 1_500)
            light = 45f
            run(4)
            run(1, 1)
            assertEquals("level again", 0, changed(level, shots.last()))
        }
    }

    @Test
    fun whatWasSpentStandsAsWaterInGlasses() = film("levels", 380, 300, content = {
        Column(Modifier.padding(16.dp)) {
            LiquidGlassCard {
                BudgetBreakdownBar(
                    listOf(
                        BudgetCategorySegment("t", "交通費", 82_000, 0.46f, 0xFF3B82F6), BudgetCategorySegment("s", "宿泊費", 54_000, 0.30f, 0xFF8B5CF6),
                        BudgetCategorySegment("f", "食費", 30_000, 0.17f, 0xFFF59E0B), BudgetCategorySegment("o", "お土産", 12_400, 0.07f, 0xFFEC4899)
                    )
                )
            }
        }
    }) {
        run(140, every = 24)
        assertTrue(word("交通費") != null && word("¥82,000") != null && word("46%") != null)
        assertTrue("the water has risen", changed(shots.first(), shots.last()) > 3_000)
    }

    @Test
    fun placesLieOnTheMapAsDrops() {
        val controller = planner()
        controller.createTravelPlan("大阪", "", "2日", "", "", "予約済み", "2027-05-01", "", "")
        controller.addTimelineItem(1, "09:00", "朝市", "")
        controller.addTimelineItem(1, "11:00", "城", "")
        val here = controller.userLocation.value
        controller.uiState.value.timeline.forEachIndexed { i, it ->
            controller.updateTimelineItem(it.copy(latitude = here.latitude - 0.009 * (i + 1), longitude = here.longitude + 0.011 + 0.013 * i))
        }
        film("map", 411, 860, content = { InteractiveMapModal(controller, onDismiss = {}) }) {
            run(150, every = 25)
            assertTrue(shots.isNotEmpty())
        }
    }
}
