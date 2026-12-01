package com.example.core.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList

/**
 * Syncs the app's in-app language selection with Android 13+ per-app system locale
 * (`LocaleManager`) without needing AppCompatActivity.
 */
object LocaleSyncHelper {
    fun applyAppLocale(context: Context, language: AppLanguage) {
        runCatching {
            val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
            val targetList = if (language == AppLanguage.SYSTEM || language.bcp47Tag.isBlank()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(language.bcp47Tag)
            }
            if (localeManager.applicationLocales != targetList) {
                localeManager.applicationLocales = targetList
            }
        }
    }
}
