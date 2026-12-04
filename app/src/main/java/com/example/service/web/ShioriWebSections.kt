package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeAllergen
import com.example.core.i18n.localizeBathType
import com.example.core.i18n.localizeCrowdSpotCategory
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeRole
import com.example.core.i18n.localizeWishCategory
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.TravelCatalogs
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
import com.example.domain.AlertSeverity
import com.example.domain.TripAnalyticsEngine
import com.example.service.web.ShioriWebUiHelpers.circularWaveRing
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon
import com.example.service.web.ShioriWebUiHelpers.waveProgressBar
import java.net.URLEncoder
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ShioriWebRenderState(
    val plan: TravelPlan,
    val timeline: List<TimelineItem>,
    val checklist: List<ChecklistItem>,
    val members: List<Member>,
    val templateId: Int,
    val customColor: String,
    val customTitle: String,
    val stickersList: List<String>,
    val sectionOrderList: List<String>,
    val webServerDataRevision: Int,
    val stickyNotes: List<StickyNote>,
    val budget: TravelBudget?,
    val foodPlans: List<FoodPlan>,
    val roomAllocations: List<RoomAllocation>,
    val wishPlaces: List<WishPlace>,
    val chatMessages: List<GroupChatMessage>,
    val expenses: List<ExpenseRecord>,
    val settlementSummary: SettlementSummary,
    val familyGroupCode: String,
    val allPlans: List<TravelPlan>,
    val onsenPlans: List<OnsenPlan>,
    val bathTypes: List<String>,
    val prefsState: AppPreferencesState,
    val accounts: List<UserAccount>,
    val invites: List<GroupShareInvite>,
    val stamps: List<TravelStamp>,
    val photos: List<TravelPhoto>,
    val taxiBookings: List<TaxiBooking>,
    val agentMemories: List<AiAgentMemory>,
    val aiModels: List<String>,
    val hasGeminiKey: Boolean,
    val canUndoTimeline: Boolean,
    val canRedoTimeline: Boolean,
    val hasRealPlan: Boolean,
    val lastRevisionClientId: String,
    val language: AppLanguage = AppLanguage.JA,
    val strings: AppStrings = AppLocalization.stringsFor(language),
    val web: WebStrings = ShioriWebI18n.forLanguage(language)
)

object ShioriWebSections {

    private data class NavTabDef(val id: String, val label: String, val shortLabel: String, val icon: String)

    private fun buildMainTabs(s: AppStrings): List<NavTabDef> = listOf(
        NavTabDef("home", s.tabHome, s.tabHomeShort, "home"),
        NavTabDef("itinerary", s.tabItinerary, s.tabItineraryShort, "calendar"),
        NavTabDef("food", s.tabFoodGoods, s.tabFoodGoodsShort, "food"),
        NavTabDef("care", s.tabCare, s.tabCareShort, "shield"),
        NavTabDef("wallet", s.tabWalletLog, s.tabWalletLogShort, "wallet"),
        NavTabDef("collab", s.tabCollabTools, s.tabCollabToolsShort, "settings"),
        NavTabDef("ai", s.tabAiConcierge, s.tabAiConciergeShort, "ai"),
        NavTabDef("tools", s.toolsGames.gamesHubTitle, s.extra.homeToolGamesLabel, "gamepad")
    )

    fun buildTopBar(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web

        val famBadge = if (state.familyGroupCode.isNotBlank()) {
            """<button type="button" class="fam-pill" onclick="copyText('${esc(state.familyGroupCode)}')">${svgIcon("family", 14)} ${esc(state.familyGroupCode)}</button>"""
        } else ""

        val planOptions = if (state.allPlans.isEmpty()) {
            """<option value="-1">${esc(s.tripNotCreated)}</option>"""
        } else {
            state.allPlans.joinToString("") { p ->
                val sel = if (p.id == state.plan.id) " selected" else ""
                """<option value="${p.id}"$sel>${esc(p.title)} (${esc(p.destinations)})</option>"""
            }
        }

        val activeAcc = state.accounts.find { it.id == state.prefsState.selectedAccountId } ?: state.accounts.firstOrNull()
        val accountBadge = activeAcc?.let {
            """<span class="chip">${svgIcon(it.avatarEmoji, 13)} ${esc(it.username)}</span>"""
        } ?: ""

        val daysUntil = runCatching {
            if (state.plan.startDateString.isNotBlank()) {
                ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(state.plan.startDateString))
            } else null
        }.getOrNull()
        val islandDaysPill = when {
            !state.hasRealPlan -> ""
            daysUntil == null -> """<span class="island-days-pill">${esc(w.daysAdjusting)}</span>"""
            daysUntil > 0L -> """<span class="island-days-pill">${esc(w.daysUntilFmt.format(daysUntil))}</span>"""
            daysUntil == 0L -> """<span class="island-days-pill">${esc(w.todayShort)}</span>"""
            else -> """<span class="island-days-pill">${esc(w.archiveShort)}</span>"""
        }

        val hydMl = state.prefsState.hydrationMl
        val hydTarget = state.prefsState.hydrationTargetMl.coerceAtLeast(500)
        val hydPct = (hydMl * 100 / hydTarget).coerceIn(0, 100)
        val undoDisabled = if (!state.canUndoTimeline) " disabled" else ""
        val redoDisabled = if (!state.canRedoTimeline) " disabled" else ""

        val islandSubline = buildString {
            append(esc(state.plan.destinations.ifBlank { s.services.defaultPlanUnset }))
            if (state.familyGroupCode.isNotBlank()) {
                append(" / ")
                append(esc(state.familyGroupCode))
            }
        }

        val health = TripAnalyticsEngine.analyze(
            activePlan = if (state.hasRealPlan) state.plan else null,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            budget = state.budget,
            expenses = state.expenses,
            members = state.members,
            savedShioriCount = state.prefsState.savedShioriEditions.size,
            language = state.language
        )
        val healthPill = if (state.hasRealPlan) {
            """<span class="health-grade-pill" title="${esc(w.heroScoreTitle)}">${svgIcon("check_shield", 11, "#ffffff")} Rank ${esc(health.readinessGrade)} ${health.readinessScore}%</span>"""
        } else ""

