package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.TripRow
import com.example.data.models.TripRows
import com.example.data.models.WishPlace

/** Where the rows of the trips are kept: a database on the phone, a file on the computer. */
interface TripStore {
    suspend fun <T : TripRow> rows(kind: TripRows<T>, travelId: Int): List<T>

    /** Adds the row when its id is 0, otherwise replaces the one with that id. */
    suspend fun put(row: TripRow)
    suspend fun delete(row: TripRow)

    /** Replaces the whole itinerary of a trip. Stops keep their ids; id 0 is a new one. */
    suspend fun setTimeline(travelId: Int, items: List<TimelineItem>)
    suspend fun setBudget(budget: TravelBudget)
    suspend fun budget(travelId: Int): TravelBudget?

    /** Takes away every row of one list of a trip. */
    suspend fun clear(kind: TripRows<*>, travelId: Int)

    /** Adds the trip, with a number of its own when its id is 0, or replaces it. Returns its id. */
    suspend fun putPlan(plan: TravelPlan): Int
}

/** The row as it is saved now. A family sync may have given it another id since [row] was shown. */
suspend fun <T : TripRow> TripStore.current(kind: TripRows<T>, row: T): T? {
    val all = rows(kind, row.travelId)
    return all.find { it.id == row.id } ?: with(kind) {
        all.find { it.withIds(0, 0) == row.withIds(0, 0) } ?: all.filter { nameOf(it) == nameOf(row) }.singleOrNull()
    }
}

/** Adds rows only when the trip does not hold the same thing yet, and tidies up what was added twice. */
object TripDuplicates {
    private fun norm(raw: String) = raw.trim().lowercase()
    private fun key(it: TimelineItem) = "${it.day}|${it.time.trim()}|${norm(it.activity)}"
    private fun key(it: FoodPlan) = "${it.day}|${it.mealType.trim()}|${norm(it.restaurantName)}"

    suspend fun add(store: TripStore, item: TimelineItem): Boolean {
        val existing = store.rows(TripRows.TIMELINE, item.travelId)
        if (existing.any { key(it) == key(item) }) return false
        store.put(
            if (item.sortOrder > 0) item
            else item.copy(sortOrder = TripAnalyticsEngine.nextSortOrderForDay(existing, item.day))
        )
        return true
    }

    suspend fun add(store: TripStore, item: ChecklistItem): Boolean = add(store, TripRows.CHECKLIST, item) { norm(it.name) }
    suspend fun add(store: TripStore, food: FoodPlan): Boolean = add(store, TripRows.FOOD, food, ::key)
    suspend fun add(store: TripStore, place: WishPlace): Boolean = add(store, TripRows.WISHES, place) { norm(it.name) }

    private suspend fun <T : TripRow> add(store: TripStore, kind: TripRows<T>, row: T, key: (T) -> String): Boolean {
        if (store.rows(kind, row.travelId).any { key(it) == key(row) }) return false
        store.put(row)
        return true
    }

    /** Returns how many rows were removed. */
    suspend fun removeAll(store: TripStore, travelId: Int): Int =
        removeRepeated(store, TripRows.TIMELINE, travelId, ::key) +
            removeRepeated(store, TripRows.CHECKLIST, travelId) { norm(it.name) } +
            removeRepeated(store, TripRows.FOOD, travelId, ::key) +
            removeRepeated(store, TripRows.WISHES, travelId) { norm(it.name) } +
            removeRepeated(store, TripRows.STICKIES, travelId) { "${it.author.trim()}|${it.content.trim()}" }

    private suspend fun <T : TripRow> removeRepeated(store: TripStore, kind: TripRows<T>, travelId: Int, key: (T) -> String): Int {
        val seen = HashSet<String>()
        val repeated = store.rows(kind, travelId).filterNot { seen.add(key(it)) }
        repeated.forEach { store.delete(it) }
        return repeated.size
    }
}
