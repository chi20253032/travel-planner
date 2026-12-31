package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.TimelineItem
import com.example.service.WeatherForecastData
import com.example.service.TravelGeoMath
import kotlin.math.ceil

/** When to set off for the next stop. [travelMinutes] is null when the way there is not known. */
data class DepartureHint(val leaveAtMinutes: Int, val minutesLeft: Int, val travelMinutes: Int?)

/** The three questions of a day out: what is next, when to leave, what to bring. Pure. */
object TodayGuide {
    const val PREPARE_MINUTES = 10
    private const val WALK_KM = 1.5
    /** Up to here in town traffic, beyond it on a fast road or line. */
    private const val TOWN_KM = 60.0
    /** Farther than this one flies or takes a fast train, which the plan knows better than a distance does. */
    private const val MAX_KM = 200.0

    /**
     * Rough time for the way between two places: on foot when near, else by car or train with a wait.
     * Null after a ride: the ride itself is the way, and its position is only where one got on.
     */
    fun travelMinutes(from: TimelineItem?, to: TimelineItem): Int? {
        if (TripRide.isRide(from)) return null
        val km = distanceKm(from, to)?.takeIf { it <= MAX_KM } ?: return null
        val minutes = when {
            km <= WALK_KM -> km / 4.0 * 60
            else -> 10 + minOf(km, TOWN_KM) / 30.0 * 60 + (km - TOWN_KM).coerceAtLeast(0.0) / 60.0 * 60
        }
        return ceil(minutes / 5.0).toInt().coerceAtLeast(1) * 5
    }

    fun distanceKm(from: TimelineItem?, to: TimelineItem): Double? {
        val fromLat = from?.latitude ?: return null
        val fromLon = from.longitude ?: return null
        return TravelGeoMath.calculateDistanceKm(fromLat, fromLon, to.latitude ?: return null, to.longitude ?: return null)
    }

    fun departure(status: TripDayStatus): DepartureHint? {
        val next = status.next?.takeIf { it.day == status.day } ?: return null
        val at = TripAnalyticsEngine.parseTimeMinutes(next.time) ?: return null
        val place = status.current ?: status.todayItems.lastOrNull { it.isDone && it.latitude != null }
        val travel = travelMinutes(place, next)
        val leave = at - (travel ?: 0) - PREPARE_MINUTES
        return DepartureHint(leave.coerceAtLeast(0), leave - status.nowMinutes, travel)
    }

    /** Things to have on oneself today: from the weather, from what is planned, and what is still not packed. */
    fun toBring(
        status: TripDayStatus,
        weather: WeatherForecastData?,
        checklist: List<ChecklistItem>
    ): List<String> = buildList {
        if (weather != null) {
            if (weather.precipitationProbPercent >= 40) add("傘（雨 ${weather.precipitationProbPercent}%）")
            if (weather.maxTempCelsius >= 28) add("帽子・飲み物・塩分")
            if (weather.minTempCelsius <= 8) add("上着・手袋")
        }
        val open = status.todayItems.filterNot { it.isDone }.joinToString(" ") { "${it.activity} ${it.note}" }.replace(ONLY_NAMES, "")
        PLACES.forEach { (words, thing) -> if (words.any { it in open }) add(thing) }
        checklist.filter { !it.isChecked && !it.name.startsWith(TripDay.CHECKOUT_PREFIX) }.take(3).forEach {
            add(it.name.trim() + if (it.assignee.isBlank()) "" else "（${it.assignee.trim()}）")
        }
    }.distinct()

    /** Towns with the sea, a castle or a temple in their name only: nobody needs a towel to go to Atami. */
    private val ONLY_NAMES = Regex("熱海|東海|宮城|茨城|城崎|吉祥寺|高円寺|国分寺")

    private val PLACES = listOf(
        listOf("夜行", "夜間バス", "深夜バス") to "ネックピロー・アイマスク・耳栓・歯みがき",
        listOf("新幹線", "特急", "飛行機", "フェリー") to "きっぷ・予約の画面",
        listOf("温泉", "銭湯", "足湯") to "タオル",
        listOf("海水浴", "ビーチ", "海で", "海へ", "プール", "川遊び", "水族館") to "着替え・タオル",
        listOf("登山", "ハイキング", "山頂") to "歩きやすい靴・飲み物",
        listOf("神社", "寺", "城", "市場", "屋台") to "小銭"
    )
}
