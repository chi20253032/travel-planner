package com.example.desktop

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.InetSocketAddress
import java.nio.file.Files
import java.time.Instant
import java.util.Base64
import java.util.TreeMap
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue

/**
 * Runs two PCs against one cloud. By default the cloud is the small stand-in below; set FIRESTORE_TEST_ORIGIN
 * (for example http://127.0.0.1:8085) to run the same tests on the Firestore emulator with firestore.rules.
 */
class DesktopCloudSyncTest {
    private val fake = if (System.getenv("FIRESTORE_TEST_ORIGIN") == null) FakeFirestore() else null
    private val origin = System.getenv("FIRESTORE_TEST_ORIGIN") ?: fake!!.origin

    @After
    fun stop() {
        fake?.stop()
    }

    private inner class Pc(val uid: String) {
        private val dir = Files.createTempDirectory("ftp_sync_$uid")
        val service: DesktopFirebaseSyncService

        init {
            fun b64(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            val now = System.currentTimeMillis() / 1000
            val token = b64("""{"alg":"none","typ":"JWT"}""") + "." + b64(
                """{"sub":"$uid","user_id":"$uid","aud":"${DesktopFirebaseSyncService.FIREBASE_PROJECT_ID}",""" +
                    """"iss":"https://securetoken.google.com/${DesktopFirebaseSyncService.FIREBASE_PROJECT_ID}",""" +
                    """"iat":$now,"auth_time":$now,"exp":${now + 3600},"firebase":{"sign_in_provider":"google.com"}}"""
            ) + "."
            val session = dir.resolve("session.json")
            Files.writeString(
                session,
                Json.encodeToString(
                    DesktopAuthSession(
                        uid = uid, displayName = uid, idToken = token, refreshToken = "r",
                        expiresAtEpochMs = System.currentTimeMillis() + 3_000_000
                    )
                )
            )
            service = DesktopFirebaseSyncService(session, origin)
        }

        var app = DesktopPlannerController(dir.resolve("state.json"), service)

        fun restart() {
            app.close()
            app = DesktopPlannerController(dir.resolve("state.json"), service)
        }

        fun rooms(title: String): List<String> = DesktopStorage.loadOrCreate(dir.resolve("state.json")).let { st ->
            val trip = st.plans.find { it.title == title }?.id
            st.roomAllocations.filter { it.travelId == trip }.map { it.roomNumber }
        }

        fun open(title: String) = app.selectPlan(app.uiState.value.plans.single { it.title == title }.id)
    }

    private fun until(what: String, seconds: Int = 25, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Timed out waiting for: $what")
            Thread.sleep(50)
        }
    }

    /** Papa shares a trip, and mama joins afterwards. */
    private fun family(): Triple<Pc, Pc, String> {
        val papa = Pc("papa")
        val title = "家族旅行 ${System.nanoTime()}"
        papa.app.updateTravelPlan(papa.app.uiState.value.activePlan!!.copy(title = title))
        papa.app.createFamilyGroup("家族")
        until("group") { papa.app.activeFamilyGroup.value != null && !papa.app.isFamilySyncBusy.value }
        val mama = Pc("mama")
        mama.app.redeemInviteCode(papa.app.activeFamilyGroup.value!!.inviteCode)
        until("late joiner sees the trip") { mama.app.uiState.value.plans.any { it.title == title } }
        mama.open(title)
        return Triple(papa, mama, title)
    }

