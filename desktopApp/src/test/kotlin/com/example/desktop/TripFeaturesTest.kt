package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformReadTicket
import com.example.core.platform.platformTicketDots
import com.example.data.models.ChecklistItem
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.domain.BookingMail
import com.example.domain.EarlierTrip
import com.example.domain.MailBooking
import com.example.domain.RainPlan
import com.example.domain.TicketCode
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripBookings
import com.example.domain.TripCopy
import com.example.domain.MapSight
import com.example.domain.SlideBoard
import com.example.domain.TripBoard
import com.example.domain.TripQuiz
import com.example.domain.MeetingPlaces
import com.example.data.catalog.TravelCatalogs
import com.example.domain.TripDates
import com.example.domain.DayForecast
import com.example.domain.TripForecast
import com.example.domain.TripDayStatus
import com.example.domain.TripIcs
import com.example.domain.TripReminders
import com.example.domain.TripRoles
import com.example.domain.TripThreeWayMerge
import com.example.service.CloudShareCodeManager
import com.example.service.ShioriPortableBundle
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripFeaturesTest {
    private val plan = TravelPlan(
        id = 1, title = "沖縄", destinations = "那覇", year = "2027", days = "2泊3日", transport = "", accommodation = "",
        reservationStatus = "予約済み", memo = "", startDateString = "2027-05-01"
    )

    private fun stop(id: Int, day: Int, time: String, name: String, lat: Double? = null, lon: Double? = null) =
        TimelineItem(id = id, travelId = 1, day = day, time = time, activity = name, latitude = lat, longitude = lon)

    private fun read(mail: String): MailBooking {
        val days = mapOf("2027-05-01" to 1, "2027-05-02" to 2, "2027-05-03" to 3)
        return checkNotNull(BookingMail.read(mail.trimIndent(), 2027, days::get)) { "nothing read" }
    }

    @Test
    fun hotelMail() {
        val m = read(
            """
            件名：【予約確認】ご予約ありがとうございます
            田中 様
            このメールは 2027/04/10 09:12 に送信しています。
            予約受付日：2027年4月10日
            ■予約番号　：　ＲＹ１２３４５６７
            ■宿泊施設名：海辺のホテル那覇
            ■チェックイン日時：2027年5月2日（日） 15:00
            ■チェックアウト：2027年5月3日（月） 11:00
            ■電話番号：098-123-4567
            合計金額：32,400円
            """
        )
        assertEquals(MailBooking("海辺のホテル那覇", "2027-05-02", 2, "15:00", "RY1234567", "15:00", "TEL 098-123-4567"), m)
    }

    @Test
    fun restaurantMail() {
        val m = read(
            """
            Subject: ご予約が確定しました
            店名：島料理 かりゆし
            来店日時：5月1日(土) 午後7時30分
            人数：4名様
            予約番号 A-20481
            キャンセルは4月30日 18:00 まで
            """
        )
        assertEquals(listOf("島料理 かりゆし", "2027-05-01", 1, "19:30", "A-20481", ""), listOf(m.title, m.dateIso, m.day, m.time, m.bookingNo, m.checkIn))
    }

    @Test
    fun trainMail() {
        val m = read(
            """
            【きっぷ】予約完了のお知らせ
            お問い合わせ番号：12345
            乗車日：5月3日
            列車：のぞみ 24号
            東京 10時12分発 → 新大阪 12時39分着
            """
        )
        assertEquals("のぞみ 24号" to 3, m.title to m.day)
        assertEquals("12345", m.bookingNo)
    }

    @Test
    fun englishMail() {
        val m = read(
            """
            Subject: Your booking is confirmed at Harbor Inn
            Confirmation number: 4417.992
            Property: Harbor Inn Naha
            Check-in: Sunday, May 2, 2027 (from 3:00 PM)
            Check-out: Monday, May 3, 2027 (until 11:00 AM)
            """.replace("4417.992", "4417992")
        )
        assertEquals(listOf("Harbor Inn Naha", "2027-05-02", 2, "15:00", "4417992"), listOf(m.title, m.dateIso, m.day, m.checkIn, m.bookingNo))
    }

    @Test
    fun aHotelNameIsNoMonthAndAnHourMayStandAlone() {
        val m = read(
            """
            Subject: Reservation confirmed
            Hotel: Marriott 5 Marina
            Marriott 5 Marina welcomes you
            Reservation no. MB99120
            Date: 3 May 2027
            Dinner time: 7 PM (about 2 hours)
            """
        )
        assertEquals(listOf("2027-05-03", 3, "19:00", "MB99120"), listOf(m.dateIso, m.day, m.time, m.bookingNo))
        assertEquals("10:30", read("店名：海の家\n5月2日\n所要時間：2時間\n開始：10時30分").time)
    }

    @Test
    fun aMailIsReadHoweverTheShopWritesIt() {
        mapOf(
            "件名：【スマートEX】新幹線予約内容（申込完了）\nお預かり番号：2001\n予約操作日時：6月20日10時12分\n\n乗車日 7月25日\nのぞみ241号\n新横浜(18:09) → 新大阪(20:27)" to
                listOf("のぞみ241号 新横浜 → 新大阪", "2027-07-25", "18:09", "2001"),
            "件名：【じゃらんnet】予約完了のお知らせ\n田中 様\n■予約番号：0AB12345\n■予約受付日時：2027年6月1日(火)10:22\n■宿泊施設\n　横浜ベイホテル東急\n　電話番号：045-000-0000\n■宿泊日時\n　2027年7月24日(土) 15:00 から 1泊\n■チェックイン予定時刻：18:00" to
                listOf("横浜ベイホテル東急", "2027-07-24", "15:00", "0AB12345"),
            "楽天トラベル予約確認メール\n■予約番号\nRY1a2b3c4d\n■宿泊施設名\nホテルニューグランド\n■宿泊施設電話番号\n045-000-0000\n■チェックイン日時\n2027-07-24 16:00\n■チェックアウト日\n2027-07-25\n■宿泊プラン\n【夏休み】ファミリープラン" to
                listOf("ホテルニューグランド", "2027-07-24", "16:00", "RY1a2b3c4d"),
            "Subject: Your booking is confirmed at Yokohama Royal Park Hotel\nThanks! Your booking in Yokohama is confirmed.\nConfirmation number: 4123.456.789\nCheck-in Saturday, July 24, 2027 (from 3:00 PM)\nCheck-out Sunday, July 25, 2027 (until 11:00 AM)" to
                listOf("Yokohama Royal Park Hotel", "2027-07-24", "15:00", "4123.456.789"),
            "件名：[ANA]ご予約内容のお知らせ\n予約番号：0123\n確認番号：456789\n2027年7月24日(土) ANA18便 大阪(伊丹) 09:00 - 東京(羽田) 10:10" to
                listOf("ANA18便 大阪(伊丹) → 東京(羽田)", "2027-07-24", "09:00", "0123"),
            "件名：えきねっと 申込内容確認\n申込番号：12345\n2027年7月25日\n横浜 10:03発 特急踊り子5号 熱海 11:07着" to
                listOf("特急踊り子5号", "2027-07-25", "10:03", "12345"),
            "[WILLER TRAVEL]予約確定のお知らせ\n予約番号 WT-98765432\nご乗車日\n2027年7月24日\nご乗車便\nW123便 リラックス\n乗車地 / 出発時刻\nWILLERバスターミナル大阪梅田 / 22:50\n降車地 / 到着時刻\n横浜駅西口 / 06:20" to
                listOf("WILLER TRAVEL（バス）", "2027-07-24", "22:50", "WT-98765432"),
            "件名：予約確定 - みなとみらいの家\n到着\n7月24日(土)\n15:00\n出発\n7月25日(日)\n10:00\n確認コード\nHMABCD1234" to
                listOf("みなとみらいの家", "2027-07-24", "15:00", "HMABCD1234"),
            "件名：[ホットペッパーグルメ]予約確定のお知らせ\n予約番号：IA12345678\n■お店\n　焼肉トラジ 横浜店\n■来店日時\n　2027年7月24日(土) 19:00\n■人数\n　3名" to
                listOf("焼肉トラジ 横浜店", "2027-07-24", "19:00", "IA12345678"),
            "件名：【予約完了】高速バス予約のお知らせ\n予約番号：1234567890\n■便名：ドリーム横浜3号\n■乗車日：2027年7月23日(金)\n■乗車停留所：大阪駅JR高速バスターミナル 22:10発\n■降車停留所：横浜駅東口(YCAT) 翌07:05着" to
                listOf("ドリーム横浜3号", "2027-07-23", "22:10", "1234567890")
        ).forEach { (mail, said) ->
            val m = checkNotNull(BookingMail.read(mail, 2027) { null }) { mail }
            assertEquals(mail, said, listOf(m.title, m.dateIso, m.time, m.bookingNo))
        }
    }

    // Calendar files

    @Test
    fun aTripAtTheEndOfAMonthKeepsItsDates() {
        val late = plan.copy(startDateString = "2027-12-30", destinations = "那覇, 沖縄")
        val stops = listOf(
            stop(1, 1, "9:00", "空港"), stop(2, 2, "25:30", "夜の散歩; 星"), stop(3, 3, "", "お土産"),
            stop(4, 1, "09:20", "とても長い名前の予定".repeat(8), 26.2, 127.7).copy(note = "一行目\n二行目")
        )
        val ics = TripIcs.stops(late, stops)
        assertTrue(ics, ics.lines().all { it.trimEnd('\r').encodeToByteArray().size <= 75 })
        listOf(
            "DTSTART:20271230T090000", "DTEND:20271230T092000", "DTSTART:20280101T013000", "DTEND:20280101T023000",
            "DTSTART;VALUE=DATE:20280101", "DTEND;VALUE=DATE:20280102", "SUMMARY:夜の散歩\\; 星", "LOCATION:那覇\\, 沖縄", "GEO:26.2;127.7"
        ).forEach { assertTrue("$it in\n$ics", it in ics.lines().map { line -> line.trimEnd('\r') }) }
        // What goes out comes back.
        val back = TripIcs.read(ics, 1, "2027-12-30")
        assertEquals(
            listOf("1 09:00 空港", "1 09:20 " + "とても長い名前の予定".repeat(8), "3 01:30 夜の散歩; 星", "3  お土産"),
            back.map { "${it.day} ${it.time} ${it.activity}" }
        )
        assertTrue(back.toString(), back[1].note == "那覇, 沖縄 · 一行目 二行目")
        // The whole trip as one event ends the morning after its last day; a memo of several lines stays within its field.
        val whole = TripIcs.wholeTrip(late.copy(memo = "上\n下"))
        listOf("DTSTART;VALUE=DATE:20271230", "DTEND;VALUE=DATE:20280102", "DESCRIPTION:上\\n下").forEach { assertTrue(whole, it in whole) }
        assertTrue(TripIcs.stops(plan.copy(startDateString = "2028-02-28"), listOf(stop(1, 2, "10:00", "A"), stop(2, 3, "10:00", "B"))).let { "20280229T10" in it && "20280301T10" in it })
    }

    @Test
    fun aCalendarOfAnotherAppIsUnderstood() {
        val here = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"))
        try {
            val google = """
                BEGIN:VCALENDAR
                BEGIN:VEVENT
                DTSTART:20270502T010000Z
                DTEND:20270502T020000Z
                DESCRIPTION:駅で会う<br>10分前\, 改札
                SUMMARY:水族館\, とても
                  長い名前
                BEGIN:VALARM
                ACTION:DISPLAY
                DESCRIPTION:This is an event reminder
                SUMMARY:Alarm
                END:VALARM
                END:VEVENT
                BEGIN:VEVENT
                DTSTART;TZID="Asia/Tokyo:x":20270503T183000
                SUMMARY:夕食
                END:VEVENT
                BEGIN:VEVENT
                DTSTART:20270503T120000
                STATUS:CANCELLED
                SUMMARY:やめた予定
                END:VEVENT
                BEGIN:VEVENT
                DTSTART;VALUE=DATE:20270503
                SUMMARY:終日の予定
                END:VEVENT
                END:VCALENDAR
            """.trimIndent()
            // Counted from the first day of the trip, not from the first event.
            assertEquals(
                listOf("2 10:00 水族館, とても 長い名前", "3 18:30 夕食", "3  終日の予定"),
                TripIcs.read(google, 1, plan.startDateString).map { "${it.day} ${it.time} ${it.activity}" }
            )
            assertEquals("駅で会う 10分前, 改札", TripIcs.read(google, 1).first().note)
            assertEquals("before the trip: from the first event", listOf(1, 2, 2), TripIcs.read(google, 1, "2027-06-01").map { it.day })
        } finally {
            java.util.TimeZone.setDefault(here)
        }
        assertEquals("横浜旅行_2027", TripIcs.fileName("横浜旅行 / 2027", "trip"))
        assertEquals("trip", TripIcs.fileName(" ??", "trip"))
    }

    @Test
    fun rainOnlyMovesWhatIsOutside() {
        fun outside(name: String) = TripAnalyticsEngine.isOutdoor(stop(1, 1, "10:00", name))
        listOf("山下公園", "海で泳ぐ", "花火大会", "山登り", "Walk in the park", "Beach").forEach { assertTrue(it, outside(it)) }
        listOf("海鮮丼の昼食", "北海道物産展", "海遊館", "山手線で移動", "和歌山駅", "東海道新幹線", "Parking", "Search for souvenirs", "カフェ")
            .forEach { assertFalse(it, outside(it)) }
    }

    @Test
    fun aDateIsReadHoweverItIsTyped() {
        mapOf(
            "2027-05-02" to "2027-05-02", "2027/5/2" to "2027-05-02", "２０２７年５月２日（日）" to "2027-05-02", "20270502" to "2027-05-02", "2027.5.2" to "2027-05-02",
            "5月2日" to "2027-05-02", "12/31" to "2026-12-31", "1/1" to "2027-01-01", "2/29" to "2028-02-29", "2027-02-30" to "2027-02-30", "春ごろ" to "春ごろ", "" to ""
        ).forEach { (typed, iso) -> assertEquals(typed, iso, TripDates.tidy(typed, today = "2026-12-31")) }
        assertEquals(listOf(true, false, false), listOf("2027-05-02", "2027-02-30", "春ごろ").map(TripDates::isDate))
        assertEquals(listOf("2027-05-02", "2027-05-02", null, null), listOf("2027-05-02", "2027/5/2", "5月2日", "").map(TripDates::kept))
        assertEquals(1L, com.example.core.platform.platformDaysBetweenIsoDate(java.time.LocalDate.now().plusDays(1).toString().replace("-", "/")))
        // Every day from 1999 to 2101 there and back, against the calendar of Java.
        var day = java.time.LocalDate.of(1999, 1, 1)
        while (day.year < 2101) {
            val n = TripDates.epochDay(day.toString())
            assertEquals(day.toEpochDay().toInt(), n)
            assertEquals(day.toString(), TripDates.iso(n))
            assertEquals(day.dayOfWeek.value % 7, TripDates.weekday(n))
            day = day.plusDays(1)
        }
        AppLanguage.entries.forEach { language ->
            listOf(1, 2, 3, 10).forEach { days -> assertEquals("$language", days, com.example.domain.TripAutoMode.tripLengthDays(TripDates.lengthLabel(days, language))) }
        }
    }

    @Test
    fun theSearchFindsWordsHoweverTheyAreWritten() {
        val trip = listOf(
            TimelineItem(id = 1, travelId = 1, day = 2, time = "12:00", activity = "トマト農園で昼食", note = "ＢＢＱつき", bookingNo = "AB-7731"),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "12:00", activity = "駅で昼食", note = "")
        )
        fun found(query: String) = com.example.domain.GlobalSearchEngine.search(
            query, emptyList(), trip, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), language = AppLanguage.JA
        ).filter { it.id.startsWith("tl_") }.map { it.id }
        fun tool(query: String) = com.example.domain.GlobalSearchEngine.search(
            query, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), language = AppLanguage.JA
        ).map { it.id }
        mapOf("クイズ" to "cmd_games", "たくしー" to "cmd_taxi", "ドライブ" to "cmd_hud", "日の出" to "cmd_astro", "あるばむ" to "cmd_recap", "招待" to "cmd_share")
            .forEach { (query, id) -> assertTrue("$query finds ${tool(query)}", id in tool(query)) }
        mapOf("割り勘" to "money", "天気" to "weather", "忘れ物" to "packing", "為替" to "currency", "温泉" to "bath", "熱中症" to "water", "スタンプ" to "photos")
            .forEach { (query, id) -> assertTrue("$query finds ${tool(query)}", "cmd_tab_$id" in tool(query)) }
        assertEquals(listOf("tl_1"), found("とまと"))
        assertEquals(listOf("tl_1"), found("bbq"))
        assertEquals(listOf("tl_1"), found("ab-7731"))
        assertEquals(listOf("tl_1"), found("昼食　2日目"))
        assertEquals(listOf("tl_2"), found("駅 昼食"))
        assertEquals(2, found("昼食").size)
        assertEquals(emptyList<String>(), found("昼食 3日目"))
    }

    @Test
    fun nobodyIsLedToAPlaceThatIsOnlyAnIdea() {
        val ideas = TravelCatalogs.defaultCrowdRendezvousSpots
        assertTrue(ideas.none(MeetingPlaces::isKnown))
        fun own(id: String, lat: Double, lon: Double) = ideas.first().copy(id = id, name = id, latitude = lat, longitude = lon)
        val stops = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "10:00", activity = "赤レンガ倉庫", latitude = 35.4526, longitude = 139.6430),
            TimelineItem(id = 2, travelId = 1, day = 2, time = "09:00", activity = "花博", latitude = 35.4790, longitude = 139.4870),
            TimelineItem(id = 3, travelId = 1, day = 2, time = "12:00", activity = "昼ごはん")
        )
        // Kept while the phone did not know where it is: where the app starts its map, and nothing at all.
        val places = MeetingPlaces.known(listOf(own("時計台", 35.4530, 139.6440), own("初期値", 34.7172, 135.4852), own("なし", 0.0, 0.0)), stops, 2)
        assertEquals(listOf("時計台", "花博"), places.map { it.name })
        assertEquals(listOf("赤レンガ倉庫", "花博"), MeetingPlaces.ofTrip(stops, null).map { it.name })
        assertEquals(listOf("赤レンガ倉庫", "花博"), MeetingPlaces.ofTrip(stops, 5).map { it.name })
    }

    @Test
    fun theWeatherOfEveryDayOfTheTrip() {
        val hours = (0 until 48).joinToString(",") { "\"2027-05-0${1 + it / 24}T${(it % 24).toString().padStart(2, '0')}:00\"" }
        val rain = (0 until 48).joinToString(",") { if (it in 15..18 || it >= 44) "70" else if (it == 3) "null" else "10" }
        val answer = """{"daily":{"time":["2027-05-01","2027-05-02","2027-05-03"],"weather_code":[61,0,null],"temperature_2m_max":[21.4,24.6,null],
            "temperature_2m_min":[12.5,13.0,null],"precipitation_probability_max":[70,null,null]},"hourly":{"time":[$hours],"precipitation_probability":[$rain]}}"""
        val forecast = TripForecast.parse("横浜", kotlinx.serialization.json.Json.parseToJsonElement(answer) as kotlinx.serialization.json.JsonObject, 5)
        assertEquals(listOf("2027-05-01", "2027-05-02"), forecast.days.map { it.dateIso })
        val (first, second) = forecast.days
        assertEquals(24, first.rainByHour.size)
        assertEquals("15時から19時ごろ、雨になりそうです", TripForecast.rainSays(first))
        assertEquals("19時ごろまで雨になりそうです", TripForecast.rainSays(first, 16))
        assertEquals(null, TripForecast.rainSays(first, 19))
        assertEquals("20時ごろから雨になりそうです", TripForecast.rainSays(second))
        assertEquals("このあとずっと雨になりそうです", TripForecast.rainSays(second, 21))
        assertEquals(listOf("折りたたみ傘"), TripForecast.toPack(forecast.days, emptyList()))
        assertEquals(emptyList<String>(), TripForecast.toPack(forecast.days, listOf("子どものレインコート")))
        assertEquals(listOf("帽子", "日焼け止め", "飲み物と塩分"), TripForecast.toPack(listOf(second.copy(maxC = 33.0)), listOf("着替え")))
        assertEquals("2027-05-01", TripForecast.dateOf("2027-04-30", 2))
        assertEquals(null, TripForecast.dateOf("5月ごろ", 2))
        assertEquals(0, TripForecast.daysUntilKnown("2027-05-16", 2, "2027-05-01"))
        assertEquals(1, TripForecast.daysUntilKnown("2027-05-17", 2, "2027-05-01"))
        assertEquals(0, TripForecast.daysUntilKnown("2027-04-30", 2, "2027-05-01"))
        assertEquals(null, TripForecast.daysUntilKnown("2027-04-29", 2, "2027-05-01"))
    }

    @Test
    fun theGamesArePlayable() {
        val random = kotlin.random.Random(7)
        TripQuiz.Subject.entries.forEach { subject ->
            val ja = TripQuiz.of(subject, true, random)
            val en = TripQuiz.of(subject, false, random)
            assertEquals(8, ja.size)
            assertEquals(8, en.size)
            assertTrue((ja + en).all { it.options.distinct().size == 3 && it.right in 0..2 && it.why.isNotBlank() })
            assertTrue(en.none { card -> (card.question + card.options + card.why).any { it in 'ぁ'..'ヶ' || it in '一'..'龠' } })
        }
        assertTrue(TripQuiz.of(TripQuiz.Subject.JAPAN, true, random).first { "高さ" in it.question }.let { it.options[it.right] == "3,776m" })
        fun stop(id: Int, day: Int, time: String, name: String) = TimelineItem(id = id, travelId = 1, day = day, time = time, activity = name)
        val trip = listOf(stop(1, 1, "10:00", "中華街"), stop(2, 1, "14:00", "観覧車"), stop(3, 2, "09:00", "花博"), stop(4, 2, "13:00", "昼ごはん"), stop(5, 2, "17:00", "中華街"))
        // Only three names stand for one stop each.
        assertTrue(TripQuiz.ofTrip(trip, true).isEmpty())
        val cards = TripQuiz.ofTrip(trip.dropLast(1), true, random)
        assertEquals(8, cards.size)
        cards.first { it.question == "「中華街」の次に行くのは？" }.let { assertEquals("観覧車", it.options[it.right]) }
        assertTrue(cards.all { it.options.distinct().size == 3 })

        repeat(30) {
            var board = SlideBoard.mixed(3 + it % 2, random)
            assertFalse(board.isSolved)
            // Solvable: the number of swapped pairs is even once the gap stands in the last row.
            while (board.tiles.indexOf(0) / board.side < board.side - 1) board = board.pressed(board.tiles.indexOf(0) + board.side)!!
            val row = board.tiles.filter { n -> n != 0 }
            assertEquals(0, row.indices.sumOf { i -> (i + 1 until row.size).count { j -> row[i] > row[j] } } % 2)
        }
        val slid = SlideBoard.solved(3).pressed(6)!!
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 0, 7, 8), slid.tiles)
        assertEquals(null, slid.pressed(1))
        assertTrue(slid.pressed(8)!!.isSolved)

        // 3 carries one on, 12 one back, and who is home does not throw again.
        var game = TripBoard(listOf("父", "子"))
        game = game.land(3).settle()
        assertEquals(listOf(4, 0) to 1, game.at to game.turn)
        game = game.copy(at = listOf(23, 10)).land(2).settle()
        assertEquals(listOf(23, 11), game.at)
        game = game.land(4).settle()
        assertEquals(listOf(0) to 1, game.home to game.turn)
        game = game.land(1).settle()
        assertEquals(1, game.turn)
        game = game.copy(at = listOf(24, 22)).land(6).settle()
        assertTrue(game.isOver)
    }

    @Test
    fun theMapKnowsWhereThingsLie() {
        val sight = MapSight.of(35.6812, 139.7671, 14.0)
        assertEquals(35.6812, sight.latitude, 1e-9)
        assertEquals(139.7671, sight.longitude, 1e-9)
        // Tokyo station on the squares of OpenStreetMap.
        assertTrue(14552 to 6451 in sight.squares(10.0, 10.0, 256.0).all)
        assertEquals(14, sight.copy(zoom = 14.4).squares(400.0, 300.0, 256.0).z)
        assertTrue(sight.squares(400.0, 300.0, 256.0).all.size in 4..9)
        // Drawn aside by some points and back.
        val aside = sight.moved(80.0, -30.0, 256.0)
        assertEquals(280.0, aside.left(sight.x, 400.0, 256.0), 1e-6)
        assertEquals(120.0, aside.top(sight.y, 300.0, 256.0), 1e-6)
        // What is under the fingers stays there.
        val near = sight.nearer(1.7, 90.0, -40.0, 256.0)
        val there = sight.moved(-90.0, 40.0, 256.0)
        assertEquals(290.0, near.left(there.x, 400.0, 256.0), 1e-6)
        assertEquals(110.0, near.top(there.y, 300.0, 256.0), 1e-6)
        // Osaka to Yokohama, all of it, with an edge.
        val places = listOf(34.7025 to 135.4959, 35.4437 to 139.6380, 35.0116 to 135.7681)
        val whole = MapSight.over(places, 400.0, 300.0, 256.0, 40.0)!!
        places.forEach { (lat, lon) ->
            assertTrue(whole.left(MapSight.xOf(lon), 400.0, 256.0) in 39.9..360.1 && whole.top(MapSight.yOf(lat), 300.0, 256.0) in 39.9..260.1)
        }
        assertEquals(16.0, MapSight.over(places.take(1), 400.0, 300.0, 256.0, 40.0)!!.zoom, 0.0)
        assertEquals(null, MapSight.over(emptyList(), 400.0, 300.0, 256.0, 40.0))
    }

    @Test
    fun mealsStandInTheOrderTheyAreEaten() {
        fun meal(id: Int, day: Int, time: String) = com.example.data.models.FoodPlan(id = id, travelId = 1, day = day, mealType = "昼食", restaurantName = "$id", time = time)
        assertEquals(listOf(3, 2, 1, 4), com.example.domain.MealGuard.inOrder(listOf(meal(1, 1, ""), meal(2, 1, "18:00"), meal(3, 1, "7:30"), meal(4, 2, "7:00"))).map { it.id })
    }

    @Test
    fun whoeverUsesTheAppIsOneOfTheFamily() {
        fun person(name: String, role: String) = com.example.data.models.Member(code = name, name = name, role = role)
        val me = com.example.data.models.UserAccount(id = "main_user", username = "あずも", familyRole = "パパ")
        val roles = com.example.domain.TripRoles
        assertEquals(me, roles.missing(me, emptyList()))
        assertEquals(me, roles.missing(me, listOf(person("はな", "ママ"))))
        assertEquals(null, roles.missing(me, listOf(person("けん", "パパ"))))
        assertEquals(null, roles.missing(me, listOf(person("あずも", "友人"))))
        assertEquals(null, roles.missing(me.copy(username = "Lead"), emptyList()))
        assertTrue(listOf("Lead", "Child", "子ども").all(roles::isNameless) && listOf("ママ", "はな").none(roles::isNameless))
    }

    @Test
    fun aTimeIsReadHoweverItIsTyped() {
        mapOf(
            "9:00" to "09:00", "９：３０" to "09:30", "930" to "09:30", "1845" to "18:45", "10" to "10:00", "9時半" to "09:30", "午後3時" to "15:00",
            "夜7時15分" to "19:15", "3 pm" to "15:00", "25:10" to "25:10", "" to "", "昼ごろ" to "昼ごろ", "99:99" to "99:99"
        ).forEach { (typed, time) -> assertEquals(typed, time, TripAnalyticsEngine.tidyTime(typed)) }
    }

    @Test
    fun aShareCodeIsFoundInAMessage() {
        val bundle = ShioriPortableBundle(plan = plan)
        val code = CloudShareCodeManager.encodeToShareString(bundle)
        listOf(code, "しおりを送ります。\n$code\nよろしくね", "コードは $code です", "$code\nThanks", code.chunked(76).joinToString("\r\n") + "\r\n\r\nそれでは").forEach {
            assertEquals(it, listOf("沖縄"), CloudShareCodeManager.decodeAnyFromShareString(it).getOrThrow().map { b -> b.plan.title })
        }
    }

    @Test
    fun aChatIsNotABooking() {
        assertNull(BookingMail.read("こんにちは。元気ですか", 2027) { null })
        assertNull(BookingMail.read("", 2027) { null })
        assertNull("outside the trip", BookingMail.read("ホテル海\n2027年8月1日 チェックイン 15:00", 2027) { null }?.day)
    }

    @Test
    fun aBookingGoesToTheStopThatIsPlannedAlready() {
        val stops = listOf(stop(1, 1, "15:00", "ホテル"), stop(2, 2, "15:00", "ホテル那覇"), stop(3, 2, "18:00", "夕食"))
        val mail = MailBooking("海辺のホテル那覇", "2027-05-02", 2, "15:00", "1", "", "")
        assertEquals(2, TripBookings.stopFor(mail, stops)?.id)
        assertNull(TripBookings.stopFor(mail.copy(title = "水族館"), stops))
    }

    private fun picture(code: TicketCode, scale: Int, inverted: Boolean = false): ByteArray {
        val dots = platformTicketDots(code)!!
        val tall = if (dots.height < 10) 60 else dots.height
        val image = BufferedImage(dots.width * scale + 80, tall * scale + 80, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until image.width) for (y in 0 until image.height) {
            val cx = Math.floorDiv(x - 40, scale)
            val cy = if (tall != dots.height) (if (y in 40 until image.height - 40) 0 else -1) else Math.floorDiv(y - 40, scale)
            val dark = cx in 0 until dots.width && cy in 0 until dots.height && dots[cx, cy]
            image.setRGB(x, y, (if (dark != inverted) Color.BLACK else Color.WHITE).rgb)
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    @Test
    fun ticketsOfEveryKindAreReadAndDrawnTheSame() {
        listOf(
            TicketCode("QR_CODE", "https://example.com/t/ABC-123?x=1"), TicketCode("QR_CODE", "予約番号"),
            TicketCode("QR_CODE", (0..255).map { it.toChar() }.joinToString("")), TicketCode("AZTEC", "M1TANAKA/TARO E12345"),
            TicketCode("PDF_417", "M1TANAKA/TARO NH0463"), TicketCode("CODE_128", "RY1234567")
        ).forEach { code ->
            assertEquals(code, platformReadTicket(picture(code, 4)))
            assertEquals(code, TicketCode.parse(code.toString()))
        }
        assertEquals("light on dark", "A1", platformReadTicket(picture(TicketCode("QR_CODE", "A1"), 6, inverted = true))?.text)
        val blank = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
        assertNull(platformReadTicket(blank))
        assertNull(platformReadTicket(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun rainAndBackAgain() {
        val beach = stop(1, 1, "10:00", "ビーチ", 26.2, 127.6).copy(note = "水着", bookingNo = "7")
        val planned = beach.copy(rainPlan = RainPlan.edited(beach, " 水族館 "))
        assertEquals(listOf(planned), RainPlan.waiting(listOf(planned, stop(2, 1, "12:00", "昼食")), 1))
        val wet = RainPlan.swap(planned)
        assertEquals(listOf("水族館", "", null, "7"), listOf(wet.activity, wet.note, wet.latitude, wet.bookingNo))
        assertTrue(RainPlan.of(wet)!!.isSunny)
        assertTrue(RainPlan.waiting(listOf(wet), 1).isEmpty())
        val back = RainPlan.swap(wet)
        assertEquals(planned, back.copy(rainPlan = planned.rainPlan))
        assertEquals("水族館", RainPlan.of(back)?.activity)
        assertEquals("the same wording keeps what is known", back.rainPlan, RainPlan.edited(back, "水族館"))
        assertEquals("", RainPlan.edited(back, ""))
    }

    @Test
    fun whoSeesToWhat() {
        val people = listOf("パパ", "ママ", "Emma")
        assertEquals("切符" to "パパ", TripRoles.split("切符はパパ", people))
        assertEquals("充電器" to "ママ", TripRoles.split("ママ：充電器", people))
        assertEquals("sunscreen" to "Emma", TripRoles.split("sunscreen for Emma", people))
        listOf("パパの帽子", "はし", "水筒", "パパ").forEach { assertEquals(it to "", TripRoles.split(it, people)) }
        val list = listOf(
            ChecklistItem(1, 1, "切符", assignee = "パパ"), ChecklistItem(2, 1, "薬", true, "ママ"),
            ChecklistItem(3, 1, "地図", true, "パパ"), ChecklistItem(4, 1, "傘")
        )
        assertEquals(listOf("パパ" to listOf(1, 3), "ママ" to listOf(2)), TripRoles.byPerson(list).map { (p, l) -> p to l.map { it.id } })
    }

    @Test
    fun anEarlierTripLeavesOutWhatWasNotUsed() {
        val trip = TripCopy(
            plan,
            timeline = listOf(stop(1, 1, "10:00", "城").copy(isDone = true, bookingNo = "9", ticketCode = "QR_CODE:x"), stop(2, 1, "12:00", "昼食").copy(isDone = true), stop(3, 2, "09:00", "市場")),
            checklist = listOf(ChecklistItem(1, 1, "帽子", true), ChecklistItem(2, 1, "浮き輪"))
        )
        val offer = EarlierTrip.offer(trip)
        assertEquals(setOf(3) to setOf(2), offer.unusedStops to offer.unusedPacking)
        val made = EarlierTrip.build(trip, plan.copy(id = 0, title = "また沖縄"), offer.unusedStops, offer.unusedPacking)
        assertEquals(listOf("城", "昼食"), made.timeline.map { it.activity })
        assertTrue(made.timeline.none { it.isDone || it.bookingNo.isNotEmpty() || it.ticketCode.isNotEmpty() || it.id != 0 })
        assertEquals(listOf("帽子" to false), made.checklist.map { it.name to it.isChecked })
        val neverTicked = trip.copy(timeline = trip.timeline.map { it.copy(isDone = false) }, checklist = trip.checklist.map { it.copy(isChecked = false) })
        assertTrue("nothing was ticked off at all", EarlierTrip.offer(neverTicked).let { it.unusedStops.isEmpty() && it.unusedPacking.isEmpty() })
    }

    @Test
    fun theSignalToLeaveKnowsTheWay() {
        val stops = listOf(stop(1, 1, "10:00", "首里城", 26.217, 127.719), stop(2, 1, "14:00", "美ら海", 26.694, 127.878), stop(3, 1, "16:00", "すぐ隣", 26.6945, 127.8785))
        val notices = TripReminders.forTrip(plan, stops)
        val leave = notices.single { it.title == "あと10分で出発です" }
        // 55 km: ten minutes of waiting and about 110 on the way, ten to get ready.
        assertTrue("${leave.minute}", leave.minute in 11 * 60 + 20..11 * 60 + 50)
        assertTrue(leave.body, "14:00の「美ら海」" in leave.body)
        assertTrue("near stops keep the short notice", notices.any { it.title == "まもなく 16:00 すぐ隣" })
        assertFalse("one notice a stop", notices.any { it.title.startsWith("まもなく 14:00") })
        val wet = DayForecast(TripForecast.dateOf(plan.startDateString, 1)!!, 61, 24.4, 17.6, 80, List(24) { if (it in 15..18) 80 else 10 })
        fun morning(place: String) = TripReminders.forTrip(plan, stops, TripForecast(place, listOf(wet))).first().body
        assertTrue(morning(plan.destinations), "最高24°・最低18°・雨80%。15時から19時ごろ、雨になりそうです。傘を忘れずに" in morning(plan.destinations))
        assertFalse("the weather of another trip", "雨" in morning("札幌"))
    }

    @Test
    fun theBookingAtHandIsTheOneThatComesNext() {
        val hotel = stop(2, 1, "18:00", "宿").copy(bookingNo = "1", checkIn = "15:00")
        fun at(minutes: Int, current: TimelineItem? = null) = TripBookings.atHand(
            TripDayStatus(day = 1, totalDays = 3, nowMinutes = minutes, todayItems = listOf(stop(1, 1, "09:00", "城"), hotel), current = current, next = null, minutesToNext = null, tomorrowItems = emptyList(), leftovers = emptyList())
        )?.id
        assertNull(at(9 * 60))
        assertEquals(2, at(12 * 60 + 30))
        assertEquals(2, at(20 * 60, hotel))
    }

    @Test
    fun anOlderAppDoesNotTakeAwayWhatItDoesNotKnow() {
        val here = listOf(stop(5, 1, "10:00", "宿").copy(bookingNo = "R1", rainPlan = "水族館"), stop(6, 2, "09:00", "市場"))
        val sent = listOf(stop(91, 1, "11:00", "宿"), stop(92, 3, "10:00", "空港"))
        val known = TripThreeWayMerge.knownStops(sent, here)
        assertEquals(listOf("R1", ""), known.map { it.bookingNo })
        assertEquals("水族館", known[0].rainPlan)
        assertNotNull(known.single { it.activity == "空港" })
        assertEquals("パパ", TripThreeWayMerge.knownThings(listOf(ChecklistItem(1, 1, "切符")), listOf(ChecklistItem(9, 4, "切符 ", assignee = "パパ"))).single().assignee)
    }

    /** Against the almanac: what the sky shows on those evenings. */
    @Test
    fun theMoonIsTheOneInTheSky() {
        fun moon(date: String) = com.example.service.SharedAstronomyEngine.calculateMoonPhase(date).let { (age, light) ->
            com.example.service.SharedAstronomyEngine.describeMoonPhase(age).second to light
        }
        assertEquals("moon_new", moon("2026-08-12").first)
        assertEquals("moon_new", moon("2027-08-02").first)
        assertEquals("moon_full", moon("2026-08-28").first)
        assertEquals("moon_full" to 100, moon("2025-09-07"))
        assertEquals("moon_full" to 100, moon("2025-03-14"))
        assertEquals("half a moon", 50.0, moon("2027-08-09").second.toDouble(), 6.0)
    }

    /** Only apps that really send a taxi in Japan, and Uber is told the place and not only its name. */
    @Test
    fun theTaxiAppsAreRealAndUberKnowsWhereToGo() {
        val quotes = com.example.service.SharedTaxiCatalog.buildQuotes("駅", "赤レンガ倉庫", 5.0, false, to = 35.4526 to 139.6429)
        assertEquals(listOf("GO", "Uber", "S.RIDE", "DiDi"), quotes.map { it.providerId })
        val uber = quotes.single { it.providerId == "Uber" }
        assertTrue(uber.deepLinkUrl, "dropoff%5Blatitude%5D=35.4526&dropoff%5Blongitude%5D=139.6429" in uber.deepLinkUrl)
        quotes.forEach { java.net.URI(it.webFallbackUrl) }
    }

    /** The list had whatever the map gave first, under English names, with codes for the days and the kitchen. */
    @Test
    fun placesNearbyAreTheNearestAndReadLikeTheirSigns() {
        val answer = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"elements":[
            {"type":"node","lat":35.4700,"lon":139.63,"tags":{"amenity":"restaurant","name":"とおい亭","name:en":"Far Inn"}},
            {"type":"way","center":{"lat":35.4610,"lon":139.63},"tags":{"amenity":"restaurant","name":"すし三昧","name:en":"Sushizanmai","cuisine":"sushi;japanese","opening_hours":"Mo-Fr 11:00-22:00; Sa,Su 10:00-23:00; PH off"}},
            {"type":"node","lat":35.4600,"lon":139.63,"tags":{"amenity":"toilets","changing_table":"yes"}},
            {"type":"node","lat":35.4600,"lon":139.63,"tags":{"amenity":"cafe"}}]}"""
        ) as kotlinx.serialization.json.JsonObject
        val found = com.example.domain.NearbyPlaces.read(answer, 35.4600, 139.63, com.example.core.i18n.AppLanguage.JA)
        assertEquals(listOf("トイレ", "すし三昧", "とおい亭"), found.map { it.name })
        assertEquals("ジャンル: 寿司・和食 / 営業時間: 月〜金 11:00〜22:00、土・日 10:00〜23:00、祝日休み", found[1].addressOrNote)
        assertEquals("110m", com.example.domain.NearbyPlaces.away(found[1].metres))
        assertEquals("1.1km", com.example.domain.NearbyPlaces.away(found[2].metres))
        assertEquals("Sushizanmai", com.example.domain.NearbyPlaces.read(answer, 35.4600, 139.63, com.example.core.i18n.AppLanguage.EN)[1].name)
        listOf("food", "care", "all").forEach { kind ->
            val question = com.example.domain.NearbyPlaces.question(kind, 35.46, 139.63, 700)
            assertEquals(question, question.count { it == '(' }, question.count { it == ')' })
        }
    }

    /** The AI was told how many stops there are, but not one of them. */
    @Test
    fun theAiKnowsTheTripButNotTheTickets() {
        val plan = com.example.data.models.TravelPlan(id = 1, title = "横浜 花博", destinations = "横浜", year = "2027", days = "1泊2日", transport = "新幹線", accommodation = "みなとみらい", reservationStatus = "予約済み", memo = "", startDateString = "2027-08-06", homeLocation = "大阪")
        val stops = listOf(
            com.example.data.models.TimelineItem(id = 1, travelId = 1, day = 1, time = "10:00", activity = "赤レンガ倉庫", isDone = true),
            com.example.data.models.TimelineItem(id = 2, travelId = 1, day = 2, time = "09:30", activity = "GREEN×EXPO", bookingNo = "SECRET-1", ticketCode = "SECRET-2", rainPlan = "技術館")
        )
        val brief = com.example.domain.TripBrief.of(
            plan, stops, listOf(com.example.data.models.ChecklistItem(id = 1, travelId = 1, name = "帽子")), emptyList(), emptyList(), null,
            listOf(com.example.data.models.ExpenseRecord(id = 1, travelId = 1, title = "昼", amount = 3200)), emptyList(),
            com.example.domain.TripForecast("横浜", listOf(com.example.domain.DayForecast("2027-08-07", 61, 31.0, 25.0, 70))), "2027-08-06", 14 * 60 + 5
        )
        listOf("Now: 2027-08-06 14:05", "right now, on day 1", "10:00 赤レンガ倉庫 [done]", "Day 2 (2027-08-07) - forecast: ", "rain 70%", "09:30 GREEN×EXPO [if it rains: 技術館]", "Still to pack: 帽子", "3200").forEach { assertTrue("$it in\n$brief", it in brief) }
        assertTrue("no booking numbers", "SECRET" !in brief)
    }

    @Test
    fun theAiMovesTheStopThatIsMeantAndNoOther() {
        fun stop(id: Int, day: Int, time: String, name: String) = com.example.data.models.TimelineItem(id = id, travelId = 1, day = day, time = time, activity = name, sortOrder = id)
        val stops = listOf(stop(1, 1, "10:00", "赤レンガ倉庫"), stop(2, 1, "12:00", "昼ごはん"), stop(3, 2, "12:00", "昼ごはん"))
        fun ask(type: String, title: String, day: Int, time: String = "11:00") = com.example.service.AiActionProposal(type = type, title = title, day = day, time = time)
        val change = com.example.domain.AiChange
        val move = ask(change.MOVE, "赤レンガ 倉庫", 2)
        val moved = change.moved(change.target(stops, move)!!, stops, move)
        assertEquals(listOf(1, 2, "11:00"), listOf(moved.id, moved.day, moved.time))
        val later = change.moved(stops[0], stops, ask(change.MOVE, "赤レンガ倉庫", change.dayWhenNotSaid(change.MOVE), "15:30"))
        assertEquals(1 to "15:30", later.day to later.time)
        assertEquals("two lunches: which one?", null, change.target(stops, ask(change.MOVE, "昼ごはん", 2)))
        assertEquals(3, change.target(stops, ask(change.REMOVE, "昼ごはん", 2))?.id)
        assertEquals(null, change.target(stops, ask(change.REMOVE, "水族館", 1)))
    }

    @Test
    fun thePageOnTheWifiOpensOnlyWithItsKey() {
        val door = com.example.service.web.WebDoor("abc123def456")
        val address = door.address("http://192.168.1.20:8080")
        assertEquals("http://192.168.1.20:8080/?k=abc123def456", address)
        assertEquals("http://127.0.0.1:8080/?k=abc123def456", com.example.service.web.WebDoor.onThisDevice(address))
        assertEquals(com.example.service.web.WebDoor.Answer.WELCOME, door.answer("/?k=abc123def456", null))
        assertEquals(com.example.service.web.WebDoor.Answer.OPEN, door.answer("/api/version", "a=b; tabi_key=abc123def456"))
        listOf("/", "/?k=", "/?k=abc123def45", "/?k=abc123def4567", "/?key=abc123def456", "/k=abc123def456").forEach {
            assertEquals(it, com.example.service.web.WebDoor.Answer.SHUT, door.answer(it, "tabi_key=; k=abc123def456"))
        }
        assertEquals(12, com.example.service.web.WebDoor.newKey().length)
        assertTrue(com.example.service.web.WebDoor.newKey() != com.example.service.web.WebDoor.newKey())
    }

    @Test
    fun everyPictureOnThePageIsTheOneThatIsMeant() {
        val stars = com.example.service.web.ShioriWebUiHelpers.svgIcon("sparkles")
        listOf("apps", "expand", "menu", "menu_open", "globe", "refresh", "warn", "print", "users", "family", "travel_onsen", "food_bento", "travel_car").forEach {
            assertTrue(it, com.example.service.web.ShioriWebUiHelpers.svgIcon(it) != stars)
        }
        assertEquals("温泉", com.example.service.web.ShioriWebUiHelpers.stickerWord("travel_onsen 温泉"))
        assertEquals("", com.example.service.web.ShioriWebUiHelpers.stickerWord("sparkles"))
        assertEquals("夏の思い出", com.example.service.web.ShioriWebUiHelpers.stickerWord("夏の思い出"))
    }

    @Test
    fun aPhotoStraightFromTheCameraCanBeRead() {
        val file = java.io.File.createTempFile("receipt", ".png")
        val chance = java.util.Random(7)
        val photo = java.awt.image.BufferedImage(4000, 3000, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 3000) for (x in 0 until 4000) photo.setRGB(x, y, if (x % 5 == 0) chance.nextInt(0xFFFFFF) else 0xFFFFFF)
        javax.imageio.ImageIO.write(photo, "png", file)
        assertTrue("${file.length()}", file.length() > 6L * 1024 * 1024)
        val read = com.example.core.platform.pictureToRead(file)!!
        val seen = javax.imageio.ImageIO.read(read.inputStream())
        assertEquals(2600, seen.width)
        assertEquals(1950, seen.height)
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertEquals("a small file goes as it is", 3, com.example.core.platform.pictureToRead(file)!!.size)
        file.delete()
    }

    @Test
    fun theWhistleIsLoudAndBlowsThreeTimes() {
        val sound = com.example.domain.Whistle.samples()
        val slice = com.example.domain.Whistle.RATE / 50
        val loud = sound.toList().chunked(slice).map { part -> part.maxOf { kotlin.math.abs(it.toInt()) } > 8_000 }
        assertEquals("three blasts", 3, loud.zipWithNext().count { (a, b) -> !a && b } + if (loud.first()) 1 else 0)
        assertTrue("ends in silence, so that it can start over without a crack", sound.takeLast(slice).all { it.toInt() == 0 })
        // Crossings of zero tell the height of the note.
        val blast = sound.toList().subList(slice, slice * 26)
        val hertz = blast.zipWithNext().count { (a, b) -> a < 0 && b >= 0 } * com.example.domain.Whistle.RATE / blast.size
        assertTrue("$hertz Hz", hertz in 2_700..3_300)
    }

    @Test
    fun theBathTimerGoesByTheClock() {
        val timer = com.example.domain.BathTimer
        timer.reset()
        timer.start(1_000)
        assertEquals("started twice, it goes on", 901_000L, timer.run { start(5_000); endsAt })
        assertEquals("away for ten minutes", 300_000L, timer.left(601_000))
        timer.pause(601_000)
        assertEquals("stands still while paused", 300_000L, timer.left(9_000_000))
        timer.start(10_000_000)
        assertEquals(10_300_000L, timer.endsAt)
        assertEquals(0L, timer.left(99_000_000))
        timer.reset()
        assertEquals(com.example.domain.BathTimer.WHOLE_MS, timer.left(0))
    }

    @Test
    fun theAudioGuideKnowsThePlacesOfTheTrip() {
        fun stop(day: Int, time: String, what: String) = com.example.data.models.TimelineItem(travelId = 1, day = day, time = time, activity = what)
        val guide = com.example.domain.PlaceGuide
        val trip = listOf(
            stop(1, "08:00", "新大阪から新幹線で出発"), stop(1, "11:00", "兼六園を散策"), stop(1, "12:30", "昼食（近江町市場）"),
            stop(1, "14:00", "金沢21世紀美術館（予約済み）を見学"), stop(2, "09:00", "ひがし茶屋街"), stop(2, "15:00", "兼六園"), stop(2, "18:00", "帰宅")
        )
        assertEquals(listOf("兼六園", "金沢21世紀美術館", "ひがし茶屋街"), guide.places(trip))
        assertEquals("ひがし茶屋街", guide.places(trip, day = 2).first())
        assertEquals("兼六園。兼六園は、石川県金沢市にある庭園。", guide.aloud("兼六園", "兼六園（けんろくえん、英: Kenroku-en (garden)）は、石川県金沢市にある庭園。"))
        val long = "庭園の池に石がある。".repeat(500)
        assertTrue(guide.pieces(long).all { it.length <= 1_000 && it.endsWith("。") })
        assertEquals("nothing is left out", long, guide.pieces(long).joinToString(""))
        assertEquals(3, guide.pieces("あ".repeat(2_500)).size)
    }

    @Test
    fun aPageOfWikipediaIsReadWhole() {
        val read = com.example.service.SharedTravelApisService::readWikiPage
        val page = read("""{"batchcomplete":true,"query":{"pages":[{"pageid":1,"ns":0,"title":"兼六園","extract":"兼六園は庭園。\n二段落目。","thumbnail":{"source":"https://upload.wikimedia.org/a.jpg","width":640,"height":480},"fullurl":"https://ja.wikipedia.org/wiki/%E5%85%BC","canonicalurl":"x"}]}}""")!!
        assertEquals("兼六園は庭園。\n二段落目。", page.extract)
        assertEquals("https://upload.wikimedia.org/a.jpg", page.thumbnailUrl)
        assertNull("no such page", read("""{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"ない","missing":true}]}}"""))
        assertNull("a list of namesakes", read("""{"query":{"pages":[{"title":"清水","extract":"清水とは","pageprops":{"disambiguation":""}}]}}"""))
        assertNull("nothing found", read("""{"batchcomplete":true}"""))
    }

    /** The words of an article must never become part of a command. */
    @Test
    fun theComputerReadsAFileAndRunsNothingElse() {
        val file = java.io.File("C:\\Users\\O’Brien; 花子\\guide.txt")
        val command = com.example.core.platform.spokenBy(true, file, 1.2f, "ja-JP")
        val script = String(java.util.Base64.getDecoder().decode(command.last()), Charsets.UTF_16LE)
        assertTrue(script, "Brien" !in script && "'ja-JP'" in script && "Rate=2;" in script)
        if (System.getProperty("os.name").lowercase().contains("win")) {
            val parse = "[void][scriptblock]::Create([Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('${command.last()}'))); exit 0"
            val run = ProcessBuilder("powershell.exe", "-NoProfile", "-Command", parse).redirectErrorStream(true).start()
            val said = run.inputStream.bufferedReader().readText()
            assertEquals(said, 0, run.waitFor())
            assertEquals("", said.trim())
        }
    }

    @Test
    fun whatALibrarySaysIsTurnedIntoPlainWords() {
        val ja = com.example.core.i18n.AppLanguage.JA
        val en = com.example.core.i18n.AppLanguage.EN
        val plain = com.example.core.i18n.PlainErrors::plain
        val offline = "電波がないか、とても弱いようです。つながる所でもう一度試してください"
        assertEquals("為替取得に失敗: $offline", plain("""為替取得に失敗: Unable to resolve host "api.frankfurter.app": No address associated with hostname""", ja))
        assertEquals(offline, plain("java.net.ConnectException: Failed to connect to /10.0.0.1:443", ja))
        assertEquals("Sync failed: The answer took too long. Please wait a little and try again", plain("Sync failed: Read timed out", en))
        assertTrue("上限" in plain("You exceeded your current quota, please check your plan and billing details", ja))
        listOf("金沢旅行を保存しました", "Meet at the Timeout Cafe".replace("Timeout", "Time Out"), "「駅で待つ」を追加しました").forEach { assertEquals(it, plain(it, ja)) }
    }

    @Test
    fun thePrintedBookletOpensThePrintWindowAndRunsNoOtherScript() {
        val safe = com.example.service.shiori.ShioriHtmlSanitizer.sanitize("<html><head></head><body><p>一日目</p><script>alert(1)</script></body></html>", "旅")
        val page = com.example.core.platform.thatPrintsItself(safe)
        assertEquals(1, Regex("<script").findAll(page).count())
        val script = page.substringAfter("<script>").substringBefore("</script>")
        val mark = java.util.Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(script.toByteArray()))
        assertTrue(page.take(900), "script-src 'sha256-$mark'" in page && "print()" in script)
    }

    @Test
    fun bedwarsIsAGameWithBridgesAndAnEnd() {
        val game = com.example.domain.Bedwars(com.example.domain.Bedwars.Level.EASY, 3)
        val void = com.example.domain.Bedwars.Tile.VOID
        assertFalse("no way over the deep without wool", (1..12).any { game.tick(); game.tick(); game.tick(); game.walk(1, 0); game.blue.x > 3 })
        game.go(1, 2)
        repeat(120) { game.tick() }
        assertEquals("beside the oven", 1 to 2, game.blue.x to game.blue.y)
        assertTrue("${game.blue.iron}", game.blue.iron >= 16)
        repeat(3) { assertTrue(game.buy(com.example.domain.Bedwars.Ware.WOOL)) }
        assertEquals(12, game.blue.wool)
        game.go(com.example.domain.Bedwars.RED_BED.first, com.example.domain.Bedwars.RED_BED.second)
        while (game.red.bed && game.winner == null && game.ticks < 3_000) {
            game.tick()
            if (game.goal == null && game.blue.alive) if (game.blue.wool < 7 && game.blue.x <= 3 && !game.buy(com.example.domain.Bedwars.Ware.WOOL)) game.go(1, 2)
            else game.go(com.example.domain.Bedwars.RED_BED.first, com.example.domain.Bedwars.RED_BED.second)
        }
        assertFalse("the red bed", game.red.bed)
        assertTrue("a bridge stands", (4..6).any { x -> (0 until com.example.domain.Bedwars.H).any { game.tile(x, it) != void } })
        // Whoever only stands there loses in the end.
        com.example.domain.Bedwars.Level.entries.forEach { level ->
            val left = com.example.domain.Bedwars(level, 5)
            while (left.winner == null && left.ticks < 6_000) left.tick()
            assertEquals("$level", false, left.winner)
        }
    }
}
