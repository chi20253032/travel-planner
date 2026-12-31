package com.example.ui.state

import com.example.data.catalog.ChildHealthPassport
import com.example.data.prefs.UiStyle
import androidx.compose.runtime.Immutable
import com.example.core.foundation.DiagnosticEntry
import com.example.core.i18n.AppLanguage
import com.example.core.platform.PlatformAtomicLong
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
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.GlobalSearchHit
import com.example.domain.SavedCopy
import com.example.domain.TripCopy
import com.example.domain.SystemTripStatusUi
import com.example.domain.TripHealthReport
import com.example.domain.MealAmount
import com.example.domain.TripAutoMode
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AppUpdateUiState
import com.example.service.CheckInStateCode
import com.example.service.CurrencyRates
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupUi
import com.example.service.FamilyNotificationEventUi
import com.example.service.GitHubReleaseInfo
import com.example.service.ObtainiumStatus
import com.example.service.AiKeyState
import com.example.service.NO_AI_KEY_NEEDED
import com.example.service.OsmPoiResult
import com.example.service.QuickDataUpdatePhase
import com.example.service.ShioriPortableBundle
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuDiagnosticsSnapshot
import com.example.service.SyncConflictDiffUi
import com.example.service.TaxiProviderQuote
import com.example.service.UserLocationData
import com.example.service.WeatherForecastData
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriTripSnapshot
import kotlinx.coroutines.flow.StateFlow

enum class PlannerWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

private val aiBubbleIdGen = PlatformAtomicLong(1L)

@Immutable
data class AiChatBubble(
    val id: Long = aiBubbleIdGen.getAndIncrement(),
    val isUser: Boolean,
    val text: String,
    val isLiveApi: Boolean = true,
    val proposals: List<AiActionProposal> = emptyList()
)

@Immutable
data class GoogleAuthUiState(
    val isAvailable: Boolean = false,
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val isBusy: Boolean = false
)

@Immutable
data class SyncConflictUi(
    val docId: String,
    val planSyncId: String,
    val planTitle: String,
    val updatedByName: String,
    val remoteVersion: Int,
    val isCurrentlyOpen: Boolean,
    val signature: String = "",
    val diff: SyncConflictDiffUi? = null
)

@Immutable
data class TravelUiState(
    val prefs: AppPreferencesState = AppPreferencesState(),
    val plans: List<TravelPlan> = emptyList(),
    val activePlan: TravelPlan? = null,
    val members: List<Member> = emptyList(),
    val accounts: List<UserAccount> = emptyList(),
    val activeAccount: UserAccount? = null,
    val invites: List<GroupShareInvite> = emptyList(),
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val budget: TravelBudget? = null,
    val foodPlans: List<FoodPlan> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val chatMessages: List<GroupChatMessage> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val onsenPlans: List<OnsenPlan> = emptyList(),
    val photos: List<TravelPhoto> = emptyList(),
    val taxiBookings: List<TaxiBooking> = emptyList(),
    val agentMemories: List<AiAgentMemory> = emptyList(),
    val settlementSummary: SettlementSummary = SettlementSummary(),
    val healthReport: TripHealthReport = TripHealthReport()
)

/**
 * Unified KMP UI controller implemented by Android `TravelViewModel` and Desktop `DesktopPlannerController`
 * so both targets run the exact same Compose Multiplatform Material 3 Expressive screens & modals.
 */
interface TravelPlannerController {
    val uiState: StateFlow<TravelUiState>
    val homeWeather: StateFlow<WeatherForecastData?>
    val isOffline: StateFlow<Boolean>
    val destWeather: StateFlow<WeatherForecastData?>
    /** The coming days where the active trip goes. */
    val tripForecast: StateFlow<com.example.domain.TripForecast?>
    val weatherError: StateFlow<String?>
    val userLocation: StateFlow<UserLocationData>
    val currencyRates: StateFlow<CurrencyRates?>
    val nearbyPois: StateFlow<List<OsmPoiResult>>
    val isLoadingApis: StateFlow<Boolean>
    val aiMessages: StateFlow<List<AiChatBubble>>
    val aiStreamingText: StateFlow<String>
    val aiErrorMessage: StateFlow<String?>
    val isAiThinking: StateFlow<Boolean>

