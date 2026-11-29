package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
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

/**
 * Unified cross-entity search & command palette engine across all trip data and app tools.
 */
object GlobalSearchEngine {

    private data class CommandTemplate(
        val id: String,
        val title: String,
        val subtitle: String,
        val keywords: String,
        val glyph: String,
        val action: GlobalSearchAction
    )

    private val builtInCommands = listOf(
        CommandTemplate(
            id = "cmd_shiori_print",
            title = "しおり印刷・PDF製本スタジオを開く",
            subtitle = "6種の印刷テンプレート / A4・A5・インク節約モード",
            keywords = "印刷 プリント pdf しおり booklet print 製本",
            glyph = "printer",
            action = GlobalSearchAction.OpenModalKey("shiori_print")
        ),
        CommandTemplate(
            id = "cmd_shiori_ai",
            title = "AIコードしおり工房を起動",
            subtitle = "GeminiがHTML5/CSS3/SVGでデザインを直接コーディング",
            keywords = "ai コード しおり 生成 html css svg gemini デザイン",
            glyph = "code_spark",
            action = GlobalSearchAction.OpenModalKey("shiori_ai")
        ),
        CommandTemplate(
            id = "cmd_sort_timeline",
            title = "タイムラインを時刻順に自動整列",
            subtitle = "Dayと時刻でスケジュールを美しく並べ替え (Undo対応)",
            keywords = "整列 ソート 並び替え sort タイムライン 時刻 行程",
            glyph = "calendar",
            action = GlobalSearchAction.QuickCommand("sort_timeline")
        ),
        CommandTemplate(
            id = "cmd_rainy_reroute",
            title = "雨天リスク回避・屋内ルート化を実行",
            subtitle = "屋外予定を周辺ミュージアム・水族館等に一括切替",
            keywords = "雨 雨天 屋内 ルート 変更 天気",
            glyph = "weather_rain",
            action = GlobalSearchAction.QuickCommand("rainy_reroute")
        ),
        CommandTemplate(
            id = "cmd_crowd_mode",
            title = "混雑時モード（合流レーダー・SOS）",
            subtitle = "お祭り・テーマパークの圏外時も磁気コンパス＆GPS単独稼働",
            keywords = "混雑 防衛 迷子 合流 レーダー sos 花火 安全",
            glyph = "shield",
            action = GlobalSearchAction.OpenModalKey("crowd_guardian")
        ),
        CommandTemplate(
            id = "cmd_map",
            title = "インタラクティブ地図＆ルート",
            subtitle = "現在地・目的地・周辺スポットを一目で確認",
            keywords = "地図 マップ map ルート 経路 ナビ",
            glyph = "map",
            action = GlobalSearchAction.OpenModalKey("map")
        ),
        CommandTemplate(
            id = "cmd_new_trip",
            title = "新しい旅行プランを作成",
            subtitle = "日程・目的地・交通手段を設定",
            keywords = "新規 作成 旅行 プラン 追加 trip new",
            glyph = "travel_plane",
            action = GlobalSearchAction.OpenModalKey("new_trip")
        ),
        CommandTemplate(
            id = "cmd_theme_settings",
            title = "外観テーマ・ダーク/OLED・設定を開く",
            subtitle = "7種のカラーテーマ・ハプティクス・クラウド自動保存",
            keywords = "テーマ 設定 ダーク oled 色 外観 抹茶 サンセット settings",
            glyph = "palette",
            action = GlobalSearchAction.OpenModalKey("theme_settings")
        ),
        CommandTemplate(
            id = "cmd_dedup",
            title = "重複データを自動クリーニング",
            subtitle = "重複した行程・持ち物・食事データを安全に整理",
            keywords = "重複 整理 クリーン 最適化 dedup",
            glyph = "check_shield",
            action = GlobalSearchAction.QuickCommand("deduplicate")
        ),
        CommandTemplate(
            id = "cmd_sync",
            title = "家族グループを今すぐクラウド同期",
            subtitle = "FAMグループの最新データを送受信",
            keywords = "同期 sync クラウド 家族 fam",
            glyph = "sync",
            action = GlobalSearchAction.QuickCommand("sync_now")
        )
    )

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
        maxResults: Int = 24
    ): List<GlobalSearchHit> {
        val q = query.trim().lowercase()
        if (q.isBlank()) {
            return builtInCommands.take(8).mapIndexed { idx, cmd ->
                GlobalSearchHit(
                    id = cmd.id,
                    title = cmd.title,
                    subtitle = cmd.subtitle,
                    category = "クイック操作",
                    glyph = cmd.glyph,
                    score = 100 - idx,
                    action = cmd.action
                )
            }
        }

        val hits = mutableListOf<GlobalSearchHit>()

        fun matchScore(primary: String, secondary: String = ""): Int {
            val p = primary.lowercase()
            val s = secondary.lowercase()
            return when {
                p == q -> 120
                p.startsWith(q) -> 95
                p.contains(q) -> 75
                s.contains(q) -> 50
                else -> 0
            }
        }

        builtInCommands.forEach { cmd ->
            val sc = matchScore(cmd.title, "${cmd.subtitle} ${cmd.keywords}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = cmd.id,
                        title = cmd.title,
                        subtitle = cmd.subtitle,
                        category = "アクション",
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
                        subtitle = "${plan.destinations.ifBlank { "目的地未設定" }} / ${plan.days}",
                        category = "旅行プラン切替",
                        glyph = "travel_plane",
                        score = sc + 5,
                        action = GlobalSearchAction.SelectPlan(plan.id)
                    )
                )
            }
        }

        timeline.forEach { item ->
            val sc = matchScore(item.activity, "Day${item.day} ${item.time} ${item.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "tl_${item.id}",
                        title = item.activity,
                        subtitle = "Day${item.day} ${item.time}${if (item.note.isNotBlank()) " — ${item.note}" else ""}",
                        category = "行程",
                        glyph = "calendar",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("itinerary")
                    )
                )
            }
        }

        foodPlans.forEach { food ->
            val sc = matchScore(food.restaurantName, "${food.mealType} ${food.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "food_${food.id}",
                        title = food.restaurantName,
                        subtitle = "Day${food.day} ${food.mealType} (${if (food.isReserved) "予約済" else "未予約"})",
                        category = "食事",
                        glyph = "food_bento",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("food_goods")
                    )
                )
            }
        }

        checklist.forEach { item ->
            val sc = matchScore(item.name, if (item.isChecked) "完了" else "未チェック 持ち物")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "chk_${item.id}",
                        title = item.name,
                        subtitle = if (item.isChecked) "パッキング完了済" else "未チェックの持ち物",
                        category = "持ち物",
                        glyph = "backpack",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("food_goods")
                    )
                )
            }
        }

        wishPlaces.forEach { wish ->
            val sc = matchScore(wish.name, "${wish.category} ${wish.area} ${wish.note}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "wish_${wish.id}",
                        title = wish.name,
                        subtitle = "${wish.category} ${wish.area}".trim(),
                        category = "行きたい場所",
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
                        subtitle = "役割: ${m.role}",
                        category = "メンバー",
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
                        subtitle = "付箋 by ${note.author}",
                        category = "共有付箋",
                        glyph = "sticky",
                        score = sc,
                        action = GlobalSearchAction.NavigateTab("collab_tools")
                    )
                )
            }
        }

        expenses.forEach { exp ->
            val sc = matchScore(exp.title, "${exp.category} ${exp.paidByMember} ${exp.amount}")
            if (sc > 0) {
                hits.add(
                    GlobalSearchHit(
                        id = "exp_${exp.id}",
                        title = "${exp.title} (¥${"%,d".format(exp.amount)})",
                        subtitle = "支払: ${exp.paidByMember} / ${exp.category}",
                        category = "立替支出",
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
                        subtitle = if (sh.mode == "AI_CODED") "AIコード製本しおり" else "テンプレート製本しおり",
                        category = "保存しおり",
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
