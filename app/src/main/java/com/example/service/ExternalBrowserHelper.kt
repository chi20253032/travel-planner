package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.prefs.AppPreferencesState

object ExternalBrowserHelper {

    /**
     * Opens a URL obeying user browser preferences:
     * - When [AppPreferencesState.disableInAppBrowser] is true or
     *   [AppPreferencesState.useDefaultExternalBrowser] is true,
     *   routes directly to the OS default external browser via ACTION_VIEW.
     */
    fun openUrl(
        context: Context,
        title: String,
        url: String,
        prefs: AppPreferencesState,
        onOpenInApp: (String, String) -> Unit,
        onFeedback: (String) -> Unit
    ) {
        val safeUrl = url.trim()
        if (safeUrl.isBlank()) {
            onFeedback("有効なURLが見つかりません")
            return
        }
        val normalizedUrl = if (safeUrl.startsWith("http://") || safeUrl.startsWith("https://")) {
            safeUrl
        } else {
            "https://$safeUrl"
        }

        if (prefs.disableInAppBrowser || prefs.useDefaultExternalBrowser) {
            val launched = launchSystemBrowser(context, normalizedUrl)
            if (!launched) {
                onFeedback("標準ブラウザを開けませんでした（端末にブラウザが設定されていません）")
            }
        } else {
            onOpenInApp(title, normalizedUrl)
        }
    }

    fun launchSystemBrowser(context: Context, url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            true
        }.getOrElse { false }
    }
}
