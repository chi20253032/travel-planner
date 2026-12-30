package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.TaxiBooking
import com.example.data.models.TravelPhoto
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.receiver.MealPaceReceiver
import com.example.service.AppNotificationHelper
import com.example.service.PhotoTaken
import com.example.service.TaxiDispatchService
import com.example.service.TaxiProviderQuote
import com.example.service.web.ShioriSyncBridge
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Members, invitations, photos, health, games and memories. */
abstract class PlannerRecords(application: Application) : PlannerSettings(application) {
    // Members, Dynamic Onsen, Checklist, Budget, Expenses, Food, Wish, Notes, Rooms, Chat, Photos, Stamps
    override fun addMember(name: String, role: String, avatar: String, colorHex: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.care.toastEnterMemberName)
            return
        }
        viewModelScope.launch {
            val code = "m_${UUID.randomUUID().toString().take(8)}"
            repo.dao.insertMember(
                Member(
                    code = code,
                    name = name.trim(),
                    role = role,
                    avatar = avatar.ifBlank { "avatar_member" },
                    colorHex = colorHex
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastMemberAddedFmt.format(name.trim()))
        }
    }

    override fun saveMember(member: Member) {
        viewModelScope.launch {
            repo.dao.insertMember(member)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun deleteMember(member: Member) {
        viewModelScope.launch {
            repo.dao.deleteOnsenPlansForMember(member.code)
            repo.dao.deleteMember(member)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addBathType(rawName: String) {
        val s = currentStrings()
        val cleaned = rawName.trim()
        if (cleaned.isBlank()) {
            showToast(s.services.toastEnterBathType)
            return
        }
        val current = uiState.value.prefs.customBathTypes
        if (current.any { it.equals(cleaned, ignoreCase = true) }) {
            showToast(s.services.toastBathTypeExistsFmt.format(cleaned))
            return
        }
        viewModelScope.launch {
            settings.setCustomBathTypes(current + cleaned)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastBathTypeAddedFmt.format(cleaned))
        }
    }

    override fun deleteBathType(bathType: String) {
        val s = currentStrings()
        val current = uiState.value.prefs.customBathTypes
        if (current.size <= 1) {
            showToast(s.services.toastBathTypeMinOne)
            return
        }
        val remaining = current.filterNot { it == bathType }
        viewModelScope.launch {
            settings.setCustomBathTypes(remaining)
            val allPlans = repo.dao.getAllOnsenPlansOnce()
            allPlans.forEach { op ->
                val cleaned = op.withoutBathType(bathType, remaining)
                repo.dao.updateOnsenPlan(cleaned)
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastBathTypeDeletedFmt.format(bathType))
        }
    }

    override fun addInvite(contact: String, role: String, permission: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        if (contact.isBlank()) {
            showToast(s.collab.toastEnterInvite)
            return
        }
        val code = FirestoreFamilySyncRepository.generateFamCode()
        viewModelScope.launch {
            repo.dao.insertGroupShareInvite(
                GroupShareInvite(
                    contactEmailOrPhone = contact.trim(),
                    invitedRole = role,
                    permission = permission,
                    status = "招待中",
                    inviteCode = code
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(inviteIssuedToast(code, lang))
        }
    }

    override fun redeemInviteCode(rawCode: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(rawCode)
        if (normalized.isBlank()) {
            showToast(s.collab.toastEnterFamCode)
            return
        }
        if (FirestoreFamilySyncRepository.isValidFamCode(normalized) && _googleAuthState.value.isSignedIn) {
            joinFamilyGroupByCode(normalized)
            return
        }
        viewModelScope.launch {
            val invites = repo.dao.getAllGroupShareInvites().first()
            val match = invites.find { it.inviteCode.equals(normalized, ignoreCase = true) }
            if (match != null) {
                repo.dao.updateGroupShareInvite(match.copy(status = "参加確定"))
                val existingMembers = repo.dao.getAllMembers().first()
                if (existingMembers.none { it.name == match.contactEmailOrPhone }) {
                    val code = "m_${UUID.randomUUID().toString().take(8)}"
                    repo.dao.insertMember(
                        Member(
                            code = code,
                            name = match.contactEmailOrPhone,
                            role = match.invitedRole,
                            avatar = "ticket",
                            colorHex = "#6366F1"
                        )
                    )
                }
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                ShioriSyncBridge.notifyAppRevision()
                scheduleFullCloudAutoBackup()
                showToast(inviteLocalJoinedToast(match.inviteCode, match.contactEmailOrPhone, lang))
            } else if (FirestoreFamilySyncRepository.isValidFamCode(normalized)) {
                showToast(s.services.toastJoinNeedAuthFmt.format(normalized))
            } else {
                showToast(s.services.toastInvalidFamCode)
            }
        }
    }

    override fun deleteInvite(invite: GroupShareInvite) {
        viewModelScope.launch {
            repo.dao.deleteGroupShareInvite(invite)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addPhotoUri(uriString: String) {
        val travelId = resolveActiveTravelId() ?: return
        viewModelScope.launch {
            repo.dao.insertPhoto(PhotoTaken.read(appContext, TravelPhoto(travelId = travelId, photoUri = uriString)))
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun readPhotoDetails() {
        viewModelScope.launch {
            repo.dao.getAllPhotosOnce().filter { it.takenAt.isEmpty() }.forEach { photo ->
                val read = PhotoTaken.read(appContext, photo)
                repo.dao.setPhotoTaken(read.id, read.takenAt, read.latitude, read.longitude)
            }
        }
    }

    override fun buildTaxiQuotes(
        origin: String,
        destination: String,
        distanceKm: Double,
        hasChildSeat: Boolean,
        language: AppLanguage
    ): List<TaxiProviderQuote> = TaxiDispatchService.buildQuotes(
        context = appContext,
        origin = origin,
        destination = destination,
        distanceKm = distanceKm,
        hasChildSeat = hasChildSeat,
        language = language
    )

    override fun recordTaxiBooking(quote: TaxiProviderQuote, origin: String, destination: String, hasChildSeat: Boolean) {
        val travelId = resolveActiveTravelId() ?: return
        val s = currentStrings()
        viewModelScope.launch {
            repo.dao.insertTaxiBooking(
                TaxiBooking(
                    travelId = travelId,
                    provider = quote.providerId,
                    origin = origin,
                    destination = destination,
                    estimatedFareJpy = quote.estimatedFareJpy,
                    estimatedMinutes = quote.estimatedMinutes,
                    vehicleType = quote.vehicleType,
                    hasChildSeat = hasChildSeat,
                    status = s.services.defaultTaxCalledStatus,
                    deepLinkUrl = quote.deepLinkUrl,
                    webFallbackUrl = quote.webFallbackUrl
                )
            )
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            TaxiDispatchService.launchDispatch(appContext, quote)
        }
    }

    // Care, Hydration, Health Passport, Capsules, Bingo, Crowd Spots, Extensions
    override fun addHydration(deltaMl: Int) {
        val lang = currentLanguage()
        viewModelScope.launch {
            val (before, after) = settings.addHydration(deltaMl)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (uiState.value.prefs.hydrationTargetMl in (before + 1)..after) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                val (alertTitle, alertBody) = hydrationGoalAlert(lang)
                AppNotificationHelper.showCareAlert(appContext, alertTitle, alertBody, language = lang)
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun pruneMealLog() {
        viewModelScope.launch { settings.pruneMealLog(System.currentTimeMillis()) }
    }

    override fun startMeal() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            settings.setMealStarted(now)
            MealPaceReceiver.schedule(appContext, now)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (!AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast("通知が許可されていないため、15分後のお知らせは届きません")
            }
        }
    }

    override fun logMeal(amount: MealAmount) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            MealPaceReceiver.cancel(appContext)
            settings.updateMealLog { MealGuard.add(it, amount, now) }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            showToast(MealGuard.status(settings.stateFlow.first().mealLogJson, 0L, now).title)
        }
    }

    override fun undoMeal() {
        viewModelScope.launch {
            MealPaceReceiver.cancel(appContext)
            val eating = MealGuard.isEating(settings.stateFlow.first().mealStartedAtMs, System.currentTimeMillis())
            settings.updateMealLog { if (eating) it else MealGuard.removeLast(it) }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun resetHydration() {
        viewModelScope.launch {
            settings.setHydration(0)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun updateChildTemp(memberName: String, newTemp: Float) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.childPassports.map {
                if (it.memberName == memberName) it.copy(latestTempC = newTemp) else it
            }
            settings.saveChildPassports(updated)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addTimeCapsule(title: String, openYear: Int, author: String, message: String) {
        val s = currentStrings()
        if (title.isBlank() || message.isBlank()) {
            showToast(s.wallet.toastEnterCapsule)
            return
        }
        viewModelScope.launch {
            val entry = TimeCapsuleEntry(
                id = "cap_${UUID.randomUUID()}",
                title = title.trim(),
                targetOpenYear = openYear.coerceIn(2025, 2100),
                author = author.ifBlank { resolveDefaultActorName() },
                message = message.trim(),
                memorySummary = uiState.value.activePlan?.title ?: s.services.defaultMilestoneTitle,
                createdAt = java.time.LocalDate.now().toString()
            )
            settings.saveTimeCapsules(listOf(entry) + uiState.value.prefs.timeCapsules)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastCapsuleSealedFmt.format(entry.targetOpenYear))
        }
    }

    override fun toggleBingoCell(index: Int) {
        viewModelScope.launch {
            val updated = uiState.value.prefs.bingoItems.map {
                if (it.index == index) it.copy(isCompleted = !it.isCompleted) else it
            }
            settings.saveBingoItems(updated)
            val cleared = updated.find { it.index == index }?.isCompleted == true
            AppHapticsManager.play(appContext, if (cleared) HapticPattern.SUCCESS else HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addCustomRendezvousSpot(name: String, lat: Double, lon: Double, note: String) {
        val s = currentStrings()
        if (name.isBlank()) {
            showToast(s.wallet.toastEnterStampSpot)
            return
        }
        viewModelScope.launch {
            val spot = RendezvousSpot(
                id = "custom_${UUID.randomUUID()}",
                name = name.trim(),
                category = "カスタム",
                latitude = lat,
                longitude = lon,
                note = note.ifBlank { s.services.defaultCustomSpotNote },
                iconEmoji = "pin"
            )
            settings.saveCustomSpots(listOf(spot) + uiState.value.prefs.customRendezvousSpots)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastSpotSavedFmt.format(name.trim()))
        }
    }

    override fun toggleExtension(id: String) {
        viewModelScope.launch {
            val cur = uiState.value.prefs.enabledExtensions.toMutableSet()
            if (cur.contains(id)) cur.remove(id) else cur.add(id)
            settings.saveEnabledExtensions(cur)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun addCustomSticker(sticker: String) {
        if (sticker.isBlank()) {
            showToast(currentStrings().collab.toastEnterSticker)
            return
        }
        viewModelScope.launch {
            val list = (listOf(sticker.trim()) + uiState.value.prefs.customStickers).distinct()
            settings.saveCustomStickers(list)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    override fun updateShioriConfig(templateId: Int, color: String, customTitle: String, stickersCsv: String) {
        viewModelScope.launch {
            settings.setShioriConfig(templateId, color, customTitle, stickersCsv)
            ShioriSyncBridge.notifyAppRevision()
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastShioriUpdated)
        }
    }
}
