package com.example.domain

/** What a booking mail says. [day] is the day of the trip, null when the mail names no date or one outside the trip. */
data class MailBooking(
    val title: String,
    val dateIso: String?,
    val day: Int?,
    val time: String,
    val bookingNo: String,
    val checkIn: String,
    val note: String
) {
    val isUseful: Boolean get() = title.isNotBlank() && (dateIso != null || bookingNo.isNotBlank() || time.isNotBlank())
}

/** Reads the mails of hotels, restaurants, railways and ticket shops, in Japanese and English. Pure, on this device only. */
object BookingMail {
    private val NUMBER = Regex(
        "(?:予約番号|ご予約番号|予約ID|予約コード|確認番号|確認コード|受付番号|お?問い?合わ?せ番号|整理番号|注文番号|申込番号|引換番号|お?預かり番号|チケット(?:番号|ID)|" +
            "confirmation\\s*(?:number|no\\.?|code|#)?|booking\\s*(?:number|no\\.?|reference|ref\\.?|code|id)|reservation\\s*(?:number|no\\.?|code|id)|order\\s*(?:number|no\\.?))" +
            "\\s*(?:は|が|is)?\\s*[:：#\\]】』」）)\\s]*([A-Za-z0-9][A-Za-z0-9.\\-]{2,29})", RegexOption.IGNORE_CASE
    )
    private val DATES = listOf(
        Regex("(20\\d{2})\\s*[年/\\-.]\\s*(\\d{1,2})\\s*[月/\\-.]\\s*(\\d{1,2})"),
        Regex("()(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日"),
        Regex("()(?<![\\d/])(\\d{1,2})/(\\d{1,2})(?![\\d/])")
    )
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val ENGLISH_DATE = Regex(
        "(?:\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+)?\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sept?(?:ember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\b\\.?\\s*(\\d{1,2}(?!\\d))?(?:st|nd|rd|th)?(?:,?\\s*(20\\d{2}))?",
        RegexOption.IGNORE_CASE
    )
    private val TIME = Regex("(午前|午後)?\\s*(\\d{1,2})\\s*(?:(?::|：|時(?!間))\\s*(\\d{2})?\\s*分?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?|(am|pm|a\\.m\\.|p\\.m\\.)(?![a-z]))", RegexOption.IGNORE_CASE)
    private val CHECK_IN = Regex("(?:チェックイン|check[\\s-]?in|開場|受付開始)", RegexOption.IGNORE_CASE)
    private val START = Regex("(?:ご?来店|ご?利用|予約|出発|発車|開演|開始|乗車|搭乗|start|departure|time|when)", RegexOption.IGNORE_CASE)
    private val NOT_START = Regex("(?:チェックアウト|check[\\s-]?out|到着|終了|受信|送信|sent|キャンセル|cancel|期限|締切|まで|予約受付日|申込日|(?:操作|受付|申込|注文|購入|発行)日時|予約日時：?\\s*受付|営業時間)", RegexOption.IGNORE_CASE)
    private val PLACE = Regex(
        "^[■●◆・▼【\\[\\s*]*(?:施設名|宿泊施設(?:名)?|宿泊先|ホテル・旅館名?|ホテル名|宿名|旅館名|お?店名|お店|店舗名?|会場|劇場|公演名|イベント名|チケット名|商品名|プラン名|列車名?|便名|ご?乗車便|レストラン|" +
            "hotel|property|restaurant|venue|event|flight|train)(?:\\s*[】\\]]\\s*[:：]?|\\s*[:：]|\\s)\\s*(.+)$", RegexOption.IGNORE_CASE
    )
    /** A heading such as "■施設名" that has its line to itself, with what it is about in the line below. */
    private val HEADING = Regex("^[■□●○◆◇▼▽・【\\[*][^:：0-9。、]{2,18}$")
    private val TRAIN = Regex(
        "((?:のぞみ|ひかり|こだま|みずほ|さくら|つばめ|かもめ|はやぶさ|はやて|やまびこ|なすの|つばさ|こまち|とき|たにがわ|あさま|かがやき|はくたか|つるぎ|特急\\s*[^\\s\\d]{1,12}|ANA|JAL|NH|JL|SKY|APJ|MM|GK|BC)\\s*\\d{1,4}\\s*(?:号|便))"
    )
    private val ROUTE = Regex("(\\S{1,14}?)\\s*\\(?\\d{1,2}:\\d{2}\\s*発?\\)?\\s*(?:→|⇒|➡|->|-|~)\\s*([^\\s(\\d]{1,10}(?:\\([^\\d)]+\\))?)")
    private val ONLY_TIME = Regex("(?:午前|午後)?\\s*\\d{1,2}[:時]\\s*(?:\\d{2})?\\s*分?")
    private val TIMES_BELOW = Regex("(?:出発|発車|乗車|開始|開演|来店)(?:予定)?(?:時刻|時間|日時)")
    private val LEAVES = Regex("(?:\\d{1,2}[:時]\\s*\\d{2}\\s*分?\\s*発|→|⇒|➡)")
    private val PLACE_WORDS = Regex("(ホテル|旅館|民宿|温泉|レストラン|食堂|美術館|博物館|水族館|動物園|劇場|ランド|パーク|新幹線|特急|\\bhotel\\b|\\binn\\b|\\bresort\\b|\\brestaurant\\b|\\bmuseum\\b)", RegexOption.IGNORE_CASE)
    private val SUBJECT = Regex("^(?:件名|subject)\\s*[:：]\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val NOISE = Regex("[【\\[](?:予約|ご予約|確定|完了|確認|重要)[^】\\]]*[】\\]]|(?:の)?ご?予約(?:が|を)?(?:確定|完了|承り|受け付け)[^。\\n:：-]*[:：]?|予約確認(?:メール)?|ご予約の?(?:確認|お知らせ)|(?:your )?(?:booking|reservation) (?:is )?(?:confirmed|confirmation)(?: (?:at|for|with))?[:\\s-]*", RegexOption.IGNORE_CASE)
    private val PHONE = Regex("(?:TEL|電話(?:番号)?|phone)\\s*[:：]?\\s*(0\\d{1,4}[-(]\\d{1,4}[-)]\\d{3,4}|\\+\\d[\\d\\s-]{7,16}\\d)", RegexOption.IGNORE_CASE)

