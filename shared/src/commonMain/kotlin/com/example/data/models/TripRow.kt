package com.example.data.models

/** One line of a trip's lists: a stop, a thing to pack, an expense and so on. */
sealed interface TripRow {
    /** 0 until it is saved. */
    val id: Int
    val travelId: Int
}

/** A list that belongs to a trip, with how its rows are told apart. */
class TripRows<T : TripRow> private constructor(
    /** Recognises a row whose details were edited elsewhere. */
    val nameOf: (T) -> String,
    val withIds: T.(id: Int, travelId: Int) -> T
) {
    companion object {
        private fun norm(raw: String) = raw.trim().lowercase()

        val TIMELINE = TripRows<TimelineItem>({ "${it.day}|${norm(it.activity)}" }) { i, t -> copy(id = i, travelId = t) }
        val CHECKLIST = TripRows<ChecklistItem>({ norm(it.name) }) { i, t -> copy(id = i, travelId = t) }
        val FOOD = TripRows<FoodPlan>({ "${it.day}|${norm(it.restaurantName)}" }) { i, t -> copy(id = i, travelId = t) }
        val WISHES = TripRows<WishPlace>({ norm(it.name) }) { i, t -> copy(id = i, travelId = t) }
        val STICKIES = TripRows<StickyNote>({ "${norm(it.author)}|${norm(it.content)}" }) { i, t -> copy(id = i, travelId = t) }
        val ROOMS = TripRows<RoomAllocation>({ norm(it.roomNumber) }) { i, t -> copy(id = i, travelId = t) }
        val EXPENSES = TripRows<ExpenseRecord>({ "${norm(it.title)}|${it.date}" }) { i, t -> copy(id = i, travelId = t) }
        val CHAT = TripRows<GroupChatMessage>({ "${it.sender}|${it.messageText}" }) { i, t -> copy(id = i, travelId = t) }
        val STAMPS = TripRows<TravelStamp>({ norm(it.title) }) { i, t -> copy(id = i, travelId = t) }
        val ONSEN = TripRows<OnsenPlan>({ it.memberCode }) { i, t -> copy(id = i, travelId = t) }
        val PHOTOS = TripRows<TravelPhoto>({ it.photoUri }) { i, t -> copy(id = i, travelId = t) }
        val TAXIS = TripRows<TaxiBooking>({ "${it.provider}|${it.timestamp}" }) { i, t -> copy(id = i, travelId = t) }
    }
}

/**
 * Gives the rows that arrive from the family the ids of the same rows here, so that what is open or being ticked off
 * at that moment still points at the right one. Rows that are new get id 0.
 */
fun <T : TripRow> TripRows<T>.keepIds(current: List<T>, incoming: List<T>, travelId: Int): List<T> {
    val open = current.toMutableList()
    val ids = IntArray(incoming.size)
    val same = open.groupByTo(HashMap()) { it.withIds(0, 0) }
    incoming.forEachIndexed { i, row ->
        val match = same[row.withIds(0, 0)]?.removeFirstOrNull() ?: return@forEachIndexed
        ids[i] = match.id
        open.remove(match)
    }
    val byName = open.groupBy(nameOf)
    val waiting = incoming.indices.filter { ids[it] == 0 }.groupBy { nameOf(incoming[it]) }
    waiting.forEach { (name, rows) ->
        val matches = byName[name].orEmpty()
        if (matches.size == 1 && rows.size == 1) ids[rows.single()] = matches.single().id
    }
    return incoming.mapIndexed { i, row -> row.withIds(ids[i], travelId) }
}
