package com.example.data.repository

import com.example.core.i18n.AppLanguage
import com.example.data.catalog.TripBlueprint
import com.example.data.dao.TravelDao
import com.example.data.models.AiAgentMemory
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.SettlementSummary
import com.example.domain.Settlement
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.UserAccount
import com.example.data.models.WishPlace
import com.example.data.sync.DataDeduplicationManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class TravelRepository(val dao: TravelDao) {

    val allTravelPlans: Flow<List<TravelPlan>> = dao.getAllTravelPlans()
    val allMembers: Flow<List<Member>> = dao.getAllMembers()
    val allUserAccounts: Flow<List<UserAccount>> = dao.getAllUserAccounts()
    val allInvites: Flow<List<GroupShareInvite>> = dao.getAllGroupShareInvites()
    val allAgentMemories: Flow<List<AiAgentMemory>> = dao.getAllAgentMemories()

    fun getTimeline(travelId: Int): Flow<List<TimelineItem>> = dao.getTimelineForTravel(travelId)
    fun getChecklist(travelId: Int): Flow<List<ChecklistItem>> = dao.getChecklistForTravel(travelId)
    fun getBudget(travelId: Int): Flow<TravelBudget?> = dao.getBudgetForTravel(travelId)
    fun getFoodPlans(travelId: Int): Flow<List<FoodPlan>> = dao.getFoodPlansForTravel(travelId)
    fun getStickyNotes(travelId: Int): Flow<List<StickyNote>> = dao.getStickyNotesForTravel(travelId)
    fun getRoomAllocations(travelId: Int): Flow<List<RoomAllocation>> = dao.getRoomAllocationsForTravel(travelId)
    fun getChatMessages(travelId: Int): Flow<List<GroupChatMessage>> = dao.getChatMessagesForTravel(travelId)
    fun getWishPlaces(travelId: Int): Flow<List<WishPlace>> = dao.getWishPlacesForTravel(travelId)
    fun getStamps(travelId: Int): Flow<List<TravelStamp>> = dao.getStampsForTravel(travelId)
    fun getExpenses(travelId: Int): Flow<List<ExpenseRecord>> = dao.getExpensesForTravel(travelId)
    fun getOnsenPlans(travelId: Int): Flow<List<OnsenPlan>> = dao.getOnsenPlansForTravel(travelId)
    fun getPhotos(travelId: Int): Flow<List<TravelPhoto>> = dao.getPhotosForTravel(travelId)
    fun getTaxiBookings(travelId: Int): Flow<List<TaxiBooking>> = dao.getTaxiBookingsForTravel(travelId)

    suspend fun ensureSeededDefaults(): Int {
        val existingPlans = dao.getAllTravelPlans().first()
        return existingPlans.firstOrNull()?.id ?: -1
    }

    suspend fun createPlanFromBlueprint(
        blueprint: TripBlueprint,
        homeLocation: String,
        language: AppLanguage = AppLanguage.JA
    ): Int {
        val defaultDate = LocalDate.now().plusDays(21).format(DateTimeFormatter.ISO_LOCAL_DATE)
        val fallbackHome = when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> "東京駅"
            AppLanguage.EN -> "Tokyo Station"
            AppLanguage.ZH_CN -> "东京站"
            AppLanguage.ZH_TW -> "東京車站"
            AppLanguage.KO -> "도쿄역"
            AppLanguage.ES -> "Estación de Tokio"
            AppLanguage.FR -> "Gare de Tokyo"
            AppLanguage.DE -> "Bahnhof Tokio"
            AppLanguage.PT -> "Estação de Tóquio"
            else -> "Tokyo Station"
        }
        val newId = dao.insertTravelPlan(
            TravelPlan(
                title = blueprint.title,
                destinations = blueprint.destination,
                year = LocalDate.now().year.toString(),
                days = blueprint.daysLabel,
                transport = blueprint.transport,
                accommodation = blueprint.accommodation,
                reservationStatus = "検討中",
                memo = blueprint.description,
                startDateString = defaultDate,
                homeLocation = homeLocation.ifBlank { fallbackHome }
            )
        ).toInt()

        val dayCounters = mutableMapOf<Int, Int>()
        blueprint.timelineSteps.forEach { (day, time, activity, note) ->
            val nextOrder = (dayCounters[day] ?: 0) + 1
            dayCounters[day] = nextOrder
            dao.insertTimelineItem(
                TimelineItem(travelId = newId, day = day, time = time, activity = activity, note = note, sortOrder = nextOrder)
            )
        }
        blueprint.checklistItems.forEach { itemName ->
            dao.insertChecklistItem(ChecklistItem(travelId = newId, name = itemName, isChecked = false))
        }
        blueprint.foodSuggestions.forEach { (day, mealType, name, note) ->
            dao.insertFoodPlan(
                FoodPlan(travelId = newId, day = day, mealType = mealType, restaurantName = name, note = note)
            )
        }
        dao.insertBudget(
            TravelBudget(
                travelId = newId,
                transportCost = blueprint.estimatedTransportYen,
                accommodationCost = blueprint.estimatedAccomYen,
                foodCost = blueprint.estimatedFoodYen,
                souvenirCost = 8000L,
                otherCost = 5000L
            )
        )
        return newId
    }

    suspend fun deleteTravelPlanCascade(plan: TravelPlan) {
        val id = plan.id
        dao.deleteTimelineForTravel(id)
        dao.deleteChecklistForTravel(id)
        dao.deleteBudgetForTravel(id)
        dao.deletePhotosForTravel(id)
        dao.deleteOnsenPlansForTravel(id)
        dao.deleteChatMessagesForTravel(id)
        dao.deleteStickyNotesForTravel(id)
        dao.deleteRoomAllocationsForTravel(id)
        dao.deleteFoodPlansForTravel(id)
        dao.deleteWishPlacesForTravel(id)
        dao.deleteStampsForTravel(id)
        dao.deleteExpensesForTravel(id)
        dao.deleteTaxiBookingsForTravel(id)
        dao.deleteTravelPlan(plan)
    }

    suspend fun replaceTimelineForTravel(travelId: Int, items: List<TimelineItem>) {
        dao.deleteTimelineForTravel(travelId)
        if (items.isNotEmpty()) {
            dao.insertTimelineItems(items.map { it.copy(travelId = travelId) })
        }
    }

    suspend fun smartAddTimeline(item: TimelineItem): Boolean =
        DataDeduplicationManager.smartSaveTimelineItem(dao, item)

    suspend fun smartAddChecklist(item: ChecklistItem): Boolean =
        DataDeduplicationManager.smartSaveChecklistItem(dao, item)

    suspend fun smartAddFood(food: FoodPlan): Boolean =
        DataDeduplicationManager.smartSaveFoodPlan(dao, food)

    suspend fun smartAddWish(place: WishPlace): Boolean =
        DataDeduplicationManager.smartSaveWishPlace(dao, place)

    suspend fun deduplicate(travelId: Int): Int =
        DataDeduplicationManager.deduplicateAllData(dao, travelId)

    companion object {
        internal fun isSplitAllToken(raw: String): Boolean = Settlement.isForEveryone(raw)

        fun calculateSettlement(expenses: List<ExpenseRecord>, members: List<Member>): SettlementSummary =
            Settlement.compute(expenses, members)
    }
}
