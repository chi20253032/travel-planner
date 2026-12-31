package com.example

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.domain.PhotoInfo
import com.example.domain.PhotoPlaces
import com.example.domain.Settlement
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.TripSnapshotBundle
import com.example.domain.TripStream
import com.example.domain.SpokenPlan
import com.example.domain.SpokenStop
import com.example.domain.TodayGuide
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripDay
import com.example.domain.TripDelay
import com.example.domain.TripDelayPlan
import com.example.domain.TripGlance
import com.example.domain.TripRecap
import com.example.service.WeatherForecastData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Late running, photos, looking back, spoken stops, the widget and shared money. */
class TravelHelpersTest {
    private val plan = TravelPlan(
        id = 1, title = "瀬戸内", destinations = "姫路", year = "2026", days = "2泊3日", transport = "", accommodation = "",
        reservationStatus = "予約済", memo = "", startDateString = "2026-05-02"
    )

    private fun stop(id: Int, day: Int, time: String, name: String, note: String = "", done: Boolean = false, lat: Double? = null, lon: Double? = null) =
        TimelineItem(id = id, travelId = 1, day = day, time = time, activity = name, note = note, sortOrder = id, isDone = done, latitude = lat, longitude = lon)

    private val between: (String, String) -> Long? = { a, b -> ChronoUnit.DAYS.between(LocalDate.parse(a), LocalDate.parse(b)) }

    // Running late

    @Test
    fun runningLateMovesWhatCanMoveAndTellsWhatNoLongerFits() {
        val day = listOf(
            stop(1, 1, "09:00", "朝市", done = true), stop(2, 1, "13:00", "お城"), stop(3, 1, "14:50", "おみやげ"),
            stop(4, 1, "15:00", "新幹線のぞみ"), stop(5, 1, "21:50", "花火"), stop(6, 1, "", "ひまなら足湯"), stop(7, 2, "09:00", "海")
        )
        val late = TripDelay.plan(day, day = 1, fromMinutes = 12 * 60, delayMinutes = 30)
        assertEquals(listOf("13:00→13:30", "14:50→15:20", "21:50→22:20"), late.moved.map { "${it.from}→${it.to}" })
        assertEquals(listOf("09:00", "13:30", "15:20", "15:00", "22:20", "", "09:00"), late.timeline.map { it.time })
        assertEquals(listOf(4), late.fixed.map { it.id })
        assertEquals(
            listOf(3 to TripDelayPlan.Reason.MISSES_FIXED, 5 to TripDelayPlan.Reason.TOO_LATE),
            late.problems.map { it.item.id to it.reason }
        )
        assertEquals("nothing happens without a delay", day, TripDelay.plan(day, 1, 0, 0).timeline)
    }

    @Test
    fun onlyRealBookingsStayWhereTheyAre() {
        fun fixed(name: String, note: String = "") = TripDelay.isFixed(stop(1, 1, "12:00", name, note), listOf(FoodPlan(travelId = 1, day = 1, mealType = "昼", restaurantName = "みなと屋", isReserved = true)))
        listOf("フェリー乗船", "ホテルにチェックイン", "みなと屋で昼食").forEach { assertTrue(it, fixed(it)) }
        assertTrue(fixed("夕食", "19時に予約"))
        listOf("郵便局", "お風呂", "自転車で島めぐり", "カフェ").forEach { assertTrue(it, !fixed(it)) }
        assertTrue(!fixed("昼食", "予約不要"))
    }

    // Today

