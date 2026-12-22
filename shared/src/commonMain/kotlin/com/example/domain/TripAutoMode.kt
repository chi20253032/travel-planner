package com.example.domain

import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId

sealed interface TripAutoAction {
    data object None : TripAutoAction
    /** Trip mode is already on during a trip: remember the trip so it can end with it. */
    data class Adopt(val tripKey: String) : TripAutoAction
    data class TurnOn(val tripKey: String, val plan: TravelPlan) : TripAutoAction
    data object TurnOff : TripAutoAction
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
    private val DAYS = Regex("""(\d+)\s*(?:日|天|일|days?|tage?|jours?|d[ií]as?)""", RegexOption.IGNORE_CASE)
    private val NIGHTS = Regex("""(\d+)\s*(?:泊|晚|박|nights?|nächte?|nuits?|noches?|noites?)""", RegexOption.IGNORE_CASE)

    fun tripLengthDays(label: String): Int {
        val text = label.map { if (it in '０'..'９') '0' + (it - '０') else it }.joinToString("")
        val days = DAYS.find(text)?.groupValues?.get(1)?.toIntOrNull()
            ?: NIGHTS.find(text)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
            ?: text.trim().toIntOrNull()
            ?: 1
        return days.coerceIn(1, MAX_TRIP_DAYS)
    }

    fun tripKey(plan: TravelPlan): String = "${plan.syncId}|${plan.startDateString.trim()}"

    fun ongoingTrip(
        plans: List<TravelPlan>,
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TravelPlan? = plans
        .filter { plan ->
            val until = daysUntil(plan.startDateString)
            plan.reservationStatus != UNDECIDED_STATUS &&
                until != null && -until in 0L until tripLengthDays(plan.days).toLong()
        }
        .minByOrNull { tripKey(it) }

    fun decide(
        prefs: AppPreferencesState,
        plans: List<TravelPlan>,
        phoneReachable: Boolean,
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TripAutoAction {
        if (!prefs.tripAutoMode) return TripAutoAction.None
        val trip = ongoingTrip(plans, daysUntil)
        val key = trip?.let { tripKey(it) }
        return when {
            prefs.tripModeEnabled && key == null ->
                if (prefs.tripAutoActiveKey.isNotBlank()) TripAutoAction.TurnOff else TripAutoAction.None
            prefs.tripModeEnabled && key != null && prefs.tripAutoActiveKey != key -> TripAutoAction.Adopt(key)
            prefs.tripModeEnabled ->
                if (phoneReachable && prefs.tripModeSnapshotJson.isBlank()) TripAutoAction.ApplyToPhone else TripAutoAction.None
            trip != null && key != null && prefs.tripAutoSuppressedKey != key -> TripAutoAction.TurnOn(key, trip)
            phoneReachable && prefs.tripModeSnapshotJson.isNotBlank() -> TripAutoAction.RestorePhone
            else -> TripAutoAction.None
        }
    }

    /** Preset used when trip mode starts by itself: the last one the user picked, else the gentlest. */
    fun autoPreset(prefs: AppPreferencesState): TripModePreset =
        TripModePreset.fromCode(prefs.tripAutoPreset).takeIf { it != TripModePreset.OFF } ?: TripModePreset.UI_ONLY
}

/** The app's own look while trip mode is on. The user's saved theme is never modified. */
fun AppPreferencesState.withTripAppUi(): AppPreferencesState =
    if (tripModeEnabled && tripAppTheme) {
        copy(themeId = ExpressiveThemeId.SUNSET_RESORT, fontScale = maxOf(fontScale, 1.08f))
    } else {
        this
    }
