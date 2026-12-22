package com.example

import com.example.data.models.ChecklistItem
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.PlanScriptEngine
import com.example.service.PlanScriptSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanScriptEngineTest {

    private fun baseSnapshot() = PlanScriptSnapshot(
        plan = TravelPlan(
            id = 1,
            title = "箱根家族旅行",
            destinations = "箱根・強羅",
            year = "2026",
            days = "1泊2日",
            transport = "ロマンスカー",
            accommodation = "強羅旅館",
            reservationStatus = "予約済",
            memo = "ゆっくり旅"
        ),
        timeline = listOf(
            TimelineItem(id = 10, travelId = 1, day = 1, time = "10:00", activity = "箱根湯本到着", note = ""),
            TimelineItem(id = 11, travelId = 1, day = 2, time = "09:30", activity = "大涌谷ロープウェイ", note = "")
        ),
        checklist = listOf(
            ChecklistItem(id = 20, travelId = 1, name = "保険証", isChecked = false)
        ),
        budget = TravelBudget(travelId = 1, transportCost = 10000, accommodationCost = 30000),
        prefs = AppPreferencesState(aiModel = "gemini-helium", themeId = ExpressiveThemeId.SAKURA_INDIGO)
    )

    @Test
    fun extractsPlanScriptFromTaggedAndFencedOutput() {
        val tagged = """
            プランを変更するスクリプトです。
            <plan_script>
            {"description":"test","operations":[{"op":"add","target":"checklist","name":"傘"}]}
            </plan_script>
            確認してください。
        """.trimIndent()
        val json = PlanScriptEngine.extractPlanScriptJson(tagged)
        assertNotNull(json)
        assertTrue(json!!.startsWith("{"))

        val fenced = "```json\n[{\"op\":\"add\",\"target\":\"checklist\",\"name\":\"水筒\"}]\n```"
        val arr = PlanScriptEngine.extractPlanScriptJson(fenced)
        assertNotNull(arr)
        assertTrue(arr!!.startsWith("["))
    }

    @Test
    fun dryRunExecutesAllPlanTargetsWithoutMutatingSourceAndVerifiesAssertions() {
        val source = baseSnapshot()
        val script = """
            <plan_script>
            {
              "description": "プラン全体変更＋検証テスト",
              "operations": [
                { "op": "update", "target": "plan", "fields": { "title": "箱根デラックス家族旅", "memo": "雨天プラン込み" } },
                { "op": "shift_day_minutes", "target": "timeline", "day": 2, "deltaMinutes": 30 },
                { "op": "add", "target": "timeline", "day": 1, "time": "14:00", "title": "ポーラ美術館", "note": "室内安心" },
                { "op": "toggle", "target": "checklist", "match": "保険証" },
                { "op": "add", "target": "checklist", "name": "折りたたみ傘" },
                { "op": "add", "target": "food", "day": 1, "category": "ランチ", "title": "強羅そば処", "amount": 4800 },
                { "op": "add", "target": "wish", "title": "彫刻の森美術館", "category": "観光" },
                { "op": "add", "target": "expense", "title": "ランチ代", "category": "飲食", "amount": 4800 },
                { "op": "update", "target": "budget", "fields": { "foodCost": "12000" } },
                { "op": "add", "target": "member", "name": "おじいちゃん", "role": "シニア" },
                { "op": "add", "target": "room", "title": "和室A", "fields": { "roomNumber": "201", "members": "全員" } },
                { "op": "add", "target": "sticky", "text": "駅でロマンスカー記念撮影" },
                { "op": "adjust", "target": "onsen", "match": "おじいちゃん", "category": "露天", "delta": 2 },
                { "op": "add", "target": "stamp", "title": "箱根湯本駅" },
                { "op": "add", "target": "chat", "text": "14時から美術館です！" },
                { "op": "add", "target": "memory", "title": "好きな食事", "note": "そば・和食" },
                { "op": "update", "target": "prefs", "fields": { "aiModel": "gemini-4-hydrogen", "isDarkMode": "true" } }
              ],
              "assertions": [
                { "target": "plan", "condition": "field_eq", "field": "title", "value": "箱根デラックス家族旅" },
                { "target": "timeline", "condition": "exists", "match": "ポーラ美術館" },
                { "target": "timeline", "condition": "count_eq", "day": 1, "number": 2 },
                { "target": "expense", "condition": "total_lte", "number": 10000 },
                { "target": "budget", "condition": "total_lte", "number": 60000 },
                { "target": "prefs", "condition": "field_eq", "field": "aiModel", "value": "gemini-4-hydrogen" }
              ]
            }
            </plan_script>
        """.trimIndent()

        val report = PlanScriptEngine.executeDryRun(source, script)
        assertTrue("Expected no errors, got ${report.errors}", report.errors.isEmpty())
        assertTrue("Expected all assertions to pass, got ${report.assertionResults}", report.allAssertionsPassed)
        assertTrue(report.allPassed)

        // Source snapshot remains untouched
        assertEquals("箱根家族旅行", source.plan?.title)
        assertEquals(2, source.timeline.size)
        assertEquals("09:30", source.timeline.first { it.id == 11 }.time)
        assertEquals("gemini-helium", source.prefs.aiModel)

        // Result snapshot contains all changes
        val res = report.resultSnapshot
        assertEquals("箱根デラックス家族旅", res.plan?.title)
        assertEquals("10:00", res.timeline.first { it.id == 11 }.time)
        assertTrue(res.checklist.first { it.id == 20 }.isChecked)
        assertEquals(2, res.checklist.size)
        assertEquals(1, res.foodPlans.size)
        assertEquals(1, res.wishPlaces.size)
        assertEquals(4800L, res.expenses.sumOf { it.amount })
        assertEquals(12000L, res.budget?.foodCost)
        assertEquals(1, res.members.size)
        assertEquals(1, res.rooms.size)
        assertEquals(1, res.stickyNotes.size)
        assertEquals(2, res.onsenPlans.sumOf { it.totalTimes })
        assertEquals(1, res.stamps.size)
        assertEquals(1, res.chatMessages.size)
        assertEquals(1, res.agentMemories.size)
        assertEquals("gemini-4-hydrogen", res.prefs.aiModel)
        assertTrue(res.prefs.isDarkMode)
    }

    @Test
    fun reportsFailedAssertionsAndRejectsNegativeExpenseOrTooManyOps() {
        val source = baseSnapshot()
        val badScript = """
            {
              "operations": [
                { "op": "add", "target": "expense", "title": "不正値", "amount": -500 }
              ],
              "assertions": [
                { "target": "timeline", "condition": "exists", "match": "存在しないスポット" }
              ]
            }
        """.trimIndent()
        val report = PlanScriptEngine.executeDryRun(source, badScript)
        assertFalse(report.allPassed)
        assertTrue(report.errors.isNotEmpty())
        assertFalse(report.allAssertionsPassed)

        val prompt = PlanScriptEngine.buildExternalAiPromptTemplate(source, "2日目を充実させて")
        assertTrue(prompt.contains("箱根家族旅行"))
        assertTrue(prompt.contains("<plan_script>"))
        assertTrue(prompt.contains("gemini-helium"))
        assertFalse(prompt.contains("gemini-3.5-flash-lite"))
    }

    @Test
    fun emptyPlanMultiDayAddAndSortGeneratesOneBasedOrderWithoutMovingFirstItemLast() {
        val emptySnapshot = PlanScriptSnapshot(
            plan = TravelPlan(id = 1, title = "空プラン", destinations = "草津", year = "2026", days = "1泊2日", transport = "電車", accommodation = "旅館", reservationStatus = "未予約", memo = "")
        )
        val script = """
            {
              "description": "14:30出発から23:59就寝＋2日目を追加してsort",
              "operations": [
                { "op": "add", "target": "timeline", "day": 1, "time": "23:59", "title": "就寝" },
                { "op": "add", "target": "timeline", "day": 1, "time": "14:30", "title": "出発" },
                { "op": "add", "target": "timeline", "day": 1, "time": "18:00", "title": "夕食" },
                { "op": "add", "target": "timeline", "day": 2, "time": "10:00", "title": "散策" },
                { "op": "add", "target": "timeline", "day": 2, "time": "08:00", "title": "朝食" },
                { "op": "sort", "target": "timeline" }
              ]
            }
        """.trimIndent()

        val report = PlanScriptEngine.executeDryRun(emptySnapshot, script)
        assertTrue("Errors: ${report.errors}", report.errors.isEmpty())
        val items = report.resultSnapshot.timeline
        assertTrue("No sortOrder <= 0 allowed: $items", items.all { it.sortOrder >= 1 })

        val display = com.example.domain.TripAnalyticsEngine.sortTimelineForDisplay(items)
        val day1 = display.filter { it.day == 1 }
        val day2 = display.filter { it.day == 2 }
        assertEquals(listOf("出発", "夕食", "就寝"), day1.map { it.activity })
        assertEquals(listOf(1, 2, 3), day1.map { it.sortOrder })
        assertEquals(listOf("朝食", "散策"), day2.map { it.activity })
        assertEquals(listOf(1, 2), day2.map { it.sortOrder })
    }

    @Test
    fun clearDayReAddAndSortProducesCleanOneBasedOrder() {
        val source = baseSnapshot().copy(
            timeline = listOf(
                TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "旧予定", sortOrder = 0),
                TimelineItem(id = 2, travelId = 1, day = 2, time = "10:00", activity = "2日目予定", sortOrder = 1)
            )
        )
        val script = """
            {
              "operations": [
                { "op": "clear_day", "target": "timeline", "day": 1 },
                { "op": "add", "target": "timeline", "day": 1, "time": "23:59", "title": "就寝" },
                { "op": "add", "target": "timeline", "day": 1, "time": "14:30", "title": "出発" },
                { "op": "add", "target": "timeline", "day": 1, "time": "14:30", "title": "写真撮影" },
                { "op": "add", "target": "timeline", "day": 1, "fields": { "time": "" }, "title": "自由時間" },
                { "op": "sort", "target": "timeline" }
              ]
            }
        """.trimIndent()

        val report = PlanScriptEngine.executeDryRun(source, script)
        assertTrue(report.errors.isEmpty())
        val day1 = com.example.domain.TripAnalyticsEngine.sortTimelineForDisplay(
            report.resultSnapshot.timeline.filter { it.day == 1 }
        )
        assertTrue(day1.all { it.sortOrder >= 1 })
        assertEquals(listOf("自由時間", "出発", "写真撮影", "就寝"), day1.map { it.activity })
        assertEquals(listOf(1, 2, 3, 4), day1.map { it.sortOrder })
        assertEquals("23:59", day1.last().time)
    }

    @Test
    fun legacyZeroSortOrderRepairsWithoutWipingManualPositiveOrderAndSyncMergeIsOneBased() {
        // Already positive manual order MUST be untouched by repairLegacyTimelineSortOrders
        val manual = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "20:00", activity = "先にやりたい夜イベント", sortOrder = 1),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "10:00", activity = "後回し朝イベント", sortOrder = 2)
        )
        assertEquals(manual, com.example.domain.TripAnalyticsEngine.repairLegacyTimelineSortOrders(manual))

        // Mixed legacy 0 + positive order repairs using display order (0 goes after positive items)
        val mixed = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "旧0予定", sortOrder = 0),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "14:30", activity = "明示1予定", sortOrder = 1),
            TimelineItem(id = 3, travelId = 1, day = 1, time = "18:00", activity = "明示2予定", sortOrder = 2)
        )
        val repaired = com.example.domain.TripAnalyticsEngine.repairLegacyTimelineSortOrders(mixed)
        assertEquals(listOf("明示1予定", "明示2予定", "旧0予定"), repaired.map { it.activity })
        assertEquals(listOf(1, 2, 3), repaired.map { it.sortOrder })

        // Same-time + untimed + single-digit hour consistency
        val messy = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "", activity = "時刻なし", sortOrder = 0),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "14:30", activity = "午後", sortOrder = 0),
            TimelineItem(id = 3, travelId = 1, day = 1, time = "9:00", activity = "朝", sortOrder = 0),
            TimelineItem(id = 4, travelId = 1, day = 1, time = "09:00", activity = "朝B", sortOrder = 0)
        )
        val chrono = com.example.domain.TripAnalyticsEngine.sortTimelineChronologically(messy)
        assertEquals(listOf(1, 2, 3, 4), chrono.map { it.sortOrder })
        assertEquals(listOf("朝", "朝B", "午後", "時刻なし"), chrono.map { it.activity })

        // Sync conflict merge assigns 1-based per-day sortOrder
        val local = com.example.domain.TripSnapshotBundle(
            plan = TravelPlan(id = 1, title = "旅", destinations = "箱根", year = "2026", days = "1泊2日", transport = "電車", accommodation = "宿", reservationStatus = "予約済", memo = ""),
            timeline = listOf(
                TimelineItem(id = 1, travelId = 1, day = 1, time = "14:30", activity = "出発", sortOrder = 0),
                TimelineItem(id = 2, travelId = 1, day = 2, time = "10:00", activity = "観光", sortOrder = 0)
            )
        )
        val remote = com.example.domain.TripSnapshotBundle(
            plan = TravelPlan(id = 1, title = "旅", destinations = "箱根", year = "2026", days = "1泊2日", transport = "電車", accommodation = "宿", reservationStatus = "予約済", memo = ""),
            timeline = listOf(
                TimelineItem(id = 3, travelId = 1, day = 1, time = "23:59", activity = "就寝", sortOrder = 0)
            )
        )
        val merged = com.example.domain.SyncConflictMergeEngine.mergeNonDuplicates(local, remote)
        assertTrue(merged.timeline.all { it.sortOrder >= 1 })
        assertEquals(listOf("出発", "就寝"), merged.timeline.filter { it.day == 1 }.map { it.activity })
        assertEquals(listOf(1, 2), merged.timeline.filter { it.day == 1 }.map { it.sortOrder })
        assertEquals(listOf(1), merged.timeline.filter { it.day == 2 }.map { it.sortOrder })

        // Manual reorder preserves 1-based order across day move
        val reordered = com.example.domain.TripAnalyticsEngine.reorderTimelineItems(chrono, itemId = 2, toDay = 1, targetIndexInDay = 0)
        assertEquals("午後", reordered.first().activity)
        assertEquals(listOf(1, 2, 3, 4), reordered.map { it.sortOrder })
    }
}
