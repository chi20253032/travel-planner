package com.example

import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.domain.MealLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MealGuardTest {
    private val date = LocalDate.of(2026, 12, 23)
    private fun at(hour: Int, minute: Int = 0, day: LocalDate = date): Long =
        day.atTime(LocalTime.of(hour, minute)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun log(vararg meals: Pair<Long, MealAmount>) = meals.fold("") { raw, (ms, amount) -> MealGuard.add(raw, amount, ms) }

    @Test
    fun tellsWhenToEatAgain() {
        val raw = log(at(12) to MealAmount.FULL)
        val resting = MealGuard.status(raw, 0L, at(14))
        assertEquals(MealLevel.REST, resting.level)
        assertEquals(at(16), resting.restUntilMs)
        assertTrue(resting.title.contains("16:00"))
        assertEquals(MealLevel.OK, MealGuard.status(raw, 0L, at(16)).level)
        assertEquals(MealLevel.OK, MealGuard.status("", 0L, at(9)).level)
        assertEquals("a broken log must not crash", MealLevel.OK, MealGuard.status("{broken", 0L, at(9)).level)
    }

    @Test
    fun manySmallBitesCountAsAFullMeal() {
        val one = log(at(13) to MealAmount.SNACK)
        assertEquals(at(13, 45), MealGuard.status(one, 0L, at(13, 10)).restUntilMs)
        val grazing = log(*(0..3).map { at(13) + it * 20 * 60_000L to MealAmount.SNACK }.toTypedArray())
        assertEquals(at(18), MealGuard.status(grazing, 0L, at(14, 10)).restUntilMs)
    }

    @Test
    fun countsOnlyTodayAndForgetsAfterADay() {
        val raw = log(
            at(20, day = date.minusDays(1)) to MealAmount.TOO_MUCH,
            at(8) to MealAmount.FULL, at(12) to MealAmount.FULL, at(18) to MealAmount.FULL
        )
        val evening = MealGuard.status(raw, 0L, at(19))
        assertEquals(12, evening.todayPoints)
        assertTrue(evening.isOverDailyGuide)
        assertEquals(1, MealGuard.decode(MealGuard.add(raw, MealAmount.LIGHT, at(19, day = date.plusDays(1)))).size)
    }

    @Test
    fun oldEntriesAreDeleted() {
        val raw = log(at(12) to MealAmount.FULL, at(18) to MealAmount.LIGHT)
        assertEquals(raw, MealGuard.prune(raw, at(19)))
        assertEquals(1, MealGuard.decode(MealGuard.prune(raw, at(13, day = date.plusDays(1)))).size)
        assertEquals("", MealGuard.prune(raw, at(19, day = date.plusDays(1))))
    }

    @Test
    fun feelingSickOverridesEverythingUntilUndone() {
        val raw = log(at(12) to MealAmount.TOO_MUCH, at(13) to MealAmount.SICK)
        val sick = MealGuard.status(raw, at(13), at(13, 5))
        assertEquals(MealLevel.SICK, sick.level)
        assertTrue(sick.advice.contains("119"))
        assertEquals(MealLevel.REST, MealGuard.status(MealGuard.removeLast(raw), 0L, at(13, 5)).level)
    }

    @Test
    fun mealInProgressAsksToPauseAndExpires() {
        assertEquals(MealLevel.EATING, MealGuard.status("", at(12), at(12, 5)).level)
        assertEquals(MealGuard.PACE_BODY, MealGuard.status("", at(12), at(12, 15)).advice)
        assertEquals(MealLevel.OK, MealGuard.status("", at(12), at(15)).level)
    }

    private fun food(time: String, name: String, type: String = "昼食", day: Int = 1) =
        FoodPlan(travelId = 1, day = day, mealType = type, restaurantName = name, time = time)

    private fun stop(time: String, activity: String) = TimelineItem(travelId = 1, day = 1, time = time, activity = activity)

    @Test
    fun findsFoodStopsPlannedTooCloseTogether() {
        val stops = MealGuard.stops(
            listOf(food("12:00", "カニ食べ放題"), food("18:00", "旅館の会席", "夕食"), food("", "時間未定"), food("8:00", "朝食会場", "朝食", 2)),
            listOf(stop("12:10", "ランチ"), stop("14:00", "商店街で食べ歩き"), stop("15:00", "清水寺"))
        )
        assertEquals(listOf("カニ食べ放題", "商店街で食べ歩き", "旅館の会席", "朝食会場"), stops.map { it.label })
        assertTrue("two hours after a buffet is acceptable for a snack", MealGuard.planWarnings(stops).isEmpty())
        val tight = MealGuard.planWarnings(MealGuard.stops(listOf(food("12:00", "カニ食べ放題"), food("16:30", "焼肉", "夕食")), emptyList()))
        assertEquals(listOf("1日目：「カニ食べ放題」から「焼肉」まで4時間30分しかありません（目安は5時間以上）"), tight)
    }

    @Test
    fun warnsAboutTheNextStopOnlyWhenItIsTooEarly() {
        val stops = MealGuard.stops(listOf(food("15:00", "たこ焼き屋", "おやつ"), food("19:00", "焼肉", "夕食")), emptyList())
        val full = MealGuard.status(log(at(12) to MealAmount.FULL), 0L, at(13))
        assertTrue(MealGuard.nextStopWarning(full, stops, 1, at(13))!!.contains("16:00以降"))
        assertNull(MealGuard.nextStopWarning(full, stops, 2, at(13)))
        assertNull(MealGuard.nextStopWarning(full, stops, null, at(13)))
        assertNull(MealGuard.nextStopWarning(full, stops, 1, at(15, 30)))
        assertFalse(MealGuard.isEating(0L, at(12)))
    }
}
