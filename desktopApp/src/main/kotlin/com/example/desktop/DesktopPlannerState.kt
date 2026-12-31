package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.platform.platformAddDaysIsoDate
import com.example.core.platform.platformCurrentYear
import com.example.core.platform.platformUuid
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
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.AiPresetsCatalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

@Serializable
data class DesktopPlannerState(
    val prefs: AppPreferencesState = AppPreferencesState(),
    val plans: List<TravelPlan> = emptyList(),
    val members: List<Member> = emptyList(),
    val accounts: List<UserAccount> = emptyList(),
    val invites: List<GroupShareInvite> = emptyList(),
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val budgets: List<TravelBudget> = emptyList(),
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
    val nextId: Int = 100,
    /** Last cloud version seen per "group:document". */
    val syncVersions: Map<String, Int> = emptyMap(),
    /** "group:document" of trips with edits the cloud has not received yet. */
    val unsyncedTrips: Set<String> = emptySet(),
    /** What the cloud held at [syncVersions], so that later edits of two people can be combined. */
    val syncedTrips: Map<String, DesktopSyncTripPayload> = emptyMap(),
    /** Versions that were sent without an answer, so they may or may not be in the cloud. */
    val unansweredTrips: Map<String, List<DesktopSyncTripPayload>> = emptyMap()
) {
    /** Without the trip and everything that was written for it. */
    fun withoutTrip(planId: Int): DesktopPlannerState = copy(
        plans = plans.filterNot { it.id == planId },
        timeline = timeline.filterNot { it.travelId == planId },
        checklist = checklist.filterNot { it.travelId == planId },
        budgets = budgets.filterNot { it.travelId == planId },
        foodPlans = foodPlans.filterNot { it.travelId == planId },
        stickyNotes = stickyNotes.filterNot { it.travelId == planId },
        roomAllocations = roomAllocations.filterNot { it.travelId == planId },
        chatMessages = chatMessages.filterNot { it.travelId == planId },
        wishPlaces = wishPlaces.filterNot { it.travelId == planId },
        stamps = stamps.filterNot { it.travelId == planId },
        expenses = expenses.filterNot { it.travelId == planId },
        onsenPlans = onsenPlans.filterNot { it.travelId == planId },
        photos = photos.filterNot { it.travelId == planId },
        taxiBookings = taxiBookings.filterNot { it.travelId == planId }
    )

    /** Everything of one trip that is shared with the family. */
    fun sharedTripContent(planId: Int): List<Any?> = listOf(
        plans.find { it.id == planId },
        timeline.filter { it.travelId == planId },
        checklist.filter { it.travelId == planId },
        foodPlans.filter { it.travelId == planId },
        wishPlaces.filter { it.travelId == planId },
        stickyNotes.filter { it.travelId == planId },
        roomAllocations.filter { it.travelId == planId },
        expenses.filter { it.travelId == planId },
        budgets.find { it.travelId == planId }
    )

    /** Older versions could give two rows the same id, so that editing or deleting one hit both. */
    fun withUniqueIds(): DesktopPlannerState {
        var next = maxOf(
            nextId,
            1 + maxOf(
                plans.maxOfOrNull { it.id } ?: 0,
                listOf(
                    timeline.map { it.id }, checklist.map { it.id }, foodPlans.map { it.id }, wishPlaces.map { it.id },
                    stickyNotes.map { it.id }, roomAllocations.map { it.id }, expenses.map { it.id },
                    chatMessages.map { it.id }, invites.map { it.id }, stamps.map { it.id }, onsenPlans.map { it.id },
                    photos.map { it.id }, taxiBookings.map { it.id }, agentMemories.map { it.id }
                ).flatten().maxOrNull() ?: 0
            )
        )
        fun <T> List<T>.unique(id: (T) -> Int, withId: (T, Int) -> T): List<T> {
            val seen = HashSet<Int>()
            return map { if (seen.add(id(it))) it else withId(it, next++) }
        }
        return copy(
            timeline = timeline.unique({ it.id }) { r, id -> r.copy(id = id) },
            checklist = checklist.unique({ it.id }) { r, id -> r.copy(id = id) },
            foodPlans = foodPlans.unique({ it.id }) { r, id -> r.copy(id = id) },
            wishPlaces = wishPlaces.unique({ it.id }) { r, id -> r.copy(id = id) },
            stickyNotes = stickyNotes.unique({ it.id }) { r, id -> r.copy(id = id) },
            roomAllocations = roomAllocations.unique({ it.id }) { r, id -> r.copy(id = id) },
            expenses = expenses.unique({ it.id }) { r, id -> r.copy(id = id) },
            chatMessages = chatMessages.unique({ it.id }) { r, id -> r.copy(id = id) },
            invites = invites.unique({ it.id }) { r, id -> r.copy(id = id) },
            stamps = stamps.unique({ it.id }) { r, id -> r.copy(id = id) },
            onsenPlans = onsenPlans.unique({ it.id }) { r, id -> r.copy(id = id) },
            photos = photos.unique({ it.id }) { r, id -> r.copy(id = id) },
            taxiBookings = taxiBookings.unique({ it.id }) { r, id -> r.copy(id = id) },
            agentMemories = agentMemories.unique({ it.id }) { r, id -> r.copy(id = id) },
            nextId = next
        )
    }
}

