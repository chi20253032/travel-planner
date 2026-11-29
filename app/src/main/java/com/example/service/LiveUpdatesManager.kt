package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

object AppNotificationHelper {
    const val CHANNEL_TRIP_LIVE = "trip_live_progress"
    const val CHANNEL_CARE_ALERT = "family_care_alert"
    const val LIVE_NOTIFICATION_ID = 2001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val live = NotificationChannel(
                    CHANNEL_TRIP_LIVE,
                    "旅行ライブ進捗バー",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "進行中の旅程・次のイベントを通知バーに常時表示します"
                }
                val care = NotificationChannel(
                    CHANNEL_CARE_ALERT,
                    "熱中症・水分補給＆安全アラート",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "お子様の水分補給リマインダーや集合通知を表示します"
                }
                nm.createNotificationChannel(live)
                nm.createNotificationChannel(care)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showCareAlert(context: Context, title: String, body: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pendingIntent = launchIntent?.let {
                PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val builder = NotificationCompat.Builder(context, CHANNEL_CARE_ALERT)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            if (pendingIntent != null) builder.setContentIntent(pendingIntent)
            nm.notify((System.currentTimeMillis() % 10000).toInt() + 3000, builder.build())
        }
    }
}

object LiveUpdatesManager {
    fun publishTripLiveUpdate(
        context: Context,
        tripTitle: String,
        nextActivity: String,
        progressPercent: Int
    ) {
        if (!AppNotificationHelper.hasNotificationPermission(context)) return
        AppNotificationHelper.ensureChannels(context)
        runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pendingIntent = launchIntent?.let {
                PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val clamped = progressPercent.coerceIn(0, 100)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val builder = NotificationCompat.Builder(context, AppNotificationHelper.CHANNEL_TRIP_LIVE)
                .setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle("[旅ナビ] $tripTitle ($clamped%)")
                .setContentText("次の予定: $nextActivity")
                .setProgress(100, clamped, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
            if (pendingIntent != null) builder.setContentIntent(pendingIntent)
            nm.notify(AppNotificationHelper.LIVE_NOTIFICATION_ID, builder.build())
        }
    }

    fun cancelTripLiveUpdate(context: Context) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.cancel(AppNotificationHelper.LIVE_NOTIFICATION_ID)
        }
    }
}
