package com.example.service.web

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.V61Translations
import com.example.core.i18n.bcp47Locale
import com.example.core.i18n.localizeAllergen
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.data.dao.TravelDao
import com.example.domain.TripAnalyticsEngine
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
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.SavedShioriEdition
import com.example.data.repository.TravelRepository
import com.example.data.sync.DataDeduplicationManager
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.service.AiActionProposal
import com.example.service.CloudShareCodeManager
import com.example.service.DeviceTelemetryAndAstronomyEngine
import com.example.service.GeminiService
import com.example.service.LocationService
import com.example.service.OfficialTravelApisService
import com.example.service.ShioriPortableBundle
import com.example.service.ShioriServerService
import com.example.service.TaxiDispatchService
import com.example.service.WeatherService
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class WebApiResponse(
    val statusCode: Int = 200,
    val contentType: String = "application/json; charset=utf-8",
    val body: ByteArray,
    val isRedirect: Boolean = false,
    val redirectLocation: String = "/",
    val extraHeaders: Map<String, String> = mapOf("Cache-Control" to "no-store")
)

private class ApiRequestCtx(
    val context: Context,
    val dao: TravelDao,
    val settings: AppSettingsDataStore,
    val sharedPrefs: SharedPreferences,
    val repo: TravelRepository,
    val language: AppLanguage,
    val strings: AppStrings,
    val web: WebStrings,
    val actionPath: String,
    val params: Map<String, String>,
    val jsonBody: JSONObject?,
    val initialTravelId: Int,
    var mutatedPlanId: Int = initialTravelId,
    var eventType: ShioriSyncBridge.WebMutationEvent = ShioriSyncBridge.WebMutationEvent.TripChanged(initialTravelId),
    var resultMessage: String? = null
)

object ShioriWebApiHandler {

    suspend fun resolveActiveTravelId(
        dao: TravelDao,
        sharedPrefs: SharedPreferences,
        settings: AppSettingsDataStore
    ): Int {
        val all = dao.getAllTravelPlans().first()
        if (all.isEmpty()) return -1
        val savedId = if (sharedPrefs.contains("selected_travel_id")) {
            sharedPrefs.getInt("selected_travel_id", -1)
        } else {
            runCatching { settings.stateFlow.first().activeTravelId }.getOrDefault(-1)
        }
        return if (savedId > 0 && all.any { it.id == savedId }) savedId else all.first().id
    }

    suspend fun handle(
        context: Context,
        dao: TravelDao,
        settings: AppSettingsDataStore,
        sharedPrefs: SharedPreferences,
        rawPath: String,
        bodyBytes: ByteArray = ByteArray(0),
        contentTypeHeader: String = ""
    ): WebApiResponse {
        val qIdx = rawPath.indexOf('?')
        val actionPath = if (qIdx != -1) rawPath.substring(0, qIdx) else rawPath
        val params = linkedMapOf<String, String>()
        if (qIdx != -1 && qIdx < rawPath.length - 1) {
            parseUrlEncodedInto(rawPath.substring(qIdx + 1), params)
        }

        val bodyText = if (bodyBytes.isNotEmpty()) String(bodyBytes, Charsets.UTF_8) else ""
        var jsonBody: JSONObject? = null
        val trimmedBody = bodyText.trim()
        if (trimmedBody.startsWith("{")) {
            jsonBody = runCatching { JSONObject(trimmedBody) }.getOrNull()
            jsonBody?.let { jb ->
                val keys = jb.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (!jb.isNull(k)) {
                        val v = jb.opt(k)
                        if (v is String || v is Number || v is Boolean) {
                            params[k] = v.toString()
                        }
                    }
                }
            }
        } else if (trimmedBody.isNotEmpty() &&
            (contentTypeHeader.contains("form-urlencoded", ignoreCase = true) || trimmedBody.contains("="))
        ) {
            parseUrlEncodedInto(trimmedBody, params)
        }

        val travelId = resolveActiveTravelId(dao, sharedPrefs, settings)
        val clientId = params["clientId"]?.trim().takeIf { !it.isNullOrBlank() } ?: "web_client"
        val isAjax = params["ajax"] == "1" || jsonBody != null || actionPath in setOf(
            "/api/version", "/api/desktop-snapshot", "/api/live-weather", "/api/live-currency", "/api/live-pois",
            "/api/live-wiki", "/api/live-sky", "/api/taxi-quotes", "/api/ai-models",
            "/api/ai-chat", "/api/ai-apply-proposals", "/api/export-sharecode", "/api/import-sharecode",
            "/api/ai-generate-shiori", "/api/ai-refine-shiori", "/api/saved-shiori",
            "/api/save-shiori", "/api/delete-shiori", "/api/health-report", "/api/sort-timeline"
        )

        val prefsSnapshot = runCatching { settings.stateFlow.first() }.getOrElse {
            com.example.data.prefs.AppPreferencesState()
        }
        val language = AppLanguage.fromCode(prefsSnapshot.appLanguageCode)
        val strings = AppLocalization.stringsFor(language)
        val web = ShioriWebI18n.forLanguage(language)

        val req = ApiRequestCtx(
            context = context,
            dao = dao,
            settings = settings,
            sharedPrefs = sharedPrefs,
            repo = TravelRepository(dao),
            language = language,
            strings = strings,
            web = web,
            actionPath = actionPath,
            params = params,
            jsonBody = jsonBody,
            initialTravelId = travelId
        )

        handleReadAndExportEndpoints(req)?.let { return it }
        handleLiveApiEndpoints(req)?.let { return it }

        val handled = handlePlanAndTimeline(req) ||
            handleFoodChecklistWish(req) ||
            handleCareAndSafety(req) ||
            handleWalletAndMemories(req) ||
            handleCollabSettingsAndAi(req)

        if (actionPath == "/api/import-sharecode" && !handled) {
            handleImportShareCode(req)?.let { return it }
        } else if (!handled) {
            return jsonError("Unknown API endpoint: $actionPath", 404)
        }

        ShioriSyncBridge.notifyWebRevision(clientId)
        ShioriSyncBridge.emitEvent(req.eventType)

