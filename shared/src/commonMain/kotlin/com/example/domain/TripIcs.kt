package com.example.domain

import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformFormatDateYmdHm
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan

/** Trips as calendar files, written for and read from the calendars of Google, Apple and Outlook. Pure. */
object TripIcs {
    private const val MINUTES_PER_DAY = 24 * 60
    private const val LINE_BYTES = 74
    private const val MOST_DAYS = 60
    private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    /** [title] as the name of a file, in any language, without what no computer allows there. */
    fun fileName(title: String, otherwise: String): String =
        title.replace(Regex("""[\\/:*?"<>|\p{Cntrl}\s]+"""), "_").trim('_', '.').take(60).ifEmpty { otherwise }

    // ---- Writing

    /** Every stop as an event of its own, on its real date. A trip without a date starts today. */
    fun stops(plan: TravelPlan?, timeline: List<TimelineItem>, uid: (TimelineItem) -> String = { "ftp-stop-${it.id}@familytravelplanner" }): String {
        if (timeline.isEmpty() && plan != null) return wholeTrip(plan, "plan-${plan.syncId}@familytravelplanner")
        val first = firstDay(plan)
        val starts = timeline.mapNotNull { startOf(it) }.sorted()
        return calendar(timeline.map { item ->
            val start = startOf(item)
            val whenLines = if (start == null) {
                // Without a time it belongs to the whole day.
                val day = first + (item.day - 1).coerceAtLeast(0)
                listOf("DTSTART;VALUE=DATE:${date(day)}", "DTEND;VALUE=DATE:${date(day + 1)}")
            } else {
                val end = minOf(start + 60, starts.firstOrNull { it > start } ?: Int.MAX_VALUE)
                listOf("DTSTART:${moment(first, start)}", "DTEND:${moment(first, end)}")
            }
            listOf("UID:${uid(item)}") + whenLines + listOfNotNull(
                "SUMMARY:${escaped(item.activity)}",
                plan?.destinations?.takeIf { it.isNotBlank() }?.let { "LOCATION:${escaped(it)}" },
                item.note.takeIf { it.isNotBlank() }?.let { "DESCRIPTION:${escaped(it)}" },
                if (item.latitude != null && item.longitude != null) "GEO:${item.latitude};${item.longitude}" else null
            )
        })
    }

    /** One event over all days of the trip. */
    fun wholeTrip(plan: TravelPlan, uid: String = plan.syncId, days: Int = TripDay.length(plan)): String {
        val first = firstDay(plan)
        return calendar(listOf(listOfNotNull(
            "UID:$uid", "DTSTART;VALUE=DATE:${date(first)}", "DTEND;VALUE=DATE:${date(first + days)}",
            "SUMMARY:${escaped(plan.title)}",
            plan.destinations.takeIf { it.isNotBlank() }?.let { "LOCATION:${escaped(it)}" },
            plan.memo.takeIf { it.isNotBlank() }?.let { "DESCRIPTION:${escaped(it)}" }
        )))
    }

    private fun startOf(item: TimelineItem): Int? =
        TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { (item.day - 1).coerceAtLeast(0) * MINUTES_PER_DAY + it }

    private fun firstDay(plan: TravelPlan?): Int =
        epochDay((plan?.startDateString?.trim()?.takeIf { it.matches(ISO_DATE) } ?: platformCurrentDateIso()))

    private fun moment(first: Int, minutes: Int): String {
        val time = minutes % MINUTES_PER_DAY
        return "${date(first + minutes / MINUTES_PER_DAY)}T${two(time / 60)}${two(time % 60)}00"
    }

