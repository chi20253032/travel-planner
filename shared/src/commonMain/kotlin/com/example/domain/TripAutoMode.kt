package com.example.domain

import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState

sealed interface TripAutoAction {
    data object None : TripAutoAction
    /** Trip mode is already on during a trip: remember the trip so it can end with it. */
    data class Adopt(val tripKey: String) : TripAutoAction
    data class TurnOn(val tripKey: String, val plan: TravelPlan) : TripAutoAction
    data object TurnOff : TripAutoAction
    /** The situation changed (moving, evening, low battery...) and the smart mode follows it. */
    data class SwitchTo(val preset: TripModePreset) : TripAutoAction
    /** Trip mode is on in the app but the phone was unreachable: apply it to the phone now. */
    data object ApplyToPhone : TripAutoAction
    /** Trip mode is off but the phone still has its settings: restore them now. */
    data object RestorePhone : TripAutoAction
}

/** Decides when trip mode turns itself on and off from the dates of the saved plans. */
object TripAutoMode {
    private const val MAX_TRIP_DAYS = 60
    /** Ideas and templates carry a placeholder date, so they never start trip mode. */
    private const val UNDECIDED_STATUS = "検討中"
    private const val TRANSIT_LEAD_MINUTES = 10
    private const val MAX_TRANSIT_MINUTES = 240
    private const val LAST_TRANSIT_MINUTES = 60
    private const val BATTERY_ENTER_PERCENT = 20
    private const val BATTERY_LEAVE_PERCENT = 30
    private const val NIGHT_START_MINUTES = 22 * 60
    private const val NIGHT_END_MINUTES = 6 * 60
    private val TRANSIT_WORDS = Regex(
        TripRide.BY_NUMBER + "|新幹線|電車|列車|特急|バス(?!タオル|ルーム)|飛行機|フライト|空港|高速道路|ドライブ|移動|乗車|搭乗|出発|フェリー|タクシー|レンタカー|" +
            """\b(?:train|flight|airport|bus|ferry|taxi|drive|departure|depart)\b""",
        RegexOption.IGNORE_CASE
    )
    private val DAYS = Regex("""(\d+)\s*(?:日|天|일|days?|tage?|jours?|d[ií]as?)""", RegexOption.IGNORE_CASE)
    private val KANJI_COUNT = Regex("([一二三四五六七八九十]+)\\s*([泊日])")
    private val NIGHTS = Regex("""(\d+)\s*(?:泊|晚|박|nights?|nächte?|nuits?|noches?|noites?)""", RegexOption.IGNORE_CASE)

    fun tripLengthDays(label: String): Int {
        val plain = label.map { if (it in '０'..'９') '0' + (it - '０') else it }.joinToString("")
        // "一泊二日", "十日間"
        val text = KANJI_COUNT.replace(plain) { m -> SpokenPlan.number(m.groupValues[1])?.let { "$it${m.groupValues[2]}" } ?: m.value }
        val days = DAYS.find(text)?.groupValues?.get(1)?.toIntOrNull()
            ?: NIGHTS.find(text)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
            ?: text.trim().toIntOrNull()
            ?: 1
        return days.coerceIn(1, MAX_TRIP_DAYS)
    }

    fun tripKey(plan: TravelPlan): String = "${plan.syncId}|${plan.startDateString.trim()}"

    fun isDecided(plan: TravelPlan): Boolean = plan.reservationStatus != UNDECIDED_STATUS