        return if (isAjax) {
            val resObj = JSONObject()
                .put("ok", true)
                .put("version", ShioriServerService.dataRevision.value)
                .put("clientId", ShioriSyncBridge.lastRevisionClientId.value)
                .put("activeTravelId", req.mutatedPlanId)
            req.resultMessage?.let { resObj.put("message", it) }
            jsonOk(resObj)
        } else {
            WebApiResponse(
                statusCode = 303,
                contentType = "text/plain; charset=utf-8",
                body = ByteArray(0),
                isRedirect = true,
                redirectLocation = "/"
            )
        }
    }

    private suspend fun handleReadAndExportEndpoints(req: ApiRequestCtx): WebApiResponse? {
        val dao = req.dao
        val travelId = req.initialTravelId
        return when (req.actionPath) {
            "/api/version" -> {
                val sinceRev = req.params["sinceRev"]?.toIntOrNull()
                val reqClient = req.params["clientId"]
                val delta = ShioriSyncBridge.checkDeltaSince(sinceRev, reqClient)
                jsonOk(
                    JSONObject()
                        .put("version", delta.currentVersion)
                        .put("clientId", delta.lastClientId)
                        .put("hasExternalUpdate", delta.hasExternalUpdate)
                        .put("updateOrigin", delta.updateOrigin)
                        .put("activeTravelId", travelId)
                )
            }
            "/api/desktop-snapshot" -> buildDesktopSnapshotResponse(req)
            "/api/export.json" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                if (plan == null) return jsonError(req.web.errPlanNotFound, 404)
                val bundle = buildPortableBundle(dao, plan)
                val json = CloudShareCodeManager.exportToJson(bundle)
                WebApiResponse(
                    statusCode = 200,
                    contentType = "application/json; charset=utf-8",
                    body = json.toByteArray(Charsets.UTF_8),
                    extraHeaders = mapOf(
                        "Cache-Control" to "no-store",
                        "Content-Disposition" to "attachment; filename=\"family_shiori_${travelId}.json\""
                    )
                )
            }
            "/api/export-multi.json" -> {
                val bundles = dao.getAllTravelPlans().first().map { buildPortableBundle(dao, it) }
                val json = CloudShareCodeManager.exportMultiToJson(bundles)
                WebApiResponse(
                    statusCode = 200,
                    contentType = "application/json; charset=utf-8",
                    body = json.toByteArray(Charsets.UTF_8),
                    extraHeaders = mapOf(
                        "Cache-Control" to "no-store",
                        "Content-Disposition" to "attachment; filename=\"family_shiori_all.json\""
                    )
                )
            }
            "/api/export-sharecode" -> {
                val allMode = req.params["all"] == "1"
                val plans = if (allMode) dao.getAllTravelPlans().first()
                else listOfNotNull(if (travelId > 0) dao.getTravelPlanById(travelId).first() else null)
                if (plans.isEmpty()) return jsonError(req.web.errNoPlansToShare)
                val bundles = plans.map { buildPortableBundle(dao, it) }
                val code = CloudShareCodeManager.encodeMultiToShareString(bundles)
                jsonOk(JSONObject().put("ok", true).put("code", code).put("planCount", plans.size))
            }
            "/api/export-calendar.ics" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                if (plan == null) return jsonError(req.web.errNoPlan, 404)
                val ics = buildIcsCalendar(plan, dao.getTimelineForTravel(travelId).first(), req.language)
                WebApiResponse(
                    statusCode = 200,
                    contentType = "text/calendar; charset=utf-8",
                    body = ics.toByteArray(Charsets.UTF_8),
                    extraHeaders = mapOf(
                        "Cache-Control" to "no-store",
                        "Content-Disposition" to "attachment; filename=\"shiori_${travelId}.ics\""
                    )
                )
            }
            "/api/shiori-booklet" -> {
                val snapshot = buildWebShioriSnapshot(dao, req.settings, req.sharedPrefs, travelId, req.strings)
                val template = ShioriBookletTemplate.fromId(req.params["template"])
                val paper = ShioriPaperSize.fromId(req.params["paper"])
                val inkSaver = req.params["inkSaver"] == "1" || req.params["inkSaver"] == "true"
                val accent = req.params["accent"]?.trim().takeIf { !it.isNullOrBlank() } ?: template.defaultAccentHex
                val title = req.params["title"]?.trim().orEmpty()
                val tagline = req.params["tagline"]?.trim().orEmpty()
                val options = ShioriPrintOptions(
                    template = template,
                    paperSize = paper,
                    accentColorHex = accent,
                    customCoverTitle = title,
                    customTagline = tagline,
                    inkSaverMonochrome = inkSaver
                )
                val html = ShioriHtmlSanitizer.sanitize(
                    ShioriPrintBookletEngine.generateHtml(snapshot, options, req.language),
                    fallbackTitle = title.ifBlank { snapshot.plan.title },
                    language = req.language
                )
                val extra = linkedMapOf("Cache-Control" to "no-store")
                if (req.params["download"] == "1") {
                    extra["Content-Disposition"] = "attachment; filename=\"travel_shiori_${travelId.coerceAtLeast(0)}.html\""
                }
                WebApiResponse(
                    statusCode = 200,
                    contentType = "text/html; charset=utf-8",
                    body = html.toByteArray(Charsets.UTF_8),
                    extraHeaders = extra
                )
            }
            "/api/saved-shiori" -> {
                val editions = req.settings.stateFlow.first().savedShioriEditions
                val arr = JSONArray()
                editions.forEach { ed ->
                    arr.put(
                        JSONObject()
                            .put("id", ed.id)
                            .put("planId", ed.planId)
                            .put("title", ed.title)
                            .put("mode", ed.mode)
                            .put("stylePrompt", ed.stylePrompt)
                            .put("htmlContent", ed.htmlContent)
                            .put("createdAt", ed.createdAt)
                            .put("updatedAt", ed.updatedAt)
                    )
                }
                jsonOk(JSONObject().put("ok", true).put("editions", arr))
            }
            "/api/health-report" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                val timeline = if (travelId > 0) dao.getTimelineForTravel(travelId).first() else emptyList()
                val checklist = if (travelId > 0) dao.getChecklistForTravel(travelId).first() else emptyList()
                val foodPlans = if (travelId > 0) dao.getFoodPlansForTravel(travelId).first() else emptyList()
                val budget = if (travelId > 0) dao.getBudgetForTravel(travelId).first() else null
                val expenses = if (travelId > 0) dao.getExpensesForTravel(travelId).first() else emptyList()
                val members = dao.getAllMembers().first()
                val savedShioriCount = runCatching { req.settings.stateFlow.first().savedShioriEditions.size }.getOrDefault(0)
                val report = TripAnalyticsEngine.analyze(
                    activePlan = plan,
                    timeline = timeline,
                    checklist = checklist,
                    foodPlans = foodPlans,
                    budget = budget,
                    expenses = expenses,
                    members = members,
                    savedShioriCount = savedShioriCount,
                    language = req.language
                )
                val alertsArr = JSONArray()
                report.alerts.forEach { a ->
                    alertsArr.put(
                        JSONObject()
                            .put("id", a.id)
                            .put("severity", a.severity.name)
                            .put("title", a.title)
                            .put("detail", a.detail)
                            .put("actionLabel", a.actionLabel)
                            .put("targetTabRoute", a.targetTabRoute)
                    )
                }
                jsonOk(
                    JSONObject()
                        .put("ok", true)
                        .put("score", report.readinessScore)
                        .put("grade", report.readinessGrade)
                        .put("summary", report.readinessSummary)
                        .put("overlapCount", report.overlapIssues.size)
                        .put("isSorted", report.isChronologicallySorted)
                        .put("packingPercent", report.packingPercent)
                        .put("isOverBudget", report.isOverBudget)
                        .put("alerts", alertsArr)
                )
            }
            else -> null
        }
    }

    private suspend fun handleLiveApiEndpoints(req: ApiRequestCtx): WebApiResponse? {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        val context = req.context
        return when (req.actionPath) {
            "/api/live-weather" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                val fallbackCity = if (AppLanguage.resolveEffective(req.language) == AppLanguage.JA) "東京" else "Tokyo"
                val homeName = params["home"]?.ifBlank { null } ?: plan?.homeLocation?.ifBlank { fallbackCity } ?: fallbackCity
                val destName = params["dest"]?.ifBlank { null } ?: plan?.destinations?.ifBlank { fallbackCity } ?: fallbackCity
                val homeRes = WeatherService.fetchWeatherForLocation(context, homeName, language = req.language).getOrNull()
                val destRes = WeatherService.fetchWeatherForLocation(context, destName, language = req.language).getOrNull()
                fun wJson(w: com.example.service.WeatherForecastData?): Any = if (w == null) JSONObject.NULL else JSONObject()
                    .put("locationName", w.locationName)
                    .put("tempC", w.temperatureCelsius)
                    .put("maxTempC", w.maxTempCelsius)
                    .put("minTempC", w.minTempCelsius)
                    .put("rainProb", w.precipitationProbPercent)
                    .put("description", w.description)
                    .put("emoji", w.emoji)
                    .put("isFromCache", w.isFromCache)
                jsonOk(JSONObject().put("ok", true).put("home", wJson(homeRes)).put("dest", wJson(destRes)))
            }
            "/api/live-currency" -> OfficialTravelApisService.fetchLiveCurrencyRates(req.language).fold(
                onSuccess = { r ->
                    jsonOk(
                        JSONObject().put("ok", true).put("base", r.base)
                            .put("usd", r.usdRate).put("eur", r.eurRate)
                            .put("krw", r.krwRate).put("twd", r.twdRate).put("date", r.date)
                    )
                },
                onFailure = { err -> jsonError(err.localizedMessage ?: req.web.errCurrencyFetch) }
            )
            "/api/live-pois" -> {
                val category = params["category"] ?: "all"
                val latParam = params["lat"]?.toDoubleOrNull()
                val lonParam = params["lon"]?.toDoubleOrNull()
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                val query = params["query"]?.ifBlank { null } ?: plan?.destinations.orEmpty()
                val coords = if (latParam != null && lonParam != null) latParam to lonParam
                else if (query.isNotBlank()) OfficialTravelApisService.geocodePlaceNominatim(query, req.language).getOrNull() ?: (35.6812 to 139.7671)
                else {
                    val loc = LocationService.getCurrentLocation(context, req.language)
                    loc.latitude to loc.longitude
                }
                OfficialTravelApisService.searchNearbyPoisOverpass(coords.first, coords.second, category, req.language).fold(
                    onSuccess = { list ->
                        val arr = JSONArray()
                        list.forEach { p ->
                            arr.put(
                                JSONObject().put("name", p.name).put("category", p.category)
                                    .put("lat", p.latitude).put("lon", p.longitude).put("note", p.addressOrNote)
                            )
                        }
                        jsonOk(JSONObject().put("ok", true).put("lat", coords.first).put("lon", coords.second).put("pois", arr))
                    },
                    onFailure = { err -> jsonError(err.localizedMessage ?: req.web.errPoiSearch) }
                )
            }
            "/api/live-wiki" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                val defaultWiki = req.strings.extra.modalWikiDefaultQuery
                val query = params["query"]?.ifBlank { null } ?: plan?.destinations?.ifBlank { defaultWiki } ?: defaultWiki
                OfficialTravelApisService.fetchWikipediaSummary(query, req.language).fold(
                    onSuccess = { w ->
                        jsonOk(
                            JSONObject().put("ok", true).put("title", w.title)
                                .put("extract", w.extract).put("pageUrl", w.pageUrl)
                                .put("thumbnailUrl", w.thumbnailUrl)
                        )
                    },
                    onFailure = { err -> jsonError(err.localizedMessage ?: req.web.errWikiFetch) }
                )
            }
            "/api/live-sky" -> {
                val lat = params["lat"]?.toDoubleOrNull() ?: 35.6812
                val lon = params["lon"]?.toDoubleOrNull() ?: 139.7671
                val sky = DeviceTelemetryAndAstronomyEngine.fetchSkyReport(lat, lon, req.language)
                val telemetry = runCatching { DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context, req.language) }.getOrNull()
                val obj = JSONObject()
                    .put("ok", true)
                    .put("moonAgeDays", sky.moonAgeDays)
                    .put("illuminationPercent", sky.illuminationPercent)
                    .put("phaseName", sky.phaseName)
                    .put("phaseEmoji", sky.phaseEmoji)
                    .put("sunrise", sky.sunriseTime)
                    .put("sunset", sky.sunsetTime)
                    .put("cloudCover", sky.cloudCoverPercent ?: JSONObject.NULL)
                    .put("stargazingScore", sky.stargazingScore)
                    .put("isFromNetwork", sky.isFromNetwork)
                telemetry?.let {
                    obj.put("batteryPercent", it.batteryPercent)
                        .put("isCharging", it.isCharging)
                        .put("networkLabel", it.networkLabel)
                        .put("internalFreeGb", it.internalFreeGb)
                }
                jsonOk(obj)
            }
            "/api/taxi-quotes" -> {
                val origin = params["origin"]?.ifBlank { req.web.walletTaxiOriginHint } ?: req.web.walletTaxiOriginHint
                val dest = params["dest"]?.ifBlank { req.web.walletTaxiDestHint } ?: req.web.walletTaxiDestHint
                val km = (params["km"]?.toDoubleOrNull() ?: 4.5).coerceIn(1.0, 120.0)
                val childSeat = params["childSeat"] == "1" || params["childSeat"] == "true"
                val arr = JSONArray()
                TaxiDispatchService.buildQuotes(context, origin, dest, km, childSeat, req.language).forEach { q ->
                    arr.put(
                        JSONObject().put("providerId", q.providerId).put("displayName", q.displayName)
                            .put("vehicleType", q.vehicleType).put("estimatedFareJpy", q.estimatedFareJpy)
                            .put("estimatedMinutes", q.estimatedMinutes).put("areaNote", q.areaNote)
                            .put("webFallbackUrl", q.webFallbackUrl).put("deepLinkUrl", q.deepLinkUrl)
                    )
                }
                jsonOk(JSONObject().put("ok", true).put("quotes", arr))
            }
            "/api/ai-models" -> {
                val models = GeminiService.fetchAvailableModels().getOrElse { GeminiService.RECOMMENDED_MODELS.map { it.id } }
                jsonOk(JSONObject().put("ok", true).put("models", JSONArray(models)).put("hasApiKey", GeminiService.hasValidApiKey()))
            }
            "/api/ai-chat" -> handleAiChat(req)
            "/api/ai-generate-shiori" -> handleAiGenerateShiori(req)
            "/api/ai-refine-shiori" -> handleAiRefineShiori(req)
            else -> null
        }
    }

    private suspend fun handleAiChat(req: ApiRequestCtx): WebApiResponse {
        val prefsState = req.settings.stateFlow.first()
        if (prefsState.aiKillSwitchActive) {
            return jsonError(req.strings.services.toastAiKillSwitch)
        }
        val prompt = req.params["prompt"]?.trim().orEmpty()
        val imageBase64 = req.jsonBody?.optString("imageBase64")?.takeIf { it.isNotBlank() }
            ?: req.params["imageBase64"]?.takeIf { it.isNotBlank() }
        if (prompt.isBlank() && imageBase64 == null) return jsonError(req.web.errAiPromptRequired)

        val travelId = req.initialTravelId
        val plan = if (travelId > 0) req.dao.getTravelPlanById(travelId).first() else null
        val members = req.dao.getAllMembers().first()
        val timeline = if (travelId > 0) req.dao.getTimelineForTravel(travelId).first() else emptyList()
        val checklist = if (travelId > 0) req.dao.getChecklistForTravel(travelId).first() else emptyList()
        val memories = req.dao.getAllAgentMemories().first()

        val planContext = buildString {
            if (plan != null) {
                appendLine("Trip: ${plan.title}, Destination: ${plan.destinations}, Duration: ${plan.days}, Transport: ${plan.transport}, Lodging: ${plan.accommodation}")
            }
            appendLine("Members: ${members.joinToString { "${it.name}(${it.role})" }}")
            appendLine("Timeline items: ${timeline.size}, Packing items: ${checklist.size}")
        }

        val reply = GeminiService.chatWithTravelAgent(
            userMessage = prompt.ifBlank { req.web.errAiPhotoDefaultPrompt },
            modelName = GeminiService.DEFAULT_MODEL,
            persona = prefsState.aiPersona,
            temperature = prefsState.aiTemperature,
            planContext = planContext,
            memories = memories,
            imageBase64 = imageBase64,
            language = req.language
        )
        val propArr = JSONArray()
        reply.proposals.forEach { p ->
            propArr.put(
                JSONObject().put("type", p.type).put("day", p.day).put("time", p.time)
                    .put("title", p.title).put("note", p.note).put("category", p.category)
            )
        }
        return jsonOk(
            JSONObject().put("ok", true).put("displayText", reply.displayText)
                .put("isLiveApi", reply.isLiveApi).put("proposals", propArr)
        )
    }

    private suspend fun handleAiGenerateShiori(req: ApiRequestCtx): WebApiResponse {
        val prefsState = req.settings.stateFlow.first()
        if (prefsState.aiKillSwitchActive) {
            return jsonError(req.strings.services.toastAiKillSwitch)
        }
        val stylePrompt = req.params["stylePrompt"]?.trim().orEmpty()
        val paper = ShioriPaperSize.fromId(req.params["paper"])
        val inkSaver = req.params["inkSaver"] == "1" || req.params["inkSaver"] == "true"
        val snapshot = buildWebShioriSnapshot(req.dao, req.settings, req.sharedPrefs, req.initialTravelId, req.strings)
        val tripContext = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot, req.language)
        val res = GeminiService.generateCodedShioriHtml(
            tripContext = tripContext,
            stylePrompt = stylePrompt,
            paperSizeLabel = paper.cssPageRule,
            inkSaver = inkSaver,
            modelName = GeminiService.DEFAULT_MODEL,
            temperature = prefsState.aiTemperature,
            language = req.language
        )
        if (!res.isSuccess) {
            return jsonError(res.errorMessage ?: req.web.errAiShioriGenFail)
        }
        val cleanHtml = ShioriHtmlSanitizer.sanitize(
            res.html,
            fallbackTitle = snapshot.plan.title,
            language = req.language
        )
        val stats = ShioriHtmlSanitizer.inspectStats(cleanHtml)
        return jsonOk(
            JSONObject()
                .put("ok", true)
                .put("html", cleanHtml)
                .put("summary", res.summary)
                .put(
                    "stats",
                    JSONObject()
                        .put("lines", stats.lineCount)
                        .put("svgs", stats.svgCount)
                        .put("bytes", cleanHtml.toByteArray(Charsets.UTF_8).size)
                        .put("hasPrintCss", stats.hasPrintRules)
                )
        )
    }

    private suspend fun handleAiRefineShiori(req: ApiRequestCtx): WebApiResponse {
        val prefsState = req.settings.stateFlow.first()
        if (prefsState.aiKillSwitchActive) {
            return jsonError(req.strings.services.toastAiKillSwitch)
        }
        val currentHtml = req.jsonBody?.optString("currentHtml").orEmpty().ifBlank { req.params["currentHtml"].orEmpty() }
        val refinementPrompt = req.params["refinementPrompt"]?.trim().orEmpty()
        if (currentHtml.isBlank() || refinementPrompt.isBlank()) {
            return jsonError(req.web.errAiShioriRefineMissing)
        }
        val snapshot = buildWebShioriSnapshot(req.dao, req.settings, req.sharedPrefs, req.initialTravelId, req.strings)
        val tripContext = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot, req.language)
        val res = GeminiService.refineCodedShioriHtml(
            currentHtml = currentHtml,
            refinementPrompt = refinementPrompt,
            tripContext = tripContext,
            modelName = GeminiService.DEFAULT_MODEL,
            language = req.language
        )
        if (!res.isSuccess) {
            return jsonError(res.errorMessage ?: req.web.errAiShioriRefineFail)
        }
        val cleanHtml = ShioriHtmlSanitizer.sanitize(
            res.html,
            fallbackTitle = snapshot.plan.title,
            language = req.language
        )
        val stats = ShioriHtmlSanitizer.inspectStats(cleanHtml)
        return jsonOk(
            JSONObject()
                .put("ok", true)
                .put("html", cleanHtml)
                .put("summary", res.summary)
                .put(
                    "stats",
                    JSONObject()
                        .put("lines", stats.lineCount)
                        .put("svgs", stats.svgCount)
                        .put("bytes", cleanHtml.toByteArray(Charsets.UTF_8).size)
                        .put("hasPrintCss", stats.hasPrintRules)
                )
        )
    }

    private suspend fun buildWebShioriSnapshot(
        dao: TravelDao,
        settings: AppSettingsDataStore,
        sharedPrefs: SharedPreferences,
        travelId: Int,
        strings: AppStrings
    ): ShioriTripSnapshot {
        val prefs = runCatching { settings.stateFlow.first() }.getOrElse { com.example.data.prefs.AppPreferencesState() }
        val realPlan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
        val hasReal = travelId > 0 && realPlan != null
        val web = ShioriWebI18n.forLanguage(strings.language)
        val defaultStation = if (AppLanguage.resolveEffective(strings.language) == AppLanguage.JA) "東京駅" else "Tokyo Station"
        val plan = realPlan ?: TravelPlan(
            id = -1,
            title = strings.appTitle,
            destinations = strings.services.defaultPlanUnset,
            year = LocalDate.now().year.toString(),
            days = strings.services.defaultPlanDays,
            transport = web.defaultTransportBoth,
            accommodation = strings.services.defaultPlanDest,
            reservationStatus = "計画中",
            memo = "",
            homeLocation = defaultStation
        )
        val members = dao.getAllMembers().first()
        val expenses = if (hasReal) dao.getExpensesForTravel(travelId).first() else emptyList()
        val famCode = prefs.activeFamilyGroupCode.ifBlank {
            sharedPrefs.getString("active_family_group_code", "") ?: ""
        }
        return ShioriTripSnapshot(
            plan = plan,
            timeline = if (hasReal) dao.getTimelineForTravel(travelId).first() else emptyList(),
            checklist = if (hasReal) dao.getChecklistForTravel(travelId).first() else emptyList(),
            foodPlans = if (hasReal) dao.getFoodPlansForTravel(travelId).first() else emptyList(),
            wishPlaces = if (hasReal) dao.getWishPlacesForTravel(travelId).first() else emptyList(),
            members = members,
            roomAllocations = if (hasReal) dao.getRoomAllocationsForTravel(travelId).first() else emptyList(),
            stickyNotes = if (hasReal) dao.getStickyNotesForTravel(travelId).first() else emptyList(),
            budget = if (hasReal) dao.getBudgetForTravel(travelId).first() else null,
            expenses = expenses,
            settlement = TravelRepository.calculateSettlement(expenses, members),
            rendezvousSpots = (prefs.customRendezvousSpots + TravelCatalogs.defaultCrowdRendezvousSpots).distinctBy { it.id },
            bingoItems = prefs.bingoItems,
            familyGroupCode = famCode
        )
    }

    private suspend fun handlePlanAndTimeline(req: ApiRequestCtx): Boolean {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        when (req.actionPath) {
            "/api/select-plan" -> {
                val targetId = params["id"]?.toIntOrNull()
                if (targetId != null && dao.getTravelPlanById(targetId).first() != null) {
                    req.sharedPrefs.edit().putInt("selected_travel_id", targetId).apply()
                    req.settings.setActiveTravelId(targetId)
                    req.mutatedPlanId = targetId
                    req.eventType = ShioriSyncBridge.WebMutationEvent.PlanSelected(targetId)
                }
            }
            "/api/create-plan" -> {
                val svc = req.strings.services
                val title = params["title"]?.trim().orEmpty().ifBlank { svc.defaultPlanTitle }
                val startDate = params["startDate"]?.trim().orEmpty()
                val defaultStation = if (AppLanguage.resolveEffective(req.language) == AppLanguage.JA) "東京駅" else "Tokyo Station"
                val newId = dao.insertTravelPlan(
                    TravelPlan(
                        title = title,
                        destinations = params["destination"]?.trim().orEmpty().ifBlank { svc.defaultPlanDest },
                        year = startDate.take(4).ifBlank { LocalDate.now().year.toString() },
                        days = params["days"]?.trim().orEmpty().ifBlank { svc.defaultPlanDays },
                        transport = params["transport"]?.trim().orEmpty().ifBlank { req.web.defaultTransportBoth },
                        accommodation = params["accommodation"]?.trim().orEmpty().ifBlank { svc.defaultPlanDest },
                        reservationStatus = params["status"]?.trim().orEmpty().ifBlank { "計画中" },
                        memo = params["memo"]?.trim().orEmpty(),
                        startDateString = startDate,
                        homeLocation = params["homeLocation"]?.trim().orEmpty().ifBlank { defaultStation }
                    )
                ).toInt()
                dao.insertBudget(TravelBudget(travelId = newId))
                req.sharedPrefs.edit().putInt("selected_travel_id", newId).apply()
                req.settings.setActiveTravelId(newId)
                req.mutatedPlanId = newId
                ShioriSyncBridge.emitEvent(ShioriSyncBridge.WebMutationEvent.PlanSelected(newId))
                req.eventType = ShioriSyncBridge.WebMutationEvent.TripChanged(newId)
                req.resultMessage = req.web.msgPlanCreatedFmt.format(title)
            }
            "/api/update-plan" -> {
                val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                if (plan != null) {
                    val startDate = params["startDate"]?.trim() ?: plan.startDateString
                    dao.updateTravelPlan(
                        plan.copy(
                            title = params["title"]?.trim()?.takeIf { it.isNotBlank() } ?: plan.title,
                            destinations = params["destination"]?.trim() ?: plan.destinations,
                            days = params["days"]?.trim()?.ifBlank { plan.days } ?: plan.days,
                            transport = params["transport"]?.trim() ?: plan.transport,
                            accommodation = params["accommodation"]?.trim() ?: plan.accommodation,
                            reservationStatus = params["status"]?.trim() ?: plan.reservationStatus,
                            homeLocation = params["homeLocation"]?.trim() ?: plan.homeLocation,
                            startDateString = startDate,
                            year = startDate.take(4).ifBlank { plan.year },
                            memo = params["memo"]?.trim() ?: plan.memo,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    req.resultMessage = req.strings.services.toastPlanUpdated
                }
            }
            "/api/delete-plan" -> {
                val targetId = params["id"]?.toIntOrNull() ?: travelId
                dao.getTravelPlanById(targetId).first()?.let { plan ->
                    req.repo.deleteTravelPlanCascade(plan)
                    val remaining = dao.getAllTravelPlans().first().firstOrNull()?.id ?: -1
                    req.sharedPrefs.edit().putInt("selected_travel_id", remaining).apply()
                    req.settings.setActiveTravelId(remaining)
                    req.mutatedPlanId = remaining
                    req.eventType = ShioriSyncBridge.WebMutationEvent.PlanSelected(remaining)
                    req.resultMessage = req.web.msgPlanDeleted
                }
            }
            "/api/create-blueprint" -> {
                val bp = CatalogTranslationsB.localizedTripBlueprints(req.language).find { it.id == params["id"].orEmpty() }
                if (bp != null) {
                    val activePlan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                    val defaultStation = if (AppLanguage.resolveEffective(req.language) == AppLanguage.JA) "東京駅" else "Tokyo Station"
                    val newId = req.repo.createPlanFromBlueprint(bp, activePlan?.homeLocation ?: defaultStation)
                    req.sharedPrefs.edit().putInt("selected_travel_id", newId).apply()
                    req.settings.setActiveTravelId(newId)
                    req.mutatedPlanId = newId
                    ShioriSyncBridge.emitEvent(ShioriSyncBridge.WebMutationEvent.PlanSelected(newId))
                    req.eventType = ShioriSyncBridge.WebMutationEvent.TripChanged(newId)
                    req.resultMessage = req.strings.services.toastBlueprintCreatedFmt.format(bp.title)
                }
            }
            "/api/add-timeline" -> if (travelId > 0) {
                params["activity"]?.trim()?.takeIf { it.isNotBlank() }?.let { act ->
                    ShioriSyncBridge.pushUndoSnapshot(travelId, dao.getTimelineForTravel(travelId).first())
                    req.repo.smartAddTimeline(
                        TimelineItem(
                            travelId = travelId,
                            day = (params["day"]?.toIntOrNull() ?: 1).coerceIn(1, 99),
                            time = params["time"]?.ifBlank { "10:00" } ?: "10:00",
                            activity = act,
                            note = params["note"]?.trim().orEmpty()
                        )
                    )
                }
            }
            "/api/edit-timeline" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    val current = dao.getTimelineForTravel(travelId).first()
                    current.find { it.id == id }?.let { existing ->
                        ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                        val newAct = params["activity"]?.trim()?.takeIf { it.isNotBlank() } ?: existing.activity
                        dao.updateTimelineItem(
                            existing.copy(
                                day = (params["day"]?.toIntOrNull() ?: existing.day).coerceIn(1, 99),
                                time = params["time"]?.ifBlank { existing.time } ?: existing.time,
                                activity = newAct,
                                note = params["note"] ?: existing.note
                            )
                        )
                    }
                }
            }
            "/api/delete-timeline" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    val current = dao.getTimelineForTravel(travelId).first()
                    current.find { it.id == id }?.let { item ->
                        ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                        dao.deleteTimelineItem(item)
                    }
                }
            }
            "/api/undo-timeline" -> if (travelId > 0) {
                ShioriSyncBridge.popUndo(travelId, dao.getTimelineForTravel(travelId).first())?.let { prev ->
                    req.repo.replaceTimelineForTravel(travelId, prev)
                    req.resultMessage = req.strings.services.toastTimelineUndo
                }
            }
            "/api/redo-timeline" -> if (travelId > 0) {
                ShioriSyncBridge.popRedo(travelId, dao.getTimelineForTravel(travelId).first())?.let { next ->
                    req.repo.replaceTimelineForTravel(travelId, next)
                    req.resultMessage = req.strings.services.toastTimelineRedo
                }
            }
            "/api/rainy-reroute" -> if (travelId > 0) {
                val current = dao.getTimelineForTravel(travelId).first()
                if (current.isNotEmpty()) {
                    ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                    var changed = 0
                    val backupTag = req.strings.itinerary.rainyRerouteBtn
                    val indoorSuffix = req.strings.extra.itRainyRerouteBtn
                    val updated = current.map { item ->
                        val lower = (item.activity + " " + item.note).lowercase()
                        val isOutdoor = OUTDOOR_KEYWORDS.any { lower.contains(it) }
                        if (isOutdoor && !item.activity.startsWith("[")) {
                            changed++
                            item.copy(
                                activity = "[$backupTag] ${item.activity}",
                                note = "${item.note} [$indoorSuffix]".trim()
                            )
                        } else item
                    }
                    req.repo.replaceTimelineForTravel(travelId, updated)
                    AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Web Companion rainy reroute ($changed updated)")
                    req.resultMessage = if (changed > 0) req.strings.services.toastRainyRerouteDoneFmt.format(changed) else req.strings.services.toastNoOutdoorSpots
                }
            }
            "/api/sort-timeline" -> if (travelId > 0) {
                val current = dao.getTimelineForTravel(travelId).first()
                if (current.size > 1) {
                    val sorted = TripAnalyticsEngine.sortTimelineChronologically(current)
                    ShioriSyncBridge.pushUndoSnapshot(travelId, current)
                    req.repo.replaceTimelineForTravel(travelId, sorted)
                    AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Web Companion sorted timeline (${sorted.size} items)")
                    req.resultMessage = req.web.msgSortedFmt.format(sorted.size)
                } else {
                    req.resultMessage = req.web.msgAllSorted
                }
            }
            "/api/save-shinkansen-seats" -> if (travelId > 0) {
                dao.getTravelPlanById(travelId).first()?.let { plan ->
                    val seatsMap = linkedMapOf<String, String>()
                    val seatsObj = req.jsonBody?.optJSONObject("seats")
                    if (seatsObj != null) {
                        val keys = seatsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = seatsObj.optString(k, "").trim()
                            if (v.isNotEmpty()) seatsMap[k] = v
                        }
                    } else {
                        val key = params["seatKey"].orEmpty()
                        val occupant = params["member"].orEmpty()
                        val currentSeats = ShioriSyncBridge.parseShinkansenSeats(plan.routeJson).toMutableMap()
                        if (key.isNotBlank()) {
                            if (occupant.isBlank() || currentSeats[key] == occupant) currentSeats.remove(key)
                            else currentSeats[key] = occupant
                        }
                        seatsMap.putAll(currentSeats)
                    }
                    dao.updateTravelPlan(
                        plan.copy(
                            routeJson = ShioriSyncBridge.withShinkansenSeats(plan.routeJson, seatsMap),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            else -> return false
        }
        return true
    }

    private suspend fun handleFoodChecklistWish(req: ApiRequestCtx): Boolean {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        when (req.actionPath) {
            "/api/add-checklist" -> if (travelId > 0) {
                params["name"]?.trim()?.takeIf { it.isNotBlank() }?.let {
                    req.repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = it, isChecked = false))
                }
            }
            "/api/toggle-checklist" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getChecklistForTravel(travelId).first().find { it.id == id }?.let {
                        dao.updateChecklistItem(it.copy(isChecked = !it.isChecked))
                    }
                }
            }
            "/api/delete-checklist" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getChecklistForTravel(travelId).first().find { it.id == id }?.let { dao.deleteChecklistItem(it) }
                }
            }
            "/api/checklist-preset" -> if (travelId > 0) {
                val svc = req.strings.services
                val items = when (params["preset"].orEmpty()) {
                    "乳幼児" -> svc.checklistInfant
                    "温泉" -> svc.checklistOnsen
                    "花火・夏" -> svc.checklistSummer
                    else -> svc.checklistBasic
                }
                var added = 0
                items.forEach { if (req.repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = it))) added++ }
                req.resultMessage = req.web.msgChecklistAddedFmt.format(added)
            }
            "/api/add-food" -> if (travelId > 0) {
                params["restaurant"]?.trim()?.takeIf { it.isNotBlank() }?.let { rest ->
                    req.repo.smartAddFood(
                        FoodPlan(
                            travelId = travelId,
                            day = (params["day"]?.toIntOrNull() ?: 1).coerceIn(1, 99),
                            mealType = params["mealType"]?.ifBlank { "昼食" } ?: "昼食",
                            restaurantName = rest,
                            time = params["time"]?.trim().orEmpty(),
                            isReserved = params["reserved"] == "1" || params["reserved"] == "true",
                            note = params["note"]?.trim().orEmpty(),
                            cost = params["cost"]?.toLongOrNull() ?: 0L
                        )
                    )
                }
            }
            "/api/toggle-food" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getFoodPlansForTravel(travelId).first().find { it.id == id }?.let {
                        dao.updateFoodPlan(it.copy(isReserved = !it.isReserved))
                    }
                }
            }
            "/api/delete-food" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getFoodPlansForTravel(travelId).first().find { it.id == id }?.let { dao.deleteFoodPlan(it) }
                }
            }
            "/api/add-regional-gourmet" -> if (travelId > 0) {
                CatalogTranslationsC.localizedRegionalGourmets(req.language).find { it.id == params["id"].orEmpty() }?.let { g ->
                    val allergensText = g.allergens.joinToString { req.strings.localizeAllergen(it) }
                    req.repo.smartAddFood(
                        FoodPlan(
                            travelId = travelId,
                            day = 1,
                            mealType = g.category,
                            restaurantName = "${g.name} (${g.stationOrSpot})",
                            note = req.strings.extra.foodAllergenFmt.format(allergensText),
                            cost = g.priceYen.toLong()
                        )
                    )
                    req.resultMessage = req.web.msgGourmetAddedFmt.format(g.name)
                }
            }
            "/api/add-wish" -> if (travelId > 0) {
                params["name"]?.trim()?.takeIf { it.isNotBlank() }?.let { name ->
                    req.repo.smartAddWish(
                        WishPlace(
                            travelId = travelId,
                            name = name,
                            category = params["category"]?.ifBlank { "観光" } ?: "観光",
                            area = params["area"]?.trim().orEmpty(),
                            priority = (params["priority"]?.toIntOrNull() ?: 3).coerceIn(1, 5),
                            note = params["note"]?.trim().orEmpty()
                        )
                    )
                }
            }
            "/api/toggle-wish" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getWishPlacesForTravel(travelId).first().find { it.id == id }?.let {
                        dao.updateWishPlace(it.copy(isVisited = !it.isVisited))
                    }
                }
            }
            "/api/delete-wish" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getWishPlacesForTravel(travelId).first().find { it.id == id }?.let { dao.deleteWishPlace(it) }
                }
            }
            else -> return false
        }
        return true
    }

    private suspend fun handleCareAndSafety(req: ApiRequestCtx): Boolean {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        when (req.actionPath) {
            "/api/adjust-onsen" -> if (travelId > 0) {
                val memberCode = params["memberCode"].orEmpty()
                val bathType = params["bathType"].orEmpty()
                val delta = params["delta"]?.toIntOrNull() ?: 0
                if (memberCode.isNotBlank() && bathType.isNotBlank() && delta != 0) {
                    val bathTypes = req.settings.stateFlow.first().customBathTypes.ifEmpty { listOf("内湯", "露天") }
                    val existing = dao.getOnsenPlansForTravel(travelId).first().find { it.memberCode == memberCode }
                        ?: OnsenPlan(travelId = travelId, memberCode = memberCode, totalTimes = 0, typeATimes = 0, typeBTimes = 0)
                    dao.insertOnsenPlan(existing.withAdjustedBathCount(bathType, delta, bathTypes))
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-bath-type" -> {
                val cleaned = params["name"]?.trim().orEmpty()
                if (cleaned.isNotBlank()) {
                    val cur = req.settings.stateFlow.first().customBathTypes
                    if (cur.none { it.equals(cleaned, ignoreCase = true) }) {
                        req.settings.setCustomBathTypes(cur + cleaned)
                    }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-bath-type" -> {
                val bathType = params["name"].orEmpty()
                val cur = req.settings.stateFlow.first().customBathTypes
                if (cur.size > 1 && bathType in cur) {
                    val remaining = cur.filterNot { it == bathType }
                    req.settings.setCustomBathTypes(remaining)
                    dao.getAllOnsenPlansOnce().forEach { dao.updateOnsenPlan(it.withoutBathType(bathType, remaining)) }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/hydration-add" -> {
                val delta = params["delta"]?.toIntOrNull() ?: 200
                req.settings.setHydration((req.settings.stateFlow.first().hydrationMl + delta).coerceAtLeast(0))
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/hydration-reset" -> {
                req.settings.setHydration(0)
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-passport" -> {
                val name = params["name"]?.trim().orEmpty()
                if (name.isNotBlank()) {
                    val passport = ChildHealthPassport(
                        memberName = name,
                        ageLabel = params["age"]?.trim().orEmpty().ifBlank { req.web.defaultPassportUnset },
                        weightKg = params["weight"]?.toFloatOrNull() ?: 15.0f,
                        normalTempC = params["normalTemp"]?.toFloatOrNull() ?: 36.6f,
                        latestTempC = params["latestTemp"]?.toFloatOrNull() ?: (params["normalTemp"]?.toFloatOrNull() ?: 36.6f),
                        regularMedications = params["meds"]?.trim().orEmpty().ifBlank { req.web.defaultPassportNone },
                        allergiesNote = params["allergies"]?.trim().orEmpty().ifBlank { req.web.defaultPassportNone },
                        motionSicknessProne = params["motion"] == "1" || params["motion"] == "true"
                    )
                    req.settings.saveChildPassports(req.settings.stateFlow.first().childPassports + passport)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/update-passport-temp" -> {
                val name = params["name"].orEmpty()
                val delta = params["delta"]?.toFloatOrNull()
                val exactTemp = params["temp"]?.toFloatOrNull()
                val updated = req.settings.stateFlow.first().childPassports.map {
                    if (it.memberName == name) {
                        val nextT = (exactTemp ?: (it.latestTempC + (delta ?: 0f))).coerceIn(34.0f, 42.5f)
                        it.copy(latestTempC = (nextT * 10f).toInt() / 10f)
                    } else it
                }
                req.settings.saveChildPassports(updated)
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-rendezvous-spot" -> {
                val name = params["name"]?.trim().orEmpty()
                if (name.isNotBlank()) {
                    val spot = RendezvousSpot(
                        id = "custom_${UUID.randomUUID()}",
                        name = name,
                        category = "カスタム",
                        latitude = params["lat"]?.toDoubleOrNull() ?: 34.7172,
                        longitude = params["lon"]?.toDoubleOrNull() ?: 135.4852,
                        note = params["note"]?.trim().orEmpty().ifBlank { req.web.defaultCustomSpotWebNote },
                        iconEmoji = "pin"
                    )
                    req.settings.saveCustomSpots(listOf(spot) + req.settings.stateFlow.first().customRendezvousSpots)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-member" -> {
                val name = params["name"]?.trim().orEmpty()
                if (name.isNotBlank()) {
                    dao.insertMember(
                        Member(
                            code = "m_${UUID.randomUUID().toString().take(8)}",
                            name = name,
                            role = params["role"]?.ifBlank { "家族" } ?: "家族",
                            avatar = params["avatar"]?.ifBlank { "avatar_member" } ?: "avatar_member",
                            colorHex = params["colorHex"]?.ifBlank { "#3B82F6" } ?: "#3B82F6"
                        )
                    )
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-member" -> {
                dao.getAllMembers().first().find { it.code == params["code"].orEmpty() }?.let { m ->
                    dao.deleteOnsenPlansForMember(m.code)
                    dao.deleteMember(m)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            else -> return false
        }
        return true
    }

    private suspend fun handleWalletAndMemories(req: ApiRequestCtx): Boolean {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        when (req.actionPath) {
            "/api/update-budget" -> if (travelId > 0) {
                dao.insertBudget(
                    TravelBudget(
                        travelId = travelId,
                        transportCost = params["transport"]?.toLongOrNull() ?: 0L,
                        accommodationCost = params["accom"]?.toLongOrNull() ?: 0L,
                        foodCost = params["food"]?.toLongOrNull() ?: 0L,
                        souvenirCost = params["souvenir"]?.toLongOrNull() ?: 0L,
                        otherCost = params["other"]?.toLongOrNull() ?: 0L
                    )
                )
            }
            "/api/add-expense" -> if (travelId > 0) {
                val title = params["title"]?.trim().orEmpty()
                val amount = params["amount"]?.toLongOrNull() ?: 0L
                if (title.isNotBlank() && amount > 0L) {
                    dao.insertExpense(
                        ExpenseRecord(
                            travelId = travelId,
                            title = title,
                            amount = amount,
                            paidByMember = params["paidBy"]?.ifBlank { "家族" } ?: "家族",
                            splitForMembers = params["splitFor"]?.ifBlank { "全員" } ?: "全員",
                            category = params["category"]?.ifBlank { "飲食" } ?: "飲食",
                            date = LocalDate.now().toString()
                        )
                    )
                }
            }
            "/api/delete-expense" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getExpensesForTravel(travelId).first().find { it.id == id }?.let { dao.deleteExpense(it) }
                }
            }
            "/api/add-photo" -> if (travelId > 0) {
                val uri = req.jsonBody?.optString("photoUri")?.ifBlank { null } ?: params["photoUri"]?.trim().orEmpty()
                val isSafePhotoUri = uri.length <= 4 * 1024 * 1024 && (
                    uri.startsWith("data:image/jpeg;base64,", ignoreCase = true) ||
                        uri.startsWith("data:image/jpg;base64,", ignoreCase = true) ||
                        uri.startsWith("data:image/png;base64,", ignoreCase = true) ||
                        uri.startsWith("data:image/webp;base64,", ignoreCase = true) ||
                        uri.startsWith("https://", ignoreCase = true) ||
                        uri.startsWith("content://", ignoreCase = true)
                    )
                if (isSafePhotoUri) {
                    dao.insertPhoto(TravelPhoto(travelId = travelId, photoUri = uri))
                } else {
                    req.resultMessage = req.web.msgUnsupportedImage
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-photo" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getPhotosForTravel(travelId).first().find { it.id == id }?.let { dao.deletePhoto(it) }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/toggle-bingo" -> {
                params["index"]?.toIntOrNull()?.let { idx ->
                    val updated = req.settings.stateFlow.first().bingoItems.map {
                        if (it.index == idx) it.copy(isCompleted = !it.isCompleted) else it
                    }
                    req.settings.saveBingoItems(updated)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-stamp" -> if (travelId > 0) {
                val title = params["title"]?.trim().orEmpty()
                if (title.isNotBlank()) {
                    dao.insertStamp(
                        TravelStamp(
                            travelId = travelId,
                            title = title,
                            spotCategory = params["category"]?.ifBlank { req.strings.home.catSightseeing } ?: req.strings.home.catSightseeing,
                            stampIcon = params["icon"]?.ifBlank { "travel_onsen" } ?: "travel_onsen",
                            stampedByName = params["byName"]?.ifBlank { req.web.defaultWebUser } ?: req.web.defaultWebUser,
                            memo = params["memo"]?.trim().orEmpty()
                        )
                    )
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-stamp" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getStampsForTravel(travelId).first().find { it.id == id }?.let { dao.deleteStamp(it) }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-capsule" -> {
                val title = params["title"]?.trim().orEmpty()
                val msg = params["message"]?.trim().orEmpty()
                if (title.isNotBlank() && msg.isNotBlank()) {
                    val plan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                    val entry = TimeCapsuleEntry(
                        id = "cap_${UUID.randomUUID()}",
                        title = title,
                        targetOpenYear = (params["openYear"]?.toIntOrNull() ?: 2028).coerceIn(2025, 2100),
                        author = params["author"]?.ifBlank { req.strings.services.defaultRoleFamily } ?: req.strings.services.defaultRoleFamily,
                        message = msg,
                        memorySummary = plan?.title ?: req.strings.services.defaultMilestoneTitle,
                        createdAt = LocalDate.now().toString()
                    )
                    req.settings.saveTimeCapsules(listOf(entry) + req.settings.stateFlow.first().timeCapsules)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/record-taxi" -> if (travelId > 0) {
                dao.insertTaxiBooking(
                    TaxiBooking(
                        travelId = travelId,
                        provider = params["provider"]?.ifBlank { "GO" } ?: "GO",
                        origin = params["origin"]?.ifBlank { req.web.walletTaxiOriginHint } ?: req.web.walletTaxiOriginHint,
                        destination = params["dest"]?.ifBlank { req.web.walletTaxiDestHint } ?: req.web.walletTaxiDestHint,
                        estimatedFareJpy = params["fare"]?.toLongOrNull() ?: 2200L,
                        estimatedMinutes = params["minutes"]?.toIntOrNull() ?: 12,
                        vehicleType = params["vehicleType"]?.ifBlank { req.web.defaultTaxiVehicle } ?: req.web.defaultTaxiVehicle,
                        hasChildSeat = params["childSeat"] == "1" || params["childSeat"] == "true",
                        status = req.web.defaultTaxiStatusWeb,
                        webFallbackUrl = params["webUrl"].orEmpty()
                    )
                )
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            else -> return false
        }
        return true
    }

    private suspend fun handleCollabSettingsAndAi(req: ApiRequestCtx): Boolean {
        val dao = req.dao
        val params = req.params
        val travelId = req.initialTravelId
        when (req.actionPath) {
            "/api/add-sticky" -> if (travelId > 0) {
                params["content"]?.trim()?.takeIf { it.isNotBlank() }?.let { content ->
                    dao.insertStickyNote(
                        StickyNote(
                            travelId = travelId,
                            author = params["author"]?.ifBlank { req.strings.services.defaultRoleFamily } ?: req.strings.services.defaultRoleFamily,
                            content = content,
                            colorHex = params["color"] ?: "#FEF08A",
                            stickerEmoji = params["emoji"]?.ifBlank { "pin" } ?: "pin"
                        )
                    )
                }
            }
            "/api/delete-sticky" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getStickyNotesForTravel(travelId).first().find { it.id == id }?.let { dao.deleteStickyNote(it) }
                }
            }
            "/api/add-room" -> if (travelId > 0) {
                params["members"]?.trim()?.takeIf { it.isNotBlank() }?.let { members ->
                    dao.insertRoomAllocation(
                        RoomAllocation(
                            travelId = travelId,
                            roomNumber = params["roomNumber"]?.ifBlank { "101" } ?: "101",
                            roomName = params["roomName"]?.ifBlank { req.strings.services.defaultRoomName } ?: req.strings.services.defaultRoomName,
                            members = members,
                            note = params["note"]?.trim().orEmpty()
                        )
                    )
                }
            }
            "/api/delete-room" -> if (travelId > 0) {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getRoomAllocationsForTravel(travelId).first().find { it.id == id }?.let { dao.deleteRoomAllocation(it) }
                }
            }
            "/api/send-chat" -> if (travelId > 0) {
                params["message"]?.trim()?.takeIf { it.isNotBlank() }?.let { msg ->
                    dao.insertChatMessage(
                        GroupChatMessage(
                            travelId = travelId,
                            sender = params["sender"]?.ifBlank { req.web.defaultWebUser } ?: req.web.defaultWebUser,
                            messageText = msg
                        )
                    )
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-invite" -> {
                val contact = params["contact"]?.trim().orEmpty()
                if (contact.isNotBlank()) {
                    val code = FirestoreFamilySyncRepository.generateFamCode()
                    dao.insertGroupShareInvite(
                        GroupShareInvite(
                            contactEmailOrPhone = contact,
                            invitedRole = params["role"]?.ifBlank { "家族" } ?: "家族",
                            permission = params["permission"]?.ifBlank { "編集可能" } ?: "編集可能",
                            status = "招待中",
                            inviteCode = code
                        )
                    )
                    req.resultMessage = req.web.msgInviteIssuedFmt.format(code)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/redeem-invite" -> {
                val normalized = FirestoreFamilySyncRepository.normalizeFamCode(params["code"].orEmpty())
                val match = dao.getAllGroupShareInvites().first().find { it.inviteCode.equals(normalized, ignoreCase = true) }
                if (match != null) {
                    dao.updateGroupShareInvite(match.copy(status = "参加確定"))
                    val existingMembers = dao.getAllMembers().first()
                    if (existingMembers.none { it.name == match.contactEmailOrPhone }) {
                        dao.insertMember(
                            Member(
                                code = "m_${UUID.randomUUID().toString().take(8)}",
                                name = match.contactEmailOrPhone,
                                role = match.invitedRole,
                                avatar = "ticket",
                                colorHex = "#6366F1"
                            )
                        )
                    }
                    req.resultMessage = req.web.msgInviteJoinedFmt.format(match.inviteCode)
                } else {
                    req.resultMessage = req.web.msgInviteNotFoundFmt.format(normalized)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-invite" -> {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getAllGroupShareInvites().first().find { it.id == id }?.let { dao.deleteGroupShareInvite(it) }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/switch-account" -> {
                val id = params["id"].orEmpty()
                if (dao.getAllUserAccounts().first().any { it.id == id }) req.settings.setSelectedAccountId(id)
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/save-account" -> {
                val username = params["username"]?.trim().orEmpty()
                if (username.isNotBlank()) {
                    val resolvedId = params["id"]?.trim()?.takeIf { it.isNotBlank() }
                        ?: "acc_${UUID.randomUUID().toString().take(8)}"
                    dao.insertUserAccount(
                        UserAccount(
                            id = resolvedId,
                            username = username,
                            familyRole = params["role"]?.ifBlank { "家族" } ?: "家族",
                            avatarEmoji = params["avatar"]?.ifBlank { "avatar_fox" } ?: "avatar_fox",
                            themeColorHex = params["colorHex"]?.ifBlank { "#FF6F91" } ?: "#FF6F91",
                            preferences = params["preferences"]?.trim().orEmpty(),
                            isAdmin = params["isAdmin"] == "1" || params["isAdmin"] == "true",
                            pinCode = params["pinCode"]?.trim().orEmpty().take(8)
                        )
                    )
                    req.settings.setSelectedAccountId(resolvedId)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-account" -> {
                val id = params["id"].orEmpty()
                val all = dao.getAllUserAccounts().first()
                if (all.size > 1) {
                    all.find { it.id == id }?.let { target ->
                        dao.deleteUserAccount(target)
                        if (req.settings.stateFlow.first().selectedAccountId == id) {
                            req.settings.setSelectedAccountId(all.firstOrNull { it.id != id }?.id ?: "main_user")
                        }
                    }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/customize", "/api/update-settings" -> applySettingsUpdate(req)
            "/api/toggle-extension" -> {
                val id = params["id"].orEmpty()
                if (id.isNotBlank()) {
                    val cur = req.settings.stateFlow.first().enabledExtensions.toMutableSet()
                    if (cur.contains(id)) cur.remove(id) else cur.add(id)
                    req.settings.saveEnabledExtensions(cur)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/add-sticker" -> {
                val sticker = params["sticker"]?.trim().orEmpty()
                if (sticker.isNotBlank()) {
                    val cur = req.settings.stateFlow.first().customStickers
                    req.settings.saveCustomStickers((listOf(sticker) + cur).distinct())
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/ai-config" -> {
                val cur = req.settings.stateFlow.first()
                req.settings.setAiConfig(
                    model = GeminiService.DEFAULT_MODEL,
                    persona = params["persona"]?.ifBlank { cur.aiPersona } ?: cur.aiPersona,
                    temp = (params["temp"]?.toFloatOrNull() ?: cur.aiTemperature).coerceIn(0f, 1.3f),
                    killSwitch = params["killSwitch"]?.let { it == "1" || it == "true" } ?: cur.aiKillSwitchActive
                )
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/ai-add-memory" -> {
                val key = params["key"]?.trim().orEmpty()
                val value = params["value"]?.trim().orEmpty()
                if (key.isNotBlank() && value.isNotBlank()) {
                    dao.insertAgentMemory(
                        AiAgentMemory(
                            category = params["category"]?.ifBlank { "FAMILY_PREFERENCE" } ?: "FAMILY_PREFERENCE",
                            memoryKey = key,
                            memoryValue = value
                        )
                    )
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/ai-delete-memory" -> {
                params["id"]?.toIntOrNull()?.let { id ->
                    dao.getAllAgentMemories().first().find { it.id == id }?.let { dao.deleteAgentMemory(it) }
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/ai-apply-proposals" -> if (travelId > 0) applyAiProposals(req)
            "/api/save-shiori" -> {
                val rawHtml = req.jsonBody?.optString("html").orEmpty().ifBlank { req.params["html"].orEmpty() }
                if (rawHtml.isNotBlank()) {
                    val title = req.params["title"]?.trim().orEmpty().ifBlank { req.strings.appTitle }
                    val mode = if (req.params["mode"]?.equals("AI_CODED", ignoreCase = true) == true) "AI_CODED" else "TEMPLATE"
                    val stylePrompt = req.params["stylePrompt"]?.trim().orEmpty()
                    val cleanHtml = ShioriHtmlSanitizer.sanitize(rawHtml, fallbackTitle = title, language = req.language)
                    val cur = req.settings.stateFlow.first().savedShioriEditions
                    val now = System.currentTimeMillis()
                    val edition = SavedShioriEdition(
                        id = "shiori_${UUID.randomUUID().toString().take(8)}",
                        planId = travelId,
                        title = title,
                        mode = mode,
                        stylePrompt = stylePrompt,
                        htmlContent = cleanHtml,
                        createdAt = now,
                        updatedAt = now
                    )
                    req.settings.saveShioriEditions(listOf(edition) + cur)
                    req.resultMessage = req.web.msgShioriSavedFmt.format(title)
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/delete-shiori" -> {
                val id = req.params["id"]?.trim().orEmpty()
                if (id.isNotBlank()) {
                    val remaining = req.settings.stateFlow.first().savedShioriEditions.filterNot { it.id == id }
                    req.settings.saveShioriEditions(remaining)
                    req.resultMessage = req.strings.services.toastShioriDeleted
                }
                req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
            }
            "/api/deduplicate" -> if (travelId > 0) {
                val removed = DataDeduplicationManager.deduplicateAllData(dao, travelId)
                req.resultMessage = if (removed > 0) {
                    req.strings.services.toastDeduplicateDoneFmt.format(removed)
                } else {
                    req.strings.services.toastDeduplicateNone
                }
            }
            else -> return false
        }
        return true
    }

    private suspend fun applySettingsUpdate(req: ApiRequestCtx) {
        val params = req.params
        val cur = req.settings.stateFlow.first()
        val newTitle = params["title"] ?: cur.shioriCustomTitle
        val newColor = params["color"] ?: cur.shioriThemeColor
        val newTemplate = params["template"]?.toIntOrNull() ?: cur.shioriTemplateId
        val newStickersCsv = params["stickersCsv"] ?: cur.shioriStickersCsv
        req.sharedPrefs.edit().apply {
            putString("shiori_custom_title", newTitle)
            putString("shiori_theme_color", newColor)
            putInt("shiori_template", newTemplate)
            putString("shiori_stickers", newStickersCsv)
            apply()
        }
        req.settings.setShioriConfig(newTemplate, newColor, newTitle, newStickersCsv)
        params["themeId"]?.let { tid ->
            runCatching { ExpressiveThemeId.valueOf(tid) }.getOrNull()?.let { req.settings.setTheme(it) }
        }
        params["darkMode"]?.let { req.settings.setDarkMode(it == "1" || it == "true") }
        params["oledBlack"]?.let { req.settings.setOledBlack(it == "1" || it == "true") }
        params["flowingGradients"]?.let { fg ->
            val spd = params["gradientSpeed"]?.toFloatOrNull() ?: cur.gradientFlowSpeed
            req.settings.setFlowingGradients(fg == "1" || fg == "true", spd)
        }
        params["hapticsEnabled"]?.let { req.settings.setHapticsEnabled(it == "1" || it == "true") }
        params["fontScale"]?.toFloatOrNull()?.let { req.settings.setFontScale(it.coerceIn(0.85f, 1.3f)) }
        params["fullCloudAutoSave"]?.let { req.settings.setFullCloudAutoSaveEnabled(it == "1" || it == "true") }
        params["appLanguage"]?.let { langCode ->
            req.settings.setAppLanguage(AppLanguage.fromCode(langCode).code)
        }
        req.eventType = ShioriSyncBridge.WebMutationEvent.GlobalChanged
    }

    private suspend fun applyAiProposals(req: ApiRequestCtx) {
        val travelId = req.initialTravelId
        val arr = req.jsonBody?.optJSONArray("proposals")
        var count = 0
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawTitle = obj.optString("title", "").trim()
                if (rawTitle.isBlank()) continue
                val p = AiActionProposal(
                    type = obj.optString("type", ""),
                    day = obj.optInt("day", 1),
                    time = obj.optString("time", "12:00"),
                    title = rawTitle,
                    note = obj.optString("note", ""),
                    category = obj.optString("category", ""),
                    amount = obj.optLong("amount", 0L).coerceAtLeast(0L)
                )
                val actionType = p.type.uppercase()
                if (actionType != "SAVE_MEMORY" && travelId <= 0) continue
                when (actionType) {
                    "ADD_TIMELINE" -> if (req.repo.smartAddTimeline(TimelineItem(travelId = travelId, day = p.day.coerceAtLeast(1), time = p.time.ifBlank { "12:00" }, activity = p.title, note = p.note))) count++
                    "ADD_CHECKLIST" -> if (req.repo.smartAddChecklist(ChecklistItem(travelId = travelId, name = p.title))) count++
                    "ADD_FOOD" -> if (req.repo.smartAddFood(FoodPlan(travelId = travelId, day = p.day.coerceAtLeast(1), mealType = V61Translations.normalizeFoodMealType(p.category), restaurantName = p.title, note = p.note))) count++
                    "ADD_WISH" -> if (req.repo.smartAddWish(WishPlace(travelId = travelId, name = p.title, category = V61Translations.normalizeWishCategory(p.category), note = p.note))) count++
                    "ADD_EXPENSE" -> {
                        req.dao.insertExpense(
                            ExpenseRecord(
                                travelId = travelId,
                                title = if (p.note.isNotBlank()) "${p.title} (${p.note})" else p.title,
                                amount = p.amount,
                                category = V61Translations.normalizeExpenseCategory(p.category)
                            )
                        )
                        count++
                    }
                    "SAVE_MEMORY" -> {
                        req.dao.insertAgentMemory(AiAgentMemory(category = p.category.ifBlank { "FAMILY_PREFERENCE" }, memoryKey = p.title, memoryValue = p.note.ifBlank { p.title }))
                        count++
                    }
                }
            }
        }
        req.resultMessage = req.strings.services.toastAiAppliedMultiFmt.format(count)
    }

    private suspend fun buildDesktopSnapshotResponse(req: ApiRequestCtx): WebApiResponse {
        val dao = req.dao
        val travelId = req.initialTravelId
        val allPlans = dao.getAllTravelPlans().first()
        val members = dao.getAllMembers().first()
        val activePlan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
        val hasReal = activePlan != null
        val timeline = if (hasReal) dao.getTimelineForTravel(travelId).first() else emptyList()
        val checklist = if (hasReal) dao.getChecklistForTravel(travelId).first() else emptyList()
        val foodPlans = if (hasReal) dao.getFoodPlansForTravel(travelId).first() else emptyList()
        val wishPlaces = if (hasReal) dao.getWishPlacesForTravel(travelId).first() else emptyList()
        val stickyNotes = if (hasReal) dao.getStickyNotesForTravel(travelId).first() else emptyList()
        val budget = if (hasReal) dao.getBudgetForTravel(travelId).first() else null
        val expenses = if (hasReal) dao.getExpensesForTravel(travelId).first() else emptyList()
        val settlement = TravelRepository.calculateSettlement(expenses, members)
        val savedShioriCount = runCatching { req.settings.stateFlow.first().savedShioriEditions.size }.getOrDefault(0)
        val health = TripAnalyticsEngine.analyze(
            activePlan = activePlan,
            timeline = timeline,
            checklist = checklist,
            foodPlans = foodPlans,
            budget = budget,
            expenses = expenses,
            members = members,
            savedShioriCount = savedShioriCount,
            language = req.language
        )

        val plansJson = JSONArray()
        allPlans.forEach { p ->
            plansJson.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("destinations", p.destinations)
                    .put("year", p.year)
                    .put("days", p.days)
                    .put("transport", p.transport)
                    .put("accommodation", p.accommodation)
                    .put("reservationStatus", p.reservationStatus)
                    .put("memo", p.memo)
                    .put("startDateString", p.startDateString)
                    .put("homeLocation", p.homeLocation)
            )
        }
        val membersJson = JSONArray()
        members.forEach { m ->
            membersJson.put(
                JSONObject()
                    .put("code", m.code)
                    .put("name", m.name)
                    .put("role", m.role)
                    .put("avatar", m.avatar)
                    .put("colorHex", m.colorHex)
            )
        }
        val timelineJson = JSONArray()
        timeline.forEach { t ->
            timelineJson.put(
                JSONObject()
                    .put("id", t.id)
                    .put("day", t.day)
                    .put("time", t.time)
                    .put("activity", t.activity)
                    .put("note", t.note)
            )
        }
        val checklistJson = JSONArray()
        checklist.forEach { c ->
            checklistJson.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("isChecked", c.isChecked)
            )
        }
        val foodJson = JSONArray()
        foodPlans.forEach { f ->
            foodJson.put(
                JSONObject()
                    .put("id", f.id)
                    .put("day", f.day)
                    .put("mealType", f.mealType)
                    .put("restaurantName", f.restaurantName)
                    .put("time", f.time)
                    .put("isReserved", f.isReserved)
                    .put("cost", f.cost)
                    .put("note", f.note)
            )
        }
        val wishJson = JSONArray()
        wishPlaces.forEach { w ->
            wishJson.put(
                JSONObject()
                    .put("id", w.id)
                    .put("name", w.name)
                    .put("category", w.category)
                    .put("area", w.area)
                    .put("priority", w.priority)
                    .put("isVisited", w.isVisited)
                    .put("note", w.note)
            )
        }
        val stickyJson = JSONArray()
        stickyNotes.forEach { s ->
            stickyJson.put(
                JSONObject()
                    .put("id", s.id)
                    .put("author", s.author)
                    .put("content", s.content)
                    .put("colorHex", s.colorHex)
            )
        }
        val expensesJson = JSONArray()
        expenses.forEach { e ->
            expensesJson.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("amount", e.amount)
                    .put("paidByMember", e.paidByMember)
                    .put("splitForMembers", e.splitForMembers)
                    .put("category", e.category)
                    .put("date", e.date)
            )
        }
        val paymentsJson = JSONArray()
        settlement.payments.forEach { p ->
            paymentsJson.put(
                JSONObject()
                    .put("from", p.fromMember)
                    .put("to", p.toMember)
                    .put("amount", p.amount)
            )
        }
        val alertsJson = JSONArray()
        health.alerts.forEach { a ->
            alertsJson.put(
                JSONObject()
                    .put("id", a.id)
                    .put("severity", a.severity.name)
                    .put("title", a.title)
                    .put("detail", a.detail)
            )
        }
        val budgetJson = if (budget != null) {
            JSONObject()
                .put("transportCost", budget.transportCost)
                .put("accommodationCost", budget.accommodationCost)
                .put("foodCost", budget.foodCost)
                .put("souvenirCost", budget.souvenirCost)
                .put("otherCost", budget.otherCost)
        } else {
            JSONObject()
                .put("transportCost", 0L)
                .put("accommodationCost", 0L)
                .put("foodCost", 0L)
                .put("souvenirCost", 0L)
                .put("otherCost", 0L)
        }
        val shareCode = if (allPlans.isNotEmpty()) {
            runCatching {
                val bundles = allPlans.map { buildPortableBundle(dao, it) }
                CloudShareCodeManager.encodeMultiToShareString(bundles)
            }.getOrDefault("")
        } else ""

        return jsonOk(
            JSONObject()
                .put("ok", true)
                .put("versionName", BuildConfig.VERSION_NAME)
                .put("versionCode", BuildConfig.VERSION_CODE)
                .put("dataRevision", ShioriServerService.dataRevision.value)
                .put("serverUrl", ShioriServerService.serverUrl.value)
                .put("languageCode", req.language.code)
                .put("activeTravelId", travelId)
                .put("plans", plansJson)
                .put("members", membersJson)
                .put("shareCode", shareCode)
                .put(
                    "active",
                    JSONObject()
                        .put("timeline", timelineJson)
                        .put("checklist", checklistJson)
                        .put("foodPlans", foodJson)
                        .put("wishPlaces", wishJson)
                        .put("stickyNotes", stickyJson)
                        .put("budget", budgetJson)
                        .put("expenses", expensesJson)
                        .put(
                            "settlement",
                            JSONObject()
                                .put("totalExpense", settlement.totalExpense)
                                .put("payments", paymentsJson)
                        )
                        .put(
                            "health",
                            JSONObject()
                                .put("score", health.readinessScore)
                                .put("grade", health.readinessGrade)
                                .put("summary", health.readinessSummary)
                                .put("packingPercent", health.packingPercent)
                                .put("isOverBudget", health.isOverBudget)
                                .put("alerts", alertsJson)
                        )
                )
        )
    }

    private suspend fun handleImportShareCode(req: ApiRequestCtx): WebApiResponse? {
        val raw = (req.jsonBody?.optString("payload") ?: req.params["payload"]).orEmpty().trim()
        val bundlesResult = if (raw.startsWith(CloudShareCodeManager.PREFIX) || raw.startsWith(CloudShareCodeManager.MULTI_PREFIX)) {
            CloudShareCodeManager.decodeAnyFromShareString(raw, req.language)
        } else if (raw.startsWith("{")) {
            CloudShareCodeManager.importAnyFromJson(raw, req.language)
        } else {
            CloudShareCodeManager.downloadAnyFromCloudRelay(raw, req.language)
        }
        val imported = bundlesResult.getOrElse {
            return jsonError(it.localizedMessage ?: req.web.msgShareImportFail)
        }
        var lastId = -1
        imported.forEach { b ->
            val newId = req.dao.insertTravelPlan(
                b.plan.copy(
                    id = 0,
                    syncId = UUID.randomUUID().toString(),
                    timestamp = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            ).toInt()
            b.timeline.forEach { req.dao.insertTimelineItem(it.copy(id = 0, travelId = newId)) }
            b.checklist.forEach { req.dao.insertChecklistItem(it.copy(id = 0, travelId = newId)) }
            b.foodPlans.forEach { req.dao.insertFoodPlan(it.copy(id = 0, travelId = newId)) }
            b.wishPlaces.forEach { req.dao.insertWishPlace(it.copy(id = 0, travelId = newId)) }
            b.budget?.let { req.dao.insertBudget(it.copy(travelId = newId)) }
            lastId = newId
        }
        if (lastId > 0) {
            req.sharedPrefs.edit().putInt("selected_travel_id", lastId).apply()
            req.settings.setActiveTravelId(lastId)
            req.mutatedPlanId = lastId
            ShioriSyncBridge.emitEvent(ShioriSyncBridge.WebMutationEvent.PlanSelected(lastId))
        }
        req.eventType = ShioriSyncBridge.WebMutationEvent.TripChanged(lastId)
        req.resultMessage = req.web.msgShareImportOkFmt.format(imported.size)
        return null
    }

    private suspend fun buildPortableBundle(dao: TravelDao, plan: TravelPlan) = ShioriPortableBundle(
        plan = plan,
        timeline = dao.getTimelineForTravel(plan.id).first(),
        checklist = dao.getChecklistForTravel(plan.id).first(),
        foodPlans = dao.getFoodPlansForTravel(plan.id).first(),
        wishPlaces = dao.getWishPlacesForTravel(plan.id).first(),
        budget = dao.getBudgetForTravel(plan.id).first()
    )

    private fun jsonOk(obj: JSONObject): WebApiResponse = WebApiResponse(
        statusCode = 200,
        contentType = "application/json; charset=utf-8",
        body = obj.toString().toByteArray(Charsets.UTF_8)
    )

    private fun jsonError(message: String, statusCode: Int = 400): WebApiResponse = WebApiResponse(
        statusCode = statusCode,
        contentType = "application/json; charset=utf-8",
        body = JSONObject().put("ok", false).put("error", message).toString().toByteArray(Charsets.UTF_8)
    )

    private fun parseUrlEncodedInto(query: String, target: MutableMap<String, String>) {
        query.split("&").forEach { pair ->
            val idx = pair.indexOf("=")
            if (idx > 0) {
                runCatching {
                    val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    target[k] = v
                }
            }
        }
    }

    private fun buildIcsCalendar(plan: TravelPlan, timeline: List<TimelineItem>, language: AppLanguage): String {
        val baseDate = runCatching {
            if (plan.startDateString.isNotBlank()) LocalDate.parse(plan.startDateString)
            else LocalDate.now()
        }.getOrElse { LocalDate.now() }
        val fmt = DateTimeFormatter.BASIC_ISO_DATE
        val langTag = AppLocalization.stringsFor(language).bcp47Locale().toLanguageTag().uppercase()

        return buildString {
            appendLine("BEGIN:VCALENDAR")
            appendLine("VERSION:2.0")
            appendLine("PRODID:-//FamilyTravelPlanner//Shiori//$langTag")
            if (timeline.isEmpty()) {
                val d = baseDate.format(fmt)
                appendLine("BEGIN:VEVENT")
                appendLine("UID:plan-${plan.id}@shiori")
                appendLine("DTSTART;VALUE=DATE:$d")
                appendLine("SUMMARY:${plan.title.replace("\n", " ")}")
                appendLine("LOCATION:${plan.destinations.replace("\n", " ")}")
                appendLine("DESCRIPTION:${plan.memo.replace("\n", " ")}")
                appendLine("END:VEVENT")
            } else {
                timeline.forEach { item ->
                    val eventDate = baseDate.plusDays((item.day - 1).coerceAtLeast(0).toLong()).format(fmt)
                    val hhmm = item.time.replace(":", "").filter { it.isDigit() }.padEnd(4, '0').take(4)
                    appendLine("BEGIN:VEVENT")
                    appendLine("UID:tl-${plan.id}-${item.id}@shiori")
                    appendLine("DTSTART:${eventDate}T${hhmm}00")
                    appendLine("SUMMARY:${item.activity.replace("\n", " ")}")
                    appendLine("LOCATION:${plan.destinations.replace("\n", " ")}")
                    appendLine("DESCRIPTION:${item.note.replace("\n", " ")}")
                    appendLine("END:VEVENT")
                }
            }
            appendLine("END:VCALENDAR")
        }
    }

    private val OUTDOOR_KEYWORDS = listOf(
        "公園", "海", "山", "ハイキング", "散策", "動物園", "屋外", "花火", "ビーチ",
        "park", "beach", "sea", "mountain", "hike", "hiking", "outdoor", "zoo", "firework", "walk",
        "plage", "parc", "parque", "strand", "garten", "jardim",
        "공원", "해변", "산", "动物园", "海滩", "公园", "戶外", "海灘", "動物園"
    )
}
