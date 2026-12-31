package com.example.desktop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.designsystem.contrastRatio
import com.example.core.i18n.AppLanguage
import com.example.core.platform.DesktopClock
import com.example.data.models.TravelBudget
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.screens.DesktopCommandSignal
import com.example.ui.screens.MainShellScreen
import com.example.ui.state.PlannerWidthClass
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.ZoneId
import org.jetbrains.skia.EncodedImageFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The whole app on the way: out by night bus, one night in Yokohama, back by Shinkansen. Pictures are in build/ui-trip. */
class YokohamaScreensTest {
    private val out = File("build/ui-trip").apply { mkdirs() }

    @After
    fun theRealTimeAgain() {
        DesktopClock.millis = System::currentTimeMillis
    }

    private fun at(moment: String) = LocalDateTime.parse(moment).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** The app opened at [moment]; its time goes on with the frames. */
    /** Who holds the phone: how wide it is, how large the letters are set in the phone's settings, and the language. */
    private class Reader(
        val wide: Int = 411, val letters: Float = 1f, val language: AppLanguage = AppLanguage.JA,
        // Fine pictures for whoever looks at them; what the tests ask for is the same in coarse ones, and four times as fast.
        val dots: Float = if (System.getenv("FTP_LOOK") == "1") 2f else 1f
    )

    private inner class App(moment: String, controller: DesktopPlannerController, style: String, tab: MainTab, high: Int, dark: Boolean, modal: ModalFeature? = null, reader: Reader = Reader()) {
        private val opened = at(moment)
        private var now = 0L

        init {
            DesktopClock.millis = { opened + now / 1_000_000 }
        }

        val stage = Stage((reader.wide * reader.dots).toInt(), (high * reader.dots).toInt(), Density(reader.dots, reader.letters)) {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO, isDark = dark, oledBlack = false, fontScale = 1f,
                uiStyle = UiStyle.fromCode(style), appLanguage = reader.language
            ) { MainShellScreen(controller, PlannerWidthClass.COMPACT, desktopSignal = if (modal == null) DesktopCommandSignal() else DesktopCommandSignal(1, targetModal = modal), startTab = tab) }
        }

        fun wait(frames: Int = 10, millis: Long = 200) = repeat(frames) { now += millis * 1_000_000; stage.render(now).close() }

        fun all(): List<SemanticsNode> = stage.semanticsOwners.flatMap { owner ->
            fun under(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::under)
            under(owner.unmergedRootSemanticsNode)
        }

