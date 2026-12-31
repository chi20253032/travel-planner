package com.example.desktop

import com.example.domain.asPlace
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeAllergen
import com.example.core.platform.fmt
import com.example.data.catalog.ChildHealthPassport
import com.example.data.models.TravelBudget
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.TripDates
import com.example.domain.TripIcs
import com.example.service.AiActionProposal
import com.example.service.AiPresetsCatalog
import com.example.service.CloudShareCodeManager
import com.example.service.SharedTravelApisService
import com.example.service.SharedAstronomyEngine
import com.example.service.TaxiProviderQuote
import com.example.service.WeatherForecastData
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.web.ShinkansenSeatCodec
import com.example.service.web.ShioriWebI18n
import com.example.service.web.WebStrings
import com.example.ui.state.TravelPlannerController
import com.example.ui.state.TravelUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import javax.swing.SwingUtilities

/**
 * What the buttons of the shared page do when a computer serves it: the same as the buttons of the app, by the same code.
 * Changes run on the thread of the window, as if somebody had pressed there.
 */
internal class DesktopWebActions(private val planner: TravelPlannerController) {

    class Reply(val status: Int, val type: String, val body: String, val fileName: String? = null)

    private var seen: Any? = null
    private var revision = 1
    private var lastWebRevision = -1
    private var lastClient = ""

    /** Goes up with every change, wherever it was made, so that open pages draw themselves anew. */
    @Synchronized
    fun revision(): Int {
        val now = planner.uiState.value
        if (seen !== now) {
            if (seen != null) revision++
            seen = now
        }
        return revision
    }

    @Synchronized
    private fun changedBy(client: String) {
        lastWebRevision = revision()
        lastClient = client
    }

    suspend fun answer(path: String, params: Map<String, String>, json: JsonObject?): Reply {
        val state = planner.uiState.value
        val language = AppLanguage.fromCode(state.prefs.appLanguageCode)
        read(path, params, state, language)?.let { return it }
        live(path, params, json, state, language)?.let { return it }
        if (path == "/api/import-sharecode") return takeIn(params["payload"].orEmpty().trim(), params["clientId"].orEmpty(), language)

        var known = false
        var message: String? = null
        onWindow {
            planner.consumeToast()
            known = change(path, params, json, planner.uiState.value, language)
            message = planner.toastEvent.value
        }
        if (!known) return error("Unknown API endpoint: $path", 404)
        changedBy(params["clientId"].orEmpty())
        return ok {
            put("version", revision())
            put("clientId", lastClient)
            put("activeTravelId", planner.uiState.value.activePlan?.id ?: -1)
            message?.let { put("message", it) }
        }
    }

