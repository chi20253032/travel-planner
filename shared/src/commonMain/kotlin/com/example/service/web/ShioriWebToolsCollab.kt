package com.example.service.web

import com.example.core.i18n.SaidText
import com.example.data.catalog.TripTool
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.localizeInvitePermission
import com.example.core.i18n.localizeInviteStatus
import com.example.core.i18n.localizeRole
import com.example.core.platform.fmt
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon

internal object ShioriWebToolsCollab {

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
            val meta = w.collabInviteMetaFmt.fmt(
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
                <span class="time-pill">${esc(w.collabRoomFmt.fmt(r.roomNumber))}</span>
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

        val extensionsHtml = TripTool.entries.joinToString("") { tool ->
            val enabled = tool.shown(state.prefsState.enabledExtensions)
            val btnCls = if (enabled) "chip-btn active" else "chip-btn"
            val label = if (enabled) s.extra.collabExtensionActive else s.extra.collabExtensionInactive
            """
            <div class="glass-row">
                <div class="row-body">
                    <div class="row-title">${svgIcon(tool.glyph, 16)} ${esc(tool.title(s))}</div>
                </div>
                <a class="$btnCls ajax-action" href="/api/toggle-extension?id=${esc(tool.away)}">${esc(label)}</a>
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
                        <span class="badge-count">${esc(w.countItemsFmt.fmt(state.accounts.size))}</span>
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
                        <span class="badge-count">${esc(w.countItemsFmt.fmt(state.chatMessages.size))}</span>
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
                        <select name="appLanguage" class="select-input" aria-label="${esc(w.collabLangLabel)}">${ShioriWebTools.languageOptionsHtml(state.prefsState.appLanguageCode)}</select>
                        <select name="darkMode" class="select-input">
                            <option value="0" ${if (!state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabLight)}</option>
                            <option value="1" ${if (state.prefsState.isDarkMode) "selected" else ""}>${esc(w.collabDark)}</option>
                        </select>
                        <select name="oledBlack" class="select-input">
                            <option value="0" ${if (!state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabNormalDark)}</option>
                            <option value="1" ${if (state.prefsState.oledBlack) "selected" else ""}>${esc(w.collabOled)}</option>
                        </select>
                        <input name="title" value="${esc(state.customTitle)}" placeholder="${esc(s.extra.modalShioriTitlePlaceholder)}" />
                        ${ShioriWebUiHelpers.field(s.extra.modalFontSizeLabel, """<input name="fontScale" type="number" min="0.85" max="1.30" step="0.05" value="${state.prefsState.fontScale}" style="max-width:95px" />""")}
                        ${ShioriWebUiHelpers.field(SaidText.say("しおりの色", state.language), """<input name="color" type="color" value="${esc(state.customColor)}" style="max-width:64px;padding:4px;min-height:40px" />""")}
                        <button type="submit">${esc(w.collabSaveSync)}</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("layers", 32)} ${esc(SaidText.say("使う道具", state.language))}</h2></div>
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
}
