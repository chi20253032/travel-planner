package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.data.prefs.AppSettingsDataStore
import com.example.service.AppNotificationHelper
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuManager
import com.example.service.TripModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Switches trip mode on trip dates while the app is closed. */
class TripModeAutoReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(MAX_RUN_MS) { check(appContext) }
            } catch (e: Exception) {
                AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Trip auto mode failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun check(context: Context) {
        val settings = AppSettingsDataStore(context)
        val prefs = settings.stateFlow.first()
        if (!prefs.tripAutoMode) return
        schedule(context)
        val language = AppLanguage.fromCode(prefs.appLanguageCode)
        ShizukuManager.initialize(context, language)
        // A freshly started process receives the Shizuku binder a moment later.
        withTimeoutOrNull(BINDER_WAIT_MS) {
            ShizukuManager.state.first { it is ShizukuConnectionState.Connected }
        }
        TripModeController.runAuto(context, settings)?.let { outcome ->
            AppNotificationHelper.showCareAlert(context, "旅行中モード", outcome.message, language)
        }
    }

    companion object {
        private const val ACTION_CHECK = "com.example.action.TRIP_MODE_AUTO_CHECK"
        private const val REQUEST_CODE = 2021
        private const val MAX_RUN_MS = 50_000L
        private const val BINDER_WAIT_MS = 4_000L
        private const val CHECK_INTERVAL_HOURS = 6
        private val HANDLED_ACTIONS = setOf(
            ACTION_CHECK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        )

        /** 00:05, 06:05, 12:05 or 18:05 local time, whichever comes next. */
        internal fun nextCheck(now: ZonedDateTime): ZonedDateTime {
            val first = now.truncatedTo(ChronoUnit.DAYS).plusMinutes(5)
            return generateSequence(first) { it.plusHours(CHECK_INTERVAL_HOURS.toLong()) }.first { it.isAfter(now) }
        }

        fun schedule(context: Context) {
            runCatching {
                val alarms = context.getSystemService(AlarmManager::class.java) ?: return
                alarms.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextCheck(ZonedDateTime.now()).toInstant().toEpochMilli(),
                    pendingIntent(context)
                )
            }
        }

        fun cancel(context: Context) {
            runCatching { context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context)) }
        }

        private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, TripModeAutoReceiver::class.java).setAction(ACTION_CHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
