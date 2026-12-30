package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.data.db.AppDatabase
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripAutoMode
import com.example.domain.TripForecast
import com.example.domain.TripReminder
import com.example.ui.viewmodel.savedForecast
import com.example.domain.TripReminders
import com.example.domain.TripAnalyticsEngine
import com.example.service.AppNotificationHelper
import com.example.service.LiveUpdatesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Sends the notices of [TripReminders] during a trip, with the app closed too. */
class TripReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) { run(appContext) }
            } catch (e: Exception) {
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Trip reminder failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun run(context: Context) {
        val prefs = AppSettingsDataStore(context).stateFlow.first()
        val dao = AppDatabase.getDatabase(context).travelDao()
        val plans = dao.getAllTravelPlans().first()
        val timeline = dao.getAllTimelineItemsOnce()
        if (prefs.tripReminders) {
            val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val notices = due(plans, timeline, now, store.getLong(KEY_HANDLED, 0L), forecast = savedForecast(context))
            store.edit().putLong(KEY_HANDLED, now).commit()
            notices.forEach {
                AppNotificationHelper.showCareAlert(context, it.title, it.body, AppLanguage.fromCode(prefs.appLanguageCode))
                delay(20) // showCareAlert numbers its notices by the clock
            }
        }
        // The notice that stays on screen would otherwise go on naming a stop that has passed.
        LiveUpdatesManager.shownTripId(context)?.let { id -> plans.find { it.id == id } }?.let { plan ->
            val stops = TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter { it.travelId == plan.id })
            LiveUpdatesManager.publishTrip(context, plan, stops, dao.getChecklistForTravel(plan.id).first(), AppLanguage.fromCode(prefs.appLanguageCode))
        }
        schedule(context, plans, timeline, prefs.tripReminders)
    }

    companion object {
        private const val ACTION_REMIND = "com.example.action.TRIP_REMINDER"
        private const val REQUEST_CODE = 2023
        private const val STORE = "trip_reminders"
        private const val KEY_HANDLED = "handled_until_ms"
        private val HANDLED_ACTIONS = setOf(
            ACTION_REMIND,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        )

        private fun all(plans: List<TravelPlan>, timeline: List<TimelineItem>, zone: ZoneId, forecast: TripForecast? = null): List<Pair<Long, TripReminder>> =
            plans.filter(TripAutoMode::isDecided).flatMap { plan ->
                val start = runCatching { LocalDate.parse(com.example.domain.TripDates.kept(plan.startDateString)) }.getOrNull() ?: return@flatMap emptyList()
                TripReminders.forTrip(plan, timeline.filter { it.travelId == plan.id }, forecast).map { reminder ->
                    val at: ZonedDateTime = start.plusDays(reminder.minute / 1440L)
                        .atTime(reminder.minute % 1440 / 60, reminder.minute % 60).atZone(zone)
                    at.toInstant().toEpochMilli() to reminder
                }
            }.sortedBy { it.first }

        internal fun due(
            plans: List<TravelPlan>,
            timeline: List<TimelineItem>,
            nowMs: Long,
            handledMs: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            forecast: TripForecast? = null
        ): List<TripReminder> = all(plans, timeline, zone, forecast)
            .filter { (at, _) -> at in (nowMs - TripReminders.MAX_LATE_MINUTES * 60_000L)..nowMs && at > handledMs }
            .map { it.second }

        internal fun nextTime(
            plans: List<TravelPlan>,
            timeline: List<TimelineItem>,
            nowMs: Long,
            zone: ZoneId = ZoneId.systemDefault()
        ): Long? = all(plans, timeline, zone).firstOrNull { it.first > nowMs }?.first

        /** Sets the alarm for the next notice, replacing the one set before. */
        fun schedule(context: Context, plans: List<TravelPlan>, timeline: List<TimelineItem>, enabled: Boolean) {
            runCatching {
                val alarms = context.getSystemService(AlarmManager::class.java) ?: return
                val intent = PendingIntent.getBroadcast(
                    context,
                    REQUEST_CODE,
                    Intent(context, TripReminderReceiver::class.java).setAction(ACTION_REMIND),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val at = if (enabled) nextTime(plans, timeline, System.currentTimeMillis()) else null
                when {
                    at == null -> alarms.cancel(intent)
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms() ->
                        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                    else -> alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                }
            }
        }
    }
}
