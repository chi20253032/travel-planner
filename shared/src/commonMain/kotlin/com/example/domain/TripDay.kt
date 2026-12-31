package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.platform.fmt
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.core.platform.platformFormatHms
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan

/** What matters on one day of a trip that is under way. */
data class TripDayStatus(
    val day: Int,
    val totalDays: Int,
    val nowMinutes: Int,
    val todayItems: List<TimelineItem>,
    /** The latest stop that has begun and is not ticked off. */
    val current: TimelineItem?,
    /** The next stop that is still to come, today or on a later day. */
    val next: TimelineItem?,
    val minutesToNext: Int?,
    val tomorrowItems: List<TimelineItem>,
    /** Stops of earlier days that were not reached. */
    val leftovers: List<TimelineItem>
) {
    val isLastDay: Boolean get() = day >= totalDays
    val doneCount: Int get() = todayItems.count { it.isDone }
    /** The first morning after a night away, when things get left behind in the room. */
    val isCheckoutDay: Boolean get() = day > 1 && isLastDay
}

data class DailyBudget(val leftTotal: Long, val perDay: Long, val spentToday: Long, val daysLeft: Int)

/** Where the money is heading: [over] too much at the end if it goes on like this. [perDay] from tomorrow on keeps it within the budget. */
data class BudgetOutlook(val over: Long, val perDay: Long)

/** Works out where a trip stands right now. Pure, so every date and time can be tested. */
object TripDay {
    private const val MINUTES_PER_DAY = 24 * 60
    private const val LATE_NIGHT_MINUTES = 3 * 60
    private const val MEANINGFUL_PERCENT = 25
    const val CHECKOUT_PREFIX = "退室前："
    val CHECKOUT_ITEMS = listOf(
        "充電器・ケーブル（コンセント）", "スマホ・財布・きっぷ", "冷蔵庫の中", "金庫・引き出し",
        "洗面所・お風呂", "クローゼット・ハンガー", "布団・ベッドの中と下", "子どもの物・おもちゃ", "部屋の鍵を返す"
    ).map { CHECKOUT_PREFIX + it }

    fun nowMinutes(nowMs: Long = platformCurrentTimeMillis()): Int =
        TripAnalyticsEngine.parseTimeMinutes(platformFormatHms(nowMs)) ?: 0

    /** Day number of today, or null before the trip and after it. Undecided plans count when dated. */
    fun current(
        plan: TravelPlan?,
        timeline: List<TimelineItem> = emptyList(),
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): Int? {
        val day = plan?.let { TripAutoMode.dayNumber(it, daysUntil) } ?: return null
        return day.takeIf { it in 1..length(plan, timeline) }
    }

    /** The label of a plan may be shorter than its itinerary. */
    fun length(plan: TravelPlan, timeline: List<TimelineItem> = emptyList()): Int =
        maxOf(TripAutoMode.tripLengthDays(plan.days), timeline.maxOfOrNull { it.day } ?: 1)

    internal fun absoluteMinutes(item: TimelineItem): Int? =
        TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { (item.day - 1) * MINUTES_PER_DAY + it }

    private fun timed(timeline: List<TimelineItem>): List<Pair<Int, TimelineItem>> =
        timeline.mapNotNull { item -> absoluteMinutes(item)?.let { it to item } }
            .sortedWith(compareBy({ it.first }, { TripAnalyticsEngine.effectiveSortOrder(it.second.sortOrder) }))

    fun nextStop(timeline: List<TimelineItem>, day: Int, nowMinutes: Int): TimelineItem? {
        val now = (day - 1) * MINUTES_PER_DAY + nowMinutes
        return timed(timeline).firstOrNull { (at, item) -> at > now && !item.isDone }?.second
    }

