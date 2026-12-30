package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformCurrentDateIso

/** Dates as the whole app writes them, "2027-05-02", and days counted since 1970. Pure. */
object TripDates {
    private val ISO = Regex("""(\d{4})-(\d{2})-(\d{2})""")
    private val FULL = Regex("""(\d{4})\s*[年/.\-－ー−]\s*(\d{1,2})\s*[月/.\-－ー−]\s*(\d{1,2})\s*日?.*""")
    private val DIGITS = Regex("""(\d{4})(\d{2})(\d{2})""")
    private val SHORT = Regex("""(\d{1,2})\s*[月/.\-]\s*(\d{1,2})\s*日?.*""")

    fun isDate(iso: String): Boolean = ISO.matchEntire(iso.trim())?.destructured?.let { (y, m, d) -> of(y.toInt(), m.toInt(), d.toInt()) } != null

    /**
     * A date as it was typed ("2027/5/2", "2027年5月2日", "20270502", "5月2日") in the one way the app reads it. Without a
     * year it is the next such day from [today]. Anything else stays as it is.
     */
    fun tidy(raw: String, today: String = platformCurrentDateIso()): String {
        val text = raw.map { if (it in '０'..'９') '0' + (it - '０') else if (it == '／') '/' else it }.joinToString("").trim()
        if (FULL.matches(text) || DIGITS.matches(text)) return full(text) ?: text
        SHORT.matchEntire(text)?.destructured?.let { (m, d) ->
            val year = today.take(4).toInt()
            // The 29th of February waits for a year that has one.
            return (year..year + 8).firstNotNullOfOrNull { y -> of(y, m.toInt(), d.toInt())?.takeIf { it >= today } } ?: text
        }
        return text
    }

    /** The day a trip kept with [date] begins, or null: trips from before the calendar may hold "2027/5/2". */
    fun kept(date: String): String? = date.trim().let { if (isDate(it)) it else full(it) }

    private fun full(text: String): String? =
        (FULL.matchEntire(text) ?: DIGITS.matchEntire(text))?.destructured?.let { (y, m, d) -> of(y.toInt(), m.toInt(), d.toInt()) }

    private fun of(year: Int, month: Int, day: Int): String? =
        if (month !in 1..12 || day !in 1..monthLength(year, month)) null else "${year.toString().padStart(4, '0')}-${two(month)}-${two(day)}"

    fun monthLength(year: Int, month: Int): Int = when (month) {
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    /** Days since 1970 of a date for which [isDate] holds. */
    fun epochDay(iso: String): Int {
        val month = iso.substring(5, 7).toInt()
        val year = iso.substring(0, 4).toInt() - if (month <= 2) 1 else 0
        val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + iso.substring(8, 10).toInt() - 1
        return year * 365 + year / 4 - year / 100 + year / 400 + dayOfYear - 719468
    }

    fun iso(epochDay: Int): String {
        val z = epochDay + 719468
        val era = z / 146097
        val inEra = z - era * 146097
        val yearOfEra = (inEra - inEra / 1460 + inEra / 36524 - inEra / 146096) / 365
        val dayOfYear = inEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val shifted = (5 * dayOfYear + 2) / 153
        val month = if (shifted < 10) shifted + 3 else shifted - 9
        val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0
        return "${year.toString().padStart(4, '0')}-${two(month)}-${two(dayOfYear - (153 * shifted + 2) / 5 + 1)}"
    }

    /** 0 on a Sunday. */
    fun weekday(epochDay: Int): Int = (epochDay + 4).mod(7)

    /** "1泊2日", as the trip's length is written in [language]. */
    fun lengthLabel(days: Int, language: AppLanguage): String {
        val nights = days - 1
        return when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> if (nights == 0) "日帰り" else "${nights}泊${days}日"
            AppLanguage.ZH_CN, AppLanguage.ZH_TW -> if (nights == 0) "1天" else "${days}天${nights}晚"
            AppLanguage.KO -> if (nights == 0) "1일" else "${nights}박 ${days}일"
            AppLanguage.ES -> if (days == 1) "1 día" else "$days días"
            AppLanguage.PT -> if (days == 1) "1 dia" else "$days dias"
            AppLanguage.FR -> if (days == 1) "1 jour" else "$days jours"
            AppLanguage.DE -> if (days == 1) "1 Tag" else "$days Tage"
            else -> if (days == 1) "1 day" else "$days days"
        }
    }

    private fun two(n: Int) = n.toString().padStart(2, '0')
}
