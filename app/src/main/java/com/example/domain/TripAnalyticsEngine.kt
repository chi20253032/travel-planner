package com.example.domain

import androidx.compose.runtime.Immutable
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
    val readinessSummary: String = "旅行プランを準備しましょう",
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

/**
 * Pure domain intelligence engine powering readiness scoring, itinerary conflict/overlap detection,
 * chronological sorting, budget breakdown telemetry, and actionable alerts across Android + Web SPA.
 */
object TripAnalyticsEngine {

    private val timeRegex = Regex("""(\d{1,2})\s*[:：]\s*(\d{2})""")

    fun parseTimeMinutes(raw: String): Int? {
        val m = timeRegex.find(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..29 || min !in 0..59) return null
        return h * 60 + min
    }

    fun sortTimelineChronologically(items: List<TimelineItem>): List<TimelineItem> {
        return items.sortedWith(
            compareBy<TimelineItem>(
                { it.day },
                { parseTimeMinutes(it.time) ?: Int.MAX_VALUE },
                { it.time },
                { it.id }
            )
        )
    }

    fun isTimelineChronologicallySorted(items: List<TimelineItem>): Boolean {
        if (items.size <= 1) return true
        val sorted = sortTimelineChronologically(items)
        return items.zip(sorted).all { (a, b) -> a.id == b.id && a.day == b.day && a.time == b.time }
    }

    fun detectTimelineIssues(items: List<TimelineItem>): List<TimelineConflictIssue> {
        val issues = mutableListOf<TimelineConflictIssue>()
        val byDay = items.groupBy { it.day }
        byDay.toSortedMap().forEach { (day, dayItems) ->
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

    fun buildBudgetSegments(budget: TravelBudget?): List<BudgetCategorySegment> {
        if (budget == null) return emptyList()
        val raw = listOf(
            Triple("transport", "交通費", budget.transportCost to 0xFF6366F1L),
            Triple("accommodation", "宿泊費", budget.accommodationCost to 0xFFEC4899L),
            Triple("food", "食費", budget.foodCost to 0xFFF59E0BL),
            Triple("souvenir", "お土産", budget.souvenirCost to 0xFF10B981L),
            Triple("other", "その他", budget.otherCost to 0xFF06B6D4L)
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
        savedShioriCount: Int
    ): TripHealthReport {
        val sortedTimeline = sortTimelineChronologically(timeline)
        val isSorted = isTimelineChronologicallySorted(timeline)
        val issues = detectTimelineIssues(timeline)
        val daysCovered = timeline.map { it.day }.distinct().size
        val nextEvent = sortedTimeline.firstOrNull()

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
        val budgetSegments = buildBudgetSegments(budget)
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
            activePlan == null -> "まずは新規プランまたはブループリントを作成しましょう"
            clampedScore >= 90 -> "完璧な出発準備！印刷しおりも整っています"
            clampedScore >= 75 -> "あと少しで万全！細かい確認を進めましょう"
            clampedScore >= 45 -> "計画が進行中。行程と持ち物を仕上げましょう"
            else -> "旅の土台づくり段階です。行程や予算を追加しましょう"
        }

        val alerts = mutableListOf<TripHealthAlert>()
        if (issues.isNotEmpty()) {
            val collisionCount = issues.count { it.isExactCollision }
            alerts.add(
                TripHealthAlert(
                    id = "timeline_overlap",
                    severity = if (collisionCount > 0) AlertSeverity.ACTION_REQUIRED else AlertSeverity.WARNING,
                    title = if (collisionCount > 0) "時刻が重複している予定が${collisionCount}組あります" else "移動間隔が15分未満のタイトな予定があります",
                    detail = "Day${issues.first().day}: ${issues.first().firstLabel} / ${issues.first().secondLabel}",
                    actionLabel = "行程を確認",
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
                    title = "行程の並び順が時刻と前後しています",
                    detail = "ワンタップでDay・時刻順にきれいに自動整列できます",
                    actionLabel = "自動整列へ",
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
                    title = "実支出が予定予算を ¥${"%,d".format(over)} 超過しています",
                    detail = "予算配分の見直しまたは割り勘精算を確認してください",
                    actionLabel = "財布を確認",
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
                    title = "未予約のお食事スポットが ${unreservedMealCount}件あります",
                    detail = "人気店や子連れキッズ席は事前予約が安心です",
                    actionLabel = "食事タブへ",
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
                    title = "未準備の持ち物があと ${packingTotal - packingDone}件",
                    detail = "現在のパッキング完了率 ${packingPercent}%",
                    actionLabel = "持ち物へ",
                    targetTabRoute = "food_goods",
                    glyph = "backpack"
                )
            )
        }
        if (activePlan != null && savedShioriCount == 0 && timeline.isNotEmpty()) {
            alerts.add(
                TripHealthAlert(
                    id = "shiori_not_printed",
                    severity = AlertSeverity.INFO,
                    title = "印刷用しおりがまだ作成されていません",
                    detail = "テンプレートまたはAIコード生成でPDF製本できます",
                    actionLabel = "しおり工房へ",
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
}
