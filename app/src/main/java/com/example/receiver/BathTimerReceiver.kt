package com.example.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.i18n.AppLanguage
import com.example.service.AppNotificationHelper

/** Says that the bath has lasted long enough, with the phone locked or the app closed too. */
class BathTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AppNotificationHelper.showCareAlert(
            context.applicationContext,
            intent.getStringExtra(TITLE) ?: return,
            intent.getStringExtra(BODY).orEmpty(),
            AppLanguage.fromCode(intent.getStringExtra(LANGUAGE).orEmpty())
        )
    }

    companion object {
        private const val TITLE = "title"
        private const val BODY = "body"
        private const val LANGUAGE = "language"
        private const val REQUEST_CODE = 2023

        fun schedule(context: Context, atMs: Long, title: String, body: String, language: AppLanguage) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val notice = pending(context, Intent().putExtra(TITLE, title).putExtra(BODY, body).putExtra(LANGUAGE, language.code))
            runCatching { alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, notice) }
                .onFailure { runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, notice) } }
        }

        fun cancel(context: Context) {
            runCatching { context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, Intent())) }
        }

        private fun pending(context: Context, words: Intent): PendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, BathTimerReceiver::class.java).putExtras(words),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
