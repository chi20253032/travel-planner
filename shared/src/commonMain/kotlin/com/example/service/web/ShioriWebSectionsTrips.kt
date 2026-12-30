package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeAllergen
import com.example.core.i18n.localizeBathType
import com.example.core.i18n.localizeCrowdSpotCategory
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeRole
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformUrlEncode
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.TravelCatalogs
import com.example.domain.TripDay
import com.example.domain.MeetingPlaces
import com.example.domain.TripAnalyticsEngine
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.core.i18n.SaidText
import com.example.service.web.ShioriWebUiHelpers.field
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon
import com.example.service.web.ShioriWebUiHelpers.waveProgressBar

internal object ShioriWebSectionsTrips {

    fun buildItineraryTab(state: ShioriWebRenderState): String {
        val dayName = SaidText.say("何日目", state.language)
        val timeName = SaidText.say("時刻", state.language)
        val s = state.strings
        val w = state.web
        val days = state.timeline.map { it.day }.distinct().sorted()
        val dayFilterButtons = (listOf(0) + days).joinToString("") { d ->
            val label = if (d == 0) w.poiAll else s.itinerary.dayLabelFmt.fmt(d)
            val cls = if (d == 0) "chip-btn day-filter active" else "chip-btn day-filter"
            """<button type="button" class="$cls" onclick="filterTimelineDay($d, this)">${esc(label)}</button>"""
        }

        val timelineIssues = TripAnalyticsEngine.detectTimelineIssues(state.timeline)
        val conflictIds = timelineIssues.flatMap { listOf(it.firstId, it.secondId) }.toSet()
        val isChronoSorted = TripAnalyticsEngine.isTimelineChronologicallySorted(state.timeline)
        val diagBannerHtml = if (timelineIssues.isNotEmpty() || (!isChronoSorted && state.timeline.size > 1)) {
            val msg = buildString {
                if (timelineIssues.isNotEmpty()) append(w.tlConflictWarnFmt.fmt(timelineIssues.size))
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
                val searchText = esc("${item.activity} ${item.note} Day$day ${s.itinerary.dayLabelFmt.fmt(day)} ${item.time}".lowercase())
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
                            <span class="time-pill">${esc(s.itinerary.dayLabelFmt.fmt(day))} ${esc(item.time)}</span>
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
                            ${field(dayName, """<input name="day" type="number" min="1" value="${item.day}" style="max-width:74px" required />""")}
                            ${field(timeName, """<input name="time" ${if (Regex("[0-2][0-9]:[0-5][0-9]").matches(item.time)) "type=\"time\"" else ""} value="${esc(item.time)}" style="max-width:120px" required />""")}
                            <input name="activity" value="${esc(item.activity)}" required />
                            <input name="note" value="${esc(item.note)}" placeholder="${esc(w.tlEditNoteHint)}" />
                            <button type="submit">${esc(w.saveShort)}</button>
                            <button type="button" class="chip-btn" onclick="toggleEditTimeline(${item.id})">${esc(s.close)}</button>
                        </form>
                    </div>
                </div>
                """.trimIndent()
            }.joinToString("")
            """<div class="timeline-day-group" data-day="$day"><h3 class="day-heading">${svgIcon("calendar", 15)} ${esc(s.itinerary.dayLabelFmt.fmt(day))} (${esc(w.countItemsFmt.fmt(items.size))})</h3>$rows</div>"""
        }.ifBlank { """<p class="empty">${esc(w.tlEmpty)}</p>""" }

        val savedSeats = ShinkansenSeatCodec.parseSeats(state.plan.routeJson)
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
            """<button type="button" class="$cls" onclick="selectShinkansenCar(${car.carNumber}, '${esc(car.carType)}', '${esc(car.highlightNote)}', '${esc(badges)}', this)">${esc(w.carNumFmt.fmt(car.carNumber))}</button>"""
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
                <div class="meta">${esc(a.parkCategory)} | ${esc(w.heightWaitFmt.fmt(a.currentWaitMinutes))} | ${esc(w.heightBestFmt.fmt(a.bestTimeSlot))}</div>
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
                            <span class="badge-count">${esc(w.countItemsFmt.fmt(state.timeline.size))}</span>
                        </div>
                    </div>
                    $diagBannerHtml
                    <div class="chips" style="margin-bottom:10px;">$dayFilterButtons</div>
                    $timelineHtml
                    <form class="add-form ajax-form" action="/api/add-timeline" method="post">
                        ${field(dayName, """<input name="day" type="number" min="1" value="1" style="max-width:74px" required />""")}
                        ${field(timeName, """<input name="time" type="time" value="12:00" style="max-width:120px" required />""")}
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
                        <strong>${esc(w.carNumFmt.fmt(defaultCar11.carNumber))} (${esc(defaultCar11.carType)})</strong><br/>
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
        val foodHtml = com.example.domain.MealGuard.inOrder(state.foodPlans).joinToString("") { food ->
            val resvLabel = if (food.isReserved) "${svgIcon("dot_green", 12)} ${esc(s.extra.foodReservedChip)}" else "${svgIcon("dot_amber", 12)} ${esc(s.extra.foodUnreservedChip)}"
            val mealLabel = s.localizeMealType(food.mealType)
            val searchText = esc("${food.restaurantName} ${food.mealType} $mealLabel ${food.note}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <span class="time-pill">${esc(s.itinerary.dayLabelFmt.fmt(food.day))} ${esc(mealLabel)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(food.restaurantName)}</div>
                    <div class="row-note">${if (food.time.isNotBlank()) esc(food.time) + " " else ""}${esc(food.note)}${if (food.cost > 0) " (${esc(w.foodCostFmt.fmt(food.cost))})" else ""}</div>
                </div>
                <a class="chip-btn ajax-action" href="/api/toggle-food?id=${food.id}">$resvLabel</a>
                <a class="del-btn ajax-action" href="/api/delete-food?id=${food.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.foodEmpty)}</p>""" }

        val allergens = listOf("卵", "乳", "小麦", "えび", "かに", "そば", "落花生")
        val allergenChips = allergens.joinToString("") { al ->
            val label = w.allergenExcludeFmt.fmt(s.localizeAllergen(al))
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
                    <span class="badge-count">¥${g.priceYen.formatGrouped()}</span>
                </div>
                <div class="row-title">${esc(g.name)}</div>
                <div class="meta">${svgIcon("pin", 13)} ${esc(g.stationOrSpot)} | ${esc(s.food.gourmetKidsSafe)} (${g.kidFriendlyStars}/5)</div>
                <div class="chips" style="margin-top:0;">
                    <span class="chip">${esc(s.extra.foodShelfLifeDaysFmt.fmt(g.shelfLifeDays))}</span>
                    <span class="chip">${esc(s.extra.foodAllergenFmt.fmt(localizedAllergens))}</span>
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
                        <span class="badge-count">${esc(w.countItemsFmt.fmt(state.foodPlans.size))}</span>
                    </div>
                    $foodHtml
                    <form class="add-form ajax-form" action="/api/add-food" method="post">
                        ${field(SaidText.say("何日目", state.language), """<input name="day" type="number" min="1" value="1" style="max-width:74px" />""")}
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
                        <span class="badge-count">${esc(s.itinerary.packingCompletedFmt.fmt(checklistDone, state.checklist.size))} (${checklistPct}%)</span>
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
                ageLabel = state.strings.extra.careAgeYearsFmt.fmt(6),
                weightKg = 21.0f,
                normalTempC = 36.6f,
                latestTempC = 36.5f,
                regularMedications = none,
                allergiesNote = none,
                motionSicknessProne = true
            ),
            ChildHealthPassport(
                memberName = "Himari",
                ageLabel = state.strings.extra.careAgeYearsFmt.fmt(3),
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
        val known = MeetingPlaces.known(state.prefsState.customRendezvousSpots, state.timeline, TripDay.current(state.plan, state.timeline))
        val allSpots = known + state.prefsState.customRendezvousSpots.filterNot(MeetingPlaces::isKnown) + localizedDefaultSpots
        // Without one place whose position is known there is nothing to show on the round map.
        val hasPlaces = known.isNotEmpty()
        val spotsJson = buildString {
            append("[")
            known.forEachIndexed { i, sp ->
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
                    <div class="row-note">${esc(sp.note)}${if (MeetingPlaces.isKnown(sp)) " (${sp.latitude.formatDecimal(4)}, ${sp.longitude.formatDecimal(4)})" else ""}</div>
                </div>
            </div>
            """.trimIndent()
        }

        val hydMl = state.prefsState.hydrationMl
        val hydTarget = state.prefsState.hydrationTargetMl.coerceAtLeast(500)
        val hydPct = (hydMl * 100 / hydTarget).coerceIn(0, 100)

        val effectiveBathTypes = state.bathTypes.ifEmpty { listOf("内湯", "露天") }
        val bathTagsHtml = effectiveBathTypes.joinToString("") { bt ->
            val enc = platformUrlEncode(bt)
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
                    val encType = platformUrlEncode(bathType)
                    val encCode = platformUrlEncode(member.code)
                    """
                    <div class="bath-pill">
                        <span>${esc(s.localizeBathType(bathType))}: <strong>${esc(w.onsenTimesFmt.fmt(cnt))}</strong></span>
                        <a class="step-btn ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=-1">-1</a>
                        <a class="step-btn step-plus ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=1">+1</a>
                    </div>
                    """.trimIndent()
                }
                """
                <div class="glass-row" style="flex-direction:column;align-items:stretch;">
                    <div style="display:flex;justify-content:space-between;align-items:center;">
                        <div class="row-title">${svgIcon(member.avatar, 15)} ${esc(member.name)}</div>
                        <span class="badge-count">${esc(w.onsenTotalFmt.fmt(total))}</span>
                    </div>
                    <div class="bath-grid">$pills</div>
                </div>
                """.trimIndent()
            }
        }

        val passports = state.prefsState.childPassports.ifEmpty { defaultPassportsForLanguage(state) }
        val passportsHtml = passports.joinToString("") { p ->
            val encName = platformUrlEncode(p.memberName)
            val isFever = p.latestTempC >= 37.5f
            val tempColor = if (isFever) "#ef4444" else "#10b981"
            val meds = if (p.regularMedications == "なし") w.defaultPassportNone else p.regularMedications
            val allergies = if (p.allergiesNote == "なし") w.defaultPassportNone else p.allergiesNote
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div class="row-title">${svgIcon("heart", 16, tempColor)} ${esc(p.memberName)} (${esc(p.ageLabel)} / ${p.weightKg}kg)</div>
                    <span class="badge-count" style="color:$tempColor;">${p.latestTempC.formatDecimal(1)}℃</span>
                </div>
                <div class="meta">${esc(s.extra.careTempFmt.fmt(p.normalTempC))} | ${esc(s.extra.careMedsAllergyFmt.fmt("$meds / $allergies"))}</div>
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
            val encCode = platformUrlEncode(m.code)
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
                        <button type="button" class="chip-btn with-place" onclick="startCrowdRadar()">${esc(s.toolsGames.crowdLiveGpsBtn)}</button>
                    </div>
                    <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
                        <button type="button" id="sosWhistleBtn" class="danger-btn" onclick="toggleSosWhistle()">${svgIcon("bell", 15)} ${esc(s.care.whistleBtn)}</button>
                        <button type="button" id="sosStrobeBtn" class="chip-btn" onclick="toggleSosStrobe()">${svgIcon("sun", 15)} ${esc(s.care.flashOn)}</button>
                    </div>
                    ${if (!hasPlaces) "" else """<div class="canvas-box" style="max-width:340px;margin:0 auto 12px auto;">
                        <canvas id="crowdRadarCanvas" class="interactive-canvas" width="320" height="320" data-spots='${spotsJson}'></canvas>
                    </div>
                    <div id="crowdRadarStatus" class="meta" style="text-align:center;margin-bottom:10px;">${esc(w.crowdRadarInit)}</div>"""}
                    $spotsListHtml
                    <form class="add-form ajax-form" action="/api/add-rendezvous-spot" method="post">
                        <input name="name" placeholder="${esc(w.crowdSpotNameHint)}" required />
                        <input name="note" placeholder="${esc(w.crowdSpotNoteHint)}" />
                        <input type="hidden" name="lat" id="crowdSpotLat" />
                        <input type="hidden" name="lon" id="crowdSpotLon" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>
            </div>

            <div id="sub-hydration_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("water", 32)} ${esc(s.care.hydrationCardTitle)}</h2>
                        <span class="badge-count">${esc(w.hydUnitFmt.fmt(hydMl, hydTarget, hydPct))}</span>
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
                        <span class="badge-count">${esc(w.onsenTypesCountFmt.fmt(effectiveBathTypes.size))}</span>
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
                            ${field(w.passportWeightHint, """<input name="weight" type="number" step="0.5" style="max-width:95px" />""")}
                            ${field(w.passportTempHint, """<input name="normalTemp" type="number" step="0.1" value="36.6" style="max-width:95px" />""")}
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
