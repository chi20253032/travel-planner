package com.example.desktop

import com.example.data.prefs.UiStyle
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.DiagnosticEntry
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformCurrentYear
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.platform.platformUrlEncode
import com.example.core.platform.platformUuid
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.data.catalog.TripBlueprint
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
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.SavedShioriEdition
import com.example.domain.GlobalSearchEngine
import com.example.domain.GlobalSearchHit
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.SystemTripStatusUi
import com.example.domain.TripAnalyticsEngine
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.PhotoInfo
import com.example.domain.TripDay
import com.example.domain.TripDelay
import com.example.domain.TripReminders
import com.example.domain.TripThreeWayMerge
import com.example.domain.TripModeEngine
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import java.time.LocalTime
import com.example.domain.TripSnapshotBundle
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AiHistoryTurn
import com.example.service.AppUpdateUiState
import com.example.service.AppVersionComparator
import com.example.service.CheckInStateCode
import com.example.service.CloudShareCodeManager
import com.example.service.CurrencyRates
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupUi
import com.example.service.FamilyNotificationEventUi
import com.example.service.GitHubReleaseInfo
import com.example.service.ObtainiumStatus
import com.example.service.AiPresetsCatalog
import com.example.service.OsmPoiResult
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.SharedTaxiCatalog
import com.example.service.SharedTravelApisService
import com.example.service.ShioriPortableBundle
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuDiagnosticsSnapshot
import com.example.service.TaxiProviderQuote
import com.example.service.UserLocationData
import com.example.service.WeatherForecastData
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriTripSnapshot
import com.example.service.web.ShinkansenSeatCodec
import com.example.shared.AppBuildInfo
import com.example.ui.state.AiChatBubble
import com.example.ui.state.GoogleAuthUiState
import com.example.ui.state.SyncConflictUi
import com.example.ui.state.TravelPlannerController
import com.example.ui.state.TravelUiState
import com.example.data.prefs.PreferencesCloudBackupPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.NonCancellable
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.encodeToString
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

private const val SYNC_POLL_ACTIVE_MS = 3_000L
private const val SYNC_POLL_IDLE_MS = 10_000L
private const val SYNC_POLL_MAX_MS = 60_000L
private const val REALTIME_RETRY_MIN_MS = 5_000L
private const val SYNC_IDLE_AFTER_MS = 3 * 60_000L

