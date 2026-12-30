package com.example.ui.viewmodel

import android.app.Application
import android.app.StatusBarManager
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import com.example.receiver.TripModeAutoReceiver
import com.example.service.AppNotificationHelper
import com.example.service.ShizukuConnectionState
import com.example.service.ShizukuManager
import com.example.service.TripModeController
import com.example.service.TripModeTileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val TILE_MANUAL_HINT = "自動で追加できませんでした。クイック設定の編集画面から「旅行モード」を追加してください"
private const val TRIP_AUTO_RECHECK_MS = 60_000L

/** Trip mode, the widget and the reminders. */
abstract class PlannerTripMode(application: Application) : PlannerSystem(application) {
    override fun setTripReminders(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripReminders(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            if (enabled && !AppNotificationHelper.hasNotificationPermission(appContext)) {
                showToast("通知が許可されていないため、お知らせは届きません")
            }
        }
    }

    protected fun observeWidget() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                repo.allTravelPlans,
                repo.dao.observeAllTimelineItems(),
                repo.dao.observeAllChecklistItems(),
                settings.stateFlow.map { Triple(it.hydrationMl, it.hydrationTargetMl, it.appLanguageCode) }.distinctUntilChanged()
            ) { plans, timeline, things, water -> listOf(plans, timeline, things, water) }
                .distinctUntilChanged()
                .conflate()
                .collect {
                    runCatching { com.example.widget.TripWidget.refresh(appContext) }
                    kotlinx.coroutines.delay(1_000L)
                }
        }
    }

    protected fun observeTripReminders() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                repo.allTravelPlans,
                repo.dao.observeAllTimelineItems(),
                settings.stateFlow.map { it.tripReminders }.distinctUntilChanged()
            ) { plans, timeline, enabled -> Triple(plans, timeline, enabled) }
                .distinctUntilChanged()
                .conflate()
                .collect { (plans, timeline, enabled) ->
                    com.example.receiver.TripReminderReceiver.schedule(appContext, plans, timeline, enabled)
                    kotlinx.coroutines.delay(1_000L)
                }
        }
    }

    override fun activateTripModePreset(preset: TripModePreset) {
        if (preset == TripModePreset.OFF) {
            deactivateTripModeAndRestore()
            return
        }
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val outcome = TripModeController.activateManually(appContext, settings, preset, lang)
            if (outcome.success) AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(outcome.message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    override fun deactivateTripModeAndRestore() {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            val outcome = TripModeController.deactivateManually(appContext, settings, lang)
            if (outcome.success) AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(outcome.message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    /** Re-checks the trip dates while the app is open; [TripModeAutoReceiver] covers the rest. */
    protected fun observeTripAutoMode() {
        viewModelScope.launch {
            combine(
                settings.stateFlow
                    .map { (it.tripAutoMode || it.tripSmartMode) to (it.tripSmartMode && it.tripModeEnabled) }
                    .distinctUntilChanged(),
                repo.allTravelPlans
                    .map { plans -> plans.map { listOf(it.syncId, it.startDateString, it.days, it.reservationStatus) } }
                    .distinctUntilChanged(),
                ShizukuManager.state.map { it is ShizukuConnectionState.Connected }.distinctUntilChanged(),
                flow {
                    while (true) {
                        emit(Unit)
                        kotlinx.coroutines.delay(TRIP_AUTO_RECHECK_MS)
                    }
                }
            ) { mode, _, _, _ -> mode }.collect { (auto, smart) ->
                if (!auto) {
                    TripModeAutoReceiver.cancel(appContext)
                    return@collect
                }
                TripModeAutoReceiver.schedule(appContext, frequent = smart)
                TripModeController.runAuto(appContext, settings)?.let { showToast(it.message) }
            }
        }
    }

    override fun setTripAutoMode(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripAutoMode(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setTripSmartMode(enabled: Boolean) {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            showToast(TripModeController.setSmartMode(appContext, settings, enabled, lang).message)
            refreshLiveNotificationIfActive(languageOverride = lang)
        }
    }

    override fun setTripLook(look: TripLook) {
        val lang = currentLanguage()
        viewModelScope.launch {
            AppHapticsManager.play(appContext, HapticPattern.TICK)
            TripModeController.setLook(appContext, settings, look, lang)?.let { if (!it.success) showToast(it.message) }
        }
    }

    override fun requestTripModeTile() {
        runCatching {
            TripModeTileService.requestAdd(appContext) { result ->
                val message = when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "クイック設定に「旅行モード」を追加しました"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "クイック設定に追加済みです"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
                    else -> TILE_MANUAL_HINT
                }
                message?.let { showToast(it) }
            }
        }.onFailure { showToast(TILE_MANUAL_HINT) }
    }

    override fun setTripAppTheme(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripAppTheme(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun refreshSystemTripStatus() {
        if (!ShizukuManager.isConnected()) {
            showToast("Shizuku未接続のため端末ステータスを取得できません")
            return
        }
        viewModelScope.launch {
            ShizukuManager.fetchSystemTripStatus(appContext, currentLanguage()).onFailure { err ->
                showToast("端末状態の取得に失敗しました: ${err.message ?: "-"}")
            }
        }
    }

    override fun setTripKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTripKeepScreenOn(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setWindowWeather(weather: com.example.data.prefs.WindowWeather) {
        viewModelScope.launch {
            settings.setWindowWeather(weather)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setExpLowPowerGlass(enabled: Boolean) {
        viewModelScope.launch {
            settings.setExpLowPowerGlass(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }

    override fun setExpDepartureBufferRadar(enabled: Boolean) {
        viewModelScope.launch {
            settings.setExpDepartureBufferRadar(enabled)
            AppHapticsManager.play(appContext, HapticPattern.TICK)
        }
    }
}
