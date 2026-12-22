package com.example.data.sync

import com.example.data.dao.TravelDao
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelStamp
import com.example.data.models.WishPlace
import kotlinx.coroutines.flow.first

object DataDeduplicationManager {

    suspend fun smartSaveTimelineItem(dao: TravelDao, item: TimelineItem): Boolean {
        val existing = dao.getTimelineForTravel(item.travelId).first()
        val normActivity = item.activity.trim().lowercase()
        val duplicate = existing.any {
            it.day == item.day &&
                it.time.trim() == item.time.trim() &&
                it.activity.trim().lowercase() == normActivity
        }
        if (duplicate) return false
        val normalized = if (item.sortOrder > 0) {
            item
        } else {
            item.copy(sortOrder = com.example.domain.TripAnalyticsEngine.nextSortOrderForDay(existing, item.day))
        }
        dao.insertTimelineItem(normalized)
        return true
    }

    suspend fun smartSaveChecklistItem(dao: TravelDao, item: ChecklistItem): Boolean {
        val existing = dao.getChecklistForTravel(item.travelId).first()
        val normName = item.name.trim().lowercase()
        val duplicate = existing.any { it.name.trim().lowercase() == normName }
        if (duplicate) return false
        dao.insertChecklistItem(item)
        return true
    }

    suspend fun smartSaveFoodPlan(dao: TravelDao, food: FoodPlan): Boolean {
        val existing = dao.getFoodPlansForTravel(food.travelId).first()
        val normRestaurant = food.restaurantName.trim().lowercase()
        val duplicate = existing.any {
            it.day == food.day &&
                it.mealType.trim() == food.mealType.trim() &&
                it.restaurantName.trim().lowercase() == normRestaurant
        }
        if (duplicate) return false
        dao.insertFoodPlan(food)
        return true
    }

    suspend fun smartSaveWishPlace(dao: TravelDao, place: WishPlace): Boolean {
        val existing = dao.getWishPlacesForTravel(place.travelId).first()
        val normName = place.name.trim().lowercase()
        val duplicate = existing.any { it.name.trim().lowercase() == normName }
        if (duplicate) return false
        dao.insertWishPlace(place)
        return true
    }

    suspend fun smartSaveStickyNote(dao: TravelDao, note: StickyNote): Boolean {
        val existing = dao.getStickyNotesForTravel(note.travelId).first()
        val duplicate = existing.any {
            it.author.trim() == note.author.trim() &&
                it.content.trim() == note.content.trim()
        }
        if (duplicate) return false
        dao.insertStickyNote(note)
        return true
    }

    suspend fun smartSaveStamp(dao: TravelDao, stamp: TravelStamp): Boolean {
        val existing = dao.getStampsForTravel(stamp.travelId).first()
        val duplicate = existing.any {
            it.title.trim().lowercase() == stamp.title.trim().lowercase() &&
                it.stampedByName.trim() == stamp.stampedByName.trim()
        }
        if (duplicate) return false
        dao.insertStamp(stamp)
        return true
    }

    suspend fun smartSaveExpense(dao: TravelDao, expense: ExpenseRecord): Boolean {
        val existing = dao.getExpensesForTravel(expense.travelId).first()
        val duplicate = existing.any {
            it.title.trim().lowercase() == expense.title.trim().lowercase() &&
                it.amount == expense.amount &&
                it.paidByMember.trim() == expense.paidByMember.trim() &&
                it.date.trim() == expense.date.trim()
        }
        if (duplicate) return false
        dao.insertExpense(expense)
        return true
    }

    suspend fun deduplicateAllData(dao: TravelDao, travelId: Int): Int {
        var removedCount = 0

        val timeline = dao.getTimelineForTravel(travelId).first()
        val seenTimeline = mutableSetOf<String>()
        timeline.forEach { item ->
            val key = "${item.day}|${item.time.trim()}|${item.activity.trim().lowercase()}"
            if (!seenTimeline.add(key)) {
                dao.deleteTimelineItem(item)
                removedCount++
            }
        }

        val checklist = dao.getChecklistForTravel(travelId).first()
        val seenChecklist = mutableSetOf<String>()
        checklist.forEach { item ->
            val key = item.name.trim().lowercase()
            if (!seenChecklist.add(key)) {
                dao.deleteChecklistItem(item)
                removedCount++
            }
        }

        val foods = dao.getFoodPlansForTravel(travelId).first()
        val seenFood = mutableSetOf<String>()
        foods.forEach { item ->
            val key = "${item.day}|${item.mealType.trim()}|${item.restaurantName.trim().lowercase()}"
            if (!seenFood.add(key)) {
                dao.deleteFoodPlan(item)
                removedCount++
            }
        }

        val wishes = dao.getWishPlacesForTravel(travelId).first()
        val seenWishes = mutableSetOf<String>()
        wishes.forEach { item ->
            val key = item.name.trim().lowercase()
            if (!seenWishes.add(key)) {
                dao.deleteWishPlace(item)
                removedCount++
            }
        }

        val notes = dao.getStickyNotesForTravel(travelId).first()
        val seenNotes = mutableSetOf<String>()
        notes.forEach { note ->
            val key = "${note.author.trim()}|${note.content.trim()}"
            if (!seenNotes.add(key)) {
                dao.deleteStickyNote(note)
                removedCount++
            }
        }

        return removedCount
    }
}