    /** [timeline] may hold the stops of any trip. A trip lasts as long as its stops do, even past its label. */
    fun ongoingTrip(
        plans: List<TravelPlan>,
        timeline: List<TimelineItem> = emptyList(),
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TravelPlan? = plans
        .filter { plan ->
            val until = daysUntil(plan.startDateString)
            isDecided(plan) &&
                until != null && -until in 0L until TripDay.length(plan, timeline.filter { it.travelId == plan.id }).toLong()
        }
        .minByOrNull { tripKey(it) }

    fun decide(
        prefs: AppPreferencesState,
        plans: List<TravelPlan>,
        phoneReachable: Boolean,
        smartPreset: TripModePreset? = null,
        timeline: List<TimelineItem> = emptyList(),
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TripAutoAction {
        if (!prefs.tripAutoMode && !prefs.tripSmartMode) return TripAutoAction.None
        val byDate = prefs.tripAutoMode
        val trip = ongoingTrip(plans, timeline, daysUntil)
        val key = trip?.let { tripKey(it) }
        return when {
            byDate && prefs.tripModeEnabled && key == null && prefs.tripAutoActiveKey.isNotBlank() -> TripAutoAction.TurnOff
            byDate && prefs.tripModeEnabled && key != null && prefs.tripAutoActiveKey != key -> TripAutoAction.Adopt(key)
            prefs.tripModeEnabled && prefs.tripSmartMode && smartPreset != null &&
                smartPreset.code != prefs.tripModePreset -> TripAutoAction.SwitchTo(smartPreset)
            prefs.tripModeEnabled ->
                if (phoneReachable && !isPhoneUpToDate(prefs)) TripAutoAction.ApplyToPhone else TripAutoAction.None
            byDate && trip != null && key != null && prefs.tripAutoSuppressedKey != key -> TripAutoAction.TurnOn(key, trip)
            phoneReachable && prefs.tripModeSnapshotJson.isNotBlank() -> TripAutoAction.RestorePhone
            else -> TripAutoAction.None
        }
    }

    private fun isPhoneUpToDate(prefs: AppPreferencesState): Boolean =
        prefs.tripModeSnapshotJson.isNotBlank() &&
            prefs.tripPhoneApplied == prefs.tripLook.signature(TripModePreset.fromCode(prefs.tripModePreset))

    /** Day number of [plan] today, starting at 1. */
    fun dayNumber(plan: TravelPlan, daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate): Int? =
        daysUntil(plan.startDateString)?.let { (1 - it).toInt() }

    private const val MINUTES_PER_DAY = 24 * 60

    /** Timed stops with minutes counted from midnight of day 1, so "25:00" and overnight rides work. */
    private fun timedStops(timeline: List<TimelineItem>): List<Pair<Int, TimelineItem>> = timeline
        .mapNotNull { item ->
            TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { (item.day - 1) * MINUTES_PER_DAY + it to item }
        }
        .sortedBy { it.first }

    private fun isMoving(day: Int, nowMinutes: Int, timeline: List<TimelineItem>): Boolean {
        val now = (day - 1) * MINUTES_PER_DAY + nowMinutes
        val stops = timedStops(timeline)
        val index = stops.indexOfLast { it.first - TRANSIT_LEAD_MINUTES <= now }
        if (index < 0 || !TRANSIT_WORDS.containsMatchIn(stops[index].second.activity)) return false
        val start = stops[index].first
        val end = stops.getOrNull(index + 1)?.first?.coerceAtMost(start + MAX_TRANSIT_MINUTES) ?: (start + LAST_TRANSIT_MINUTES)
        return now < end
    }

    /**
     * Best preset for the current moment. Low battery wins, then being on the move, then the night.
     * [day] is null when no trip is under way; [batteryPercent] is negative when unknown.
     */
    fun smartPreset(
        current: TripModePreset,
        day: Int?,
        timeline: List<TimelineItem>,
        nowMinutes: Int,
        batteryPercent: Int,
        charging: Boolean
    ): TripModePreset {
        // Leaves saving a little later than it enters, so it does not flip back and forth.
        val lowLimit = if (current == TripModePreset.BATTERY_SAVER) BATTERY_LEAVE_PERCENT else BATTERY_ENTER_PERCENT
        return when {
            !charging && batteryPercent in 0..lowLimit -> TripModePreset.BATTERY_SAVER
            day != null && isMoving(day, nowMinutes, timeline) -> TripModePreset.TRANSIT_BALANCED
            nowMinutes >= NIGHT_START_MINUTES || nowMinutes < NIGHT_END_MINUTES -> TripModePreset.NIGHT_REST
            else -> TripModePreset.OUTDOOR_ACTIVE
        }
    }

    /** For example "2日目／全3日 ・ 次 14:00 清水寺", or null when no trip is under way. */
    fun progressLabel(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        nowMinutes: Int,
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): String? {
        if (plan == null || ongoingTrip(listOf(plan), timeline, daysUntil) == null) return null
        val day = dayNumber(plan, daysUntil) ?: return null
        val now = (day - 1) * MINUTES_PER_DAY + nowMinutes
        val next = timedStops(timeline).firstOrNull { it.first > now }?.second
        val nextText = when {
            next == null -> "この先の予定はありません"
            next.day == day -> "次 ${next.time} ${next.activity}"
            else -> "次 ${next.day}日目 ${next.time} ${next.activity}"
        }
        return "${day}日目／全${TripDay.length(plan, timeline)}日 ・ $nextText"
    }

    /** Preset used when trip mode starts by itself: the last one the user picked, else the gentlest. */
    fun autoPreset(prefs: AppPreferencesState): TripModePreset =
        TripModePreset.fromCode(prefs.tripAutoPreset).takeIf { it != TripModePreset.OFF } ?: TripModePreset.UI_ONLY
}
