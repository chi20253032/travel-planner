package com.example.domain

import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.service.TravelGeoMath

/** Photos of one stop, or of one day when [stop] is null, or of no known day when [day] is null too. */
data class PhotoGroup(val day: Int?, val stop: TimelineItem?, val photos: List<TravelPhoto>)

/** Puts each photo to the stop it was taken at, by its place and its time. Pure. */
object PhotoPlaces {
    private const val NEAR_KM = 0.8
    private const val EARLY_MINUTES = 30

    /** "2026-05-03T14:20" as day of the trip and minutes, or null. Before 4 am still belongs to the evening before. */
    fun dayAndMinutes(plan: TravelPlan, takenAt: String, daysBetween: (String, String) -> Long?): Pair<Int, Int>? {
        val date = takenAt.substringBefore('T').takeIf { it.length == 10 } ?: return null
        val minutes = TripAnalyticsEngine.parseTimeMinutes(takenAt.substringAfter('T', "")) ?: return null
        val day = (daysBetween(TripDates.kept(plan.startDateString) ?: return null, date) ?: return null).toInt() + 1
        return if (minutes < 4 * 60) (day - 1) to minutes + 24 * 60 else day to minutes
    }

    fun stopOf(photo: TravelPhoto, day: Int, minutes: Int, timeline: List<TimelineItem>): TimelineItem? {
        val stops = timeline.filter { it.day == day }
            .mapNotNull { item -> TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { it to item } }.sortedBy { it.first }
        val latitude = photo.latitude
        val longitude = photo.longitude
        if (latitude != null && longitude != null) {
            timeline.filter { it.day == day && it.latitude != null && it.longitude != null }
                .map { TravelGeoMath.calculateDistanceKm(latitude, longitude, it.latitude!!, it.longitude!!) to it }
                .filter { it.first <= NEAR_KM }
                .minWithOrNull(compareBy({ it.first }, { TripAnalyticsEngine.effectiveSortOrder(it.second.sortOrder) }))
                ?.let { return it.second }
        }
        // People arrive early, so a photo shortly before a stop belongs to it.
        return stops.lastOrNull { it.first - EARLY_MINUTES <= minutes }?.second
    }

    fun group(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        photos: List<TravelPhoto>,
        daysBetween: (String, String) -> Long? = ::isoDaysBetween
    ): List<PhotoGroup> {
        if (plan == null || photos.isEmpty()) return emptyList()
        val length = TripDay.length(plan, timeline)
        val placed = photos.sortedBy { it.id }.map { photo ->
            val at = dayAndMinutes(plan, photo.takenAt, daysBetween)?.takeIf { it.first in 1..length }
            Triple(photo, at, at?.let { stopOf(photo, it.first, it.second, timeline) })
        }
        return placed.groupBy { (_, at, stop) -> at?.first to stop }
            .map { (key, list) -> PhotoGroup(key.first, key.second, list.sortedBy { it.second?.second ?: 0 }.map { it.first }) }
            .sortedWith(compareBy(
                { it.day ?: Int.MAX_VALUE },
                { group -> group.stop?.let { TripAnalyticsEngine.parseTimeMinutes(it.time) } ?: -1 }
            ))
    }

    internal val isoDays: (String, String) -> Long? = ::isoDaysBetween

    private fun isoDaysBetween(from: String, to: String): Long? {
        val a = platformDaysBetweenIsoDate(from) ?: return null
        val b = platformDaysBetweenIsoDate(to) ?: return null
        return b - a
    }
}
