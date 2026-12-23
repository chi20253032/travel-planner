package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.TravelDao
import com.example.data.db.AppDatabase
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TravelPlan
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FamilySyncStateDoc
import com.example.data.sync.FamilySyncTripPayload
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.data.sync.StaleSyncException
import com.example.service.web.ShioriSyncBridge
import com.example.ui.viewmodel.TravelViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import java.util.concurrent.TimeUnit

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
}
