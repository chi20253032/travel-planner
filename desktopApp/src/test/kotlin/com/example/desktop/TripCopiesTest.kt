package com.example.desktop

import com.example.data.models.ChecklistItem
import com.example.data.models.TravelPlan
import com.example.data.models.TripRows
import com.example.data.models.keepIds
import com.example.domain.CopyFolder
import com.example.domain.TripCopies
import com.example.domain.TripCopy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** The copies that take the trips back to an earlier day, on this device and without a network. */
class TripCopiesTest {
    private class Memory : CopyFolder {
        val files = sortedMapOf<String, ByteArray>()
        override fun names() = files.keys.toList()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) { files[name] = bytes }
        override fun delete(name: String) { files.remove(name) }
    }

    private fun until(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Timed out waiting for: $what")
            Thread.sleep(20)
        }
    }

    @Test
    fun oneCopyADayAndOldOnesGo() {
        val folder = Memory()
        val trips = listOf(TripCopy(TravelPlan(
            title = "旅", destinations = "箱根", year = "2027", days = "1日", transport = "", accommodation = "", reservationStatus = "", memo = ""
        )))
        (1..20).forEach { day ->
            val today = "2027-05-%02d".format(day)
            assertTrue(TripCopies.isDue(folder, today))
            TripCopies.save(folder, trips, beforeRestore = true, today = today)
            assertTrue("a copy made by a restore is not the day's copy", TripCopies.isDue(folder, today))
            TripCopies.save(folder, trips, today = today)
            assertFalse(TripCopies.isDue(folder, today))
        }
        val kept = TripCopies.list(folder)
        assertEquals((20 downTo 7).map { "2027-05-%02d".format(it) }, kept.filterNot { it.beforeRestore }.map { it.date })
        assertEquals(5, kept.count { it.beforeRestore })
        assertEquals(1, kept.first().trips)
        assertEquals(trips, TripCopies.open(folder, kept.first().name))
        folder.files["2027-05-20_000000_1.json.gz"] = byteArrayOf(1, 2, 3)
        assertNull("a damaged file is no crash", TripCopies.open(folder, "2027-05-20_000000_1.json.gz"))
    }

    @Test
    fun yesterdayComesBackAndCanBeTakenBack() {
        val dir = Files.createTempDirectory("copies")
        val app = DesktopPlannerController(dir.resolve("state.json"))
        runBlocking { app.keepDailyCopy() }
        val copy = app.savedCopies.value.single()
        val before = app.uiState.value
        val trip = before.activePlan!!
        fun things() = app.uiState.value.checklist.map { it.name }.sorted()
        val packed = things()

        app.addChecklistItem("あとで入れた物")
        app.deleteTimelineItem(before.timeline.first())
        app.updateTravelPlan(trip.copy(memo = "あとで変えた"))
        app.createTravelPlan("あとで作った旅", "熱海", "1日", "", "", "計画中", "2027-06-01", "", "")
        until("edits") { app.uiState.value.plans.size == before.plans.size + 1 }
        app.selectPlan(trip.id)
        runBlocking { app.keepDailyCopy() }
        assertEquals("once a day", 1, app.savedCopies.value.size)

        app.restoreSavedCopy(copy)
        until("the trip is back") { app.uiState.value.activePlan?.memo == trip.memo && things() == packed }
        assertEquals(before.timeline.map { it.activity }.sorted(), app.uiState.value.timeline.map { it.activity }.sorted())
        assertTrue("new trips stay", app.uiState.value.plans.any { it.title == "あとで作った旅" })

        app.restoreSavedCopy(app.savedCopies.value.first { it.beforeRestore })
        until("and forth again") { app.uiState.value.activePlan?.memo == "あとで変えた" && "あとで入れた物" in things() }

        app.deleteTravelPlan(app.uiState.value.activePlan!!)
        until("deleted") { app.uiState.value.plans.none { it.syncId == trip.syncId } }
        app.restoreSavedCopy(copy)
        until("a deleted trip comes back") { app.uiState.value.plans.any { it.syncId == trip.syncId } }
        app.selectPlan(app.uiState.value.plans.single { it.syncId == trip.syncId }.id)
        until("with its things") { things() == packed }
        app.close()
    }

    @Test
    fun rowsKeepTheirIdsWhenTheFamilySendsThem() {
        val here = listOf(ChecklistItem(5, 1, "傘"), ChecklistItem(6, 1, "水着", isChecked = true), ChecklistItem(7, 1, "傘"))
        val sent = listOf(ChecklistItem(90, 3, "水着"), ChecklistItem(91, 3, "傘"), ChecklistItem(92, 3, "帽子"), ChecklistItem(93, 3, "傘"))
        val kept = TripRows.CHECKLIST.keepIds(here, sent, travelId = 1)
        assertArrayEquals(intArrayOf(6, 5, 0, 7), kept.map { it.id }.toIntArray())
        assertEquals(sent.map { it.name to it.isChecked }, kept.map { it.name to it.isChecked })
        assertTrue(kept.all { it.travelId == 1 })
    }
}
