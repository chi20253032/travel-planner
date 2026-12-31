package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizeWishCategory
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformCurrentYear
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.domain.TripAnalyticsEngine
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.core.i18n.SaidText
import com.example.service.web.ShioriWebUiHelpers.field
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon

object ShioriWebTools {

    private fun defaultCapsulesForLanguage(state: ShioriWebRenderState): List<TimeCapsuleEntry> {
        val eff = AppLanguage.resolveEffective(state.language)
        if (eff == AppLanguage.JA) return TravelCatalogs.defaultCapsules
        return when (eff) {
            AppLanguage.EN -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "Our First Family Trip Together",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "When the kids grow a little bigger, let's come back and soak in the same hot spring again!",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.ZH_CN -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "全家的第一次箱根亲子之旅",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "等孩子们长大一点，我们再来一起泡一次同样的温泉吧！",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.ZH_TW -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "全家的第一次箱根親子之旅",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "等孩子長大一點後，我們再一起來泡同樣的溫泉吧！",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.KO -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "우리 가족 첫 하코네 여행",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "아이들이 조금 더 크면 같은 온천에 다시 함께 오자!",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.ES -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "Nuestro primer gran viaje en familia",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "Cuando los peques crezcan, volvamos juntos a disfrutar estas aguas termales.",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.FR -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "Notre premier grand voyage en famille",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "Quand les enfants auront grandi, revenons ensemble profiter du même onsen !",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            AppLanguage.DE -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "Unsere erste gemeinsame Familienreise",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "Wenn die Kinder größer sind, kommen wir wieder gemeinsam in diese Therme!",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
            else -> listOf(
                TimeCapsuleEntry(
                    id = "cap_1",
                    title = "Nossa primeira viagem em família",
                    targetOpenYear = 2028,
                    author = "${state.strings.care.roleDad} & ${state.strings.care.roleMom}",
                    message = "Quando as crianças crescerem, vamos voltar juntos para aproveitar estas termas!",
                    memorySummary = state.plan.title,
                    createdAt = "2026-11-12"
                )
            )
        }
    }

    internal fun languageOptionsHtml(selectedCode: String): String {
        val current = AppLanguage.fromCode(selectedCode)
        return AppLanguage.entries.joinToString("") { opt ->
            val sel = if (opt == current) " selected" else ""
            """<option value="${esc(opt.code)}"$sel>${esc(opt.nativeLabel)}</option>"""
        }
    }

    fun buildWalletTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val budget = state.budget
        val totalBudget = budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L
        val actualExpenseTotal = com.example.domain.Settlement.costs(state.expenses).sumOf { it.amount }
        val budgetSegments = TripAnalyticsEngine.buildBudgetSegments(budget, state.language)
        val budgetBarHtml = if (budgetSegments.isNotEmpty()) {
            val segDivs = budgetSegments.joinToString("") { seg ->
                val hex = "#${(seg.colorHex and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')}"
                val pct = (seg.ratio * 100f).coerceAtLeast(2f)
                """<div class="budget-seg" style="width:${pct.formatDecimal(1)}%;background:$hex;" title="${esc(seg.label)} ¥${seg.amount.formatGrouped()}"></div>"""
            }
            val legendItems = budgetSegments.joinToString("") { seg ->
                val hex = "#${(seg.colorHex and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')}"
                val pctInt = kotlin.math.round(seg.ratio * 100f).toInt()
                """<span class="budget-legend-item"><span class="budget-swatch" style="background:$hex;"></span>${esc(seg.label)} ${pctInt}%</span>"""
            }
            val overNote = if (totalBudget > 0L && actualExpenseTotal > totalBudget) {
                """<span class="conflict-pill" style="margin-left:auto;">${esc(w.walletOverFmt.fmt(actualExpenseTotal - totalBudget))}</span>"""
            } else ""
            """
            <div class="budget-stack-bar" role="img" aria-label="${esc(w.walletBarAria)}">$segDivs</div>
            <div class="budget-legend">$legendItems $overNote</div>
            """.trimIndent()
        } else ""
        val defaultPayer = state.members.firstOrNull()?.name ?: s.collab.defaultRole