object DesktopStorage {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun defaultStoragePath(): Path {
        val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
        return if (appData != null) {
            Path.of(appData, "FamilyTravelPlanner", "planner_state.json")
        } else {
            Path.of(System.getProperty("user.home", "."), ".family_travel_planner", "planner_state.json")
        }
    }

    fun loadOrCreate(path: Path = defaultStoragePath()): DesktopPlannerState {
        if (Files.exists(path)) {
            val loaded = runCatching {
                val raw = Files.readString(path, StandardCharsets.UTF_8)
                json.decodeFromString<DesktopPlannerState>(raw)
            }.onFailure { err ->
                System.err.println("[DesktopStorage] Failed to load state from $path: ${err.message}")
            }.getOrNull()
            if (loaded != null) {
                return ensureValidDefaults(loaded.withUniqueIds())
            }
            keepUnreadable(path)
        }
        return createStarterState(AppLanguage.SYSTEM).also { save(it, path) }
    }

    /** What the app has saved here before, or null; changes nothing. */
    fun readExisting(path: Path = defaultStoragePath()): DesktopPlannerState? =
        if (!Files.exists(path)) null
        else runCatching { json.decodeFromString<DesktopPlannerState>(Files.readString(path, StandardCharsets.UTF_8)) }.getOrNull()

