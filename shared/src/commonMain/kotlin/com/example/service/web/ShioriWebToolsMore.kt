package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.localizeReservationStatus
import com.example.core.platform.fmt
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriPaperSize
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon

internal object ShioriWebToolsMore {

    fun buildAiTab(state: ShioriWebRenderState): String {
        val s = state.strings
        val w = state.web
        val memoriesHtml = state.agentMemories.joinToString("") { mem ->
            """
            <div class="glass-row">
                ${if (Regex("[A-Z_]+").matches(mem.category)) "" else """<span class="time-pill">${esc(mem.category)}</span>"""}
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
                    <div class="meta">${esc(SaidText.say("好みを書くと、AIが旅のしおりを作ります。そのまま印刷もできます", state.language))}</div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("ai", 32)} ${esc(s.aiTitle)}</h2>
                        $keyBadge
                    </div>
                    <form class="add-form ajax-form" action="/api/ai-config" method="post" style="margin-bottom:12px;">
                        <input name="persona" value="${esc(state.prefsState.aiPersona)}" placeholder="${esc(s.aiPersonaLabel)}" />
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
                        <span class="badge-count">${esc(w.countItemsFmt.fmt(state.agentMemories.size))}</span>
                    </div>
                    $memoriesHtml
                    <form class="add-form ajax-form" action="/api/ai-add-memory" method="post">
                        <input name="category" type="hidden" value="FAMILY_PREFERENCE" />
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
                <button type="button" class="subtab-btn" data-sub="hud_sub" onclick="switchSubTab('tools','hud_sub',this)">${svgIcon("car", 14)} <span class="with-place">${esc(s.toolsGames.hudTitle)}</span><span class="without-place">${esc(s.toolsGames.astroTitle)}</span></button>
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
                            <span id="puzzleStatus" class="badge-count">${esc(s.extra.puzzleMovesFmt.fmt(0))}</span>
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
                    <section class="glass-card with-place">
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
                    <select name="appLanguage" class="select-input" aria-label="${esc(w.collabLangLabel)}">${ShioriWebTools.languageOptionsHtml(state.prefsState.appLanguageCode)}</select>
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
                    <button type="button" class="subtab-btn" data-shiori-tab="saved" onclick="switchShioriStudioTab('saved')">${svgIcon("book_open", 14)} ${esc(w.modalShioriSavedTabFmt.fmt(state.prefsState.savedShioriEditions.size))}</button>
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
                    <div class="meta" style="margin-bottom:8px;">${esc(SaidText.say("好みを書くと、AIが旅のしおりを作ります。そのまま印刷もできます", state.language))}</div>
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
