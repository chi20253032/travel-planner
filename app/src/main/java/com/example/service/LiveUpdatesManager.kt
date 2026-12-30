package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.ServiceStrings
import com.example.data.models.ChecklistItem
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.domain.TripDay
import com.example.receiver.LiveUpdateDismissReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppNotificationHelper {
    const val CHANNEL_TRIP_LIVE = "trip_live_progress_v2"
    const val CHANNEL_CARE_ALERT = "family_care_alert"
    const val LIVE_NOTIFICATION_ID = 2001

    fun ensureChannels(context: Context, language: AppLanguage = AppLanguage.JA) {
        val s = AppLocalization.stringsFor(language).services
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            // Android 16 Live Updates require channel importance != IMPORTANCE_MIN.
            // Use IMPORTANCE_DEFAULT with silent sound/vibration so notifications qualify for
            // promoted ongoing status chips without buzzing on every progress refresh.
            val live = NotificationChannel(
                CHANNEL_TRIP_LIVE,
                s.liveChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = s.liveChannelDesc
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            val care = NotificationChannel(
                CHANNEL_CARE_ALERT,
                s.alertChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = s.alertChannelDesc
            }
            nm.createNotificationChannel(live)
            nm.createNotificationChannel(care)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun showCareAlert(
        context: Context,
        title: String,
        body: String,
        language: AppLanguage = AppLanguage.JA
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context, language)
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
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            if (pendingIntent != null) builder.setContentIntent(pendingIntent)
            nm.notify((System.currentTimeMillis() % 10000).toInt() + 3000, builder.build())
        }
    }
}

object LiveUpdatesManager {
    private const val EXTRA_TRIP_ID = "trip_id"
    private val _isLiveUpdateActive = MutableStateFlow(false)
    val isLiveUpdateActive: StateFlow<Boolean> = _isLiveUpdateActive.asStateFlow()

    private val _isPromotedEligible = MutableStateFlow(false)
    val isPromotedEligible: StateFlow<Boolean> = _isPromotedEligible.asStateFlow()

    private val _canPostPromoted = MutableStateFlow(false)
    val canPostPromoted: StateFlow<Boolean> = _canPostPromoted.asStateFlow()

    fun isAndroid16LiveUpdatesSupported(): Boolean = Build.VERSION.SDK_INT >= 36

