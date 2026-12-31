package com.example.domain

import com.example.data.models.TimelineItem
import com.example.service.TravelGeoMath

/** Finds where the stops of a trip are, each for itself: the middle of the town is not where 熱海サンビーチ is. */
object StopPlaces {
    /** Known without asking, for the weather. */
    internal val TOWNS = mapOf(
        "東京" to (35.6812 to 139.7671),
        "Tokyo" to (35.6812 to 139.7671),
        "箱根" to (35.2324 to 139.1069),
        "Hakone" to (35.2324 to 139.1069),
        "熱海" to (35.0962 to 139.0717),
        "Atami" to (35.0962 to 139.0717),
        "大阪" to (34.6937 to 135.5023),
        "Osaka" to (34.6937 to 135.5023),
        "淀川" to (34.7172 to 135.4852),
        "京都" to (35.0116 to 135.7681),
        "Kyoto" to (35.0116 to 135.7681),
        "舞浜" to (35.6329 to 139.8804),
        "札幌" to (43.0618 to 141.3545),
        "Sapporo" to (43.0618 to 141.3545),
        "福岡" to (33.5902 to 130.4017),
        "Fukuoka" to (33.5902 to 130.4017),
        "那覇" to (26.2124 to 127.6809),
        "Naha" to (26.2124 to 127.6809)
    )
    private val CENTRES = TOWNS.values.toSet()
    private val DOING_THERE = Regex("(?:で|の)?(?:食べ歩き|グルメ|観覧|確認|買い物|ショッピング|写真).*$")
    private val SLEEPS = Regex("チェックイン|宿へ|旅館へ|ホテルへ|check.?in", RegexOption.IGNORE_CASE)
    private val MARKS = charArrayOf(' ', '　', ':', '：', '・', '、', '-', '〜', '/', '「', '」')
    private val PARTICLES = charArrayOf('と', 'の', 'は', 'を', 'で', 'に') + MARKS

    /** The name alone may be that of a place at the other end of the country. */
    private const val NEAR_KM = 120.0

    class Found(val places: Map<Int, Pair<Double, Double>>, val missing: Int)

    /** Without a place; or put on the middle of the town by an earlier version, together with all the others. */
    fun isMissing(stop: TimelineItem): Boolean {
        val at = (stop.latitude ?: return true) to (stop.longitude ?: return true)
        return at in CENTRES
    }

    internal fun towns(destinations: String): List<String> =
        destinations.asPlace().split("・", "、", ",", "/", "／", "→", "〜", "&", "＆", " ", "　").map { it.trim() }.filter { it.length >= 2 }.distinct().take(2)

    private val KIND_OF_TOWN = Regex("(?:都|府|市|市内|駅|温泉|周辺|方面|旅行|観光)$")
    private val BETWEEN_TOWNS = Regex("[・、,/／→〜&＆]")

    /** Where [destinations] begins, when that is one of the [TOWNS] and not only holds its name: 東京都八丈町 is not in Tokyo. */
    fun known(destinations: String): Pair<Double, Double>? = towns(destinations).firstOrNull()?.let { town ->
        listOf(town, town.replace(KIND_OF_TOWN, "")).firstNotNullOfOrNull { name -> TOWNS.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value }
    }

    /** What to ask for the weather of [destinations]: nobody knows "横浜・鎌倉", but everybody 横浜. */
    fun questions(destinations: String): List<String> {
        val whole = destinations.trim()
        return (if (BETWEEN_TOWNS.containsMatchIn(whole)) towns(whole) + whole else listOf(whole) + towns(whole)).distinct()
    }

    /** "ユニバーサル・スタジオ・ジャパン" is one name: the dot stands between foreign words. */
    private val FOREIGN_NAME = Regex("[ァ-ヶー]・[ァ-ヶ]")

    /**
     * What to look for, the likeliest first; nothing where a stop is no place: a train, a rest, getting up.
     * "海遊館・天保山マーケットプレース" are two places, and "黒門市場・なんばグルメ散策" is first of all 黒門市場.
     */
    internal fun namesOf(stop: TimelineItem, accommodation: String): List<String> {
        if (TripRide.isRide(stop)) return emptyList()
        if (SLEEPS.containsMatchIn(stop.activity) && accommodation.asPlace().isNotEmpty()) return listOf(PlaceGuide.placeIn(accommodation)).filter { it.length >= 2 }
        val whole = PlaceGuide.placeIn(stop.activity).replace(DOING_THERE, "").trim(*MARKS)
            .takeIf { FOREIGN_NAME.containsMatchIn(it) && !PlaceGuide.NO_PLACE.containsMatchIn(it) && it.length <= 40 }
        return listOfNotNull(whole) + stop.activity.split('・', '＆', '&', '/', '／', '、', '＋', '+', '→').flatMap { piece ->
            // "昼食：まるや" is about まるや; a name that begins with a particle, as のと里山 does, stays whole.
            val rest = if (PlaceGuide.NO_PLACE.containsMatchIn(piece)) piece.replace(PlaceGuide.NO_PLACE, " ").trim(*PARTICLES) else piece
            val name = PlaceGuide.placeIn(rest).replace(DOING_THERE, "").trim(*MARKS)
            // "淀川河川敷 待ち合わせ": the place comes first.
            listOf(name, name.substringBefore(' ').substringBefore('　'))
        }.filter { it.length in 2..40 }.distinct().take(2)
    }

    /**
     * [ask] answers with a place or null, and throws when nobody answers at all.
     */
    suspend fun find(
        stops: List<TimelineItem>, destinations: String, accommodation: String,
        ask: suspend (String) -> Pair<Double, Double>?
    ): Found {
        val towns = towns(destinations)
        val answers = mutableMapOf<String, Pair<Double, Double>?>()
        suspend fun look(words: String) = if (words in answers) answers[words] else ask(words).also { answers[words] = it }
        val open = stops.filter { isMissing(it) && namesOf(it, accommodation).isNotEmpty() }
        val centres = if (open.isEmpty()) emptyList() else towns.mapNotNull { TOWNS[it] ?: look(it) }
        val found = mutableMapOf<Int, Pair<Double, Double>>()
        for (stop in open) {
            val names = namesOf(stop, accommodation)
            // Half a sentence finds anything; only a name that stands for itself is looked for alone.
            val half = PlaceGuide.NO_PLACE.containsMatchIn(stop.activity) && !SLEEPS.containsMatchIn(stop.activity)
            val place = names.firstNotNullOfOrNull { name -> towns.filterNot { it == name }.firstNotNullOfOrNull { look("$name $it") } }
                ?: names.takeUnless { half }?.firstNotNullOfOrNull { name ->
                    look(name)?.takeIf { (lat, lon) -> centres.isEmpty() || centres.any { TravelGeoMath.calculateDistanceKm(it.first, it.second, lat, lon) < NEAR_KM } }
                }
            if (place != null) found[stop.id] = place
        }
        return Found(found, open.size - found.size)
    }

    /** The answer for the person who pressed the button. */
    fun words(found: Found): String = when {
        found.places.isEmpty() && found.missing == 0 -> "場所の名前が入った予定がありません"
        found.places.isEmpty() -> "場所が見つかりませんでした。予定の名前を、お店や名所の名前にしてみてください"
        found.missing == 0 -> "${found.places.size}か所を地図に出しました"
        else -> "${found.places.size}か所を地図に出しました（あと${found.missing}か所は見つかりませんでした）"
    }
}
