package com.example.domain

import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformFormatHms
import com.example.core.platform.platformGzipCompress
import com.example.core.platform.platformGzipDecompress
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.TripRow
import com.example.data.models.TripRows
import com.example.data.models.WishPlace
import com.example.data.models.keepIds
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything that belongs to one trip. */
@Serializable
data class TripCopy(
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val rooms: List<RoomAllocation> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val chat: List<GroupChatMessage> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val onsen: List<OnsenPlan> = emptyList(),
    val photos: List<TravelPhoto> = emptyList(),
    val taxis: List<TaxiBooking> = emptyList(),
    val budget: TravelBudget? = null
)

/** One copy that is kept on this device. */
data class SavedCopy(
    val name: String,
    /** The day it was made, "2026-12-29". */
    val date: String,
    /** "07:12" */
    val time: String,
    val trips: Int,
    /** Made just before another copy was put back, so that this can be taken back too. */
    val beforeRestore: Boolean
)

/** The folder on this device that holds the copies. */
interface CopyFolder {
    fun names(): List<String>
    fun read(name: String): ByteArray?
    fun write(name: String, bytes: ByteArray)
    fun delete(name: String)
}

/**
 * Keeps how the trips were at the start of each day, on this device and without a network, so that a mistake or a
 * wrong sync can be taken back.
 */
object TripCopies {
    const val DAYS_KEPT = 14
    private const val RESTORES_KEPT = 5
    private val json = Json { ignoreUnknownKeys = true }
    private val nameShape = Regex("""(\d{4}-\d{2}-\d{2})_(\d{2})(\d{2})(\d{2})_(\d+)(r?)\.json\.gz""")

    fun list(folder: CopyFolder): List<SavedCopy> = folder.names().mapNotNull { name ->
        nameShape.matchEntire(name)?.destructured?.let { (date, h, m, _, trips, restore) ->
            SavedCopy(name, date, "$h:$m", trips.toInt(), restore.isNotEmpty())
        }
    }.sortedByDescending { it.name }

    /** Only the first time each day: later that day it would already hold the mistake. */
    fun isDue(folder: CopyFolder, today: String = platformCurrentDateIso()): Boolean =
        list(folder).none { it.date == today && !it.beforeRestore }

    suspend fun read(store: TripStore, plans: List<TravelPlan>): List<TripCopy> = plans.map { read(store, it) }

    suspend fun read(store: TripStore, plan: TravelPlan): TripCopy {
        suspend fun <T : TripRow> own(kind: TripRows<T>) = store.rows(kind, plan.id).filter { it.travelId == plan.id }
        return TripCopy(
            plan = plan,
            timeline = own(TripRows.TIMELINE),
            checklist = own(TripRows.CHECKLIST),
            foodPlans = own(TripRows.FOOD),
            wishPlaces = own(TripRows.WISHES),
            stickyNotes = own(TripRows.STICKIES),
            rooms = own(TripRows.ROOMS),
            expenses = own(TripRows.EXPENSES),
            chat = own(TripRows.CHAT),
            stamps = own(TripRows.STAMPS),
            onsen = own(TripRows.ONSEN),
            photos = own(TripRows.PHOTOS),
            taxis = own(TripRows.TAXIS),
            budget = store.budget(plan.id)
        )
    }

    fun save(
        folder: CopyFolder,
        trips: List<TripCopy>,
        beforeRestore: Boolean = false,
        today: String = platformCurrentDateIso(),
        nowMs: Long = platformCurrentTimeMillis()
    ) {
        val time = platformFormatHms(nowMs).filter { it.isDigit() }.padEnd(6, '0').take(6)
        val name = "${today}_${time}_${trips.size}${if (beforeRestore) "r" else ""}.json.gz"
        folder.write(name, platformGzipCompress(json.encodeToString(trips).encodeToByteArray()))
        val (restores, days) = list(folder).partition { it.beforeRestore }
        (days.drop(DAYS_KEPT) + restores.drop(RESTORES_KEPT)).forEach { folder.delete(it.name) }
    }

    /** Null when the file is gone or damaged. */
    fun open(folder: CopyFolder, name: String): List<TripCopy>? = runCatching {
        json.decodeFromString<List<TripCopy>>(platformGzipDecompress(folder.read(name)!!).decodeToString())
    }.getOrNull()

    /** Makes the trip what it was. [current] is the same trip as it is now. Returns false when nothing differs. */
    suspend fun putBack(store: TripStore, copy: TripCopy, current: TravelPlan?, idIsFree: Boolean = true): Boolean {
        fun plain(it: TripCopy) = it.copy(plan = it.plan.copy(id = 0, timestamp = 0, updatedAt = 0))
        if (current != null && plain(read(store, current)) == plain(copy)) return false
        val id = store.putPlan(
            copy.plan.copy(id = current?.id ?: if (idIsFree) copy.plan.id else 0, updatedAt = platformCurrentTimeMillis())
        )
        suspend fun <T : TripRow> put(kind: TripRows<T>, rows: List<T>) {
            val kept = kind.keepIds(store.rows(kind, id).filter { it.travelId == id }, rows, id)
            store.clear(kind, id)
            kept.forEach { store.put(it) }
        }
        put(TripRows.TIMELINE, copy.timeline)
        put(TripRows.CHECKLIST, copy.checklist)
        put(TripRows.FOOD, copy.foodPlans)
        put(TripRows.WISHES, copy.wishPlaces)
        put(TripRows.STICKIES, copy.stickyNotes)
        put(TripRows.ROOMS, copy.rooms)
        put(TripRows.EXPENSES, copy.expenses)
        put(TripRows.CHAT, copy.chat)
        put(TripRows.STAMPS, copy.stamps)
        put(TripRows.ONSEN, copy.onsen)
        put(TripRows.PHOTOS, copy.photos)
        put(TripRows.TAXIS, copy.taxis)
        copy.budget?.let { store.setBudget(it.copy(travelId = id)) }
        return true
    }
}