    private suspend fun read(path: String, params: Map<String, String>, state: TravelUiState, language: AppLanguage): Reply? {
        val plan = state.activePlan
        val web = ShioriWebI18n.forLanguage(language)
        return when (path) {
            "/api/version" -> {
                val now = revision()
                val byWeb = now == lastWebRevision
                ok {
                    put("version", now)
                    put("clientId", lastClient)
                    put("hasExternalUpdate", !(byWeb && lastClient == params["clientId"]))
                    put("updateOrigin", if (byWeb) "web" else "android_app")
                    put("activeTravelId", plan?.id ?: -1)
                }
            }
            "/api/export.json" -> {
                plan ?: return error(web.errPlanNotFound, 404)
                Reply(200, JSON, CloudShareCodeManager.exportToJson(planner.buildPortableBundlesForPlans(listOf(plan.id)).first()), "family_shiori_${plan.id}.json")
            }
            "/api/export-multi.json" ->
                Reply(200, JSON, CloudShareCodeManager.exportMultiToJson(planner.buildPortableBundlesForPlans(state.plans.map { it.id })), "family_shiori_all.json")
            "/api/export-sharecode" -> {
                val plans = if (params["all"] == "1") state.plans.map { it.id } else listOfNotNull(plan?.id)
                if (plans.isEmpty()) return error(web.errNoPlansToShare)
                val code = CloudShareCodeManager.encodeMultiToShareString(planner.buildPortableBundlesForPlans(plans))
                ok { put("code", code); put("planCount", plans.size) }
            }
            "/api/export-calendar.ics" -> {
                plan ?: return error(web.errNoPlan, 404)
                Reply(200, "text/calendar; charset=utf-8", TripIcs.stops(plan, state.timeline) { "tl-${plan.id}-${it.id}@shiori" }, "shiori_${plan.id}.ics")
            }
            "/api/shiori-booklet" -> {
                val template = ShioriBookletTemplate.fromId(params["template"])
                val title = params["title"]?.trim().orEmpty()
                val snapshot = planner.buildActiveShioriSnapshot()
                val options = ShioriPrintOptions(
                    template = template,
                    paperSize = ShioriPaperSize.fromId(params["paper"]),
                    accentColorHex = params["accent"]?.trim()?.ifBlank { null } ?: template.defaultAccentHex,
                    customCoverTitle = title,
                    customTagline = params["tagline"]?.trim().orEmpty(),
                    inkSaverMonochrome = yes(params["inkSaver"])
                )
                val html = ShioriHtmlSanitizer.sanitize(ShioriPrintBookletEngine.generateHtml(snapshot, options, language), title.ifBlank { snapshot.plan.title }, language)
                Reply(200, "text/html; charset=utf-8", html, if (params["download"] == "1") "travel_shiori_${plan?.id ?: 0}.html" else null)
            }
            "/api/saved-shiori" -> ok {
                put("editions", buildJsonArray {
                    state.prefs.savedShioriEditions.forEach { ed ->
                        add(buildJsonObject {
                            put("id", ed.id); put("planId", ed.planId); put("title", ed.title); put("mode", ed.mode)
                            put("stylePrompt", ed.stylePrompt); put("htmlContent", ed.htmlContent)
                            put("createdAt", ed.createdAt); put("updatedAt", ed.updatedAt)
                        })
                    }
                })
            }
            "/api/ai-models" -> ok { put("models", buildJsonArray { AiPresetsCatalog.RECOMMENDED_MODELS.forEach { add(JsonPrimitive(it.id)) } }) }
            else -> null
        }
    }

