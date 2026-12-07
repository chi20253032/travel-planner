package com.example.core.i18n

import java.util.Locale

fun AppLanguage.Companion.resolveEffective(language: AppLanguage, deviceLocale: Locale): AppLanguage {
    if (language != AppLanguage.SYSTEM) return language
    val lang = deviceLocale.language.lowercase(Locale.ROOT)
    val country = deviceLocale.country.uppercase(Locale.ROOT)
    val script = deviceLocale.script.lowercase(Locale.ROOT)
    return when (lang) {
        "ja" -> AppLanguage.JA
        "zh" -> if (country in setOf("TW", "HK", "MO") || script == "hant") AppLanguage.ZH_TW else AppLanguage.ZH_CN
        "ko" -> AppLanguage.KO
        "es" -> AppLanguage.ES
        "fr" -> AppLanguage.FR
        "de" -> AppLanguage.DE
        "pt" -> AppLanguage.PT
        "en" -> AppLanguage.EN
        else -> AppLanguage.EN
    }
}

fun AppLocalization.stringsFor(language: AppLanguage, deviceLocale: Locale): AppStrings =
    stringsFor(AppLanguage.resolveEffective(language, deviceLocale))

fun AppStrings.bcp47Locale(): Locale {
    val eff = AppLanguage.resolveEffective(language)
    val tag = eff.bcp47Tag.ifBlank { Locale.getDefault().toLanguageTag() }
    return Locale.forLanguageTag(tag)
}