    @Test
    fun todaySaysWhenToLeaveAndWhatToBring() {
        val day = listOf(
            stop(1, 1, "09:00", "駅", lat = 34.827, lon = 134.690), stop(2, 1, "13:00", "温泉", lat = 34.927, lon = 134.690)
        )
        val status = TripDay.status(plan, day, 11 * 60) { 0L }!!
        val hint = TodayGuide.departure(status)!!
        assertTrue("about 11 km: ${hint.travelMinutes}", hint.travelMinutes in 25..45)
        assertEquals(13 * 60 - hint.travelMinutes!! - 10, hint.leaveAtMinutes)
        assertEquals(hint.leaveAtMinutes - 11 * 60, hint.minutesLeft)
        val rain = WeatherForecastData("姫路", 20.0, 22.0, 15.0, 70, 61, "雨", "")
        assertEquals(listOf("傘（雨 70%）", "タオル"), TodayGuide.toBring(status, rain, emptyList()))
        fun bring(activity: String) = TodayGuide.toBring(TripDay.status(plan, listOf(stop(1, 1, "13:00", activity)), 11 * 60) { 0L }!!, null, emptyList())
        assertEquals("a town with the sea in its name", emptyList<String>(), bring("熱海へ移動"))
        assertEquals(listOf("着替え・タオル"), bring("熱海の海で泳ぐ"))
        val unknown = TodayGuide.departure(TripDay.status(plan, day.map { it.copy(latitude = null) }, 11 * 60) { 0L }!!)!!
        assertNull(unknown.travelMinutes)
        assertEquals(12 * 60 + 50, unknown.leaveAtMinutes)
    }

    // Photos

    @Test
    fun photosFindTheirStopByPlaceAndByTime() {
        val stops = listOf(
            stop(1, 1, "10:00", "お城", lat = 34.8394, lon = 134.6939), stop(2, 1, "14:00", "水族館", lat = 34.6, lon = 135.0), stop(3, 2, "09:00", "海")
        )
        fun photo(id: Int, at: String, lat: Double? = null, lon: Double? = null) = TravelPhoto(id, 1, "p$id", at, lat, lon)
        val groups = PhotoPlaces.group(
            plan, stops,
            listOf(
                photo(1, "2026-05-02T10:20"), photo(2, "2026-05-02T13:45"), photo(3, "2026-05-02T15:00", 34.8390, 134.6940),
                photo(4, "2026-05-03T08:00"), photo(5, "2026-05-03T01:10"), photo(6, "-"), photo(7, "2025-01-01T10:00")
            ),
            between
        )
        assertEquals(
            // 13:45 is shortly before the aquarium; photo 3 was taken at the castle whatever the clock says; 1:10 belongs to the evening before.
            listOf("1/1:1,3", "1/2:2,5", "2/null:4", "null/null:6,7"),
            groups.map { "${it.day}/${it.stop?.id}:${it.photos.joinToString(",") { p -> p.id.toString() }}" }
        )
    }

    @Test
    fun timeAndPlaceAreReadFromAJpeg() {
        for (big in listOf(true, false)) {
            val info = PhotoInfo.read(jpeg(big, "2026:05:03 14:20:11", south = true))!!
            assertEquals("2026-05-03T14:20", info.takenAt)
            assertEquals(-34.5, info.latitude!!, 0.0001)
            assertEquals(135.25, info.longitude!!, 0.0001)
        }
        assertNull(PhotoInfo.read(ByteArray(40)))
        assertNull(PhotoInfo.read(jpeg(true, "2026:05:03 14:20:11", south = false).copyOf(60)))
        assertNull(PhotoInfo.isoTime("0000:00:00 00:00:00"))
        // Broken files must never take the app down.
        val random = Random(4)
        repeat(3_000) {
            val broken = jpeg(it % 2 == 0, "2026:05:03 14:20:11", south = false)
            repeat(6) { broken[random.nextInt(4, broken.size)] = random.nextInt().toByte() }
            PhotoInfo.read(broken)
        }
    }

