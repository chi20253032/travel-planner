package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.TravelDao
import com.example.data.db.AppDatabase
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.TravelPlan
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FamilySyncStateDoc
import com.example.data.sync.FamilySyncTripPayload
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.data.sync.StaleSyncException
import com.example.service.web.ShioriSyncBridge
import com.example.ui.viewmodel.TravelViewModel
import com.example.ui.viewmodel.mergeWithRemote
import com.example.ui.viewmodel.semanticDigestOf
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.IOException
import java.util.TreeMap
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncSafetyTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dao: TravelDao = AppDatabase.getDatabase(app).travelDao()
    private val code = "FAM-ABC234"

    /** CI builds contain Firebase settings and local ones may not; the ViewModel starts more observers with them. */
    @Before
    fun startFirebaseLikeARealBuild() {
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("test").setProjectId("test").build()
            )
        }
    }

    /** Stands in for the cloud: refuses a push that was not built on its newest version. */
    private inner class Cloud(val plan: TravelPlan) {
        var doc = doc(FamilySyncTripPayload(plan = plan), 3)
        var offline = false
        val accepted = mutableListOf<FamilySyncTripPayload>()

        fun doc(payload: FamilySyncTripPayload, version: Int, uid: String = "mama") = FamilySyncStateDoc(
            id = "plan_${plan.syncId}", groupCode = code, memberUids = listOf("me", "mama"), tripTitle = plan.title,
            payloadJson = FirestoreFamilySyncRepository.encodeSyncPayload(payload), version = version,
            updatedByUid = uid, updatedByName = uid
        )

        fun push(payload: FamilySyncTripPayload, nextVersion: Int): Result<Int> {
            if (offline) return Result.failure(IOException("offline"))
            if (doc.version >= nextVersion) return Result.failure(StaleSyncException(doc))
            doc = doc(payload, nextVersion, "me")
            accepted += payload
            return Result.success(nextVersion)
        }
    }

    private suspend fun until(what: String, condition: suspend () -> Boolean) = try {
        withTimeout(8_000) {
            while (!condition()) {
                ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
                delay(10)
            }
        }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        throw AssertionError("Timed out waiting for: $what", e)
    }

    /** The phone may be busy with its own push on the main thread, which only moves on when the looper does. */
    private suspend fun TravelViewModel.hear(doc: FamilySyncStateDoc) = coroutineScope {
        val hearing = launch { handleIncomingRemoteSyncDoc(doc) }
        until("the news is taken in") { hearing.isCompleted }
    }

    private suspend fun settle() = repeat(40) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        delay(10)
    }

    private suspend fun openSharedTrip(syncId: String): Triple<TravelViewModel, Cloud, Int> {
        val plan = TravelPlan(
            title = "同期テスト $syncId", destinations = "箱根", year = "2026", days = "2日間", transport = "", accommodation = "",
            reservationStatus = "", memo = "最初のメモ", syncId = syncId
        )
        val id = dao.insertTravelPlan(plan).toInt()
        val vm = TravelViewModel(app)
        val cloud = Cloud(plan)
        vm.setAuthStateForTest("me", "自分")
        vm.setActiveFamilyGroupForTest(FamilyGroupDoc(id = code, inviteCode = code, memberUids = listOf("me", "mama")))
        vm.pushTransportForTest = { payload, version -> cloud.push(payload, version) }
        vm.selectPlan(id)
        until("trip open") { vm.uiState.value.activePlan?.id == id }
        vm.handleIncomingRemoteSyncDoc(cloud.doc)
        return Triple(vm, cloud, id)
    }

    @Test
    fun editsOfDifferentPartsAreMergedAndTheMergeReachesTheCloud(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("merge")
        // Mama adds a restaurant; this phone has not heard of it when it sends its own edit.
        cloud.doc = cloud.doc(
            FamilySyncTripPayload(
                plan = cloud.plan,
                foodPlans = listOf(FoodPlan(id = 1, travelId = 0, day = 1, mealType = "昼食", restaurantName = "そば処"))
            ), 4
        )
        vm.addChecklistItem("日焼け止め")
        until("merged push") { cloud.accepted.isNotEmpty() }
        val sent = cloud.accepted.last()
        assertTrue(sent.checklist.any { it.name == "日焼け止め" })
        assertTrue("Mama's edit must survive", sent.foodPlans.any { it.restaurantName == "そば処" })
        assertEquals(5, cloud.doc.version)
        assertTrue(dao.getFoodPlansForTravel(id).first().any { it.restaurantName == "そば処" })
        until("nothing left to send") { vm.dirtyPlanSyncIds.value.isEmpty() }
    }

    @Test
    fun conflictingEditIsNeverOverwrittenBeforeTheUserDecides(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("conflict")
        cloud.doc = cloud.doc(FamilySyncTripPayload(plan = cloud.plan.copy(memo = "ママのメモ")), 4)
        suspend fun edit(memo: String) {
            vm.updateTravelPlan(dao.getTravelPlanById(id).first()!!.copy(memo = memo))
            until("edit saved") { dao.getTravelPlanById(id).first()?.memo == memo }
        }
        edit("自分のメモ")
        until("question shown") { vm.pendingSyncConflicts.value.size == 1 }
        settle()
        assertTrue(cloud.accepted.isEmpty())

        vm.dismissSyncConflict(vm.pendingSyncConflicts.value.single())
        settle()
        assertTrue("Deciding later must not send anything", cloud.accepted.isEmpty())

        edit("自分のメモ2")
        until("asked again") { vm.pendingSyncConflicts.value.size == 1 }
        assertTrue(cloud.accepted.isEmpty())

        vm.resolveSyncConflictKeepLocal(vm.pendingSyncConflicts.value.single())
        until("chosen version sent") { cloud.accepted.isNotEmpty() }
        assertEquals("自分のメモ2", cloud.accepted.single().plan.memo)
        assertEquals(5, cloud.doc.version)
    }

    @Test
    fun offlineEditIsRememberedAndSentAfterALongOutage(): Unit = runBlocking {
        val (vm, cloud, _) = openSharedTrip("offline")
        cloud.offline = true
        vm.addChecklistItem("雨具")
        until("edit marked unsent") { ShioriSyncBridge.getUnsyncedTrips(app, code) == setOf("offline") }
        // Longer than the four retries that used to be the limit.
        repeat(100) {
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            delay(5)
        }
        assertEquals(setOf("offline"), ShioriSyncBridge.getUnsyncedTrips(app, code))
        cloud.offline = false
        withTimeout(8_000) {
            while (cloud.accepted.isEmpty()) {
                ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
                delay(10)
            }
        }
        assertTrue(cloud.accepted.last().checklist.any { it.name == "雨具" })
        until("mark cleared") { ShioriSyncBridge.getUnsyncedTrips(app, code).isEmpty() }
    }

    @Test
    fun bothAddToTheSameListAndTheAppWasRestartedInBetween(): Unit = runBlocking {
        val (first, cloud, id) = openSharedTrip("restart")
        cloud.offline = true
        first.addChecklistItem("帽子")
        until("edit marked unsent") { "restart" in ShioriSyncBridge.getUnsyncedTrips(app, code) }
        until("item saved") { dao.getChecklistForTravel(id).first().isNotEmpty() }
        until("base saved") { java.io.File(app.filesDir, "sync_base").list().orEmpty().any { "restart" in it && it.endsWith(".json") } }
        first.pushTransportForTest = { _, _ -> Result.failure(IOException("closed")) }

        val second = TravelViewModel(app)
        second.setAuthStateForTest("me", "自分")
        second.pushTransportForTest = { payload, version -> cloud.push(payload, version) }
        second.setActiveFamilyGroupForTest(FamilyGroupDoc(id = code, inviteCode = code, memberUids = listOf("me", "mama")))
        second.selectPlan(id)
        until("still marked") { "restart" in second.dirtyPlanSyncIds.value }
        cloud.offline = false
        cloud.doc = cloud.doc(
            FamilySyncTripPayload(plan = cloud.plan, checklist = listOf(ChecklistItem(id = 1, travelId = 0, name = "水筒"))), 4
        )
        second.handleIncomingRemoteSyncDoc(cloud.doc)
        until("both items sent") { cloud.doc.version > 4 }
        assertEquals(setOf("帽子", "水筒"), cloud.accepted.last().checklist.map { it.name }.toSet())
        assertTrue("nobody has to choose", second.pendingSyncConflicts.value.isEmpty())
    }

    @Test
    fun aVersionHeardTwiceDoesNotForgetWhatWasSentAfterIt(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("twice")
        suspend fun note(text: String) {
            val room = dao.getRoomAllocationsForTravel(id).first().single()
            vm.updateRoomAllocation(room, room.copy(note = text))
            until("edit saved") { dao.getRoomAllocationsForTravel(id).first().single().note == text }
        }
        vm.addRoomAllocation("101", "", "自分", "")
        until("sent") { cloud.accepted.isNotEmpty() && vm.dirtyPlanSyncIds.value.isEmpty() }
        val first = cloud.doc

        // The next one arrives in the cloud, but its answer is lost, and then the first is told once more.
        vm.pushTransportForTest = { payload, version ->
            cloud.push(payload, version)
            Result.failure(IOException("answer lost"))
        }
        note("海側")
        until("in the cloud") { cloud.doc.version == first.version + 1 }
        vm.hear(first)
        note("山側")
        val built = FirestoreFamilySyncRepository.decodeSyncPayload(cloud.doc.payloadJson)!!
        val byMama = built.copy(
            clientDeviceId = "device_mama", mutationToken = "mama-1", builtOn = built.builtOn + built.mutationToken,
            checklist = listOf(ChecklistItem(id = 1, travelId = 0, name = "水筒"))
        )
        vm.pushTransportForTest = { payload, version -> cloud.push(payload, version) }
        cloud.doc = cloud.doc(byMama, cloud.doc.version + 1)
        vm.hear(cloud.doc)
        assertTrue("nobody has to choose", vm.pendingSyncConflicts.value.isEmpty())
        until("both sent") { cloud.accepted.last().let { sent -> sent.checklist.size == 1 && sent.roomAllocations.single().note == "山側" } }
    }

    @Test
    fun whatWasDeletedDuringALongOutageStaysDeleted(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("outage")
        suspend fun rooms() = dao.getRoomAllocationsForTravel(id).first()
        vm.pushTransportForTest = { payload, version ->
            cloud.push(payload, version)
            Result.failure(IOException("answer lost"))
        }
        vm.addRoomAllocation("101", "", "自分", "")
        until("in the cloud") { cloud.accepted.isNotEmpty() }
        val landed = cloud.accepted.last()
        vm.pushTransportForTest = { _, _ -> Result.failure(IOException("offline")) }
        repeat(12) { n ->
            vm.addRoomAllocation("2$n", "", "家族", "")
            until("added") { rooms().any { it.roomNumber == "2$n" } }
            repeat(4) {
                ShadowLooper.idleMainLooper(65, TimeUnit.SECONDS)
                delay(20)
            }
        }
        vm.deleteRoomAllocation(rooms().single { it.roomNumber == "101" })
        until("deleted") { rooms().size == 12 }

        val byMama = landed.copy(
            clientDeviceId = "device_mama", mutationToken = "mama-1", builtOn = landed.builtOn + landed.mutationToken,
            checklist = listOf(ChecklistItem(id = 1, travelId = 0, name = "水筒"))
        )
        cloud.doc = cloud.doc(byMama, cloud.doc.version + 1)
        vm.pushTransportForTest = { payload, version -> cloud.push(payload, version) }
        vm.hear(cloud.doc)
        until("sent") {
            ShadowLooper.idleMainLooper(65, TimeUnit.SECONDS)
            cloud.accepted.last().roomAllocations.size >= 12
        }
        assertTrue("nobody has to choose", vm.pendingSyncConflicts.value.isEmpty())
        assertEquals(12, cloud.accepted.last().roomAllocations.size)
        assertTrue(rooms().none { it.roomNumber == "101" })
    }

    /** Another family member's device: keeps the version it started from, its own edits, and merges like the app. */
    private inner class Relative(val uid: String, private val cloud: Cloud, private val r: Random, private val clockOffMs: Long) {
        private var base = FirestoreFamilySyncRepository.decodeSyncPayload(cloud.doc.payloadJson)!!
        private var version = cloud.doc.version
        var trip = base
            private set
        val mine = TreeMap<String, String>()

        fun edit(step: Int) {
            val key = mine.keys.elementAtOrNull(r.nextInt(5))
            val rooms = trip.roomAllocations
            trip = trip.copy(roomAllocations = when {
                key == null -> "$uid-$step".let { number ->
                    mine[number] = ""
                    rooms + RoomAllocation(id = r.nextInt(1, 9_999), travelId = 0, roomNumber = number, members = number)
                }
                r.nextInt(3) == 0 -> rooms.filterNot { it.roomNumber == key }.also { mine.remove(key) }
                else -> {
                    mine[key] = "n$step"
                    rooms.map { if (it.roomNumber == key) it.copy(note = "n$step") else it }
                }
            })
        }

        fun sync() {
            if (cloud.doc.version > version) {
                val remote = FirestoreFamilySyncRepository.decodeSyncPayload(cloud.doc.payloadJson)!!
                trip = mergeWithRemote(base, trip, remote, sameUser = false) ?: throw AssertionError("$uid has to choose")
                base = remote
                version = cloud.doc.version
            }
            if (semanticDigestOf(trip) == semanticDigestOf(base)) return
            val sent = trip.copy(
                plan = trip.plan.copy(id = r.nextInt(1, 999), updatedAt = System.currentTimeMillis() + clockOffMs),
                clientDeviceId = "device_$uid", mutationToken = UUID.randomUUID().toString(),
                builtOn = (base.builtOn + base.mutationToken).filter { it.isNotBlank() }
            )
            cloud.doc = cloud.doc(sent, version + 1, uid)
            base = sent
            version++
        }
    }

    /** This phone and two others edit at once, with clocks that are days apart and a network that keeps failing. */
    @Test
    fun threeDevicesOnABadNetworkEndUpTheSame() = (1..8).forEach { seed -> runBlocking {
        val r = Random(seed)
        val (vm, cloud, id) = openSharedTrip("torture$seed")
        val others = listOf(Relative("mama", cloud, r, 3 * 86_400_000L), Relative("kid", cloud, r, -40 * 86_400_000L))
        val mine = TreeMap<String, String>()
        var bad = true
        vm.pushTransportForTest = { payload, version ->
            when (if (bad) r.nextInt(10) else 9) {
                0, 1 -> Result.failure(IOException("no network"))
                2, 3, 4 -> cloud.push(payload, version).let { Result.failure(IOException("answer lost")) }
                else -> cloud.push(payload, version)
            }
        }
        suspend fun rooms() = dao.getRoomAllocationsForTravel(id).first()
        var last = cloud.doc
        repeat(45) { step ->
            repeat(r.nextInt(3)) { others.random(r).edit(step * 10 + it) }
            if (r.nextInt(3) > 0) others.random(r).sync()
            if (r.nextInt(2) == 0) {
                val key = mine.keys.elementAtOrNull(r.nextInt(5))
                val before = rooms()
                val room = before.find { it.roomNumber == key }
                when {
                    key == null -> {
                        mine["me-$step"] = ""
                        vm.addRoomAllocation("me-$step", "", "me-$step", "")
                    }
                    room == null -> throw AssertionError("seed $seed: this phone lost its own $key")
                    r.nextInt(3) == 0 -> {
                        mine.remove(key)
                        vm.deleteRoomAllocation(room)
                    }
                    else -> {
                        mine[key] = "n$step"
                        vm.updateRoomAllocation(room, room.copy(note = "n$step"))
                    }
                }
                until("edit saved") { rooms() != before }
            }
            when (r.nextInt(5)) {
                0 -> Unit // Hears nothing for a while.
                1 -> vm.hear(last) // An old version arrives late.
                else -> vm.hear(cloud.doc)
            }
            if (r.nextInt(3) == 0) last = cloud.doc
            repeat(r.nextInt(12)) {
                ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
                delay(2)
            }
        }
        bad = false
        val all = others.fold(mine.toMap()) { sum, one -> sum + one.mine }
        fun said(list: List<RoomAllocation>) = list.associate { it.roomNumber to it.note }.toSortedMap()
        try {
            var tries = 0
            while (true) {
                others.forEach { it.sync() }
                vm.hear(cloud.doc)
                ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
                delay(20)
                if (said(rooms()) == all && others.all { said(it.trip.roomAllocations) == all } && vm.dirtyPlanSyncIds.value.isEmpty()) break
                if (++tries > 150) throw AssertionError("seed $seed: not the same everywhere")
            }
        } catch (e: AssertionError) {
            throw AssertionError("expected $all\nphone ${said(rooms())}\n" + others.joinToString("\n") { "${it.uid} ${said(it.trip.roomAllocations)}" } +
                "\nunsent ${vm.dirtyPlanSyncIds.value} asked ${vm.pendingSyncConflicts.value.size}", e)
        }
        assertTrue("nobody has to choose", vm.pendingSyncConflicts.value.isEmpty())
        vm.setActiveFamilyGroupForTest(FamilyGroupDoc(id = "FAM-NONE00", inviteCode = "FAM-NONE00", memberUids = listOf("me")))
    } }

    @Test
    fun yesterdayComesBackOnThePhoneAndIsSentToTheFamily(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("copies")
        vm.addRoomAllocation("101", "", "昨日からいる", "")
        until("sent") { cloud.accepted.isNotEmpty() && vm.dirtyPlanSyncIds.value.isEmpty() }
        java.io.File(app.filesDir, "trip_copies").deleteRecursively()
        vm.keepDailyCopy()
        val copy = vm.savedCopies.value.single()
        val room = dao.getRoomAllocationsForTravel(id).first().single()

        vm.deleteRoomAllocation(room)
        until("deleted") { dao.getRoomAllocationsForTravel(id).first().isEmpty() }
        vm.addRoomAllocation("999", "", "まちがい", "")
        until("mistake sent") { cloud.accepted.last().roomAllocations.singleOrNull()?.roomNumber == "999" }

        vm.restoreSavedCopy(copy)
        until("back here") { dao.getRoomAllocationsForTravel(id).first().singleOrNull()?.roomNumber == "101" }
        until("back at the family's") { cloud.accepted.last().roomAllocations.singleOrNull()?.roomNumber == "101" }
        assertEquals("the state from before is kept too", 1, vm.savedCopies.value.count { it.beforeRestore })
    }

    @Test
    fun bookingsAndRolesReachTheFamilyAndSurviveAnOlderApp(): Unit = runBlocking {
        val (vm, cloud, id) = openSharedTrip("bookings")
        vm.saveBooking(com.example.data.models.TimelineItem(travelId = id, day = 1, time = "15:00", activity = "海辺の宿", bookingNo = "RY1", rainPlan = "水族館"))
        until("booked") { dao.getTimelineForTravel(id).first().any { it.bookingNo == "RY1" } }
        vm.addMember("パパ", "パパ", "avatar_fox", "#000000")
        until("member") { vm.uiState.value.members.any { it.name == "パパ" } }
        vm.addChecklistItem("切符はパパ")
        until("sent") { cloud.accepted.lastOrNull()?.let { sent -> sent.timeline.any { it.bookingNo == "RY1" } && sent.checklist.any { it.name == "切符" && it.assignee == "パパ" } } == true }
        until("all sent") { vm.dirtyPlanSyncIds.value.isEmpty() }

        val sent = cloud.accepted.last()
        // What an app from before these fields makes of it, with one edit of its own.
        val older = sent.copy(
            schemaVersion = 5, clientDeviceId = "old phone", mutationToken = "old", builtOn = sent.builtOn + sent.mutationToken,
            timeline = sent.timeline.map { it.copy(bookingNo = "", checkIn = "", ticketCode = "", rainPlan = "", note = if (it.bookingNo == "RY1") "海側の部屋" else it.note) },
            checklist = sent.checklist.map { it.copy(assignee = "") }
        )
        cloud.doc = cloud.doc(older, cloud.doc.version + 1)
        vm.hear(cloud.doc)
        until("their edit is here") { dao.getTimelineForTravel(id).first().any { it.note == "海側の部屋" } }
        val stop = dao.getTimelineForTravel(id).first().single { it.activity == "海辺の宿" }
        assertEquals(listOf("RY1", "水族館"), listOf(stop.bookingNo, stop.rainPlan))
        assertEquals("パパ", dao.getChecklistForTravel(id).first().single { it.name == "切符" }.assignee)
    }

    @Test
    fun aTripIsMadeFromAnEarlierOne(): Unit = runBlocking {
        val (vm, _, id) = openSharedTrip("earlier")
        vm.addChecklistItem("帽子")
        until("packed") { dao.getChecklistForTravel(id).first().any { it.name == "帽子" } }
        val from = checkNotNull(vm.lookAtTrip(id))
        vm.createFromEarlierTrip(from, "もう一度", "2027-08-01", from.timeline.take(1).map { it.id }.toSet(), emptySet())
        until("made and open") { vm.uiState.value.activePlan?.title == "もう一度" }
        val made = vm.uiState.value.activePlan!!
        assertTrue(made.id != id && made.syncId != from.plan.syncId)
        until("filled") { dao.getChecklistForTravel(made.id).first().size == from.checklist.size }
        assertEquals((from.timeline.size - 1).coerceAtLeast(0), dao.getTimelineForTravel(made.id).first().size)
        assertEquals("the earlier one stays", from.timeline.size, dao.getTimelineForTravel(id).first().size)
    }
}