    private suspend fun live(path: String, params: Map<String, String>, json: JsonObject?, state: TravelUiState, language: AppLanguage): Reply? {
        val plan = state.activePlan
        val web = ShioriWebI18n.forLanguage(language)
        return when (path) {
            "/api/live-weather" -> {
                suspend fun of(asked: String?, planned: String?): JsonElement {
                    val place = asked.asPlace().ifEmpty { planned.asPlace() }.ifEmpty { return JsonNull }
                    return SharedTravelApisService.fetchWeatherForLocation(place, language).getOrNull()?.let(::weather) ?: JsonNull
                }
                val home = of(params["home"], plan?.homeLocation)
                val there = of(params["dest"], plan?.destinations)
                ok { put("home", home); put("dest", there) }
            }
            "/api/live-currency" -> SharedTravelApisService.fetchLiveCurrencyRates(language).fold(
                { r -> ok { put("base", r.base); put("usd", r.usdRate); put("eur", r.eurRate); put("krw", r.krwRate); put("twd", r.twdRate); put("date", r.date) } },
                { error(it.message ?: web.errCurrencyFetch) }
            )
            "/api/live-pois" -> {
                val place = params["query"].asPlace().ifEmpty { plan?.destinations.asPlace() }
                val (lat, lon) = (if (place.isBlank()) null else SharedTravelApisService.geocodePlaceNominatim(place, language).getOrNull())
                    ?: return error(web.errPoiSearch)
                SharedTravelApisService.searchNearbyPoisOverpass(lat, lon, params["category"] ?: "all", language).fold(
                    { found ->
                        ok {
                            put("lat", lat); put("lon", lon)
                            put("pois", buildJsonArray {
                                found.forEach { p ->
                                    add(buildJsonObject { put("name", p.name); put("category", p.category); put("lat", p.latitude); put("lon", p.longitude); put("note", p.addressOrNote) })
                                }
                            })
                        }
                    },
                    { error(it.message ?: web.errPoiSearch) }
                )
            }
            "/api/live-wiki" -> {
                val query = params["query"]?.ifBlank { null } ?: plan?.destinations.asPlace().ifEmpty { null } ?: AppLocalization.stringsFor(language).extra.modalWikiDefaultQuery
                SharedTravelApisService.fetchWikipediaSummary(query, language).fold(
                    { w -> ok { put("title", w.title); put("extract", w.extract); put("pageUrl", w.pageUrl); put("thumbnailUrl", w.thumbnailUrl) } },
                    { error(it.message ?: web.errWikiFetch) }
                )
            }
            "/api/live-sky" -> {
                val (lat, lon) = plan?.destinations?.ifBlank { null }?.let { SharedTravelApisService.geocodePlaceNominatim(it, language).getOrNull() }
                    ?: return error(web.errNoPlan)
                val sky = SharedAstronomyEngine.fetchSkyReport(lat, lon, language)
                ok {
                    put("moonAgeDays", sky.moonAgeDays); put("illuminationPercent", sky.illuminationPercent)
                    put("phaseName", sky.phaseName); put("phaseEmoji", sky.phaseEmoji)
                    put("sunrise", sky.sunriseTime); put("sunset", sky.sunsetTime)
                    put("stargazingScore", sky.stargazingScore); put("isFromNetwork", sky.isFromNetwork)
                }
            }
            "/api/taxi-quotes" -> {
                val quotes = planner.buildTaxiQuotes(
                    params["origin"].orEmpty(), params["dest"].orEmpty(), (params["km"]?.toDoubleOrNull() ?: 4.5).coerceIn(1.0, 120.0), yes(params["childSeat"]), language
                )
                ok {
                    put("quotes", buildJsonArray {
                        quotes.forEach { q ->
                            add(buildJsonObject {
                                put("providerId", q.providerId); put("displayName", q.displayName); put("vehicleType", q.vehicleType)
                                put("estimatedFareJpy", q.estimatedFareJpy); put("estimatedMinutes", q.estimatedMinutes); put("areaNote", q.areaNote)
                                put("webFallbackUrl", q.webFallbackUrl); put("deepLinkUrl", q.deepLinkUrl)
                            })
                        }
                    })
                }
            }
            "/api/ai-chat" -> chat(params, web)
            "/api/ai-generate-shiori" -> booklet(planner.generateAiCodedShiori(params["stylePrompt"]?.trim().orEmpty(), ShioriPaperSize.fromId(params["paper"]), yes(params["inkSaver"])), web.errAiShioriGenFail)
            "/api/ai-refine-shiori" -> {
                val html = params["currentHtml"].orEmpty()
                val wish = params["refinementPrompt"]?.trim().orEmpty()
                if (html.isBlank() || wish.isBlank()) return error(web.errAiShioriRefineMissing)
                booklet(planner.refineAiCodedShiori(html, wish), web.errAiShioriRefineFail)
            }
            else -> null
        }
    }

    private suspend fun chat(params: Map<String, String>, web: WebStrings): Reply {
        val picture = params["imageBase64"]?.ifBlank { null }
        val prompt = params["prompt"]?.trim().orEmpty().ifBlank { if (picture != null) web.errAiPhotoDefaultPrompt else return error(web.errAiPromptRequired) }
        val before = planner.aiMessages.value.size
        var refused: String? = null
        onWindow {
            planner.consumeToast()
            planner.sendAiPrompt(prompt, picture)
            if (planner.aiMessages.value.size == before) refused = planner.toastEvent.value.orEmpty()
        }
        refused?.let { return error(it) }
        withTimeoutOrNull(300_000L) { planner.isAiThinking.first { !it } }
        val said = planner.aiMessages.value.drop(before).lastOrNull { !it.isUser } ?: return error(planner.aiErrorMessage.value ?: web.errAiPromptRequired)
        return ok {
            put("displayText", said.text)
            put("isLiveApi", said.isLiveApi)
            put("proposals", buildJsonArray {
                said.proposals.forEach { p ->
                    add(buildJsonObject {
                        put("type", p.type); put("day", p.day); put("time", p.time); put("title", p.title)
                        put("note", p.note); put("category", p.category); put("amount", p.amount)
                    })
                }
            })
        }
    }

