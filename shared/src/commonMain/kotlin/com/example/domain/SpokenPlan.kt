package com.example.domain

/** What one sentence says about a stop. [day] and [time] are null when it does not mention them. */
data class SpokenStop(val day: Int?, val time: String?, val activity: String) {
    /** The day was named by itself ("2日目", "5月3日"), not counted from today. */
    var isDated: Boolean = false
        internal set
}

/** Understands sentences such as "明日の3時半にカフェ" or "coffee at 3 pm". Pure. */
object SpokenPlan {
    private const val NUMBER = "[0-9０-９一二三四五六七八九十]+"
    private val DAY = Regex("($NUMBER)\\s*日目(?:の|に|、)?")
    /** The village 明日香 is not tomorrow. "今夜" names a part of the day as well, which the time after it needs. */
    private val RELATIVE = listOf(
        Regex("^(?:明後日|あさって)") to (2 to ""), Regex("^(?:明日(?!香)|あした|あす(?!か))") to (1 to ""), Regex("^(?:今日|きょう|本日)") to (0 to ""),
        Regex("^(?:今夜|今晩)") to (0 to "夜"), Regex("^明晩") to (1 to "夜"), Regex("^今朝") to (0 to "朝"), Regex("^明朝") to (1 to "朝")
    )
    private val CLOCK_NEXT = Regex("^(?:の|は|、|\\s)*(?=$NUMBER\\s*[時:：])")
    private val RELATIVE_ENGLISH = Regex("\\b(?:the )?(day after tomorrow|tomorrow|today|tonight)\\b,?", RegexOption.IGNORE_CASE)
    private val DAY_ENGLISH = Regex("\\b(?:on )?day\\s*(\\d{1,2})\\b,?", RegexOption.IGNORE_CASE)
    private val PART = "(午前|午後|朝|早朝|昼|お昼|夕方|夜|晩|深夜)?(?:の)?"
    /** "一時預かり" is no time of day, and "9時出発" needs no "に" between. */
    private const val HOUR = "(?!一時[預停保帰的休])($NUMBER)\\s*時(?![間代刻点])\\s*(半|(?:($NUMBER)\\s*分))?"
    private val TIME = Regex("$PART\\s*(?:$HOUR|($NUMBER)[:：]($NUMBER))\\s*(ごろ|頃|くらい|ぐらい)?\\s*(から|に|、|,|の|発の|発(?![表掘明見売車])|着の|着(?![物替付衣])|\\s|$)?")
    private const val CLOCK = "(?:午前|午後|朝|昼|夕方|夜)?(?:$NUMBER\\s*時(?!間)\\s*(?:半|$NUMBER\\s*分)?|$NUMBER[:：]$NUMBER)\\s*(?:ごろ|頃)?"
    private val UNTIL = Regex("^\\s*(?:[〜~～ー-]\\s*$CLOCK\\s*(?:まで)?|$CLOCK\\s*まで)(?:の|に|は|、|\\s)*")
    private val MORNING = Regex("起き|起床|朝|始発|日の出")
    private val DATE = Regex("(?:($NUMBER)\\s*月\\s*($NUMBER)\\s*日|(?<![\\d/])(\\d{1,2})/(\\d{1,2})(?![\\d/]))(?:\\s*[(（][日月火水木金土](?:・祝)?[)）])?(?:の|に|は|、|\\s)*")
    private val ENGLISH = Regex("(?:\\bat\\s+)?\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)(?=\\W|$)", RegexOption.IGNORE_CASE)
    private val TAIL = Regex("(?:に行く|へ行く|に行きます|へ行きます|に行きたい|の予定)?(?:を)?(?:追加|入れて|足して|登録)?(?:して)?(?:ください)?[。.!！]?$")

    /** Turns a date into the day of a trip that begins on [startIso] and lasts [length] days. */
    fun datesOf(startIso: String?, length: Int): (Int, Int) -> Int? {
        val start = startIso?.let(TripDates::kept) ?: return { _, _ -> null }
        val year = start.take(4).toInt()
        return { month, day ->
            if (month !in 1..12 || day !in 1..31) null
            else listOf(year, year + 1).map { TripDates.epochDay("$it-${two(month)}-${two(day)}") - TripDates.epochDay(start) + 1 }.firstOrNull { it in 1..length }
        }
    }

