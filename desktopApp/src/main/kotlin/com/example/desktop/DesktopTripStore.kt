package com.example.desktop

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.TripRow
import com.example.data.models.TripRows
import com.example.data.models.WishPlace
import com.example.domain.CopyFolder
import com.example.domain.TripStore
import java.nio.file.Files

/** Works on a copy of the saved [state]; the caller saves it when the edit is finished. */
internal class DesktopTripStore(state: DesktopPlannerState, private val nextId: () -> Int) : TripStore {
    var state = state
        private set

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : TripRow> rows(kind: TripRows<T>, travelId: Int): List<T> = when (kind) {
        TripRows.TIMELINE -> state.timeline
        TripRows.CHECKLIST -> state.checklist
        TripRows.FOOD -> state.foodPlans
        TripRows.WISHES -> state.wishPlaces
        TripRows.STICKIES -> state.stickyNotes
        TripRows.ROOMS -> state.roomAllocations
        TripRows.EXPENSES -> state.expenses
        TripRows.CHAT -> state.chatMessages
        TripRows.STAMPS -> state.stamps
        TripRows.ONSEN -> state.onsenPlans
        TripRows.PHOTOS -> state.photos
        TripRows.TAXIS -> state.taxiBookings
        else -> error("unknown list")
    }.filter { it.travelId == travelId } as List<T>

    private fun <T : TripRow> List<T>.with(row: T, kind: TripRows<T>): List<T> = when {
        row.id == 0 -> this + with(kind) { row.withIds(nextId(), row.travelId) }
        any { it.id == row.id } -> map { if (it.id == row.id) row else it }
        else -> this + row
    }

    override suspend fun put(row: TripRow) {
        state = when (row) {
            is TimelineItem -> state.copy(timeline = state.timeline.with(row, TripRows.TIMELINE))
            is ChecklistItem -> state.copy(checklist = state.checklist.with(row, TripRows.CHECKLIST))
            is FoodPlan -> state.copy(foodPlans = state.foodPlans.with(row, TripRows.FOOD))
            is WishPlace -> state.copy(wishPlaces = state.wishPlaces.with(row, TripRows.WISHES))
            is StickyNote -> state.copy(stickyNotes = state.stickyNotes.with(row, TripRows.STICKIES))
            is RoomAllocation -> state.copy(roomAllocations = state.roomAllocations.with(row, TripRows.ROOMS))
            is ExpenseRecord -> state.copy(expenses = state.expenses.with(row, TripRows.EXPENSES))
            is GroupChatMessage -> state.copy(chatMessages = state.chatMessages.with(row, TripRows.CHAT))
            is TravelStamp -> state.copy(stamps = state.stamps.with(row, TripRows.STAMPS))
            is OnsenPlan -> state.copy(onsenPlans = state.onsenPlans.with(row, TripRows.ONSEN))
            is TravelPhoto -> state.copy(photos = state.photos.with(row, TripRows.PHOTOS))
            is TaxiBooking -> state.copy(taxiBookings = state.taxiBookings.with(row, TripRows.TAXIS))
        }
    }

    override suspend fun delete(row: TripRow) {
        fun <T : TripRow> List<T>.without() = filterNot { it.id == row.id }
        state = when (row) {
            is TimelineItem -> state.copy(timeline = state.timeline.without())
            is ChecklistItem -> state.copy(checklist = state.checklist.without())
            is FoodPlan -> state.copy(foodPlans = state.foodPlans.without())
            is WishPlace -> state.copy(wishPlaces = state.wishPlaces.without())
            is StickyNote -> state.copy(stickyNotes = state.stickyNotes.without())
            is RoomAllocation -> state.copy(roomAllocations = state.roomAllocations.without())
            is ExpenseRecord -> state.copy(expenses = state.expenses.without())
            is GroupChatMessage -> state.copy(chatMessages = state.chatMessages.without())
            is TravelStamp -> state.copy(stamps = state.stamps.without())
            is OnsenPlan -> state.copy(onsenPlans = state.onsenPlans.without())
            is TravelPhoto -> state.copy(photos = state.photos.without())
            is TaxiBooking -> state.copy(taxiBookings = state.taxiBookings.without())
        }
    }

    override suspend fun setTimeline(travelId: Int, items: List<TimelineItem>) {
        state = state.copy(
            timeline = state.timeline.filterNot { it.travelId == travelId } +
                items.map { it.copy(id = if (it.id > 0) it.id else nextId(), travelId = travelId) }
        )
    }

    override suspend fun setBudget(budget: TravelBudget) {
        state = state.copy(budgets = state.budgets.filterNot { it.travelId == budget.travelId } + budget)
    }

    override suspend fun budget(travelId: Int): TravelBudget? = state.budgets.find { it.travelId == travelId }

    override suspend fun clear(kind: TripRows<*>, travelId: Int) {
        fun <T : TripRow> List<T>.others() = filterNot { it.travelId == travelId }
        state = when (kind) {
            TripRows.TIMELINE -> state.copy(timeline = state.timeline.others())
            TripRows.CHECKLIST -> state.copy(checklist = state.checklist.others())
            TripRows.FOOD -> state.copy(foodPlans = state.foodPlans.others())
            TripRows.WISHES -> state.copy(wishPlaces = state.wishPlaces.others())
            TripRows.STICKIES -> state.copy(stickyNotes = state.stickyNotes.others())
            TripRows.ROOMS -> state.copy(roomAllocations = state.roomAllocations.others())
            TripRows.EXPENSES -> state.copy(expenses = state.expenses.others())
            TripRows.CHAT -> state.copy(chatMessages = state.chatMessages.others())
            TripRows.STAMPS -> state.copy(stamps = state.stamps.others())
            TripRows.ONSEN -> state.copy(onsenPlans = state.onsenPlans.others())
            TripRows.PHOTOS -> state.copy(photos = state.photos.others())
            TripRows.TAXIS -> state.copy(taxiBookings = state.taxiBookings.others())
            else -> error("unknown list")
        }
    }

    override suspend fun putPlan(plan: TravelPlan): Int {
        val saved = if (plan.id > 0) plan else plan.copy(id = nextId())
        state = state.copy(
            plans = if (state.plans.any { it.id == saved.id }) state.plans.map { if (it.id == saved.id) saved else it }
            else state.plans + saved
        )
        return saved.id
    }
}

/** The copies of the trips, in a folder next to the saved state. */
internal class DesktopCopyFolder(private val folder: java.nio.file.Path) : CopyFolder {
    override fun names(): List<String> =
        if (Files.isDirectory(folder)) Files.newDirectoryStream(folder).use { all -> all.map { it.fileName.toString() } } else emptyList()

    override fun read(name: String): ByteArray? = folder.resolve(name).takeIf(Files::exists)?.let(Files::readAllBytes)

    override fun write(name: String, bytes: ByteArray) {
        Files.createDirectories(folder)
        val temp = Files.write(folder.resolve("$name.tmp"), bytes)
        Files.move(temp, folder.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }

    override fun delete(name: String) {
        Files.deleteIfExists(folder.resolve(name))
    }
}
