package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.service.SyncConflictDiffUi

data class TripSnapshotBundle(
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val budget: TravelBudget? = null
)

object SyncConflictMergeEngine {

    private fun norm(raw: String): String = raw.trim().lowercase().replace(Regex("\\s+"), " ")

    fun computeDiffUi(
        local: TripSnapshotBundle,
        remote: TripSnapshotBundle,
        dayLabel: (Int) -> String = { "Day$it" }
    ): SyncConflictDiffUi {
        val localKeys = local.timeline.map { "${it.day}|${norm(it.time)}|${norm(it.activity)}" }.toSet()
        val remoteOnlyHighlights = remote.timeline
            .filter { "${it.day}|${norm(it.time)}|${norm(it.activity)}" !in localKeys }
            .take(3)
            .map { "${dayLabel(it.day)} ${it.time} ${it.activity}" }
        return SyncConflictDiffUi(
            localTimelineCount = local.timeline.size,
            remoteTimelineCount = remote.timeline.size,
            localChecklistCount = local.checklist.size,
            remoteChecklistCount = remote.checklist.size,
            localExpenseCount = local.expenses.size,
            remoteExpenseCount = remote.expenses.size,
            remoteHighlights = remoteOnlyHighlights
        )
    }

    fun mergeNonDuplicates(
        local: TripSnapshotBundle,
        remote: TripSnapshotBundle
    ): TripSnapshotBundle {
        val mergedPlan = local.plan.copy(
            title = local.plan.title.ifBlank { remote.plan.title },
            destinations = local.plan.destinations.ifBlank { remote.plan.destinations },
            memo = when {
                local.plan.memo.isBlank() -> remote.plan.memo
                remote.plan.memo.isBlank() || local.plan.memo.contains(remote.plan.memo) -> local.plan.memo
                else -> "${local.plan.memo}\n${remote.plan.memo}"
            }
        )

        val mergedTimeline = com.example.domain.TripAnalyticsEngine.reindexTimelineSortOrders(
            mergeLists(
                local.timeline,
                remote.timeline,
                { l, r -> l.copy(isDone = l.isDone || r.isDone) }
            ) { "${it.day}|${norm(it.time)}|${norm(it.activity)}" }
                .sortedWith(TripAnalyticsEngine.TIMELINE_DISPLAY_COMPARATOR)
        )

        val mergedChecklist = mergeLists(
            local.checklist,
            remote.checklist,
            { l, r -> l.copy(isChecked = l.isChecked || r.isChecked) }
        ) { norm(it.name) }

        val mergedFood = mergeLists(
            local.foodPlans,
            remote.foodPlans
        ) { "${it.day}|${norm(it.mealType)}|${norm(it.restaurantName)}" }

        val mergedWish = mergeLists(
            local.wishPlaces,
            remote.wishPlaces
        ) { "${norm(it.name)}|${norm(it.area)}" }

        val mergedSticky = mergeLists(
            local.stickyNotes,
            remote.stickyNotes
        ) { "${norm(it.author)}|${norm(it.content)}" }

        val mergedRooms = mergeLists(
            local.roomAllocations,
            remote.roomAllocations
        ) { "${norm(it.roomNumber)}|${norm(it.roomName)}|${norm(it.members)}" }

        // Two equal bus fares are two payments: as many of them stay as the side with more of them has.
        val mergedExpenses = mergeLists(
            numbered(local.expenses),
            numbered(remote.expenses)
        ) { it.first }.map { it.second }

        val mergedBudget = when {
            local.budget == null -> remote.budget
            remote.budget == null -> local.budget
            else -> local.budget.copy(
                transportCost = maxOf(local.budget.transportCost, remote.budget.transportCost),
                accommodationCost = maxOf(local.budget.accommodationCost, remote.budget.accommodationCost),
                foodCost = maxOf(local.budget.foodCost, remote.budget.foodCost),
                souvenirCost = maxOf(local.budget.souvenirCost, remote.budget.souvenirCost),
                otherCost = maxOf(local.budget.otherCost, remote.budget.otherCost)
            )
        }

        return TripSnapshotBundle(
            plan = mergedPlan,
            timeline = mergedTimeline,
            checklist = mergedChecklist,
            foodPlans = mergedFood,
            wishPlaces = mergedWish,
            stickyNotes = mergedSticky,
            roomAllocations = mergedRooms,
            expenses = mergedExpenses,
            budget = mergedBudget
        )
    }

    private fun numbered(expenses: List<ExpenseRecord>): List<Pair<String, ExpenseRecord>> {
        val counts = HashMap<String, Int>()
        return expenses.map {
            val key = "${norm(it.title)}|${it.amount}|${norm(it.paidByMember)}|${norm(it.category)}"
            val n = (counts[key] ?: 0) + 1
            counts[key] = n
            "$key#$n" to it
        }
    }

    private inline fun <T> mergeLists(
        local: List<T>,
        remote: List<T>,
        crossinline both: (T, T) -> T = { l, _ -> l },
        crossinline keySelector: (T) -> String
    ): List<T> {
        val seen = LinkedHashMap<String, T>(local.size + remote.size)
        local.forEach { item ->
            seen.putIfAbsent(keySelector(item), item)
        }
        remote.forEach { item ->
            val key = keySelector(item)
            val mine = seen[key]
            seen[key] = if (mine == null) item else both(mine, item)
        }
        return seen.values.toList()
    }
}