    private fun booklet(made: com.example.service.AiCodedShioriResult, otherwise: String): Reply {
        if (!made.isSuccess) return error(made.errorMessage ?: otherwise)
        val stats = ShioriHtmlSanitizer.inspectStats(made.html)
        return ok {
            put("html", made.html); put("summary", made.summary)
            put("stats", buildJsonObject {
                put("lines", stats.lineCount); put("svgs", stats.svgCount); put("bytes", made.html.toByteArray().size); put("hasPrintCss", stats.hasPrintRules)
            })
        }
    }

    private suspend fun takeIn(raw: String, client: String, language: AppLanguage): Reply {
        val web = ShioriWebI18n.forLanguage(language)
        val bundles = when {
            raw.startsWith(CloudShareCodeManager.PREFIX) || raw.startsWith(CloudShareCodeManager.MULTI_PREFIX) -> CloudShareCodeManager.decodeAnyFromShareString(raw, language)
            raw.startsWith("{") -> CloudShareCodeManager.importAnyFromJson(raw, language)
            else -> CloudShareCodeManager.downloadAnyFromCloudRelay(raw, language)
        }.getOrElse { return error(it.message ?: web.msgShareImportFail) }
        onWindow { planner.importPortableBundles(bundles) }
        changedBy(client)
        return ok { put("version", revision()); put("message", web.msgShareImportOkFmt.fmt(bundles.size)) }
    }

