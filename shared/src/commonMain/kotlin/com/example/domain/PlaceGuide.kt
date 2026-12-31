package com.example.domain

import com.example.data.models.TimelineItem

/** What the audio guide reads aloud: which places of the trip are worth hearing about, and their text as speech. Pure. */
object PlaceGuide {
    internal val NO_PLACE = Regex(
        "朝食|昼食|夕食|ランチ|ディナー|食事|おやつ|休憩|チェックイン|チェックアウト|出発|帰宅|解散|集合|就寝|起床|自由時間|自宅|買い出し|お土産|荷物|" +
            """\b(?:breakfast|lunch|dinner|check.?in|check.?out|rest|depart|leave|home|meet|souvenir)""",
        RegexOption.IGNORE_CASE
    )
    /** "兼六園を散策" is about 兼六園. */
    private val DOING = Regex("(?:を|で|に|へ|の)?(?:散策|見学|観光|拝観|参拝|鑑賞|体験|めぐり|巡り|散歩|到着|移動|入場|満喫|遊ぶ|遊び|行く|見る|歩く|のんびり).*$")
    private val VISIT = Regex("""^(?:visit(?: to)?|see|explore|walk (?:around|in|through)|tour of|arrive at)\s+(?:the\s+)?""", RegexOption.IGNORE_CASE)
    private val BRACKETS = Regex("""[（(［\[【][^（）()［］\[\]【】]*[）)］\]】]""")

    fun placeIn(activity: String): String = withoutBrackets(activity).trim().replace(VISIT, "").replace(DOING, "").trim(' ', '　', '・', '、', '☆', '★')

    /** The places of the trip in its order, those of [day] first. */
    fun places(timeline: List<TimelineItem>, day: Int? = null, most: Int = 8): List<String> =
        TripAnalyticsEngine.sortTimelineForDisplay(timeline)
            .sortedBy { if (day != null && it.day == day) 0 else 1 }
            .filterNot { TripRide.isRide(it) || NO_PLACE.containsMatchIn(it.activity) }
            .map { placeIn(it.activity) }
            .filter { it.length in 2..24 }
            .distinct().take(most)

    private fun withoutBrackets(text: String): String {
        var left = text
        // From the inside out; an encyclopedia puts readings into brackets within brackets.
        repeat(4) { left = left.replace(BRACKETS, "") }
        return left
    }

    /** Readings and foreign names in brackets are for the eye: read aloud they say every name three times. */
    fun aloud(title: String, text: String): String =
        "$title。${withoutBrackets(text).replace(Regex("""\s*\n+\s*"""), "\n").replace(Regex(""" {2,}"""), " ").trim()}"

    /** Pieces of whole sentences: a phone reads no more than 4000 letters at a time, and says nothing at all if given more. */
    fun pieces(text: String, longest: Int = 1_000): List<String> {
        val out = mutableListOf<String>()
        val piece = StringBuilder()
        fun close() {
            piece.toString().trim().takeIf { it.isNotEmpty() }?.let(out::add)
            piece.clear()
        }
        Regex("""[^。．.！？!?\n]*(?:[。．.！？!?\n]+|$)""").findAll(text).map { it.value }.filter { it.isNotEmpty() }
            .flatMap { it.chunked(longest) }
            .forEach { sentence ->
                if (piece.length + sentence.length > longest) close()
                piece.append(sentence)
            }
        close()
        return out
    }
}
