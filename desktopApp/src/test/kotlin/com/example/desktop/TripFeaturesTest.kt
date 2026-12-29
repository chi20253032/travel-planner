package com.example.desktop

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
import com.example.domain.TripBookings
import com.example.domain.TripCopy
import com.example.domain.TripDayStatus
import com.example.domain.TripReminders
import com.example.domain.TripRoles
import com.example.domain.TripThreeWayMerge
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
}
