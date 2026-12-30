package com.example.service.web

import com.example.domain.TripDay
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeWishCategory
import com.example.core.platform.fmt
import com.example.core.platform.platformDaysBetweenIsoDate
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
import com.example.core.i18n.SaidText
import com.example.service.web.ShioriWebUiHelpers.stickerWord
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon
import com.example.service.web.ShioriWebUiHelpers.waveProgressBar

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

        val daysUntil = platformDaysBetweenIsoDate(state.plan.startDateString)
        val ongoingDay = TripDay.current(state.plan, state.timeline)
        val islandDaysPill = when {
            !state.hasRealPlan -> ""
            daysUntil == null -> """<span class="island-days-pill">${esc(w.daysAdjusting)}</span>"""
            daysUntil > 0L -> """<span class="island-days-pill">${esc(w.daysUntilFmt.fmt(daysUntil))}</span>"""
            daysUntil == 0L -> """<span class="island-days-pill">${esc(w.todayShort)}</span>"""
            ongoingDay != null -> """<span class="island-days-pill">${esc(TripDay.dayLabel(ongoingDay, state.strings))}</span>"""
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
            """<span class="health-grade-pill in-bar" title="${esc(w.heroScoreTitle)}">${svgIcon("check_shield", 11, "#ffffff")} ${esc(SaidText.say("準備 ${health.readinessScore}%", state.language))}</span>"""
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
                    <button type="button" class="island-icon-act wide-only" onclick="openShioriStudio(false)" title="${esc(s.extra.homeShioriStudioTitle)}" aria-label="${esc(s.extra.homeShioriStudioTitle)}">${svgIcon("printer", 17)}</button>
                    <button type="button" class="island-icon-act wide-only" onclick="switchTab('care')" title="${esc(s.toolsGames.crowdTitle)}" aria-label="${esc(s.toolsGames.crowdTitle)}">${svgIcon("shield", 17)}</button>
                    <button type="button" class="island-icon-act wide-only" onclick="openModal('modalFeatureCatalog')" title="${esc(s.modals.catalogTitle)}" aria-label="${esc(s.modals.catalogTitle)}">${svgIcon("apps", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openModal('modalThemeSettings')" title="${esc(w.modalSettingsTitle)}" aria-label="${esc(w.modalSettingsTitle)}">${svgIcon("settings", 17)}</button>
                </div>
            </div>

            <div class="topbar-row phone-later" style="gap:8px;">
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
                            <span class="meta" style="white-space:nowrap;">${svgIcon("water", 13)} ${esc(s.hydrationLabelTemplate.fmt(hydMl, hydTarget))}</span>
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
        val daysUntil = platformDaysBetweenIsoDate(plan.startDateString)
        val ongoingDay = TripDay.current(plan, state.timeline)
        val countdownBadge = when {
            !state.hasRealPlan -> "${svgIcon("sparkles", 14)} ${esc(w.createFirstTrip)}"
            daysUntil == null -> "${svgIcon("calendar", 14)} ${esc(w.daysAdjusting)}"
            daysUntil > 0L -> "${svgIcon("clock", 14)} ${esc(w.daysUntilFmt.fmt(daysUntil))}"
            daysUntil == 0L -> "${svgIcon("sparkles", 14)} ${esc(s.departingToday)}"
            ongoingDay != null -> "${svgIcon("sparkles", 14)} ${esc(TripDay.dayLabel(ongoingDay, s))}"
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
            """<span class="chip">${svgIcon(st.substringBefore(' '), 14)} ${esc(stickerWord(st))}</span>"""
        }

        val checklistDone = state.checklist.count { it.isChecked }
        val checklistPct = if (state.checklist.isEmpty()) 0 else (checklistDone * 100 / state.checklist.size)
        val totalBudget = state.budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L

        val blueprints = CatalogTranslationsB.localizedTripBlueprints(state.language)
        val blueprintsHtml = blueprints.joinToString("") { bp ->
            val estCost = w.estCostFmt.fmt(bp.estimatedTransportYen + bp.estimatedAccomYen + bp.estimatedFoodYen)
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
                            <span class="chip">${svgIcon("calendar", 13)} ${esc(w.plannedCountFmt.fmt(state.timeline.size))}</span>
                            <span class="chip">${svgIcon("wallet", 13)} ${esc(w.budgetChipFmt.fmt(totalBudget))}</span>
                        </div>
                        ${if (plan.memo.isNotBlank()) """<p class="meta" style="margin:8px 0 0 0;">${svgIcon("sticky", 14)} ${esc(plan.memo)}</p>""" else ""}
                        <div class="chips">$stickerBadges</div>
                        $planChips
                        <div class="tools-row" style="display:flex;flex-wrap:wrap;gap:8px;margin-top:12px;">
                            <button type="button" class="primary-btn" onclick="openModal('modalCreatePlan')">${svgIcon("plus", 14)} ${esc(s.extra.homeNewPlanBtn)}</button>
                            <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.extra.homeShioriPrintBtn)}</button>
                            <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.aiCodedShiori)}</button>
                            ${if (state.hasRealPlan) """<button type="button" class="chip-btn" onclick="openModal('modalEditPlan')">${svgIcon("edit", 14)} ${esc(SaidText.say("旅行を直す", state.language))}</button>""" else ""}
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
                        <span class="badge-count">${esc(s.extra.homeShioriSavedFmt.fmt(state.prefsState.savedShioriEditions.size))}</span>
                    </div>
                    <div class="meta" style="margin-bottom:10px;">${esc(SaidText.say("6つのデザインから選んで印刷できます。AIに作ってもらうこともできます", state.language))}</div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.extra.homeShioriPrintBtn)}</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.extra.homeShioriAiCodeBtn)}</button>
                        <a class="chip-btn" href="/api/shiori-booklet?download=1" download>${svgIcon("download", 14)} ${esc(s.extra.webDownloadHtmlBtn)}</a>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("check_shield", 32)} ${esc(s.uiKit.diagTitle)}</h2>
                        <span class="health-grade-pill">${esc(SaidText.say("準備 ${healthReport.readinessScore}%", state.language))}</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:14px;">
                        ${circularWaveRing(healthReport.readinessScore, 60)}
                        <div style="flex:1;min-width:0;">
                            <div style="font-weight:800;font-size:0.95rem;">${esc(healthReport.readinessSummary)}</div>
                            <div class="chips" style="margin-top:6px;">
                                <span class="chip">${svgIcon("calendar", 13)} ${healthReport.daysCovered} / ${esc(w.plannedCountFmt.fmt(healthReport.timelineCount))}</span>
                                <span class="chip">${svgIcon("backpack", 13)} ${esc(s.uiKit.diagPackingLabel)} ${healthReport.packingPercent}%</span>
                                <span class="chip">${svgIcon("users", 13)} ${esc(s.extra.careMemberCountFmt.fmt(healthReport.memberCount))}</span>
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
                            <div style="font-weight:800;font-size:0.96rem;">${esc(s.itinerary.packingCompletedFmt.fmt(checklistDone, state.checklist.size))}</div>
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
                        <h2>${medallionIcon("currency", 32)} ${esc(s.food.currencyTitle)}</h2>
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
                        <h2>${medallionIcon("map", 32)} ${esc(s.toolsGames.mapOsmTitle)}</h2>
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
                        <span class="badge-count">${esc(w.blueprintsCountFmt.fmt(blueprints.size))}</span>
                    </div>
                    <div class="blueprint-grid">$blueprintsHtml</div>
                </section>

                <section id="sec-wish" class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("pin", 32)} ${esc(s.home.wishTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.fmt(state.wishPlaces.size))}</span>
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

    fun buildItineraryTab(state: ShioriWebRenderState): String =
        ShioriWebSectionsTrips.buildItineraryTab(state)

    fun buildFoodTab(state: ShioriWebRenderState): String =
        ShioriWebSectionsTrips.buildFoodTab(state)

    fun buildCareTab(state: ShioriWebRenderState): String =
        ShioriWebSectionsTrips.buildCareTab(state)
}
