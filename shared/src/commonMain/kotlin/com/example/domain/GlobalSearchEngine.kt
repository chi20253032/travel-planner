package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeWishCategory
import com.example.core.platform.fmt
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.data.prefs.SavedShioriEdition

sealed interface GlobalSearchAction {
    data class NavigateTab(val route: String) : GlobalSearchAction
    data class OpenModalKey(val modalKey: String) : GlobalSearchAction
    data class SelectPlan(val planId: Int) : GlobalSearchAction
    data class QuickCommand(val commandId: String) : GlobalSearchAction
}

@Immutable
data class GlobalSearchHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val glyph: String,
    val score: Int,
    val action: GlobalSearchAction
)

object GlobalSearchEngine {

    private data class CommandTemplate(
        val id: String,
        val title: String,
        val subtitle: String,
        val keywords: String,
        val glyph: String,
        val action: GlobalSearchAction
    )

    private fun buildCommands(language: AppLanguage): List<CommandTemplate> {
        val strings = AppLocalization.stringsFor(language)
        return listOf(
            CommandTemplate(
                id = "cmd_shiori_print",
                title = strings.extra.searchCmdShioriPrint,
                subtitle = strings.modals.shioriSubPreview,
                keywords = "印刷 プリント pdf しおり booklet print shiori 书签 手册 인쇄 folleto livret heft livreto",
                glyph = "printer",
                action = GlobalSearchAction.OpenModalKey("shiori_print")
            ),
            CommandTemplate(
                id = "cmd_shiori_ai",
                title = strings.extra.searchCmdShioriAi,
                subtitle = strings.modals.shioriAiStudioTitle,
                keywords = "ai コード しおり html css svg gemini booklet code",
                glyph = "code_spark",
                action = GlobalSearchAction.OpenModalKey("shiori_ai")
            ),
            CommandTemplate(
                id = "cmd_sort_timeline",
                title = strings.extra.itSortChronoBtn,
                subtitle = strings.itinerary.sortChronoBtn,
                keywords = "整列 ソート sort timeline schedule タイムライン 時刻 行程",
                glyph = "calendar",
                action = GlobalSearchAction.QuickCommand("sort_timeline")
            ),
            CommandTemplate(
                id = "cmd_rainy_reroute",
                title = strings.extra.itRainyRerouteBtn,
                subtitle = strings.itinerary.rainyRerouteBtn,
                keywords = "雨 雨天 屋内 rain indoor reroute weather",
                glyph = "weather_rain",
                action = GlobalSearchAction.QuickCommand("rainy_reroute")
            ),
            CommandTemplate(
                id = "cmd_crowd_mode",
                title = strings.extra.searchCmdCrowd,
                subtitle = strings.toolsGames.crowdSub,
                keywords = "混雑 迷子 合流 sos radar crowd meetup",
                glyph = "shield",
                action = GlobalSearchAction.OpenModalKey("crowd_guardian")
            ),
            CommandTemplate(
                id = "cmd_map",
                title = strings.extra.searchCmdMap,
                subtitle = strings.toolsGames.mapSub,
                keywords = "地図 マップ map route osm gps",
                glyph = "map",
                action = GlobalSearchAction.OpenModalKey("map")
            ),
            CommandTemplate(
                id = "cmd_new_trip",
                title = strings.extra.searchCmdNewPlan,
                subtitle = strings.modals.tripSub,
                keywords = "新規 作成 旅行 プラン trip new plan",
                glyph = "travel_plane",
                action = GlobalSearchAction.OpenModalKey("new_trip")
            ),
            CommandTemplate(
                id = "cmd_bookings",
                title = SaidText.say("予約をまとめて見る", strings.language),
                subtitle = SaidText.say("予約番号・チェックイン・QR", strings.language),
                keywords = "予約 メール 番号 qr チケット きっぷ booking reservation ticket",
                glyph = "calendar",
                action = GlobalSearchAction.OpenModalKey("bookings")
            ),
            CommandTemplate(
                id = "cmd_earlier_trip",
                title = SaidText.say("前の旅行から作る", strings.language),
                subtitle = SaidText.say("予定と持ち物を引き継ぎます", strings.language),
                keywords = "前回 コピー 引き継ぎ 旅行 複製 copy earlier again",
                glyph = "backpack",
                action = GlobalSearchAction.OpenModalKey("earlier_trip")
            ),
            CommandTemplate(
                id = "cmd_theme_settings",
                title = strings.extra.searchCmdSettings,
                subtitle = strings.settingsSubtitle,
                keywords = "テーマ 設定 ダーク oled theme settings language 言語 语言 언어",
                glyph = "palette",
                action = GlobalSearchAction.OpenModalKey("theme_settings")
            ),
            CommandTemplate(
                id = "cmd_dedup",
                title = strings.collab.deduplicateBtn,
                subtitle = strings.itinerary.deduplicateBtn,
                keywords = "重複 整理 clean dedup deduplicate",
                glyph = "check_shield",
                action = GlobalSearchAction.QuickCommand("deduplicate")
            ),
            CommandTemplate(
                id = "cmd_sync",
                title = strings.syncNow,
                subtitle = strings.collab.syncNowBtn,
                keywords = "同期 sync cloud fam family クラウド 家族",
                glyph = "sync",
                action = GlobalSearchAction.QuickCommand("sync_now")
            ),
            CommandTemplate(
                id = "cmd_rooms",
                title = strings.extra.webRoomsTitle,
                subtitle = strings.collab.roomInviteTitle,
                keywords = "部屋割り 部屋管理 宿 ホテル 客室 号室 room rooms hotel 房间 房間 객실 habitación chambre zimmer quarto",
                glyph = "travel_hotel",
                action = GlobalSearchAction.OpenModalKey("rooms")
            ),
            // Every tool can be found by what one would call it.
            CommandTemplate(
                id = "cmd_games",
                title = strings.home.tileGamesTitle,
                subtitle = "",
                keywords = "ゲーム 遊び クイズ パズル すごろく 暇つぶし game quiz puzzle play",
                glyph = "gamepad",
                action = GlobalSearchAction.OpenModalKey("games")
            ),
            CommandTemplate(
                id = "cmd_taxi",
                title = strings.home.tileTaxiTitle,
                subtitle = "",
                keywords = "タクシー 配車 GO Uber taxi cab",
                glyph = "travel_taxi",
                action = GlobalSearchAction.OpenModalKey("taxi")
            ),
            CommandTemplate(
                id = "cmd_hud",
                title = strings.home.tileHudTitle,
                subtitle = "",
                keywords = "車 運転 ドライブ ナビ 速度 drive car speed",
                glyph = "travel_car",
                action = GlobalSearchAction.OpenModalKey("hud")
            ),
            CommandTemplate(
                id = "cmd_wiki",
                title = strings.home.tileWikiTitle,
                subtitle = "",
                keywords = "音声 ガイド 歴史 調べる 解説 wikipedia audio guide",
                glyph = "headphones",
                action = GlobalSearchAction.OpenModalKey("wiki")
            ),
            CommandTemplate(
                id = "cmd_astro",
                title = strings.home.tileAstroTitle,
                subtitle = "",
                keywords = "月 星 日の出 日の入り 電池 充電 moon star sunrise battery",
                glyph = "telescope",
                action = GlobalSearchAction.OpenModalKey("astro")
            ),
            CommandTemplate(
                id = "cmd_vr",
                title = strings.home.tileVrTitle,
                subtitle = "",
                keywords = "景色 パノラマ vr panorama",
                glyph = "vr_goggles",
                action = GlobalSearchAction.OpenModalKey("vr")
            ),
            CommandTemplate(
                id = "cmd_share",
                title = strings.modals.btTitle,
                subtitle = "",
                keywords = "共有 送る 渡す コード 招待 share send code invite",
                glyph = "sync",
                action = GlobalSearchAction.OpenModalKey("share")
            ),
            CommandTemplate(
                id = "cmd_recap",
                title = SaidText.say("旅の振り返り", strings.language),
                subtitle = "",
                keywords = "思い出 振り返り アルバム まとめ 写真 recap album memories",
                glyph = "camera",
                action = GlobalSearchAction.OpenModalKey("recap")
            ),
            CommandTemplate(
                id = "cmd_device_check",
                title = SaidText.say("実機チェック", strings.language),
                subtitle = "",
                keywords = "点検 確認 センサー なめらか device check",
                glyph = "device",
                action = GlobalSearchAction.OpenModalKey("device_check")
            )
        ) + listOf(
            // What stands on a tab is no window of its own, but one looks for it all the same.
            OnTab("money", strings.wallet.splitBillTitle, "お金 予算 割り勘 わりかん 精算 清算 支払い 支出 立替 レシート 家計 money budget split bill expense receipt", "wallet", "wallet_log"),
            OnTab("photos", strings.wallet.photoAlbumTitle, "写真 フォト アルバム スタンプ ビンゴ タイムカプセル photo stamp capsule", "camera", "wallet_log"),
            OnTab("packing", strings.extra.foodSubPacking, "持ち物 荷物 忘れ物 チェックリスト かばん 準備 packing luggage checklist", "backpack", "food_goods"),
            OnTab("meals", strings.food.mealPlanTitle, "食事 ごはん ご飯 朝食 昼食 夕食 名物 駅弁 グルメ アレルギー food meal lunch dinner allergy", "food_bento", "food_goods"),
            OnTab("health", strings.care.triageTitle, "病院 体調 けが 怪我 熱 薬 救急 健康 酔い 手当て hospital health sick medicine doctor", "shield", "care"),
            OnTab("water", strings.care.hydrationCardTitle, "水分 水 熱中症 飲み物 water drink", "water", "care"),
            OnTab("bath", strings.care.onsenTitle, "温泉 お風呂 風呂 入浴 のぼせ 露天 onsen bath spa", "travel_onsen", "care"),
            OnTab("weather", strings.home.weatherTitle, "天気 気温 傘 予報 台風 weather forecast umbrella temperature", "weather_cloud", "home"),
            OnTab("currency", strings.food.currencyTitle, "為替 両替 レート ドル ユーロ ウォン 通貨 currency exchange rate dollar euro", "currency", "home"),
            OnTab("family", strings.collab.famGroupTitle, "家族 グループ チャット メモ 付箋 招待 family group chat memo", "globe", "collab_tools"),
            OnTab("ai", strings.aiTitle, "AI 相談 質問 おすすめ 聞く gemini ask assistant", "sparkles", "ai_concierge")
        ).map { CommandTemplate("cmd_tab_${it.id}", it.title, tabName(strings, it.tab), it.keywords, it.glyph, GlobalSearchAction.NavigateTab(it.tab)) }
    }