    /** False when nothing of this name exists. */
    private fun change(path: String, params: Map<String, String>, json: JsonObject?, s: TravelUiState, language: AppLanguage): Boolean {
        fun text(name: String) = params[name]?.trim().orEmpty()
        val id = params["id"]?.toIntOrNull()
        val web = ShioriWebI18n.forLanguage(language)
        val strings = AppLocalization.stringsFor(language)
        when (path) {
            "/api/select-plan" -> s.plans.find { it.id == id }?.let { planner.selectPlan(it.id) }
            "/api/create-plan" -> planner.createTravelPlan(
                title = text("title"), destinations = text("destination"), days = text("days").ifBlank { strings.services.defaultPlanDays },
                transport = text("transport").ifBlank { web.defaultTransportBoth }, accommodation = text("accommodation"),
                reservationStatus = text("status").ifBlank { "計画中" }, startDateString = TripDates.tidy(text("startDate")),
                homeLocation = text("homeLocation"), memo = text("memo")
            )
            "/api/update-plan" -> s.activePlan?.let { p ->
                val start = params["startDate"]?.let { TripDates.tidy(it) } ?: p.startDateString
                planner.updateTravelPlan(
                    p.copy(
                        title = text("title").ifBlank { p.title }, destinations = params["destination"]?.trim() ?: p.destinations,
                        days = text("days").ifBlank { p.days }, transport = params["transport"]?.trim() ?: p.transport,
                        accommodation = params["accommodation"]?.trim() ?: p.accommodation, reservationStatus = params["status"]?.trim() ?: p.reservationStatus,
                        homeLocation = params["homeLocation"]?.trim() ?: p.homeLocation, startDateString = start,
                        year = start.take(4).ifBlank { p.year }, memo = params["memo"]?.trim() ?: p.memo
                    )
                )
            }
            "/api/delete-plan" -> (s.plans.find { it.id == id } ?: s.activePlan.takeIf { id == null })?.let(planner::deleteTravelPlan)
            "/api/create-blueprint" -> CatalogTranslationsB.localizedTripBlueprints(language).find { it.id == text("id") }?.let(planner::createPlanFromBlueprint)
            "/api/add-timeline" -> if (text("activity").isNotBlank()) planner.addTimelineItem(day(params), text("time").ifBlank { "10:00" }, text("activity"), text("note"))
            "/api/edit-timeline" -> s.timeline.find { it.id == id }?.let { stop ->
                planner.updateTimelineItem(
                    stop.copy(
                        day = params["day"]?.toIntOrNull()?.coerceIn(1, 99) ?: stop.day, time = text("time").ifBlank { stop.time },
                        activity = text("activity").ifBlank { stop.activity }, note = params["note"] ?: stop.note
                    )
                )
            }
            "/api/delete-timeline" -> s.timeline.find { it.id == id }?.let(planner::deleteTimelineItem)
            "/api/undo-timeline" -> planner.undoTimeline()
            "/api/redo-timeline" -> planner.redoTimeline()
            "/api/rainy-reroute" -> planner.applyRainyDayReroute()
            "/api/sort-timeline" -> planner.autoSortTimelineChronologically()
            "/api/save-shinkansen-seats" -> {
                val seats = (json?.get("seats") as? JsonObject)?.mapNotNull { (seat, who) ->
                    (who as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }?.let { seat to it }
                }?.toMap() ?: s.activePlan?.let { ShinkansenSeatCodec.parseSeats(it.routeJson) }.orEmpty().let { now ->
                    val seat = params["seatKey"].orEmpty()
                    val who = params["member"].orEmpty()
                    if (seat.isBlank()) now else if (who.isBlank() || now[seat] == who) now - seat else now + (seat to who)
                }
                planner.updateShinkansenSeats(seats)
            }
            "/api/add-checklist" -> if (text("name").isNotBlank()) planner.addChecklistItem(text("name"))
            "/api/toggle-checklist" -> s.checklist.find { it.id == id }?.let(planner::toggleChecklistItem)
            "/api/delete-checklist" -> s.checklist.find { it.id == id }?.let(planner::deleteChecklistItem)
            "/api/checklist-preset" -> planner.generateSmartChecklistTemplate(params["preset"].orEmpty())
            "/api/add-food" -> if (text("restaurant").isNotBlank()) planner.addFoodPlan(
                day(params), text("mealType").ifBlank { "昼食" }, text("restaurant"), text("time"), yes(params["reserved"]), text("note"), params["cost"]?.toLongOrNull() ?: 0L
            )
            "/api/toggle-food" -> s.foodPlans.find { it.id == id }?.let(planner::toggleFoodReserved)
            "/api/delete-food" -> s.foodPlans.find { it.id == id }?.let(planner::deleteFoodPlan)
            "/api/add-regional-gourmet" -> CatalogTranslationsC.localizedRegionalGourmets(language).find { it.id == text("id") }?.let { g ->
                planner.addFoodPlan(
                    1, g.category, "${g.name} (${g.stationOrSpot})", "", false,
                    strings.extra.foodAllergenFmt.fmt(g.allergens.joinToString { strings.localizeAllergen(it) }), g.priceYen.toLong()
                )
            }
            "/api/add-wish" -> if (text("name").isNotBlank()) planner.addWishPlace(
                text("name"), text("category").ifBlank { "観光" }, text("area"), (params["priority"]?.toIntOrNull() ?: 3).coerceIn(1, 5), text("note")
            )
            "/api/toggle-wish" -> s.wishPlaces.find { it.id == id }?.let(planner::toggleWishVisited)
            "/api/delete-wish" -> s.wishPlaces.find { it.id == id }?.let(planner::deleteWishPlace)
            "/api/adjust-onsen" -> planner.adjustOnsenCount(params["memberCode"].orEmpty(), params["bathType"].orEmpty(), params["delta"]?.toIntOrNull() ?: 0)
            "/api/add-bath-type" -> planner.addBathType(text("name"))
            "/api/delete-bath-type" -> planner.deleteBathType(params["name"].orEmpty())
            "/api/hydration-add" -> planner.addHydration(params["delta"]?.toIntOrNull() ?: 200)
            "/api/hydration-reset" -> planner.resetHydration()
            "/api/add-passport" -> if (text("name").isNotBlank()) {
                val normal = params["normalTemp"]?.toFloatOrNull() ?: 36.6f
                planner.saveChildPassport(
                    null,
                    ChildHealthPassport(
                        memberName = text("name"), ageLabel = text("age").ifBlank { web.defaultPassportUnset }, weightKg = params["weight"]?.toFloatOrNull() ?: 15f,
                        normalTempC = normal, latestTempC = params["latestTemp"]?.toFloatOrNull() ?: normal,
                        regularMedications = text("meds").ifBlank { web.defaultPassportNone }, allergiesNote = text("allergies").ifBlank { web.defaultPassportNone },
                        motionSicknessProne = yes(params["motion"])
                    )
                )
            }
            "/api/update-passport-temp" -> s.prefs.childPassports.find { it.memberName == params["name"] }?.let { child ->
                val next = params["temp"]?.toFloatOrNull() ?: (child.latestTempC + (params["delta"]?.toFloatOrNull() ?: 0f))
                planner.updateChildTemp(child.memberName, kotlin.math.round(next.coerceIn(34f, 42.5f) * 10f) / 10f)
            }
            "/api/add-rendezvous-spot" -> if (text("name").isNotBlank()) planner.addCustomRendezvousSpot(
                text("name"), params["lat"]?.toDoubleOrNull() ?: 0.0, params["lon"]?.toDoubleOrNull() ?: 0.0, text("note").ifBlank { web.defaultCustomSpotWebNote }
            )
            "/api/add-member" -> if (text("name").isNotBlank()) planner.addMember(
                text("name"), text("role").ifBlank { "家族" }, text("avatar").ifBlank { "avatar_member" }, text("colorHex").ifBlank { "#3B82F6" }
            )
            "/api/delete-member" -> s.members.find { it.code == params["code"] }?.let(planner::deleteMember)
            "/api/update-budget" -> s.activePlan?.let { p ->
                fun yen(name: String) = params[name]?.toLongOrNull() ?: 0L
                planner.updateBudget((s.budget ?: TravelBudget(travelId = p.id)).copy(
                    transportCost = yen("transport"), accommodationCost = yen("accom"), foodCost = yen("food"), souvenirCost = yen("souvenir"), otherCost = yen("other")
                ))
            }
            "/api/add-expense" -> (params["amount"]?.toLongOrNull() ?: 0L).takeIf { it > 0L && text("title").isNotBlank() }?.let { amount ->
                planner.addExpense(text("title"), amount, text("paidBy").ifBlank { s.members.firstOrNull()?.name ?: "家族" }, text("splitFor").ifBlank { "全員" }, text("category").ifBlank { "飲食" })
            }
            "/api/delete-expense" -> s.expenses.find { it.id == id }?.let(planner::deleteExpense)
            "/api/add-photo" -> {
                val uri = params["photoUri"].orEmpty()
                val fits = uri.length <= 4 * 1024 * 1024 && (Regex("^data:image/(jpeg|jpg|png|webp);base64,").containsMatchIn(uri) || uri.startsWith("https://"))
                if (fits) planner.addPhotoUri(uri) else planner.showToast(web.msgUnsupportedImage)
            }
            "/api/delete-photo" -> s.photos.find { it.id == id }?.let(planner::deletePhoto)
            "/api/toggle-bingo" -> params["index"]?.toIntOrNull()?.let(planner::toggleBingoCell)
            "/api/add-stamp" -> if (text("title").isNotBlank()) planner.addStamp(
                text("title"), text("category").ifBlank { strings.home.catSightseeing }, text("icon").ifBlank { "travel_onsen" }, text("byName").ifBlank { web.defaultWebUser }, text("memo")
            )
            "/api/delete-stamp" -> s.stamps.find { it.id == id }?.let(planner::deleteStamp)
            "/api/add-capsule" -> if (text("title").isNotBlank() && text("message").isNotBlank()) planner.addTimeCapsule(
                text("title"), (params["openYear"]?.toIntOrNull() ?: 2028).coerceIn(2025, 2100), text("author").ifBlank { strings.services.defaultRoleFamily }, text("message")
            )
            "/api/record-taxi" -> planner.recordTaxiBooking(
                TaxiProviderQuote(
                    providerId = text("provider").ifBlank { "GO" }, displayName = text("provider").ifBlank { "GO" }, vehicleType = text("vehicleType").ifBlank { web.defaultTaxiVehicle },
                    estimatedFareJpy = params["fare"]?.toLongOrNull() ?: 0L, estimatedMinutes = params["minutes"]?.toIntOrNull() ?: 0, areaNote = "", packageName = "",
                    isAppInstalled = false, deepLinkUrl = "", webFallbackUrl = params["webUrl"].orEmpty()
                ),
                text("origin").ifBlank { web.walletTaxiOriginHint }, text("dest").ifBlank { web.walletTaxiDestHint }, yes(params["childSeat"])
            )
            "/api/add-sticky" -> if (text("content").isNotBlank()) planner.addStickyNote(
                text("author").ifBlank { strings.services.defaultRoleFamily }, text("content"), params["color"] ?: "#FEF08A", text("emoji").ifBlank { "pin" }
            )
            "/api/delete-sticky" -> s.stickyNotes.find { it.id == id }?.let(planner::deleteStickyNote)
            "/api/add-room" -> if (text("members").isNotBlank()) planner.addRoomAllocation(
                text("roomNumber").ifBlank { "101" }, text("roomName").ifBlank { strings.services.defaultRoomName }, text("members"), text("note")
            )
            "/api/delete-room" -> s.roomAllocations.find { it.id == id }?.let(planner::deleteRoomAllocation)
            "/api/send-chat" -> if (text("message").isNotBlank()) planner.sendChatMessage(text("sender").ifBlank { web.defaultWebUser }, text("message"))
            "/api/add-invite" -> if (text("contact").isNotBlank()) planner.addInvite(text("contact"), text("role").ifBlank { "家族" }, text("permission").ifBlank { "編集可能" })
            "/api/redeem-invite" -> planner.redeemInviteCode(params["code"].orEmpty())
            "/api/delete-invite" -> s.invites.find { it.id == id }?.let(planner::deleteInvite)
            "/api/switch-account" -> if (s.accounts.any { it.id == params["id"] }) planner.switchActiveAccount(params["id"].orEmpty())
            "/api/save-account" -> planner.addOrUpdateAccount(
                id = text("id").ifBlank { null }, username = text("username"), familyRole = text("role").ifBlank { "家族" }, avatar = text("avatar").ifBlank { "avatar_fox" },
                preferences = text("preferences"), isAdmin = yes(params["isAdmin"]), pinCode = text("pinCode").take(8), colorHex = text("colorHex").ifBlank { "#FF6F91" }
            )
            "/api/delete-account" -> if (s.accounts.size > 1) planner.deleteLocalAccount(params["id"].orEmpty())
            "/api/customize", "/api/update-settings" -> settings(params, s)
            "/api/toggle-extension" -> if (text("id").isNotBlank()) planner.toggleExtension(text("id"))
            "/api/add-sticker" -> if (text("sticker").isNotBlank()) planner.addCustomSticker(text("sticker"))
            "/api/ai-config" -> planner.updateAiConfig(
                AiPresetsCatalog.DEFAULT_MODEL, text("persona").ifBlank { s.prefs.aiPersona }, (params["temp"]?.toFloatOrNull() ?: s.prefs.aiTemperature).coerceIn(0f, 1.3f),
                params["killSwitch"]?.let(::yes) ?: s.prefs.aiKillSwitchActive
            )
            "/api/ai-add-memory" -> if (text("key").isNotBlank() && text("value").isNotBlank()) planner.addAgentMemory(text("category").ifBlank { "FAMILY_PREFERENCE" }, text("key"), text("value"))
            "/api/ai-delete-memory" -> s.agentMemories.find { it.id == id }?.let(planner::deleteAgentMemory)
            "/api/ai-apply-proposals" -> planner.applyAiProposals(
                (json?.get("proposals") as? JsonArray).orEmpty().mapNotNull { row ->
                    fun of(name: String) = ((row as? JsonObject)?.get(name) as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
                    if (of("title").isBlank()) null else AiActionProposal(
                        type = of("type"), day = of("day").toIntOrNull() ?: 1, time = of("time").ifBlank { "12:00" }, title = of("title"), note = of("note"),
                        category = of("category"), amount = (of("amount").toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    )
                }
            )
            "/api/save-shiori" -> if (params["html"].orEmpty().isNotBlank()) {
                val title = text("title").ifBlank { strings.appTitle }
                planner.saveShioriEdition(
                    title, if (text("mode").equals("AI_CODED", ignoreCase = true)) "AI_CODED" else "TEMPLATE", text("stylePrompt"),
                    ShioriHtmlSanitizer.sanitize(params["html"].orEmpty(), title, language)
                )
            }
            "/api/delete-shiori" -> planner.deleteShioriEdition(text("id"))
            "/api/deduplicate" -> planner.deduplicateCurrentTrip()
            else -> return false
        }
        return true
    }

    private fun settings(params: Map<String, String>, s: TravelUiState) {
        val p = s.prefs
        if (listOf("title", "color", "template", "stickersCsv").any { it in params }) planner.updateShioriConfig(
            params["template"]?.toIntOrNull() ?: p.shioriTemplateId, params["color"] ?: p.shioriThemeColor, params["title"] ?: p.shioriCustomTitle, params["stickersCsv"] ?: p.shioriStickersCsv
        )
        params["themeId"]?.let { id -> ExpressiveThemeId.entries.find { it.name == id }?.let(planner::setTheme) }
        params["darkMode"]?.let { planner.setDarkMode(yes(it)) }
        params["oledBlack"]?.let { planner.setOledBlack(yes(it)) }
        params["flowingGradients"]?.let { planner.setFlowingGradients(yes(it), params["gradientSpeed"]?.toFloatOrNull() ?: p.gradientFlowSpeed) }
        params["hapticsEnabled"]?.let { planner.setHapticsEnabled(yes(it)) }
        params["fontScale"]?.toFloatOrNull()?.let { planner.setFontScale(it.coerceIn(0.85f, 1.3f)) }
        params["fullCloudAutoSave"]?.let { planner.setFullCloudAutoSaveEnabled(yes(it)) }
        params["appLanguage"]?.let { planner.setAppLanguage(AppLanguage.fromCode(it)) }
    }

    private fun weather(w: WeatherForecastData) = buildJsonObject {
        put("locationName", w.locationName); put("tempC", w.temperatureCelsius); put("maxTempC", w.maxTempCelsius); put("minTempC", w.minTempCelsius)
        put("rainProb", w.precipitationProbPercent); put("description", w.description); put("emoji", w.emoji); put("isFromCache", w.isFromCache)
    }

    private fun day(params: Map<String, String>) = (params["day"]?.toIntOrNull() ?: 1).coerceIn(1, 99)
    private fun yes(value: String?) = value == "1" || value == "true" || value == "on"
    private fun ok(more: JsonObjectBuilder.() -> Unit) = Reply(200, JSON, buildJsonObject { put("ok", true); more() }.toString())
    private fun error(message: String, status: Int = 400) = Reply(status, JSON, buildJsonObject { put("ok", false); put("error", message) }.toString())

    private fun onWindow(work: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) work() else SwingUtilities.invokeAndWait(work)
    }

    private companion object {
        const val JSON = "application/json; charset=utf-8"
    }
}