    fun canPostPromotedLiveUpdates(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.canPostPromotedNotifications() == true
        }.getOrDefault(false)
    }

    fun refreshPromotedPermissionState(context: Context): Boolean {
        val allowed = canPostPromotedLiveUpdates(context)
        _canPostPromoted.value = allowed
        if (!allowed) {
            _isPromotedEligible.value = false
        }
        return allowed
    }

    fun openPromotedNotificationSettings(context: Context) {
        runCatching {
            val action = if (Build.VERSION.SDK_INT >= 36) {
                Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS
            } else {
                Settings.ACTION_APP_NOTIFICATION_SETTINGS
            }
            val intent = Intent(action).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
        }
    }

    /** The trip that the notice on screen is about, also one that was left there by an earlier run of the app; null when there is none. */
    fun shownTripId(context: Context): Int? = runCatching {
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.id == AppNotificationHelper.LIVE_NOTIFICATION_ID }
            ?.notification?.extras?.getInt(EXTRA_TRIP_ID, -1)?.takeIf { it > 0 }
    }.getOrNull()

    /** The notice outlives the app, so a fresh start has to find out that it is still there. */
    fun noticeWhatIsShown(context: Context) {
        if (shownTripId(context) != null) _isLiveUpdateActive.value = true
    }

    /** Shows what comes next on [plan] at this moment. */
    fun publishTrip(context: Context, plan: TravelPlan, timeline: List<TimelineItem>, checklist: List<ChecklistItem>, language: AppLanguage): Boolean {
        val pct = if (checklist.isEmpty()) 0 else (checklist.count { it.isChecked } * 100) / checklist.size
        val next = TripDay.upcoming(plan, timeline)
        val step = 100 / (timeline.size + 1)
        return publishTripLiveUpdate(
            context = context,
            tripTitle = plan.title,
            nextActivity = next?.let { "${it.time} ${it.activity}".trim() }.orEmpty(),
            progressPercent = pct,
            shortChipText = next?.time?.trim()?.takeIf { it.isNotEmpty() && it.length <= 6 } ?: "${pct}%",
            milestonePositions = if (timeline.size >= 2) (1..timeline.size.coerceAtMost(5)).map { (it * step).coerceIn(5, 95) } else emptyList(),
            language = language,
            tripId = plan.id
        )
    }

    /**
     * Publishes an Android 16 promoted Live Update (Notification.ProgressStyle + status chip)
     * on API 36+, and gracefully falls back to a standard ongoing progress notification on API 33-35.
     */
    fun publishTripLiveUpdate(
        context: Context,
        tripTitle: String,
        nextActivity: String,
        progressPercent: Int,
        shortChipText: String = "",
        milestonePositions: List<Int> = emptyList(),
        language: AppLanguage = AppLanguage.JA,
        tripId: Int = 0
    ): Boolean {
        if (!AppNotificationHelper.hasNotificationPermission(context)) {
            _isLiveUpdateActive.value = false
            return false
        }
        val s = AppLocalization.stringsFor(language).services
        AppNotificationHelper.ensureChannels(context, language)
        val clamped = progressPercent.coerceIn(0, 100)
        val safeTitle = tripTitle.ifBlank { s.defaultPlanTitle }
        val safeNext = nextActivity.ifBlank { s.liveWaitingTimeline }
        val chipText = buildShortChipText(clamped, shortChipText)

        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            val contentIntent = createLaunchPendingIntent(context)
            val unpinIntent = createActionPendingIntent(
                context = context,
                action = LiveUpdateDismissReceiver.ACTION_UNPIN_LIVE_UPDATE,
                requestCode = 2011
            )
            val dismissIntent = createActionPendingIntent(
                context = context,
                action = LiveUpdateDismissReceiver.ACTION_DISMISS_LIVE_UPDATE,
                requestCode = 2012
            )

            val notification: Notification = if (Build.VERSION.SDK_INT >= 36) {
                buildAndroid16LiveUpdateNotification(
                    context = context,
                    services = s,
                    title = safeTitle,
                    nextActivity = safeNext,
                    progress = clamped,
                    shortChipText = chipText,
                    milestonePositions = milestonePositions,
                    contentIntent = contentIntent,
                    unpinIntent = unpinIntent,
                    dismissIntent = dismissIntent
                )
            } else {
                buildCompatOngoingNotification(
                    context = context,
                    services = s,
                    title = safeTitle,
                    nextActivity = safeNext,
                    progress = clamped,
                    contentIntent = contentIntent,
                    unpinIntent = unpinIntent,
                    dismissIntent = dismissIntent
                )
            }

            notification.extras.putInt(EXTRA_TRIP_ID, tripId)
            nm.notify(AppNotificationHelper.LIVE_NOTIFICATION_ID, notification)
            _isLiveUpdateActive.value = true
            val canPromoteNow = canPostPromotedLiveUpdates(context)
            _canPostPromoted.value = canPromoteNow
            _isPromotedEligible.value = if (Build.VERSION.SDK_INT >= 36) {
                runCatching {
                    notification.hasPromotableCharacteristics() && canPromoteNow
                }.getOrDefault(false)
            } else {
                false
            }
            AppDiagnosticsLog.info(
                DiagnosticCategory.SYSTEM,
                "LiveUpdate updated (API ${Build.VERSION.SDK_INT}, progress=${clamped}%, promoted=${_isPromotedEligible.value})"
            )
            true
        }.getOrElse {
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "LiveUpdate failed: $it")
            false
        }
    }

    @RequiresApi(36)
    private fun buildAndroid16LiveUpdateNotification(
        context: Context,
        services: ServiceStrings,
        title: String,
        nextActivity: String,
        progress: Int,
        shortChipText: String,
        milestonePositions: List<Int>,
        contentIntent: PendingIntent?,
        unpinIntent: PendingIntent,
        dismissIntent: PendingIntent
    ): Notification {
        val segments = buildList {
            if (progress > 0) {
                add(Notification.ProgressStyle.Segment(progress).setColor(Color.rgb(79, 70, 229)))
            }
            val remaining = 100 - progress
            if (remaining > 0) {
                add(Notification.ProgressStyle.Segment(remaining).setColor(Color.rgb(148, 163, 184)))
            }
        }
        val points = milestonePositions
            .map { it.coerceIn(1, 99) }
            .distinct()
            .sorted()
            .take(5)
            .map { pos ->
                val color = if (pos <= progress) Color.rgb(16, 185, 129) else Color.rgb(245, 158, 11)
                Notification.ProgressStyle.Point(pos).setColor(color)
            }

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(false)
            .setProgress(progress)
            .setProgressTrackerIcon(Icon.createWithResource(context, android.R.drawable.ic_menu_directions))
            .setProgressSegments(segments)
            .apply {
                if (points.isNotEmpty()) {
                    setProgressPoints(points)
                }
            }

        val unpinAction = Notification.Action.Builder(
            Icon.createWithResource(context, android.R.drawable.ic_menu_close_clear_cancel),
            services.liveActionUnpin,
            unpinIntent
        ).build()

        val builder = Notification.Builder(context, AppNotificationHelper.CHANNEL_TRIP_LIVE)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setSubText(services.liveTitlePrefix)
            .setContentTitle(title)
            .setContentText(services.liveNextPrefixFmt.format(nextActivity))
            .setStyle(progressStyle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setDeleteIntent(dismissIntent)
            .addAction(unpinAction)

        // The first Android 16 lacks the method for this, and without a care for that no notice came at all.
        builder.addExtras(android.os.Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
        try {
            builder.setShortCriticalText(shortChipText)
        } catch (e: NoSuchMethodError) {
            AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "LiveUpdate without its chip: ${e.message}")
        }

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }
        return builder.build()
    }

    private fun buildCompatOngoingNotification(
        context: Context,
        services: ServiceStrings,
        title: String,
        nextActivity: String,
        progress: Int,
        contentIntent: PendingIntent?,
        unpinIntent: PendingIntent,
        dismissIntent: PendingIntent
    ): Notification {
        val builder = NotificationCompat.Builder(context, AppNotificationHelper.CHANNEL_TRIP_LIVE)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setSubText(services.liveTitlePrefix)
            .setContentTitle("$title ($progress%)")
            .setContentText(services.liveNextPrefixFmt.format(nextActivity))
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setDeleteIntent(dismissIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, services.liveActionUnpin, unpinIntent)

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }
        return builder.build()
    }

    fun cancelTripLiveUpdate(context: Context) {
        _isLiveUpdateActive.value = false
        _isPromotedEligible.value = false
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.cancel(AppNotificationHelper.LIVE_NOTIFICATION_ID)
        }
    }

    fun onUserDismissedLiveUpdate(context: Context) {
        cancelTripLiveUpdate(context)
        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "LiveUpdate notification dismissed by user")
    }

    internal fun buildShortChipText(progress: Int, preferredShortText: String): String {
        val cleaned = preferredShortText.trim()
        if (cleaned.isNotEmpty() && cleaned.length <= 6) {
            return cleaned
        }
        return "${progress.coerceIn(0, 100)}%"
    }

    private fun createLaunchPendingIntent(context: Context): PendingIntent? {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            2010,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createActionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LiveUpdateDismissReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
