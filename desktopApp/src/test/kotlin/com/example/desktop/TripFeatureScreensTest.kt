package com.example.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AuroraFlowBackground
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.catalog.TripTool
import com.example.ui.navigation.MainTab
import com.example.ui.screens.AiConciergeScreen
import com.example.ui.screens.CollabAndToolsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.data.models.TimelineItem
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.domain.TripDay
import com.example.core.uikit.LiquidGlassCard
import com.example.service.AppUpdateUiState
import com.example.service.GitHubReleaseInfo
import com.example.ui.features.AppUpdateSteps
import com.example.ui.features.BookingsModal
import com.example.ui.features.EarlierTripModal
import com.example.ui.features.GlobalCommandPaletteModal
import com.example.ui.features.DeviceCheck
import com.example.ui.features.DeviceCheckModal
import com.example.ui.features.InteractiveMapModal
import com.example.ui.features.MiniGamesHubModal
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.ui.features.TripWeatherStrip
import com.example.domain.DayForecast
import com.example.domain.TripForecast
import com.example.ui.features.TodayModeModal
import com.example.ui.features.TripCalendarDialog
import com.example.ui.features.TripEditorModal
import com.example.ui.screens.CareAndSafetyScreen
import com.example.ui.screens.FoodAndShoppingScreen
import com.example.ui.screens.WalletAndMemoriesScreen
import com.example.ui.screens.ItineraryScreen
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The screens of 26.0.0, used the way a finger would. Their pictures are in build/ui-features. */
class TripFeatureScreensTest {
    private val out = File("build/ui-features").apply { mkdirs() }

    private class Screen(val stage: Stage) {
        var now = 0L
        fun wait(frames: Int = 8) = repeat(frames) { now += 200_000_000L; stage.render(now).close() }

        fun all(): List<SemanticsNode> = stage.semanticsOwners.flatMap { owner ->
            fun under(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::under)
            under(owner.unmergedRootSemanticsNode)
        }

        fun tagged(tag: String) = checkNotNull(all().firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == tag }) { "no $tag" }
        fun has(tag: String) = all().any { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
        fun says(text: String) = all().any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { text in it.text } }

        private fun within(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::within)

        /** Scrolls until [tag] is there. */
        fun bring(tag: String) = repeat(30) { if (!has(tag)) scroll(500f) }

