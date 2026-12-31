package com.example.domain

import com.example.data.models.ExpenseRecord
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan

data class RecapDay(val day: Int, val stops: List<TimelineItem>, val photos: List<TravelPhoto>, val spent: Long)

/** A trip looked back on: numbers for the top and one part for each day. */
data class TripRecapData(
    val days: List<RecapDay>,
    val placeCount: Int,
    val photoCount: Int,
    val totalSpent: Long,
    val byCategory: List<Pair<String, Long>>,
    /** Straight lines between the places that are known; null when fewer than two are. */
    val distanceKm: Double?,
    val undatedPhotos: List<TravelPhoto>
) {
    val isEmpty: Boolean get() = placeCount == 0 && photoCount == 0 && totalSpent == 0L
}

object TripRecap {
    fun build(
        plan: TravelPlan,
        timeline: List<TimelineItem>,
        photos: List<TravelPhoto>,
        expenses: List<ExpenseRecord>,
        /** While the trip is still ahead or under way: its day (0 or less before it begins) and the minute of that day. */
        now: Pair<Int, Int>? = null,
        daysBetween: ((String, String) -> Long?)? = null
    ): TripRecapData {
        @Suppress("NAME_SHADOWING") val expenses = Settlement.costs(expenses)
        val ticked = timeline.filter { it.isDone }.map { it.day }.toSet()
        // On a day where nothing was ticked off, the plan itself is the best that is known.
        val visited = TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter { it.isDone || it.day !in ticked && begun(it, now) })
        val groups = if (daysBetween == null) PhotoPlaces.group(plan, timeline, photos)
        else PhotoPlaces.group(plan, timeline, photos, daysBetween)
        fun dayOf(date: String) = PhotoPlaces.dayAndMinutes(plan, "${date.trim()}T12:00", daysBetween ?: PhotoPlaces.isoDays)?.first
        val spentByDay = expenses.groupBy { dayOf(it.date) }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val last = TripDay.length(plan, timeline)
        val places = visited.filter { it.latitude != null && it.longitude != null }
        return TripRecapData(
            days = (1..last).map { day ->
                RecapDay(
                    day = day,
                    stops = visited.filter { it.day == day },
                    photos = groups.filter { it.day == day }.flatMap { it.photos },
                    spent = spentByDay[day] ?: 0L
                )
            }.filter { it.stops.isNotEmpty() || it.photos.isNotEmpty() || it.spent > 0 },
            placeCount = visited.size,
            photoCount = photos.size,
            totalSpent = expenses.sumOf { it.amount },
            byCategory = expenses.groupBy { it.category }.map { (name, list) -> name to list.sumOf { it.amount } }.sortedByDescending { it.second },
            distanceKm = places.zipWithNext { a, b -> TodayGuide.distanceKm(a, b) ?: 0.0 }.takeIf { it.isNotEmpty() }?.sum(),
            undatedPhotos = groups.filter { it.day == null }.flatMap { it.photos }
        )
    }

    /** Nobody has been to a stop that is still to come. */
    private fun begun(stop: TimelineItem, now: Pair<Int, Int>?): Boolean {
        val (day, minute) = now ?: return true
        if (stop.day != day) return stop.day < day
        return (TripDay.absoluteMinutes(stop) ?: return false) <= (day - 1) * 1440 + minute
    }
}
