package com.example.domain

import com.example.data.models.TimelineItem

/** How far the day has come at one stop: [level] from 0 to 1 of its stretch, where the stop itself lies at a half. */
data class StreamLevel(val level: Float, val flows: Boolean)

/** How far a trip has come along its stops. Pure. */
object TripStream {
    private const val MINUTES_PER_DAY = 24 * 60

    /** For the stops in the order they are shown. [dayNumber] is 1 on the first day; before it, it is 0 or less. */
    fun levels(stops: List<TimelineItem>, dayNumber: Int?, nowMinutes: Int): List<StreamLevel> {
        val now = dayNumber?.let { (it - 1) * MINUTES_PER_DAY + nowMinutes }
        val at = stops.map { stop -> TripAnalyticsEngine.parseTimeMinutes(stop.time)?.let { (stop.day - 1) * MINUTES_PER_DAY + it } }
        // The furthest one: what lies before it has been passed, also when nobody ticked it off.
        val last = stops.indices.lastOrNull { i ->
            stops[i].isDone || (now != null && (at[i]?.let { it <= now } ?: (stops[i].day < dayNumber)))
        } ?: return stops.map { StreamLevel(0f, false) }
        if (last == stops.lastIndex) return stops.map { StreamLevel(1f, false) }
        val from = at[last]
        val to = at[last + 1]
        val way = if (now == null || from == null || to == null || to <= from) 0f else ((now - from).toFloat() / (to - from)).coerceIn(0f, 1f)
        return stops.indices.map { i ->
            when {
                i < last -> StreamLevel(1f, false)
                i == last -> StreamLevel(0.5f + way.coerceAtMost(0.5f), now != null && way < 0.5f)
                i == last + 1 -> StreamLevel((way - 0.5f).coerceAtLeast(0f), now != null && way >= 0.5f)
                else -> StreamLevel(0f, false)
            }
        }
    }
}