    @Test
    fun editsTravelBothWaysAndConflictsAsk() {
        val (papa, mama, title) = family()
        papa.app.addRoomAllocation("P1", "", "papa", "")
        until("papa's room at mama's") { "P1" in mama.rooms(title) }
        mama.app.addRoomAllocation("M1", "", "mama", "")
        until("mama's room at papa's") { "M1" in papa.rooms(title) }

        // Both add something before either has heard from the other: the two edits are combined.
        papa.app.addRoomAllocation("P2", "", "papa", "")
        mama.app.addRoomAllocation("M2", "", "mama", "")
        val four = setOf("P1", "M1", "P2", "M2")
        until("both rooms on both PCs") { papa.rooms(title).toSet() == four && mama.rooms(title).toSet() == four }
        assertTrue((papa.app.pendingSyncConflicts.value + mama.app.pendingSyncConflicts.value).isEmpty())

        // Both change the same thing: whoever is second is asked, nothing is lost. Neither hears from the other in
        // between, however slow this computer is: who knows of a change and makes another is not asked.
        fake?.trouble = { Trouble.REFUSED }
        listOf(papa, mama).forEach { pc ->
            val room = pc.app.uiState.value.roomAllocations.single { it.roomNumber == "P1" }
            pc.app.updateRoomAllocation(room, room.copy(members = "${pc.uid} 変更"))
        }
        fake?.trouble = { Trouble.NONE }
        until("a question on one PC") {
            papa.app.pendingSyncConflicts.value.size + mama.app.pendingSyncConflicts.value.size == 1
        }
        val asked = if (papa.app.pendingSyncConflicts.value.isNotEmpty()) papa else mama
        asked.app.resolveSyncConflictMergeBoth(asked.app.pendingSyncConflicts.value.single())
        until("both PCs hold every room") {
            listOf(papa, mama).all { pc ->
                val rooms = pc.app.uiState.value.roomAllocations
                rooms.map { it.roomNumber }.containsAll(four) && rooms.map { it.members }.containsAll(listOf("papa 変更", "mama 変更"))
            }
        }
        papa.app.close()
        mama.app.close()
    }

    /** Needs the real protocol, so it only runs against the emulator. */
    @Test
    fun changesArriveOverTheRealtimeChannel() {
        assumeTrue(fake == null)
        val (papa, mama, title) = family()
        until("realtime channel") { papa.app.isRealtimeLive && mama.app.isRealtimeLive }
        Thread.sleep(2_000)
        val times = (1..5).map { i ->
            val start = System.nanoTime()
            papa.app.addRoomAllocation("RT$i", "", "papa", "")
            until("room $i") { "RT$i" in mama.rooms(title) }
            (System.nanoTime() - start) / 1_000_000
        }
        println("REALTIME ms: $times")
        assertTrue("$times", times.max() < 2_500)
        papa.app.sendFamilyGroupChat("着いたよ", isImportant = false)
        until("chat", seconds = 5) { mama.app.familyChatMessages.value.lastOrNull()?.text == "着いたよ" }
        papa.app.close()
        mama.app.close()
    }

    @Test
    fun settingsDoNotPushTripsAndEditsSurviveARestart() {
        val (papa, mama, title) = family()
        val code = papa.app.activeFamilyGroup.value!!.inviteCode
        fun version() = runBlocking { papa.service.listGroupSyncHeads(code).getOrThrow().single().version }
        until("first sync settled") { papa.app.uiState.value.activePlan?.title == title }
        val before = version()
        papa.app.setDarkMode(!papa.app.uiState.value.prefs.isDarkMode)
        Thread.sleep(1_500)
        assertEquals("a theme change is not a trip edit", before, version())

        papa.app.addRoomAllocation("R1", "", "papa", "")
        papa.restart()
        until("edit sent after restart") { "R1" in mama.rooms(title) }
        assertTrue("R1" in papa.rooms(title))
        papa.app.close()
        mama.app.close()
    }