    /** The smallest JPEG start that carries a time and a place. */
    private fun jpeg(big: Boolean, time: String, south: Boolean): ByteArray {
        val order = if (big) java.nio.ByteOrder.BIG_ENDIAN else java.nio.ByteOrder.LITTLE_ENDIAN
        val tiff = ByteBuffer.allocate(260).order(order)
        fun entry(tag: Int, type: Int, count: Int, value: Int) { tiff.putShort(tag.toShort()).putShort(type.toShort()).putInt(count).putInt(value) }
        fun letter(c: Char) = if (big) c.code shl 24 else c.code
        tiff.put((if (big) "MM" else "II").toByteArray()).putShort(42).putInt(8)
        tiff.putShort(2); entry(0x8769, 4, 1, 40); entry(0x8825, 4, 1, 60); tiff.putInt(0)
        tiff.position(40); tiff.putShort(1); entry(0x9003, 2, 20, 120); tiff.putInt(0)
        tiff.position(60); tiff.putShort(4)
        entry(1, 2, 2, letter(if (south) 'S' else 'N')); entry(2, 5, 3, 150); entry(3, 2, 2, letter('E')); entry(4, 5, 3, 180)
        tiff.position(120); tiff.put(time.toByteArray())
        tiff.position(150); listOf(34, 1, 30, 1, 0, 1).forEach(tiff::putInt)
        tiff.position(180); listOf(135, 1, 15, 1, 0, 1).forEach(tiff::putInt)
        val body = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff.array()
        return ByteArrayOutputStream().apply {
            write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte()))
            write(byteArrayOf(((body.size + 2) shr 8).toByte(), (body.size + 2).toByte())); write(body)
        }.toByteArray()
    }

    // Looking back

    @Test
    fun lookingBackAddsUpTheTrip() {
        val stops = listOf(
            stop(1, 1, "10:00", "お城", done = true, lat = 34.8394, lon = 134.6939), stop(2, 1, "14:00", "行けなかった店"),
            stop(3, 2, "09:00", "海", lat = 34.6, lon = 135.0)
        )
        val recap = TripRecap.build(
            plan, stops, listOf(TravelPhoto(1, 1, "a", "2026-05-02T10:20"), TravelPhoto(2, 1, "b", "-")),
            listOf(
                ExpenseRecord(1, 1, "昼", 3_000, category = "飲食", date = "2026-05-02"), ExpenseRecord(2, 1, "宿", 20_000, category = "宿泊", date = "2026-05-03"),
                ExpenseRecord(3, 1, "きっぷ", 9_000, category = "交通", date = "2026-04-01")
            ), daysBetween = between
        )
        assertEquals(listOf("お城", "海"), recap.days.flatMap { it.stops }.map { it.activity })
        assertEquals(listOf(3_000L, 20_000L), recap.days.map { it.spent })
        assertEquals(32_000L, recap.totalSpent)
        assertEquals(listOf("宿泊", "交通", "飲食"), recap.byCategory.map { it.first })
        assertEquals(1, recap.undatedPhotos.size)
        assertEquals(38.7, recap.distanceKm!!, 2.0)
        assertTrue(TripRecap.build(plan, emptyList(), emptyList(), emptyList(), daysBetween = between).isEmpty)
        fun been(now: Pair<Int, Int>) = TripRecap.build(plan, stops.map { it.copy(isDone = false) }, emptyList(), emptyList(), now, between).days.flatMap { it.stops }.map { it.activity }
        assertEquals("before it begins", emptyList<String>(), been(-3 to 700))
        assertEquals("nobody has been where the plan goes only later", listOf("お城"), been(1 to 11 * 60))
        assertEquals(listOf("お城", "行けなかった店", "海"), been(2 to 9 * 60))
    }

    // Rides

    @Test
    fun aTrainIsARideByItsNumberToo() {
        listOf("のぞみ241号 新横浜 → 新大阪", "ドリーム横浜3号", "ANA18便 大阪(伊丹) → 東京(羽田)", "新幹線", "WILLER TRAVEL（バス）").forEach {
            assertTrue(it, com.example.domain.TripRide.isRide(stop(1, 1, "22:10", it)))
        }
        listOf("さくら公園", "ひかり食堂", "国道1号の店", "バス停の前の店", "郵便局").forEach {
            assertFalse(it, com.example.domain.TripRide.isRide(stop(1, 1, "10:00", it)))
        }
        val night = listOf(stop(1, 1, "22:10", "ドリーム横浜3号"), stop(2, 2, "09:00", "花博"))
        assertEquals(1, com.example.domain.TripRide.nightRide(night, 1)?.id)
    }

    // Spoken stops

    @Test
    fun spokenSentencesBecomeStops() {
        mapOf(
            "3時にカフェ" to SpokenStop(null, "15:00", "カフェ"),
            "明日の午前9時半に朝市" to SpokenStop(3, "09:30", "朝市"),
            "2日目の14:20から水族館に行く" to SpokenStop(2, "14:20", "水族館"),
            "夜七時十五分に花火を追加して" to SpokenStop(null, "19:15", "花火"),
            "朝7時に散歩" to SpokenStop(null, "07:00", "散歩"),
            "今夜7時に花火" to SpokenStop(2, "19:00", "花火"),
            "今晩の8時半にラーメン" to SpokenStop(2, "20:30", "ラーメン"),
            "明晩は花火" to SpokenStop(3, null, "花火"),
            "明日香村に行く" to SpokenStop(null, null, "明日香村"),
            "明日は明日香村に行く" to SpokenStop(3, null, "明日香村"),
            "深夜1時に星を見る" to SpokenStop(null, "25:00", "星を見る"),
            "9時出発" to SpokenStop(null, "09:00", "出発"),
            "18:30夕食" to SpokenStop(null, "18:30", "夕食"),
            "5時起き" to SpokenStop(null, "05:00", "起き"),
            "10時から12時まで水族館" to SpokenStop(null, "10:00", "水族館"),
            "10:00〜12:00 水族館" to SpokenStop(null, "10:00", "水族館"),
            "13時30分発の新幹線" to SpokenStop(null, "13:30", "新幹線"),
            "10時着物体験" to SpokenStop(null, "10:00", "着物体験"),
            "朝食は8時" to SpokenStop(null, "08:00", "朝食"),
            "荷物の一時預かり" to SpokenStop(null, null, "荷物の一時預かり"),
            "24時間営業の店" to SpokenStop(null, null, "24時間営業の店"),
            "7月24日の10時に花博" to SpokenStop(2, "10:00", "花博"),
            "7/25(日) 9時 朝市" to SpokenStop(3, "09:00", "朝市"),
            "8月1日に水族館" to SpokenStop(null, null, "8月1日に水族館"),
            "coffee at 3 pm" to SpokenStop(null, "15:00", "coffee"),
            "お城を見る" to SpokenStop(null, null, "お城を見る"),
            "3時間ドライブ" to SpokenStop(null, null, "3時間ドライブ"),
            "十時に出発" to SpokenStop(null, "10:00", "出発"),
            "tomorrow at 3 pm museum" to SpokenStop(3, "15:00", "museum"),
            "day 3 breakfast at 8:30 am" to SpokenStop(3, "08:30", "breakfast"),
            "dinner tonight at 7pm" to SpokenStop(2, "19:00", "dinner")
        ).forEach { (sentence, stop) -> assertEquals(sentence, stop, SpokenPlan.parse(sentence, today = 2, dayOf = SpokenPlan.datesOf("2027-07-23", 3))) }
        assertNull(SpokenPlan.parse("  "))
        assertNull("a time alone is no stop", SpokenPlan.parse("3時に"))
    }

    // Widget

    @Test
    fun theWidgetSaysWhatMattersNow() {
        val stops = listOf(stop(1, 1, "10:00", "お城"), stop(2, 2, "09:00", "海"))
        fun glance(minutes: Int, until: Long, plans: List<TravelPlan> = listOf(plan)) = TripGlance.of(plans, stops, minutes) { until }
        assertEquals("あと12日" to "最初は 10:00 お城", glance(0, 12).let { it.headline to it.next })
        assertEquals("1日目" to "10:00 お城", glance(8 * 60, 0).let { it.headline to it.next })
        assertEquals(600, glance(8 * 60, 0).changesAtMinutes)
        assertEquals("明日 09:00 海", glance(11 * 60, 0).next)
        assertEquals("3日目・最終日" to "このあとの予定はありません", glance(0, -2).let { it.headline to it.next })
        assertEquals("まだありません", glance(0, -9).headline)
        assertEquals("まだありません", glance(0, 0, emptyList()).headline)
    }

    // Money

    @Test
    fun settlingUpAlwaysComesOutEven() {
        val people = listOf("父", "母", "姉", "弟")
        val members = people.mapIndexed { i, name -> Member(code = "$i", name = name, role = "", avatar = "", colorHex = "") }
        val random = Random(22)
        repeat(300) { round ->
            val expenses = List(random.nextInt(1, 12)) {
                val part = people.shuffled(random).take(random.nextInt(0, 5))
                ExpenseRecord(it, 1, "x", random.nextLong(1, 90_000), people.random(random), part.joinToString(if (it % 2 == 0) "," else "、").ifEmpty { "全員" })
            }
            val summary = Settlement.compute(expenses, members)
            assertEquals("round $round", expenses.sumOf { it.amount }, summary.memberTargetMap.values.sum())
            assertEquals(0L, summary.memberBalanceMap.values.sum())
            val after = summary.memberBalanceMap.toMutableMap()
            summary.payments.forEach { p ->
                assertTrue(p.amount > 0 && p.fromMember != p.toMember)
                after[p.fromMember] = after[p.fromMember]!! + p.amount
                after[p.toMember] = after[p.toMember]!! - p.amount
            }
            assertTrue("round $round: $after", after.values.all { it == 0L })
            assertTrue(summary.payments.size < people.size)
        }
    }

    // Reordering

    @Test
    fun reorderingNeverLosesOrDoublesAStop() {
        val random = Random(7)
        var items = (1..12).map { stop(it, 1 + it % 3, "%02d:00".format(8 + it), "s$it") }
        repeat(500) { round ->
            val id = random.nextInt(1, 13)
            val day = random.nextInt(1, 5)
            val index = random.nextInt(0, 14)
            items = TripAnalyticsEngine.reorderTimelineItems(items, id, day, index)
            assertEquals("round $round", (1..12).toList(), items.map { it.id }.sorted())
            assertEquals(day, items.single { it.id == id }.day)
            items.groupBy { it.day }.values.forEach { d -> assertEquals(d.size, d.map { it.sortOrder }.toSet().size) }
        }
    }

    @Test
    fun mergingTwoPhonesLosesNothing() {
        val random = Random(24)
        fun bundle(): TripSnapshotBundle = TripSnapshotBundle(
            plan = plan,
            timeline = List(random.nextInt(8)) { stop(it + 1, 1 + random.nextInt(2), "1${random.nextInt(6)}:00", "予定${random.nextInt(5)}", done = random.nextBoolean()) },
            checklist = List(random.nextInt(6)) { ChecklistItem(it + 1, 1, name = "物${random.nextInt(6)}", isChecked = random.nextBoolean()) }.distinctBy { it.name },
            expenses = List(random.nextInt(8)) { ExpenseRecord(it + 1, 1, title = "バス", amount = 100L * (1 + random.nextInt(3)), paidByMember = if (random.nextBoolean()) "A" else "B", category = "交通") }
        )
        repeat(300) {
            val a = bundle()
            val b = bundle()
            val both = SyncConflictMergeEngine.mergeNonDuplicates(a, b)
            fun fares(of: TripSnapshotBundle) = of.expenses.groupingBy { it.amount to it.paidByMember }.eachCount()
            // Equal fares are separate payments: none may vanish, and none may be counted twice.
            assertEquals((fares(a).keys + fares(b).keys).associateWith { maxOf(fares(a)[it] ?: 0, fares(b)[it] ?: 0) }, fares(both))
            fun stops(of: TripSnapshotBundle) = of.timeline.map { Triple(it.day, it.time, it.activity) }.toSet()
            assertEquals(stops(a) + stops(b), stops(both))
            (a.checklist + b.checklist).filter { it.isChecked }.forEach { mine -> assertTrue(both.checklist.single { it.name == mine.name }.isChecked) }
            // Once more changes nothing.
            val again = SyncConflictMergeEngine.mergeNonDuplicates(both, b)
            assertEquals(fares(both), fares(again))
            assertEquals(both.checklist.size, again.checklist.size)
        }
    }

    @Test
    fun theWaterStandsWhereTheDayIs() {
        val stops = listOf(stop(1, 1, "09:00", "a"), stop(2, 1, "11:00", "b"), stop(3, 2, "10:00", "c"))
        fun levels(day: Int?, at: Int) = TripStream.levels(stops, day, at).map { it.level }
        assertEquals(listOf(0f, 0f, 0f), levels(0, 600))
        assertEquals(listOf(0f, 0f, 0f), levels(null, 600))
        assertEquals(listOf(0.5f, 0f, 0f), levels(1, 540))
        assertEquals(listOf(1f, 0.25f, 0f), levels(1, 630))
        assertEquals(listOf(1f, 1f, 1f), levels(3, 0))
        assertEquals(1, TripStream.levels(stops, 1, 630).count { it.flows })
    }
}