        fun tap(tag: String) {
            bring(tag)
            var node: SemanticsNode? = tagged(tag)
            val inside = within(node!!).firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.OnClick) }
            while (inside == null && node != null && node.config.getOrNull(SemanticsActions.OnClick) == null) node = node.parent
            checkNotNull(inside ?: node?.config?.getOrNull(SemanticsActions.OnClick)) { "$tag cannot be tapped" }.action!!.invoke()
            wait()
        }

        fun tapWords(words: String) {
            fun with(fits: (String) -> Boolean) = all().firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { fits(it.text) } }
            // The very words first, then a longer text they are part of.
            var node: SemanticsNode? = checkNotNull(with { it == words } ?: with { words in it }) { "no $words" }
            while (node != null && node.config.getOrNull(SemanticsActions.OnClick) == null) node = node.parent
            checkNotNull(node) { "$words cannot be tapped" }.config[SemanticsActions.OnClick].action!!.invoke()
            wait()
        }

        fun scroll(by: Float) {
            all().mapNotNull { it.config.getOrNull(SemanticsActions.ScrollBy) }.forEach { it.action?.invoke(0f, by) }
            wait()
        }

        /** Presses Enter in the field [tag]. */
        fun enter(tag: String, shift: Boolean = false) {
            checkNotNull(within(tagged(tag)).firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.RequestFocus) }) { "$tag takes no focus" }.action!!.invoke()
            wait(2)
            stage.press(Key.Enter, shift)
            wait(2)
        }

        fun written(tag: String) = within(tagged(tag)).firstNotNullOf { it.config.getOrNull(SemanticsProperties.EditableText) }.text

        fun type(tag: String, text: String) {
            checkNotNull(within(tagged(tag)).firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.SetText) }).action!!.invoke(AnnotatedString(text))
            wait(2)
        }
    }

    private fun on(style: String, high: Int = 860, content: @Composable () -> Unit): Screen = Screen(
        Stage(411 * 2, high * 2, Density(2f)) {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO, isDark = false, oledBlack = false, fontScale = 1f,
                uiStyle = UiStyle.fromCode(style), appLanguage = AppLanguage.JA
            ) { AuroraFlowBackground { content() } }
        }
    ).also { it.wait() }

    private fun Screen.picture(name: String) {
        now += 200_000_000L
        val image = stage.render(now)
        File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        image.close()
    }

    private fun planner(): DesktopPlannerController {
        val dir = Files.createTempDirectory("ftp_features")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        controller.createTravelPlan("沖縄旅行", "那覇", "2泊3日", "飛行機", "", "予約済み", LocalDate.now().toString(), "東京駅", "")
        controller.addTimelineItem(1, "10:00", "ビーチ", "水着を持つ")
        controller.addTimelineItem(1, "13:00", "昼食", "")
        return controller
    }

    @Test
    fun aMailBecomesABooking() {
        val controller = planner()
        val date = LocalDate.now().plusDays(1)
        val screen = on("M3E+ORIGINAL") { BookingsModal(controller) {} }
        screen.picture("bookings_empty")
        screen.tap("booking_paste")
        screen.type("booking_mail", "件名：ご予約の確認\n宿泊施設名：海辺のホテル\n予約番号：RY12345\nチェックイン：${date.year}年${date.monthValue}月${date.dayOfMonth}日 15:00")
        screen.tap("booking_read")
        screen.picture("bookings_edit")
        screen.tap("booking_save")
        val stop = controller.uiState.value.timeline.single { it.activity == "海辺のホテル" }
        assertEquals(listOf(2, "15:00", "RY12345", "15:00"), listOf(stop.day, stop.time, stop.bookingNo, stop.checkIn))
        controller.saveBooking(stop.copy(ticketCode = "QR_CODE:https://example.com/ticket/RY12345"))
        screen.wait()
        assertTrue(screen.says("RY12345") && screen.has("booking_code"))
        screen.picture("bookings_list")
        screen.stage.close()
    }

    @Test
    fun todayShowsTheBookingAndThePlanForRain() {
        val controller = planner()
        val beach = controller.uiState.value.timeline.single { it.activity == "ビーチ" }
        controller.updateTimelineItem(beach.copy(rainPlan = "水族館", bookingNo = "B-77", ticketCode = "QR_CODE:B-77"))
        listOf("ORIGINAL", "LIQUID").forEach { style ->
            val screen = on(style, 1100) {
                val state = controller.uiState.value
                TodayModeModal(controller, TripDay.status(state.activePlan, state.timeline, 9 * 60)!!, onDelay = {}) {}
            }
            assertTrue(screen.has("today_booking") && screen.says("B-77"))
            screen.picture("today_$style")
            screen.stage.close()
        }
        controller.swapForRain(controller.uiState.value.timeline.filter { it.rainPlan.isNotEmpty() })
        assertEquals(listOf("水族館", "昼食"), controller.uiState.value.timeline.sortedBy { it.time }.map(TimelineItem::activity))
        controller.undoTimeline()
        assertTrue(controller.uiState.value.timeline.any { it.activity == "ビーチ" })
        val list = on("M3E+ORIGINAL", 1200) { ItineraryScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        list.picture("itinerary")
        list.tap("timeline_rain_${beach.id}")
        assertTrue(controller.uiState.value.timeline.any { it.activity == "水族館" })
        list.stage.close()
    }

    @Test
    fun theDeviceCheckGoesThroughItsStepsAndSumsThemUp() {
        listOf("LIQUID", "M3E").forEach { style ->
            DeviceCheck.answers.clear()
            val screen = on(style, 1300) { DeviceCheckModal {} }
            assertTrue("no home screen on a computer", !screen.has("check_widget"))
            screen.tap("check_code_run")
            assertTrue(screen.has("check_code") && !screen.has("check_code_run"))
            screen.tap("check_code_yes")
            screen.tap("check_voice_no")
            assertTrue(screen.says("2件まで確かめました"))
            DeviceCheck.answers[DeviceCheck.Step.SMOOTH] = true
            screen.wait()
            assertTrue(screen.says("うまくいかないものが1件あります"))
            screen.picture("device_check_$style")
            val report = DeviceCheck.report("Test 1")
            assertTrue(report, "音声：うまくいかない" in report && "QRコード：よい" in report && "Test 1" in report)
            screen.stage.close()
        }
        DeviceCheck.answers.clear()
    }

    @Test
    fun theDeviceUpdatesItselfFromTheHomeScreen() {
        val controller = planner()
        val notes = "- 雪の日は、ガラスの向こうに雪が降ります\n- 写真を大きく見られます\n- 日付をカレンダーで選べます\n- 笛が止めるまで鳴ります"
        val release = GitHubReleaseInfo("v99.0.0", "99.0.0", "", notes, "https://example.com", "", "https://example.com/a.apk", "a.apk", 17_718_853, null)
        val states = listOf(
            AppUpdateUiState.UpdateAvailable("28.1.0", release) to "更新する",
            AppUpdateUiState.Downloading(release, 0.43f, 7_600_000) to "43%（全部で16.8MB）",
            AppUpdateUiState.Verifying(release) to "本物か",
            AppUpdateUiState.InstallingViaShizuku(release) to "入れ替えます",
            AppUpdateUiState.AskingToInstall(release) to "確認の画面で",
            AppUpdateUiState.Error("timeout", release) to "ブラウザで受け取る",
            AppUpdateUiState.Installed(release, "") to "99.0.0 になりました"
        )
        listOf("M3E", "LIQUID").forEach { style ->
            val screen = on(style, 1500) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    states.forEach { (state, _) -> LiquidGlassCard(cornerRadius = 26.dp) { AppUpdateSteps(state, controller) } }
                }
            }
            states.forEach { (_, words) -> assertTrue("$style: $words", screen.says(words)) }
            assertFalse(screen.says("笛が止める"))
            screen.tap("app_update_more")
            assertTrue(screen.says("笛が止める"))
            screen.picture("update_$style")
            screen.stage.close()
        }
        val here = Files.createTempDirectory("ftp_update")
        val setup = on("LIQUID", 500) { DesktopUpdateScreen(here.resolve("none"), here, onExit = {}, waitMs = 0) {} }
        repeat(20) { Thread.sleep(50); setup.wait(1) }
        assertTrue(setup.says("もう一度試す") || setup.says("Try again"))
        setup.picture("update_window")
        setup.stage.close()
    }

    @Test
    fun theDeviceShowsThePhoneTheWayIn() {
        val controller = planner()
        listOf("M3E", "LIQUID").forEach { style ->
            val screen = on(style, 900) { DesktopSignInDialog(controller, isBusy = false, authError = null, onDismiss = {}) }
            assertTrue(screen.says("スマホで") && screen.says("メールで"))
            screen.picture("sign_in_phone_$style")
            screen.stage.close()
        }
    }

    @Test
    fun theDeviceSaysHowToGetTheAiReady() {
        val controller = planner()
        listOf("M3E", "LIQUID").forEach { style ->
            val screen = on(style, 1000) { AiConciergeScreen(bottomPadding = 0.dp, controller = controller) }
            assertTrue(screen.has("ai_key_card") && screen.says("パソコンでAIを使う準備"))
            screen.type("ai_key_field", "AIza1234")
            screen.picture("ai_key_$style")
            screen.stage.close()
        }
    }

    @Test
    fun theDeviceTakesEnterForTheButtonBesideAField() {
        val controller = planner()
        listOf("M3E", "LIQUID").forEach { style ->
            var opened: MainTab? = null
            var screen = on(style) { GlobalCommandPaletteModal(controller, { opened = it }, {}, {}) }
            screen.type("command_palette_search_input", "割り勘")
            screen.enter("command_palette_search_input")
            assertEquals(MainTab.WALLET_LOG, opened)
            screen.stage.close()

            screen = on(style, 1000) { AiConciergeScreen(bottomPadding = 0.dp, controller = controller) }
            screen.bring("ai_prompt_input")
            screen.type("ai_prompt_input", "雨の日の案 $style")
            screen.enter("ai_prompt_input", shift = true)
            assertFalse(controller.aiMessages.value.any { it.isUser && style in it.text })
            assertTrue("no new line", '\n' in screen.written("ai_prompt_input"))
            screen.type("ai_prompt_input", "雨の日の案 $style")
            screen.enter("ai_prompt_input")
            assertTrue(controller.aiMessages.value.any { it.isUser && it.text == "雨の日の案 $style" })
            // The answer has come into view meanwhile.
            screen.wait()
            repeat(30) { if (!screen.has("ai_prompt_input")) screen.scroll(-500f) }
            screen.bring("ai_prompt_input")
            assertEquals("", screen.written("ai_prompt_input"))
            screen.stage.close()
            repeat(100) { if (controller.isAiThinking.value) Thread.sleep(100) }
        }
    }

    @Test
    fun theDaysOfATripAreChosenOnACalendar() {
        listOf("LIQUID", "M3E+ORIGINAL").forEach { style ->
            var picked: Pair<String, Int>? = null
            val screen = on(style) { TripCalendarDialog("2027-05-29", "2泊3日", { iso, days -> picked = iso to days }) {} }
            assertTrue(screen.says("5月29日(土) 〜 5月31日(月)") && screen.says("2泊3日"))
            screen.picture("calendar_$style")
            screen.tap("calendar_2027-05-30")
            assertTrue(screen.says("帰る日を押してください"))
            // A finger drawn to the left turns the page.
            val row = screen.tagged("calendar_2027-05-12").boundsInRoot.center
            fun touch(type: PointerEventType, x: Float) = screen.stage.sendPointerEvent(type, Offset(x, row.y), screen.now / 1_000_000, PointerType.Touch).also { screen.wait(1) }
            touch(PointerEventType.Press, row.x)
            (1..10).forEach { touch(PointerEventType.Move, row.x - it * 30f) }
            touch(PointerEventType.Release, row.x - 300f)
            assertTrue(screen.says("2027年6月"))
            screen.tap("calendar_2027-06-02")
            screen.picture("calendar_next_$style")
            screen.tap("calendar_done")
            assertEquals("2027-05-30" to 4, picked)
            screen.stage.close()
        }
        val controller = planner()
        val form = on("LIQUID", 1100) { TripEditorModal(controller, isEditExisting = true, onFromEarlierTrip = {}) {} }
        form.type("trip_start", "2027/5/2")
        assertTrue(form.says("5月2日(日)"))
        form.picture("trip_form")
        form.stage.close()
        controller.updateTravelPlan(controller.uiState.value.activePlan!!.copy(startDateString = "2027/5/2"))
        assertEquals("2027-05-02" to "2027", controller.uiState.value.activePlan!!.let { it.startDateString to it.year })
    }

    @Test
    fun aSeatInAnyRowIsKeptAndShownOnTheDay() {
        val controller = planner()
        val screen = on("LIQUID", 1300) { ItineraryScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        screen.tapWords("新幹線")
        screen.tapWords("14号車")
        screen.tap("seat_rows_3")
        screen.tap("seat_18E")
        screen.tapWords("8号車")
        assertTrue("two and two in first class", screen.has("seat_16D") && !screen.has("seat_16E"))
        val seats = com.example.service.web.ShinkansenSeatCodec.parseSeats(controller.uiState.value.activePlan!!.routeJson)
        assertEquals(listOf("14_18E"), seats.keys.toList())
        assertTrue(screen.has("seat_place_14_18E"))
        screen.picture("seats")
        screen.stage.close()
        assertEquals(
            listOf("パパ：7号車 3番A", "ママ：14号車 18番E"),
            com.example.service.web.ShinkansenSeatCodec.places(mapOf("14_18E" to "ママ", "7号車-3A" to "パパ", "legacy" to "x")).map { "$it" }
        )
        controller.addTimelineItem(1, "23:58", "新幹線で帰る", "")
        val plan = controller.uiState.value.activePlan!!
        val status = TripDay.status(plan, controller.uiState.value.timeline.filter { it.time == "23:58" }, 600)!!
        val today = on("LIQUID", 1000) { TodayModeModal(controller, status, onDelay = {}, onDismiss = {}) }
        assertTrue(today.has("today_seats") && today.says("14号車 18番E"))
        today.stage.close()
    }

    /** All of them, in colours and in white on a button, to look at; and no two are the same. */
    @Test
    fun theDevicePicturesAreAllDifferent() {
        val glyphs = CustomGlyphId.entries
        val screen = on("M3E", 1250) {
            Column {
                listOf(null, Color.White).forEach { tint ->
                    FlowRow(Modifier.background(if (tint == null) Color(0xFFF8FAFC) else Color(0xFF4338CA)).padding(6.dp)) {
                        glyphs.forEach { CustomGlyphIcon(it.key, Modifier.padding(5.dp), size = 36.dp, tintOverride = tint) }
                    }
                }
            }
        }
        screen.picture("glyphs")
        screen.stage.close()
        fun drawn(id: CustomGlyphId): List<Int> {
            val stage = Stage(64, 64, Density(1f)) { CustomGlyphIcon(id.key, size = 64.dp) }
            val image = stage.render(0)
            val bitmap = org.jetbrains.skia.Bitmap.makeFromImage(image)
            return (0 until 64 * 64).map { bitmap.getColor(it % 64, it / 64) }.also { image.close(); stage.close() }
        }
        // These are the same thing under two names.
        val twins = setOf(CustomGlyphId.TRAVEL_TRAIN, CustomGlyphId.MOON_FULL)
        val same = glyphs.filterNot { it in twins }.groupBy { drawn(it) }.values.filter { it.size > 1 }
        assertEquals(emptyList<List<CustomGlyphId>>(), same)
    }

    @Test
    fun theDeviceHidesAToolThatWasPutAway() {
        val controller = planner()
        val screen = on("LIQUID", 6000) { HomeDashboardScreen(bottomPadding = 0.dp, controller = controller, onNavigateTab = {}, onOpenModal = {}) }
        val games = AppLocalization.stringsFor(AppLanguage.JA).home.tileGamesTitle
        assertTrue("the tool is there: $games", screen.says(games))
        controller.toggleExtension(TripTool.GAMES.away)
        screen.wait()
        assertTrue("the tool is gone", !screen.says(games))
        controller.toggleExtension(TripTool.GAMES.away)
        screen.wait()
        assertTrue("the tool is back", screen.says(games))
        screen.stage.close()
        val family = on("LIQUID", 1400) { CollabAndToolsScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        family.tapWords(AppLocalization.stringsFor(AppLanguage.JA).collab.subTabLab)
        family.tap("lab_more")
        family.bring("tools_shown")
        family.picture("tools_shown")
        family.stage.close()
    }

    @Test
    fun theDaysOfTheTripHaveTheirWeather() {
        val controller = planner()
        controller.addTimelineItem(2, "09:00", "港の朝市", "")
        controller._tripForecast.value = TripForecast("那覇", (0..15).map {
            DayForecast(LocalDate.now().plusDays(it.toLong()).toString(), listOf(0, 61, 2)[it % 3], 27.0 + it % 4, 21.0, listOf(10, 80, 30)[it % 3], List(24) { h -> if (h in 13..17) 80 else 10 })
        })
        listOf("LIQUID", "M3E").forEach { style ->
            val list = on(style, 1700) { ItineraryScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
            list.tapWords("すべて")
            list.picture("days_$style")
            assertTrue(style, list.has("day_head_1") && list.has("day_weather_1") && list.has("day_head_2"))
            list.stage.close()
        }
        val plan = controller.uiState.value.activePlan!!
        val strip = on("LIQUID", 500) { TripWeatherStrip(plan, 3, controller._tripForecast.value, LocalDate.now().toString()) }
        assertTrue(strip.has("trip_weather") && strip.has("trip_weather_rain"))
        strip.picture("trip_weather")
        var asked = emptyList<String>()
        val pack = on("LIQUID", 600) { TripWeatherStrip(plan, 3, controller._tripForecast.value, LocalDate.now().toString(), packed = listOf("帽子")) { asked = it } }
        pack.picture("trip_weather_pack")
        pack.tap("trip_weather_pack")
        assertEquals(listOf("折りたたみ傘", "日焼け止め"), asked)
        pack.stage.close()
        strip.stage.close()
        val early = on("LIQUID", 300) { TripWeatherStrip(plan.copy(startDateString = LocalDate.now().plusDays(20).toString()), 3, controller._tripForecast.value, LocalDate.now().toString()) }
        assertTrue(early.says("旅行の日の天気は、5日後から出ます"))
        early.stage.close()
    }

    @Test
    fun theFamilyPlaysOnTheWay() {
        val controller = planner()
        controller.addTimelineItem(2, "09:00", "港の朝市", "")
        controller.addTimelineItem(2, "13:00", "昼ごはん", "")
        listOf("LIQUID", "M3E").forEach { style ->
            val screen = on(style, 1100) { MiniGamesHubModal(controller, onDismiss = {}) }
            screen.picture("games_$style")
            screen.tap("game_board")
            screen.picture("game_board_$style")
            repeat(2) { screen.tap("dice_roll_button"); repeat(16) { Thread.sleep(180); screen.wait(1) } }
            screen.picture("game_board_played_$style")
            screen.tap("dice_back_button")
            screen.tap("game_quiz_trip")
            screen.tap("quiz_option_0")
            assertTrue(style, screen.has("quiz_next"))
            screen.picture("game_quiz_$style")
            repeat(8) { if (screen.has("quiz_next")) { screen.tap("quiz_next"); if (screen.has("quiz_option_1")) screen.tap("quiz_option_1") } }
            screen.stage.close()
            val war = on(style, 1100) { com.example.ui.features.games.BedwarsGameCanvas {} }
            war.picture("game_bedwars_$style")
            war.tap("bedwars_start_easy")
            repeat(20) { war.wait(3) }
            war.tap("bedwars_up")
            repeat(20) { war.wait(3) }
            war.tap("bedwars_buy_wool")
            war.picture("game_bedwars_played_$style")
            war.stage.close()
        }
    }

    @Test
    fun theMapFollowsTheFinger() {
        val controller = planner()
        controller.addTimelineItem(2, "09:00", "港の朝市", "")
        val at = listOf(35.4550 to 139.6300, 35.4437 to 139.6500, 35.4660 to 139.6220)
        controller.uiState.value.timeline.sortedBy { it.day * 10_000 + it.id }.forEachIndexed { i, it -> controller.updateTimelineItem(it.copy(latitude = at[i].first, longitude = at[i].second)) }
        listOf("LIQUID", "M3E").forEach { style ->
            val screen = on(style, 1000) { InteractiveMapModal(controller, onDismiss = {}) }
            fun number(text: String) = checkNotNull(screen.all().firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } }) { "no $text" }.boundsInRoot.center
            // On the way it opens on today, which is the first day.
            screen.tap("map_day_0")
            screen.wait()
            assertTrue("$style: the stop of the second day", screen.all().any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "3" } })
            screen.tap("map_day_1")
            screen.wait()
            assertTrue("two stops on the first day", screen.all().none { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "3" } })
            repeat(5) { Thread.sleep(300); screen.wait(2) }
            screen.picture("map_$style")
            fun touch(type: PointerEventType, x: Float, y: Float, time: Long = 16) {
                screen.stage.sendPointerEvent(type, Offset(x, y), screen.now / 1_000_000, PointerType.Touch)
                screen.now += time * 1_000_000L
                screen.stage.render(screen.now).close()
            }
            val first = number("1")
            // Held still at the end, so that it is not thrown.
            touch(PointerEventType.Press, first.x + 150f, first.y + 40f)
            (1..10).forEach { touch(PointerEventType.Move, first.x + 150f - it * 10f, first.y + 40f - it * 6f) }
            repeat(4) { touch(PointerEventType.Move, first.x + 50f, first.y - 20f, 80) }
            touch(PointerEventType.Release, first.x + 50f, first.y - 20f)
            screen.wait()
            val moved = number("1") - first
            assertTrue("$style: the map moved by $moved", moved.x in -101f..-60f && moved.y in -61f..-30f)
            val now = number("1")
            touch(PointerEventType.Press, now.x, now.y)
            touch(PointerEventType.Release, now.x, now.y)
            screen.wait()
            assertTrue("$style: the stop that was pressed", screen.has("map_stop") && screen.says("10:00"))
            screen.tap("map_zoom_in_button")
            screen.picture("map_stop_$style")
            screen.stage.close()
        }
    }

    @Test
    fun aPhotoOpensLarge() {
        val controller = planner()
        val folder = Files.createTempDirectory("ftp_photos")
        repeat(2) { i ->
            val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(900, 600)
            surface.canvas.clear(if (i == 0) 0xFF2A9D8F.toInt() else 0xFFE76F51.toInt())
            surface.canvas.drawCircle(240f, 300f, 120f, org.jetbrains.skia.Paint().apply { color = 0xFFFFFFFF.toInt() })
            val file = folder.resolve("p$i.png").toFile()
            file.writeBytes(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            controller.addPhotoUri(file.absolutePath)
        }
        val photos = controller.uiState.value.photos.map { it.id }.sorted()
        assertEquals(2, photos.size)
        val screen = on("LIQUID", 1000) { WalletAndMemoriesScreen(bottomPadding = 0.dp, controller = controller) }
        fun loaded() = repeat(6) { Thread.sleep(60); screen.wait(2) }
        screen.tapWords("写真")
        screen.tap("photo_${photos[0]}")
        loaded()
        assertTrue(screen.says("1 / 2"))
        screen.picture("photo_large")
        val at = screen.tagged("photo_pages").boundsInRoot.center
        fun touch(type: PointerEventType, x: Float, y: Float = at.y) {
            screen.stage.sendPointerEvent(type, Offset(x, y), screen.now / 1_000_000, PointerType.Touch)
            screen.now += 16_000_000L
            screen.stage.render(screen.now).close()
        }
        // Two taps bring it nearer; then a finger moves the picture and not the page.
        repeat(2) { touch(PointerEventType.Press, at.x - 150f); touch(PointerEventType.Release, at.x - 150f); repeat(3) { screen.now += 16_000_000L; screen.stage.render(screen.now).close() } }
        screen.wait()
        screen.picture("photo_near")
        touch(PointerEventType.Press, at.x)
        (1..10).forEach { touch(PointerEventType.Move, at.x - it * 25f) }
        touch(PointerEventType.Release, at.x - 250f)
        screen.wait()
        assertTrue("still the same photo", screen.says("1 / 2"))
        screen.tap("photo_after")
        loaded()
        assertTrue(screen.says("2 / 2"))
        screen.tap("photo_delete")
        screen.wait()
        assertEquals(1, controller.uiState.value.photos.size)
        assertTrue(screen.says("1 / 1"))
        screen.stage.close()
    }

    @Test
    fun aTimeCapsuleKeepsItsWordsUntilTheYearComes() {
        val controller = planner()
        val year = LocalDate.now().year
        controller.addTimeCapsule("未来の家族へ", year + 3, "パパ", "また行こう")
        controller.addTimeCapsule("ことし", year, "ママ", "楽しかった")
        val (now, later) = controller.uiState.value.prefs.timeCapsules
        assertEquals("ことし" to "未来の家族へ", now.title to later.title)
        val screen = on("LIQUID", 1200) { WalletAndMemoriesScreen(bottomPadding = 0.dp, controller = controller) }
        screen.tapWords("カプセル")
        assertTrue(screen.says("楽しかった") && !screen.says("また行こう") && screen.says("あと3年"))
        screen.tap("capsule_more_${later.id}")
        screen.picture("capsule_seal")
        screen.tap("capsule_read")
        assertTrue(screen.says("また行こう"))
        screen.tap("capsule_more_${now.id}")
        screen.tap("capsule_delete")
        assertEquals(listOf(later), controller.uiState.value.prefs.timeCapsules)
        screen.stage.close()
    }

    @Test
    fun aStopGoesToTheDayThatIsOpen() {
        val controller = planner()
        val screen = on("LIQUID", 1400) { ItineraryScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        assertTrue("a trip of three days shows three", screen.has("day_filter_3") && !screen.has("day_filter_4"))
        listOf("夕日", "星空").forEach { name ->
            screen.tap("day_filter_2")
            screen.type("timeline_activity_input", name)
            screen.tap("timeline_add_button")
        }
        val added = controller.uiState.value.timeline.filter { it.day == 2 }
        assertEquals(listOf("夕日" to "10:30", "星空" to "11:30"), added.map { it.activity to it.time })
        assertTrue(screen.says("星空") && !screen.says("ビーチ"))
        screen.stage.close()
    }

    @Test
    fun whatWasEnteredCanBePutRight() {
        val controller = planner()
        controller.addMember("パパ", "パパ", "avatar_fox", "#3B82F6")
        controller.addMember("ママ", "ママ", "avatar_bear", "#EC4899")
        fun state() = controller.uiState.value
        controller.addExpense("ひるごはん", 300L, "パパ", "全員", "飲食")
        listOf("LIQUID", "M3E").forEach { style ->
            val wallet = on(style, 1300) { WalletAndMemoriesScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
            wallet.tap("expense_edit_${state().expenses.single().id}")
            wallet.type("edit_expense_amount", "3000")
            wallet.picture("edit_expense_$style")
            wallet.tap("edit_category_観光")
            wallet.tap("edit_row_save")
            assertEquals(listOf<Any>("ひるごはん", 3000L, "パパ", "全員", "観光"), state().expenses.single().let { listOf(it.title, it.amount, it.paidByMember, it.splitForMembers, it.category) })
            assertTrue(!wallet.has("edit_row_dialog"))
            wallet.stage.close()
        }
        // Mum pays her half back: both are even, and the trip did not get dearer.
        val wallet = on("LIQUID", 1300) { WalletAndMemoriesScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        wallet.bring("settled_ママ")
        wallet.picture("settle_before")
        // Mum and Dad took the places of the two without a name, so three share the lunch and not five.
        assertEquals(3, state().members.size)
        assertEquals(listOf(1000L, 1000L), state().settlementSummary.payments.map { it.amount })
        wallet.tap("settled_ママ")
        val child = state().settlementSummary.payments.single().fromMember
        wallet.bring("settled_$child")
        wallet.tap("settled_$child")
        assertTrue(state().settlementSummary.payments.toString(), state().settlementSummary.payments.isEmpty())
        assertEquals(3000L, state().settlementSummary.totalExpense)
        assertTrue(!wallet.has("settled_ママ"))
        wallet.picture("settle_after")
        wallet.stage.close()

        controller.addFoodPlan(1, "夕食", "寿司屋", "18時半", false, "", 0L)
        controller.addChecklistItem("ぼうし")
        controller.assignChecklistItem(state().checklist.single(), "ママ")
        assertEquals("18:30", state().foodPlans.single().time)
        val food = on("LIQUID", 1300) { FoodAndShoppingScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        food.picture("food_form")
        food.tap("food_edit_${state().foodPlans.single().id}")
        food.type("edit_food_name", "回転寿司")
        food.type("edit_food_time", "1900")
        food.tap("edit_food_day_2")
        food.picture("edit_food")
        food.tap("edit_row_save")
        assertEquals(listOf<Any>("回転寿司", 2, "19:00", "夕食"), state().foodPlans.single().let { listOf(it.restaurantName, it.day, it.time, it.mealType) })
        food.tapWords("持ち物")
        food.tap("packing_edit_${state().checklist.single().id}")
        food.type("edit_packing_name", "帽子")
        food.picture("edit_packing")
        food.tap("edit_row_save")
        assertEquals("帽子" to "ママ", state().checklist.single().let { it.name to it.assignee })
        food.stage.close()

        controller.addRoomAllocation("301", "和室", "パパ、ママ", "")
        controller.updateMember(state().members.single { it.name == "ママ" }, "はな", "ママ")
        assertEquals("はな", state().checklist.single().assignee)
        assertEquals("パパ、はな", state().roomAllocations.single().members)
        assertTrue(state().expenses.toString(), state().expenses.none { "ママ" in it.paidByMember } && state().expenses.any { it.paidByMember == "はな" })
        assertTrue(state().settlementSummary.payments.isEmpty())

        val care = on("LIQUID", 1300) { CareAndSafetyScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        care.tap("passport_add")
        care.type("passport_name", "そら")
        care.type("passport_age", "8歳")
        care.type("passport_weight", "25")
        care.type("passport_allergies", "卵")
        care.picture("edit_passport")
        care.tap("edit_row_save")
        care.bring("passport_そら")
        care.picture("passport")
        val card = state().prefs.childPassports.single { it.memberName == "そら" }
        assertEquals(listOf<Any>("8歳", 25f, 36.6f, "卵"), listOf(card.ageLabel, card.weightKg, card.latestTempC, card.allergiesNote))
        repeat(3) { controller.updateChildTemp("そら", state().prefs.childPassports.single { it.memberName == "そら" }.latestTempC + 0.2f) }
        assertEquals("37.2", state().prefs.childPassports.single { it.memberName == "そら" }.latestTempC.toString())
        care.stage.close()

        // A slip of the finger: what was deleted comes back as it was.
        val lunch = state().expenses.single { it.title == "ひるごはん" }
        controller.setAppLanguage(AppLanguage.JA)
        controller.deleteExpense(lunch)
        assertEquals("「ひるごはん」を消しました", controller.toastEvent.value)
        assertTrue(state().expenses.none { it.title == "ひるごはん" })
        controller.bringBackDeleted()
        assertEquals(lunch, state().expenses.single { it.title == "ひるごはん" })
        controller.bringBackDeleted()
        assertEquals("only once", 1, state().expenses.count { it.title == "ひるごはん" })

        // The same thing twice is said, not swallowed.
        controller.addChecklistItem("帽子")
        assertEquals(1, state().checklist.size)
    }

    @Test
    fun everyoneHasTheirOwnThingsToBring() {
        val controller = planner()
        controller.addMember("パパ", "パパ", "avatar_fox", "#3B82F6")
        controller.addMember("ママ", "ママ", "avatar_bear", "#EC4899")
        listOf("切符はパパ", "薬はママ", "充電器はパパ", "帽子").forEach(controller::addChecklistItem)
        assertEquals(listOf("切符" to "パパ", "薬" to "ママ", "充電器" to "パパ", "帽子" to ""), controller.uiState.value.checklist.map { it.name to it.assignee })
        val screen = on("M3E+ORIGINAL", 1200) { FoodAndShoppingScreen(bottomPadding = 0.dp, controller = controller, onOpenModal = {}) }
        screen.tapWords("持ち物")
        screen.wait()
        screen.picture("packing")
        screen.tap("packing_person_パパ")
        screen.picture("packing_papa")
        assertTrue(screen.says("切符") && !screen.says("帽子"))
        screen.stage.close()
    }

    @Test
    fun theNextTripStartsFromThisOne() {
        val controller = planner()
        listOf("帽子", "水着", "浮き輪").forEach(controller::addChecklistItem)
        controller.uiState.value.checklist.take(2).forEach(controller::toggleChecklistItem)
        val old = controller.uiState.value.activePlan!!
        val screen = on("M3E+ORIGINAL", 1100) { EarlierTripModal(controller, onNewTrip = {}) {} }
        screen.tap("earlier_${old.id}")
        screen.wait()
        screen.picture("earlier")
        assertTrue(screen.has("earlier_unused"))
        screen.type("earlier_title", "また沖縄")
        screen.tap("earlier_create")
        val until = System.currentTimeMillis() + 5_000
        while (controller.uiState.value.activePlan?.title != "また沖縄" && System.currentTimeMillis() < until) Thread.sleep(20)
        assertEquals("また沖縄", controller.uiState.value.activePlan?.title)
        assertEquals(listOf("帽子", "水着"), controller.uiState.value.checklist.map { it.name })
        assertTrue(controller.uiState.value.checklist.none { it.isChecked })
        assertEquals(2, controller.uiState.value.timeline.size)
        screen.stage.close()
    }
}