    /** Whether the AI needs a key of the family's own, as it does on a computer. */
    val aiKeyState: StateFlow<AiKeyState> get() = NO_AI_KEY_NEEDED

    /** Tries [key] and keeps it on this device; returns what is wrong with it, or null. */
    suspend fun keepAiKey(key: String): String? = null
    fun forgetAiKey() = Unit

    val isGeneratingAiShiori: StateFlow<Boolean>
    val pendingAiProposals: StateFlow<List<AiActionProposal>>
    val toastEvent: StateFlow<String?>
    val diagnosticsLog: StateFlow<List<DiagnosticEntry>>
    val canUndoTimeline: StateFlow<Boolean>
    val canRedoTimeline: StateFlow<Boolean>

    val liveNotificationEnabled: StateFlow<Boolean>
    val liveUpdatePromoted: StateFlow<Boolean>
    val canPostPromotedLiveUpdates: StateFlow<Boolean>

    val isShioriServerRunning: StateFlow<Boolean>
    val shioriServerUrl: StateFlow<String>

    val shizukuState: StateFlow<ShizukuConnectionState>
    val shizukuDiagnostics: StateFlow<ShizukuDiagnosticsSnapshot?>
    val systemTripStatus: StateFlow<SystemTripStatusUi?>
    val isShizukuToolBusy: StateFlow<Boolean>
    val appUpdateState: StateFlow<AppUpdateUiState>
    val quickDataUpdatePhase: StateFlow<QuickDataUpdatePhase>
    val obtainiumStatus: StateFlow<ObtainiumStatus>

    val googleAuthState: StateFlow<GoogleAuthUiState>
    val activeFamilyGroup: StateFlow<FamilyGroupUi?>
    val myFamilyGroups: StateFlow<List<FamilyGroupUi>>
    val familyChatMessages: StateFlow<List<FamilyChatEntryUi>>
    val familyNotificationFeed: StateFlow<List<FamilyNotificationEventUi>>
    val unreadFamilyAlertCount: StateFlow<Int>
    val syncStatusLabel: StateFlow<String>
    val isFamilySyncBusy: StateFlow<Boolean>
    val isCloudBackupBusy: StateFlow<Boolean>
    val pendingSyncConflicts: StateFlow<List<SyncConflictUi>>

    fun consumeToast()
    /** What was deleted last, for as long as it can be brought back. */
    val deletedRow: StateFlow<DeletedRow?>
    fun bringBackDeleted()
    fun showToast(msg: String)
    fun selectPlan(planId: Int)
    fun setTheme(id: ExpressiveThemeId)
    fun setDarkMode(dark: Boolean)
    fun setOledBlack(oled: Boolean)
    fun setUiStyle(style: UiStyle)
    fun setUseDynamicColor(enabled: Boolean)
    fun setFontScale(scale: Float)
    fun setDisableInAppBrowser(disabled: Boolean)
    fun setUseDefaultExternalBrowser(useExternal: Boolean)
    fun setFlowingGradients(enabled: Boolean, speed: Float)
    fun setHapticsEnabled(enabled: Boolean)
    fun setDynamicIslandExpanded(expanded: Boolean)
    fun setAppLanguage(language: AppLanguage, applySystemLocale: Boolean = true)
    fun setShizukuAutoCheckUpdates(enabled: Boolean)

    fun switchActiveAccount(accountId: String)
    fun addOrUpdateAccount(
        id: String?,
        username: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        isAdmin: Boolean,
        pinCode: String = "",
        colorHex: String = "#6366F1"
    )
    fun deleteLocalAccount(accountId: String)

    fun refreshLocation(language: AppLanguage = AppLanguage.SYSTEM)
    /** Keeps the position, the speed and the direction up to date from one call with true until one with false. */
    fun followLocation(on: Boolean) {}
    fun refreshWeather(language: AppLanguage = AppLanguage.SYSTEM)
    fun refreshCurrencyRates()
    /** Looks around [near] (latitude to longitude), else around where the user is, else around where the trip goes. */
    fun searchNearbyPois(category: String = "all", near: Pair<Double, Double>? = null)

