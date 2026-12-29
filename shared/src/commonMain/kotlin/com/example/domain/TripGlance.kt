package com.example.domain

import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan

/** The few words the home screen widget has room for. */
data class TripGlance(
    val title: String,
    /** "あと12日", "2日目". */
    val headline: String,
    /** "14:00 清水寺", or what else there is to say. */
    val next: String,
    /** Minute of today at which [next] is out of date, or null when only midnight changes it. */
    val changesAtMinutes: Int?,
    /** The trip this is about. */
    val planId: Int? = null,
    /** "14:00" or "12日", with [shortTitle] ("つぎ", "あと") above it and the name in [shortNext] below. */
    val short: String = "",
    val shortNext: String = "",
    val shortTitle: String = ""
) {
    companion object {
        fun of(
            plans: List<TravelPlan>,
            timeline: List<TimelineItem>,
            nowMinutes: Int,
            daysUntil: (String) -> Long? = ::platformDaysBetweenIsoDate
        ): TripGlance {
            fun stops(plan: TravelPlan) = timeline.filter { it.travelId == plan.id }
            val sure = plans.filter(TripAutoMode::isDecided)
            sure.firstNotNullOfOrNull { plan -> TripDay.status(plan, stops(plan), nowMinutes, daysUntil)?.let { plan to it } }?.let { (plan, status) ->
                val next = status.next
                val at = next?.takeIf { it.day == status.day }?.let { TripAnalyticsEngine.parseTimeMinutes(it.time) }
                return TripGlance(
                    title = plan.title,
                    headline = if (status.isLastDay && status.totalDays > 1) "${status.day}日目・最終日" else "${status.day}日目",
                    next = when {
                        next == null -> "このあとの予定はありません"
                        next.day == status.day -> "${next.time} ${next.activity}"
                        else -> "明日 ${next.time} ${next.activity}".takeIf { next.day == status.day + 1 } ?: "${next.day}日目 ${next.time} ${next.activity}"
                    },
                    changesAtMinutes = at,
                    planId = plan.id,
                    short = next?.takeIf { it.day == status.day }?.time?.trim() ?: "${status.day}日目",
                    shortNext = next?.takeIf { it.day == status.day }?.activity?.trim() ?: plan.title,
                    shortTitle = if (next != null && next.day == status.day) "つぎ" else "旅行"
                )
            }
            val (plan, days) = sure.mapNotNull { plan -> daysUntil(plan.startDateString.trim())?.takeIf { it > 0 }?.let { plan to it } }
                .minByOrNull { it.second }
                ?: return TripGlance("旅行の予定", "まだありません", "タップして計画を立てましょう", null, short = "旅行", shortNext = "計画を立てる")
            val first = TripAnalyticsEngine.sortTimelineForDisplay(stops(plan)).firstOrNull()
            return TripGlance(
                title = plan.title,
                headline = "あと${days}日",
                next = first?.let { "最初は ${it.time} ${it.activity}".trim() } ?: "予定を入れると、ここに出ます",
                changesAtMinutes = null,
                planId = plan.id,
                short = "${days}日",
                shortNext = plan.title,
                shortTitle = "あと"
            )
        }
    }
}
