package com.example.domain

import com.example.data.models.TimelineItem

/**
 * Stops that are a ride rather than a place. Their position is where one gets on, so it says nothing about
 * how far away the next stop is, and a ride through the night lasts until one gets off in the morning. Pure.
 */
object TripRide {
    private val RIDE_WORDS = Regex(
        "新幹線|電車|列車|特急|夜行|バス(?!タオル|ルーム|ケ|停|ターミナル|乗り場)|飛行機|フライト|フェリー|搭乗|乗車|" +
            """\b(?:train|flight|bus|ferry)\b""",
        RegexOption.IGNORE_CASE
    )
    /** A ride that starts this late and has nothing after it that day goes on through the night. */
    private const val NIGHT_DEPARTURE_MINUTES = 19 * 60
    const val MAX_NIGHT_RIDE_MINUTES = 13 * 60

    fun isRide(item: TimelineItem?): Boolean = item != null && RIDE_WORDS.containsMatchIn(item.activity)

    /** The ride that leaves on the evening of [day] and arrives on the day after, if there is one. */
    fun nightRide(timeline: List<TimelineItem>, day: Int): TimelineItem? {
        val last = timeline.filter { it.day == day }
            .mapNotNull { item -> TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { it to item } }
            .maxByOrNull { it.first } ?: return null
        return last.second.takeIf { ride ->
            last.first >= NIGHT_DEPARTURE_MINUTES && isRide(ride) && timeline.any { it.day == day + 1 }
        }
    }
}
