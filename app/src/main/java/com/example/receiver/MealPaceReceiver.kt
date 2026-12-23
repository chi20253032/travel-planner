package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.i18n.AppLanguage
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.MealGuard
import com.example.service.AppNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Reminds the user to pause partway through a meal, even when the app is closed. */
class MealPaceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val startedAt = intent.getLongExtra(EXTRA_STARTED_AT, 0L)
        if (startedAt <= 0L) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val prefs = AppSettingsDataStore(appContext).stateFlow.first()
                    // The meal may have been logged or cancelled in the meantime.
                    if (prefs.mealStartedAtMs == startedAt && MealGuard.isEating(startedAt, System.currentTimeMillis())) {
                        AppNotificationHelper.showCareAlert(
                            appContext, MealGuard.PACE_TITLE, MealGuard.PACE_BODY, AppLanguage.fromCode(prefs.appLanguageCode)
                        )
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val EXTRA_STARTED_AT = "started_at"
        private const val REQUEST_CODE = 2022
        /** Without a window of its own Android may deliver a 15 minute alarm over 10 minutes late. */
        private const val WINDOW_MS = 60_000L

        fun schedule(context: Context, startedAtMs: Long) {
            runCatching {
                context.getSystemService(AlarmManager::class.java)?.setWindow(
                    AlarmManager.RTC_WAKEUP,
                    startedAtMs + MealGuard.PACE_REMINDER_MS,
                    WINDOW_MS,
                    pendingIntent(context, startedAtMs)
                )
            }
        }

        fun cancel(context: Context) {
            runCatching { context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context, 0L)) }
        }

        private fun pendingIntent(context: Context, startedAtMs: Long): PendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, MealPaceReceiver::class.java).putExtra(EXTRA_STARTED_AT, startedAtMs),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
