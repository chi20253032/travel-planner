package com.example.domain

import com.example.core.platform.platformCurrentDateIso
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The weather of one day; [rainByHour] is how likely rain is from 0 to 23 o'clock, where that is known. */
@Serializable
data class DayForecast(
    val dateIso: String,
    val weatherCode: Int,
    val maxC: Double,
    val minC: Double,
    val rainPercent: Int = 0,
    val rainByHour: List<Int> = emptyList()
)

/** The weather where the trip goes, for as many days as can be forecast. */
@Serializable
data class TripForecast(val place: String, val days: List<DayForecast>, val fetchedAtMs: Long = 0) {
    fun on(dateIso: String?): DayForecast? = days.find { it.dateIso == dateIso }

    companion object {
        /** So many days, today among them, can be forecast. */
        const val REACH = 16
        private const val LIKELY = 50

        fun parse(place: String, root: JsonObject, nowMs: Long): TripForecast {
            val daily = root["daily"]?.jsonObject ?: return TripForecast(place, emptyList(), nowMs)
            fun column(name: String): JsonArray? = daily[name]?.jsonArray
            val hours = root["hourly"]?.jsonObject?.let { hourly ->
                val times = hourly["time"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content.take(10) }
                val rain = hourly["precipitation_probability"]?.jsonArray.orEmpty().map { it.jsonPrimitive.intOrNull ?: 0 }
                times.zip(rain).groupBy({ it.first }, { it.second })
            }.orEmpty()
            val days = column("time").orEmpty().mapIndexedNotNull { i, time ->
                val date = time.jsonPrimitive.content
                DayForecast(
                    date,
                    column("weather_code")?.getOrNull(i)?.jsonPrimitive?.intOrNull ?: return@mapIndexedNotNull null,
                    column("temperature_2m_max")?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: return@mapIndexedNotNull null,
                    column("temperature_2m_min")?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: return@mapIndexedNotNull null,
                    column("precipitation_probability_max")?.getOrNull(i)?.jsonPrimitive?.intOrNull ?: 0,
                    hours[date].orEmpty()
                )
            }
            return TripForecast(place, days, nowMs)
        }

        /** The date of day [day] of a trip that starts on [start], or null where the start is not a date. */
        fun dateOf(start: String?, day: Int): String? =
            start?.trim()?.takeIf(TripDates::isDate)?.let { TripDates.iso(TripDates.epochDay(it) + day - 1) }

        /** How many days until the first day of the trip can be forecast; 0 when it can already, null without a date or once it is over. */
        fun daysUntilKnown(start: String?, length: Int, today: String = platformCurrentDateIso()): Int? {
            val first = TripDates.epochDay(dateOf(start, 1) ?: return null)
            val now = TripDates.epochDay(today)
            return if (first + length - 1 < now) null else (first - now - REACH + 1).coerceAtLeast(0)
        }

        /** What this weather asks for and what is not on the packing list yet, by any of its names. */
        fun toPack(days: List<DayForecast>, packed: List<String>): List<String> {
            if (days.isEmpty()) return emptyList()
            val wanted = buildList {
                if (days.any { it.rainPercent >= 40 }) add("折りたたみ傘" to listOf("傘", "レインコート", "カッパ", "雨具", "umbrella"))
                if (days.any { it.maxC >= 28 }) {
                    add("帽子" to listOf("帽子", "キャップ", "hat"))
                    add("日焼け止め" to listOf("日焼け", "sunscreen"))
                }
                if (days.any { it.maxC >= 31 }) add("飲み物と塩分" to listOf("飲み物", "水筒", "塩", "water"))
                if (days.any { it.minC <= 12 }) add("上着" to listOf("上着", "コート", "ジャケット", "ダウン", "jacket", "coat"))
                if (days.any { it.minC <= 4 }) add("手袋とマフラー" to listOf("手袋", "マフラー", "glove", "scarf"))
                if (days.any { it.weatherCode in 71..77 || it.weatherCode in 85..86 }) add("すべりにくい靴" to listOf("すべり", "滑り", "スノー", "ブーツ", "boots"))
            }
            return wanted.filter { (_, names) -> packed.none { item -> names.any { item.contains(it, ignoreCase = true) } } }.map { it.first }
        }

        /** "15時〜18時ごろ雨", the first stretch of likely rain from [fromHour] on, or null. */
        fun rainSays(day: DayForecast, fromHour: Int = 6): String? {
            val from = (fromHour..23).firstOrNull { (day.rainByHour.getOrNull(it) ?: 0) >= LIKELY } ?: return null
            val until = (from..23).firstOrNull { (day.rainByHour.getOrNull(it) ?: 0) < LIKELY }
            return when {
                from == fromHour && until == null -> "このあとずっと雨になりそうです"
                until == null -> "${from}時ごろから雨になりそうです"
                from == fromHour -> "${until}時ごろまで雨になりそうです"
                else -> "${from}時から${until}時ごろ、雨になりそうです"
            }
        }
    }
}
