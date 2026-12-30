package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.weatherForCode
import com.example.core.platform.platformCurrentDateIso
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace

/**
 * What the AI has to know to talk about this trip: what is planned, what is packed, what is spent, the weather, and what
 * time it is. Booking numbers, tickets, health notes and the family chat are nobody's business and stay out. Pure.
 */
object TripBrief {
    private const val MOST_STOPS = 120
    private const val MOST_THINGS = 60

    fun of(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        meals: List<FoodPlan>,
        wishes: List<WishPlace>,
        budget: TravelBudget?,
        expenses: List<ExpenseRecord>,
        members: List<Member>,
        forecast: TripForecast? = null,
        todayIso: String = platformCurrentDateIso(),
        nowMinutes: Int = TripDay.nowMinutes()
    ): String = buildString {
        fun two(n: Int) = n.toString().padStart(2, '0')
        appendLine("Now: $todayIso ${two(nowMinutes / 60)}:${two(nowMinutes % 60)}")
        if (plan == null) {
            appendLine("There is no trip yet.")
            return@buildString
        }
        val length = TripDay.length(plan, timeline)
        val start = plan.startDateString.trim().takeIf(TripDates::isDate)
        val day = start?.let { (TripDates.epochDay(todayIso) - TripDates.epochDay(it) + 1).toInt() }
        appendLine("Trip: ${plan.title} to ${plan.destinations}, $length days (${plan.days})${start?.let { " from $it" }.orEmpty()}, by ${plan.transport}, staying at ${plan.accommodation}, from ${plan.homeLocation}")
        when {
            day == null -> {}
            day < 1 -> appendLine("It starts in ${1 - day} days.")
            day <= length -> appendLine("The family is on this trip right now, on day $day.")
            else -> appendLine("The trip is over.")
        }
        if (plan.memo.isNotBlank()) appendLine("Notes: ${plan.memo.take(400)}")
        if (members.isNotEmpty()) appendLine("Family: ${members.joinToString { "${it.name} (${it.role})" }}")

        appendLine("Itinerary (what is not here is not planned yet):")
        val stops = TripAnalyticsEngine.sortTimelineForDisplay(timeline).take(MOST_STOPS)
        for (d in 1..length) {
            val date = TripForecast.dateOf(start, d)
            val sky = forecast?.on(date)?.let {
                val words = AppLocalization.stringsFor(AppLanguage.EN).weatherForCode(it.weatherCode)
                " - forecast: $words, ${it.minC.toInt()} to ${it.maxC.toInt()} C, rain ${it.rainPercent}%"
            }.orEmpty()
            appendLine("Day $d${date?.let { " ($it)" }.orEmpty()}$sky")
            stops.filter { it.day == d }.forEach { stop ->
                append("- ${stop.time.ifBlank { "no time" }} ${stop.activity}")
                if (stop.checkIn.isNotBlank()) append(", check-in ${stop.checkIn}")
                if (stop.note.isNotBlank()) append(" (${stop.note.take(120)})")
                RainPlan.of(stop)?.takeIf { !it.isSunny }?.let { append(" [if it rains: ${it.activity}]") }
                if (stop.isDone) append(" [done]")
                appendLine()
            }
            meals.filter { it.day == d }.forEach { meal ->
                appendLine("- ${meal.time.ifBlank { "no time" }} meal, ${meal.mealType}: ${meal.restaurantName}${if (meal.isReserved) " [reserved]" else ""}")
            }
        }
        if (checklist.isNotEmpty()) {
            val (packed, open) = checklist.partition { it.isChecked }
            appendLine("Still to pack: ${open.take(MOST_THINGS).joinToString { it.name }.ifEmpty { "nothing" }}")
            if (packed.isNotEmpty()) appendLine("Packed: ${packed.take(MOST_THINGS).joinToString { it.name }}")
        }
        wishes.filter { !it.isVisited }.takeIf { it.isNotEmpty() }?.let { list ->
            appendLine("Would like to see: ${list.sortedByDescending { it.priority }.take(30).joinToString { it.name }}")
        }
        budget?.let {
            appendLine("Budget in yen: transport ${it.transportCost}, lodging ${it.accommodationCost}, food ${it.foodCost}, souvenirs ${it.souvenirCost}, other ${it.otherCost}")
        }
        val costs = Settlement.costs(expenses)
        if (costs.isNotEmpty()) appendLine("Spent so far in yen: ${costs.sumOf { it.amount }} (${costs.groupBy { it.category }.map { (kind, all) -> "$kind ${all.sumOf { it.amount }}" }.joinToString()})")
    }.trim()
}