    private class OnTab(val id: String, val title: String, val keywords: String, val glyph: String, val tab: String)

    private fun tabName(strings: AppStrings, tab: String): String = when (tab) {
        "wallet_log" -> strings.tabWalletLog
        "food_goods" -> strings.tabFoodGoods
        "care" -> strings.tabCare
        "collab_tools" -> strings.tabCollabTools
        "ai_concierge" -> strings.tabAiConcierge
        else -> strings.tabHome
    }

    /** One way of writing: small letters, half-width, hiragana, single spaces. "トマト" finds "とまと" and "ＢＢＱ" finds "bbq". */
    fun plain(text: String): String = buildString(text.length) {
        text.trim().forEach { c ->
            when (c) {
                in 'ァ'..'ヶ' -> append(c - 0x60)
                in '！'..'～' -> append((c - 0xFEE0).lowercaseChar())
                ' ', '　', '\t', '\n' -> if (!endsWith(' ')) append(' ')
                else -> append(c.lowercaseChar())
            }
        }
    }

    fun search(
        query: String,
        plans: List<TravelPlan>,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        foodPlans: List<FoodPlan>,
        wishPlaces: List<WishPlace>,
        members: List<Member>,
        stickyNotes: List<StickyNote>,
        expenses: List<ExpenseRecord>,
        savedShioris: List<SavedShioriEdition>,
        rooms: List<RoomAllocation> = emptyList(),
        maxResults: Int = 24,
        language: AppLanguage = AppLanguage.JA
    ): List<GlobalSearchHit> {
        val strings = AppLocalization.stringsFor(language)
        val commands = buildCommands(language)
        val q = plain(query)
        val words = q.split(' ')
        if (q.isBlank()) {
            return commands.take(8).mapIndexed { idx, cmd ->
                GlobalSearchHit(
                    id = cmd.id,
                    title = cmd.title,
                    subtitle = cmd.subtitle,
                    category = strings.extra.searchTypeAction,
                    glyph = cmd.glyph,
                    score = 100 - idx,
                    action = cmd.action
                )
            }
        }

        val hits = mutableListOf<GlobalSearchHit>()

        fun matchScore(primary: String, secondary: String = ""): Int {
            val p = plain(primary)
            val s = plain(secondary)
            return when {
                p == q -> 120
                p.startsWith(q) -> 95
                p.contains(q) -> 75
                s.contains(q) -> 50
                // "昼食 2日目": every word somewhere, in any order.
                words.size > 1 && words.all { it in p || it in s } -> if (words.any { it in p }) 60 else 40
                else -> 0
            }
        }

        commands.forEach { cmd ->
            val sc = matchScore(cmd.title, "${cmd.subtitle} ${cmd.keywords}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = cmd.id,
                        title = cmd.title,
                        subtitle = cmd.subtitle,
                        category = strings.extra.searchTypeAction,
                        glyph = cmd.glyph,
                        score = sc + 10,
                        action = cmd.action
                    )
                )
            }
        }

        plans.forEach { plan ->
            val sc = matchScore(plan.title, "${plan.destinations} ${plan.accommodation} ${plan.memo}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "plan_${plan.id}",
                        title = plan.title,
                        subtitle = "${plan.destinations.ifBlank { strings.services.defaultPlanUnset }} / ${plan.days}",
                        category = strings.extra.searchTypePlan,
                        glyph = "travel_plane",
                        score = sc + 5,
                        action = GlobalSearchAction.SelectPlan(plan.id)
                    )
                )
            }
        }

        timeline.forEach { item ->
            val sc = matchScore(item.activity, "Day${item.day} ${strings.itinerary.dayLabelFmt.fmt(item.day)} ${item.time} ${item.note} ${item.transitNote} ${item.bookingNo}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "tl_${item.id}",
                        title = item.activity,
                        subtitle = "${strings.itinerary.dayLabelFmt.fmt(item.day)} ${item.time}${if (item.note.isNotBlank()) " — ${item.note}" else ""}",
                        category = strings.extra.searchTypeTimeline,
                        glyph = "calendar",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("itinerary")
                    )
                )
            }
        }

        foodPlans.forEach { food ->
            val mealLabel = strings.localizeMealType(food.mealType)
            val statusLabel = if (food.isReserved) strings.extra.foodReservedChip else strings.extra.foodUnreservedChip
            val sc = matchScore(food.restaurantName, "${strings.itinerary.dayLabelFmt.fmt(food.day)} ${food.time} $mealLabel ${food.mealType} $statusLabel ${food.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "food_${food.id}",
                        title = food.restaurantName,
                        subtitle = "${strings.itinerary.dayLabelFmt.fmt(food.day)} $mealLabel ($statusLabel)",
                        category = strings.extra.searchTypeFood,
                        glyph = "food_bento",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("food_goods")
                    )
                )
            }
        }

        checklist.forEach { item ->
            val statusSub = if (item.isChecked) strings.extra.printDoneCheck else strings.extra.printTodoCheck
            val sc = matchScore(item.name, "$statusSub ${item.assignee} ${strings.extra.searchTypeChecklist}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "chk_${item.id}",
                        title = item.name,
                        subtitle = statusSub,
                        category = strings.extra.searchTypeChecklist,
                        glyph = "backpack",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("food_goods")
                    )
                )
            }
        }

        wishPlaces.forEach { wish ->
            val sc = matchScore(wish.name, "${strings.localizeWishCategory(wish.category)} ${wish.category} ${wish.area} ${wish.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "wish_${wish.id}",
                        title = wish.name,
                        subtitle = "${wish.category} ${wish.area}".trim(),
                        category = strings.extra.searchTypeWish,
                        glyph = "pin",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("home")
                    )
                )
            }
        }

        members.forEach { m ->
            val sc = matchScore(m.name, m.role)
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "mem_${m.code}",
                        title = m.name,
                        subtitle = m.role,
                        category = strings.extra.searchTypeMember,
                        glyph = m.avatar,
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("care")
                    )
                )
            }
        }

        stickyNotes.forEach { note ->
            val sc = matchScore(note.content, note.author)
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "sticky_${note.id}",
                        title = note.content,
                        subtitle = note.author,
                        category = strings.extra.searchTypeSticky,
                        glyph = "sticky",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("collab_tools")
                    )
                )
            }
        }

        rooms.forEach { room ->
            val sc = matchScore(room.roomNumber, "${room.members} ${room.roomName} ${room.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "room_${room.id}",
                        title = "${room.roomNumber} ${room.roomName}".trim(),
                        subtitle = room.members,
                        category = strings.extra.webRoomsTitle,
                        glyph = "travel_hotel",
                        score = sc,
                        action = GlobalSearchAction.OpenModalKey("rooms")
                    )
                )
            }
        }

        expenses.forEach { exp ->
            val sc = matchScore(exp.title, "${exp.category} ${strings.localizeExpenseCategory(exp.category)} ${exp.paidByMember} ${exp.amount} ${exp.date}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "exp_${exp.id}",
                        title = exp.title,
                        subtitle = strings.wallet.paidByFmt.fmt(exp.paidByMember, exp.amount),
                        category = strings.extra.searchTypeExpense,
                        glyph = "coin",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("wallet_log")
                    )
                )
            }
        }

        savedShioris.forEach { sh ->
            val sc = matchScore(sh.title, "${sh.mode} ${sh.stylePrompt}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "shiori_${sh.id}",
                        title = sh.title,
                        subtitle = if (sh.mode == "AI_CODED") strings.modals.shioriModeAi else strings.modals.shioriModeTpl,
                        category = strings.extra.searchTypeShiori,
                        glyph = "book_open",
                        score = sc,
                        action = GlobalSearchAction.OpenModalKey("shiori_print")
                    )
                )
            }
        }

        return hits.sortedByDescending { it.score }.take(maxResults)
    }
}
