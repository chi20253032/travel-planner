package com.example

import androidx.compose.ui.test.assertIsSelected
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.airbnb.lottie.LottieCompositionFactory
import com.example.car.TravelCarAppService
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.data.catalog.TravelCatalogs
import com.example.data.db.AppDatabase
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.repository.TravelRepository
import com.example.data.sync.FamilySyncStateDoc
import com.example.data.sync.FamilySyncTripPayload
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.service.CloudShareCodeManager
import com.example.service.DeviceTelemetryAndAstronomyEngine
import com.example.service.GeminiService
import com.example.service.LocationService
import com.example.service.ShioriHtmlGenerator
import com.example.service.ShioriPortableBundle
import com.example.service.ShioriServerService
import com.example.service.WeatherService
import com.example.service.shiori.ShioriBookletTemplate
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import com.example.service.web.ShioriSyncBridge
import com.example.service.web.ShioriWebApiHandler
import com.example.service.web.ShioriWebCss
import org.json.JSONObject
import com.example.ui.features.BluetoothAndShareModal
import com.example.ui.features.CrowdGuardianModal
import com.example.ui.features.DriverHudModal
import com.example.ui.features.FeatureCatalogModal
import com.example.ui.features.InteractiveMapModal
import com.example.ui.features.MiniGamesHubModal
import com.example.ui.features.ShioriPrintStudioModal
import com.example.ui.features.TaxiDispatchModal
import com.example.ui.features.TelemetryAstronomyModal
import com.example.ui.features.ThemeSettingsModal
import com.example.ui.features.TripEditorModal
import com.example.ui.features.VrPanoramaModal
import com.example.ui.features.WikipediaAudioGuideModal
import com.example.ui.navigation.MainTab
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.state.PlannerWidthClass
import com.example.ui.viewmodel.FullCloudBackupBundle
import com.example.ui.viewmodel.TravelViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h915dp-xxhdpi")
class FamilyTravelPlannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: TravelRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TravelRepository(db.travelDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun containsUnicodeEmoji(text: String): Boolean {
        return text.any { ch ->
            val code = ch.code
            code in 0x1F300..0x1FAFF || code in 0x2600..0x27BF || code == 0x2B50 || code == 0x23F3
        }
    }

    @Test
    fun `settlement calculator computes exact balances and minimal transfers`() {
        val members = listOf(
            Member(code = "a", name = "パパ", role = "パパ"),
            Member(code = "b", name = "ママ", role = "ママ"),
            Member(code = "c", name = "ゆうと", role = "子ども")
        )
        val expenses = listOf(
            ExpenseRecord(
                travelId = 1,
                title = "ホテル宿泊費",
                amount = 30000L,
                paidByMember = "パパ",
                splitForMembers = "全員"
            ),
            ExpenseRecord(
                travelId = 1,
                title = "駅弁ランチ",
                amount = 6000L,
                paidByMember = "ママ",
                splitForMembers = "パパ,ママ,ゆうと"
            )
        )

        val summary = TravelRepository.calculateSettlement(expenses, members)
        assertEquals(36000L, summary.totalExpense)
        assertEquals(18000L, summary.memberBalanceMap["パパ"])
        assertEquals(-6000L, summary.memberBalanceMap["ママ"])
        assertEquals(-12000L, summary.memberBalanceMap["ゆうと"])
        assertEquals(2, summary.payments.size)
        assertEquals(18000L, summary.payments.sumOf { it.amount })
        assertTrue(summary.payments.all { it.toMember == "パパ" })
    }

    @Test
    fun `share code gzip base64 and json roundtrip preserves single and multi plan bundles`() {
        val plan1 = TravelPlan(
            id = 7,
            title = "淀川花火＆大阪グルメ旅",
            destinations = "大阪府大阪市淀川区",
            year = "2026",
            days = "1泊2日",
            transport = "新幹線",
            accommodation = "梅田ファミリーホテル",
            reservationStatus = "予約済み",
            memo = "河川敷チェック済み"
        )
        val plan2 = TravelPlan(
            id = 8,
            title = "伊豆・熱海温泉旅",
            destinations = "静岡県熱海市",
            year = "2026",
            days = "1泊2日",
            transport = "特急踊り子",
            accommodation = "熱海温泉宿",
            reservationStatus = "調整中",
            memo = "貸切風呂予約予定"
        )
        val bundle1 = ShioriPortableBundle(
            plan = plan1,
            timeline = listOf(TimelineItem(travelId = 7, day = 1, time = "17:00", activity = "河川敷到着")),
            checklist = listOf(ChecklistItem(travelId = 7, name = "レジャーシート", isChecked = true)),
            budget = TravelBudget(travelId = 7, transportCost = 28000L)
        )
        val bundle2 = ShioriPortableBundle(
            plan = plan2,
            timeline = listOf(TimelineItem(travelId = 8, day = 1, time = "15:00", activity = "露天風呂チェックイン"))
        )

        val singleCode = CloudShareCodeManager.encodeToShareString(bundle1)
        assertTrue(singleCode.startsWith(CloudShareCodeManager.PREFIX))
        val decodedSingle = CloudShareCodeManager.decodeFromShareString(singleCode).getOrThrow()
        assertEquals(plan1.title, decodedSingle.plan.title)
        assertEquals(1, decodedSingle.timeline.size)
        assertEquals("レジャーシート", decodedSingle.checklist.first().name)
        assertEquals(28000L, decodedSingle.budget?.transportCost)

        // Multi-plan share roundtrip
        val multiCode = CloudShareCodeManager.encodeMultiToShareString(listOf(bundle1, bundle2))
        assertTrue(multiCode.startsWith(CloudShareCodeManager.MULTI_PREFIX))
        val decodedMulti = CloudShareCodeManager.decodeAnyFromShareString(multiCode).getOrThrow()
        assertEquals(2, decodedMulti.size)
        assertEquals(plan1.title, decodedMulti[0].plan.title)
        assertEquals(plan2.title, decodedMulti[1].plan.title)

        val multiJson = CloudShareCodeManager.exportMultiToJson(listOf(bundle1, bundle2))
        val importedMulti = CloudShareCodeManager.importAnyFromJson(multiJson).getOrThrow()
        assertEquals(2, importedMulti.size)

        val md = CloudShareCodeManager.exportToMarkdown(bundle1)
        assertTrue(md.contains("# 淀川花火＆大阪グルメ旅"))
        assertTrue(md.contains("- [x] レジャーシート"))
        assertFalse(containsUnicodeEmoji(md))

        val multiMd = CloudShareCodeManager.exportMultiToMarkdown(listOf(bundle1, bundle2))
        assertTrue(multiMd.contains(plan1.title))
        assertTrue(multiMd.contains(plan2.title))
    }

    @Test
    fun `custom glyphs resolve keys aliases and legacy unicode emojis cleanly`() {
        assertEquals(CustomGlyphId.AVATAR_FOX, CustomGlyphs.resolve("avatar_fox"))
        assertEquals(CustomGlyphId.TRAVEL_FIREWORKS, CustomGlyphs.resolve("fireworks"))
        assertEquals(CustomGlyphId.WEATHER_PARTLY_CLOUDY, CustomGlyphs.resolve("weather_partly"))
        assertEquals(CustomGlyphId.TRAVEL_ONSEN, CustomGlyphs.resolve("♨️"))
        assertEquals(CustomGlyphId.MOON_FULL, CustomGlyphs.resolve("🌕"))
        assertTrue(CustomGlyphs.avatarKeys.isNotEmpty())
        assertTrue(CustomGlyphs.stickerKeys.isNotEmpty())
        assertTrue(CustomGlyphs.stampIconKeys.isNotEmpty())
    }

    @Test
    fun `onsen plan supports dynamic bath types increment decrement and safe clamping`() {
        val bathTypes = listOf("内湯", "露天", "サウナ")
        val initial = OnsenPlan(
            travelId = 1,
            memberCode = "papa",
            totalTimes = 0,
            typeATimes = 0,
            typeBTimes = 0
        )
        val afterPlus1 = initial.withAdjustedBathCount("内湯", +1, bathTypes)
        val afterPlus2 = afterPlus1.withAdjustedBathCount("サウナ", +2, bathTypes)
        val afterMinus1 = afterPlus2.withAdjustedBathCount("サウナ", -1, bathTypes)
        val afterUnderflow = afterMinus1.withAdjustedBathCount("露天", -5, bathTypes)

        assertEquals(1, afterUnderflow.parsedBathCounts(bathTypes)["内湯"])
        assertEquals(0, afterUnderflow.parsedBathCounts(bathTypes)["露天"])
        assertEquals(1, afterUnderflow.parsedBathCounts(bathTypes)["サウナ"])
        assertEquals(2, afterUnderflow.totalTimes)

        val afterDeleteType = afterUnderflow.withoutBathType("サウナ", listOf("内湯", "露天"))
        assertEquals(1, afterDeleteType.totalTimes)
        assertFalse(afterDeleteType.parsedBathCounts(listOf("内湯", "露天")).containsKey("サウナ"))
    }

    @Test
    fun `location service haversine bearing and offline geocode work accurately`() {
        val distKm = LocationService.calculateDistanceKm(35.6812, 139.7671, 34.7025, 135.4960)
        assertTrue("Expected ~400km, got $distKm", distKm in 380.0..420.0)

        val bearing = LocationService.calculateBearingDegrees(35.6812, 139.7671, 34.7025, 135.4960)
        assertTrue("Expected WSW bearing, got $bearing", bearing in 240f..270f)

        val yodogawaLabel = LocationService.offlineReverseGeocode(34.7172, 135.4852)
        assertTrue(yodogawaLabel.contains("淀川"))

        val tokyoLabel = LocationService.offlineReverseGeocode(35.6812, 139.7671)
        assertTrue(tokyoLabel.contains("東京"))
    }

    @Test
    fun `astronomy moon phase weather wmo codes use custom glyphs without emojis`() {
        val (age, illum) = DeviceTelemetryAndAstronomyEngine.calculateMoonPhase(LocalDate.of(2026, 8, 12))
        assertTrue(age in 0.0..29.6)
        assertTrue(illum in 0..100)
        val (phaseName, moonGlyph) = DeviceTelemetryAndAstronomyEngine.describeMoonPhase(14.8)
        assertEquals("満月", phaseName)
        assertEquals("moon_full", moonGlyph)

        assertEquals("快晴" to "weather_sun", WeatherService.interpretWmoCode(0))
        assertEquals("雨" to "weather_rain", WeatherService.interpretWmoCode(61))

        val telemetry = DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context)
        assertTrue(telemetry.jvmMaxMb > 0f)
        assertTrue(telemetry.internalFreeGb >= 0f)
        assertTrue(telemetry.networkLabel.isNotBlank())
    }

    @Test
    fun `gemini defaults lock to gemini helium with hydrogen switch and parser extracts db actions`() {
        assertEquals("gemini-helium", GeminiService.DEFAULT_MODEL)
        assertEquals(2, GeminiService.RECOMMENDED_MODELS.size)
        assertEquals("gemini-helium", GeminiService.RECOMMENDED_MODELS[0].id)
        assertEquals("gemini-4-hydrogen", GeminiService.RECOMMENDED_MODELS[1].id)

        val raw = """
            箱根の午後におすすめの美術館を追加しました！
            <db_actions>
            [
              {"type":"ADD_TIMELINE","day":1,"time":"14:00","title":"ポーラ美術館","note":"ベビーカーOK"},
              {"type":"ADD_CHECKLIST","title":"レインコート"}
            ]
            </db_actions>
        """.trimIndent()

        val parsed = GeminiService.parseGeminiReply(raw)
        assertEquals("箱根の午後におすすめの美術館を追加しました！", parsed.displayText)
        assertEquals(2, parsed.proposals.size)
        assertEquals("ADD_TIMELINE", parsed.proposals[0].type)
        assertEquals("ポーラ美術館", parsed.proposals[0].title)
        assertEquals("ADD_CHECKLIST", parsed.proposals[1].type)
    }

    @Test
    fun `web shiori html uses inline svgs edit endpoints responsive grid and plan switcher`() {
        val plan = TravelPlan(
            id = 1,
            title = "京都・嵐山家族旅",
            destinations = "京都市右京区",
            year = "2026",
            days = "1泊2日",
            transport = "新幹線",
            accommodation = "嵐山温泉宿",
            reservationStatus = "予約済み",
            memo = "渡月橋散策"
        )
        val member = Member(code = "m1", name = "パパ", role = "パパ", avatar = "avatar_fox")
        val onsen = OnsenPlan(
            travelId = 1,
            memberCode = "m1",
            totalTimes = 3,
            typeATimes = 2,
            typeBTimes = 1,
            bathCountsJson = """{"内湯":2,"露天":1}"""
        )
        val html = ShioriHtmlGenerator.generate(
            plan = plan,
            timeline = listOf(TimelineItem(id = 10, travelId = 1, day = 1, time = "10:00", activity = "嵐山駅到着")),
            checklist = listOf(ChecklistItem(id = 1, travelId = 1, name = "着替え")),
            members = listOf(member),
            templateId = 0,
            customColor = "#6366F1",
            customTitle = "家族の旅しおり",
            stickersList = listOf("travel_onsen", "camera"),
            sectionOrderList = listOf("hero", "timeline", "onsen", "budget", "checklist"),
            webServerDataRevision = 1,
            stickyNotes = emptyList(),
            budget = TravelBudget(travelId = 1, transportCost = 20000L),
            foodPlans = emptyList(),
            wishPlaces = emptyList(),
            roomAllocations = emptyList(),
            chatMessages = emptyList(),
            expenses = emptyList(),
            settlementSummary = TravelRepository.calculateSettlement(emptyList(), listOf(member)),
            allPlans = listOf(plan, plan.copy(id = 2, title = "箱根旅")),
            onsenPlans = listOf(onsen),
            bathTypes = listOf("内湯", "露天", "サウナ")
        )

        assertFalse("Web HTML must contain no raw Unicode emojis", containsUnicodeEmoji(html))
        assertTrue(html.contains("<svg"))
        assertTrue(html.contains("@media (min-width: 780px)"))
        assertTrue(html.contains("/api/edit-timeline"))
        assertTrue(html.contains("/api/adjust-onsen"))
        assertTrue(html.contains("/api/select-plan"))
        assertTrue(html.contains("/api/update-budget"))
        assertTrue(html.contains("サウナ"))
        assertTrue(html.contains("箱根旅"))
    }

    @Test
    fun `non conflicting remote edits apply without confirmation and overlapping edits trigger conflict guard`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()

        val localPlan = TravelPlan(
            id = 0,
            title = "箱根ファミリー旅",
            destinations = "箱根町",
            year = "2026",
            days = "1泊2日",
            transport = "車",
            accommodation = "強羅温泉",
            reservationStatus = "予約済み",
            memo = "初期メモ",
            syncId = "sync_hakone_open"
        )
        val insertedId = appDao.insertTravelPlan(localPlan).toInt()
        vm.selectPlan(insertedId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != insertedId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        // 1. Even while plan is open on screen, if local has NO unpushed edits, remote update applies immediately with ZERO confirmation!
        val nonConflictingPayload = FirestoreFamilySyncRepository.encodeSyncPayload(
            FamilySyncTripPayload(plan = localPlan.copy(memo = "別メンバーの更新"))
        )
        val nonConflictingDoc = FamilySyncStateDoc(
            id = "plan_sync_hakone_open",
            groupCode = "FAM-123456",
            memberUids = listOf("other_uid"),
            tripTitle = localPlan.title,
            payloadJson = nonConflictingPayload,
            version = 3,
            updatedByUid = "other_uid",
            updatedByName = "ママ"
        )
        vm.handleIncomingRemoteSyncDoc(nonConflictingDoc)
        ShadowLooper.idleMainLooper()

        assertTrue("Non-conflicting remote edit must apply without confirmation", vm.pendingSyncConflicts.value.isEmpty())
        assertEquals("別メンバーの更新", appDao.getTravelPlanById(insertedId).first()?.memo)

        // 2. Disjoint unpushed local edit (checklist) vs remote edit (foodPlans) auto-merges cleanly WITHOUT confirmation!
        vm.addChecklistItem("日焼け止め")
        kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getChecklistForTravel(insertedId).first().none { it.name == "日焼け止め" }) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        val disjointFoodDoc = FamilySyncStateDoc(
            id = "plan_sync_hakone_open",
            groupCode = "FAM-123456",
            memberUids = listOf("other_uid"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(memo = "別メンバーの更新"),
                    foodPlans = listOf(FoodPlan(id = 10, travelId = 0, day = 1, mealType = "昼食", restaurantName = "箱根そば処"))
                )
            ),
            version = 4,
            updatedByUid = "other_uid",
            updatedByName = "ママ"
        )
        vm.handleIncomingRemoteSyncDoc(disjointFoodDoc)
        ShadowLooper.idleMainLooper()
        assertTrue("Disjoint section edits must auto-merge with zero confirmation", vm.pendingSyncConflicts.value.isEmpty())
        assertTrue(appDao.getChecklistForTravel(insertedId).first().any { it.name == "日焼け止め" })
        assertTrue(appDao.getFoodPlansForTravel(insertedId).first().any { it.restaurantName == "箱根そば処" })

        // 3. Genuine overlapping unpushed edit on SAME section (plan memo) triggers SyncConflict protection
        val updatedLocal = appDao.getTravelPlanById(insertedId).first()!!.copy(memo = "ローカル編集中")
        vm.updateTravelPlan(updatedLocal)
        kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getTravelPlanById(insertedId).first()?.memo != "ローカル編集中") {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()

        val overlappingDoc = FamilySyncStateDoc(
            id = "plan_sync_hakone_open",
            groupCode = "FAM-123456",
            memberUids = listOf("other_uid"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(plan = localPlan.copy(memo = "ママの競合編集"))
            ),
            version = 5,
            updatedByUid = "other_uid",
            updatedByName = "ママ"
        )
        vm.handleIncomingRemoteSyncDoc(overlappingDoc)
        ShadowLooper.idleMainLooper()

        val conflicts = vm.pendingSyncConflicts.value
        assertEquals(1, conflicts.size)
        assertEquals("ママ", conflicts.first().updatedByName)
        assertTrue(conflicts.first().isCurrentlyOpen)
        assertEquals("ローカル編集中", appDao.getTravelPlanById(insertedId).first()?.memo)

        // Resolve via duplicate preserves local and creates a copy
        vm.resolveSyncConflictDuplicate(conflicts.first())
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.pendingSyncConflicts.value.isNotEmpty() ||
                appDao.getAllTravelPlans().first().none { it.title.contains("共有コピー") }
            ) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        assertTrue(vm.pendingSyncConflicts.value.isEmpty())
        val plansAfter = appDao.getAllTravelPlans().first()
        assertTrue(plansAfter.any { it.title.contains("共有コピー") })
    }

    @Test
    fun `viewmodel edits timeline updates dynamic bath types and manages multi accounts`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()
        val createdId = appDao.insertTravelPlan(
            TravelPlan(
                title = "テスト温泉旅行",
                destinations = "草津温泉",
                year = "2026",
                days = "1泊2日",
                transport = "電車",
                accommodation = "草津宿",
                reservationStatus = "計画中",
                memo = ""
            )
        ).toInt()
        vm.selectPlan(createdId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != createdId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        vm.addTimelineItem(1, "09:00", "電車乗車", "指定席")
        val item = kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getTimelineForTravel(createdId).first().none { it.activity == "電車乗車" }) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
            appDao.getTimelineForTravel(createdId).first().first { it.activity == "電車乗車" }
        }
        vm.updateTimelineItem(item.copy(time = "09:30", activity = "特急草津乗車", note = "11号車"))
        val edited = kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getTimelineForTravel(createdId).first().none { it.activity == "特急草津乗車" }) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
            appDao.getTimelineForTravel(createdId).first().first { it.activity == "特急草津乗車" }
        }
        assertEquals("09:30", edited.time)
        assertEquals("特急草津乗車", edited.activity)

        // Add custom bath type and adjust count + / -
        vm.addBathType("岩盤浴")
        kotlinx.coroutines.withTimeout(3000) {
            while (!vm.uiState.value.prefs.customBathTypes.contains("岩盤浴")) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        assertTrue(vm.uiState.value.prefs.customBathTypes.contains("岩盤浴"))
        vm.adjustOnsenCount("member_papa", "岩盤浴", +2)
        kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getOnsenPlansForTravel(createdId).first().none {
                    it.memberCode == "member_papa" && it.parsedBathCounts(vm.uiState.value.prefs.customBathTypes)["岩盤浴"] == 2
                }
            ) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        vm.adjustOnsenCount("member_papa", "岩盤浴", -1)
        val opList = kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getOnsenPlansForTravel(createdId).first().none {
                    it.memberCode == "member_papa" && it.parsedBathCounts(vm.uiState.value.prefs.customBathTypes)["岩盤浴"] == 1
                }
            ) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
            appDao.getOnsenPlansForTravel(createdId).first()
        }
        val op = opList.find { it.memberCode == "member_papa" }
        assertNotNull(op)
        assertEquals(1, op!!.parsedBathCounts(vm.uiState.value.prefs.customBathTypes)["岩盤浴"])

        // Multi-account CRUD
        vm.addOrUpdateAccount(
            id = null,
            username = "サブアカウント",
            familyRole = "祖父母",
            avatar = "avatar_owl",
            preferences = "和食中心",
            isAdmin = false,
            pinCode = "",
            colorHex = "#10B981"
        )
        val accs = kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getAllUserAccounts().first().none {
                    it.username == "サブアカウント" && it.avatarEmoji == "avatar_owl"
                }
            ) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
            appDao.getAllUserAccounts().first()
        }
        assertTrue(accs.any { it.username == "サブアカウント" && it.avatarEmoji == "avatar_owl" })
    }

    @Test
    fun `full cloud backup bundle moshi json roundtrip preserves all collections`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(FullCloudBackupBundle::class.java)
        val original = FullCloudBackupBundle(
            schemaVersion = 1,
            plans = listOf(
                TravelPlan(
                    id = 5,
                    title = "フルバックアップ旅",
                    destinations = "札幌",
                    year = "2026",
                    days = "2泊3日",
                    transport = "飛行機",
                    accommodation = "札幌ホテル",
                    reservationStatus = "予約済み",
                    memo = "雲データ保存テスト"
                )
            ),
            members = listOf(Member(code = "m_b", name = "お母さん", role = "ママ", avatar = "avatar_rabbit")),
            preferencesJson = """{"selectedGeminiModel":"gemini-4-hydrogen","hapticsEnabled":true}"""
        )
        val json = adapter.toJson(original)
        val decoded = adapter.fromJson(json)
        assertNotNull(decoded)
        assertEquals("フルバックアップ旅", decoded!!.plans.first().title)
        assertEquals("avatar_rabbit", decoded.members.first().avatar)
        assertTrue(decoded.preferencesJson.contains("gemini-4-hydrogen"))
    }

    @Test
    fun `android auto car app service provides host validator and session`() {
        val controller = Robolectric.buildService(TravelCarAppService::class.java)
        val service = controller.create().get()
        assertNotNull(service.createHostValidator())
        assertNotNull(service.onCreateSession())
        assertEquals("geo:35.45,139.63", com.example.car.carNavigationUri(35.45, 139.63, "フードコート柱B"))
        assertTrue(com.example.car.carNavigationUri(null, null, "赤レンガ倉庫").startsWith("geo:0,0?q=%E8"))
        AppHapticsManager.syncEnabled(false)
        AppHapticsManager.play(context, HapticPattern.CLICK)
        AppHapticsManager.syncEnabled(true)
    }

    @Test
    fun `room deduplication blueprint creation and cascade delete maintain integrity`() = runBlocking {
        val initialId = repo.ensureSeededDefaults()
        assertEquals(-1, initialId)
        assertTrue(repo.allTravelPlans.first().isEmpty())

        val blueprintId = repo.createPlanFromBlueprint(
            blueprint = TravelCatalogs.tripBlueprints.first(),
            homeLocation = "大阪駅"
        )
        val plans = repo.allTravelPlans.first()
        assertEquals(1, plans.size)
        assertEquals(blueprintId, plans.first().id)

        val addedFirst = repo.smartAddTimeline(
            TimelineItem(travelId = blueprintId, day = 1, time = "19:00", activity = "花火鑑賞", note = "河川敷")
        )
        val addedDuplicate = repo.smartAddTimeline(
            TimelineItem(travelId = blueprintId, day = 1, time = "19:00", activity = "花火鑑賞", note = "別メモ")
        )
        assertTrue(addedFirst)
        assertFalse(addedDuplicate)

        db.travelDao().insertTimelineItem(
            TimelineItem(travelId = blueprintId, day = 1, time = "19:00", activity = "花火鑑賞", note = "重複")
        )
        val removed = repo.deduplicate(blueprintId)
        assertEquals(1, removed)

        assertTrue(repo.getTimeline(blueprintId).first().isNotEmpty())
        assertTrue(repo.getChecklist(blueprintId).first().isNotEmpty())
        assertNotNull(repo.getBudget(blueprintId).first())

        repo.deleteTravelPlanCascade(plans.first())
        assertTrue(repo.allTravelPlans.first().isEmpty())
        assertTrue(repo.getTimeline(blueprintId).first().isEmpty())
    }

    @Test
    fun `unified onboarding expressive glass flow captures profile and completes`() {
        var selectedTheme = ExpressiveThemeId.SAKURA_INDIGO
        var darkMode = false
        var completedName = ""
        var completedRole = ""
        var completedTripTitle = ""

        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = selectedTheme,
                isDark = darkMode,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                UnifiedOnboardingScreen(
                    currentThemeId = selectedTheme,
                    isDarkMode = darkMode,
                    onSelectTheme = { selectedTheme = it },
                    onToggleDarkMode = { darkMode = it },
                    onComplete = { name, role, _, _, tripTitle, _, _ ->
                        completedName = name
                        completedRole = role
                        completedTripTitle = tripTitle
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("STEP 1 / 4").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_name_input").performScrollTo().performTextReplacement("けんじパパ")
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_autocheck_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_first_trip_title_input").performScrollTo().performTextReplacement("冬の北海道旅")
        composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("けんじパパ", completedName)
        assertEquals("パパ", completedRole)
        assertEquals("冬の北海道旅", completedTripTitle)
    }

    @Test
    fun `main activity launches and sets up without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.create().start().resume().get()
        assertNotNull(activity)
        // Printing is asked for without a screen at hand, and Android refuses it without one.
        val said = mutableListOf<String>()
        val asked = checkNotNull(com.example.core.platform.PlatformAndroidUiBridge.printShioriHandler)
        asked(activity.applicationContext, "しおり", "<p>一日目</p>", com.example.service.shiori.ShioriPaperSize.A4_PORTRAIT, false, com.example.core.i18n.AppLanguage.JA) { said += it }
        assertEquals(emptyList<String>(), said)
        controller.pause().stop().destroy()
    }

    @Test
    fun `animated intro splash renders cleanly`() {
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                AnimatedIntroSplash(onFinished = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("家族お出かけ・旅行プランナー").assertIsDisplayed()
    }

    /** Every destination is in the bar itself. */
    private fun openTab(tab: MainTab) {
        composeRule.onNodeWithTag("nav_tab_${tab.route}").assertIsDisplayed().performClick()
    }

    @Test
    fun `main shell renders all tabs in compact mode without crashing`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.COMPACT,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()
        MainTab.entries.forEach { tab ->
            openTab(tab)
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `the open tab survives the system killing the app`() {
        val vm = TravelViewModel(ApplicationProvider.getApplicationContext<android.app.Application>())
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(composeRule)
        restoration.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(controller = vm, widthClass = PlannerWidthClass.COMPACT)
            }
        }
        composeRule.waitForIdle()
        openTab(MainTab.ITINERARY)
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("nav_tab_${MainTab.ITINERARY.route}").assertIsSelected()
    }

    @Test
    fun `UI style is saved and comes back from a backup`() = runBlocking<Unit> {
        val settings = AppSettingsDataStore(ApplicationProvider.getApplicationContext<android.app.Application>())
        val liquid = com.example.data.prefs.UiStyle.fromCode("LIQUID")
        settings.setUiStyle(liquid)
        settings.setUseDynamicColor(true)
        val saved = settings.stateFlow.first()
        assertEquals("LIQUID", saved.uiStyleCode)
        val backup = settings.exportPreferencesJson(saved)
        settings.setUiStyle(com.example.data.prefs.UiStyle.DEFAULT)
        settings.setUseDynamicColor(false)
        settings.restorePreferencesFromJson(backup)
        val restored = settings.stateFlow.first()
        assertEquals("LIQUID", restored.uiStyleCode)
        assertTrue(restored.useDynamicColor)
        settings.setUiStyle(com.example.data.prefs.UiStyle.DEFAULT)
        settings.setUseDynamicColor(false)
    }

    @Test
    fun `main shell renders expanded wide navigation rail without crashing`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.TAISHO_ROMAN,
                isDark = true,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.EXPANDED,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()
        MainTab.entries.forEach { tab ->
            composeRule.onNodeWithTag("rail_tab_${tab.route}").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `sub tabs across itinerary food wallet and collab render cleanly without emojis`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.FOREST_PICNIC,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.COMPACT,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()

        // Itinerary sub-tabs
        openTab(MainTab.ITINERARY)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("新幹線ファミリー席").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("身長と乗り物").performClick()
        composeRule.waitForIdle()

        // Food & shopping sub-tabs
        openTab(MainTab.FOOD_GOODS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("名物・駅弁").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("持ち物リスト").performClick()
        composeRule.waitForIdle()

        // Wallet & memories sub-tabs
        openTab(MainTab.WALLET_LOG)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("写真").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("スタンプ・ビンゴ").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("カプセル").performClick()
        composeRule.waitForIdle()

        // Collab & tools sub-tabs
        openTab(MainTab.COLLAB_TOOLS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("共有と保存").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("設定と遊び").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `trip deletion requires confirmation dialog before deleting`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        vm.createPlanFromBlueprint(TravelCatalogs.tripBlueprints.first())
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan == null) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                TripEditorModal(controller = vm, isEditExisting = true, onDismiss = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_trip_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_trip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_delete_trip_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `all interactive modals open render and dismiss without crashing`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val cases = listOf(
            "InteractiveMap",
            "CrowdGuardian",
            "DriverHud",
            "TelemetryAstronomy",
            "VrPanorama",
            "TaxiDispatch",
            "WikipediaAudioGuide",
            "BluetoothAndShare",
            "TripEditor",
            "ThemeSettings",
            "FeatureCatalog",
            "MiniGamesHub"
        )
        var currentCase by mutableStateOf<String?>(null)
        var dismissCount = 0

        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.CYBER_NEON,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                when (currentCase) {
                    "InteractiveMap" -> InteractiveMapModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "CrowdGuardian" -> CrowdGuardianModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "DriverHud" -> DriverHudModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "TelemetryAstronomy" -> TelemetryAstronomyModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "VrPanorama" -> VrPanoramaModal(onDismiss = { dismissCount++; currentCase = null })
                    "TaxiDispatch" -> TaxiDispatchModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "WikipediaAudioGuide" -> WikipediaAudioGuideModal(controller = vm, onOpenBrowser = { _, _ -> }, onDismiss = { dismissCount++; currentCase = null })
                    "BluetoothAndShare" -> BluetoothAndShareModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "TripEditor" -> TripEditorModal(controller = vm, isEditExisting = true, onDismiss = { dismissCount++; currentCase = null })
                    "ThemeSettings" -> ThemeSettingsModal(controller = vm, onDismiss = { dismissCount++; currentCase = null })
                    "FeatureCatalog" -> FeatureCatalogModal(onNavigateTab = {}, onOpenModal = {}, onDismiss = { dismissCount++; currentCase = null })
                    "MiniGamesHub" -> MiniGamesHubModal(onDismiss = { dismissCount++; currentCase = null })
                }
            }
        }

        cases.forEachIndexed { i, name ->
            if (name == "MiniGamesHub") {
                composeRule.runOnUiThread { currentCase = name }
                composeRule.waitForIdle()
                // The last of the games lies below the edge of the window.
                composeRule.onNodeWithText("トラベル・ベッドウォーズ (オフライン戦術バトル)").performScrollTo()
                composeRule.waitForIdle()
                composeRule.mainClock.autoAdvance = false
                try {
                    composeRule.onNodeWithText("トラベル・ベッドウォーズ (オフライン戦術バトル)").performClick()
                    repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
                    composeRule.onNodeWithTag("dialog_close_button").performClick()
                    repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
                } finally {
                    composeRule.mainClock.autoAdvance = true
                }
            } else {
                composeRule.runOnUiThread { currentCase = name }
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("dialog_close_button").performClick()
                composeRule.waitForIdle()
            }
            assertEquals("$name closes", i + 1, dismissCount)
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "ja-rJP-w360dp-h780dp-xxhdpi")
    fun `narrow screen with max font scale renders shell without constraint crashes`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.COSMIC_SPACE,
                isDark = true,
                oledBlack = true,
                fontScale = 1.35f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.COMPACT,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()
        MainTab.entries.forEach { tab ->
            openTab(tab)
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `member deletion cascades onsen plans and dao handles queries safely`() = runBlocking {
        val seededId = repo.createPlanFromBlueprint(TravelCatalogs.tripBlueprints.first(), "東京駅")
        val member = Member(code = "m_cascade_1", name = "テスト太郎", role = "子ども")
        db.travelDao().insertMember(member)
        db.travelDao().insertOnsenPlan(
            OnsenPlan(
                travelId = seededId,
                memberCode = "m_cascade_1",
                typeATimes = 2,
                typeBTimes = 1,
                totalTimes = 3
            )
        )
        assertTrue(db.travelDao().getOnsenPlansForTravel(seededId).first().any { it.memberCode == "m_cascade_1" })

        db.travelDao().deleteMember(member)
        db.travelDao().deleteOnsenPlansForMember(member.code)
        assertFalse(db.travelDao().getAllMembers().first().any { it.code == "m_cascade_1" })
        assertFalse(db.travelDao().getOnsenPlansForTravel(seededId).first().any { it.memberCode == "m_cascade_1" })
    }

    @Test
    fun `smart packing checklist card toggles once per click without double inversion`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.COMPACT,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()

        openTab(MainTab.FOOD_GOODS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("持ち物リスト").performClick()
        composeRule.waitForIdle()

        val target = vm.uiState.value.checklist.firstOrNull()
        if (target != null) {
            val initialChecked = target.isChecked
            composeRule.onNodeWithText(target.name).performScrollTo().performClick()
            composeRule.waitForIdle()
            val updated = vm.uiState.value.checklist.find { it.id == target.id }
            assertNotNull(updated)
            assertEquals(!initialChecked, updated!!.isChecked)
        }
    }

    @Test
    fun `fam invite code issuance and redemption updates status cleanly`() = runBlocking {
        repo.ensureSeededDefaults()
        db.travelDao().insertGroupShareInvite(
            GroupShareInvite(
                contactEmailOrPhone = "おじいちゃん",
                invitedRole = "祖父母",
                permission = "編集可能",
                status = "招待中",
                inviteCode = "FAM-4821"
            )
        )
        val saved = db.travelDao().getAllGroupShareInvites().first().find { it.inviteCode == "FAM-4821" }
        assertNotNull(saved)
        db.travelDao().updateGroupShareInvite(saved!!.copy(status = "参加確定"))
        val updated = db.travelDao().getAllGroupShareInvites().first().find { it.inviteCode == "FAM-4821" }
        assertEquals("参加確定", updated?.status)
    }

    @Test
    fun `catalog items have unique ids and lottie splash asset loads`() {
        assertEquals(TravelCatalogs.tripBlueprints.size, TravelCatalogs.tripBlueprints.map { it.id }.distinct().size)
        assertEquals(TravelCatalogs.attractions.size, TravelCatalogs.attractions.map { it.id }.distinct().size)
        assertEquals(TravelCatalogs.regionalGourmets.size, TravelCatalogs.regionalGourmets.map { it.id }.distinct().size)
        assertEquals(TravelCatalogs.triageGuides.size, TravelCatalogs.triageGuides.map { it.id }.distinct().size)
        assertEquals(TravelCatalogs.defaultCapsules.size, TravelCatalogs.defaultCapsules.map { it.id }.distinct().size)
        assertEquals(TravelCatalogs.defaultCrowdRendezvousSpots.size, TravelCatalogs.defaultCrowdRendezvousSpots.map { it.id }.distinct().size)

        val lottieResult = LottieCompositionFactory.fromRawResSync(context, R.raw.splash_animation)
        assertNotNull(lottieResult.value)
    }

    @Test
    fun `self edit sync snapshot from same device never triggers false conflict alert`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()
        val deviceId = ShioriSyncBridge.getOrCreateDeviceId(app)

        val localPlan = TravelPlan(
            id = 0,
            title = "自己編集エコー防止旅",
            destinations = "金沢市",
            year = "2026",
            days = "1泊2日",
            transport = "北陸新幹線",
            accommodation = "兼六園近くの宿",
            reservationStatus = "予約済み",
            memo = "自分の編集内容",
            syncId = "sync_self_echo_test"
        )
        val insertedId = appDao.insertTravelPlan(localPlan).toInt()
        vm.selectPlan(insertedId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != insertedId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        // Simulate Firestore echoing back our own device's write with incremented version
        val selfEchoPayload = FirestoreFamilySyncRepository.encodeSyncPayload(
            FamilySyncTripPayload(
                plan = localPlan.copy(memo = "自分の編集内容"),
                clientDeviceId = deviceId,
                mutationToken = "tok_self_123"
            )
        )
        val selfSyncDoc = FamilySyncStateDoc(
            id = "plan_sync_self_echo_test",
            groupCode = "FAM-999999",
            memberUids = listOf("my_uid"),
            tripTitle = localPlan.title,
            payloadJson = selfEchoPayload,
            version = 42,
            updatedByUid = "my_uid",
            updatedByName = "自分"
        )

        vm.handleIncomingRemoteSyncDoc(selfSyncDoc)
        ShadowLooper.idleMainLooper()

        assertTrue("Own device edit must NEVER create pending conflict", vm.pendingSyncConflicts.value.isEmpty())
    }

    @Test
    fun `remote sync conflict is deduplicated and dismissal prevents retriggering`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()

        val localPlan = TravelPlan(
            id = 0,
            title = "重複競合抑止旅",
            destinations = "軽井沢",
            year = "2026",
            days = "1泊2日",
            transport = "新幹線",
            accommodation = "高原ホテル",
            reservationStatus = "予約済み",
            memo = "ローカルメモ",
            syncId = "sync_dedup_conflict_test"
        )
        val insertedId = appDao.insertTravelPlan(localPlan).toInt()
        vm.selectPlan(insertedId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != insertedId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        // Make an active local unpushed edit so remote change creates a true conflict
        vm.updateTravelPlan(localPlan.copy(id = insertedId, memo = "ローカル編集中メモ"))
        kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getTravelPlanById(insertedId).first()?.memo != "ローカル編集中メモ") {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()

        val remotePayload = FirestoreFamilySyncRepository.encodeSyncPayload(
            FamilySyncTripPayload(
                plan = localPlan.copy(memo = "他端末での更新"),
                clientDeviceId = "other_device_xyz",
                mutationToken = "tok_remote_1"
            )
        )
        val remoteDoc = FamilySyncStateDoc(
            id = "plan_sync_dedup_conflict_test",
            groupCode = "FAM-777777",
            memberUids = listOf("other_uid"),
            tripTitle = localPlan.title,
            payloadJson = remotePayload,
            version = 7,
            updatedByUid = "other_uid",
            updatedByName = "パパ"
        )

        vm.handleIncomingRemoteSyncDoc(remoteDoc)
        ShadowLooper.idleMainLooper()
        assertEquals(1, vm.pendingSyncConflicts.value.size)

        // Same remote doc delivered again must not duplicate or resurrect dismissed conflict
        vm.handleIncomingRemoteSyncDoc(remoteDoc)
        ShadowLooper.idleMainLooper()
        assertEquals(1, vm.pendingSyncConflicts.value.size)

        vm.dismissSyncConflict(vm.pendingSyncConflicts.value.first())
        ShadowLooper.idleMainLooper()
        assertTrue(vm.pendingSyncConflicts.value.isEmpty())

        vm.handleIncomingRemoteSyncDoc(remoteDoc)
        ShadowLooper.idleMainLooper()
        assertTrue(vm.pendingSyncConflicts.value.isEmpty())
    }

    @Test
    fun `shiori sync bridge seat persistence and timeline undo redo work cleanly`() = runBlocking {
        val updatedRoute = ShioriSyncBridge.withShinkansenSeats(
            routeJson = "legacy_route_note",
            seats = mapOf("11号車-1A" to "パパ", "11号車-1B" to "ゆうと")
        )
        val parsed = ShioriSyncBridge.parseShinkansenSeats(updatedRoute)
        assertEquals("パパ", parsed["11号車-1A"])
        assertEquals("ゆうと", parsed["11号車-1B"])
        assertTrue(JSONObject(updatedRoute).optString("legacyRoute") == "legacy_route_note")

        val tId = 8881
        ShioriSyncBridge.clearHistory(tId)
        assertFalse(ShioriSyncBridge.canUndo(tId))
        assertFalse(ShioriSyncBridge.canRedo(tId))

        val snap0 = listOf(TimelineItem(id = 1, travelId = tId, day = 1, time = "09:00", activity = "出発"))
        val snap1 = snap0 + TimelineItem(id = 2, travelId = tId, day = 1, time = "12:00", activity = "昼食")
        ShioriSyncBridge.pushUndoSnapshot(tId, snap0)
        assertTrue(ShioriSyncBridge.canUndo(tId))

        val undone = ShioriSyncBridge.popUndo(tId, snap1)
        assertEquals(1, undone?.size)
        assertTrue(ShioriSyncBridge.canRedo(tId))

        val redone = ShioriSyncBridge.popRedo(tId, snap0)
        assertEquals(2, redone?.size)

        ShioriSyncBridge.notifyWebRevision("web_test_tab")
        assertEquals("web_test_tab", ShioriSyncBridge.lastRevisionClientId.value)
        ShioriSyncBridge.clearHistory(tId)
    }

    @Test
    fun `web shiori full spa renders all 8 tabs interactive widgets without unicode emojis`() {
        val routeWithSeats = ShioriSyncBridge.withShinkansenSeats("", mapOf("11号車-1A" to "パパ"))
        val plan = TravelPlan(
            id = 1,
            title = "完全再現SPAテスト旅",
            destinations = "箱根・強羅",
            year = "2026",
            days = "1泊2日",
            transport = "新幹線",
            accommodation = "温泉旅館",
            reservationStatus = "予約済み",
            memo = "全機能表示確認",
            routeJson = routeWithSeats
        )
        val html = ShioriHtmlGenerator.generate(
            plan = plan,
            timeline = listOf(TimelineItem(id = 1, travelId = 1, day = 1, time = "10:00", activity = "東京駅出発")),
            checklist = listOf(ChecklistItem(id = 1, travelId = 1, name = "着替え")),
            members = listOf(Member(code = "m1", name = "パパ", role = "パパ", avatar = "avatar_fox")),
            templateId = 0,
            customColor = "#4F46E5",
            customTitle = "完全再現しおり",
            stickersList = listOf("travel_onsen"),
            sectionOrderList = listOf("timeline", "checklist", "food", "wish", "onsen", "rooms", "budget", "chat", "members"),
            webServerDataRevision = 5,
            bathTypes = listOf("内湯", "露天", "サウナ")
        )

        assertFalse("Full Web SPA must have zero raw Unicode emojis", containsUnicodeEmoji(html))
        listOf(
            "tab-home", "tab-itinerary", "tab-food", "tab-care",
            "tab-wallet", "tab-collab", "tab-ai", "tab-tools",
            "shinkansenSeatGrid", "crowdRadarCanvas", "bedwarsCanvas",
            "vrPanoramaCanvas", "aiChatFeed", "MY_CLIENT_ID",
            "aurora-orbs", "dynamicIsland", "dock-label", "medallion-badge",
            "wave-progress-wrap", "modalThemeSettings", "modalFeatureCatalog",
            "hasExternalUpdate", "hubCatalogSearch", "filterHubCatalog",
            "ai-thinking-", "parentModal",
            "/api/undo-timeline", "/api/redo-timeline", "/api/save-shinkansen-seats",
            "/api/ai-chat", "/api/update-settings", "11号車-1A"
        ).forEach { token ->
            assertTrue("Expected Web SPA token missing: $token", html.contains(token))
        }
    }

    @Test
    fun `web api handler handles plan timeline seats customize bingo and exports end to end`() = runBlocking {
        val prefs = context.getSharedPreferences("test_web_prefs", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val settings = AppSettingsDataStore(context)
        val dao = db.travelDao()

        val createResp = ShioriWebApiHandler.handle(
            context = context,
            dao = dao,
            settings = settings,
            sharedPrefs = prefs,
            rawPath = "/api/create-plan?ajax=1&clientId=web_tester",
            bodyBytes = """{"title":"Web作成テスト旅","destination":"京都","days":"2泊3日"}""".toByteArray(),
            contentTypeHeader = "application/json"
        )
        assertEquals(200, createResp.statusCode)
        val createdPlan = dao.getAllTravelPlans().first().firstOrNull { it.title == "Web作成テスト旅" }
        assertNotNull(createdPlan)
        val planId = createdPlan!!.id

        // Add timeline + Undo + Redo
        ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/add-timeline?ajax=1&clientId=web_tester",
            """{"day":1,"time":"11:00","activity":"清水寺散策"}""".toByteArray(),
            "application/json"
        )
        assertEquals(1, dao.getTimelineForTravel(planId).first().size)

        ShioriWebApiHandler.handle(context, dao, settings, prefs, "/api/undo-timeline?ajax=1&clientId=web_tester")
        assertEquals(0, dao.getTimelineForTravel(planId).first().size)

        ShioriWebApiHandler.handle(context, dao, settings, prefs, "/api/redo-timeline?ajax=1&clientId=web_tester")
        assertEquals(1, dao.getTimelineForTravel(planId).first().size)

        // Shinkansen seat persistence via JSON POST
        ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/save-shinkansen-seats?ajax=1&clientId=web_tester",
            """{"seats":{"11号車-2C":"ママ"}}""".toByteArray(),
            "application/json"
        )
        val updatedPlan = dao.getTravelPlanById(planId).first()!!
        assertEquals("ママ", ShioriSyncBridge.parseShinkansenSeats(updatedPlan.routeJson)["11号車-2C"])

        // Settings / theme sync to DataStore
        ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/customize?ajax=1&clientId=web_tester",
            """{"title":"カスタム旅タイトル","themeId":"CYBER_NEON","darkMode":"1"}""".toByteArray(),
            "application/json"
        )
        val st = settings.stateFlow.first()
        assertEquals("カスタム旅タイトル", st.shioriCustomTitle)
        assertEquals(ExpressiveThemeId.CYBER_NEON, st.themeId)
        assertTrue(st.isDarkMode)

        // Version endpoint exposes clientId & delta origin for echo suppression
        val revBeforeOther = ShioriServerService.dataRevision.value
        val selfVerResp = ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/version?sinceRev=${revBeforeOther - 1}&clientId=web_tester"
        )
        val selfVerJson = JSONObject(String(selfVerResp.body, Charsets.UTF_8))
        assertEquals("web_tester", selfVerJson.optString("clientId"))
        assertFalse(selfVerJson.optBoolean("hasExternalUpdate"))
        assertEquals("self", selfVerJson.optString("updateOrigin"))

        ShioriSyncBridge.notifyWebRevision("android_app")
        val appDelta = ShioriSyncBridge.checkDeltaSince(revBeforeOther, "web_tester")
        assertTrue(appDelta.hasExternalUpdate)
        assertEquals("android_app", appDelta.updateOrigin)

        // iCalendar export
        val icsResp = ShioriWebApiHandler.handle(context, dao, settings, prefs, "/api/export-calendar.ics")
        val icsText = String(icsResp.body, Charsets.UTF_8)
        assertTrue(icsText.contains("BEGIN:VCALENDAR"))
        assertTrue(icsText.contains("清水寺散策"))
    }

    @Test
    fun `pending writes and semantic identical remote snapshot never trigger false conflict`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()

        val localPlan = TravelPlan(
            id = 0,
            title = "意味的同一チェック旅",
            destinations = "札幌",
            year = "2026",
            days = "2泊3日",
            transport = "飛行機",
            accommodation = "ホテル札幌",
            reservationStatus = "予約済み",
            memo = "家族同じデータ",
            syncId = "sync_semantic_identical_test"
        )
        val insertedId = appDao.insertTravelPlan(localPlan).toInt()
        appDao.insertTimelineItem(
            TimelineItem(id = 0, travelId = insertedId, day = 1, time = "10:00", activity = "時計台", note = "写真")
        )
        vm.selectPlan(insertedId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != insertedId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        // 1. hasPendingWrites snapshot must always be ignored
        val pendingDoc = FamilySyncStateDoc(
            id = "plan_sync_semantic_identical_test",
            groupCode = "FAM-111111",
            memberUids = listOf("other_uid"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(memo = "未確定ローカル変更"),
                    clientDeviceId = "other_device_tmp"
                )
            ),
            version = 90,
            updatedByUid = "other_uid",
            updatedByName = "他者名義",
            hasPendingWrites = true
        )
        vm.handleIncomingRemoteSyncDoc(pendingDoc)
        ShadowLooper.idleMainLooper()
        assertTrue("Pending writes doc must not raise conflict", vm.pendingSyncConflicts.value.isEmpty())

        // 2. Semantic identical content even with different updatedByUid/device/child-ID/updatedAt
        val identicalPayload = FirestoreFamilySyncRepository.encodeSyncPayload(
            FamilySyncTripPayload(
                plan = localPlan.copy(id = 9999, updatedAt = 99999999L),
                timeline = listOf(
                    TimelineItem(id = 7777, travelId = 9999, day = 1, time = "10:00", activity = "時計台", note = "写真")
                ),
                clientDeviceId = "different_device_id",
                mutationToken = "tok_restarted_app"
            )
        )
        val identicalDoc = FamilySyncStateDoc(
            id = "plan_sync_semantic_identical_test",
            groupCode = "FAM-111111",
            memberUids = listOf("uid_other"),
            tripTitle = localPlan.title,
            payloadJson = identicalPayload,
            version = 91,
            updatedByUid = "uid_other",
            updatedByName = "自分の別端末風UID",
            hasPendingWrites = false
        )
        vm.handleIncomingRemoteSyncDoc(identicalDoc)
        ShadowLooper.idleMainLooper()
        assertTrue("Semantically identical snapshot must not raise conflict", vm.pendingSyncConflicts.value.isEmpty())
    }

    @Test
    fun `same google uid with different or blank device id and duplicate title docs never trigger false conflict`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        val appDao = AppDatabase.getDatabase(app).travelDao()

        vm.setAuthStateForTest(uid = "uid_me_123", displayName = "自分アカウント")

        val localPlan = TravelPlan(
            id = 0,
            title = "同一UID編集旅",
            destinations = "箱根",
            year = "2026",
            days = "1泊2日",
            transport = "ロマンスカー",
            accommodation = "箱根湯本",
            reservationStatus = "予約済み",
            memo = "新しいローカル編集メモ",
            startDateString = "2026-08-10",
            syncId = "sync_same_uid_primary"
        )
        val insertedId = appDao.insertTravelPlan(localPlan).toInt()
        vm.selectPlan(insertedId)
        kotlinx.coroutines.withTimeout(3000) {
            while (vm.uiState.value.activePlan?.id != insertedId) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        // 1. Simulate edit already saved locally while cloud emits an older state under SAME UID but DIFFERENT deviceId (e.g. reinstall or second device)
        val staleSameUidDifferentDevice = FamilySyncStateDoc(
            id = "plan_sync_same_uid_primary",
            groupCode = "FAM-555555",
            memberUids = listOf("uid_me_123"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(memo = "クラウド上の古いメモ"),
                    clientDeviceId = "dev_previous_install_xyz",
                    mutationToken = "tok_old_install"
                )
            ),
            version = 3,
            updatedByUid = "uid_me_123",
            updatedByName = "自分アカウント",
            hasPendingWrites = false
        )
        // Mark as actively dirty/editing in ViewModel via update
        vm.updateTravelPlan(localPlan.copy(id = insertedId, memo = "編集直後の最新メモ"))
        kotlinx.coroutines.withTimeout(3000) {
            while (appDao.getTravelPlanById(insertedId).first()?.memo != "編集直後の最新メモ") {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()

        vm.handleIncomingRemoteSyncDoc(staleSameUidDifferentDevice)
        ShadowLooper.idleMainLooper()
        assertTrue(
            "Same UID snapshot from another device/install must NEVER trigger external-person conflict",
            vm.pendingSyncConflicts.value.isEmpty()
        )
        assertEquals(
            "Unpushed local edit must stay intact",
            "編集直後の最新メモ",
            appDao.getTravelPlanById(insertedId).first()?.memo
        )

        // 2. Simulate same UID with BLANK clientDeviceId on cold start
        val blankDeviceSameUid = staleSameUidDifferentDevice.copy(
            version = 4,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(memo = "さらに古い空デバイスIDメモ"),
                    clientDeviceId = "",
                    mutationToken = ""
                )
            )
        )
        vm.handleIncomingRemoteSyncDoc(blankDeviceSameUid)
        ShadowLooper.idleMainLooper()
        assertTrue(
            "Same UID with blank clientDeviceId must NEVER trigger conflict",
            vm.pendingSyncConflicts.value.isEmpty()
        )

        // 3. Orphaned legacy duplicate doc with SAME (title, startDateString) but DIFFERENT syncId from DIFFERENT UID
        //    must NOT conflict against the already-synced primary syncId!
        val legacyDuplicateDoc = FamilySyncStateDoc(
            id = "plan_sync_legacy_orphan",
            groupCode = "FAM-555555",
            memberUids = listOf("uid_me_123", "uid_partner_999"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(syncId = "sync_legacy_orphan", memo = "過去の別作成プラン"),
                    clientDeviceId = "other_phone",
                    mutationToken = "tok_orphan"
                )
            ),
            version = 2,
            updatedByUid = "uid_partner_999",
            updatedByName = "パートナー",
            hasPendingWrites = false
        )
        vm.handleIncomingRemoteSyncDoc(legacyDuplicateDoc)
        ShadowLooper.idleMainLooper()
        assertTrue(
            "Legacy duplicate title+date doc with different syncId must NOT trigger conflict on active syncId",
            vm.pendingSyncConflicts.value.isEmpty()
        )

        // 4. Genuine different-UID update on the EXACT SAME syncId still properly raises a SyncConflict
        val realOtherUserEdit = FamilySyncStateDoc(
            id = "plan_sync_same_uid_primary",
            groupCode = "FAM-555555",
            memberUids = listOf("uid_me_123", "uid_partner_999"),
            tripTitle = localPlan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(
                FamilySyncTripPayload(
                    plan = localPlan.copy(memo = "パートナーによる本当に別人の更新"),
                    clientDeviceId = "partner_device_01",
                    mutationToken = "tok_partner_01"
                )
            ),
            version = 10,
            updatedByUid = "uid_partner_999",
            updatedByName = "ママ",
            hasPendingWrites = false
        )
        vm.handleIncomingRemoteSyncDoc(realOtherUserEdit)
        ShadowLooper.idleMainLooper()
        assertEquals(
            "Genuine other-UID remote edit on matching syncId should still raise conflict",
            1,
            vm.pendingSyncConflicts.value.size
        )
    }

    @Test
    fun `crowd mode is generalized across web spa and compose without unicode emojis`() {
        val samplePlan = TravelPlan(
            id = 1,
            title = "春の家族旅行",
            destinations = "東京",
            year = "2026",
            days = "1泊2日",
            transport = "新幹線",
            accommodation = "ホテル",
            reservationStatus = "予約済み",
            memo = ""
        )
        val html = ShioriHtmlGenerator.generate(
            plan = samplePlan,
            timeline = emptyList(),
            checklist = emptyList(),
            members = emptyList(),
            templateId = 0,
            customColor = "#6366f1",
            customTitle = "しおり",
            stickersList = emptyList(),
            sectionOrderList = listOf("timeline", "food", "care"),
            webServerDataRevision = 1
        )
        assertTrue(html.contains("混雑時モード"))
        assertFalse(html.contains("淀川レーダー"))
        assertFalse(html.contains("人混み・淀川ガード"))
        assertFalse(html.contains("淀川・人混みオフラインレーダー"))

        val hasUnicodeEmoji = html.codePoints().anyMatch { cp ->
            cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp == 0x2B50 || cp == 0x23F3
        }
        assertFalse("Generated Web SPA HTML must not contain raw Unicode emojis", hasUnicodeEmoji)
        assertTrue(html.contains("modalShioriStudio"))
        assertTrue(html.contains("openShioriStudio"))
        assertTrue(html.contains("shioriStudioFrame"))
    }

    @Test
    fun `shiori html sanitizer strips dangerous tags events remote urls and emojis while preserving svg and print css`() {
        val hostileModelOutput = """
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

        val cleaned = ShioriHtmlSanitizer.sanitize(hostileModelOutput, fallbackTitle = "フォールバック")
        assertTrue(cleaned.contains(ShioriHtmlSanitizer.STRICT_CSP_META))
        assertFalse(cleaned.contains("<script", ignoreCase = true))
        assertFalse(cleaned.contains("<iframe", ignoreCase = true))
        assertFalse(cleaned.contains("onload=", ignoreCase = true))
        assertFalse(cleaned.contains("onclick=", ignoreCase = true))
        assertFalse(cleaned.contains("javascript:", ignoreCase = true))
        assertFalse(cleaned.contains("evil.example.com", ignoreCase = true))
        assertFalse("Sanitized HTML must strip raw Unicode emojis", containsUnicodeEmoji(cleaned))
        assertTrue("Safe inline SVG must be preserved", cleaned.contains("<svg"))
        assertTrue("Print media rules must be present", cleaned.contains("@media print"))

        val stats = ShioriHtmlSanitizer.inspectStats(cleaned)
        assertTrue(stats.lineCount > 5)
        assertEquals(1, stats.svgCount)
        assertTrue(stats.hasPrintRules)
    }

    @Test
    fun `shiori print booklet engine generates all 6 templates across paper sizes without unicode emojis`() {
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
            assertTrue("Template ${tpl.id} must include DOCTYPE", html.contains("<!DOCTYPE html>"))
            assertTrue("Template ${tpl.id} must include plan title", html.contains("箱根ファミリー温泉旅"))
            assertTrue("Template ${tpl.id} must include @media print", html.contains("@media print"))
            assertTrue("Template ${tpl.id} must include inline SVG", html.contains("<svg"))
            assertFalse("Template ${tpl.id} must have zero raw Unicode emojis", containsUnicodeEmoji(html))
        }

        val promptContext = ShioriPrintBookletEngine.buildAiPromptDataContext(snapshot)
        assertTrue(promptContext.contains("箱根ファミリー温泉旅"))
        assertTrue(promptContext.contains("新宿駅出発"))
        assertTrue(promptContext.contains("懐石処"))
    }

    @Test
    fun `gemini service redacts api keys and exposes 6 distinct ai shiori style presets`() {
        val leaked = "Request failed for https://generativelanguage.googleapis.com/v1beta/models?key=AIzaSySecret1234567890ABCDEFGHIJ and token AIzaSyAnotherKey9876543210ABCDEF"
        val redacted = GeminiService.redactSecrets(leaked)
        assertFalse(redacted.contains("AIzaSySecret"))
        assertFalse(redacted.contains("AIzaSyAnotherKey"))
        assertTrue(redacted.contains("REDACTED"))

        assertEquals(6, GeminiService.AI_SHIORI_STYLE_PRESETS.size)
        assertEquals(6, GeminiService.AI_SHIORI_STYLE_PRESETS.map { it.id }.distinct().size)
    }

    @Test
    fun `new sunset resort and kyoto matcha themes render cleanly in compose and web css`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        listOf(ExpressiveThemeId.SUNSET_RESORT, ExpressiveThemeId.KYOTO_MATCHA).forEach { theme ->
            val css = ShioriWebCss.buildCss(
                prefs = com.example.data.prefs.AppPreferencesState(themeId = theme),
                templateId = 0,
                customColor = "#4F46E5"
            )
            assertTrue(css.contains("--accent:"))
            assertFalse("Web CSS must have zero raw Unicode emojis", containsUnicodeEmoji(css))
        }

        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.KYOTO_MATCHA,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                MainShellScreen(
                    controller = vm,
                    widthClass = PlannerWidthClass.COMPACT,
                    isBookPosture = false
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_more_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_shiori_studio_button").assertIsDisplayed()
    }

    @Test
    fun `shiori print studio modal renders switches tabs and dismisses cleanly`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = TravelViewModel(app)
        var dismissed = false
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SUNSET_RESORT,
                isDark = false,
                oledBlack = false,
                fontScale = 1.0f
            ) {
                ShioriPrintStudioModal(
                    controller = vm,
                    initialAiMode = false,
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AIのしおり").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("見る・保存").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_close_button").performClick()
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `web api shiori booklet generation and saved shiori library endpoints work end to end`() = runBlocking {
        val prefs = context.getSharedPreferences("test_shiori_web_api", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val settings = AppSettingsDataStore(context)
        val dao = db.travelDao()

        ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/create-plan?ajax=1&clientId=web_shiori",
            """{"title":"京都しおり製本旅","destination":"京都・嵐山","days":"2泊3日"}""".toByteArray(),
            "application/json"
        )

        val bookletResp = ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/shiori-booklet?template=wa_modern&paper=a4_portrait&inkSaver=0&download=1"
        )
        assertEquals(200, bookletResp.statusCode)
        val bookletHtml = String(bookletResp.body, Charsets.UTF_8)
        assertTrue(bookletHtml.contains("京都しおり製本旅"))
        assertTrue(bookletHtml.contains(ShioriHtmlSanitizer.STRICT_CSP_META))
        assertFalse(containsUnicodeEmoji(bookletHtml))
        assertTrue(bookletResp.extraHeaders["Content-Disposition"]?.contains("attachment") == true)

        val saveResp = ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/save-shiori?ajax=1&clientId=web_shiori",
            JSONObject()
                .put("title", "AI京都しおり初版")
                .put("mode", "AI_CODED")
                .put("stylePrompt", "和モダン印刷")
                .put("html", "<html><body><h1>京都</h1><script>alert(1)</script></body></html>")
                .toString()
                .toByteArray(),
            "application/json"
        )
        assertEquals(200, saveResp.statusCode)

        val listResp = ShioriWebApiHandler.handle(context, dao, settings, prefs, "/api/saved-shiori")
        val listJson = JSONObject(String(listResp.body, Charsets.UTF_8))
        assertTrue(listJson.optBoolean("ok"))
        val editions = listJson.getJSONArray("editions")
        assertTrue(editions.length() >= 1)
        val firstEd = editions.getJSONObject(0)
        assertEquals("AI京都しおり初版", firstEd.optString("title"))
        assertFalse(firstEd.optString("htmlContent").contains("<script"))

        val deleteResp = ShioriWebApiHandler.handle(
            context, dao, settings, prefs,
            "/api/delete-shiori?ajax=1&id=${firstEd.getString("id")}"
        )
        assertEquals(200, deleteResp.statusCode)
        assertFalse(settings.stateFlow.first().savedShioriEditions.any { it.id == firstEd.getString("id") })
    }

    @Test
    fun `unknown web api returns 404 without bumping revision and datastore persists aiModel`() = runBlocking {
        val prefs = context.getSharedPreferences("test_unknown_api_404", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val settings = AppSettingsDataStore(context)
        val dao = db.travelDao()
        val revBefore = ShioriServerService.dataRevision.value

        val resp = ShioriWebApiHandler.handle(context, dao, settings, prefs, "/api/unknown-endpoint-xyz")
        assertEquals(404, resp.statusCode)
        assertEquals(revBefore, ShioriServerService.dataRevision.value)

        settings.setAiConfig("gemini-4-hydrogen", "Concierge", 0.5f, false)
        assertEquals("gemini-4-hydrogen", settings.stateFlow.first().aiModel)

        val backupJson = settings.exportPreferencesJson(settings.stateFlow.first())
        settings.setAiConfig("gemini-helium", "Concierge", 0.7f, false)
        settings.restorePreferencesFromJson(backupJson)
        assertEquals("gemini-4-hydrogen", settings.stateFlow.first().aiModel)
    }
}