        return """
        <header id="dynamicIsland" class="topbar dynamic-island">
            <div class="island-top-row">
                <button type="button" class="island-trigger" onclick="toggleDynamicIsland()" aria-expanded="false" aria-controls="islandBody">
                    <span class="live-dot" aria-hidden="true"></span>
                    <div class="island-title-stack">
                        <div class="island-title-line">
                            <span class="island-title-text">${esc(state.plan.title.ifBlank { state.customTitle })}</span>
                            $islandDaysPill
                            $healthPill
                        </div>
                        <div class="island-subline">
                            <span>${svgIcon("pin", 12)} $islandSubline</span>
                        </div>
                    </div>
                    <span class="island-chevron">${svgIcon("expand", 16)}</span>
                </button>
                <div class="island-quick-actions">
                    <button type="button" class="island-icon-act" onclick="openCommandPalette()" title="${esc(s.modals.cmdTitle)} (Ctrl+K)" aria-label="${esc(s.modals.cmdTitle)}">${svgIcon("search", 17)}</button>
                    <button type="button" class="island-icon-act" $undoDisabled onclick="apiAction('/api/undo-timeline', '')" title="${esc(s.itinerary.undoBtn)}" aria-label="${esc(s.itinerary.undoBtn)}">${svgIcon("undo", 17)}</button>
                    <button type="button" class="island-icon-act" $redoDisabled onclick="apiAction('/api/redo-timeline', '')" title="${esc(s.itinerary.redoBtn)}" aria-label="${esc(s.itinerary.redoBtn)}">${svgIcon("redo", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openShioriStudio(false)" title="${esc(s.extra.homeShioriStudioTitle)}" aria-label="${esc(s.extra.homeShioriStudioTitle)}">${svgIcon("printer", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="switchTab('care')" title="${esc(s.toolsGames.crowdTitle)}" aria-label="${esc(s.toolsGames.crowdTitle)}">${svgIcon("shield", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openModal('modalFeatureCatalog')" title="${esc(s.modals.catalogTitle)}" aria-label="${esc(s.modals.catalogTitle)}">${svgIcon("apps", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openModal('modalThemeSettings')" title="${esc(w.modalSettingsTitle)}" aria-label="${esc(w.modalSettingsTitle)}">${svgIcon("settings", 17)}</button>
                </div>
            </div>

            <div class="topbar-row" style="gap:8px;">
                <select aria-label="${esc(w.planSelectAria)}" class="select-input" style="min-width:190px;max-width:320px;" onchange="selectPlanId(this.value)">
                    $planOptions
                </select>
                <input id="liveSearch" class="search-input" type="search" placeholder="${esc(s.searchPlaceholder)}" oninput="applySearchFilter()" />
            </div>

            <div id="islandBody" class="island-body">
                <div class="island-body-inner">
                    <div class="island-divider"></div>
                    <div class="topbar-row">
                        <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                            <span class="badge-count">${svgIcon("globe", 12)} ${esc(w.liveSyncing)}</span>
                            $accountBadge
                            $famBadge
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex:1;min-width:210px;max-width:380px;">
                            <span class="meta" style="white-space:nowrap;">${svgIcon("water", 13)} ${esc(s.hydrationLabelTemplate.format(hydMl, hydTarget))}</span>
                            <div style="flex:1;min-width:80px;">${waveProgressBar(hydPct, 10)}</div>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=200', '+200ml')">+200ml</button>
                        </div>
                    </div>
                    <div class="topbar-row" style="justify-content:flex-start;gap:6px;">
                        <button type="button" class="chip-btn" onclick="openModal('modalCreatePlan')">${svgIcon("plus", 14)} ${esc(s.extra.homeNewPlanBtn)}</button>
                        ${if (state.hasRealPlan) """<button type="button" class="chip-btn" onclick="openModal('modalEditPlan')">${svgIcon("edit", 14)} ${esc(w.editShort)}</button>""" else ""}
                        <button type="button" class="chip-btn" onclick="toggleTheme()">${svgIcon("theme", 14)} ${esc(w.toggleThemeShort)}</button>
                        <button type="button" class="chip-btn" onclick="toggleOled()">${svgIcon("moon", 14)} ${esc(w.oledShort)}</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.printShioriPdf)}</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.aiCodedShiori)}</button>
                        <a class="chip-btn" href="/api/export.json" download>${svgIcon("download", 14)} JSON</a>
                        <a class="chip-btn" href="/api/export-calendar.ics" download>${svgIcon("calendar", 14)} .ics</a>
                    </div>
                </div>
            </div>
        </header>
        """.trimIndent()
    }

    fun buildNavRail(
        strings: AppStrings = AppLocalization.stringsFor(AppLanguage.JA),
        web: WebStrings = ShioriWebI18n.forLanguage(strings.language)
    ): String {
        val tabs = buildMainTabs(strings)
        val items = tabs.joinToString("") { tab ->
            val cls = if (tab.id == "home") "rail-tab active" else "rail-tab"
            """<button type="button" class="$cls" data-tab="${tab.id}" onclick="switchTab('${tab.id}')">${svgIcon(tab.icon, 18)} <span>${esc(tab.label)}</span></button>"""
        }
        return """
        <aside id="navRail" class="nav-rail" aria-label="${esc(web.navAriaMain)}">
            <button type="button" id="railToggleBtn" class="rail-toggle-btn" onclick="toggleNavRail()" aria-label="${esc(web.navCollapseBtn)}">${svgIcon("menu", 18)} <span>${esc(web.navCollapseBtn)}</span></button>
            $items
        </aside>
        """.trimIndent()
    }

    fun buildBottomDock(
        strings: AppStrings = AppLocalization.stringsFor(AppLanguage.JA),
        web: WebStrings = ShioriWebI18n.forLanguage(strings.language)
    ): String {
        val tabs = buildMainTabs(strings)
        val items = tabs.joinToString("") { tab ->
            val cls = if (tab.id == "home") "dock-tab active" else "dock-tab"
            """<button type="button" class="$cls" data-tab="${tab.id}" onclick="switchTab('${tab.id}')">${svgIcon(tab.icon, 17)}<span class="dock-label">${esc(tab.shortLabel)}</span></button>"""
        }
        return """<nav class="bottom-dock" aria-label="${esc(web.navAriaBottom)}">$items</nav>"""
    }

    fun buildHomeTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val plan = state.plan
        val daysUntil = runCatching {
            if (plan.startDateString.isNotBlank()) {
                ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(plan.startDateString))
            } else null
        }.getOrNull()
        val countdownBadge = when {
            !state.hasRealPlan -> "${svgIcon("sparkles", 14)} ${esc(w.createFirstTrip)}"
            daysUntil == null -> "${svgIcon("calendar", 14)} ${esc(w.daysAdjusting)}"
            daysUntil > 0L -> "${svgIcon("clock", 14)} ${esc(w.daysUntilFmt.format(daysUntil))}"
            daysUntil == 0L -> "${svgIcon("sparkles", 14)} ${esc(s.departingToday)}"
            else -> "${svgIcon("camera", 14)} ${esc(s.memoriesBadge)}"
        }

        val planChips = if (state.allPlans.isNotEmpty()) {
            val links = state.allPlans.joinToString("") { p ->
                val activeClass = if (p.id == plan.id) "chip-btn active-plan" else "chip-btn"
                """<a class="$activeClass ajax-action" href="/api/select-plan?id=${p.id}">${svgIcon("plane", 14)} ${esc(p.title)}</a>"""
            }
            """<div class="plan-switcher"><span class="meta">${esc(w.registeredPlansLabel)}</span>$links</div>"""
        } else ""

        val stickerBadges = state.stickersList.joinToString("") { st ->
            """<span class="chip">${svgIcon(st, 14)} ${esc(st)}</span>"""
        }

        val checklistDone = state.checklist.count { it.isChecked }
        val checklistPct = if (state.checklist.isEmpty()) 0 else (checklistDone * 100 / state.checklist.size)
        val totalBudget = state.budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L

        val blueprints = CatalogTranslationsB.localizedTripBlueprints(state.language)
        val blueprintsHtml = blueprints.joinToString("") { bp ->
            val estCost = w.estCostFmt.format(bp.estimatedTransportYen + bp.estimatedAccomYen + bp.estimatedFoodYen)
            """
            <div class="sub-card">
                <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
                    <div class="row-title">${svgIcon(bp.emoji, 18)} ${esc(bp.title)}</div>
                    <span class="badge-count">${esc(bp.daysLabel)}</span>
                </div>
                <div class="meta">${svgIcon("pin", 13)} ${esc(bp.destination)} | ${svgIcon("train", 13)} ${esc(bp.transport)}</div>
                <div class="row-note">${esc(bp.description)}</div>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-top:auto;">
                    <span class="chip">${esc(estCost)}</span>
                    <button type="button" class="primary-btn" onclick="createBlueprint('${esc(bp.id)}')">${svgIcon("plus", 14)} ${esc(w.oneTapCreate)}</button>
                </div>
            </div>
            """.trimIndent()
        }

        val wishHtml = state.wishPlaces.joinToString("") { wp ->
            val mark = if (wp.isVisited) "${svgIcon("star", 13)} ${esc(w.wishVisited)}" else "${svgIcon("pin", 13)} ${esc(w.wishWant)}"
            val catLabel = s.localizeWishCategory(wp.category)
            val searchText = esc("${wp.name} ${wp.category} $catLabel ${wp.area} ${wp.note}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <a class="chip-btn ajax-action" href="/api/toggle-wish?id=${wp.id}">$mark</a>
                <div class="row-body">
                    <div class="row-title">${esc(wp.name)} <small>[${esc(catLabel)}]</small></div>
                    <div class="row-note">${if (wp.area.isNotBlank()) esc(wp.area) + " " else ""}${esc(wp.note)}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/delete-wish?id=${wp.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.wishEmpty)}</p>""" }

        val defaultHome = plan.homeLocation.ifBlank { s.services.defaultPlanDest }
        val defaultDest = plan.destinations.ifBlank { s.services.defaultPlanDest }
        val activeAcc = state.accounts.find { it.id == state.prefsState.selectedAccountId } ?: state.accounts.firstOrNull()
        val healthReport = TripAnalyticsEngine.analyze(
            activePlan = if (state.hasRealPlan) plan else null,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            budget = state.budget,
            expenses = state.expenses,
            members = state.members,
            savedShioriCount = state.prefsState.savedShioriEditions.size,
            language = state.language
        )
        val healthAlertsHtml = if (healthReport.alerts.isEmpty()) {
            """<div class="meta" style="margin-top:8px;">${svgIcon("check_shield", 14, "#10b981")} ${esc(w.healthNoIssues)}</div>"""
        } else {
            val rows = healthReport.alerts.take(4).joinToString("") { al ->
                val sevCls = when (al.severity) {
                    AlertSeverity.ACTION_REQUIRED -> "sev-action"
                    AlertSeverity.WARNING -> "sev-warn"
                    AlertSeverity.INFO -> "sev-info"
                }
                val clickAction = when (al.targetTabRoute) {
                    "itinerary" -> "switchTab('itinerary')"
                    "food_goods" -> "switchTab('food')"
                    "wallet_log" -> "switchTab('wallet')"
                    "shiori_studio" -> "openShioriStudio(false)"
                    else -> "switchTab('home')"
                }
                """
                <button type="button" class="health-alert-row $sevCls" onclick="$clickAction">
                    <div style="min-width:0;">
                        <div class="row-title">${svgIcon(al.glyph, 14)} ${esc(al.title)}</div>
                        <div class="row-note">${esc(al.detail)}</div>
                    </div>
                    <span class="chip">${esc(al.actionLabel)}</span>
                </button>
                """.trimIndent()
            }
            """<div class="health-alert-list">$rows</div>"""
        }

        return """
        <div id="tab-home" class="tab-pane active">
            <div class="bento-grid">
                <section class="hero bento-full">
                    <div class="hero-cover">
                        <svg class="hero-cover-art" viewBox="0 0 800 220" preserveAspectRatio="none" aria-hidden="true">
                            <circle cx="670" cy="54" r="34" fill="rgba(255,255,255,0.22)"/>
                            <path d="M0 175 L160 110 L290 158 L460 76 L620 148 L800 95 L800 220 L0 220 Z" fill="rgba(255,255,255,0.14)"/>
                            <path d="M0 198 L220 138 L390 178 L580 118 L800 165 L800 220 L0 220 Z" fill="rgba(15,23,42,0.26)"/>
                        </svg>
                        <div class="hero-cover-content">
                            <div class="chips" style="margin-top:0;">
                                <span class="chip">$countdownBadge</span>
                                <span class="chip">${esc(s.localizeReservationStatus(plan.reservationStatus))}</span>
                                ${activeAcc?.let { """<span class="chip">${svgIcon(it.avatarEmoji, 13)} ${esc(it.username)}</span>""" } ?: ""}
                            </div>
                            <h1>${svgIcon("sparkles", 24)} ${esc(plan.title)}</h1>
                            <div class="hero-sub">
                                ${svgIcon("pin", 14)} ${esc(w.departureLabel)} <strong>${esc(defaultHome)}</strong> → ${esc(w.destinationLabel)} <strong>${esc(plan.destinations.ifBlank { s.services.defaultPlanUnset })}</strong> | ${svgIcon("calendar", 14)} ${esc(plan.startDateString.ifBlank { plan.year })} (${esc(plan.days)})
                            </div>
                        </div>
                    </div>
                    <div class="hero-body">
                        <div class="chips" style="margin-top:0;">
                            <span class="chip">${svgIcon("train", 13)} ${esc(plan.transport.ifBlank { "-" })}</span>
                            <span class="chip">${svgIcon("hotel", 13)} ${esc(plan.accommodation.ifBlank { "-" })}</span>
                            <span class="chip">${svgIcon("calendar", 13)} ${esc(w.plannedCountFmt.format(state.timeline.size))}</span>
                            <span class="chip">${svgIcon("wallet", 13)} ${esc(w.budgetChipFmt.format(totalBudget))}</span>
                        </div>
                        ${if (plan.memo.isNotBlank()) """<p class="meta" style="margin:8px 0 0 0;">${svgIcon("sticky", 14)} ${esc(plan.memo)}</p>""" else ""}
                        <div class="chips">$stickerBadges</div>
                        $planChips
                        <div class="tools-row" style="display:flex;flex-wrap:wrap;gap:8px;margin-top:12px;">
                            <button type="button" class="primary-btn" onclick="openModal('modalCreatePlan')">${svgIcon("plus", 14)} ${esc(s.extra.homeNewPlanBtn)}</button>
                            <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.extra.homeShioriPrintBtn)}</button>
                            <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.aiCodedShiori)}</button>
                            ${if (state.hasRealPlan) """<button type="button" class="chip-btn" onclick="openModal('modalEditPlan')">${svgIcon("edit", 14)} ${esc(s.extra.modalEditPlanBtn)}</button>""" else ""}
                            <button type="button" class="chip-btn" onclick="switchTab('itinerary')">${svgIcon("calendar", 14)} ${esc(s.tabItinerary)}</button>
                            <button type="button" class="chip-btn" onclick="switchTab('care')">${svgIcon("shield", 14)} ${esc(s.toolsGames.crowdTitle)}</button>
                            <button type="button" class="chip-btn" onclick="switchTab('ai')">${svgIcon("ai", 14)} ${esc(s.aiTitle)}</button>
                            <button type="button" class="chip-btn" onclick="switchTab('tools')">${svgIcon("gamepad", 14)} ${esc(s.toolsGames.gamesHubTitle)}</button>
                            <button type="button" class="chip-btn" onclick="openModal('modalFeatureCatalog')">${svgIcon("apps", 14)} ${esc(s.modals.catalogTitle)}</button>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("book_open", 32)} ${esc(s.extra.homeShioriStudioTitle)}</h2>
                        <span class="badge-count">${esc(s.extra.homeShioriSavedFmt.format(state.prefsState.savedShioriEditions.size))}</span>
                    </div>
                    <div class="meta" style="margin-bottom:10px;">${esc(s.modals.shioriTemplateSection)} · ${esc(w.modalShioriAiIntro)}</div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.extra.homeShioriPrintBtn)}</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.extra.homeShioriAiCodeBtn)}</button>
                        <a class="chip-btn" href="/api/shiori-booklet?download=1" download>${svgIcon("download", 14)} ${esc(s.extra.webDownloadHtmlBtn)}</a>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("check_shield", 32)} ${esc(s.uiKit.diagTitle)}</h2>
                        <span class="health-grade-pill">Rank ${esc(healthReport.readinessGrade)} / ${healthReport.readinessScore}%</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:14px;">
                        ${circularWaveRing(healthReport.readinessScore, 60)}
                        <div style="flex:1;min-width:0;">
                            <div style="font-weight:800;font-size:0.95rem;">${esc(healthReport.readinessSummary)}</div>
                            <div class="chips" style="margin-top:6px;">
                                <span class="chip">${svgIcon("calendar", 13)} ${healthReport.daysCovered} / ${esc(w.plannedCountFmt.format(healthReport.timelineCount))}</span>
                                <span class="chip">${svgIcon("backpack", 13)} ${esc(s.uiKit.diagPackingLabel)} ${healthReport.packingPercent}%</span>
                                <span class="chip">${svgIcon("users", 13)} ${esc(s.extra.careMemberCountFmt.format(healthReport.memberCount))}</span>
                            </div>
                        </div>
                    </div>
                    $healthAlertsHtml
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("backpack", 32)} ${esc(s.itinerary.packingTitle)}</h2>
                        <button type="button" class="chip-btn" onclick="jumpToFeature('food','packing_sub')">${esc(s.next)}</button>
                    </div>
                    <div style="display:flex;align-items:center;gap:14px;">
                        ${circularWaveRing(checklistPct, 60)}
                        <div style="flex:1;min-width:0;">
                            <div style="font-weight:800;font-size:0.96rem;">${esc(s.itinerary.packingCompletedFmt.format(checklistDone, state.checklist.size))}</div>
                            ${waveProgressBar(checklistPct, 11)}
                            <div class="meta">${esc(w.checklistTapHint)}</div>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("sun", 32)} ${esc(s.home.weatherTitle)}</h2>
                        <button type="button" class="chip-btn" onclick="loadLiveWeather()">${svgIcon("refresh", 13)} ${esc(s.home.weatherRefreshBtn)}</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="weatherHomeInput" value="${esc(defaultHome)}" placeholder="${esc(s.modals.tripHomeHint)}" />
                        <input id="weatherDestInput" value="${esc(defaultDest)}" placeholder="${esc(s.modals.tripDestHint)}" />
                    </div>
                    <div id="liveWeatherBox" class="meta">
                        <div style="display:flex;gap:10px;flex-wrap:wrap;">
                            <div class="weather-tile"><div class="row-title">${svgIcon("pin", 13)} ${esc(defaultHome)}</div><div class="meta">${esc(w.weatherTapUpdate)}</div></div>
                            <div class="weather-tile"><div class="row-title">${svgIcon("sun", 13)} ${esc(defaultDest)}</div><div class="meta">${esc(w.weatherTapUpdate)}</div></div>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("currency", 32)} ${esc(s.food.currencyTitle)} (Frankfurter)</h2>
                        <button type="button" class="chip-btn" onclick="loadLiveCurrency()">${esc(s.home.weatherRefreshBtn)}</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:8px;">
                        <input id="fxAmountYen" type="number" min="100" value="10000" placeholder="${esc(w.fxYenHint)}" oninput="renderCurrencyRates()" />
                    </div>
                    <div id="liveCurrencyBox" class="meta">${esc(w.fxBaseHint)}</div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("apps", 32)} ${esc(s.extra.homeIntegratedToolsTitle)}</h2>
                        <button type="button" class="chip-btn" onclick="openModal('modalFeatureCatalog')">${esc(w.poiAll)}</button>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;">
                        <button type="button" class="hub-tile" onclick="jumpToFeature('itinerary','shinkansen_sub')">${svgIcon("train", 16)}<strong>${esc(s.extra.itSubShinkansen)}</strong><span class="meta">${esc(s.itinerary.subTabTrain)}</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('itinerary','height_sub')">${svgIcon("baby", 16)}<strong>${esc(s.extra.itSubAttractions)}</strong><span class="meta">${esc(s.itinerary.subTabSpots)}</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('care','crowd_sub')">${svgIcon("shield", 16)}<strong>${esc(s.extra.careCrowdModeBtn)}</strong><span class="meta">${esc(s.extra.homeToolCrowdLabel)}</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('care','passport_sub')">${svgIcon("heart", 16)}<strong>${esc(s.care.allergyPassportTitle)}</strong><span class="meta">${esc(s.care.triageTitle)}</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('wallet','stamps_sub')">${svgIcon("trophy", 16)}<strong>${esc(s.wallet.subTabStamps)}</strong><span class="meta">${esc(s.wallet.stampBookTitle)}</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('tools','vr_sub')">${svgIcon("vr", 16)}<strong>${esc(s.home.tileVrTitle)}</strong><span class="meta">${esc(s.toolsGames.mapTitle)}</span></button>
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("map", 32)} ${esc(s.toolsGames.mapOsmTitle)} (Overpass API)</h2>
                        <button type="button" class="primary-btn" onclick="loadNearbyPois()">${svgIcon("search", 14)} ${esc(s.itinerary.osmNearbyBtn)}</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:8px;">
                        <input id="poiQueryInput" value="${esc(defaultDest)}" placeholder="${esc(w.poiAreaHint)}" />
                        <select id="poiCatSelect" class="select-input">
                            <option value="all">${esc(w.poiAll)}</option>
                            <option value="restaurant">${esc(w.poiRestaurant)}</option>
                            <option value="park">${esc(w.poiPark)}</option>
                            <option value="toilet">${esc(w.poiToilet)}</option>
                            <option value="convenience">${esc(w.poiConvenience)}</option>
                        </select>
                    </div>
                    <div id="livePoisBox" class="cards-grid"><p class="empty">${esc(w.poiEmptyHint)}</p></div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("sparkles", 32)} ${esc(s.itinerary.blueprintsTitle)}</h2>
                        <span class="badge-count">${esc(w.blueprintsCountFmt.format(blueprints.size))}</span>
                    </div>
                    <div class="blueprint-grid">$blueprintsHtml</div>
                </section>

                <section id="sec-wish" class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("pin", 32)} ${esc(s.home.wishTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.format(state.wishPlaces.size))}</span>
                    </div>
                    $wishHtml
                    <form class="add-form ajax-form" action="/api/add-wish" method="post">
                        <input name="name" placeholder="${esc(w.wishNameHint)}" required />
                        <select name="category" class="select-input" style="max-width:130px">
                            <option value="観光">${esc(s.home.catSightseeing)}</option>
                            <option value="グルメ">${esc(s.home.catGourmet)}</option>
                            <option value="温泉">${esc(s.home.catOnsen)}</option>
                            <option value="体験">${esc(s.home.catExperience)}</option>
                        </select>
                        <input name="area" placeholder="${esc(w.wishAreaHint)}" style="max-width:120px" />
                        <input name="note" placeholder="${esc(w.wishNoteHint)}" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildItineraryTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val days = state.timeline.map { it.day }.distinct().sorted()
        val dayFilterButtons = (listOf(0) + days).joinToString("") { d ->
            val label = if (d == 0) w.poiAll else s.itinerary.dayLabelFmt.format(d)
            val cls = if (d == 0) "chip-btn day-filter active" else "chip-btn day-filter"
            """<button type="button" class="$cls" onclick="filterTimelineDay($d, this)">${esc(label)}</button>"""
        }

        val timelineIssues = TripAnalyticsEngine.detectTimelineIssues(state.timeline)
        val conflictIds = timelineIssues.flatMap { listOf(it.firstId, it.secondId) }.toSet()
        val isChronoSorted = TripAnalyticsEngine.isTimelineChronologicallySorted(state.timeline)
        val diagBannerHtml = if (timelineIssues.isNotEmpty() || (!isChronoSorted && state.timeline.size > 1)) {
            val msg = buildString {
                if (timelineIssues.isNotEmpty()) append(w.tlConflictWarnFmt.format(timelineIssues.size))
                if (!isChronoSorted && state.timeline.size > 1) append(" ").append(w.tlUnsortedWarn)
            }.trim()
            """
            <div class="settlement-box urgent-amber" style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                <span style="font-weight:700;font-size:0.86rem;">${svgIcon("warn", 14)} ${esc(msg)}</span>
                <button type="button" class="chip-btn" onclick="apiAction('/api/sort-timeline', '')">${svgIcon("clock", 13)} ${esc(s.itinerary.sortChronoBtn)}</button>
            </div>
            """.trimIndent()
        } else ""

        val timelineHtml = state.timeline.groupBy { it.day }.entries.sortedBy { it.key }.joinToString("") { (day, items) ->
            val rows = items.mapIndexed { idx, item ->
                val searchText = esc("${item.activity} ${item.note} Day$day ${item.time}".lowercase())
                val hasConflict = item.id in conflictIds
                val nodeCls = if (hasConflict) "tl-spine-node conflict" else "tl-spine-node"
                val lineHtml = if (idx < items.lastIndex) """<div class="tl-spine-line"></div>""" else ""
                val conflictBadge = if (hasConflict) """<span class="conflict-pill">${svgIcon("warn", 12)} ${esc(w.tlConflictPill)}</span>""" else ""
                """
                <div class="timeline-block searchable timeline-day-item tl-spine-wrap" data-day="$day" data-search="$searchText">
                    <div class="tl-spine-col" aria-hidden="true">
                        <div class="$nodeCls"></div>
                        $lineHtml
                    </div>
                    <div class="tl-spine-card">
                        <div class="glass-row" style="margin-bottom:0">
                            <span class="time-pill">Day$day ${esc(item.time)}</span>
                            $conflictBadge
                            <div class="row-body">
                                <div class="row-title">${esc(item.activity)}</div>
                                ${if (item.note.isNotBlank()) """<div class="row-note">${esc(item.note)}</div>""" else ""}
                            </div>
                            <button type="button" class="chip-btn" onclick="toggleEditTimeline(${item.id})">${svgIcon("edit", 13)} ${esc(w.editShort)}</button>
                            <a class="del-btn ajax-action" href="/api/delete-timeline?id=${item.id}">${esc(w.deleteShort)}</a>
                        </div>
                        <form id="edit-tl-${item.id}" class="add-form inline-edit ajax-form" action="/api/edit-timeline" method="post" style="display:none">
                            <input type="hidden" name="id" value="${item.id}" />
                            <input name="day" type="number" min="1" value="${item.day}" style="max-width:74px" required />
                            <input name="time" value="${esc(item.time)}" style="max-width:100px" required />
                            <input name="activity" value="${esc(item.activity)}" required />
                            <input name="note" value="${esc(item.note)}" placeholder="${esc(w.tlEditNoteHint)}" />
                            <button type="submit">${esc(w.saveShort)}</button>
                            <button type="button" class="chip-btn" onclick="toggleEditTimeline(${item.id})">${esc(s.close)}</button>
                        </form>
                    </div>
                </div>
                """.trimIndent()
            }.joinToString("")
            """<div class="timeline-day-group" data-day="$day"><h3 class="day-heading">${svgIcon("calendar", 15)} ${esc(s.itinerary.dayLabelFmt.format(day))} (${esc(w.countItemsFmt.format(items.size))})</h3>$rows</div>"""
        }.ifBlank { """<p class="empty">${esc(w.tlEmpty)}</p>""" }

        val savedSeats = ShioriSyncBridge.parseShinkansenSeats(state.plan.routeJson)
        val savedSeatsJson = buildString {
            append("{")
            savedSeats.entries.forEachIndexed { idx, (k, v) ->
                if (idx > 0) append(",")
                append("\"${esc(k)}\":\"${esc(v)}\"")
            }
            append("}")
        }
        val localizedCars = CatalogTranslationsB.localizedShinkansenCars(state.language)
        val carsHtml = localizedCars.joinToString("") { car ->
            val cls = if (car.carNumber == 11) "chip-btn car-btn active" else "chip-btn car-btn"
            val badges = buildList {
                if (car.hasMultiPurposeRoom) add(s.extra.itShinkansenMultipurpose)
                if (car.hasWheelchairStrollerSpace) add(s.extra.itShinkansenStroller)
                if (car.hasDiaperChangingToilet) add(s.extra.itShinkansenChangingTable)
                if (car.hasPowerOutletAllSeats) add(s.extra.itShinkansenOutlets)
            }.joinToString(" / ").ifBlank { w.carStdEquip }
            """<button type="button" class="$cls" onclick="selectShinkansenCar(${car.carNumber}, '${esc(car.carType)}', '${esc(car.highlightNote)}', '${esc(badges)}', this)">${esc(w.carNumFmt.format(car.carNumber))}</button>"""
        }
        val defaultCar11 = localizedCars.find { it.carNumber == 11 } ?: localizedCars.first()
        val defaultCar11Badges = buildList {
            if (defaultCar11.hasMultiPurposeRoom) add(s.extra.itShinkansenMultipurpose)
            if (defaultCar11.hasWheelchairStrollerSpace) add(s.extra.itShinkansenStroller)
            if (defaultCar11.hasDiaperChangingToilet) add(s.extra.itShinkansenChangingTable)
            if (defaultCar11.hasPowerOutletAllSeats) add(s.extra.itShinkansenOutlets)
        }.joinToString(" / ").ifBlank { w.carStdEquip }

        val memberNames = (state.members.map { it.name } + listOf(s.care.roleDad, s.care.roleMom, w.child1, w.child2)).distinct()
        val memberSeatPickers = memberNames.joinToStringIndexed { idx, mName ->
            val cls = if (idx == 0) "chip-btn seat-member-btn active" else "chip-btn seat-member-btn"
            """<button type="button" class="$cls" onclick="selectSeatAssignee('${esc(mName)}', this)">${esc(mName)}</button>"""
        } + """<button type="button" class="chip-btn seat-member-btn" onclick="selectSeatAssignee('', this)">${esc(w.carClearSeat)}</button>"""

        val attractionsHtml = CatalogTranslationsC.localizedAttractions(state.language).joinToString("") { a ->
            val soloTxt = if (a.minHeightSoloCm == 0) w.heightUnlimited else "${a.minHeightSoloCm}cm"
            val adultTxt = if (a.minHeightWithAdultCm == 0) "0cm+" else "${a.minHeightWithAdultCm}cm"
            """
            <div class="sub-card ride-card" data-solo="${a.minHeightSoloCm}" data-adult="${a.minHeightWithAdultCm}">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${esc(a.name)}</div>
                    <span class="badge-count ride-status">...</span>
                </div>
                <div class="meta">${esc(a.parkCategory)} | ${esc(w.heightWaitFmt.format(a.currentWaitMinutes))} | ${esc(w.heightBestFmt.format(a.bestTimeSlot))}</div>
                <div class="chips" style="margin-top:0;">
                    <span class="chip">${esc(w.heightSoloPrefix)} ${esc(soloTxt)}</span>
                    <span class="chip">${esc(w.heightAdultPrefix)} ${esc(adultTxt)}</span>
                    ${if (a.supportsBabySwitch) """<span class="chip">${esc(s.extra.itRiderSwitchOk)}</span>""" else ""}
                    ${if (a.supportsStrollerInLine) """<span class="chip">${esc(s.extra.itStrollerQueueOk)}</span>""" else ""}
                </div>
                <div class="row-note">${esc(a.tip)}</div>
            </div>
            """.trimIndent()
        }

        val undoDisabled = if (!state.canUndoTimeline) " disabled" else ""
        val redoDisabled = if (!state.canRedoTimeline) " disabled" else ""

        return """
        <div id="tab-itinerary" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="tl_sub" onclick="switchSubTab('itinerary','tl_sub',this)">${svgIcon("calendar", 14)} ${esc(s.extra.itSubTimeline)}</button>
                <button type="button" class="subtab-btn" data-sub="shinkansen_sub" onclick="switchSubTab('itinerary','shinkansen_sub',this)">${svgIcon("train", 14)} ${esc(s.extra.itSubShinkansen)}</button>
                <button type="button" class="subtab-btn" data-sub="height_sub" onclick="switchSubTab('itinerary','height_sub',this)">${svgIcon("baby", 14)} ${esc(s.extra.itSubAttractions)}</button>
            </div>

            <div id="sub-tl_sub" class="subtab-panel active">
                <section id="sec-timeline" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("calendar", 32)} ${esc(s.extra.itSubTimeline)}</h2>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            <button type="button" class="chip-btn" $undoDisabled onclick="apiAction('/api/undo-timeline', '')">${svgIcon("undo", 13)} ${esc(s.itinerary.undoBtn)}</button>
                            <button type="button" class="chip-btn" $redoDisabled onclick="apiAction('/api/redo-timeline', '')">${svgIcon("redo", 13)} ${esc(s.itinerary.redoBtn)}</button>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/sort-timeline', '')">${svgIcon("clock", 13)} ${esc(s.itinerary.sortChronoBtn)}</button>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/rainy-reroute', '')">${svgIcon("rain", 13)} ${esc(s.itinerary.rainyRerouteBtn)}</button>
                            <span class="badge-count">${esc(w.countItemsFmt.format(state.timeline.size))}</span>
                        </div>
                    </div>
                    $diagBannerHtml
                    <div class="chips" style="margin-bottom:10px;">$dayFilterButtons</div>
                    $timelineHtml
                    <form class="add-form ajax-form" action="/api/add-timeline" method="post">
                        <input name="day" type="number" min="1" value="1" style="max-width:74px" required />
                        <input name="time" value="12:00" style="max-width:100px" required />
                        <input name="activity" placeholder="${esc(w.tlNewActHint)}" required />
                        <input name="note" placeholder="${esc(w.tlNewNoteHint)}" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>

            <div id="sub-shinkansen_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("train", 32)} ${esc(s.itinerary.shinkansenTitle)}</h2>
                        <span class="badge-count">${esc(w.carTopPickBadge)}</span>
                    </div>
                    <div class="chips">$carsHtml</div>
                    <div id="carInfoBox" class="settlement-box">
                        <strong>${esc(w.carNumFmt.format(defaultCar11.carNumber))} (${esc(defaultCar11.carType)})</strong><br/>
                        <span class="meta">${esc(w.carEquipPrefix)} ${esc(defaultCar11Badges)} — ${esc(defaultCar11.highlightNote)}</span>
                    </div>
                    <div class="chips" style="margin-top:12px;">
                        <span class="meta">${esc(w.carAssignFamily)}</span>
                        $memberSeatPickers
                    </div>
                    <div id="shinkansenSeatGrid" class="seat-grid" data-seats='${savedSeatsJson}' data-first-member="${esc(memberNames.firstOrNull() ?: s.care.roleDad)}"></div>
                </section>
            </div>

            <div id="sub-height_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("baby", 32)} ${esc(s.extra.itSubAttractions)}</h2>
                        <span class="badge-count">${esc(w.heightCurPrefix)} <span id="heightValueLabel">105</span>cm</span>
                    </div>
                    <div style="margin:10px 0 14px 0;">
                        <input id="heightSlider" type="range" min="70" max="150" value="105" style="width:100%;" oninput="updateRideHeights(this.value)" />
                        <div class="meta">${esc(w.heightHint)}</div>
                    </div>
                    <div class="cards-grid">$attractionsHtml</div>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildFoodTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val foodHtml = state.foodPlans.joinToString("") { food ->
            val resvLabel = if (food.isReserved) "${svgIcon("dot_green", 12)} ${esc(s.extra.foodReservedChip)}" else "${svgIcon("dot_amber", 12)} ${esc(s.extra.foodUnreservedChip)}"
            val mealLabel = s.localizeMealType(food.mealType)
            val searchText = esc("${food.restaurantName} ${food.mealType} $mealLabel ${food.note}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <span class="time-pill">Day${food.day} ${esc(mealLabel)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(food.restaurantName)}</div>
                    <div class="row-note">${if (food.time.isNotBlank()) esc(food.time) + " " else ""}${esc(food.note)}${if (food.cost > 0) " (${esc(w.foodCostFmt.format(food.cost))})" else ""}</div>
                </div>
                <a class="chip-btn ajax-action" href="/api/toggle-food?id=${food.id}">$resvLabel</a>
                <a class="del-btn ajax-action" href="/api/delete-food?id=${food.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.foodEmpty)}</p>""" }

        val allergens = listOf("卵", "乳", "小麦", "えび", "かに", "そば", "落花生")
        val allergenChips = allergens.joinToString("") { al ->
            val label = w.allergenExcludeFmt.format(s.localizeAllergen(al))
            """<button type="button" class="chip-btn allergen-filter-btn" data-allergen="$al" onclick="toggleAllergenFilter('$al', this)">${esc(label)}</button>"""
        }

        val canonicalAllergensById = TravelCatalogs.regionalGourmets.associate { it.id to it.allergens }
        val regionalHtml = CatalogTranslationsC.localizedRegionalGourmets(state.language).joinToString("") { g ->
            val canonicalAllergens = canonicalAllergensById[g.id] ?: g.allergens
            val allergensCsv = esc(canonicalAllergens.joinToString(","))
            val localizedAllergens = canonicalAllergens.joinToString(", ") { s.localizeAllergen(it) }
            """
            <div class="sub-card gourmet-card searchable" data-allergens="$allergensCsv" data-search="${esc("${g.name} ${g.region} ${g.stationOrSpot}".lowercase())}">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span class="time-pill">${esc(g.region)} / ${esc(g.category)}</span>
                    <span class="badge-count">¥${"%,d".format(g.priceYen)}</span>
                </div>
                <div class="row-title">${esc(g.name)}</div>
                <div class="meta">${svgIcon("pin", 13)} ${esc(g.stationOrSpot)} | ${esc(s.food.gourmetKidsSafe)} (${g.kidFriendlyStars}/5)</div>
                <div class="chips" style="margin-top:0;">
                    <span class="chip">${esc(s.extra.foodShelfLifeDaysFmt.format(g.shelfLifeDays))}</span>
                    <span class="chip">${esc(s.extra.foodAllergenFmt.format(localizedAllergens))}</span>
                </div>
                <div class="row-note">${esc(g.description)}</div>
                <button type="button" class="primary-btn" style="margin-top:auto;" onclick="apiAction('/api/add-regional-gourmet?id=${esc(g.id)}', '')">${svgIcon("plus", 14)} ${esc(s.food.addToMealBtn)}</button>
            </div>
            """.trimIndent()
        }

        val checklistDone = state.checklist.count { it.isChecked }
        val checklistPct = if (state.checklist.isEmpty()) 0 else (checklistDone * 100 / state.checklist.size)
        val checklistHtml = state.checklist.joinToString("") { item ->
            val mark = if (item.isChecked) svgIcon("check", 18, "#10b981") else svgIcon("box", 18, "#64748b")
            val cls = if (item.isChecked) "row-title done" else "row-title"
            val searchText = esc(item.name.lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <a class="toggle-btn ajax-action" href="/api/toggle-checklist?id=${item.id}">$mark</a>
                <div class="row-body"><div class="$cls">${esc(item.name)}</div></div>
                <a class="del-btn ajax-action" href="/api/delete-checklist?id=${item.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.itinerary.emptyPackingSub)}</p>""" }

        return """
        <div id="tab-food" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="meals_sub" onclick="switchSubTab('food','meals_sub',this)">${svgIcon("food", 14)} ${esc(s.extra.foodSubMeals)}</button>
                <button type="button" class="subtab-btn" data-sub="ekiben_sub" onclick="switchSubTab('food','ekiben_sub',this)">${svgIcon("gift", 14)} ${esc(s.extra.foodSubGourmet)}</button>
                <button type="button" class="subtab-btn" data-sub="packing_sub" onclick="switchSubTab('food','packing_sub',this)">${svgIcon("backpack", 14)} ${esc(s.extra.foodSubPacking)}</button>
            </div>

            <div id="sub-meals_sub" class="subtab-panel active">
                <section id="sec-food" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("food", 32)} ${esc(s.food.mealPlanTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.format(state.foodPlans.size))}</span>
                    </div>
                    $foodHtml
                    <form class="add-form ajax-form" action="/api/add-food" method="post">
                        <input name="day" type="number" min="1" value="1" style="max-width:72px" />
                        <select name="mealType" class="select-input">
                            <option value="朝食">${esc(s.food.mealBreakfast)}</option>
                            <option value="昼食" selected>${esc(s.food.mealLunch)}</option>
                            <option value="おやつ">${esc(s.food.mealSnack)}</option>
                            <option value="夕食">${esc(s.food.mealDinner)}</option>
                        </select>
                        <input name="restaurant" placeholder="${esc(w.foodNameHint)}" required />
                        <input name="note" placeholder="${esc(w.foodNoteHint)}" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>

            <div id="sub-ekiben_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("sweet", 32)} ${esc(s.food.localGourmetTitle)}</h2>
                    </div>
                    <div class="chips" style="margin-bottom:12px;">
                        <span class="meta">${esc(w.allergenExcludedLabel)}</span>
                        $allergenChips
                    </div>
                    <div class="cards-grid">$regionalHtml</div>
                </section>
            </div>

            <div id="sub-packing_sub" class="subtab-panel">
                <section id="sec-checklist" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("backpack", 32)} ${esc(s.itinerary.packingTitle)}</h2>
                        <span class="badge-count">${esc(s.itinerary.packingCompletedFmt.format(checklistDone, state.checklist.size))} (${checklistPct}%)</span>
                    </div>
                    ${waveProgressBar(checklistPct, 12)}
                    <div class="chips" style="margin-bottom:10px;">
                        <span class="meta">${esc(w.packingOneTap)}</span>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('基本セット'), '')">${esc(s.itinerary.presetBasic)}</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('乳幼児'), '')">${esc(s.itinerary.presetInfant)}</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('温泉'), '')">${esc(s.itinerary.presetOnsen)}</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('花火・夏'), '')">${esc(s.itinerary.presetSummer)}</button>
                    </div>
                    $checklistHtml
                    <form class="add-form ajax-form" action="/api/add-checklist" method="post">
                        <input name="name" placeholder="${esc(s.itinerary.packingNameHint)}" required />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    private fun defaultPassportsForLanguage(state: ShioriWebRenderState): List<ChildHealthPassport> {
        val eff = AppLanguage.resolveEffective(state.language)
        if (eff == AppLanguage.JA) return TravelCatalogs.defaultPassports
        val none = state.web.defaultPassportNone
        return listOf(
            ChildHealthPassport(
                memberName = "Yuto",
                ageLabel = state.strings.extra.careAgeYearsFmt.format(6),
                weightKg = 21.0f,
                normalTempC = 36.6f,
                latestTempC = 36.5f,
                regularMedications = none,
                allergiesNote = none,
                motionSicknessProne = true
            ),
            ChildHealthPassport(
                memberName = "Himari",
                ageLabel = state.strings.extra.careAgeYearsFmt.format(3),
                weightKg = 14.2f,
                normalTempC = 36.7f,
                latestTempC = 36.7f,
                regularMedications = none,
                allergiesNote = "${state.strings.localizeAllergen("そば")}, ${state.strings.localizeAllergen("落花生")}",
                motionSicknessProne = false
            )
        )
    }

    fun buildCareTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val localizedDefaultSpots = CatalogTranslationsC.localizedRendezvousSpots(
            TravelCatalogs.defaultCrowdRendezvousSpots,
            state.language
        )
        val allSpots = state.prefsState.customRendezvousSpots + localizedDefaultSpots
        val spotsJson = buildString {
            append("[")
            allSpots.forEachIndexed { i, sp ->
                if (i > 0) append(",")
                append("""{"id":"${esc(sp.id)}","name":"${esc(sp.name)}","cat":"${esc(s.localizeCrowdSpotCategory(sp.category))}","lat":${sp.latitude},"lon":${sp.longitude},"note":"${esc(sp.note)}"}""")
            }
            append("]")
        }
        val spotsListHtml = allSpots.joinToString("") { sp ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(s.localizeCrowdSpotCategory(sp.category))}</span>
                <div class="row-body">
                    <div class="row-title">${svgIcon("pin", 14)} ${esc(sp.name)}</div>
                    <div class="row-note">${esc(sp.note)} (${"%.4f".format(sp.latitude)}, ${"%.4f".format(sp.longitude)})</div>
                </div>
            </div>
            """.trimIndent()
        }

        val hydMl = state.prefsState.hydrationMl
        val hydTarget = state.prefsState.hydrationTargetMl.coerceAtLeast(500)
        val hydPct = (hydMl * 100 / hydTarget).coerceIn(0, 100)

        val effectiveBathTypes = state.bathTypes.ifEmpty { listOf("内湯", "露天") }
        val bathTagsHtml = effectiveBathTypes.joinToString("") { bt ->
            val enc = URLEncoder.encode(bt, "UTF-8")
            val delLink = if (effectiveBathTypes.size > 1) {
                """ <a class="del-btn ajax-action" style="padding:2px 6px;" href="/api/delete-bath-type?name=$enc">${esc(w.deleteShort)}</a>"""
            } else ""
            """<span class="chip">${svgIcon("onsen", 13)} ${esc(s.localizeBathType(bt))}$delLink</span>"""
        }

        val onsenHtml = if (state.members.isEmpty()) {
            """<p class="empty">${esc(w.onsenNoMembers)}</p>"""
        } else {
            state.members.joinToString("") { member ->
                val op = state.onsenPlans.find { it.memberCode == member.code }
                val counts = op?.parsedBathCounts(effectiveBathTypes) ?: emptyMap()
                val total = counts.values.sum()
                val pills = effectiveBathTypes.joinToString("") { bathType ->
                    val cnt = counts[bathType] ?: 0
                    val encType = URLEncoder.encode(bathType, "UTF-8")
                    val encCode = URLEncoder.encode(member.code, "UTF-8")
                    """
                    <div class="bath-pill">
                        <span>${esc(s.localizeBathType(bathType))}: <strong>${esc(w.onsenTimesFmt.format(cnt))}</strong></span>
                        <a class="step-btn ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=-1">-1</a>
                        <a class="step-btn step-plus ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=1">+1</a>
                    </div>
                    """.trimIndent()
                }
                """
                <div class="glass-row" style="flex-direction:column;align-items:stretch;">
                    <div style="display:flex;justify-content:space-between;align-items:center;">
                        <div class="row-title">${svgIcon(member.avatar, 15)} ${esc(member.name)}</div>
                        <span class="badge-count">${esc(w.onsenTotalFmt.format(total))}</span>
                    </div>
                    <div class="bath-grid">$pills</div>
                </div>
                """.trimIndent()
            }
        }

        val passports = state.prefsState.childPassports.ifEmpty { defaultPassportsForLanguage(state) }
        val passportsHtml = passports.joinToString("") { p ->
            val encName = URLEncoder.encode(p.memberName, "UTF-8")
            val isFever = p.latestTempC >= 37.5f
            val tempColor = if (isFever) "#ef4444" else "#10b981"
            val meds = if (p.regularMedications == "なし") w.defaultPassportNone else p.regularMedications
            val allergies = if (p.allergiesNote == "なし") w.defaultPassportNone else p.allergiesNote
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div class="row-title">${svgIcon("heart", 16, tempColor)} ${esc(p.memberName)} (${esc(p.ageLabel)} / ${p.weightKg}kg)</div>
                    <span class="badge-count" style="color:$tempColor;">${"%.1f".format(p.latestTempC)}℃</span>
                </div>
                <div class="meta">${esc(s.extra.careTempFmt.format(p.normalTempC))} | ${esc(s.extra.careMedsAllergyFmt.format(meds, allergies))}</div>
                <div style="display:flex;gap:8px;align-items:center;">
                    <a class="step-btn ajax-action" href="/api/update-passport-temp?name=$encName&delta=-0.2">-0.2℃</a>
                    <a class="step-btn step-plus ajax-action" href="/api/update-passport-temp?name=$encName&delta=0.2">+0.2℃</a>
                    ${if (p.motionSicknessProne) """<span class="chip">${esc(w.passportMotionPill)}</span>""" else ""}
                </div>
            </div>
            """.trimIndent()
        }

        val triageHtml = CatalogTranslationsC.localizedTriageGuides(state.language).joinToString("") { g ->
            val cls = when (g.urgencyCode) {
                2 -> "sub-card urgent-red"
                1 -> "sub-card urgent-amber"
                else -> "sub-card urgent-green"
            }
            val checks = g.checkPoints.joinToString("") { "<li>${esc(it)}</li>" }
            val acts = g.immediateActions.joinToString("") { "<li>${esc(it)}</li>" }
            """
            <div class="$cls">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${svgIcon("shield", 16)} ${esc(g.symptomTitle)}</div>
                    <span class="badge-count">${esc(g.urgencyLevel)}</span>
                </div>
                <div class="row-note"><strong>${esc(s.extra.careTriageCheckHeading)}</strong><ul style="margin:4px 0;padding-left:18px;">$checks</ul></div>
                <div class="row-note"><strong>${esc(s.extra.careTriageActionHeading)}</strong><ul style="margin:4px 0;padding-left:18px;">$acts</ul></div>
            </div>
            """.trimIndent()
        }

        val membersListHtml = state.members.joinToString("") { m ->
            val encCode = URLEncoder.encode(m.code, "UTF-8")
            """
            <div class="glass-row">
                <div class="row-body"><div class="row-title">${svgIcon(m.avatar, 16)} ${esc(m.name)} (${esc(s.localizeRole(m.role))})</div></div>
                <a class="del-btn ajax-action" href="/api/delete-member?code=$encCode">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.careEmptyMembers)}</p>""" }

        return """
        <div id="tab-care" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="crowd_sub" onclick="switchSubTab('care','crowd_sub',this)">${svgIcon("shield", 14)} ${esc(s.extra.careCrowdModeBtn)}</button>
                <button type="button" class="subtab-btn" data-sub="hydration_sub" onclick="switchSubTab('care','hydration_sub',this)">${svgIcon("water", 14)} ${esc(s.care.hydrationCardTitle)}</button>
                <button type="button" class="subtab-btn" data-sub="onsen_sub" onclick="switchSubTab('care','onsen_sub',this)">${svgIcon("onsen", 14)} ${esc(s.care.subTabOnsen)}</button>
                <button type="button" class="subtab-btn" data-sub="passport_sub" onclick="switchSubTab('care','passport_sub',this)">${svgIcon("heart", 14)} ${esc(s.care.allergyPassportTitle)}</button>
            </div>

            <div id="sub-crowd_sub" class="subtab-panel active">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("compass", 32)} ${esc(s.toolsGames.crowdTitle)}</h2>
                        <button type="button" class="chip-btn" onclick="startCrowdRadar()">${esc(s.toolsGames.crowdLiveGpsBtn)}</button>
                    </div>
                    <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
                        <button type="button" id="sosWhistleBtn" class="danger-btn" onclick="toggleSosWhistle()">${svgIcon("bell", 15)} ${esc(s.care.whistleBtn)}</button>
                        <button type="button" id="sosStrobeBtn" class="chip-btn" onclick="toggleSosStrobe()">${svgIcon("sun", 15)} ${esc(s.care.flashOn)}</button>
                    </div>
                    <div class="canvas-box" style="max-width:340px;margin:0 auto 12px auto;">
                        <canvas id="crowdRadarCanvas" class="interactive-canvas" width="320" height="320" data-spots='${spotsJson}'></canvas>
                    </div>
                    <div id="crowdRadarStatus" class="meta" style="text-align:center;margin-bottom:10px;">${esc(w.crowdRadarInit)}</div>
                    $spotsListHtml
                    <form class="add-form ajax-form" action="/api/add-rendezvous-spot" method="post">
                        <input name="name" placeholder="${esc(w.crowdSpotNameHint)}" required />
                        <input name="note" placeholder="${esc(w.crowdSpotNoteHint)}" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>

            <div id="sub-hydration_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("water", 32)} ${esc(s.care.hydrationCardTitle)}</h2>
                        <span class="badge-count">${esc(w.hydUnitFmt.format(hydMl, hydTarget, hydPct))}</span>
                    </div>
                    ${waveProgressBar(hydPct, 16)}
                    <div class="chips" style="margin-top:12px;">
                        <button type="button" class="primary-btn" onclick="apiAction('/api/hydration-add?delta=200', '')">${esc(w.hydCup)}</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=350', '')">${esc(w.hydCan)}</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=500', '')">${esc(w.hydBottle)}</button>
                        <button type="button" class="danger-btn" onclick="apiAction('/api/hydration-reset', '')">${esc(s.extra.careResetBtn)}</button>
                    </div>
                </section>
            </div>

            <div id="sub-onsen_sub" class="subtab-panel">
                <section id="sec-onsen" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("onsen", 32)} ${esc(s.care.onsenTitle)}</h2>
                        <span class="badge-count">${esc(w.onsenTypesCountFmt.format(effectiveBathTypes.size))}</span>
                    </div>
                    <div class="settlement-box" style="margin-bottom:12px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                            <div><strong>${svgIcon("clock", 15)} ${esc(w.onsenTimerLabel)}</strong> <span id="onsenTimerDisplay" style="font-size:1.25rem;font-weight:800;color:var(--accent);">15:00</span></div>
                            <div style="display:flex;gap:6px;">
                                <button type="button" class="primary-btn" onclick="startOnsenTimer()">${esc(s.extra.careTimer15StartBtn)}</button>
                                <button type="button" class="chip-btn" onclick="resetOnsenTimer()">${esc(s.extra.careTimer15ResetBtn)}</button>
                            </div>
                        </div>
                    </div>
                    <div class="chips" style="margin-bottom:10px;">$bathTagsHtml</div>
                    <form class="add-form ajax-form" action="/api/add-bath-type" method="post" style="margin-bottom:14px;">
                        <input name="name" placeholder="${esc(w.onsenBathHint)}" required />
                        <button type="submit">${esc(w.onsenAddBathBtn)}</button>
                    </form>
                    $onsenHtml
                </section>
            </div>

            <div id="sub-passport_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("heart", 32)} ${esc(s.care.allergyPassportTitle)}</h2>
                            <div style="display:flex;gap:6px;">
                                <a class="chip-btn" href="tel:%238000">${esc(s.extra.careNurse8000Btn)}</a>
                                <a class="danger-btn" href="tel:119">${esc(s.extra.careCall119Btn)}</a>
                            </div>
                        </div>
                        <div class="cards-grid">$passportsHtml</div>
                        <form class="add-form ajax-form" action="/api/add-passport" method="post">
                            <input name="name" placeholder="${esc(w.passportNameHint)}" required />
                            <input name="age" placeholder="${esc(w.passportAgeHint)}" style="max-width:95px" />
                            <input name="weight" type="number" step="0.5" placeholder="${esc(w.passportWeightHint)}" style="max-width:95px" />
                            <input name="normalTemp" type="number" step="0.1" value="36.6" placeholder="${esc(w.passportTempHint)}" style="max-width:85px" />
                            <input name="meds" placeholder="${esc(w.passportMedsHint)}" />
                            <input name="allergies" placeholder="${esc(w.passportAllergyHint)}" />
                            <button type="submit">${esc(w.addShort)}</button>
                        </form>
                    </section>

                    <section class="glass-card bento-full">
                        <div class="sec-head"><h2>${medallionIcon("shield", 32)} ${esc(s.care.triageTitle)}</h2></div>
                        <div class="cards-grid">$triageHtml</div>
                    </section>

                    <section id="sec-members" class="glass-card bento-full">
                        <div class="sec-head"><h2>${medallionIcon("family", 32)} ${esc(s.care.addMemberTitle)}</h2></div>
                        $membersListHtml
                        <form class="add-form ajax-form" action="/api/add-member" method="post">
                            <input name="name" placeholder="${esc(w.memberNameHint)}" required />
                            <select name="role" class="select-input">
                                <option value="パパ">${esc(s.care.roleDad)}</option>
                                <option value="ママ">${esc(s.care.roleMom)}</option>
                                <option value="子ども">${esc(s.care.roleChild)}</option>
                                <option value="祖父母">${esc(s.care.roleGrandparent)}</option>
                                <option value="同行家族">${esc(s.care.roleFriend)}</option>
                            </select>
                            <button type="submit">${esc(w.memberAddBtn)}</button>
                        </form>
                    </section>
                </div>
            </div>
        </div>
        """.trimIndent()
    }

    private inline fun <T> Iterable<T>.joinToStringIndexed(transform: (Int, T) -> String): String {
        val sb = StringBuilder()
        var idx = 0
        for (item in this) {
            sb.append(transform(idx++, item))
        }
        return sb.toString()
    }
}
