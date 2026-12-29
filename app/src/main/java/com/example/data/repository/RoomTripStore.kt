package com.example.data.repository

import com.example.data.dao.TravelDao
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File

/** The trips in the phone's database. */
class RoomTripStore(private val dao: TravelDao) : TripStore {
    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : TripRow> rows(kind: TripRows<T>, travelId: Int): List<T> {
        val saved: Flow<List<TripRow>> = when (kind) {
            TripRows.TIMELINE -> dao.getTimelineForTravel(travelId)
            TripRows.CHECKLIST -> dao.getChecklistForTravel(travelId)
            TripRows.FOOD -> dao.getFoodPlansForTravel(travelId)
            TripRows.WISHES -> dao.getWishPlacesForTravel(travelId)
            TripRows.STICKIES -> dao.getStickyNotesForTravel(travelId)
            TripRows.ROOMS -> dao.getRoomAllocationsForTravel(travelId)
            TripRows.EXPENSES -> dao.getExpensesForTravel(travelId)
            TripRows.CHAT -> dao.getChatMessagesForTravel(travelId)
            TripRows.STAMPS -> dao.getStampsForTravel(travelId)
            TripRows.ONSEN -> dao.getOnsenPlansForTravel(travelId)
            TripRows.PHOTOS -> dao.getPhotosForTravel(travelId)
            TripRows.TAXIS -> dao.getTaxiBookingsForTravel(travelId)
            else -> error("unknown list")
        }
        return saved.first() as List<T>
    }

    override suspend fun put(row: TripRow) {
        when (row) {
            is TimelineItem -> dao.insertTimelineItem(row)
            is ChecklistItem -> dao.insertChecklistItem(row)
            is FoodPlan -> dao.insertFoodPlan(row)
            is WishPlace -> dao.insertWishPlace(row)
            is StickyNote -> dao.insertStickyNote(row)
            is RoomAllocation -> dao.insertRoomAllocation(row)
            is ExpenseRecord -> dao.insertExpense(row)
            is GroupChatMessage -> dao.insertChatMessage(row)
            is TravelStamp -> dao.insertStamp(row)
            is OnsenPlan -> dao.insertOnsenPlan(row)
            is TravelPhoto -> dao.insertPhoto(row)
            is TaxiBooking -> dao.insertTaxiBooking(row)
        }
    }

    override suspend fun delete(row: TripRow) {
        when (row) {
            is TimelineItem -> dao.deleteTimelineItem(row)
            is ChecklistItem -> dao.deleteChecklistItem(row)
            is FoodPlan -> dao.deleteFoodPlan(row)
            is WishPlace -> dao.deleteWishPlace(row)
            is StickyNote -> dao.deleteStickyNote(row)
            is RoomAllocation -> dao.deleteRoomAllocation(row)
            is ExpenseRecord -> dao.deleteExpense(row)
            is TravelStamp -> dao.deleteStamp(row)
            is TravelPhoto -> dao.deletePhoto(row)
            is GroupChatMessage, is OnsenPlan, is TaxiBooking -> error("not deleted one by one")
        }
    }

    override suspend fun setTimeline(travelId: Int, items: List<TimelineItem>) {
        dao.deleteTimelineForTravel(travelId)
        if (items.isNotEmpty()) dao.insertTimelineItems(items.map { it.copy(travelId = travelId) })
    }

    override suspend fun setBudget(budget: TravelBudget) = dao.insertBudget(budget)

    override suspend fun budget(travelId: Int): TravelBudget? = dao.getBudgetForTravel(travelId).first()

    override suspend fun clear(kind: TripRows<*>, travelId: Int) = when (kind) {
        TripRows.TIMELINE -> dao.deleteTimelineForTravel(travelId)
        TripRows.CHECKLIST -> dao.deleteChecklistForTravel(travelId)
        TripRows.FOOD -> dao.deleteFoodPlansForTravel(travelId)
        TripRows.WISHES -> dao.deleteWishPlacesForTravel(travelId)
        TripRows.STICKIES -> dao.deleteStickyNotesForTravel(travelId)
        TripRows.ROOMS -> dao.deleteRoomAllocationsForTravel(travelId)
        TripRows.EXPENSES -> dao.deleteExpensesForTravel(travelId)
        TripRows.CHAT -> dao.deleteChatMessagesForTravel(travelId)
        TripRows.STAMPS -> dao.deleteStampsForTravel(travelId)
        TripRows.ONSEN -> dao.deleteOnsenPlansForTravel(travelId)
        TripRows.PHOTOS -> dao.deletePhotosForTravel(travelId)
        TripRows.TAXIS -> dao.deleteTaxiBookingsForTravel(travelId)
        else -> error("unknown list")
    }

    override suspend fun putPlan(plan: TravelPlan): Int = dao.insertTravelPlan(plan).toInt()
}

/** The copies of the trips, in the app's own storage. */
class AppCopyFolder(private val folder: File) : CopyFolder {
    override fun names(): List<String> = folder.list().orEmpty().toList()
    override fun read(name: String): ByteArray? = File(folder, name).takeIf { it.exists() }?.readBytes()

    override fun write(name: String, bytes: ByteArray) {
        folder.mkdirs()
        val temp = File(folder, "$name.tmp")
        temp.writeBytes(bytes)
        temp.renameTo(File(folder, name))
    }

    override fun delete(name: String) {
        File(folder, name).delete()
    }
}
