package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.repository.TravelRepository
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripSnapshotBundle
import com.example.service.PlanScriptEngine
import com.example.service.PlanScriptSnapshot
import com.example.service.web.ShioriSyncBridge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h915dp-xxhdpi")
class TimelineOrderingDaoTest {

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

    @Test
    fun reportedBugRepro_planScriptAddAndSortPersistsToDaoWithFirstItemFirst() = runBlocking {
        val dao = db.travelDao()
        val planId = dao.insertTravelPlan(
            TravelPlan(title = "再現テスト旅", destinations = "箱根", year = "2026", days = "1泊2日", transport = "電車", accommodation = "旅館", reservationStatus = "未予約", memo = "")
        ).toInt()
        val plan = dao.getTravelPlanById(planId).first()!!

        val script = """
            {
              "description": "14:30出発から23:59就寝まで追加してsort",
              "operations": [
                { "op": "add", "target": "timeline", "day": 1, "time": "14:30", "title": "出発" },
                { "op": "add", "target": "timeline", "day": 1, "time": "17:00", "title": "チェックイン" },
                { "op": "add", "target": "timeline", "day": 1, "time": "23:59", "title": "就寝" },
                { "op": "add", "target": "timeline", "day": 2, "time": "11:00", "title": "観光" },
                { "op": "add", "target": "timeline", "day": 2, "time": "08:30", "title": "朝食" },
                { "op": "sort", "target": "timeline" }
              ]
            }
        """.trimIndent()

        val report = PlanScriptEngine.executeDryRun(PlanScriptSnapshot(plan = plan), script)
        assertTrue(report.errors.isEmpty())

        dao.deleteTimelineForTravel(planId)
        TripAnalyticsEngine.repairLegacyTimelineSortOrders(report.resultSnapshot.timeline).forEach {
            dao.insertTimelineItem(it.copy(id = 0, travelId = planId))
        }

        val fromDao = dao.getTimelineForTravel(planId).first()
        val fromDesktopDisplay = TripAnalyticsEngine.sortTimelineForDisplay(fromDao)

        assertTrue("No sortOrder <= 0 allowed in DB: $fromDao", fromDao.all { it.sortOrder >= 1 })
        assertEquals(listOf("出発", "チェックイン", "就寝", "朝食", "観光"), fromDao.map { it.activity })
        assertEquals(listOf(1, 2, 3, 1, 2), fromDao.map { it.sortOrder })
        // Android Room DAO order == Desktop display order
        assertEquals(fromDao.map { it.id }, fromDesktopDisplay.map { it.id })
    }

