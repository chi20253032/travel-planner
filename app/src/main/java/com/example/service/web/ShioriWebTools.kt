package com.example.service.web

import com.example.data.catalog.TravelCatalogs
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.TripAnalyticsEngine
import com.example.service.GeminiService
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriPaperSize
import com.example.service.web.ShioriWebUiHelpers.esc
import com.example.service.web.ShioriWebUiHelpers.medallionIcon
import com.example.service.web.ShioriWebUiHelpers.svgIcon
import java.time.LocalDate

object ShioriWebTools {

    fun buildWalletTab(state: ShioriWebRenderState): String {
        val budget = state.budget
        val totalBudget = budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L
        val actualExpenseTotal = state.expenses.sumOf { it.amount }
        val budgetSegments = TripAnalyticsEngine.buildBudgetSegments(budget)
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
                """<span class="conflict-pill" style="margin-left:auto;">予算超過 +¥${"%,d".format(actualExpenseTotal - totalBudget)}</span>"""
            } else ""
            """
            <div class="budget-stack-bar" role="img" aria-label="予算カテゴリ内訳グラフ">$segDivs</div>
            <div class="budget-legend">$legendItems $overNote</div>
            """.trimIndent()
        } else ""
        val defaultPayer = state.members.firstOrNull()?.name ?: "家族"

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
                <div style="font-weight:800;margin-bottom:6px;">${svgIcon("scale", 15)} おすすめ最小送金ルート（合計 ¥${"%,d".format(state.settlementSummary.totalExpense)}）</div>
                <table class="settle-table"><tbody>$rows</tbody></table>
            </div>
            """.trimIndent()
        } else ""

        val expensesHtml = state.expenses.joinToString("") { exp ->
            val searchText = esc("${exp.title} ${exp.paidByMember} ${exp.category}".lowercase())
            """
            <div class="glass-row searchable" data-search="$searchText">
                <span class="time-pill">${esc(exp.category)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(exp.title)} — ¥${"%,d".format(exp.amount)}</div>
                    <div class="row-note">立替: ${esc(exp.paidByMember)} (${esc(exp.date)})</div>
                </div>
                <a class="del-btn ajax-action" href="/api/delete-expense?id=${exp.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">立替支出はまだ記録されていません。</p>""" }

        val taxiHistoryHtml = state.taxiBookings.joinToString("") { b ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(b.provider)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(b.origin)} → ${esc(b.destination)} (約¥${"%,d".format(b.estimatedFareJpy)})</div>
                    <div class="row-note">${esc(b.vehicleType)} / 約${b.estimatedMinutes}分 / ${if (b.hasChildSeat) "チャイルドシート希望" else "通常席"}</div>
                </div>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">タクシー配車記録はまだありません。</p>""" }

        val photosHtml = state.photos.joinToString("") { ph ->
            """
            <div class="photo-card">
                <img src="${esc(ph.photoUri)}" alt="旅行アルバム写真" onclick="openLightbox(this.src)" />
                <button type="button" class="photo-del" onclick="apiAction('/api/delete-photo?id=${ph.id}', '写真を削除しました')">削除</button>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">写真はまだありません。下のボタンからアップロードできます。</p>""" }

        val bingoItems = state.prefsState.bingoItems.ifEmpty { TravelCatalogs.cleanBingoItems }
        val completedSet = bingoItems.filter { it.isCompleted }.map { it.index }.toSet()
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        val completedLines = lines.count { line -> line.all { it in completedSet } }
        val bingoCellsHtml = bingoItems.sortedBy { it.index }.joinToString("") { cell ->
            val cls = if (cell.isCompleted) "bingo-cell done" else "bingo-cell"
            """
            <a class="$cls ajax-action" href="/api/toggle-bingo?index=${cell.index}">
                ${svgIcon(cell.emoji, 22)}
                <div style="font-size:0.78rem;font-weight:800;">${esc(cell.title)}</div>
                <span class="badge-count">${if (cell.isCompleted) "達成 +${cell.bonusPoints}pt" else "+${cell.bonusPoints}pt"}</span>
            </a>
            """.trimIndent()
        }

        val stampsHtml = state.stamps.joinToString("") { st ->
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div class="row-title">${svgIcon(st.stampIcon, 18, st.colorHex)} ${esc(st.title)}</div>
                    <a class="del-btn ajax-action" href="/api/delete-stamp?id=${st.id}">削除</a>
                </div>
                <div class="meta">${esc(st.spotCategory)} ｜ 記録者: ${esc(st.stampedByName)}</div>
                ${if (st.memo.isNotBlank()) """<div class="row-note">${esc(st.memo)}</div>""" else ""}
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">まだデジタル記念スタンプはありません。</p>""" }

        val capsules = state.prefsState.timeCapsules.ifEmpty { TravelCatalogs.defaultCapsules }
        val currentYear = LocalDate.now().year
        val capsulesHtml = capsules.joinToString("") { cap ->
            val isUnlocked = currentYear >= cap.targetOpenYear
            val badge = if (isUnlocked) "開封OK!" else "開封まであと ${cap.targetOpenYear - currentYear}年"
            """
            <div class="sub-card">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div class="row-title">${svgIcon(if (isUnlocked) "capsule" else "lock", 16)} ${esc(cap.title)}</div>
                    <span class="badge-count">$badge (${cap.targetOpenYear}年)</span>
                </div>
                <div class="meta">作成: ${esc(cap.author)} (${esc(cap.createdAt)}) ｜ ${esc(cap.memorySummary)}</div>
                <div class="settlement-box">${if (isUnlocked) esc(cap.message) else "未来の家族へのメッセージ（${cap.targetOpenYear}年に開封予定）: " + esc(cap.message)}</div>
            </div>
            """.trimIndent()
        }

        return """
        <div id="tab-wallet" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="budget_sub" onclick="switchSubTab('wallet','budget_sub',this)">${svgIcon("wallet", 14)} 予算・割勘・タクシー</button>
                <button type="button" class="subtab-btn" data-sub="photos_sub" onclick="switchSubTab('wallet','photos_sub',this)">${svgIcon("camera", 14)} 旅フォト</button>
                <button type="button" class="subtab-btn" data-sub="stamps_sub" onclick="switchSubTab('wallet','stamps_sub',this)">${svgIcon("stamp", 14)} スタンプ・ビンゴ</button>
                <button type="button" class="subtab-btn" data-sub="capsule_sub" onclick="switchSubTab('wallet','capsule_sub',this)">${svgIcon("capsule", 14)} タイムカプセル</button>
            </div>

            <div id="sub-budget_sub" class="subtab-panel active">
                <div class="bento-grid">
                    <section id="sec-budget" class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("wallet", 32)} 旅の予算＆立替スマート精算</h2>
                            <span class="badge-count">計画 ¥${"%,d".format(totalBudget)} / 実支出 ¥${"%,d".format(actualExpenseTotal)}</span>
                        </div>
                        $budgetBarHtml
                        <div class="chips">
                            <span class="chip">${svgIcon("train", 14)} 交通 ¥${"%,d".format(budget?.transportCost ?: 0)}</span>
                            <span class="chip">${svgIcon("hotel", 14)} 宿泊 ¥${"%,d".format(budget?.accommodationCost ?: 0)}</span>
                            <span class="chip">${svgIcon("food", 14)} 食費 ¥${"%,d".format(budget?.foodCost ?: 0)}</span>
                            <span class="chip">${svgIcon("gift", 14)} お土産 ¥${"%,d".format(budget?.souvenirCost ?: 0)}</span>
                            <span class="chip">${svgIcon("receipt", 14)} その他 ¥${"%,d".format(budget?.otherCost ?: 0)}</span>
                        </div>
                        <form class="add-form ajax-form" action="/api/update-budget" method="post">
                            <input name="transport" type="number" min="0" value="${budget?.transportCost ?: 0}" placeholder="交通費" style="max-width:110px" />
                            <input name="accom" type="number" min="0" value="${budget?.accommodationCost ?: 0}" placeholder="宿泊費" style="max-width:110px" />
                            <input name="food" type="number" min="0" value="${budget?.foodCost ?: 0}" placeholder="食費" style="max-width:110px" />
                            <input name="souvenir" type="number" min="0" value="${budget?.souvenirCost ?: 0}" placeholder="お土産" style="max-width:110px" />
                            <input name="other" type="number" min="0" value="${budget?.otherCost ?: 0}" placeholder="その他" style="max-width:110px" />
                            <button type="submit">予算を更新</button>
                        </form>
                        $settlementHtml
                        <h3 class="day-heading">${svgIcon("receipt", 15)} 立替支出ログ</h3>
                        $expensesHtml
                        <form class="add-form ajax-form" action="/api/add-expense" method="post">
                            <input name="title" placeholder="支出内容 (例: 家族夕食)" required />
                            <input name="amount" type="number" min="1" placeholder="金額(円)" style="max-width:120px" required />
                            <input name="paidBy" value="${esc(defaultPayer)}" placeholder="支払者" style="max-width:100px" />
                            <input name="category" value="飲食" placeholder="分類" style="max-width:84px" />
                            <button type="submit">+ 記録</button>
                        </form>
                    </section>

                    <section class="glass-card bento-full">
                        <div class="sec-head">
                            <h2>${medallionIcon("car", 32)} タクシー配車比較＆履歴 (GO / Uber / DiDi / Waymo)</h2>
                            <button type="button" class="primary-btn" onclick="loadTaxiQuotes()">見積もり比較</button>
                        </div>
                        <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                            <input id="taxiOriginInput" value="${esc(state.plan.homeLocation.ifBlank { "現在地" })}" placeholder="乗車地" />
                            <input id="taxiDestInput" value="${esc(state.plan.destinations.ifBlank { "目的地駅" })}" placeholder="降車地" />
                            <input id="taxiKmInput" type="number" min="1" max="120" value="4.5" step="0.5" style="max-width:90px" />
                            <label class="chip"><input id="taxiChildSeat" type="checkbox" checked /> チャイルドシート</label>
                        </div>
                        <div id="taxiQuotesBox" class="cards-grid" style="margin-bottom:12px;"></div>
                        <h3 class="day-heading">配車・見積もり履歴</h3>
                        $taxiHistoryHtml
                    </section>
                </div>
            </div>

            <div id="sub-photos_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("camera", 32)} ファミリー旅フォトアルバム</h2>
                        <span class="badge-count">${state.photos.size}枚</span>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:12px;">
                        <input id="photoUploadInput" type="file" accept="image/*" />
                        <button type="button" class="primary-btn" onclick="uploadPhotoFile()">画像をアルバムに追加</button>
                    </div>
                    <div class="photo-grid">$photosHtml</div>
                </section>
            </div>

            <div id="sub-stamps_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("trophy", 32)} 3x3 お出かけビンゴ</h2>
                            <span class="badge-count">${completedSet.size}/9達成 (${completedLines}ライン)</span>
                        </div>
                        <div class="bingo-grid">$bingoCellsHtml</div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("stamp", 32)} デジタル旅スタンプ帳</h2>
                            <span class="badge-count">${state.stamps.size}個</span>
                        </div>
                        <div class="cards-grid" style="margin-bottom:12px;">$stampsHtml</div>
                        <form class="add-form ajax-form" action="/api/add-stamp" method="post">
                            <input name="title" placeholder="スタンプスポット名..." required />
                            <select name="icon" class="select-input">
                                <option value="travel_onsen">温泉</option>
                                <option value="travel_shrine">神社・展望</option>
                                <option value="travel_train">鉄道・駅</option>
                                <option value="fireworks">花火・祭り</option>
                                <option value="food_bento">ご当地グルメ</option>
                            </select>
                            <input name="byName" value="${esc(defaultPayer)}" placeholder="押印者" style="max-width:100px" />
                            <input name="memo" placeholder="思い出メモ" />
                            <button type="submit">押印する</button>
                        </form>
                    </section>
                </div>
            </div>

            <div id="sub-capsule_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("capsule", 32)} 未来へ贈る家族タイムカプセル</h2>
                        <span class="badge-count">${capsules.size}通</span>
                    </div>
                    <div class="cards-grid" style="margin-bottom:12px;">$capsulesHtml</div>
                    <form class="add-form ajax-form" action="/api/add-capsule" method="post">
                        <input name="title" placeholder="カプセルのタイトル" required />
                        <input name="openYear" type="number" min="2025" max="2060" value="2028" style="max-width:95px" />
                        <input name="author" value="${esc(defaultPayer)}" placeholder="差出人" style="max-width:100px" />
                        <input name="message" placeholder="未来の家族へメッセージ..." required />
                        <button type="submit">タイムカプセル封印</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildCollabTab(state: ShioriWebRenderState): String {
        val defaultPayer = state.members.firstOrNull()?.name ?: "家族"

        val accountsHtml = state.accounts.joinToString("") { acc ->
            val active = acc.id == state.prefsState.selectedAccountId
            val badge = if (active) """<span class="time-pill">使用中</span>""" else ""
            """
            <div class="glass-row">
                <div class="row-body">
                    <div class="row-title">${svgIcon(acc.avatarEmoji, 16, acc.themeColorHex)} ${esc(acc.username)} (${esc(acc.familyRole)}) $badge</div>
                    <div class="row-note">${if (acc.isAdmin) "管理者 " else ""}${esc(acc.preferences)}</div>
                </div>
                ${if (!active) """<a class="chip-btn ajax-action" href="/api/switch-account?id=${esc(acc.id)}">切替</a>""" else ""}
                ${if (state.accounts.size > 1) """<a class="del-btn ajax-action" href="/api/delete-account?id=${esc(acc.id)}">削除</a>""" else ""}
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">アカウント未登録</p>""" }

        val invitesHtml = state.invites.joinToString("") { inv ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(inv.inviteCode)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(inv.contactEmailOrPhone)} (${esc(inv.invitedRole)})</div>
                    <div class="row-note">状態: ${esc(inv.status)} ｜ 権限: ${esc(inv.permission)}</div>
                </div>
                <a class="chip-btn ajax-action" href="/api/redeem-invite?code=${esc(inv.inviteCode)}">参加確定</a>
                <a class="del-btn ajax-action" href="/api/delete-invite?id=${inv.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">発行済みの家族招待コードはありません。</p>""" }

        val roomHtml = state.roomAllocations.joinToString("") { r ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(r.roomNumber)}号室</span>
                <div class="row-body">
                    <div class="row-title">${esc(r.roomName)} : ${esc(r.members)}</div>
                    ${if (r.note.isNotBlank()) """<div class="row-note">${esc(r.note)}</div>""" else ""}
                </div>
                <a class="del-btn ajax-action" href="/api/delete-room?id=${r.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">部屋割り未設定</p>""" }

        val hexColorRegex = Regex("^#[0-9A-Fa-f]{6}$")
        val stickyHtml = state.stickyNotes.joinToString("") { n ->
            val safeBg = if (hexColorRegex.matches(n.colorHex.trim())) n.colorHex.trim() else "#FEF08A"
            """
            <div class="sticky-card" style="background:$safeBg;">
                <div class="sticky-head">
                    <span>${svgIcon(n.stickerEmoji, 14)} <strong>${esc(n.author)}</strong></span>
                    <a class="del-btn ajax-action" href="/api/delete-sticky?id=${n.id}">削除</a>
                </div>
                <div class="sticky-text">${esc(n.content)}</div>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">付箋メモはありません。</p>""" }

        val chatHtml = state.chatMessages.takeLast(30).joinToString("") { m ->
            """<div class="chat-bubble"><strong>${esc(m.sender)}</strong><span>${esc(m.messageText)}</span></div>"""
        }.ifBlank { """<p class="empty">メッセージはまだありません。</p>""" }

        val themeButtons = ExpressiveThemeId.entries.joinToString("") { t ->
            val sel = if (t == state.prefsState.themeId) " selected" else ""
            """<option value="${t.name}"$sel>${esc(t.displayName)} - ${esc(t.tagline)}</option>"""
        }

        val extensionsHtml = TravelCatalogs.extensionModules.joinToString("") { ext ->
            val enabled = state.prefsState.enabledExtensions.contains(ext.id)
            val btnCls = if (enabled) "chip-btn active" else "chip-btn"
            """
            <div class="glass-row">
                <div class="row-body">
                    <div class="row-title">${svgIcon(ext.emoji, 16)} ${esc(ext.name)} <small>[${esc(ext.category)}]</small></div>
                    <div class="row-note">${esc(ext.summary)}</div>
                </div>
                <a class="$btnCls ajax-action" href="/api/toggle-extension?id=${esc(ext.id)}">${if (enabled) "有効" else "無効"}</a>
            </div>
            """.trimIndent()
        }

        val stickersPreview = state.prefsState.customStickers.joinToString("") { st ->
            """<span class="chip">${svgIcon(st, 15)} ${esc(st)}</span>"""
        }

        return """
        <div id="tab-collab" class="tab-pane">
            <div class="bento-grid">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("users", 32)} マルチアカウント切替＆プロフィール</h2>
                        <span class="badge-count">${state.accounts.size}件</span>
                    </div>
                    $accountsHtml
                    <form class="add-form ajax-form" action="/api/save-account" method="post">
                        <input name="username" placeholder="ユーザー名" required />
                        <input name="role" value="家族" placeholder="役割" style="max-width:90px" />
                        <select name="avatar" class="select-input">
                            <option value="avatar_fox">キツネ</option>
                            <option value="avatar_bear">クマ</option>
                            <option value="avatar_rabbit">ウサギ</option>
                            <option value="avatar_panda">パンダ</option>
                            <option value="avatar_owl">フクロウ</option>
                        </select>
                        <input name="preferences" placeholder="好み・配慮メモ" />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("ticket", 32)} ファミリーグループ招待＆参加</h2>
                    </div>
                    $invitesHtml
                    <form class="add-form ajax-form" action="/api/add-invite" method="post">
                        <input name="contact" placeholder="招待したい家族名・連絡先" required />
                        <input name="role" value="家族" style="max-width:85px" />
                        <button type="submit">招待コード発行</button>
                    </form>
                    <form class="add-form ajax-form" action="/api/redeem-invite" method="post">
                        <input name="code" placeholder="FAM-XXXX コードを入力..." required />
                        <button type="submit">参加確定</button>
                    </form>
                </section>

                <section id="sec-rooms" class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("hotel", 32)} 部屋割り＆付箋メモボード</h2></div>
                    $roomHtml
                    <form class="add-form ajax-form" action="/api/add-room" method="post">
                        <input name="roomNumber" placeholder="部屋番号" style="max-width:95px" />
                        <input name="roomName" placeholder="部屋タイプ (和洋室)" style="max-width:130px" />
                        <input name="members" placeholder="宿泊メンバー" required />
                        <button type="submit">+ 部屋割り</button>
                    </form>
                    <div class="sticky-grid">$stickyHtml</div>
                    <form class="add-form ajax-form" action="/api/add-sticky" method="post">
                        <input name="author" value="${esc(defaultPayer)}" style="max-width:95px" />
                        <select name="emoji" class="select-input">
                            <option value="pin">ピン</option>
                            <option value="star">星</option>
                            <option value="sparkles">きらめき</option>
                            <option value="food_bento">食事</option>
                            <option value="travel_onsen">温泉</option>
                        </select>
                        <input name="content" placeholder="付箋メモを残す..." required />
                        <button type="submit">貼る</button>
                    </form>
                </section>

                <section id="sec-chat" class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("chat", 32)} ファミリーチャット</h2>
                        <span class="badge-count">${state.chatMessages.size}件</span>
                    </div>
                    <div class="chat-feed">$chatHtml</div>
                    <form class="add-form ajax-form" action="/api/send-chat" method="post">
                        <input name="sender" value="${esc(defaultPayer)}" style="max-width:105px" />
                        <input name="message" placeholder="家族へメッセージを送る..." required />
                        <button type="submit">送信</button>
                    </form>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head"><h2>${medallionIcon("theme", 32)} テーマ・ダークモード・しおりデザイン設定</h2></div>
                    <form class="add-form ajax-form" action="/api/update-settings" method="post">
                        <select name="themeId" class="select-input">$themeButtons</select>
                        <select name="darkMode" class="select-input">
                            <option value="0" ${if (!state.prefsState.isDarkMode) "selected" else ""}>ライトモード</option>
                            <option value="1" ${if (state.prefsState.isDarkMode) "selected" else ""}>ダークモード</option>
                        </select>
                        <select name="oledBlack" class="select-input">
                            <option value="0" ${if (!state.prefsState.oledBlack) "selected" else ""}>通常ダーク</option>
                            <option value="1" ${if (state.prefsState.oledBlack) "selected" else ""}>OLED完全黒</option>
                        </select>
                        <input name="title" value="${esc(state.customTitle)}" placeholder="しおりタイトル" />
                        <input name="fontScale" type="number" min="0.85" max="1.30" step="0.05" value="${state.prefsState.fontScale}" style="max-width:95px" title="文字倍率" />
                        <input name="color" type="color" value="${esc(state.customColor)}" style="max-width:64px;padding:4px;" />
                        <button type="submit">設定をアプリと同期保存</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("layers", 32)} 旅ラボ 拡張機能＆ステッカー</h2></div>
                    $extensionsHtml
                    <div class="chips">$stickersPreview</div>
                    <form class="add-form ajax-form" action="/api/add-sticker" method="post">
                        <input name="sticker" placeholder="ステッカーキー/文字追加 (例: travel_train)" required />
                        <button type="submit">+ 追加</button>
                    </form>
                </section>

                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("printer", 32)} しおり印刷・AIコード製本＆バックアップ</h2></div>
                    <div class="chips" style="margin-bottom:10px;">
                        <button type="button" class="primary-btn" onclick="openShioriStudio(false)">${svgIcon("printer", 14)} しおり製本・印刷スタジオ</button>
                        <button type="button" class="chip-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} AIコードしおり工房</button>
                        <button type="button" class="chip-btn" onclick="exportShareCode(0)">${svgIcon("copy", 14)} 現プラン SHIORI3 生成</button>
                        <button type="button" class="chip-btn" onclick="exportShareCode(1)">全プラン一括生成</button>
                        <a class="chip-btn" href="/api/export-multi.json" download>全プランJSON</a>
                        <a class="chip-btn ajax-action" href="/api/deduplicate">${svgIcon("broom", 14)} 重複データ整理</a>
                    </div>
                    <textarea id="shareCodePayloadBox" class="text-input" rows="3" placeholder="SHIORI3:... または JSONバックアップ文字列を貼り付けてインポート"></textarea>
                    <div style="display:flex;gap:8px;margin-top:8px;flex-wrap:wrap;">
                        <button type="button" class="primary-btn" onclick="importSharePayload()">共有コード / JSON を読込</button>
                        <input id="jsonFileImportInput" type="file" accept=".json,application/json" onchange="importJsonFile(this)" />
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("globe", 32)} Keep Android Open (#KeepAndroidOpen)</h2>
                        <a class="primary-btn" href="https://keepandroidopen.org" target="_blank" rel="noopener noreferrer">公式サイトを開く</a>
                    </div>
                    <div class="meta">本アプリは GitHub Releases / Obtainium / Shizuku 連携による自由なオープンAPK配布を支持しています。端末の所有者が自分で選んだアプリを自由にインストールできるオープンな Android を守りましょう (https://keepandroidopen.org)。</div>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildAiTab(state: ShioriWebRenderState): String {
        val memoriesHtml = state.agentMemories.joinToString("") { mem ->
            """
            <div class="glass-row">
                <span class="time-pill">${esc(mem.category)}</span>
                <div class="row-body">
                    <div class="row-title">${esc(mem.memoryKey)}</div>
                    <div class="row-note">${esc(mem.memoryValue)}</div>
                </div>
                <a class="del-btn ajax-action" href="/api/ai-delete-memory?id=${mem.id}">削除</a>
            </div>
            """.trimIndent()
        }.ifBlank { """<p class="empty">保存された長期メモリはありません。</p>""" }

        val keyBadge = if (state.hasGeminiKey) {
            """<span class="badge-count" style="color:#10b981;">Firebase AI Logic · Gemini 4 Hydrogen (APIキー不要)</span>"""
        } else {
            """<span class="badge-count" style="color:#f59e0b;">AI停止中</span>"""
        }

        return """
        <div id="tab-ai" class="tab-pane">
            <div class="bento-grid">
                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("code_spark", 32)} AIコードしおり工房 (HTML5/CSS3/SVG自動設計)</h2>
                        <button type="button" class="primary-btn" onclick="openShioriStudio(true)">${svgIcon("code_spark", 14)} AIコードしおり工房を開く</button>
                    </div>
                    <div class="meta">画像生成を使わず、Gemini 4 Hydrogen が印刷専用HTML/CSS/SVGコードを直接書いてオリジナルしおりを製本します。生成後の追加修正やコード編集・そのまま印刷にも対応しています。</div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("ai", 32)} AI旅ナビ コンシェルジュ (Gemini 4 Hydrogen)</h2>
                        $keyBadge
                    </div>
                    <form class="add-form ajax-form" action="/api/ai-config" method="post" style="margin-bottom:12px;">
                        <input name="persona" value="${esc(state.prefsState.aiPersona)}" placeholder="ペルソナ設定" />
                        <input name="temp" type="number" min="0" max="1.3" step="0.1" value="${state.prefsState.aiTemperature}" style="max-width:85px" />
                        <select name="killSwitch" class="select-input">
                            <option value="0" ${if (!state.prefsState.aiKillSwitchActive) "selected" else ""}>AI稼働中</option>
                            <option value="1" ${if (state.prefsState.aiKillSwitchActive) "selected" else ""}>緊急停止 (キルスイッチ)</option>
                        </select>
                        <button type="submit">AI設定保存</button>
                    </form>

                    <div id="aiChatFeed" class="chat-feed" style="margin-bottom:10px;">
                        <div class="chat-bubble">
                            <strong>旅ナビ AI</strong>
                            <span>こんにちは！現在の旅行プランや家族メンバーに合わせて日程・持ち物・グルメを提案できます。</span>
                        </div>
                    </div>
                    <div id="aiProposalsBox" style="margin-bottom:10px;"></div>

                    <div class="add-form" style="margin-top:0;">
                        <input id="aiPromptInput" placeholder="例: 雨の日向けの午前プランを追加して、持ち物も教えて" />
                        <input id="aiPhotoInput" type="file" accept="image/*" style="max-width:210px;" />
                        <button type="button" id="aiSendBtn" class="primary-btn" onclick="sendAiPrompt()">AIに質問</button>
                    </div>
                </section>

                <section class="glass-card bento-full">
                    <div class="sec-head">
                        <h2>${medallionIcon("brain", 32)} 家族の長期AIメモリ</h2>
                        <span class="badge-count">${state.agentMemories.size}件</span>
                    </div>
                    $memoriesHtml
                    <form class="add-form ajax-form" action="/api/ai-add-memory" method="post">
                        <input name="category" value="FAMILY_PREFERENCE" style="max-width:160px" />
                        <input name="key" placeholder="項目 (例: 卵アレルギー / ベビーカー)" required />
                        <input name="value" placeholder="詳細メモリ..." required />
                        <button type="submit">+ メモリ登録</button>
                    </form>
                </section>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildToolsTab(state: ShioriWebRenderState): String {
        val defaultDest = state.plan.destinations.ifBlank { "箱根町" }
        return """
        <div id="tab-tools" class="tab-pane">
            <div class="subtab-bar">
                <button type="button" class="subtab-btn active" data-sub="games_sub" onclick="switchSubTab('tools','games_sub',this)">${svgIcon("gamepad", 14)} ミニゲームハブ</button>
                <button type="button" class="subtab-btn" data-sub="wiki_sub" onclick="switchSubTab('tools','wiki_sub',this)">${svgIcon("audio", 14)} Wikipedia音声ガイド</button>
                <button type="button" class="subtab-btn" data-sub="vr_sub" onclick="switchSubTab('tools','vr_sub',this)">${svgIcon("vr", 14)} 360 VR＆地図</button>
                <button type="button" class="subtab-btn" data-sub="hud_sub" onclick="switchSubTab('tools','hud_sub',this)">${svgIcon("car", 14)} ドライブHUD・星空</button>
            </div>

            <div id="sub-games_sub" class="subtab-panel active">
                <section class="glass-card">
                    <div class="sec-head">
                        <h2>${medallionIcon("gamepad", 32)} 移動中ミニゲームハブ (全4エンジン完全プレイ可能)</h2>
                        <div class="chips" style="margin-top:0;">
                            <button type="button" class="chip-btn game-sel-btn active" onclick="selectMiniGame('bedwars', this)">2D Hive Bedwars</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('quiz', this)">旅トリビアクイズ</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('puzzle', this)">3x3 パズル</button>
                            <button type="button" class="chip-btn game-sel-btn" onclick="selectMiniGame('sugoroku', this)">家族スゴロク</button>
                        </div>
                    </div>

                    <div id="game-panel-bedwars" class="game-panel">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
                            <div id="bwHudText" class="badge-count">HP:100 | 鉄:8 | エメラルド:0 | 防壁:6</div>
                            <button type="button" class="chip-btn" onclick="bwReset()">リスタート</button>
                        </div>
                        <div class="canvas-box" style="max-width:600px;margin:0 auto;">
                            <canvas id="bedwarsCanvas" class="interactive-canvas" width="560" height="240"></canvas>
                        </div>
                        <div id="bwLog" class="meta" style="text-align:center;margin-top:6px;">WASDまたは十字ボタンで移動・敵ベッドを攻撃！</div>
                        <div style="display:flex;flex-wrap:wrap;justify-content:center;align-items:center;gap:14px;margin-top:8px;">
                            <div class="dpad">
                                <div></div><button type="button" onclick="bwMove(0,-0.08)">上</button><div></div>
                                <button type="button" onclick="bwMove(-0.08,0)">左</button><button type="button" onclick="bwAttack()">攻撃</button><button type="button" onclick="bwMove(0.08,0)">右</button>
                                <div></div><button type="button" onclick="bwMove(0,0.08)">下</button><div></div>
                            </div>
                            <div style="display:flex;flex-direction:column;gap:6px;">
                                <button type="button" class="chip-btn" onclick="bwBuy('sword')">石の剣強化 (鉄6)</button>
                                <button type="button" class="chip-btn" onclick="bwBuy('shield')">ベッド黒曜石防衛 (エメラルド2)</button>
                                <button type="button" class="chip-btn" onclick="bwBuy('heal')">金リンゴ回復 (鉄5)</button>
                            </div>
                        </div>
                    </div>

                    <div id="game-panel-quiz" class="game-panel" style="display:none;">
                        <div id="quizBox" class="settlement-box"></div>
                    </div>

                    <div id="game-panel-puzzle" class="game-panel" style="display:none;">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                            <span id="puzzleStatus" class="badge-count">手数: 0</span>
                            <button type="button" class="chip-btn" onclick="puzzleShuffle()">シャッフル</button>
                        </div>
                        <div id="puzzleGrid" style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;max-width:300px;margin:0 auto;"></div>
                    </div>

                    <div id="game-panel-sugoroku" class="game-panel" style="display:none;">
                        <div id="sugorokuStatus" class="settlement-box"></div>
                        <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap;">
                            <button type="button" class="primary-btn" onclick="sugorokuRoll()">サイコロを振る</button>
                            <button type="button" class="chip-btn" onclick="sugorokuReset()">最初から</button>
                        </div>
                    </div>
                </section>
            </div>

            <div id="sub-wiki_sub" class="subtab-panel">
                <section class="glass-card">
                    <div class="sec-head"><h2>${medallionIcon("audio", 32)} Wikipedia ご当地音声ツアーガイド</h2></div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="wikiQueryInput" value="${esc(defaultDest)}" placeholder="観光地・歴史スポットを検索..." />
                        <button type="button" class="primary-btn" onclick="loadLiveWiki()">取得する</button>
                        <button type="button" class="chip-btn" onclick="speakWikiText()">音声朗読再生</button>
                        <button type="button" class="danger-btn" onclick="stopSpeakWiki()">停止</button>
                    </div>
                    <div id="liveWikiBox" class="meta">目的地名を入力して「取得する」を押すと解説を読み上げます。</div>
                </section>
            </div>

            <div id="sub-vr_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("vr", 32)} 360度 インタラクティブパノラマ＆VRモード</h2>
                            <button type="button" id="vrStereoBtn" class="chip-btn" onclick="toggleVrStereo()">2画面ステレオVR</button>
                        </div>
                        <div class="canvas-box">
                            <canvas id="vrPanoramaCanvas" class="interactive-canvas" width="560" height="240"></canvas>
                        </div>
                        <div class="meta" style="margin-top:6px;">画面をドラッグまたはスワイプして360度見渡せます。</div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head"><h2>${medallionIcon("map", 32)} インタラクティブ地図 (OpenStreetMap)</h2></div>
                        <iframe title="OpenStreetMap 周辺マップ" style="width:100%;height:260px;border:0;border-radius:18px;" src="https://www.openstreetmap.org/export/embed.html?bbox=135.45%2C34.68%2C135.53%2C34.74&layer=mapnik"></iframe>
                    </section>
                </div>
            </div>

            <div id="sub-hud_sub" class="subtab-panel">
                <div class="bento-grid">
                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("car", 32)} Android Auto / ドライブHUD</h2>
                            <button type="button" class="primary-btn" onclick="startDriverHud()">GPS計測開始</button>
                        </div>
                        <div id="driverHudDisplay" class="settlement-box" style="text-align:center;">
                            <div style="font-size:2.2rem;font-weight:900;color:var(--accent);"><span id="hudSpeed">0</span> <small style="font-size:0.9rem;">km/h</small></div>
                            <div class="meta" id="hudCoords">方位: -- ｜ 安全運転で次の休憩まであと50分</div>
                        </div>
                    </section>

                    <section class="glass-card">
                        <div class="sec-head">
                            <h2>${medallionIcon("moon", 32)} 天文・月齢＆端末テレメトリー</h2>
                            <button type="button" class="chip-btn" onclick="loadLiveSky()">最新取得</button>
                        </div>
                        <div id="liveSkyBox" class="meta">「最新取得」を押すと本日の月齢・日の出/日の入・バッテリー状況を取得します。</div>
                    </section>
                </div>
            </div>
        </div>
        """.trimIndent()
    }

    fun buildModals(state: ShioriWebRenderState): String {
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
            """
            <button type="button" class="$activeCls" onclick="selectThemePreset('${theme.name}')">
                <div>
                    <div style="font-weight:800;font-size:0.92rem;color:var(--text);">${esc(theme.displayName)}</div>
                    <div class="meta" style="font-size:0.78rem;">${esc(theme.tagline)}</div>
                </div>
                <div class="theme-dots">$dotsHtml</div>
            </button>
            """.trimIndent()
        }

        val shioriTemplateCards = ShioriBookletTemplate.entries.joinToString("") { tpl ->
            val activeCls = if (tpl == ShioriBookletTemplate.MAGAZINE_A4) "chip-btn shiori-tpl-btn active" else "chip-btn shiori-tpl-btn"
            """
            <button type="button" class="$activeCls" data-tpl="${tpl.id}" onclick="selectShioriTemplate('${tpl.id}','${tpl.defaultAccentHex}',this)" style="justify-content:flex-start;padding:9px 12px;border-radius:16px;text-align:left;height:auto;">
                ${svgIcon(tpl.badgeGlyph, 15)}
                <span><strong>${esc(tpl.title)}</strong><br/><small style="opacity:0.8;font-weight:500;">${esc(tpl.subtitle)}</small></span>
            </button>
            """.trimIndent()
        }

        val shioriPaperOptions = ShioriPaperSize.entries.joinToString("") { p ->
            """<option value="${p.id}">${esc(p.label)}</option>"""
        }

        val aiStylePresetBtns = GeminiService.AI_SHIORI_STYLE_PRESETS.joinToString("") { preset ->
            """
            <button type="button" class="chip-btn shiori-ai-preset-btn" data-prompt="${esc(preset.prompt)}" onclick="selectAiStylePreset(this)" style="justify-content:flex-start;padding:8px 11px;border-radius:16px;text-align:left;height:auto;">
                ${svgIcon("code_spark", 15)}
                <span><strong>${esc(preset.label)}</strong><br/><small style="opacity:0.8;font-weight:500;">${esc(preset.badge)}</small></span>
            </button>
            """.trimIndent()
        }

        return """
        <div id="modalCreatePlan" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalCreatePlan')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("plus", 30)} 新規旅行プラン作成</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalCreatePlan')">閉じる</button>
                </div>
                <form class="add-form ajax-form" action="/api/create-plan" method="post" onsubmit="closeModal('modalCreatePlan')">
                    <input name="title" placeholder="旅行タイトル (例: 夏の北海道ファミリー旅)" required style="min-width:100%;" />
                    <input name="destination" placeholder="目的地 (例: 札幌・富良野)" required />
                    <input name="homeLocation" value="東京駅" placeholder="出発地" />
                    <input name="startDate" type="date" />
                    <input name="days" value="1泊2日" placeholder="日程 (例: 2泊3日)" />
                    <input name="transport" value="新幹線・車" placeholder="交通手段" />
                    <input name="accommodation" value="未定" placeholder="宿泊先" />
                    <select name="status" class="select-input">
                        <option value="計画中">計画中</option>
                        <option value="手配中">手配中</option>
                        <option value="予約済み">予約済み</option>
                    </select>
                    <input name="memo" placeholder="家族メモ..." style="min-width:100%;" />
                    <button type="submit" style="width:100%;">この内容で旅行プランを作成</button>
                </form>
            </div>
        </div>

        <div id="modalEditPlan" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalEditPlan')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("edit", 30)} 旅行プランの編集・削除</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalEditPlan')">閉じる</button>
                </div>
                <form class="add-form ajax-form" action="/api/update-plan" method="post" onsubmit="closeModal('modalEditPlan')">
                    <input name="title" value="${esc(plan.title)}" placeholder="旅行タイトル" required style="min-width:100%;" />
                    <input name="destination" value="${esc(plan.destinations)}" placeholder="目的地" required />
                    <input name="homeLocation" value="${esc(plan.homeLocation)}" placeholder="出発地" />
                    <input name="startDate" type="date" value="${esc(plan.startDateString)}" />
                    <input name="days" value="${esc(plan.days)}" placeholder="日数" />
                    <input name="transport" value="${esc(plan.transport)}" placeholder="交通手段" />
                    <input name="accommodation" value="${esc(plan.accommodation)}" placeholder="宿泊先" />
                    <select name="status" class="select-input">
                        <option value="計画中" ${if (plan.reservationStatus == "計画中") "selected" else ""}>計画中</option>
                        <option value="手配中" ${if (plan.reservationStatus == "手配中") "selected" else ""}>手配中</option>
                        <option value="予約済み" ${if (plan.reservationStatus == "予約済み") "selected" else ""}>予約済み</option>
                    </select>
                    <input name="memo" value="${esc(plan.memo)}" placeholder="家族メモ" style="min-width:100%;" />
                    <button type="submit" style="width:100%;">変更を保存</button>
                </form>
                <div style="margin-top:14px;padding-top:12px;border-top:1px solid var(--card-border);display:flex;justify-content:space-between;align-items:center;">
                    <span class="meta">このプランを削除すると関連データも削除されます</span>
                    <button type="button" class="danger-btn" onclick="if(confirm('本当にこのプランを削除しますか？')){closeModal('modalEditPlan');apiAction('/api/delete-plan?id=${plan.id}', 'プランを削除しました');}">プラン削除</button>
                </div>
            </div>
        </div>

        <div id="modalThemeSettings" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalThemeSettings')">
            <div class="modal-card">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("theme", 30)} 外観・テーマ設定</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalThemeSettings')">閉じる</button>
                </div>
                <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:12px;">
                    $themeSwatches
                </div>
                <form class="add-form ajax-form" action="/api/update-settings" method="post">
                    <select name="darkMode" class="select-input">
                        <option value="0" ${if (!state.prefsState.isDarkMode) "selected" else ""}>ライトモード</option>
                        <option value="1" ${if (state.prefsState.isDarkMode) "selected" else ""}>ダークモード</option>
                    </select>
                    <select name="oledBlack" class="select-input">
                        <option value="0" ${if (!state.prefsState.oledBlack) "selected" else ""}>通常背景</option>
                        <option value="1" ${if (state.prefsState.oledBlack) "selected" else ""}>OLED完全黒</option>
                    </select>
                    <select name="flowingGradients" class="select-input">
                        <option value="1" ${if (state.prefsState.flowingGradientsEnabled) "selected" else ""}>グラデーション流動 ON</option>
                        <option value="0" ${if (!state.prefsState.flowingGradientsEnabled) "selected" else ""}>グラデーション流動 OFF</option>
                    </select>
                    <input name="fontScale" type="number" min="0.85" max="1.30" step="0.05" value="${state.prefsState.fontScale}" style="max-width:100px" title="文字サイズ倍率" />
                    <input name="title" value="${esc(state.customTitle)}" placeholder="しおりタイトル" />
                    <input name="color" type="color" value="${esc(state.customColor)}" style="max-width:64px;padding:4px;" />
                    <button type="submit" style="width:100%;">外観設定を保存・同期</button>
                </form>
            </div>
        </div>

        <div id="modalFeatureCatalog" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalFeatureCatalog')">
            <div class="modal-card" style="max-width:680px;">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("apps", 30)} 全機能ハブ</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalFeatureCatalog')">閉じる</button>
                </div>
                <input id="hubCatalogSearch" class="search-input" type="search" placeholder="機能を検索 (例: 温泉, 持ち物, レーダー, ゲーム, AI)..." oninput="filterHubCatalog()" style="width:100%;margin-bottom:12px;" />
                <div class="hub-grid">
                    <button type="button" class="hub-tile" data-keywords="タイムライン 日程 雨天 旅程 スケジュール" onclick="jumpToFeature('itinerary','tl_sub','modalFeatureCatalog')">${svgIcon("calendar", 18)}<strong>タイムライン</strong><span class="meta">日程・雨天代替</span></button>
                    <button type="button" class="hub-tile" data-keywords="新幹線 シート 座席 電車 家族席 多目的室" onclick="jumpToFeature('itinerary','shinkansen_sub','modalFeatureCatalog')">${svgIcon("train", 18)}<strong>新幹線シート</strong><span class="meta">家族席・多目的室</span></button>
                    <button type="button" class="hub-tile" data-keywords="身長 ライド 遊園地 アトラクション 子供 判定" onclick="jumpToFeature('itinerary','height_sub','modalFeatureCatalog')">${svgIcon("baby", 18)}<strong>身長ライド判定</strong><span class="meta">利用可否リアルタイム</span></button>
                    <button type="button" class="hub-tile" data-keywords="駅弁 アレルゲン 食事 グルメ レストラン 食物" onclick="jumpToFeature('food','ekiben_sub','modalFeatureCatalog')">${svgIcon("sweet", 18)}<strong>駅弁・アレルゲン</strong><span class="meta">7大アレルゲン除外</span></button>
                    <button type="button" class="hub-tile" data-keywords="持ち物 チェックリスト パッキング 準備 荷物" onclick="jumpToFeature('food','packing_sub','modalFeatureCatalog')">${svgIcon("backpack", 18)}<strong>スマート持ち物</strong><span class="meta">プリセット一括追加</span></button>
                    <button type="button" class="hub-tile" data-keywords="混雑 混雑時 人混み レーダー 迷子 ホイッスル 安全 sos 圏外" onclick="jumpToFeature('care','crowd_sub','modalFeatureCatalog')">${svgIcon("shield", 18)}<strong>混雑時モード</strong><span class="meta">圏外SOS・合流</span></button>
                    <button type="button" class="hub-tile" data-keywords="温泉 タイマー 入浴 サウナ のぼせ 休憩" onclick="jumpToFeature('care','onsen_sub','modalFeatureCatalog')">${svgIcon("onsen", 18)}<strong>温泉・タイマー</strong><span class="meta">入浴記録＆15分警報</span></button>
                    <button type="button" class="hub-tile" data-keywords="健康 パスポート 発熱 体温 トリアージ #8000 病院 医療" onclick="jumpToFeature('care','passport_sub','modalFeatureCatalog')">${svgIcon("heart", 18)}<strong>健康パス＆#8000</strong><span class="meta">体温・トリアージ</span></button>
                    <button type="button" class="hub-tile" data-keywords="予算 割勘 精算 費用 お金 タクシー 配車 為替" onclick="jumpToFeature('wallet','budget_sub','modalFeatureCatalog')">${svgIcon("wallet", 18)}<strong>予算＆割勘精算</strong><span class="meta">タクシー配車見積り</span></button>
                    <button type="button" class="hub-tile" data-keywords="写真 フォト アルバム ビンゴ スタンプ タイムカプセル 思い出" onclick="jumpToFeature('wallet','photos_sub','modalFeatureCatalog')">${svgIcon("camera", 18)}<strong>フォト・ビンゴ</strong><span class="meta">スタンプ・タイムカプセル</span></button>
                    <button type="button" class="hub-tile" data-keywords="しおり 印刷 製本 テンプレート pdf 冊子 ブックレット" onclick="closeModal('modalFeatureCatalog');openShioriStudio(false)">${svgIcon("printer", 18)}<strong>しおり印刷スタジオ</strong><span class="meta">6種テンプレート＆PDF印刷</span></button>
                    <button type="button" class="hub-tile" data-keywords="ai コード しおり html css svg デザイン 自動生成" onclick="closeModal('modalFeatureCatalog');openShioriStudio(true)">${svgIcon("code_spark", 18)}<strong>AIコードしおり工房</strong><span class="meta">AIがHTML/CSS/SVGを設計</span></button>
                    <button type="button" class="hub-tile" data-keywords="ai 旅ナビ コンシェルジュ gemini 質問 チャット メモリ" onclick="jumpToFeature('ai',null,'modalFeatureCatalog')">${svgIcon("ai", 18)}<strong>AI旅ナビ</strong><span class="meta">旅程提案＆長期メモリ</span></button>
                    <button type="button" class="hub-tile" data-keywords="ゲーム ベッドウォーズ パズル クイズ vr パノラマ ドライブ hud 星空 wikipedia" onclick="jumpToFeature('tools','games_sub','modalFeatureCatalog')">${svgIcon("gamepad", 18)}<strong>ゲーム・VR・HUD</strong><span class="meta">Wikipedia音声ガイド</span></button>
                </div>
            </div>
        </div>

        <div id="modalShioriStudio" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalShioriStudio')">
            <div class="modal-card shiori-studio-modal">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("book_open", 30)} しおり印刷・AIコード製本スタジオ</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalShioriStudio')">閉じる</button>
                </div>
                <div class="subtab-bar" style="margin-bottom:10px;">
                    <button type="button" class="subtab-btn active" data-shiori-tab="template" onclick="switchShioriStudioTab('template')">${svgIcon("printer", 14)} テンプレート製本</button>
                    <button type="button" class="subtab-btn" data-shiori-tab="ai" onclick="switchShioriStudioTab('ai')">${svgIcon("code_spark", 14)} AIコードしおり</button>
                    <button type="button" class="subtab-btn" data-shiori-tab="saved" onclick="switchShioriStudioTab('saved')">${svgIcon("book_open", 14)} 保存庫 (${state.prefsState.savedShioriEditions.size})</button>
                </div>

                <div id="shioriPaneTemplate" class="shiori-studio-pane">
                    <div class="shiori-preset-grid" style="margin-bottom:10px;">$shioriTemplateCards</div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="shioriCoverTitle" value="${esc(state.customTitle)}" placeholder="表紙タイトル" />
                        <select id="shioriPaperSelect" class="select-input" onchange="refreshShioriTemplatePreview()">$shioriPaperOptions</select>
                        <input id="shioriAccentInput" type="color" value="#4F46E5" style="max-width:56px;padding:4px;" onchange="refreshShioriTemplatePreview()" />
                        <label class="chip-btn" style="cursor:pointer;"><input id="shioriInkSaverCheck" type="checkbox" onchange="refreshShioriTemplatePreview()" /> 省インク白黒</label>
                        <button type="button" class="primary-btn" onclick="refreshShioriTemplatePreview()">${svgIcon("refresh", 14)} プレビュー更新</button>
                    </div>
                </div>

                <div id="shioriPaneAi" class="shiori-studio-pane" style="display:none;">
                    <div class="meta" style="margin-bottom:8px;">画像生成は使わず、Gemini AIがHTML5 + CSS3 + インラインSVGコードを直接書いて印刷品質のしおりを作成します。</div>
                    <div class="shiori-preset-grid" style="margin-bottom:10px;">$aiStylePresetBtns</div>
                    <textarea id="shioriAiPrompt" class="text-input" rows="3" style="width:100%;margin-bottom:8px;" placeholder="例: 温泉旅館のパンフレット風に和柄SVGと1日ごとのタイムライン、予算グラフ、持ち物チェック表を美しく配置して"></textarea>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;align-items:center;">
                        <button type="button" id="shioriAiGenBtn" class="primary-btn" onclick="generateAiShioriWeb()">${svgIcon("code_spark", 14)} AIにHTML/CSS/SVGを書かせる</button>
                        <span id="shioriAiStatus" class="meta"></span>
                    </div>
                    <div class="add-form" style="margin-top:0;margin-bottom:10px;">
                        <input id="shioriAiRefineInput" placeholder="さらにAIでコード修正 (例: 文字を大きくして2段組にして、表紙に山と温泉のSVGを追加)" />
                        <button type="button" id="shioriAiRefineBtn" class="chip-btn" onclick="refineAiShioriWeb()">${svgIcon("edit", 14)} AIで修正</button>
                    </div>
                </div>

                <div id="shioriPaneSaved" class="shiori-studio-pane" style="display:none;">
                    <div id="shioriSavedList" style="margin-bottom:10px;"><p class="empty">保存済みしおりを読み込み中...</p></div>
                </div>

                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
                    <span id="shioriCodeStatsBadge" class="badge-count">${svgIcon("check_shield", 13)} サンドボックス安全プレビュー</span>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;">
                        <button type="button" class="chip-btn" onclick="toggleShioriCodeEditor()">${svgIcon("code_spark", 14)} HTMLコード表示/編集</button>
                        <button type="button" class="chip-btn" onclick="saveCurrentShiori()">${svgIcon("book_open", 14)} 保存庫へ保存</button>
                        <button type="button" class="chip-btn" onclick="downloadShioriHtml()">${svgIcon("download", 14)} HTML保存</button>
                        <button type="button" class="primary-btn" onclick="printShioriBooklet()">${svgIcon("printer", 14)} 印刷 / PDF保存</button>
                    </div>
                </div>

                <div id="shioriCodeEditorWrap" style="display:none;margin-bottom:10px;">
                    <textarea id="shioriCodeEditor" class="shiori-code-area" spellcheck="false"></textarea>
                    <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
                        <button type="button" class="chip-btn" onclick="applyShioriCodeEdit()">編集コードをプレビュー反映</button>
                    </div>
                </div>

                <iframe id="shioriStudioFrame" sandbox="" title="旅のしおりプレビュー" class="shiori-studio-frame"></iframe>
            </div>
        </div>

        <div id="modalCommandPalette" class="modal-backdrop" onclick="if(event.target===this)closeModal('modalCommandPalette')">
            <div class="modal-card" style="max-width:620px;">
                <div class="modal-header-band">
                    <h3 style="margin:0;display:flex;align-items:center;gap:8px;">${medallionIcon("search", 30)} クイックコマンド＆横断検索</h3>
                    <button type="button" class="chip-btn" onclick="closeModal('modalCommandPalette')">閉じる</button>
                </div>
                <input id="cmdPaletteInput" class="search-input" type="search" placeholder="タブ移動・しおり印刷・時刻整列・登録データを検索 (Ctrl+K)..." oninput="renderCommandPalette()" style="width:100%;" />
                <div id="cmdPaletteResults" class="cmd-palette-list"></div>
            </div>
        </div>

        <div id="modalPhotoLightbox" class="modal-backdrop" onclick="closeModal('modalPhotoLightbox')">
            <div class="modal-card" style="max-width:860px;text-align:center;">
                <img id="lightboxImg" src="" alt="拡大写真" style="max-width:100%;max-height:75vh;border-radius:18px;" />
            </div>
        </div>
        """.trimIndent()
    }
}