    /** What comes next at this moment: the first stop of a trip that is not under way, and null once all is over. */
    fun upcoming(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        nowMinutes: Int = nowMinutes(),
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TimelineItem? = when (val today = current(plan, timeline, daysUntil)) {
        null -> TripAnalyticsEngine.sortTimelineChronologically(timeline).firstOrNull()
        else -> nextStop(timeline, today, nowMinutes)
    }

    fun status(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        nowMinutes: Int,
        daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
    ): TripDayStatus? {
        val day = current(plan, timeline, daysUntil) ?: return null
        val now = (day - 1) * MINUTES_PER_DAY + nowMinutes
        val today = TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter { it.day == day })
        val stops = timed(timeline)
        val next = nextStop(timeline, day, nowMinutes)
        // Late-night stops such as "25:00" belong to the evening before, so yesterday's last stop may still be on.
        // So may a night bus, until it arrives at the first stop of the morning.
        val nightRide = TripRide.nightRide(timeline, day - 1)
        val current = stops.lastOrNull { (at, item) ->
            at <= now && !item.isDone && (
                item.day == day ||
                    (at >= (day - 1) * MINUTES_PER_DAY && now - at <= LATE_NIGHT_MINUTES) ||
                    (item.id == nightRide?.id && now - at <= TripRide.MAX_NIGHT_RIDE_MINUTES)
                )
        }?.second
        // Someone who never ticks anything off has not missed everything.
        val tickedDays = timeline.filter { it.isDone }.map { it.day }.toSet()
        return TripDayStatus(
            day = day,
            totalDays = length(plan!!, timeline),
            nowMinutes = nowMinutes,
            todayItems = today,
            current = current,
            next = next,
            minutesToNext = next?.let(::absoluteMinutes)?.minus(now),
            tomorrowItems = TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter { it.day == day + 1 }),
            leftovers = timeline.filter { it.day < day && it.day in tickedDays && !it.isDone && it.id != current?.id }
        )
    }

    /** Moves the stops [ids] behind the other stops of [toDay]; their old times no longer apply. */
    fun moveToDay(timeline: List<TimelineItem>, ids: Set<Int>, toDay: Int): List<TimelineItem> {
        var order = TripAnalyticsEngine.nextSortOrderForDay(timeline, toDay)
        val moved = TripAnalyticsEngine.sortTimelineForDisplay(timeline.filter { it.id in ids })
            .associate { it.id to it.copy(day = toDay, time = "", sortOrder = order++, isDone = false) }
        return timeline.map { moved[it.id] ?: it }
    }

    /** What is left for food, souvenirs and the like. Fares and lodging are usually paid in advance. */
    fun dailyBudget(
        budget: TravelBudget?,
        expenses: List<ExpenseRecord>,
        status: TripDayStatus,
        todayIso: String = platformCurrentDateIso()
    ): DailyBudget? {
        val planned = budget?.let { it.foodCost + it.souvenirCost + it.otherCost } ?: 0L
        if (planned <= 0L) return null
        val daily = Settlement.costs(expenses).filterNot { it.category.contains("交通") || it.category.contains("宿泊") }
        val spentToday = daily.filter { it.date.trim() == todayIso }.sumOf { it.amount }
        val left = planned - daily.sumOf { it.amount }
        val daysLeft = (status.totalDays - status.day + 1).coerceAtLeast(1)
        // Counted from this morning, so that lunch does not shrink what today was allowed to cost.
        val perDay = ((left + spentToday) / daysLeft).coerceAtLeast(0L)
        return DailyBudget(left, perDay, spentToday, daysLeft)
    }

    /**
     * A word in time: null while the money lasts, and also once it is gone, which is said elsewhere. A trip is judged
     * by its days so far, and only when enough was spent for that to mean something.
     */
    fun budgetOutlook(budget: TravelBudget?, money: DailyBudget?, status: TripDayStatus): BudgetOutlook? {
        val planned = budget?.let { it.foodCost + it.souvenirCost + it.otherCost } ?: return null
        if (money == null || planned <= 0L || money.leftTotal < 0L || status.isLastDay) return null
        val spent = planned - money.leftTotal
        if (spent * 100 < planned * MEANINGFUL_PERCENT) return null
        val before = spent - money.spentToday
        val usual = if (status.day > 1) before / (status.day - 1) else 0L
        // Today is not over: it will cost at least what the days before it did.
        val soFar = before + maxOf(money.spentToday, usual)
        val later = status.totalDays - status.day
        val end = soFar + soFar / status.day * later
        // Close to the budget is within it.
        if (end * 100 <= planned * 105) return null
        return BudgetOutlook(over = end - planned, perDay = ((planned - soFar) / later).coerceAtLeast(0L))
    }

    fun checkoutItems(checklist: List<ChecklistItem>): List<ChecklistItem> =
        checklist.filter { it.name.startsWith(CHECKOUT_PREFIX) }

    /** "2日目" in the language of [strings]. */
    fun dayLabel(day: Int, strings: AppStrings): String =
        if (AppLanguage.resolveEffective(strings.language) == AppLanguage.JA) "${day}日目" else strings.extra.itDayPickerFmt.fmt(day)

    fun duration(minutes: Int): String = when {
        minutes < 60 -> "${minutes}分"
        minutes % 60 == 0 -> "${minutes / 60}時間"
        else -> "${minutes / 60}時間${minutes % 60}分"
    }
}