    fun createTravelPlan(
        title: String,
        destinations: String,
        days: String,
        transport: String,
        accommodation: String,
        reservationStatus: String,
        startDateString: String,
        homeLocation: String,
        memo: String
    )
    fun updateTravelPlan(plan: TravelPlan)
    fun updateShinkansenSeats(seats: Map<String, String>)
    fun createPlanFromBlueprint(bp: TripBlueprint)
    fun deleteTravelPlan(plan: TravelPlan)

    /** Moves the rest of [day] by [delayMinutes], except for what has a set time. */
    fun delayDay(day: Int, fromTimeMinutes: Int, delayMinutes: Int)
    fun addTimelineItem(day: Int, time: String, activity: String, note: String)
    fun updateTimelineItem(updated: TimelineItem)
    fun deleteTimelineItem(item: TimelineItem)
    fun setTimelineItemDone(item: TimelineItem, done: Boolean)
    /** Moves stops that were not reached to another day, after the ones already planned there. */
    fun moveTimelineItemsToDay(itemIds: Set<Int>, toDay: Int)
    fun addCheckoutChecklist()
    fun setTripReminders(enabled: Boolean)
    fun undoTimeline()
    fun redoTimeline()
    fun reorderTimelineItem(itemId: Int, toDay: Int, targetIndexInDay: Int)
    fun shiftRemainingTimelineToday(day: Int, fromTimeMinutes: Int, shiftMinutes: Int)
    fun resolveTimelineCoordinatesForPlan()
    fun addPoiFromMapToTrip(poi: OsmPoiResult, day: Int, addToItinerary: Boolean)
    fun applyRainyDayReroute()
    /** Puts what was planned for rain in place of these stops, or the other way round. */
    fun swapForRain(items: List<TimelineItem>)
    /** Adds a stop with its booking, or replaces the one with the same id. */
    fun saveBooking(stop: TimelineItem)
    suspend fun lookAtTrip(planId: Int): TripCopy?
    /** A new trip that takes over what is not left out of an earlier one. */
    fun createFromEarlierTrip(from: TripCopy, title: String, startDate: String, leaveOutStops: Set<Int>, leaveOutPacking: Set<Int>)
    fun autoSortTimelineChronologically()
    fun searchEverything(query: String): List<GlobalSearchHit>
    fun clearDiagnosticsLog()

    fun toggleLiveNotification()
    fun toggleShioriServer()

    fun addMember(name: String, role: String, avatar: String, colorHex: String)
    fun deleteMember(member: Member)
    /** Changes who someone is. What was entered under the old name goes with them. */
    fun updateMember(member: Member, name: String, role: String)
    fun adjustOnsenCount(memberCode: String, bathType: String, delta: Int)
    fun addBathType(rawName: String)
    fun deleteBathType(bathType: String)

    fun addChecklistItem(name: String)
    fun toggleChecklistItem(item: ChecklistItem)
    /** [person] sees to it from now on; empty for nobody in particular. */
    fun assignChecklistItem(item: ChecklistItem, person: String)
    fun deleteChecklistItem(item: ChecklistItem)
    fun updateChecklistItem(original: ChecklistItem, updated: ChecklistItem)
    fun generateSmartChecklistTemplate(preset: String)

    fun updateBudget(budget: TravelBudget)
    fun addExpense(title: String, amount: Long, paidBy: String, splitFor: String, category: String)
    fun deleteExpense(record: ExpenseRecord)
    fun updateExpense(original: ExpenseRecord, updated: ExpenseRecord)
    /** Notes that [payment] of the settlement was made. */
    fun settlePayment(payment: com.example.data.models.SettlementPayment)

    fun addFoodPlan(day: Int, mealType: String, restaurant: String, time: String, reserved: Boolean, note: String, cost: Long)
    fun toggleFoodReserved(food: FoodPlan)
    fun deleteFoodPlan(food: FoodPlan)
    fun updateFoodPlan(original: FoodPlan, updated: FoodPlan)

    fun addWishPlace(name: String, category: String, area: String, priority: Int, note: String)
    fun toggleWishVisited(place: WishPlace)
    fun deleteWishPlace(place: WishPlace)
    fun updateWishPlace(original: WishPlace, updated: WishPlace)

