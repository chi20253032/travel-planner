package com.example.desktop

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.DiagnosticEntry
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformCurrentYear
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.platform.platformUrlEncode
import com.example.core.platform.platformUuid
import com.example.data.catalog.ChildHealthPassport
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
import com.example.domain.TripAnalyticsEngine
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AppUpdateUiState
import com.example.service.AppVersionComparator
import com.example.service.CurrencyRates
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupUi
import com.example.service.GitHubReleaseInfo
import com.example.service.ObtainiumStatus
import com.example.service.OsmPoiResult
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

class DesktopPlannerController(
    private val storagePath: Path = DesktopStorage.defaultStoragePath()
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
    override val isShizukuToolBusy: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    override val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    override val obtainiumStatus: StateFlow<ObtainiumStatus> = MutableStateFlow(ObtainiumStatus(false)).asStateFlow()

    override val googleAuthState: StateFlow<GoogleAuthUiState> = MutableStateFlow(
        GoogleAuthUiState(isAvailable = false, isSignedIn = false, displayName = currentActorName())
    ).asStateFlow()

    override val activeFamilyGroup: StateFlow<FamilyGroupUi?> = MutableStateFlow<FamilyGroupUi?>(null).asStateFlow()
    override val myFamilyGroups: StateFlow<List<FamilyGroupUi>> = MutableStateFlow<List<FamilyGroupUi>>(emptyList()).asStateFlow()
    override val familyChatMessages: StateFlow<List<FamilyChatEntryUi>> = MutableStateFlow<List<FamilyChatEntryUi>>(emptyList()).asStateFlow()

    private val _syncStatusLabel = MutableStateFlow(currentStrings().services.syncLocalOnly)
    override val syncStatusLabel: StateFlow<String> = _syncStatusLabel.asStateFlow()

    override val isFamilySyncBusy: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val isCloudBackupBusy: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val pendingSyncConflicts: StateFlow<List<SyncConflictUi>> = MutableStateFlow<List<SyncConflictUi>>(emptyList()).asStateFlow()

    private fun currentLanguage(): AppLanguage = AppLanguage.fromCode(store.prefs.appLanguageCode)
    private fun currentStrings() = AppLocalization.stringsFor(currentLanguage())
    private fun currentActorName(): String =
        store.accounts.find { it.id == store.prefs.selectedAccountId }?.username
            ?: store.members.firstOrNull()?.name
            ?: currentStrings().services.defaultRoleLeader

    private fun mutate(block: (DesktopPlannerState) -> DesktopPlannerState) {
        synchronized(this) {
            store = DesktopStorage.ensureValidDefaults(block(store))
            DesktopStorage.save(store, storagePath)
            _uiState.value = buildUiState(store)
            val tid = store.prefs.activeTravelId
            _canUndoTimeline.value = !undoStacks[tid].isNullOrEmpty()
            _canRedoTimeline.value = !redoStacks[tid].isNullOrEmpty()
        }
    }

    private fun nextEntityId(): Int {
        val next = store.nextId
        store = store.copy(nextId = next + 1)
        return next
    }

    private fun buildUiState(s: DesktopPlannerState): TravelUiState {
        val lang = AppLanguage.fromCode(s.prefs.appLanguageCode)
        val activePlan = s.plans.find { it.id == s.prefs.activeTravelId } ?: s.plans.firstOrNull()
        val tid = activePlan?.id ?: -1
        val tl = s.timeline.filter { it.travelId == tid }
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
    override fun setTheme(id: ExpressiveThemeId) = mutate { it.copy(prefs = it.prefs.copy(themeId = id)) }
    override fun setDarkMode(dark: Boolean) = mutate { it.copy(prefs = it.prefs.copy(isDarkMode = dark)) }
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
        val tl = bp.timelineSteps.map {
            TimelineItem(id = nextEntityId(), travelId = newId, day = it.day, time = it.time, activity = it.activity, note = it.note)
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
        val item = TimelineItem(id = nextEntityId(), travelId = tid, day = day.coerceAtLeast(1), time = time.ifBlank { "10:00" }, activity = activity.trim(), note = note.trim())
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
        val cur = store.timeline.filter { it.travelId == tid }
        if (cur.size <= 1) return showToast(s.services.toastSortNeedTwo)
        val sorted = TripAnalyticsEngine.sortTimelineChronologically(cur)
        if (sorted.map { it.id } == cur.map { it.id }) return showToast(s.services.toastAlreadySorted)
        pushUndo(tid)
        mutate { st -> st.copy(timeline = st.timeline.filterNot { it.travelId == tid } + sorted) }
        showToast(s.services.toastSortedChrono)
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
        mutate { st -> st.copy(invites = st.invites + GroupShareInvite(id = nextEntityId(), contactEmailOrPhone = currentActorName(), status = currentStrings().services.defaultInviteJoined, inviteCode = clean)) }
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
        mutate { it.copy(photos = it.photos + TravelPhoto(id = nextEntityId(), travelId = tid, photoUri = uriString)) }
    }

    override fun deletePhoto(photo: TravelPhoto) = mutate { st -> st.copy(photos = st.photos.filterNot { it.id == photo.id }) }

    override fun buildTaxiQuotes(origin: String, destination: String, distanceKm: Double, hasChildSeat: Boolean, language: AppLanguage): List<TaxiProviderQuote> =
        SharedTaxiCatalog.buildQuotes(origin, destination, distanceKm, hasChildSeat, language)

    override fun recordTaxiBooking(quote: TaxiProviderQuote, origin: String, destination: String, hasChildSeat: Boolean) {
        val tid = _uiState.value.activePlan?.id ?: return
        mutate { it.copy(taxiBookings = it.taxiBookings + TaxiBooking(id = nextEntityId(), travelId = tid, provider = quote.displayName, origin = origin, destination = destination, estimatedFareJpy = quote.estimatedFareJpy, estimatedMinutes = quote.estimatedMinutes, vehicleType = quote.vehicleType, hasChildSeat = hasChildSeat, status = currentStrings().services.defaultTaxCalledStatus, deepLinkUrl = quote.deepLinkUrl, webFallbackUrl = quote.webFallbackUrl)) }
    }

    override fun addHydration(deltaMl: Int) = mutate { it.copy(prefs = it.prefs.copy(hydrationMl = (it.prefs.hydrationMl + deltaMl).coerceAtLeast(0))) }
    override fun resetHydration() = mutate { it.copy(prefs = it.prefs.copy(hydrationMl = 0)) }
    override fun updateChildTemp(memberName: String, newTemp: Float) = mutate { st ->
        st.copy(prefs = st.prefs.copy(childPassports = st.prefs.childPassports.map { if (it.memberName == memberName) it.copy(latestTempC = newTemp) else it }))
    }
    override fun addChildPassport(passport: ChildHealthPassport) = mutate { it.copy(prefs = it.prefs.copy(childPassports = it.prefs.childPassports + passport)) }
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
        it.copy(prefs = it.prefs.copy(aiModel = model, aiPersona = persona, aiTemperature = temperature, aiKillSwitchActive = killSwitch))
    }
    override fun addAgentMemory(category: String, key: String, value: String) {
        if (key.isBlank()) return
        mutate { it.copy(agentMemories = it.agentMemories + AiAgentMemory(id = nextEntityId(), category = category, memoryKey = key.trim(), memoryValue = value.trim())) }
    }
    override fun deleteAgentMemory(memory: AiAgentMemory) = mutate { st -> st.copy(agentMemories = st.agentMemories.filterNot { it.id == memory.id }) }
    override fun clearAiChatHistory() {
        _aiMessages.value = listOf(AiChatBubble(isUser = false, text = currentStrings().services.greetingAiChat))
        _pendingAiProposals.value = emptyList()
        showToast(currentStrings().services.toastAiReset)
    }
    override fun requestAiReadinessOptimization() = sendAiPrompt("Please optimize today's itinerary, pacing, and packing checklist for our family trip.")

    override fun sendAiPrompt(prompt: String, imageBase64: String?) {
        val s = currentStrings()
        if (_isAiThinking.value) return showToast(s.services.toastAiBusy)
        if (store.prefs.aiKillSwitchActive) return showToast(s.services.toastAiKillSwitch)
        val clean = prompt.trim()
        if (clean.isBlank()) return
        _aiMessages.value = _aiMessages.value + AiChatBubble(isUser = true, text = clean)
        _isAiThinking.value = true
        scope.launch {
            val reply = DesktopAiAndUpdateService.chatWithConcierge(
                prompt = clean,
                activePlan = _uiState.value.activePlan,
                persona = store.prefs.aiPersona,
                temperature = store.prefs.aiTemperature,
                memories = store.agentMemories,
                language = currentLanguage()
            )
            _aiMessages.value = _aiMessages.value + AiChatBubble(isUser = false, text = reply.displayText, isLiveApi = reply.isLiveApi, proposals = reply.proposals)
            if (reply.proposals.isNotEmpty()) _pendingAiProposals.value = reply.proposals
            _isAiThinking.value = false
        }
    }

    override fun dismissPendingProposals() { _pendingAiProposals.value = emptyList() }
    override fun applySingleAiProposal(proposal: AiActionProposal) {
        val tid = _uiState.value.activePlan?.id ?: return
        applyProposalInternal(tid, proposal)
        _pendingAiProposals.value = _pendingAiProposals.value.filterNot { it == proposal }
        showToast(currentStrings().services.toastAiAppliedSingleFmt.fmt(proposal.title))
    }
    override fun applyAiProposals(proposals: List<AiActionProposal>) {
        val tid = _uiState.value.activePlan?.id ?: return
        proposals.forEach { applyProposalInternal(tid, it) }
        _pendingAiProposals.value = emptyList()
        showToast(currentStrings().services.toastAiAppliedMultiFmt.fmt(proposals.size))
    }

    private fun applyProposalInternal(tid: Int, p: AiActionProposal) {
        when (p.type.uppercase()) {
            "ADD_TIMELINE" -> addTimelineItem(p.day, p.time, p.title, p.note)
            "ADD_CHECKLIST" -> addChecklistItem(p.title)
            "ADD_FOOD" -> addFoodPlan(p.day, V61Translations.normalizeFoodMealType(p.category), p.title, p.time, false, p.note, p.amount)
            "ADD_WISH" -> addWishPlace(p.title, V61Translations.normalizeWishCategory(p.category), "", 4, p.note)
            "ADD_EXPENSE" -> addExpense(p.title, p.amount.coerceAtLeast(100L), currentActorName(), "全員", V61Translations.normalizeExpenseCategory(p.category))
            "SAVE_MEMORY" -> addAgentMemory(p.category.ifBlank { "FAMILY_PREFERENCE" }, p.title, p.note.ifBlank { p.title })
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

    override suspend fun refineAiCodedShiori(currentHtml: String, instruction: String): AiCodedShioriResult =
        generateAiCodedShiori(instruction, ShioriPaperSize.A4_PORTRAIT, false)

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

    override fun requestGoogleSignIn() = showToast(currentStrings().services.syncLocalOnly)
    override fun signOutFromGoogle() = showToast(currentStrings().services.toastSignedOut)
    override fun createFamilyGroup(groupName: String) = showToast(currentStrings().services.toastCreateGroupNeedAuth)
    override fun selectFamilyGroup(code: String) = showToast(currentStrings().services.syncLocalOnly)
    override fun leaveActiveFamilyGroup() = showToast(currentStrings().services.toastStoppedGroupSync)
    override fun syncNow() = showToast(currentStrings().services.syncLocalOnly)
    override fun syncSelectedPlansNow(planIds: List<Int>) = showToast(currentStrings().services.syncLocalOnly)
    override fun sendFamilyGroupChat(text: String, isImportant: Boolean) = sendChatMessage(currentActorName(), text)
    override fun setFullCloudAutoSaveEnabled(enabled: Boolean) = mutate { it.copy(prefs = it.prefs.copy(fullCloudAutoSaveEnabled = enabled)) }
    override fun backupAllToCloudNow() = showToast(currentStrings().services.toastBackupNeedAuth)
    override fun restoreAllFromCloudNow() = showToast(currentStrings().services.toastRestoreNeedAuth)
    override fun resolveSyncConflictApplyRemote(conflict: SyncConflictUi) {}
    override fun resolveSyncConflictKeepLocal(conflict: SyncConflictUi) {}
    override fun resolveSyncConflictDuplicate(conflict: SyncConflictUi) {}
    override fun dismissSyncConflict(conflict: SyncConflictUi) {}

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

    override fun openObtainiumApp() {}
    override fun installAppUpdate(release: GitHubReleaseInfo) = openUpdateReleasePage(release)
    override fun openUpdateReleasePage(release: GitHubReleaseInfo) = platformOpenExternalUrl(release.htmlUrl)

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
