package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.WishPlace

/**
 * Combines two edits of the same trip using the version both started from, so that two people can work on it at
 * once. Rows carry different ids on each device and are matched by what they say.
 */
class TripThreeWayMerge private constructor() {
    private var conflict = false

    private fun <V> pick(base: V?, local: V, remote: V): V = when {
        local == remote || remote == base -> local
        local == base -> remote
        else -> {
            conflict = true
            local
        }
    }

    private fun norm(raw: String): String = raw.trim().lowercase()

    /**
     * Pairs every row of [side] with its row in [base]. The first of [keys] identifies a row exactly; the others
     * recognise it after an edit, and only when there is a single candidate.
     */
    private fun <T> match(base: List<T>, side: List<T>, keys: List<(T) -> String>): Map<Int, T> {
        val found = HashMap<Int, T>()
        val openBase = base.indices.toMutableList()
        val openSide = side.toMutableList()
        keys.forEachIndexed { level, key ->
            val candidates = openBase.groupBy { key(base[it]) }
            openSide.groupBy(key).forEach { (k, rows) ->
                val targets = candidates[k].orEmpty()
                if (k.isBlank() || targets.isEmpty() || (level > 0 && (targets.size != 1 || rows.size != 1))) return@forEach
                targets.zip(rows).forEach { (index, row) ->
                    found[index] = row
                    openBase.remove(index)
                    openSide.removeAt(openSide.indexOfFirst { it === row })
                }
            }
        }
        return found
    }

    private fun <T> merge(
        base: List<T>,
        local: List<T>,
        remote: List<T>,
        same: (T, T) -> Boolean,
        keys: List<(T) -> String>,
        combine: (T, T, T) -> T
    ): List<T> {
        val l = match(base, local, keys)
        val r = match(base, remote, keys)
        val kept = base.indices.mapNotNull { i ->
            val mine = l[i]
            val theirs = r[i]
            when {
                mine != null && theirs != null -> combine(base[i], mine, theirs)
                // Deleted by one and edited by the other: the edit is the safer one to keep.
                mine != null -> mine.takeUnless { same(it, base[i]) }
                theirs != null -> theirs.takeUnless { same(it, base[i]) }
                else -> null
            }
        }
        val addedHere = local.filter { row -> l.values.none { it === row } }
        val exact = keys.first()
        val seen = addedHere.map(exact).toMutableList()
        // Two people adding the same thing mean one thing.
        val addedThere = remote.filter { row -> r.values.none { it === row } }.filterNot { seen.remove(exact(it)) }
        return kept + addedHere + addedThere
    }

    private val stopKeys: List<(TimelineItem) -> String> = listOf(
        { "${it.day}|${it.time.trim()}|${norm(it.activity)}" },
        { norm(it.activity) },
        { if (it.time.isBlank()) "" else "${it.day}|${it.time.trim()}" }
    )

    private fun timeline(base: List<TimelineItem>, local: List<TimelineItem>, remote: List<TimelineItem>): List<TimelineItem> {
        fun content(t: TimelineItem) = t.copy(id = 0, travelId = 0, sortOrder = 0)
        val merged = merge(
            base, local, remote, { a, b -> content(a) == content(b) },
            stopKeys
        ) { b, l, r ->
            l.copy(
                day = pick(b.day, l.day, r.day),
                time = pick(b.time.trim(), l.time.trim(), r.time.trim()),
                activity = pick(b.activity.trim(), l.activity.trim(), r.activity.trim()),
                note = pick(b.note.trim(), l.note.trim(), r.note.trim()),
                sortOrder = if (l.sortOrder == b.sortOrder) r.sortOrder else l.sortOrder,
                latitude = if (l.latitude == b.latitude) r.latitude else l.latitude,
                longitude = if (l.longitude == b.longitude) r.longitude else l.longitude,
                transitNote = pick(b.transitNote.trim(), l.transitNote.trim(), r.transitNote.trim()),
                isDone = pick(b.isDone, l.isDone, r.isDone),
                bookingNo = pick(b.bookingNo.trim(), l.bookingNo.trim(), r.bookingNo.trim()),
                checkIn = pick(b.checkIn.trim(), l.checkIn.trim(), r.checkIn.trim()),
                ticketCode = pick(b.ticketCode, l.ticketCode, r.ticketCode),
                rainPlan = pick(b.rainPlan, l.rainPlan, r.rainPlan)
            )
        }
        val chronological = listOf(local, remote).all {
            TripAnalyticsEngine.isTimelineChronologicallySorted(TripAnalyticsEngine.sortTimelineForDisplay(it))
        }
        return if (chronological) TripAnalyticsEngine.sortTimelineChronologically(merged)
        else TripAnalyticsEngine.reindexTimelineSortOrders(TripAnalyticsEngine.sortTimelineForDisplay(merged))
    }

