package com.example.core.i18n

/** What the driving display says about the way still to go. */
internal object CatalogTranslationsHud {
    fun timeLabel(lang: AppLanguage): String = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "着くまでの目安"
        AppLanguage.ZH_CN -> "预计用时"
        AppLanguage.ZH_TW -> "預估時間"
        AppLanguage.KO -> "예상 소요 시간"
        AppLanguage.ES -> "Tiempo estimado"
        AppLanguage.FR -> "Temps estimé"
        AppLanguage.DE -> "Geschätzte Zeit"
        AppLanguage.PT -> "Tempo estimado"
        else -> "Estimated time"
    }

    /** "約5時間10分": in whole five minutes from an hour on, since nobody knows it better. */
    fun time(minutes: Int, lang: AppLanguage): String {
        val whole = if (minutes >= 60) (minutes + 2) / 5 * 5 else minutes
        val h = whole / 60
        val m = whole % 60
        return when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "約" + (if (h > 0) "${h}時間" else "") + (if (m > 0 || h == 0) "${m}分" else "")
            AppLanguage.ZH_CN -> "约" + (if (h > 0) "${h}小时" else "") + (if (m > 0 || h == 0) "${m}分钟" else "")
            AppLanguage.ZH_TW -> "約" + (if (h > 0) "${h}小時" else "") + (if (m > 0 || h == 0) "${m}分鐘" else "")
            AppLanguage.KO -> "약 " + listOfNotNull("${h}시간".takeIf { h > 0 }, "${m}분".takeIf { m > 0 || h == 0 }).joinToString(" ")
            else -> "~" + listOfNotNull("$h h".takeIf { h > 0 }, "$m min".takeIf { m > 0 || h == 0 }).joinToString(" ")
        }
    }
}