        val settlementHtml = if (state.settlementSummary.payments.isNotEmpty()) {
            val rows = state.settlementSummary.payments.joinToString("") { p ->
                """
                <tr>
                    <td>${esc(p.fromMember)}</td>
                    <td>${svgIcon("arrow_right", 14)}</td>
                    <td><strong>${esc(p.toMember)}</strong></td>
                    <td class="amt">¥${p.amount.formatGrouped()}</td>
                </tr>
                """.trimIndent()
            }
            """
            <div class="settlement-box">
                <div style="font-weight:800;margin-bottom:6px;">${svgIcon("scale", 15)} ${esc(s.wallet.settlementRouteLabel)} (¥${state.settlementSummary.totalExpense.formatGrouped()})</div>
                <table class="settle-table"><tbody>$rows</tbody></table>
            </div>
            """.trimIndent()
        } else ""

        val expensesHtml = state.expenses.joinToString("") { exp ->
            val localizedCat = s.localizeExpenseCategory(exp.category)
            val searchText = esc("${exp.title} ${exp.paidByMember} $localizedCat".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <span class="time-pill">${esc(localizedCat)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(exp.title)} — ¥${exp.amount.formatGrouped()}</div>
                    <div class="row-note">${esc(w.walletPaidByFmt.fmt(exp.paidByMember, exp.date))}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/delete-expense?id=${exp.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.wallet.emptyExpenseSub)}</p>""" }

        val taxiHistoryHtml = state.taxiBookings.joinToString("") { b ->
            val seatText = if (b.hasChildSeat) w.walletTaxiChildSeat else s.extra.taxiVehicleStandard
            val etaStr = s.extra.modalTaxiQuoteEtaFmt.fmt(b.estimatedMinutes)
            """
            <div class="glass-row">
                <span class="time-pill">${esc(b.provider)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(b.origin)} → ${esc(b.destination)} ${if (b.estimatedFareJpy > 0) "(~¥${b.estimatedFareJpy.formatGrouped()})" else ""}</div>
                    <div class="row-note">${esc(b.vehicleType)} / ${esc(etaStr)} / ${esc(seatText)}</div>
                </div>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.walletTaxiEmpty)}</p>""" }

        val photosHtml = state.photos.joinToString("") { ph ->
            """
            <div class="photo-card">
                <img src="${esc(ph.photoUri)}" alt="${esc(w.walletPhotoAlt)}" onclick="openLightbox(this.src)" />
                <button type="button" class="photo-del" onclick="apiAction('/api/delete-photo?id=${ph.id}', '${esc(w.deleteShort)}')">${esc(w.deleteShort)}</button>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.walletPhotoEmpty)}</p>""" }

        val rawBingoItems = state.prefsState.bingoItems.ifEmpty { TravelCatalogs.cleanBingoItems }
        val bingoItems = CatalogTranslationsC.localizedBingoItems(rawBingoItems, state.language)
        val completedSet = bingoItems.filter { it.isCompleted }.map { it.index }.toSet()
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        val completedLines = lines.count { line -> line.all { it in completedSet } }
        val bingoCellsHtml = bingoItems.sortedBy { it.index }.joinToString("") { cell ->
            val cls = if (cell.isCompleted) "bingo-cell done" else "bingo-cell"
            val ptsText = if (cell.isCompleted) w.walletBingoDoneFmt.fmt(cell.bonusPoints) else "+${cell.bonusPoints}pt"
            """
            <a class="$cls ajax-action" href="/api/toggle-bingo?index=${cell.index}">
                ${svgIcon(cell.emoji, 22)}
                <div style="font-size:0.78rem;font-weight:800;">${esc(cell.title)}</div>
                <span class="badge-count">${esc(ptsText)}</span>
            </a>
            """.trimIndent()
        }

        val stampsHtml = state.stamps.joinToString("") { st ->
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div class="row-title">${svgIcon(st.stampIcon, 18, st.colorHex)} ${esc(st.title)}</div>
                    <a class="del-btn ajax-action" href="/api/delete-stamp?id=${st.id}">${esc(w.deleteShort)}</a>
                </div>
                <div class="meta">${esc(s.localizeWishCategory(st.spotCategory))} | ${esc(w.walletStampByFmt.fmt(st.stampedByName))}</div>
                ${if (st.memo.isNotBlank()) """<div class="row-note">${esc(st.memo)}</div>""" else ""}
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.webNoItems)}</p>""" }

        val capsules = state.prefsState.timeCapsules.ifEmpty { defaultCapsulesForLanguage(state) }
        val currentYear = platformCurrentYear()
        val capsulesHtml = capsules.joinToString("") { cap ->
            val isUnlocked = currentYear >= cap.targetOpenYear
            val badge = if (isUnlocked) w.walletCapsuleUnlocked else w.walletCapsuleWaitFmt.fmt(cap.targetOpenYear - currentYear)
            val yearBadge = w.walletCapsuleYearFmt.fmt(cap.targetOpenYear)
            val authorLine = w.walletCapsuleAuthorFmt.fmt(cap.author, cap.createdAt)
            val lockedPrefix = w.walletCapsuleLockedFmt.fmt(cap.targetOpenYear)
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${svgIcon(if (isUnlocked) "capsule" else "lock", 16)} ${esc(cap.title)}</div>
                    <span class="badge-count">${esc(badge)} (${esc(yearBadge)})</span>
                </div>
                <div class="meta">${esc(authorLine)} | ${esc(cap.memorySummary)}</div>
                <div class="settlement-box">${if (isUnlocked) esc(cap.message) else esc(lockedPrefix.trim().trimEnd(':', '：'))}</div>
            </div>
            """.trimIndent()
        }

        return """
        <div id="tab-wallet" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="budget_sub" onclick="switchSubTab('wallet','budget_sub',this)">${svgIcon("wallet", 14)} ${esc(s.wallet.subTabBudget)}</button>
                <button type="button" class="subtab-btn" data-sub="photos_sub" onclick="switchSubTab('wallet','photos_sub',this)">${svgIcon("camera", 14)} ${esc(s.wallet.subTabPhotos)}</button>
                <button type="button" class="subtab-btn" data-sub="stamps_sub" onclick="switchSubTab('wallet','stamps_sub',this)">${svgIcon("stamp", 14)} ${esc(s.wallet.subTabStamps)}</button>
                <button type="button" class="subtab-btn" data-sub="capsule_sub" onclick="switchSubTab('wallet','capsule_sub',this)">${svgIcon("capsule", 14)} ${esc(s.wallet.subTabCapsule)}</button>
            </div>

            <div id="sub-budget_sub" class="subtab-panel active">
                <div class="bento-grid">
                    <section id="sec-budget" class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("wallet", 32)} ${esc(s.wallet.budgetSummaryTitle)}</h2>
                            <span class="badge-count">${esc(w.walletPlanActualFmt.fmt(totalBudget, actualExpenseTotal))}</span>
                        </div>
                        $budgetBarHtml
                        <div class="chips">
                            <span class="chip">${svgIcon("train", 14)} ${esc(s.wallet.transportLabel)} ¥${(budget?.transportCost ?: 0).formatGrouped()}</span>
                            <span class="chip">${svgIcon("hotel", 14)} ${esc(s.wallet.lodgingLabel)} ¥${(budget?.accommodationCost ?: 0).formatGrouped()}</span>
                            <span class="chip">${svgIcon("food", 14)} ${esc(s.wallet.foodLabel)} ¥${(budget?.foodCost ?: 0).formatGrouped()}</span>
                            <span class="chip">${svgIcon("gift", 14)} ${esc(s.wallet.souvenirLabel)} ¥${(budget?.souvenirCost ?: 0).formatGrouped()}</span>
                            <span class="chip">${svgIcon("receipt", 14)} ${esc(s.localizeExpenseCategory("その他"))} ¥${(budget?.otherCost ?: 0).formatGrouped()}</span>
                        </div>
                        <form class="add-form ajax-form" action="/api/update-budget" method="post">
                            ${field(s.wallet.transportLabel, """<input name="transport" type="number" min="0" value="${budget?.transportCost ?: 0}" style="max-width:110px" />""")}
                            ${field(s.wallet.lodgingLabel, """<input name="accom" type="number" min="0" value="${budget?.accommodationCost ?: 0}" style="max-width:110px" />""")}
                            ${field(s.wallet.foodLabel, """<input name="food" type="number" min="0" value="${budget?.foodCost ?: 0}" style="max-width:110px" />""")}
                            ${field(s.wallet.souvenirLabel, """<input name="souvenir" type="number" min="0" value="${budget?.souvenirCost ?: 0}" style="max-width:110px" />""")}
                            ${field(s.localizeExpenseCategory("その他"), """<input name="other" type="number" min="0" value="${budget?.otherCost ?: 0}" style="max-width:110px" />""")}
                            <button type="submit">${esc(w.walletUpdateBudget)}</button>
                        </form>
                        $settlementHtml
                        <h3 class="day-heading">${svgIcon("receipt", 15)} ${esc(s.wallet.splitBillTitle)}</h3>
                        $expensesHtml
                        <form class="add-form ajax-form" action="/api/add-expense" method="post">
                            <input name="title" placeholder="${esc(w.walletExpTitleHint)}" required />
                            <input name="amount" type="number" min="1" placeholder="${esc(w.walletExpAmtHint)}" style="max-width:120px" required />
                            <input name="paidBy" value="${esc(defaultPayer)}" placeholder="${esc(w.walletExpPayerHint)}" style="max-width:100px" />
                            <select name="category" class="select-input" aria-label="${esc(w.walletExpCatHint)}">
                                <option value="飲食">${esc(s.wallet.expCatFood)}</option>
                                <option value="交通">${esc(s.wallet.expCatTransport)}</option>
                                <option value="宿泊">${esc(s.wallet.expCatLodging)}</option>
                                <option value="観光">${esc(s.wallet.expCatSightseeing)}</option>
                                <option value="お土産">${esc(s.wallet.expCatSouvenir)}</option>
                                <option value="その他">${esc(s.localizeExpenseCategory("その他"))}</option>
                            </select>
                            <button type="submit">${esc(w.walletExpBtn)}</button>
                        </form>
                    </section>

                    <section class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("car", 32)} ${esc(w.walletTaxiHeader)}</h2>
                            <button type="button" class="primary-btn" onclick="loadTaxiQuotes()">${esc(w.walletTaxiCompare)}</button>
                        </div>
                        <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                            <input id="taxiOriginInput" value="${esc(state.plan.homeLocation.ifBlank { w.walletTaxiOriginHint })}" placeholder="${esc(w.walletTaxiOriginHint)}" />
                            <input id="taxiDestInput" value="${esc(state.plan.destinations.ifBlank { w.walletTaxiDestHint })}" placeholder="${esc(w.walletTaxiDestHint)}" />
                            ${field(SaidText.say("距離（km）", state.language), """<input id="taxiKmInput" type="number" min="1" max="120" value="4.5" step="0.5" style="max-width:90px" />""")}
                            <label class="chip"><input id="taxiChildSeat" type="checkbox" checked /> ${esc(w.walletTaxiChildSeat)}</label>
                        </div>
                        <div id="taxiQuotesBox" class="cards-grid" style="margin-bottom:12px;"></div>
                        <h3 class="day-heading">${esc(s.toolsGames.taxiHistoryTitle)}</h3>
                        $taxiHistoryHtml
                    </section>
                </div>
            </div>

            <div id="sub-photos_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("camera", 32)} ${esc(s.wallet.photoAlbumTitle)}</h2>
                        <span class="badge-count">${esc(w.walletPhotoCountFmt.fmt(state.photos.size))}</span>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:12px;">
                        <input id="photoUploadInput" type="file" accept="image/*" />
                        <button type="button" class="primary-btn" onclick="uploadPhotoFile()">${esc(w.walletPhotoAdd)}</button>
                    </div>
                    <div class="photo-grid">$photosHtml</div>
                </section>
            </div>

            <div id="sub-stamps_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("trophy", 32)} ${esc(s.wallet.bingoTitle)}</h2>
                            <span class="badge-count">${esc(w.walletBingoCountFmt.fmt(completedSet.size, completedLines))}</span>
                        </div>
                        <div class="bingo-grid">$bingoCellsHtml</div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("stamp", 32)} ${esc(s.wallet.stampBookTitle)}</h2>
                            <span class="badge-count">${esc(w.walletStampCountFmt.fmt(state.stamps.size))}</span>
                        </div>
                        <div class="cards-grid" style="margin-bottom:12px;">$stampsHtml</div>
                        <form class="add-form ajax-form" action="/api/add-stamp" method="post">
                            <input name="title" placeholder="${esc(w.walletStampNameHint)}" required />
                            <select name="icon" class="select-input">
                                <option value="travel_onsen">${esc(CatalogTranslations.localizedGlyphLabel("travel_onsen", state.language))}</option>
                                <option value="travel_shrine">${esc(CatalogTranslations.localizedGlyphLabel("travel_shrine", state.language))}</option>
                                <option value="travel_train">${esc(CatalogTranslations.localizedGlyphLabel("travel_train", state.language))}</option>
                                <option value="fireworks">${esc(CatalogTranslations.localizedGlyphLabel("fireworks", state.language))}</option>
                                <option value="food_bento">${esc(CatalogTranslations.localizedGlyphLabel("food_bento", state.language))}</option>
                            </select>
                            <input name="byName" value="${esc(defaultPayer)}" placeholder="${esc(w.walletStampByHint)}" style="max-width:100px" />
                            <input name="memo" placeholder="${esc(w.walletStampMemoHint)}" />
                            <button type="submit">${esc(w.walletStampBtn)}</button>
                        </form>
                    </section>
                </div>
            </div>

            <div id="sub-capsule_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("capsule", 32)} ${esc(s.wallet.capsuleTitle)}</h2>
                        <span class="badge-count">${esc(w.walletCapsuleCountFmt.fmt(capsules.size))}</span>
                    </div>
                    <div class="cards-grid" style="margin-bottom:12px;">$capsulesHtml</div>
                    <form class="add-form ajax-form" action="/api/add-capsule" method="post">
                        <input name="title" placeholder="${esc(w.walletCapsuleTitleHint)}" required />
                        ${field(SaidText.say("開ける年", state.language), """<input name="openYear" type="number" min="${currentYear}" max="2100" value="${currentYear + 1}" style="max-width:95px" />""")}
                        <input name="author" value="${esc(defaultPayer)}" placeholder="${esc(w.walletCapsuleAuthorHint)}" style="max-width:100px" />
                        <input name="message" placeholder="${esc(w.walletCapsuleMsgHint)}" required />
                        <button type="submit">${esc(w.walletCapsuleBtn)}</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildCollabTab(state: ShioriWebRenderState): String =
        ShioriWebToolsCollab.buildCollabTab(state)

    fun buildAiTab(state: ShioriWebRenderState): String =
        ShioriWebToolsMore.buildAiTab(state)

    fun buildToolsTab(state: ShioriWebRenderState): String =
        ShioriWebToolsMore.buildToolsTab(state)

    fun buildModals(state: ShioriWebRenderState): String =
        ShioriWebToolsMore.buildModals(state)
}