    private fun run(base: TripSnapshotBundle, local: TripSnapshotBundle, remote: TripSnapshotBundle): TripSnapshotBundle {
        val (bp, lp, rp) = Triple(base.plan, local.plan, remote.plan)
        val zero = TravelBudget(travelId = 0)
        val (bb, lb, rb) = Triple(base.budget ?: zero, local.budget ?: zero, remote.budget ?: zero)
        return TripSnapshotBundle(
            plan = lp.copy(
                title = pick(bp.title, lp.title, rp.title),
                destinations = pick(bp.destinations, lp.destinations, rp.destinations),
                year = pick(bp.year, lp.year, rp.year),
                days = pick(bp.days, lp.days, rp.days),
                transport = pick(bp.transport, lp.transport, rp.transport),
                accommodation = pick(bp.accommodation, lp.accommodation, rp.accommodation),
                reservationStatus = pick(bp.reservationStatus, lp.reservationStatus, rp.reservationStatus),
                memo = pick(bp.memo, lp.memo, rp.memo),
                startDateString = pick(bp.startDateString, lp.startDateString, rp.startDateString),
                routeJson = pick(bp.routeJson, lp.routeJson, rp.routeJson),
                homeLocation = pick(bp.homeLocation, lp.homeLocation, rp.homeLocation)
            ),
            timeline = timeline(base.timeline, local.timeline, remote.timeline),
            checklist = merge<ChecklistItem>(
                base.checklist, local.checklist, remote.checklist,
                { a, b -> a.isChecked == b.isChecked && a.assignee == b.assignee }, listOf({ norm(it.name) })
            ) { b, l, r -> 
                l.copy(
                    isChecked = pick(b.isChecked, l.isChecked, r.isChecked),
                    assignee = pick(b.assignee.trim(), l.assignee.trim(), r.assignee.trim())
                )
            },
            foodPlans = merge<FoodPlan>(
                base.foodPlans, local.foodPlans, remote.foodPlans,
                { a, b -> a.copy(id = 0, travelId = 0) == b.copy(id = 0, travelId = 0) },
                listOf({ "${it.day}|${norm(it.mealType)}|${norm(it.restaurantName)}" }, { norm(it.restaurantName) })
            ) { b, l, r ->
                l.copy(
                    day = pick(b.day, l.day, r.day),
                    mealType = pick(b.mealType, l.mealType, r.mealType),
                    restaurantName = pick(b.restaurantName, l.restaurantName, r.restaurantName),
                    time = pick(b.time, l.time, r.time),
                    isReserved = pick(b.isReserved, l.isReserved, r.isReserved),
                    note = pick(b.note, l.note, r.note),
                    addressOrLink = pick(b.addressOrLink, l.addressOrLink, r.addressOrLink),
                    cost = pick(b.cost, l.cost, r.cost),
                    rating = pick(b.rating, l.rating, r.rating)
                )
            },
            wishPlaces = merge<WishPlace>(
                base.wishPlaces, local.wishPlaces, remote.wishPlaces,
                { a, b -> a.copy(id = 0, travelId = 0, createdTimestamp = 0) == b.copy(id = 0, travelId = 0, createdTimestamp = 0) },
                listOf({ "${norm(it.name)}|${norm(it.area)}" }, { norm(it.name) })
            ) { b, l, r ->
                l.copy(
                    name = pick(b.name, l.name, r.name),
                    category = pick(b.category, l.category, r.category),
                    area = pick(b.area, l.area, r.area),
                    priority = pick(b.priority, l.priority, r.priority),
                    isVisited = pick(b.isVisited, l.isVisited, r.isVisited),
                    note = pick(b.note, l.note, r.note),
                    webUrl = pick(b.webUrl, l.webUrl, r.webUrl),
                    mapUrl = pick(b.mapUrl, l.mapUrl, r.mapUrl),
                    estimatedCost = pick(b.estimatedCost, l.estimatedCost, r.estimatedCost)
                )
            },
            stickyNotes = merge<StickyNote>(
                base.stickyNotes, local.stickyNotes, remote.stickyNotes, { _, _ -> true },
                listOf({ "${norm(it.author)}|${norm(it.content)}|${it.colorHex}|${it.stickerEmoji}" })
            ) { _, l, _ -> l },
            roomAllocations = merge<RoomAllocation>(
                base.roomAllocations, local.roomAllocations, remote.roomAllocations,
                { a, b -> a.copy(id = 0, travelId = 0) == b.copy(id = 0, travelId = 0) },
                listOf({ "${norm(it.roomNumber)}|${norm(it.roomName)}|${norm(it.members)}" }, { norm(it.roomNumber) }, { norm(it.members) })
            ) { b, l, r ->
                l.copy(
                    roomNumber = pick(b.roomNumber, l.roomNumber, r.roomNumber),
                    roomName = pick(b.roomName, l.roomName, r.roomName),
                    members = pick(b.members, l.members, r.members),
                    note = pick(b.note, l.note, r.note)
                )
            },
            expenses = merge<ExpenseRecord>(
                base.expenses, local.expenses, remote.expenses,
                { a, b -> a.copy(id = 0, travelId = 0) == b.copy(id = 0, travelId = 0) },
                // An expense put right on two phones is still one expense, not two to pay for.
                listOf(
                    { "${norm(it.title)}|${it.amount}|${norm(it.paidByMember)}|${it.category}|${it.date}|${it.splitForMembers}" },
                    { "${norm(it.title)}|${it.amount}|${it.date}" }, { "${norm(it.title)}|${it.date}" }, { "${it.amount}|${it.date}" }, { norm(it.title) }
                )
            ) { b, l, r ->
                l.copy(
                    title = pick(b.title, l.title, r.title),
                    amount = pick(b.amount, l.amount, r.amount),
                    paidByMember = pick(b.paidByMember, l.paidByMember, r.paidByMember),
                    splitForMembers = pick(b.splitForMembers, l.splitForMembers, r.splitForMembers),
                    category = pick(b.category, l.category, r.category),
                    date = pick(b.date, l.date, r.date)
                )
            },
            budget = if (local.budget == null && remote.budget == null) null else lb.copy(
                transportCost = pick(bb.transportCost, lb.transportCost, rb.transportCost),
                accommodationCost = pick(bb.accommodationCost, lb.accommodationCost, rb.accommodationCost),
                foodCost = pick(bb.foodCost, lb.foodCost, rb.foodCost),
                souvenirCost = pick(bb.souvenirCost, lb.souvenirCost, rb.souvenirCost),
                otherCost = pick(bb.otherCost, lb.otherCost, rb.otherCost)
            )
        )
    }

