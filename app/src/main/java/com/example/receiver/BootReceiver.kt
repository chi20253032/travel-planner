package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.service.ShioriServerService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            runCatching {
                val prefs = context.getSharedPreferences("family_travel_settings", Context.MODE_PRIVATE)
                if (prefs.getBoolean("auto_start_shiori_server", false)) {
                    ShioriServerService.start(context)
                }
            }
        }
    }
}
