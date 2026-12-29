package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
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
import com.example.data.models.WishPlace
import com.example.domain.TripAnalyticsEngine
import com.example.service.web.ShioriSyncBridge
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Everything the user has, as it is kept in a backup. */
data class FullCloudBackupBundle(
    val schemaVersion: Int = 1,
    val backedUpAt: Long = System.currentTimeMillis(),
    val plans: List<TravelPlan> = emptyList(),
    val members: List<Member> = emptyList(),
    val accounts: List<UserAccount> = emptyList(),
    val invites: List<GroupShareInvite> = emptyList(),
    val onsenPlans: List<OnsenPlan> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val budgets: List<TravelBudget> = emptyList(),
    val photos: List<TravelPhoto> = emptyList(),
    val timelineItems: List<TimelineItem> = emptyList(),
    val chatMessages: List<GroupChatMessage> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val taxiBookings: List<TaxiBooking> = emptyList(),
    val agentMemories: List<AiAgentMemory> = emptyList(),
    val preferencesJson: String = "{}"
)

/** The user's own backup in the cloud. */
abstract class PlannerBackup(application: Application) : PlannerBase(application) {
    private val backupMoshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val fullBackupAdapter = backupMoshi.adapter(FullCloudBackupBundle::class.java)

    private val backupMutex = Mutex()
    private val _isCloudBackupBusy = MutableStateFlow(false)
    private var autoBackupJob: Job? = null
    protected var suppressAutoPush = false
    protected var suppressAutoBackup = false
    private var lastUploadedFullBackupHash: Int = 0
    override val isCloudBackupBusy: StateFlow<Boolean> = _isCloudBackupBusy.asStateFlow()
    override fun scheduleFullCloudAutoBackup() {
        if (suppressAutoBackup) return
        if (!_googleAuthState.value.isSignedIn) return
        if (!uiState.value.prefs.fullCloudAutoSaveEnabled) return

        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            delay(1800L)
            performFullCloudBackup(notifyOnSuccess = false)
        }
    }

    override fun setFullCloudAutoSaveEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setFullCloudAutoSaveEnabled(enabled)
            if (enabled) scheduleFullCloudAutoBackup()
            val s = currentStrings()
            showToast(if (enabled) s.services.toastCloudAutoSaveOn else s.services.toastCloudAutoSaveOff)
        }
    }

    override fun backupAllToCloudNow() {
        if (!_googleAuthState.value.isSignedIn) {
            showToast(currentStrings().services.toastBackupNeedAuth)
            return
        }
        viewModelScope.launch {
            performFullCloudBackup(notifyOnSuccess = true)
        }
    }

    private suspend fun performFullCloudBackup(notifyOnSuccess: Boolean) {
        if (!_googleAuthState.value.isSignedIn || !familySyncRepo.isAvailable()) return
        backupMutex.withLock {
            _isCloudBackupBusy.value = true
            try {
                val prefsSnapshot = settings.stateFlow.first()
                val bundle = FullCloudBackupBundle(
                    schemaVersion = 1,
                    backedUpAt = System.currentTimeMillis(),
                    plans = repo.allTravelPlans.first(),
                    members = repo.allMembers.first(),
                    accounts = repo.allUserAccounts.first(),
                    invites = repo.allInvites.first(),
                    onsenPlans = repo.dao.getAllOnsenPlansOnce(),
                    checklistItems = repo.dao.getAllChecklistItemsOnce(),
                    budgets = repo.dao.getAllBudgetsOnce(),
                    photos = repo.dao.getAllPhotosOnce(),
                    timelineItems = repo.dao.getAllTimelineItemsOnce(),
                    chatMessages = repo.dao.getAllChatMessagesOnce(),
                    stickyNotes = repo.dao.getAllStickyNotesOnce(),
                    roomAllocations = repo.dao.getAllRoomAllocationsOnce(),
                    foodPlans = repo.dao.getAllFoodPlansOnce(),
                    wishPlaces = repo.dao.getAllWishPlacesOnce(),
                    stamps = repo.dao.getAllStampsOnce(),
                    expenses = repo.dao.getAllExpensesOnce(),
                    taxiBookings = repo.dao.getAllTaxiBookings().first(),
                    agentMemories = repo.allAgentMemories.first(),
                    preferencesJson = settings.exportPreferencesJson(prefsSnapshot)
                )
                val stableHash = bundle.copy(backedUpAt = 0L).hashCode()
                if (!notifyOnSuccess && stableHash == lastUploadedFullBackupHash) {
                    return
                }
                val json = withContext(Dispatchers.Default) { fullBackupAdapter.toJson(bundle) }
                val appVersion = runCatching {
                    appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "1.0"
                }.getOrDefault("1.0")
                val s = currentStrings()
                familySyncRepo.saveFullUserBackup(
                    schemaVersion = bundle.schemaVersion,
                    payloadJson = json,
                    planCount = bundle.plans.size,
                    appVersion = appVersion,
                    language = currentLanguage()
                ).onSuccess {
                    lastUploadedFullBackupHash = stableHash
                    settings.setLastCloudBackupAt(System.currentTimeMillis())
                    if (notifyOnSuccess) {
                        AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                        showToast(s.services.toastBackupSuccessFmt.format(bundle.plans.size))
                    }
                }.onFailure { err ->
                    if (notifyOnSuccess) {
                        AppHapticsManager.play(appContext, HapticPattern.WARNING)
                        showToast(s.services.toastBackupErrorFmt.format(err.localizedMessage ?: err.message ?: ""))
                    }
                }
            } finally {
                _isCloudBackupBusy.value = false
            }
        }
    }

    override fun restoreAllFromCloudNow() {
        val s = currentStrings()
        if (!_googleAuthState.value.isSignedIn) {
            showToast(s.services.toastRestoreNeedAuth)
            return
        }
        viewModelScope.launch {
            backupMutex.withLock {
                _isCloudBackupBusy.value = true
                suppressAutoPush = true
                suppressAutoBackup = true
                try {
                    val doc = familySyncRepo.fetchFullUserBackup(currentLanguage()).getOrElse { err ->
                        showToast(s.services.toastRestoreReadErrorFmt.format(err.localizedMessage ?: err.message ?: ""))
                        return@withLock
                    }
                    if (doc == null) {
                        showToast(s.services.toastBackupNotFound)
                        return@withLock
                    }
                    val bundle = runCatching { fullBackupAdapter.fromJson(doc.payloadJson) }.getOrNull()
                    if (bundle == null) {
                        showToast(s.services.toastBackupInvalid)
                        return@withLock
                    }

                    val idMap = mutableMapOf<Int, Int>()
                    db.withTransaction {
                        repo.dao.deleteAllTimelineItems()
                        repo.dao.deleteAllChecklistItems()
                        repo.dao.deleteAllBudgets()
                        repo.dao.deleteAllPhotos()
                        repo.dao.deleteAllOnsenPlans()
                        repo.dao.deleteAllChatMessages()
                        repo.dao.deleteAllStickyNotes()
                        repo.dao.deleteAllRoomAllocations()
                        repo.dao.deleteAllFoodPlans()
                        repo.dao.deleteAllWishPlaces()
                        repo.dao.deleteAllStamps()
                        repo.dao.deleteAllExpenses()
                        repo.dao.deleteAllTaxiBookings()
                        repo.dao.deleteAllGroupShareInvites()
                        repo.dao.clearAllAgentMemories()
                        repo.dao.deleteAllMembers()
                        repo.dao.deleteAllUserAccounts()
                        repo.dao.deleteAllTravelPlans()

                        bundle.plans.forEach { plan ->
                            val insertedId = repo.dao.insertTravelPlan(plan.copy(id = 0)).toInt()
                            idMap[plan.id] = insertedId
                        }
                        fun mapTid(oldId: Int): Int = idMap[oldId] ?: idMap.values.firstOrNull() ?: 0

                        bundle.members.forEach { repo.dao.insertMember(it) }
                        bundle.accounts.forEach { repo.dao.insertUserAccount(it) }
                        bundle.invites.forEach { repo.dao.insertGroupShareInvite(it.copy(id = 0)) }
                        bundle.onsenPlans.forEach { repo.dao.insertOnsenPlan(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.checklistItems.forEach { repo.dao.insertChecklistItem(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.budgets.forEach { repo.dao.insertBudget(it.copy(travelId = mapTid(it.travelId))) }
                        bundle.photos.forEach { repo.dao.insertPhoto(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.timelineItems.groupBy { mapTid(it.travelId) }.forEach { (mappedTid, items) ->
                            TripAnalyticsEngine.repairLegacyTimelineSortOrders(items)
                                .forEach { repo.dao.insertTimelineItem(it.copy(id = 0, travelId = mappedTid)) }
                        }
                        bundle.chatMessages.forEach { repo.dao.insertChatMessage(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.stickyNotes.forEach { repo.dao.insertStickyNote(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.roomAllocations.forEach { repo.dao.insertRoomAllocation(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.foodPlans.forEach { repo.dao.insertFoodPlan(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.wishPlaces.forEach { repo.dao.insertWishPlace(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.stamps.forEach { repo.dao.insertStamp(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.expenses.forEach { repo.dao.insertExpense(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.taxiBookings.forEach { repo.dao.insertTaxiBooking(it.copy(id = 0, travelId = mapTid(it.travelId))) }
                        bundle.agentMemories.forEach { repo.dao.insertAgentMemory(it.copy(id = 0)) }
                    }

                    if (bundle.preferencesJson.isNotBlank() && bundle.preferencesJson != "{}") {
                        settings.restorePreferencesFromJson(bundle.preferencesJson)
                    }

                    val firstNewId = idMap.values.firstOrNull() ?: repo.ensureSeededDefaults()
                    _selectedTravelId.value = firstNewId
                    settings.setActiveTravelId(firstNewId)
                    settings.setLastCloudBackupAt(doc.updatedAt?.toDate()?.time ?: bundle.backedUpAt)
                    ShioriSyncBridge.notifyAppRevision()
                    AppHapticsManager.play(appContext, HapticPattern.CELEBRATE)
                    showToast(currentStrings().services.toastRestoreSuccessFmt.format(bundle.plans.size))
                } finally {
                    suppressAutoPush = false
                    suppressAutoBackup = false
                    _isCloudBackupBusy.value = false
                }
            }
        }
    }
}
