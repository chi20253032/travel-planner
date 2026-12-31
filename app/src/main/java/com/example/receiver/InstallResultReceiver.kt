package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.service.AppUpdateManager
import com.example.service.PackageInstall

/** What the phone's installer says about an update of this app. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val question = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
            AppUpdateManager.onInstallQuestion(context.applicationContext, question)
            return
        }
        val result = PackageInstall.Result.of(status)
        if (result != PackageInstall.Result.DONE && result != PackageInstall.Result.DECLINED) {
            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Install: $status ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
        }
        AppUpdateManager.onInstallEnded(result)
    }
}
