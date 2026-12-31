package com.example.desktop

import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.example.core.i18n.AppLanguage
import com.example.domain.asPlace
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.CheckInStateCode
import com.example.shared.AppBuildInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DesktopAppTest {

    @Test
    fun starterStateAndPersistenceWorkCleanly() {
        val tempDir = Files.createTempDirectory("ftp_desktop_test")
        val jsonFile = tempDir.resolve("planner_state.json")
        val syncService = DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        val controller = DesktopPlannerController(jsonFile, syncService)

        val initial = controller.uiState.value
        assertTrue(initial.plans.isNotEmpty())
        assertTrue(initial.timeline.isNotEmpty())
        assertTrue(initial.members.isNotEmpty())

        controller.setTheme(ExpressiveThemeId.KYOTO_MATCHA)
        controller.setDarkMode(true)
        controller.setAppLanguage(AppLanguage.EN)
        controller.addTimelineItem(2, "11:15", "Kyoto Aquarium", "Kids rest")
        controller.addExpense("Train tickets", 8400L, initial.members.first().name, "全員", "交通")

        val reloaded = DesktopPlannerController(
            jsonFile,
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        ).uiState.value
        assertEquals(ExpressiveThemeId.KYOTO_MATCHA, reloaded.prefs.themeId)
        assertTrue(reloaded.prefs.isDarkMode)
        assertEquals("en", reloaded.prefs.appLanguageCode)
        assertTrue(reloaded.timeline.any { it.activity == "Kyoto Aquarium" })
        assertTrue(reloaded.settlementSummary.totalExpense >= 8400L)
    }

    @Test
    fun undoRedoAndSearchWorkOnDesktopController() {
        val tempDir = Files.createTempDirectory("ftp_desktop_undo")
        val controller = DesktopPlannerController(
            tempDir.resolve("state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )
        val beforeCount = controller.uiState.value.timeline.size

        controller.addTimelineItem(1, "16:45", "Test Tea Lounge", "Buffer")
        assertEquals(beforeCount + 1, controller.uiState.value.timeline.size)
        assertTrue(controller.canUndoTimeline.value)

        val hits = controller.searchEverything("Tea Lounge")
        assertTrue(hits.isNotEmpty())

        controller.undoTimeline()
        assertEquals(beforeCount, controller.uiState.value.timeline.size)
        assertTrue(controller.canRedoTimeline.value)

        controller.redoTimeline()
        assertEquals(beforeCount + 1, controller.uiState.value.timeline.size)
    }

    @Test
    fun roomCanBeEditedEvenAfterSyncChangedItsId() {
        val dir = Files.createTempDirectory("ftp_desktop_rooms")
        val controller = DesktopPlannerController(
            dir.resolve("state.json"),
            DesktopFirebaseSyncService(dir.resolve("auth_session.json"))
        )
        val before = controller.uiState.value.roomAllocations.size
        controller.addRoomAllocation("9901", "Twin", "Aoi", "")
        val room = controller.uiState.value.roomAllocations.single { it.roomNumber == "9901" }
        controller.updateRoomAllocation(room, room.copy(roomNumber = "9902"))
        val moved = controller.uiState.value.roomAllocations.single { it.roomNumber == "9902" }
        assertEquals(room.id, moved.id)

        val stale = moved.copy(id = moved.id + 100_000)
        controller.updateRoomAllocation(stale, stale.copy(members = "Aoi, Ren"))
        val rooms = controller.uiState.value.roomAllocations
        assertEquals(before + 1, rooms.size)
        assertEquals("Aoi, Ren", rooms.single { it.roomNumber == "9902" }.members)
    }

    @Test
    fun rowsNeverShareAnIdAndABrokenFileIsKept() {
        val dir = Files.createTempDirectory("ftp_desktop_ids")
        val path = dir.resolve("state.json")
        val controller = DesktopPlannerController(path, DesktopFirebaseSyncService(dir.resolve("auth_session.json")))
        repeat(5) { controller.addChecklistItem("item $it") }
        val items = controller.uiState.value.checklist
        assertEquals(items.size, items.map { it.id }.toSet().size)

        val state = DesktopStorage.loadOrCreate(path)
        DesktopStorage.save(state.copy(checklist = state.checklist.map { it.copy(id = 7) }), path)
        val healed = DesktopStorage.loadOrCreate(path).checklist
        assertEquals(state.checklist.map { it.name }, healed.map { it.name })
        assertEquals(healed.size, healed.map { it.id }.toSet().size)

        Files.writeString(path, "{ broken")
        DesktopStorage.loadOrCreate(path)
        val kept = Files.list(dir).use { files -> files.filter { ".broken-" in it.fileName.toString() }.toList() }
        assertEquals("{ broken", Files.readString(kept.single()))
    }

    /** The first start shows an example. It claims nothing that never happened, and leaves when the family has a trip of its own. */
    @Test
    fun theExampleIsHonestAndMakesRoomForTheFirstTrip() {
        for (language in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            val example = DesktopStorage.createStarterState(language)
            val plan = example.plans.single()
            assertEquals("計画中", plan.reservationStatus)
            assertTrue(language.name, example.expenses.isEmpty() && example.wishPlaces.isEmpty() && example.chatMessages.isEmpty() && example.foodPlans.none { it.isReserved || it.cost > 0 })
            assertTrue(plan.destinations, plan.destinations.asPlace().isNotEmpty())
            assertTrue("${language.name}: ${plan.title}", DesktopStorage.withoutSample(example).plans.isEmpty())
        }
        val dir = Files.createTempDirectory("ftp_first_trip")
        val controller = DesktopPlannerController(dir.resolve("state.json"), DesktopFirebaseSyncService(dir.resolve("auth.json")))
        val example = controller.uiState.value.activePlan!!
        // A place alone is enough, as on a phone.
        controller.completeOnboarding("ケンジ", "パパ", "avatar_fox", "", "", "淡路島", "")
        val now = controller.uiState.value
        assertEquals(listOf("淡路島"), now.plans.map { it.destinations })
        assertEquals("淡路島", now.activePlan!!.destinations)
        assertEquals(listOf("ケンジ"), now.members.map { it.name })
        assertTrue(now.timeline.isEmpty() && now.checklist.isEmpty())
        val saved = Files.readString(dir.resolve("state.json"))
        assertFalse("nothing of the example is left", example.title in saved)
    }

    @Test
    fun preInstallConfigPreservesPreferencesAndOwnerName() {
        val tempDir = Files.createTempDirectory("ftp_setup_test")
        val statePath = tempDir.resolve("planner_state.json")

        val saved = DesktopStorage.writePreInstallConfig(
            storagePath = statePath,
            language = AppLanguage.JA,
            themeId = ExpressiveThemeId.TAISHO_ROMAN,
            darkMode = true,
            oledBlack = false,
            ownerName = "Kenji",
            includeStarterTrip = false
        )
        assertEquals("ja", saved.prefs.appLanguageCode)
        assertEquals(ExpressiveThemeId.TAISHO_ROMAN, saved.prefs.themeId)
        assertTrue(saved.prefs.isDarkMode)
        assertTrue(saved.prefs.onboardingCompleted)
        assertFalse(saved.plans.isNotEmpty())
        assertEquals("Kenji", saved.members.first().name)
        assertNotNull(DesktopStorage.loadOrCreate(statePath))
    }

    @Test
    fun smokeCheckAndVersionAreConsistent() {
        val gradlePath = generateSequence(java.nio.file.Paths.get("").toAbsolutePath()) { it.parent }
            .map { it.resolve("app/build.gradle.kts") }
            .firstOrNull { Files.isRegularFile(it) }
            ?: error("Could not locate app/build.gradle.kts")
        val gradleText = Files.readString(gradlePath)
        val expectedVersionName = Regex("""(?m)^\s*versionName\s*=\s*"([^"]+)"""")
            .find(gradleText)?.groupValues?.get(1)?.trim()
            ?: error("Could not parse versionName from $gradlePath")
        val expectedVersionCode = Regex("""(?m)^\s*versionCode\s*=\s*([0-9]+)""")
            .find(gradleText)?.groupValues?.get(1)?.toIntOrNull()
            ?: error("Could not parse versionCode from $gradlePath")
        assertEquals(expectedVersionName, AppBuildInfo.APP_VERSION_NAME)
        assertEquals(expectedVersionCode, AppBuildInfo.APP_VERSION_CODE)
        runDesktopSmokeChecks(setupMode = false)
        runDesktopSmokeChecks(setupMode = true)
    }

    @Test
    fun launchFlagsDetectInstallerUninstallerAndPortableModes() {
        val setupByArg = parseDesktopLaunchFlags(arrayOf("--setup", "--smoke-test"))
        assertTrue(setupByArg.setupMode)
        assertFalse(setupByArg.uninstallMode)
        assertTrue(setupByArg.smokeTest)

        val setupBySourceDir = parseDesktopLaunchFlags(arrayOf("--source-dir", "/tmp/pkg"))
        assertTrue(setupBySourceDir.setupMode)
        assertFalse(setupBySourceDir.uninstallMode)
        assertEquals("pkg", setupBySourceDir.sourceDir?.fileName?.toString())

        val setupByExeHint = parseDesktopLaunchFlags(
            args = emptyArray(),
            exePathHint = "C:\\Users\\demo\\Downloads\\FamilyTravelPlannerSetup.exe"
        )
        assertTrue(setupByExeHint.setupMode)
        assertFalse(setupByExeHint.uninstallMode)

        val uninstall = parseDesktopLaunchFlags(arrayOf("--uninstall"))
        assertTrue(uninstall.setupMode)
        assertTrue(uninstall.uninstallMode)

        val portable = parseDesktopLaunchFlags(
            args = emptyArray(),
            exePathHint = "C:\\Program Files\\FamilyTravelPlanner\\FamilyTravelPlanner.exe"
        )
        assertFalse(portable.setupMode)
        assertFalse(portable.uninstallMode)
    }

    @Test
    fun pkceHelperAndFirestoreSyncConfigAreValid() {
        val verifier = DesktopOAuthPkceHelper.generateCodeVerifier()
        assertTrue(verifier.length >= 43)
        assertFalse(verifier.contains("="))
        assertFalse(verifier.contains("+"))
        assertFalse(verifier.contains("/"))

        val challenge1 = DesktopOAuthPkceHelper.generateCodeChallengeS256(verifier)
        val challenge2 = DesktopOAuthPkceHelper.generateCodeChallengeS256(verifier)
        assertEquals(challenge1, challenge2)
        assertEquals(43, challenge1.length)

        val authUrl = DesktopOAuthPkceHelper.buildGoogleAuthorizeUrl(
            clientId = DesktopFirebaseSyncService.DEFAULT_GOOGLE_WEB_CLIENT_ID,
            redirectUri = "http://127.0.0.1:45678/callback",
            state = "state123",
            codeChallenge = challenge1
        )
        assertTrue(authUrl.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))
        assertTrue(authUrl.contains("state=state123"))

        val parsed = DesktopOAuthPkceHelper.parseQueryParams("code=abc%2F123&state=state123")
        assertEquals("abc/123", parsed["code"])
        assertEquals("state123", parsed["state"])

        assertEquals("FAM-AB12CD", DesktopFirebaseSyncService.normalizeFamCode(" ab12cd "))
        assertTrue(DesktopFirebaseSyncService.isValidFamCode("FAM-AB12CD"))
        assertFalse(DesktopFirebaseSyncService.isValidFamCode("INVALID"))
        assertTrue(DesktopFirebaseSyncService.isValidFamCode(DesktopFirebaseSyncService.generateFamCode()))

        val base = DesktopFirebaseSyncService().firestoreBaseUrl()
        assertTrue(base.contains(DesktopFirebaseSyncService.FIREBASE_PROJECT_ID))
        assertTrue(base.contains(DesktopFirebaseSyncService.FIRESTORE_DATABASE_ID))
    }

    @Test
    fun desktopSignInDialogStateAndValidationWorkCleanly() {
        val tempDir = Files.createTempDirectory("ftp_desktop_auth")
        val controller = DesktopPlannerController(
            tempDir.resolve("planner_state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )

        assertTrue(controller.googleAuthState.value.isAvailable)
        assertFalse(controller.googleAuthState.value.isSignedIn)
        assertFalse(controller.showSignInDialog.value)

        controller.requestGoogleSignIn()
        assertTrue(controller.showSignInDialog.value)

        controller.signInWithEmail(" ", "123", createAccount = false)
        var deadline = System.currentTimeMillis() + 3_000L
        while (controller.signInError.value == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertNotNull(controller.signInError.value)

        controller.signInWithGoogleIdToken("   ")
        deadline = System.currentTimeMillis() + 3_000L
        while ((controller.signInError.value == null || controller.googleAuthState.value.isBusy) &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(20)
        }
        assertNotNull(controller.signInError.value)

        controller.dismissSignInDialog()
        assertFalse(controller.showSignInDialog.value)
        assertEquals(null, controller.signInError.value)
    }

    @Test
    fun startingSignInClearsThePreviousErrorBeforeBackgroundWorkRuns() {
        val tempDir = Files.createTempDirectory("ftp_desktop_auth_retry")
        val controller = DesktopPlannerController(
            tempDir.resolve("planner_state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )
        fun waitForFailure() {
            val deadline = System.currentTimeMillis() + 5_000L
            while ((controller.signInError.value == null || controller.googleAuthState.value.isBusy) &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(20)
            }
            assertNotNull(controller.signInError.value)
        }
        controller.signInWithEmail(" ", "123", createAccount = false)
        waitForFailure()

        // Occupy every IO thread, as on a slow machine, so the next attempt cannot start yet.
        val release = CountDownLatch(1)
        val ioThreads = maxOf(64, Runtime.getRuntime().availableProcessors())
        val occupied = CountDownLatch(ioThreads)
        repeat(ioThreads) {
            CoroutineScope(Dispatchers.IO).launch {
                occupied.countDown()
                release.await()
            }
        }
        try {
            assertTrue(occupied.await(10, TimeUnit.SECONDS))
            controller.signInWithGoogleIdToken("   ")
            assertEquals(null, controller.signInError.value)
            assertTrue(controller.googleAuthState.value.isBusy)
        } finally {
            release.countDown()
        }
        waitForFailure()
    }

    @Test
    fun desktopV70FeaturesWorkReliablyOffline() {
        val tempDir = Files.createTempDirectory("ftp_desktop_v70")
        val controller = DesktopPlannerController(
            tempDir.resolve("planner_state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )

        val icsSample = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            DTSTART:20260801T093000
            SUMMARY:Tokyo Tower
            LOCATION:Minato-ku
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val beforeCount = controller.uiState.value.timeline.size
        controller.importExternalFileContent("itinerary.ics", icsSample, null)
        assertEquals(beforeCount + 1, controller.uiState.value.timeline.size)

        val imported = controller.uiState.value.timeline.first { it.activity == "Tokyo Tower" }
        controller.reorderTimelineItem(imported.id, imported.day, 0)
        assertEquals(1, controller.uiState.value.timeline.find { it.id == imported.id }?.sortOrder)

        controller.shiftRemainingTimelineToday(imported.day, 0, 15)
        assertTrue(controller.uiState.value.timeline.any { it.id == imported.id && it.time == "09:45" })

        controller.sendFamilyCheckIn(CheckInStateCode.ARRIVED, "Reached lobby", "Kyoto Station")
        assertTrue(controller.familyNotificationFeed.value.isNotEmpty())
        controller.markFamilyAlertsRead()
        assertEquals(0, controller.unreadFamilyAlertCount.value)

        val (itinerarySummary, proposals) = DesktopAiAndUpdateService.parseStructuredItineraryJson(
            """{"summary":"Kyoto Plan","items":[{"type":"ADD_TIMELINE","day":1,"time":"10:00","title":"Kiyomizu-dera","note":"Morning visit"}]}"""
        )
        assertEquals("Kyoto Plan", itinerarySummary)
        assertEquals(1, proposals.size)

        val (ocrSummary, expenseProposal) = DesktopAiAndUpdateService.parseReceiptOcrJson(
            """{"merchant":"Kyoto Ekiben","totalAmount":1450,"category":"Dining","summary":"Bento"}"""
        )
        assertEquals("Bento", ocrSummary)
        assertEquals(1450L, expenseProposal.amount)
        assertEquals("飲食", expenseProposal.category)

        // Headless-safe SystemTray query must never throw in CI
        DesktopSystemTray.isSupportedSafe()
    }

    @Test
    fun settlementCalculatorSplitsOddAmountsWithoutNegativeRemainder() {
        val members = listOf(
            com.example.data.models.Member(code = "m1", name = "Alice"),
            com.example.data.models.Member(code = "m2", name = "Bob"),
            com.example.data.models.Member(code = "m3", name = "Carol")
        )
        val expenses = listOf(
            com.example.data.models.ExpenseRecord(
                id = 1,
                travelId = 1,
                title = "Lunch",
                amount = 1000L,
                paidByMember = "Alice",
                splitForMembers = "全員"
            )
        )
        val summary = SettlementCalculator.compute(expenses, members)
        assertEquals(1000L, summary.totalExpense)
        assertEquals(334L, summary.memberTargetMap["Alice"])
        assertEquals(333L, summary.memberTargetMap["Bob"])
        assertEquals(333L, summary.memberTargetMap["Carol"])
        assertEquals(0L, summary.memberBalanceMap.values.sum())
    }

    @Test
    fun desktopHttpServerServesAndStopsCleanlyAndRefinesBookletOffline() = kotlinx.coroutines.runBlocking {
        val tempDir = Files.createTempDirectory("ftp_desktop_http")
        val controller = DesktopPlannerController(
            tempDir.resolve("planner_state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )
        val server = DesktopShioriHttpServer {
            DesktopStorage.loadOrCreate(tempDir.resolve("planner_state.json"))
        }
        val baseUrl = server.start()
        try {
            assertTrue(server.isRunning)
            val bare = baseUrl.substringBefore("/?")
            val health = java.net.URI("$bare/api/health").toURL().readText()
            assertTrue(health.contains("\"ok\":true"))
            fun ask(url: String, cookie: String? = null) = (java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection).apply { cookie?.let { setRequestProperty("Cookie", it) } }
            val family = ask(baseUrl)
            assertTrue(family.inputStream.bufferedReader().readText().contains("<html"))
            val key = family.getHeaderField("Set-Cookie").substringBefore(';')
            assertEquals("the page goes on without the key in its address", 200, ask("$bare/", key).responseCode)
            // A stranger in the same hotel Wi-Fi.
            listOf("$bare/", "$bare/?k=000000000000", "$bare/?k=", "$bare/api/desktop-snapshot").forEach { assertEquals(it, 403, ask(it).responseCode) }
            assertEquals(403, ask("$bare/", "tabi_key=").responseCode)
        } finally {
            server.stop()
        }
        assertFalse(server.isRunning)

        val generated = controller.generateAiCodedShiori("Family Resort", com.example.service.shiori.ShioriPaperSize.A4_PORTRAIT, false)
        assertTrue(generated.html.contains("Family Resort"))
        val refined = controller.refineAiCodedShiori(generated.html, "compact dark layout")
        assertTrue(refined.html.contains("refined-note-banner"))
        assertTrue(refined.html.contains("compact dark layout"))
    }

    @Test
    fun theButtonsOfThePageOnTheWifiWorkWhenAComputerServesIt() {
        val dir = Files.createTempDirectory("ftp_desktop_page")
        val controller = DesktopPlannerController(dir.resolve("state.json"), DesktopFirebaseSyncService(dir.resolve("auth_session.json")))
        controller.toggleShioriServer()
        try {
            val address = controller.shioriServerUrl.value
            val bare = address.substringBefore("/?")
            val cookie = "tabi_key=" + address.substringAfter("k=")
            fun ask(path: String, form: Map<String, String>? = null): Pair<Int, String> {
                val line = (java.net.URI(bare + path).toURL().openConnection() as java.net.HttpURLConnection)
                line.setRequestProperty("Cookie", cookie)
                if (form != null) {
                    line.requestMethod = "POST"
                    line.doOutput = true
                    line.setRequestProperty("Content-Type", "application/json")
                    line.outputStream.use { it.write((form.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":\"$v\"" }).toByteArray()) }
                }
                return line.responseCode to (if (line.responseCode < 400) line.inputStream else line.errorStream).bufferedReader().readText()
            }
            fun now() = controller.uiState.value
            val page = ask("/").second
            val before = Regex("\"version\":(\\d+)").find(ask("/api/version").second)!!.groupValues[1].toInt()

            assertEquals(200, ask("/api/add-checklist", mapOf("name" to "水族館の前売り券")).first)
            val thing = now().checklist.single { it.name == "水族館の前売り券" }
            ask("/api/toggle-checklist?id=${thing.id}")
            assertTrue(now().checklist.single { it.id == thing.id }.isChecked)
            ask("/api/add-timeline", mapOf("day" to "1", "time" to "09:40", "activity" to "観覧車"))
            val stop = now().timeline.single { it.activity == "観覧車" }
            assertEquals("09:40", stop.time)
            ask("/api/edit-timeline", mapOf("id" to "${stop.id}", "time" to "10:20"))
            assertEquals("10:20", now().timeline.single { it.id == stop.id }.time)
            ask("/api/undo-timeline")
            assertEquals("09:40", now().timeline.single { it.activity == "観覧車" }.time)
            ask("/api/add-expense", mapOf("title" to "昼ごはん", "amount" to "3200"))
            assertEquals(3200L, now().expenses.single { it.title == "昼ごはん" }.amount)
            ask("/api/update-settings?darkMode=1")
            assertTrue(now().prefs.isDarkMode)
            assertTrue("open pages must hear of it", Regex("\"version\":(\\d+)").find(ask("/api/version").second)!!.groupValues[1].toInt() > before)
            assertTrue("観覧車" in ask("/").second)
            assertEquals(404, ask("/api/no-such-thing").first)

            // Every other address that stands on the page is known. What asks the internet or takes the trip away is left out.
            val left = Regex("/api/(live|ai-|import|delete-plan|desktop|health)")
            val all = Regex("/api/[a-z-]+(\\.[a-z]+)?").findAll(page).map { it.value }.toSortedSet().filterNot { left.containsMatchIn(it) }
            assertTrue("only ${all.size} addresses found", all.size > 50)
            assertEquals(emptyList<String>(), all.filter { ask(it).first == 404 })

            // A whole trip put in from the page, and what the page then looks like, to be looked at.
            ask("/api/create-plan", mapOf("title" to "横浜 花博", "destination" to "横浜", "days" to "1泊2日", "transport" to "夜行バス・新幹線", "startDate" to "2027-08-06", "homeLocation" to "大阪"))
            assertEquals("横浜 花博", now().activePlan?.title)
            listOf(
                Triple("1", "22:30", "夜行バス 大阪駅発"), Triple("2", "06:40", "横浜駅に到着・朝ごはん"), Triple("2", "09:30", "GREEN×EXPO 2027"),
                Triple("2", "18:00", "ホテルにチェックイン"), Triple("3", "10:00", "カップヌードルミュージアム"), Triple("3", "17:30", "新幹線 新横浜発")
            ).forEach { (day, time, what) -> ask("/api/add-timeline", mapOf("day" to day, "time" to time, "activity" to what)) }
            assertEquals(6, now().timeline.size)
            listOf("入場券", "着替え", "モバイルバッテリー").forEach { ask("/api/add-checklist", mapOf("name" to it)) }
            ask("/api/add-food", mapOf("restaurant" to "中華街でお昼", "day" to "2", "time" to "12:30", "cost" to "6000"))
            ask("/api/add-wish", mapOf("name" to "赤レンガ倉庫", "area" to "みなとみらい"))
            ask("/api/add-expense", mapOf("title" to "夜行バス", "amount" to "21000", "category" to "交通"))
            ask("/api/update-settings?darkMode=0&appLanguage=ja")
            java.io.File("build/ui-page").apply { mkdirs() }.resolve("page.html").writeText(ask("/").second)
        } finally {
            controller.toggleShioriServer()
        }
    }

    @Test
    fun boundedDesktopMembersJsonAlwaysProducesValidJson() {
        val huge = (1..80).map { idx ->
            com.example.service.FamilyGroupMemberUi(
                uid = "uid_$idx",
                name = "DesktopMember_$idx",
                role = "Family",
                avatar = "avatar_fox",
                checkInState = "SAFE",
                checkInNote = "Extra note ".repeat(8),
                checkInArea = "Hakone Station $idx",
                checkInAtMs = 1_700_000_000_000L + idx
            )
        }
        val encoded = DesktopFirebaseSyncService.encodeBoundedMembersJson(huge)
        assertTrue(encoded.length <= 11900)
        val decoded = DesktopFirebaseSyncService.jsonCodec
            .decodeFromString<List<com.example.service.FamilyGroupMemberUi>>(encoded)
        assertTrue(decoded.isNotEmpty())
        assertEquals("uid_80", decoded.last().uid)
    }

    @Test
    fun geminiModelSwitchingAndQuickDataUpdateManifestWork() {
        assertEquals("gemini-helium", com.example.service.AiPresetsCatalog.DEFAULT_MODEL)
        assertEquals("gemini-4-hydrogen", com.example.service.AiPresetsCatalog.HYDROGEN_MODEL)
        assertEquals("gemini-helium", com.example.service.AiPresetsCatalog.normalizeModelName(""))
        assertEquals("gemini-helium", com.example.service.AiPresetsCatalog.normalizeModelName("gemini-helium"))
        assertEquals("gemini-4-hydrogen", com.example.service.AiPresetsCatalog.normalizeModelName("gemini-4-hydrogen"))
        assertEquals("gemini-helium", com.example.service.AiPresetsCatalog.normalizeModelName("gemini-3.5-flash-lite"))
        assertEquals("Gemini Helium", com.example.service.AiPresetsCatalog.displayNameFor("gemini-helium"))
        assertEquals("Gemini 4 Hydrogen", com.example.service.AiPresetsCatalog.displayNameFor("gemini-4-hydrogen"))

        val sampleJson = """
            {
              "schemaVersion": 1,
              "dataRevision": "2026.12.21.1",
              "defaultAiModel": "gemini-helium",
              "supportedAiModels": ["gemini-helium", "gemini-4-hydrogen"],
              "noticeJa": "テスト更新",
              "noticeEn": "Test update"
            }
        """.trimIndent()
        val parsed = com.example.service.QuickDataUpdateService.parseManifest(sampleJson)
        assertNotNull(parsed)
        assertEquals("2026.12.21.1", parsed!!.dataRevision)
        assertEquals("テスト更新", parsed.localizedNotice(AppLanguage.JA))
        assertEquals("Test update", parsed.localizedNotice(AppLanguage.EN))
        assertTrue(com.example.service.QuickDataUpdateService.isNewerOrDifferentRevision("bundled", "2026.12.21.1"))
        assertFalse(com.example.service.QuickDataUpdateService.isNewerOrDifferentRevision("2026.12.21.1", "2026.12.21.1"))
        assertEquals("1.5 KB", com.example.service.QuickDataUpdateService.formatBytes(1536L))
    }
}