        fun says(text: String) = all().any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { text in it.text } }
        fun has(tag: String) = all().any { it.config.getOrNull(SemanticsProperties.TestTag) == tag }

        fun tap(words: String) {
            fun within(it: SemanticsNode): List<SemanticsNode> = listOf(it) + it.children.flatMap(::within)
            fun button(at: SemanticsNode): SemanticsNode? = within(at).firstOrNull { it.config.getOrNull(SemanticsActions.OnClick) != null }
                ?: generateSequence(at) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick) != null }
            val there = all().filter { n ->
                n.config.getOrNull(SemanticsProperties.TestTag) == words || n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == words }
            }
            check(there.isNotEmpty()) { "no $words" }
            // The lens over what is chosen shows its words once more, and those are no button.
            checkNotNull(there.asReversed().firstNotNullOfOrNull(::button)) { "$words cannot be tapped" }.config[SemanticsActions.OnClick].action!!.invoke()
            wait()
        }

        fun shot(): org.jetbrains.skia.Image {
            now += 200_000_000L
            return stage.render(now)
        }

        fun picture(name: String) {
            now += 200_000_000L
            val image = stage.render(now)
            File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            image.close()
        }
    }

    private fun open(
        moment: String, controller: DesktopPlannerController, style: String = "LIQUID", tab: MainTab = MainTab.HOME,
        high: Int = 1300, dark: Boolean = false, modal: ModalFeature? = null, reader: Reader = Reader(), then: App.() -> Unit
    ) = App(moment, controller, style, tab, high, dark, modal, reader).run {
        try {
            wait(5, 400)
            then()
        } finally {
            stage.close()
        }
    }

    private fun trip(): DesktopPlannerController {
        // What the app names by itself is in the language of the computer.
        java.util.Locale.setDefault(java.util.Locale.JAPAN)
        DesktopClock.millis = { at("2027-07-01T20:00") }
        val dir = Files.createTempDirectory("ftp_trip")
        return DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json"))).apply {
            createTravelPlan("横浜 花博", "横浜", "1泊2日", "夜行バス・新幹線", "みなとみらいのホテル", "予約済み", "2027-08-06", "大阪", "")
            addMember("パパ", "パパ", "avatar_fox", "#3B82F6")
            addMember("ママ", "ママ", "avatar_bear", "#EC4899")
            addMember("こども", "子", "avatar_rabbit", "#22C55E")
            listOf(
                Triple(1, "22:30", "夜行バス 大阪駅発"), Triple(2, "06:40", "横浜駅に到着・朝ごはん"), Triple(2, "09:30", "GREEN×EXPO 2027"),
                Triple(2, "18:00", "ホテルにチェックイン"), Triple(3, "10:00", "カップヌードルミュージアム"), Triple(3, "17:30", "新幹線 新横浜発"),
                Triple(3, "19:45", "新大阪に到着")
            ).forEach { (day, time, name) -> addTimelineItem(day, time, name, "") }
            uiState.value.timeline.single { "EXPO" in it.activity }.let { updateTimelineItem(it.copy(rainPlan = "三菱みなとみらい技術館")) }
            uiState.value.timeline.single { "ホテル" in it.activity }.let { updateTimelineItem(it.copy(bookingNo = "YK-2027", checkIn = "15:00")) }
            listOf("切符はパパ", "薬はママ", "アイマスク", "帽子").forEach(::addChecklistItem)
            updateBudget(TravelBudget(travelId = uiState.value.activePlan!!.id, transportCost = 60_000, accommodationCost = 30_000, foodCost = 20_000, otherCost = 10_000))
            addExpense("夜行バス", 21_000, "パパ", "全員", "交通")
        }
    }

    @Test
    fun theHomeScreenFromTheEveningBeforeUntilTheDayAfter() {
        val controller = trip()
        listOf(
            Triple("1_day_before", "2027-08-05T21:00", "1日"), Triple("2_before_the_bus", "2027-08-06T21:40", "夜行バス 大阪駅発"),
            Triple("3_on_the_bus", "2027-08-07T02:10", "夜行バス 大阪駅発"), Triple("4_morning", "2027-08-07T07:00", "横浜駅に到着・朝ごはん"),
            Triple("5_expo", "2027-08-07T13:00", "GREEN×EXPO 2027"), Triple("6_hotel", "2027-08-07T21:30", "ホテルにチェックイン"),
            Triple("7_second_day", "2027-08-08T08:20", "カップヌードルミュージアム"), Triple("8_train_home", "2027-08-08T17:10", "新幹線 新横浜発"),
            Triple("9_home_again", "2027-08-08T21:30", "横浜 花博"), Triple("10_day_after", "2027-08-09T10:00", "横浜 花博")
        ).forEach { (name, moment, words) ->
            open(moment, controller, dark = name.startsWith("3") || name.startsWith("6")) {
                picture(name)
                assertTrue("$name: $words", says(words))
            }
        }
    }

    @Test
    fun aDayInYokohamaByFinger() {
        val controller = trip()
        // The screen left open: the bus arrives without anyone touching it.
        open("2027-08-07T06:38", controller) {
            wait(frames = 75, millis = 2_000)
            picture("arrives")
            assertTrue(says("横浜駅に到着・朝ごはん"))
        }
        open("2027-08-07T09:40", controller, tab = MainTab.ITINERARY, high = 1500) { picture("itinerary_day2") }
        open("2027-08-07T18:20", controller, tab = MainTab.WALLET_LOG, high = 1500) { picture("wallet_day2") }
        open("2027-08-07T12:20", controller, tab = MainTab.FOOD_GOODS, high = 1500) { picture("food_day2") }
        open("2027-08-07T12:20", controller, tab = MainTab.CARE, high = 1500) { picture("care_day2") }
        assertEquals(7, controller.uiState.value.timeline.size)
    }

    /** Nothing about the trip has changed since the evening before; only the time has. */
    @Test
    fun theDriversScreenNamesTheNextStopOfTheMoment() {
        val controller = trip()
        listOf("2027-08-07T12:20" to "18:00 ホテルにチェックイン", "2027-08-08T08:20" to "10:00 カップヌードルミュージアム").forEach { (moment, next) ->
            open(moment, controller, modal = ModalFeature.DriverHud) {
                assertTrue(next, says(next))
                assertTrue("no hours to go are made up while nobody knows where the car is", says("--") && !says("km)"))
                assertTrue("the bus of the evening before is over", !says("22:30 夜行バス 大阪駅発"))
            }
        }
    }

    private fun words(node: SemanticsNode): String? =
        node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } ?: node.children.firstNotNullOfOrNull(::words)

    /** Every screen and every window in Japanese: what is cut off and what is still English is listed in build/ui-trip/words.txt. */
    @Test
    fun everyWordOnTheTabs() = lookThrough("words", listOf("LIQUID", "M3E+ORIGINAL"), Reader(), windows = false)

    @Test
    fun everyWordInTheWindows() = lookThrough("words", listOf("LIQUID", "M3E+ORIGINAL"), Reader(), windows = true)

    // A narrow phone whose owner has set large letters.
    @Test
    fun everyLargeWordOnTheTabs() = lookThrough("large", listOf("LIQUID"), Reader(wide = 360, letters = 1.3f), windows = false)

    @Test
    fun everyLargeWordInTheWindows() = lookThrough("large", listOf("LIQUID"), Reader(wide = 360, letters = 1.3f), windows = true)

    @Test
    fun everyEnglishWordOnTheTabs() = lookThrough("english", listOf("LIQUID"), Reader(language = AppLanguage.EN), windows = false)

    @Test
    fun everyEnglishWordInTheWindows() = lookThrough("english", listOf("LIQUID"), Reader(language = AppLanguage.EN), windows = true)

    /** The hardest case, always: large letters on a narrow phone, every tab and every window. Nothing may be cut off. */
    @Test
    fun nothingIsCutOffInLargeLetters() {
        val reader = Reader(wide = 360, letters = 1.3f)
        val cut = (everyWord("quick", listOf("LIQUID"), reader, windows = false, parts = false) + everyWord("quick", listOf("LIQUID"), reader, windows = true))
            .filter { listOf("CUT", "NARROW", "BROKEN", "OUT").any(it::startsWith) }
        assertEquals(emptyList<String>(), cut)
    }

    /** Reads everything twice over in all languages: half an hour and more. Set FTP_LOOK=1 after changing texts or layouts; the lists are in build/ui-trip. */
    private fun lookThrough(name: String, styles: List<String>, reader: Reader, windows: Boolean) {
        org.junit.Assume.assumeTrue("set FTP_LOOK=1 to read every word", System.getenv("FTP_LOOK") == "1")
        everyWord(name, styles, reader, windows)
    }

    @Test
    fun wordsStandOutInTheLight() = standOut(dark = false)

    @Test
    fun wordsStandOutAtNight() = standOut(dark = true)

    /** Measures in the pictures themselves how much every word stands out from what is behind it, on every tab and in every window. */
    private fun standOut(dark: Boolean) {
        val controller = trip()
        val faint = sortedSetOf<String>()
        val met = HashSet<String>()
        fun App.measure(where: String) {
            val image = shot()
            val dots = org.jetbrains.skia.Bitmap().apply { allocN32Pixels(image.width, image.height) }.also { image.readPixels(it) }
            all().forEach { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
                if (text.isBlank() || generateSequence(node) { it.parent }.any { it.config.getOrNull(SemanticsProperties.Disabled) != null }) return@forEach
                val lines = ArrayList<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(lines)
                val ink = (lines.firstOrNull() ?: return@forEach).layoutInput.style.color.takeIf { it.isSpecified } ?: Color.Black
                val box = node.boundsInWindow
                val left = box.left.toInt().coerceAtLeast(0); val right = box.right.toInt().coerceAtMost(image.width)
                val top = box.top.toInt().coerceAtLeast(0); val bottom = box.bottom.toInt().coerceAtMost(image.height)
                if (right - left < 6 || bottom - top < 6) return@forEach
                // In four parts, as a word can reach from a light patch to a dark one. What is behind it is at one
                // end of the light in a part, the ink at the other; the middle can be either, as bold kanji fill more than half.
                val worst = (0 until 4).minOf { part ->
                    val from = left + (right - left) * part / 4; val to = left + (right - left) * (part + 1) / 4
                    val seen = (from until to).flatMap { x -> (top until bottom).map { y -> Color(dots.getColor(x, y)) } }.sortedBy { it.luminance() }
                    listOf(seen[seen.size / 8], seen[seen.size * 7 / 8]).maxOf { behind -> contrastRatio(ink.compositeOver(behind), behind) }
                }
                if (worst < 3f && met.add("$text $ink")) faint += "${"%.1f".format(worst)} $where: $text (${"#%08X".format(ink.toArgb())})"
            }
            image.close()
        }
        for (style in listOf("LIQUID", "M3E", "ORIGINAL", "M3E+LIQUID")) {
            for (tab in MainTab.entries) open("2027-08-07T12:20", controller, style, tab, high = 4000, dark = dark) {
                measure("$style $tab"); picture("look_${if (dark) "dark" else "light"}_${style.replace('+', '-')}_tab_$tab")
            }
            for ((i, window) in WINDOWS.withIndex()) open("2027-08-07T12:20", controller, style, high = 1400, dark = dark, modal = window) {
                measure("$style $window"); picture("look_${if (dark) "dark" else "light"}_${style.replace('+', '-')}_window_$i")
            }
        }
        faint.forEach { println("FAINT ${if (dark) "dark" else "light"} $it") }
    }

    private fun everyWord(name: String, styles: List<String>, reader: Reader, windows: Boolean, parts: Boolean = true): Set<String> {
        val controller = trip()
        val english = reader.language == AppLanguage.EN
        if (english) java.util.Locale.setDefault(java.util.Locale.US)
        val found = sortedSetOf<String>()
        // What stands on every screen, like the bar at the top, is listed where it is met first.
        val met = HashSet<String>()
        fun note(what: String, where: String, text: String) { if (met.add("$what $text")) found += "$what $where: $text" }
        fun App.note(where: String) = all().forEach { node ->
            // A switch that a long text pushes over the edge of its card.
            if (node.config.getOrNull(SemanticsProperties.ToggleableState) != null && node.boundsInRoot.let { it.height > 1f && it.width < node.size.width - 1 }) note("OUT", where, words(node) ?: node.config.getOrNull(SemanticsProperties.TestTag) ?: "a switch")
            val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
            val lines = ArrayList<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(lines)
            if (lines.any { it.multiParagraph.didExceedMaxLines || (0 until it.lineCount).any(it::isLineEllipsized) }) note("CUT", where, text)
            // A word that has no room stands in a column of single letters.
            if (lines.any { it.lineCount >= 4 && text.length <= it.lineCount * 3 }) note("NARROW", where, text)
            // "¥2,6" and "00" are no price, and a button with one letter on a line of its own looks broken.
            val breaks = lines.flatMap { l -> (0 until l.lineCount - 1).map { l.getLineEnd(it) } }.filter { it in 1 until text.length }
            if (breaks.any { text[it].isDigit() && (text[it - 1].isDigit() || text[it - 1] in ",.¥") }) note("BROKEN", where, text)
            else if (text.length in 3..9 && breaks.any { it == text.length - 1 }) note("ORPHAN", where, text)
            if (english) {
                if (text.any { it in '\u3040'..'\u9fff' }) note("JAPANESE", where, text)
            } else if (Regex("[A-Za-z]{3,} [A-Za-z]{2,}").containsMatchIn(text) && text.none { it in '\u3040'..'\u9fff' }) note("ENGLISH", where, text)
        }
        for (style in styles) {
            if (!windows) for (tab in MainTab.entries) open("2027-08-07T12:20", controller, style, tab, high = 5000, reader = reader) {
                note("$style $tab")
                val names = all().filter { it.config.getOrNull(SemanticsProperties.Selected) != null && it.boundsInRoot.top < 600 && it.config.getOrNull(SemanticsActions.OnClick) != null && it.boundsInRoot.height < 160 }
                    .mapNotNull(::words)
                if (parts) for (part in names.distinct()) runCatching { tap(part); wait(6); note("$style $tab/$part"); if (style == "LIQUID") picture("${name}_part_${tab}_${names.indexOf(part)}") }
                    .onFailure { found += "TAP $style $tab/$part: $it" }
            }
            if (windows) for ((i, window) in WINDOWS.withIndex()) open("2027-08-07T12:20", controller, style, high = 1400, modal = window, reader = reader) {
                note("$style $window")
                if (style == "LIQUID") picture("${name}_window_$i")
            }
        }
        File(out, "$name-${if (windows) "windows" else "tabs"}.txt").writeText(found.joinToString("\n"))
        return found
    }

    private companion object {
        val WINDOWS = listOf(
            ModalFeature.InteractiveMap, ModalFeature.TaxiDispatch, ModalFeature.CrowdGuardian, ModalFeature.VrPanorama, ModalFeature.DriverHud, ModalFeature.TelemetryAstronomy,
            ModalFeature.WikipediaAudioGuide, ModalFeature.BluetoothAndShare, ModalFeature.MiniGamesHub, ModalFeature.FeatureCatalog, ModalFeature.ThemeSettings, ModalFeature.RoomManager,
            ModalFeature.TodayMode, ModalFeature.DelayDay, ModalFeature.TripRecap, ModalFeature.Bookings, ModalFeature.DeviceCheck, ModalFeature.EarlierTrip, ModalFeature.CommandPalette,
            ModalFeature.ShioriStudio(), ModalFeature.TripEditor(false), ModalFeature.TripEditor(true)
        )
    }
}
