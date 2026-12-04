package com.example.service

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.bcp47Locale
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
import com.example.service.web.ShioriWebCss
import com.example.service.web.ShioriWebI18n
import com.example.service.web.ShioriWebRenderState
import com.example.service.web.ShioriWebScripts
import com.example.service.web.ShioriWebSections
import com.example.service.web.ShioriWebTools
import com.example.service.web.ShioriWebUiHelpers.esc

object ShioriHtmlGenerator {

    fun generate(
        plan: TravelPlan,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        members: List<Member>,
        templateId: Int,
        customColor: String,
        customTitle: String,
        stickersList: List<String>,
        sectionOrderList: List<String>,
        webServerDataRevision: Int,
        stickyNotes: List<StickyNote> = emptyList(),
        budget: TravelBudget? = null,
        foodPlans: List<FoodPlan> = emptyList(),
        roomAllocations: List<RoomAllocation> = emptyList(),
        wishPlaces: List<WishPlace> = emptyList(),
        chatMessages: List<GroupChatMessage> = emptyList(),
        expenses: List<ExpenseRecord> = emptyList(),
        settlementSummary: SettlementSummary = SettlementSummary(),
        familyGroupCode: String = "",
        allPlans: List<TravelPlan> = listOf(plan),
        onsenPlans: List<OnsenPlan> = emptyList(),
        bathTypes: List<String> = listOf("内湯", "露天"),
        prefsState: AppPreferencesState = AppPreferencesState(),
        accounts: List<UserAccount> = emptyList(),
        invites: List<GroupShareInvite> = emptyList(),
        stamps: List<TravelStamp> = emptyList(),
        photos: List<TravelPhoto> = emptyList(),
        taxiBookings: List<TaxiBooking> = emptyList(),
        agentMemories: List<AiAgentMemory> = emptyList(),
        aiModels: List<String> = GeminiService.RECOMMENDED_MODELS.map { it.id },
        hasGeminiKey: Boolean = GeminiService.hasValidApiKey(),
        canUndoTimeline: Boolean = false,
        canRedoTimeline: Boolean = false,
        hasRealPlan: Boolean = true,
        lastRevisionClientId: String = "init",
        languageOverride: AppLanguage? = null
    ): String {
        val language = languageOverride ?: AppLanguage.fromCode(prefsState.appLanguageCode)
        val strings = AppLocalization.stringsFor(language)
        val web = ShioriWebI18n.forLanguage(language)
        val htmlLangTag = strings.bcp47Locale().toLanguageTag()

        val state = ShioriWebRenderState(
            plan = plan,
            timeline = timeline,
            checklist = checklist,
            members = members,
            templateId = templateId,
            customColor = customColor,
            customTitle = customTitle,
            stickersList = stickersList,
            sectionOrderList = sectionOrderList,
            webServerDataRevision = webServerDataRevision,
            stickyNotes = stickyNotes,
            budget = budget,
            foodPlans = foodPlans,
            roomAllocations = roomAllocations,
            wishPlaces = wishPlaces,
            chatMessages = chatMessages,
            expenses = expenses,
            settlementSummary = settlementSummary,
            familyGroupCode = familyGroupCode,
            allPlans = allPlans,
            onsenPlans = onsenPlans,
            bathTypes = bathTypes,
            prefsState = prefsState,
            accounts = accounts,
            invites = invites,
            stamps = stamps,
            photos = photos,
            taxiBookings = taxiBookings,
            agentMemories = agentMemories,
            aiModels = aiModels,
            hasGeminiKey = hasGeminiKey,
            canUndoTimeline = canUndoTimeline,
            canRedoTimeline = canRedoTimeline,
            hasRealPlan = hasRealPlan,
            lastRevisionClientId = lastRevisionClientId,
            language = language,
            strings = strings,
            web = web
        )

        val htmlClass = buildList {
            if (prefsState.isDarkMode) add("dark")
            if (prefsState.isDarkMode && prefsState.oledBlack) add("oled")
        }.joinToString(" ")
        val classAttr = if (htmlClass.isNotBlank()) """ class="$htmlClass"""" else ""

        val css = ShioriWebCss.buildCss(prefsState, templateId, customColor)
        val topBar = ShioriWebSections.buildTopBar(state)
        val navRail = ShioriWebSections.buildNavRail(strings, web)
        val bottomDock = ShioriWebSections.buildBottomDock(strings, web)

        val homeTab = ShioriWebSections.buildHomeTab(state)
        val itineraryTab = ShioriWebSections.buildItineraryTab(state)
        val foodTab = ShioriWebSections.buildFoodTab(state)
        val careTab = ShioriWebSections.buildCareTab(state)
        val walletTab = ShioriWebTools.buildWalletTab(state)
        val collabTab = ShioriWebTools.buildCollabTab(state)
        val aiTab = ShioriWebTools.buildAiTab(state)
        val toolsTab = ShioriWebTools.buildToolsTab(state)
        val modals = ShioriWebTools.buildModals(state)
        val script = ShioriWebScripts.buildScript(webServerDataRevision, lastRevisionClientId, language, strings, web)

        return """
        <!DOCTYPE html>
        <html lang="${esc(htmlLangTag)}"$classAttr>
        <head>
            <meta charset="UTF-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0" />
            <title>${esc(customTitle)}</title>
            <style>
        $css
            </style>
        </head>
        <body>
            <div class="aurora-orbs" aria-hidden="true">
                <div class="orb orb-1"></div>
                <div class="orb orb-2"></div>
                <div class="orb orb-3"></div>
            </div>
            <div id="shioriRoot" data-rev="$webServerDataRevision">
                $topBar
                <div class="app-shell">
                    $navRail
                    <main class="main-content">
                        $homeTab
                        $itineraryTab
                        $foodTab
                        $careTab
                        $walletTab
                        $collabTab
                        $aiTab
                        $toolsTab
                    </main>
                </div>
                $bottomDock
                $modals
            </div>
            <div id="toast" role="status" aria-live="polite"></div>
            <script>
        $script
            </script>
        </body>
        </html>
        """.trimIndent()
    }
}
