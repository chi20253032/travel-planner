package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan

/** A new trip made from one that was taken before. Pure. */
object EarlierTrip {
    data class Offer(
        val stops: List<TimelineItem>,
        val packing: List<ChecklistItem>,
        /** Stops that were not reached and things that were never packed, by id. */
        val unusedStops: Set<Int>,
        val unusedPacking: Set<Int>
    )

    /** What there is to take over. Someone who never ticked anything off did not leave everything unused. */
    fun offer(trip: TripCopy): Offer {
        val stops = TripAnalyticsEngine.sortTimelineForDisplay(trip.timeline)
        val packing = trip.checklist.filterNot { it.name.startsWith(TripDay.CHECKOUT_PREFIX) }
        return Offer(
            stops, packing,
            unusedStops = if (stops.count { it.isDone } * 2 >= stops.size) stops.filterNot { it.isDone }.map { it.id }.toSet() else emptySet(),
            unusedPacking = if (packing.count { it.isChecked } * 2 >= packing.size) packing.filterNot { it.isChecked }.map { it.id }.toSet() else emptySet()
        )
    }

    /** The new trip: the same order and times, but nothing done, nothing packed and nothing booked. */
    fun build(from: TripCopy, plan: TravelPlan, leaveOutStops: Set<Int>, leaveOutPacking: Set<Int>): TripCopy {
        val offer = offer(from)
        return TripCopy(
            plan = plan,
            timeline = offer.stops.filterNot { it.id in leaveOutStops }.map {
                it.copy(id = 0, travelId = plan.id, isDone = false, bookingNo = "", checkIn = "", ticketCode = "")
            },
            checklist = offer.packing.filterNot { it.id in leaveOutPacking }.map { it.copy(id = 0, travelId = plan.id, isChecked = false) },
            budget = from.budget?.copy(travelId = plan.id)
        )
    }
}
