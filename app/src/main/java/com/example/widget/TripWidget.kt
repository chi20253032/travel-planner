package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import com.example.data.db.AppDatabase
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripGlance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** The next stop, the days that are left and today's water on the home screen. */
open class TripWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_DRINK -> work(context) { AppSettingsDataStore(it).addHydration(DRINK_ML); refresh(it) }
            ACTION_REFRESH, AppWidgetManager.ACTION_APPWIDGET_UPDATE, AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED -> work(context, ::refresh)
        }
    }

    private fun work(context: Context, block: suspend (Context) -> Unit) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) { block(app) }
            } catch (e: Exception) {
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Widget failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_DRINK = "com.example.action.WIDGET_DRINK"
        private const val ACTION_REFRESH = "com.example.action.WIDGET_REFRESH"
        private const val DRINK_ML = 150

        /** Draws every widget anew; does nothing when none is on the home screen. */
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            fun ids(kind: Class<*>) = manager.getAppWidgetIds(ComponentName(context, kind))
            val large = ids(TripWidget::class.java)
            val small = ids(SmallTripWidget::class.java)
            val packing = ids(PackingWidget::class.java)
            if (large.isEmpty() && small.isEmpty() && packing.isEmpty()) return
            val prefs = AppSettingsDataStore(context).stateFlow.first()
            val language = AppLanguage.fromCode(prefs.appLanguageCode)
            val dao = AppDatabase.getDatabase(context).travelDao()
            val now = LocalTime.now()
            val glance = TripGlance.of(dao.getAllTravelPlans().first(), dao.getAllTimelineItemsOnce(), now.hour * 60 + now.minute)
            if (large.isNotEmpty()) manager.updateAppWidget(large, views(context, glance, prefs.hydrationMl, prefs.hydrationTargetMl, language))
            if (small.isNotEmpty()) manager.updateAppWidget(small, SmallTripWidget.views(context, glance, language))
            if (packing.isNotEmpty()) {
                val things = glance.planId?.let { dao.getChecklistForTravel(it).first() }.orEmpty()
                manager.updateAppWidget(packing, PackingWidget.views(context, things, language))
            }
            scheduleNext(context, glance)
        }

        internal fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        internal fun views(context: Context, glance: TripGlance, drunkMl: Int, targetMl: Int, language: AppLanguage): RemoteViews {
            // The launcher takes the largest that fits. Below that height there is no room for all four lines.
            return RemoteViews(
                mapOf(
                    SizeF(110f, 110f) to views(context, glance, drunkMl, targetMl, language, small = true),
                    SizeF(110f, 180f) to views(context, glance, drunkMl, targetMl, language, small = false)
                )
            )
        }

        internal fun views(context: Context, glance: TripGlance, drunkMl: Int, targetMl: Int, language: AppLanguage, small: Boolean): RemoteViews {
            fun say(text: String) = SaidText.say(text, language)
            return RemoteViews(context.packageName, R.layout.widget_trip).apply {
                if (small) {
                    val edge = context.resources.displayMetrics.density
                    setViewVisibility(R.id.widget_title, View.GONE)
                    setTextViewTextSize(R.id.widget_headline, TypedValue.COMPLEX_UNIT_SP, 18f)
                    setTextViewTextSize(R.id.widget_next, TypedValue.COMPLEX_UNIT_SP, 13f)
                    setInt(R.id.widget_next, "setMaxLines", 1)
                    setViewPadding(R.id.widget_root, (16 * edge).toInt(), (8 * edge).toInt(), (16 * edge).toInt(), (8 * edge).toInt())
                }
                setTextViewText(R.id.widget_title, say(glance.title))
                setTextViewText(R.id.widget_headline, say(glance.headline))
                setTextViewText(R.id.widget_next, say(glance.next))
                setTextViewText(R.id.widget_water, say("水分 $drunkMl / $targetMl ml").let { if (small) it.substringBefore(" /") else it })
                if (small) setTextViewText(R.id.widget_drink, "+$DRINK_ML")
                setProgressBar(R.id.widget_water_bar, targetMl.coerceAtLeast(1), drunkMl.coerceIn(0, targetMl.coerceAtLeast(1)), false)
                setContentDescription(R.id.widget_drink, say("${DRINK_ML}ml 飲んだ"))
                setOnClickPendingIntent(R.id.widget_root, openApp(context))
                setOnClickPendingIntent(R.id.widget_drink, broadcast(context, ACTION_DRINK))
            }
        }

        private fun broadcast(context: Context, action: String) = PendingIntent.getBroadcast(
            context, 0, Intent(context, TripWidget::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /** Comes back when the next stop has begun, or else just after midnight. No exact alarm, so it costs no battery. */
        private fun scheduleNext(context: Context, glance: TripGlance) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now()
            val midnight = today.plusDays(1).atTime(0, 1)
            val at = glance.changesAtMinutes?.let { today.atStartOfDay().plusMinutes(it + 1L) }?.takeIf { it < midnight } ?: midnight
            context.getSystemService(AlarmManager::class.java)
                ?.set(AlarmManager.RTC, at.atZone(zone).toInstant().toEpochMilli(), broadcast(context, ACTION_REFRESH))
        }
    }
}
