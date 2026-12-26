package com.example.ui.viewmodel

import com.example.data.prefs.UiStyle
import android.app.Application
import android.content.Context
import kotlinx.coroutines.Dispatchers
import android.net.Network
import android.net.ConnectivityManager
import android.content.Intent
import android.net.Uri
import androidx.room.withTransaction
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.DiagnosticEntry
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocaleSyncHelper
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.core.platform.PlatformAndroidBridge
import com.example.domain.TripDay
import com.example.domain.TripThreeWayMerge
import com.example.domain.GlobalSearchEngine
import com.example.domain.GlobalSearchHit
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripSnapshotBundle
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TripBlueprint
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
import kotlinx.serialization.json.Json
import com.example.service.PhotoTaken
import com.example.domain.TripDelay
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.UserAccount
import com.example.data.models.WishPlace
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.SavedShioriEdition
import com.example.data.catalog.TravelCatalogs
import com.example.data.repository.TravelRepository
import com.example.data.sync.FamilyChatMessageDoc
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FamilySyncStateDoc
import com.example.data.sync.FamilySyncTripPayload
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.data.sync.OperationType
import com.example.data.sync.StaleSyncException
import com.example.data.sync.handleFirestoreError
import com.example.data.sync.isTransientFirestoreError
import com.example.domain.SystemTripStatusUi
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.domain.TripModeEngine
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AiHistoryTurn
import com.example.service.AppNotificationHelper
import com.example.service.AppUpdateManager
import com.example.service.AppUpdateUiState
import com.example.service.AutoUpdateDecision
import com.example.service.CalendarIntegrationHelper
import com.example.service.CheckInStateCode
import com.example.service.CloudShareCodeManager
import com.example.service.CurrencyRates
import com.example.service.ExternalBrowserHelper
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupMemberUi
import com.example.service.FamilyGroupUi
import com.example.service.FamilyNotificationEventUi
import com.example.service.GeminiService
import com.example.service.GitHubReleaseInfo
import com.example.service.ObtainiumStatus
import com.example.service.GoogleAuthAndCredHelper
import com.example.service.LiveUpdatesManager
import com.example.service.LocationService
import com.example.service.OfficialTravelApisService
import com.example.service.OsmPoiResult
import com.example.core.uikit.UiActivity
import com.example.optimize.AppOptimizer
import com.example.optimize.OptimizeState
import com.example.optimize.RestartConditions
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.SharedTravelApisService
import com.example.service.ShioriPortableBundle
import com.example.service.ShioriServerService
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuDiagnosticsSnapshot
import com.example.service.ShizukuManager
import com.example.service.TripModeController
import com.example.service.TripModeTileService
import android.app.StatusBarManager
import com.example.receiver.MealPaceReceiver
import com.example.receiver.TripModeAutoReceiver
import com.example.service.SyncConflictDiffUi
import com.example.service.TaxiDispatchService
import com.example.service.TaxiProviderQuote
import com.example.service.UserLocationData
import com.example.service.WeatherForecastData
import com.example.service.WeatherService
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriTripSnapshot
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.AiChatBubble
import com.example.ui.state.GoogleAuthUiState
import com.example.ui.state.SyncConflictUi
import com.example.ui.state.TravelPlannerController
import com.example.ui.state.TravelUiState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class SyncConflict(
    val docId: String,
    val planSyncId: String,
    val planTitle: String,
    val updatedByName: String,
    val remoteVersion: Int,
    val payload: FamilySyncTripPayload,
    val isCurrentlyOpen: Boolean,
    val signature: String = "",
    val diff: SyncConflictDiffUi? = null
) {
    fun toUi(): SyncConflictUi = SyncConflictUi(
        docId = docId,
        planSyncId = planSyncId,
        planTitle = planTitle,
        updatedByName = updatedByName,
        remoteVersion = remoteVersion,
        isCurrentlyOpen = isCurrentlyOpen,
        signature = signature,
        diff = diff
    )
}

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

@OptIn(ExperimentalCoroutinesApi::class)
/** How far back an important family message still alerts when the app starts. */
private const val CHAT_CATCH_UP_MS = 30 * 60_000L

class TravelViewModel(application: Application) : AndroidViewModel(application), TravelPlannerController {

    private val appContext: Context get() = getApplication<Application>().applicationContext
    private val db = AppDatabase.getDatabase(appContext)
    private val repo = TravelRepository(db.travelDao())
    val settings = AppSettingsDataStore(appContext)
    private val familySyncRepo = FirestoreFamilySyncRepository(appContext)

    private val backupMoshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val fullBackupAdapter = backupMoshi.adapter(FullCloudBackupBundle::class.java)

