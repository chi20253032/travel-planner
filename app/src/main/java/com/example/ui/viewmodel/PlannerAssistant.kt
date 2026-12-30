package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.data.models.AiAgentMemory
import com.example.data.prefs.UiStyle
import com.example.domain.TripAnalyticsEngine
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AiHistoryTurn
import com.example.service.GeminiService
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.AiChatBubble
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/** The assistant, plan scripts and booklets written by it. */
abstract class PlannerAssistant(application: Application) : PlannerTrips(application) {
    protected val _aiMessages = MutableStateFlow(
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
    override val isGeneratingAiShiori: StateFlow<Boolean> = _isGeneratingAiShiori.asStateFlow()
    override val aiMessages: StateFlow<List<AiChatBubble>> = _aiMessages.asStateFlow()
    override val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()
    override val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()
    override val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()
    override val pendingAiProposals: StateFlow<List<AiActionProposal>> = _pendingAiProposals.asStateFlow()
    override fun setPendingProposals(change: (List<AiActionProposal>) -> List<AiActionProposal>) = _pendingAiProposals.update(change)

    private var lastPlanScriptUndoSnapshot: com.example.service.PlanScriptSnapshot? = null
    private val _canUndoPlanScript = MutableStateFlow(false)
    override val canUndoPlanScript: StateFlow<Boolean> = _canUndoPlanScript.asStateFlow()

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
            savePlanScript(report.resultSnapshot, source)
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
        savePlanScript(undoSnap, current)
        return true
    }

    private fun savePlanScript(target: com.example.service.PlanScriptSnapshot, previous: com.example.service.PlanScriptSnapshot) {
        val travelId = target.plan?.id ?: previous.plan?.id ?: return
        markPlanDirty(travelId)
        viewModelScope.launch(Dispatchers.IO) {
            editMutex.withLock { db.withTransaction { persistPlanScriptSnapshot(target, previous) } }
            ShioriSyncBridge.notifyAppRevision()
            refreshLiveNotificationIfActive()
            scheduleCloudSync(travelId)
        }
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
            dao.deleteTimelineForTravel(travelId)
            TripAnalyticsEngine.repairLegacyTimelineSortOrders(target.timeline).forEach { item ->
                dao.insertTimelineItem(item.copy(id = if (item.id < 0) 0 else item.id, travelId = travelId))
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
                val spentTotal = com.example.domain.Settlement.costs(state.expenses).sumOf { it.amount }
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
}
