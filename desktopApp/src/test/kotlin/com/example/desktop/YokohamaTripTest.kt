package com.example.desktop

import com.example.data.models.ExpenseRecord
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.domain.BudgetOutlook
import com.example.domain.TodayGuide
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.TripDay
import com.example.domain.TripReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A whole trip played through: out by night bus, one night in Yokohama, back by Shinkansen. */
class YokohamaTripTest {
    private val plan = TravelPlan(
        id = 7, title = "横浜 花博", destinations = "横浜", year = "2027", days = "1泊2日", transport = "夜行バス・新幹線",
        accommodation = "", reservationStatus = "予約済み", memo = "", startDateString = "2027-08-06"
    )

    private fun stop(id: Int, day: Int, time: String, name: String, lat: Double? = null, lon: Double? = null) =
        TimelineItem(id = id, travelId = 7, day = day, time = time, activity = name, latitude = lat, longitude = lon)

    private val timeline = listOf(
        stop(1, 1, "22:30", "夜行バス 大阪駅発", 34.7025, 135.4959),
        stop(2, 2, "06:40", "横浜駅に到着・朝ごはん", 35.4657, 139.6223),
        stop(3, 2, "09:30", "GREEN×EXPO 2027", 35.4895, 139.4870),
        stop(4, 2, "18:00", "ホテルにチェックイン", 35.4540, 139.6310),
        stop(5, 3, "10:00", "カップヌードルミュージアム", 35.4555, 139.6389),
        stop(6, 3, "17:30", "新幹線 新横浜発", 35.5075, 139.6176),
        stop(7, 3, "19:45", "新大阪に到着", 34.7335, 135.5003)
    )

    private fun on(day: Int, hour: Int, minute: Int, stops: List<TimelineItem> = timeline) =
        TripDay.status(plan, stops, hour * 60 + minute) { 1L - day }!!

    @Test
    fun theNightBusIsTheStopAtHandUntilItArrives() {
        assertEquals("夜行バス 大阪駅発", on(1, 22, 45).current?.activity)
        for ((hour, minute) in listOf(0 to 10, 2 to 0, 5 to 30, 6 to 39)) {
            val status = on(2, hour, minute)
            assertEquals("$hour:$minute", 1, status.current?.id)
            assertEquals("$hour:$minute", 2, status.next?.id)
            assertTrue("$hour:$minute", status.leftovers.isEmpty())
        }
        assertEquals(2, on(2, 6, 41).current?.id)
        // An ordinary last stop of the evening is over by then.
        val dinner = listOf(stop(1, 1, "20:00", "夕ごはん"), stop(2, 2, "09:00", "公園"))
        assertNull(on(2, 5, 0, dinner).current)
    }

    @Test
    fun nobodyIsToldToSleepBeforeTheBusOrWokenOnIt() {
        val notices = TripReminders.forTrip(plan, timeline)
        val evening = notices.single { it.minute == 20 * 60 + 30 }
        assertTrue(evening.body, "今夜は22:30に「夜行バス 大阪駅発」です" in evening.body)
        assertFalse(evening.body, "早めに休みましょう" in evening.body)
        val asleep = notices.filter { it.minute in 22 * 60 + 31 until 1440 + 6 * 60 + 25 }
        assertEquals(emptyList<Any>(), asleep)
        assertEquals("just before one gets off", 1440 + 6 * 60 + 25, notices.single { "2日目です" in it.title }.minute)
        // The second night is an ordinary one.
        assertTrue("早めに休みましょう" in notices.single { it.minute == 1440 + 20 * 60 + 30 }.body)
    }

    @Test
    fun theWayAfterARideIsNotGuessedFromTheMap() {
        assertNull("off the night bus", TodayGuide.travelMinutes(timeline[0], timeline[1]))
        assertNull("off the Shinkansen", TodayGuide.travelMinutes(timeline[5], timeline[6]))
        assertNull("too far for a guess", TodayGuide.travelMinutes(timeline[4], timeline[6]))
        val toExpo = TodayGuide.travelMinutes(timeline[1], timeline[2])!!
        assertTrue("$toExpo", toExpo in 30..50)
        val lastDay = TripReminders.forTrip(plan, timeline).filter { it.minute > 2 * 1440 }
        assertTrue(lastDay.toString(), lastDay.any { it.title == "まもなく 19:45 新大阪に到着" })
        assertEquals("only the way to the station", 1, lastDay.count { it.title == "あと10分で出発です" })
        assertNull(TodayGuide.departure(on(3, 18, 0))!!.travelMinutes)
    }

    @Test
    fun theTripLastsUntilEveryoneIsHome() {
        val lastDay = { _: String -> -2L }
        assertNotNull(TripAutoMode.ongoingTrip(listOf(plan), timeline, lastDay))
        assertNull("the label alone ends a day early", TripAutoMode.ongoingTrip(listOf(plan), daysUntil = lastDay))
        assertNull(TripAutoMode.ongoingTrip(listOf(plan), timeline) { -3L })
        val label = TripAutoMode.progressLabel(plan, timeline, 12 * 60, lastDay)!!
        assertTrue(label, label.startsWith("3日目／全3日 ・ 次 17:30"))
        val on = AppPreferencesState(tripAutoMode = true, tripModeEnabled = true, tripAutoActiveKey = TripAutoMode.tripKey(plan))
        assertFalse(TripAutoMode.decide(on, listOf(plan), false, null, timeline, lastDay) is TripAutoAction.TurnOff)
        assertTrue(TripAutoMode.decide(on, listOf(plan), false, null, timeline) { -3L } is TripAutoAction.TurnOff)
    }

    @Test
    fun aWordInTimeBeforeTheBudgetIsGone() {
        // 80,000 yen in all, of which this is for eating, souvenirs and the rest.
        val budget = TravelBudget(travelId = 7, transportCost = 42_000, accommodationCost = 12_000, foodCost = 16_000, souvenirCost = 6_000, otherCost = 4_000)
        fun spent(amount: Long, category: String, date: String) = ExpenseRecord(travelId = 7, title = "x", amount = amount, category = category, date = date)
        val bus = spent(500, "食費", "2027-08-06")
        fun outlook(day: Int, today: String, vararg more: ExpenseRecord): BudgetOutlook? {
            val status = on(day, 20, 0)
            return TripDay.budgetOutlook(budget, TripDay.dailyBudget(budget, listOf(bus) + more, status, today), status)
        }
        assertNull("nothing to say yet", outlook(1, "2027-08-06"))
        assertNull("an ordinary day", outlook(2, "2027-08-07", spent(14_000, "食費", "2027-08-07")))
        val word = outlook(2, "2027-08-07", spent(20_000, "食費", "2027-08-07"))!!
        assertEquals(20_500L + 10_250 - 26_000, word.over)
        assertEquals("what is left for the last day", 5_500L, word.perDay)
        assertNull("fares were planned apart", outlook(2, "2027-08-07", spent(20_000, "交通", "2027-08-07")))
        assertNull("said elsewhere once it is gone", outlook(2, "2027-08-07", spent(40_000, "食費", "2027-08-07")))
        assertNull("too late to change", outlook(3, "2027-08-08", spent(20_000, "食費", "2027-08-07"), spent(4_000, "食費", "2027-08-08")))
    }

    @Test
    fun whatHelpsOnANightBusIsOnTheList() {
        assertTrue(TodayGuide.toBring(on(1, 18, 0), null, emptyList()).any { "ネックピロー" in it })
        assertFalse(TodayGuide.toBring(on(2, 9, 0), null, emptyList()).any { "ネックピロー" in it })
    }
}