    private fun calendar(events: List<List<String>>): String =
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//FamilyTravelPlanner//Shiori//JA", "CALSCALE:GREGORIAN") +
            events.flatMap { listOf("BEGIN:VEVENT") + it + "END:VEVENT" } + "END:VCALENDAR")
            .joinToString("\r\n", postfix = "\r\n", transform = ::folded)

    private fun escaped(text: String): String = text.trim().replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
        .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n")

    /** Long lines go on in the next one after a space, never in the middle of a character. */
    private fun folded(line: String): String = buildString {
        var bytes = 0
        var i = 0
        while (i < line.length) {
            val pair = line[i].isHighSurrogate() && i + 1 < line.length
            val part = line.substring(i, if (pair) i + 2 else i + 1)
            val size = part.encodeToByteArray().size
            if (bytes + size > LINE_BYTES) {
                append("\r\n ")
                bytes = 1
            }
            append(part)
            bytes += size
            i += part.length
        }
    }

    // ---- Reading

    private class Event(val day: Int?, val minutes: Int?, val title: String, val note: String)

    /**
     * The events of a calendar file as stops. The day comes from the date: counted from [startIso], the first day of
     * the trip, when the events are of that time, else from the first event.
     */
    fun read(text: String, travelId: Int, startIso: String = ""): List<TimelineItem> {
        val events = events(text)
        val known = events.mapNotNull { it.day }
        val start = startIso.trim().takeIf { it.matches(ISO_DATE) }?.let(::epochDay)
        val first = if (start != null && known.isNotEmpty() && known.all { it - start in 0 until MOST_DAYS }) start else known.minOrNull() ?: 0
        return TripAnalyticsEngine.sortTimelineChronologically(events.map { event ->
            TimelineItem(
                travelId = travelId,
                day = ((event.day ?: first) - first + 1).coerceIn(1, 99),
                time = event.minutes?.let(TripAnalyticsEngine::formatTimeMinutes).orEmpty(),
                activity = event.title.take(120),
                note = event.note.take(220)
            )
        })
    }

    private fun events(text: String): List<Event> {
        // A line that starts with a space goes on where the one before it ended.
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').replace("\n ", "").replace("\n\t", "").lines()
        val found = mutableListOf<Event>()
        val values = HashMap<String, String>()
        var inEvent = false
        var within = 0
        for (line in lines) {
            val colon = colonOf(line)
            if (colon <= 0) continue
            val key = line.substring(0, colon).substringBefore(';').trim().uppercase()
            val value = line.substring(colon + 1).trim()
            when {
                key == "BEGIN" && value.equals("VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    within = 0
                    values.clear()
                }
                !inEvent -> Unit
                key == "END" && value.equals("VEVENT", ignoreCase = true) -> {
                    inEvent = false
                    eventOf(values)?.let(found::add)
                }
                // The alarm inside an event has a description of its own.
                key == "BEGIN" -> within++
                key == "END" -> within--
                within == 0 && key !in values -> values[key] = value
            }
        }
        return found
    }

    /** The colon that ends the name; one inside quotes belongs to a parameter. */
    private fun colonOf(line: String): Int {
        var quoted = false
        line.forEachIndexed { i, c -> if (c == '"') quoted = !quoted else if (c == ':' && !quoted) return i }
        return -1
    }

    private fun eventOf(values: Map<String, String>): Event? {
        val title = plain(values["SUMMARY"].orEmpty()).replace('\n', ' ').trim()
        if (title.isEmpty() || values["STATUS"].equals("CANCELLED", ignoreCase = true)) return null
        val start = values["DTSTART"].orEmpty()
        val digits = start.substringBefore('T').filter { it.isDigit() }.takeIf { it.length == 8 }
        val clock = start.substringAfter('T', "").takeWhile { it.isDigit() }.takeIf { it.length >= 4 }
        var day = digits?.let { epochDay("${it.take(4)}-${it.substring(4, 6)}-${it.substring(6)}") }
        var minutes = clock?.let { it.take(2).toInt() * 60 + it.substring(2, 4).toInt() }?.takeIf { it < MINUTES_PER_DAY }
        if (start.endsWith("Z", ignoreCase = true) && day != null && minutes != null) {
            // World time, as Google writes it: "2027/05/02 10:00" on this device.
            val here = platformFormatDateYmdHm((day.toLong() * MINUTES_PER_DAY + minutes) * 60_000L)
            day = epochDay(here.take(10).replace('/', '-'))
            minutes = TripAnalyticsEngine.parseTimeMinutes(here.drop(10))
        }
        val note = listOf(values["LOCATION"], values["DESCRIPTION"]).map { plain(it.orEmpty()).replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }.joinToString(" · ")
        return Event(day, minutes, title, note)
    }

    private fun plain(raw: String): String = Regex("""\\(.)""").replace(raw) { m ->
        if (m.groupValues[1].equals("n", ignoreCase = true)) "\n" else m.groupValues[1]
    }

    // ---- Dates

    private fun two(n: Int) = n.toString().padStart(2, '0')

    /** Days since 1970 of "2027-05-02". */
    fun epochDay(iso: String): Int {
        val month = iso.substring(5, 7).toInt()
        val year = iso.substring(0, 4).toInt() - if (month <= 2) 1 else 0
        val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + iso.substring(8, 10).toInt() - 1
        return year * 365 + year / 4 - year / 100 + year / 400 + dayOfYear - 719468
    }

    /** "20270502" of the days since 1970. */
    private fun date(epochDay: Int): String {
        val z = epochDay + 719468
        val era = z / 146097
        val inEra = z - era * 146097
        val yearOfEra = (inEra - inEra / 1460 + inEra / 36524 - inEra / 146096) / 365
        val dayOfYear = inEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val shifted = (5 * dayOfYear + 2) / 153
        val month = if (shifted < 10) shifted + 3 else shifted - 9
        val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0
        return "${year.toString().padStart(4, '0')}${two(month)}${two(dayOfYear - (153 * shifted + 2) / 5 + 1)}"
    }
}
