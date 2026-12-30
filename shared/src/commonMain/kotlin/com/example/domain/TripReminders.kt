package com.example.domain

import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import kotlin.math.roundToInt

/** [minute] counts from midnight of trip day 1. */
data class TripReminder(val minute: Int, val title: String, val body: String)

/** Notices sent during a trip: the plan of the day, each timed stop shortly before it, and the evening preview. */
object TripReminders {
    private const val MINUTES_PER_DAY = 24 * 60
    private const val MORNING = 7 * 60
    private const val EVENING = 20 * 60 + 30
    const val LEAD_MINUTES = 15
    const val LEAVE_LEAD_MINUTES = 10
    /** Nearer than this, the notice shortly before the stop is soon enough. */
    private const val FAR_MINUTES = 10
    /** A notice that could not be shown in time is dropped after this long. */
    const val MAX_LATE_MINUTES = 12

    fun forTrip(plan: TravelPlan, timeline: List<TimelineItem>, forecast: TripForecast? = null): List<TripReminder> {
        val length = TripDay.length(plan, timeline)
        val byDay = timeline.groupBy { it.day }.mapValues { TripAnalyticsEngine.sortTimelineForDisplay(it.value) }
        val result = mutableListOf<TripReminder>()
        for (day in 1..length) {
            val start = (day - 1) * MINUTES_PER_DAY
            val open = byDay[day].orEmpty().filterNot { it.isDone }
            val timed = open.mapNotNull { item -> TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { it to item } }
            // An early departure moves the morning notice forward instead of arriving on the way.
            // On a night bus everyone is asleep, so it comes just before one gets off.
            val asleep = day > 1 && TripRide.nightRide(timeline, day - 1) != null
            val morning = minOf(MORNING, (timed.minOfOrNull { it.first } ?: MORNING) - if (asleep) LEAD_MINUTES else 60).coerceAtLeast(0)
            if (open.isNotEmpty()) {
                val checkout = if (day > 1 && day == length) "\n出発前に、部屋の忘れ物も確認しましょう" else ""
                result += TripReminder(start + morning, "おはようございます。今日は${day}日目です", preview(open) + weather(plan, forecast, day) + checkout)
            }
            timed.forEach { (at, item) ->
                // What is done counts as well: that is where one is.
                val before = byDay[day].orEmpty().lastOrNull { (TripAnalyticsEngine.parseTimeMinutes(it.time) ?: Int.MAX_VALUE) < at }
                val travel = TodayGuide.travelMinutes(before, item)
                val leave = travel?.let { at - it - TodayGuide.PREPARE_MINUTES }
                if (leave != null && travel >= FAR_MINUTES && leave - LEAVE_LEAD_MINUTES > morning) {
                    result += TripReminder(
                        start + leave - LEAVE_LEAD_MINUTES,
                        "あと${LEAVE_LEAD_MINUTES}分で出発です",
                        "${TripAnalyticsEngine.formatTimeMinutes(leave)}に出ると、${item.time.trim()}の「${item.activity.trim()}」に間に合います（移動 約${travel}分）"
                    )
                } else if (at - LEAD_MINUTES > morning) {
                    val note = item.note.trim().takeIf { it.isNotEmpty() }?.let { "\n$it" }.orEmpty()
                    result += TripReminder(
                        start + at - LEAD_MINUTES,
                        "まもなく ${item.time.trim()} ${item.activity.trim()}",
                        "あと${LEAD_MINUTES}分です$note"
                    )
                }
            }
            val tomorrow = byDay[day + 1].orEmpty().filterNot { it.isDone }
            if (day < length && tomorrow.isNotEmpty()) {
                val ride = TripRide.nightRide(timeline, day)?.takeUnless { it.isDone }
                val advice = if (ride != null) "今夜は${ride.time.trim()}に「${ride.activity.trim()}」です。充電と忘れ物を確かめておきましょう"
                else "充電と荷物の準備をして、早めに休みましょう"
                result += TripReminder(start + EVENING, "明日（${day + 1}日目）の予定", preview(tomorrow) + weather(plan, forecast, day + 1) + "\n$advice")
            }
        }
        return result.sortedBy { it.minute }
    }

    /** What the weather does on [day], where it has been fetched for this trip. */
    private fun weather(plan: TravelPlan, forecast: TripForecast?, day: Int): String {
        val at = forecast?.takeIf { it.place == plan.destinations.trim() }?.on(TripForecast.dateOf(TripDates.kept(plan.startDateString), day)) ?: return ""
        val rain = TripForecast.rainSays(at)?.let { "。$it" }.orEmpty()
        val umbrella = if (at.rainPercent >= 40) "。傘を忘れずに" else ""
        return "\n最高${at.maxC.roundToInt()}°・最低${at.minC.roundToInt()}°・雨${at.rainPercent}%$rain$umbrella"
    }

    private fun preview(items: List<TimelineItem>): String =
        items.take(3).joinToString("\n") { "${it.time.trim()} ${it.activity.trim()}".trim() } +
            if (items.size > 3) "\nほか${items.size - 3}件" else ""

    /** Notices whose moment has just come. [afterMinute] is the last one already handled. */
    fun due(reminders: List<TripReminder>, nowMinute: Int, afterMinute: Int): List<TripReminder> =
        reminders.filter { it.minute in (nowMinute - MAX_LATE_MINUTES)..nowMinute && it.minute > afterMinute }
}
