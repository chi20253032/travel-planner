package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.data.db.AppDatabase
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
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.repository.AppCopyFolder
import com.example.data.repository.RoomTripStore
import com.example.data.repository.TravelRepository
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.domain.SavedCopy
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripDay
import com.example.domain.TripStore
import com.example.service.LiveUpdatesManager
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.GoogleAuthUiState
import com.example.ui.state.TravelUiState
import com.example.ui.state.TripActions
import com.example.ui.state.TripDesk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The database, what is on screen and the parts every other part needs. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class PlannerBase(application: Application) : AndroidViewModel(application), TripActions {
    protected val appContext: Context get() = getApplication<Application>().applicationContext
    protected val db = AppDatabase.getDatabase(appContext)
    protected val repo = TravelRepository(db.travelDao())
    val settings = AppSettingsDataStore(appContext)
    protected val familySyncRepo = FirestoreFamilySyncRepository(appContext)

    protected val _selectedTravelId = MutableStateFlow(-1)
    protected val editMutex = Mutex()
    private val _toastEvent = MutableStateFlow<String?>(null)

    // Firebase Auth & Persistent Family Group Sync State
    protected val _googleAuthState = MutableStateFlow(
        GoogleAuthUiState(isAvailable = familySyncRepo.isAvailable())
    )
    protected val _activeFamilyGroup = MutableStateFlow<FamilyGroupDoc?>(null)
    override val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()
    private val coreStream = combine(
        settings.stateFlow,
        repo.allTravelPlans,
        repo.allMembers,
        repo.allUserAccounts,
        repo.allInvites,
        repo.allAgentMemories
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreDataBundle(
            prefs = arr[0] as AppPreferencesState,
            plans = arr[1] as List<TravelPlan>,
            members = arr[2] as List<Member>,
            accounts = arr[3] as List<UserAccount>,
            invites = arr[4] as List<GroupShareInvite>,
            memories = arr[5] as List<AiAgentMemory>
        )
    }

    private val activeIdStream = combine(settings.stateFlow, repo.allTravelPlans, _selectedTravelId) { prefs, plans, manualId ->
        when {
            manualId > 0 && plans.any { it.id == manualId } -> manualId
            prefs.activeTravelId > 0 && plans.any { it.id == prefs.activeTravelId } -> prefs.activeTravelId
            plans.isNotEmpty() -> plans.first().id
            else -> -1
        }
    }

    override val canUndoTimeline: StateFlow<Boolean> = combine(activeIdStream, ShioriSyncBridge.timelineHistoryRevision) { id, _ ->
        ShioriSyncBridge.canUndo(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    override val canRedoTimeline: StateFlow<Boolean> = combine(activeIdStream, ShioriSyncBridge.timelineHistoryRevision) { id, _ ->
        ShioriSyncBridge.canRedo(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val tripDetailA = activeIdStream.flatMapLatest { id ->
        if (id <= 0) flowOf(TripDetailsPartA())
        else combine(
            repo.getTimeline(id),
            repo.getChecklist(id),
            repo.getBudget(id),
            repo.getFoodPlans(id),
            repo.getStickyNotes(id),
            repo.getRoomAllocations(id)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            TripDetailsPartA(
                timeline = arr[0] as List<TimelineItem>,
                checklist = arr[1] as List<ChecklistItem>,
                budget = arr[2] as TravelBudget?,
                foodPlans = arr[3] as List<FoodPlan>,
                stickyNotes = arr[4] as List<StickyNote>,
                roomAllocations = arr[5] as List<RoomAllocation>
            )
        }
    }

    private val tripDetailB = activeIdStream.flatMapLatest { id ->
        if (id <= 0) flowOf(TripDetailsPartB())
        else combine(
            repo.getChatMessages(id),
            repo.getWishPlaces(id),
            repo.getStamps(id),
            repo.getExpenses(id),
            repo.getOnsenPlans(id),
            repo.getPhotos(id),
            repo.getTaxiBookings(id)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            TripDetailsPartB(
                chatMessages = arr[0] as List<GroupChatMessage>,
                wishPlaces = arr[1] as List<WishPlace>,
                stamps = arr[2] as List<TravelStamp>,
                expenses = arr[3] as List<ExpenseRecord>,
                onsenPlans = arr[4] as List<OnsenPlan>,
                photos = arr[5] as List<TravelPhoto>,
                taxiBookings = arr[6] as List<TaxiBooking>
            )
        }
    }

    override val uiState: StateFlow<TravelUiState> = combine(coreStream, activeIdStream, tripDetailA, tripDetailB) { core, activeId, partA, partB ->
        val activePlan = core.plans.find { it.id == activeId } ?: core.plans.firstOrNull()
        val activeAccount = core.accounts.find { it.id == core.prefs.selectedAccountId } ?: core.accounts.firstOrNull()
        val settlement = TravelRepository.calculateSettlement(partB.expenses, core.members)
        val lang = AppLanguage.fromCode(core.prefs.appLanguageCode)
        val health = TripAnalyticsEngine.analyze(
            activePlan = activePlan,
            timeline = partA.timeline,
            checklist = partA.checklist,
            foodPlans = partA.foodPlans,
            budget = partA.budget,
            expenses = partB.expenses,
            members = core.members,
            savedShioriCount = core.prefs.savedShioriEditions.size,
            language = lang
        )
        TravelUiState(
            prefs = core.prefs,
            plans = core.plans,
            activePlan = activePlan,
            members = core.members,
            accounts = core.accounts,
            activeAccount = activeAccount,
            invites = core.invites,
            timeline = partA.timeline,
            checklist = partA.checklist,
            budget = partA.budget,
            foodPlans = partA.foodPlans,
            stickyNotes = partA.stickyNotes,
            roomAllocations = partA.roomAllocations,
            chatMessages = partB.chatMessages,
            wishPlaces = partB.wishPlaces,
            stamps = partB.stamps,
            expenses = partB.expenses,
            onsenPlans = partB.onsenPlans,
            photos = partB.photos,
            taxiBookings = partB.taxiBookings,
            agentMemories = core.memories,
            settlementSummary = settlement,
            healthReport = health
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TravelUiState())

    protected fun resolveDefaultActorName(): String {
        val accName = uiState.value.activeAccount?.username?.trim().orEmpty()
        if (accName.isNotBlank()) return accName
        val firstAccName = uiState.value.accounts.firstOrNull()?.username?.trim().orEmpty()
        if (firstAccName.isNotBlank()) return firstAccName
        val googleName = _googleAuthState.value.displayName.trim()
        if (googleName.isNotBlank()) return googleName
        val memberName = uiState.value.members.firstOrNull()?.name?.trim().orEmpty()
        if (memberName.isNotBlank()) return memberName
        return currentStrings().services.defaultSelfAuthor
    }

    override fun consumeToast() {
        _toastEvent.value = null
    }

    override fun showToast(msg: String) {
        _toastEvent.value = msg
    }

    override val desk = object : TripDesk {
        override fun activeTripId(): Int? = resolveActiveTravelId()
        override fun actorName(): String = resolveDefaultActorName()

        override fun edit(travelId: Int, shared: Boolean, feel: String?, work: suspend TripStore.() -> Boolean) {
            if (shared) markPlanDirty(travelId)
            viewModelScope.launch {
                val changed = editMutex.withLock { db.withTransaction { RoomTripStore(repo.dao).work() } }
                if (changed) {
                    feel?.let { AppHapticsManager.play(appContext, HapticPattern.valueOf(it)) }
                    ShioriSyncBridge.notifyAppRevision()
                    if (shared) refreshLiveNotificationIfActive()
                }
                // Also when nothing changed: the mark that there is something to send has to go again.
                if (shared) scheduleCloudSync(travelId) else if (changed) scheduleFullCloudAutoBackup()
            }
        }

        override suspend fun <T> look(work: suspend TripStore.(List<TravelPlan>) -> T): T = db.withTransaction {
            RoomTripStore(repo.dao).work(repo.allTravelPlans.first())
        }

        override fun inBackground(work: suspend () -> Unit) {
            viewModelScope.launch(Dispatchers.IO) { work() }
        }

        override val copies = AppCopyFolder(java.io.File(appContext.filesDir, "trip_copies"))
        override val savedCopies = MutableStateFlow<List<SavedCopy>>(emptyList())
        override val deleted = MutableStateFlow<com.example.ui.state.DeletedRow?>(null)

        override suspend fun rememberForUndo(travelId: Int, timeline: List<TimelineItem>) =
            ShioriSyncBridge.pushUndoSnapshot(travelId, timeline)
        override suspend fun takeUndo(travelId: Int, timeline: List<TimelineItem>) = ShioriSyncBridge.popUndo(travelId, timeline)
        override suspend fun takeRedo(travelId: Int, timeline: List<TimelineItem>) = ShioriSyncBridge.popRedo(travelId, timeline)
    }

    protected fun resolveActiveTravelId(): Int? {
        return uiState.value.activePlan?.id ?: _selectedTravelId.value.takeIf { it > 0 }
    }

    protected suspend fun refreshLiveNotificationIfActive(
        forcePublish: Boolean = false,
        languageOverride: AppLanguage? = null
    ): Boolean {
        if (!forcePublish && !LiveUpdatesManager.isLiveUpdateActive.value) return false
        val plan = uiState.value.activePlan ?: return false
        val lang = languageOverride ?: currentLanguage()
        val s = currentStrings(lang)
        val checklist = repo.getChecklist(plan.id).first()
        val timeline = repo.getTimeline(plan.id).first()
        val totalChecklist = checklist.size.coerceAtLeast(1)
        val pct = if (checklist.isEmpty()) 0 else (checklist.count { it.isChecked } * 100) / totalChecklist
        val today = TripDay.current(plan, timeline)
        val firstEvent = if (today == null) timeline.firstOrNull() else TripDay.nextStop(timeline, today, TripDay.nowMinutes())
        val nextItem = firstEvent?.let { "${it.time} ${it.activity}".trim() } ?: s.services.liveWaitingTimeline
        val chipText = firstEvent?.time?.trim()?.takeIf { it.isNotEmpty() && it.length <= 6 } ?: "${pct}%"
        val milestones = if (timeline.size >= 2) {
            val step = 100 / (timeline.size + 1)
            (1..timeline.size.coerceAtMost(5)).map { idx -> (idx * step).coerceIn(5, 95) }
        } else {
            emptyList()
        }
        return LiveUpdatesManager.publishTripLiveUpdate(
            context = appContext,
            tripTitle = plan.title,
            nextActivity = nextItem,
            progressPercent = pct,
            shortChipText = chipText,
            milestonePositions = milestones,
            language = lang
        )
    }

    protected fun currentLanguage(): AppLanguage =
        AppLanguage.fromCode(uiState.value.prefs.appLanguageCode)

    protected fun currentStrings(lang: AppLanguage = currentLanguage()): AppStrings =
        AppLocalization.stringsFor(lang)

    /** Marks a trip as edited here, so that nothing that arrives overwrites it before it was sent. */
    protected abstract fun markPlanDirty(planId: Int)
    protected abstract fun scheduleCloudSync(editedPlanId: Int? = null)
    protected abstract fun scheduleFullCloudAutoBackup()
}

private data class CoreDataBundle(
    val prefs: AppPreferencesState,
    val plans: List<TravelPlan>,
    val members: List<Member>,
    val accounts: List<UserAccount>,
    val invites: List<GroupShareInvite>,
    val memories: List<AiAgentMemory>
)

private data class TripDetailsPartA(
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val budget: TravelBudget? = null,
    val foodPlans: List<FoodPlan> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList()
)

private data class TripDetailsPartB(
    val chatMessages: List<GroupChatMessage> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val onsenPlans: List<OnsenPlan> = emptyList(),
    val photos: List<TravelPhoto> = emptyList(),
    val taxiBookings: List<TaxiBooking> = emptyList()
)
