package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.LocaleSyncHelper
import com.example.core.i18n.V61Translations
import com.example.data.models.Member
import com.example.data.models.UserAccount
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.service.CloudShareCodeManager
import com.example.service.GeminiService
import com.example.service.LocationService
import com.example.service.ShizukuManager
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.AiChatBubble
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How the app looks and behaves, and who uses it. */
abstract class PlannerSettings(application: Application) : PlannerAssistant(application) {
    override fun setHapticsEnabled(enabled: Boolean) {
        AppHapticsManager.syncEnabled(enabled)
        if (enabled) AppHapticsManager.play(appContext, HapticPattern.TICK)
        viewModelScope.launch {
            settings.setHapticsEnabled(enabled)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }

    // Settings & Account System
    override fun setTheme(id: ExpressiveThemeId) {
        viewModelScope.launch {
            settings.setTheme(id)
            // Picking a theme during a trip must show it, not the travel look on top of it.
            if (uiState.value.prefs.tripModeEnabled) settings.setTripAppTheme(false)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDarkMode(dark: Boolean) {
        viewModelScope.launch {
            settings.setDarkMode(dark)
            if (uiState.value.prefs.tripModeEnabled) settings.setTripAppTheme(false)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUiStyle(style: UiStyle) {
        viewModelScope.launch {
            settings.setUiStyle(style)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settings.setUseDynamicColor(enabled)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setOledBlack(oled: Boolean) {
        viewModelScope.launch {
            settings.setOledBlack(oled)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setFontScale(scale: Float) {
        viewModelScope.launch {
            settings.setFontScale(scale)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDisableInAppBrowser(disabled: Boolean) {
        viewModelScope.launch {
            settings.setDisableInAppBrowser(disabled)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setUseDefaultExternalBrowser(useExternal: Boolean) {
        viewModelScope.launch {
            settings.setUseDefaultExternalBrowser(useExternal)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setFlowingGradients(enabled: Boolean, speed: Float) {
        viewModelScope.launch {
            settings.setFlowingGradients(enabled, speed)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setDynamicIslandExpanded(expanded: Boolean) {
        viewModelScope.launch {
            settings.setDynamicIslandExpanded(expanded)
        }
    }
    override fun setAppLanguage(language: AppLanguage, applySystemLocale: Boolean) {
        viewModelScope.launch {
            settings.setAppLanguage(language.code)
            if (applySystemLocale) {
                LocaleSyncHelper.applyAppLocale(appContext, language)
            }
            val s = AppLocalization.stringsFor(language)
            if (_aiMessages.value.size == 1 && !_aiMessages.value.first().isUser) {
                _aiMessages.value = listOf(
                    AiChatBubble(
                        isUser = false,
                        text = s.services.greetingAiChat,
                        isLiveApi = GeminiService.hasValidApiKey()
                    )
                )
            }
            val activeGroup = _activeFamilyGroup.value
            _syncStatusLabel.value = when {
                activeGroup != null && _googleAuthState.value.isSignedIn -> s.services.syncRealtimeActiveFmt.format(activeGroup.inviteCode)
                _googleAuthState.value.isSignedIn -> s.services.syncSignedInNoGroup
                familySyncRepo.isAvailable() -> s.services.syncSignInHint
                else -> s.services.syncLocalOnly
            }
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            ShizukuManager.refreshStatus(appContext, language)
            ShioriSyncBridge.notifyAppRevision()
            refreshLocation(language)
            refreshWeather(language)
            refreshLiveNotificationIfActive(languageOverride = language)
            scheduleFullCloudAutoBackup()
        }
    }
    override fun setShizukuAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            settings.setShizukuAutoCheckUpdates(enabled)
            scheduleFullCloudAutoBackup()
        }
    }

    fun completeOnboarding(
        name: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        firstTripTitle: String = "",
        firstTripDest: String = "",
        importShareCode: String = ""
    ) {
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val cleanName = name.trim().ifBlank { s.services.defaultRoleLeader }
            repo.dao.insertUserAccount(
                UserAccount(
                    id = "main_user",
                    username = cleanName,
                    familyRole = familyRole,
                    avatarEmoji = avatar.ifBlank { "avatar_fox" },
                    preferences = preferences,
                    isAdmin = true
                )
            )
            // Whoever sets the app up is one of the family: without them the costs would be shared among the others only.
            if (name.isNotBlank() && repo.allMembers.first().isEmpty()) {
                repo.dao.insertMember(Member(code = "m1", name = cleanName, role = familyRole, avatar = avatar.ifBlank { "avatar_fox" }))
            }
            settings.setSelectedAccountId("main_user")
            settings.setOnboardingCompleted(true)

            val trimmedImport = importShareCode.trim()
            if (trimmedImport.isNotBlank()) {
                val decoded = if (trimmedImport.startsWith("{")) {
                    CloudShareCodeManager.importAnyFromJson(trimmedImport, lang)
                } else {
                    CloudShareCodeManager.decodeAnyFromShareString(trimmedImport, lang)
                }
                decoded.onSuccess { bundles ->
                    if (bundles.isNotEmpty()) {
                        importPortableBundles(bundles)
                    }
                }.onFailure { err ->
                    showToast(err.localizedMessage ?: V61Translations.onboardingShareCodeInvalid(lang))
                }
            } else if (firstTripTitle.isNotBlank() || firstTripDest.isNotBlank()) {
                createTravelPlan(
                    title = firstTripTitle.trim(),
                    destinations = firstTripDest.trim(),
                    days = s.services.defaultPlanDays,
                    transport = "",
                    accommodation = "",
                    reservationStatus = "",
                    startDateString = "",
                    homeLocation = "",
                    memo = preferences.trim()
                )
            }

            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = cleanName,
                        avatarEmoji = avatar.ifBlank { "avatar_fox" },
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = familyRole,
                        preferences = preferences,
                        language = lang
                    )
                }
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastWelcomeReady)
        }
    }

    override fun switchActiveAccount(accountId: String) {
        viewModelScope.launch {
            val target = repo.allUserAccounts.first().find { it.id == accountId } ?: return@launch
            settings.setSelectedAccountId(accountId)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = target.username,
                        avatarEmoji = target.avatarEmoji,
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = target.familyRole,
                        preferences = target.preferences,
                        themeColorHex = target.themeColorHex,
                        language = currentLanguage()
                    )
                }
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(currentStrings().services.toastAccountSwitchedFmt.format(target.username))
        }
    }

    override fun addOrUpdateAccount(
        id: String?,
        username: String,
        familyRole: String,
        avatar: String,
        preferences: String,
        isAdmin: Boolean,
        pinCode: String,
        colorHex: String
    ) {
        val s = currentStrings()
        val cleanName = username.trim()
        if (cleanName.isBlank()) {
            showToast(s.services.toastEnterDisplayName)
            return
        }
        viewModelScope.launch {
            val resolvedId = id?.takeIf { it.isNotBlank() } ?: "acc_${UUID.randomUUID().toString().take(8)}"
            val account = UserAccount(
                id = resolvedId,
                username = cleanName,
                familyRole = familyRole.ifBlank { "家族" },
                avatarEmoji = avatar.ifBlank { "avatar_fox" },
                themeColorHex = colorHex.ifBlank { "#FF6F91" },
                preferences = preferences.trim(),
                isAdmin = isAdmin,
                pinCode = pinCode.trim().take(8)
            )
            repo.dao.insertUserAccount(account)
            if (id.isNullOrBlank() || resolvedId == uiState.value.prefs.selectedAccountId) {
                settings.setSelectedAccountId(resolvedId)
            }
            if (_googleAuthState.value.isSignedIn) {
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = account.username,
                        avatarEmoji = account.avatarEmoji,
                        activeFamilyGroupCode = uiState.value.prefs.activeFamilyGroupCode,
                        familyRole = account.familyRole,
                        preferences = account.preferences,
                        themeColorHex = account.themeColorHex,
                        language = currentLanguage()
                    )
                }
            }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastAccountSavedFmt.format(account.username))
        }
    }

    override fun deleteLocalAccount(accountId: String) {
        viewModelScope.launch {
            val s = currentStrings()
            val all = repo.allUserAccounts.first()
            if (all.size <= 1) {
                showToast(s.services.toastCannotDeleteLastAccount)
                return@launch
            }
            val target = all.find { it.id == accountId } ?: return@launch
            repo.dao.deleteUserAccount(target)
            if (uiState.value.prefs.selectedAccountId == accountId) {
                val nextId = all.firstOrNull { it.id != accountId }?.id ?: "main_user"
                settings.setSelectedAccountId(nextId)
            }
            ShioriSyncBridge.notifyAppRevision()
            scheduleFullCloudAutoBackup()
            showToast(s.services.toastAccountDeletedFmt.format(target.username))
        }
    }

    // Location & Weather
    override fun refreshLocation(language: AppLanguage) {
        val targetLang = if (language == AppLanguage.SYSTEM && currentLanguage() != AppLanguage.SYSTEM) {
            currentLanguage()
        } else {
            language
        }
        viewModelScope.launch {
            _userLocation.value = LocationService.getCurrentLocation(appContext, targetLang)
        }
    }

    private val followers = MutableStateFlow(0)
    private val onScreen = MutableStateFlow(false)
    private var following: Job? = null

    override fun followLocation(on: Boolean) {
        followers.update { (it + if (on) 1 else -1).coerceAtLeast(0) }
        if (following != null) return
        following = viewModelScope.launch {
            // GPS costs battery, so it rests while the app is not to be seen.
            combine(followers, onScreen) { asked, seen -> asked > 0 && seen }.distinctUntilChanged().collectLatest { go ->
                if (go) LocationService.follow(appContext, currentLanguage()).collect { _userLocation.value = it }
            }
        }
    }

    fun appOnScreen(seen: Boolean) {
        onScreen.value = seen
    }
}
