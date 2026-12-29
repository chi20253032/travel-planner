package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.platform.fmt
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan

enum class AlertSeverity {
    INFO,
    WARNING,
    ACTION_REQUIRED
}

@Immutable
data class TripHealthAlert(
    val id: String,
    val severity: AlertSeverity,
    val title: String,
    val detail: String,
    val actionLabel: String,
    val targetTabRoute: String,
    val glyph: String
)

@Immutable
data class TimelineConflictIssue(
    val day: Int,
    val firstId: Int,
    val secondId: Int,
    val firstLabel: String,
    val secondLabel: String,
    val gapMinutes: Int,
    val isExactCollision: Boolean
)

@Immutable
data class BudgetCategorySegment(
    val key: String,
    val label: String,
    val amount: Long,
    val ratio: Float,
    val colorHex: Long
)

@Immutable
data class TripHealthReport(
    val readinessScore: Int = 0,
    val readinessGrade: String = "C",
    val readinessSummary: String = "",
    val timelineCount: Int = 0,
    val daysCovered: Int = 0,
    val isChronologicallySorted: Boolean = true,
    val overlapIssues: List<TimelineConflictIssue> = emptyList(),
    val nextEvent: TimelineItem? = null,
    val packingTotal: Int = 0,
    val packingDone: Int = 0,
    val packingPercent: Int = 0,
    val plannedBudgetTotal: Long = 0L,
    val actualExpenseTotal: Long = 0L,
    val budgetBurnRatio: Float = 0f,
    val isOverBudget: Boolean = false,
    val budgetSegments: List<BudgetCategorySegment> = emptyList(),
    val unreservedMealCount: Int = 0,
    val memberCount: Int = 0,
    val savedShioriCount: Int = 0,
    val alerts: List<TripHealthAlert> = emptyList()
)

object TripAnalyticsEngine {

    private val timeRegex = Regex("""(\d{1,2})\s*[:：]\s*(\d{2})""")

    fun parseTimeMinutes(raw: String): Int? {
        val m = timeRegex.find(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..29 || min !in 0..59) return null
        return h * 60 + min
    }

    fun effectiveSortOrder(sortOrder: Int): Int =
        if (sortOrder > 0) sortOrder else Int.MAX_VALUE