    companion object {
        const val TOKENS_KEPT = 30

        /** Different versions sent without an answer, before the oldest is forgotten. */
        private const val SENT_KEPT = 40

        /** What a sent trip can say. Version 6 brought bookings, plans for rain and who sees to what. */
        const val FORMAT = 6

        /** An app from before [FORMAT] sends stops without what it does not know. That is not a deletion. */
        fun knownStops(from: List<TimelineItem>, here: List<TimelineItem>): List<TimelineItem> {
            val merger = TripThreeWayMerge()
            val same = merger.match(here, from, merger.stopKeys)
            return from.map { row ->
                val mine = same.entries.firstOrNull { it.value === row }?.let { here[it.key] } ?: return@map row
                row.copy(bookingNo = mine.bookingNo, checkIn = mine.checkIn, ticketCode = mine.ticketCode, rainPlan = mine.rainPlan)
            }
        }

        fun knownThings(from: List<ChecklistItem>, here: List<ChecklistItem>): List<ChecklistItem> {
            val people = here.associate { it.name.trim().lowercase() to it.assignee }
            return from.map { it.copy(assignee = people[it.name.trim().lowercase()].orEmpty()) }
        }

        /** [sent] together with [now], which takes the place of an earlier try of the same version. */
        fun <T> nowSent(sent: List<T>, now: T, tokenOf: (T) -> String): List<T> =
            (sent.filterNot { tokenOf(it) == tokenOf(now) } + now).takeLast(SENT_KEPT)

        /**
         * What a version that was sent without an answer turned out to be: when it is in the cloud after all, and
         * someone has built on it, it is the version both sides started from.
         */
        fun <T> landed(sent: List<T>, tokenOf: (T) -> String, remoteToken: String, builtOn: List<String>): T? =
            sent.lastOrNull { tokenOf(it) == remoteToken || tokenOf(it) in builtOn }

        /**
         * The combined trip, or null when both sides changed the same thing differently and someone has to choose.
         * With [preferLocal] the local side wins there: both edits come from the same person.
         */
        fun merge(
            base: TripSnapshotBundle,
            local: TripSnapshotBundle,
            remote: TripSnapshotBundle,
            preferLocal: Boolean = false
        ): TripSnapshotBundle? {
            val merger = TripThreeWayMerge()
            val merged = merger.run(base, local, remote)
            return merged.takeIf { preferLocal || !merger.conflict }
        }
    }
}
