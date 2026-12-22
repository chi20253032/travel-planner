package com.example

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.foundation.NetworkResilience
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.SavedShioriEdition
import com.example.domain.AlertSeverity
import com.example.domain.GlobalSearchAction
import com.example.domain.GlobalSearchEngine
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripSnapshotBundle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.service.CheckInStateCode
import com.example.service.TravelGeoMath
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.AiAgentMemory
import com.example.data.repository.TravelRepository
import com.example.service.AppUpdateManager
import com.example.service.AppVersionComparator
import com.example.service.AutoUpdateDecision
import com.example.service.GeminiService
import com.example.service.LiveUpdatesManager
import com.example.service.ShioriHtmlGenerator
import com.example.service.ShizukuManager
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import com.example.service.web.ShioriWebI18n
import com.example.service.web.ShioriWebJsI18n
import com.example.core.uikit.KeepAndroidOpenCampaign
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.util.Locale

class CoreFoundationUnitTest {

    private fun containsUnicodeEmoji(text: String): Boolean = text.codePoints().anyMatch { cp ->
        cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp == 0x2B50 || cp == 0x23F3
    }

    @Before
    fun resetDiagnostics() {
        AppDiagnosticsLog.clear()
    }

    @Test
    fun tripAnalyticsEngineComputesReadinessConflictsSortingAndBudgetSegments() {
        val plan = TravelPlan(
            id = 1,
            title = "伊豆ファミリー温泉旅行",
            destinations = "熱海・修善寺",
            year = "2026",
            days = "2泊3日",
            transport = "新幹線",
            accommodation = "修善寺旅館",
            reservationStatus = "予約済み",
            memo = "家族みんなで温泉"
        )
        val unsortedTimeline = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "14:00", activity = "チェックイン"),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "09:30", activity = "東京駅出発"),
            TimelineItem(id = 3, travelId = 1, day = 1, time = "09:30", activity = "駅弁購入"),
            TimelineItem(id = 4, travelId = 1, day = 1, time = "09:40", activity = "ホーム集合"),
            TimelineItem(id = 5, travelId = 1, day = 2, time = "10:00", activity = "竹林散策")
        )
        assertFalse(TripAnalyticsEngine.isTimelineChronologicallySorted(unsortedTimeline))

        val sorted = TripAnalyticsEngine.sortTimelineChronologically(unsortedTimeline)
        assertTrue(TripAnalyticsEngine.isTimelineChronologicallySorted(sorted))
        assertEquals(2, sorted.first().id)
        assertEquals(5, sorted.last().id)

        val issues = TripAnalyticsEngine.detectTimelineIssues(unsortedTimeline)
        assertEquals(2, issues.size)
        assertTrue(issues.any { it.isExactCollision && it.gapMinutes == 0 })
        assertTrue(issues.any { !it.isExactCollision && it.gapMinutes == 10 })

        val budget = TravelBudget(
            travelId = 1,
            transportCost = 20000L,
            accommodationCost = 50000L,
            foodCost = 20000L,
            souvenirCost = 10000L,
            otherCost = 0L
        )
        val segments = TripAnalyticsEngine.buildBudgetSegments(budget)
        assertEquals(4, segments.size)
        assertEquals(0.5f, segments.find { it.key == "accommodation" }!!.ratio, 0.001f)

        val report = TripAnalyticsEngine.analyze(
            activePlan = plan,
            timeline = unsortedTimeline,
            checklist = listOf(
                ChecklistItem(id = 1, travelId = 1, name = "着替え", isChecked = true),
                ChecklistItem(id = 2, travelId = 1, name = "充電器", isChecked = false)
            ),
            foodPlans = listOf(
                FoodPlan(id = 1, travelId = 1, day = 1, mealType = "夕食", restaurantName = "懐石亭", isReserved = false)
            ),
            budget = budget,
            expenses = listOf(
                ExpenseRecord(id = 1, travelId = 1, title = "宿泊費全額", amount = 120000L, paidByMember = "パパ")
            ),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ")),
            savedShioriCount = 0
        )

        assertTrue(report.isOverBudget)
        assertEquals(1, report.unreservedMealCount)
        assertEquals(50, report.packingPercent)
        assertTrue(report.alerts.any { it.id == "timeline_overlap" && it.severity == AlertSeverity.ACTION_REQUIRED })
        assertTrue(report.alerts.any { it.id == "timeline_unsorted" })
        assertTrue(report.alerts.any { it.id == "budget_overspend" && it.severity == AlertSeverity.ACTION_REQUIRED })
        assertTrue(report.alerts.any { it.id == "unreserved_meals" })
        assertTrue(report.alerts.any { it.id == "shiori_not_printed" })

        val perfectReport = TripAnalyticsEngine.analyze(
            activePlan = plan,
            timeline = listOf(
                TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "出発"),
                TimelineItem(id = 2, travelId = 1, day = 1, time = "12:00", activity = "昼食"),
                TimelineItem(id = 3, travelId = 1, day = 1, time = "15:00", activity = "宿到着")
            ),
            checklist = listOf(ChecklistItem(id = 1, travelId = 1, name = "着替え", isChecked = true)),
            foodPlans = listOf(FoodPlan(id = 1, travelId = 1, day = 1, mealType = "夕食", restaurantName = "懐石", isReserved = true)),
            budget = budget,
            expenses = listOf(ExpenseRecord(id = 1, travelId = 1, title = "昼食", amount = 5000L, paidByMember = "パパ")),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ")),
            savedShioriCount = 1
        )
        assertEquals("S", perfectReport.readinessGrade)
        assertTrue(perfectReport.readinessScore >= 90)
        assertTrue(perfectReport.alerts.isEmpty())
    }

    @Test
    fun globalSearchEngineReturnsQuickCommandsAndMatchesAllEntities() {
        val plans = listOf(
            TravelPlan(
                id = 7, title = "金沢グルメ旅", destinations = "金沢・近江町",
                year = "2026", days = "1泊2日", transport = "新幹線",
                accommodation = "金沢ホテル", reservationStatus = "計画中", memo = "海鮮"
            )
        )
        val timeline = listOf(TimelineItem(id = 1, travelId = 7, day = 1, time = "11:00", activity = "兼六園散策"))
        val checklist = listOf(ChecklistItem(id = 1, travelId = 7, name = "折りたたみ傘"))
        val food = listOf(FoodPlan(id = 1, travelId = 7, day = 1, mealType = "昼食", restaurantName = "近江町寿司"))
        val wishes = listOf(WishPlace(id = 1, travelId = 7, name = "21世紀美術館", note = "子連れおすすめ"))
        val members = listOf(Member(code = "m1", name = "ママ", role = "ママ"))
        val stickies = listOf(StickyNote(id = 1, travelId = 7, author = "ママ", content = "お土産は金箔ソフト", colorHex = "#FEF08A"))
        val expenses = listOf(ExpenseRecord(id = 1, travelId = 7, title = "新幹線特急券", amount = 24000L, paidByMember = "パパ"))
        val shioris = listOf(SavedShioriEdition(id = "s1", planId = 7, title = "金沢印刷版しおり", mode = "AI_CODED", htmlContent = "<html></html>"))

        val defaultHits = GlobalSearchEngine.search(
            query = "",
            plans = plans, timeline = timeline, checklist = checklist, foodPlans = food,
            wishPlaces = wishes, members = members, stickyNotes = stickies,
            expenses = expenses, savedShioris = shioris,
            language = AppLanguage.JA
        )
        assertEquals(8, defaultHits.size)
        assertTrue(defaultHits.all { it.category == AppLocalization.stringsFor(AppLanguage.JA).extra.searchTypeAction })

        val cmdHits = GlobalSearchEngine.search(
            query = "印刷",
            plans = plans, timeline = timeline, checklist = checklist, foodPlans = food,
            wishPlaces = wishes, members = members, stickyNotes = stickies,
            expenses = expenses, savedShioris = shioris,
            language = AppLanguage.JA
        )
        assertTrue(cmdHits.any { it.action is GlobalSearchAction.OpenModalKey })
        assertTrue(cmdHits.any { it.id == "shiori_s1" })

        val wishHits = GlobalSearchEngine.search(
            query = "21世紀",
            plans = plans, timeline = timeline, checklist = checklist, foodPlans = food,
            wishPlaces = wishes, members = members, stickyNotes = stickies,
            expenses = expenses, savedShioris = shioris,
            language = AppLanguage.JA
        )
        assertTrue(wishHits.any { it.id == "wish_1" })
    }

    @Test
    fun networkResilienceRetriesTransientFailuresAndStopsOnNonTransient() = runBlocking {
        var transientAttempts = 0
        val retryResult = NetworkResilience.retryWithBackoff(
            maxAttempts = 3,
            initialDelayMs = 1L,
            maxDelayMs = 5L,
            operationName = "test_transient"
        ) { attempt ->
            transientAttempts = attempt
            if (attempt < 3) throw IOException("temporary timeout")
            "ok-on-3"
        }
        assertTrue(retryResult.isSuccess)
        assertEquals("ok-on-3", retryResult.getOrNull())
        assertEquals(3, transientAttempts)

        var nonTransientAttempts = 0
        val failResult = NetworkResilience.retryWithBackoff(
            maxAttempts = 3,
            initialDelayMs = 1L,
            maxDelayMs = 5L,
            operationName = "test_non_transient"
        ) { attempt ->
            nonTransientAttempts = attempt
            throw IllegalArgumentException("bad request 400")
        }
        assertTrue(failResult.isFailure)
        assertEquals(1, nonTransientAttempts)
    }

    @Test
    fun diagnosticsLogRedactsSecretsAndEnforcesRingBufferCap() {
        AppDiagnosticsLog.error(
            DiagnosticCategory.API,
            "Request failed with AIzaSySuperSecretKey1234567890 and Bearer eyJhbGciOiJIUzI1NiJ9Token and key=my_secret_123"
        )
        val latest = AppDiagnosticsLog.entries.value.first()
        assertFalse(latest.message.contains("AIzaSySuperSecretKey"))
        assertFalse(latest.message.contains("eyJhbGciOiJIUzI1NiJ9Token"))
        assertFalse(latest.message.contains("my_secret_123"))
        assertTrue(latest.message.contains("[REDACTED_KEY]"))
        assertTrue(latest.message.contains("[REDACTED_TOKEN]"))
        assertTrue(latest.message.contains("key=[REDACTED]"))

        repeat(100) { i ->
            AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "event_$i")
        }
        assertEquals(80, AppDiagnosticsLog.entries.value.size)
        assertEquals("event_99", AppDiagnosticsLog.entries.value.first().message)
    }

    @Test
    fun webCompanionV5RendersHealthCardBudgetBarCommandPaletteAndZeroEmojis() {
        val html = ShioriHtmlGenerator.generate(
            plan = TravelPlan(
                id = 2,
                title = "軽井沢ファミリー旅",
                destinations = "軽井沢",
                year = "2026",
                days = "1泊2日",
                transport = "北陸新幹線",
                accommodation = "森のコテージ",
                reservationStatus = "予約済み",
                memo = "自然散策"
            ),
            timeline = listOf(
                TimelineItem(id = 1, travelId = 2, day = 1, time = "14:00", activity = "アウトレット"),
                TimelineItem(id = 2, travelId = 2, day = 1, time = "10:00", activity = "軽井沢駅到着"),
                TimelineItem(id = 3, travelId = 2, day = 1, time = "10:00", activity = "レンタサイクル受付")
            ),
            checklist = listOf(ChecklistItem(id = 1, travelId = 2, name = "上着", isChecked = true)),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ")),
            templateId = 0,
            customColor = "#4F46E5",
            customTitle = "軽井沢しおり",
            stickersList = listOf("travel_train"),
            sectionOrderList = listOf("timeline", "checklist", "food"),
            webServerDataRevision = 5,
            budget = TravelBudget(travelId = 2, transportCost = 15000L, accommodationCost = 35000L, foodCost = 12000L),
            prefsState = AppPreferencesState(themeId = ExpressiveThemeId.SUNSET_RESORT, appLanguageCode = "ja"),
            languageOverride = AppLanguage.JA
        )

        assertFalse("Web SPA v5 must have zero raw Unicode emojis", containsUnicodeEmoji(html))
        assertTrue(html.contains("modalCommandPalette"))
        assertTrue(html.contains("openCommandPalette"))
        assertTrue(html.contains("旅のヘルス診断＆準備度"))
        assertTrue(html.contains("/api/sort-timeline"))
        assertTrue(html.contains("budget-stack-bar"))
        assertTrue(html.contains("tl-spine-node"))
        assertTrue(html.contains("時刻注意"))
        assertTrue(html.contains("https://keepandroidopen.org"))
        assertTrue(html.contains("#KeepAndroidOpen"))
    }

    @Test
    fun appVersionComparatorAndGitHubReleaseParserAndSha256WorkCorrectly() {
        assertTrue(AppVersionComparator.isNewer("v6.0.0", "5.2.0"))
        assertTrue(AppVersionComparator.isNewer("v5.2.0", "5.1.0"))
        assertTrue(AppVersionComparator.isNewer("5.1.1", "5.1.0"))
        assertFalse(AppVersionComparator.isNewer("v5.1.0", "5.1.0"))
        assertFalse(AppVersionComparator.isNewer("v5.0.9", "5.1.0"))
        assertEquals("5.1.0", AppVersionComparator.normalizeVersion("v5.1.0-rc1"))

        val sampleJson = """
            {
              "tag_name": "v5.2.0",
              "name": "家族お出かけ・旅行プランナー v5.2.0",
              "body": "新機能テスト",
              "html_url": "https://github.com/chi20253032/travel-planner/releases/tag/v5.2.0",
              "published_at": "2026-11-30T00:00:00Z",
              "assets": [
                {
                  "name": "travel-planner.apk",
                  "browser_download_url": "https://github.com/chi20253032/travel-planner/releases/download/v5.2.0/travel-planner.apk",
                  "size": 12345678
                },
                {
                  "name": "travel-planner.apk.sha256",
                  "browser_download_url": "https://github.com/chi20253032/travel-planner/releases/download/v5.2.0/travel-planner.apk.sha256",
                  "size": 90
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseGitHubReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("v5.2.0", parsed!!.tagName)
        assertEquals("5.2.0", parsed.versionName)
        assertEquals("travel-planner.apk", parsed.apkFileName)
        assertEquals(12345678L, parsed.apkSizeBytes)
        assertNotNull(parsed.sha256DownloadUrl)

        val expectedHash = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"
        assertEquals(expectedHash, AppUpdateManager.extractSha256Hex("$expectedHash  dist/travel-planner.apk\n"))

        val tempFile = File.createTempFile("sha_test", ".bin")
        try {
            tempFile.writeText("hello", Charsets.UTF_8)
            assertEquals(expectedHash, AppUpdateManager.computeSha256Hex(tempFile))
        } finally {
            tempFile.delete()
        }

        assertEquals("14:00", LiveUpdatesManager.buildShortChipText(45, "14:00"))
        assertEquals("75%", LiveUpdatesManager.buildShortChipText(75, "とても長いタイトル"))
        assertEquals("100%", LiveUpdatesManager.buildShortChipText(140, ""))
    }

    @Test
    fun shizukuPowerSuiteParsersAndKeepAndroidOpenCampaignWorkCorrectly() {
        val diag = ShizukuManager.parseDiagnosticsPayload(
            raw = "OK:uid=2000|selinux=Enforcing|battery_whitelisted=true|installer=com.android.shell|dex_status=speed-profile|standby_bucket=10 (active)",
            grantedCount = 6,
            totalCount = 6,
            localBatteryWhitelist = false
        )
        assertNotNull(diag)
        assertEquals(2000, diag!!.serviceUid)
        assertEquals("Enforcing", diag.selinuxMode)
        assertTrue(diag.batteryWhitelisted)
        assertEquals("com.android.shell", diag.installerPackage)
        assertEquals("speed-profile", diag.dexCompileStatus)
        assertEquals("10 (active)", diag.standbyBucket)
        assertEquals(6, diag.grantedPermissionsCount)

        val formattedReport = ShizukuManager.formatDiagnosticsReport(diag, "6.0.0")
        assertTrue(formattedReport.contains("Family Travel Planner v6.0.0"))
        assertTrue(formattedReport.contains("UID: 2000"))
        assertTrue(formattedReport.contains("Standby Bucket: 10 (active)"))
        assertTrue(formattedReport.contains("DEX Status: speed-profile"))

        assertTrue(
            ShizukuManager.translateInstallFailure("Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE]", AppLanguage.JA)
                .contains("署名")
        )
        assertTrue(
            ShizukuManager.translateInstallFailure("Failure [INSTALL_FAILED_VERSION_DOWNGRADE]", AppLanguage.JA)
                .contains("ダウングレード")
        )
        assertTrue(
            ShizukuManager.translateInstallFailure("Failure [INSTALL_FAILED_INSUFFICIENT_STORAGE]", AppLanguage.JA)
                .contains("空き容量")
        )

        assertEquals("14.8 MB", AppUpdateManager.formatApkSizeLabel((14.8 * 1024 * 1024).toLong(), AppLanguage.JA))
        assertEquals("512 KB", AppUpdateManager.formatApkSizeLabel(512L * 1024L, AppLanguage.JA))
        assertEquals("サイズ不明", AppUpdateManager.formatApkSizeLabel(0L, AppLanguage.JA))

        assertEquals("https://keepandroidopen.org", KeepAndroidOpenCampaign.OFFICIAL_URL)
        val shareJa = KeepAndroidOpenCampaign.buildShareMessage(AppLanguage.JA)
        val shareEn = KeepAndroidOpenCampaign.buildShareMessage(AppLanguage.EN)
        assertTrue(shareJa.contains("https://keepandroidopen.org"))
        assertTrue(shareJa.contains("#KeepAndroidOpen"))
        assertFalse(containsUnicodeEmoji(shareJa))
        assertTrue(shareEn.contains("https://keepandroidopen.org"))
        assertTrue(shareEn.contains("#KeepAndroidOpen"))
        assertFalse(containsUnicodeEmoji(shareEn))
    }

    @Test
    fun globalLocalizationSupportsAllLanguagesAndSystemLocaleResolution() {
        assertEquals(10, AppLanguage.entries.size)
        val explicitLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(9, explicitLanguages.size)

        explicitLanguages.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            assertEquals(lang, strings.language)
            assertTrue("appTitle blank for $lang", strings.appTitle.isNotBlank())
            assertTrue("startTrip blank for $lang", strings.startTrip.isNotBlank())
            assertTrue("aiTitle blank for $lang", strings.aiTitle.isNotBlank())
            assertTrue("shizukuCheckUpdatesBtn blank for $lang", strings.shizukuCheckUpdatesBtn.isNotBlank())
            assertTrue("kaoShareBtn blank for $lang", strings.kaoShareBtn.isNotBlank())
        }

        assertEquals(AppLanguage.JA, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.JAPAN.toLanguageTag()))
        assertEquals(AppLanguage.EN, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.US.toLanguageTag()))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.SIMPLIFIED_CHINESE.toLanguageTag()))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.TRADITIONAL_CHINESE.toLanguageTag()))
        assertEquals(AppLanguage.KO, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.KOREA.toLanguageTag()))
        assertEquals(AppLanguage.ES, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale("es", "ES").toLanguageTag()))
        assertEquals(AppLanguage.FR, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.FRANCE.toLanguageTag()))
        assertEquals(AppLanguage.DE, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale.GERMANY.toLanguageTag()))
        assertEquals(AppLanguage.PT, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale("pt", "BR").toLanguageTag()))
        assertEquals(AppLanguage.EN, AppLanguage.resolveEffectiveByTag(AppLanguage.SYSTEM, Locale("ar", "EG").toLanguageTag()))
    }

    @Test
    fun geminiServiceParsesAllDbActionProposalsIncludingExpenseAndLocalizesSystemInstructions() {
        val rawReply = """
            Here is a rainy-day indoor plan and an estimated ticket expense.
            <db_actions>
            [
              {"type":"ADD_TIMELINE","day":2,"time":"10:30","title":"Churaumi Aquarium","note":"Indoor whale shark viewing"},
              {"type":"ADD_CHECKLIST","title":"Foldable umbrella"},
              {"type":"ADD_EXPENSE","title":"Aquarium family tickets","amount":4500,"note":"2 adults + 1 child"},
              {"type":"SAVE_MEMORY","category":"PREFERENCE","title":"Sea life","note":"Kids love dolphins"}
            ]
            </db_actions>
        """.trimIndent()

        val parsed = GeminiService.parseGeminiReply(rawReply)
        assertFalse(parsed.displayText.contains("<db_actions>"))
        assertEquals(4, parsed.proposals.size)
        assertEquals("ADD_TIMELINE", parsed.proposals[0].type)
        assertEquals(2, parsed.proposals[0].day)
        assertEquals("10:30", parsed.proposals[0].time)
        assertEquals("ADD_CHECKLIST", parsed.proposals[1].type)
        assertEquals("ADD_EXPENSE", parsed.proposals[2].type)
        assertEquals(4500L, parsed.proposals[2].amount)
        assertEquals("SAVE_MEMORY", parsed.proposals[3].type)

        val partial = GeminiService.stripPartialDbActionsBlock("Thinking...\n<db_actions>[{\"type\":\"ADD_")
        assertEquals("Thinking...", partial)

        val memories = listOf(AiAgentMemory(id = 1, category = "FOOD", memoryKey = "Allergy", memoryValue = "No peanuts"))
        val enInstr = GeminiService.buildTravelAgentSystemInstruction("Planner", "Okinawa", memories, "en")
        val jaInstr = GeminiService.buildTravelAgentSystemInstruction("Planner", "沖縄", memories, "ja")
        val frInstr = GeminiService.buildTravelAgentSystemInstruction("Planner", "Paris", memories, "fr")
        val koInstr = GeminiService.buildTravelAgentSystemInstruction("Planner", "Seoul", memories, "ko")
        assertTrue(enInstr.contains("Respond concisely and warmly in English"))
        assertTrue(jaInstr.contains("日本語"))
        assertTrue(frInstr.contains("French"))
        assertTrue(koInstr.contains("Korean"))
        assertTrue(enInstr.contains("No peanuts"))
        assertTrue(enInstr.contains("ADD_EXPENSE"))
    }

    @Test
    fun allNineLanguagesLocalizeWebHtmlPrintBookletCatalogsSearchAndAnalyticsWithoutJapaneseLeaks() {
        val kanaRegex = Regex("[ぁ-んァ-ヶ]")
        val explicitLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(9, explicitLanguages.size)

        val neutralPlan = TravelPlan(
            id = 42,
            title = "Kyoto Family Trip",
            destinations = "Kyoto",
            year = "2026",
            days = "2D1N",
            transport = "Rail",
            accommodation = "Kyoto Inn",
            reservationStatus = "予約済み",
            memo = "Bring umbrella",
            startDateString = "2026-08-15",
            homeLocation = "Tokyo"
        )
        val neutralMembers = listOf(Member(code = "m1", name = "Alex", role = "パパ", avatar = "avatar_fox"))
        val neutralTimeline = listOf(
            TimelineItem(id = 1, travelId = 42, day = 1, time = "10:00", activity = "Arrival", note = "Central gate"),
            TimelineItem(id = 2, travelId = 42, day = 1, time = "10:00", activity = "Ticket pickup", note = "Counter")
        )
        val neutralChecklist = listOf(ChecklistItem(id = 1, travelId = 42, name = "Jacket", isChecked = true))
        val neutralBudget = TravelBudget(travelId = 42, transportCost = 10000L, accommodationCost = 25000L, foodCost = 8000L)
        val snapshot = ShioriTripSnapshot(
            plan = neutralPlan,
            timeline = neutralTimeline,
            checklist = neutralChecklist,
            foodPlans = listOf(FoodPlan(id = 1, travelId = 42, day = 1, mealType = "昼食", restaurantName = "Noodle House")),
            wishPlaces = listOf(WishPlace(id = 1, travelId = 42, category = "観光", name = "Central Park", note = "Shaded")),
            members = neutralMembers,
            budget = neutralBudget,
            expenses = listOf(ExpenseRecord(id = 1, travelId = 42, title = "Tickets", amount = 5000L, paidByMember = "Alex")),
            settlement = TravelRepository.calculateSettlement(
                listOf(ExpenseRecord(id = 1, travelId = 42, title = "Tickets", amount = 5000L, paidByMember = "Alex")),
                neutralMembers
            )
        )

        val seenPrintTitles = mutableSetOf<String>()
        val seenWebTabs = mutableSetOf<String>()

        explicitLanguages.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            val web = ShioriWebI18n.forLanguage(lang)
            seenWebTabs.add(web.heroScoreTitle)

            val jsI18nRaw = ShioriWebJsI18n.buildJsI18nJson(lang, strings, web)
            assertTrue("JS i18n missing langTag for $lang", jsI18nRaw.contains("\"langTag\":"))
            assertTrue("JS i18n missing quizData for $lang", jsI18nRaw.contains("\"quizData\":"))
            assertTrue("JS i18n missing cmds for $lang", jsI18nRaw.contains("\"cmds\":"))
            assertFalse("JS i18n contains Unicode emoji for $lang", containsUnicodeEmoji(jsI18nRaw))

            val bookletHtml = ShioriPrintBookletEngine.generateHtml(
                snapshot = snapshot,
                options = ShioriPrintOptions(
                    template = ShioriBookletTemplate.MAGAZINE_A4,
                    paperSize = ShioriPaperSize.A4_PORTRAIT
                ),
                language = lang
            )
            assertTrue("Booklet missing DOCTYPE for $lang", bookletHtml.contains("<!DOCTYPE html>"))
            assertFalse("Booklet contains Unicode emoji for $lang", containsUnicodeEmoji(bookletHtml))
            seenPrintTitles.add(strings.extra.printTocTimeline)

            val webHtml = ShioriHtmlGenerator.generate(
                plan = neutralPlan,
                timeline = neutralTimeline,
                checklist = neutralChecklist,
                members = neutralMembers,
                templateId = 0,
                customColor = "#4F46E5",
                customTitle = "Travel Booklet",
                stickersList = listOf("travel_train"),
                sectionOrderList = listOf("timeline", "checklist", "food"),
                webServerDataRevision = 1,
                budget = neutralBudget,
                prefsState = AppPreferencesState(appLanguageCode = lang.code),
                languageOverride = lang
            )
            assertFalse("Web HTML contains Unicode emoji for $lang", containsUnicodeEmoji(webHtml))

            val blueprints = CatalogTranslationsB.localizedTripBlueprints(lang)
            val cars = CatalogTranslationsB.localizedShinkansenCars(lang)
            val attractions = CatalogTranslationsC.localizedAttractions(lang)
            val gourmets = CatalogTranslationsC.localizedRegionalGourmets(lang)
            val triage = CatalogTranslationsC.localizedTriageGuides(lang)
            val bingo = CatalogTranslationsC.localizedBingoItems(TravelCatalogs.cleanBingoItems, lang)
            val extensions = CatalogTranslationsC.localizedExtensionModules(lang)
            assertEquals(TravelCatalogs.tripBlueprints.size, blueprints.size)
            assertEquals(TravelCatalogs.shinkansenCars.size, cars.size)
            assertEquals(TravelCatalogs.attractions.size, attractions.size)
            assertEquals(TravelCatalogs.regionalGourmets.size, gourmets.size)
            assertEquals(TravelCatalogs.triageGuides.size, triage.size)
            assertEquals(TravelCatalogs.cleanBingoItems.size, bingo.size)
            assertEquals(TravelCatalogs.extensionModules.size, extensions.size)

            val searchHits = GlobalSearchEngine.search(
                query = "",
                plans = listOf(neutralPlan),
                timeline = neutralTimeline,
                checklist = neutralChecklist,
                foodPlans = snapshot.foodPlans,
                wishPlaces = snapshot.wishPlaces,
                members = neutralMembers,
                stickyNotes = emptyList(),
                expenses = snapshot.expenses,
                savedShioris = emptyList(),
                language = lang
            )
            assertEquals(8, searchHits.size)

            val analytics = TripAnalyticsEngine.analyze(
                activePlan = neutralPlan,
                timeline = neutralTimeline,
                checklist = neutralChecklist,
                foodPlans = snapshot.foodPlans,
                budget = neutralBudget,
                expenses = snapshot.expenses,
                members = neutralMembers,
                savedShioriCount = 0,
                language = lang
            )
            assertTrue("Expected localized alerts for $lang", analytics.alerts.isNotEmpty())

            if (lang != AppLanguage.JA) {
                assertFalse("Japanese kana leaked in JS i18n for $lang", kanaRegex.containsMatchIn(jsI18nRaw))
                assertFalse("Japanese kana leaked in booklet HTML for $lang", kanaRegex.containsMatchIn(bookletHtml))
                val visibleWebText = webHtml
                    .replace(Regex("<script[\\s\\S]*?</script>"), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>"), " ")
                    .replace(Regex("<[^>]+>"), " ")
                val webLeak = kanaRegex.find(visibleWebText)
                val leakContext = webLeak?.let {
                    val start = maxOf(0, it.range.first - 40)
                    val end = minOf(visibleWebText.length, it.range.last + 41)
                    visibleWebText.substring(start, end)
                }
                assertEquals("Japanese kana leaked in visible Web SPA text for $lang: [$leakContext]", null, webLeak)
                assertFalse(
                    "Japanese kana leaked in localized blueprint title/desc for $lang",
                    blueprints.any { kanaRegex.containsMatchIn(it.title) || kanaRegex.containsMatchIn(it.description) }
                )
                assertFalse(
                    "Japanese kana leaked in localized car notes for $lang",
                    cars.any { kanaRegex.containsMatchIn(it.highlightNote) || kanaRegex.containsMatchIn(it.carType) }
                )
                assertFalse(
                    "Japanese kana leaked in localized attraction tips for $lang",
                    attractions.any { kanaRegex.containsMatchIn(it.name) || kanaRegex.containsMatchIn(it.tip) }
                )
                assertFalse(
                    "Japanese kana leaked in localized triage guides for $lang",
                    triage.any { kanaRegex.containsMatchIn(it.symptomTitle) || kanaRegex.containsMatchIn(it.urgencyLevel) }
                )
                assertFalse(
                    "Japanese kana leaked in search hits for $lang",
                    searchHits.any { kanaRegex.containsMatchIn(it.title) || kanaRegex.containsMatchIn(it.subtitle) }
                )
                assertFalse(
                    "Japanese kana leaked in analytics alerts for $lang",
                    analytics.alerts.any { kanaRegex.containsMatchIn(it.title) || kanaRegex.containsMatchIn(it.detail) }
                )
                assertFalse(
                    "Japanese kana leaked in Shizuku failure translation for $lang",
                    kanaRegex.containsMatchIn(ShizukuManager.translateInstallFailure("INSTALL_FAILED_UPDATE_INCOMPATIBLE", lang))
                )
            }
        }

        assertTrue("Expected distinct booklet labels across languages", seenPrintTitles.size >= 7)
        assertTrue("Expected distinct web tab labels across languages", seenWebTabs.size >= 7)
    }

    @Test
    fun v61MultilingualSplitSettlementAndTranslationsWorkAcrossAllNineLanguages() {
        val members = listOf(
            Member(code = "m1", name = "Alice", role = "Parent"),
            Member(code = "m2", name = "Bob", role = "Parent"),
            Member(code = "m3", name = "Charlie", role = "Child")
        )
        val expenses = listOf(
            ExpenseRecord(id = 1, travelId = 1, title = "Hotel", amount = 9000L, paidByMember = "Alice", splitForMembers = "All"),
            ExpenseRecord(id = 2, travelId = 1, title = "Dinner", amount = 3000L, paidByMember = "Bob", splitForMembers = "Everyone"),
            ExpenseRecord(id = 3, travelId = 1, title = "Tickets", amount = 3000L, paidByMember = "Alice", splitForMembers = "Todos")
        )
        val settlement = TravelRepository.calculateSettlement(expenses, members)
        assertEquals(15000L, settlement.totalExpense)
        assertEquals(12000L, settlement.memberPaidMap["Alice"])
        assertEquals(3000L, settlement.memberPaidMap["Bob"])
        assertEquals(0L, settlement.memberPaidMap["Charlie"])
        assertEquals(7000L, settlement.memberBalanceMap["Alice"])
        assertEquals(-2000L, settlement.memberBalanceMap["Bob"])
        assertEquals(-5000L, settlement.memberBalanceMap["Charlie"])
        assertEquals(7000L, settlement.payments.sumOf { it.amount })

        val kanaRegex = Regex("[ぁ-んァ-ヶ]")
        val explicitLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(9, explicitLanguages.size)
        explicitLanguages.forEach { lang ->
            val samples = listOf(
                V61Translations.shizukuFullTuneUpBtn(lang),
                V61Translations.shizukuTuneUpNeeded(lang),
                V61Translations.shizukuTuneUpSummaryFmt(lang),
                V61Translations.apkInsufficientStorageFmt(lang),
                V61Translations.progressStripTitle(lang),
                V61Translations.progressStripPackingFmt(lang),
                V61Translations.progressStripAiFixBtn(lang),
                V61Translations.aiQuickFixPrompt(lang, "Kyoto", 80, "Alert"),
                V61Translations.aiErrorBubbleFmt(lang),
                V61Translations.windowsCompanionBadge(lang),
                V61Translations.obtainiumManagedTitle(lang),
                V61Translations.obtainiumManagedBody(lang),
                V61Translations.obtainiumOpenBtn(lang),
                V61Translations.obtainiumOverrideCheckBtn(lang),
                V61Translations.noObtainiumAutoCheckBadge(lang),
                V61Translations.downloadApkBrowserBtn(lang),
                V61Translations.homeUpdateAvailableFmt(lang),
                V61Translations.homeUpdateActionHint(lang),
                V61Translations.onboardingWorkspaceStepTitle(lang),
                V61Translations.onboardingRestoreTitle(lang),
                V61Translations.onboardingRestoreHint(lang),
                V61Translations.onboardingOledBlackLabel(lang),
                V61Translations.onboardingAutoUpdateTitle(lang),
                V61Translations.onboardingFirstTripTitle(lang),
                V61Translations.onboardingFirstTripNameLabel(lang),
                V61Translations.onboardingFirstTripDestLabel(lang),
                V61Translations.onboardingSummaryTitle(lang),
                V61Translations.onboardingSummaryReadyDesc(lang),
                V61Translations.onboardingShareCodeInvalid(lang)
            )
            samples.forEach { text ->
                assertTrue("V61 translation blank for $lang", text.isNotBlank())
                if (lang != AppLanguage.JA) {
                    assertFalse("Japanese kana leaked in V61Translations for $lang: $text", kanaRegex.containsMatchIn(text))
                }
            }
        }

        // Obtainium conflict guard & auto-update policy without Shizuku requirement
        assertEquals(
            AutoUpdateDecision.SKIP_MANAGED_BY_OBTAINIUM,
            AppUpdateManager.evaluateAutoUpdatePolicy(obtainiumInstalled = true, autoCheckPref = true, forceManual = false)
        )
        assertEquals(
            AutoUpdateDecision.RUN_AUTO_CHECK,
            AppUpdateManager.evaluateAutoUpdatePolicy(obtainiumInstalled = true, autoCheckPref = false, forceManual = true)
        )
        assertEquals(
            AutoUpdateDecision.RUN_AUTO_CHECK,
            AppUpdateManager.evaluateAutoUpdatePolicy(obtainiumInstalled = false, autoCheckPref = true, forceManual = false)
        )
        assertEquals(
            AutoUpdateDecision.SKIP_PREF_DISABLED,
            AppUpdateManager.evaluateAutoUpdatePolicy(obtainiumInstalled = false, autoCheckPref = false, forceManual = false)
        )
        assertEquals(
            AutoUpdateDecision.RUN_AUTO_CHECK,
            AppUpdateManager.evaluateAutoUpdatePolicy(obtainiumInstalled = false, autoCheckPref = false, forceManual = true)
        )

        assertEquals("朝食", V61Translations.normalizeFoodMealType("Breakfast"))
        assertEquals("夕食", V61Translations.normalizeFoodMealType("Dîner"))
        assertEquals("おやつ", V61Translations.normalizeFoodMealType("Snack"))
        assertEquals("昼食", V61Translations.normalizeFoodMealType("Lunch"))

        assertEquals("グルメ", V61Translations.normalizeWishCategory("Gourmet Food"))
        assertEquals("温泉", V61Translations.normalizeWishCategory("Hot Spring Spa"))
        assertEquals("体験", V61Translations.normalizeWishCategory("Activity"))
        assertEquals("観光", V61Translations.normalizeWishCategory("Sightseeing"))

        assertEquals("飲食", V61Translations.normalizeExpenseCategory("Dining"))
        assertEquals("交通", V61Translations.normalizeExpenseCategory("Transport"))
        assertEquals("宿泊", V61Translations.normalizeExpenseCategory("Hotel Lodging"))
        assertEquals("お土産", V61Translations.normalizeExpenseCategory("Souvenir Gift"))
    }

    @Test
    fun allFormatStringsAndGlobalSearchWorkWithoutFormatExceptionsAcrossAllLanguages() {
        val specRegex = Regex("""%(?:([1-9]\d*)\$)?[-#+ 0,(]*(?:\d+)?(?:\.\d+)?([bBhHsScCdoxXeEfgGaA])""")
        fun sampleArgFor(conv: String): Any = when (conv) {
            "d", "o", "x", "X" -> 42
            "f", "e", "E", "g", "G", "a", "A" -> 3.14f
            "b", "B" -> true
            "c", "C" -> 'A'
            else -> "sample"
        }

        fun assertValidFormat(owner: String, pattern: String) {
            val cleaned = pattern.replace("%%", "").replace("%n", "")
            val matches = specRegex.findAll(cleaned).toList()
            if (matches.isEmpty()) return
            var seqIdx = 0
            val argTypes = mutableMapOf<Int, Any>()
            matches.forEach { m ->
                val explicitPos = m.groupValues[1].toIntOrNull()
                val pos = if (explicitPos != null) explicitPos - 1 else seqIdx++
                argTypes[pos] = sampleArgFor(m.groupValues[2])
            }
            val count = (argTypes.keys.maxOrNull() ?: -1) + 1
            val args = Array<Any>(count) { i -> argTypes[i] ?: "sample" }
            val formatted = pattern.format(*args)
            assertTrue("Formatted output blank for $owner", formatted.isNotBlank())
        }

        val plan = TravelPlan(
            id = 9, title = "Kyoto Tickets Tour", destinations = "Kyoto",
            year = "2026", days = "2D1N", transport = "Rail",
            accommodation = "Kyoto Ryokan", reservationStatus = "予約済み",
            memo = "Tickets", startDateString = "2026-08-15", homeLocation = "Tokyo"
        )
        val timeline = listOf(TimelineItem(id = 1, travelId = 9, day = 1, time = "09:30", activity = "Tickets Gate"))
        val checklist = listOf(ChecklistItem(id = 1, travelId = 9, name = "Tickets Pouch"))
        val food = listOf(FoodPlan(id = 1, travelId = 9, day = 1, mealType = "昼食", restaurantName = "Tickets Cafe"))
        val wishes = listOf(WishPlace(id = 1, travelId = 9, name = "Tickets Museum"))
        val members = listOf(Member(code = "m1", name = "Alex", role = "パパ"))
        val stickies = listOf(StickyNote(id = 1, travelId = 9, author = "Alex", content = "Tickets Note", colorHex = "#FEF08A"))
        val expenses = listOf(ExpenseRecord(id = 1, travelId = 9, title = "Tickets Shinkansen", amount = 12500L, paidByMember = "Alex"))
        val shioris = listOf(SavedShioriEdition(id = "s9", planId = 9, title = "Tickets Booklet", mode = "AI_CODED", htmlContent = "<html/>"))

        AppLanguage.entries.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            val containers: List<Any> = listOf(
                strings, strings.uiKit, strings.home, strings.itinerary, strings.care,
                strings.food, strings.wallet, strings.collab, strings.modals,
                strings.toolsGames, strings.services, strings.extra
            )
            containers.forEach { obj ->
                obj.javaClass.declaredFields.forEach { field ->
                    field.isAccessible = true
                    val value = field.get(obj)
                    if (value is String && (field.name.endsWith("Fmt") || field.name.endsWith("Template"))) {
                        assertValidFormat("${lang.name}.${obj.javaClass.simpleName}.${field.name}", value)
                    }
                }
            }

            listOf(
                V61Translations.shizukuTuneUpSummaryFmt(lang),
                V61Translations.apkInsufficientStorageFmt(lang),
                V61Translations.progressStripPackingFmt(lang),
                V61Translations.aiErrorBubbleFmt(lang),
                V61Translations.homeUpdateAvailableFmt(lang)
            ).forEachIndexed { idx, fmt ->
                assertValidFormat("${lang.name}.V61[$idx]", fmt)
            }

            // Verify GlobalSearchEngine does not crash on expense paidByFmt or any entity across all 10 languages
            val hits = GlobalSearchEngine.search(
                query = "Tickets",
                plans = listOf(plan),
                timeline = timeline,
                checklist = checklist,
                foodPlans = food,
                wishPlaces = wishes,
                members = members,
                stickyNotes = stickies,
                expenses = expenses,
                savedShioris = shioris,
                language = lang
            )
            assertTrue("Expected expense hit for $lang", hits.any { it.id == "exp_1" })
        }
    }

    @Test
    fun v70TranslationsAnalyticsRouteLegsMergeAndAiParsersWork() {
        AppLanguage.entries.forEach { lang ->
            val v70 = V70Translations.forLanguage(lang)
            assertTrue(v70.nowNextTitle.isNotBlank())
            assertTrue(v70.conflictMergeBothBtn.isNotBlank())
            CheckInStateCode.entries.forEach { code ->
                assertTrue(V70Translations.checkInLabel(code, lang).isNotBlank())
            }
        }

        val items = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "Tokyo Station", latitude = 35.6812, longitude = 139.7671, sortOrder = 1),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "10:30", activity = "Asakusa", latitude = 35.7148, longitude = 139.7967, sortOrder = 2),
            TimelineItem(id = 3, travelId = 1, day = 1, time = "13:00", activity = "Ueno Park", sortOrder = 3)
        )
        val reordered = TripAnalyticsEngine.reorderTimelineItems(items, itemId = 3, toDay = 1, targetIndexInDay = 0)
        assertEquals(listOf(3, 1, 2), reordered.map { it.id })
        assertEquals(listOf(1, 2, 3), reordered.map { it.sortOrder })
        assertEquals(listOf(1, 2, 3), reordered.map { it.sortOrder })

        val (shifted, count) = TripAnalyticsEngine.shiftTimelineItems(items, day = 1, fromTimeMinutes = 10 * 60, shiftMinutes = 30)
        assertEquals(2, count)
        assertEquals("11:00", shifted.find { it.id == 2 }?.time)
        assertEquals("09:00", shifted.find { it.id == 1 }?.time)

        val (nowStop, nextStop) = TripAnalyticsEngine.resolveNowAndNext(items, currentDay = 1, nowMinutes = 9 * 60 + 30)
        assertEquals(1, nowStop?.id)
        assertEquals(2, nextStop?.id)

        val legs = TravelGeoMath.computeTimelineRouteLegs(items, dayFilter = 1)
        assertEquals(1, legs.size)
        assertTrue(legs.first().distanceKm > 3.0)

        val icsParsed = TripAnalyticsEngine.parseIcsEventsToTimeline(
            "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nDTSTART:20260901T084500\r\nSUMMARY:Breakfast Buffet\r\nLOCATION:Hotel\r\nEND:VEVENT\r\nEND:VCALENDAR",
            travelId = 5
        )
        assertEquals(1, icsParsed.size)
        assertEquals("08:45", icsParsed.first().time)
        assertEquals("Breakfast Buffet", icsParsed.first().activity)

        val planA = TravelPlan(id = 1, title = "Izu", destinations = "Atami", year = "2026", days = "2D", transport = "Rail", accommodation = "Ryokan", reservationStatus = "Booked", memo = "Hot spring")
        val bundleLocal = TripSnapshotBundle(
            plan = planA,
            timeline = listOf(TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "Depart")),
            checklist = listOf(ChecklistItem(id = 1, travelId = 1, name = "Towel")),
            expenses = listOf(ExpenseRecord(id = 1, travelId = 1, title = "Ticket", amount = 5000L, paidByMember = "Dad"))
        )
        val bundleRemote = TripSnapshotBundle(
            plan = planA.copy(memo = "Bring swimsuits"),
            timeline = listOf(
                TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "Depart"),
                TimelineItem(id = 2, travelId = 1, day = 1, time = "12:00", activity = "Seafood Lunch")
            ),
            checklist = listOf(ChecklistItem(id = 2, travelId = 1, name = "Swimsuit")),
            expenses = listOf(ExpenseRecord(id = 2, travelId = 1, title = "Lunch", amount = 3200L, paidByMember = "Mom"))
        )
        val diff = SyncConflictMergeEngine.computeDiffUi(bundleLocal, bundleRemote)
        assertEquals(1, diff.localTimelineCount)
        assertEquals(2, diff.remoteTimelineCount)
        val merged = SyncConflictMergeEngine.mergeNonDuplicates(bundleLocal, bundleRemote)
        assertEquals(2, merged.timeline.size)
        assertEquals(2, merged.checklist.size)
        assertEquals(2, merged.expenses.size)

        val (summary, aiItems) = GeminiService.parseStructuredItineraryJson(
            """{"summary":"Izu Trip","items":[{"type":"ADD_TIMELINE","day":1,"time":"14:00","title":"Atami Beach"}]}"""
        )
        assertEquals("Izu Trip", summary)
        assertEquals(1, aiItems.size)

        val (ocrSummary, ocrProp) = GeminiService.parseReceiptOcrJson(
            """{"merchant":"Bakery","totalAmount":980,"category":"Food","summary":"Bread"}"""
        )
        assertEquals("Bread", ocrSummary)
        assertEquals(980L, ocrProp.amount)
    }
}
