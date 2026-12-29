package com.example.data.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformUuid
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
@Entity(tableName = "members")
data class Member(
    @PrimaryKey val code: String,
    val name: String,
    val role: String = "メンバー",
    val avatar: String = "avatar_member",
    val colorHex: String = "#3B82F6",
    val isOnline: Boolean = true
)

@Serializable
@Entity(tableName = "user_accounts")
data class UserAccount(
    @PrimaryKey val id: String,
    val username: String,
    val activeRole: String = "管理者",
    val pinCode: String = "",
    val avatarEmoji: String = "avatar_fox",
    val email: String = "",
    val isLoggedIn: Boolean = true,
    val phoneNumber: String = "",
    val familyRole: String = "パパ",
    val preferences: String = "",
    val themeColorHex: String = "#6366F1",
    val isAdmin: Boolean = false
)

@Serializable
@Entity(tableName = "group_share_invites")
data class GroupShareInvite(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val contactEmailOrPhone: String,
    val invitedRole: String = "パパ",
    val permission: String = "編集可能",
    val status: String = "参加中",
    val inviteCode: String = "",
    val createdAtTimestamp: Long = platformCurrentTimeMillis()
)

@Serializable
@Entity(tableName = "travel_plans")
data class TravelPlan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val destinations: String,
    val year: String,
    val days: String,
    val transport: String,
    val accommodation: String,
    val reservationStatus: String,
    val memo: String,
    val startDateString: String = "",
    val timestamp: Long = platformCurrentTimeMillis(),
    val routeJson: String = "",
    val homeLocation: String = "",
    val syncId: String = platformUuid(),
    val updatedAt: Long = platformCurrentTimeMillis()
)

@Serializable
@Entity(tableName = "onsen_plans")
data class OnsenPlan(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val memberCode: String,
    val totalTimes: Int,
    val typeATimes: Int,
    val typeBTimes: Int,
    val note: String = "",
    val bathCountsJson: String = "{}"
) : TripRow {
    fun parsedBathCounts(bathTypes: List<String> = DEFAULT_BATH_TYPES): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        bathTypes.forEach { t -> result[t] = 0 }
        if (bathCountsJson.isNotBlank() && bathCountsJson != "{}") {
            runCatching {
                val obj = Json.parseToJsonElement(bathCountsJson).jsonObject
                obj.forEach { (key, element) ->
                    result[key] = (element.jsonPrimitive.intOrNull ?: 0).coerceAtLeast(0)
                }
            }
        }
        if ((bathCountsJson.isBlank() || bathCountsJson == "{}") && (typeATimes > 0 || typeBTimes > 0)) {
            if (bathTypes.isNotEmpty()) result[bathTypes[0]] = typeATimes.coerceAtLeast(0)
            if (bathTypes.size > 1) result[bathTypes[1]] = typeBTimes.coerceAtLeast(0)
        }
        return result
    }

    fun withAdjustedBathCount(
        bathType: String,
        delta: Int,
        bathTypes: List<String> = DEFAULT_BATH_TYPES
    ): OnsenPlan {
        val map = parsedBathCounts(bathTypes).toMutableMap()
        val next = ((map[bathType] ?: 0) + delta).coerceAtLeast(0)
        map[bathType] = next
        return withBathCountsMap(map, bathTypes)
    }

    fun withoutBathType(bathType: String, remainingTypes: List<String>): OnsenPlan {
        val map = parsedBathCounts(remainingTypes + bathType).toMutableMap()
        map.remove(bathType)
        return withBathCountsMap(map, remainingTypes)
    }

    private fun withBathCountsMap(map: Map<String, Int>, bathTypes: List<String>): OnsenPlan {
        val obj: JsonObject = buildJsonObject {
            map.forEach { (k, v) -> if (v > 0) put(k, JsonPrimitive(v)) }
        }
        val firstKey = bathTypes.getOrNull(0)
        val secondKey = bathTypes.getOrNull(1)
        val newTypeA = if (firstKey != null) (map[firstKey] ?: 0) else 0
        val newTypeB = if (secondKey != null) (map[secondKey] ?: 0) else 0
        val total = map.values.sum()
        return copy(
            typeATimes = newTypeA,
            typeBTimes = newTypeB,
            totalTimes = total,
            bathCountsJson = obj.toString()
        )
    }

    companion object {
        val DEFAULT_BATH_TYPES = listOf("内湯", "露天")
    }
}

@Serializable
@Entity(tableName = "checklist_items")
data class ChecklistItem(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val name: String,
    val isChecked: Boolean = false,
    /** Who sees to it, empty when nobody in particular. */
    @ColumnInfo(defaultValue = "") val assignee: String = ""
) : TripRow