    private val _selectedTravelId = MutableStateFlow(-1)
    private val _homeWeather = MutableStateFlow<WeatherForecastData?>(null)
    private val _destWeather = MutableStateFlow<WeatherForecastData?>(null)
    private val _isOffline = MutableStateFlow(false)
    private val _weatherError = MutableStateFlow<String?>(null)
    private val _userLocation = MutableStateFlow(UserLocationData())
    private val _currencyRates = MutableStateFlow<CurrencyRates?>(null)
    private val _nearbyPois = MutableStateFlow<List<OsmPoiResult>>(emptyList())
    private val _isLoadingApis = MutableStateFlow(false)

    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatBubble(
                isUser = false,
                text = AppLocalization.stringsFor(AppLanguage.SYSTEM).services.greetingAiChat,
                isLiveApi = GeminiService.hasValidApiKey()
            )
        )
    )
    private val _isAiThinking = MutableStateFlow(false)
    private val _aiStreamingText = MutableStateFlow("")
    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    private var lastAiPromptRequest: Pair<String, String?>? = null
    private val _isGeneratingAiShiori = MutableStateFlow(false)
    private val _pendingAiProposals = MutableStateFlow<List<AiActionProposal>>(emptyList())
    private val _familyNotificationFeed = MutableStateFlow<List<FamilyNotificationEventUi>>(emptyList())
    private val _unreadFamilyAlertCount = MutableStateFlow(0)
    private val lastCheckInAtByUid = mutableMapOf<String, Long>()
    private val seenImportantChatIds = mutableSetOf<String>()
    override val isGeneratingAiShiori: StateFlow<Boolean> = _isGeneratingAiShiori.asStateFlow()
    override val diagnosticsLog: StateFlow<List<DiagnosticEntry>> = AppDiagnosticsLog.entries

    private val timelineMutex = Mutex()
    private val syncApplyMutex = Mutex()
    private val syncPushMutex = Mutex()
    private val backupMutex = Mutex()
    private val _toastEvent = MutableStateFlow<String?>(null)

    // Firebase Auth & Persistent Family Group Sync State
    private val _googleAuthState = MutableStateFlow(
        GoogleAuthUiState(isAvailable = familySyncRepo.isAvailable())
    )
    private val _activeFamilyGroup = MutableStateFlow<FamilyGroupDoc?>(null)
    private val _myFamilyGroups = MutableStateFlow<List<FamilyGroupDoc>>(emptyList())
    private val _familyChatMessages = MutableStateFlow<List<FamilyChatMessageDoc>>(emptyList())
    private val _syncStatusLabel = MutableStateFlow(
        AppLocalization.stringsFor(AppLanguage.SYSTEM).services.syncLocalOnly
    )
    private val _isFamilySyncBusy = MutableStateFlow(false)
    private val _isCloudBackupBusy = MutableStateFlow(false)
    private val _pendingSyncConflicts = MutableStateFlow<List<SyncConflict>>(emptyList())
    private val _dirtyPlanSyncIds = MutableStateFlow<Set<String>>(emptySet())

    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var myGroupsJob: Job? = null
    private var activeGroupObserversJob: Job? = null
    private var autoPushJob: Job? = null
    private var pushRetryJob: Job? = null
    private var pushRetryAttempt: Int = 0
    private var autoBackupJob: Job? = null
    private var sharedDocMembersById: Map<String, List<String>> = emptyMap()
    private val sharedWithMembers = mutableSetOf<String>()
    private var chatLoadedOnce = false
    private val offlineStore get() = appContext.getSharedPreferences("offline_copies", android.content.Context.MODE_PRIVATE)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    internal var pushTransportForTest: (suspend (FamilySyncTripPayload, Int) -> Result<Int>)? = null
    private var suppressAutoPush = false
    private var suppressAutoBackup = false
    private val pendingPushPlanIds = LinkedHashSet<Int>()
    private val syncBaseWriter = Dispatchers.IO.limitedParallelism(1)
    private val lastSyncedPayloadBySyncId = mutableMapOf<String, String>()
    private val lastSyncedContentHashBySyncId = mutableMapOf<String, Int>()
    private val lastSyncedSemanticBySyncId = mutableMapOf<String, String>()
    private val lastKnownVersionBySyncId = mutableMapOf<String, Int>()
    private val lastObservedDocSigById = mutableMapOf<String, String>()
    private val recentLocalMutationTokens = LinkedHashSet<String>()
    private val recentLocalSemanticDigestsBySyncId = mutableMapOf<String, LinkedHashSet<String>>()
    private val latestEditSeqByPlanId = mutableMapOf<Int, Long>()
    private val latestEditSeqBySyncId = mutableMapOf<String, Long>()
    private val inFlightPushSyncIds = mutableSetOf<String>()
    private val editSeqGenerator = AtomicLong(1L)
    private val acknowledgedConflictSignatures = mutableSetOf<String>()
    private var lastUploadedFullBackupHash: Int = 0
    @Volatile
    private var testAuthOverride: Pair<String, String>? = null

    @Synchronized
    private fun rememberLocalMutationToken(token: String) {
        if (token.isBlank()) return
        recentLocalMutationTokens.add(token)
        while (recentLocalMutationTokens.size > 120) {
            val first = recentLocalMutationTokens.firstOrNull() ?: break
            recentLocalMutationTokens.remove(first)
        }
        ShioriSyncBridge.rememberLocalMutationToken(appContext, token)
    }

    @Synchronized
    private fun isKnownLocalMutationToken(token: String): Boolean =
        token.isNotBlank() && (
            recentLocalMutationTokens.contains(token) ||
                ShioriSyncBridge.isKnownLocalMutationToken(appContext, token)
            )

    @Synchronized
    private fun rememberLocalSemanticDigest(syncId: String, semanticDigest: String) {
        if (syncId.isBlank() || semanticDigest.isBlank()) return
        val set = recentLocalSemanticDigestsBySyncId.getOrPut(syncId) { LinkedHashSet() }
        set.remove(semanticDigest)
        set.add(semanticDigest)
        while (set.size > 16) {
            val first = set.firstOrNull() ?: break
            set.remove(first)
        }
        ShioriSyncBridge.rememberLocalSemanticDigest(appContext, syncId, semanticDigest)
    }

    @Synchronized
    private fun isKnownLocalSemanticDigest(syncId: String, semanticDigest: String): Boolean =
        syncId.isNotBlank() && semanticDigest.isNotBlank() && (
            recentLocalSemanticDigestsBySyncId[syncId]?.contains(semanticDigest) == true ||
                ShioriSyncBridge.isKnownLocalSemanticDigest(appContext, syncId, semanticDigest)
            )

    private fun versionStorageKey(groupCode: String, syncId: String): String =
        if (groupCode.isNotBlank()) "$groupCode:$syncId" else syncId

    @Synchronized
    private fun getKnownVersion(syncId: String, groupCode: String = ""): Int {
        if (syncId.isBlank()) return 0
        val key = versionStorageKey(groupCode, syncId)
        val mem = lastKnownVersionBySyncId[key] ?: 0
        val persisted = ShioriSyncBridge.getKnownSyncVersion(appContext, key)
        val best = maxOf(mem, persisted)
        if (best > mem) lastKnownVersionBySyncId[key] = best
        return best
    }

    @Synchronized
    private fun recordKnownVersion(syncId: String, version: Int, groupCode: String = "") {
        if (syncId.isBlank() || version <= 0) return
        val key = versionStorageKey(groupCode, syncId)
        val prev = getKnownVersion(syncId, groupCode)
        val best = maxOf(prev, version)
        lastKnownVersionBySyncId[key] = best
        ShioriSyncBridge.rememberKnownSyncVersion(appContext, key, best)
    }

    private fun isPlanPendingOrInFlight(planId: Int?, syncId: String?): Boolean = synchronized(pendingPushPlanIds) {
        val pendingById = planId != null && planId > 0 && pendingPushPlanIds.contains(planId)
        val inFlight = !syncId.isNullOrBlank() && inFlightPushSyncIds.contains(syncId)
        pendingById || inFlight
    }

    private fun setTripUnsynced(syncId: String, unsynced: Boolean) {
        _dirtyPlanSyncIds.value = if (unsynced) _dirtyPlanSyncIds.value + syncId else _dirtyPlanSyncIds.value - syncId
        ShioriSyncBridge.setTripUnsynced(appContext, observedGroupCode, syncId, unsynced)
    }

    /** Forgets what was synced with the previous group. Its unsent edits stay saved under that group. */
    private fun resetSyncStateForGroupChange() {
        lastKnownVersionBySyncId.clear()
        lastSyncedPayloadBySyncId.clear()
        lastSyncedContentHashBySyncId.clear()
        lastSyncedSemanticBySyncId.clear()
        synchronized(pendingPushPlanIds) { pendingPushPlanIds.clear() }
        _dirtyPlanSyncIds.value = emptySet()
        _pendingSyncConflicts.value = emptyList()
    }

    private fun rememberAcknowledgedConflict(sig: String) {
        if (sig.isBlank()) return
        acknowledgedConflictSignatures.add(sig)
        ShioriSyncBridge.addAcknowledgedConflictSignature(appContext, sig)
    }

    private fun isConflictAcknowledged(sig: String): Boolean =
        sig.isNotBlank() && (
            acknowledgedConflictSignatures.contains(sig) ||
                ShioriSyncBridge.isConflictSignatureAcknowledged(appContext, sig)
            )

    override val homeWeather: StateFlow<WeatherForecastData?> = _homeWeather.asStateFlow()
    override val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()
    override val destWeather: StateFlow<WeatherForecastData?> = _destWeather.asStateFlow()
    override val weatherError: StateFlow<String?> = _weatherError.asStateFlow()
    override val userLocation: StateFlow<UserLocationData> = _userLocation.asStateFlow()
    override val currencyRates: StateFlow<CurrencyRates?> = _currencyRates.asStateFlow()
    override val nearbyPois: StateFlow<List<OsmPoiResult>> = _nearbyPois.asStateFlow()
    override val isLoadingApis: StateFlow<Boolean> = _isLoadingApis.asStateFlow()
    override val aiMessages: StateFlow<List<AiChatBubble>> = _aiMessages.asStateFlow()
    override val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()
    override val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()
    override val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()
    override val pendingAiProposals: StateFlow<List<AiActionProposal>> = _pendingAiProposals.asStateFlow()
    override val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()
    override val liveNotificationEnabled: StateFlow<Boolean> = LiveUpdatesManager.isLiveUpdateActive
    override val liveUpdatePromoted: StateFlow<Boolean> = LiveUpdatesManager.isPromotedEligible
    override val canPostPromotedLiveUpdates: StateFlow<Boolean> = LiveUpdatesManager.canPostPromoted
    override val isShioriServerRunning: StateFlow<Boolean> = ShioriServerService.isServiceRunning
    override val shioriServerUrl: StateFlow<String> = ShioriServerService.serverUrl
    override val shizukuState: StateFlow<ShizukuConnectionState> = ShizukuManager.state
    override val shizukuDiagnostics: StateFlow<ShizukuDiagnosticsSnapshot?> = ShizukuManager.diagnostics
    override val systemTripStatus: StateFlow<SystemTripStatusUi?> = ShizukuManager.systemTripStatus
    override val isShizukuToolBusy: StateFlow<Boolean> = ShizukuManager.isToolBusy
    override val appUpdateState: StateFlow<AppUpdateUiState> = AppUpdateManager.updateState
    private val _quickDataUpdatePhase = MutableStateFlow<QuickDataUpdatePhase>(QuickDataUpdatePhase.Idle)
    override val quickDataUpdatePhase: StateFlow<QuickDataUpdatePhase> = _quickDataUpdatePhase.asStateFlow()
    private var isQuickDataUpdating = false
    private var dataUpdateLoop: kotlinx.coroutines.Job? = null
    override val obtainiumStatus: StateFlow<ObtainiumStatus> = AppUpdateManager.obtainiumStatus
    override val googleAuthState: StateFlow<GoogleAuthUiState> = _googleAuthState.asStateFlow()
    override val activeFamilyGroup: StateFlow<FamilyGroupUi?> = _activeFamilyGroup
        .map { doc ->
            doc?.let {
                FamilyGroupUi(
                    id = it.id,
                    inviteCode = it.inviteCode,
                    name = it.name,
                    members = FirestoreFamilySyncRepository.parseMembersMeta(it.membersJson).map { m ->
                        FamilyGroupMemberUi(
                            uid = m.uid,
                            name = m.name,
                            role = m.role,
                            avatar = m.avatar,
                            checkInState = m.checkInState,
                            checkInNote = m.checkInNote,
                            checkInArea = m.checkInArea,
                            checkInAtMs = m.checkInAtMs
                        )
                    }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    override val myFamilyGroups: StateFlow<List<FamilyGroupUi>> = _myFamilyGroups
        .map { list ->
            list.map { doc ->
                FamilyGroupUi(
                    id = doc.id,
                    inviteCode = doc.inviteCode,
                    name = doc.name,
                    members = FirestoreFamilySyncRepository.parseMembersMeta(doc.membersJson).map { m ->
                        FamilyGroupMemberUi(
                            uid = m.uid,
                            name = m.name,
                            role = m.role,
                            avatar = m.avatar,
                            checkInState = m.checkInState,
                            checkInNote = m.checkInNote,
                            checkInArea = m.checkInArea,
                            checkInAtMs = m.checkInAtMs
                        )
                    }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    override val familyChatMessages: StateFlow<List<FamilyChatEntryUi>> = _familyChatMessages
        .map { msgs ->
            msgs.map { m ->
                FamilyChatEntryUi(
                    id = m.id,
                    senderName = m.senderName,
                    text = m.text,
                    isImportant = m.isImportant
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    override val familyNotificationFeed: StateFlow<List<FamilyNotificationEventUi>> = _familyNotificationFeed.asStateFlow()
    override val unreadFamilyAlertCount: StateFlow<Int> = _unreadFamilyAlertCount.asStateFlow()
    override val syncStatusLabel: StateFlow<String> = _syncStatusLabel.asStateFlow()
    override val isFamilySyncBusy: StateFlow<Boolean> = _isFamilySyncBusy.asStateFlow()
    override val isCloudBackupBusy: StateFlow<Boolean> = _isCloudBackupBusy.asStateFlow()
    override val pendingSyncConflicts: StateFlow<List<SyncConflictUi>> = _pendingSyncConflicts
        .map { list -> list.map { it.toUi() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dirtyPlanSyncIds: StateFlow<Set<String>> = _dirtyPlanSyncIds.asStateFlow()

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

    init {
        initFirebaseObserversIfAvailable()
        observeTripAutoMode()
        observeWidget()
        observeTripReminders()
        observeNetworkForPendingPushes()
        viewModelScope.launch {
            settings.stateFlow.collect { prefs ->
                AppHapticsManager.syncEnabled(prefs.hapticsEnabled)
            }
        }
        viewModelScope.launch {
            ShioriSyncBridge.events.collect { event ->
                when (event) {
                    is ShioriSyncBridge.WebMutationEvent.PlanSelected -> {
                        if (event.planId > 0) {
                            _selectedTravelId.value = event.planId
                            refreshWeather()
                            refreshLiveNotificationIfActive()
                        }
                    }
                    is ShioriSyncBridge.WebMutationEvent.TripChanged -> {
                        scheduleCloudSync(event.planId.takeIf { it > 0 })
                        refreshLiveNotificationIfActive()
                    }
                    is ShioriSyncBridge.WebMutationEvent.GlobalChanged -> {
                        scheduleFullCloudAutoBackup()
                    }
                }
            }
        }
        viewModelScope.launch {
            val defaultId = repo.ensureSeededDefaults()
            val savedPrefs = settings.stateFlow.first()
            val initLang = AppLanguage.fromCode(savedPrefs.appLanguageCode)
            val initStrings = AppLocalization.stringsFor(initLang)
            if (_aiMessages.value.size == 1 && !_aiMessages.value.first().isUser) {
                _aiMessages.value = listOf(
                    AiChatBubble(
                        isUser = false,
                        text = initStrings.services.greetingAiChat,
                        isLiveApi = GeminiService.hasValidApiKey()
                    )
                )
            }
            if (!_googleAuthState.value.isSignedIn) {
                _syncStatusLabel.value = if (familySyncRepo.isAvailable()) {
                    initStrings.services.syncSignInHint
                } else {
                    initStrings.services.syncLocalOnly
                }
            }
            ShizukuManager.initialize(appContext, initLang)
            AppUpdateManager.syncLockState(appContext, initLang)
            val obtainium = AppUpdateManager.detectObtainium(appContext)
            if (AppUpdateManager.evaluateAutoUpdatePolicy(
                    obtainiumInstalled = obtainium.isInstalled,
                    autoCheckPref = savedPrefs.shizukuAutoCheckUpdates,
                    forceManual = false
                ) == AutoUpdateDecision.RUN_AUTO_CHECK
            ) {
                viewModelScope.launch {
                    AppUpdateManager.maybeAutoCheckForUpdates(appContext, initLang)
                }
            }

            val latestPlans = repo.allTravelPlans.first()
            val currentSelected = _selectedTravelId.value
            val resolvedId = when {
                currentSelected > 0 -> currentSelected
                savedPrefs.activeTravelId > 0 && latestPlans.any { it.id == savedPrefs.activeTravelId } -> savedPrefs.activeTravelId
                else -> defaultId
            }
            if (_selectedTravelId.value <= 0) {
                _selectedTravelId.value = resolvedId
                settings.setActiveTravelId(resolvedId)
            }
            settings.setShioriConfig(
                savedPrefs.shioriTemplateId,
                savedPrefs.shioriThemeColor,
                savedPrefs.shioriCustomTitle,
                savedPrefs.shioriStickersCsv
            )
            refreshLocation(initLang)
            refreshWeather(initLang)
        }
        LiveUpdatesManager.refreshPromotedPermissionState(appContext)
        viewModelScope.launch {
            ShizukuManager.state.collect { state ->
                val lang = currentLanguage()
                AppUpdateManager.syncLockState(appContext, lang)
                if (state is ShizukuConnectionState.Connected) {
                    val savedPrefs = settings.stateFlow.first()
                    val resolvedLang = AppLanguage.fromCode(savedPrefs.appLanguageCode)
                    if (ShizukuManager.diagnostics.value == null) {
                        ShizukuManager.fetchPrivilegedDiagnostics(appContext, resolvedLang)
                    }
                    val obt = AppUpdateManager.detectObtainium(appContext)
                    if (savedPrefs.shizukuAutoCheckUpdates && !obt.isInstalled) {
                        AppUpdateManager.maybeAutoCheckForUpdates(appContext, resolvedLang)
                    }
                }
            }
        }
        viewModelScope.launch {
            LiveUpdatesManager.canPostPromoted.collect { canPromote ->
                if (canPromote && LiveUpdatesManager.isLiveUpdateActive.value && !LiveUpdatesManager.isPromotedEligible.value) {
                    refreshLiveNotificationIfActive(forcePublish = true)
                }
            }
        }
        viewModelScope.launch {
            uiState
                .map { s ->
                    Triple(
                        s.activePlan?.id to s.activePlan?.title,
                        s.checklist.count { it.isChecked } to s.checklist.size,
                        s.timeline.map { "${it.day}:${it.time}:${it.activity}" }
                    )
                }
                .distinctUntilChanged()
                .collect {
                    if (LiveUpdatesManager.isLiveUpdateActive.value) {
                        refreshLiveNotificationIfActive()
                    }
                }
        }
    }

    private var savedGroupJob: Job? = null

    private fun initFirebaseObserversIfAvailable() {
        if (!GoogleAuthAndCredHelper.isFirebaseAvailable(appContext)) return
        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull() ?: return

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            updateAuthSnapshot(firebaseAuth.currentUser)
        }
        authStateListener = listener
        auth.addAuthStateListener(listener)
        updateAuthSnapshot(auth.currentUser)

        savedGroupJob = viewModelScope.launch {
            settings.stateFlow.collect { prefs ->
                val uid = _googleAuthState.value.uid
                val code = prefs.activeFamilyGroupCode
                if (uid.isNotBlank() && FirestoreFamilySyncRepository.isValidFamCode(code)) {
                    ensureGroupObservers(code)
                } else if (uid.isBlank() || code.isBlank()) {
                    stopGroupObservers()
                }
            }
        }
    }

    private fun updateAuthSnapshot(user: FirebaseUser?) {
        val current = _googleAuthState.value
        val override = testAuthOverride
        if (user == null && override != null) {
            _googleAuthState.value = current.copy(
                isAvailable = familySyncRepo.isAvailable(),
                isSignedIn = override.first.isNotBlank(),
                uid = override.first,
                displayName = override.second,
                isBusy = false
            )
            return
        }
        val signedIn = user != null
        _googleAuthState.value = current.copy(
            isAvailable = familySyncRepo.isAvailable(),
            isSignedIn = signedIn,
            uid = user?.uid.orEmpty(),
            displayName = user?.displayName.orEmpty(),
            email = user?.email.orEmpty(),
            isBusy = false
        )
        if (user != null) {
            startMyGroupsObserver()
            val activeCode = uiState.value.prefs.activeFamilyGroupCode
            val s = currentStrings()
            if (FirestoreFamilySyncRepository.isValidFamCode(activeCode)) {
                ensureGroupObservers(activeCode)
            } else {
                _syncStatusLabel.value = s.services.syncSignedInNoGroup
            }
            viewModelScope.launch {
                val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = user.displayName ?: acc?.username ?: s.services.defaultRoleFamily,
                        avatarEmoji = acc?.avatarEmoji ?: "avatar_fox",
                        activeFamilyGroupCode = activeCode,
                        familyRole = acc?.familyRole ?: "代表",
                        preferences = acc?.preferences ?: "",
                        themeColorHex = acc?.themeColorHex ?: "#FF6F91",
                        language = currentLanguage()
                    )
                }
                if (uiState.value.prefs.fullCloudAutoSaveEnabled) {
                    scheduleFullCloudAutoBackup()
                }
            }
        } else {
            myGroupsJob?.cancel()
            myGroupsJob = null
            _myFamilyGroups.value = emptyList()
            stopGroupObservers()
            val s = currentStrings()
            _syncStatusLabel.value = if (familySyncRepo.isAvailable()) s.services.syncSignInHint else s.services.syncLocalOnly
        }
    }

    private fun startMyGroupsObserver() {
        myGroupsJob?.cancel()
        myGroupsJob = viewModelScope.launch {
            familySyncRepo.observeMyFamilyGroups()
                .catch { /* logged inside repository or ignored cleanly on signout */ }
                .collect { groups ->
                    _myFamilyGroups.value = groups
                    val currentCode = uiState.value.prefs.activeFamilyGroupCode
                    if (currentCode.isBlank() && groups.isNotEmpty()) {
                        val firstCode = groups.first().inviteCode
                        if (FirestoreFamilySyncRepository.isValidFamCode(firstCode)) {
                            settings.setActiveFamilyGroupCode(firstCode)
                        }
                    }
                }
        }
    }

    private var observedGroupCode: String = ""

    private fun pushFamilyNotificationEvent(
        title: String,
        body: String,
        category: String = "SYNC",
        isAlert: Boolean = false
    ) {
        val evt = FamilyNotificationEventUi(
            id = UUID.randomUUID().toString().take(12),
            title = title,
            body = body,
            category = category,
            isAlert = isAlert,
            timestampMs = System.currentTimeMillis()
        )
        _familyNotificationFeed.value = (listOf(evt) + _familyNotificationFeed.value).take(30)
        _unreadFamilyAlertCount.value = (_unreadFamilyAlertCount.value + 1).coerceAtMost(99)
        if (isAlert) {
            AppNotificationHelper.showCareAlert(appContext, title, body, currentLanguage())
        }
    }

    private fun ensureGroupObservers(groupCode: String) {
        if (observedGroupCode == groupCode && activeGroupObserversJob?.isActive == true) return
        observedGroupCode = groupCode
        activeGroupObserversJob?.cancel()
        lastObservedDocSigById.clear()
        sharedDocMembersById = emptyMap()
        chatLoadedOnce = false
        _dirtyPlanSyncIds.value += ShioriSyncBridge.getUnsyncedTrips(appContext, groupCode)
        _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
        activeGroupObserversJob = viewModelScope.launch {
            launch {
                familySyncRepo.observeFamilyGroup(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
                            delay(minOf(30_000L, 1_500L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.GET, "familyGroups/$groupCode")
                            false
                        }
                    }
                    .catch { _syncStatusLabel.value = currentStrings().services.syncLoadGroupError }
                    .collect { group ->
                        val wasDisconnected = _activeFamilyGroup.value == null
                        _activeFamilyGroup.value = group
                        if (group != null) {
                            _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.format(group.inviteCode)
                            if (wasDisconnected) {
                                pushUnsyncedTrips(group)
                            }
                            shareTripsWithNewMembers(group)
                            val myUid = _googleAuthState.value.uid
                            val lang = currentLanguage()
                            FirestoreFamilySyncRepository.parseMembersMeta(group.membersJson).forEach { m ->
                                if (m.checkInAtMs > 0L) {
                                    val prevTs = lastCheckInAtByUid[m.uid]
                                    if (prevTs == null) {
                                        lastCheckInAtByUid[m.uid] = m.checkInAtMs
                                    } else if (m.checkInAtMs > prevTs && m.uid != myUid) {
                                        lastCheckInAtByUid[m.uid] = m.checkInAtMs
                                        val codeEnum = runCatching { CheckInStateCode.valueOf(m.checkInState) }
                                            .getOrDefault(CheckInStateCode.SAFE)
                                        val statusLabel = V70Translations.checkInLabel(codeEnum, lang)
                                        val detail = listOf(statusLabel, m.checkInArea, m.checkInNote)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                        val urgent = codeEnum == CheckInStateCode.NEED_HELP || codeEnum == CheckInStateCode.ARRIVED
                                        pushFamilyNotificationEvent(
                                            title = "${m.name}: $statusLabel",
                                            body = detail,
                                            category = if (codeEnum == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                                            isAlert = urgent
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
            launch {
                familySyncRepo.observeAllSharedTripStates(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
                            delay(minOf(30_000L, 1_500L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.LIST, "familyGroups/$groupCode/syncState")
                            false
                        }
                    }
                    .catch { _syncStatusLabel.value = currentStrings().services.syncShioriError }
                    .collect { syncDocs ->
                        sharedDocMembersById = syncDocs.associate { it.id to it.memberUids }
                        _activeFamilyGroup.value?.takeIf { it.inviteCode == groupCode }?.let { shareTripsWithNewMembers(it) }
                        // Fast-skip unchanged server-acked documents BEFORE JSON decode, SHA-256, or Room reads
                        val changedDocs = syncDocs.filter { doc ->
                            if (doc.hasPendingWrites) return@filter false
                            val sig = "${doc.version}:${doc.payloadJson.length}:${doc.payloadJson.hashCode()}"
                            if (lastObservedDocSigById[doc.id] == sig) false
                            else true
                        }
                        if (changedDocs.isEmpty()) return@collect
                        changedDocs.forEach { syncDoc ->
                            val sig = "${syncDoc.version}:${syncDoc.payloadJson.length}:${syncDoc.payloadJson.hashCode()}"
                            applyRemoteTripSnapshotIfNew(syncDoc)
                            lastObservedDocSigById[syncDoc.id] = sig
                        }
                    }
            }
            launch {
                familySyncRepo.observeFamilyChat(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            delay(minOf(30_000L, 2_000L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.LIST, "familyGroups/$groupCode/chatMessages")
                            false
                        }
                    }
                    .catch { }
                    .collect { msgs ->
                        _familyChatMessages.value = msgs
                        val myUid = _googleAuthState.value.uid
                        // On the first load only recent messages alert, so old ones do not ring at every app start.
                        val alertAfterMs = if (chatLoadedOnce) 0L else System.currentTimeMillis() - CHAT_CATCH_UP_MS
                        chatLoadedOnce = true
                        msgs.filter { it.isImportant && it.id.isNotBlank() && it.senderUid != myUid }.forEach { m ->
                            val sentAtMs = m.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                            if (seenImportantChatIds.add(m.id) && sentAtMs >= alertAfterMs) {
                                pushFamilyNotificationEvent(
                                    title = m.senderName,
                                    body = m.text,
                                    category = "CHAT",
                                    isAlert = true
                                )
                            }
                        }
                    }
            }
        }
    }

    private suspend fun pushUnsyncedTrips(group: FamilyGroupDoc) {
        val unsynced = _dirtyPlanSyncIds.value
        if (unsynced.isNotEmpty()) {
            val ids = repo.allTravelPlans.first().filter { it.syncId in unsynced }.map { it.id }
            synchronized(pendingPushPlanIds) { pendingPushPlanIds.addAll(ids) }
        }
        flushPendingPushesIfAny(group)
    }

    private fun shareTripsWithNewMembers(group: FamilyGroupDoc) {
        val members = group.memberUids.toSet()
        sharedDocMembersById.forEach { (docId, sharedWith) ->
            val key = "${group.inviteCode}/$docId/${members.sorted()}"
            if (sharedWith.containsAll(members)) {
                // Done, but a push that was under way when someone joined can still bring the old list back.
                sharedWithMembers.remove(key)
                return@forEach
            }
            if (!sharedWithMembers.add(key)) return@forEach
            viewModelScope.launch { familySyncRepo.shareTripWithMembers(group.inviteCode, docId, group.memberUids) }
        }
    }

    private fun flushPendingPushesIfAny(group: FamilyGroupDoc) {
        val idsToFlush = synchronized(pendingPushPlanIds) {
            if (pendingPushPlanIds.isEmpty()) emptyList()
            else {
                val copy = pendingPushPlanIds.toList()
                pendingPushPlanIds.clear()
                copy
            }
        }
        if (idsToFlush.isEmpty()) return
        viewModelScope.launch {
            idsToFlush.forEach { pid ->
                pushPlanByIdToCloudInternal(group, pid, notifyOnSuccess = false)
            }
        }
    }

    private fun stopGroupObservers() {
        observedGroupCode = ""
        activeGroupObserversJob?.cancel()
        activeGroupObserversJob = null
        pushRetryJob?.cancel()
        pushRetryJob = null
        pushRetryAttempt = 0
        lastObservedDocSigById.clear()
        _activeFamilyGroup.value = null
        _familyChatMessages.value = emptyList()
        _pendingSyncConflicts.value = emptyList()
    }

    private fun markPlanDirty(planId: Int, seq: Long = editSeqGenerator.getAndIncrement()) {
        if (planId <= 0) return
        val immediatePlan = uiState.value.plans.find { it.id == planId }
            ?: uiState.value.activePlan?.takeIf { it.id == planId }
        synchronized(pendingPushPlanIds) {
            pendingPushPlanIds.add(planId)
            latestEditSeqByPlanId[planId] = maxOf(latestEditSeqByPlanId[planId] ?: 0L, seq)
            if (immediatePlan != null && immediatePlan.syncId.isNotBlank()) {
                latestEditSeqBySyncId[immediatePlan.syncId] = maxOf(latestEditSeqBySyncId[immediatePlan.syncId] ?: 0L, seq)
            }
        }
        if (immediatePlan != null && immediatePlan.syncId.isNotBlank()) {
            setTripUnsynced(immediatePlan.syncId, true)
        }
        viewModelScope.launch {
            val plan = repo.allTravelPlans.first().find { it.id == planId } ?: return@launch
            if (plan.syncId.isNotBlank()) {
                val shouldMarkDirty = synchronized(pendingPushPlanIds) {
                    latestEditSeqByPlanId[planId] = maxOf(latestEditSeqByPlanId[planId] ?: 0L, seq)
                    val latestSyncSeq = latestEditSeqBySyncId[plan.syncId] ?: 0L
                    latestEditSeqBySyncId[plan.syncId] = maxOf(latestSyncSeq, seq)
                    planId in pendingPushPlanIds && latestSyncSeq <= seq
                }
                if (shouldMarkDirty) {
                    setTripUnsynced(plan.syncId, true)
                }
            }
        }
    }

    private fun syncBaseFile(groupCode: String, syncId: String) = java.io.File(
        java.io.File(appContext.filesDir, "sync_base"),
        "${groupCode}_$syncId".replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"
    )

    /** What the cloud holds, kept across restarts so that edits made offline can still be combined with others'. */
    private fun rememberSyncedBaseline(syncId: String, payloadJson: String, semantic: String, groupCode: String) {
        viewModelScope.launch(syncBaseWriter) {
            runCatching {
                val file = syncBaseFile(groupCode, syncId)
                file.parentFile?.mkdirs()
                val temp = java.io.File(file.path + ".tmp")
                temp.writeText(payloadJson)
                temp.renameTo(file)
            }
        }
        lastSyncedPayloadBySyncId[syncId] = payloadJson
        lastSyncedContentHashBySyncId[syncId] = semantic.hashCode()
        lastSyncedSemanticBySyncId[syncId] = semantic
    }

    /** The user chose to keep the local trip, so the next push may replace this remote version. */
    private fun acceptLocalOver(conflict: SyncConflict) {
        recordKnownVersion(conflict.planSyncId, conflict.remoteVersion, _activeFamilyGroup.value?.inviteCode ?: observedGroupCode)
        rememberSyncedBaseline(
            conflict.planSyncId,
            FirestoreFamilySyncRepository.encodeSyncPayload(conflict.payload),
            semanticDigestOf(conflict.payload),
            _activeFamilyGroup.value?.inviteCode ?: observedGroupCode
        )
    }

    private fun buildConflictSignature(remoteSyncId: String, version: Int, semanticDigest: String): String =
        "$remoteSyncId:$version:$semanticDigest"

    private fun canonicalPlanSection(p: TravelPlan): String = buildString {
        append(p.title.trim()).append('|')
        append(p.destinations.trim()).append('|')
        append(p.year.trim()).append('|')
        append(p.days.trim()).append('|')
        append(p.transport.trim()).append('|')
        append(p.accommodation.trim()).append('|')
        append(p.reservationStatus.trim()).append('|')
        append(p.memo.trim()).append('|')
        append(p.startDateString.trim()).append('|')
        append(p.routeJson.trim()).append('|')
        append(p.homeLocation.trim())
    }

    private fun canonicalTimelineSection(list: List<TimelineItem>): List<String> =
        TripAnalyticsEngine.sortTimelineForDisplay(list).map {
            "${it.day}|${it.time.trim()}|${it.activity.trim()}|${it.note.trim()}|${it.transitNote.trim()}|${it.isDone}"
        }

    private fun canonicalChecklistSection(list: List<ChecklistItem>): List<String> =
        list.map { "${it.name.trim()}|${it.isChecked}" }.sorted()

    private fun canonicalFoodSection(list: List<FoodPlan>): List<String> =
        list.map {
            "${it.day}|${it.mealType.trim()}|${it.restaurantName.trim()}|${it.time.trim()}|${it.note.trim()}|${it.isReserved}|${it.cost}|${it.addressOrLink.trim()}|${it.rating}"
        }.sorted()

    private fun canonicalWishSection(list: List<WishPlace>): List<String> =
        list.map {
            "${it.name.trim()}|${it.category.trim()}|${it.area.trim()}|${it.note.trim()}|${it.isVisited}|${it.priority}|${it.webUrl.trim()}|${it.mapUrl.trim()}|${it.estimatedCost}"
        }.sorted()

    private fun canonicalStickySection(list: List<StickyNote>): List<String> =
        list.map {
            "${it.author.trim()}|${it.content.trim()}|${it.colorHex.trim()}|${it.stickerEmoji.trim()}"
        }.sorted()

    private fun canonicalRoomSection(list: List<RoomAllocation>): List<String> =
        list.map {
            "${it.roomNumber.trim()}|${it.roomName.trim()}|${it.members.trim()}|${it.note.trim()}"
        }.sorted()

    private fun canonicalExpenseSection(list: List<ExpenseRecord>): List<String> =
        list.map {
            "${it.title.trim()}|${it.amount}|${it.paidByMember.trim()}|${it.category.trim()}|${it.date.trim()}|${it.splitForMembers.trim()}"
        }.sorted()

    private fun canonicalBudgetSection(b: TravelBudget?): String =
        "${b?.transportCost ?: 0L}|${b?.accommodationCost ?: 0L}|${b?.foodCost ?: 0L}|${b?.souvenirCost ?: 0L}|${b?.otherCost ?: 0L}"

    private fun semanticDigestOf(payload: FamilySyncTripPayload): String {
        val canonical = buildString {
            append(canonicalPlanSection(payload.plan)).append('\n')
            canonicalTimelineSection(payload.timeline).forEach { append("TL:").append(it).append('\n') }
            canonicalChecklistSection(payload.checklist).forEach { append("CL:").append(it).append('\n') }
            canonicalFoodSection(payload.foodPlans).forEach { append("FD:").append(it).append('\n') }
            canonicalWishSection(payload.wishPlaces).forEach { append("WS:").append(it).append('\n') }
            canonicalStickySection(payload.stickyNotes).forEach { append("SN:").append(it).append('\n') }
            canonicalRoomSection(payload.roomAllocations).forEach { append("RM:").append(it).append('\n') }
            canonicalExpenseSection(payload.expenses).forEach { append("EX:").append(it).append('\n') }
            append("BG:${canonicalBudgetSection(payload.budget)}\n")
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun FamilySyncTripPayload.toBundle() = TripSnapshotBundle(
        plan = plan,
        timeline = timeline,
        checklist = checklist,
        foodPlans = foodPlans,
        wishPlaces = wishPlaces,
        stickyNotes = stickyNotes,
        roomAllocations = roomAllocations,
        expenses = expenses,
        budget = budget
    )

    /** Combines the edits of both sides, or returns null when someone has to choose. */
    private fun mergeWithRemote(
        base: FamilySyncTripPayload,
        local: FamilySyncTripPayload,
        remote: FamilySyncTripPayload,
        sameUser: Boolean
    ): FamilySyncTripPayload? =
        TripThreeWayMerge.merge(base.toBundle(), local.toBundle(), remote.toBundle(), preferLocal = sameUser)?.let {
            remote.copy(
                plan = it.plan,
                timeline = it.timeline,
                checklist = it.checklist,
                foodPlans = it.foodPlans,
                wishPlaces = it.wishPlaces,
                stickyNotes = it.stickyNotes,
                roomAllocations = it.roomAllocations,
                expenses = it.expenses,
                budget = it.budget
            )
        }

    internal fun setAuthStateForTest(uid: String, displayName: String = "Test User") {
        testAuthOverride = if (uid.isBlank()) null else uid to displayName
        _googleAuthState.value = _googleAuthState.value.copy(
            isSignedIn = uid.isNotBlank(),
            uid = uid,
            displayName = displayName
        )
    }

    internal suspend fun handleIncomingRemoteSyncDoc(syncDoc: FamilySyncStateDoc) {
        applyRemoteTripSnapshotIfNew(syncDoc)
    }

    private suspend fun applyRemoteTripSnapshotIfNew(
        syncDoc: FamilySyncStateDoc,
        askAgain: Boolean = false
    ) {
        val currentUid = _googleAuthState.value.uid
            .ifBlank { familySyncRepo.currentUserUid().orEmpty() }
            .ifBlank { testAuthOverride?.first.orEmpty() }
        val localDeviceId = ShioriSyncBridge.getOrCreateDeviceId(appContext)
        val payload = withContext(Dispatchers.Default) {
            FirestoreFamilySyncRepository.decodeSyncPayload(syncDoc.payloadJson)
        } ?: return
        val remoteSyncId = payload.plan.syncId.ifBlank { syncDoc.id.removePrefix("plan_") }

        // Local optimistic Firestore write echo before server ack must never trigger a remote notification or conflict
        if (syncDoc.hasPendingWrites) {
            return
        }

        val knownVer = getKnownVersion(remoteSyncId, syncDoc.groupCode)
        val knownJson = lastSyncedPayloadBySyncId[remoteSyncId]
        val remoteSemantic = withContext(Dispatchers.Default) { semanticDigestOf(payload) }
        val contentHash = remoteSemantic.hashCode()
        val knownHash = lastSyncedContentHashBySyncId[remoteSyncId]
        val knownSemantic = lastSyncedSemanticBySyncId[remoteSyncId]

        val isSameUid = currentUid.isNotBlank() &&
            syncDoc.updatedByUid.isNotBlank() &&
            syncDoc.updatedByUid == currentUid

        val existingPlans = repo.allTravelPlans.first()
        val exactSyncMatch = existingPlans.find { it.syncId.isNotBlank() && it.syncId == remoteSyncId }
        val fallbackMatch = if (exactSyncMatch == null) {
            existingPlans.find {
                it.title == payload.plan.title && it.startDateString == payload.plan.startDateString
            }
        } else null

        // Do not let an orphaned legacy Firestore doc (different syncId with same title/date) override or conflict with an already-synced local plan
        if (fallbackMatch != null && fallbackMatch.syncId.isNotBlank() && fallbackMatch.syncId != remoteSyncId) {
            val localAlreadyTrackedSeparately = getKnownVersion(fallbackMatch.syncId, syncDoc.groupCode) > 0 ||
                lastSyncedSemanticBySyncId.containsKey(fallbackMatch.syncId) ||
                _dirtyPlanSyncIds.value.contains(fallbackMatch.syncId) ||
                isPlanPendingOrInFlight(fallbackMatch.id, fallbackMatch.syncId)
            if (localAlreadyTrackedSeparately) {
                return
            }
        }
        val matchPlan = exactSyncMatch ?: fallbackMatch

        val localSemantic = if (matchPlan != null) semanticDigestOf(buildPayloadForPlan(matchPlan)) else null
        val isPendingOrInFlight = isPlanPendingOrInFlight(matchPlan?.id, matchPlan?.syncId ?: remoteSyncId)
        val isDirty = _dirtyPlanSyncIds.value.contains(remoteSyncId) ||
            (matchPlan != null && _dirtyPlanSyncIds.value.contains(matchPlan.syncId))

        val isOwnDeviceEcho =
            (payload.clientDeviceId.isNotBlank() && payload.clientDeviceId == localDeviceId) ||
                isKnownLocalMutationToken(payload.mutationToken) ||
                isKnownLocalSemanticDigest(remoteSyncId, remoteSemantic)

        if (isOwnDeviceEcho) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            if (!isPendingOrInFlight && (localSemantic == null || localSemantic == remoteSemantic)) {
                rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode)
                setTripUnsynced(remoteSyncId, false)
            }
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.format(syncDoc.groupCode)
            return
        }

        // Never regress onto a strictly older Firestore version
        if (knownVer > 0 && syncDoc.version < knownVer) {
            return
        }

        if (syncDoc.version <= knownVer &&
            (syncDoc.payloadJson == knownJson || remoteSemantic == knownSemantic || contentHash == knownHash)
        ) {
            return
        }

        if (isSameUid && syncDoc.version <= knownVer && (isDirty || isPendingOrInFlight)) {
            return
        }

        // Semantic DB guard: if the local Room DB ALREADY has identical semantic content, this snapshot is a harmless self/duplicate echo!
        if (matchPlan != null && localSemantic == remoteSemantic) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            if (!isPendingOrInFlight) {
                rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode)
                setTripUnsynced(remoteSyncId, false)
            }
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.format(syncDoc.groupCode)
            return
        }

        // The cloud still holds the version these unsent edits were built on, so there is nothing to merge.
        if (syncDoc.version <= knownVer && (isDirty || isPendingOrInFlight)) {
            rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode)
            return
        }

        val currentOpenId = _selectedTravelId.value.takeIf { it > 0 } ?: uiState.value.activePlan?.id ?: -1
        val isCurrentlyOpen = matchPlan != null && matchPlan.id == currentOpenId
        val isLocallyDirty = isDirty || isPendingOrInFlight
        val s = currentStrings()

        val mergedWithLocal = if (isLocallyDirty && matchPlan != null) {
            (knownJson ?: withContext(Dispatchers.IO) { syncBaseFile(syncDoc.groupCode, remoteSyncId).takeIf { it.isFile }?.readText() })
                ?.let { base ->
                    val localPayload = buildPayloadForPlan(matchPlan)
                    withContext(Dispatchers.Default) {
                        FirestoreFamilySyncRepository.decodeSyncPayload(base)
                            ?.let { mergeWithRemote(base = it, local = localPayload, remote = payload, sameUser = isSameUid) }
                    }
                }
        } else null
        if (mergedWithLocal != null && matchPlan != null) {
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            val hasLocalDelta = withContext(Dispatchers.Default) { semanticDigestOf(mergedWithLocal) } != remoteSemantic
            val applied = applyPayloadToDatabase(
                payload = mergedWithLocal,
                existingMatch = matchPlan,
                syncIdKey = remoteSyncId,
                version = syncDoc.version,
                rawJson = syncDoc.payloadJson,
                switchSelectionIfNone = (currentOpenId <= 0),
                statusMessage = s.services.syncRealtimeActiveFmt.format(syncDoc.groupCode),
                groupCode = syncDoc.groupCode,
                preserveLocalDirty = hasLocalDelta,
                syncedSemantic = remoteSemantic,
                expectedLocal = localSemantic
            )
            if (!applied) return applyRemoteTripSnapshotIfNew(syncDoc, askAgain)
            if (hasLocalDelta) scheduleCloudSync(matchPlan.id)
            return
        }

        // Own Google account edits from another install/device or pre-push server state MUST NEVER trigger an external-person conflict toast.
        if (isSameUid) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            if (isLocallyDirty) {
                // Keep unpushed local changes protected; bumped knownVer guarantees our upcoming push supersedes cloud.
                return
            }
            if (syncDoc.version <= knownVer && isCurrentlyOpen) {
                return
            }
            val applied = applyPayloadToDatabase(
                payload = payload,
                existingMatch = matchPlan,
                syncIdKey = remoteSyncId,
                version = syncDoc.version,
                rawJson = syncDoc.payloadJson,
                switchSelectionIfNone = (currentOpenId <= 0),
                statusMessage = s.services.syncCompleteFmt.format(syncDoc.groupCode),
                groupCode = syncDoc.groupCode,
                expectedLocal = localSemantic
            )
            if (!applied) return applyRemoteTripSnapshotIfNew(syncDoc, askAgain)
            return
        }

        // External actor: only raise confirmation when local unpushed edits ACTUALLY conflict with incoming remote changes.
        val isDifferentUid = syncDoc.updatedByUid.isNotBlank() &&
            (currentUid.isBlank() || syncDoc.updatedByUid != currentUid)

        if (isDifferentUid && isLocallyDirty) {
            val sig = buildConflictSignature(remoteSyncId, syncDoc.version, remoteSemantic)
            if (_pendingSyncConflicts.value.any { it.signature == sig }) return
            // "Decide later" hides the question until the next local edit would overwrite the remote one.
            if (!askAgain && isConflictAcknowledged(sig)) return

            val localSnap = if (matchPlan != null) {
                val lp = buildPayloadForPlan(matchPlan)
                TripSnapshotBundle(
                    plan = lp.plan,
                    timeline = lp.timeline,
                    checklist = lp.checklist,
                    foodPlans = lp.foodPlans,
                    wishPlaces = lp.wishPlaces,
                    stickyNotes = lp.stickyNotes,
                    roomAllocations = lp.roomAllocations,
                    expenses = lp.expenses,
                    budget = lp.budget
                )
            } else null
            val remoteSnap = TripSnapshotBundle(
                plan = payload.plan,
                timeline = payload.timeline,
                checklist = payload.checklist,
                foodPlans = payload.foodPlans,
                wishPlaces = payload.wishPlaces,
                stickyNotes = payload.stickyNotes,
                roomAllocations = payload.roomAllocations,
                expenses = payload.expenses,
                budget = payload.budget
            )
            val diffUi = localSnap?.let { SyncConflictMergeEngine.computeDiffUi(it, remoteSnap) }

            val conflict = SyncConflict(
                docId = syncDoc.id,
                planSyncId = remoteSyncId,
                planTitle = payload.plan.title,
                updatedByName = syncDoc.updatedByName.ifBlank { s.services.defaultRoleFamily },
                remoteVersion = syncDoc.version,
                payload = payload,
                isCurrentlyOpen = isCurrentlyOpen,
                signature = sig,
                diff = diffUi
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value
                .filterNot { it.planSyncId == remoteSyncId } + conflict
            AppHapticsManager.play(appContext, HapticPattern.WARNING)
            pushFamilyNotificationEvent(
                title = conflict.planTitle,
                body = s.collab.conflictGuardSubFmt.format(conflict.updatedByName, conflict.planTitle),
                category = "ALERT",
                isAlert = true
            )
            showToast(s.collab.conflictGuardSubFmt.format(conflict.updatedByName, conflict.planTitle))
            return
        }

        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
        val applied = applyPayloadToDatabase(
            payload = payload,
            existingMatch = matchPlan,
            syncIdKey = remoteSyncId,
            version = syncDoc.version,
            rawJson = syncDoc.payloadJson,
            switchSelectionIfNone = (currentOpenId <= 0),
            statusMessage = s.services.syncCompleteFmt.format(syncDoc.groupCode),
            groupCode = syncDoc.groupCode,
            expectedLocal = localSemantic
        )
        if (!applied) return applyRemoteTripSnapshotIfNew(syncDoc, askAgain)
    }

    /** Returns false, changing nothing, when the trip was edited here since [expectedLocal] was read. */
    private suspend fun applyPayloadToDatabase(
        payload: FamilySyncTripPayload,
        existingMatch: TravelPlan?,
        syncIdKey: String,
        version: Int,
        rawJson: String,
        switchSelectionIfNone: Boolean,
        statusMessage: String,
        groupCode: String = "",
        preserveLocalDirty: Boolean = false,
        syncedSemantic: String? = null,
        expectedLocal: String? = null
    ): Boolean {
        syncApplyMutex.withLock {
            suppressAutoPush = true
            suppressAutoBackup = true
            try {
                val nowMs = System.currentTimeMillis()
                val normalizedPlan = if (payload.plan.syncId.isBlank()) payload.plan.copy(syncId = syncIdKey) else payload.plan
                val repairedTimeline = TripAnalyticsEngine.repairLegacyTimelineSortOrders(payload.timeline)
                val targetId = AppDatabase.getDatabase(appContext).withTransaction {
                    if (existingMatch != null && expectedLocal != null) {
                        val local = repo.dao.getTravelPlanById(existingMatch.id).first()
                        if (local == null || semanticDigestOf(buildPayloadForPlan(local)) != expectedLocal) return@withTransaction null
                    }
                    repo.dao.replaceTripSyncData(
                        targetPlan = normalizedPlan.copy(id = existingMatch?.id ?: 0, updatedAt = nowMs),
                        insertNewPlan = existingMatch == null,
                        timeline = repairedTimeline,
                        checklist = payload.checklist,
                        foodPlans = payload.foodPlans,
                        wishPlaces = payload.wishPlaces,
                        stickyNotes = payload.stickyNotes,
                        roomAllocations = payload.roomAllocations,
                        expenses = payload.expenses,
                        budget = payload.budget
                    )
                } ?: return false
                recordKnownVersion(syncIdKey, version, groupCode)
                // The baseline is what the cloud holds. With a merged payload that differs from what is saved
                // here; recording the merged one would make the follow-up push look already done.
                rememberSyncedBaseline(
                    syncIdKey,
                    rawJson,
                    syncedSemantic ?: withContext(Dispatchers.Default) { semanticDigestOf(payload) },
                    groupCode
                )

                if (!preserveLocalDirty) {
                    setTripUnsynced(syncIdKey, false)
                }
                if (switchSelectionIfNone) {
                    _selectedTravelId.value = targetId
                    settings.setActiveTravelId(targetId)
                }
                ShioriSyncBridge.notifyAppRevision()
                _syncStatusLabel.value = statusMessage
            } finally {
                suppressAutoPush = false
                suppressAutoBackup = false
            }
        }
        scheduleFullCloudAutoBackup()
        return true
    }

    override fun dismissSyncConflict(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        }
        val sig = internal?.signature?.ifBlank { conflict.signature } ?: conflict.signature
        if (sig.isNotBlank()) {
            rememberAcknowledgedConflict(sig)
        }
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
    }

    override fun resolveSyncConflictApplyRemote(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        viewModelScope.launch {
            val s = currentStrings()
            val existingPlans = repo.allTravelPlans.first()
            val matchPlan = existingPlans.find { it.syncId == internal.planSyncId }
                ?: existingPlans.find {
                    it.title == internal.payload.plan.title &&
                        it.startDateString == internal.payload.plan.startDateString
                }
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(internal.payload)
            val msg = s.services.toastConflictsApplyRemoteFmt.format(internal.planTitle, internal.updatedByName)
            applyPayloadToDatabase(
                payload = internal.payload,
                existingMatch = matchPlan,
                syncIdKey = internal.planSyncId,
                version = internal.remoteVersion,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = msg,
                groupCode = _activeFamilyGroup.value?.inviteCode.orEmpty()
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    override fun resolveSyncConflictKeepLocal(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        }
        val sig = internal?.signature?.ifBlank { conflict.signature } ?: conflict.signature
        if (sig.isNotBlank()) rememberAcknowledgedConflict(sig)
        internal?.let { acceptLocalOver(it) }
        viewModelScope.launch {
            val s = currentStrings()
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
            val matchPlan = repo.allTravelPlans.first().find { it.syncId == conflict.planSyncId }
            val group = _activeFamilyGroup.value
            if (matchPlan != null && group != null && _googleAuthState.value.isSignedIn) {
                pushPlanByIdToCloudInternal(group, matchPlan.id, notifyOnSuccess = false)
            }
            AppHapticsManager.play(appContext, HapticPattern.CLICK)
            showToast(s.services.toastConflictsKeepLocalFmt.format(conflict.planTitle))
        }
    }

    override fun resolveSyncConflictDuplicate(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        acceptLocalOver(internal)
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val newSyncId = UUID.randomUUID().toString()
            val clonedPlan = internal.payload.plan.copy(
                id = 0,
                syncId = newSyncId,
                title = "${internal.payload.plan.title} ${sharedCopySuffix(lang)}"
            )
            val clonedPayload = internal.payload.copy(plan = clonedPlan)
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(clonedPayload)
            val msg = s.services.toastConflictsDuplicateFmt.format(clonedPlan.title)
            applyPayloadToDatabase(
                payload = clonedPayload,
                existingMatch = null,
                syncIdKey = newSyncId,
                version = 1,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = msg
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    override fun resolveSyncConflictMergeBoth(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val existingPlans = repo.allTravelPlans.first()
            val matchPlan = existingPlans.find { it.syncId == internal.planSyncId }
                ?: existingPlans.find {
                    it.title == internal.payload.plan.title &&
                        it.startDateString == internal.payload.plan.startDateString
                }
            val localSnap = if (matchPlan != null) {
                val lp = buildPayloadForPlan(matchPlan)
                TripSnapshotBundle(
                    plan = lp.plan,
                    timeline = lp.timeline,
                    checklist = lp.checklist,
                    foodPlans = lp.foodPlans,
                    wishPlaces = lp.wishPlaces,
                    stickyNotes = lp.stickyNotes,
                    roomAllocations = lp.roomAllocations,
                    expenses = lp.expenses,
                    budget = lp.budget
                )
            } else {
                TripSnapshotBundle(plan = internal.payload.plan)
            }
            val remoteSnap = TripSnapshotBundle(
                plan = internal.payload.plan,
                timeline = internal.payload.timeline,
                checklist = internal.payload.checklist,
                foodPlans = internal.payload.foodPlans,
                wishPlaces = internal.payload.wishPlaces,
                stickyNotes = internal.payload.stickyNotes,
                roomAllocations = internal.payload.roomAllocations,
                expenses = internal.payload.expenses,
                budget = internal.payload.budget
            )
            val merged = SyncConflictMergeEngine.mergeNonDuplicates(localSnap, remoteSnap)
            val mergedPayload = internal.payload.copy(
                plan = merged.plan,
                timeline = merged.timeline,
                checklist = merged.checklist,
                foodPlans = merged.foodPlans,
                wishPlaces = merged.wishPlaces,
                stickyNotes = merged.stickyNotes,
                roomAllocations = merged.roomAllocations,
                expenses = merged.expenses,
                budget = merged.budget
            )
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(internal.payload)
            val msg = V70Translations.forLanguage(lang).conflictMergeBothBtn + ": ${merged.plan.title}"
            applyPayloadToDatabase(
                payload = mergedPayload,
                existingMatch = matchPlan,
                syncIdKey = internal.planSyncId,
                version = internal.remoteVersion,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = s.services.syncRealtimeActiveFmt.format(_activeFamilyGroup.value?.inviteCode.orEmpty()),
                groupCode = _activeFamilyGroup.value?.inviteCode.orEmpty(),
                preserveLocalDirty = true,
                syncedSemantic = semanticDigestOf(internal.payload)
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            if (matchPlan != null) scheduleCloudSync(matchPlan.id)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    private fun scheduleCloudSync(editedPlanId: Int? = null) {
        val targetId = editedPlanId ?: resolveActiveTravelId()
        val editSeq = editSeqGenerator.getAndIncrement()
        if (targetId != null && targetId > 0) {
            synchronized(pendingPushPlanIds) {
                pendingPushPlanIds.add(targetId)
                latestEditSeqByPlanId[targetId] = maxOf(latestEditSeqByPlanId[targetId] ?: 0L, editSeq)
            }
            markPlanDirty(targetId, editSeq)
        }
        scheduleFullCloudAutoBackup()

        if (suppressAutoPush) return
        val group = _activeFamilyGroup.value ?: return
        if (!_googleAuthState.value.isSignedIn) return

        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            delay(150L)
            val idsToPush = synchronized(pendingPushPlanIds) {
                val copy = pendingPushPlanIds.toList()
                pendingPushPlanIds.clear()
                copy
            }
            val currentGroup = _activeFamilyGroup.value ?: group
            withContext(NonCancellable) {
                if (idsToPush.isEmpty()) {
                    pushActiveTripToCloudInternal(currentGroup, notifyOnSuccess = false)
                } else {
                    idsToPush.forEach { pid ->
                        pushPlanByIdToCloudInternal(currentGroup, pid, notifyOnSuccess = false)
                    }
                }
            }
        }
    }

    private fun scheduleFullCloudAutoBackup() {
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

                    val idMap = mutableMapOf<Int, Int>()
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

    private suspend fun buildPayloadForPlan(plan: TravelPlan): FamilySyncTripPayload = coroutineScope {
        val timelineDef = async { repo.getTimeline(plan.id).first() }
        val checklistDef = async { repo.getChecklist(plan.id).first() }
        val foodDef = async { repo.getFoodPlans(plan.id).first() }
        val wishDef = async { repo.getWishPlaces(plan.id).first() }
        val stickyDef = async { repo.getStickyNotes(plan.id).first() }
        val roomDef = async { repo.getRoomAllocations(plan.id).first() }
        val expensesDef = async { repo.getExpenses(plan.id).first() }
        val budgetDef = async { repo.getBudget(plan.id).first() }
        FamilySyncTripPayload(
            plan = plan,
            timeline = timelineDef.await(),
            checklist = checklistDef.await(),
            foodPlans = foodDef.await(),
            wishPlaces = wishDef.await(),
            stickyNotes = stickyDef.await(),
            roomAllocations = roomDef.await(),
            expenses = expensesDef.await(),
            budget = budgetDef.await()
        )
    }

    private suspend fun pushActiveTripToCloudInternal(group: FamilyGroupDoc, notifyOnSuccess: Boolean) {
        val activeId = resolveActiveTravelId() ?: return
        val plan = repo.allTravelPlans.first().find { it.id == activeId } ?: uiState.value.activePlan ?: return
        val payload = buildPayloadForPlan(plan)
        pushPayloadToCloud(group, payload, notifyOnSuccess)
    }

    private suspend fun pushPlanByIdToCloudInternal(group: FamilyGroupDoc, planId: Int, notifyOnSuccess: Boolean): Boolean {
        val plan = repo.allTravelPlans.first().find { it.id == planId } ?: return false
        val payload = buildPayloadForPlan(plan)
        return pushPayloadToCloud(group, payload, notifyOnSuccess)
    }

    private suspend fun pushPayloadToCloud(
        group: FamilyGroupDoc,
        payload: FamilySyncTripPayload,
        notifyOnSuccess: Boolean
    ): Boolean = syncPushMutex.withLock {
        withContext(NonCancellable) {
            val syncKey = payload.plan.syncId.ifBlank { "shared_trip" }
            val semantic = withContext(Dispatchers.Default) { semanticDigestOf(payload) }
            val contentHash = semantic.hashCode()
            val pushSeq = synchronized(pendingPushPlanIds) {
                maxOf(
                    latestEditSeqBySyncId[syncKey] ?: 0L,
                    latestEditSeqByPlanId[payload.plan.id] ?: 0L
                )
            }
            val latestKnownSyncSeq = synchronized(pendingPushPlanIds) { latestEditSeqBySyncId[syncKey] ?: 0L }
            if (!notifyOnSuccess && semantic == lastSyncedSemanticBySyncId[syncKey] && latestKnownSyncSeq <= pushSeq) {
                setTripUnsynced(syncKey, false)
                return@withContext true
            }

            // Pushing now would overwrite the other person's edit before the user has chosen what to keep.
            if (_pendingSyncConflicts.value.any { it.planSyncId == syncKey }) return@withContext false

            val localDeviceId = ShioriSyncBridge.getOrCreateDeviceId(appContext)
            val token = UUID.randomUUID().toString()
            val taggedPayload = payload.copy(clientDeviceId = localDeviceId, mutationToken = token)
            val encoded = withContext(Dispatchers.Default) {
                FirestoreFamilySyncRepository.encodeSyncPayload(taggedPayload)
            }

            val verKey = versionStorageKey(group.inviteCode, syncKey)
            val prevVer = getKnownVersion(syncKey, group.inviteCode)
            val prevJson = lastSyncedPayloadBySyncId[syncKey]
            val prevHash = lastSyncedContentHashBySyncId[syncKey]
            val prevSemantic = lastSyncedSemanticBySyncId[syncKey]
            val nextVer = prevVer + 1

            // Record BEFORE awaiting Firestore write so optimistic/echo snapshot callbacks recognize our own edit immediately
            rememberLocalMutationToken(token)
            rememberLocalSemanticDigest(syncKey, semantic)
            synchronized(pendingPushPlanIds) { inFlightPushSyncIds.add(syncKey) }

            val s = currentStrings()
            _syncStatusLabel.value = s.services.syncInProgress
            var succeeded = false
            try {
                val transport = pushTransportForTest
                val result = if (transport != null) transport(taggedPayload, nextVer) else familySyncRepo.pushSharedTripState(
                    group = group,
                    payload = taggedPayload,
                    updatedByName = resolveDefaultActorName(),
                    nextVersion = nextVer,
                    deviceId = localDeviceId,
                    language = currentLanguage()
                )
                result.onSuccess { writtenVer ->
                    succeeded = true
                    recordKnownVersion(syncKey, writtenVer, group.inviteCode)
                    rememberSyncedBaseline(syncKey, encoded, semantic, group.inviteCode)
                    val hasNewerLocalEdits = synchronized(pendingPushPlanIds) {
                        (latestEditSeqBySyncId[syncKey] ?: 0L) > pushSeq ||
                            (payload.plan.id > 0 && pendingPushPlanIds.contains(payload.plan.id))
                    }
                    if (hasNewerLocalEdits) {
                        setTripUnsynced(syncKey, true)
                        if (payload.plan.id > 0) scheduleCloudSync(payload.plan.id)
                    } else {
                        setTripUnsynced(syncKey, false)
                    }
                    pushRetryAttempt = 0
                    pushRetryJob?.cancel()
                    _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == syncKey }
                    _syncStatusLabel.value = s.services.syncCompleteFmt.format(group.inviteCode)
                    if (notifyOnSuccess) showToast(s.services.toastSyncSuccessFmt.format(group.inviteCode))
                }.onFailure { err ->
                    if (err is StaleSyncException) {
                        setTripUnsynced(syncKey, true)
                        applyRemoteTripSnapshotIfNew(err.remote, askAgain = true)
                        val canRetry = getKnownVersion(syncKey, group.inviteCode) >= err.remote.version &&
                            _pendingSyncConflicts.value.none { it.planSyncId == syncKey }
                        if (canRetry && syncKey in _dirtyPlanSyncIds.value && payload.plan.id > 0) {
                            scheduleCloudSync(payload.plan.id)
                        }
                        return@onFailure
                    }
                    if (prevVer > 0) lastKnownVersionBySyncId[verKey] = prevVer else lastKnownVersionBySyncId.remove(verKey)
                    if (prevJson != null) lastSyncedPayloadBySyncId[syncKey] = prevJson else lastSyncedPayloadBySyncId.remove(syncKey)
                    if (prevHash != null) lastSyncedContentHashBySyncId[syncKey] = prevHash else lastSyncedContentHashBySyncId.remove(syncKey)
                    if (prevSemantic != null) lastSyncedSemanticBySyncId[syncKey] = prevSemantic else lastSyncedSemanticBySyncId.remove(syncKey)
                    if (isTransientFirestoreError(err) && payload.plan.id > 0) {
                        synchronized(pendingPushPlanIds) { pendingPushPlanIds.add(payload.plan.id) }
                        setTripUnsynced(syncKey, true)
                        scheduleTransientPushRetry(group)
                    }
                    _syncStatusLabel.value = s.services.syncErrorShort
                    if (notifyOnSuccess) showToast(s.services.toastSyncFailFmt.format(err.localizedMessage ?: err.message ?: ""))
                }
            } finally {
                synchronized(pendingPushPlanIds) { inFlightPushSyncIds.remove(syncKey) }
            }
            succeeded
        }
    }

    private fun observeNetworkForPendingPushes() {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                _isOffline.value = true
            }

            override fun onAvailable(network: Network) {
                val wasOffline = _isOffline.value
                _isOffline.value = false
                if (wasOffline) refreshWeather(currentLanguage())
                viewModelScope.launch {
                    val group = _activeFamilyGroup.value ?: return@launch
                    if (!_googleAuthState.value.isSignedIn) return@launch
                    pushRetryAttempt = 0
                    flushPendingPushesIfAny(group)
                }
            }
        }
        // The callback says nothing at all when there is no network from the start.
        _isOffline.value = manager.activeNetwork == null
        runCatching { manager.registerDefaultNetworkCallback(callback) }.onSuccess { networkCallback = callback }
    }

    internal fun setActiveFamilyGroupForTest(group: FamilyGroupDoc) {
        savedGroupJob?.cancel()
        observedGroupCode = group.inviteCode
        _dirtyPlanSyncIds.value += ShioriSyncBridge.getUnsyncedTrips(appContext, group.inviteCode)
        _activeFamilyGroup.value = group
    }

    private fun scheduleTransientPushRetry(group: FamilyGroupDoc) {
        // Never give up: a crowded venue can stay offline far longer than a few retries.
        val backoffMs = listOf(1_500L, 4_000L, 10_000L, 25_000L).getOrElse(pushRetryAttempt) { 60_000L }
        pushRetryAttempt++
        pushRetryJob?.cancel()
        pushRetryJob = viewModelScope.launch {
            delay(backoffMs)
            val currentGroup = _activeFamilyGroup.value ?: group
            if (!_googleAuthState.value.isSignedIn || observedGroupCode != currentGroup.inviteCode) return@launch
            flushPendingPushesIfAny(currentGroup)
        }
    }

    override fun syncSelectedPlansNow(planIds: List<Int>) {
        val s = currentStrings()
        val group = _activeFamilyGroup.value
        if (!_googleAuthState.value.isSignedIn || group == null) {
            showToast(s.services.toastNeedAuthAndGroup)
            return
        }
        if (planIds.isEmpty()) {
            showToast(s.services.toastSelectOnePlan)
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            var count = 0
            planIds.distinct().forEach { pid ->
                if (pushPlanByIdToCloudInternal(group, pid, notifyOnSuccess = false)) count++
            }
            _isFamilySyncBusy.value = false
            if (count > 0) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastMultiSyncSuccessFmt.format(count, group.inviteCode))
            }
        }
    }

    override suspend fun buildPortableBundlesForPlans(planIds: List<Int>): List<ShioriPortableBundle> {
        val allPlans = repo.allTravelPlans.first()
        val targets = allPlans.filter { it.id in planIds }
        return targets.map { plan ->
            ShioriPortableBundle(
                plan = plan,
                timeline = repo.getTimeline(plan.id).first(),
                checklist = repo.getChecklist(plan.id).first(),
                foodPlans = repo.getFoodPlans(plan.id).first(),
                wishPlaces = repo.getWishPlaces(plan.id).first(),
                budget = repo.getBudget(plan.id).first()
            )
        }
    }

    override fun requestGoogleSignIn() {
        PlatformAndroidBridge.googleSignInHandler?.invoke()
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_googleAuthState.value.isBusy) return
        val s = currentStrings()
        viewModelScope.launch {
            _googleAuthState.value = _googleAuthState.value.copy(isBusy = true)
            GoogleAuthAndCredHelper.signInInteractiveWithGoogle(activityContext)
                .onSuccess { user ->
                    updateAuthSnapshot(user)
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    showToast(s.services.toastSignInDoneFmt.format(user.displayName ?: user.email ?: s.services.defaultSelfAuthor))
                }
                .onFailure { err ->
                    _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
                    AppHapticsManager.play(appContext, HapticPattern.WARNING)
                    showToast(err.localizedMessage ?: s.services.toastSignInError)
                }
        }
    }

    override fun signOutFromGoogle() {
        viewModelScope.launch {
            GoogleAuthAndCredHelper.signOut(appContext)
            settings.setActiveFamilyGroupCode("")
            updateAuthSnapshot(null)
            showToast(currentStrings().services.toastSignedOut)
        }
    }

    override fun createFamilyGroup(groupName: String) {
        val s = currentStrings()
        if (!_googleAuthState.value.isSignedIn) {
            showToast(s.services.toastCreateGroupNeedAuth)
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
            val ownerName = resolveDefaultActorName()
            val ownerRole = acc?.familyRole ?: "代表"
            val ownerAvatar = acc?.avatarEmoji ?: "avatar_fox"

            familySyncRepo.createFamilyGroup(
                groupName = groupName.ifBlank { s.services.defaultGroupName },
                ownerName = ownerName,
                ownerRole = ownerRole,
                ownerAvatar = ownerAvatar,
                language = currentLanguage()
            ).onSuccess { created ->
                resetSyncStateForGroupChange()
                settings.setActiveFamilyGroupCode(created.inviteCode)
                ensureGroupObservers(created.inviteCode)
                _activeFamilyGroup.value = created
                if (uiState.value.activePlan != null) {
                    pushActiveTripToCloudInternal(created, notifyOnSuccess = false)
                }
                ShioriSyncBridge.notifyAppRevision()
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastGroupCreatedFmt.format(created.inviteCode))
            }.onFailure { err ->
                showToast(s.services.toastCreateErrorFmt.format(err.localizedMessage ?: err.message ?: ""))
            }
            _isFamilySyncBusy.value = false
        }
    }

    fun joinFamilyGroupByCode(rawCode: String) {
        val s = currentStrings()
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(rawCode)
        if (!FirestoreFamilySyncRepository.isValidFamCode(normalized)) {
            showToast(s.services.toastInvalidFamCode)
            return
        }
        if (!_googleAuthState.value.isSignedIn) {
            showToast(s.services.toastJoinNeedAuthFmt.format(normalized))
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
            familySyncRepo.joinFamilyGroupByCode(
                rawCode = normalized,
                memberName = resolveDefaultActorName(),
                memberRole = acc?.familyRole ?: "家族",
                memberAvatar = acc?.avatarEmoji ?: "avatar_fox",
                language = currentLanguage()
            ).onSuccess { group ->
                resetSyncStateForGroupChange()
                settings.setActiveFamilyGroupCode(group.inviteCode)
                ensureGroupObservers(group.inviteCode)
                _activeFamilyGroup.value = group
                ShioriSyncBridge.notifyAppRevision()
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastJoinedGroupFmt.format(group.name, group.inviteCode))
            }.onFailure { err ->
                showToast(err.localizedMessage ?: s.services.toastJoinError)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun selectFamilyGroup(code: String) {
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(code)
        if (!FirestoreFamilySyncRepository.isValidFamCode(normalized)) return
        viewModelScope.launch {
            resetSyncStateForGroupChange()
            settings.setActiveFamilyGroupCode(normalized)
            ensureGroupObservers(normalized)
            ShioriSyncBridge.notifyAppRevision()
            showToast(currentStrings().services.toastSwitchedGroupFmt.format(normalized))
        }
    }

    override fun leaveActiveFamilyGroup() {
        viewModelScope.launch {
            val s = currentStrings()
            stopGroupObservers()
            settings.setActiveFamilyGroupCode("")
            _syncStatusLabel.value = when {
                _googleAuthState.value.isSignedIn -> s.services.syncSignedInNoGroup
                familySyncRepo.isAvailable() -> s.services.syncSignInHint
                else -> s.services.syncLocalOnly
            }
            showToast(s.services.toastStoppedGroupSync)
        }
    }

    override fun syncNow() {
        val group = _activeFamilyGroup.value
        if (!_googleAuthState.value.isSignedIn || group == null) {
            showToast(currentStrings().services.toastNeedAuthAndGroup)
            return
        }
        if (activeGroupObserversJob?.isActive != true) {
            ensureGroupObservers(group.inviteCode)
        }
        viewModelScope.launch {
            pushRetryAttempt = 0
            pushActiveTripToCloudInternal(group, notifyOnSuccess = true)
        }
    }

    override fun sendFamilyGroupChat(text: String, isImportant: Boolean) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        val sender = resolveDefaultActorName()
        val avatar = (uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull())?.avatarEmoji ?: "chat"
        val group = _activeFamilyGroup.value
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        if (group != null && _googleAuthState.value.isSignedIn) {
            viewModelScope.launch {
                familySyncRepo.sendFamilyChatMessage(group, sender, avatar, cleaned, isImportant, currentLanguage())
                    .onFailure {
                        showToast(currentStrings().services.toastChatSendErrorFmt.format(it.localizedMessage ?: it.message ?: ""))
                    }
            }
        } else {
            sendChatMessage(sender, cleaned)
        }
    }

    override fun sendFamilyCheckIn(state: CheckInStateCode, note: String, areaLabel: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val group = _activeFamilyGroup.value
        val actor = resolveDefaultActorName()
        val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
        val role = acc?.familyRole ?: "家族"
        val avatar = acc?.avatarEmoji ?: "avatar_fox"
        val statusLabel = V70Translations.checkInLabel(state, lang)
        val detail = listOf(statusLabel, areaLabel.trim(), note.trim()).filter { it.isNotBlank() }.joinToString(" · ")

        if (group == null || !_googleAuthState.value.isSignedIn) {
            pushFamilyNotificationEvent(
                title = "$actor: $statusLabel",
                body = detail,
                category = if (state == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                isAlert = state == CheckInStateCode.NEED_HELP
            )
            sendChatMessage(actor, "[$statusLabel] $detail")
            showToast(statusLabel)
            return
        }

        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            familySyncRepo.updateMemberCheckIn(
                groupCode = group.inviteCode,
                memberName = actor,
                memberRole = role,
                memberAvatar = avatar,
                checkInState = state.name,
                checkInNote = note,
                checkInArea = areaLabel,
                language = lang
            ).onSuccess { updatedGroup ->
                _activeFamilyGroup.value = updatedGroup
                pushFamilyNotificationEvent(
                    title = "$actor: $statusLabel",
                    body = detail,
                    category = if (state == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                    isAlert = state == CheckInStateCode.NEED_HELP
                )
                AppHapticsManager.play(
                    appContext,
                    if (state == CheckInStateCode.NEED_HELP) HapticPattern.WARNING else HapticPattern.SUCCESS
                )
                showToast(statusLabel)
            }.onFailure { err ->
                showToast(err.localizedMessage ?: s.services.syncErrorShort)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun markFamilyAlertsRead() {
        _unreadFamilyAlertCount.value = 0
    }

    private fun resolveDefaultActorName(): String {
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

    override fun onCleared() {
        networkCallback?.let { cb ->
            runCatching { appContext.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        }
        authStateListener?.let { listener ->
            runCatching { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
        }
        super.onCleared()
    }

    override fun consumeToast() {
        _toastEvent.value = null
    }

    override fun showToast(msg: String) {
        _toastEvent.value = msg
    }

    override fun setHapticsEnabled(enabled: Boolean) {
        AppHapticsManager.syncEnabled(enabled)
        if (enabled) AppHapticsManager.play(appContext, HapticPattern.TICK)
        viewModelScope.launch {
            settings.setHapticsEnabled(enabled)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun selectPlan(planId: Int) {
        _selectedTravelId.value = planId
        viewModelScope.launch {
            ShioriSyncBridge.clearHistory(planId)
            settings.setActiveTravelId(planId)
            ShioriSyncBridge.notifyAppRevision()
            refreshWeather()
            scheduleFullCloudAutoBackup()
        }
    }

    // Settings & Account System
    override fun setTheme(id: ExpressiveThemeId) {
        viewModelScope.launch {
            settings.setTheme(id)
            // Picking a theme during a trip must show it, not the travel look on top of it.
            if (uiState.value.prefs.tripModeEnabled) settings.setTripAppTheme(false)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDarkMode(dark: Boolean) {
        viewModelScope.launch {
            settings.setDarkMode(dark)
            if (uiState.value.prefs.tripModeEnabled) settings.setTripAppTheme(false)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUiStyle(style: UiStyle) {
        viewModelScope.launch {
            settings.setUiStyle(style)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settings.setUseDynamicColor(enabled)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setOledBlack(oled: Boolean) {
        viewModelScope.launch {
            settings.setOledBlack(oled)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setFontScale(scale: Float) {
        viewModelScope.launch {
            settings.setFontScale(scale)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDisableInAppBrowser(disabled: Boolean) {
        viewModelScope.launch {
            settings.setDisableInAppBrowser(disabled)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUseDefaultExternalBrowser(useExternal: Boolean) {
        viewModelScope.launch {
            settings.setUseDefaultExternalBrowser(useExternal)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setFlowingGradients(enabled: Boolean, speed: Float) {
        viewModelScope.launch {
            settings.setFlowingGradients(enabled, speed)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDynamicIslandExpanded(expanded: Boolean) {
        viewModelScope.launch {
            settings.setDynamicIslandExpanded(expanded)
        }
    }
    override fun setAppLanguage(language: AppLanguage, applySystemLocale: Boolean) {
        viewModelScope.launch {
            settings.setAppLanguage(language.code)
            if (applySystemLocale) {
                LocaleSyncHelper.applyAppLocale(appContext, language)
            }
            val s = AppLocalization.stringsFor(language)
            if (_aiMessages.value.size == 1 && !_aiMessages.value.first().isUser) {
                _aiMessages.value = listOf(
                    AiChatBubble(
                        isUser = false,
                        text = s.services.greetingAiChat,
                        isLiveApi = GeminiService.hasValidApiKey()
                    )
                )
            }
            val activeGroup = _activeFamilyGroup.value
            _syncStatusLabel.value = when {
                activeGroup != null && _googleAuthState.value.isSignedIn -> s.services.syncRealtimeActiveFmt.format(activeGroup.inviteCode)
                _googleAuthState.value.isSignedIn -> s.services.syncSignedInNoGroup
                familySyncRepo.isAvailable() -> s.services.syncSignInHint
                else -> s.services.syncLocalOnly
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShizukuManager.refreshStatus(appContext, language)
            ShioriSyncBridge.notifyAppRevision()
            refreshLocation(language)
            refreshWeather(language)
            refreshLiveNotificationIfActive(languageOverride = language)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setShizukuAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settings.setShizukuAutoCheckUpdates(enabled)
            scheduleFullCloudAutoBackup()
        }
    }

    fun completeOnboarding(
        name: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        firstTripTitle: String = "",
        firstTripDest: String = "",
        importShareCode: String = ""
    ) {
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val cleanName = name.trim().ifBlank { s.services.defaultRoleLeader }
            repo.dao.insertUserAccount(
                UserAccount(
                    id = "main_user",
                    username = cleanName,
                    familyRole = familyRole,
                    avatarEmoji = avatar.ifBlank { "avatar_fox" },
                    preferences = preferences,
                    isAdmin = true
                )
            )
            settings.setSelectedAccountId("main_user")
            settings.setOnboardingCompleted(true)

            val trimmedImport = importShareCode.trim()
            if (trimmedImport.isNotBlank()) {
                val decoded = if (trimmedImport.startsWith("{")) {
                    CloudShareCodeManager.importAnyFromJson(trimmedImport, lang)
                } else {
                    CloudShareCodeManager.decodeAnyFromShareString(trimmedImport, lang)
                }
                decoded.onSuccess { bundles ->
                    if (bundles.isNotEmpty()) {
                        importPortableBundles(bundles)
                    }
                }.onFailure { err ->
                    showToast(err.localizedMessage ?: V61Translations.onboardingShareCodeInvalid(lang))
                }
            } else if (firstTripTitle.isNotBlank() || firstTripDest.isNotBlank()) {
                createTravelPlan(
                    title = firstTripTitle.trim(),
                    destinations = firstTripDest.trim(),
                    days = s.services.defaultPlanDays,
                    transport = "",
                    accommodation = "",
                    reservationStatus = "",
                    startDateString = "",
                    homeLocation = "",
                    memo = preferences.trim()
                )
            }

            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = cleanName,
                        avatarEmoji = avatar.ifBlank { "avatar_fox" },
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = familyRole,
                        preferences = preferences,
                        language = lang
                    )
                }
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastWelcomeReady)
        }
    }

    override fun switchActiveAccount(accountId: String) {
        viewModelScope.launch {
            val target = repo.allUserAccounts.first().find { it.id == accountId } ?: return@launch
            settings.setSelectedAccountId(accountId)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = target.username,
                        avatarEmoji = target.avatarEmoji,
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = target.familyRole,
                        preferences = target.preferences,
                        themeColorHex = target.themeColorHex,
                        language = currentLanguage()
                    )
                }
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastAccountSwitchedFmt.format(target.username))
        }
    }

    override fun addOrUpdateAccount(
        id: String?,
        username: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        isAdmin: Boolean,
        pinCode: String,
        colorHex: String
    ) {
        val s = currentStrings()
        val cleanName = username.trim()
        if (cleanName.isBlank()) {
            showToast(s.services.toastEnterDisplayName)
            return
        }
        viewModelScope.launch {
            val resolvedId = id?.takeIf { it.isNotBlank() } ?: "acc_${UUID.randomUUID().toString().take(8)}"
            val account = UserAccount(
                id = resolvedId,
                username = cleanName,
                familyRole = familyRole.ifBlank { "家族" },
                avatarEmoji = avatar.ifBlank { "avatar_fox" },
                themeColorHex = colorHex.ifBlank { "#FF6F91" },
                preferences = preferences.trim(),
                isAdmin = isAdmin,
                pinCode = pinCode.trim().take(8)
            )
            repo.dao.insertUserAccount(account)
            if (id.isNullOrBlank() || resolvedId == uiState.value.prefs.selectedAccountId) {
                settings.setSelectedAccountId(resolvedId)
            }
            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = account.username,
                        avatarEmoji = account.avatarEmoji,
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = account.familyRole,
                        preferences = account.preferences,
                        themeColorHex = account.themeColorHex,
                        language = currentLanguage()
                    )
                }
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastAccountSavedFmt.format(account.username))
        }
    }

    override fun deleteLocalAccount(accountId: String) {
        viewModelScope.launch {
            val s = currentStrings()
            val all = repo.allUserAccounts.first()
            if (all.size <= 1) {
                showToast(s.services.toastCannotDeleteLastAccount)
                return@launch
            }
            val target = all.find { it.id == accountId } ?: return@launch
            repo.dao.deleteUserAccount(target)
            if (uiState.value.prefs.selectedAccountId == accountId) {
                val nextId = all.firstOrNull { it.id != accountId }?.id ?: "main_user"
                settings.setSelectedAccountId(nextId)
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastAccountDeletedFmt.format(target.username))
        }
    }

    // Location & Weather
    override fun refreshLocation(language: AppLanguage) {
        val targetLang = if (language == AppLanguage.SYSTEM && currentLanguage() != AppLanguage.SYSTEM) {
            currentLanguage()
        } else {
            language
        }
        viewModelScope.launch {
            _userLocation.value = LocationService.getCurrentLocation(appContext, targetLang)
        }
    }

    override fun refreshWeather(language: AppLanguage) {
        val targetLang = if (language == AppLanguage.SYSTEM && currentLanguage() != AppLanguage.SYSTEM) {
            currentLanguage()
        } else {
            language
        }
        viewModelScope.launch {
            val s = AppLocalization.stringsFor(targetLang)
            val fallbackCity = defaultCityQuery(targetLang)
            val plan = uiState.value.activePlan
            val homeName = plan?.homeLocation?.ifBlank { fallbackCity } ?: fallbackCity
            val destName = plan?.destinations?.ifBlank { fallbackCity } ?: fallbackCity

            val hRes = WeatherService.fetchWeatherForLocation(appContext, homeName, 35.6812, 139.7671, targetLang)
            val dRes = WeatherService.fetchWeatherForLocation(appContext, destName, 35.6812, 139.7671, targetLang)
            hRes.onSuccess { _homeWeather.value = it }
            dRes.onSuccess { _destWeather.value = it }
            if (hRes.isFailure && dRes.isFailure) {
                _weatherError.value = s.services.weatherOfflineError
            } else {
                _weatherError.value = null
            }
        }
    }

    override fun refreshCurrencyRates() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            _isLoadingApis.value = true
            OfficialTravelApisService.fetchLiveCurrencyRates(lang)
                .onSuccess {
                    _currencyRates.value = it
                    offlineStore.edit().putString(KEY_RATES, Json.encodeToString(it)).apply()
                }
                .onFailure {
                    // Yesterday's rates are far better than none in a shop without reception.
                    val saved = offlineStore.getString(KEY_RATES, null)?.let { text -> runCatching { Json.decodeFromString<CurrencyRates>(text) }.getOrNull() }
                    if (saved != null) {
                        _currencyRates.value = saved
                        showToast(com.example.core.i18n.SaidText.say("電波がないため、${saved.date} のレートを表示しています", lang))
                    } else showToast(s.services.toastCurrencyErrorFmt.format(it.localizedMessage ?: it.message ?: ""))
                }
            _isLoadingApis.value = false
        }
    }

    override fun searchNearbyPois(category: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            _isLoadingApis.value = true
            val loc = _userLocation.value
            val dest = uiState.value.activePlan?.destinations
            val coords = if (loc.isLiveGps) {
                loc.latitude to loc.longitude
            } else if (!dest.isNullOrBlank()) {
                OfficialTravelApisService.geocodePlaceNominatim(dest, lang).getOrNull() ?: (loc.latitude to loc.longitude)
            } else {
                loc.latitude to loc.longitude
            }
            OfficialTravelApisService.searchNearbyPoisOverpass(coords.first, coords.second, category, lang)
                .onSuccess {
                    _nearbyPois.value = it
                    showToast(s.services.toastOsmFoundFmt.format(it.size))
                }
                .onFailure { showToast(s.services.toastOsmErrorFmt.format(it.localizedMessage ?: it.message ?: "")) }
            _isLoadingApis.value = false
        }
    }

    // Travel Plan CRUD
    override fun createTravelPlan(
        title: String,
        destinations: String,
        days: String,
        transport: String,
        accommodation: String,
        reservationStatus: String,
        startDateString: String,
        homeLocation: String,
        memo: String
    ) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            val newId = repo.dao.insertTravelPlan(
                TravelPlan(
                    title = title.ifBlank { s.services.defaultPlanTitle },
                    destinations = destinations.ifBlank { s.services.defaultPlanDest },
                    year = startDateString.take(4).ifBlank { java.time.LocalDate.now().year.toString() },
                    days = days.ifBlank { s.services.defaultPlanDays },
                    transport = transport.ifBlank { s.services.defaultPlanUnset },
                    accommodation = accommodation.ifBlank { s.services.defaultPlanUnset },
                    reservationStatus = reservationStatus,
                    memo = memo,
                    startDateString = startDateString,
                    homeLocation = homeLocation.ifBlank { defaultStationName(lang) }
                )
            ).toInt()
            repo.dao.insertBudget(TravelBudget(travelId = newId))
            selectPlan(newId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleCloudSync(newId)
            showToast(s.services.toastPlanCreated)
        }
    }

    override fun updateTravelPlan(plan: TravelPlan) {
        markPlanDirty(plan.id)
        viewModelScope.launch {
            repo.dao.updateTravelPlan(plan.copy(updatedAt = System.currentTimeMillis()))
            ShioriSyncBridge.notifyAppRevision()
            refreshWeather()
            scheduleCloudSync(plan.id)
            showToast(currentStrings().services.toastPlanUpdated)
        }
    }

    override fun updateShinkansenSeats(seats: Map<String, String>) {
        val plan = uiState.value.activePlan ?: return
        val updatedRouteJson = ShioriSyncBridge.withShinkansenSeats(plan.routeJson, seats)
        if (updatedRouteJson == plan.routeJson) return
        markPlanDirty(plan.id)
        viewModelScope.launch {
            repo.dao.updateTravelPlan(plan.copy(routeJson = updatedRouteJson, updatedAt = System.currentTimeMillis()))
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(plan.id)
        }
    }

    override fun createPlanFromBlueprint(bp: TripBlueprint) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            val home = uiState.value.activePlan?.homeLocation?.ifBlank { defaultStationName(lang) } ?: defaultStationName(lang)
            val newId = repo.createPlanFromBlueprint(bp, home, lang)
            selectPlan(newId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleCloudSync(newId)
            showToast(s.services.toastBlueprintCreatedFmt.format(bp.title))
        }
    }

    override fun deleteTravelPlan(plan: TravelPlan) {
        viewModelScope.launch {
            repo.deleteTravelPlanCascade(plan)
            val remaining = repo.ensureSeededDefaults()
            _selectedTravelId.value = remaining
            settings.setActiveTravelId(remaining)
            setTripUnsynced(plan.syncId, false)
            ShioriSyncBridge.notifyAppRevision()
            AppHapticsManager.play(appContext, HapticPattern.HEAVY)
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastPlanDeletedFmt.format(plan.title))
        }
    }

    private fun resolveActiveTravelId(): Int? {
        return uiState.value.activePlan?.id ?: _selectedTravelId.value.takeIf { it > 0 }
    }

    // Timeline with Editing + Undo/Redo & Rainy-Day Reroute
    override fun addTimelineItem(day: Int, time: String, activity: String, note: String) {
        val s = currentStrings()
        if (activity.isBlank()) {
            showToast(s.services.toastEnterActivityTitle)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                val targetDay = day.coerceIn(1, 99)
                repo.smartAddTimeline(
                    TimelineItem(
                        travelId = travelId,
                        day = targetDay,
                        time = time.ifBlank { "10:00" },
                        activity = activity.trim(),
                        note = note.trim(),
                        sortOrder = TripAnalyticsEngine.nextSortOrderForDay(current, targetDay)
                    )
                )
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
        }
    }

    override fun updateTimelineItem(updated: TimelineItem) {
        val s = currentStrings()
        if (updated.activity.isBlank()) {
            showToast(s.services.toastEnterActivityTitle)
            return
        }
        val travelId = updated.travelId.takeIf { it > 0 } ?: resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        val normalized = updated.copy(
            travelId = travelId,
            day = updated.day.coerceIn(1, 99),
            time = updated.time.ifBlank { "10:00" },
            activity = updated.activity.trim(),
            note = updated.note.trim()
        )
        viewModelScope.launch {
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                repo.dao.updateTimelineItem(normalized)
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
            showToast(s.services.toastScheduleUpdatedFmt.format(normalized.activity))
        }
    }

    override fun deleteTimelineItem(item: TimelineItem) {
        val travelId = item.travelId.takeIf { it > 0 } ?: resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                repo.dao.deleteTimelineItem(item)
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
        }
    }

    override fun undoTimeline() {
        val travelId = resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            var restored = false
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                val prev = ShioriSyncBridge.popUndo(travelId, current) ?: return@withLock
                repo.replaceTimelineForTravel(travelId, prev)
                restored = true
            }
            if (restored) {
                AppHapticsManager.play(appContext, HapticPattern.TICK)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
                showToast(currentStrings().services.toastTimelineUndo)
            }
        }
    }

    override fun redoTimeline() {
        val travelId = resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            var restored = false
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                val next = ShioriSyncBridge.popRedo(travelId, current) ?: return@withLock
                repo.replaceTimelineForTravel(travelId, next)
                restored = true
            }
            if (restored) {
                AppHapticsManager.play(appContext, HapticPattern.TICK)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
                showToast(currentStrings().services.toastTimelineRedo)
            }
        }
    }

    override fun applyRainyDayReroute() {
        val travelId = resolveActiveTravelId() ?: return
        val s = currentStrings()
        markPlanDirty(travelId)
        viewModelScope.launch {
            var changed = 0
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                if (current.isEmpty()) {
                    showToast(s.services.toastNoTimelineToReroute)
                    return@withLock
                }
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                val backupTag = s.itinerary.rainyRerouteBtn
                val indoorNoteTag = s.extra.itRainyRerouteBtn
                val updated = current.map { item ->
                    val lower = (item.activity + " " + item.note).lowercase()
                    val isOutdoor = OUTDOOR_KEYWORDS.any { lower.contains(it) }
                    if (isOutdoor && !item.activity.startsWith("[")) {
                        changed++
                        item.copy(
                            activity = "[$backupTag] ${item.activity}",
                            note = "${item.note} [$indoorNoteTag]".trim()
                        )
                    } else {
                        item
                    }
                }
                repo.replaceTimelineForTravel(travelId, updated)
            }
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
            if (changed > 0) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Rainy reroute applied ($changed updated)")
                showToast(s.services.toastRainyRerouteDoneFmt.format(changed))
            } else {
                showToast(s.services.toastNoOutdoorSpots)
            }
        }
    }

    override fun autoSortTimelineChronologically() {
        val travelId = resolveActiveTravelId() ?: return
        val s = currentStrings()
        markPlanDirty(travelId)
        viewModelScope.launch {
            var didChange = false
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                if (current.size <= 1) {
                    showToast(s.services.toastSortNeedTwo)
                    return@withLock
                }
                val sorted = TripAnalyticsEngine.sortTimelineChronologically(current)
                if (current.map { Triple(it.id, it.day, it.sortOrder) } == sorted.map { Triple(it.id, it.day, it.sortOrder) }) {
                    showToast(s.services.toastAlreadySorted)
                    return@withLock
                }
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                val reindexed = sorted.map { it.copy(id = 0) }
                repo.replaceTimelineForTravel(travelId, reindexed)
                didChange = true
            }
            if (didChange) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Timeline sorted chronologically")
                showToast(s.services.toastSortedChrono)
            }
        }
    }

    override fun reorderTimelineItem(itemId: Int, toDay: Int, targetIndexInDay: Int) {
        val travelId = resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            var didChange = false
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                val reordered = TripAnalyticsEngine.reorderTimelineItems(current, itemId, toDay, targetIndexInDay)
                if (reordered == current) return@withLock
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                repo.replaceTimelineForTravel(travelId, reordered.map { it.copy(id = 0) })
                didChange = true
            }
            if (didChange) {
                AppHapticsManager.play(appContext, HapticPattern.TICK)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
            }
        }
    }

    override fun delayDay(day: Int, fromTimeMinutes: Int, delayMinutes: Int) {
        val travelId = resolveActiveTravelId() ?: return
        val foodPlans = uiState.value.foodPlans
        markPlanDirty(travelId)
        viewModelScope.launch {
            var moved = 0
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                val plan = TripDelay.plan(current, day, fromTimeMinutes, delayMinutes, foodPlans)
                moved = plan.moved.size
                if (moved > 0) {
                    ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                    repo.replaceTimelineForTravel(travelId, plan.timeline.map { it.copy(id = 0) })
                }
            }
            if (moved > 0) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
                showToast(V70Translations.forLanguage(currentLanguage()).nowNextShiftDoneFmt.format(moved, delayMinutes))
            }
        }
    }

    override fun shiftRemainingTimelineToday(day: Int, fromTimeMinutes: Int, shiftMinutes: Int) {
        val travelId = resolveActiveTravelId() ?: return
        val lang = currentLanguage()
        markPlanDirty(travelId)
        viewModelScope.launch {
            var shiftedCount = 0
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                val (updated, count) = TripAnalyticsEngine.shiftTimelineItems(current, day, fromTimeMinutes, shiftMinutes)
                shiftedCount = count
                if (count > 0) {
                    ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                    repo.replaceTimelineForTravel(travelId, updated.map { it.copy(id = 0) })
                }
            }
            if (shiftedCount > 0) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShioriSyncBridge.notifyAppRevision()
                refreshLiveNotificationIfActive()
                scheduleCloudSync(travelId)
                showToast(V70Translations.forLanguage(lang).nowNextShiftDoneFmt.format(shiftedCount, shiftMinutes))
            }
        }
    }

    override fun setTimelineItemDone(item: TimelineItem, done: Boolean) {
        viewModelScope.launch {
            timelineMutex.withLock {
                val current = repo.getTimeline(item.travelId).first().find { it.id == item.id } ?: return@launch
                markPlanDirty(item.travelId)
                repo.dao.updateTimelineItem(current.copy(isDone = done))
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(item.travelId)
        }
    }

    override fun moveTimelineItemsToDay(itemIds: Set<Int>, toDay: Int) {
        val travelId = resolveActiveTravelId() ?: return
        viewModelScope.launch {
            timelineMutex.withLock {
                val current = repo.getTimeline(travelId).first()
                if (current.none { it.id in itemIds }) return@launch
                markPlanDirty(travelId)
                ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                repo.replaceTimelineForTravel(travelId, TripDay.moveToDay(current, itemIds, toDay).map { it.copy(id = 0) })
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
            showToast("${toDay}日目の予定に移しました")
        }
    }

    override fun addCheckoutChecklist() {
        val travelId = resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            TripDay.CHECKOUT_ITEMS.forEach { repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = it)) }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
        }
    }

    override fun setTripReminders(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripReminders(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (enabled && !AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast("通知が許可されていないため、お知らせは届きません")
            }
        }
    }

    private fun observeWidget() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                repo.allTravelPlans,
                repo.dao.observeAllTimelineItems(),
                settings.stateFlow.map { Triple(it.hydrationMl, it.hydrationTargetMl, it.appLanguageCode) }.distinctUntilChanged()
            ) { plans, timeline, water -> Triple(plans, timeline, water) }
                .distinctUntilChanged()
                .conflate()
                .collect {
                    runCatching { com.example.widget.TripWidget.refresh(appContext) }
                    kotlinx.coroutines.delay(1_000L)
                }
        }
    }

    private fun observeTripReminders() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                repo.allTravelPlans,
                repo.dao.observeAllTimelineItems(),
                settings.stateFlow.map { it.tripReminders }.distinctUntilChanged()
            ) { plans, timeline, enabled -> Triple(plans, timeline, enabled) }
                .distinctUntilChanged()
                .conflate()
                .collect { (plans, timeline, enabled) ->
                    com.example.receiver.TripReminderReceiver.schedule(appContext, plans, timeline, enabled)
                    kotlinx.coroutines.delay(1_000L)
                }
        }
    }

    override fun resolveTimelineCoordinatesForPlan() {
        val travelId = resolveActiveTravelId() ?: return
        val lang = currentLanguage()
        val destHint = uiState.value.activePlan?.destinations.orEmpty()
        viewModelScope.launch {
            val current = repo.getTimeline(travelId).first()
            var updatedAny = false
            current.forEach { item ->
                if (item.latitude == null || item.longitude == null) {
                    val query = listOf(item.activity, destHint).filter { it.isNotBlank() }.joinToString(" ")
                    val coords = SharedTravelApisService.quickGeocodeOrNull(query, lang)
                    if (coords != null) {
                        repo.dao.updateTimelineItem(item.copy(latitude = coords.first, longitude = coords.second))
                        updatedAny = true
                    }
                }
            }
            if (updatedAny) {
                ShioriSyncBridge.notifyAppRevision()
                scheduleCloudSync(travelId)
            }
        }
    }

    override fun addPoiFromMapToTrip(poi: OsmPoiResult, day: Int, addToItinerary: Boolean) {
        val travelId = resolveActiveTravelId() ?: return
        val lang = currentLanguage()
        markPlanDirty(travelId)
        viewModelScope.launch {
            if (addToItinerary) {
                timelineMutex.withLock {
                    val current = repo.getTimeline(travelId).first()
                    ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                    val targetDay = day.coerceIn(1, 99)
                    repo.smartAddTimeline(
                        TimelineItem(
                            travelId = travelId,
                            day = targetDay,
                            time = "13:00",
                            activity = poi.name,
                            note = poi.addressOrNote,
                            sortOrder = TripAnalyticsEngine.nextSortOrderForDay(current, targetDay),
                            latitude = poi.latitude,
                            longitude = poi.longitude
                        )
                    )
                }
            } else {
                repo.smartAddWish(
                    WishPlace(
                        travelId = travelId,
                        name = poi.name,
                        category = poi.category,
                        area = uiState.value.activePlan?.destinations.orEmpty(),
                        priority = 3,
                        note = poi.addressOrNote
                    )
                )
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(currentStrings(lang).extra.modalCrowdAddedToastFmt.format(poi.name))
        }
    }

    override fun searchEverything(query: String): List<GlobalSearchHit> {
        val s = uiState.value
        val lang = AppLanguage.fromCode(s.prefs.appLanguageCode)
        return GlobalSearchEngine.search(
            query = query,
            plans = s.plans,
            timeline = s.timeline,
            checklist = s.checklist,
            foodPlans = s.foodPlans,
            wishPlaces = s.wishPlaces,
            members = s.members,
            stickyNotes = s.stickyNotes,
            expenses = s.expenses,
            savedShioris = s.prefs.savedShioriEditions,
            rooms = s.roomAllocations,
            language = lang
        )
    }

    override fun clearDiagnosticsLog() {
        AppDiagnosticsLog.clear()
        showToast(currentStrings().services.toastDiagnosticsCleared)
    }

    override fun toggleLiveNotification() {
        val s = currentStrings()
        val next = !LiveUpdatesManager.isLiveUpdateActive.value
        if (next) {
            if (!AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast(s.services.toastNotifPermRequired)
                return
            }
            viewModelScope.launch {
                val posted = refreshLiveNotificationIfActive(forcePublish = true)
                if (posted && LiveUpdatesManager.isAndroid16LiveUpdatesSupported() &&
                    !LiveUpdatesManager.canPostPromotedLiveUpdates(appContext)
                ) {
                    showToast(s.services.toastLiveUpdatesPromotedHint)
                }
            }
        } else {
            LiveUpdatesManager.cancelTripLiveUpdate(appContext)
            showToast(s.services.toastLiveUpdatesStopped)
        }
    }

    override fun toggleShioriServer() {
        if (ShioriServerService.isServiceRunning.value) {
            ShioriServerService.stop(appContext)
        } else {
            ShioriServerService.start(appContext)
        }
    }

    private suspend fun refreshLiveNotificationIfActive(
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

    fun refreshShizukuStatus() {
        val lang = currentLanguage()
        ShizukuManager.refreshStatus(appContext, lang)
        AppUpdateManager.syncLockState(appContext, lang)
        LiveUpdatesManager.refreshPromotedPermissionState(appContext)
    }

    fun requestShizukuPermission(context: Context) {
        val msg = ShizukuManager.requestPermissionOrGuide(context, currentLanguage())
        showToast(msg)
    }

    fun refreshShizukuDiagnostics() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededDiag)
            return
        }
        viewModelScope.launch {
            val result = ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
            result.fold(
                onSuccess = { snap ->
                    showToast(
                        s.services.toastShizukuDiagUpdatedFmt.format(
                            snap.serviceUid,
                            snap.grantedPermissionsCount,
                            snap.totalPermissionsCount
                        )
                    )
                },
                onFailure = { err ->
                    showToast(s.services.toastShizukuDiagErrorFmt.format(err.message ?: s.services.syncErrorShort))
                }
            )
        }
    }

    fun grantAllPermissionsViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededPerm)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.grantAllAppPermissionsViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    refreshLocation(lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuPermFail)
                }
            )
        }
    }

    fun setBatteryOptimizationWhitelistViaShizuku(allowWhitelist: Boolean) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededBattery)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.setBatteryOptimizationWhitelistViaShizuku(appContext, allowWhitelist, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuBatteryFail)
                }
            )
        }
    }

    /** Everything the app is in the middle of that a restart would cut off. */
    fun restartConditions(typing: Boolean): RestartConditions {
        val prefs = uiState.value.prefs
        val appUpdate = appUpdateState.value
        val dataUpdate = quickDataUpdatePhase.value
        return RestartConditions(
            typing = typing,
            somethingOpen = UiActivity.featureOpen || UiActivity.hasOpenOverlay,
            busy = isAiThinking.value || isGeneratingAiShiori.value || isFamilySyncBusy.value || isCloudBackupBusy.value ||
                isLoadingApis.value || isQuickDataUpdating || isShizukuToolBusy.value || googleAuthState.value.isBusy ||
                toastEvent.value != null ||
                appUpdate is AppUpdateUiState.Checking || appUpdate is AppUpdateUiState.Downloading ||
                appUpdate is AppUpdateUiState.Verifying || appUpdate is AppUpdateUiState.InstallingViaShizuku ||
                (dataUpdate !is QuickDataUpdatePhase.Idle && dataUpdate !is QuickDataUpdatePhase.Completed),
            // These live in memory only. (Trips waiting for a connection are on the disk and are sent after a restart, too.)
            unsaved = canUndoTimeline.value || canRedoTimeline.value || canUndoPlanScript.value || aiMessages.value.any { it.isUser },
            travelling = prefs.tripModeEnabled,
            serving = isShioriServerRunning.value,
            millisSinceTouch = UiActivity.millisSinceTouch
        )
    }

    /** Waits until all that has been written is really on the disk. Returns false if that cannot be said. */
    suspend fun flushEverything(): Boolean = runCatching {
        kotlinx.coroutines.withTimeout(5_000L) {
            // Both queue up behind whatever is still being written.
            db.withTransaction { }
            settings.settle()
        }
    }.isSuccess

    fun optimizeAppDexViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededDex)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (AppOptimizer.run(appContext, byHand = true) == OptimizeState.DONE) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                showToast(s.services.shizukuDexDone)
            } else {
                showToast(s.services.toastShizukuDexFail)
            }
        }
    }

    fun setStandbyBucketActiveViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededBucket)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.setStandbyBucketActiveViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    ShizukuManager.fetchPrivilegedDiagnostics(appContext, lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuBucketFail)
                }
            )
        }
    }

    fun trimCachesViaShizuku() {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            showToast(s.services.toastShizukuNeededCache)
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.trimSystemCachesViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: s.services.toastShizukuCacheFail)
                }
            )
        }
    }

    fun runShizukuFullTuneUp() {
        val lang = currentLanguage()
        if (!ShizukuManager.isConnected()) {
            showToast(V61Translations.shizukuTuneUpNeeded(lang))
            return
        }
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val result = ShizukuManager.optimizeAllViaShizuku(appContext, lang)
            result.fold(
                onSuccess = { msg ->
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    refreshLocation(lang)
                    showToast(msg)
                },
                onFailure = { err ->
                    showToast(err.message ?: currentStrings(lang).services.toastShizukuDiagErrorFmt.format("TuneUp"))
                }
            )
        }
    }

    fun formatShizukuDiagnosticsReport(): String? {
        val snap = shizukuDiagnostics.value ?: return null
        return ShizukuManager.formatDiagnosticsReport(snap, com.example.BuildConfig.VERSION_NAME)
    }

    override fun checkForAppUpdate(forceIgnoreObtainium: Boolean) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        viewModelScope.launch {
            val result = AppUpdateManager.checkForUpdates(
                context = appContext,
                language = lang,
                forceIgnoreObtainium = forceIgnoreObtainium
            )
            when (result) {
                is AppUpdateUiState.UpdateAvailable -> showToast(s.services.toastUpdateAvailableFmt.format(result.release.tagName))
                is AppUpdateUiState.UpToDate -> showToast(s.services.toastUpToDateFmt.format(result.latestTag))
                is AppUpdateUiState.ManagedByObtainium -> showToast(V61Translations.obtainiumManagedTitle(lang))
                is AppUpdateUiState.Error -> showToast(result.message)
                else -> Unit
            }
        }
    }

    override fun runQuickDataUpdate(manual: Boolean) {
        if (!manual && dataUpdateLoop?.isActive == true) return
        if (manual) {
            viewModelScope.launch { updateData(manual = true) }
            return
        }
        // Keeps looking on its own while the app is open, and soon again after a failed try.
        dataUpdateLoop = viewModelScope.launch {
            var failures = 0
            while (true) {
                failures = if (updateData(manual = false)) 0 else failures + 1
                kotlinx.coroutines.delay(QuickDataUpdateService.nextAutoCheckDelayMs(failures))
            }
        }
    }

    private suspend fun saveDataUpdate(outcome: com.example.service.QuickDataUpdateOutcome, checked: Boolean) {
        settings.setDataUpdateBundle(
            revision = outcome.appliedRevision,
            updatedAtMs = if (checked) System.currentTimeMillis() else settings.stateFlow.first().lastDataUpdateAt,
            sizeBytes = outcome.appliedSizeBytes,
            notice = outcome.appliedNotice,
            sduiThemeJson = outcome.appliedSduiThemeJson,
            cachedPacksJson = com.example.service.DataUpdateCodec.encodeBundle(outcome.appliedContentBundle)
        )
        ShioriSyncBridge.notifyAppRevision()
    }

    /** Returns false when it has to be tried again soon. */
    private suspend fun updateData(manual: Boolean): Boolean {
        if (isQuickDataUpdating) return true
        isQuickDataUpdating = true
        try {
            val lang = currentLanguage()
            settings.stateFlow.first().let { now ->
                QuickDataUpdateService.applyBundled(
                    now.dataRevision, lang, now.dataUpdateSduiJson,
                    com.example.service.DataUpdateCodec.decodeBundle(now.cachedDataPacksJson)
                )?.let { saveDataUpdate(it, checked = false) }
            }
            val prefs = settings.stateFlow.first()
            val outcome = QuickDataUpdateService.checkAndApply(
                currentRevision = prefs.dataRevision,
                language = lang,
                existingThemeJson = prefs.dataUpdateSduiJson,
                existingBundle = com.example.service.DataUpdateCodec.decodeBundle(prefs.cachedDataPacksJson),
                onPhase = { phase -> if (QuickDataUpdateService.isWorthShowing(phase, manual)) _quickDataUpdatePhase.value = phase }
            )
            if (outcome.shouldPersist) saveDataUpdate(outcome, checked = true)
            if (manual) showToast(QuickDataUpdateService.summary(outcome, lang))
            else if (outcome.phase !is QuickDataUpdatePhase.Completed) _quickDataUpdatePhase.value = QuickDataUpdatePhase.Idle
            return outcome.phase is QuickDataUpdatePhase.Completed && outcome.unreachablePackIds.isEmpty()
        } finally {
            isQuickDataUpdating = false
        }
    }

    override fun dismissQuickDataUpdate() {
        _quickDataUpdatePhase.value = QuickDataUpdatePhase.Idle
    }

    override fun setUseDefaultUpdateScreen(useDefault: Boolean) {
        viewModelScope.launch {
            settings.setUseDefaultUpdateScreen(useDefault)
            showToast(if (useDefault) "更新画面を標準デザインに戻しました" else "配信テーマの着せ替えを有効にしました")
        }
    }

    override fun previewSduiUpdateScreen() {
        if (isQuickDataUpdating) return
        val rev = uiState.value.prefs.dataRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
        viewModelScope.launch {
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Checking(progress = 0.25f)
            kotlinx.coroutines.delay(500L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Downloading(
                progress = 0.62f,
                revision = rev,
                sizeBytes = 6728L,
                activePackId = "templates",
                completedCount = 2,
                totalCount = 4
            )
            kotlinx.coroutines.delay(700L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Applying(progress = 0.90f, revision = rev)
            kotlinx.coroutines.delay(550L)
            _quickDataUpdatePhase.value = QuickDataUpdatePhase.Completed(
                revision = rev,
                sizeBytes = 6728L,
                elapsedMs = 420L,
                wasUpdated = true,
                notice = uiState.value.prefs.dataUpdateNotice.ifBlank { "更新画面テーマのプレビュー再生です" },
                updatedPackCount = 4
            )
        }
    }

    override fun createPlanFromRemoteTemplate(template: com.example.service.RemoteTemplateBlueprint) {
        createTravelPlan(
            title = template.title,
            destinations = template.destinations,
            days = template.days,
            transport = template.transport,
            accommodation = template.accommodation,
            reservationStatus = "未予約",
            startDateString = "",
            homeLocation = "",
            memo = template.memo
        )
        showToast("配信テンプレートからプランを作成しました: ${template.title}")
    }

    override fun applyRemotePackingPreset(items: List<String>, label: String) {
        val active = uiState.value.activePlan
        if (active == null) {
            showToast("先に旅行プランを選択してください")
            return
        }
        val existingNames = uiState.value.checklist.map { it.name.trim().lowercase() }.toSet()
        var added = 0
        items.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed.lowercase() !in existingNames) {
                addChecklistItem(trimmed)
                added++
            }
        }
        showToast("「$label」から持ち物 ${added}件を追加しました")
    }

    override fun addRemoteSeasonalSpotToWish(spot: com.example.service.RemoteSeasonalSpot) {
        if (uiState.value.activePlan == null) {
            showToast("先に旅行プランを選択してください")
            return
        }
        addWishPlace(
            name = spot.name,
            category = spot.category.ifBlank { "観光" },
            area = spot.area,
            priority = 2,
            note = spot.note
        )
        showToast("行きたい場所に「${spot.name}」を追加しました")
    }

    private var lastPlanScriptUndoSnapshot: com.example.service.PlanScriptSnapshot? = null
    private val _canUndoPlanScript = MutableStateFlow(false)
    override val canUndoPlanScript: StateFlow<Boolean> = _canUndoPlanScript.asStateFlow()

    override fun buildPlanScriptSnapshot(): com.example.service.PlanScriptSnapshot {
        val st = uiState.value
        return com.example.service.PlanScriptSnapshot(
            plan = st.activePlan,
            timeline = st.timeline,
            checklist = st.checklist,
            foodPlans = st.foodPlans,
            wishPlaces = st.wishPlaces,
            expenses = st.expenses,
            budget = st.budget,
            members = st.members,
            rooms = st.roomAllocations,
            stickyNotes = st.stickyNotes,
            onsenPlans = st.onsenPlans,
            stamps = st.stamps,
            chatMessages = st.chatMessages,
            agentMemories = st.agentMemories,
            prefs = st.prefs
        )
    }

    override fun dryRunPlanScript(rawScript: String): com.example.service.PlanScriptDryRunReport {
        return com.example.service.PlanScriptEngine.executeDryRun(buildPlanScriptSnapshot(), rawScript)
    }

    override suspend fun generatePlanScriptWithAi(instruction: String): Result<String> {
        val st = uiState.value
        if (st.prefs.aiKillSwitchActive) {
            return Result.failure(IllegalStateException(currentStrings().aiKillSwitch))
        }
        return GeminiService.generatePlanScript(
            snapshot = buildPlanScriptSnapshot(),
            instruction = instruction,
            modelName = st.prefs.aiModel,
            temperature = st.prefs.aiTemperature.coerceIn(0.1f, 0.8f),
            language = currentLanguage()
        )
    }

    override fun applyPlanScript(rawScript: String): com.example.service.PlanScriptDryRunReport {
        val source = buildPlanScriptSnapshot()
        val report = com.example.service.PlanScriptEngine.executeDryRun(source, rawScript)
        if (report.errors.isEmpty() && report.hasChanges) {
            lastPlanScriptUndoSnapshot = source
            _canUndoPlanScript.value = true
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                persistPlanScriptSnapshot(report.resultSnapshot, source)
            }
            showToast(
                if (AppLanguage.resolveEffective(currentLanguage()) == AppLanguage.JA) {
                    "スクリプト実行完了（${report.diffs.size}件変更）"
                } else {
                    "Applied ${report.diffs.size} script change(s)"
                }
            )
        }
        return report
    }

    override fun undoLastPlanScript(): Boolean {
        val undoSnap = lastPlanScriptUndoSnapshot ?: return false
        val current = buildPlanScriptSnapshot()
        lastPlanScriptUndoSnapshot = null
        _canUndoPlanScript.value = false
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            persistPlanScriptSnapshot(undoSnap, current)
        }
        return true
    }

    private suspend fun persistPlanScriptSnapshot(
        target: com.example.service.PlanScriptSnapshot,
        previous: com.example.service.PlanScriptSnapshot
    ) {
        val dao = db.travelDao()
        val travelId = target.plan?.id ?: previous.plan?.id ?: return
        target.plan?.let { updatedPlan ->
            if (updatedPlan != previous.plan) {
                dao.updateTravelPlan(updatedPlan)
            }
        }
        if (target.timeline != previous.timeline) {
            timelineMutex.withLock {
                dao.deleteTimelineForTravel(travelId)
                TripAnalyticsEngine.repairLegacyTimelineSortOrders(target.timeline).forEach { item ->
                    dao.insertTimelineItem(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
                }
            }
        }
        if (target.checklist != previous.checklist) {
            dao.deleteChecklistForTravel(travelId)
            target.checklist.forEach { item ->
                dao.insertChecklistItem(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.foodPlans != previous.foodPlans) {
            dao.deleteFoodPlansForTravel(travelId)
            target.foodPlans.forEach { item ->
                dao.insertFoodPlan(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.wishPlaces != previous.wishPlaces) {
            dao.deleteWishPlacesForTravel(travelId)
            target.wishPlaces.forEach { item ->
                dao.insertWishPlace(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.expenses != previous.expenses) {
            dao.deleteExpensesForTravel(travelId)
            target.expenses.forEach { item ->
                dao.insertExpense(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        target.budget?.let { nextBudget ->
            if (nextBudget != previous.budget) {
                dao.insertBudget(nextBudget.copy(travelId = travelId))
            }
        }
        if (target.members != previous.members) {
            val keepCodes = target.members.map { it.code }.toSet()
            previous.members.filter { it.code !in keepCodes }.forEach { dao.deleteMember(it) }
            target.members.forEach { dao.insertMember(it) }
        }
        if (target.rooms != previous.rooms) {
            dao.deleteRoomAllocationsForTravel(travelId)
            target.rooms.forEach { item ->
                dao.insertRoomAllocation(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.stickyNotes != previous.stickyNotes) {
            dao.deleteStickyNotesForTravel(travelId)
            target.stickyNotes.forEach { item ->
                dao.insertStickyNote(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.onsenPlans != previous.onsenPlans) {
            dao.deleteOnsenPlansForTravel(travelId)
            target.onsenPlans.forEach { item ->
                dao.insertOnsenPlan(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.stamps != previous.stamps) {
            dao.deleteStampsForTravel(travelId)
            target.stamps.forEach { item ->
                dao.insertStamp(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.chatMessages != previous.chatMessages) {
            dao.deleteChatMessagesForTravel(travelId)
            target.chatMessages.forEach { item ->
                dao.insertChatMessage(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
            }
        }
        if (target.agentMemories != previous.agentMemories) {
            dao.clearAllAgentMemories()
            target.agentMemories.forEach { item ->
                dao.insertAgentMemory(item.copy(id = if (item.id < 0) 0 else item.id))
            }
        }
        if (target.prefs != previous.prefs) {
            val np = target.prefs
            if (np.themeId != previous.prefs.themeId) settings.setTheme(np.themeId)
            if (np.isDarkMode != previous.prefs.isDarkMode) settings.setDarkMode(np.isDarkMode)
            if (np.uiStyleCode != previous.prefs.uiStyleCode) settings.setUiStyle(UiStyle.fromCode(np.uiStyleCode))
            if (np.oledBlack != previous.prefs.oledBlack) settings.setOledBlack(np.oledBlack)
            if (np.appLanguageCode != previous.prefs.appLanguageCode) settings.setAppLanguage(np.appLanguageCode)
            if (np.aiModel != previous.prefs.aiModel || np.aiPersona != previous.prefs.aiPersona || np.aiTemperature != previous.prefs.aiTemperature) {
                settings.setAiConfig(np.aiModel, np.aiPersona, np.aiTemperature, np.aiKillSwitchActive)
            }
            if (np.shioriCustomTitle != previous.prefs.shioriCustomTitle || np.shioriThemeColor != previous.prefs.shioriThemeColor) {
                settings.setShioriConfig(np.shioriTemplateId, np.shioriThemeColor, np.shioriCustomTitle, np.shioriStickersCsv)
            }
            if (np.hydrationTargetMl != previous.prefs.hydrationTargetMl) {
                settings.setHydration(np.hydrationMl, np.hydrationTargetMl)
            }
        }
    }

    override fun openObtainiumApp() = openObtainiumApp(appContext)

    fun openObtainiumApp(context: Context = appContext) {
        val opened = AppUpdateManager.openObtainiumApp(context)
        if (!opened) {
            showToast(V61Translations.obtainiumManagedTitle(currentLanguage()))
        }
    }

    override fun installAppUpdate(release: GitHubReleaseInfo) {
        installAppUpdateViaShizuku(release)
    }

    override fun openUpdateReleasePage(release: GitHubReleaseInfo) {
        ExternalBrowserHelper.launchSystemBrowser(appContext, release.htmlUrl)
    }

    override fun activateTripModePreset(preset: TripModePreset) {
        if (preset == TripModePreset.OFF) {
            deactivateTripModeAndRestore()
            return
        }
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val outcome = TripModeController.activateManually(appContext, settings, preset, lang)
            if (outcome.success) AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(outcome.message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    override fun deactivateTripModeAndRestore() {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val outcome = TripModeController.deactivateManually(appContext, settings, lang)
            if (outcome.success) AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(outcome.message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    /** Re-checks the trip dates while the app is open; [TripModeAutoReceiver] covers the rest. */
    private fun observeTripAutoMode() {
        viewModelScope.launch {
            combine(
                settings.stateFlow
                    .map { (it.tripAutoMode || it.tripSmartMode) to (it.tripSmartMode && it.tripModeEnabled) }
                    .distinctUntilChanged(),
                repo.allTravelPlans
                    .map { plans -> plans.map { listOf(it.syncId, it.startDateString, it.days, it.reservationStatus) } }
                    .distinctUntilChanged(),
                ShizukuManager.state.map { it is ShizukuConnectionState.Connected }.distinctUntilChanged(),
                flow {
                    while (true) {
                        emit(Unit)
                        kotlinx.coroutines.delay(TRIP_AUTO_RECHECK_MS)
                    }
                }
            ) { mode, _, _, _ -> mode }.collect { (auto, smart) ->
                if (!auto) {
                    TripModeAutoReceiver.cancel(appContext)
                    return@collect
                }
                TripModeAutoReceiver.schedule(appContext, frequent = smart)
                TripModeController.runAuto(appContext, settings)?.let { showToast(it.message) }
            }
        }
    }

    override fun setTripAutoMode(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripAutoMode(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setTripSmartMode(enabled: Boolean) {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            showToast(TripModeController.setSmartMode(appContext, settings, enabled, lang).message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    override fun setTripLook(look: TripLook) {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            TripModeController.setLook(appContext, settings, look, lang)?.let { if (!it.success) showToast(it.message) }
        }
    }

    override fun requestTripModeTile() {
        runCatching {
            TripModeTileService.requestAdd(appContext) { result ->
                val message = when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "クイック設定に「旅行モード」を追加しました"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "クイック設定に追加済みです"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
                    else -> TILE_MANUAL_HINT
                }
                message?.let { showToast(it) }
            }
        }.onFailure { showToast(TILE_MANUAL_HINT) }
    }

    override fun setTripAppTheme(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripAppTheme(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun refreshSystemTripStatus() {
        if (!ShizukuManager.isConnected()) {
            showToast("Shizuku未接続のため端末ステータスを取得できません")
            return
        }
        viewModelScope.launch {
            ShizukuManager.fetchSystemTripStatus(appContext, currentLanguage()).onFailure { err ->
                showToast("端末状態の取得に失敗しました: ${err.message ?: "-"}")
            }
        }
    }

    override fun setTripKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripKeepScreenOn(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setExpLowPowerGlass(enabled: Boolean) {
        viewModelScope.launch {
            settings.setExpLowPowerGlass(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setExpDepartureBufferRadar(enabled: Boolean) {
        viewModelScope.launch {
            settings.setExpDepartureBufferRadar(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun runPreTripAuditAndRepair(autoRepair: Boolean) {
        val travelId = uiState.value.activePlan?.id
        if (travelId == null) {
            showToast("診断する旅行プランを選択してください")
            return
        }
        viewModelScope.launch {
            if (!autoRepair) {
                val report = TripModeEngine.runPreTripReadinessAudit(
                    plan = uiState.value.activePlan,
                    timeline = uiState.value.timeline,
                    checklist = uiState.value.checklist,
                    foodPlans = uiState.value.foodPlans
                )
                showToast("出発前診断: スコア ${report.score}/100（${report.issues.size}項目チェック済）")
                return@launch
            }
            var fixedOrderCount = 0
            var removedDupCount = 0
            timelineMutex.withLock {
                val currentItems = repo.dao.getTimelineForTravel(travelId).first()
                val repaired = TripAnalyticsEngine.repairLegacyTimelineSortOrders(currentItems)
                if (repaired.any { it != currentItems.find { c -> c.id == it.id } }) {
                    fixedOrderCount = currentItems.count { it.sortOrder <= 0 }
                    repaired.forEach { repo.dao.updateTimelineItem(it) }
                }
                removedDupCount = repo.deduplicate(travelId)
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(
                if (fixedOrderCount > 0 || removedDupCount > 0) {
                    "自動修復完了: 並び順${fixedOrderCount}件 / 重複${removedDupCount}件を整理しました"
                } else {
                    "出発前チェック完了: 修復が必要なデータはありませんでした"
                }
            )
        }
    }

    fun installAppUpdateViaShizuku(release: GitHubReleaseInfo) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (!ShizukuManager.isConnected()) {
            AppUpdateManager.syncLockState(appContext, lang)
            showToast(s.services.toastUpdateRequiresShizuku)
            return
        }
        val current = AppUpdateManager.updateState.value
        if (current is AppUpdateUiState.Downloading ||
            current is AppUpdateUiState.Verifying ||
            current is AppUpdateUiState.InstallingViaShizuku
        ) {
            return
        }
        viewModelScope.launch {
            val result = AppUpdateManager.downloadAndInstallViaShizuku(appContext, release, lang)
            when (result) {
                is AppUpdateUiState.Installed -> showToast(s.services.toastUpdateInstalledFmt.format(release.tagName))
                is AppUpdateUiState.Error -> showToast(s.services.toastUpdateErrorFmt.format(result.message))
                is AppUpdateUiState.LockedRequiresShizuku -> showToast(s.services.toastUpdateAbortedShizuku)
                else -> Unit
            }
        }
    }

    // Members, Dynamic Onsen, Checklist, Budget, Expenses, Food, Wish, Notes, Rooms, Chat, Photos, Stamps
    override fun addMember(name: String, role: String, avatar: String, colorHex: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.care.toastEnterMemberName)
            return
        }
        viewModelScope.launch {
            val code = "m_${UUID.randomUUID().toString().take(8)}"
            repo.dao.insertMember(
                Member(
                    code = code,
                    name = name.trim(),
                    role = role,
                    avatar = avatar.ifBlank { "avatar_member" },
                    colorHex = colorHex
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastMemberAddedFmt.format(name.trim()))
        }
    }

    override fun deleteMember(member: Member) {
        viewModelScope.launch {
            repo.dao.deleteOnsenPlansForMember(member.code)
            repo.dao.deleteMember(member)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun adjustOnsenCount(memberCode: String, bathType: String, delta: Int) {
        val travelId = resolveActiveTravelId() ?: return
        val bathTypes = uiState.value.prefs.customBathTypes.ifEmpty { listOf("内湯", "露天") }
        viewModelScope.launch {
            val existing = repo.getOnsenPlans(travelId).first().find { it.memberCode == memberCode }
                ?: OnsenPlan(
                    travelId = travelId,
                    memberCode = memberCode,
                    totalTimes = 0,
                    typeATimes = 0,
                    typeBTimes = 0
                )
            val updated = existing.withAdjustedBathCount(bathType, delta, bathTypes)
            repo.dao.insertOnsenPlan(updated)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addBathType(rawName: String) {
        val s = currentStrings()
        val cleaned = rawName.trim()
        if (cleaned.isBlank()) {
            showToast(s.services.toastEnterBathType)
            return
        }
        val current = uiState.value.prefs.customBathTypes
        if (current.any { it.equals(cleaned, ignoreCase = true) }) {
            showToast(s.services.toastBathTypeExistsFmt.format(cleaned))
            return
        }
        viewModelScope.launch {
            settings.setCustomBathTypes(current + cleaned)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastBathTypeAddedFmt.format(cleaned))
        }
    }

    override fun deleteBathType(bathType: String) {
        val s = currentStrings()
        val current = uiState.value.prefs.customBathTypes
        if (current.size <= 1) {
            showToast(s.services.toastBathTypeMinOne)
            return
        }
        val remaining = current.filterNot { it == bathType }
        viewModelScope.launch {
            settings.setCustomBathTypes(remaining)
            val allPlans = repo.dao.getAllOnsenPlansOnce()
            allPlans.forEach { op ->
                val cleaned = op.withoutBathType(bathType, remaining)
                repo.dao.updateOnsenPlan(cleaned)
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastBathTypeDeletedFmt.format(bathType))
        }
    }

    override fun addChecklistItem(name: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.itinerary.toastEnterItemName)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = name.trim()))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
        }
    }

    override fun toggleChecklistItem(item: ChecklistItem) {
        markPlanDirty(item.travelId)
        viewModelScope.launch {
            repo.dao.updateChecklistItem(item.copy(isChecked = !item.isChecked))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(item.travelId)
        }
    }

    override fun deleteChecklistItem(item: ChecklistItem) {
        markPlanDirty(item.travelId)
        viewModelScope.launch {
            repo.dao.deleteChecklistItem(item)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(item.travelId)
        }
    }

    override fun generateSmartChecklistTemplate(preset: String) {
        val s = currentStrings()
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        val items = when (preset) {
            "乳幼児" -> s.services.checklistInfant
            "温泉" -> s.services.checklistOnsen
            "花火・夏" -> s.services.checklistSummer
            else -> s.services.checklistBasic
        }
        viewModelScope.launch {
            var added = 0
            items.forEach {
                if (repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = it))) added++
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
            showToast(s.services.toastPackingAddedFmt.format(added))
        }
    }

    override fun updateBudget(budget: TravelBudget) {
        val syncTarget = if (budget.travelId > 0) budget.travelId else resolveActiveTravelId()
        if (syncTarget != null) markPlanDirty(syncTarget)
        viewModelScope.launch {
            val travelId = if (budget.travelId > 0) budget.travelId else (resolveActiveTravelId() ?: return@launch)
            repo.dao.insertBudget(budget.copy(travelId = travelId))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(currentStrings().services.toastBudgetUpdated)
        }
    }

    override fun addExpense(title: String, amount: Long, paidBy: String, splitFor: String, category: String) {
        val s = currentStrings()
        if (title.isBlank() || amount <= 0L) {
            showToast(s.wallet.toastEnterExpense)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.dao.insertExpense(
                ExpenseRecord(
                    travelId = travelId,
                    title = title.trim(),
                    amount = amount,
                    paidByMember = paidBy.ifBlank { resolveDefaultActorName() },
                    splitForMembers = splitFor,
                    category = category,
                    date = java.time.LocalDate.now().toString()
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(s.services.toastExpenseSavedFmt.format(amount))
        }
    }

    override fun deleteExpense(record: ExpenseRecord) {
        markPlanDirty(record.travelId)
        viewModelScope.launch {
            repo.dao.deleteExpense(record)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(record.travelId)
        }
    }

    override fun addFoodPlan(day: Int, mealType: String, restaurant: String, time: String, reserved: Boolean, note: String, cost: Long) {
        val s = currentStrings()
        if (restaurant.isBlank()) {
            showToast(s.food.toastEnterVenue)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.smartAddFood(
                FoodPlan(
                    travelId = travelId,
                    day = day.coerceIn(1, 99),
                    mealType = mealType,
                    restaurantName = restaurant.trim(),
                    time = time,
                    isReserved = reserved,
                    note = note,
                    cost = cost
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
        }
    }

    override fun toggleFoodReserved(food: FoodPlan) {
        markPlanDirty(food.travelId)
        viewModelScope.launch {
            repo.dao.updateFoodPlan(food.copy(isReserved = !food.isReserved))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(food.travelId)
        }
    }

    override fun deleteFoodPlan(food: FoodPlan) {
        markPlanDirty(food.travelId)
        viewModelScope.launch {
            repo.dao.deleteFoodPlan(food)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(food.travelId)
        }
    }

    override fun addWishPlace(name: String, category: String, area: String, priority: Int, note: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.wallet.toastEnterStampSpot)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.smartAddWish(
                WishPlace(travelId = travelId, name = name.trim(), category = category, area = area, priority = priority, note = note)
            )
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
        }
    }

    override fun toggleWishVisited(place: WishPlace) {
        markPlanDirty(place.travelId)
        viewModelScope.launch {
            repo.dao.updateWishPlace(place.copy(isVisited = !place.isVisited))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(place.travelId)
        }
    }

    override fun deleteWishPlace(place: WishPlace) {
        markPlanDirty(place.travelId)
        viewModelScope.launch {
            repo.dao.deleteWishPlace(place)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(place.travelId)
        }
    }

    override fun addStickyNote(author: String, content: String, colorHex: String, emoji: String) {
        val s = currentStrings()
        if (content.isBlank()) {
            showToast(s.collab.toastEnterSticky)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.dao.insertStickyNote(
                StickyNote(
                    travelId = travelId,
                    author = author.ifBlank { resolveDefaultActorName() },
                    content = content.trim(),
                    colorHex = colorHex,
                    stickerEmoji = emoji.ifBlank { "pin" }
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
        }
    }

    override fun deleteStickyNote(note: StickyNote) {
        markPlanDirty(note.travelId)
        viewModelScope.launch {
            repo.dao.deleteStickyNote(note)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(note.travelId)
        }
    }

    override fun addRoomAllocation(roomNum: String, roomName: String, members: String, note: String) {
        val s = currentStrings()
        if (roomNum.isBlank() || members.isBlank()) {
            showToast(s.collab.toastEnterRoomMembers)
            return
        }
        val travelId = resolveActiveTravelId() ?: return
        markPlanDirty(travelId)
        viewModelScope.launch {
            repo.dao.insertRoomAllocation(RoomAllocation(travelId = travelId, roomNumber = roomNum.trim(), roomName = roomName, members = members.trim(), note = note))
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
        }
    }

    override fun updateRoomAllocation(original: RoomAllocation, updated: RoomAllocation) {
        markPlanDirty(original.travelId)
        viewModelScope.launch {
            val saved = updated.copy(id = original.id, travelId = original.travelId)
            if (repo.dao.updateRoomAllocation(saved) == 0) {
                // A family sync re-creates rooms under new ids, so find the same room by its content.
                val current = repo.getRoomAllocations(original.travelId).first()
                    .find { it.copy(id = original.id) == original }
                if (current != null) {
                    repo.dao.updateRoomAllocation(saved.copy(id = current.id))
                } else {
                    repo.dao.insertRoomAllocation(saved.copy(id = 0))
                }
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(original.travelId)
        }
    }

    override fun deleteRoomAllocation(room: RoomAllocation) {
        markPlanDirty(room.travelId)
        viewModelScope.launch {
            repo.dao.deleteRoomAllocation(room)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(room.travelId)
        }
    }

    override fun sendChatMessage(sender: String, text: String) {
        if (text.isBlank()) return
        val travelId = resolveActiveTravelId() ?: return
        viewModelScope.launch {
            repo.dao.insertChatMessage(
                GroupChatMessage(
                    travelId = travelId,
                    sender = sender.ifBlank { resolveDefaultActorName() },
                    messageText = text.trim()
                )
            )
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addInvite(contact: String, role: String, permission: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (contact.isBlank()) {
            showToast(s.collab.toastEnterInvite)
            return
        }
        val code = FirestoreFamilySyncRepository.generateFamCode()
        viewModelScope.launch {
            repo.dao.insertGroupShareInvite(
                GroupShareInvite(
                    contactEmailOrPhone = contact.trim(),
                    invitedRole = role,
                    permission = permission,
                    status = "招待中",
                    inviteCode = code
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(inviteIssuedToast(code, lang))
        }
    }

    override fun redeemInviteCode(rawCode: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(rawCode)
        if (normalized.isBlank()) {
            showToast(s.collab.toastEnterFamCode)
            return
        }
        if (FirestoreFamilySyncRepository.isValidFamCode(normalized) && _googleAuthState.value.isSignedIn) {
            joinFamilyGroupByCode(normalized)
            return
        }
        viewModelScope.launch {
            val invites = repo.dao.getAllGroupShareInvites().first()
            val match = invites.find { it.inviteCode.equals(normalized, ignoreCase = true) }
            if (match != null) {
                repo.dao.updateGroupShareInvite(match.copy(status = "参加確定"))
                val existingMembers = repo.dao.getAllMembers().first()
                if (existingMembers.none { it.name == match.contactEmailOrPhone }) {
                    val code = "m_${UUID.randomUUID().toString().take(8)}"
                    repo.dao.insertMember(
                        Member(
                            code = code,
                            name = match.contactEmailOrPhone,
                            role = match.invitedRole,
                            avatar = "ticket",
                            colorHex = "#6366F1"
                        )
                    )
                }
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShioriSyncBridge.notifyAppRevision()
                scheduleFullCloudAutoBackup()
                showToast(inviteLocalJoinedToast(match.inviteCode, match.contactEmailOrPhone, lang))
            } else if (FirestoreFamilySyncRepository.isValidFamCode(normalized)) {
                showToast(s.services.toastJoinNeedAuthFmt.format(normalized))
            } else {
                showToast(s.services.toastInvalidFamCode)
            }
        }
    }

    override fun deleteInvite(invite: GroupShareInvite) {
        viewModelScope.launch {
            repo.dao.deleteGroupShareInvite(invite)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addStamp(title: String, category: String, icon: String, byName: String, memo: String) {
        val s = currentStrings()
        if (title.isBlank()) {
            showToast(s.wallet.toastEnterStampSpot)
            return
        }
        val travelId = resolveActiveTravelId() ?: run {
            showToast(s.services.toastNeedPlanFirst)
            return
        }
        viewModelScope.launch {
            repo.dao.insertStamp(
                TravelStamp(
                    travelId = travelId,
                    title = title.trim(),
                    spotCategory = category,
                    stampIcon = icon.ifBlank { "travel_onsen" },
                    stampedByName = byName.ifBlank { resolveDefaultActorName() },
                    memo = memo
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.CELEBRATE)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastStampAddedFmt.format(title.trim()))
        }
    }

    override fun deleteStamp(stamp: TravelStamp) {
        viewModelScope.launch {
            repo.dao.deleteStamp(stamp)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addPhotoUri(uriString: String) {
        val travelId = resolveActiveTravelId() ?: return
        viewModelScope.launch {
            repo.dao.insertPhoto(PhotoTaken.read(appContext, TravelPhoto(travelId = travelId, photoUri = uriString)))
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun readPhotoDetails() {
        viewModelScope.launch {
            repo.dao.getAllPhotosOnce().filter { it.takenAt.isEmpty() }.forEach { photo ->
                val read = PhotoTaken.read(appContext, photo)
                repo.dao.setPhotoTaken(read.id, read.takenAt, read.latitude, read.longitude)
            }
        }
    }

    override fun deletePhoto(photo: TravelPhoto) {
        viewModelScope.launch {
            repo.dao.deletePhoto(photo)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun buildTaxiQuotes(
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage
    ): List<TaxiProviderQuote> = TaxiDispatchService.buildQuotes(
        context = appContext,
        origin = origin,
        destination = destination,
        distanceKm = distanceKm,
        hasChildSeat = hasChildSeat,
        language = language
    )

    override fun recordTaxiBooking(quote: TaxiProviderQuote, origin: String, destination: String, hasChildSeat: Boolean) {
        val travelId = resolveActiveTravelId() ?: return
        val s = currentStrings()
        viewModelScope.launch {
            repo.dao.insertTaxiBooking(
                TaxiBooking(
                    travelId = travelId,
                    provider = quote.providerId,
                    origin = origin,
                    destination = destination,
                    estimatedFareJpy = quote.estimatedFareJpy,
                    estimatedMinutes = quote.estimatedMinutes,
                    vehicleType = quote.vehicleType,
                    hasChildSeat = hasChildSeat,
                    status = s.services.defaultTaxCalledStatus,
                    deepLinkUrl = quote.deepLinkUrl,
                    webFallbackUrl = quote.webFallbackUrl
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            TaxiDispatchService.launchDispatch(appContext, quote)
        }
    }

    // Care, Hydration, Health Passport, Capsules, Bingo, Crowd Spots, Extensions
    override fun addHydration(deltaMl: Int) {
        val lang = currentLanguage()
        viewModelScope.launch {
            val (before, after) = settings.addHydration(deltaMl)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (uiState.value.prefs.hydrationTargetMl in (before + 1)..after) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                val (alertTitle, alertBody) = hydrationGoalAlert(lang)
                AppNotificationHelper.showCareAlert(appContext, alertTitle, alertBody, language = lang)
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun pruneMealLog() {
        viewModelScope.launch { settings.pruneMealLog(System.currentTimeMillis()) }
    }

    override fun startMeal() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            settings.setMealStarted(now)
            MealPaceReceiver.schedule(appContext, now)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (!AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast("通知が許可されていないため、15分後のお知らせは届きません")
            }
        }
    }

    override fun logMeal(amount: MealAmount) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            MealPaceReceiver.cancel(appContext)
            settings.updateMealLog { MealGuard.add(it, amount, now) }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            showToast(MealGuard.status(settings.stateFlow.first().mealLogJson, 0L, now).title)
        }
    }

    override fun undoMeal() {
        viewModelScope.launch {
            MealPaceReceiver.cancel(appContext)
            val eating = MealGuard.isEating(settings.stateFlow.first().mealStartedAtMs, System.currentTimeMillis())
            settings.updateMealLog { if (eating) it else MealGuard.removeLast(it) }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun resetHydration() {
        viewModelScope.launch {
            settings.setHydration(0)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun updateChildTemp(memberName: String, newTemp: Float) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.childPassports.map {
                if (it.memberName == memberName) it.copy(latestTempC = newTemp) else it
            }
            settings.saveChildPassports(updated)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addTimeCapsule(title: String, openYear: Int, author: String, message: String) {
        val s = currentStrings()
        if (title.isBlank() || message.isBlank()) {
            showToast(s.wallet.toastEnterCapsule)
            return
        }
        viewModelScope.launch {
            val entry = TimeCapsuleEntry(
                id = "cap_${UUID.randomUUID()}",
                title = title.trim(),
                targetOpenYear = openYear.coerceIn(2025, 2100),
                author = author.ifBlank { resolveDefaultActorName() },
                message = message.trim(),
                memorySummary = uiState.value.activePlan?.title ?: s.services.defaultMilestoneTitle,
                createdAt = java.time.LocalDate.now().toString()
            )
            settings.saveTimeCapsules(listOf(entry) + uiState.value.prefs.timeCapsules)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastCapsuleSealedFmt.format(entry.targetOpenYear))
        }
    }

    override fun toggleBingoCell(index: Int) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.bingoItems.map {
                if (it.index == index) it.copy(isCompleted = !it.isCompleted) else it
            }
            settings.saveBingoItems(updated)
            val cleared = updated.find { it.index == index }?.isCompleted == true
            AppHapticsManager.play(appContext, if (cleared) HapticPattern.SUCCESS else HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addCustomRendezvousSpot(name: String, lat: Double, lon: Double, note: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.wallet.toastEnterStampSpot)
            return
        }
        viewModelScope.launch {
            val spot = RendezvousSpot(
                id = "custom_${UUID.randomUUID()}",
                name = name.trim(),
                category = "カスタム",
                latitude = lat,
                longitude = lon,
                note = note.ifBlank { s.services.defaultCustomSpotNote },
                iconEmoji = "pin"
            )
            settings.saveCustomSpots(listOf(spot) + uiState.value.prefs.customRendezvousSpots)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastSpotSavedFmt.format(name.trim()))
        }
    }

    override fun toggleExtension(id: String) {
        viewModelScope.launch {
            val cur = uiState.value.prefs.enabledExtensions.toMutableSet()
            if (cur.contains(id)) cur.remove(id) else cur.add(id)
            settings.saveEnabledExtensions(cur)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addCustomSticker(sticker: String) {
        if (sticker.isBlank()) {
            showToast(currentStrings().collab.toastEnterSticker)
            return
        }
        viewModelScope.launch {
            val list = (listOf(sticker.trim()) + uiState.value.prefs.customStickers).distinct()
            settings.saveCustomStickers(list)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun updateShioriConfig(templateId: Int, color: String, customTitle: String, stickersCsv: String) {
        viewModelScope.launch {
            settings.setShioriConfig(templateId, color, customTitle, stickersCsv)
            ShioriSyncBridge.notifyAppRevision()
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastShioriUpdated)
        }
    }

    // Real Gemini AI Chat & Memory (Gemini Helium default, switchable to Gemini 4 Hydrogen via Firebase AI Logic)
    override fun updateAiConfig(
        model: String,
        persona: String,
        temperature: Float,
        killSwitch: Boolean
    ) {
        val normalizedModel = GeminiService.normalizeModelName(model)
        viewModelScope.launch {
            settings.setAiConfig(normalizedModel, persona, temperature.coerceIn(0f, 1.3f), killSwitch)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addAgentMemory(category: String, key: String, value: String) {
        if (key.isBlank() || value.isBlank()) {
            showToast(agentMemoryInputRequiredToast(currentLanguage()))
            return
        }
        viewModelScope.launch {
            repo.dao.insertAgentMemory(AiAgentMemory(category = category, memoryKey = key.trim(), memoryValue = value.trim()))
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun deleteAgentMemory(memory: AiAgentMemory) {
        viewModelScope.launch {
            repo.dao.deleteAgentMemory(memory)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun clearAiChatHistory() {
        val s = currentStrings()
        _pendingAiProposals.value = emptyList()
        _aiMessages.value = listOf(
            AiChatBubble(
                isUser = false,
                text = s.services.greetingAiChat,
                isLiveApi = GeminiService.hasValidApiKey()
            )
        )
        showToast(s.services.toastAiReset)
    }

    override fun requestAiReadinessOptimization() {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val tripTitle = state.activePlan?.title ?: currentStrings(lang).appTitle
        val alertsText = state.healthReport.alerts
            .take(3)
            .joinToString("; ") { "${it.title}: ${it.detail}" }
            .ifBlank { "None" }
        val prompt = V61Translations.aiQuickFixPrompt(
            lang = lang,
            tripTitle = tripTitle,
            score = state.healthReport.readinessScore,
            alertsSummary = alertsText
        )
        sendAiPrompt(prompt)
    }

    override fun clearAiError() {
        _aiErrorMessage.value = null
    }

    override fun retryLastAiPrompt() {
        val last = lastAiPromptRequest ?: return
        _aiErrorMessage.value = null
        sendAiPrompt(last.first, last.second)
    }

    override fun requestStructuredItineraryPlan(daysCount: Int, styleHint: String) {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = currentStrings(lang)
        if (_isAiThinking.value) {
            showToast(s.services.toastAiBusy)
            return
        }
        if (state.prefs.aiKillSwitchActive) {
            showToast(s.services.toastAiKillSwitch)
            return
        }
        val contextText = buildString {
            state.activePlan?.let { plan ->
                appendLine("Trip: ${plan.title}, Destination: ${plan.destinations}, Duration: ${plan.days}, Transport: ${plan.transport}, Lodging: ${plan.accommodation}, Start: ${plan.startDateString}")
            }
            appendLine("Members: ${state.members.joinToString { "${it.name}(${it.role})" }}")
        }
        _aiErrorMessage.value = null
        _aiStreamingText.value = V70Translations.forLanguage(lang).aiStreamingBadge
        _isAiThinking.value = true
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        viewModelScope.launch {
            try {
                GeminiService.generateStructuredTripPlan(
                    tripContext = contextText,
                    daysCount = daysCount.coerceIn(1, 7),
                    styleHint = styleHint,
                    memories = state.agentMemories,
                    language = lang,
                    modelName = GeminiService.normalizeModelName(state.prefs.aiModel)
                ).onSuccess { (summary, proposals) ->
                    val display = summary.ifBlank { V70Translations.forLanguage(lang).aiStructuredPlanBtn }
                    _aiMessages.value = _aiMessages.value + AiChatBubble(
                        isUser = false,
                        text = display,
                        isLiveApi = true,
                        proposals = proposals
                    )
                    if (proposals.isNotEmpty()) {
                        _pendingAiProposals.value = proposals
                    }
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: s.services.syncErrorShort
                    _aiErrorMessage.value = msg
                    AppDiagnosticsLog.error(DiagnosticCategory.AI, "Structured JSON plan failed: $msg")
                }
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun scanReceiptAndProposeExpense(imageBase64: String) {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = currentStrings(lang)
        if (_isAiThinking.value) {
            showToast(s.services.toastAiBusy)
            return
        }
        if (state.prefs.aiKillSwitchActive) {
            showToast(s.services.toastAiKillSwitch)
            return
        }
        val planContext = state.activePlan?.let { "${it.title} (${it.destinations})" } ?: s.appTitle
        _aiErrorMessage.value = null
        _aiStreamingText.value = V70Translations.forLanguage(lang).aiReceiptPromptHint
        _isAiThinking.value = true
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        viewModelScope.launch {
            try {
                GeminiService.analyzeReceiptImage(
                    imageBase64 = imageBase64,
                    tripContext = planContext,
                    language = lang,
                    modelName = GeminiService.normalizeModelName(state.prefs.aiModel)
                ).onSuccess { (summary, proposal) ->
                    _aiMessages.value = _aiMessages.value + AiChatBubble(
                        isUser = false,
                        text = summary,
                        isLiveApi = true,
                        proposals = listOf(proposal)
                    )
                    _pendingAiProposals.value = listOf(proposal)
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: s.services.syncErrorShort
                    _aiErrorMessage.value = msg
                    AppDiagnosticsLog.error(DiagnosticCategory.AI, "Receipt OCR failed: $msg")
                }
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun sendAiPrompt(prompt: String, imageBase64: String?) {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = currentStrings(lang)
        if (_isAiThinking.value) {
            showToast(s.services.toastAiBusy)
            return
        }
        if (state.prefs.aiKillSwitchActive) {
            showToast(s.services.toastAiKillSwitch)
            return
        }
        if (prompt.isBlank() && imageBase64 == null) return

        lastAiPromptRequest = prompt to imageBase64
        _aiErrorMessage.value = null
        _aiStreamingText.value = ""

        val historyBeforePrompt = _aiMessages.value
            .drop(1)
            .takeLast(10)
            .map { AiHistoryTurn(isUser = it.isUser, text = it.text) }
        val resolvedLangTag = AppLanguage.resolveEffective(lang).bcp47Tag.ifBlank { "en" }

        val displayUser = if (imageBase64 != null) "[Photo] $prompt" else prompt
        val streamBubbleId = System.nanoTime()
        _aiMessages.value = _aiMessages.value + AiChatBubble(isUser = true, text = displayUser)
        _isAiThinking.value = true
        AppHapticsManager.play(appContext, HapticPattern.TICK)

        viewModelScope.launch {
            try {
                val plan = state.activePlan
                val budgetTotal = (state.budget?.let {
                    it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
                } ?: 0L)
                val spentTotal = state.expenses.sumOf { it.amount }
                val packedDone = state.checklist.count { it.isChecked }
                val alertsText = state.healthReport.alerts.take(4).joinToString(" | ") { it.title }
                val contextText = buildString {
                    if (plan != null) {
                        appendLine("Trip: ${plan.title}, Destination: ${plan.destinations}, Duration: ${plan.days}, Transport: ${plan.transport}, Lodging: ${plan.accommodation}, Start: ${plan.startDateString}")
                    }
                    appendLine("Members: ${state.members.joinToString { "${it.name}(${it.role})" }}")
                    appendLine("Stats: timeline=${state.timeline.size}, packing=$packedDone/${state.checklist.size}, meals=${state.foodPlans.size}, budget=$budgetTotal, spent=$spentTotal")
                    appendLine("Readiness: ${state.healthReport.readinessScore}/100 (Rank ${state.healthReport.readinessGrade}), Alerts=[$alertsText]")
                }

                val reply = GeminiService.chatWithTravelAgentStream(
                    userMessage = prompt.ifBlank { "Analyze this photo for family travel tips, accessibility, and suggested itinerary stops." },
                    modelName = GeminiService.normalizeModelName(state.prefs.aiModel),
                    persona = state.prefs.aiPersona,
                    temperature = state.prefs.aiTemperature,
                    planContext = contextText,
                    memories = state.agentMemories,
                    imageBase64 = imageBase64,
                    chatHistory = historyBeforePrompt,
                    languageTag = resolvedLangTag,
                    language = lang,
                    onPartialText = { partialText ->
                        _aiStreamingText.value = partialText
                        val current = _aiMessages.value
                        val exists = current.any { it.id == streamBubbleId }
                        _aiMessages.value = if (exists) {
                            current.map { b -> if (b.id == streamBubbleId) b.copy(text = partialText) else b }
                        } else {
                            current + AiChatBubble(
                                id = streamBubbleId,
                                isUser = false,
                                text = partialText,
                                isLiveApi = true
                            )
                        }
                    }
                )
                if (reply.errorMessage != null) {
                    _aiErrorMessage.value = reply.errorMessage
                    _aiMessages.value = _aiMessages.value.filterNot { it.id == streamBubbleId }
                    AppDiagnosticsLog.error(DiagnosticCategory.AI, "AI prompt returned error: ${reply.errorMessage}")
                } else {
                    val finalBubble = AiChatBubble(
                        id = streamBubbleId,
                        isUser = false,
                        text = reply.displayText,
                        isLiveApi = reply.isLiveApi,
                        proposals = reply.proposals
                    )
                    val current = _aiMessages.value
                    _aiMessages.value = if (current.any { it.id == streamBubbleId }) {
                        current.map { b -> if (b.id == streamBubbleId) finalBubble else b }
                    } else {
                        current + finalBubble
                    }
                    if (reply.proposals.isNotEmpty()) {
                        _pendingAiProposals.value = reply.proposals
                    }
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                val errText = e.localizedMessage ?: s.services.syncErrorShort
                _aiErrorMessage.value = errText
                _aiMessages.value = _aiMessages.value.filterNot { it.id == streamBubbleId }
                AppDiagnosticsLog.error(DiagnosticCategory.AI, "AI prompt failed: ${e.message}")
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun dismissPendingProposals() {
        _pendingAiProposals.value = emptyList()
    }

    private suspend fun applySingleProposalInternal(travelId: Int, p: AiActionProposal): Boolean {
        val cleanTitle = p.title.trim()
        if (cleanTitle.isBlank()) return false
        return when (p.type.uppercase()) {
            "ADD_TIMELINE" -> repo.smartAddTimeline(
                TimelineItem(
                    travelId = travelId,
                    day = p.day.coerceAtLeast(1),
                    time = p.time.ifBlank { "12:00" },
                    activity = cleanTitle,
                    note = p.note
                )
            )
            "ADD_CHECKLIST" -> repo.smartAddChecklist(
                ChecklistItem(travelId = travelId, name = cleanTitle)
            )
            "ADD_FOOD" -> repo.smartAddFood(
                FoodPlan(
                    travelId = travelId,
                    day = p.day.coerceAtLeast(1),
                    mealType = V61Translations.normalizeFoodMealType(p.category),
                    restaurantName = cleanTitle,
                    note = p.note
                )
            )
            "ADD_WISH" -> repo.smartAddWish(
                WishPlace(
                    travelId = travelId,
                    name = cleanTitle,
                    category = V61Translations.normalizeWishCategory(p.category),
                    note = p.note
                )
            )
            "ADD_EXPENSE" -> {
                val payer = resolveDefaultActorName()
                repo.dao.insertExpense(
                    ExpenseRecord(
                        travelId = travelId,
                        title = if (p.note.isNotBlank()) "$cleanTitle (${p.note})" else cleanTitle,
                        amount = p.amount.coerceAtLeast(0L),
                        paidByMember = payer,
                        category = V61Translations.normalizeExpenseCategory(p.category),
                        date = java.time.LocalDate.now().toString()
                    )
                )
                true
            }
            "SAVE_MEMORY" -> {
                repo.dao.insertAgentMemory(
                    AiAgentMemory(
                        category = p.category.ifBlank { "FAMILY_PREFERENCE" },
                        memoryKey = p.title,
                        memoryValue = p.note.ifBlank { p.title }
                    )
                )
                true
            }
            else -> false
        }
    }

    override fun applySingleAiProposal(proposal: AiActionProposal) {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = currentStrings()
        viewModelScope.launch {
            val added = applySingleProposalInternal(travelId, proposal)
            _pendingAiProposals.value = _pendingAiProposals.value.filterNot { it == proposal }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(
                if (added) s.services.toastAiAppliedSingleFmt.format(proposal.title)
                else s.services.toastAiDuplicateSingleFmt.format(proposal.title)
            )
        }
    }

    override fun applyAiProposals(proposals: List<AiActionProposal>) {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = currentStrings()
        viewModelScope.launch {
            var count = 0
            proposals.forEach { p ->
                if (applySingleProposalInternal(travelId, p)) count++
            }
            _pendingAiProposals.value = emptyList()
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(s.services.toastAiAppliedMultiFmt.format(count))
        }
    }

    override fun importPortableBundles(bundles: List<ShioriPortableBundle>) {
        if (bundles.isEmpty()) return
        val lang = currentLanguage()
        viewModelScope.launch {
            var lastNewId = -1
            bundles.forEach { bundle ->
                val newSyncId = UUID.randomUUID().toString()
                val newId = repo.dao.insertTravelPlan(
                    bundle.plan.copy(
                        id = 0,
                        syncId = newSyncId,
                        timestamp = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                ).toInt()
                TripAnalyticsEngine.repairLegacyTimelineSortOrders(bundle.timeline)
                    .forEach { repo.dao.insertTimelineItem(it.copy(id = 0, travelId = newId)) }
                bundle.checklist.forEach { repo.dao.insertChecklistItem(it.copy(id = 0, travelId = newId)) }
                bundle.foodPlans.forEach { repo.dao.insertFoodPlan(it.copy(id = 0, travelId = newId)) }
                bundle.wishPlaces.forEach { repo.dao.insertWishPlace(it.copy(id = 0, travelId = newId)) }
                bundle.budget?.let { repo.dao.insertBudget(it.copy(travelId = newId)) }
                lastNewId = newId
            }
            if (lastNewId > 0) selectPlan(lastNewId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(portableImportDoneToast(bundles, lang))
        }
    }

    override fun importExternalFileContent(fileName: String, textContent: String?, imageBase64: String?) {
        val lang = currentLanguage()
        val v70 = V70Translations.forLanguage(lang)
        val lower = fileName.trim().lowercase()
        when {
            lower.endsWith(".json") && !textContent.isNullOrBlank() -> {
                CloudShareCodeManager.importAnyFromJson(textContent, lang)
                    .onSuccess { bundles ->
                        if (bundles.isEmpty()) showToast(v70.desktopUnsupportedFile)
                        else importPortableBundles(bundles)
                    }
                    .onFailure { showToast(v70.desktopUnsupportedFile) }
            }
            lower.endsWith(".ics") && !textContent.isNullOrBlank() -> {
                val tid = resolveActiveTravelId() ?: return
                val parsed = TripAnalyticsEngine.parseIcsEventsToTimeline(textContent, tid)
                if (parsed.isEmpty()) {
                    showToast(v70.desktopUnsupportedFile)
                } else {
                    markPlanDirty(tid)
                    viewModelScope.launch {
                        timelineMutex.withLock {
                            val current = repo.getTimeline(tid).first()
                            ShioriSyncBridge.pushUndoSnapshot(tid, current)
                            parsed.forEach { repo.smartAddTimeline(it) }
                        }
                        ShioriSyncBridge.notifyAppRevision()
                        scheduleCloudSync(tid)
                        showToast(v70.desktopFileImportedFmt.format(fileName))
                    }
                }
            }
            !imageBase64.isNullOrBlank() -> {
                scanReceiptAndProposeExpense(imageBase64)
                showToast(v70.desktopFileImportedFmt.format(fileName))
            }
            else -> showToast(v70.desktopUnsupportedFile)
        }
    }

    override fun deduplicateCurrentTrip() {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = currentStrings()
        viewModelScope.launch {
            val removed = repo.deduplicate(travelId)
            ShioriSyncBridge.notifyAppRevision()
            scheduleCloudSync(travelId)
            showToast(
                if (removed > 0) s.services.toastDeduplicateDoneFmt.format(removed)
                else s.services.toastDeduplicateNone
            )
        }
    }

    // =========================================================================
    // Shiori Print Booklet & AI-Coded Shiori Studio
    // =========================================================================
    override fun buildActiveShioriSnapshot(): ShioriTripSnapshot {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = AppLocalization.stringsFor(lang)
        val plan = state.activePlan ?: TravelPlan(
            id = 0,
            title = s.appTitle,
            destinations = s.services.defaultPlanDest,
            year = java.time.LocalDate.now().year.toString(),
            days = s.services.defaultPlanDays,
            transport = s.services.defaultPlanUnset,
            accommodation = s.services.defaultPlanUnset,
            reservationStatus = "計画中",
            memo = ""
        )
        val rawSpots = if (state.prefs.customRendezvousSpots.isNotEmpty()) {
            TravelCatalogs.defaultCrowdRendezvousSpots + state.prefs.customRendezvousSpots
        } else {
            TravelCatalogs.defaultCrowdRendezvousSpots
        }
        val spots = com.example.core.i18n.CatalogTranslationsC.localizedRendezvousSpots(rawSpots, lang)
        return ShioriTripSnapshot(
            plan = plan,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            wishPlaces = state.wishPlaces,
            members = state.members,
            roomAllocations = state.roomAllocations,
            stickyNotes = state.stickyNotes,
            budget = state.budget,
            expenses = state.expenses,
            settlement = state.settlementSummary,
            rendezvousSpots = spots,
            bingoItems = state.prefs.bingoItems,
            familyGroupCode = activeFamilyGroup.value?.inviteCode ?: state.prefs.activeFamilyGroupCode
        )
    }

    override suspend fun generateAiCodedShiori(
        stylePrompt: String,
        paperSize: ShioriPaperSize,
        inkSaver: Boolean
    ): AiCodedShioriResult {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = AppLocalization.stringsFor(lang)
        if (state.prefs.aiKillSwitchActive) {
            return AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = s.services.toastAiKillSwitch
            )
        }
        if (_isGeneratingAiShiori.value) {
            return AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = s.services.toastAiBusy
            )
        }
        _isGeneratingAiShiori.value = true
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        return try {
            val snapshot = buildActiveShioriSnapshot()
            val tripContext = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot, lang)
            val result = GeminiService.generateCodedShioriHtml(
                tripContext = tripContext,
                stylePrompt = stylePrompt,
                paperSizeLabel = paperSize.cssPageRule,
                inkSaver = inkSaver,
                modelName = GeminiService.normalizeModelName(state.prefs.aiModel),
                temperature = state.prefs.aiTemperature,
                language = lang
            )
            if (result.errorMessage == null && result.html.isNotBlank()) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            }
            result
        } finally {
            _isGeneratingAiShiori.value = false
        }
    }

    override suspend fun refineAiCodedShiori(
        currentHtml: String,
        instruction: String
    ): AiCodedShioriResult {
        val state = uiState.value
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val s = AppLocalization.stringsFor(lang)
        if (state.prefs.aiKillSwitchActive) {
            return AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = s.services.toastAiKillSwitch
            )
        }
        if (instruction.isBlank()) {
            return AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = refinePromptRequiredToast(lang)
            )
        }
        if (_isGeneratingAiShiori.value) {
            return AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = s.services.toastAiBusy
            )
        }
        _isGeneratingAiShiori.value = true
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        return try {
            val snapshot = buildActiveShioriSnapshot()
            val tripContext = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot, lang)
            val result = GeminiService.refineCodedShioriHtml(
                currentHtml = currentHtml,
                refinementPrompt = instruction,
                tripContext = tripContext,
                modelName = GeminiService.normalizeModelName(state.prefs.aiModel),
                temperature = (state.prefs.aiTemperature * 0.85f).coerceIn(0.2f, 1.0f),
                language = lang
            )
            if (result.errorMessage == null && result.html.isNotBlank()) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            }
            result
        } finally {
            _isGeneratingAiShiori.value = false
        }
    }

    override fun saveShioriEdition(
        title: String,
        mode: String,
        stylePrompt: String,
        htmlContent: String
    ) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val safeHtml = ShioriHtmlSanitizer.sanitize(htmlContent, title, language = lang)
        val planId = uiState.value.activePlan?.id ?: 0
        val cleanTitle = title.trim().ifBlank { uiState.value.activePlan?.title ?: s.appTitle }.take(64)
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val edition = SavedShioriEdition(
                id = "shiori_${UUID.randomUUID().toString().take(8)}",
                planId = planId,
                title = cleanTitle,
                mode = mode,
                stylePrompt = stylePrompt.take(300),
                htmlContent = safeHtml,
                createdAt = now,
                updatedAt = now
            )
            val updated = listOf(edition) + uiState.value.prefs.savedShioriEditions
            settings.saveShioriEditions(updated)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastShioriSavedFmt.format(cleanTitle))
        }
    }

    override fun deleteShioriEdition(id: String) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.savedShioriEditions.filterNot { it.id == id }
            settings.saveShioriEditions(updated)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastShioriDeleted)
        }
    }

    override fun addTripToCalendar(plan: TravelPlan): Boolean {
        return CalendarIntegrationHelper.launchAddToGoogleCalendar(appContext, plan, currentLanguage())
    }

    override fun launchExternalMapNavigation(
        lat: Double,
        lon: Double,
        destinationQuery: String,
        turnByTurn: Boolean
    ): Boolean {
        val encoded = Uri.encode(destinationQuery.ifBlank { "$lat,$lon" })
        if (turnByTurn) {
            val navOk = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (navOk) return true
        }
        val geoOk = runCatching {
            val geoUri = if (lat != 0.0 || lon != 0.0) {
                Uri.parse("geo:$lat,$lon?q=$encoded")
            } else {
                Uri.parse("geo:0,0?q=$encoded")
            }
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (geoOk) return true
        return ExternalBrowserHelper.launchSystemBrowser(
            appContext,
            "https://www.google.com/maps/search/?api=1&query=$encoded"
        )
    }

    override fun openInRespectingBrowser(
        title: String,
        url: String,
        onOpenInApp: (String, String) -> Unit
    ) {
        ExternalBrowserHelper.openUrl(
            context = appContext,
            title = title,
            url = url,
            prefs = uiState.value.prefs,
            onOpenInApp = onOpenInApp,
            onFeedback = { msg -> showToast(msg) },
            language = currentLanguage()
        )
    }

    private fun currentLanguage(): AppLanguage =
        AppLanguage.fromCode(uiState.value.prefs.appLanguageCode)

    private fun currentStrings(lang: AppLanguage = currentLanguage()): AppStrings =
        AppLocalization.stringsFor(lang)

    private fun defaultCityQuery(lang: AppLanguage): String =
        if (AppLanguage.resolveEffective(lang) == AppLanguage.JA) "東京" else "Tokyo"

    private fun defaultStationName(lang: AppLanguage): String =
        if (AppLanguage.resolveEffective(lang) == AppLanguage.JA) "東京駅" else "Tokyo Station"

    private fun sharedCopySuffix(lang: AppLanguage): String = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "(共有コピー)"
        AppLanguage.EN, AppLanguage.SYSTEM -> "(Shared Copy)"
        AppLanguage.ZH_CN -> "(共享副本)"
        AppLanguage.ZH_TW -> "(共享複本)"
        AppLanguage.KO -> "(공유 사본)"
        AppLanguage.ES -> "(Copia compartida)"
        AppLanguage.FR -> "(Copie partagée)"
        AppLanguage.DE -> "(Geteilte Kopie)"
        AppLanguage.PT -> "(Cópia compartilhada)"
    }

    private fun hydrationGoalAlert(lang: AppLanguage): Pair<String, String> = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "本日の水分補給目標を達成！" to "熱中症対策バッチリです。"
        AppLanguage.EN, AppLanguage.SYSTEM -> "Daily hydration goal reached!" to "Great job keeping everyone hydrated."
        AppLanguage.ZH_CN -> "已达成今日饮水目标！" to "补水防暑做得非常棒。"
        AppLanguage.ZH_TW -> "已達成今日飲水目標！" to "補水防暑做得非常棒。"
        AppLanguage.KO -> "오늘의 수분 섭취 목표 달성!" to "수분 보충을 잘 지키고 있어요."
        AppLanguage.ES -> "Objetivo diario de hidratación logrado" to "Buen trabajo cuidando la hidratación familiar."
        AppLanguage.FR -> "Objectif d'hydratation quotidien atteint" to "Bravo pour cette bonne hydratation en famille."
        AppLanguage.DE -> "Tagesziel für Flüssigkeitszufuhr erreicht" to "Gut gemacht bei der Familienhydratation."
        AppLanguage.PT -> "Meta diária de hidratação atingida" to "Ótimo trabalho mantendo a família hidratada."
    }

    private fun inviteIssuedToast(code: String, lang: AppLanguage): String = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> "家族招待コード「$code」を発行しました"
        AppLanguage.EN, AppLanguage.SYSTEM -> "Issued family invite code \"$code\""
        AppLanguage.ZH_CN -> "已生成家庭邀请码「$code」"
        AppLanguage.ZH_TW -> "已產生家庭邀請碼「$code」"
        AppLanguage.KO -> "가족 초대 코드 \"$code\"가 발급되었습니다"
        AppLanguage.ES -> "Código de invitación «$code» emitido"
        AppLanguage.FR -> "Code d'invitation « $code » généré"
        AppLanguage.DE -> "Einladungscode „$code“ erstellt"
        AppLanguage.PT -> "Código de convite \"$code\" gerado"
    }

    private fun inviteLocalJoinedToast(code: String, contact: String, lang: AppLanguage): String =
        when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "招待コード $code ($contact) で参加確定しました！"
            AppLanguage.EN, AppLanguage.SYSTEM -> "Confirmed invite $code ($contact)!"
            AppLanguage.ZH_CN -> "已通过邀请码 $code ($contact) 确认加入！"
            AppLanguage.ZH_TW -> "已透過邀請碼 $code ($contact) 確認加入！"
            AppLanguage.KO -> "초대 코드 $code ($contact) 참여가 확정되었습니다!"
            AppLanguage.ES -> "Invitación $code ($contact) confirmada"
            AppLanguage.FR -> "Invitation $code ($contact) confirmée"
            AppLanguage.DE -> "Einladung $code ($contact) bestätigt"
            AppLanguage.PT -> "Convite $code ($contact) confirmado"
        }

    private fun agentMemoryInputRequiredToast(lang: AppLanguage): String =
        when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "項目と内容の両方を入力してください"
            AppLanguage.EN, AppLanguage.SYSTEM -> "Enter both key and value"
            AppLanguage.ZH_CN -> "请同时输入项目名和内容"
            AppLanguage.ZH_TW -> "請同時輸入項目名與內容"
            AppLanguage.KO -> "항목과 내용을 모두 입력하세요"
            AppLanguage.ES -> "Introduce tanto la clave como el valor"
            AppLanguage.FR -> "Saisissez la clé et la valeur"
            AppLanguage.DE -> "Bitte Schlüssel und Wert eingeben"
            AppLanguage.PT -> "Informe a chave e o conteúdo"
        }

    private fun refinePromptRequiredToast(lang: AppLanguage): String =
        when (AppLanguage.resolveEffective(lang)) {
            AppLanguage.JA -> "修正内容を入力してください。"
            AppLanguage.EN, AppLanguage.SYSTEM -> "Please enter refinement instructions."
            AppLanguage.ZH_CN -> "请输入修改要求。"
            AppLanguage.ZH_TW -> "請輸入修改需求。"
            AppLanguage.KO -> "수정할 내용을 입력하세요."
            AppLanguage.ES -> "Introduce las instrucciones de mejora."
            AppLanguage.FR -> "Saisissez vos instructions d'amélioration."
            AppLanguage.DE -> "Bitte Änderungswünsche eingeben."
            AppLanguage.PT -> "Digite as instruções de ajuste."
        }

    private fun portableImportDoneToast(bundles: List<ShioriPortableBundle>, lang: AppLanguage): String =
        if (bundles.size == 1) {
            val title = bundles.first().plan.title
            when (AppLanguage.resolveEffective(lang)) {
                AppLanguage.JA -> "「$title」をインポートしました！"
                AppLanguage.EN, AppLanguage.SYSTEM -> "Imported \"$title\"!"
                AppLanguage.ZH_CN -> "已导入「$title」！"
                AppLanguage.ZH_TW -> "已匯入「$title」！"
                AppLanguage.KO -> "\"$title\" 일정을 가져왔습니다!"
                AppLanguage.ES -> "¡«$title» importado!"
                AppLanguage.FR -> "« $title » importé !"
                AppLanguage.DE -> "„$title“ importiert!"
                AppLanguage.PT -> "\"$title\" importado!"
            }
        } else {
            val count = bundles.size
            when (AppLanguage.resolveEffective(lang)) {
                AppLanguage.JA -> "${count}件の旅行プランをまとめてインポートしました！"
                AppLanguage.EN, AppLanguage.SYSTEM -> "Imported $count trip plans!"
                AppLanguage.ZH_CN -> "已批量导入 $count 份旅行计划！"
                AppLanguage.ZH_TW -> "已批次匯入 $count 份旅行計畫！"
                AppLanguage.KO -> "${count}개의 여행 일정을 모두 가져왔습니다!"
                AppLanguage.ES -> "¡$count planes de viaje importados!"
                AppLanguage.FR -> "$count programmes de voyage importés !"
                AppLanguage.DE -> "$count Reisepläne importiert!"
                AppLanguage.PT -> "$count planos de viagem importados!"
            }
        }

    private companion object {
        const val KEY_RATES = "currency_rates"
        const val TILE_MANUAL_HINT = "自動で追加できませんでした。クイック設定の編集画面から「旅行モード」を追加してください"
        const val TRIP_AUTO_RECHECK_MS = 60_000L
        private val OUTDOOR_KEYWORDS = listOf(
            "公園", "海", "山", "ハイキング", "散策", "動物園", "屋外", "花火", "ビーチ",
            "park", "beach", "sea", "mountain", "hike", "hiking", "outdoor", "zoo", "firework", "walk",
            "plage", "parc", "parque", "strand", "garten", "jardim",
            "공원", "해변", "산", "动物园", "海滩", "公园", "戶外", "海灘", "動物園"
        )
    }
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
