package com.example.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import com.example.core.i18n.AppLanguage
import com.example.data.db.AppDatabase
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.TripLook
import com.example.domain.TripModePreset
import com.example.domain.tripLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime

/**
 * Single entry point for switching trip mode, shared by the app UI and the background schedule.
 * Every switch runs under one lock so a manual tap and an automatic change cannot interleave.
 */
object TripModeController {
    /** [quiet] marks routine smart switches that are not worth a notification. */
    data class Outcome(val message: String, val success: Boolean = true, val quiet: Boolean = false)

    private const val BINDER_WAIT_MS = 4_000L
    private const val PHONE_RETRY_MS = 30 * 60_000L
    private val mutex = Mutex()
    /** Zero when the phone accepted the last change; guarded by [mutex]. */
    private var phoneFailedAtMs = 0L

    /** Off the main thread, so holding the lock never depends on the UI being responsive. */
    private suspend fun <T> exclusive(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { mutex.withLock { block() } }

    /** Background entry points start in a fresh process, which gets the Shizuku binder a moment later. */
    suspend fun awaitPhone(context: Context, language: AppLanguage) {
        ShizukuManager.initialize(context, language)
        withTimeoutOrNull(BINDER_WAIT_MS) {
            ShizukuManager.state.first { it is ShizukuConnectionState.Connected }
        }
    }

    suspend fun setSmartMode(
        context: Context,
        settings: AppSettingsDataStore,
        enabled: Boolean,
        language: AppLanguage
    ): Outcome = exclusive {
        settings.setTripSmartMode(enabled)
        if (!enabled) return@exclusive Outcome("おまかせを終了しました。今のモードのまま固定します", quiet = true)
        settings.setTripAutoKeys(activeKey = ongoingKey(context), suppressedKey = "")
        val preset = smartPreset(context, settings.stateFlow.first())
        activate(context, settings, preset, language).let { it.copy(message = "おまかせ：${it.message}") }
    }

    /** Quick settings tile: ends trip mode, or starts it the way the user last used it. */
    suspend fun toggle(context: Context, settings: AppSettingsDataStore): Outcome {
        val prefs = settings.stateFlow.first()
        val language = AppLanguage.fromCode(prefs.appLanguageCode)
        return when {
            prefs.tripModeEnabled -> deactivateManually(context, settings, language)
            prefs.tripSmartMode || prefs.tripAutoPreset.isBlank() -> setSmartMode(context, settings, true, language)
            else -> activateManually(context, settings, TripAutoMode.autoPreset(prefs), language)
        }
    }

    /** Saves the look and, while trip mode is on, shows it right away. */
    suspend fun setLook(
        context: Context,
        settings: AppSettingsDataStore,
        look: TripLook,
        language: AppLanguage
    ): Outcome? = exclusive {
        settings.setTripLook(look)
        val prefs = settings.stateFlow.first()
        if (!prefs.tripModeEnabled || !ShizukuManager.isConnected()) return@exclusive null
        activate(context, settings, TripModePreset.fromCode(prefs.tripModePreset), language)
    }

    private suspend fun smartPreset(context: Context, prefs: AppPreferencesState): TripModePreset {
        val dao = AppDatabase.getDatabase(context).travelDao()
        val trip = TripAutoMode.ongoingTrip(dao.getAllTravelPlans().first(), dao.getAllTimelineItemsOnce())
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val now = LocalTime.now()
        return TripAutoMode.smartPreset(
            current = TripModePreset.fromCode(prefs.tripModePreset),
            day = trip?.let { TripAutoMode.dayNumber(it) },
            timeline = trip?.let { dao.getTimelineForTravel(it.id).first() }.orEmpty(),
            nowMinutes = now.hour * 60 + now.minute,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else -1,
            charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        )
    }

    suspend fun activateManually(
        context: Context,
        settings: AppSettingsDataStore,
        preset: TripModePreset,
        language: AppLanguage
    ): Outcome = exclusive {
        // The night preset suits one evening, not the start of the next trip.
        if (preset != TripModePreset.NIGHT_REST) settings.setTripAutoPreset(preset.code)
        // Picking a preset by hand means staying on it.
        settings.setTripSmartMode(false)
        settings.setTripAutoKeys(activeKey = ongoingKey(context), suppressedKey = "")
        activate(context, settings, preset, language)
    }

    suspend fun deactivateManually(
        context: Context,
        settings: AppSettingsDataStore,
        language: AppLanguage
    ): Outcome = exclusive {
        // Remember the trip so automatic mode does not switch back on against the user's choice.
        settings.setTripAutoKeys(activeKey = "", suppressedKey = ongoingKey(context))
        deactivate(context, settings, language)
    }

    /** Applies whatever the trip dates call for. Returns null when nothing changed for the user. */
    suspend fun runAuto(context: Context, settings: AppSettingsDataStore): Outcome? = exclusive {
        val prefs = settings.stateFlow.first()
        val language = AppLanguage.fromCode(prefs.appLanguageCode)
        val dao = AppDatabase.getDatabase(context).travelDao()
        val plans = dao.getAllTravelPlans().first()
        // After a failure, retry the phone only now and then instead of on every check.
        val phoneReady = ShizukuManager.isConnected() &&
            SystemClock.elapsedRealtime().let { phoneFailedAtMs == 0L || it - phoneFailedAtMs >= PHONE_RETRY_MS }
        val smart = if (prefs.tripSmartMode) smartPreset(context, prefs) else null
        when (val action = TripAutoMode.decide(prefs, plans, phoneReady, smart, dao.getAllTimelineItemsOnce())) {
            TripAutoAction.None -> null
            is TripAutoAction.Adopt -> {
                settings.setTripAutoKeys(activeKey = action.tripKey)
                null
            }
            is TripAutoAction.TurnOn -> {
                settings.setTripAutoKeys(activeKey = action.tripKey, suppressedKey = "")
                val outcome = activate(context, settings, smart ?: TripAutoMode.autoPreset(prefs), language)
                outcome.copy(message = "「${action.plan.title}」の日程になりました。${outcome.message}")
            }
            TripAutoAction.TurnOff -> {
                settings.setTripAutoKeys(activeKey = "")
                deactivate(context, settings, language)
            }
            is TripAutoAction.SwitchTo -> activate(context, settings, action.preset, language)
                .let { it.copy(message = "おまかせ：${it.message}", quiet = true) }
            TripAutoAction.ApplyToPhone ->
                activate(context, settings, TripModePreset.fromCode(prefs.tripModePreset), language).takeIf { it.success }
            TripAutoAction.RestorePhone -> deactivate(context, settings, language).takeIf { it.success }
        }
    }

    private suspend fun ongoingKey(context: Context): String {
        val dao = AppDatabase.getDatabase(context).travelDao()
        return TripAutoMode.ongoingTrip(dao.getAllTravelPlans().first(), dao.getAllTimelineItemsOnce())?.let { TripAutoMode.tripKey(it) }.orEmpty()
    }

    private suspend fun activate(
        context: Context,
        settings: AppSettingsDataStore,
        preset: TripModePreset,
        language: AppLanguage
    ): Outcome {
        val prefs = settings.stateFlow.first()
        if (!ShizukuManager.isConnected()) {
            settings.setTripModeState(enabled = true, presetCode = preset.code)
            TripModeTileService.refresh(context)
            return Outcome("アプリ内旅行中モード「${preset.labelJa}」をONにしました（Shizuku接続でスマホ全体にも適用できます）")
        }
        return ShizukuManager.activateTripModePreset(
            context = context,
            preset = preset,
            existingSnapshotJson = prefs.tripModeSnapshotJson,
            language = language,
            look = prefs.tripLook,
            onSnapshotReady = { settings.setTripModeSnapshot(it) }
        ).fold(
            onSuccess = { applied ->
                phoneFailedAtMs = 0L
                settings.setTripModeState(enabled = true, presetCode = preset.code, snapshotJson = applied.snapshotJson)
                settings.setTripPhoneApplied(prefs.tripLook.signature(preset))
                Outcome(applied.summary)
            },
            onFailure = { err ->
                phoneFailedAtMs = SystemClock.elapsedRealtime()
                settings.setTripModeState(enabled = true, presetCode = preset.code)
                Outcome(
                    "アプリ内旅行中モード「${preset.labelJa}」をONにしました（スマホ全体への適用に失敗: ${err.message ?: "未応答"}）",
                    success = false
                )
            }
        ).also { TripModeTileService.refresh(context) }
    }

    private suspend fun deactivate(
        context: Context,
        settings: AppSettingsDataStore,
        language: AppLanguage
    ): Outcome {
        val off = TripModePreset.OFF.code
        val snapshot = settings.stateFlow.first().tripModeSnapshotJson
        if (snapshot.isBlank()) {
            settings.setTripModeState(enabled = false, presetCode = off)
            TripModeTileService.refresh(context)
            return Outcome("旅行中モードを終了しました")
        }
        if (!ShizukuManager.isConnected()) {
            settings.setTripModeState(enabled = false, presetCode = off)
            TripModeTileService.refresh(context)
            return Outcome("旅行中モードを終了しました。スマホの設定はShizuku接続後に「元に戻す」で復元できます", success = false)
        }
        return ShizukuManager.restoreSystemFromTripSnapshot(context, snapshot, language).fold(
            onSuccess = { summary ->
                phoneFailedAtMs = 0L
                settings.setTripModeState(enabled = false, presetCode = off, snapshotJson = "")
                settings.setTripPhoneApplied("")
                Outcome(summary)
            },
            onFailure = { err ->
                phoneFailedAtMs = SystemClock.elapsedRealtime()
                // Keep the backup so the restore can be retried.
                settings.setTripModeState(enabled = false, presetCode = off)
                Outcome("復元を保留しました（再接続後に「元に戻す」を押してください: ${err.message ?: "未接続"}）", success = false)
            }
        ).also { TripModeTileService.refresh(context) }
    }
}
