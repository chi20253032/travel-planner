package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeBathType
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizeInvitePermission
import com.example.core.i18n.localizeInviteStatus
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeRole
import com.example.core.i18n.localizeWishCategory
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.TripAnalyticsEngine
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriPaperSize
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon
import java.time.LocalDate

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

    private fun languageOptionsHtml(selectedCode: String): String {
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
        val actualExpenseTotal = state.expenses.sumOf { it.amount }
        val budgetSegments = TripAnalyticsEngine.buildBudgetSegments(budget, state.language)
        val budgetBarHtml = if (budgetSegments.isNotEmpty()) {
            val segDivs = budgetSegments.joinToString("") { seg ->
                val hex = "#%06X".format(seg.colorHex and 0xFFFFFFL)
                val pct = (seg.ratio * 100f).coerceAtLeast(2f)
                """<div class="budget-seg" style="width:${"%.1f".format(pct)}%;background:$hex;" title="${esc(seg.label)} ¥${"%,d".format(seg.amount)}"></div>"""
            }
            val legendItems = budgetSegments.joinToString("") { seg ->
                val hex = "#%06X".format(seg.colorHex and 0xFFFFFFL)
                val pctInt = (seg.ratio * 100f).toInt()
                """<span class="budget-legend-item"><span class="budget-swatch" style="background:$hex;"></span>${esc(seg.label)} ${pctInt}%</span>"""
            }
            val overNote = if (totalBudget > 0L && actualExpenseTotal > totalBudget) {
                """<span class="conflict-pill" style="margin-left:auto;">${esc(w.walletOverFmt.format(actualExpenseTotal - totalBudget))}</span>"""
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
                    <td class="amt">¥${"%,d".format(p.amount)}</td>
                </tr>
                """.trimIndent()
            }
            """
            <div class="settlement-box">
                <div style="font-weight:800;margin-bottom:6px;">${svgIcon("scale", 15)} ${esc(s.wallet.settlementRouteLabel)} (¥${"%,d".format(state.settlementSummary.totalExpense)})</div>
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
                    <div class="row-title">${esc(exp.title)} — ¥${"%,d".format(exp.amount)}</div>
                    <div class="row-note">${esc(w.walletPaidByFmt.format(exp.paidByMember, exp.date))}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/delete-expense?id=${exp.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.wallet.emptyExpenseSub)}</p>""" }

        val taxiHistoryHtml = state.taxiBookings.joinToString("") { b ->
            val seatText = if (b.hasChildSeat) w.walletTaxiChildSeat else s.extra.taxiVehicleStandard
            val etaStr = s.extra.modalTaxiQuoteEtaFmt.format(b.estimatedMinutes)
            """
            <div class="glass-row">
                <span class="time-pill">${esc(b.provider)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(b.origin)} → ${esc(b.destination)} (~¥${"%,d".format(b.estimatedFareJpy)})</div>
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
            val ptsText = if (cell.isCompleted) w.walletBingoDoneFmt.format(cell.bonusPoints) else "+${cell.bonusPoints}pt"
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
                <div class="meta">${esc(s.localizeWishCategory(st.spotCategory))} | ${esc(w.walletStampByFmt.format(st.stampedByName))}</div>
                ${if (st.memo.isNotBlank()) """<div class="row-note">${esc(st.memo)}</div>""" else ""}
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.webNoItems)}</p>""" }

        val capsules = state.prefsState.timeCapsules.ifEmpty { defaultCapsulesForLanguage(state) }
        val currentYear = LocalDate.now().year
        val capsulesHtml = capsules.joinToString("") { cap ->
            val isUnlocked = currentYear >= cap.targetOpenYear
            val badge = if (isUnlocked) w.walletCapsuleUnlocked else w.walletCapsuleWaitFmt.format(cap.targetOpenYear - currentYear)
            val yearBadge = w.walletCapsuleYearFmt.format(cap.targetOpenYear)
            val authorLine = w.walletCapsuleAuthorFmt.format(cap.author, cap.createdAt)
            val lockedPrefix = w.walletCapsuleLockedFmt.format(cap.targetOpenYear)
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${svgIcon(if (isUnlocked) "capsule" else "lock", 16)} ${esc(cap.title)}</div>
                    <span class="badge-count">${esc(badge)} (${esc(yearBadge)})</span>
                </div>
                <div class="meta">${esc(authorLine)} | ${esc(cap.memorySummary)}</div>
                <div class="settlement-box">${if (isUnlocked) esc(cap.message) else esc(lockedPrefix) + esc(cap.message)}</div>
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
                            <span class="badge-count">${esc(w.walletPlanActualFmt.format(totalBudget, actualExpenseTotal))}</span>
                        </div>
                        $budgetBarHtml
                        <div class="chips">
                            <span class="chip">${svgIcon("train", 14)} ${esc(s.wallet.transportLabel)} ¥${"%,d".format(budget?.transportCost ?: 0)}</span>
                            <span class="chip">${svgIcon("hotel", 14)} ${esc(s.wallet.lodgingLabel)} ¥${"%,d".format(budget?.accommodationCost ?: 0)}</span>
                            <span class="chip">${svgIcon("food", 14)} ${esc(s.wallet.foodLabel)} ¥${"%,d".format(budget?.foodCost ?: 0)}</span>
                            <span class="chip">${svgIcon("gift", 14)} ${esc(s.wallet.souvenirLabel)} ¥${"%,d".format(budget?.souvenirCost ?: 0)}</span>
                            <span class="chip">${svgIcon("receipt", 14)} ${esc(s.localizeExpenseCategory("その他"))} ¥${"%,d".format(budget?.otherCost ?: 0)}</span>
                        </div>
                        <form class="add-form ajax-form" action="/api/update-budget" method="post">
                            <input name="transport" type="number" min="0" value="${budget?.transportCost ?: 0}" placeholder="${esc(s.wallet.transportLabel)}" style="max-width:110px" />
                            <input name="accom" type="number" min="0" value="${budget?.accommodationCost ?: 0}" placeholder="${esc(s.wallet.lodgingLabel)}" style="max-width:110px" />
                            <input name="food" type="number" min="0" value="${budget?.foodCost ?: 0}" placeholder="${esc(s.wallet.foodLabel)}" style="max-width:110px" />
                            <input name="souvenir" type="number" min="0" value="${budget?.souvenirCost ?: 0}" placeholder="${esc(s.wallet.souvenirLabel)}" style="max-width:110px" />
                            <input name="other" type="number" min="0" value="${budget?.otherCost ?: 0}" placeholder="${esc(s.localizeExpenseCategory("その他"))}" style="max-width:110px" />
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
                            <input id="taxiKmInput" type="number" min="1" max="120" value="4.5" step="0.5" style="max-width:90px" />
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
                        <span class="badge-count">${esc(w.walletPhotoCountFmt.format(state.photos.size))}</span>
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
                            <span class="badge-count">${esc(w.walletBingoCountFmt.format(completedSet.size, completedLines))}</span>
                        </div>
                        <div class="bingo-grid">$bingoCellsHtml</div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("stamp", 32)} ${esc(s.wallet.stampBookTitle)}</h2>
                            <span class="badge-count">${esc(w.walletStampCountFmt.format(state.stamps.size))}</span>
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
                        <span class="badge-count">${esc(w.walletCapsuleCountFmt.format(capsules.size))}</span>
                    </div>
                    <div class="cards-grid" style="margin-bottom:12px;">$capsulesHtml</div>
                    <form class="add-form ajax-form" action="/api/add-capsule" method="post">
                        <input name="title" placeholder="${esc(w.walletCapsuleTitleHint)}" required />
                        <input name="openYear" type="number" min="2025" max="2060" value="2028" style="max-width:95px" />
                        <input name="author" value="${esc(defaultPayer)}" placeholder="${esc(w.walletCapsuleAuthorHint)}" style="max-width:100px" />
                        <input name="message" placeholder="${esc(w.walletCapsuleMsgHint)}" required />
                        <button type="submit">${esc(w.walletCapsuleBtn)}</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildCollabTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val defaultPayer = state.members.firstOrNull()?.name ?: s.collab.defaultRole

        val accountsHtml = state.accounts.joinToString("") { acc ->
            val active = acc.id == state.prefsState.selectedAccountId
            val badge = if (active) """<span class="time-pill">${esc(w.collabInUse)}</span>""" else ""
            val adminPrefix = if (acc.isAdmin) "${w.collabAdmin} " else ""
            """
            <div class="glass-row">
                <div class="row-body">
                    <div class="row-title">${svgIcon(acc.avatarEmoji, 16, acc.themeColorHex)} ${esc(acc.username)} (${esc(s.localizeRole(acc.familyRole))}) $badge</div>
                    <div class="row-note">${esc(adminPrefix)}${esc(acc.preferences)}</div>
                </div>
                ${if (!active) """<a class="chip-btn ajax-action" href="/api/switch-account?id=${esc(acc.id)}">${esc(s.extra.collabSwitchBtn)}</a>""" else ""}
                ${if (state.accounts.size > 1) """<a class="del-btn ajax-action" href="/api/delete-account?id=${esc(acc.id)}">${esc(w.deleteShort)}</a>""" else ""}
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.collabNoAccounts)}</p>""" }

        val invitesHtml = state.invites.joinToString("") { inv ->
            val meta = w.collabInviteMetaFmt.format(
                s.localizeInviteStatus(inv.status),
                s.localizeInvitePermission(inv.permission)
            )
            """
            <div class="glass-row">
                <span class="time-pill">${esc(inv.inviteCode)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(inv.contactEmailOrPhone)} (${esc(s.localizeRole(inv.invitedRole))})</div>
                    <div class="row-note">${esc(meta)}</div>
                </div>
                <a class="chip-btn ajax-action" href="/api/redeem-invite?code=${esc(inv.inviteCode)}">${esc(w.collabRedeemBtn)}</a>
                <a class="del-btn ajax-action" href="/api/delete-invite?id=${inv.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(w.collabNoInvites)}</p>""" }

        val roomHtml = state.roomAllocations.joinToString("") { r ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(w.collabRoomFmt.format(r.roomNumber))}</span>
                <div class="row-body">
                    <div class="row-title">${esc(r.roomName)} : ${esc(r.members)}</div>
                    ${if (r.note.isNotBlank()) """<div class="row-note">${esc(r.note)}</div>""" else ""}
                </div>
                <a class="del-btn ajax-action" href="/api/delete-room?id=${r.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.collabNoRoomsYet)}</p>""" }

        val hexColorRegex = Regex("^#[0-9A-Fa-f]{6}$")
        val stickyHtml = state.stickyNotes.joinToString("") { n ->
            val safeBg = if (hexColorRegex.matches(n.colorHex.trim())) n.colorHex.trim() else "#FEF08A"
            """
            <div class="sticky-card" style="background:$safeBg;">
                <div class="sticky-head">
                    <span>${svgIcon(n.stickerEmoji, 14)} <strong>${esc(n.author)}</strong></span>
                    <a class="del-btn ajax-action" href="/api/delete-sticky?id=${n.id}">${esc(w.deleteShort)}</a>
                </div>
                <div class="sticky-text">${esc(n.content)}</div>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.collabNoStickyYet)}</p>""" }

        val chatHtml = state.chatMessages.takeLast(30).joinToString("") { m ->
            """<div class="chat-bubble"><strong>${esc(m.sender)}</strong><span>${esc(m.messageText)}</span></div>"""
        }.ifBlank { """<p class="empty">${esc(s.collab.emptyLocalChat)}</p>""" }

        val themeButtons = ExpressiveThemeId.entries.joinToString("") { t ->
            val sel = if (t == state.prefsState.themeId) " selected" else ""
            val name = CatalogTranslations.localizedThemeName(t, state.language)
            val tagline = CatalogTranslations.localizedThemeTagline(t, state.language)
            """<option value="${t.name}"$sel>${esc(name)} - ${esc(tagline)}</option>"""
        }

        val extensionsHtml = CatalogTranslationsC.localizedExtensionModules(state.language).joinToString("") { ext ->
            val enabled = state.prefsState.enabledExtensions.contains(ext.id)
            val btnCls = if (enabled) "chip-btn active" else "chip-btn"
            val label = if (enabled) s.extra.collabExtensionActive else s.extra.collabExtensionInactive
            """
            <div class="glass-row">
                <div class="row-body">
                    <div class="row-title">${svgIcon(ext.emoji, 16)} ${esc(ext.name)} <small>[${esc(ext.category)}]</small></div>
                    <div class="row-note">${esc(ext.summary)}</div>
                </div>
                <a class="$btnCls ajax-action" href="/api/toggle-extension?id=${esc(ext.id)}">${esc(label)}</a>
            </div>
            """.trimIndent()
        }

        val stickersPreview = state.prefsState.customStickers.joinToString("") { st ->
            """<span class="chip">${svgIcon(st, 15)} ${esc(CatalogTranslations.localizedGlyphLabel(st, state.language))}</span>"""
        }

        return """
        <div id="tab-collab" class="tab-pane">
            <div class="bento-grid">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("users", 32)} ${esc(s.collab.accountHubTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.format(state.accounts.size))}</span>
                    </div>
                    $accountsHtml
                    <form class="add-form ajax-form" action="/api/save-account" method="post">
                        <input name="username" placeholder="${esc(w.collabUserHint)}" required />
                        <input name="role" value="${esc(s.collab.defaultRole)}" placeholder="${esc(w.collabRoleHint)}" style="max-width:90px" />
                        <select name="avatar" class="select-input">
                            <option value="avatar_fox">${esc(CatalogTranslations.localizedGlyphLabel("avatar_fox", state.language))}</option>
                            <option value="avatar_bear">${esc(CatalogTranslations.localizedGlyphLabel("avatar_bear", state.language))}</option>
                            <option value="avatar_rabbit">${esc(CatalogTranslations.localizedGlyphLabel("avatar_rabbit", state.language))}</option>
                            <option value="avatar_panda">${esc(CatalogTranslations.localizedGlyphLabel("avatar_panda", state.language))}</option>
                            <option value="avatar_owl">${esc(CatalogTranslations.localizedGlyphLabel("avatar_owl", state.language))}</option>
                        </select>
                        <input name="preferences" placeholder="${esc(w.collabPrefHint)}" />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("ticket", 32)} ${esc(s.collab.famGroupTitle)}</h2>
                    </div>
                    $invitesHtml
                    <form class="add-form ajax-form" action="/api/add-invite" method="post">
                        <input name="contact" placeholder="${esc(w.collabInviteContactHint)}" required />
                        <input name="role" value="${esc(s.collab.defaultRole)}" style="max-width:85px" />
                        <button type="submit">${esc(w.collabInviteBtn)}</button>
                    </form>
                    <form class="add-form ajax-form" action="/api/redeem-invite" method="post">
                        <input name="code" placeholder="${esc(w.collabCodeHint)}" required />
                        <button type="submit">${esc(w.collabRedeemBtn)}</button>
                    </form>
                </section>

                <section id="sec-rooms" class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("hotel", 32)} ${esc(s.collab.roomInviteTitle)}</h2></div>
                    $roomHtml
                    <form class="add-form ajax-form" action="/api/add-room" method="post">
                        <input name="roomNumber" placeholder="${esc(w.collabRoomNumHint)}" style="max-width:95px" />
                        <input name="roomName" placeholder="${esc(w.collabRoomNameHint)}" style="max-width:130px" />
                        <input name="members" placeholder="${esc(w.collabRoomMembersHint)}" required />
                        <button type="submit">${esc(w.collabRoomBtn)}</button>
                    </form>
                    <div class="sticky-grid">$stickyHtml</div>
                    <form class="add-form ajax-form" action="/api/add-sticky" method="post">
                        <input name="author" value="${esc(defaultPayer)}" style="max-width:95px" />
                        <select name="emoji" class="select-input">
                            <option value="pin">${esc(CatalogTranslations.localizedGlyphLabel("pin", state.language))}</option>
                            <option value="star">${esc(CatalogTranslations.localizedGlyphLabel("star", state.language))}</option>
                            <option value="sparkles">${esc(CatalogTranslations.localizedGlyphLabel("sparkles", state.language))}</option>
                            <option value="food_bento">${esc(CatalogTranslations.localizedGlyphLabel("food_bento", state.language))}</option>
                            <option value="travel_onsen">${esc(CatalogTranslations.localizedGlyphLabel("travel_onsen", state.language))}</option>
                        </select>
                        <input name="content" placeholder="${esc(w.collabStickyHint)}" required />
                        <button type="submit">${esc(w.collabStickyBtn)}</button>
                    </form>
                </section>

                <section id="sec-chat" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("chat", 32)} ${esc(s.collab.memoChatTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.format(state.chatMessages.size))}</span>
                    </div>
                    <div class="chat-feed">$chatHtml</div>
                    <form class="add-form ajax-form" action="/api/send-chat" method="post">
                        <input name="sender" value="${esc(defaultPayer)}" style="max-width:105px" />
                        <input name="message" placeholder="${esc(w.collabChatHint)}" required />
                        <button type="submit">${esc(w.collabChatBtn)}</button>
                    </form>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head"><h2>${medallionIcon("theme", 32)} ${esc(w.modalSettingsTitle)}</h2></div>
                    <form class="add-form ajax-form" action="/api/update-settings" method="post">
                        <select name="themeId" class="select-input">$themeButtons</select>
                        <select name="appLanguage" class="select-input" aria-label="${esc(w.collabLangLabel)}">${languageOptionsHtml(state.prefsState.appLanguageCode)}</select>
                        <select name="darkMode" class="select-input">
                            <option value="0" ${if (!state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabLight)}</option>
                            <option value="1" ${if (state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabDark)}</option>
                        </select>
                        <select name="oledBlack" class="select-input">
                            <option value="0" ${if (!state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabNormalDark)}</option>
                            <option value="1" ${if (state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabOled)}</option>
                        </select>
                        <input name="title" value="${esc(state.customTitle)}" placeholder="${esc(s.extra.modalShioriTitlePlaceholder)}" />
                        <input name="fontScale" type="number" min="0.85" max="1.30" step="0.05" value="${state.prefsState.fontScale}" style="max-width:95px" title="${esc(s.extra.modalFontSizeLabel)}" />
                        <input name="color" type="color" value="${esc(state.customColor)}" style="max-width:64px;padding:4px;" />
                        <button type="submit">${esc(w.collabSaveSync)}</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("layers", 32)} ${esc(s.collab.extensionsTitle)}</h2></div>
                    $extensionsHtml
                    <div class="chips">$stickersPreview</div>
                    <form class="add-form ajax-form" action="/api/add-sticker" method="post">
                        <input name="sticker" placeholder="${esc(w.collabStickerHint)}" required />
                        <button type="submit">${esc(w.addShort)}</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("printer", 32)} ${esc(s.collab.shioriStudioCardTitle)}</h2></div>
                    <div class="chips" style="margin-bottom:10px;">
                        <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} ${esc(s.collab.openPrintStudioBtn)}</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.collab.openAiCodeStudioBtn)}</button>
                        <button type="button" class="chip-btn" onclick="exportShareCode(0)">${svgIcon("copy", 14)} ${esc(w.collabShareCurrent)}</button>
                        <button type="button" class="chip-btn" onclick="exportShareCode(1)">${esc(w.collabShareAll)}</button>
                        <a class="chip-btn" href="/api/export-multi.json" download>${esc(w.collabAllJson)}</a>
                        <a class="chip-btn ajax-action" href="/api/deduplicate">${svgIcon("broom", 14)} ${esc(s.collab.deduplicateBtn)}</a>
                    </div>
                    <textarea id="shareCodePayloadBox" class="text-input" rows="3" placeholder="${esc(w.collabShareBoxHint)}"></textarea>
                    <div style="display:flex;gap:8px;margin-top:8px;flex-wrap:wrap;">
                        <button type="button" class="primary-btn" onclick="importSharePayload()">${esc(w.collabImportBtn)}</button>
                        <input id="jsonFileImportInput" type="file" accept=".json,application/json" onchange="importJsonFile(this)" />
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("globe", 32)} ${esc(s.kaoTitle)} <span class="badge-count">#KeepAndroidOpen</span></h2>
                        <a class="primary-btn" href="https://keepandroidopen.org" target="_blank" rel="noopener noreferrer">${esc(s.kaoOpenSiteBtn)}</a>
                    </div>
                    <div class="meta">${esc(w.collabKaoBody)}</div>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildAiTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val memoriesHtml = state.agentMemories.joinToString("") { mem ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(mem.category)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(mem.memoryKey)}</div>
                    <div class="row-note">${esc(mem.memoryValue)}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/ai-delete-memory?id=${mem.id}">${esc(w.deleteShort)}</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">${esc(s.extra.webNoItems)}</p>""" }

        val keyBadge = if (state.hasGeminiKey) {
            """<span class="badge-count" style="color:#10b981;">${esc(w.aiReadyBadge)}</span>"""
        } else {
            """<span class="badge-count" style="color:#f59e0b;">${esc(w.aiOffBadge)}</span>"""
        }

        return """
        <div id="tab-ai" class="tab-pane">
            <div class="bento-grid">
                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("code_spark", 32)} ${esc(s.aiShioriCardTitle)}</h2>
                        <button type="button" class="primary-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} ${esc(s.aiShioriOpenBtn)}</button>
                    </div>
                    <div class="meta">${esc(s.aiShioriCardSubtitle)}</div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("ai", 32)} ${esc(s.aiTitle)}</h2>
                        $keyBadge
                    </div>
                    <form class="add-form ajax-form" action="/api/ai-config" method="post" style="margin-bottom:12px;">
                        <input name="persona" value="${esc(state.prefsState.aiPersona)}" placeholder="${esc(s.aiPersonaLabel)}" />
                        <input name="temp" type="number" min="0" max="1.3" step="0.1" value="${state.prefsState.aiTemperature}" style="max-width:85px" />
                        <select name="killSwitch" class="select-input">
                            <option value="0" ${if (!state.prefsState.aiKillSwitchActive) "selected" else ""}>${esc(w.aiActiveOpt)}</option>
                            <option value="1" ${if (state.prefsState.aiKillSwitchActive) "selected" else ""}>${esc(w.aiKillOpt)}</option>
                        </select>
                        <button type="submit">${esc(w.aiSaveCfg)}</button>
                    </form>

                    <div id="aiChatFeed" class="chat-feed" style="margin-bottom:10px;">
                        <div class="chat-bubble">
                            <strong>${esc(s.aiAssistantLabel)}</strong>
                            <span>${esc(s.services.greetingAiChat)}</span>
                        </div>
                    </div>
                    <div id="aiProposalsBox" style="margin-bottom:10px;"></div>

                    <div class="add-form" style="margin-top:0;">
                        <input id="aiPromptInput" placeholder="${esc(w.aiPromptHint)}" />
                        <input id="aiPhotoInput" type="file" accept="image/*" style="max-width:210px;" />
                        <button type="button" id="aiSendBtn" class="primary-btn" onclick="sendAiPrompt()">${esc(w.aiAskBtn)}</button>
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("brain", 32)} ${esc(s.aiMemoryTitle)}</h2>
                        <span class="badge-count">${esc(w.countItemsFmt.format(state.agentMemories.size))}</span>
                    </div>
                    $memoriesHtml
                    <form class="add-form ajax-form" action="/api/ai-add-memory" method="post">
                        <input name="category" value="FAMILY_PREFERENCE" style="max-width:160px" />
                        <input name="key" placeholder="${esc(w.aiMemKeyHint)}" required />
                        <input name="value" placeholder="${esc(w.aiMemValHint)}" required />
                        <button type="submit">${esc(w.aiMemBtn)}</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildToolsTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val defaultDest = state.plan.destinations.ifBlank { s.services.defaultPlanDest }
        return """
        <div id="tab-tools" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="games_sub" onclick="switchSubTab('tools','games_sub',this)">${svgIcon("gamepad", 14)} ${esc(s.toolsGames.gamesHubTitle)}</button>
                <button type="button" class="subtab-btn" data-sub="wiki_sub" onclick="switchSubTab('tools','wiki_sub',this)">${svgIcon("audio", 14)} ${esc(s.toolsGames.wikiTitle)}</button>
                <button type="button" class="subtab-btn" data-sub="vr_sub" onclick="switchSubTab('tools','vr_sub',this)">${svgIcon("vr", 14)} ${esc(s.toolsGames.vrTitle)}</button>
                <button type="button" class="subtab-btn" data-sub="hud_sub" onclick="switchSubTab('tools','hud_sub',this)">${svgIcon("car", 14)} ${esc(s.toolsGames.hudTitle)}</button>
            </div>

            <div id="sub-games_sub" class="subtab-panel active">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("gamepad", 32)} ${esc(s.toolsGames.gamesHubTitle)}</h2>
                        <div class="chips" style="margin-top:0;">
                            <button type="button" class="chip-btn game-sel-btn active" onclick="selectMiniGame('bedwars', this)">${esc(s.toolsGames.gameTabBedwars)}</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('quiz', this)">${esc(w.toolsSubQuiz)}</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('puzzle', this)">${esc(w.toolsSubPuzzle)}</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('sugoroku', this)">${esc(w.toolsSubSugoroku)}</button>
                        </div>
                    </div>

                    <div id="game-panel-bedwars" class="game-panel">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
                            <div id="bwHudText" class="badge-count">${esc(w.toolsBwHudInit)}</div>
                            <button type="button" class="chip-btn" onclick="bwReset()">${esc(s.toolsGames.bedwarsResetBtn)}</button>
                        </div>
                        <div class="canvas-box" style="max-width:600px;margin:0 auto;">
                            <canvas id="bedwarsCanvas" class="interactive-canvas" width="560" height="240"></canvas>
                        </div>
                        <div id="bwLog" class="meta" style="text-align:center;margin-top:6px;">${esc(w.toolsBwStartLog)}</div>
                        <div style="display:flex;flex-wrap:wrap;justify-content:center;align-items:center;gap:14px;margin-top:8px;">
                            <div class="dpad">
                                <div></div><button type="button" onclick="bwMove(0,-0.08)">${esc(w.toolsBwUp)}</button><div></div>
                                <button type="button" onclick="bwMove(-0.08,0)">${esc(w.toolsBwLeft)}</button><button type="button" onclick="bwAttack()">${esc(w.toolsBwAtk)}</button><button type="button" onclick="bwMove(0.08,0)">${esc(w.toolsBwRight)}</button>
                                <div></div><button type="button" onclick="bwMove(0,0.08)">${esc(w.toolsBwDown)}</button><div></div>
                            </div>
                            <div style="display:flex;flex-direction:column;gap:6px;">
                                <button type="button" class="chip-btn" onclick="bwBuy('sword')">${esc(w.toolsBwSword)}</button>
                                <button type="button" class="chip-btn" onclick="bwBuy('shield')">${esc(w.toolsBwShield)}</button>
                                <button type="button" class="chip-btn" onclick="bwBuy('heal')">${esc(w.toolsBwHeal)}</button>
                            </div>
                        </div>
                    </div>

                    <div id="game-panel-quiz" class="game-panel" style="display:none;">
                        <div id="quizBox" class="settlement-box"></div>
                    </div>

                    <div id="game-panel-puzzle" class="game-panel" style="display:none;">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                            <span id="puzzleStatus" class="badge-count">${esc(s.extra.puzzleMovesFmt.format(0))}</span>
                            <button type="button" class="chip-btn" onclick="puzzleShuffle()">${esc(s.extra.puzzleShuffleBtn)}</button>
                        </div>
                        <div id="puzzleGrid" style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;max-width:300px;margin:0 auto;"></div>
                    </div>

                    <div id="game-panel-sugoroku" class="game-panel" style="display:none;">
                        <div id="sugorokuStatus" class="settlement-box"></div>
                        <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap;">
                            <button type="button" class="primary-btn" onclick="sugorokuRoll()">${esc(s.extra.sugorokuRollBtn)}</button>
                            <button type="button" class="chip-btn" onclick="sugorokuReset()">${esc(s.extra.sugorokuRestartBtn)}</button>
                        </div>
                    </div>
                </section>
            </div>

            <div id="sub-wiki_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("audio", 32)} ${esc(s.toolsGames.wikiTitle)}</h2></div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="wikiQueryInput" value="${esc(defaultDest)}" placeholder="${esc(w.toolsWikiHint)}" />
                        <button type="button" class="primary-btn" onclick="loadLiveWiki()">${esc(w.toolsWikiGet)}</button>
                        <button type="button" class="chip-btn" onclick="speakWikiText()">${esc(s.toolsGames.wikiSpeakBtn)}</button>
                        <button type="button" class="danger-btn" onclick="stopSpeakWiki()">${esc(s.toolsGames.wikiStopSpeakBtn)}</button>
                    </div>
                    <div id="liveWikiBox" class="meta">${esc(w.toolsWikiPrompt)}</div>
                </section>
            </div>

            <div id="sub-vr_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("vr", 32)} ${esc(s.toolsGames.vrTitle)}</h2>
                            <button type="button" id="vrStereoBtn" class="chip-btn" onclick="toggleVrStereo()">${esc(w.toolsVrStereo)}</button>
                        </div>
                        <div class="canvas-box">
                            <canvas id="vrPanoramaCanvas" class="interactive-canvas" width="560" height="240"></canvas>
                        </div>
                        <div class="meta" style="margin-top:6px;">${esc(w.toolsVrHint)}</div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head"><h2>${medallionIcon("map", 32)} ${esc(s.toolsGames.mapTitle)}</h2></div>
                        <iframe title="${esc(w.toolsMapTitle)}" style="width:100%;height:260px;border:0;border-radius:18px;" src="https://www.openstreetmap.org/export/embed.html?bbox=135.45%2C34.68%2C135.53%2C34.74&layer=mapnik"></iframe>
                    </section>
                </div>
            </div>

            <div id="sub-hud_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("car", 32)} ${esc(s.toolsGames.hudTitle)}</h2>
                            <button type="button" class="primary-btn" onclick="startDriverHud()">${esc(w.toolsHudStart)}</button>
                        </div>
                        <div id="driverHudDisplay" class="settlement-box" style="text-align:center;">
                            <div style="font-size:2.2rem;font-weight:900;color:var(--accent);"><span id="hudSpeed">0</span> <small style="font-size:0.9rem;">${esc(s.extra.modalHudKmhUnit)}</small></div>
                            <div class="meta" id="hudCoords">${esc(w.toolsHudInit)}</div>
                        </div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("moon", 32)} ${esc(s.toolsGames.astroTitle)}</h2>
                            <button type="button" class="chip-btn" onclick="loadLiveSky()">${esc(w.toolsSkyRefresh)}</button>
                        </div>
                        <div id="liveSkyBox" class="meta">${esc(w.toolsSkyPrompt)}</div>
                    </section>
                </div>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildModals(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val eff = AppLanguage.resolveEffective(state.language)
        val plan = state.plan

        val themeSwatches = listOf(
            Triple(ExpressiveThemeId.SAKURA_INDIGO, "#4F46E5", listOf("#4F46E5", "#9333EA", "#EC4899")),
            Triple(ExpressiveThemeId.TAISHO_ROMAN, "#D97706", listOf("#D97706", "#E11D48", "#0D9488")),
            Triple(ExpressiveThemeId.CYBER_NEON, "#06B6D4", listOf("#06B6D4", "#7C3AED", "#2563EB")),
            Triple(ExpressiveThemeId.FOREST_PICNIC, "#059669", listOf("#059669", "#0D9488", "#D97706")),
            Triple(ExpressiveThemeId.COSMIC_SPACE, "#3730A3", listOf("#3730A3", "#6366F1", "#0284C7")),
            Triple(ExpressiveThemeId.SUNSET_RESORT, "#EA580C", listOf("#EA580C", "#F43F5E", "#0891B2")),
            Triple(ExpressiveThemeId.KYOTO_MATCHA, "#3F6212", listOf("#3F6212", "#B45309", "#15803D"))
        ).joinToString("") { (theme, _, dots) ->
            val activeCls = if (state.prefsState.themeId == theme) "theme-swatch-card active" else "theme-swatch-card"
            val dotsHtml = dots.joinToString("") { c -> """<span class="theme-dot" style="background:$c;"></span>""" }
            val name = CatalogTranslations.localizedThemeName(theme, state.language)
            val tagline = CatalogTranslations.localizedThemeTagline(theme, state.language)
            """
            <button type="button" class="$activeCls" onclick="selectThemePreset('${theme.name}')">
                <div>
                    <div style="font-weight:800;font-size:0.92rem;color:var(--text);">${esc(name)}</div>
                    <div class="meta" style="font-size:0.78rem;">${esc(tagline)}</div>
                </div>
                <div class="theme-dots">$dotsHtml</div>
            </button>
            """.trimIndent()
        }

        val shioriTemplateCards = ShioriBookletTemplate.entries.joinToString("") { tpl ->
            val activeCls = if (tpl == ShioriBookletTemplate.MAGAZINE_A4) "chip-btn shiori-tpl-btn active" else "chip-btn shiori-tpl-btn"
            val title = CatalogTranslations.localizedShioriTemplateTitle(tpl.id, state.language)
            val subtitle = CatalogTranslations.localizedShioriTemplateSubtitle(tpl.id, state.language)
            """
            <button type="button" class="$activeCls" data-tpl="${tpl.id}" onclick="selectShioriTemplate('${tpl.id}','${tpl.defaultAccentHex}',this)" style="justify-content:flex-start;padding:9px 12px;border-radius:16px;text-align:left;height:auto;">
                ${svgIcon(tpl.badgeGlyph, 15)}
                <span><strong>${esc(title)}</strong><br/><small style="opacity:0.8;font-weight:500;">${esc(subtitle)}</small></span>
            </button>
            """.trimIndent()
        }

        val shioriPaperOptions = ShioriPaperSize.entries.joinToString("") { p ->
            """<option value="${p.id}">${esc(CatalogTranslations.localizedShioriPaperLabel(p.id, state.language))}</option>"""
        }

        val aiStylePresetBtns = CatalogTranslations.localizedAiShioriStylePresets(state.language).joinToString("") { preset ->
            """
            <button type="button" class="chip-btn shiori-ai-preset-btn" data-prompt="${esc(preset.prompt)}" onclick="selectAiStylePreset(this)" style="justify-content:flex-start;padding:8px 11px;border-radius:16px;text-align:left;height:auto;">
                ${svgIcon("code_spark", 15)}
                <span><strong>${esc(preset.label)}</strong><br/><small style="opacity:0.8;font-weight:500;">${esc(preset.badge)}</small></span>
            </button>
            """.trimIndent()
        }

        fun hubKw(ascii: String, jaExtra: String): String =
            if (eff == AppLanguage.JA) "$ascii $jaExtra" else ascii

        return """
        <div id="modalCreatePlan" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalCreatePlan')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("plus", 30)} ${esc(s.modals.tripNewTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalCreatePlan')">${esc(s.close)}</button>
                </div>
                <form class="add-form ajax-form" action="/api/create-plan" method="post" onsubmit="closeModal('modalCreatePlan')">
                    <input name="title" placeholder="${esc(w.modalTitleHint)}" required style="min-width:100%;" />
                    <input name="destination" placeholder="${esc(w.modalDestHint)}" required />
                    <input name="homeLocation" value="" placeholder="${esc(s.modals.tripHomeHint)}" />
                    <input name="startDate" type="date" />
                    <input name="days" value="${esc(s.services.defaultPlanDays)}" placeholder="${esc(w.modalDaysHint)}" />
                    <input name="transport" value="${esc(w.defaultShinkansenTransport)}" placeholder="${esc(s.modals.tripTransportHint)}" />
                    <input name="accommodation" value="${esc(w.defaultUnplanned)}" placeholder="${esc(s.modals.tripLodgingHint)}" />
                    <select name="status" class="select-input">
                        <option value="計画中">${esc(s.localizeReservationStatus("計画中"))}</option>
                        <option value="手配中">${esc(s.localizeReservationStatus("手配中"))}</option>
                        <option value="予約済み">${esc(s.localizeReservationStatus("予約済み"))}</option>
                    </select>
                    <input name="memo" placeholder="${esc(s.modals.tripSub)}" style="min-width:100%;" />
                    <button type="submit" style="width:100%;">${esc(w.modalCreateSubmit)}</button>
                </form>
            </div>
        </div>

        <div id="modalEditPlan" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalEditPlan')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("edit", 30)} ${esc(w.modalEditTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalEditPlan')">${esc(s.close)}</button>
                </div>
                <form class="add-form ajax-form" action="/api/update-plan" method="post" onsubmit="closeModal('modalEditPlan')">
                    <input name="title" value="${esc(plan.title)}" placeholder="${esc(s.modals.tripTitleHint)}" required style="min-width:100%;" />
                    <input name="destination" value="${esc(plan.destinations)}" placeholder="${esc(s.modals.tripDestHint)}" required />
                    <input name="homeLocation" value="${esc(plan.homeLocation)}" placeholder="${esc(s.modals.tripHomeHint)}" />
                    <input name="startDate" type="date" value="${esc(plan.startDateString)}" />
                    <input name="days" value="${esc(plan.days)}" placeholder="${esc(s.modals.tripDaysHint)}" />
                    <input name="transport" value="${esc(plan.transport)}" placeholder="${esc(s.modals.tripTransportHint)}" />
                    <input name="accommodation" value="${esc(plan.accommodation)}" placeholder="${esc(s.modals.tripLodgingHint)}" />
                    <select name="status" class="select-input">
                        <option value="計画中" ${if (plan.reservationStatus == "計画中") "selected" else ""}>${esc(s.localizeReservationStatus("計画中"))}</option>
                        <option value="手配中" ${if (plan.reservationStatus == "手配中") "selected" else ""}>${esc(s.localizeReservationStatus("手配中"))}</option>
                        <option value="予約済み" ${if (plan.reservationStatus == "予約済み") "selected" else ""}>${esc(s.localizeReservationStatus("予約済み"))}</option>
                    </select>
                    <input name="memo" value="${esc(plan.memo)}" placeholder="${esc(s.modals.tripSub)}" style="min-width:100%;" />
                    <button type="submit" style="width:100%;">${esc(w.modalSaveChanges)}</button>
                </form>
                <div style="margin-top:14px;padding-top:12px;border-top:1px solid var(--card-border);display:flex;justify-content:space-between;align-items:center;">
                    <span class="meta">${esc(w.modalDeleteWarn)}</span>
                    <button type="button" class="danger-btn" onclick="if(confirm('${esc(w.modalDeleteConfirm)}')){closeModal('modalEditPlan');apiAction('/api/delete-plan?id=${plan.id}', '${esc(w.msgPlanDeleted)}');}">${esc(w.modalDeletePlanBtn)}</button>
                </div>
            </div>
        </div>

        <div id="modalThemeSettings" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalThemeSettings')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("theme", 30)} ${esc(w.modalSettingsTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalThemeSettings')">${esc(s.close)}</button>
                </div>
                <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:12px;">
                    $themeSwatches
                </div>
                <form class="add-form ajax-form" action="/api/update-settings" method="post">
                    <select name="appLanguage" class="select-input" aria-label="${esc(w.collabLangLabel)}">${languageOptionsHtml(state.prefsState.appLanguageCode)}</select>
                    <select name="darkMode" class="select-input">
                        <option value="0" ${if (!state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabLight)}</option>
                        <option value="1" ${if (state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabDark)}</option>
                    </select>
                    <select name="oledBlack" class="select-input">
                        <option value="0" ${if (!state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabNormalDark)}</option>
                        <option value="1" ${if (state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabOled)}</option>
                    </select>
                    <select name="flowingGradients" class="select-input">
                        <option value="1" ${if (state.prefsState.flowingGradientsEnabled) "selected" else ""}>${esc(w.collabGradOn)}</option>
                        <option value="0" ${if (!state.prefsState.flowingGradientsEnabled) "selected" else ""}>${esc(w.collabGradOff)}</option>
                    </select>
                    <input name="fontScale" type="number" min="0.85" max="1.30" step="0.05" value="${state.prefsState.fontScale}" style="max-width:100px" title="${esc(s.extra.modalFontSizeLabel)}" />
                    <input name="title" value="${esc(state.customTitle)}" placeholder="${esc(s.extra.modalShioriTitlePlaceholder)}" />
                    <input name="color" type="color" value="${esc(state.customColor)}" style="max-width:64px;padding:4px;" />
                    <button type="submit" style="width:100%;">${esc(w.modalSettingsSave)}</button>
                </form>
            </div>
        </div>

        <div id="modalFeatureCatalog" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalFeatureCatalog')">
            <div class="modal-card" style="max-width:680px;">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("apps", 30)} ${esc(s.modals.catalogTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalFeatureCatalog')">${esc(s.close)}</button>
                </div>
                <input id="hubCatalogSearch" class="search-input" type="search" placeholder="${esc(w.modalHubSearchHint)}" oninput="filterHubCatalog()" style="width:100%;margin-bottom:12px;" />
                <div class="hub-grid">
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("timeline schedule rain route", "タイムライン 日程 雨天 旅程"))}" onclick="jumpToFeature('itinerary','tl_sub','modalFeatureCatalog')">${svgIcon("calendar", 18)}<strong>${esc(s.itinerary.subTabTimeline)}</strong><span class="meta">${esc(s.extra.itRainyRerouteBtn)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("shinkansen seat train family car", "新幹線 シート 座席 電車"))}" onclick="jumpToFeature('itinerary','shinkansen_sub','modalFeatureCatalog')">${svgIcon("train", 18)}<strong>${esc(s.extra.itSubShinkansen)}</strong><span class="meta">${esc(w.carAssignFamily)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("height ride kids attraction theme park", "身長 ライド 遊園地 子供"))}" onclick="jumpToFeature('itinerary','height_sub','modalFeatureCatalog')">${svgIcon("baby", 18)}<strong>${esc(s.extra.itSubAttractions)}</strong><span class="meta">${esc(s.extra.itRiderSwitchOk)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("ekiben allergen gourmet restaurant food", "駅弁 アレルゲン 食事 グルメ"))}" onclick="jumpToFeature('food','ekiben_sub','modalFeatureCatalog')">${svgIcon("sweet", 18)}<strong>${esc(s.extra.foodSubGourmet)}</strong><span class="meta">${esc(w.allergenExcludedLabel)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("packing checklist luggage preset", "持ち物 チェックリスト パッキング"))}" onclick="jumpToFeature('food','packing_sub','modalFeatureCatalog')">${svgIcon("backpack", 18)}<strong>${esc(s.extra.foodSubPacking)}</strong><span class="meta">${esc(s.itinerary.packingPresetLabel)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("crowd radar sos whistle offline meetup", "混雑 レーダー 迷子 ホイッスル sos"))}" onclick="jumpToFeature('care','crowd_sub','modalFeatureCatalog')">${svgIcon("shield", 18)}<strong>${esc(s.extra.careCrowdModeBtn)}</strong><span class="meta">${esc(s.toolsGames.crowdSosTitle)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("onsen bath timer hot spring", "温泉 タイマー 入浴 サウナ"))}" onclick="jumpToFeature('care','onsen_sub','modalFeatureCatalog')">${svgIcon("onsen", 18)}<strong>${esc(s.care.subTabOnsen)}</strong><span class="meta">${esc(w.onsenTimerLabel)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("health passport fever triage medical 8000", "健康 パスポート 発熱 トリアージ 病院"))}" onclick="jumpToFeature('care','passport_sub','modalFeatureCatalog')">${svgIcon("heart", 18)}<strong>${esc(s.care.allergyPassportTitle)}</strong><span class="meta">${esc(s.care.triageTitle)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("budget split settlement taxi fx wallet", "予算 割勘 精算 費用 タクシー"))}" onclick="jumpToFeature('wallet','budget_sub','modalFeatureCatalog')">${svgIcon("wallet", 18)}<strong>${esc(s.wallet.subTabBudget)}</strong><span class="meta">${esc(s.wallet.settlementRouteLabel)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("photo album bingo stamp time capsule", "写真 アルバム ビンゴ スタンプ カプセル"))}" onclick="jumpToFeature('wallet','photos_sub','modalFeatureCatalog')">${svgIcon("camera", 18)}<strong>${esc(s.wallet.subTabPhotos)}</strong><span class="meta">${esc(s.wallet.subTabStamps)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("print shiori booklet pdf template", "しおり 印刷 製本 pdf 冊子"))}" onclick="closeModal('modalFeatureCatalog');openShioriStudio(false)">${svgIcon("printer", 18)}<strong>${esc(s.modals.shioriTabTemplate)}</strong><span class="meta">${esc(s.extra.homeShioriPrintBtn)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("ai code shiori html css svg", "ai コード しおり html css svg"))}" onclick="closeModal('modalFeatureCatalog');openShioriStudio(true)">${svgIcon("code_spark", 18)}<strong>${esc(s.modals.shioriTabAiCode)}</strong><span class="meta">${esc(s.extra.homeShioriAiCodeBtn)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("ai concierge gemini chat memory", "ai 旅ナビ コンシェルジュ チャット"))}" onclick="jumpToFeature('ai',null,'modalFeatureCatalog')">${svgIcon("ai", 18)}<strong>${esc(s.aiTitle)}</strong><span class="meta">${esc(s.aiMemoryTitle)}</span></button>
                    <button type="button" class="hub-tile" data-keywords="${esc(hubKw("games bedwars puzzle quiz vr hud sky wikipedia", "ゲーム パズル クイズ vr 星空 wikipedia"))}" onclick="jumpToFeature('tools','games_sub','modalFeatureCatalog')">${svgIcon("gamepad", 18)}<strong>${esc(s.toolsGames.gamesHubTitle)}</strong><span class="meta">${esc(s.toolsGames.wikiTitle)}</span></button>
                </div>
            </div>
        </div>

        <div id="modalShioriStudio" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalShioriStudio')">
            <div class="modal-card shiori-studio-modal">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("book_open", 30)} ${esc(s.modals.shioriStudioTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalShioriStudio')">${esc(s.close)}</button>
                </div>
                <div class="subtab-bar" style="margin-bottom:10px;">
                    <button type="button" class="subtab-btn active" data-shiori-tab="template" onclick="switchShioriStudioTab('template')">${svgIcon("printer", 14)} ${esc(s.modals.shioriTabTemplate)}</button>
                    <button type="button" class="subtab-btn" data-shiori-tab="ai" onclick="switchShioriStudioTab('ai')">${svgIcon("code_spark", 14)} ${esc(s.modals.shioriTabAiCode)}</button>
                    <button type="button" class="subtab-btn" data-shiori-tab="saved" onclick="switchShioriStudioTab('saved')">${svgIcon("book_open", 14)} ${esc(w.modalShioriSavedTabFmt.format(state.prefsState.savedShioriEditions.size))}</button>
                </div>

                <div id="shioriPaneTemplate" class="shiori-studio-pane">
                    <div class="shiori-preset-grid" style="margin-bottom:10px;">$shioriTemplateCards</div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="shioriCoverTitle" value="${esc(state.customTitle)}" placeholder="${esc(s.modals.shioriCoverTitleHint)}" />
                        <select id="shioriPaperSelect" class="select-input" onchange="refreshShioriTemplatePreview()">$shioriPaperOptions</select>
                        <input id="shioriAccentInput" type="color" value="#4F46E5" style="max-width:56px;padding:4px;" onchange="refreshShioriTemplatePreview()" />
                        <label class="chip-btn" style="cursor:pointer;"><input id="shioriInkSaverCheck" type="checkbox" onchange="refreshShioriTemplatePreview()" /> ${esc(s.modals.shioriInkSaverTitle)}</label>
                        <button type="button" class="primary-btn" onclick="refreshShioriTemplatePreview()">${svgIcon("refresh", 14)} ${esc(s.modals.shioriCheckPreviewBtn)}</button>
                    </div>
                </div>

                <div id="shioriPaneAi" class="shiori-studio-pane" style="display:none;">
                    <div class="meta" style="margin-bottom:8px;">${esc(w.modalShioriAiIntro)}</div>
                    <div class="shiori-preset-grid" style="margin-bottom:10px;">$aiStylePresetBtns</div>
                    <textarea id="shioriAiPrompt" class="text-input" rows="3" style="width:100%;margin-bottom:8px;" placeholder="${esc(w.modalShioriAiPromptHint)}"></textarea>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;align-items:center;">
                        <button type="button" id="shioriAiGenBtn" class="primary-btn" onclick="generateAiShioriWeb()">${svgIcon("code_spark", 14)} ${esc(w.modalShioriAiGenBtn)}</button>
                        <span id="shioriAiStatus" class="meta"></span>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="shioriAiRefineInput" placeholder="${esc(w.modalShioriAiRefineHint)}" />
                        <button type="button" id="shioriAiRefineBtn" class="chip-btn" onclick="refineAiShioriWeb()">${svgIcon("edit", 14)} ${esc(s.modals.shioriRefineBtn)}</button>
                    </div>
                </div>

                <div id="shioriPaneSaved" class="shiori-studio-pane" style="display:none;">
                    <div id="shioriSavedList" style="margin-bottom:10px;"><p class="empty">${esc(w.modalShioriSavedLoading)}</p></div>
                </div>

                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
                    <span id="shioriCodeStatsBadge" class="badge-count">${svgIcon("check_shield", 13)} ${esc(w.modalShioriSandbox)}</span>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;">
                        <button type="button" class="chip-btn" onclick="toggleShioriCodeEditor()">${svgIcon("code_spark", 14)} ${esc(w.modalShioriCodeBtn)}</button>
                        <button type="button" class="chip-btn" onclick="saveCurrentShiori()">${svgIcon("book_open", 14)} ${esc(w.modalShioriSaveBtn)}</button>
                        <button type="button" class="chip-btn" onclick="downloadShioriHtml()">${svgIcon("download", 14)} ${esc(s.extra.webDownloadHtmlBtn)}</button>
                        <button type="button" class="primary-btn" onclick="printShioriBooklet()">${svgIcon("printer", 14)} ${esc(s.modals.shioriPrintBtn)}</button>
                    </div>
                </div>

                <div id="shioriCodeEditorWrap" style="display:none;margin-bottom:10px;">
                    <textarea id="shioriCodeEditor" class="shiori-code-area" spellcheck="false"></textarea>
                    <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
                        <button type="button" class="chip-btn" onclick="applyShioriCodeEdit()">${esc(w.modalShioriApplyCodeBtn)}</button>
                    </div>
                </div>

                <iframe id="shioriStudioFrame" sandbox="" title="${esc(s.modals.shioriTabPreview)}" class="shiori-studio-frame"></iframe>
            </div>
        </div>

        <div id="modalCommandPalette" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalCommandPalette')">
            <div class="modal-card" style="max-width:620px;">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("search", 30)} ${esc(w.modalCmdTitle)}</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalCommandPalette')">${esc(s.close)}</button>
                </div>
                <input id="cmdPaletteInput" class="search-input" type="search" placeholder="${esc(w.modalCmdHint)}" oninput="renderCommandPalette()" style="width:100%;" />
                <div id="cmdPaletteResults" class="cmd-palette-list"></div>
            </div>
        </div>

        <div id="modalPhotoLightbox" class="modal-backdrop" onclick="closeModal('modalPhotoLightbox')">
            <div class="modal-card" style="max-width:860px;text-align:center;">
                <img id="lightboxImg" src="" alt="${esc(w.walletPhotoAlt)}" style="max-width:100%;max-height:75vh;border-radius:18px;" />
            </div>
        </div>
        """.trimIndent()
    }
}
