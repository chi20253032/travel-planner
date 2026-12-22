package com.example.service

import android.content.Context
import android.os.SystemClock
import com.example.core.i18n.AppLanguage
import com.example.data.db.AppDatabase
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.TripModePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Single entry point for switching trip mode, shared by the app UI and the background schedule.
 * Every switch runs under one lock so a manual tap and an automatic change cannot interleave.
 */
object TripModeController {
    data class Outcome(val message: String, val success: Boolean = true)

    private const val PHONE_RETRY_MS = 30 * 60_000L
    private val mutex = Mutex()
    /** Zero when the phone accepted the last change; guarded by [mutex]. */
    private var phoneFailedAtMs = 0L

    /** Off the main thread, so holding the lock never depends on the UI being responsive. */
    private suspend fun <T> exclusive(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { mutex.withLock { block() } }

    suspend fun activateManually(
        context: Context,
        settings: AppSettingsDataStore,
        preset: TripModePreset,
        language: AppLanguage
    ): Outcome = exclusive {
        settings.setTripAutoPreset(preset.code)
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
        val plans = AppDatabase.getDatabase(context).travelDao().getAllTravelPlans().first()
        // After a failure, retry the phone only now and then instead of on every check.
        val phoneReady = ShizukuManager.isConnected() &&
            SystemClock.elapsedRealtime().let { phoneFailedAtMs == 0L || it - phoneFailedAtMs >= PHONE_RETRY_MS }
        when (val action = TripAutoMode.decide(prefs, plans, phoneReady)) {
            TripAutoAction.None -> null
            is TripAutoAction.Adopt -> {
                settings.setTripAutoKeys(activeKey = action.tripKey)
                null
            }
            is TripAutoAction.TurnOn -> {
                settings.setTripAutoKeys(activeKey = action.tripKey, suppressedKey = "")
                val outcome = activate(context, settings, TripAutoMode.autoPreset(prefs), language)
                outcome.copy(message = "「${action.plan.title}」の日程になりました。${outcome.message}")
            }
            TripAutoAction.TurnOff -> {
                settings.setTripAutoKeys(activeKey = "")
                deactivate(context, settings, language)
            }
            TripAutoAction.ApplyToPhone ->
                activate(context, settings, TripModePreset.fromCode(prefs.tripModePreset), language).takeIf { it.success }
            TripAutoAction.RestorePhone -> deactivate(context, settings, language).takeIf { it.success }
        }
    }

    private suspend fun ongoingKey(context: Context): String {
        val plans = AppDatabase.getDatabase(context).travelDao().getAllTravelPlans().first()
        return TripAutoMode.ongoingTrip(plans)?.let { TripAutoMode.tripKey(it) }.orEmpty()
    }

    private suspend fun activate(
        context: Context,
        settings: AppSettingsDataStore,
        preset: TripModePreset,
        language: AppLanguage
    ): Outcome {
        if (!ShizukuManager.isConnected()) {
            settings.setTripModeState(enabled = true, presetCode = preset.code)
            return Outcome("アプリ内旅行中モード「${preset.labelJa}」をONにしました（Shizuku接続でスマホ全体にも適用できます）")
        }
        return ShizukuManager.activateTripModePreset(
            context = context,
            preset = preset,
            existingSnapshotJson = settings.stateFlow.first().tripModeSnapshotJson,
            language = language,
            onSnapshotReady = { settings.setTripModeSnapshot(it) }
        ).fold(
            onSuccess = { applied ->
                phoneFailedAtMs = 0L
                settings.setTripModeState(enabled = true, presetCode = preset.code, snapshotJson = applied.snapshotJson)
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
        )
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
            return Outcome("旅行中モードを終了しました")
        }
        if (!ShizukuManager.isConnected()) {
            settings.setTripModeState(enabled = false, presetCode = off)
            return Outcome("旅行中モードを終了しました。スマホの設定はShizuku接続後に「元に戻す」で復元できます", success = false)
        }
        return ShizukuManager.restoreSystemFromTripSnapshot(context, snapshot, language).fold(
            onSuccess = { summary ->
                phoneFailedAtMs = 0L
                settings.setTripModeState(enabled = false, presetCode = off, snapshotJson = "")
                Outcome(summary)
            },
            onFailure = { err ->
                phoneFailedAtMs = SystemClock.elapsedRealtime()
                // Keep the backup so the restore can be retried.
                settings.setTripModeState(enabled = false, presetCode = off)
                Outcome("復元を保留しました（再接続後に「元に戻す」を押してください: ${err.message ?: "未接続"}）", success = false)
            }
        )
    }
}