    /** [dayOf] says which day of the trip a month and a day are, null for a date outside it. */
    fun parse(sentence: String, today: Int? = null, dayOf: (Int, Int) -> Int? = { _, _ -> null }): SpokenStop? {
        var rest = sentence.trim()
        if (rest.isEmpty()) return null
        var day: Int? = null
        var time: String? = null
        DAY.find(rest)?.let { match ->
            day = number(match.groupValues[1])?.takeIf { it in 1..99 }
            rest = rest.removeRange(match.range)
        }
        if (day == null) DATE.find(rest)?.let { match ->
            val (month, date, shortMonth, shortDate) = match.destructured
            day = dayOf(number(month.ifEmpty { shortMonth }) ?: 0, number(date.ifEmpty { shortDate }) ?: 0)
            if (day != null) rest = rest.removeRange(match.range)
        }
        val dated = day != null
        if (day == null) RELATIVE.firstOrNull { it.first.containsMatchIn(rest) }?.let { (word, meant) ->
            day = (today ?: 1) + meant.first
            rest = rest.replace(word, "")
            rest = if (meant.second.isNotEmpty() && CLOCK_NEXT.containsMatchIn(rest)) meant.second + rest.replace(CLOCK_NEXT, "")
            else rest.trimStart('の', 'は', '、', ' ', '　')
        }
        if (day == null) DAY_ENGLISH.find(rest)?.let { match ->
            day = match.groupValues[1].toInt().takeIf { it in 1..99 }
            if (day != null) rest = rest.removeRange(match.range)
        }
        if (day == null) RELATIVE_ENGLISH.find(rest)?.let { match ->
            day = (today ?: 1) + when (match.groupValues[1].lowercase()) { "tomorrow" -> 1; "today", "tonight" -> 0; else -> 2 }
            rest = rest.removeRange(match.range)
        }
        val japanese = TIME.find(rest)
        val english = ENGLISH.find(rest)
        // "8:30 pm" looks like a time of day until one reads on.
        if (japanese != null && english == null) {
            val (part, hourText, tail, minuteText, clockHour, clockMinute) = japanese.destructured
            val spoken = hourText.isNotEmpty()
            val hour = number(if (spoken) hourText else clockHour)
            val minute = if (!spoken) number(clockMinute) else if (tail == "半") 30 else if (minuteText.isEmpty()) 0 else number(minuteText)
            if (hour != null && minute != null && hour <= 29 && minute <= 59) {
                time = clock(toDayHour(hour, part, guess = spoken && !MORNING.containsMatchIn(rest)), minute)
                val before = rest.take(japanese.range.first)
                val after = rest.drop(japanese.range.last + 1).replace(UNTIL, "")
                // "朝食は8時" is about 朝食.
                rest = (if (after.isBlank()) before.trimEnd().removeSuffix("は") else before) + after
            }
        } else if (english != null) {
            val hour = english.groupValues[1].toInt()
            val pm = english.groupValues[3].startsWith("p", ignoreCase = true)
            if (hour in 1..12) {
                time = clock(hour % 12 + if (pm) 12 else 0, english.groupValues[2].toIntOrNull() ?: 0)
                rest = rest.removeRange(english.range)
            }
        }
        rest = rest.replace(TAIL, "").replace(Regex("\\s{2,}"), " ").trim().trim('、', ',', '。', ' ', '　')
        if (rest.isEmpty()) return null
        return SpokenStop(day, time, rest).also { it.isDated = dated }
    }

    /** On a trip "3時" is the afternoon unless the morning is named. */
    private fun toDayHour(hour: Int, part: String, guess: Boolean): Int = when (part) {
        "午前", "朝", "早朝" -> hour % 24
        "午後", "夕方", "昼", "お昼" -> if (hour in 1..11 && !(part.endsWith("昼") && hour == 11)) hour + 12 else hour
        "夜", "晩" -> if (hour in 5..12) hour + 12 else if (hour in 0..4) hour + 24 else hour
        "深夜" -> if (hour <= 4) hour + 24 else if (hour == 12) 24 else if (hour in 10..11) hour + 12 else hour
        else -> if (guess && hour in 1..5) hour + 12 else hour
    }

    private fun two(n: Int) = n.toString().padStart(2, '0')

    private fun clock(hour: Int, minute: Int) = "${two(hour)}:${two(minute)}"

    /** "3", "３", "三" and "二十五". */
    internal fun number(text: String): Int? {
        val plain = text.map { if (it in '０'..'９') '0' + (it - '０') else it }.joinToString("")
        plain.toIntOrNull()?.let { return it }
        if (plain.any { it !in DIGITS && it != '十' }) return null
        if ('十' !in plain) return plain.map { DIGITS.indexOf(it) }.fold(0) { sum, digit -> sum * 10 + digit }
        val (tens, ones) = plain.split('十', limit = 2)
        return (if (tens.isEmpty()) 1 else DIGITS.indexOf(tens.last())) * 10 + if (ones.isEmpty()) 0 else DIGITS.indexOf(ones.last())
    }

    private const val DIGITS = "〇一二三四五六七八九"
}
