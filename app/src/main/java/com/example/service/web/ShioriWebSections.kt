package com.example.service.web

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
    val lastRevisionClientId: String
)

object ShioriWebSections {

    private data class NavTabDef(val id: String, val label: String, val shortLabel: String, val icon: String)

    private val mainTabs = listOf(
        NavTabDef("home", "ホーム", "ホーム", "home"),
        NavTabDef("itinerary", "旅程・交通", "旅程", "calendar"),
        NavTabDef("food", "食事・持物", "食・持", "food"),
        NavTabDef("care", "ケア・安全", "ケア", "shield"),
        NavTabDef("wallet", "予算・思い出", "予算", "wallet"),
        NavTabDef("collab", "同期・設定", "設定", "settings"),
        NavTabDef("ai", "AI旅ナビ", "AI", "ai"),
        NavTabDef("tools", "ツール・体験", "ツール", "gamepad")
    )

    fun buildTopBar(state: ShioriWebRenderState): String {
        val famBadge = if (state.familyGroupCode.isNotBlank()) {
            """<button type="button" class="fam-pill" onclick="copyText('${esc(state.familyGroupCode)}')">${svgIcon("family", 14)} ${esc(state.familyGroupCode)}</button>"""
        } else ""

        val planOptions = if (state.allPlans.isEmpty()) {
            """<option value="-1">プラン未作成</option>"""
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
            daysUntil == null -> """<span class="island-days-pill">調整中</span>"""
            daysUntil > 0L -> """<span class="island-days-pill">あと${daysUntil}日</span>"""
            daysUntil == 0L -> """<span class="island-days-pill">本日</span>"""
            else -> """<span class="island-days-pill">記録</span>"""
        }

        val hydMl = state.prefsState.hydrationMl
        val hydTarget = state.prefsState.hydrationTargetMl.coerceAtLeast(500)
        val hydPct = (hydMl * 100 / hydTarget).coerceIn(0, 100)
        val undoDisabled = if (!state.canUndoTimeline) " disabled" else ""
        val redoDisabled = if (!state.canRedoTimeline) " disabled" else ""

        val islandSubline = buildString {
            append(esc(state.plan.destinations.ifBlank { "目的地未設定" }))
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
            savedShioriCount = state.prefsState.savedShioriEditions.size
        )
        val healthPill = if (state.hasRealPlan) {
            """<span class="health-grade-pill" title="旅の準備スコア">${svgIcon("check_shield", 11, "#ffffff")} Rank ${esc(health.readinessGrade)} ${health.readinessScore}%</span>"""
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
                    <button type="button" class="island-icon-act" onclick="openCommandPalette()" title="コマンドパレット・横断検索 (Ctrl+K)" aria-label="コマンドパレット・横断検索">${svgIcon("search", 17)}</button>
                    <button type="button" class="island-icon-act" $undoDisabled onclick="apiAction('/api/undo-timeline', '元に戻しました')" title="元に戻す" aria-label="元に戻す">${svgIcon("undo", 17)}</button>
                    <button type="button" class="island-icon-act" $redoDisabled onclick="apiAction('/api/redo-timeline', 'やり直しました')" title="やり直す" aria-label="やり直す">${svgIcon("redo", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openShioriStudio(false)" title="しおり印刷・AIコードスタジオ" aria-label="しおり印刷・AIコードスタジオ">${svgIcon("printer", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="switchTab('care')" title="安全レーダー・ケア" aria-label="安全レーダー・ケア">${svgIcon("shield", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openModal('modalFeatureCatalog')" title="全機能ハブ" aria-label="全機能ハブ">${svgIcon("apps", 17)}</button>
                    <button type="button" class="island-icon-act" onclick="openModal('modalThemeSettings')" title="テーマ・外観設定" aria-label="テーマ・外観設定">${svgIcon("settings", 17)}</button>
                </div>
            </div>

            <div class="topbar-row" style="gap:8px;">
                <select aria-label="旅行プラン切替" class="select-input" style="min-width:190px;max-width:320px;" onchange="selectPlanId(this.value)">
                    $planOptions
                </select>
                <input id="liveSearch" class="search-input" type="search" placeholder="予定・持ち物・食事・スポット・設定を横断検索..." oninput="applySearchFilter()" />
            </div>

            <div id="islandBody" class="island-body">
                <div class="island-body-inner">
                    <div class="island-divider"></div>
                    <div class="topbar-row">
                        <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                            <span class="badge-count">${svgIcon("globe", 12)} 双方向ライブ同期中</span>
                            $accountBadge
                            $famBadge
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex:1;min-width:210px;max-width:380px;">
                            <span class="meta" style="white-space:nowrap;">${svgIcon("water", 13)} 水分 ${hydMl}/${hydTarget}ml</span>
                            <div style="flex:1;min-width:80px;">${waveProgressBar(hydPct, 10)}</div>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=200', '+200ml 記録しました')">+200ml</button>
                        </div>
                    </div>
                    <div class="topbar-row" style="justify-content:flex-start;gap:6px;">
                        <button type="button" class="chip-btn" onclick="openModal('modalCreatePlan')">${svgIcon("plus", 14)} 新規プラン</button>
                        ${if (state.hasRealPlan) """<button type="button" class="chip-btn" onclick="openModal('modalEditPlan')">${svgIcon("edit", 14)} 編集</button>""" else ""}
                        <button type="button" class="chip-btn" onclick="toggleTheme()">${svgIcon("theme", 14)} 明暗切替</button>
                        <button type="button" class="chip-btn" onclick="toggleOled()">${svgIcon("moon", 14)} OLED</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} しおり印刷</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} AIコードしおり</button>
                        <a class="chip-btn" href="/api/export.json" download>${svgIcon("download", 14)} JSON</a>
                        <a class="chip-btn" href="/api/export-calendar.ics" download>${svgIcon("calendar", 14)} .ics</a>
                    </div>
                </div>
            </div>
        </header>
        """.trimIndent()
    }

    fun buildNavRail(): String {
        val items = mainTabs.joinToString("") { tab ->
            val cls = if (tab.id == "home") "rail-tab active" else "rail-tab"
            """<button type="button" class="$cls" data-tab="${tab.id}" onclick="switchTab('${tab.id}')">${svgIcon(tab.icon, 18)} <span>${tab.label}</span></button>"""
        }
        return """
        <aside id="navRail" class="nav-rail" aria-label="メインナビゲーション">
            <button type="button" id="railToggleBtn" class="rail-toggle-btn" onclick="toggleNavRail()" aria-label="ナビゲーション幅切替">${svgIcon("menu", 18)} <span>メニュー収納</span></button>
            $items
        </aside>
        """.trimIndent()
    }

    fun buildBottomDock(): String {
        val items = mainTabs.joinToString("") { tab ->
            val cls = if (tab.id == "home") "dock-tab active" else "dock-tab"
            """<button type="button" class="$cls" data-tab="${tab.id}" onclick="switchTab('${tab.id}')">${svgIcon(tab.icon, 17)}<span class="dock-label">${tab.shortLabel}</span></button>"""
        }
        return """<nav class="bottom-dock" aria-label="ボトムナビゲーション">$items</nav>"""
    }

    fun buildHomeTab(state: ShioriWebRenderState): String {
        val plan = state.plan
        val daysUntil = runCatching {
            if (plan.startDateString.isNotBlank()) {
                ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(plan.startDateString))
            } else null
        }.getOrNull()
        val countdownBadge = when {
            !state.hasRealPlan -> "${svgIcon("sparkles", 14)} はじめての家族旅行を作成"
            daysUntil == null -> "${svgIcon("calendar", 14)} 日程調整中"
            daysUntil > 0L -> "${svgIcon("clock", 14)} 出発まであと ${daysUntil}日"
            daysUntil == 0L -> "${svgIcon("sparkles", 14)} 本日出発!"
            else -> "${svgIcon("camera", 14)} 旅の記録アーカイブ"
        }

        val planChips = if (state.allPlans.isNotEmpty()) {
            val links = state.allPlans.joinToString("") { p ->
                val activeClass = if (p.id == plan.id) "chip-btn active-plan" else "chip-btn"
                """<a class="$activeClass ajax-action" href="/api/select-plan?id=${p.id}">${svgIcon("plane", 14)} ${esc(p.title)}</a>"""
            }
            """<div class="plan-switcher"><span class="meta">登録プラン:</span>$links</div>"""
        } else ""

        val stickerBadges = state.stickersList.joinToString("") { s ->
            """<span class="chip">${svgIcon(s, 14)} ${esc(s)}</span>"""
        }

        val checklistDone = state.checklist.count { it.isChecked }
        val checklistPct = if (state.checklist.isEmpty()) 0 else (checklistDone * 100 / state.checklist.size)
        val totalBudget = state.budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L

        val blueprintsHtml = TravelCatalogs.tripBlueprints.joinToString("") { bp ->
            """
            <div class="sub-card">
                <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
                    <div class="row-title">${svgIcon(bp.emoji, 18)} ${esc(bp.title)}</div>
                    <span class="badge-count">${esc(bp.daysLabel)}</span>
                </div>
                <div class="meta">${svgIcon("pin", 13)} ${esc(bp.destination)} ｜ ${svgIcon("train", 13)} ${esc(bp.transport)}</div>
                <div class="row-note">${esc(bp.description)}</div>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-top:auto;">
                    <span class="chip">目安 ¥${"%,d".format(bp.estimatedTransportYen + bp.estimatedAccomYen + bp.estimatedFoodYen)}</span>
                    <button type="button" class="primary-btn" onclick="createBlueprint('${esc(bp.id)}')">${svgIcon("plus", 14)} 1タップ作成</button>
                </div>
            </div>
            """.trimIndent()
        }

        val wishHtml = state.wishPlaces.joinToString("") { w ->
            val mark = if (w.isVisited) "${svgIcon("star", 13)} 訪問済" else "${svgIcon("pin", 13)} 行きたい"
            val searchText = esc("${w.name} ${w.category} ${w.area} ${w.note}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <a class="chip-btn ajax-action" href="/api/toggle-wish?id=${w.id}">$mark</a>
                <div class="row-body">
                    <div class="row-title">${esc(w.name)} <small>[${esc(w.category)}]</small></div>
                    <div class="row-note">${if (w.area.isNotBlank()) esc(w.area) + " " else ""}${esc(w.note)}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/delete-wish?id=${w.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">行きたい観光スポットはまだ登録されていません。</p>""" }

        val defaultHome = plan.homeLocation.ifBlank { "東京駅" }
        val defaultDest = plan.destinations.ifBlank { "箱根" }
        val activeAcc = state.accounts.find { it.id == state.prefsState.selectedAccountId } ?: state.accounts.firstOrNull()
        val healthReport = TripAnalyticsEngine.analyze(
            activePlan = if (state.hasRealPlan) plan else null,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            budget = state.budget,
            expenses = state.expenses,
            members = state.members,
            savedShioriCount = state.prefsState.savedShioriEditions.size
        )
        val healthAlertsHtml = if (healthReport.alerts.isEmpty()) {
            """<div class="meta" style="margin-top:8px;">${svgIcon("check_shield", 14, "#10b981")} 行程の重複や予算超過などの問題は検出されていません。</div>"""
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
                                <span class="chip">${esc(plan.reservationStatus)}</span>
                                ${activeAcc?.let { """<span class="chip">${svgIcon(it.avatarEmoji, 13)} ${esc(it.username)}</span>""" } ?: ""}
                            </div>
                            <h1>${svgIcon("sparkles", 24)} ${esc(plan.title)}</h1>
                            <div class="hero-sub">
                                ${svgIcon("pin", 14)} 出発: <strong>${esc(defaultHome)}</strong> → 目的地: <strong>${esc(plan.destinations.ifBlank { "未設定" })}</strong> ｜ ${svgIcon("calendar", 14)} ${esc(plan.startDateString.ifBlank { plan.year })} (${esc(plan.days)})
                            </div>
                        </div>
                    </div>
                    <div class="hero-body">
                        <div class="chips" style="margin-top:0;">
                            <span class="chip">${svgIcon("train", 13)} ${esc(plan.transport.ifBlank { "-" })}</span>
                            <span class="chip">${svgIcon("hotel", 13)} ${esc(plan.accommodation.ifBlank { "-" })}</span>
                            <span class="chip">${svgIcon("calendar", 13)} 予定 ${state.timeline.size}件</span>
                            <span class="chip">${svgIcon("wallet", 13)} 予算 ¥${"%,d".format(totalBudget)}</span>
                        </div>
                        ${if (plan.memo.isNotBlank()) """<p class="meta" style="margin:8px 0 0 0;">${svgIcon("sticky", 14)} ${esc(plan.memo)}</p>""" else ""}
                        <div class="chips">$stickerBadges</div>
                        $planChips
                        <div class="tools-row" style="display:flex;flex-wrap:wrap;gap:8px;margin-top:12px;">
                            <button type="button" class="primary-btn" onclick="openModal('modalCreatePlan')">${svgIcon("plus", 14)} 新規プラン</button>
                            <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} しおり製本・印刷</button>
                            <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} AIコードしおり</button>
                            ${if (state.hasRealPlan) """<button type="button" class="chip-btn" onclick="openModal('modalEditPlan')">${svgIcon("edit", 14)} プラン編集</button>""" else ""}
                            <button type="button" class="chip-btn" onclick="switchTab('itinerary')">${svgIcon("calendar", 14)} タイムライン</button>
                            <button type="button" class="chip-btn" onclick="switchTab('care')">${svgIcon("shield", 14)} 安全レーダー・ケア</button>
                            <button type="button" class="chip-btn" onclick="switchTab('ai')">${svgIcon("ai", 14)} AI旅ナビ</button>
                            <button type="button" class="chip-btn" onclick="switchTab('tools')">${svgIcon("gamepad", 14)} ゲーム・VR・HUD</button>
                            <button type="button" class="chip-btn" onclick="openModal('modalFeatureCatalog')">${svgIcon("apps", 14)} 全機能ハブ</button>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("book_open", 32)} しおり印刷・AIコード製本スタジオ</h2>
                        <span class="badge-count">6種 ＋ AI設計</span>
                    </div>
                    <div class="meta" style="margin-bottom:10px;">A4縦・A4横・A5折りたたみ・省インク白黒の6種テンプレート製本に加え、Gemini AIがHTML/CSS/SVGコードを直接書いてオリジナルしおりを作成・印刷できます。</div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} テンプレートで製本・印刷</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} AIにコードでしおりを書かせる</button>
                        <a class="chip-btn" href="/api/shiori-booklet?download=1" download>${svgIcon("download", 14)} HTMLしおり保存</a>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("check_shield", 32)} 旅のヘルス診断＆準備度</h2>
                        <span class="health-grade-pill">Rank ${esc(healthReport.readinessGrade)} / ${healthReport.readinessScore}%</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:14px;">
                        ${circularWaveRing(healthReport.readinessScore, 60)}
                        <div style="flex:1;min-width:0;">
                            <div style="font-weight:800;font-size:0.95rem;">${esc(healthReport.readinessSummary)}</div>
                            <div class="chips" style="margin-top:6px;">
                                <span class="chip">${svgIcon("calendar", 13)} ${healthReport.daysCovered}日 / ${healthReport.timelineCount}件</span>
                                <span class="chip">${svgIcon("backpack", 13)} 持物 ${healthReport.packingPercent}%</span>
                                <span class="chip">${svgIcon("users", 13)} ${healthReport.memberCount}名</span>
                            </div>
                        </div>
                    </div>
                    $healthAlertsHtml
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("backpack", 32)} 持ち物・旅の準備進捗</h2>
                        <button type="button" class="chip-btn" onclick="jumpToFeature('food','packing_sub')">一覧へ</button>
                    </div>
                    <div style="display:flex;align-items:center;gap:14px;">
                        ${circularWaveRing(checklistPct, 60)}
                        <div style="flex:1;min-width:0;">
                            <div style="font-weight:800;font-size:0.96rem;">完了 ${checklistDone} / ${state.checklist.size} 件</div>
                            ${waveProgressBar(checklistPct, 11)}
                            <div class="meta">タップしてチェックリスト・プリセットを追加できます</div>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("sun", 32)} リアルタイム気象予報</h2>
                        <button type="button" class="chip-btn" onclick="loadLiveWeather()">${svgIcon("refresh", 13)} 天気を更新</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="weatherHomeInput" value="${esc(defaultHome)}" placeholder="出発地" />
                        <input id="weatherDestInput" value="${esc(defaultDest)}" placeholder="目的地" />
                    </div>
                    <div id="liveWeatherBox" class="meta">
                        <div style="display:flex;gap:10px;flex-wrap:wrap;">
                            <div class="weather-tile"><div class="row-title">${svgIcon("pin", 13)} ${esc(defaultHome)}</div><div class="meta">更新ボタンで取得</div></div>
                            <div class="weather-tile"><div class="row-title">${svgIcon("sun", 13)} ${esc(defaultDest)}</div><div class="meta">更新ボタンで取得</div></div>
                        </div>
                    </div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("currency", 32)} リアルタイム為替換算 (Frankfurter)</h2>
                        <button type="button" class="chip-btn" onclick="loadLiveCurrency()">レート取得</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:8px;">
                        <input id="fxAmountYen" type="number" min="100" value="10000" placeholder="日本円 (JPY)" oninput="renderCurrencyRates()" />
                    </div>
                    <div id="liveCurrencyBox" class="meta">「レート取得」を押すと主要外貨へリアルタイム換算します。</div>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("apps", 32)} 統合リアルタイム・ツール</h2>
                        <button type="button" class="chip-btn" onclick="openModal('modalFeatureCatalog')">すべて表示</button>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;">
                        <button type="button" class="hub-tile" onclick="jumpToFeature('itinerary','shinkansen_sub')">${svgIcon("train", 16)}<strong>新幹線シート</strong><span class="meta">ファミリー席配置</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('itinerary','height_sub')">${svgIcon("baby", 16)}<strong>身長ライド判定</strong><span class="meta">乗車可否チェック</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('care','crowd_sub')">${svgIcon("shield", 16)}<strong>混雑時モード</strong><span class="meta">圏外SOS・合流</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('care','passport_sub')">${svgIcon("heart", 16)}<strong>健康パス・#8000</strong><span class="meta">体温・トリアージ</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('wallet','stamps_sub')">${svgIcon("trophy", 16)}<strong>ビンゴ＆スタンプ</strong><span class="meta">お出かけ実績</span></button>
                        <button type="button" class="hub-tile" onclick="jumpToFeature('tools','vr_sub')">${svgIcon("vr", 16)}<strong>360VR＆地図</strong><span class="meta">パノラマ探索</span></button>
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("map", 32)} 周辺の家族向けスポット検索 (Overpass API)</h2>
                        <button type="button" class="primary-btn" onclick="loadNearbyPois()">${svgIcon("search", 14)} 周辺を検索</button>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:8px;">
                        <input id="poiQueryInput" value="${esc(defaultDest)}" placeholder="検索エリア・駅名" />
                        <select id="poiCatSelect" class="select-input">
                            <option value="all">すべて</option>
                            <option value="restaurant">飲食店</option>
                            <option value="park">公園・遊び場</option>
                            <option value="toilet">トイレ・休憩</option>
                            <option value="convenience">コンビニ</option>
                        </select>
                    </div>
                    <div id="livePoisBox" class="cards-grid"><p class="empty">エリアを指定して「周辺を検索」を押すと実在施設を取得します。</p></div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("sparkles", 32)} ワンタップ旅のブループリント</h2>
                        <span class="badge-count">${TravelCatalogs.tripBlueprints.size}テンプレート</span>
                    </div>
                    <div class="blueprint-grid">$blueprintsHtml</div>
                </section>

                <section id="sec-wish" class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("pin", 32)} 行きたい観光スポット</h2>
                        <span class="badge-count">${state.wishPlaces.size}件</span>
                    </div>
                    $wishHtml
                    <form class="add-form ajax-form" action="/api/add-wish" method="post">
                        <input name="name" placeholder="スポット名..." required />
                        <input name="category" value="観光" style="max-width:110px" />
                        <input name="area" placeholder="エリア" style="max-width:120px" />
                        <input name="note" placeholder="メモ・子連れポイント" />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildItineraryTab(state: ShioriWebRenderState): String {
        val days = state.timeline.map { it.day }.distinct().sorted()
        val dayFilterButtons = (listOf(0) + days).joinToString("") { d ->
            val label = if (d == 0) "すべて" else "Day $d"
            val cls = if (d == 0) "chip-btn day-filter active" else "chip-btn day-filter"
            """<button type="button" class="$cls" onclick="filterTimelineDay($d, this)">$label</button>"""
        }

        val timelineIssues = TripAnalyticsEngine.detectTimelineIssues(state.timeline)
        val conflictIds = timelineIssues.flatMap { listOf(it.firstId, it.secondId) }.toSet()
        val isChronoSorted = TripAnalyticsEngine.isTimelineChronologicallySorted(state.timeline)
        val diagBannerHtml = if (timelineIssues.isNotEmpty() || (!isChronoSorted && state.timeline.size > 1)) {
            val msg = buildString {
                if (timelineIssues.isNotEmpty()) append("時刻重複/近接が ${timelineIssues.size}件あります。")
                if (!isChronoSorted && state.timeline.size > 1) append(" 並び順が時刻と前後しています。")
            }.trim()
            """
            <div class="settlement-box urgent-amber" style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                <span style="font-weight:700;font-size:0.86rem;">${svgIcon("warn", 14)} ${esc(msg)}</span>
                <button type="button" class="chip-btn" onclick="apiAction('/api/sort-timeline', '時刻順に自動整列しました')">${svgIcon("clock", 13)} 時刻順自動整列</button>
            </div>
            """.trimIndent()
        } else ""

        val timelineHtml = state.timeline.groupBy { it.day }.entries.sortedBy { it.key }.joinToString("") { (day, items) ->
            val rows = items.mapIndexed { idx, item ->
                val searchText = esc("${item.activity} ${item.note} Day$day ${item.time}".lowercase())
                val hasConflict = item.id in conflictIds
                val nodeCls = if (hasConflict) "tl-spine-node conflict" else "tl-spine-node"
                val lineHtml = if (idx < items.lastIndex) """<div class="tl-spine-line"></div>""" else ""
                val conflictBadge = if (hasConflict) """<span class="conflict-pill">${svgIcon("warn", 12)} 時刻注意</span>""" else ""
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
                            <button type="button" class="chip-btn" onclick="toggleEditTimeline(${item.id})">${svgIcon("edit", 13)} 編集</button>
                            <a class="del-btn ajax-action" href="/api/delete-timeline?id=${item.id}">削除</a>
                        </div>
                        <form id="edit-tl-${item.id}" class="add-form inline-edit ajax-form" action="/api/edit-timeline" method="post" style="display:none">
                            <input type="hidden" name="id" value="${item.id}" />
                            <input name="day" type="number" min="1" value="${item.day}" style="max-width:74px" required />
                            <input name="time" value="${esc(item.time)}" style="max-width:100px" required />
                            <input name="activity" value="${esc(item.activity)}" required />
                            <input name="note" value="${esc(item.note)}" placeholder="メモ・集合場所" />
                            <button type="submit">保存</button>
                            <button type="button" class="chip-btn" onclick="toggleEditTimeline(${item.id})">閉じる</button>
                        </form>
                    </div>
                </div>
                """.trimIndent()
            }.joinToString("")
            """<div class="timeline-day-group" data-day="$day"><h3 class="day-heading">${svgIcon("calendar", 15)} Day $day (${items.size}件)</h3>$rows</div>"""
        }.ifBlank { """<p class="empty">まだ予定がありません。下のフォームから追加できます。</p>""" }

        // Shinkansen 8 curated cars + persisted seats from plan.routeJson
        val savedSeats = ShioriSyncBridge.parseShinkansenSeats(state.plan.routeJson)
        val savedSeatsJson = buildString {
            append("{")
            savedSeats.entries.forEachIndexed { idx, (k, v) ->
                if (idx > 0) append(",")
                append("\"${esc(k)}\":\"${esc(v)}\"")
            }
            append("}")
        }
        val carsHtml = TravelCatalogs.shinkansenCars.joinToString("") { car ->
            val cls = if (car.carNumber == 11) "chip-btn car-btn active" else "chip-btn car-btn"
            val badges = buildList {
                if (car.hasMultiPurposeRoom) add("多目的室")
                if (car.hasWheelchairStrollerSpace) add("ベビーカー席")
                if (car.hasDiaperChangingToilet) add("おむつ交換")
                if (car.hasPowerOutletAllSeats) add("全席コンセント")
            }.joinToString(" / ").ifBlank { "標準設備" }
            """<button type="button" class="$cls" onclick="selectShinkansenCar(${car.carNumber}, '${esc(car.carType)}', '${esc(car.highlightNote)}', '${esc(badges)}', this)">${car.carNumber}号車</button>"""
        }

        val memberNames = (state.members.map { it.name } + listOf("パパ", "ママ", "子ども1", "子ども2")).distinct()
        val memberSeatPickers = memberNames.joinToStringIndexed { idx, mName ->
            val cls = if (idx == 0) "chip-btn seat-member-btn active" else "chip-btn seat-member-btn"
            """<button type="button" class="$cls" onclick="selectSeatAssignee('${esc(mName)}', this)">${esc(mName)}</button>"""
        } + """<button type="button" class="chip-btn seat-member-btn" onclick="selectSeatAssignee('', this)">空席に戻す</button>"""

        // Attraction height rules JSON
        val attractionsHtml = TravelCatalogs.attractions.joinToString("") { a ->
            """
            <div class="sub-card ride-card" data-solo="${a.minHeightSoloCm}" data-adult="${a.minHeightWithAdultCm}">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${esc(a.name)}</div>
                    <span class="badge-count ride-status">判定中</span>
                </div>
                <div class="meta">${esc(a.parkCategory)} ｜ 待ち目安: ${a.currentWaitMinutes}分 ｜ 推奨: ${esc(a.bestTimeSlot)}</div>
                <div class="chips" style="margin-top:0;">
                    <span class="chip">単独 ${if (a.minHeightSoloCm == 0) "制限なし" else "${a.minHeightSoloCm}cm"}</span>
                    <span class="chip">同伴 ${if (a.minHeightWithAdultCm == 0) "0cm〜" else "${a.minHeightWithAdultCm}cm"}</span>
                    ${if (a.supportsBabySwitch) """<span class="chip">チャイルドスイッチ可</span>""" else ""}
                    ${if (a.supportsStrollerInLine) """<span class="chip">ベビーカー並走可</span>""" else ""}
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
                <button type="button" class="subtab-btn active" data-sub="tl_sub" onclick="switchSubTab('itinerary','tl_sub',this)">${svgIcon("calendar", 14)} タイムライン</button>
                <button type="button" class="subtab-btn" data-sub="shinkansen_sub" onclick="switchSubTab('itinerary','shinkansen_sub',this)">${svgIcon("train", 14)} 新幹線ファミリー席</button>
                <button type="button" class="subtab-btn" data-sub="height_sub" onclick="switchSubTab('itinerary','height_sub',this)">${svgIcon("baby", 14)} 身長＆ライド判定</button>
            </div>

            <div id="sub-tl_sub" class="subtab-panel active">
                <section id="sec-timeline" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("calendar", 32)} タイムライン</h2>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            <button type="button" class="chip-btn" $undoDisabled onclick="apiAction('/api/undo-timeline', '元に戻しました')">${svgIcon("undo", 13)} 元に戻す</button>
                            <button type="button" class="chip-btn" $redoDisabled onclick="apiAction('/api/redo-timeline', 'やり直しました')">${svgIcon("redo", 13)} やり直す</button>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/sort-timeline', '時刻順に自動整列しました')">${svgIcon("clock", 13)} 時刻順自動整列</button>
                            <button type="button" class="chip-btn" onclick="apiAction('/api/rainy-reroute', '雨天屋内ルートを確認しました')">${svgIcon("rain", 13)} 雨天屋内代替</button>
                            <span class="badge-count">${state.timeline.size}件</span>
                        </div>
                    </div>
                    $diagBannerHtml
                    <div class="chips" style="margin-bottom:10px;">$dayFilterButtons</div>
                    $timelineHtml
                    <form class="add-form ajax-form" action="/api/add-timeline" method="post">
                        <input name="day" type="number" min="1" value="1" style="max-width:74px" required />
                        <input name="time" value="12:00" style="max-width:100px" required />
                        <input name="activity" placeholder="新しい予定を追加..." required />
                        <input name="note" placeholder="メモ・集合場所・ベビーカー情報" />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>
            </div>

            <div id="sub-shinkansen_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("train", 32)} 新幹線ファミリー号車＆座席プランナー</h2>
                        <span class="badge-count">11号車 最推奨</span>
                    </div>
                    <div class="chips">$carsHtml</div>
                    <div id="carInfoBox" class="settlement-box">
                        <strong>11号車 (指定席・ファミリー最推奨)</strong><br/>
                        <span class="meta">設備: 多目的室 / ベビーカー席 / おむつ交換 / 全席コンセント — 多目的室（授乳可）・大型おむつ替えトイレ・特大荷物席完備</span>
                    </div>
                    <div class="chips" style="margin-top:12px;">
                        <span class="meta">配置する家族:</span>
                        $memberSeatPickers
                    </div>
                    <div id="shinkansenSeatGrid" class="seat-grid" data-seats='${savedSeatsJson}' data-first-member="${esc(memberNames.firstOrNull() ?: "パパ")}"></div>
                </section>
            </div>

            <div id="sub-height_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("baby", 32)} お子さま身長別アトラクション判定</h2>
                        <span class="badge-count">現在の身長: <span id="heightValueLabel">105</span>cm</span>
                    </div>
                    <div style="margin:10px 0 14px 0;">
                        <input id="heightSlider" type="range" min="70" max="150" value="105" style="width:100%;" oninput="updateRideHeights(this.value)" />
                        <div class="meta">スライダーを動かすと乗車可否がリアルタイムに切り替わります（70cm〜150cm）。</div>
                    </div>
                    <div class="cards-grid">$attractionsHtml</div>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildFoodTab(state: ShioriWebRenderState): String {
        val foodHtml = state.foodPlans.joinToString("") { food ->
            val resvLabel = if (food.isReserved) "${svgIcon("dot_green", 12)} 予約済" else "${svgIcon("dot_amber", 12)} 未予約"
            val searchText = esc("${food.restaurantName} ${food.mealType} ${food.note}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <span class="time-pill">Day${food.day} ${esc(food.mealType)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(food.restaurantName)}</div>
                    <div class="row-note">${if (food.time.isNotBlank()) esc(food.time) + " " else ""}${esc(food.note)}${if (food.cost > 0) " (目安 ¥%,d)".format(food.cost) else ""}</div>
                </div>
                <a class="chip-btn ajax-action" href="/api/toggle-food?id=${food.id}">$resvLabel</a>
                <a class="del-btn ajax-action" href="/api/delete-food?id=${food.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">食事プランはまだ登録されていません。</p>""" }

        val allergens = listOf("卵", "乳", "小麦", "えび", "かに", "そば", "落花生")
        val allergenChips = allergens.joinToString("") { al ->
            """<button type="button" class="chip-btn allergen-filter-btn" data-allergen="$al" onclick="toggleAllergenFilter('$al', this)">$al を除外</button>"""
        }

        val regionalHtml = TravelCatalogs.regionalGourmets.joinToString("") { g ->
            val allergensCsv = esc(g.allergens.joinToString(","))
            """
            <div class="sub-card gourmet-card searchable" data-allergens="$allergensCsv" data-search="${esc("${g.name} ${g.region} ${g.stationOrSpot}".lowercase())}">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span class="time-pill">${esc(g.region)} / ${esc(g.category)}</span>
                    <span class="badge-count">¥${"%,d".format(g.priceYen)}</span>
                </div>
                <div class="row-title">${esc(g.name)}</div>
                <div class="meta">${svgIcon("pin", 13)} ${esc(g.stationOrSpot)} ｜ 子ども人気度 ${g.kidFriendlyStars}/5</div>
                <div class="chips" style="margin-top:0;">
                    <span class="chip">日持ち ${g.shelfLifeDays}日</span>
                    <span class="chip">アレルゲン: ${esc(g.allergens.joinToString("・"))}</span>
                </div>
                <div class="row-note">${esc(g.description)}</div>
                <button type="button" class="primary-btn" style="margin-top:auto;" onclick="apiAction('/api/add-regional-gourmet?id=${esc(g.id)}', '${esc(g.name)} を追加しました')">${svgIcon("plus", 14)} 食事プランに追加</button>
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
                <a class="del-btn ajax-action" href="/api/delete-checklist?id=${item.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">持ち物リストは空です。下のプリセットで一括追加できます。</p>""" }

        return """
        <div id="tab-food" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="meals_sub" onclick="switchSubTab('food','meals_sub',this)">${svgIcon("food", 14)} 食事プラン</button>
                <button type="button" class="subtab-btn" data-sub="ekiben_sub" onclick="switchSubTab('food','ekiben_sub',this)">${svgIcon("gift", 14)} 駅弁・SA・銘菓図鑑</button>
                <button type="button" class="subtab-btn" data-sub="packing_sub" onclick="switchSubTab('food','packing_sub',this)">${svgIcon("backpack", 14)} スマート持ち物</button>
            </div>

            <div id="sub-meals_sub" class="subtab-panel active">
                <section id="sec-food" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("food", 32)} グルメ・食事スケジュール</h2>
                        <span class="badge-count">${state.foodPlans.size}件</span>
                    </div>
                    $foodHtml
                    <form class="add-form ajax-form" action="/api/add-food" method="post">
                        <input name="day" type="number" min="1" value="1" style="max-width:72px" />
                        <select name="mealType" class="select-input">
                            <option value="朝食">朝食</option>
                            <option value="昼食" selected>昼食</option>
                            <option value="おやつ">おやつ</option>
                            <option value="夕食">夕食</option>
                        </select>
                        <input name="restaurant" placeholder="お店・メニュー名..." required />
                        <input name="note" placeholder="キッズ席・アレルゲンメモ" />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>
            </div>

            <div id="sub-ekiben_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("sweet", 32)} 駅弁・SA・お土産図鑑＆7大アレルゲン除去</h2>
                    </div>
                    <div class="chips" style="margin-bottom:12px;">
                        <span class="meta">除外アレルゲン:</span>
                        $allergenChips
                    </div>
                    <div class="cards-grid">$regionalHtml</div>
                </section>
            </div>

            <div id="sub-packing_sub" class="subtab-panel">
                <section id="sec-checklist" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("backpack", 32)} スマート持ち物リスト</h2>
                        <span class="badge-count">完了 ${checklistDone}/${state.checklist.size} (${checklistPct}%)</span>
                    </div>
                    ${waveProgressBar(checklistPct, 12)}
                    <div class="chips" style="margin-bottom:10px;">
                        <span class="meta">ワンタップ追加:</span>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('基本セット'), '基本セットを追加しました')">基本セット</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('乳幼児'), '乳幼児セットを追加しました')">乳幼児</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('温泉'), '温泉セットを追加しました')">温泉</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/checklist-preset?preset=' + encodeURIComponent('花火・夏'), '花火・夏セットを追加しました')">花火・夏</button>
                    </div>
                    $checklistHtml
                    <form class="add-form ajax-form" action="/api/add-checklist" method="post">
                        <input name="name" placeholder="持ち物を追加..." required />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildCareTab(state: ShioriWebRenderState): String {
        val allSpots = state.prefsState.customRendezvousSpots + TravelCatalogs.defaultCrowdRendezvousSpots
        val spotsJson = buildString {
            append("[")
            allSpots.forEachIndexed { i, s ->
                if (i > 0) append(",")
                append("""{"id":"${esc(s.id)}","name":"${esc(s.name)}","cat":"${esc(s.category)}","lat":${s.latitude},"lon":${s.longitude},"note":"${esc(s.note)}"}""")
            }
            append("]")
        }
        val spotsListHtml = allSpots.joinToString("") { s ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(s.category)}</span>
                <div class="row-body">
                    <div class="row-title">${svgIcon("pin", 14)} ${esc(s.name)}</div>
                    <div class="row-note">${esc(s.note)} (${"%.4f".format(s.latitude)}, ${"%.4f".format(s.longitude)})</div>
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
                """ <a class="del-btn ajax-action" style="padding:2px 6px;" href="/api/delete-bath-type?name=$enc">削除</a>"""
            } else ""
            """<span class="chip">${svgIcon("onsen", 13)} ${esc(bt)}$delLink</span>"""
        }

        val onsenHtml = if (state.members.isEmpty()) {
            """<p class="empty">下のメンバー管理で家族を登録すると入浴回数を記録できます。</p>"""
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
                        <span>${esc(bathType)}: <strong>${cnt}回</strong></span>
                        <a class="step-btn ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=-1">-1</a>
                        <a class="step-btn step-plus ajax-action" href="/api/adjust-onsen?memberCode=$encCode&bathType=$encType&delta=1">+1</a>
                    </div>
                    """.trimIndent()
                }
                """
                <div class="glass-row" style="flex-direction:column;align-items:stretch;">
                    <div style="display:flex;justify-content:space-between;align-items:center;">
                        <div class="row-title">${svgIcon(member.avatar, 15)} ${esc(member.name)}</div>
                        <span class="badge-count">合計 ${total}回</span>
                    </div>
                    <div class="bath-grid">$pills</div>
                </div>
                """.trimIndent()
            }
        }

        val passports = state.prefsState.childPassports.ifEmpty { TravelCatalogs.defaultPassports }
        val passportsHtml = passports.joinToString("") { p ->
            val encName = URLEncoder.encode(p.memberName, "UTF-8")
            val isFever = p.latestTempC >= 37.5f
            val tempColor = if (isFever) "#ef4444" else "#10b981"
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div class="row-title">${svgIcon("heart", 16, tempColor)} ${esc(p.memberName)} (${esc(p.ageLabel)} / ${p.weightKg}kg)</div>
                    <span class="badge-count" style="color:$tempColor;">${"%.1f".format(p.latestTempC)}℃</span>
                </div>
                <div class="meta">平熱 ${"%.1f".format(p.normalTempC)}℃ ｜ 常備薬: ${esc(p.regularMedications)} ｜ アレルギー: ${esc(p.allergiesNote)}</div>
                <div style="display:flex;gap:8px;align-items:center;">
                    <a class="step-btn ajax-action" href="/api/update-passport-temp?name=$encName&delta=-0.2">-0.2℃</a>
                    <a class="step-btn step-plus ajax-action" href="/api/update-passport-temp?name=$encName&delta=0.2">+0.2℃</a>
                    ${if (p.motionSicknessProne) """<span class="chip">酔い止め推奨</span>""" else ""}
                </div>
            </div>
            """.trimIndent()
        }

        val triageHtml = TravelCatalogs.triageGuides.joinToString("") { g ->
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
                <div class="row-note"><strong>観察ポイント:</strong><ul style="margin:4px 0;padding-left:18px;">$checks</ul></div>
                <div class="row-note"><strong>初期対応:</strong><ul style="margin:4px 0;padding-left:18px;">$acts</ul></div>
            </div>
            """.trimIndent()
        }

        val membersListHtml = state.members.joinToString("") { m ->
            val encCode = URLEncoder.encode(m.code, "UTF-8")
            """
            <div class="glass-row">
                <div class="row-body"><div class="row-title">${svgIcon(m.avatar, 16)} ${esc(m.name)} (${esc(m.role)})</div></div>
                <a class="del-btn ajax-action" href="/api/delete-member?code=$encCode">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">メンバー登録なし</p>""" }

        return """
        <div id="tab-care" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="crowd_sub" onclick="switchSubTab('care','crowd_sub',this)">${svgIcon("shield", 14)} 混雑時モード</button>
                <button type="button" class="subtab-btn" data-sub="hydration_sub" onclick="switchSubTab('care','hydration_sub',this)">${svgIcon("water", 14)} 水分補給</button>
                <button type="button" class="subtab-btn" data-sub="onsen_sub" onclick="switchSubTab('care','onsen_sub',this)">${svgIcon("onsen", 14)} 温泉＆タイマー</button>
                <button type="button" class="subtab-btn" data-sub="passport_sub" onclick="switchSubTab('care','passport_sub',this)">${svgIcon("heart", 14)} 健康パス＆#8000</button>
            </div>

            <div id="sub-crowd_sub" class="subtab-panel active">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("compass", 32)} 圏外対応 混雑時モード（合流レーダー）</h2>
                        <button type="button" class="chip-btn" onclick="startCrowdRadar()">GPS方位取得</button>
                    </div>
                    <div style="display:flex;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
                        <button type="button" id="sosWhistleBtn" class="danger-btn" onclick="toggleSosWhistle()">${svgIcon("bell", 15)} SOS防犯ホイッスル鳴動</button>
                        <button type="button" id="sosStrobeBtn" class="chip-btn" onclick="toggleSosStrobe()">${svgIcon("sun", 15)} 画面SOSストロボ</button>
                    </div>
                    <div class="canvas-box" style="max-width:340px;margin:0 auto 12px auto;">
                        <canvas id="crowdRadarCanvas" class="interactive-canvas" width="320" height="320" data-spots='${spotsJson}'></canvas>
                    </div>
                    <div id="crowdRadarStatus" class="meta" style="text-align:center;margin-bottom:10px;">集合スポット一覧と方位コンパスを表示中</div>
                    $spotsListHtml
                    <form class="add-form ajax-form" action="/api/add-rendezvous-spot" method="post">
                        <input name="name" placeholder="新しい集合ポイント名 (例: 駅改札外・案内所前)" required />
                        <input name="note" placeholder="目印メモ" />
                        <button type="submit">+ 登録</button>
                    </form>
                </section>
            </div>

            <div id="sub-hydration_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("water", 32)} 熱中症・脱水対策 水分補給トラッカー</h2>
                        <span class="badge-count">${hydMl}ml / ${hydTarget}ml (${hydPct}%)</span>
                    </div>
                    ${waveProgressBar(hydPct, 16)}
                    <div class="chips" style="margin-top:12px;">
                        <button type="button" class="primary-btn" onclick="apiAction('/api/hydration-add?delta=200', '+200ml 記録しました')">+200ml (コップ1杯)</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=350', '+350ml 記録しました')">+350ml (缶)</button>
                        <button type="button" class="chip-btn" onclick="apiAction('/api/hydration-add?delta=500', '+500ml 記録しました')">+500ml (ペット)</button>
                        <button type="button" class="danger-btn" onclick="apiAction('/api/hydration-reset', '水分記録をリセットしました')">リセット</button>
                    </div>
                </section>
            </div>

            <div id="sub-onsen_sub" class="subtab-panel">
                <section id="sec-onsen" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("onsen", 32)} 温泉・入浴＆のぼせ防止タイマー</h2>
                        <span class="badge-count">${effectiveBathTypes.size}種類</span>
                    </div>
                    <div class="settlement-box" style="margin-bottom:12px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                            <div><strong>${svgIcon("clock", 15)} 15分入浴安全タイマー:</strong> <span id="onsenTimerDisplay" style="font-size:1.25rem;font-weight:800;color:var(--accent);">15:00</span></div>
                            <div style="display:flex;gap:6px;">
                                <button type="button" class="primary-btn" onclick="startOnsenTimer()">スタート</button>
                                <button type="button" class="chip-btn" onclick="resetOnsenTimer()">停止・リセット</button>
                            </div>
                        </div>
                    </div>
                    <div class="chips" style="margin-bottom:10px;">$bathTagsHtml</div>
                    <form class="add-form ajax-form" action="/api/add-bath-type" method="post" style="margin-bottom:14px;">
                        <input name="name" placeholder="浴槽タイプ追加 (例: サウナ / 貸切露天)" required />
                        <button type="submit">+ 浴槽追加</button>
                    </form>
                    $onsenHtml
                </section>
            </div>

            <div id="sub-passport_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("heart", 32)} 子ども健康パスポート＆救急ダイヤル</h2>
                            <div style="display:flex;gap:6px;">
                                <a class="chip-btn" href="tel:%238000">#8000 小児救急電話</a>
                                <a class="danger-btn" href="tel:119">119 救急通報</a>
                            </div>
                        </div>
                        <div class="cards-grid">$passportsHtml</div>
                        <form class="add-form ajax-form" action="/api/add-passport" method="post">
                            <input name="name" placeholder="お子さま名" required />
                            <input name="age" placeholder="年齢 (例: 5歳)" style="max-width:95px" />
                            <input name="weight" type="number" step="0.5" placeholder="体重kg" style="max-width:95px" />
                            <input name="normalTemp" type="number" step="0.1" value="36.6" placeholder="平熱" style="max-width:85px" />
                            <input name="meds" placeholder="常備薬" />
                            <input name="allergies" placeholder="アレルギー" />
                            <button type="submit">+ パスポート追加</button>
                        </form>
                    </section>

                    <section class="glass-card bento-full">
                        <div class="sec-head"><h2>${medallionIcon("shield", 32)} 小児トリアージ初期対応ガイド</h2></div>
                        <div class="cards-grid">$triageHtml</div>
                    </section>

                    <section id="sec-members" class="glass-card bento-full">
                        <div class="sec-head"><h2>${medallionIcon("family", 32)} 参加メンバー管理</h2></div>
                        $membersListHtml
                        <form class="add-form ajax-form" action="/api/add-member" method="post">
                            <input name="name" placeholder="家族・同行者名" required />
                            <select name="role" class="select-input">
                                <option value="パパ">パパ</option>
                                <option value="ママ">ママ</option>
                                <option value="子ども">子ども</option>
                                <option value="祖父母">祖父母</option>
                                <option value="同行家族">同行家族</option>
                            </select>
                            <button type="submit">+ メンバー追加</button>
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
