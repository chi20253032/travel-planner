package com.example.data.repository

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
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
import com.example.data.models.SettlementPayment
import com.example.data.models.SettlementSummary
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
import kotlin.math.min

class TravelRepository(val dao: TravelDao) {

    val allTravelPlans: Flow<List<TravelPlan>> = dao.getAllTravelPlans()
    val allMembers: Flow<List<Member>> = dao.getAllMembers()
    val allUserAccounts: Flow<List<UserAccount>> = dao.getAllUserAccounts()
    val allInvites: Flow<List<GroupShareInvite>> = dao.getAllGroupShareInvites()
    val allAgentMemories: Flow<List<AiAgentMemory>> = dao.getAllAgentMemories()

    fun getTravelPlan(id: Int): Flow<TravelPlan?> = dao.getTravelPlanById(id)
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
        private val SPLIT_ALL_TOKENS = setOf(
            "全員", "all", "everyone", "全部", "전체", "todos", "tous", "alle"
        )

        internal fun isSplitAllToken(raw: String): Boolean {
            val trimmed = raw.trim()
            return trimmed.isEmpty() || trimmed.lowercase() in SPLIT_ALL_TOKENS
        }

        fun calculateSettlement(
            expenses: List<ExpenseRecord>,
            members: List<Member>
        ): SettlementSummary {
            if (expenses.isEmpty()) return SettlementSummary()

            val participantNames = linkedSetOf<String>()
            members.forEach { if (it.name.isNotBlank()) participantNames.add(it.name.trim()) }
            expenses.forEach { exp ->
                if (exp.paidByMember.isNotBlank()) participantNames.add(exp.paidByMember.trim())
                if (!isSplitAllToken(exp.splitForMembers)) {
                    exp.splitForMembers.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .forEach { participantNames.add(it) }
                }
            }
            if (participantNames.isEmpty()) participantNames.add("Member")

            val paidMap = participantNames.associateWith { 0L }.toMutableMap()
            val targetMap = participantNames.associateWith { 0L }.toMutableMap()
            var total = 0L

            expenses.forEach { exp ->
                if (exp.amount <= 0L) return@forEach
                total += exp.amount
                val payer = exp.paidByMember.trim().ifEmpty { participantNames.first() }
                paidMap[payer] = (paidMap[payer] ?: 0L) + exp.amount

                val splitTargets = if (isSplitAllToken(exp.splitForMembers)) {
                    participantNames.toList()
                } else {
                    exp.splitForMembers.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .ifEmpty { participantNames.toList() }
                }

                val share = exp.amount / splitTargets.size
                val remainder = exp.amount % splitTargets.size
                splitTargets.forEachIndexed { idx, name ->
                    val extra = if (idx < remainder) 1L else 0L
                    targetMap[name] = (targetMap[name] ?: 0L) + share + extra
                }
            }

            val balanceMap = participantNames.associateWith { name ->
                (paidMap[name] ?: 0L) - (targetMap[name] ?: 0L)
            }

            val debtors = balanceMap.filter { it.value < 0L }
                .map { it.key to (-it.value) }
                .sortedByDescending { it.second }
                .toMutableList()
            val creditors = balanceMap.filter { it.value > 0L }
                .map { it.key to it.value }
                .sortedByDescending { it.second }
                .toMutableList()

            val payments = mutableListOf<SettlementPayment>()
            var dIdx = 0
            var cIdx = 0
            while (dIdx < debtors.size && cIdx < creditors.size) {
                val (debtorName, debtAmt) = debtors[dIdx]
                val (creditorName, creditAmt) = creditors[cIdx]
                val transfer = min(debtAmt, creditAmt)
                if (transfer > 0L) {
                    payments.add(SettlementPayment(debtorName, creditorName, transfer))
                }
                val remDebt = debtAmt - transfer
                val remCredit = creditAmt - transfer
                if (remDebt == 0L) dIdx++ else debtors[dIdx] = debtorName to remDebt
                if (remCredit == 0L) cIdx++ else creditors[cIdx] = creditorName to remCredit
            }

            return SettlementSummary(
                totalExpense = total,
                memberPaidMap = paidMap,
                memberTargetMap = targetMap,
                memberBalanceMap = balanceMap,
                payments = payments
            )
        }
    }
}
