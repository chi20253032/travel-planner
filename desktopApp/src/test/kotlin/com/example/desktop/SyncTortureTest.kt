package com.example.desktop

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.RoomAllocation
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.domain.TripSnapshotBundle
import com.example.domain.TripThreeWayMerge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Hundreds of made-up family edits. What everyone did must be in the result, whatever the order it arrives in. */
class SyncTortureTest {
    private val plan = TravelPlan(
        id = 1, title = "旅", destinations = "箱根", year = "2027", days = "2泊3日", transport = "", accommodation = "",
        reservationStatus = "", memo = "", startDateString = "2027-05-01", syncId = "trip"
    )

    private fun says(trip: TripSnapshotBundle): List<String> = (
        trip.timeline.map { "T ${it.day} ${it.time} ${it.activity} ${it.note} ${it.isDone}" } +
            trip.checklist.map { "C ${it.name} ${it.isChecked}" } +
            trip.roomAllocations.map { "R ${it.roomNumber} ${it.members} ${it.note}" } +
            trip.expenses.map { "E ${it.title} ${it.amount}" } + "M ${trip.plan.memo}" + "B ${trip.plan.transport}"
        ).sorted()

    private fun time(r: Random) = "%02d:%02d".format(r.nextInt(6, 22), r.nextInt(60))

    /** Changes only what belongs to [who], so that nobody has to choose. Ids are made up anew, as on another device. */
    private fun edit(from: TripSnapshotBundle, who: String, r: Random, steps: Int): TripSnapshotBundle {
        var trip = from
        fun <T> List<T>.change(name: (T) -> String, add: () -> T, alter: (T) -> T): List<T> {
            val mine = indices.filter { who in name(this[it]) }
            return when {
                mine.isEmpty() || r.nextInt(3) == 0 -> (this + add()).shuffled(r)
                r.nextInt(3) == 0 -> filterIndexed { i, _ -> i != mine.first() }
                else -> mine.random(r).let { at -> mapIndexed { i, row -> if (i == at) alter(row) else row } }
            }
        }
        repeat(steps) {
            val tag = "$who${r.nextInt(100_000)}"
            trip = when (r.nextInt(5)) {
                0 -> trip.copy(timeline = trip.timeline.change({ it.activity }, { TimelineItem(0, 1, r.nextInt(1, 4), time(r), "予定$tag") }) {
                    when (r.nextInt(3)) {
                        0 -> it.copy(isDone = !it.isDone)
                        1 -> it.copy(note = "メモ$tag")
                        else -> it.copy(time = time(r))
                    }
                })
                1 -> trip.copy(checklist = trip.checklist.change({ it.name }, { ChecklistItem(0, 1, "持物$tag") }) { it.copy(isChecked = !it.isChecked) })
                2 -> trip.copy(roomAllocations = trip.roomAllocations.change({ it.roomNumber }, { RoomAllocation(0, 1, tag, members = tag) }) { it.copy(note = tag) })
                3 -> trip.copy(expenses = trip.expenses.change({ it.title }, { ExpenseRecord(0, 1, "費用$tag", 100) }) { it.copy(amount = it.amount + 1) })
                else -> trip.copy(plan = if (who == "父") trip.plan.copy(memo = tag) else trip.plan.copy(transport = tag))
            }
        }
        var id = r.nextInt(1_000)
        return trip.copy(
            timeline = trip.timeline.map { it.copy(id = ++id) },
            checklist = trip.checklist.map { it.copy(id = ++id) },
            roomAllocations = trip.roomAllocations.map { it.copy(id = ++id) },
            expenses = trip.expenses.map { it.copy(id = ++id) }
        )
    }