    /** The starter trip that is saved next would otherwise replace the unreadable file for good. */
    private fun keepUnreadable(path: Path) {
        runCatching {
            Files.copy(
                path,
                path.resolveSibling("${path.fileName}.broken-${System.currentTimeMillis()}"),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    fun save(state: DesktopPlannerState, path: Path = defaultStoragePath()) {
        runCatching {
            path.parent?.let { Files.createDirectories(it) }
            // Written aside and then swapped in, so that a power cut cannot leave a half-written file.
            val temp = path.resolveSibling("${path.fileName}.tmp")
            Files.writeString(temp, json.encodeToString(state), StandardCharsets.UTF_8)
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.FileSystemException) {
                Files.writeString(path, json.encodeToString(state), StandardCharsets.UTF_8)
            }
        }.onFailure { err ->
            System.err.println("[DesktopStorage] Failed to save state to $path: ${err.message}")
        }
    }

    fun ensureValidDefaults(state: DesktopPlannerState): DesktopPlannerState {
        val sv = AppLocalization.stringsFor(AppLanguage.fromCode(state.prefs.appLanguageCode)).services
        val accounts = state.accounts.ifEmpty {
            listOf(
                UserAccount(
                    id = "main_user",
                    username = state.members.firstOrNull()?.name ?: sv.defaultRoleLeader,
                    activeRole = sv.defaultRoleLeader,
                    avatarEmoji = "avatar_fox",
                    familyRole = "パパ",
                    isAdmin = true
                )
            )
        }
        val activeAccId = if (accounts.any { it.id == state.prefs.selectedAccountId }) {
            state.prefs.selectedAccountId
        } else {
            accounts.first().id
        }
        val activePlanId = when {
            state.plans.any { it.id == state.prefs.activeTravelId } -> state.prefs.activeTravelId
            state.plans.isNotEmpty() -> state.plans.first().id
            else -> -1
        }
        return state.copy(
            accounts = accounts,
            prefs = state.prefs.copy(
                selectedAccountId = activeAccId,
                activeTravelId = activePlanId
            )
        )
    }

    fun createStarterState(
        language: AppLanguage = AppLanguage.SYSTEM,
        includeStarterTrip: Boolean = true,
        onboardingCompleted: Boolean = false
    ): DesktopPlannerState {
        val eff = AppLanguage.resolveEffective(language)
        val strings = AppLocalization.stringsFor(eff)
        val sv = strings.services
        var idGen = 100
        fun nextId(): Int = idGen++

        val members = listOf(
            Member(code = "m1", name = sv.defaultRoleLeader, role = "パパ", avatar = "avatar_fox", colorHex = "#4F46E5"),
            Member(code = "m2", name = sv.defaultRoleFamily, role = "ママ", avatar = "avatar_rabbit", colorHex = "#EC4899"),
            Member(code = "m3", name = strings.care.roleChild, role = "子ども", avatar = "avatar_bear", colorHex = "#10B981")
        )
        val accounts = listOf(
            UserAccount(
                id = "main_user",
                username = sv.defaultRoleLeader,
                activeRole = sv.defaultRoleLeader,
                avatarEmoji = "avatar_fox",
                familyRole = "パパ",
                isAdmin = true
            )
        )

        if (!includeStarterTrip) {
            return DesktopPlannerState(
                prefs = AppPreferencesState(
                    appLanguageCode = language.code,
                    onboardingCompleted = onboardingCompleted,
                    activeTravelId = -1,
                    selectedAccountId = "main_user"
                ),
                // Whoever sets the app up; the others are added by name, or costs would be shared with nobody.
                members = members.take(1),
                accounts = accounts,
                nextId = idGen
            )
        }

        // An example that says it is one: nothing in it is booked, nothing is paid, and the place is a real one.
        val bp = CatalogTranslationsB.localizedTripBlueprints(eff).first()
        val planId = nextId()
        val plan = TravelPlan(
            id = planId,
            title = sampleMark(eff) + bp.title,
            destinations = bp.destination,
            year = platformCurrentYear().toString(),
            days = bp.daysLabel,
            transport = bp.transport,
            accommodation = bp.accommodation,
            reservationStatus = "計画中",
            memo = bp.description,
            startDateString = platformAddDaysIsoDate(14),
            syncId = platformUuid()
        )
        val timeline = bp.timelineSteps.map { step ->
            TimelineItem(
                id = nextId(),
                travelId = planId,
                day = step.day,
                time = step.time,
                activity = step.activity,
                note = step.note
            )
        }
        val checklist = sv.checklistBasic.take(5).map { ChecklistItem(id = nextId(), travelId = planId, name = it) }
        val foodPlans = bp.foodSuggestions.map { fd ->
            FoodPlan(id = nextId(), travelId = planId, day = fd.day, mealType = fd.mealType, restaurantName = fd.restaurant, note = fd.note)
        }
        val budget = TravelBudget(
            travelId = planId,
            transportCost = bp.estimatedTransportYen,
            accommodationCost = bp.estimatedAccomYen,
            foodCost = bp.estimatedFoodYen
        )

        return DesktopPlannerState(
            prefs = AppPreferencesState(
                appLanguageCode = language.code,
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                onboardingCompleted = onboardingCompleted,
                activeTravelId = planId,
                selectedAccountId = "main_user",
                aiModel = AiPresetsCatalog.DEFAULT_MODEL
            ),
            plans = listOf(plan),
            members = members,
            accounts = accounts,
            timeline = timeline,
            checklist = checklist,
            budgets = listOf(budget),
            foodPlans = foodPlans,
            nextId = idGen
        )
    }

    /** What the title of the example trip begins with. */
    private fun sampleMark(language: AppLanguage): String = when (language) {
        AppLanguage.EN -> "(Example) "
        AppLanguage.ZH_CN -> "（示例）"
        AppLanguage.ZH_TW -> "（範例）"
        AppLanguage.KO -> "(예시) "
        AppLanguage.ES -> "(Ejemplo) "
        AppLanguage.FR -> "(Exemple) "
        AppLanguage.DE -> "(Beispiel) "
        AppLanguage.PT -> "(Exemplo) "
        else -> "（見本）"
    }

    /** The first trip of a family takes the place of the example, and of the family that was made up for it. */
    fun withoutSample(state: DesktopPlannerState): DesktopPlannerState {
        val sample = state.plans.filter { plan -> AppLanguage.entries.any { plan.title.startsWith(sampleMark(it)) } }
        if (sample.isEmpty()) return state
        return sample.fold(state) { now, plan -> now.withoutTrip(plan.id) }.copy(members = state.members.take(1))
    }

    fun writePreInstallConfig(
        storagePath: Path = defaultStoragePath(),
        language: AppLanguage,
        themeId: ExpressiveThemeId,
        darkMode: Boolean,
        oledBlack: Boolean,
        ownerName: String,
        includeStarterTrip: Boolean
    ): DesktopPlannerState {
        val current = readExisting(storagePath)
        if (current == null && Files.exists(storagePath)) keepUnreadable(storagePath)

        var base = current ?: createStarterState(
            language = language,
            includeStarterTrip = includeStarterTrip,
            onboardingCompleted = true
        )
        val trimmedOwner = ownerName.trim()
        val updatedMembers = if (trimmedOwner.isNotBlank()) {
            if (base.members.isEmpty()) {
                listOf(Member(code = "m1", name = trimmedOwner, role = "パパ", avatar = "avatar_fox"))
            } else {
                listOf(base.members.first().copy(name = trimmedOwner)) + base.members.drop(1)
            }
        } else base.members

        val updatedAccounts = if (trimmedOwner.isNotBlank() && base.accounts.isNotEmpty()) {
            listOf(base.accounts.first().copy(username = trimmedOwner)) + base.accounts.drop(1)
        } else base.accounts

        base = base.copy(
            prefs = base.prefs.copy(
                appLanguageCode = language.code,
                themeId = themeId,
                isDarkMode = darkMode,
                oledBlack = oledBlack,
                onboardingCompleted = true
            ),
            members = updatedMembers,
            accounts = updatedAccounts
        )
        save(base, storagePath)
        return base
    }
}

object SettlementCalculator {
    fun compute(expenses: List<ExpenseRecord>, members: List<Member>): SettlementSummary = Settlement.compute(expenses, members)
}