    @Test
    fun clearDayReAddSortPersistAndRestartKeepsExactOrderInSqliteFile() = runBlocking {
        val dbFile = File(context.cacheDir, "timeline_restart_test.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val dao1 = db1.travelDao()
        val planId = dao1.insertTravelPlan(
            TravelPlan(title = "再起動テスト", destinations = "京都", year = "2026", days = "1泊2日", transport = "新幹線", accommodation = "ホテル", reservationStatus = "予約済", memo = "")
        ).toInt()
        dao1.insertTimelineItem(TimelineItem(travelId = planId, day = 1, time = "09:00", activity = "旧予定", sortOrder = 0))
        dao1.insertTimelineItem(TimelineItem(travelId = planId, day = 2, time = "10:00", activity = "2日目固定", sortOrder = 1))

        val snap = PlanScriptSnapshot(
            plan = dao1.getTravelPlanById(planId).first(),
            timeline = dao1.getTimelineForTravel(planId).first()
        )
        val script = """
            {
              "operations": [
                { "op": "clear_day", "target": "timeline", "day": 1 },
                { "op": "add", "target": "timeline", "day": 1, "time": "23:59", "title": "就寝" },
                { "op": "add", "target": "timeline", "day": 1, "time": "14:30", "title": "出発" },
                { "op": "add", "target": "timeline", "day": 1, "time": "19:00", "title": "夕食" },
                { "op": "sort", "target": "timeline" }
              ]
            }
        """.trimIndent()
        val report = PlanScriptEngine.executeDryRun(snap, script)
        dao1.deleteTimelineForTravel(planId)
        TripAnalyticsEngine.repairLegacyTimelineSortOrders(report.resultSnapshot.timeline).forEach {
            dao1.insertTimelineItem(it.copy(id = 0, travelId = planId))
        }
        db1.close()

        // Simulate app restart by reopening the SQLite file
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val reloaded = db2.travelDao().getTimelineForTravel(planId).first()
        db2.close()
        dbFile.delete()

        assertEquals(listOf("出発", "夕食", "就寝", "2日目固定"), reloaded.map { it.activity })
        assertEquals(listOf(1, 2, 3, 1), reloaded.map { it.sortOrder })
    }

    @Test
    fun daoMatchesDesktopForSameTimeSingleDigitHourUntimedLegacyManualUndoAndSync() = runBlocking {
        val dao = db.travelDao()
        val planId = dao.insertTravelPlan(
            TravelPlan(title = "境界テスト", destinations = "金沢", year = "2026", days = "1泊2日", transport = "新幹線", accommodation = "ホテル", reservationStatus = "予約済", memo = "")
        ).toInt()

        // Insert legacy sortOrder=0 rows with single-digit hour, same time, and untimed item
        dao.insertTimelineItem(TimelineItem(travelId = planId, day = 1, time = "", activity = "時刻なし", sortOrder = 0))
        dao.insertTimelineItem(TimelineItem(travelId = planId, day = 1, time = "14:30", activity = "午後", sortOrder = 0))
        dao.insertTimelineItem(TimelineItem(travelId = planId, day = 1, time = "9:00", activity = "朝A", sortOrder = 0))
        dao.insertTimelineItem(TimelineItem(travelId = planId, day = 1, time = "09:00", activity = "朝B", sortOrder = 0))

        val legacyFromDao = dao.getTimelineForTravel(planId).first()
        val legacyDesktop = TripAnalyticsEngine.sortTimelineForDisplay(legacyFromDao)
        assertEquals(legacyFromDao.map { it.activity }, legacyDesktop.map { it.activity })
        assertEquals(listOf("朝A", "朝B", "午後", "時刻なし"), legacyFromDao.map { it.activity })

        // smartAddTimeline repairs new item's unset sortOrder=0 to 1-based >= 1
        repo.smartAddTimeline(TimelineItem(travelId = planId, day = 1, time = "20:00", activity = "夜追加", sortOrder = 0))
        val afterSmartAdd = dao.getTimelineForTravel(planId).first()
        assertTrue(afterSmartAdd.first { it.activity == "夜追加" }.sortOrder >= 1)

        // Manual reorder + Undo round-trip
        val beforeReorder = dao.getTimelineForTravel(planId).first()
        val afternoon = beforeReorder.first { it.activity == "午後" }
        ShioriSyncBridge.pushUndoSnapshot(planId, beforeReorder)
        val reordered = TripAnalyticsEngine.reorderTimelineItems(beforeReorder, afternoon.id, 1, 0)
        assertTrue(reordered.all { it.sortOrder >= 1 })
        repo.replaceTimelineForTravel(planId, reordered.map { it.copy(id = 0) })
        val afterReorderDao = dao.getTimelineForTravel(planId).first()
        assertEquals("午後", afterReorderDao.first().activity)
        assertEquals(1, afterReorderDao.first().sortOrder)

        val undoRestored = ShioriSyncBridge.popUndo(planId, afterReorderDao)!!
        repo.replaceTimelineForTravel(planId, undoRestored.map { it.copy(id = 0) })
        val afterUndoDao = dao.getTimelineForTravel(planId).first()
        assertEquals(beforeReorder.map { it.activity }, afterUndoDao.map { it.activity })

        // Sync conflict merge -> insert into Room -> matches Desktop
        val localBundle = TripSnapshotBundle(
            plan = dao.getTravelPlanById(planId).first()!!,
            timeline = afterUndoDao
        )
        val remoteBundle = TripSnapshotBundle(
            plan = dao.getTravelPlanById(planId).first()!!,
            timeline = listOf(TimelineItem(id = 999, travelId = planId, day = 1, time = "23:59", activity = "就寝", sortOrder = 0))
        )
        val merged = SyncConflictMergeEngine.mergeNonDuplicates(localBundle, remoteBundle)
        assertTrue(merged.timeline.all { it.sortOrder >= 1 })
        repo.replaceTimelineForTravel(planId, merged.timeline.map { it.copy(id = 0) })
        val afterSyncDao = dao.getTimelineForTravel(planId).first()
        assertEquals(
            afterSyncDao.map { it.activity },
            TripAnalyticsEngine.sortTimelineForDisplay(afterSyncDao).map { it.activity }
        )
    }
}