    @Test
    fun twoPeopleEditingAtOnceLoseNothing() = repeat(600) { seed ->
        val r = Random(seed)
        val empty = TripSnapshotBundle(plan)
        val base = edit(edit(empty, "父", r, 8), "母", r, 8)
        val papa = edit(base, "父", r, r.nextInt(1, 9))
        val mama = edit(base, "母", r, r.nextInt(1, 9))
        val expected = (says(papa).filter { "母" !in it } + says(mama).filter { "母" in it }).toMutableList()
        // The two lines about the plan itself belong to one person each.
        expected.removeAll { it.startsWith("M ") || it.startsWith("B ") }
        expected += listOf("M ${papa.plan.memo}", "B ${mama.plan.transport}")
        val here = TripThreeWayMerge.merge(base, papa, mama) ?: throw AssertionError("seed $seed: nobody has to choose")
        assertEquals("seed $seed", expected.sorted(), says(here))
        assertEquals("seed $seed, the other way round", says(here), says(TripThreeWayMerge.merge(base, mama, papa)!!))
        assertEquals("seed $seed, arrives twice", says(here), says(TripThreeWayMerge.merge(mama, here, mama)!!))
        assertEquals("seed $seed, nothing changed here", says(mama), says(TripThreeWayMerge.merge(base, base, mama)!!))
        assertTrue("seed $seed", here.timeline.map { it.day to it.sortOrder }.distinct().size == here.timeline.size)
    }

    @Test
    fun anExpensePutRightOnTwoPhonesIsPaidOnce() {
        val lunch = ExpenseRecord(1, 1, "昼食", 3000, "パパ", "全員", "飲食", "2027-05-02")
        val bus = ExpenseRecord(2, 1, "バス", 500, "ママ", "全員", "交通", "2027-05-02")
        fun trip(vararg expenses: ExpenseRecord) = TripSnapshotBundle(plan, expenses = expenses.toList())
        fun merged(a: TripSnapshotBundle, b: TripSnapshotBundle) = TripThreeWayMerge.merge(trip(lunch, bus), a, b)?.expenses?.map { listOf(it.title, it.amount, it.category) }?.toSet()
        // One puts the amount right, the other the name and the kind.
        assertEquals(
            setOf(listOf<Any>("水族館の昼食", 3200L, "観光"), listOf<Any>("バス", 500L, "交通")),
            merged(trip(lunch.copy(amount = 3200), bus), trip(lunch.copy(title = "水族館の昼食", category = "観光"), bus))
        )
        assertEquals("both changed the amount", null, merged(trip(lunch.copy(amount = 3200), bus), trip(lunch.copy(amount = 3300), bus)))
        assertEquals("deleted here, put right there", setOf(listOf<Any>("昼食", 3200L, "飲食"), listOf<Any>("バス", 500L, "交通")), merged(trip(bus), trip(lunch.copy(amount = 3200), bus)))
        assertEquals("deleted", setOf(listOf<Any>("バス", 500L, "交通")), merged(trip(bus), trip(lunch, bus)))
    }

    /** Everyone may touch everything: either someone is asked, or what each of them added is still there. */
    @Test
    fun sameThingsEditedAtOnceAreAskedAboutOrKept() {
        var asked = 0
        repeat(400) { seed ->
            val r = Random(seed)
            val base = edit(TripSnapshotBundle(plan), "", r, 10)
            val a = edit(base, "", r, 3)
            val b = edit(base, "", r, 3)
            val merged = TripThreeWayMerge.merge(base, a, b)
            if (merged == null) {
                asked++
                return@repeat
            }
            val old = says(base).toSet()
            val names = merged.timeline.map { it.activity } + merged.checklist.map { it.name } + merged.roomAllocations.map { it.roomNumber }
            fun added(side: TripSnapshotBundle) =
                side.timeline.map { it.activity } + side.checklist.map { it.name } + side.roomAllocations.map { it.roomNumber }
            listOf(a, b).forEach { side ->
                val missing = added(side) - added(base).toSet() - names.toSet()
                assertTrue("seed $seed lost $missing", missing.isEmpty())
            }
            assertTrue(old.isNotEmpty())
        }
        assertTrue("$asked", asked in 1..300)
    }
}