    private fun normalizedTimeKey(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length == 4 && trimmed[1] == ':') "0$trimmed" else trimmed
    }

    val TIMELINE_DISPLAY_COMPARATOR: Comparator<TimelineItem> = compareBy<TimelineItem>(
        { it.day },
        { effectiveSortOrder(it.sortOrder) },
        { parseTimeMinutes(it.time) ?: Int.MAX_VALUE },
        { normalizedTimeKey(it.time) },
        { it.id }
    )

    fun sortTimelineForDisplay(items: List<TimelineItem>): List<TimelineItem> =
        items.sortedWith(TIMELINE_DISPLAY_COMPARATOR)

    fun reindexTimelineSortOrders(items: List<TimelineItem>): List<TimelineItem> {
        if (items.isEmpty()) return items
        val result = mutableListOf<TimelineItem>()
        items.groupBy { it.day }.entries.sortedBy { it.key }.forEach { (_, dayItems) ->
            dayItems.forEachIndexed { idx, item ->
                result.add(item.copy(sortOrder = idx + 1))
            }
        }
        return result
    }

    /**
     * Repairs legacy `sortOrder <= 0` rows into 1-based per-day order using display order,
     * while leaving plans that already use positive `sortOrder` values completely untouched.
     */
    fun repairLegacyTimelineSortOrders(items: List<TimelineItem>): List<TimelineItem> {
        if (items.none { it.sortOrder <= 0 }) return items
        return reindexTimelineSortOrders(sortTimelineForDisplay(items))
    }

    fun nextSortOrderForDay(items: List<TimelineItem>, day: Int): Int =
        (items.filter { it.day == day }.maxOfOrNull { it.sortOrder }?.coerceAtLeast(0) ?: 0) + 1

    fun sortTimelineChronologically(items: List<TimelineItem>): List<TimelineItem> {
        val sorted = items.sortedWith(
            compareBy<TimelineItem>(
                { it.day },
                { parseTimeMinutes(it.time) ?: Int.MAX_VALUE },
                { normalizedTimeKey(it.time) },
                { effectiveSortOrder(it.sortOrder) },
                { it.id }
            )
        )
        return reindexTimelineSortOrders(sorted)
    }

    fun isTimelineChronologicallySorted(items: List<TimelineItem>): Boolean {
        if (items.size <= 1) return true
        val sorted = sortTimelineChronologically(items)
        return items.zip(sorted).all { (a, b) -> a.id == b.id && a.day == b.day && a.time == b.time }
    }

    fun detectTimelineIssues(items: List<TimelineItem>): List<TimelineConflictIssue> {
        val issues = mutableListOf<TimelineConflictIssue>()
        val byDay = items.groupBy { it.day }
        byDay.entries.sortedBy { it.key }.forEach { (day, dayItems) ->
            val timed = dayItems.mapNotNull { item ->
                parseTimeMinutes(item.time)?.let { mins -> item to mins }
            }.sortedBy { it.second }

            for (i in 0 until timed.size - 1) {
                val (a, aMin) = timed[i]
                val (b, bMin) = timed[i + 1]
                val gap = bMin - aMin
                if (gap == 0) {
                    issues.add(
                        TimelineConflictIssue(
                            day = day,
                            firstId = a.id,
                            secondId = b.id,
                            firstLabel = "${a.time} ${a.activity}",
                            secondLabel = "${b.time} ${b.activity}",
                            gapMinutes = 0,
                            isExactCollision = true
                        )
                    )
                } else if (gap in 1..14) {
                    issues.add(
                        TimelineConflictIssue(
                            day = day,
                            firstId = a.id,
                            secondId = b.id,
                            firstLabel = "${a.time} ${a.activity}",
                            secondLabel = "${b.time} ${b.activity}",
                            gapMinutes = gap,
                            isExactCollision = false
                        )
                    )
                }
            }
        }
        return issues
    }

    private fun localizedOtherLabel(language: AppLanguage): String =
        when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> "その他"
            AppLanguage.ZH_CN, AppLanguage.ZH_TW -> "其他"
            AppLanguage.KO -> "기타"
            AppLanguage.ES -> "Otros"
            AppLanguage.FR -> "Autres"
            AppLanguage.DE -> "Sonstiges"
            AppLanguage.PT -> "Outros"
            else -> "Other"
        }

    fun buildBudgetSegments(
        budget: TravelBudget?,
        language: AppLanguage = AppLanguage.JA
    ): List<BudgetCategorySegment> {
        if (budget == null) return emptyList()
        val strings = AppLocalization.stringsFor(language)
        val raw = listOf(
            Triple("transport", strings.wallet.expCatTransport, budget.transportCost to 0xFF6366F1L),
            Triple("accommodation", strings.wallet.expCatLodging, budget.accommodationCost to 0xFFEC4899L),
            Triple("food", strings.wallet.expCatFood, budget.foodCost to 0xFFF59E0BL),
            Triple("souvenir", strings.wallet.expCatSouvenir, budget.souvenirCost to 0xFF10B981L),
            Triple("other", localizedOtherLabel(language), budget.otherCost to 0xFF06B6D4L)
        ).filter { it.third.first > 0L }
        val total = raw.sumOf { it.third.first }.coerceAtLeast(1L)
        return raw.map { (key, label, pair) ->
            BudgetCategorySegment(
                key = key,
                label = label,
                amount = pair.first,
                ratio = (pair.first.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                colorHex = pair.second
            )
        }
    }

    fun analyze(
        activePlan: TravelPlan?,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        foodPlans: List<FoodPlan>,
        budget: TravelBudget?,
        expenses: List<ExpenseRecord>,
        members: List<Member>,
        savedShioriCount: Int,
        language: AppLanguage = AppLanguage.JA
    ): TripHealthReport {
        val strings = AppLocalization.stringsFor(language)
        val sortedTimeline = sortTimelineChronologically(timeline)
        val isSorted = isTimelineChronologicallySorted(timeline)
        val issues = detectTimelineIssues(timeline)
        val daysCovered = timeline.map { it.day }.distinct().size
        val today = TripDay.current(activePlan, timeline)
        val nextEvent = if (today == null) sortedTimeline.firstOrNull()
        else TripDay.nextStop(timeline, today, TripDay.nowMinutes())

        val packingTotal = checklist.size
        val packingDone = checklist.count { it.isChecked }
        val packingPercent = if (packingTotal > 0) ((packingDone * 100f) / packingTotal).toInt().coerceIn(0, 100) else 0

        val plannedBudgetTotal = budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L
        val actualExpenseTotal = expenses.sumOf { it.amount }
        val budgetBurnRatio = if (plannedBudgetTotal > 0L) {
            actualExpenseTotal.toFloat() / plannedBudgetTotal.toFloat()
        } else 0f
        val isOverBudget = plannedBudgetTotal > 0L && actualExpenseTotal > plannedBudgetTotal
        val budgetSegments = buildBudgetSegments(budget, language)
        val unreservedMealCount = foodPlans.count { !it.isReserved }

        var score = 0
        if (activePlan != null) score += 10
        if (timeline.isNotEmpty()) score += if (timeline.size >= 3) 22 else 14
        if (packingTotal > 0) {
            score += (8 + (packingPercent * 0.17f).toInt())
        }
        if (plannedBudgetTotal > 0L) score += 15
        if (members.isNotEmpty()) score += 15
        if (savedShioriCount > 0) score += 13
        if (issues.any { it.isExactCollision }) score -= 6
        if (isOverBudget) score -= 5
        val clampedScore = score.coerceIn(0, 100)

        val grade = when {
            clampedScore >= 90 -> "S"
            clampedScore >= 75 -> "A"
            clampedScore >= 50 -> "B"
            else -> "C"
        }

        val summary = when {
            activePlan == null -> strings.extra.analyticsScoreNeedsWork
            clampedScore >= 90 -> strings.extra.analyticsScoreGreat
            clampedScore >= 75 -> strings.extra.analyticsScoreGood
            clampedScore >= 45 -> strings.extra.analyticsScoreFair
            else -> strings.extra.analyticsScoreNeedsWork
        }

        val alerts = mutableListOf<TripHealthAlert>()
        if (timeline.isEmpty()) {
            alerts.add(
                TripHealthAlert(
                    id = "timeline_empty",
                    severity = AlertSeverity.INFO,
                    title = strings.extra.analyticsAlertNoTimelineTitle,
                    detail = strings.extra.analyticsAlertNoTimelineDesc,
                    actionLabel = strings.tabItineraryShort,
                    targetTabRoute = "itinerary",
                    glyph = "calendar"
                )
            )
        }
        if (issues.isNotEmpty()) {
            val collisionCount = issues.count { it.isExactCollision }
            val tightCount = issues.count { !it.isExactCollision }
            alerts.add(
                TripHealthAlert(
                    id = "timeline_overlap",
                    severity = if (collisionCount > 0) AlertSeverity.ACTION_REQUIRED else AlertSeverity.WARNING,
                    title = if (collisionCount > 0) {
                        strings.extra.analyticsAlertConflictTitle
                    } else {
                        strings.extra.analyticsAlertTightTitle
                    },
                    detail = if (collisionCount > 0) {
                        strings.extra.analyticsAlertConflictDescFmt.fmt(collisionCount)
                    } else {
                        strings.extra.analyticsAlertTightDescFmt.fmt(tightCount)
                    },
                    actionLabel = strings.tabItineraryShort,
                    targetTabRoute = "itinerary",
                    glyph = "warn_amber"
                )
            )
        }
        if (!isSorted && timeline.size > 1) {
            alerts.add(
                TripHealthAlert(
                    id = "timeline_unsorted",
                    severity = AlertSeverity.INFO,
                    title = strings.extra.itSortChronoBtn,
                    detail = strings.itinerary.sortChronoBtn,
                    actionLabel = strings.extra.itSortNowBtn,
                    targetTabRoute = "itinerary",
                    glyph = "calendar"
                )
            )
        }
        if (isOverBudget) {
            val over = actualExpenseTotal - plannedBudgetTotal
            alerts.add(
                TripHealthAlert(
                    id = "budget_overspend",
                    severity = AlertSeverity.ACTION_REQUIRED,
                    title = strings.extra.analyticsAlertOverBudgetTitle,
                    detail = strings.extra.analyticsAlertOverBudgetDescFmt.fmt(over),
                    actionLabel = strings.tabWalletLogShort,
                    targetTabRoute = "wallet_log",
                    glyph = "wallet"
                )
            )
        }
        if (unreservedMealCount > 0) {
            alerts.add(
                TripHealthAlert(
                    id = "unreserved_meals",
                    severity = AlertSeverity.WARNING,
                    title = strings.extra.analyticsAlertUnbookedTitle,
                    detail = strings.extra.analyticsAlertUnbookedDescFmt.fmt(unreservedMealCount),
                    actionLabel = strings.tabFoodGoodsShort,
                    targetTabRoute = "food_goods",
                    glyph = "food_bento"
                )
            )
        }
        if (packingTotal > 0 && packingPercent < 100) {
            alerts.add(
                TripHealthAlert(
                    id = "packing_remaining",
                    severity = AlertSeverity.INFO,
                    title = strings.extra.analyticsAlertUnpackedTitle,
                    detail = strings.extra.analyticsAlertUnpackedDescFmt.fmt(packingTotal - packingDone),
                    actionLabel = strings.tabFoodGoodsShort,
                    targetTabRoute = "food_goods",
                    glyph = "backpack"
                )
            )
        }
        if (members.isEmpty()) {
            alerts.add(
                TripHealthAlert(
                    id = "zero_members",
                    severity = AlertSeverity.INFO,
                    title = strings.extra.analyticsAlertZeroMembersTitle,
                    detail = strings.extra.analyticsAlertZeroMembersDesc,
                    actionLabel = strings.tabCareShort,
                    targetTabRoute = "care",
                    glyph = "avatar_family"
                )
            )
        }
        if (activePlan != null && savedShioriCount == 0 && timeline.isNotEmpty()) {
            alerts.add(
                TripHealthAlert(
                    id = "shiori_not_printed",
                    severity = AlertSeverity.INFO,
                    title = strings.modals.shioriSavedEmptyTitle,
                    detail = strings.home.tilePrintShioriSub,
                    actionLabel = strings.home.tilePrintShioriTitle,
                    targetTabRoute = "shiori_studio",
                    glyph = "printer"
                )
            )
        }

        return TripHealthReport(
            readinessScore = clampedScore,
            readinessGrade = grade,
            readinessSummary = summary,
            timelineCount = timeline.size,
            daysCovered = daysCovered,
            isChronologicallySorted = isSorted,
            overlapIssues = issues,
            nextEvent = nextEvent,
            packingTotal = packingTotal,
            packingDone = packingDone,
            packingPercent = packingPercent,
            plannedBudgetTotal = plannedBudgetTotal,
            actualExpenseTotal = actualExpenseTotal,
            budgetBurnRatio = budgetBurnRatio,
            isOverBudget = isOverBudget,
            budgetSegments = budgetSegments,
            unreservedMealCount = unreservedMealCount,
            memberCount = members.size,
            savedShioriCount = savedShioriCount,
            alerts = alerts
        )
    }

    fun formatTimeMinutes(totalMinutes: Int): String {
        // Up to 29:59 is how this app writes the small hours that still belong to the evening before.
        val safe = if (totalMinutes in 0 until 30 * 60) totalMinutes else ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
        val h = safe / 60
        val m = safe % 60
        val hh = h.toString().padStart(2, '0')
        val mm = m.toString().padStart(2, '0')
        return "$hh:$mm"
    }

    private val outdoorWords = listOf(
        "公園", "海", "山", "庭園", "ハイキング", "散策", "動物園", "屋外", "花火", "ビーチ",
        "park", "beach", "sea", "mountain", "hike", "hiking", "outdoor", "zoo", "firework", "walk", "river", "garden",
        "plage", "parc", "parque", "strand", "garten", "jardim",
        "공원", "해변", "산", "动物园", "海滩", "公园", "戶外", "海灘", "動物園"
    )

    /** Marks the stops in the open air, and says how many there were. */
    fun rerouteForRain(items: List<TimelineItem>, mark: String, noteMark: String): Pair<List<TimelineItem>, Int> {
        val rerouted = items.map { item ->
            val text = "${item.activity} ${item.note}".lowercase()
            if (item.activity.startsWith("[") || outdoorWords.none { it in text }) item
            else item.copy(activity = "[$mark] ${item.activity}", note = "${item.note} [$noteMark]".trim())
        }
        return rerouted to rerouted.indices.count { rerouted[it] !== items[it] }
    }

    fun shiftTimelineItems(
        items: List<TimelineItem>,
        day: Int,
        fromTimeMinutes: Int,
        shiftMinutes: Int
    ): Pair<List<TimelineItem>, Int> {
        if (shiftMinutes == 0) return items to 0
        var shiftedCount = 0
        val updated = items.map { item ->
            if (item.day == day) {
                val mins = parseTimeMinutes(item.time)
                if (mins != null && mins >= fromTimeMinutes && !item.isDone) {
                    shiftedCount++
                    val newTime = formatTimeMinutes((mins + shiftMinutes).coerceAtLeast(0))
                    item.copy(time = newTime)
                } else {
                    item
                }
            } else {
                item
            }
        }
        return updated to shiftedCount
    }

    fun reorderTimelineItems(
        items: List<TimelineItem>,
        itemId: Int,
        toDay: Int,
        targetIndexInDay: Int
    ): List<TimelineItem> {
        val moving = items.find { it.id == itemId } ?: return items
        val normalizedToDay = toDay.coerceIn(1, 99)
        val remaining = items.filterNot { it.id == itemId }
        val byDay = remaining
            .sortedWith(TIMELINE_DISPLAY_COMPARATOR)
            .groupBy { it.day }
            .toMutableMap()

        val destList = byDay[normalizedToDay]?.toMutableList() ?: mutableListOf()
        val insertIdx = targetIndexInDay.coerceIn(0, destList.size)
        destList.add(insertIdx, moving.copy(day = normalizedToDay))
        byDay[normalizedToDay] = destList

        val result = mutableListOf<TimelineItem>()
        byDay.entries.sortedBy { it.key }.forEach { (_, dayList) ->
            dayList.forEachIndexed { idx, item ->
                result.add(item.copy(sortOrder = idx + 1))
            }
        }
        return result
    }

    fun parseIcsEventsToTimeline(
        icsText: String,
        travelId: Int
    ): List<TimelineItem> {
        val lines = icsText.replace("\r\n", "\n").replace("\r", "\n").lines()
        val items = mutableListOf<TimelineItem>()
        var inEvent = false
        var summary = ""
        var dtStart = ""
        var location = ""
        var description = ""
        val dates = mutableListOf<Int?>()

        fun flushEvent() {
            val cleanTitle = summary.trim()
            if (cleanTitle.isBlank()) return
            val datePart = dtStart.substringBefore('T').filter { it.isDigit() }.take(8)
            dates.add(if (datePart.length == 8) epochDay(datePart) else null)
            val timeRaw = dtStart.substringAfter('T', "")
            val timeStr = if (timeRaw.length >= 4 && timeRaw.take(4).all { it.isDigit() }) {
                "${timeRaw.substring(0, 2)}:${timeRaw.substring(2, 4)}"
            } else {
                "10:00"
            }
            val noteStr = listOf(location.trim(), description.trim())
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .take(220)
            items.add(
                TimelineItem(
                    travelId = travelId,
                    day = 1,
                    time = timeStr,
                    activity = cleanTitle.take(120),
                    note = noteStr
                )
            )
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    dtStart = ""
                    location = ""
                    description = ""
                }
                line.equals("END:VEVENT", ignoreCase = true) -> {
                    if (inEvent) flushEvent()
                    inEvent = false
                }
                inEvent -> {
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val key = line.substring(0, colon).substringBefore(';').uppercase()
                        val value = line.substring(colon + 1)
                            .replace("\\n", " ")
                            .replace("\\,", ",")
                        when (key) {
                            "SUMMARY" -> summary = value
                            "DTSTART" -> dtStart = value
                            "LOCATION" -> location = value
                            "DESCRIPTION" -> description = value
                        }
                    }
                }
            }
        }
        // Events may come in any order and skip days, so the day comes from the calendar date.
        val firstDate = dates.filterNotNull().minOrNull() ?: 0
        return sortTimelineChronologically(
            items.zip(dates) { item, date -> item.copy(day = ((date ?: firstDate) - firstDate + 1).coerceIn(1, 99)) }
        )
    }

    /** Days since 1970 of a yyyyMMdd date. */
    private fun epochDay(yyyymmdd: String): Int {
        val month = yyyymmdd.substring(4, 6).toInt()
        val year = yyyymmdd.substring(0, 4).toInt() - if (month <= 2) 1 else 0
        val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + yyyymmdd.substring(6, 8).toInt() - 1
        return year * 365 + year / 4 - year / 100 + year / 400 + dayOfYear - 719468
    }
}
