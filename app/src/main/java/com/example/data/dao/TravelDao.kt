package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.models.AiAgentMemory
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.UserAccount
import com.example.data.models.TripRows
import com.example.data.models.WishPlace
import com.example.data.models.keepIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Dao
interface TravelDao {

    // Travel Plans
    @Query("SELECT * FROM travel_plans ORDER BY id ASC")
    fun getAllTravelPlans(): Flow<List<TravelPlan>>

    @Query("SELECT * FROM travel_plans WHERE id = :id LIMIT 1")
    fun getTravelPlanById(id: Int): Flow<TravelPlan?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTravelPlan(plan: TravelPlan): Long

    @Update
    suspend fun updateTravelPlan(plan: TravelPlan)

    @Delete
    suspend fun deleteTravelPlan(plan: TravelPlan)

    @Query("DELETE FROM travel_plans")
    suspend fun deleteAllTravelPlans()

    // Members
    @Query("SELECT * FROM members ORDER BY code ASC")
    fun getAllMembers(): Flow<List<Member>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: Member)

    @Delete
    suspend fun deleteMember(member: Member)

    // User Accounts
    @Query("SELECT * FROM user_accounts ORDER BY id ASC")
    fun getAllUserAccounts(): Flow<List<UserAccount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserAccount(account: UserAccount)

    @Delete
    suspend fun deleteUserAccount(account: UserAccount)

    // Onsen Plans
    @Query("SELECT * FROM onsen_plans WHERE travelId = :travelId")
    fun getOnsenPlansForTravel(travelId: Int): Flow<List<OnsenPlan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOnsenPlan(plan: OnsenPlan)

    @Update
    suspend fun updateOnsenPlan(plan: OnsenPlan)

    @Query("DELETE FROM onsen_plans WHERE travelId = :travelId")
    suspend fun deleteOnsenPlansForTravel(travelId: Int)

    @Query("DELETE FROM onsen_plans WHERE memberCode = :memberCode")
    suspend fun deleteOnsenPlansForMember(memberCode: String)

    @Query("DELETE FROM onsen_plans")
    suspend fun deleteAllOnsenPlans()

    // Checklist Items
    @Query("SELECT * FROM checklist_items WHERE travelId = :travelId ORDER BY id ASC")
    fun getChecklistForTravel(travelId: Int): Flow<List<ChecklistItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItem(item: ChecklistItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItems(items: List<ChecklistItem>)

    @Update
    suspend fun updateChecklistItem(item: ChecklistItem)

    @Delete
    suspend fun deleteChecklistItem(item: ChecklistItem)

    @Query("DELETE FROM checklist_items WHERE travelId = :travelId")
    suspend fun deleteChecklistForTravel(travelId: Int)

    @Query("DELETE FROM checklist_items")
    suspend fun deleteAllChecklistItems()

    // Travel Budget
    @Query("SELECT * FROM travel_budgets WHERE travelId = :travelId LIMIT 1")
    fun getBudgetForTravel(travelId: Int): Flow<TravelBudget?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: TravelBudget)

    @Query("DELETE FROM travel_budgets WHERE travelId = :travelId")
    suspend fun deleteBudgetForTravel(travelId: Int)

    @Query("DELETE FROM travel_budgets")
    suspend fun deleteAllBudgets()

    // Travel Photos
    @Query("SELECT * FROM travel_photos WHERE travelId = :travelId ORDER BY id DESC")
    fun getPhotosForTravel(travelId: Int): Flow<List<TravelPhoto>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: TravelPhoto)

    @Delete
    suspend fun deletePhoto(photo: TravelPhoto)

    @Query("DELETE FROM travel_photos WHERE travelId = :travelId")
    suspend fun deletePhotosForTravel(travelId: Int)

    @Query("DELETE FROM travel_photos")
    suspend fun deleteAllPhotos()

    // Timeline Items
    @Query(
        "SELECT * FROM timeline_items WHERE travelId = :travelId " +
            "ORDER BY day ASC, " +
            "CASE WHEN sortOrder > 0 THEN sortOrder ELSE 2147483647 END ASC, " +
            "CASE WHEN TRIM(time) = '' THEN 1 ELSE 0 END ASC, " +
            "CASE WHEN LENGTH(TRIM(time)) = 4 AND SUBSTR(TRIM(time), 2, 1) = ':' THEN '0' || TRIM(time) ELSE TRIM(time) END ASC, " +
            "id ASC"
    )
    fun getTimelineForTravel(travelId: Int): Flow<List<TimelineItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineItem(item: TimelineItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineItems(items: List<TimelineItem>)

    @Update
    suspend fun updateTimelineItem(item: TimelineItem)

    @Delete
    suspend fun deleteTimelineItem(item: TimelineItem)

    @Query("DELETE FROM timeline_items WHERE travelId = :travelId")
    suspend fun deleteTimelineForTravel(travelId: Int)

    @Query("DELETE FROM timeline_items")
    suspend fun deleteAllTimelineItems()

    // Group Chat Messages
    @Query("SELECT * FROM group_chat_messages WHERE travelId = :travelId ORDER BY timestamp ASC")
    fun getChatMessagesForTravel(travelId: Int): Flow<List<GroupChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: GroupChatMessage)

    @Query("DELETE FROM group_chat_messages WHERE travelId = :travelId")
    suspend fun deleteChatMessagesForTravel(travelId: Int)

    // Sticky Notes
    @Query("SELECT * FROM sticky_notes WHERE travelId = :travelId ORDER BY timestamp DESC")
    fun getStickyNotesForTravel(travelId: Int): Flow<List<StickyNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStickyNote(note: StickyNote): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStickyNotes(notes: List<StickyNote>)

    @Delete
    suspend fun deleteStickyNote(note: StickyNote)

    @Query("DELETE FROM sticky_notes WHERE travelId = :travelId")
    suspend fun deleteStickyNotesForTravel(travelId: Int)

    @Query("DELETE FROM sticky_notes")
    suspend fun deleteAllStickyNotes()

    // Room Allocations
    @Query("SELECT * FROM room_allocations WHERE travelId = :travelId ORDER BY id ASC")
    fun getRoomAllocationsForTravel(travelId: Int): Flow<List<RoomAllocation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoomAllocation(allocation: RoomAllocation): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoomAllocations(allocations: List<RoomAllocation>)

    @Update
    suspend fun updateRoomAllocation(allocation: RoomAllocation): Int

    @Delete
    suspend fun deleteRoomAllocation(allocation: RoomAllocation)

    @Query("DELETE FROM room_allocations WHERE travelId = :travelId")
    suspend fun deleteRoomAllocationsForTravel(travelId: Int)

    @Query("DELETE FROM room_allocations")
    suspend fun deleteAllRoomAllocations()

    // Food Plans
    @Query("SELECT * FROM food_plans WHERE travelId = :travelId ORDER BY day ASC, id ASC")
    fun getFoodPlansForTravel(travelId: Int): Flow<List<FoodPlan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodPlan(foodPlan: FoodPlan): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodPlans(foodPlans: List<FoodPlan>)

    @Update
    suspend fun updateFoodPlan(foodPlan: FoodPlan)

    @Delete
    suspend fun deleteFoodPlan(foodPlan: FoodPlan)

    @Query("DELETE FROM food_plans WHERE travelId = :travelId")
    suspend fun deleteFoodPlansForTravel(travelId: Int)

    @Query("DELETE FROM food_plans")
    suspend fun deleteAllFoodPlans()

    // Group Share Invites
    @Query("SELECT * FROM group_share_invites ORDER BY id DESC")
    fun getAllGroupShareInvites(): Flow<List<GroupShareInvite>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupShareInvite(invite: GroupShareInvite): Long

    @Update
    suspend fun updateGroupShareInvite(invite: GroupShareInvite)

    @Delete
    suspend fun deleteGroupShareInvite(invite: GroupShareInvite)

    @Query("DELETE FROM group_share_invites")
    suspend fun deleteAllGroupShareInvites()

    // Wish Places
    @Query("SELECT * FROM wish_places WHERE travelId = :travelId OR travelId = 0 ORDER BY priority DESC, id DESC")
    fun getWishPlacesForTravel(travelId: Int): Flow<List<WishPlace>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWishPlace(place: WishPlace): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWishPlaces(places: List<WishPlace>)

    @Update
    suspend fun updateWishPlace(place: WishPlace)

    @Delete
    suspend fun deleteWishPlace(place: WishPlace)

    @Query("DELETE FROM wish_places WHERE travelId = :travelId")
    suspend fun deleteWishPlacesForTravel(travelId: Int)

    @Query("DELETE FROM wish_places")
    suspend fun deleteAllWishPlaces()

    // Travel Stamps
    @Query("SELECT * FROM travel_stamps WHERE travelId = :travelId ORDER BY id DESC")
    fun getStampsForTravel(travelId: Int): Flow<List<TravelStamp>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStamp(stamp: TravelStamp): Long

    @Delete
    suspend fun deleteStamp(stamp: TravelStamp)

    @Query("DELETE FROM travel_stamps WHERE travelId = :travelId")
    suspend fun deleteStampsForTravel(travelId: Int)

    // Expense Records
    @Query("SELECT * FROM expense_records WHERE travelId = :travelId ORDER BY id DESC")
    fun getExpensesForTravel(travelId: Int): Flow<List<ExpenseRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseRecord>)

    @Transaction
    suspend fun replaceTripSyncData(
        targetPlan: TravelPlan,
        insertNewPlan: Boolean,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        foodPlans: List<FoodPlan>,
        wishPlaces: List<WishPlace>,
        stickyNotes: List<StickyNote>,
        roomAllocations: List<RoomAllocation>,
        expenses: List<ExpenseRecord>,
        budget: TravelBudget?
    ): Int {
        val targetId = if (insertNewPlan) insertTravelPlan(targetPlan).toInt() else targetPlan.id
        if (!insertNewPlan) updateTravelPlan(targetPlan)
        // Rows that are the same keep their id, so what is open on screen still points at the right one.
        val newTimeline = TripRows.TIMELINE.keepIds(getTimelineForTravel(targetId).first(), timeline, targetId)
        val newChecklist = TripRows.CHECKLIST.keepIds(getChecklistForTravel(targetId).first(), checklist, targetId)
        val newFood = TripRows.FOOD.keepIds(getFoodPlansForTravel(targetId).first(), foodPlans, targetId)
        val newWishes = TripRows.WISHES.keepIds(getWishPlacesForTravel(targetId).first().filter { it.travelId == targetId }, wishPlaces, targetId)
        val newStickies = TripRows.STICKIES.keepIds(getStickyNotesForTravel(targetId).first(), stickyNotes, targetId)
        val newRooms = TripRows.ROOMS.keepIds(getRoomAllocationsForTravel(targetId).first(), roomAllocations, targetId)
        val newExpenses = TripRows.EXPENSES.keepIds(getExpensesForTravel(targetId).first(), expenses, targetId)
        deleteTimelineForTravel(targetId)
        deleteChecklistForTravel(targetId)
        deleteFoodPlansForTravel(targetId)
        deleteWishPlacesForTravel(targetId)
        deleteStickyNotesForTravel(targetId)
        deleteRoomAllocationsForTravel(targetId)
        deleteExpensesForTravel(targetId)
        deleteBudgetForTravel(targetId)
        insertTimelineItems(newTimeline)
        insertChecklistItems(newChecklist)
        insertFoodPlans(newFood)
        insertWishPlaces(newWishes)
        insertStickyNotes(newStickies)
        insertRoomAllocations(newRooms)
        insertExpenses(newExpenses)
        if (budget != null) insertBudget(budget.copy(travelId = targetId))
        return targetId
    }

    @Delete
    suspend fun deleteExpense(expense: ExpenseRecord)

    @Query("DELETE FROM expense_records WHERE travelId = :travelId")
    suspend fun deleteExpensesForTravel(travelId: Int)

    // AI Agent Long-Term Memories
    @Query("SELECT * FROM ai_agent_memories ORDER BY importance DESC, updatedAt DESC")
    fun getAllAgentMemories(): Flow<List<AiAgentMemory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgentMemory(memory: AiAgentMemory): Long

    @Delete
    suspend fun deleteAgentMemory(memory: AiAgentMemory)

    @Query("DELETE FROM ai_agent_memories")
    suspend fun clearAllAgentMemories()

    // Taxi Bookings
    @Query("SELECT * FROM taxi_bookings ORDER BY timestamp DESC")
    fun getAllTaxiBookings(): Flow<List<TaxiBooking>>

    @Query("SELECT * FROM taxi_bookings WHERE travelId = :travelId ORDER BY timestamp DESC")
    fun getTaxiBookingsForTravel(travelId: Int): Flow<List<TaxiBooking>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaxiBooking(booking: TaxiBooking): Long

    @Query("DELETE FROM taxi_bookings WHERE travelId = :travelId")
    suspend fun deleteTaxiBookingsForTravel(travelId: Int)

    // Full Cloud Backup Queries
    @Query("SELECT * FROM onsen_plans")
    suspend fun getAllOnsenPlansOnce(): List<OnsenPlan>

    @Query("SELECT * FROM checklist_items")
    suspend fun getAllChecklistItemsOnce(): List<ChecklistItem>

    @Query("SELECT * FROM travel_budgets")
    suspend fun getAllBudgetsOnce(): List<TravelBudget>

    @Query("UPDATE travel_photos SET takenAt = :takenAt, latitude = :latitude, longitude = :longitude WHERE id = :id")
    suspend fun setPhotoTaken(id: Int, takenAt: String, latitude: Double?, longitude: Double?)

    @Query("SELECT * FROM travel_photos")
    suspend fun getAllPhotosOnce(): List<TravelPhoto>

    @Query("SELECT * FROM timeline_items")
    fun observeAllTimelineItems(): Flow<List<TimelineItem>>

    @Query("SELECT * FROM checklist_items")
    fun observeAllChecklistItems(): Flow<List<ChecklistItem>>

    @Query("SELECT * FROM timeline_items")
    suspend fun getAllTimelineItemsOnce(): List<TimelineItem>

    @Query("SELECT * FROM group_chat_messages")
    suspend fun getAllChatMessagesOnce(): List<GroupChatMessage>

    @Query("SELECT * FROM sticky_notes")
    suspend fun getAllStickyNotesOnce(): List<StickyNote>

    @Query("SELECT * FROM room_allocations")
    suspend fun getAllRoomAllocationsOnce(): List<RoomAllocation>

    @Query("SELECT * FROM food_plans")
    suspend fun getAllFoodPlansOnce(): List<FoodPlan>

    @Query("SELECT * FROM wish_places")
    suspend fun getAllWishPlacesOnce(): List<WishPlace>

    @Query("SELECT * FROM travel_stamps")
    suspend fun getAllStampsOnce(): List<TravelStamp>

    @Query("SELECT * FROM expense_records")
    suspend fun getAllExpensesOnce(): List<ExpenseRecord>

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()

    @Query("DELETE FROM user_accounts")
    suspend fun deleteAllUserAccounts()

    @Query("DELETE FROM group_chat_messages")
    suspend fun deleteAllChatMessages()

    @Query("DELETE FROM travel_stamps")
    suspend fun deleteAllStamps()

    @Query("DELETE FROM expense_records")
    suspend fun deleteAllExpenses()

    @Query("DELETE FROM taxi_bookings")
    suspend fun deleteAllTaxiBookings()
}
