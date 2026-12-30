package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.platform.fmt
import com.example.service.OsmPoiResult
import com.example.service.TravelGeoMath
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/** Asks the open map for places around a point, and makes a list out of the answer that a family can read. Pure. */
object NearbyPlaces {
    /** In a city there are a thousand restaurants within the wide ring: then the narrow one already has enough, and the nearest. */
    val RINGS_METRES = listOf(700, 2500)
    private const val ASKED = 400
    const val SHOWN = 20

    /** The map answers in no particular order, so it is asked for more than is shown: the nearest have to be among them. */
    fun question(category: String, lat: Double, lon: Double, metres: Int): String {
        val around = "(around:$metres,$lat,$lon)"
        val kinds = when (category) {
            "food" -> listOf("nwr[\"amenity\"~\"^(restaurant|cafe|fast_food|food_court|ice_cream)$\"][\"name\"]$around;")
            "care" -> listOf(
                "nwr[\"amenity\"~\"^(toilets|pharmacy|clinic|hospital|doctors)$\"]$around;",
                "nwr[\"shop\"=\"chemist\"]$around;", "nwr[\"changing_table\"=\"yes\"]$around;"
            )
            else -> listOf(
                "nwr[\"tourism\"~\"^(attraction|museum|gallery|viewpoint|theme_park|zoo|aquarium)$\"][\"name\"]$around;",
                "nwr[\"amenity\"~\"^(restaurant|cafe)$\"][\"name\"]$around;", "nwr[\"leisure\"~\"^(park|playground)$\"][\"name\"]$around;"
            )
        }
        return "[out:json][timeout:9];(${kinds.joinToString("")});out center $ASKED;"
    }

    fun read(answer: JsonObject, lat: Double, lon: Double, language: AppLanguage): List<OsmPoiResult> {
        val s = AppLocalization.stringsFor(language).extra
        val shown = AppLanguage.resolveEffective(language)
        val japanese = shown == AppLanguage.JA
        val own = AppLocalization.stringsFor(language).services.wikiLangSubdomain
        return answer["elements"]?.jsonArray.orEmpty().mapNotNull { each ->
            val place = each.jsonObject
            val tags = place["tags"]?.jsonObject ?: return@mapNotNull null
            fun tag(key: String): String? = tags[key]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            val at = if (place["lat"] != null) place else place["center"]?.jsonObject ?: return@mapNotNull null
            val pLat = at["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val pLon = at["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val kind = tag("tourism") ?: tag("amenity") ?: tag("leisure") ?: tag("shop")?.let { "pharmacy" } ?: "attraction"
            // The name on the sign: in Japan that is the plain name. English comes first only for those who do not read it.
            val name = tag("name:$own") ?: (if (japanese) tag("name") ?: tag("name:en") else tag("name:en") ?: tag("name"))
                ?: (if (kind == "toilets") (if (japanese) "トイレ" else "Toilets") else return@mapNotNull null)
            val metres = (TravelGeoMath.calculateDistanceKm(lat, lon, pLat, pLon) * 1000).roundToInt()
            val note = listOfNotNull(
                tag("cuisine")?.let { s.osmNoteCuisineFmt.fmt(cuisine(it, japanese)) },
                s.osmNoteChangingTable.takeIf { tag("changing_table") == "yes" },
                s.osmNoteWheelchair.takeIf { tag("wheelchair") == "yes" },
                tag("opening_hours")?.let { s.osmNoteHoursFmt.fmt(hours(it, japanese)) }
            ).joinToString(" / ").ifEmpty { s.osmNoteDefault }
            metres to OsmPoiResult(name, kind, pLat, pLon, note, metres)
        }.sortedBy { it.first }.map { it.second }.distinctBy { if (it.category == "toilets") "${it.latitude},${it.longitude}" else it.name }.take(SHOWN)
    }

    /** "350m" or "1.2km". */
    fun away(metres: Int): String = if (metres < 1000) "${metres / 10 * 10}m" else "${metres / 100 / 10}.${metres / 100 % 10}km"

    private val CUISINES = mapOf(
        "japanese" to "和食", "ramen" to "ラーメン", "sushi" to "寿司", "udon" to "うどん", "soba" to "そば", "noodle" to "めん類", "noodles" to "めん類",
        "chinese" to "中華", "italian" to "イタリアン", "pizza" to "ピザ", "pasta" to "パスタ", "french" to "フレンチ", "indian" to "インド料理", "curry" to "カレー",
        "burger" to "ハンバーガー", "chicken" to "チキン", "coffee_shop" to "コーヒー", "coffee" to "コーヒー", "cake" to "ケーキ", "dessert" to "デザート",
        "ice_cream" to "アイス", "korean" to "韓国料理", "thai" to "タイ料理", "vietnamese" to "ベトナム料理", "yakiniku" to "焼肉", "yakitori" to "焼き鳥",
        "tonkatsu" to "とんかつ", "tempura" to "天ぷら", "okonomiyaki" to "お好み焼き", "takoyaki" to "たこ焼き", "gyudon" to "牛丼", "beef_bowl" to "牛丼",
        "gyoza" to "ぎょうざ", "seafood" to "海鮮", "fish" to "魚", "unagi" to "うなぎ", "steak_house" to "ステーキ", "steak" to "ステーキ", "barbecue" to "焼肉",
        "sandwich" to "サンドイッチ", "bakery" to "パン", "breakfast" to "朝食", "donut" to "ドーナツ", "pancake" to "パンケーキ", "crepe" to "クレープ",
        "american" to "アメリカ料理", "spanish" to "スペイン料理", "mexican" to "メキシコ料理", "asian" to "アジア料理", "western" to "洋食", "family" to "ファミレス",
        "family_restaurant" to "ファミレス", "hamburger" to "ハンバーグ", "shabu_shabu" to "しゃぶしゃぶ", "sukiyaki" to "すき焼き", "izakaya" to "居酒屋",
        "regional" to "郷土料理", "international" to "各国料理", "tea" to "お茶", "bubble_tea" to "タピオカ", "hot_pot" to "鍋", "nabe" to "鍋"
    )

    internal fun cuisine(raw: String, japanese: Boolean): String =
        raw.split(';', ',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            .map { if (japanese) CUISINES[it] ?: it.replace('_', ' ') else it.replace('_', ' ') }.distinct().take(3).joinToString(if (japanese) "・" else ", ")

    private val DAYS = listOf("Mo" to "月", "Tu" to "火", "We" to "水", "Th" to "木", "Fr" to "金", "Sa" to "土", "Su" to "日", "PH" to "祝日")

    /** "Mo-Fr 10:00-20:00; Sa,Su 09:00-21:00; We off" as one would say it. */
    internal fun hours(raw: String, japanese: Boolean): String {
        if (raw.trim() == "24/7") return if (japanese) "24時間" else "24 h"
        if (!japanese) return raw
        val said = raw.split(';').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("、") { part ->
            var text = part.removePrefix("Mo-Su ")
            DAYS.forEach { (short, day) -> text = text.replace(Regex("\\b$short\\b"), day) }
            text.replace(Regex("([月火水木金土日])-([月火水木金土日])"), "$1〜$2").replace(Regex("(\\d)\\s*-\\s*(\\d)"), "$1〜$2")
                .replace(Regex("(?<=[月火水木金土日])\\s*,\\s*(?=[月火水木金土日祝])"), "・").replace(Regex("\\s*\\b(off|closed)\\b"), "休み").replace("+", "から")
        }
        return said
    }
}