class DesktopPlannerController(
    private val storagePath: Path = DesktopStorage.defaultStoragePath(),
    private val syncService: DesktopFirebaseSyncService = DesktopFirebaseSyncService()
) : TravelPlannerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var store: DesktopPlannerState = DesktopStorage.loadOrCreate(storagePath)
    private val undoStacks = mutableMapOf<Int, ArrayDeque<List<TimelineItem>>>()
    private val redoStacks = mutableMapOf<Int, ArrayDeque<List<TimelineItem>>>()
    private val httpServer = DesktopShioriHttpServer { store }

    private val _uiState = MutableStateFlow(buildUiState(store))
    override val uiState: StateFlow<TravelUiState> = _uiState.asStateFlow()

    private val _homeWeather = MutableStateFlow<WeatherForecastData?>(null)
    override val homeWeather: StateFlow<WeatherForecastData?> = _homeWeather.asStateFlow()

    override val isOffline: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    private val _destWeather = MutableStateFlow<WeatherForecastData?>(null)
    override val destWeather: StateFlow<WeatherForecastData?> = _destWeather.asStateFlow()

    private val _weatherError = MutableStateFlow<String?>(null)
    override val weatherError: StateFlow<String?> = _weatherError.asStateFlow()

    private val _userLocation = MutableStateFlow(
        UserLocationData(
            addressName = store.plans.firstOrNull()?.homeLocation?.ifBlank { "Tokyo, Japan" } ?: "Tokyo, Japan",
            isLiveGps = false,
            statusMessage = "Desktop Mode"
        )
    )
    override val userLocation: StateFlow<UserLocationData> = _userLocation.asStateFlow()

    private val _currencyRates = MutableStateFlow<CurrencyRates?>(null)
    override val currencyRates: StateFlow<CurrencyRates?> = _currencyRates.asStateFlow()

    private val _nearbyPois = MutableStateFlow<List<OsmPoiResult>>(emptyList())
    override val nearbyPois: StateFlow<List<OsmPoiResult>> = _nearbyPois.asStateFlow()

    private val _isLoadingApis = MutableStateFlow(false)
    override val isLoadingApis: StateFlow<Boolean> = _isLoadingApis.asStateFlow()

    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatBubble(
                isUser = false,
                text = currentStrings().services.greetingAiChat,
                isLiveApi = !System.getenv("GEMINI_API_KEY").isNullOrBlank()
            )
        )
    )
    override val aiMessages: StateFlow<List<AiChatBubble>> = _aiMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    override val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _aiStreamingText = MutableStateFlow("")
    override val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    override val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()

    private var lastAiPromptRequest: Pair<String, String?>? = null

    private val _isGeneratingAiShiori = MutableStateFlow(false)
    override val isGeneratingAiShiori: StateFlow<Boolean> = _isGeneratingAiShiori.asStateFlow()

    private val _pendingAiProposals = MutableStateFlow<List<AiActionProposal>>(emptyList())
    override val pendingAiProposals: StateFlow<List<AiActionProposal>> = _pendingAiProposals.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    override val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    override val diagnosticsLog: StateFlow<List<DiagnosticEntry>> = AppDiagnosticsLog.entries

    private val _canUndoTimeline = MutableStateFlow(false)
    override val canUndoTimeline: StateFlow<Boolean> = _canUndoTimeline.asStateFlow()

    private val _canRedoTimeline = MutableStateFlow(false)
    override val canRedoTimeline: StateFlow<Boolean> = _canRedoTimeline.asStateFlow()

    private val _liveNotificationEnabled = MutableStateFlow(false)
    override val liveNotificationEnabled: StateFlow<Boolean> = _liveNotificationEnabled.asStateFlow()

    private val _liveUpdatePromoted = MutableStateFlow(false)
    override val liveUpdatePromoted: StateFlow<Boolean> = _liveUpdatePromoted.asStateFlow()

    private val _canPostPromotedLiveUpdates = MutableStateFlow(false)
    override val canPostPromotedLiveUpdates: StateFlow<Boolean> = _canPostPromotedLiveUpdates.asStateFlow()

    private val _isShioriServerRunning = MutableStateFlow(false)
    override val isShioriServerRunning: StateFlow<Boolean> = _isShioriServerRunning.asStateFlow()

    private val _shioriServerUrl = MutableStateFlow("http://127.0.0.1:18080")
    override val shioriServerUrl: StateFlow<String> = _shioriServerUrl.asStateFlow()

    override val shizukuState: StateFlow<ShizukuConnectionState> = MutableStateFlow(
        ShizukuConnectionState.Unsupported("Desktop CMP Edition")
    ).asStateFlow()

    override val shizukuDiagnostics: StateFlow<ShizukuDiagnosticsSnapshot?> = MutableStateFlow(null).asStateFlow()
    override val systemTripStatus: StateFlow<SystemTripStatusUi?> = MutableStateFlow(null).asStateFlow()
    override val isShizukuToolBusy: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    override val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()
    private val _quickDataUpdatePhase = MutableStateFlow<QuickDataUpdatePhase>(QuickDataUpdatePhase.Idle)
    override val quickDataUpdatePhase: StateFlow<QuickDataUpdatePhase> = _quickDataUpdatePhase.asStateFlow()
    private var isQuickDataUpdating = false
    private var dataUpdateLoop: Job? = null

    override val obtainiumStatus: StateFlow<ObtainiumStatus> = MutableStateFlow(ObtainiumStatus(false)).asStateFlow()

    private val _googleAuthState = MutableStateFlow(
        syncService.currentSession().let { sess ->
            GoogleAuthUiState(
                isAvailable = true,
                isSignedIn = sess.isSignedIn,
                uid = sess.uid,
                displayName = sess.displayName.ifBlank { currentActorName() },
                email = sess.email
            )
        }
    )
    override val googleAuthState: StateFlow<GoogleAuthUiState> = _googleAuthState.asStateFlow()

    private val _showSignInDialog = MutableStateFlow(false)
    val showSignInDialog: StateFlow<Boolean> = _showSignInDialog.asStateFlow()

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    private val _activeFamilyGroup = MutableStateFlow<FamilyGroupUi?>(null)
    override val activeFamilyGroup: StateFlow<FamilyGroupUi?> = _activeFamilyGroup.asStateFlow()

    private val _myFamilyGroups = MutableStateFlow<List<FamilyGroupUi>>(emptyList())
    override val myFamilyGroups: StateFlow<List<FamilyGroupUi>> = _myFamilyGroups.asStateFlow()

    private val _familyChatMessages = MutableStateFlow<List<FamilyChatEntryUi>>(emptyList())
    override val familyChatMessages: StateFlow<List<FamilyChatEntryUi>> = _familyChatMessages.asStateFlow()

    private val _syncStatusLabel = MutableStateFlow(
        if (syncService.currentSession().isSignedIn) currentStrings().services.syncSignedInNoGroup
        else currentStrings().services.syncSignInHint
    )
    override val syncStatusLabel: StateFlow<String> = _syncStatusLabel.asStateFlow()

    private val _isFamilySyncBusy = MutableStateFlow(false)
    override val isFamilySyncBusy: StateFlow<Boolean> = _isFamilySyncBusy.asStateFlow()

    private val _isCloudBackupBusy = MutableStateFlow(false)
    override val isCloudBackupBusy: StateFlow<Boolean> = _isCloudBackupBusy.asStateFlow()

    private val _pendingSyncConflicts = MutableStateFlow<List<SyncConflictUi>>(emptyList())
    override val pendingSyncConflicts: StateFlow<List<SyncConflictUi>> = _pendingSyncConflicts.asStateFlow()

    private val _familyNotificationFeed = MutableStateFlow<List<FamilyNotificationEventUi>>(emptyList())
    override val familyNotificationFeed: StateFlow<List<FamilyNotificationEventUi>> = _familyNotificationFeed.asStateFlow()

    private val _unreadFamilyAlertCount = MutableStateFlow(0)
    override val unreadFamilyAlertCount: StateFlow<Int> = _unreadFamilyAlertCount.asStateFlow()

    private val remoteGroupsByCode = ConcurrentHashMap<String, DesktopRemoteGroupDoc>()
    private val pendingConflictsMap = ConcurrentHashMap<String, Pair<DesktopSyncTripPayload, DesktopRemoteSyncStateDoc>>()
    /** Conflicts answered with "decide later", as document key to remote version. Asked again after the next edit. */
    private val deferredConflicts = ConcurrentHashMap<String, Int>()
    private val seenMemberCheckInTimestamps = ConcurrentHashMap<String, Long>()
    private val seenImportantChatIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** Group and newest message id of the chat on screen; null until the first load. */
    @Volatile
    private var loadedChat: Pair<String, String?>? = null
    /** One push or pull at a time, so that a pull never replaces a trip that is being sent. */
    private val cloudMutex = Mutex()
    @Volatile
    private var lastSyncActivityMs = platformCurrentTimeMillis()
    private val deviceId: String = "desktop_${platformUuid().take(12)}"
    private var autoSyncJob: Job? = null
    private var autoBackupJob: Job? = null
    private var pollingJob: Job? = null
    private var tripAutoJob: Job? = null
    /** Ends the wait of the polling loop: something changed in the cloud, or the group was switched. */
    private val cloudWake = Channel<Unit>(Channel.CONFLATED)
    @Volatile
    private var watchedGroupCode = ""
    @Volatile
    private var realtimeLive = false
    internal val isRealtimeLive: Boolean get() = realtimeLive
    private var remindedUntilMinute = 0L
    @Volatile
    private var onDesktopNotification: ((title: String, body: String, urgent: Boolean) -> Unit)? = null

    init {
        if (syncService.currentSession().isSignedIn) {
            onSignedInSessionReady(syncService.currentSession(), quiet = true)
        }
    }

    /** Stops all background work. */
    internal fun close() = scope.cancel()

    fun setDesktopNotificationHandler(handler: ((title: String, body: String, urgent: Boolean) -> Unit)?) {
        onDesktopNotification = handler
    }

    private fun pushFamilyNotificationEvent(
        title: String,
        body: String,
        category: String = "SYNC",
        isAlert: Boolean = false
    ) {
        val ev = FamilyNotificationEventUi(
            id = "ev_${platformUuid().take(12)}",
            title = title,
            body = body,
            category = category,
            isAlert = isAlert,
            timestampMs = platformCurrentTimeMillis()
        )
        _familyNotificationFeed.value = (listOf(ev) + _familyNotificationFeed.value).take(40)
        _unreadFamilyAlertCount.value = (_unreadFamilyAlertCount.value + 1).coerceAtMost(99)
        runCatching { onDesktopNotification?.invoke(title, body, isAlert) }
    }

    private fun currentLanguage(): AppLanguage = AppLanguage.fromCode(store.prefs.appLanguageCode)
    private fun currentStrings() = AppLocalization.stringsFor(currentLanguage())
    private fun currentActorName(): String =
        store.accounts.find { it.id == store.prefs.selectedAccountId }?.username
            ?: store.members.firstOrNull()?.name
            ?: currentStrings().services.defaultRoleLeader

    private fun mutate(cloudHooks: Boolean = true, block: (DesktopPlannerState) -> DesktopPlannerState) {
        val signedIn = syncService.currentSession().isSignedIn
        var tripsChanged = false
        synchronized(this) {
            val before = store
            // block may call nextEntityId(), which advances store.nextId while block still holds the older state.
            val after = block(before).let { DesktopStorage.ensureValidDefaults(it.copy(nextId = maxOf(it.nextId, store.nextId))) }
            val group = after.prefs.activeFamilyGroupCode
            val changed = if (cloudHooks && signedIn && DesktopFirebaseSyncService.isValidFamCode(group)) {
                after.plans.filter { before.sharedTripContent(it.id) != after.sharedTripContent(it.id) }
                    .map { tripKey(group, it.syncId) }
            } else emptyList()
            tripsChanged = changed.isNotEmpty()
            changed.forEach { deferredConflicts.remove(it) }
            store = if (tripsChanged) after.copy(unsyncedTrips = after.unsyncedTrips + changed) else after
            DesktopStorage.save(store, storagePath)
            _uiState.value = buildUiState(store)
            val tid = store.prefs.activeTravelId
            _canUndoTimeline.value = !undoStacks[tid].isNullOrEmpty()
            _canRedoTimeline.value = !redoStacks[tid].isNullOrEmpty()
        }
        if (store.prefs.activeFamilyGroupCode != watchedGroupCode) cloudWake.trySend(Unit)
        if (tripsChanged) {
            lastSyncActivityMs = platformCurrentTimeMillis()
            scheduleCloudAutoPush()
        }
        if (cloudHooks && signedIn && store.prefs.fullCloudAutoSaveEnabled) scheduleCloudAutoBackup()
    }

    private fun tripKey(groupCode: String, syncId: String): String =
        "$groupCode:${syncService.sanitizeSyncDocId(syncId)}"

    private fun nextEntityId(): Int = synchronized(this) {
        val next = store.nextId
        store = store.copy(nextId = next + 1)
        next
    }

    private fun buildUiState(s: DesktopPlannerState): TravelUiState {
        val lang = AppLanguage.fromCode(s.prefs.appLanguageCode)
        val activePlan = s.plans.find { it.id == s.prefs.activeTravelId } ?: s.plans.firstOrNull()
        val tid = activePlan?.id ?: -1
        val tl = TripAnalyticsEngine.sortTimelineForDisplay(s.timeline.filter { it.travelId == tid })
        val cl = s.checklist.filter { it.travelId == tid }
        val food = s.foodPlans.filter { it.travelId == tid }
        val budget = s.budgets.find { it.travelId == tid }
        val exp = s.expenses.filter { it.travelId == tid }
        val savedCount = s.prefs.savedShioriEditions.count { it.planId == tid }
        val settlement = SettlementCalculator.compute(exp, s.members)
        val health = TripAnalyticsEngine.analyze(
            activePlan = activePlan,
            timeline = tl,
            checklist = cl,
            foodPlans = food,
            budget = budget,
            expenses = exp,
            members = s.members,
            savedShioriCount = savedCount,
            language = lang
        )
        return TravelUiState(
            prefs = s.prefs,
            plans = s.plans,
            activePlan = activePlan,
            members = s.members,
            accounts = s.accounts,
            activeAccount = s.accounts.find { it.id == s.prefs.selectedAccountId } ?: s.accounts.firstOrNull(),
            invites = s.invites,
            timeline = tl,
            checklist = cl,
            budget = budget,
            foodPlans = food,
            stickyNotes = s.stickyNotes.filter { it.travelId == tid },
            roomAllocations = s.roomAllocations.filter { it.travelId == tid },
            chatMessages = s.chatMessages.filter { it.travelId == tid },
            wishPlaces = s.wishPlaces.filter { it.travelId == tid },
            stamps = s.stamps.filter { it.travelId == tid },
            expenses = exp,
            onsenPlans = s.onsenPlans.filter { it.travelId == tid },
            photos = s.photos.filter { it.travelId == tid },
            taxiBookings = s.taxiBookings.filter { it.travelId == tid },
            agentMemories = s.agentMemories,
            settlementSummary = settlement,
            healthReport = health
        )
    }

    override fun consumeToast() { _toastEvent.value = null }
    override fun showToast(msg: String) { _toastEvent.value = msg }

    override fun selectPlan(planId: Int) = mutate { it.copy(prefs = it.prefs.copy(activeTravelId = planId)) }
    override fun setTheme(id: ExpressiveThemeId) = mutate {
        // Picking a theme during a trip must show it, not the travel look on top of it.
        it.copy(prefs = it.prefs.copy(themeId = id, tripAppTheme = it.prefs.tripAppTheme && !it.prefs.tripModeEnabled))
    }
    override fun setDarkMode(dark: Boolean) = mutate {
        it.copy(prefs = it.prefs.copy(isDarkMode = dark, tripAppTheme = it.prefs.tripAppTheme && !it.prefs.tripModeEnabled))
    }
    override fun setUiStyle(style: UiStyle) = mutate { it.copy(prefs = it.prefs.copy(uiStyleCode = style.code)) }
    override fun setUseDynamicColor(enabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(useDynamicColor = enabled)) }
    override fun setOledBlack(oled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(oledBlack = oled)) }
    override fun setFontScale(scale: Float) = mutate { it.copy(prefs = it.prefs.copy(fontScale = scale.coerceIn(0.85f, 1.35f))) }
    override fun setDisableInAppBrowser(disabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(disableInAppBrowser = disabled)) }
    override fun setUseDefaultExternalBrowser(useExternal: Boolean) = mutate { it.copy(prefs = it.prefs.copy(useDefaultExternalBrowser = useExternal)) }
    override fun setFlowingGradients(enabled: Boolean, speed: Float) = mutate {
        it.copy(prefs = it.prefs.copy(flowingGradientsEnabled = enabled, gradientFlowSpeed = speed.coerceIn(0.4f, 2.0f)))
    }
    override fun setHapticsEnabled(enabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(hapticsEnabled = enabled)) }
    override fun setDynamicIslandExpanded(expanded: Boolean) = mutate { it.copy(prefs = it.prefs.copy(dynamicIslandExpanded = expanded)) }
    override fun setAppLanguage(language: AppLanguage, applySystemLocale: Boolean) {
        mutate { it.copy(prefs = it.prefs.copy(appLanguageCode = language.code)) }
        _syncStatusLabel.value = currentStrings().services.syncLocalOnly
    }
    override fun setShizukuAutoCheckUpdates(enabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(shizukuAutoCheckUpdates = enabled)) }

    fun completeOnboarding(
        name: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        firstTripTitle: String,
        firstTripDest: String,
        importShareCode: String
    ) {
        val cleanName = name.trim().ifBlank { currentStrings().services.defaultRoleLeader }
        mutate { st ->
            val firstAcc = st.accounts.firstOrNull()?.copy(
                username = cleanName,
                familyRole = familyRole,
                avatarEmoji = avatar,
                preferences = preferences
            ) ?: UserAccount(
                id = "main_user",
                username = cleanName,
                familyRole = familyRole,
                avatarEmoji = avatar,
                preferences = preferences,
                isAdmin = true
            )
            val restAcc = st.accounts.drop(1)
            val updatedMembers = if (st.members.isEmpty()) {
                listOf(Member(code = "m1", name = cleanName, role = familyRole, avatar = avatar))
            } else {
                listOf(st.members.first().copy(name = cleanName, role = familyRole, avatar = avatar)) + st.members.drop(1)
            }
            var plans = st.plans
            var activeId = st.prefs.activeTravelId
            if (firstTripTitle.isNotBlank()) {
                val id = nextEntityId()
                val newPlan = TravelPlan(
                    id = id,
                    title = firstTripTitle.trim(),
                    destinations = firstTripDest.trim().ifBlank { currentStrings().services.defaultPlanDest },
                    year = platformCurrentYear().toString(),
                    days = currentStrings().services.defaultPlanDays,
                    transport = currentStrings().services.defaultPlanUnset,
                    accommodation = currentStrings().services.defaultPlanUnset,
                    reservationStatus = "計画中",
                    memo = "",
                    startDateString = platformCurrentDateIso()
                )
                plans = plans + newPlan
                activeId = id
            }
            st.copy(
                prefs = st.prefs.copy(onboardingCompleted = true, activeTravelId = activeId),
                accounts = listOf(firstAcc) + restAcc,
                members = updatedMembers,
                plans = plans
            )
        }
        if (importShareCode.isNotBlank()) {
            com.example.service.CloudShareCodeManager.decodeAnyFromShareString(importShareCode, currentLanguage())
                .onSuccess { importPortableBundles(it) }
                .onFailure { showToast(it.message ?: "Import error") }
        }
        showToast(currentStrings().services.toastWelcomeReady)
    }

    override fun switchActiveAccount(accountId: String) {
        mutate { it.copy(prefs = it.prefs.copy(selectedAccountId = accountId)) }
        val name = _uiState.value.activeAccount?.username ?: currentActorName()
        showToast(currentStrings().services.toastAccountSwitchedFmt.fmt(name))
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
        if (username.isBlank()) {
            showToast(currentStrings().services.toastEnterDisplayName)
            return
        }
        mutate { st ->
            val targetId = id ?: "acc_${platformUuid().take(8)}"
            val acc = UserAccount(
                id = targetId,
                username = username.trim(),
                activeRole = if (isAdmin) currentStrings().services.defaultRoleLeader else familyRole,
                pinCode = pinCode,
                avatarEmoji = avatar,
                familyRole = familyRole,
                preferences = preferences,
                themeColorHex = colorHex,
                isAdmin = isAdmin
            )
            val updated = if (st.accounts.any { it.id == targetId }) {
                st.accounts.map { if (it.id == targetId) acc else it }
            } else {
                st.accounts + acc
            }
            st.copy(accounts = updated, prefs = st.prefs.copy(selectedAccountId = targetId))
        }
        showToast(currentStrings().services.toastAccountSavedFmt.fmt(username.trim()))
    }

    override fun deleteLocalAccount(accountId: String) {
        if (store.accounts.size <= 1) {
            showToast(currentStrings().services.toastCannotDeleteLastAccount)
            return
        }
        val target = store.accounts.find { it.id == accountId } ?: return
        mutate { st ->
            val rem = st.accounts.filterNot { it.id == accountId }
            st.copy(
                accounts = rem,
                prefs = st.prefs.copy(selectedAccountId = rem.first().id)
            )
        }
        showToast(currentStrings().services.toastAccountDeletedFmt.fmt(target.username))
    }

    override fun refreshLocation(language: AppLanguage) {
        val eff = if (language == AppLanguage.SYSTEM) currentLanguage() else language
        val home = _uiState.value.activePlan?.homeLocation?.ifBlank { currentStrings().services.defaultPlanDest }
            ?: currentStrings().services.defaultPlanDest
        scope.launch {
            val coords = SharedTravelApisService.geocodePlaceNominatim(home, eff).getOrNull()
            if (coords != null) {
                _userLocation.value = _userLocation.value.copy(
                    latitude = coords.first,
                    longitude = coords.second,
                    addressName = home,
                    statusMessage = "Desktop"
                )
            }
        }
    }

    override fun refreshWeather(language: AppLanguage) {
        val eff = if (language == AppLanguage.SYSTEM) currentLanguage() else language
        val plan = _uiState.value.activePlan ?: return
        scope.launch {
            _isLoadingApis.value = true
            _weatherError.value = null
            val homeQ = plan.homeLocation.ifBlank { "Tokyo" }
            val destQ = plan.destinations.ifBlank { "Osaka" }
            SharedTravelApisService.fetchWeatherForLocation(homeQ, 35.6812, 139.7671, eff)
                .onSuccess { _homeWeather.value = it }
                .onFailure { _weatherError.value = it.message ?: currentStrings().services.weatherOfflineError }
            SharedTravelApisService.fetchWeatherForLocation(destQ, 34.6937, 135.5023, eff)
                .onSuccess { _destWeather.value = it }
            _isLoadingApis.value = false
        }
    }

    override fun refreshCurrencyRates() {
        val lang = currentLanguage()
        scope.launch {
            SharedTravelApisService.fetchLiveCurrencyRates(lang)
                .onSuccess { _currencyRates.value = it }
                .onFailure { showToast(currentStrings().services.toastCurrencyErrorFmt.fmt(it.message ?: "")) }
        }
    }

    override fun searchNearbyPois(category: String) {
        val lang = currentLanguage()
        val loc = _userLocation.value
        scope.launch {
            _isLoadingApis.value = true
            SharedTravelApisService.searchNearbyPoisOverpass(loc.latitude, loc.longitude, category, lang)
                .onSuccess {
                    _nearbyPois.value = it
                    showToast(currentStrings().services.toastOsmFoundFmt.fmt(it.size))
                }
                .onFailure { showToast(currentStrings().services.toastOsmErrorFmt.fmt(it.message ?: "")) }
            _isLoadingApis.value = false
        }
    }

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
        val newId = nextEntityId()
        val plan = TravelPlan(
            id = newId,
            title = title.ifBlank { currentStrings().services.defaultPlanTitle },
            destinations = destinations.ifBlank { currentStrings().services.defaultPlanDest },
            year = platformCurrentYear().toString(),
            days = days.ifBlank { currentStrings().services.defaultPlanDays },
            transport = transport.ifBlank { currentStrings().services.defaultPlanUnset },
            accommodation = accommodation.ifBlank { currentStrings().services.defaultPlanUnset },
            reservationStatus = reservationStatus.ifBlank { "計画中" },
            memo = memo,
            startDateString = startDateString,
            homeLocation = homeLocation
        )
        mutate {
            it.copy(
                plans = it.plans + plan,
                budgets = it.budgets + TravelBudget(travelId = newId),
                prefs = it.prefs.copy(activeTravelId = newId)
            )
        }
        showToast(currentStrings().services.toastPlanCreated)
    }

    override fun updateTravelPlan(plan: TravelPlan) {
        mutate { st ->
            st.copy(plans = st.plans.map { if (it.id == plan.id) plan.copy(updatedAt = platformCurrentTimeMillis()) else it })
        }
        showToast(currentStrings().services.toastPlanUpdated)
    }

    override fun updateShinkansenSeats(seats: Map<String, String>) {
        val active = _uiState.value.activePlan ?: return
        val updatedJson = ShinkansenSeatCodec.withSeats(active.routeJson, seats)
        updateTravelPlan(active.copy(routeJson = updatedJson))
    }

    override fun createPlanFromBlueprint(bp: TripBlueprint) {
        val newId = nextEntityId()
        val plan = TravelPlan(
            id = newId,
            title = bp.title,
            destinations = bp.destination,
            year = platformCurrentYear().toString(),
            days = bp.daysLabel,
            transport = bp.transport,
            accommodation = bp.accommodation,
            reservationStatus = "計画中",
            memo = bp.description,
            startDateString = platformCurrentDateIso()
        )
        val dayCounters = mutableMapOf<Int, Int>()
        val tl = bp.timelineSteps.map {
            val nextOrder = (dayCounters[it.day] ?: 0) + 1
            dayCounters[it.day] = nextOrder
            TimelineItem(id = nextEntityId(), travelId = newId, day = it.day, time = it.time, activity = it.activity, note = it.note, sortOrder = nextOrder)
        }
        val cl = bp.checklistItems.map {
            ChecklistItem(id = nextEntityId(), travelId = newId, name = it)
        }
        val fd = bp.foodSuggestions.map {
            FoodPlan(id = nextEntityId(), travelId = newId, day = it.day, mealType = it.mealType, restaurantName = it.restaurant, note = it.note)
        }
        val budget = TravelBudget(newId, bp.estimatedTransportYen, bp.estimatedAccomYen, bp.estimatedFoodYen)
        mutate { st ->
            st.copy(
                plans = st.plans + plan,
                timeline = st.timeline + tl,
                checklist = st.checklist + cl,
                foodPlans = st.foodPlans + fd,
                budgets = st.budgets + budget,
                prefs = st.prefs.copy(activeTravelId = newId)
            )
        }
        showToast(currentStrings().services.toastBlueprintCreatedFmt.fmt(bp.title))
    }

    override fun deleteTravelPlan(plan: TravelPlan) {
        mutate { st ->
            val rem = st.plans.filterNot { it.id == plan.id }
            st.copy(
                plans = rem,
                timeline = st.timeline.filterNot { it.travelId == plan.id },
                checklist = st.checklist.filterNot { it.travelId == plan.id },
                foodPlans = st.foodPlans.filterNot { it.travelId == plan.id },
                wishPlaces = st.wishPlaces.filterNot { it.travelId == plan.id },
                expenses = st.expenses.filterNot { it.travelId == plan.id },
                budgets = st.budgets.filterNot { it.travelId == plan.id },
                prefs = st.prefs.copy(activeTravelId = rem.firstOrNull()?.id ?: -1)
            )
        }
        showToast(currentStrings().services.toastPlanDeletedFmt.fmt(plan.title))
    }

    private fun pushUndo(travelId: Int) {
        val snap = store.timeline.filter { it.travelId == travelId }
        val stack = undoStacks.getOrPut(travelId) { ArrayDeque() }
        stack.addLast(snap)
        if (stack.size > 25) stack.removeFirst()
        redoStacks[travelId]?.clear()
    }

    override fun addTimelineItem(day: Int, time: String, activity: String, note: String) {
        val s = currentStrings()
        if (activity.isBlank()) {
            showToast(s.services.toastEnterActivityTitle)
            return
        }
        val tid = _uiState.value.activePlan?.id ?: return showToast(s.services.toastNeedPlanFirst)
        pushUndo(tid)
        val targetDay = day.coerceAtLeast(1)
        val existingForPlan = store.timeline.filter { it.travelId == tid }
        val item = TimelineItem(
            id = nextEntityId(),
            travelId = tid,
            day = targetDay,
            time = time.ifBlank { "10:00" },
            activity = activity.trim(),
            note = note.trim(),
            sortOrder = TripAnalyticsEngine.nextSortOrderForDay(existingForPlan, targetDay)
        )
        mutate { it.copy(timeline = it.timeline + item) }
        showToast(s.services.toastScheduleUpdatedFmt.fmt(item.activity))
    }

    override fun updateTimelineItem(updated: TimelineItem) {
        pushUndo(updated.travelId)
        mutate { st -> st.copy(timeline = st.timeline.map { if (it.id == updated.id) updated else it }) }
    }

    override fun deleteTimelineItem(item: TimelineItem) {
        pushUndo(item.travelId)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.id == item.id }) }
    }

    override fun setTimelineItemDone(item: TimelineItem, done: Boolean) = mutate { st ->
        st.copy(timeline = st.timeline.map { if (it.id == item.id) it.copy(isDone = done) else it })
    }

    override fun moveTimelineItemsToDay(itemIds: Set<Int>, toDay: Int) {
        val tid = _uiState.value.activePlan?.id ?: return
        val cur = store.timeline.filter { it.travelId == tid }
        if (cur.none { it.id in itemIds }) return
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + TripDay.moveToDay(cur, itemIds, toDay)) }
        showToast("${toDay}日目の予定に移しました")
    }

    override fun addCheckoutChecklist() {
        val tid = _uiState.value.activePlan?.id ?: return
        val existing = store.checklist.filter { it.travelId == tid }.map { it.name }.toSet()
        val toAdd = TripDay.CHECKOUT_ITEMS.filterNot { it in existing }
            .map { ChecklistItem(id = nextEntityId(), travelId = tid, name = it) }
        mutate { it.copy(checklist = it.checklist + toAdd) }
    }

    override fun setTripReminders(enabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(tripReminders = enabled)) }

    /** Only while the app runs; the phone app also reminds when it is closed. */
    private fun showDueTripReminders() {
        val trip = TripAutoMode.ongoingTrip(store.plans) ?: return
        val day = TripAutoMode.dayNumber(trip) ?: return
        val now = (day - 1) * 24 * 60 + TripDay.nowMinutes()
        val clock = platformCurrentTimeMillis() / 60_000L
        val handled = (now - (clock - remindedUntilMinute)).toInt()
        val due = if (!store.prefs.tripReminders) emptyList()
        else TripReminders.due(TripReminders.forTrip(trip, store.timeline.filter { it.travelId == trip.id }), now, handled)
        remindedUntilMinute = clock
        due.forEach {
            showToast(it.title)
            runCatching { onDesktopNotification?.invoke(it.title, it.body, false) }
        }
    }

    override fun undoTimeline() {
        val tid = _uiState.value.activePlan?.id ?: return
        val stack = undoStacks[tid] ?: return
        if (stack.isEmpty()) return
        val prev = stack.removeLast()
        val cur = store.timeline.filter { it.travelId == tid }
        redoStacks.getOrPut(tid) { ArrayDeque() }.addLast(cur)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + prev) }
        showToast(currentStrings().services.toastTimelineUndo)
    }

    override fun redoTimeline() {
        val tid = _uiState.value.activePlan?.id ?: return
        val stack = redoStacks[tid] ?: return
        if (stack.isEmpty()) return
        val next = stack.removeLast()
        val cur = store.timeline.filter { it.travelId == tid }
        undoStacks.getOrPut(tid) { ArrayDeque() }.addLast(cur)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + next) }
        showToast(currentStrings().services.toastTimelineRedo)
    }

    override fun applyRainyDayReroute() {
        val tid = _uiState.value.activePlan?.id ?: return
        val s = currentStrings()
        val cur = store.timeline.filter { it.travelId == tid }
        if (cur.isEmpty()) return showToast(s.services.toastNoTimelineToReroute)
        pushUndo(tid)
        val keys = listOf("公園", "川", "海", "山", "庭園", "屋外", "park", "river", "beach", "garden", "outdoor")
        val tag = s.itinerary.rainyRerouteBtn
        var changed = 0
        val updated = cur.map { item ->
            val lower = "${item.activity} ${item.note}".lowercase()
            if (keys.any { lower.contains(it) } && !item.activity.startsWith("[")) {
                changed++
                item.copy(activity = "[$tag] ${item.activity}")
            } else item
        }
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + updated) }
        showToast(if (changed > 0) s.services.toastRainyRerouteDoneFmt.fmt(changed) else s.services.toastNoOutdoorSpots)
    }

    override fun autoSortTimelineChronologically() {
        val tid = _uiState.value.activePlan?.id ?: return
        val s = currentStrings()
        val cur = TripAnalyticsEngine.sortTimelineForDisplay(store.timeline.filter { it.travelId == tid })
        if (cur.size <= 1) return showToast(s.services.toastSortNeedTwo)
        val sorted = TripAnalyticsEngine.sortTimelineChronologically(cur)
        if (sorted.map { Triple(it.id, it.day, it.sortOrder) } == cur.map { Triple(it.id, it.day, it.sortOrder) }) return showToast(s.services.toastAlreadySorted)
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + sorted) }
        showToast(s.services.toastSortedChrono)
    }

    override fun reorderTimelineItem(itemId: Int, toDay: Int, targetIndexInDay: Int) {
        val tid = _uiState.value.activePlan?.id ?: return
        val cur = store.timeline.filter { it.travelId == tid }
        val reordered = TripAnalyticsEngine.reorderTimelineItems(cur, itemId, toDay, targetIndexInDay)
        if (reordered == cur) return
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + reordered) }
    }

    override fun delayDay(day: Int, fromTimeMinutes: Int, delayMinutes: Int) {
        val tid = _uiState.value.activePlan?.id ?: return
        val cur = store.timeline.filter { it.travelId == tid }
        val plan = TripDelay.plan(cur, day, fromTimeMinutes, delayMinutes, store.foodPlans.filter { it.travelId == tid })
        if (plan.moved.isEmpty()) return
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + plan.timeline) }
        showToast(V70Translations.forLanguage(currentLanguage()).nowNextShiftDoneFmt.fmt(plan.moved.size, delayMinutes))
    }

    override fun shiftRemainingTimelineToday(day: Int, fromTimeMinutes: Int, shiftMinutes: Int) {
        val tid = _uiState.value.activePlan?.id ?: return
        val cur = store.timeline.filter { it.travelId == tid }
        val (shifted, count) = TripAnalyticsEngine.shiftTimelineItems(cur, day, fromTimeMinutes, shiftMinutes)
        if (count <= 0) return
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + shifted) }
        showToast(V70Translations.forLanguage(currentLanguage()).nowNextShiftDoneFmt.fmt(count, shiftMinutes))
    }

    override fun resolveTimelineCoordinatesForPlan() {
        val plan = _uiState.value.activePlan ?: return
        val tid = plan.id
        val lang = currentLanguage()
        val destHint = plan.destinations
        scope.launch {
            val items = store.timeline.filter { it.travelId == tid }
            val resolvedMap = mutableMapOf<Int, Pair<Double, Double>>()
            items.forEach { item ->
                if (item.latitude == null || item.longitude == null) {
                    val q = listOf(item.activity, destHint).filter { it.isNotBlank() }.joinToString(" ")
                    val coords = SharedTravelApisService.quickGeocodeOrNull(q, lang)
                    if (coords != null) resolvedMap[item.id] = coords
                }
            }
            if (resolvedMap.isNotEmpty()) {
                mutate { st ->
                    st.copy(
                        timeline = st.timeline.map { item ->
                            val c = resolvedMap[item.id]
                            if (item.travelId == tid && c != null) item.copy(latitude = c.first, longitude = c.second) else item
                        }
                    )
                }
            }
        }
    }

    override fun addPoiFromMapToTrip(poi: OsmPoiResult, day: Int, addToItinerary: Boolean) {
        val tid = _uiState.value.activePlan?.id ?: return
        val lang = currentLanguage()
        if (addToItinerary) {
            pushUndo(tid)
            val targetDay = day.coerceIn(1, 99)
            val curPlanTimeline = store.timeline.filter { it.travelId == tid }
            val item = TimelineItem(
                id = nextEntityId(),
                travelId = tid,
                day = targetDay,
                time = "13:00",
                activity = poi.name,
                note = poi.addressOrNote,
                sortOrder = TripAnalyticsEngine.nextSortOrderForDay(curPlanTimeline, targetDay),
                latitude = poi.latitude,
                longitude = poi.longitude
            )
            mutate { it.copy(timeline = it.timeline + item) }
        } else {
            mutate {
                it.copy(
                    wishPlaces = it.wishPlaces + WishPlace(
                        id = nextEntityId(),
                        travelId = tid,
                        name = poi.name,
                        category = poi.category,
                        area = _uiState.value.activePlan?.destinations.orEmpty(),
                        priority = 3,
                        note = poi.addressOrNote
                    )
                )
            }
        }
        showToast(AppLocalization.stringsFor(lang).extra.modalCrowdAddedToastFmt.fmt(poi.name))
    }

    override fun searchEverything(query: String): List<GlobalSearchHit> {
        val s = uiState.value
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
            language = currentLanguage()
        )
    }

    override fun clearDiagnosticsLog() {
        AppDiagnosticsLog.clear()
        showToast(currentStrings().services.toastDiagnosticsCleared)
    }

    override fun toggleLiveNotification() {
        _liveNotificationEnabled.value = !_liveNotificationEnabled.value
        showToast(if (_liveNotificationEnabled.value) currentStrings().services.serverRunningTitle else currentStrings().services.toastLiveUpdatesStopped)
    }

    override fun toggleShioriServer() {
        if (httpServer.isRunning) {
            httpServer.stop()
            _isShioriServerRunning.value = false
        } else {
            runCatching { httpServer.start() }
                .onSuccess { url ->
                    _shioriServerUrl.value = url
                    _isShioriServerRunning.value = true
                }
                .onFailure { showToast(it.message ?: "Server error") }
        }
    }

    override fun addMember(name: String, role: String, avatar: String, colorHex: String) {
        if (name.isBlank()) return
        val m = Member(code = "m_${platformUuid().take(6)}", name = name.trim(), role = role, avatar = avatar, colorHex = colorHex)
        mutate { it.copy(members = it.members + m) }
        showToast(currentStrings().services.toastMemberAddedFmt.fmt(m.name))
    }

    override fun deleteMember(member: Member) = mutate { it.copy(members = it.members.filterNot { m -> m.code == member.code }) }

    override fun adjustOnsenCount(memberCode: String, bathType: String, delta: Int) {
        val tid = _uiState.value.activePlan?.id ?: return
        val types = store.prefs.customBathTypes
        mutate { st ->
            val existing = st.onsenPlans.find { it.travelId == tid && it.memberCode == memberCode }
            val updated = if (existing != null) {
                existing.withAdjustedBathCount(bathType, delta, types)
            } else {
                OnsenPlan(id = nextEntityId(), travelId = tid, memberCode = memberCode, totalTimes = 0, typeATimes = 0, typeBTimes = 0)
                    .withAdjustedBathCount(bathType, delta, types)
            }
            val list = if (existing != null) st.onsenPlans.map { if (it.id == existing.id) updated else it } else st.onsenPlans + updated
            st.copy(onsenPlans = list)
        }
    }

    override fun addBathType(rawName: String) {
        val clean = rawName.trim()
        if (clean.isBlank()) return showToast(currentStrings().services.toastEnterBathType)
        if (clean in store.prefs.customBathTypes) return showToast(currentStrings().services.toastBathTypeExistsFmt.fmt(clean))
        mutate { it.copy(prefs = it.prefs.copy(customBathTypes = it.prefs.customBathTypes + clean)) }
        showToast(currentStrings().services.toastBathTypeAddedFmt.fmt(clean))
    }

    override fun deleteBathType(bathType: String) {
        if (store.prefs.customBathTypes.size <= 1) return showToast(currentStrings().services.toastBathTypeMinOne)
        mutate { it.copy(prefs = it.prefs.copy(customBathTypes = it.prefs.customBathTypes - bathType)) }
        showToast(currentStrings().services.toastBathTypeDeletedFmt.fmt(bathType))
    }

    override fun addChecklistItem(name: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (name.isBlank()) return
        mutate { it.copy(checklist = it.checklist + ChecklistItem(id = nextEntityId(), travelId = tid, name = name.trim())) }
    }

    override fun toggleChecklistItem(item: ChecklistItem) =
        mutate { st -> st.copy(checklist = st.checklist.map { if (it.id == item.id) it.copy(isChecked = !it.isChecked) else it }) }

    override fun deleteChecklistItem(item: ChecklistItem) =
        mutate { st -> st.copy(checklist = st.checklist.filterNot { it.id == item.id }) }

    override fun generateSmartChecklistTemplate(preset: String) {
        val s = currentStrings()
        val tid = _uiState.value.activePlan?.id ?: return showToast(s.services.toastNeedPlanFirst)
        val items = when (preset) {
            "乳幼児" -> s.services.checklistInfant
            "温泉" -> s.services.checklistOnsen
            "花火・夏" -> s.services.checklistSummer
            else -> s.services.checklistBasic
        }
        val existing = store.checklist.filter { it.travelId == tid }.map { it.name }.toSet()
        val toAdd = items.filterNot { it in existing }.map { ChecklistItem(id = nextEntityId(), travelId = tid, name = it) }
        mutate { it.copy(checklist = it.checklist + toAdd) }
        showToast(s.services.toastPackingAddedFmt.fmt(toAdd.size))
    }

    override fun updateBudget(budget: TravelBudget) {
        val tid = if (budget.travelId > 0) budget.travelId else (_uiState.value.activePlan?.id ?: return)
        val fixed = budget.copy(travelId = tid)
        mutate { st ->
            val exists = st.budgets.any { it.travelId == tid }
            st.copy(budgets = if (exists) st.budgets.map { if (it.travelId == tid) fixed else it } else st.budgets + fixed)
        }
        showToast(currentStrings().services.toastBudgetUpdated)
    }

    override fun addExpense(title: String, amount: Long, paidBy: String, splitFor: String, category: String) {
        val s = currentStrings()
        if (title.isBlank() || amount <= 0L) return showToast(s.wallet.toastEnterExpense)
        val tid = _uiState.value.activePlan?.id ?: return showToast(s.services.toastNeedPlanFirst)
        val rec = ExpenseRecord(id = nextEntityId(), travelId = tid, title = title.trim(), amount = amount, paidByMember = paidBy.ifBlank { currentActorName() }, splitForMembers = splitFor, category = category, date = platformCurrentDateIso())
        mutate { it.copy(expenses = it.expenses + rec) }
        showToast(s.services.toastExpenseSavedFmt.fmt(amount))
    }

    override fun deleteExpense(record: ExpenseRecord) = mutate { st -> st.copy(expenses = st.expenses.filterNot { it.id == record.id }) }

    override fun addFoodPlan(day: Int, mealType: String, restaurant: String, time: String, reserved: Boolean, note: String, cost: Long) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (restaurant.isBlank()) return
        mutate { it.copy(foodPlans = it.foodPlans + FoodPlan(id = nextEntityId(), travelId = tid, day = day.coerceAtLeast(1), mealType = mealType, restaurantName = restaurant.trim(), time = time, isReserved = reserved, note = note, cost = cost)) }
    }

    override fun toggleFoodReserved(food: FoodPlan) = mutate { st -> st.copy(foodPlans = st.foodPlans.map { if (it.id == food.id) it.copy(isReserved = !it.isReserved) else it }) }
    override fun deleteFoodPlan(food: FoodPlan) = mutate { st -> st.copy(foodPlans = st.foodPlans.filterNot { it.id == food.id }) }

    override fun addWishPlace(name: String, category: String, area: String, priority: Int, note: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (name.isBlank()) return
        mutate { it.copy(wishPlaces = it.wishPlaces + WishPlace(id = nextEntityId(), travelId = tid, name = name.trim(), category = category, area = area, priority = priority, note = note)) }
    }

    override fun toggleWishVisited(place: WishPlace) = mutate { st -> st.copy(wishPlaces = st.wishPlaces.map { if (it.id == place.id) it.copy(isVisited = !it.isVisited) else it }) }
    override fun deleteWishPlace(place: WishPlace) = mutate { st -> st.copy(wishPlaces = st.wishPlaces.filterNot { it.id == place.id }) }

    override fun addStickyNote(author: String, content: String, colorHex: String, emoji: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (content.isBlank()) return
        mutate { it.copy(stickyNotes = it.stickyNotes + StickyNote(id = nextEntityId(), travelId = tid, author = author.ifBlank { currentActorName() }, content = content.trim(), colorHex = colorHex, stickerEmoji = emoji)) }
    }

    override fun deleteStickyNote(note: StickyNote) = mutate { st -> st.copy(stickyNotes = st.stickyNotes.filterNot { it.id == note.id }) }

    override fun addRoomAllocation(roomNum: String, roomName: String, members: String, note: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (roomNum.isBlank()) return
        mutate { it.copy(roomAllocations = it.roomAllocations + RoomAllocation(id = nextEntityId(), travelId = tid, roomNumber = roomNum.trim(), roomName = roomName.ifBlank { currentStrings().services.defaultRoomName }, members = members, note = note)) }
    }

    override fun updateRoomAllocation(original: RoomAllocation, updated: RoomAllocation) = mutate { st ->
        // A family sync re-creates rooms under new ids, so fall back to matching the same content.
        val target = st.roomAllocations.find { it.id == original.id }
            ?: st.roomAllocations.find { it.copy(id = original.id) == original }
        val saved = updated.copy(id = target?.id ?: nextEntityId(), travelId = original.travelId)
        st.copy(
            roomAllocations = if (target == null) st.roomAllocations + saved
            else st.roomAllocations.map { if (it.id == target.id) saved else it }
        )
    }

    override fun deleteRoomAllocation(room: RoomAllocation) = mutate { st -> st.copy(roomAllocations = st.roomAllocations.filterNot { it.id == room.id }) }

    override fun sendChatMessage(sender: String, text: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (text.isBlank()) return
        mutate { it.copy(chatMessages = it.chatMessages + GroupChatMessage(id = nextEntityId(), travelId = tid, sender = sender.ifBlank { currentActorName() }, messageText = text.trim())) }
    }

    override fun addInvite(contact: String, role: String, permission: String) {
        val code = "FAM-${platformUuid().take(6).uppercase()}"
        mutate { it.copy(invites = it.invites + GroupShareInvite(id = nextEntityId(), contactEmailOrPhone = contact, invitedRole = role, permission = permission, status = currentStrings().services.defaultInvitePending, inviteCode = code)) }
    }

    override fun redeemInviteCode(rawCode: String) {
        val clean = rawCode.trim()
        if (clean.isBlank()) return
        val famCode = DesktopFirebaseSyncService.normalizeFamCode(clean)
        if (DesktopFirebaseSyncService.isValidFamCode(famCode) && syncService.currentSession().isSignedIn) {
            scope.launch {
                _isFamilySyncBusy.value = true
                val acc = store.accounts.find { it.id == store.prefs.selectedAccountId } ?: store.accounts.firstOrNull()
                syncService.joinFamilyGroupByCode(
                    rawCode = famCode,
                    memberName = currentActorName(),
                    memberRole = acc?.familyRole ?: "家族",
                    memberAvatar = acc?.avatarEmoji ?: "avatar_fox",
                    language = currentLanguage()
                ).onSuccess { grp ->
                    remoteGroupsByCode[grp.inviteCode] = grp
                    _activeFamilyGroup.value = grp.toUi()
                    if (_myFamilyGroups.value.none { it.inviteCode == grp.inviteCode }) {
                        _myFamilyGroups.value = _myFamilyGroups.value + grp.toUi()
                    }
                    mutate(cloudHooks = false) { st ->
                        // Joining (again) brings back shared trips that were deleted here.
                        val present = st.plans.map { tripKey(grp.inviteCode, it.syncId) }.toSet()
                        st.copy(
                            prefs = st.prefs.copy(activeFamilyGroupCode = grp.inviteCode),
                            syncVersions = st.syncVersions.filterKeys { !it.startsWith("${grp.inviteCode}:") || it in present }
                        )
                    }
                    syncService.upsertUserProfile(
                        displayName = currentActorName(),
                        avatarEmoji = acc?.avatarEmoji ?: "avatar_fox",
                        activeFamilyGroupCode = grp.inviteCode,
                        familyRole = acc?.familyRole ?: "家族",
                        preferences = acc?.preferences.orEmpty(),
                        themeColorHex = acc?.themeColorHex ?: "#FF6F91"
                    )
                    pullGroupRemoteStateAndChat(grp.inviteCode)
                    startCloudPollingLoop()
                    _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.fmt(grp.inviteCode)
                    showToast(currentStrings().services.syncCompleteFmt.fmt(grp.inviteCode))
                }.onFailure { err ->
                    showToast(err.message ?: currentStrings().services.toastInvalidFamCode)
                }
                _isFamilySyncBusy.value = false
            }
        } else {
            mutate { st -> st.copy(invites = st.invites + GroupShareInvite(id = nextEntityId(), contactEmailOrPhone = currentActorName(), status = currentStrings().services.defaultInviteJoined, inviteCode = clean)) }
        }
    }

    override fun deleteInvite(invite: GroupShareInvite) = mutate { st -> st.copy(invites = st.invites.filterNot { it.id == invite.id }) }

    override fun addStamp(title: String, category: String, icon: String, byName: String, memo: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (title.isBlank()) return
        mutate { it.copy(stamps = it.stamps + TravelStamp(id = nextEntityId(), travelId = tid, title = title.trim(), spotCategory = category, stampIcon = icon, stampedByName = byName.ifBlank { currentActorName() }, memo = memo)) }
        showToast(currentStrings().services.toastStampAddedFmt.fmt(title.trim()))
    }

    override fun deleteStamp(stamp: TravelStamp) = mutate { st -> st.copy(stamps = st.stamps.filterNot { it.id == stamp.id }) }

    override fun addPhotoUri(uriString: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (uriString.isBlank()) return
        mutate { it.copy(photos = it.photos + readTaken(TravelPhoto(id = nextEntityId(), travelId = tid, photoUri = uriString))) }
    }

    override fun readPhotoDetails() {
        if (store.photos.none { it.takenAt.isEmpty() }) return
        scope.launch(Dispatchers.IO) {
            val read = store.photos.filter { it.takenAt.isEmpty() }.associate { it.id to readTaken(it) }
            mutate { st -> st.copy(photos = st.photos.map { read[it.id] ?: it }) }
        }
    }

    private fun readTaken(photo: TravelPhoto): TravelPhoto {
        val info = runCatching { java.net.URI(photo.photoUri).toURL().openStream().use { PhotoInfo.read(it.readNBytes(PhotoInfo.HEAD_BYTES)) } }.getOrNull()
        return photo.copy(takenAt = info?.takenAt ?: PhotoInfo.UNKNOWN, latitude = info?.latitude, longitude = info?.longitude)
    }

    override fun deletePhoto(photo: TravelPhoto) = mutate { st -> st.copy(photos = st.photos.filterNot { it.id == photo.id }) }

    override fun buildTaxiQuotes(origin: String, destination: String, distanceKm: Double, hasChildSeat: Boolean, language: AppLanguage): List<TaxiProviderQuote> =
        SharedTaxiCatalog.buildQuotes(origin, destination, distanceKm, hasChildSeat, language)

    override fun recordTaxiBooking(quote: TaxiProviderQuote, origin: String, destination: String, hasChildSeat: Boolean) {
        val tid = _uiState.value.activePlan?.id ?: return
        mutate { it.copy(taxiBookings = it.taxiBookings + TaxiBooking(id = nextEntityId(), travelId = tid, provider = quote.displayName, origin = origin, destination = destination, estimatedFareJpy = quote.estimatedFareJpy, estimatedMinutes = quote.estimatedMinutes, vehicleType = quote.vehicleType, hasChildSeat = hasChildSeat, status = currentStrings().services.defaultTaxCalledStatus, deepLinkUrl = quote.deepLinkUrl, webFallbackUrl = quote.webFallbackUrl)) }
    }

    private fun setHydration(change: (Int) -> Int) {
        val today = platformCurrentDateIso()
        mutate {
            val current = if (it.prefs.hydrationDate == today) it.prefs.hydrationMl else 0
            it.copy(prefs = it.prefs.copy(hydrationMl = change(current).coerceAtLeast(0), hydrationDate = today))
        }
    }

    override fun addHydration(deltaMl: Int) = setHydration { it + deltaMl }
    override fun pruneMealLog() {
        if (store.prefs.hydrationMl > 0 && store.prefs.hydrationDate != platformCurrentDateIso()) resetHydration()
        val now = platformCurrentTimeMillis()
        if (MealGuard.prune(store.prefs.mealLogJson, now) == store.prefs.mealLogJson) return
        mutate { it.copy(prefs = it.prefs.copy(mealLogJson = MealGuard.prune(it.prefs.mealLogJson, now))) }
    }

    override fun startMeal() {
        val now = platformCurrentTimeMillis()
        mutate { it.copy(prefs = it.prefs.copy(mealStartedAtMs = now)) }
        scope.launch {
            delay(MealGuard.PACE_REMINDER_MS)
            if (store.prefs.mealStartedAtMs == now) {
                showToast(MealGuard.PACE_TITLE)
                runCatching { onDesktopNotification?.invoke(MealGuard.PACE_TITLE, MealGuard.PACE_BODY, false) }
            }
        }
    }

    override fun logMeal(amount: MealAmount) {
        val now = platformCurrentTimeMillis()
        mutate { it.copy(prefs = it.prefs.copy(mealLogJson = MealGuard.add(it.prefs.mealLogJson, amount, now), mealStartedAtMs = 0L)) }
        showToast(MealGuard.status(store.prefs.mealLogJson, 0L, now).title)
    }

    override fun undoMeal() = mutate {
        val eating = MealGuard.isEating(it.prefs.mealStartedAtMs, platformCurrentTimeMillis())
        it.copy(
            prefs = it.prefs.copy(
                mealLogJson = if (eating) it.prefs.mealLogJson else MealGuard.removeLast(it.prefs.mealLogJson),
                mealStartedAtMs = 0L
            )
        )
    }

    override fun resetHydration() = setHydration { 0 }
    override fun updateChildTemp(memberName: String, newTemp: Float) = mutate { st ->
        st.copy(prefs = st.prefs.copy(childPassports = st.prefs.childPassports.map { if (it.memberName == memberName) it.copy(latestTempC = newTemp) else it }))
    }

    override fun addTimeCapsule(title: String, openYear: Int, author: String, message: String) {
        val entry = TimeCapsuleEntry(id = platformUuid(), title = title.ifBlank { currentStrings().services.defaultMilestoneTitle }, targetOpenYear = openYear, author = author.ifBlank { currentActorName() }, message = message, memorySummary = message.take(60), createdAt = platformCurrentDateIso())
        mutate { it.copy(prefs = it.prefs.copy(timeCapsules = it.prefs.timeCapsules + entry)) }
        showToast(currentStrings().services.toastCapsuleSealedFmt.fmt(entry.title))
    }
    override fun toggleBingoCell(index: Int) = mutate { st ->
        st.copy(prefs = st.prefs.copy(bingoItems = st.prefs.bingoItems.map { if (it.index == index) it.copy(isCompleted = !it.isCompleted) else it }))
    }
    override fun addCustomRendezvousSpot(name: String, lat: Double, lon: Double, note: String) {
        if (name.isBlank()) return
        val spot = RendezvousSpot(
            id = "custom_${platformUuid().take(6)}",
            name = name.trim(),
            category = "集合",
            latitude = lat,
            longitude = lon,
            note = note.ifBlank { currentStrings().services.defaultCustomSpotNote },
            iconEmoji = "pin"
        )
        mutate { it.copy(prefs = it.prefs.copy(customRendezvousSpots = it.prefs.customRendezvousSpots + spot)) }
        showToast(currentStrings().services.toastSpotSavedFmt.fmt(spot.name))
    }
    override fun toggleExtension(id: String) = mutate { st ->
        val next = if (id in st.prefs.enabledExtensions) st.prefs.enabledExtensions - id else st.prefs.enabledExtensions + id
        st.copy(prefs = st.prefs.copy(enabledExtensions = next))
    }
    override fun addCustomSticker(sticker: String) {
        if (sticker.isBlank()) return
        mutate { it.copy(prefs = it.prefs.copy(customStickers = (it.prefs.customStickers + sticker.trim()).distinct())) }
    }
    override fun updateShioriConfig(templateId: Int, color: String, customTitle: String, stickersCsv: String) {
        mutate { it.copy(prefs = it.prefs.copy(shioriTemplateId = templateId, shioriThemeColor = color, shioriCustomTitle = customTitle, shioriStickersCsv = stickersCsv)) }
        showToast(currentStrings().services.toastShioriUpdated)
    }

    override fun updateAiConfig(model: String, persona: String, temperature: Float, killSwitch: Boolean) = mutate {
        it.copy(
            prefs = it.prefs.copy(
                aiModel = AiPresetsCatalog.normalizeModelName(model),
                aiPersona = persona,
                aiTemperature = temperature,
                aiKillSwitchActive = killSwitch
            )
        )
    }
    override fun addAgentMemory(category: String, key: String, value: String) {
        if (key.isBlank()) return
        mutate { it.copy(agentMemories = it.agentMemories + AiAgentMemory(id = nextEntityId(), category = category, memoryKey = key.trim(), memoryValue = value.trim())) }
    }
    override fun deleteAgentMemory(memory: AiAgentMemory) = mutate { st -> st.copy(agentMemories = st.agentMemories.filterNot { it.id == memory.id }) }
    override fun clearAiChatHistory() {
        _aiMessages.value = listOf(
            AiChatBubble(
                isUser = false,
                text = currentStrings().services.greetingAiChat,
                isLiveApi = DesktopAiAndUpdateService.hasConfiguredGeminiKey()
            )
        )
        _pendingAiProposals.value = emptyList()
        _aiStreamingText.value = ""
        _aiErrorMessage.value = null
        lastAiPromptRequest = null
        showToast(currentStrings().services.toastAiReset)
    }
    override fun requestAiReadinessOptimization() = sendAiPrompt("Please optimize today's itinerary, pacing, and packing checklist for our family trip.")

    override fun clearAiError() {
        _aiErrorMessage.value = null
    }

    override fun retryLastAiPrompt() {
        val last = lastAiPromptRequest ?: return
        _aiErrorMessage.value = null
        sendAiPrompt(last.first, last.second)
    }

    override fun requestStructuredItineraryPlan(daysCount: Int, styleHint: String) {
        val lang = currentLanguage()
        val s = AppLocalization.stringsFor(lang)
        if (_isAiThinking.value) return showToast(s.services.toastAiBusy)
        if (store.prefs.aiKillSwitchActive) return showToast(s.services.toastAiKillSwitch)
        val plan = _uiState.value.activePlan
        val contextText = buildString {
            if (plan != null) {
                appendLine("Trip: ${plan.title}, Destination: ${plan.destinations}, Duration: ${plan.days}, Transport: ${plan.transport}, Lodging: ${plan.accommodation}, Start: ${plan.startDateString}")
            }
            appendLine("Members: ${store.members.joinToString { "${it.name}(${it.role})" }}")
        }
        _aiErrorMessage.value = null
        _aiStreamingText.value = V70Translations.forLanguage(lang).aiStreamingBadge
        _isAiThinking.value = true
        scope.launch {
            try {
                DesktopAiAndUpdateService.generateStructuredTripPlan(
                    tripContext = contextText,
                    daysCount = daysCount.coerceIn(1, 7),
                    styleHint = styleHint,
                    memories = store.agentMemories,
                    language = lang,
                    modelName = AiPresetsCatalog.normalizeModelName(store.prefs.aiModel)
                ).onSuccess { (summary, proposals) ->
                    val display = summary.ifBlank { V70Translations.forLanguage(lang).aiStructuredPlanBtn }
                    _aiMessages.value = _aiMessages.value + AiChatBubble(
                        isUser = false,
                        text = display,
                        isLiveApi = true,
                        proposals = proposals
                    )
                    if (proposals.isNotEmpty()) _pendingAiProposals.value = proposals
                }.onFailure { err ->
                    val msg = err.message ?: s.services.syncErrorShort
                    _aiErrorMessage.value = msg
                    AppDiagnosticsLog.error(DiagnosticCategory.AI, "Desktop JSON plan failed: $msg")
                }
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun scanReceiptAndProposeExpense(imageBase64: String) {
        val lang = currentLanguage()
        val s = AppLocalization.stringsFor(lang)
        if (_isAiThinking.value) return showToast(s.services.toastAiBusy)
        if (store.prefs.aiKillSwitchActive) return showToast(s.services.toastAiKillSwitch)
        val contextText = _uiState.value.activePlan?.let { "${it.title} (${it.destinations})" } ?: s.appTitle
        _aiErrorMessage.value = null
        _aiStreamingText.value = V70Translations.forLanguage(lang).aiReceiptPromptHint
        _isAiThinking.value = true
        scope.launch {
            try {
                DesktopAiAndUpdateService.analyzeReceiptImage(
                    imageBase64 = imageBase64,
                    tripContext = contextText,
                    language = lang,
                    modelName = AiPresetsCatalog.normalizeModelName(store.prefs.aiModel)
                ).onSuccess { (summary, proposal) ->
                    _aiMessages.value = _aiMessages.value + AiChatBubble(
                        isUser = false,
                        text = summary,
                        isLiveApi = true,
                        proposals = listOf(proposal)
                    )
                    _pendingAiProposals.value = listOf(proposal)
                }.onFailure { err ->
                    val msg = err.message ?: s.services.syncErrorShort
                    _aiErrorMessage.value = msg
                    AppDiagnosticsLog.error(DiagnosticCategory.AI, "Desktop receipt OCR failed: $msg")
                }
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun sendAiPrompt(prompt: String, imageBase64: String?) {
        val lang = currentLanguage()
        val s = AppLocalization.stringsFor(lang)
        if (_isAiThinking.value) return showToast(s.services.toastAiBusy)
        if (store.prefs.aiKillSwitchActive) return showToast(s.services.toastAiKillSwitch)
        val clean = prompt.trim()
        if (clean.isBlank()) return
        lastAiPromptRequest = clean to imageBase64
        _aiErrorMessage.value = null
        _aiStreamingText.value = ""
        val history = _aiMessages.value.drop(1).map { AiHistoryTurn(isUser = it.isUser, text = it.text) }
        _aiMessages.value = _aiMessages.value + AiChatBubble(isUser = true, text = clean)
        _isAiThinking.value = true
        scope.launch {
            try {
                val reply = DesktopAiAndUpdateService.chatWithConcierge(
                    prompt = clean,
                    activePlan = _uiState.value.activePlan,
                    persona = store.prefs.aiPersona,
                    temperature = store.prefs.aiTemperature,
                    memories = store.agentMemories,
                    language = lang,
                    imageBase64 = imageBase64,
                    chatHistory = history,
                    modelName = AiPresetsCatalog.normalizeModelName(store.prefs.aiModel),
                    onPartialText = { partial -> _aiStreamingText.value = partial }
                )
                if (reply.errorMessage != null) {
                    _aiErrorMessage.value = reply.errorMessage
                } else {
                    _aiMessages.value = _aiMessages.value + AiChatBubble(
                        isUser = false,
                        text = reply.displayText,
                        isLiveApi = reply.isLiveApi,
                        proposals = reply.proposals
                    )
                    if (reply.proposals.isNotEmpty()) _pendingAiProposals.value = reply.proposals
                }
            } finally {
                _aiStreamingText.value = ""
                _isAiThinking.value = false
            }
        }
    }

    override fun dismissPendingProposals() { _pendingAiProposals.value = emptyList() }
    override fun applySingleAiProposal(proposal: AiActionProposal) {
        val tid = _uiState.value.activePlan?.id ?: return
        if (!applyProposalInternal(tid, proposal)) return
        _pendingAiProposals.value = _pendingAiProposals.value.filterNot { it == proposal }
        showToast(currentStrings().services.toastAiAppliedSingleFmt.fmt(proposal.title))
    }
    override fun applyAiProposals(proposals: List<AiActionProposal>) {
        val tid = _uiState.value.activePlan?.id ?: return
        var applied = 0
        proposals.forEach { if (applyProposalInternal(tid, it)) applied++ }
        _pendingAiProposals.value = emptyList()
        if (applied > 0) {
            showToast(currentStrings().services.toastAiAppliedMultiFmt.fmt(applied))
        }
    }

    private fun applyProposalInternal(tid: Int, p: AiActionProposal): Boolean {
        val cleanTitle = p.title.trim()
        if (cleanTitle.isBlank()) return false
        return when (p.type.uppercase()) {
            "ADD_TIMELINE" -> { addTimelineItem(p.day, p.time, cleanTitle, p.note); true }
            "ADD_CHECKLIST" -> { addChecklistItem(cleanTitle); true }
            "ADD_FOOD" -> { addFoodPlan(p.day, V61Translations.normalizeFoodMealType(p.category), cleanTitle, p.time, false, p.note, p.amount); true }
            "ADD_WISH" -> { addWishPlace(cleanTitle, V61Translations.normalizeWishCategory(p.category), "", 4, p.note); true }
            "ADD_EXPENSE" -> { addExpense(cleanTitle, p.amount.coerceAtLeast(0L), currentActorName(), "全員", V61Translations.normalizeExpenseCategory(p.category)); true }
            "SAVE_MEMORY" -> { addAgentMemory(p.category.ifBlank { "FAMILY_PREFERENCE" }, cleanTitle, p.note.ifBlank { cleanTitle }); true }
            else -> false
        }
    }

    override suspend fun buildPortableBundlesForPlans(planIds: List<Int>): List<ShioriPortableBundle> =
        store.plans.filter { it.id in planIds }.map { p ->
            ShioriPortableBundle(
                plan = p,
                timeline = store.timeline.filter { it.travelId == p.id },
                checklist = store.checklist.filter { it.travelId == p.id },
                foodPlans = store.foodPlans.filter { it.travelId == p.id },
                wishPlaces = store.wishPlaces.filter { it.travelId == p.id },
                budget = store.budgets.find { it.travelId == p.id }
            )
        }

    override fun importPortableBundles(bundles: List<ShioriPortableBundle>) {
        if (bundles.isEmpty()) return
        var lastId = -1
        mutate { st ->
            var accPlans = st.plans
            var accTl = st.timeline
            var accCl = st.checklist
            var accFd = st.foodPlans
            var accWs = st.wishPlaces
            var accBg = st.budgets
            bundles.forEach { b ->
                val nid = nextEntityId()
                accPlans = accPlans + b.plan.copy(id = nid, syncId = platformUuid())
                accTl = accTl + b.timeline.map { it.copy(id = nextEntityId(), travelId = nid) }
                accCl = accCl + b.checklist.map { it.copy(id = nextEntityId(), travelId = nid) }
                accFd = accFd + b.foodPlans.map { it.copy(id = nextEntityId(), travelId = nid) }
                accWs = accWs + b.wishPlaces.map { it.copy(id = nextEntityId(), travelId = nid) }
                b.budget?.let { accBg = accBg + it.copy(travelId = nid) }
                lastId = nid
            }
            st.copy(plans = accPlans, timeline = accTl, checklist = accCl, foodPlans = accFd, wishPlaces = accWs, budgets = accBg, prefs = st.prefs.copy(activeTravelId = if (lastId > 0) lastId else st.prefs.activeTravelId))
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
                        else {
                            importPortableBundles(bundles)
                            showToast(v70.desktopFileImportedFmt.fmt(fileName))
                        }
                    }
                    .onFailure { showToast(v70.desktopUnsupportedFile) }
            }
            lower.endsWith(".ics") && !textContent.isNullOrBlank() -> {
                val tid = _uiState.value.activePlan?.id ?: return showToast(AppLocalization.stringsFor(lang).services.toastNeedPlanFirst)
                val parsed = TripAnalyticsEngine.parseIcsEventsToTimeline(textContent, tid)
                if (parsed.isEmpty()) {
                    showToast(v70.desktopUnsupportedFile)
                } else {
                    val existingKeys = store.timeline.filter { it.travelId == tid }
                        .map { "${it.day}|${it.time}|${it.activity}" }.toSet()
                    val candidateAdditions = parsed.filterNot { "${it.day}|${it.time}|${it.activity}" in existingKeys }
                    if (candidateAdditions.isEmpty()) {
                        showToast(currentStrings().services.toastDeduplicateNone)
                    } else {
                        pushUndo(tid)
                        mutate { st ->
                            val existingForPlan = st.timeline.filter { it.travelId == tid }.toMutableList()
                            val added = candidateAdditions.map { raw ->
                                val order = TripAnalyticsEngine.nextSortOrderForDay(existingForPlan, raw.day)
                                raw.copy(id = nextEntityId(), travelId = tid, sortOrder = order)
                                    .also { existingForPlan.add(it) }
                            }
                            st.copy(timeline = st.timeline + added)
                        }
                        showToast(v70.desktopFileImportedFmt.fmt(fileName))
                    }
                }
            }
            !imageBase64.isNullOrBlank() -> {
                scanReceiptAndProposeExpense(imageBase64)
                showToast(v70.desktopFileImportedFmt.fmt(fileName))
            }
            else -> showToast(v70.desktopUnsupportedFile)
        }
    }

    override fun deduplicateCurrentTrip() {
        val tid = _uiState.value.activePlan?.id ?: return
        var removed = 0
        mutate { st ->
            val tl = st.timeline.filter { it.travelId == tid }
            val dTl = tl.distinctBy { "${it.day}|${it.time}|${it.activity}" }
            removed += tl.size - dTl.size
            st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + dTl)
        }
        showToast(if (removed > 0) currentStrings().services.toastDeduplicateDoneFmt.fmt(removed) else currentStrings().services.toastDeduplicateNone)
    }

    override fun buildActiveShioriSnapshot(): ShioriTripSnapshot {
        val s = uiState.value
        val plan = s.activePlan ?: TravelPlan(0, s.prefs.shioriCustomTitle.ifBlank { currentStrings().appTitle }, currentStrings().services.defaultPlanDest, platformCurrentYear().toString(), currentStrings().services.defaultPlanDays, "", "", "計画中", "")
        return ShioriTripSnapshot(
            plan = plan,
            timeline = s.timeline,
            checklist = s.checklist,
            foodPlans = s.foodPlans,
            wishPlaces = s.wishPlaces,
            members = s.members,
            roomAllocations = s.roomAllocations,
            stickyNotes = s.stickyNotes,
            budget = s.budget,
            expenses = s.expenses,
            settlement = s.settlementSummary,
            rendezvousSpots = TravelCatalogs.defaultCrowdRendezvousSpots + s.prefs.customRendezvousSpots,
            bingoItems = s.prefs.bingoItems,
            familyGroupCode = s.prefs.activeFamilyGroupCode
        )
    }

    override suspend fun generateAiCodedShiori(stylePrompt: String, paperSize: ShioriPaperSize, inkSaver: Boolean): AiCodedShioriResult {
        _isGeneratingAiShiori.value = true
        return try {
            DesktopAiAndUpdateService.generateBookletHtml(buildActiveShioriSnapshot(), stylePrompt, paperSize, inkSaver, currentLanguage())
        } finally {
            _isGeneratingAiShiori.value = false
        }
    }

    override suspend fun refineAiCodedShiori(currentHtml: String, instruction: String): AiCodedShioriResult {
        _isGeneratingAiShiori.value = true
        return try {
            DesktopAiAndUpdateService.refineBookletHtml(
                currentHtml = currentHtml,
                instruction = instruction,
                snapshot = buildActiveShioriSnapshot(),
                language = currentLanguage(),
                modelName = AiPresetsCatalog.normalizeModelName(store.prefs.aiModel)
            )
        } finally {
            _isGeneratingAiShiori.value = false
        }
    }

    override fun saveShioriEdition(title: String, mode: String, stylePrompt: String, htmlContent: String) {
        val tid = _uiState.value.activePlan?.id ?: return
        val ed = SavedShioriEdition(id = platformUuid(), planId = tid, title = title.ifBlank { currentStrings().appTitle }, mode = mode, stylePrompt = stylePrompt, htmlContent = htmlContent)
        mutate { it.copy(prefs = it.prefs.copy(savedShioriEditions = listOf(ed) + it.prefs.savedShioriEditions)) }
        showToast(currentStrings().services.toastShioriSavedFmt.fmt(ed.title))
    }

    override fun deleteShioriEdition(id: String) {
        mutate { it.copy(prefs = it.prefs.copy(savedShioriEditions = it.prefs.savedShioriEditions.filterNot { e -> e.id == id })) }
        showToast(currentStrings().services.toastShioriDeleted)
    }

    override fun requestGoogleSignIn() {
        _signInError.value = null
        _showSignInDialog.value = true
    }

    fun dismissSignInDialog() {
        if (!_googleAuthState.value.isBusy) {
            _showSignInDialog.value = false
            _signInError.value = null
        }
    }

    /** Set before the work is queued, so an error from an earlier attempt never looks like the new result. */
    private fun beginSignIn() {
        _signInError.value = null
        _googleAuthState.value = _googleAuthState.value.copy(isBusy = true)
    }

    fun signInWithGoogleBrowser(clientId: String = "", clientSecret: String = "") {
        beginSignIn()
        scope.launch {
            syncService.signInWithGoogleBrowserLoopback(clientId, clientSecret, currentLanguage())
                .onSuccess { sess ->
                    onSignedInSessionReady(sess, quiet = false)
                    _showSignInDialog.value = false
                }
                .onFailure { err ->
                    _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
                    _signInError.value = err.message ?: "Google Sign-In failed"
                }
        }
    }

    fun signInWithEmail(email: String, password: String, createAccount: Boolean, displayNameHint: String = "") {
        beginSignIn()
        scope.launch {
            syncService.signInWithEmailPassword(email, password, createAccount, displayNameHint)
                .onSuccess { sess ->
                    onSignedInSessionReady(sess, quiet = false)
                    _showSignInDialog.value = false
                }
                .onFailure { err ->
                    _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
                    _signInError.value = err.message ?: "Authentication failed"
                }
        }
    }

    fun signInWithGoogleIdToken(rawIdToken: String) {
        beginSignIn()
        scope.launch {
            syncService.signInWithGoogleIdTokenPaste(rawIdToken)
                .onSuccess { sess ->
                    onSignedInSessionReady(sess, quiet = false)
                    _showSignInDialog.value = false
                }
                .onFailure { err ->
                    _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
                    _signInError.value = err.message ?: "ID token sign-in failed"
                }
        }
    }

    private fun onSignedInSessionReady(sess: DesktopAuthSession, quiet: Boolean) {
        _googleAuthState.value = GoogleAuthUiState(
            isAvailable = true,
            isSignedIn = sess.isSignedIn,
            uid = sess.uid,
            displayName = sess.displayName.ifBlank { currentActorName() },
            email = sess.email,
            isBusy = false
        )
        _syncStatusLabel.value = currentStrings().services.syncSignedInNoGroup
        if (!quiet) {
            showToast(sess.displayName.ifBlank { sess.email })
        }
        scope.launch {
            val acc = store.accounts.find { it.id == store.prefs.selectedAccountId } ?: store.accounts.firstOrNull()
            syncService.upsertUserProfile(
                displayName = sess.displayName.ifBlank { currentActorName() },
                avatarEmoji = acc?.avatarEmoji ?: "avatar_fox",
                activeFamilyGroupCode = store.prefs.activeFamilyGroupCode,
                familyRole = acc?.familyRole ?: "代表",
                preferences = acc?.preferences.orEmpty(),
                themeColorHex = acc?.themeColorHex ?: "#FF6F91"
            )
            refreshCloudGroupsAndActiveGroup()
            startCloudPollingLoop()
        }
    }

    private suspend fun refreshCloudGroupsAndActiveGroup() {
        syncService.listMyFamilyGroups()
            .onSuccess { groups ->
                groups.forEach { remoteGroupsByCode[it.inviteCode] = it }
                _myFamilyGroups.value = groups.map { it.toUi() }
                val activeCode = store.prefs.activeFamilyGroupCode.takeIf { DesktopFirebaseSyncService.isValidFamCode(it) }
                    ?: groups.firstOrNull()?.inviteCode.orEmpty()
                if (activeCode.isNotBlank()) {
                    if (store.prefs.activeFamilyGroupCode != activeCode) {
                        mutate(cloudHooks = false) { it.copy(prefs = it.prefs.copy(activeFamilyGroupCode = activeCode)) }
                    }
                    val activeGrp = remoteGroupsByCode[activeCode]
                        ?: syncService.fetchFamilyGroup(activeCode).getOrNull()?.also { remoteGroupsByCode[activeCode] = it }
                    _activeFamilyGroup.value = activeGrp?.toUi()
                    if (activeGrp != null) {
                        _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.fmt(activeGrp.inviteCode)
                        pullGroupRemoteStateAndChat(activeGrp.inviteCode)
                    }
                } else {
                    _activeFamilyGroup.value = null
                    _syncStatusLabel.value = currentStrings().services.syncSignedInNoGroup
                }
            }
    }

    override fun signOutFromGoogle() {
        pollingJob?.cancel()
        autoSyncJob?.cancel()
        autoBackupJob?.cancel()
        syncService.clearSession()
        _googleAuthState.value = GoogleAuthUiState(isAvailable = true, isSignedIn = false, displayName = currentActorName())
        _activeFamilyGroup.value = null
        _myFamilyGroups.value = emptyList()
        _familyChatMessages.value = emptyList()
        _pendingSyncConflicts.value = emptyList()
        pendingConflictsMap.clear()
        loadedChat = null
        _syncStatusLabel.value = currentStrings().services.syncSignInHint
        showToast(currentStrings().services.toastSignedOut)
    }

    override fun createFamilyGroup(groupName: String) {
        if (!syncService.currentSession().isSignedIn) {
            requestGoogleSignIn()
            showToast(currentStrings().services.toastCreateGroupNeedAuth)
            return
        }
        scope.launch {
            _isFamilySyncBusy.value = true
            val acc = store.accounts.find { it.id == store.prefs.selectedAccountId } ?: store.accounts.firstOrNull()
            syncService.createFamilyGroup(
                groupName = groupName,
                ownerName = _googleAuthState.value.displayName.ifBlank { currentActorName() },
                ownerRole = acc?.familyRole ?: "代表",
                ownerAvatar = acc?.avatarEmoji ?: "avatar_fox",
                language = currentLanguage()
            ).onSuccess { grp ->
                remoteGroupsByCode[grp.inviteCode] = grp
                _activeFamilyGroup.value = grp.toUi()
                _myFamilyGroups.value = (_myFamilyGroups.value.filterNot { it.inviteCode == grp.inviteCode } + grp.toUi())
                mutate(cloudHooks = false) { it.copy(prefs = it.prefs.copy(activeFamilyGroupCode = grp.inviteCode)) }
                syncService.upsertUserProfile(
                    displayName = _googleAuthState.value.displayName.ifBlank { currentActorName() },
                    avatarEmoji = acc?.avatarEmoji ?: "avatar_fox",
                    activeFamilyGroupCode = grp.inviteCode,
                    familyRole = acc?.familyRole ?: "代表",
                    preferences = acc?.preferences.orEmpty(),
                    themeColorHex = acc?.themeColorHex ?: "#FF6F91"
                )
                pushActiveTripToGroup(grp, notifyOnSuccess = false)
                startCloudPollingLoop()
                _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.fmt(grp.inviteCode)
                showToast(currentStrings().services.syncCompleteFmt.fmt(grp.inviteCode))
            }.onFailure { err ->
                showToast(err.message ?: currentStrings().services.syncLoadGroupError)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun selectFamilyGroup(code: String) {
        val clean = DesktopFirebaseSyncService.normalizeFamCode(code)
        if (!DesktopFirebaseSyncService.isValidFamCode(clean)) return
        _pendingSyncConflicts.value = emptyList()
        pendingConflictsMap.clear()
        mutate(cloudHooks = false) { it.copy(prefs = it.prefs.copy(activeFamilyGroupCode = clean)) }
        scope.launch {
            _isFamilySyncBusy.value = true
            val grp = remoteGroupsByCode[clean] ?: syncService.fetchFamilyGroup(clean).getOrNull()
            if (grp != null) {
                remoteGroupsByCode[clean] = grp
                _activeFamilyGroup.value = grp.toUi()
                _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.fmt(clean)
                pullGroupRemoteStateAndChat(clean)
                startCloudPollingLoop()
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun leaveActiveFamilyGroup() {
        pollingJob?.cancel()
        _activeFamilyGroup.value = null
        _familyChatMessages.value = emptyList()
        _pendingSyncConflicts.value = emptyList()
        pendingConflictsMap.clear()
        loadedChat = null
        mutate(cloudHooks = false) { it.copy(prefs = it.prefs.copy(activeFamilyGroupCode = "")) }
        _syncStatusLabel.value = if (syncService.currentSession().isSignedIn) {
            currentStrings().services.syncSignedInNoGroup
        } else {
            currentStrings().services.syncSignInHint
        }
        showToast(currentStrings().services.toastStoppedGroupSync)
    }

    override fun syncNow() {
        if (!syncService.currentSession().isSignedIn) {
            requestGoogleSignIn()
            return
        }
        val groupCode = _activeFamilyGroup.value?.inviteCode ?: store.prefs.activeFamilyGroupCode
        val grp = remoteGroupsByCode[groupCode]
        if (grp == null) {
            scope.launch { refreshCloudGroupsAndActiveGroup() }
            return
        }
        scope.launch {
            _isFamilySyncBusy.value = true
            pushActiveTripToGroup(grp, notifyOnSuccess = true)
            pullGroupRemoteStateAndChat(grp.inviteCode)
            _isFamilySyncBusy.value = false
        }
    }

    override fun syncSelectedPlansNow(planIds: List<Int>) {
        if (!syncService.currentSession().isSignedIn) {
            requestGoogleSignIn()
            return
        }
        val groupCode = _activeFamilyGroup.value?.inviteCode ?: store.prefs.activeFamilyGroupCode
        val grp = remoteGroupsByCode[groupCode] ?: return
        scope.launch {
            _isFamilySyncBusy.value = true
            var count = 0
            planIds.forEach { pid ->
                val plan = store.plans.find { it.id == pid } ?: return@forEach
                if (pushPlanPayloadToGroup(grp, plan)) count++
            }
            pullGroupRemoteStateAndChat(grp.inviteCode)
            _isFamilySyncBusy.value = false
            showToast(currentStrings().services.syncCompleteFmt.fmt("${grp.inviteCode} ($count)"))
        }
    }

    override fun sendFamilyGroupChat(text: String, isImportant: Boolean) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val groupCode = _activeFamilyGroup.value?.inviteCode ?: store.prefs.activeFamilyGroupCode
        val grp = remoteGroupsByCode[groupCode]
        if (grp != null && syncService.currentSession().isSignedIn) {
            scope.launch {
                val acc = store.accounts.find { it.id == store.prefs.selectedAccountId } ?: store.accounts.firstOrNull()
                syncService.sendFamilyChatMessage(
                    group = grp,
                    senderName = currentActorName(),
                    senderAvatar = acc?.avatarEmoji ?: "chat",
                    text = clean,
                    isImportant = isImportant
                ).onSuccess {
                    syncService.listFamilyChat(grp.inviteCode).onSuccess { _familyChatMessages.value = it }
                }.onFailure { err ->
                    showToast(err.message ?: currentStrings().services.syncShioriError)
                }
            }
        } else {
            sendChatMessage(currentActorName(), clean)
        }
    }

    override fun sendFamilyCheckIn(state: CheckInStateCode, note: String, areaLabel: String) {
        val lang = currentLanguage()
        val s = AppLocalization.stringsFor(lang)
        val group = _activeFamilyGroup.value
        val actor = currentActorName()
        val acc = store.accounts.find { it.id == store.prefs.selectedAccountId } ?: store.accounts.firstOrNull()
        val role = acc?.familyRole ?: "家族"
        val avatar = acc?.avatarEmoji ?: "avatar_fox"
        val statusLabel = V70Translations.checkInLabel(state, lang)
        val detail = listOf(statusLabel, areaLabel.trim(), note.trim()).filter { it.isNotBlank() }.joinToString(" · ")

        if (group == null || !syncService.currentSession().isSignedIn) {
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

        scope.launch {
            _isFamilySyncBusy.value = true
            syncService.updateMemberCheckIn(
                groupCode = group.inviteCode,
                memberName = actor,
                memberRole = role,
                memberAvatar = avatar,
                checkInState = state.name,
                checkInNote = note,
                checkInArea = areaLabel
            ).onSuccess { updated ->
                remoteGroupsByCode[updated.inviteCode] = updated
                _activeFamilyGroup.value = updated.toUi()
                val myUid = syncService.currentSession().uid
                seenMemberCheckInTimestamps[myUid] = updated.members.find { it.uid == myUid }?.checkInAtMs ?: platformCurrentTimeMillis()
                pushFamilyNotificationEvent(
                    title = "$actor: $statusLabel",
                    body = detail,
                    category = if (state == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                    isAlert = state == CheckInStateCode.NEED_HELP
                )
                showToast(statusLabel)
            }.onFailure { err ->
                showToast(err.message ?: s.services.syncErrorShort)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun markFamilyAlertsRead() {
        _unreadFamilyAlertCount.value = 0
    }

    override fun setFullCloudAutoSaveEnabled(enabled: Boolean) {
        mutate { it.copy(prefs = it.prefs.copy(fullCloudAutoSaveEnabled = enabled)) }
        val s = currentStrings().services
        showToast(if (enabled) s.toastCloudAutoSaveOn else s.toastCloudAutoSaveOff)
        if (enabled && syncService.currentSession().isSignedIn) {
            scheduleCloudAutoBackup()
        }
    }

    override fun backupAllToCloudNow() {
        if (!syncService.currentSession().isSignedIn) {
            requestGoogleSignIn()
            showToast(currentStrings().services.toastBackupNeedAuth)
            return
        }
        scope.launch {
            performFullCloudBackup(notifyOnSuccess = true)
        }
    }

    override fun restoreAllFromCloudNow() {
        if (!syncService.currentSession().isSignedIn) {
            requestGoogleSignIn()
            showToast(currentStrings().services.toastRestoreNeedAuth)
            return
        }
        scope.launch {
            _isCloudBackupBusy.value = true
            val s = currentStrings().services
            syncService.fetchFullUserBackup()
                .onFailure { err ->
                    showToast(s.toastRestoreReadErrorFmt.fmt(err.message ?: ""))
                }
                .onSuccess { bundle ->
                    if (bundle == null) {
                        showToast(s.toastBackupNotFound)
                        return@onSuccess
                    }
                    val restoredPrefs = runCatching {
                        DesktopFirebaseSyncService.jsonCodec.decodeFromString<PreferencesCloudBackupPayload>(bundle.preferencesJson)
                    }.getOrNull()
                    mutate(cloudHooks = false) { prev ->
                        val nextPrefs = if (restoredPrefs != null) {
                            prev.prefs.copy(
                                themeId = runCatching { ExpressiveThemeId.valueOf(restoredPrefs.themeId) }.getOrDefault(prev.prefs.themeId),
                                isDarkMode = restoredPrefs.isDarkMode,
                                oledBlack = restoredPrefs.oledBlack,
                                uiStyleCode = UiStyle.fromCode(restoredPrefs.uiStyleCode).code,
                                useDynamicColor = restoredPrefs.useDynamicColor,
                                fontScale = restoredPrefs.fontScale,
                                disableInAppBrowser = restoredPrefs.disableInAppBrowser,
                                useDefaultExternalBrowser = restoredPrefs.useDefaultExternalBrowser,
                                flowingGradientsEnabled = restoredPrefs.flowingGradientsEnabled,
                                gradientFlowSpeed = restoredPrefs.gradientFlowSpeed,
                                hapticsEnabled = restoredPrefs.hapticsEnabled,
                                appLanguageCode = restoredPrefs.appLanguageCode.ifBlank { prev.prefs.appLanguageCode },
                                activeFamilyGroupCode = restoredPrefs.activeFamilyGroupCode.ifBlank { prev.prefs.activeFamilyGroupCode },
                                selectedAccountId = restoredPrefs.selectedAccountId.ifBlank { prev.prefs.selectedAccountId },
                                activeTravelId = bundle.plans.firstOrNull()?.id ?: -1,
                                hydrationTargetMl = restoredPrefs.hydrationTargetMl,
                                customBathTypes = restoredPrefs.customBathTypes.ifEmpty { prev.prefs.customBathTypes },
                                fullCloudAutoSaveEnabled = restoredPrefs.fullCloudAutoSaveEnabled,
                                lastCloudBackupAt = bundle.backedUpAt.takeIf { it > 0L } ?: platformCurrentTimeMillis(),
                                childPassports = restoredPrefs.childPassports,
                                timeCapsules = restoredPrefs.timeCapsules,
                                bingoItems = restoredPrefs.bingoItems.ifEmpty { prev.prefs.bingoItems },
                                customRendezvousSpots = restoredPrefs.customRendezvousSpots,
                                enabledExtensions = restoredPrefs.enabledExtensions.toSet().ifEmpty { prev.prefs.enabledExtensions },
                                customStickers = restoredPrefs.customStickers.ifEmpty { prev.prefs.customStickers },
                                savedShioriEditions = restoredPrefs.savedShioriEditions,
                                onboardingCompleted = true
                            )
                        } else {
                            prev.prefs.copy(
                                activeTravelId = bundle.plans.firstOrNull()?.id ?: -1,
                                lastCloudBackupAt = bundle.backedUpAt.takeIf { it > 0L } ?: platformCurrentTimeMillis(),
                                onboardingCompleted = true
                            )
                        }
                        DesktopPlannerState(
                            prefs = nextPrefs,
                            plans = bundle.plans,
                            members = bundle.members,
                            accounts = bundle.accounts,
                            invites = bundle.invites,
                            timeline = bundle.timelineItems
                                .groupBy { it.travelId }
                                .values
                                .flatMap { TripAnalyticsEngine.repairLegacyTimelineSortOrders(it) },
                            checklist = bundle.checklistItems,
                            budgets = bundle.budgets,
                            foodPlans = bundle.foodPlans,
                            stickyNotes = bundle.stickyNotes,
                            roomAllocations = bundle.roomAllocations,
                            chatMessages = bundle.chatMessages,
                            wishPlaces = bundle.wishPlaces,
                            stamps = bundle.stamps,
                            expenses = bundle.expenses,
                            onsenPlans = bundle.onsenPlans,
                            photos = bundle.photos,
                            taxiBookings = bundle.taxiBookings,
                            agentMemories = bundle.agentMemories,
                            nextId = prev.nextId,
                            syncVersions = prev.syncVersions
                        ).withUniqueIds()
                    }
                    showToast(s.toastRestoreSuccessFmt.fmt(bundle.plans.size))
                }
            _isCloudBackupBusy.value = false
        }
    }

    override fun resolveSyncConflictApplyRemote(conflict: SyncConflictUi) {
        val entry = pendingConflictsMap[conflict.planSyncId] ?: return
        applyRemotePayloadToStore(entry.first, entry.second)
        pendingConflictsMap.remove(conflict.planSyncId)
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
        showToast(currentStrings().services.toastConflictsApplyRemoteFmt.fmt(conflict.planTitle, conflict.updatedByName))
    }

    /** The user chose the local trip, so the next push may replace this remote version. */
    private fun acceptLocalOver(entry: Pair<DesktopSyncTripPayload, DesktopRemoteSyncStateDoc>) {
        val (payload, remote) = entry
        val key = "${remote.groupCode}:${remote.id}"
        mutate(cloudHooks = false) {
            it.copy(
                syncVersions = it.syncVersions + (key to remote.version),
                syncedTrips = it.syncedTrips + (key to payload),
                unsyncedTrips = it.unsyncedTrips + key
            )
        }
    }

    private fun snapshotOf(plan: TravelPlan): TripSnapshotBundle {
        val tid = plan.id
        return TripSnapshotBundle(
            plan = plan,
            timeline = store.timeline.filter { it.travelId == tid },
            checklist = store.checklist.filter { it.travelId == tid },
            foodPlans = store.foodPlans.filter { it.travelId == tid },
            wishPlaces = store.wishPlaces.filter { it.travelId == tid },
            stickyNotes = store.stickyNotes.filter { it.travelId == tid },
            roomAllocations = store.roomAllocations.filter { it.travelId == tid },
            expenses = store.expenses.filter { it.travelId == tid },
            budget = store.budgets.find { it.travelId == tid }
        )
    }

    private fun DesktopSyncTripPayload.toBundle() = TripSnapshotBundle(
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

    private fun DesktopSyncTripPayload.withContent(content: TripSnapshotBundle) = copy(
        plan = content.plan,
        timeline = content.timeline,
        checklist = content.checklist,
        foodPlans = content.foodPlans,
        wishPlaces = content.wishPlaces,
        stickyNotes = content.stickyNotes,
        roomAllocations = content.roomAllocations,
        expenses = content.expenses,
        budget = content.budget
    )

    override fun resolveSyncConflictKeepLocal(conflict: SyncConflictUi) {
        pendingConflictsMap.remove(conflict.planSyncId)?.let { acceptLocalOver(it) }
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
        scheduleCloudAutoPush()
        showToast(currentStrings().services.toastConflictsKeepLocalFmt.fmt(conflict.planTitle))
    }

    override fun resolveSyncConflictDuplicate(conflict: SyncConflictUi) {
        val entry = pendingConflictsMap[conflict.planSyncId] ?: return
        val newSyncId = platformUuid()
        val cloned = entry.first.copy(
            plan = entry.first.plan.copy(
                id = 0,
                syncId = newSyncId,
                title = "${entry.first.plan.title} (Copy)"
            )
        )
        applyRemotePayloadToStore(cloned, remote = null)
        pendingConflictsMap.remove(conflict.planSyncId)
        acceptLocalOver(entry)
        scheduleCloudAutoPush()
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
        showToast(currentStrings().services.toastConflictsDuplicateFmt.fmt(cloned.plan.title))
    }

    override fun resolveSyncConflictMergeBoth(conflict: SyncConflictUi) {
        val entry = pendingConflictsMap[conflict.planSyncId] ?: return
        val match = store.plans.find { it.syncId == conflict.planSyncId }
        val localSnap = if (match != null) {
            snapshotOf(match)
        } else {
            TripSnapshotBundle(plan = entry.first.plan)
        }
        val merged = SyncConflictMergeEngine.mergeNonDuplicates(localSnap, entry.first.toBundle())
        applyRemotePayloadToStore(entry.first.withContent(merged), entry.second)
        acceptLocalOver(entry)
        pendingConflictsMap.remove(conflict.planSyncId)
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
        scheduleCloudAutoPush()
        showToast("${V70Translations.forLanguage(currentLanguage()).conflictMergeBothBtn}: ${merged.plan.title}")
    }

    override fun dismissSyncConflict(conflict: SyncConflictUi) {
        pendingConflictsMap.remove(conflict.planSyncId)?.let { (_, remote) ->
            deferredConflicts["${remote.groupCode}:${remote.id}"] = remote.version
        }
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
    }

    private fun startCloudPollingLoop() {
        pollingJob?.cancel()
        if (!syncService.currentSession().isSignedIn) return
        pollingJob = scope.launch {
            var failures = 0
            var watcher: Job? = null
            while (isActive) {
                val idle = platformCurrentTimeMillis() - lastSyncActivityMs > SYNC_IDLE_AFTER_MS
                val base = if (idle) SYNC_POLL_IDLE_MS else SYNC_POLL_ACTIVE_MS
                // With the realtime channel up, changes announce themselves and polling is only a safety net.
                val wait = if (realtimeLive && failures == 0) SYNC_POLL_MAX_MS
                else (base shl failures.coerceAtMost(4)).coerceAtMost(SYNC_POLL_MAX_MS)
                withTimeoutOrNull(wait) { cloudWake.receive() }
                val code = store.prefs.activeFamilyGroupCode
                if (watchedGroupCode != code || watcher?.isActive != true) {
                    watcher?.cancel()
                    realtimeLive = false
                    watchedGroupCode = code
                    if (syncService.currentSession().isSignedIn && DesktopFirebaseSyncService.isValidFamCode(code)) {
                        watcher = launch { watchCloud(code) }
                    }
                }
                if (!syncService.currentSession().isSignedIn || !DesktopFirebaseSyncService.isValidFamCode(code)) continue
                val group = syncService.fetchFamilyGroup(code).onSuccess { grp ->
                    if (grp != null) {
                        remoteGroupsByCode[code] = grp
                        if (store.prefs.activeFamilyGroupCode == code) _activeFamilyGroup.value = grp.toUi()
                    }
                }
                val ok = group.isSuccess && pullGroupRemoteStateAndChat(code)
                failures = if (ok) 0 else failures + 1
                // Edits made offline go out here once the connection is back.
                if (ok) pushUnsyncedTrips(code)
            }
        }
    }

    /** Keeps the realtime channel open. While it is down, the polling loop falls back to its short interval. */
    private suspend fun watchCloud(code: String) {
        var retryMs = REALTIME_RETRY_MIN_MS
        while (true) {
            try {
                syncService.watchGroup(
                    code,
                    onReady = {
                        retryMs = REALTIME_RETRY_MIN_MS
                        if (watchedGroupCode == code) realtimeLive = true
                        cloudWake.trySend(Unit)
                    },
                    onChange = { cloudWake.trySend(Unit) }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Blocked by a proxy, offline or expired: try again below.
            }
            if (watchedGroupCode == code) {
                realtimeLive = false
                cloudWake.trySend(Unit)
            }
            delay(retryMs)
            retryMs = (retryMs * 2).coerceAtMost(SYNC_POLL_MAX_MS)
        }
    }

    private fun scheduleCloudAutoPush() {
        val code = store.prefs.activeFamilyGroupCode
        if (!syncService.currentSession().isSignedIn || !DesktopFirebaseSyncService.isValidFamCode(code)) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(150L)
            // Not cancelled by the next edit: that edit is still marked unsynced and gets its own push.
            withContext(NonCancellable) { pushUnsyncedTrips(code) }
        }
    }

    private suspend fun pushUnsyncedTrips(code: String) {
        val st = store
        val waiting = st.plans.filter { plan ->
            val key = tripKey(code, plan.syncId)
            key in st.unsyncedTrips && !deferredConflicts.containsKey(key) && !pendingConflictsMap.containsKey(plan.syncId)
        }
        if (waiting.isEmpty()) return
        val grp = remoteGroupsByCode[code] ?: syncService.fetchFamilyGroup(code).getOrNull() ?: return
        waiting.forEach { pushPlanPayloadToGroup(grp, it, notifyOnError = false) }
    }

    private fun scheduleCloudAutoBackup() {
        autoBackupJob?.cancel()
        autoBackupJob = scope.launch {
            delay(2_000L)
            performFullCloudBackup(notifyOnSuccess = false)
        }
    }

    private suspend fun performFullCloudBackup(notifyOnSuccess: Boolean) {
        if (!syncService.currentSession().isSignedIn) return
        _isCloudBackupBusy.value = true
        val snapshot = store
        val prefsJson = DesktopFirebaseSyncService.jsonCodec.encodeToString(
            DesktopPreferencesSnapshotToPayload(snapshot.prefs)
        )
        val bundle = DesktopFullBackupBundle(
            schemaVersion = 1,
            backedUpAt = platformCurrentTimeMillis(),
            plans = snapshot.plans,
            members = snapshot.members,
            accounts = snapshot.accounts,
            invites = snapshot.invites,
            onsenPlans = snapshot.onsenPlans,
            checklistItems = snapshot.checklist,
            budgets = snapshot.budgets,
            photos = snapshot.photos,
            timelineItems = snapshot.timeline,
            chatMessages = snapshot.chatMessages,
            stickyNotes = snapshot.stickyNotes,
            roomAllocations = snapshot.roomAllocations,
            foodPlans = snapshot.foodPlans,
            wishPlaces = snapshot.wishPlaces,
            stamps = snapshot.stamps,
            expenses = snapshot.expenses,
            taxiBookings = snapshot.taxiBookings,
            agentMemories = snapshot.agentMemories,
            preferencesJson = prefsJson
        )
        val s = currentStrings().services
        syncService.saveFullUserBackup(bundle, AppBuildInfo.APP_VERSION_NAME)
            .onSuccess {
                mutate(cloudHooks = false) { it.copy(prefs = it.prefs.copy(lastCloudBackupAt = bundle.backedUpAt)) }
                if (notifyOnSuccess) showToast(s.toastBackupSuccessFmt.fmt(bundle.plans.size))
            }
            .onFailure { err ->
                if (notifyOnSuccess) showToast(s.toastBackupErrorFmt.fmt(err.message ?: ""))
            }
        _isCloudBackupBusy.value = false
    }

    private suspend fun pushActiveTripToGroup(grp: DesktopRemoteGroupDoc, notifyOnSuccess: Boolean) {
        val active = uiState.value.activePlan ?: store.plans.firstOrNull() ?: return
        val ok = pushPlanPayloadToGroup(grp, active)
        if (ok && notifyOnSuccess) {
            showToast(currentStrings().services.syncCompleteFmt.fmt(grp.inviteCode))
        }
    }

    private suspend fun pushPlanPayloadToGroup(
        grp: DesktopRemoteGroupDoc,
        plan: TravelPlan,
        notifyOnError: Boolean = true
    ): Boolean {
        val key = tripKey(grp.inviteCode, plan.syncId)
        val result = cloudMutex.withLock {
            val st = store
            val tid = plan.id
            val current = st.plans.find { it.id == tid } ?: return false
            val payload = DesktopSyncTripPayload(
                plan = current,
                timeline = st.timeline.filter { it.travelId == tid },
                checklist = st.checklist.filter { it.travelId == tid },
                foodPlans = st.foodPlans.filter { it.travelId == tid },
                wishPlaces = st.wishPlaces.filter { it.travelId == tid },
                stickyNotes = st.stickyNotes.filter { it.travelId == tid },
                roomAllocations = st.roomAllocations.filter { it.travelId == tid },
                expenses = st.expenses.filter { it.travelId == tid },
                budget = st.budgets.find { it.travelId == tid },
                clientDeviceId = deviceId,
                mutationToken = platformUuid()
            )
            syncService.pushSyncTripState(
                group = grp,
                payload = payload,
                updatedByName = _googleAuthState.value.displayName.ifBlank { currentActorName() },
                nextVersion = (st.syncVersions[key] ?: 0) + 1
            ).onSuccess { newVer ->
                mutate(cloudHooks = false) { now ->
                    // An edit made while this was being sent keeps the trip marked, so it is sent next.
                    val sent = now.sharedTripContent(tid) == st.sharedTripContent(tid)
                    now.copy(
                        syncVersions = now.syncVersions + (key to newVer),
                        syncedTrips = now.syncedTrips + (key to payload),
                        unsyncedTrips = if (sent) now.unsyncedTrips - key else now.unsyncedTrips
                    )
                }
                _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.fmt(grp.inviteCode)
            }
        }
        result.onFailure { err ->
            if (err is DesktopStaleSyncException) {
                pullGroupRemoteStateAndChat(grp.inviteCode)
            } else {
                _syncStatusLabel.value = currentStrings().services.syncErrorShort
                if (notifyOnError) showToast(err.message ?: currentStrings().services.syncShioriError)
            }
        }
        return result.isSuccess
    }

    /** Returns false when the cloud could not be read, so that the caller can slow down. */
    private suspend fun pullGroupRemoteStateAndChat(groupCode: String): Boolean {
        val trips = cloudMutex.withLock { pullChangedTrips(groupCode) }
        notifyNewCheckIns(groupCode)
        return pullChat(groupCode) && trips
    }

    private suspend fun pullChangedTrips(groupCode: String): Boolean {
        val heads = syncService.listGroupSyncHeads(groupCode).getOrElse { return false }
        remoteGroupsByCode[groupCode]?.let { shareTripsWithNewMembers(it, heads) }
        var ok = true
        heads.forEach { head ->
            val key = "$groupCode:${head.id}"
            val alreadyAsked = deferredConflicts[key] == head.version ||
                pendingConflictsMap.values.any { (_, doc) -> doc.id == head.id && doc.version == head.version }
            if (head.version <= (store.syncVersions[key] ?: 0) || alreadyAsked) return@forEach
            val doc = syncService.fetchGroupSyncState(groupCode, head.id).getOrElse {
                ok = false
                return@forEach
            } ?: return@forEach
            val payload = runCatching {
                DesktopFirebaseSyncService.jsonCodec.decodeFromString<DesktopSyncTripPayload>(doc.payloadJson)
            }.getOrNull() ?: return@forEach
            lastSyncActivityMs = platformCurrentTimeMillis()
            receiveRemoteTrip(payload, doc)
        }
        return ok
    }

    // Holds the store lock, so that an edit cannot slip in between the unsynced check and the replacement.
    @Synchronized
    private fun receiveRemoteTrip(payload: DesktopSyncTripPayload, doc: DesktopRemoteSyncStateDoc) {
        val key = "${doc.groupCode}:${doc.id}"
        // Our own write whose answer was lost on the way back.
        if (payload.clientDeviceId == deviceId) {
            mutate(cloudHooks = false) {
                it.copy(syncVersions = it.syncVersions + (key to doc.version), syncedTrips = it.syncedTrips + (key to payload))
            }
            return
        }
        val remoteSyncId = payload.plan.syncId.ifBlank { doc.id }
        val match = store.plans.find { it.syncId == remoteSyncId }
        if (match == null || key !in store.unsyncedTrips) {
            applyRemotePayloadToStore(payload, doc)
            return
        }
        val localSnap = snapshotOf(match)
        val remoteSnap = payload.toBundle()
        val sameUser = doc.updatedByUid.isNotBlank() && doc.updatedByUid == syncService.currentSession().uid
        store.syncedTrips[key]?.let { base ->
            TripThreeWayMerge.merge(base.toBundle(), localSnap, remoteSnap, preferLocal = sameUser)
        }?.let { merged ->
            applyRemotePayloadToStore(payload.withContent(merged), doc, cloudContent = payload)
            mutate(cloudHooks = false) { it.copy(unsyncedTrips = it.unsyncedTrips + key) }
            scheduleCloudAutoPush()
            return
        }
        pendingConflictsMap[remoteSyncId] = payload to doc
        val diff = SyncConflictMergeEngine.computeDiffUi(localSnap, remoteSnap)
        val conflictUi = SyncConflictUi(
            docId = doc.id,
            planSyncId = remoteSyncId,
            planTitle = payload.plan.title,
            updatedByName = doc.updatedByName.ifBlank { currentStrings().services.defaultRoleFamily },
            remoteVersion = doc.version,
            isCurrentlyOpen = match.id == store.prefs.activeTravelId,
            signature = "$remoteSyncId:${doc.version}",
            diff = diff
        )
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId } + conflictUi
    }

    private suspend fun shareTripsWithNewMembers(grp: DesktopRemoteGroupDoc, heads: List<DesktopRemoteSyncHead>) {
        heads.filterNot { it.memberUids.containsAll(grp.memberUids) }.forEach { head ->
            // Checked on every pull: a push that was under way when someone joined still writes the old member list.
            syncService.shareTripWithMembers(grp.inviteCode, head.id, grp.memberUids)
        }
    }

    private fun notifyNewCheckIns(groupCode: String) {
        remoteGroupsByCode[groupCode]?.let { grp ->
            val lang = currentLanguage()
            val myUid = syncService.currentSession().uid
            grp.members.forEach { member ->
                if (member.checkInAtMs > 0L) {
                    val prev = seenMemberCheckInTimestamps[member.uid]
                    if (prev != null && member.checkInAtMs > prev && member.uid != myUid) {
                        val stCode = runCatching { CheckInStateCode.valueOf(member.checkInState) }
                            .getOrDefault(CheckInStateCode.SAFE)
                        val label = V70Translations.checkInLabel(stCode, lang)
                        val body = listOf(label, member.checkInArea, member.checkInNote)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        pushFamilyNotificationEvent(
                            title = "${member.name}: $label",
                            body = body,
                            category = if (stCode == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                            isAlert = stCode == CheckInStateCode.NEED_HELP
                        )
                    }
                    seenMemberCheckInTimestamps[member.uid] = member.checkInAtMs
                }
            }
        }
    }

    private suspend fun pullChat(groupCode: String): Boolean {
        val loaded = loadedChat?.takeIf { it.first == groupCode }
        val newestId = syncService.latestFamilyChatId(groupCode).getOrElse { return false }
        if (loaded != null && loaded.second == newestId) return true
        val msgs = syncService.listFamilyChat(groupCode).getOrElse { return false }
        msgs.filter { it.isImportant }.forEach { msg ->
            val wasNew = seenImportantChatIds.add(msg.id)
            if (loaded != null && wasNew && msg.senderName != currentActorName()) {
                pushFamilyNotificationEvent(
                    title = "${msg.senderName} (${V70Translations.forLanguage(currentLanguage()).familyAlertsTitle})",
                    body = msg.text,
                    category = "ALERT",
                    isAlert = true
                )
            }
        }
        if (loaded != null) lastSyncActivityMs = platformCurrentTimeMillis()
        loadedChat = groupCode to msgs.lastOrNull()?.id
        _familyChatMessages.value = msgs
        return true
    }

    /** Replaces the trip with [payload]. With no [remote] it is added as a new trip the cloud does not have. */
    private fun applyRemotePayloadToStore(
        payload: DesktopSyncTripPayload,
        remote: DesktopRemoteSyncStateDoc?,
        cloudContent: DesktopSyncTripPayload = payload
    ) {
        val syncIdKey = payload.plan.syncId.ifBlank { remote?.id ?: platformUuid() }
        mutate(cloudHooks = false) { st ->
            val match = if (remote == null) null else st.plans.find { it.syncId == syncIdKey }
            val targetId = match?.id ?: nextEntityId()
            val normalizedPlan = payload.plan.copy(id = targetId, syncId = syncIdKey, updatedAt = platformCurrentTimeMillis())
            val nextPlans = if (match != null) {
                st.plans.map { if (it.id == targetId) normalizedPlan else it }
            } else {
                st.plans + normalizedPlan
            }
            val nextBudgets = st.budgets.filterNot { it.travelId == targetId } +
                listOfNotNull(payload.budget?.copy(travelId = targetId))
            st.copy(
                plans = nextPlans,
                timeline = st.timeline.filterNot { it.travelId == targetId } +
                    TripAnalyticsEngine.repairLegacyTimelineSortOrders(payload.timeline)
                        .map { it.copy(id = nextEntityId(), travelId = targetId) },
                checklist = st.checklist.filterNot { it.travelId == targetId } + payload.checklist.map { it.copy(id = nextEntityId(), travelId = targetId) },
                foodPlans = st.foodPlans.filterNot { it.travelId == targetId } + payload.foodPlans.map { it.copy(id = nextEntityId(), travelId = targetId) },
                wishPlaces = st.wishPlaces.filterNot { it.travelId == targetId } + payload.wishPlaces.map { it.copy(id = nextEntityId(), travelId = targetId) },
                stickyNotes = st.stickyNotes.filterNot { it.travelId == targetId } + payload.stickyNotes.map { it.copy(id = nextEntityId(), travelId = targetId) },
                roomAllocations = st.roomAllocations.filterNot { it.travelId == targetId } + payload.roomAllocations.map { it.copy(id = nextEntityId(), travelId = targetId) },
                expenses = st.expenses.filterNot { it.travelId == targetId } + payload.expenses.map { it.copy(id = nextEntityId(), travelId = targetId) },
                budgets = nextBudgets,
                prefs = if (st.prefs.activeTravelId <= 0) st.prefs.copy(activeTravelId = targetId) else st.prefs,
                syncVersions = if (remote == null) st.syncVersions
                else st.syncVersions + ("${remote.groupCode}:${remote.id}" to remote.version),
                syncedTrips = if (remote == null) st.syncedTrips
                else st.syncedTrips + ("${remote.groupCode}:${remote.id}" to cloudContent),
                unsyncedTrips = if (remote == null) st.unsyncedTrips
                else st.unsyncedTrips - "${remote.groupCode}:${remote.id}"
            )
        }
        if (remote != null) {
            _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.fmt(remote.groupCode)
        }
    }

    override fun checkForAppUpdate(forceIgnoreObtainium: Boolean) {
        scope.launch {
            _appUpdateState.value = AppUpdateUiState.Checking
            DesktopAiAndUpdateService.fetchLatestGitHubRelease()
                .onSuccess { rel ->
                    if (AppVersionComparator.isNewer(rel.versionName, AppBuildInfo.APP_VERSION_NAME)) {
                        _appUpdateState.value = AppUpdateUiState.UpdateAvailable(AppBuildInfo.APP_VERSION_NAME, rel)
                        showToast(currentStrings().services.toastUpdateAvailableFmt.fmt(rel.tagName))
                    } else {
                        _appUpdateState.value = AppUpdateUiState.UpToDate(AppBuildInfo.APP_VERSION_NAME, rel.tagName)
                        showToast(currentStrings().services.toastUpToDateFmt.fmt(AppBuildInfo.APP_VERSION_NAME))
                    }
                }
                .onFailure {
                    _appUpdateState.value = AppUpdateUiState.Error(it.message ?: "Error")
                }
        }
    }

    override fun runQuickDataUpdate(manual: Boolean) {
        if (!manual && dataUpdateLoop?.isActive == true) return
        if (manual) {
            scope.launch { updateData(manual = true) }
            return
        }
        // Keeps looking on its own while the app is open, and soon again after a failed try.
        dataUpdateLoop = scope.launch {
            var failures = 0
            while (true) {
                failures = if (updateData(manual = false)) 0 else failures + 1
                kotlinx.coroutines.delay(QuickDataUpdateService.nextAutoCheckDelayMs(failures))
            }
        }
    }

    private suspend fun saveDataUpdate(outcome: com.example.service.QuickDataUpdateOutcome, checked: Boolean) {
        mutate {
            it.copy(
                prefs = it.prefs.copy(
                    dataRevision = outcome.appliedRevision,
                    lastDataUpdateAt = if (checked) System.currentTimeMillis() else it.prefs.lastDataUpdateAt,
                    lastDataUpdateBytes = outcome.appliedSizeBytes,
                    dataUpdateNotice = outcome.appliedNotice,
                    dataUpdateSduiJson = outcome.appliedSduiThemeJson,
                    cachedDataPacksJson = com.example.service.DataUpdateCodec.encodeBundle(outcome.appliedContentBundle)
                )
            )
        }
    }

    /** Returns false when it has to be tried again soon. */
    private suspend fun updateData(manual: Boolean): Boolean {
        if (isQuickDataUpdating) return true
        isQuickDataUpdating = true
        try {
            val lang = currentLanguage()
            store.prefs.let { now ->
                QuickDataUpdateService.applyBundled(
                    now.dataRevision, lang, now.dataUpdateSduiJson,
                    com.example.service.DataUpdateCodec.decodeBundle(now.cachedDataPacksJson)
                )?.let { saveDataUpdate(it, checked = false) }
            }
            val prefs = store.prefs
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
        mutate { it.copy(prefs = it.prefs.copy(useDefaultUpdateScreen = useDefault)) }
        showToast(if (useDefault) "更新画面を標準デザインに戻しました" else "配信テーマの着せ替えを有効にしました")
    }

    override fun previewSduiUpdateScreen() {
        if (isQuickDataUpdating) return
        val rev = store.prefs.dataRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
        scope.launch {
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
                notice = store.prefs.dataUpdateNotice.ifBlank { "更新画面テーマのプレビュー再生です" },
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
        val active = _uiState.value.activePlan
        if (active == null) {
            showToast("先に旅行プランを選択してください")
            return
        }
        val existingNames = _uiState.value.checklist.map { it.name.trim().lowercase() }.toSet()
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
        if (_uiState.value.activePlan == null) {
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
        val st = _uiState.value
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
        val st = _uiState.value
        if (st.prefs.aiKillSwitchActive) {
            return Result.failure(IllegalStateException(currentStrings().aiKillSwitch))
        }
        return DesktopAiAndUpdateService.generatePlanScript(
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
            applyPlanScriptSnapshot(report.resultSnapshot, source)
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
        applyPlanScriptSnapshot(undoSnap, current)
        return true
    }

    private fun applyPlanScriptSnapshot(
        target: com.example.service.PlanScriptSnapshot,
        previous: com.example.service.PlanScriptSnapshot
    ) {
        val travelId = target.plan?.id ?: previous.plan?.id ?: return
        mutate { st ->
            var allocId = st.nextId
            fun realId(id: Int): Int = if (id < 0) allocId++ else id
            val nextPlans = target.plan?.let { tp ->
                st.plans.map { if (it.id == tp.id) tp else it }
            } ?: st.plans
            val nextBudgets = target.budget?.let { tb ->
                st.budgets.filterNot { it.travelId == travelId } + tb.copy(travelId = travelId)
            } ?: st.budgets
            st.copy(
                plans = nextPlans,
                timeline = st.timeline.filterNot { it.travelId == travelId } +
                    TripAnalyticsEngine.repairLegacyTimelineSortOrders(target.timeline)
                        .map { it.copy(id = realId(it.id), travelId = travelId) },
                checklist = st.checklist.filterNot { it.travelId == travelId } +
                    target.checklist.map { it.copy(id = realId(it.id), travelId = travelId) },
                foodPlans = st.foodPlans.filterNot { it.travelId == travelId } +
                    target.foodPlans.map { it.copy(id = realId(it.id), travelId = travelId) },
                wishPlaces = st.wishPlaces.filterNot { it.travelId == travelId } +
                    target.wishPlaces.map { it.copy(id = realId(it.id), travelId = travelId) },
                expenses = st.expenses.filterNot { it.travelId == travelId } +
                    target.expenses.map { it.copy(id = realId(it.id), travelId = travelId) },
                budgets = nextBudgets,
                members = target.members,
                roomAllocations = st.roomAllocations.filterNot { it.travelId == travelId } +
                    target.rooms.map { it.copy(id = realId(it.id), travelId = travelId) },
                stickyNotes = st.stickyNotes.filterNot { it.travelId == travelId } +
                    target.stickyNotes.map { it.copy(id = realId(it.id), travelId = travelId) },
                onsenPlans = st.onsenPlans.filterNot { it.travelId == travelId } +
                    target.onsenPlans.map { it.copy(id = realId(it.id), travelId = travelId) },
                stamps = st.stamps.filterNot { it.travelId == travelId } +
                    target.stamps.map { it.copy(id = realId(it.id), travelId = travelId) },
                chatMessages = st.chatMessages.filterNot { it.travelId == travelId } +
                    target.chatMessages.map { it.copy(id = realId(it.id), travelId = travelId) },
                agentMemories = target.agentMemories.map { it.copy(id = realId(it.id)) },
                prefs = target.prefs,
                nextId = allocId
            )
        }
    }

    override fun openObtainiumApp() {}
    override fun installAppUpdate(release: GitHubReleaseInfo) = openUpdateReleasePage(release)
    override fun openUpdateReleasePage(release: GitHubReleaseInfo) = platformOpenExternalUrl(release.htmlUrl)

    override fun activateTripModePreset(preset: TripModePreset) {
        if (preset == TripModePreset.OFF) {
            deactivateTripModeAndRestore()
            return
        }
        mutate {
            it.copy(
                prefs = it.prefs.copy(
                    tripModeEnabled = true,
                    tripModePreset = preset.code,
                    tripAutoPreset = if (preset == TripModePreset.NIGHT_REST) it.prefs.tripAutoPreset else preset.code,
                    tripSmartMode = false,
                    tripAutoActiveKey = ongoingTripKey(it),
                    tripAutoSuppressedKey = ""
                )
            )
        }
        showToast("旅行中モード「${preset.labelJa}」をONにしました（PC版はアプリ内最適化のみ適用）")
    }

    override fun deactivateTripModeAndRestore() {
        mutate {
            it.copy(
                prefs = it.prefs.copy(
                    tripModeEnabled = false,
                    tripModePreset = TripModePreset.OFF.code,
                    tripAutoActiveKey = "",
                    tripAutoSuppressedKey = ongoingTripKey(it)
                )
            )
        }
        showToast("旅行中モードを終了しました")
    }

    private fun ongoingTripKey(state: DesktopPlannerState): String =
        TripAutoMode.ongoingTrip(state.plans)?.let { TripAutoMode.tripKey(it) }.orEmpty()

    private fun smartTripPreset(): TripModePreset {
        val trip = TripAutoMode.ongoingTrip(store.plans)
        return TripAutoMode.smartPreset(
            current = TripModePreset.fromCode(store.prefs.tripModePreset),
            day = trip?.let { TripAutoMode.dayNumber(it) },
            timeline = trip?.let { plan -> store.timeline.filter { it.travelId == plan.id } }.orEmpty(),
            nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute },
            batteryPercent = -1,
            charging = false
        )
    }

    override fun setTripSmartMode(enabled: Boolean) {
        if (!enabled) {
            mutate { it.copy(prefs = it.prefs.copy(tripSmartMode = false)) }
            return
        }
        val preset = smartTripPreset()
        mutate {
            it.copy(
                prefs = it.prefs.copy(
                    tripModeEnabled = true,
                    tripModePreset = preset.code,
                    tripSmartMode = true,
                    tripAutoActiveKey = ongoingTripKey(it),
                    tripAutoSuppressedKey = ""
                )
            )
        }
        showToast("おまかせ：旅行中モード「${preset.labelJa}」をONにしました")
    }

    override fun setTripLook(look: TripLook) = mutate {
        it.copy(
            prefs = it.prefs.copy(
                tripColorCode = look.color.code,
                tripTextSizeCode = look.textSize.code,
                tripThemeCode = look.theme.code
            )
        )
    }

    override fun requestTripModeTile() = Unit

    private fun runTripAutoMode() {
        val prefs = store.prefs
        val smart = if (prefs.tripSmartMode) smartTripPreset() else null
        when (val action = TripAutoMode.decide(prefs, store.plans, phoneReachable = false, smartPreset = smart)) {
            is TripAutoAction.Adopt -> mutate { it.copy(prefs = it.prefs.copy(tripAutoActiveKey = action.tripKey)) }
            is TripAutoAction.TurnOn -> {
                val preset = smart ?: TripAutoMode.autoPreset(prefs)
                mutate {
                    it.copy(
                        prefs = it.prefs.copy(
                            tripModeEnabled = true,
                            tripModePreset = preset.code,
                            tripAutoActiveKey = action.tripKey,
                            tripAutoSuppressedKey = ""
                        )
                    )
                }
                showToast("「${action.plan.title}」の日程になったため、旅行中モード「${preset.labelJa}」をONにしました")
            }
            is TripAutoAction.SwitchTo ->
                mutate { it.copy(prefs = it.prefs.copy(tripModePreset = action.preset.code)) }
            TripAutoAction.TurnOff -> {
                mutate {
                    it.copy(
                        prefs = it.prefs.copy(
                            tripModeEnabled = false,
                            tripModePreset = TripModePreset.OFF.code,
                            tripAutoActiveKey = ""
                        )
                    )
                }
                showToast("旅行が終わったため、旅行中モードを終了しました")
            }
            else -> Unit
        }
    }

    /** Started by the app window: checks the trip dates now and every minute. */
    fun startTripAutoMode() {
        if (tripAutoJob?.isActive == true) return
        tripAutoJob = scope.launch {
            while (true) {
                runCatching { runTripAutoMode() }
                runCatching { showDueTripReminders() }
                delay(30_000L)
            }
        }
    }

    override fun setTripAutoMode(enabled: Boolean) {
        mutate { it.copy(prefs = it.prefs.copy(tripAutoMode = enabled)) }
        if (enabled) runTripAutoMode()
    }

    override fun setTripAppTheme(enabled: Boolean) = mutate {
        it.copy(prefs = it.prefs.copy(tripAppTheme = enabled))
    }

    override fun refreshSystemTripStatus() {
        showToast("端末設定の取得はAndroid版（Shizuku接続時）で利用できます")
    }

    override fun setTripKeepScreenOn(enabled: Boolean) = mutate {
        it.copy(prefs = it.prefs.copy(tripKeepScreenOn = enabled))
    }

    override fun setExpLowPowerGlass(enabled: Boolean) = mutate {
        it.copy(prefs = it.prefs.copy(expLowPowerGlass = enabled))
    }

    override fun setExpDepartureBufferRadar(enabled: Boolean) = mutate {
        it.copy(prefs = it.prefs.copy(expDepartureBufferRadar = enabled))
    }

    override fun runPreTripAuditAndRepair(autoRepair: Boolean) {
        val state = uiState.value
        val activeId = state.activePlan?.id ?: run {
            showToast("診断する旅行プランを選択してください")
            return
        }
        if (!autoRepair) {
            val report = TripModeEngine.runPreTripReadinessAudit(
                plan = state.activePlan,
                timeline = state.timeline,
                checklist = state.checklist,
                foodPlans = state.foodPlans
            )
            showToast("出発前診断: スコア ${report.score}/100（${report.issues.size}項目チェック済）")
            return
        }
        var fixedOrder = 0
        var removedDups = 0
        mutate { store ->
            val targetItems = store.timeline.filter { it.travelId == activeId }
            val otherItems = store.timeline.filter { it.travelId != activeId }
            fixedOrder = targetItems.count { it.sortOrder <= 0 }
            val repaired = TripAnalyticsEngine.repairLegacyTimelineSortOrders(targetItems)
            val seen = HashSet<String>()
            val deduped = repaired.filter { item ->
                val key = "${item.day}|${item.time.trim()}|${item.activity.trim().lowercase()}"
                seen.add(key)
            }
            removedDups = repaired.size - deduped.size
            store.copy(timeline = otherItems + deduped)
        }
        showToast(
            if (fixedOrder > 0 || removedDups > 0) {
                "自動修復完了: 並び順${fixedOrder}件 / 重複${removedDups}件を整理しました"
            } else {
                "出発前チェック完了: 修復が必要なデータはありませんでした"
            }
        )
    }

    override fun addTripToCalendar(plan: TravelPlan): Boolean {
        val dateStamp = plan.startDateString.replace("-", "").ifBlank { "${platformCurrentYear()}0801" }
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//FamilyTravelPlanner//${AppBuildInfo.APP_VERSION_NAME}//EN
            BEGIN:VEVENT
            UID:${plan.syncId}
            SUMMARY:${plan.title}
            LOCATION:${plan.destinations}
            DTSTART;VALUE=DATE:$dateStamp
            DESCRIPTION:${plan.memo}
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val outFile = storagePath.parent?.resolve("${plan.id}_trip.ics") ?: Path.of("trip.ics")
        runCatching {
            outFile.parent?.let { Files.createDirectories(it) }
            Files.writeString(outFile, ics, StandardCharsets.UTF_8)
            platformOpenExternalUrl(outFile.toUri().toString())
        }
        return true
    }

    override fun launchExternalMapNavigation(lat: Double, lon: Double, destinationQuery: String, turnByTurn: Boolean): Boolean {
        val url = if (destinationQuery.isNotBlank()) {
            "https://www.openstreetmap.org/search?query=${platformUrlEncode(destinationQuery)}"
        } else {
            "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=15/$lat/$lon"
        }
        platformOpenExternalUrl(url)
        return true
    }

    override fun openInRespectingBrowser(title: String, url: String, onOpenInApp: (String, String) -> Unit) =
        platformOpenExternalUrl(url)
}
