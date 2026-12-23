package com.example.service

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripModePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Turns trip mode on and off from Android's quick settings panel, without opening the app. */
class TripModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val settings = AppSettingsDataStore(applicationContext)
        scope.launch { render(settings) }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { switchMode() } else switchMode()
    }

    private fun switchMode() {
        val context = applicationContext
        val settings = AppSettingsDataStore(context)
        qsTile?.apply {
            state = Tile.STATE_UNAVAILABLE
            subtitle = "切り替え中…"
            updateTile()
        }
        scope.launch {
            runCatching {
                val prefs = settings.stateFlow.first()
                TripModeController.awaitPhone(context, AppLanguage.fromCode(prefs.appLanguageCode))
                TripModeController.toggle(context, settings)
            }
            render(settings)
        }
    }

    private suspend fun render(settings: AppSettingsDataStore) {
        val prefs = settings.stateFlow.first()
        withContext(Dispatchers.Main) {
            qsTile?.apply {
                state = if (prefs.tripModeEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                subtitle = when {
                    !prefs.tripModeEnabled -> "オフ"
                    prefs.tripSmartMode -> "おまかせ・${TripModePreset.fromCode(prefs.tripModePreset).labelJa}"
                    else -> TripModePreset.fromCode(prefs.tripModePreset).labelJa
                }
                updateTile()
            }
        }
    }

    companion object {
        /** Outlives the panel, so closing it does not stop a switch halfway. */
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun refresh(context: Context) {
            runCatching { requestListeningState(context, ComponentName(context, TripModeTileService::class.java)) }
        }

        fun requestAdd(context: Context, onResult: (Int) -> Unit) {
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(context, TripModeTileService::class.java),
                context.getString(R.string.trip_mode_tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile_trip_mode),
                context.mainExecutor,
                onResult
            )
        }
    }
}
