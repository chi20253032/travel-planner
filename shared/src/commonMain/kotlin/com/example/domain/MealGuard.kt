package com.example.domain

import com.example.core.platform.platformFormatHms
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** How much was eaten. [restMinutes] is a rough time to leave before eating again, not medical advice. */
enum class MealAmount(val labelJa: String, val points: Int, val restMinutes: Int) {
    SNACK("つまみ食い", 1, 45),
    LIGHT("軽め", 2, 120),
    EIGHTY_PERCENT("腹八分", 3, 180),
    FULL("満腹", 4, 240),
    TOO_MUCH("食べすぎた", 6, 300),
    /** Not a meal: the user feels sick or has vomited. */
    SICK("気持ち悪い・吐いた", 0, 360)
}

@Serializable
data class MealEntry(val atMs: Long, val amount: MealAmount)

enum class MealLevel { OK, EATING, REST, SICK }

data class MealStatus(
    val level: MealLevel,
    val restUntilMs: Long,
    val todayPoints: Int,
    val title: String,
    val advice: String
) {
    val isOverDailyGuide: Boolean get() = todayPoints > MealGuard.DAILY_POINT_GUIDE
}

data class MealStop(val day: Int, val minutes: Int, val label: String, val kind: Kind) {
    enum class Kind(val gapAfterMinutes: Int) { SNACK(90), MEAL(180), BUFFET(300) }
}

/** Helps against overeating on trips. Works without a network; the log never leaves the device. */
object MealGuard {
    /** Three meals at 80% plus one snack. */
    const val DAILY_POINT_GUIDE = 10
    /** Fullness is felt with a delay, so the pause comes before the plate is empty. */
    const val PACE_REMINDER_MS = 15 * 60_000L
    const val PACE_TITLE = "いったん箸を置きましょう"
    const val PACE_BODY = "満腹感は15〜20分ほど遅れて来ます。腹八分なら、ここで終わりにしましょう。残りは持ち帰りや家族とシェアでも大丈夫です"

    private const val MINUTE_MS = 60_000L
    private const val KEEP_MS = 24 * 60 * MINUTE_MS
    private const val GRAZING_WINDOW_MS = 180 * MINUTE_MS
    private const val GRAZING_POINTS = 4
    private const val MEAL_TIMEOUT_MS = 180 * MINUTE_MS
    private const val SAME_MEAL_MINUTES = 30
    private val json = Json { ignoreUnknownKeys = true }
    private val BUFFET = Regex("食べ放題|ビュッフェ|バイキング|ブッフェ|buffet|all.you.can.eat", RegexOption.IGNORE_CASE)
    private val SNACK = Regex("食べ歩き|おやつ|カフェ|スイーツ|ソフトクリーム|アイス|かき氷|たこ焼き|屋台|喫茶|cafe|snack", RegexOption.IGNORE_CASE)
    private val MEAL = Regex("朝食|昼食|夕食|朝ごはん|昼ごはん|夜ごはん|晩ごはん|ランチ|ディナー|レストラン|会席|食事|breakfast|lunch|dinner", RegexOption.IGNORE_CASE)

    /** Meals the way they come: by day, then by hour. */
    fun inOrder(meals: List<FoodPlan>): List<FoodPlan> =
        meals.sortedWith(compareBy({ it.day }, { TripAnalyticsEngine.parseTimeMinutes(it.time) ?: Int.MAX_VALUE }))

    /** When one usually has [mealType], as the first guess for a new plan. */
    fun usualTime(mealType: String): String = when (mealType.trim()) {
        "朝食" -> "08:00"
        "夕食" -> "18:30"
        "おやつ" -> "15:00"
        else -> "12:00"
    }

    fun decode(raw: String): List<MealEntry> =
        if (raw.isBlank()) emptyList()
        else runCatching { json.decodeFromString(ListSerializer(MealEntry.serializer()), raw) }.getOrDefault(emptyList())

    private fun encode(entries: List<MealEntry>): String = json.encodeToString(ListSerializer(MealEntry.serializer()), entries)

    /** Adds an entry and drops everything older than a day. */
    fun add(raw: String, amount: MealAmount, nowMs: Long): String =
        encode(recent(decode(raw), nowMs) + MealEntry(nowMs, amount))

    /** [raw] without entries older than a day; the same text when there is nothing to drop. */
    fun prune(raw: String, nowMs: Long): String {
        val all = decode(raw)
        val kept = recent(all, nowMs)
        return if (kept.size == all.size) raw else if (kept.isEmpty()) "" else encode(kept)
    }

    fun removeLast(raw: String): String = encode(decode(raw).dropLast(1))

    private fun recent(entries: List<MealEntry>, nowMs: Long) =
        entries.filter { it.atMs <= nowMs && nowMs - it.atMs < KEEP_MS }.sortedBy { it.atMs }

    fun isEating(startedAtMs: Long, nowMs: Long): Boolean =
        startedAtMs > 0 && nowMs - startedAtMs in 0 until MEAL_TIMEOUT_MS

