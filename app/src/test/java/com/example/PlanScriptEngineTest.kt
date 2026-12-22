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
}
