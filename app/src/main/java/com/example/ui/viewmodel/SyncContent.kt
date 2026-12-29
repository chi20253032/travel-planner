package com.example.ui.viewmodel

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.data.sync.FamilySyncTripPayload
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripSnapshotBundle
import com.example.domain.TripThreeWayMerge
import java.security.MessageDigest
import kotlinx.coroutines.flow.map

/** What a shared trip says, without the ids and dates that differ on every device. */
private fun canonicalPlanSection(p: TravelPlan): String = buildString {
    append(p.title.trim()).append('|')
    append(p.destinations.trim()).append('|')
    append(p.year.trim()).append('|')
    append(p.days.trim()).append('|')
    append(p.transport.trim()).append('|')
    append(p.accommodation.trim()).append('|')
    append(p.reservationStatus.trim()).append('|')
    append(p.memo.trim()).append('|')
    append(p.startDateString.trim()).append('|')
    append(p.routeJson.trim()).append('|')
    append(p.homeLocation.trim())
}

/** Nothing where nothing is filled in, so that trips from before these fields read the same as ever. */
private fun extras(vararg values: String): String =
    if (values.all { it.isBlank() }) "" else values.joinToString("|", prefix = "|") { it.trim() }

private fun canonicalTimelineSection(list: List<TimelineItem>): List<String> =
    TripAnalyticsEngine.sortTimelineForDisplay(list).map {
        "${it.day}|${it.time.trim()}|${it.activity.trim()}|${it.note.trim()}|${it.transitNote.trim()}|${it.isDone}" +
            extras(it.bookingNo, it.checkIn, it.ticketCode, it.rainPlan)
    }

private fun canonicalChecklistSection(list: List<ChecklistItem>): List<String> =
    list.map { "${it.name.trim()}|${it.isChecked}" + extras(it.assignee) }.sorted()

private fun canonicalFoodSection(list: List<FoodPlan>): List<String> =
    list.map {
        "${it.day}|${it.mealType.trim()}|${it.restaurantName.trim()}|${it.time.trim()}|${it.note.trim()}|${it.isReserved}|${it.cost}|${it.addressOrLink.trim()}|${it.rating}"
    }.sorted()

private fun canonicalWishSection(list: List<WishPlace>): List<String> =
    list.map {
        "${it.name.trim()}|${it.category.trim()}|${it.area.trim()}|${it.note.trim()}|${it.isVisited}|${it.priority}|${it.webUrl.trim()}|${it.mapUrl.trim()}|${it.estimatedCost}"
    }.sorted()

private fun canonicalStickySection(list: List<StickyNote>): List<String> =
    list.map {
        "${it.author.trim()}|${it.content.trim()}|${it.colorHex.trim()}|${it.stickerEmoji.trim()}"
    }.sorted()

private fun canonicalRoomSection(list: List<RoomAllocation>): List<String> =
    list.map {
        "${it.roomNumber.trim()}|${it.roomName.trim()}|${it.members.trim()}|${it.note.trim()}"
    }.sorted()

private fun canonicalExpenseSection(list: List<ExpenseRecord>): List<String> =
    list.map {
        "${it.title.trim()}|${it.amount}|${it.paidByMember.trim()}|${it.category.trim()}|${it.date.trim()}|${it.splitForMembers.trim()}"
    }.sorted()

private fun canonicalBudgetSection(b: TravelBudget?): String =
    "${b?.transportCost ?: 0L}|${b?.accommodationCost ?: 0L}|${b?.foodCost ?: 0L}|${b?.souvenirCost ?: 0L}|${b?.otherCost ?: 0L}"

internal fun semanticDigestOf(payload: FamilySyncTripPayload): String {
    val canonical = buildString {
        append(canonicalPlanSection(payload.plan)).append('\n')
        canonicalTimelineSection(payload.timeline).forEach { append("TL:").append(it).append('\n') }
        canonicalChecklistSection(payload.checklist).forEach { append("CL:").append(it).append('\n') }
        canonicalFoodSection(payload.foodPlans).forEach { append("FD:").append(it).append('\n') }
        canonicalWishSection(payload.wishPlaces).forEach { append("WS:").append(it).append('\n') }
        canonicalStickySection(payload.stickyNotes).forEach { append("SN:").append(it).append('\n') }
        canonicalRoomSection(payload.roomAllocations).forEach { append("RM:").append(it).append('\n') }
        canonicalExpenseSection(payload.expenses).forEach { append("EX:").append(it).append('\n') }
        append("BG:${canonicalBudgetSection(payload.budget)}\n")
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

private fun FamilySyncTripPayload.toBundle() = TripSnapshotBundle(
    plan = plan,
    timeline = timeline,
    checklist = checklist,
    foodPlans = foodPlans,
    wishPlaces = wishPlaces,
    stickyNotes = stickyNotes,
    roomAllocations = roomAllocations,
    expenses = expenses,
    budget = budget
)

/** Combines the edits of both sides, or returns null when someone has to choose. */
internal fun mergeWithRemote(
    base: FamilySyncTripPayload,
    local: FamilySyncTripPayload,
    remote: FamilySyncTripPayload,
    sameUser: Boolean
): FamilySyncTripPayload? =
    TripThreeWayMerge.merge(base.toBundle(), local.toBundle(), remote.toBundle(), preferLocal = sameUser)?.let {
        remote.copy(
            plan = it.plan,
            timeline = it.timeline,
            checklist = it.checklist,
            foodPlans = it.foodPlans,
            wishPlaces = it.wishPlaces,
            stickyNotes = it.stickyNotes,
            roomAllocations = it.roomAllocations,
            expenses = it.expenses,
            budget = it.budget
        )
    }
