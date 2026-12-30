package com.example.domain

import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.TimelineItem
import com.example.service.UserLocationData

/** Where the family meets again when it has lost each other. */
object MeetingPlaces {
    private val ideas = TravelCatalogs.defaultCrowdRendezvousSpots.map { it.id }.toSet()
    private val nowhere = UserLocationData()

    fun isIdea(spot: RendezvousSpot): Boolean = spot.id in ideas

    /**
     * Whether one can be led there. "The information desk" is an idea and lies nowhere, and a place that was
     * kept while the phone did not know where it is lies where the app starts its map.
     */
    fun isKnown(spot: RendezvousSpot): Boolean = !isIdea(spot) &&
        !(spot.latitude == 0.0 && spot.longitude == 0.0) &&
        !(spot.latitude == nowhere.latitude && spot.longitude == nowhere.longitude)

    /** The stops of [day], or of the whole trip, as places to meet. */
    fun ofTrip(timeline: List<TimelineItem>, day: Int?): List<RendezvousSpot> {
        val placed = TripAnalyticsEngine.sortTimelineForDisplay(timeline).filter { it.latitude != null && it.longitude != null }
        return placed.filter { it.day == day }.ifEmpty { placed }.distinctBy { it.activity.trim() }.take(12).map {
            RendezvousSpot("stop_${it.id}", it.activity, "ランドマーク", it.latitude!!, it.longitude!!, it.note, "pin")
        }
    }

    /** Own places first, then the stops of the day; none that is only an idea. */
    fun known(own: List<RendezvousSpot>, timeline: List<TimelineItem>, day: Int?): List<RendezvousSpot> =
        own.filter(::isKnown) + ofTrip(timeline, day)
}