    /** [dayOf] turns "2027-05-02" into the day of the trip, [year] is assumed where the mail names none. */
    fun read(mail: String, year: Int, dayOf: (String) -> Int?): MailBooking? {
        val lines = withHeadings(mail.lines().map { line -> line.map(::narrow).joinToString("").trim() }.filter { it.isNotEmpty() && !it.startsWith(">") })
        if (lines.isEmpty()) return null
        val text = lines.joinToString("\n")
        val dates = lines.flatMap { line -> datesIn(line, year).map { line to it } }
        val named = dates.filter { NOT_START.containsMatchIn(it.first).not() }.ifEmpty { dates }
        val (dateLine, date) = named.firstOrNull { dayOf(it.second) != null }
            ?: named.firstOrNull { CHECK_IN.containsMatchIn(it.first) || START.containsMatchIn(it.first) }
            ?: named.firstOrNull() ?: ("" to null)
        val checkIn = lines.firstNotNullOfOrNull { line -> CHECK_IN.find(line)?.let { timeIn(afterDate(line.substring(it.range.last + 1))) } }.orEmpty()
        val alone = lines.getOrNull(lines.indexOf(dateLine) + 1)?.takeIf(ONLY_TIME::matches)
        val time = timeIn(afterDate(dateLine)).takeUnless { CHECK_IN.containsMatchIn(dateLine) }
            ?: alone?.let(::timeIn)
            ?: lines.filter { LEAVES.containsMatchIn(it) && !NOT_START.containsMatchIn(it) }.firstNotNullOfOrNull { timeIn(afterDate(it)) }
            ?: lines.filter { START.containsMatchIn(it) && !NOT_START.containsMatchIn(it) && !CHECK_IN.containsMatchIn(it) }.firstNotNullOfOrNull { timeIn(afterDate(it)) }
            ?: lines.zipWithNext().firstNotNullOfOrNull { (head, below) -> below.takeIf { TIMES_BELOW.containsMatchIn(head) && head.none(Char::isDigit) }?.let { timeIn(afterDate(it)) } }
            ?: checkIn
        val place = lines.firstNotNullOfOrNull { PLACE.find(it)?.groupValues?.get(1)?.trim() }
        val subject = lines.firstNotNullOfOrNull { SUBJECT.find(it)?.groupValues?.get(1) }?.replace(NOISE, " ")
            ?.dropWhile { !it.isLetterOrDigit() && it !in "「『【[(" }?.trimEnd(' ', '-', '－', '|', '｜', '/', '　')
        val title = listOfNotNull(
            place, ride(lines), subject?.takeIf { it.length in 2..60 },
            lines.firstOrNull { PLACE_WORDS.containsMatchIn(it) && it.length <= 40 && !it.contains("http") && !it.contains("様") }?.replace(NOISE, "")?.trim(),
            lines.first().takeIf { it.first() in "【[" }?.replace(NOISE, "")?.trim()
        ).map(::unwrapped).firstOrNull { it.isNotBlank() }?.trim('「', '」', '"', '、', '。')?.take(60).orEmpty()
            // Of a seat in a bus the mail may name nothing but the company.
            .let { if (it.isNotEmpty() && place == null && "乗車" in text && "バス" in text && "バス" !in it && ride(lines) == null) "$it（バス）" else it }
        val phone = PHONE.find(text)?.groupValues?.get(1)?.let { "TEL $it" }.orEmpty()
        return MailBooking(
            title = title, dateIso = date, day = date?.let(dayOf), time = time,
            bookingNo = NUMBER.findAll(text).map { it.groupValues[1].trimEnd('.', '-') }.firstOrNull { number -> number.any { it.isDigit() } }.orEmpty(),
            checkIn = checkIn, note = phone
        ).takeIf { it.isUseful }
    }

