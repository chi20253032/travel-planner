package com.example.domain

import com.example.data.models.TimelineItem
import com.example.service.AiActionProposal

/** What the assistant wants to change in the itinerary besides adding to it. Pure. */
object AiChange {
    const val MOVE = "MOVE_TIMELINE"
    const val REMOVE = "REMOVE_TIMELINE"

    /** A stop that is only moved to another day keeps its time, and the other way round. */
    fun dayWhenNotSaid(type: String?): Int = if (type?.trim()?.uppercase() == MOVE) 0 else 1
    fun timeWhenNotSaid(type: String?): String = if (type?.trim()?.uppercase() == MOVE) "" else "12:00"

    private fun plain(text: String) = text.trim().lowercase().replace(" ", "").replace("　", "")

    /** The one stop that is meant. Where two could be, none is: a wrong stop must not go. */
    fun target(timeline: List<TimelineItem>, proposal: AiActionProposal): TimelineItem? {
        val name = plain(proposal.title).ifEmpty { return null }
        val same = timeline.filter { plain(it.activity) == name }
        val found = same.ifEmpty { timeline.filter { name in plain(it.activity) || plain(it.activity).length >= 3 && plain(it.activity) in name } }
        return found.singleOrNull()
            ?: found.filter { it.day == proposal.day }.singleOrNull()?.takeIf { proposal.type.uppercase() == REMOVE }
    }

    /** [stop] on the day and at the time that were proposed, behind the others of that day. */
    fun moved(stop: TimelineItem, timeline: List<TimelineItem>, proposal: AiActionProposal): TimelineItem {
        val day = if (proposal.day < 1) stop.day else proposal.day.coerceAtMost(99)
        val time = proposal.time.trim().takeIf { TripAnalyticsEngine.parseTimeMinutes(it) != null } ?: stop.time
        return stop.copy(
            day = day, time = time,
            sortOrder = if (day == stop.day) stop.sortOrder else TripAnalyticsEngine.nextSortOrderForDay(timeline, day)
        )
    }
}
