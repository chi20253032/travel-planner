package com.example.domain

import com.example.data.models.TimelineItem

/** What is booked, and which of it is needed now. Pure. */
object TripBookings {
    private const val SOON_MINUTES = 3 * 60

    fun isBooked(item: TimelineItem): Boolean =
        item.bookingNo.isNotBlank() || item.checkIn.isNotBlank() || item.ticketCode.isNotBlank()

    fun of(timeline: List<TimelineItem>): List<TimelineItem> =
        TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter(::isBooked))

    /** The stop that [mail] belongs to, when it is planned already: the same day, and one name within the other. */
    fun stopFor(mail: MailBooking, timeline: List<TimelineItem>): TimelineItem? {
        fun plain(raw: String) = raw.lowercase().filter { it.isLetterOrDigit() }
        val title = plain(mail.title).ifEmpty { return null }
        return timeline.filter { mail.day == null || it.day == mail.day }.firstOrNull { stop ->
            val name = plain(stop.activity)
            name.length >= 2 && (name in title || title in name)
        }
    }

    /** The booking to have at hand: of what is under way, else of what comes within three hours. */
    fun atHand(status: TripDayStatus): TimelineItem? {
        status.current?.takeIf(::isBooked)?.let { return it }
        return status.todayItems.firstOrNull { item ->
            val at = listOf(item.checkIn, item.time).mapNotNull(TripAnalyticsEngine::parseTimeMinutes).minOrNull()
            !item.isDone && isBooked(item) && at != null && at - status.nowMinutes in -60..SOON_MINUTES
        }
    }
}

/** A code on a ticket: what kind it is and what it says, so that it can be drawn sharp in any size. */
data class TicketCode(val format: String, val text: String) {
    override fun toString() = "$format:$text"

    companion object {
        fun parse(raw: String): TicketCode? {
            val format = raw.substringBefore(':', "")
            val text = raw.substringAfter(':', "")
            return if (format.isBlank() || text.isEmpty()) null else TicketCode(format, text)
        }
    }
}

/** What a stop is replaced by when it rains, and what it was before. Tapping again takes it back. */
data class RainPlan(val activity: String, val note: String, val latitude: Double?, val longitude: Double?, val isSunny: Boolean) {
    private fun pack() = listOf(activity, note, latitude?.toString().orEmpty(), longitude?.toString().orEmpty(), if (isSunny) "S" else "")
        .joinToString("\t") { it.replace('\t', ' ') }.trimEnd('\t')

    companion object {
        fun of(item: TimelineItem): RainPlan? {
            val parts = item.rainPlan.split('\t')
            val activity = parts[0].trim().ifEmpty { return null }
            return RainPlan(
                activity, parts.getOrElse(1) { "" }, parts.getOrNull(2)?.toDoubleOrNull(), parts.getOrNull(3)?.toDoubleOrNull(),
                isSunny = parts.getOrNull(4) == "S"
            )
        }

        /** The text of the field in the editor. A new wording starts anew, the same keeps what is known about it. */
        fun edited(item: TimelineItem, text: String): String =
            if (text.trim() == of(item)?.activity) item.rainPlan else text.trim().replace('\t', ' ')

        fun swap(item: TimelineItem): TimelineItem {
            val other = of(item) ?: return item
            return item.copy(
                activity = other.activity, note = other.note, latitude = other.latitude, longitude = other.longitude, transitNote = "",
                rainPlan = RainPlan(item.activity, item.note, item.latitude, item.longitude, isSunny = !other.isSunny).pack()
            )
        }

        /** Every stop of [day] that still stands and has something else for rain. */
        fun waiting(timeline: List<TimelineItem>, day: Int): List<TimelineItem> =
            timeline.filter { it.day == day && !it.isDone && of(it)?.isSunny == false }
    }
}