    /** "のぞみ241号 新横浜 → 新大阪", for a mail that sells a seat and names no place. */
    private fun ride(lines: List<String>): String? {
        val at = lines.indexOfFirst { TRAIN.containsMatchIn(it) }
        if (at < 0) return null
        val train = TRAIN.find(lines[at])!!.groupValues[1]
        val way = lines.drop(at).take(3).firstNotNullOfOrNull { ROUTE.find(it) } ?: return train
        return "$train ${way.groupValues[1]} → ${way.groupValues[2]}"
    }

    /** "【じゃらん】" is じゃらん, "【夏】海の宿" stays as it is. */
    private fun unwrapped(title: String): String =
        if (title.length > 2 && title.first() in "【[" && title.indexOfFirst { it in "】]" } == title.lastIndex) title.substring(1, title.lastIndex).trim() else title

    private fun withHeadings(lines: List<String>): List<String> = buildList {
        lines.forEach { line ->
            val above = lastOrNull()
            if (above != null && HEADING.matches(above) && !HEADING.matches(line) && line.first() !in "■□●○◆◇▼▽") set(lastIndex, "$above: $line")
            else add(line)
        }
    }

    private fun narrow(c: Char): Char = when (c) {
        in '！'..'～' -> c - ('！' - '!')
        '　' -> ' '
        else -> c
    }

    private fun iso(year: Int, month: Int, day: Int): String? =
        if (month !in 1..12 || day !in 1..31) null
        else "$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    private fun datesIn(line: String, year: Int): List<String> {
        DATES.forEach { shape ->
            val found = shape.findAll(line).mapNotNull { m ->
                iso(m.groupValues[1].toIntOrNull() ?: year, m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.toList()
            if (found.isNotEmpty()) return found
        }
        return ENGLISH_DATE.findAll(line).mapNotNull { m ->
            val (before, month, after, named) = m.destructured
            val day = (before.ifEmpty { after }).toIntOrNull() ?: return@mapNotNull null
            iso(named.toIntOrNull() ?: year, MONTHS.indexOf(month.lowercase().take(3)) + 1, day)
        }.toList()
    }

    /** Without its date, so that the "2027-05" of a date is not read as a time. */
    private fun afterDate(line: String): String =
        DATES.fold(line) { rest, shape -> rest.replace(shape, " ") }

    private fun timeIn(text: String): String? = TIME.findAll(text).firstNotNullOfOrNull { m ->
        val (half, hourText, minuteText, after, alone) = m.destructured
        val english = (after + alone).replace(".", "")
        val spoken = '時' in m.value || alone.isNotEmpty()
        if (!spoken && minuteText.isEmpty()) return@firstNotNullOfOrNull null
        val hour = hourText.toInt()
        val later = half == "午後" || english.equals("pm", ignoreCase = true)
        val fixed = if (later && hour < 12) hour + 12 else if (english.equals("am", ignoreCase = true) && hour == 12) 0 else hour
        if (fixed > 29) null else "${fixed.toString().padStart(2, '0')}:${minuteText.ifEmpty { "00" }}"
    }
}