    fun addStickyNote(author: String, content: String, colorHex: String, emoji: String)
    fun deleteStickyNote(note: StickyNote)
    fun addRoomAllocation(roomNum: String, roomName: String, members: String, note: String)
    fun updateRoomAllocation(original: RoomAllocation, updated: RoomAllocation)
    fun deleteRoomAllocation(room: RoomAllocation)
    fun sendChatMessage(sender: String, text: String)
    fun addInvite(contact: String, role: String, permission: String)
    fun redeemInviteCode(rawCode: String)
    fun deleteInvite(invite: GroupShareInvite)

    fun addStamp(title: String, category: String, icon: String, byName: String, memo: String)
    fun deleteStamp(stamp: TravelStamp)
    fun addPhotoUri(uriString: String)
    fun deletePhoto(photo: TravelPhoto)
    /** Finds out when and where the photos were taken that nobody has looked at yet. */
    fun readPhotoDetails()

    fun buildTaxiQuotes(
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage,
        to: Pair<Double, Double>? = null
    ): List<TaxiProviderQuote>
    fun recordTaxiBooking(quote: TaxiProviderQuote, origin: String, destination: String, hasChildSeat: Boolean)

    fun addHydration(deltaMl: Int)
    fun resetHydration()

    /** Starts a meal and reminds the user to pause after a while. */
    fun startMeal()
    fun logMeal(amount: MealAmount)
    /** Drops the meal in progress, or the latest log entry when none is in progress. */
    fun undoMeal()
    /** Deletes meal log entries older than a day and starts the water count over on a new day. */
    fun pruneMealLog()
    fun updateChildTemp(memberName: String, newTemp: Float)
    /** Adds [updated] when there is no [original], and takes the original away when there is no [updated]. */
    fun saveChildPassport(original: ChildHealthPassport?, updated: ChildHealthPassport?)

    fun addTimeCapsule(title: String, openYear: Int, author: String, message: String)
    fun deleteTimeCapsule(capsule: com.example.data.catalog.TimeCapsuleEntry)
    fun toggleBingoCell(index: Int)
    /** Keeps a place to meet; one of the same name moves there. */
    fun addCustomRendezvousSpot(name: String, lat: Double, lon: Double, note: String)
    fun deleteRendezvousSpot(id: String)
    fun toggleExtension(id: String)
    fun addCustomSticker(sticker: String)
    fun updateShioriConfig(templateId: Int, color: String, customTitle: String, stickersCsv: String)
    fun updateAiConfig(model: String, persona: String, temperature: Float, killSwitch: Boolean)
    fun addAgentMemory(category: String, key: String, value: String)
    fun deleteAgentMemory(memory: AiAgentMemory)
    fun clearAiChatHistory()
    fun clearAiError()
    fun retryLastAiPrompt()
    fun requestAiReadinessOptimization()
    fun requestStructuredItineraryPlan(daysCount: Int, styleHint: String)
    fun scanReceiptAndProposeExpense(imageBase64: String)
    fun sendAiPrompt(prompt: String, imageBase64: String? = null)
    fun dismissPendingProposals()
    fun applySingleAiProposal(proposal: AiActionProposal)
    fun applyAiProposals(proposals: List<AiActionProposal>)

    suspend fun buildPortableBundlesForPlans(planIds: List<Int>): List<ShioriPortableBundle>
    fun importPortableBundles(bundles: List<ShioriPortableBundle>)
    fun importExternalFileContent(fileName: String, textContent: String?, imageBase64: String?)
    fun deduplicateCurrentTrip()

    val canUndoPlanScript: StateFlow<Boolean>
    fun buildPlanScriptSnapshot(): com.example.service.PlanScriptSnapshot
    fun dryRunPlanScript(rawScript: String): com.example.service.PlanScriptDryRunReport
    suspend fun generatePlanScriptWithAi(instruction: String): Result<String>
    fun applyPlanScript(rawScript: String): com.example.service.PlanScriptDryRunReport
    fun undoLastPlanScript(): Boolean