    fun status(raw: String, startedAtMs: Long, nowMs: Long): MealStatus {
        val entries = recent(decode(raw), nowMs)
        val sinceMidnightMs = (TripAnalyticsEngine.parseTimeMinutes(platformFormatHms(nowMs)) ?: 0) * MINUTE_MS
        val today = entries.filter { nowMs - it.atMs <= sinceMidnightMs }.sumOf { it.amount.points }
        val sickUntil = entries.lastOrNull { it.amount == MealAmount.SICK }?.let { it.atMs + it.amount.restMinutes * MINUTE_MS } ?: 0L
        val restUntil = restUntil(entries)
        return when {
            sickUntil > nowMs -> MealStatus(
                MealLevel.SICK, sickUntil, today,
                "今日はもう食べずに休みましょう",
                "・吐いた後30分ほどは飲食を控え、落ち着いたら水や経口補水液を一口ずつ\n" +
                    "・食べるのは吐き気がおさまってから。おかゆやうどんを少しだけ\n" +
                    "・あおむけを避け、横向きで休む。お風呂とお酒は控える\n" +
                    "・水も飲めない、強い腹痛が続く、ぐったりしているときは受診（相談は #7119、子どもは #8000。地域により利用不可）\n" +
                    "・血や黒いものを吐いた、胸の痛み、息苦しさ、意識がぼんやりするときは119"
            )
            isEating(startedAtMs, nowMs) -> {
                val minutes = (nowMs - startedAtMs) / MINUTE_MS
                MealStatus(
                    MealLevel.EATING, restUntil, today, "食事中（${minutes}分経過）",
                    if (nowMs - startedAtMs >= PACE_REMINDER_MS) PACE_BODY else "ゆっくりよく噛んで。15分たったら一度お知らせします"
                )
            }
            restUntil > nowMs -> MealStatus(
                MealLevel.REST, restUntil, today,
                "次に食べるのは ${clock(restUntil)} 以降が目安",
                (if (today > DAILY_POINT_GUIDE) "今日はもう十分食べています。次は軽めにしましょう。" else "") +
                    "気になるお店は持ち帰りか、家族とシェアがおすすめです"
            )
            else -> MealStatus(
                MealLevel.OK, 0L, today, "食べても大丈夫そうです",
                if (today >= DAILY_POINT_GUIDE) "今日はもう十分食べています。次は軽めにしましょう" else "注文は一度に全部ではなく、少なめから。腹八分で止めましょう"
            )
        }
    }

    private fun restUntil(entries: List<MealEntry>): Long {
        val meals = entries.filter { it.amount != MealAmount.SICK }
        val last = meals.lastOrNull() ?: return 0L
        val single = meals.maxOf { it.atMs + it.amount.restMinutes * MINUTE_MS }
        // Many small bites while strolling add up to a full meal.
        val grazed = meals.filter { last.atMs - it.atMs <= GRAZING_WINDOW_MS }.sumOf { it.amount.points } >= GRAZING_POINTS
        return if (grazed) maxOf(single, last.atMs + MealAmount.FULL.restMinutes * MINUTE_MS) else single
    }

    fun clock(ms: Long): String = platformFormatHms(ms).take(5)

    /** Timed food stops from both the meal plan and the itinerary, without counting one meal twice. */
    fun stops(foodPlans: List<FoodPlan>, timeline: List<TimelineItem>): List<MealStop> {
        val planned = foodPlans.mapNotNull { food ->
            val minutes = TripAnalyticsEngine.parseTimeMinutes(food.time) ?: return@mapNotNull null
            val text = "${food.mealType} ${food.restaurantName} ${food.note}"
            MealStop(food.day, minutes, food.restaurantName, kindOf(text) ?: MealStop.Kind.MEAL)
        }
        val fromTimeline = timeline.mapNotNull { item ->
            val minutes = TripAnalyticsEngine.parseTimeMinutes(item.time) ?: return@mapNotNull null
            kindOf(item.activity)?.let { MealStop(item.day, minutes, item.activity, it) }
        }.filter { stop ->
            planned.none { it.day == stop.day && kotlin.math.abs(it.minutes - stop.minutes) <= SAME_MEAL_MINUTES }
        }
        return (planned + fromTimeline).sortedWith(compareBy({ it.day }, { it.minutes }))
    }

    private fun kindOf(text: String): MealStop.Kind? = when {
        BUFFET.containsMatchIn(text) -> MealStop.Kind.BUFFET
        SNACK.containsMatchIn(text) -> MealStop.Kind.SNACK
        MEAL.containsMatchIn(text) -> MealStop.Kind.MEAL
        else -> null
    }

    /** Food stops planned too close together, found before the trip starts. */
    fun planWarnings(stops: List<MealStop>): List<String> = stops.zipWithNext().mapNotNull { (a, b) ->
        val gap = b.minutes - a.minutes
        // A light snack before a meal needs less room than a meal does.
        val needed = if (b.kind == MealStop.Kind.SNACK) minOf(a.kind.gapAfterMinutes, 120) else a.kind.gapAfterMinutes
        if (a.day != b.day || gap >= needed) null
        else "${a.day}日目：「${a.label}」から「${b.label}」まで${duration(gap)}しかありません（目安は${duration(needed)}以上）"
    }

    private fun duration(minutes: Int): String = when {
        minutes < 60 -> "${minutes}分"
        minutes % 60 == 0 -> "${minutes / 60}時間"
        else -> "${minutes / 60}時間${minutes % 60}分"
    }

    /** Warns when the next food stop of today comes before the stomach had its rest. */
    fun nextStopWarning(status: MealStatus, stops: List<MealStop>, day: Int?, nowMs: Long): String? {
        if (day == null || status.restUntilMs <= nowMs) return null
        val nowMinutes = TripAnalyticsEngine.parseTimeMinutes(platformFormatHms(nowMs)) ?: return null
        val restMinutes = (status.restUntilMs - nowMs) / MINUTE_MS
        val next = stops.firstOrNull { it.day == day && it.minutes >= nowMinutes } ?: return null
        if (next.minutes - nowMinutes >= restMinutes) return null
        val time = "${next.minutes / 60}:${(next.minutes % 60).toString().padStart(2, '0')}"
        return if (status.level == MealLevel.SICK) "次の予定「${next.label}」（$time）は見送りましょう"
        else "次の予定「${next.label}」（$time）は早すぎます。${clock(status.restUntilMs)}以降にずらすか、量を減らしましょう"
    }
}
