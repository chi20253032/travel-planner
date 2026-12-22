package com.example

import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.GeminiService
import com.example.service.ShioriHtmlGenerator
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import com.example.service.web.ShioriWebCss
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShioriPureUnitTest {

    private fun containsUnicodeEmoji(text: String): Boolean = text.codePoints().anyMatch { cp ->
        cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp == 0x2B50 || cp == 0x23F3
    }

    @Test
    fun sanitizerStripsHostileMarkupAndPreservesSafeSvgAndPrintCss() {
        val hostile = """
            ```html
            <!DOCTYPE html>
            <html lang="ja">
            <head>
              <title>テストしおり ✈️</title>
              <style>
                @import url('https://evil.example.com/a.css');
                body { background: url(https://evil.example.com/bg.png); color: #111; }
                @media print { body { color: #000; } }
              </style>
              <script>alert('xss')</script>
            </head>
            <body onload="steal()">
              <iframe src="https://evil.example.com"></iframe>
              <a href="javascript:alert(1)" onclick="hack()">危険リンク</a>
              <svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="8"/></svg>
              <p>温泉旅行 ♨️ 楽しみ！</p>
            </body>
            </html>
            ```
        """.trimIndent()

        val cleaned = ShioriHtmlSanitizer.sanitize(hostile, fallbackTitle = "フォールバック")
        assertTrue(cleaned.contains(ShioriHtmlSanitizer.STRICT_CSP_META))
        assertFalse(cleaned.contains("<script", ignoreCase = true))
        assertFalse(cleaned.contains("<iframe", ignoreCase = true))
        assertFalse(cleaned.contains("onload=", ignoreCase = true))
        assertFalse(cleaned.contains("onclick=", ignoreCase = true))
        assertFalse(cleaned.contains("javascript:", ignoreCase = true))
        assertFalse(cleaned.contains("evil.example.com", ignoreCase = true))
        assertFalse(containsUnicodeEmoji(cleaned))
        assertTrue(cleaned.contains("<svg"))
        assertTrue(cleaned.contains("@media print"))

        val stats = ShioriHtmlSanitizer.inspectStats(cleaned)
        assertTrue(stats.lineCount > 5)
        assertEquals(1, stats.svgCount)
        assertTrue(stats.hasPrintRules)
        assertTrue(stats.hasPrintMediaCss)
        assertTrue(stats.byteSize > 0)
    }

    @Test
    fun bookletEngineGeneratesAll6TemplatesAcrossPaperSizesWithoutEmojis() {
        val snapshot = ShioriTripSnapshot(
            plan = TravelPlan(
                id = 10,
                title = "箱根ファミリー温泉旅",
                destinations = "箱根湯本・強羅",
                year = "2026",
                days = "1泊2日",
                transport = "ロマンスカー",
                accommodation = "湯本旅館",
                reservationStatus = "予約済み",
                memo = "ベビーカー持参"
            ),
            timeline = listOf(
                TimelineItem(id = 1, travelId = 10, day = 1, time = "10:00", activity = "新宿駅出発", note = "11号車集合"),
                TimelineItem(id = 2, travelId = 10, day = 1, time = "15:00", activity = "チェックイン", note = "貸切風呂予約")
            ),
            checklist = listOf(ChecklistItem(id = 1, travelId = 10, name = "着替えセット", isChecked = true)),
            foodPlans = listOf(FoodPlan(id = 1, travelId = 10, day = 1, mealType = "夕食", restaurantName = "懐石処", note = "子ども椅子あり")),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ"), Member(code = "m2", name = "ママ", role = "ママ")),
            budget = TravelBudget(travelId = 10, transportCost = 18000, accommodationCost = 42000, foodCost = 15000)
        )

        assertEquals(6, ShioriBookletTemplate.entries.size)
        ShioriBookletTemplate.entries.forEach { tpl ->
            val paper = if (tpl == ShioriBookletTemplate.POCKET_A5) ShioriPaperSize.A5_BOOKLET else ShioriPaperSize.A4_PORTRAIT
            val html = ShioriPrintBookletEngine.generateHtml(
                snapshot = snapshot,
                options = ShioriPrintOptions(
                    template = tpl,
                    paperSize = paper,
                    accentColorHex = tpl.defaultAccentHex,
                    inkSaverMonochrome = (tpl == ShioriBookletTemplate.MINIMAL_INK_SAVER)
                )
            )
            assertTrue(html.contains("<!DOCTYPE html>"))
            assertTrue(html.contains("箱根ファミリー温泉旅"))
            assertTrue(html.contains("@media print"))
            assertTrue(html.contains("<svg"))
            assertFalse("Template ${tpl.id} must have zero raw Unicode emojis", containsUnicodeEmoji(html))
        }

        val ctx = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot)
        assertTrue(ctx.contains("箱根ファミリー温泉旅"))
        assertTrue(ctx.contains("新宿駅出発"))
        assertTrue(ctx.contains("懐石処"))
    }

    @Test
    fun geminiServiceRedactsSecretsAndProvides6DistinctPresets() {
        val leaked = "Error calling https://generativelanguage.googleapis.com/v1beta/models?key=AIzaSySecret1234567890ABCDEFGHIJ and AIzaSySecondKey9876543210ABCDEF"
        val safe = GeminiService.redactSecrets(leaked)
        assertFalse(safe.contains("AIzaSySecret"))
        assertFalse(safe.contains("AIzaSySecondKey"))
        assertTrue(safe.contains("REDACTED"))
        assertEquals(6, GeminiService.AI_SHIORI_STYLE_PRESETS.size)
        assertEquals(6, GeminiService.AI_SHIORI_STYLE_PRESETS.map { it.id }.distinct().size)
        assertTrue(GeminiService.hasValidApiKey())
        assertEquals("gemini-helium", GeminiService.DEFAULT_MODEL)
        assertEquals("gemini-4-hydrogen", GeminiService.HYDROGEN_MODEL)
        assertEquals("gemini-4-hydrogen", GeminiService.alternateModelFor("gemini-helium"))
        assertEquals("gemini-helium", GeminiService.alternateModelFor("gemini-4-hydrogen"))
        assertEquals(2, GeminiService.RECOMMENDED_MODELS.size)
        assertEquals("gemini-helium", GeminiService.RECOMMENDED_MODELS[0].id)
        assertEquals("gemini-4-hydrogen", GeminiService.RECOMMENDED_MODELS[1].id)
        assertEquals("gemini-helium", GeminiService.normalizeModelName(""))
        assertEquals("gemini-helium", GeminiService.normalizeModelName("gemini-2.5-flash"))
        assertEquals("gemini-helium", GeminiService.normalizeModelName("gemini-3.8-flash"))
        assertEquals("gemini-helium", GeminiService.normalizeModelName("gemini-4-argon"))
        assertEquals("gemini-helium", GeminiService.normalizeModelName("gemini-3.5-flash-lite"))
        assertEquals("gemini-helium", GeminiService.normalizeModelName("gemini-helium"))
        assertEquals("gemini-4-hydrogen", GeminiService.normalizeModelName("gemini-4-hydrogen"))
    }

    @Test
    fun webCssAndFullSpaSupportAll7ThemesAndShioriStudioWithoutEmojis() {
        assertEquals(7, ExpressiveThemeId.entries.size)
        ExpressiveThemeId.entries.forEach { theme ->
            val css = ShioriWebCss.buildCss(
                prefs = AppPreferencesState(themeId = theme),
                templateId = 0,
                customColor = "#4F46E5"
            )
            assertTrue(css.contains("--accent:"))
            assertTrue(css.contains(".shiori-studio-frame"))
            assertFalse(containsUnicodeEmoji(css))
        }

        val html = ShioriHtmlGenerator.generate(
            plan = TravelPlan(
                id = 1,
                title = "京都しおり製本旅",
                destinations = "京都・嵐山",
                year = "2026",
                days = "2泊3日",
                transport = "新幹線",
                accommodation = "嵐山旅館",
                reservationStatus = "予約済み",
                memo = "家族旅行"
            ),
            timeline = listOf(TimelineItem(id = 1, travelId = 1, day = 1, time = "09:30", activity = "嵐山散策")),
            checklist = listOf(ChecklistItem(id = 1, travelId = 1, name = "カメラ")),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ")),
            templateId = 0,
            customColor = "#4F46E5",
            customTitle = "京都しおり",
            stickersList = listOf("travel_onsen"),
            sectionOrderList = listOf("timeline", "checklist", "food"),
            webServerDataRevision = 2,
            prefsState = AppPreferencesState(themeId = ExpressiveThemeId.KYOTO_MATCHA)
        )
        assertFalse("Full Web SPA must have zero raw Unicode emojis", containsUnicodeEmoji(html))
        assertTrue(html.contains("modalShioriStudio"))
        assertTrue(html.contains("openShioriStudio"))
        assertTrue(html.contains("shioriStudioFrame"))
        assertTrue(html.contains("/api/shiori-booklet"))
        assertTrue(html.contains("/api/ai-generate-shiori"))
        assertTrue(html.contains("/api/ai-refine-shiori"))
        assertTrue(html.contains("SUNSET_RESORT"))
        assertTrue(html.contains("KYOTO_MATCHA"))
    }

    @Test
    fun sanitizerDefeatsNestedScriptAndEventHandlerBypass() {
        val nestedXss = """
            <html><body>
              <scr<script>evil()</script>ipt>alert(1)</scr</script>ipt>
              <div ononclickclick="steal()">ok</div>
              <a href="java&#x09;script:alert(1)" data-url="data:text/html;base64,PHNjcmlwdD4=">link</a>
              <p>Safe Content</p>
            </body></html>
        """.trimIndent()
        val cleaned = ShioriHtmlSanitizer.sanitize(nestedXss, fallbackTitle = "Safe")
        assertFalse(cleaned.contains("<script", ignoreCase = true))
        assertFalse(cleaned.contains("onclick=", ignoreCase = true))
        assertFalse(cleaned.contains("data:text/html", ignoreCase = true))
        assertTrue(cleaned.contains("Safe Content"))
    }

    @Test
    fun encodeMembersMetaProducesValidBoundedJsonOnOversizedInput() {
        val hugeMembers = (1..80).map { idx ->
            com.example.data.sync.FamilyGroupMemberMeta(
                uid = "uid_$idx",
                name = "FamilyMember_$idx",
                role = "Member",
                avatar = "avatar_fox",
                checkInState = "SAFE",
                checkInNote = "Long check-in status note ".repeat(5),
                checkInArea = "Kyoto Station Platform $idx",
                checkInAtMs = 1_700_000_000_000L + idx
            )
        }
        val encoded = com.example.data.sync.FirestoreFamilySyncRepository.encodeMembersMeta(hugeMembers)
        assertTrue("Encoded members JSON (${encoded.length}) must fit <= 11900", encoded.length <= 11900)
        val parsed = com.example.data.sync.FirestoreFamilySyncRepository.parseMembersMeta(encoded)
        assertTrue(parsed.isNotEmpty())
        assertEquals("uid_80", parsed.last().uid)
    }
}