    fun buildActiveShioriSnapshot(): ShioriTripSnapshot
    suspend fun generateAiCodedShiori(stylePrompt: String, paperSize: ShioriPaperSize, inkSaver: Boolean): AiCodedShioriResult
    suspend fun refineAiCodedShiori(currentHtml: String, instruction: String): AiCodedShioriResult
    fun saveShioriEdition(title: String, mode: String, stylePrompt: String, htmlContent: String)
    fun deleteShioriEdition(id: String)

    fun requestGoogleSignIn()

    /** A phone can sign in the family's computer: it reads the code on the computer's screen. */
    val signsInComputers: Boolean get() = false
    fun signInComputer() = Unit
    fun signOutFromGoogle()
    fun createFamilyGroup(groupName: String)
    fun selectFamilyGroup(code: String)
    fun leaveActiveFamilyGroup()
    fun syncNow()
    fun syncSelectedPlansNow(planIds: List<Int>)
    fun sendFamilyGroupChat(text: String, isImportant: Boolean = false)
    fun sendFamilyCheckIn(state: CheckInStateCode, note: String, areaLabel: String)
    fun markFamilyAlertsRead()
    fun setFullCloudAutoSaveEnabled(enabled: Boolean)
    fun backupAllToCloudNow()
    fun restoreAllFromCloudNow()

    /** How the trips were at the start of each day, newest first. Kept on this device only. */
    val savedCopies: StateFlow<List<SavedCopy>>
    fun restoreSavedCopy(copy: SavedCopy)
    fun resolveSyncConflictApplyRemote(conflict: SyncConflictUi)
    fun resolveSyncConflictKeepLocal(conflict: SyncConflictUi)
    fun resolveSyncConflictDuplicate(conflict: SyncConflictUi)
    fun resolveSyncConflictMergeBoth(conflict: SyncConflictUi)
    fun dismissSyncConflict(conflict: SyncConflictUi)

    fun checkForAppUpdate(forceIgnoreObtainium: Boolean = false)
    fun runQuickDataUpdate(manual: Boolean = false)
    fun dismissQuickDataUpdate()
    fun setUseDefaultUpdateScreen(useDefault: Boolean)
    fun previewSduiUpdateScreen()
    fun createPlanFromRemoteTemplate(template: com.example.service.RemoteTemplateBlueprint)
    fun applyRemotePackingPreset(items: List<String>, label: String)
    fun addRemoteSeasonalSpotToWish(spot: com.example.service.RemoteSeasonalSpot)
    fun openObtainiumApp()
    fun installAppUpdate(release: GitHubReleaseInfo)
    fun openUpdateReleasePage(release: GitHubReleaseInfo)

    fun activateTripModePreset(preset: TripModePreset)
    fun deactivateTripModeAndRestore()
    fun refreshSystemTripStatus()
    fun setTripAutoMode(enabled: Boolean)
    fun setTripAppTheme(enabled: Boolean)
    /** Smart mode picks the preset from the itinerary, the time and the battery. */
    fun setTripSmartMode(enabled: Boolean)
    fun setTripLook(look: TripLook)
    /** Asks Android to add the trip mode tile to the quick settings panel. */
    fun requestTripModeTile()

    /** One-tap start: the preset the user picked last, or smart mode when none was picked yet. */
    fun startTripMode() {
        val prefs = uiState.value.prefs
        if (prefs.tripSmartMode || prefs.tripAutoPreset.isBlank()) {
            setTripSmartMode(true)
        } else {
            activateTripModePreset(TripAutoMode.autoPreset(prefs))
        }
    }
    fun setTripKeepScreenOn(enabled: Boolean)
    fun setExpLowPowerGlass(enabled: Boolean)
    fun setWindowWeather(weather: com.example.data.prefs.WindowWeather)
    fun setExpDepartureBufferRadar(enabled: Boolean)
    fun runPreTripAuditAndRepair(autoRepair: Boolean)

    fun addTripToCalendar(plan: TravelPlan): Boolean
    fun launchExternalMapNavigation(lat: Double, lon: Double, destinationQuery: String, turnByTurn: Boolean = false): Boolean
    fun openInRespectingBrowser(title: String, url: String, onOpenInApp: (String, String) -> Unit)
}
