package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.service.LiveUpdatesManager

class LiveUpdateDismissReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_UNPIN_LIVE_UPDATE = "com.example.action.UNPIN_LIVE_UPDATE"
        const val ACTION_DISMISS_LIVE_UPDATE = "com.example.action.DISMISS_LIVE_UPDATE"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_UNPIN_LIVE_UPDATE,
            ACTION_DISMISS_LIVE_UPDATE -> {
                LiveUpdatesManager.onUserDismissedLiveUpdate(context)
            }
        }
    }
}
