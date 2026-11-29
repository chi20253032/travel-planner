package com.example.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "members")
data class Member(
    @PrimaryKey val code: String,
    val name: String,
    val role: String = "メンバー",
    val avatar: String = "avatar_member",
    val colorHex: String = "#3B82F6",
    val isOnline: Boolean = true
)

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

@Entity(tableName = "group_share_invites")
data class GroupShareInvite(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val contactEmailOrPhone: String,
    val invitedRole: String = "パパ",
    val permission: String = "編集可能",
    val status: String = "参加中",
    val inviteCode: String = "",
    val createdAtTimestamp: Long = System.currentTimeMillis()
)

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
    val timestamp: Long = System.currentTimeMillis(),
    val routeJson: String = "",
    val homeLocation: String = "",
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "onsen_plans")
data class OnsenPlan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val memberCode: String,
    val totalTimes: Int,
    val typeATimes: Int,
    val typeBTimes: Int,
    val note: String = "",
    val bathCountsJson: String = "{}"
) {
    fun parsedBathCounts(bathTypes: List<String> = DEFAULT_BATH_TYPES): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        bathTypes.forEach { t -> result[t] = 0 }
        if (bathCountsJson.isNotBlank() && bathCountsJson != "{}") {
            runCatching {
                val obj = JSONObject(bathCountsJson)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    result[key] = obj.optInt(key, 0).coerceAtLeast(0)
                }
            }
        }
        // Keep backward compatibility with legacy fixed columns when JSON wasn't populated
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
        val obj = JSONObject()
        map.forEach { (k, v) -> if (v > 0) obj.put(k, v) }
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

@Entity(tableName = "checklist_items")
data class ChecklistItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val name: String,
    val isChecked: Boolean = false
)

@Entity(tableName = "travel_budgets")
data class TravelBudget(
    @PrimaryKey val travelId: Int,
    val transportCost: Long = 0,
    val accommodationCost: Long = 0,
    val foodCost: Long = 0,
    val souvenirCost: Long = 0,
    val otherCost: Long = 0
)

@Entity(tableName = "travel_photos")
data class TravelPhoto(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val photoUri: String
)

@Entity(tableName = "timeline_items")
data class TimelineItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val day: Int,
    val time: String,
    val activity: String,
    val note: String = ""
)

@Entity(tableName = "group_chat_messages")
data class GroupChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val sender: String,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sticky_notes")
data class StickyNote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val author: String,
    val content: String,
    val colorHex: String,
    val stickerEmoji: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "room_allocations")
data class RoomAllocation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val roomNumber: String,
    val roomName: String = "",
    val members: String,
    val note: String = ""
)

@Entity(tableName = "food_plans")
data class FoodPlan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val day: Int,
    val mealType: String,
    val restaurantName: String,
    val time: String = "",
    val isReserved: Boolean = false,
    val note: String = "",
    val addressOrLink: String = "",
    val cost: Long = 0L,
    val rating: Float = 4.0f
)

@Entity(tableName = "wish_places")
data class WishPlace(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int = 0,
    val name: String,
    val category: String = "観光",
    val area: String = "",
    val priority: Int = 3,
    val isVisited: Boolean = false,
    val note: String = "",
    val webUrl: String = "",
    val mapUrl: String = "",
    val estimatedCost: Long = 0L,
    val createdTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "travel_stamps")
data class TravelStamp(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val title: String,
    val spotCategory: String = "観光地",
    val stampIcon: String = "travel_onsen",
    val stampedByName: String = "パパ",
    val stampedAtTimestamp: Long = System.currentTimeMillis(),
    val colorHex: String = "#DC2626",
    val memo: String = ""
)

@Entity(tableName = "expense_records")
data class ExpenseRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
    val title: String,
    val amount: Long,
    val paidByMember: String = "パパ",
    val splitForMembers: String = "全員",
    val category: String = "飲食",
    val date: String = ""
)

@Entity(tableName = "ai_agent_memories")
data class AiAgentMemory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String,
    val memoryKey: String,
    val memoryValue: String,
    val importance: Int = 3,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "taxi_bookings")
data class TaxiBooking(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val travelId: Int,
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
    val timestamp: Long = System.currentTimeMillis()
)