@Serializable
@Entity(tableName = "travel_budgets")
data class TravelBudget(
    @PrimaryKey val travelId: Int,
    val transportCost: Long = 0,
    val accommodationCost: Long = 0,
    val foodCost: Long = 0,
    val souvenirCost: Long = 0,
    val otherCost: Long = 0
)

@Serializable
@Entity(tableName = "travel_photos")
data class TravelPhoto(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val photoUri: String,
    /** When it was taken by the camera's clock, "2026-05-03T14:20". Empty: not looked at yet, "-": the photo does not say. */
    @ColumnInfo(defaultValue = "") val takenAt: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
) : TripRow

@Serializable
@Entity(tableName = "timeline_items")
data class TimelineItem(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val day: Int,
    val time: String,
    val activity: String,
    val note: String = "",
    val sortOrder: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val transitNote: String = "",
    val isDone: Boolean = false,
    /** The number the booking is found by. */
    @ColumnInfo(defaultValue = "") val bookingNo: String = "",
    /** "15:00", when it differs from [time]. */
    @ColumnInfo(defaultValue = "") val checkIn: String = "",
    /** What the code on the ticket says, see [com.example.domain.TicketCode]. */
    @ColumnInfo(defaultValue = "") val ticketCode: String = "",
    /** What to do instead when it rains, see [com.example.domain.RainPlan]. */
    @ColumnInfo(defaultValue = "") val rainPlan: String = ""
) : TripRow

@Serializable
@Entity(tableName = "group_chat_messages")
data class GroupChatMessage(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val sender: String,
    val messageText: String,
    val timestamp: Long = platformCurrentTimeMillis()
) : TripRow

@Serializable
@Entity(tableName = "sticky_notes")
data class StickyNote(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val author: String,
    val content: String,
    val colorHex: String,
    val stickerEmoji: String = "",
    val timestamp: Long = platformCurrentTimeMillis()
) : TripRow

@Serializable
@Entity(tableName = "room_allocations")
data class RoomAllocation(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val roomNumber: String,
    val roomName: String = "",
    val members: String,
    val note: String = ""
) : TripRow

@Serializable
@Entity(tableName = "food_plans")
data class FoodPlan(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val day: Int,
    val mealType: String,
    val restaurantName: String,
    val time: String = "",
    val isReserved: Boolean = false,
    val note: String = "",
    val addressOrLink: String = "",
    val cost: Long = 0L,
    val rating: Float = 4.0f
) : TripRow

@Serializable
@Entity(tableName = "wish_places")
data class WishPlace(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int = 0,
    val name: String,
    val category: String = "観光",
    val area: String = "",
    val priority: Int = 3,
    val isVisited: Boolean = false,
    val note: String = "",
    val webUrl: String = "",
    val mapUrl: String = "",
    val estimatedCost: Long = 0L,
    val createdTimestamp: Long = platformCurrentTimeMillis()
) : TripRow

@Serializable
@Entity(tableName = "travel_stamps")
data class TravelStamp(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val title: String,
    val spotCategory: String = "観光地",
    val stampIcon: String = "travel_onsen",
    val stampedByName: String = "パパ",
    val stampedAtTimestamp: Long = platformCurrentTimeMillis(),
    val colorHex: String = "#DC2626",
    val memo: String = ""
) : TripRow

@Serializable
@Entity(tableName = "expense_records")
data class ExpenseRecord(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val title: String,
    val amount: Long,
    val paidByMember: String = "パパ",
    val splitForMembers: String = "全員",
    val category: String = "飲食",
    val date: String = ""
) : TripRow

@Serializable
@Entity(tableName = "ai_agent_memories")
data class AiAgentMemory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String,
    val memoryKey: String,
    val memoryValue: String,
    val importance: Int = 3,
    val updatedAt: Long = platformCurrentTimeMillis()
)

@Serializable
@Entity(tableName = "taxi_bookings")
data class TaxiBooking(
    @PrimaryKey(autoGenerate = true) override val id: Int = 0,
    override val travelId: Int,
    val provider: String,
    val origin: String,
    val destination: String,
    val estimatedFareJpy: Long,
    val estimatedMinutes: Int,
    val vehicleType: String,
    val hasChildSeat: Boolean = false,
    val status: String = "見積もり完了",
    val deepLinkUrl: String = "",
    val webFallbackUrl: String = "",
    val timestamp: Long = platformCurrentTimeMillis()
) : TripRow
