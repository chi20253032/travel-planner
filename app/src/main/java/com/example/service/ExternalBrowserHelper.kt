package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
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
        onFeedback: (String) -> Unit,
        language: AppLanguage = AppLanguage.fromCode(prefs.appLanguageCode)
    ) {
        val strings = AppLocalization.stringsFor(language)
        val safeUrl = url.trim()
        if (safeUrl.isBlank()) {
            onFeedback(strings.modals.browserFallbackMsg)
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
                onFeedback(strings.modals.browserFallbackMsg)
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
