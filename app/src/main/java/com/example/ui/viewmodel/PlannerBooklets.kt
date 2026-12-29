package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.data.prefs.SavedShioriEdition
import com.example.domain.TripAnalyticsEngine
import com.example.service.ShioriPortableBundle
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.web.ShioriSyncBridge
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Booklets and trips that are passed on as files. */
abstract class PlannerBooklets(application: Application) : PlannerRecords(application) {
    override suspend fun buildPortableBundlesForPlans(planIds: List<Int>): List<ShioriPortableBundle> {
        val allPlans = repo.allTravelPlans.first()
        val targets = allPlans.filter { it.id in planIds }
        return targets.map { plan ->
            ShioriPortableBundle(
                plan = plan,
                timeline = repo.getTimeline(plan.id).first(),
                checklist = repo.getChecklist(plan.id).first(),
                foodPlans = repo.getFoodPlans(plan.id).first(),
                wishPlaces = repo.getWishPlaces(plan.id).first(),
                budget = repo.getBudget(plan.id).first()
            )
        }
    }

    override fun importPortableBundles(bundles: List<ShioriPortableBundle>) {
        if (bundles.isEmpty()) return
        val lang = currentLanguage()
        viewModelScope.launch {
            var lastNewId = -1
            bundles.forEach { bundle ->
                val newSyncId = UUID.randomUUID().toString()
                val newId = repo.dao.insertTravelPlan(
                    bundle.plan.copy(
                        id = 0,
                        syncId = newSyncId,
                        timestamp = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                ).toInt()
                TripAnalyticsEngine.repairLegacyTimelineSortOrders(bundle.timeline)
                    .forEach { repo.dao.insertTimelineItem(it.copy(id = 0, travelId = newId)) }
                bundle.checklist.forEach { repo.dao.insertChecklistItem(it.copy(id = 0, travelId = newId)) }
                bundle.foodPlans.forEach { repo.dao.insertFoodPlan(it.copy(id = 0, travelId = newId)) }
                bundle.wishPlaces.forEach { repo.dao.insertWishPlace(it.copy(id = 0, travelId = newId)) }
                bundle.budget?.let { repo.dao.insertBudget(it.copy(travelId = newId)) }
                lastNewId = newId
            }
            if (lastNewId > 0) selectPlan(lastNewId)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(portableImportDoneToast(bundles, lang))
        }
    }

    override fun saveShioriEdition(
        title: String,
        mode: String,
        stylePrompt: String,
        htmlContent: String
    ) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val safeHtml = ShioriHtmlSanitizer.sanitize(htmlContent, title, language = lang)
        val planId = uiState.value.activePlan?.id ?: 0
        val cleanTitle = title.trim().ifBlank { uiState.value.activePlan?.title ?: s.appTitle }.take(64)
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val edition = SavedShioriEdition(
                id = "shiori_${UUID.randomUUID().toString().take(8)}",
                planId = planId,
                title = cleanTitle,
                mode = mode,
                stylePrompt = stylePrompt.take(300),
                htmlContent = safeHtml,
                createdAt = now,
                updatedAt = now
            )
            val updated = listOf(edition) + uiState.value.prefs.savedShioriEditions
            settings.saveShioriEditions(updated)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastShioriSavedFmt.format(cleanTitle))
        }
    }

    override fun deleteShioriEdition(id: String) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.savedShioriEditions.filterNot { it.id == id }
            settings.saveShioriEditions(updated)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastShioriDeleted)
        }
    }
}
