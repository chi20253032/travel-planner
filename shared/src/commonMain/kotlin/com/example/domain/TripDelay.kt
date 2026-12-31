package com.example.domain

import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem

/** What running late does to the rest of a day. */
data class TripDelayPlan(
    val timeline: List<TimelineItem>,
    val moved: List<Move>,
    /** Trains, bookings and the like, which do not wait. */
    val fixed: List<TimelineItem>,
    val problems: List<Problem>
) {
    data class Move(val item: TimelineItem, val from: String, val to: String)

    enum class Reason { MISSES_FIXED, TOO_LATE }

    data class Problem(val item: TimelineItem, val newTime: String, val reason: Reason, val blockedBy: TimelineItem? = null)
}

/** Moves the rest of a day when it runs late, leaving alone what has a set time. Pure. */
object TripDelay {
    val CHOICES = listOf(10, 15, 30, 60, 90)
    private const val LATE_MINUTES = 22 * 60
    private val FIXED_WORDS = listOf(
        "新幹線", "電車", "列車", "特急", "飛行機", "便", "フェリー", "高速船", "バス", "予約", "チェックイン", "チェックアウト",
        "開演", "上映", "開場", "集合", "出発時刻", "flight", "train", "ferry", "check-in", "reserv", "booked"
    )
    /** Words that hold one of [FIXED_WORDS] without meaning a set time. */
    private val NOT_FIXED = listOf("便利", "郵便", "予約不要", "予約なし", "自転車", "不便", "バスタオル", "お風呂")

    fun isFixed(item: TimelineItem, foodPlans: List<FoodPlan> = emptyList()): Boolean {
        var text = "${item.activity} ${item.note}".lowercase()
        NOT_FIXED.forEach { text = text.replace(it, "") }
        if (FIXED_WORDS.any { it in text } || TripRide.isRide(item)) return true
        return foodPlans.any {
            it.isReserved && it.day == item.day && it.restaurantName.isNotBlank() && it.restaurantName.trim() in item.activity
        }
    }

    fun plan(
        timeline: List<TimelineItem>,
        day: Int,
        fromMinutes: Int,
        delayMinutes: Int,
        foodPlans: List<FoodPlan> = emptyList()
    ): TripDelayPlan {
        fun minutes(item: TimelineItem) = TripAnalyticsEngine.parseTimeMinutes(item.time)
        val later = timeline.filter { it.day == day && !it.isDone && (minutes(it) ?: -1) >= fromMinutes }
        if (delayMinutes <= 0) return TripDelayPlan(timeline, emptyList(), emptyList(), emptyList())
        val (fixed, loose) = later.partition { isFixed(it, foodPlans) }
        val moves = loose.map { item ->
            TripDelayPlan.Move(item, item.time, TripAnalyticsEngine.formatTimeMinutes(minutes(item)!! + delayMinutes))
        }
        val newTimes = moves.associate { it.item.id to it.to }
        val problems = moves.mapNotNull { move ->
            val old = minutes(move.item)!!
            val new = old + delayMinutes
            // A stop that came before something with a set time has to stay before it.
            val blocker = fixed.filter { minutes(it)!! in (old + 1)..new }.minByOrNull { minutes(it)!! }
            when {
                blocker != null -> TripDelayPlan.Problem(move.item, move.to, TripDelayPlan.Reason.MISSES_FIXED, blocker)
                new >= LATE_MINUTES && old < LATE_MINUTES -> TripDelayPlan.Problem(move.item, move.to, TripDelayPlan.Reason.TOO_LATE)
                else -> null
            }
        }.sortedBy { minutes(it.item) }
        return TripDelayPlan(
            timeline = timeline.map { item -> newTimes[item.id]?.let { item.copy(time = it) } ?: item },
            moved = moves.sortedBy { minutes(it.item) },
            fixed = fixed.sortedBy { minutes(it) },
            problems = problems
        )
    }
}