    /** Three PCs keep editing while the network drops requests, loses answers and stalls. */
    @Test
    fun threePcsOnABadNetworkEndUpTheSame() {
        val cloud = fake ?: return
        val (papa, mama, title) = family()
        val kid = Pc("kid")
        kid.app.redeemInviteCode(papa.app.activeFamilyGroup.value!!.inviteCode)
        until("third PC sees the trip") { kid.app.uiState.value.plans.any { it.title == title } }
        kid.open(title)
        val pcs = listOf(papa, mama, kid)
        val r = kotlin.random.Random(25)
        // What each PC did to its own rows, room number => note.
        val expected = pcs.associate { it.uid to java.util.TreeMap<String, String>() }
        fun notes(pc: Pc) = pc.app.uiState.value.roomAllocations.filter { "-" in it.roomNumber }.associate { it.roomNumber to it.note }

        repeat(5) { round ->
            cloud.trouble = { path ->
                when (synchronized(r) { r.nextInt(100) }) {
                    in 0..19 -> Trouble.REFUSED
                    in 20..34 -> if (path.endsWith(":commit")) Trouble.ANSWER_LOST else Trouble.NONE
                    in 35..54 -> Trouble.SLOW
                    else -> Trouble.NONE
                }
            }
            repeat(12) { step ->
                val pc = pcs[synchronized(r) { r.nextInt(3) }]
                val mine = expected.getValue(pc.uid)
                val key = mine.keys.elementAtOrNull(synchronized(r) { r.nextInt(8) })
                val room = pc.app.uiState.value.roomAllocations.find { it.roomNumber == key }
                if (key == null) {
                    val number = "${pc.uid}-$round-$step"
                    mine[number] = ""
                    pc.app.addRoomAllocation(number, "", pc.uid + step, "")
                } else {
                    assertTrue("${pc.uid} lost its own $key", room != null)
                    if (synchronized(r) { r.nextInt(3) } == 0) {
                        mine.remove(key)
                        pc.app.deleteRoomAllocation(room!!)
                    } else {
                        mine[key] = "n$round-$step"
                        pc.app.updateRoomAllocation(room!!, room.copy(note = mine[key]!!))
                    }
                }
                Thread.sleep(synchronized(r) { r.nextLong(0, 400) })
            }
            if (round == 3) kid.restart().also { kid.open(title) }
        }
        cloud.trouble = { Trouble.NONE }
        val all = expected.values.fold(emptyMap<String, String>()) { sum, one -> sum + one }
        try {
            until("everyone has the same", seconds = 40) { pcs.all { notes(it) == all } }
        } catch (e: AssertionError) {
            throw AssertionError("expected $all\n" + pcs.joinToString("\n") { "${it.uid} ${notes(it).toSortedMap()} asked ${it.app.pendingSyncConflicts.value}" }, e)
        }
        assertTrue("nobody touched another's rows", pcs.all { it.app.pendingSyncConflicts.value.isEmpty() })
        pcs.forEach { it.app.close() }
    }

    @Test
    fun chatShowsTheNewestMessages(): Unit = runBlocking {
        val (papa, mama, _) = family()
        val code = papa.app.activeFamilyGroup.value!!.inviteCode
        val group = papa.service.fetchFamilyGroup(code).getOrThrow()!!
        repeat(43) { papa.service.sendFamilyChatMessage(group, "papa", "chat", "m$it").getOrThrow() }
        val texts = papa.service.listFamilyChat(code).getOrThrow().map { it.text }
        assertEquals((3..42).map { "m$it" }, texts)
        until("newest message at mama's") { mama.app.familyChatMessages.value.lastOrNull()?.text == "m42" }
        papa.app.close()
        mama.app.close()
    }

    @Test
    fun backupCanBeCreatedAndReplaced(): Unit = runBlocking {
        val pc = Pc("backup_${System.nanoTime()}")
        listOf(1L, 2L).forEach { at ->
            pc.service.saveFullUserBackup(DesktopFullBackupBundle(backedUpAt = at), "1.0").getOrThrow()
            assertEquals(at, pc.service.fetchFullUserBackup().getOrThrow()?.backedUpAt)
        }
        pc.app.close()
    }
}

private enum class Trouble { NONE, REFUSED, ANSWER_LOST, SLOW }

/** The few Firestore REST calls the app makes: get, runQuery by member, and commit with preconditions. */
private class FakeFirestore {
    private val docs = TreeMap<String, JsonObject>()
    private var clock = Instant.now()
    private val pool = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    @Volatile
    var trouble: (path: String) -> Trouble = { Trouble.NONE }
    val origin: String get() = "http://127.0.0.1:${server.address.port}"

    init {
        server.executor = pool
        server.createContext("/v1/") { ex ->
            val path = ex.requestURI.path.removePrefix("/v1/")
            val body = ex.requestBody.readBytes().decodeToString()
            val now = trouble(path)
            if (now == Trouble.SLOW) Thread.sleep(700)
            val (code, answer) = if (now == Trouble.REFUSED) 503 to JsonObject(emptyMap()) else synchronized(docs) {
                when {
                    path.endsWith(":commit") -> commit(Json.parseToJsonElement(body).jsonObject)
                    path.endsWith(":runQuery") -> 200 to query(path.removeSuffix(":runQuery"), Json.parseToJsonElement(body).jsonObject)
                    else -> docs[path]?.let { 200 to it } ?: (404 to JsonObject(emptyMap()))
                }
            }
            if (now == Trouble.ANSWER_LOST) return@createContext ex.close()
            val bytes = answer.toString().toByteArray()
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    fun stop() {
        server.stop(0)
        pool.shutdownNow()
    }

    private fun commit(body: JsonObject): Pair<Int, JsonElement> {
        val write = body["writes"]!!.jsonArray.single().jsonObject
        val update = write["update"]!!.jsonObject
        val name = update["name"]!!.jsonPrimitive.content
        val old = docs[name]
        val condition = write["currentDocument"]!!.jsonObject
        val met = condition["updateTime"]?.let { it == old?.get("updateTime") }
            ?: (condition["exists"]!!.jsonPrimitive.content.toBoolean() == (old != null))
        if (!met) return 409 to JsonObject(emptyMap())
        clock = clock.plusMillis(1)
        val now = JsonPrimitive(clock.toString())
        val stamps = write["updateTransforms"]?.jsonArray.orEmpty().associate {
            it.jsonObject["fieldPath"]!!.jsonPrimitive.content to JsonObject(mapOf("timestampValue" to now))
        }
        val fields = old?.get("fields")?.jsonObject.orEmpty() + update["fields"]!!.jsonObject + stamps
        docs[name] = JsonObject(mapOf("name" to JsonPrimitive(name), "fields" to JsonObject(fields), "updateTime" to now))
        return 200 to JsonObject(emptyMap())
    }

    private fun query(parent: String, body: JsonObject): JsonArray {
        val q = body["structuredQuery"]!!.jsonObject
        val collection = q["from"]!!.jsonArray.single().jsonObject["collectionId"]!!.jsonPrimitive.content
        val uid = q["where"]!!.jsonObject["fieldFilter"]!!.jsonObject["value"]!!
        val prefix = "$parent/$collection/"
        fun field(doc: JsonObject, key: String) = doc["fields"]!!.jsonObject[key]?.jsonObject
        var found = docs.values.filter { doc ->
            val name = doc["name"]!!.jsonPrimitive.content
            name.startsWith(prefix) && '/' !in name.removePrefix(prefix) &&
                field(doc, "memberUids")!!["arrayValue"]!!.jsonObject["values"]!!.jsonArray.contains(uid)
        }
        q["orderBy"]?.jsonArray?.single()?.jsonObject?.let { order ->
            found = found.sortedBy { Instant.parse(field(it, "createdAt")!!["timestampValue"]!!.jsonPrimitive.content) }
            if (order["direction"]!!.jsonPrimitive.content == "DESCENDING") found = found.reversed()
        }
        q["limit"]?.let { found = found.take(it.jsonPrimitive.content.toInt()) }
        return JsonArray(found.map { JsonObject(mapOf("document" to it)) })
    }
}
