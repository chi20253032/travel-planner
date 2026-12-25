package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.platform.platformCurrentDateIso
import com.example.data.catalog.BingoCellItem
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.domain.MealGuard
import com.example.domain.TripLook
import com.example.service.AiPresetsCatalog
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.travelDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "travel_expressive_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)


class AppSettingsDataStore(private val context: Context) {

    /**
     * Writes run off the main thread. DataStore runs [transform] on the caller's dispatcher, so a write
     * started from the UI would otherwise hold up every later write until the main thread is free.
     */
    private suspend fun edit(transform: (MutablePreferences) -> Unit): Preferences =
        withContext(Dispatchers.Default) { context.travelDataStore.edit { transform(it) } }

    private val legacyPrefs = context.getSharedPreferences("family_travel_settings", Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    private val passportAdapter = moshi.adapter<List<ChildHealthPassport>>(
        Types.newParameterizedType(List::class.java, ChildHealthPassport::class.java)
    )
    private val capsuleAdapter = moshi.adapter<List<TimeCapsuleEntry>>(
        Types.newParameterizedType(List::class.java, TimeCapsuleEntry::class.java)
    )
    private val bingoAdapter = moshi.adapter<List<BingoCellItem>>(
        Types.newParameterizedType(List::class.java, BingoCellItem::class.java)
    )
    private val spotAdapter = moshi.adapter<List<RendezvousSpot>>(
        Types.newParameterizedType(List::class.java, RendezvousSpot::class.java)
    )
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val shioriEditionAdapter = moshi.adapter<List<SavedShioriEdition>>(
        Types.newParameterizedType(List::class.java, SavedShioriEdition::class.java)
    )
    private val backupPrefsAdapter = moshi.adapter(PreferencesCloudBackupPayload::class.java)

    object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val OLED_BLACK = booleanPreferencesKey("oled_black")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val DISABLE_IN_APP_BROWSER = booleanPreferencesKey("disable_in_app_browser")
        val USE_DEFAULT_EXTERNAL_BROWSER = booleanPreferencesKey("use_default_external_browser")
        val FLOWING_GRADIENTS = booleanPreferencesKey("flowing_gradients_enabled")
        val GRADIENT_FLOW_SPEED = floatPreferencesKey("gradient_flow_speed")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language_code")
        val SHIZUKU_AUTO_CHECK_UPDATES = booleanPreferencesKey("shizuku_auto_check_updates")
        val DYNAMIC_ISLAND_EXPANDED = booleanPreferencesKey("dynamic_island_expanded")
        val ACTIVE_FAMILY_GROUP_CODE = stringPreferencesKey("active_family_group_code")
        val ACTIVE_TRAVEL_ID = intPreferencesKey("active_travel_id")
        val SELECTED_ACCOUNT_ID = stringPreferencesKey("selected_account_id")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val MEAL_LOG_JSON = stringPreferencesKey("meal_log_json")
        val MEAL_STARTED_AT = androidx.datastore.preferences.core.longPreferencesKey("meal_started_at")
        val HYDRATION_ML = intPreferencesKey("hydration_ml")
        val HYDRATION_DATE = stringPreferencesKey("hydration_date")
        val TRIP_REMINDERS = booleanPreferencesKey("trip_reminders")
        val HYDRATION_TARGET_ML = intPreferencesKey("hydration_target_ml")
        val SAFETY_INTERVAL = intPreferencesKey("safety_interval")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_PERSONA = stringPreferencesKey("ai_persona")
        val AI_TEMP = floatPreferencesKey("ai_temp")
        val AI_KILL = booleanPreferencesKey("ai_kill")
        val DATA_REVISION = stringPreferencesKey("data_revision")
        val LAST_DATA_UPDATE_AT = androidx.datastore.preferences.core.longPreferencesKey("last_data_update_at")
        val LAST_DATA_UPDATE_BYTES = androidx.datastore.preferences.core.longPreferencesKey("last_data_update_bytes")
        val DATA_UPDATE_NOTICE = stringPreferencesKey("data_update_notice")
        val DATA_UPDATE_SDUI_JSON = stringPreferencesKey("data_update_sdui_json")
        val USE_DEFAULT_UPDATE_SCREEN = booleanPreferencesKey("use_default_update_screen")
        val CACHED_DATA_PACKS_JSON = stringPreferencesKey("cached_data_packs_json")
        val TRIP_MODE_ENABLED = booleanPreferencesKey("trip_mode_enabled")
        val TRIP_MODE_PRESET = stringPreferencesKey("trip_mode_preset")
        val TRIP_MODE_SNAPSHOT_JSON = stringPreferencesKey("trip_mode_snapshot_json")
        val TRIP_KEEP_SCREEN_ON = booleanPreferencesKey("trip_keep_screen_on")
        val EXP_LOW_POWER_GLASS = booleanPreferencesKey("exp_low_power_glass")
        val EXP_DEPARTURE_BUFFER_RADAR = booleanPreferencesKey("exp_departure_buffer_radar")
        val EXP_AUTO_REPAIR_ORDER = booleanPreferencesKey("exp_auto_repair_order")
        val TRIP_AUTO_MODE = booleanPreferencesKey("trip_auto_mode")
        val TRIP_AUTO_PRESET = stringPreferencesKey("trip_auto_preset")
        val TRIP_AUTO_ACTIVE_KEY = stringPreferencesKey("trip_auto_active_key")
        val TRIP_AUTO_SUPPRESSED_KEY = stringPreferencesKey("trip_auto_suppressed_key")
        val TRIP_APP_THEME = booleanPreferencesKey("trip_app_theme")
        val TRIP_SMART_MODE = booleanPreferencesKey("trip_smart_mode")
        val TRIP_COLOR = stringPreferencesKey("trip_color")
        val TRIP_TEXT_SIZE = stringPreferencesKey("trip_text_size")
        val TRIP_THEME = stringPreferencesKey("trip_theme")
        val TRIP_PHONE_APPLIED = stringPreferencesKey("trip_phone_applied")
        val SHIORI_TEMPLATE = intPreferencesKey("shiori_template")
        val SHIORI_COLOR = stringPreferencesKey("shiori_color")
        val SHIORI_TITLE = stringPreferencesKey("shiori_title")
        val SHIORI_STICKERS = stringPreferencesKey("shiori_stickers")
        val CUSTOM_BATH_TYPES_JSON = stringPreferencesKey("custom_bath_types_json")
        val FULL_CLOUD_AUTOSAVE = booleanPreferencesKey("full_cloud_autosave")
        val LAST_CLOUD_BACKUP_AT = androidx.datastore.preferences.core.longPreferencesKey("last_cloud_backup_at")
        val PASSPORTS_JSON = stringPreferencesKey("passports_json")
        val CAPSULES_JSON = stringPreferencesKey("capsules_json")
        val BINGO_JSON = stringPreferencesKey("bingo_json")
        val CUSTOM_SPOTS_JSON = stringPreferencesKey("custom_spots_json")
        val EXTENSIONS_JSON = stringPreferencesKey("extensions_json")
        val CUSTOM_STICKERS_JSON = stringPreferencesKey("custom_stickers_json")
        val SAVED_SHIORI_EDITIONS_JSON = stringPreferencesKey("saved_shiori_editions_json")
    }

    val stateFlow: Flow<AppPreferencesState> = context.travelDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_ID] ?: ExpressiveThemeId.SAKURA_INDIGO.name
            val themeId = runCatching { ExpressiveThemeId.valueOf(themeName) }.getOrDefault(ExpressiveThemeId.SAKURA_INDIGO)

            val passports = prefs[Keys.PASSPORTS_JSON]?.let {
                runCatching { passportAdapter.fromJson(it) }.getOrNull()
            } ?: emptyList()

            val capsules = prefs[Keys.CAPSULES_JSON]?.let {
                runCatching { capsuleAdapter.fromJson(it) }.getOrNull()
            } ?: emptyList()

            val bingo = prefs[Keys.BINGO_JSON]?.let {
                runCatching { bingoAdapter.fromJson(it) }.getOrNull()
            } ?: TravelCatalogs.cleanBingoItems

            val spots = prefs[Keys.CUSTOM_SPOTS_JSON]?.let {
                runCatching { spotAdapter.fromJson(it) }.getOrNull()
            } ?: emptyList()

            val extensions = prefs[Keys.EXTENSIONS_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it)?.toSet() }.getOrNull()
            } ?: AppPreferencesState().enabledExtensions

            val stickers = prefs[Keys.CUSTOM_STICKERS_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            } ?: AppPreferencesState().customStickers

            val bathTypes = prefs[Keys.CUSTOM_BATH_TYPES_JSON]?.let { json ->
                runCatching { stringListAdapter.fromJson(json) }.getOrNull()
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.distinct()
            }?.takeIf { it.isNotEmpty() } ?: listOf("内湯", "露天")

            val savedShioris = prefs[Keys.SAVED_SHIORI_EDITIONS_JSON]?.let { json ->
                runCatching { shioriEditionAdapter.fromJson(json) }.getOrNull()
            } ?: emptyList()

            AppPreferencesState(
                themeId = themeId,
                isDarkMode = prefs[Keys.DARK_MODE] ?: false,
                oledBlack = prefs[Keys.OLED_BLACK] ?: false,
                uiStyleCode = UiStyle.fromCode(prefs[Keys.UI_STYLE]).code,
                useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
                disableInAppBrowser = prefs[Keys.DISABLE_IN_APP_BROWSER] ?: true,
                useDefaultExternalBrowser = prefs[Keys.USE_DEFAULT_EXTERNAL_BROWSER] ?: true,
                flowingGradientsEnabled = prefs[Keys.FLOWING_GRADIENTS] ?: true,
                gradientFlowSpeed = prefs[Keys.GRADIENT_FLOW_SPEED] ?: 1.0f,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                appLanguageCode = prefs[Keys.APP_LANGUAGE] ?: "system",
                shizukuAutoCheckUpdates = prefs[Keys.SHIZUKU_AUTO_CHECK_UPDATES] ?: true,
                dynamicIslandExpanded = prefs[Keys.DYNAMIC_ISLAND_EXPANDED] ?: false,
                activeFamilyGroupCode = prefs[Keys.ACTIVE_FAMILY_GROUP_CODE]
                    ?: (legacyPrefs.getString("active_family_group_code", "") ?: ""),
                activeTravelId = prefs[Keys.ACTIVE_TRAVEL_ID] ?: legacyPrefs.getInt("selected_travel_id", -1),
                selectedAccountId = prefs[Keys.SELECTED_ACCOUNT_ID] ?: "main_user",
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                mealLogJson = prefs[Keys.MEAL_LOG_JSON] ?: "",
                mealStartedAtMs = prefs[Keys.MEAL_STARTED_AT] ?: 0L,
                hydrationMl = hydrationToday(prefs),
                hydrationDate = prefs[Keys.HYDRATION_DATE] ?: "",
                tripReminders = prefs[Keys.TRIP_REMINDERS] ?: true,
                hydrationTargetMl = prefs[Keys.HYDRATION_TARGET_ML] ?: 1500,
                activeSafetyIntervalMin = prefs[Keys.SAFETY_INTERVAL] ?: 0,
                aiModel = prefs[Keys.AI_MODEL]?.takeIf { it.isNotBlank() }?.let { AiPresetsCatalog.normalizeModelName(it) }
                    ?: AiPresetsCatalog.DEFAULT_MODEL,
                aiPersona = prefs[Keys.AI_PERSONA] ?: "優しい家族コンシェルジュ",
                aiTemperature = prefs[Keys.AI_TEMP] ?: 0.7f,
                aiKillSwitchActive = prefs[Keys.AI_KILL] ?: false,
                dataRevision = prefs[Keys.DATA_REVISION]?.takeIf { it.isNotBlank() } ?: "bundled",
                lastDataUpdateAt = prefs[Keys.LAST_DATA_UPDATE_AT] ?: 0L,
                lastDataUpdateBytes = prefs[Keys.LAST_DATA_UPDATE_BYTES] ?: 0L,
                dataUpdateNotice = prefs[Keys.DATA_UPDATE_NOTICE] ?: "",
                dataUpdateSduiJson = prefs[Keys.DATA_UPDATE_SDUI_JSON] ?: "",
                useDefaultUpdateScreen = prefs[Keys.USE_DEFAULT_UPDATE_SCREEN] ?: false,
                cachedDataPacksJson = prefs[Keys.CACHED_DATA_PACKS_JSON] ?: "",
                tripModeEnabled = prefs[Keys.TRIP_MODE_ENABLED] ?: false,
                tripModePreset = prefs[Keys.TRIP_MODE_PRESET]?.takeIf { it.isNotBlank() } ?: "OFF",
                tripModeSnapshotJson = prefs[Keys.TRIP_MODE_SNAPSHOT_JSON] ?: "",
                tripKeepScreenOn = prefs[Keys.TRIP_KEEP_SCREEN_ON] ?: false,
                expLowPowerGlass = prefs[Keys.EXP_LOW_POWER_GLASS] ?: false,
                expDepartureBufferRadar = prefs[Keys.EXP_DEPARTURE_BUFFER_RADAR] ?: true,
                expAutoRepairOrder = prefs[Keys.EXP_AUTO_REPAIR_ORDER] ?: false,
                tripAutoMode = prefs[Keys.TRIP_AUTO_MODE] ?: true,
                tripAutoPreset = prefs[Keys.TRIP_AUTO_PRESET] ?: "",
                tripAutoActiveKey = prefs[Keys.TRIP_AUTO_ACTIVE_KEY] ?: "",
                tripAutoSuppressedKey = prefs[Keys.TRIP_AUTO_SUPPRESSED_KEY] ?: "",
                tripAppTheme = prefs[Keys.TRIP_APP_THEME] ?: true,
                tripSmartMode = prefs[Keys.TRIP_SMART_MODE] ?: false,
                tripColorCode = prefs[Keys.TRIP_COLOR] ?: "SEA",
                tripTextSizeCode = prefs[Keys.TRIP_TEXT_SIZE] ?: "LARGE",
                tripThemeCode = prefs[Keys.TRIP_THEME] ?: "BY_PRESET",
                tripPhoneApplied = prefs[Keys.TRIP_PHONE_APPLIED] ?: "",
                shioriTemplateId = prefs[Keys.SHIORI_TEMPLATE] ?: legacyPrefs.getInt("shiori_template", 0),
                shioriThemeColor = prefs[Keys.SHIORI_COLOR] ?: (legacyPrefs.getString("shiori_theme_color", "#FFF8E1") ?: "#FFF8E1"),
                shioriCustomTitle = prefs[Keys.SHIORI_TITLE] ?: (legacyPrefs.getString("shiori_custom_title", "") ?: ""),
                shioriStickersCsv = prefs[Keys.SHIORI_STICKERS] ?: (legacyPrefs.getString("shiori_stickers", "travel_onsen 温泉,food_bento グルメ,travel_car 安全第一,sparkles 思い出") ?: "travel_onsen 温泉,food_bento グルメ,travel_car 安全第一,sparkles 思い出"),
                customBathTypes = bathTypes,
                fullCloudAutoSaveEnabled = prefs[Keys.FULL_CLOUD_AUTOSAVE] ?: true,
                lastCloudBackupAt = prefs[Keys.LAST_CLOUD_BACKUP_AT] ?: 0L,
                childPassports = passports,
                timeCapsules = capsules,
                bingoItems = bingo,
                customRendezvousSpots = spots,
                enabledExtensions = extensions,
                customStickers = stickers,
                savedShioriEditions = savedShioris
            )
        }

    suspend fun setTheme(themeId: ExpressiveThemeId) = edit {
        it[Keys.THEME_ID] = themeId.name
    }

    suspend fun setDarkMode(dark: Boolean) = edit {
        it[Keys.DARK_MODE] = dark
    }

    suspend fun setUiStyle(style: UiStyle) = edit { it[Keys.UI_STYLE] = style.code }

    suspend fun setUseDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }

    suspend fun setOledBlack(oled: Boolean) = edit {
        it[Keys.OLED_BLACK] = oled
    }

    suspend fun setFontScale(scale: Float) = edit {
        it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.35f)
    }

    suspend fun setDisableInAppBrowser(disabled: Boolean) = edit {
        it[Keys.DISABLE_IN_APP_BROWSER] = disabled
    }

    suspend fun setUseDefaultExternalBrowser(useExternal: Boolean) = edit {
        it[Keys.USE_DEFAULT_EXTERNAL_BROWSER] = useExternal
    }

    suspend fun setFlowingGradients(enabled: Boolean, speed: Float) = edit {
        it[Keys.FLOWING_GRADIENTS] = enabled
        it[Keys.GRADIENT_FLOW_SPEED] = speed.coerceIn(0.4f, 2.5f)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) = edit {
        it[Keys.HAPTICS_ENABLED] = enabled
    }

    suspend fun setAppLanguage(languageCode: String) = edit {
        it[Keys.APP_LANGUAGE] = languageCode.ifBlank { "system" }
    }

    suspend fun setShizukuAutoCheckUpdates(enabled: Boolean) = edit {
        it[Keys.SHIZUKU_AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setDynamicIslandExpanded(expanded: Boolean) = edit {
        it[Keys.DYNAMIC_ISLAND_EXPANDED] = expanded
    }

    suspend fun setActiveFamilyGroupCode(code: String) {
        legacyPrefs.edit().putString("active_family_group_code", code).apply()
        edit {
            it[Keys.ACTIVE_FAMILY_GROUP_CODE] = code
        }
    }

    suspend fun setActiveTravelId(id: Int) {
        legacyPrefs.edit().putInt("selected_travel_id", id).apply()
        edit { it[Keys.ACTIVE_TRAVEL_ID] = id }
    }

    suspend fun setSelectedAccountId(accountId: String) = edit {
        it[Keys.SELECTED_ACCOUNT_ID] = accountId.ifBlank { "main_user" }
    }

    suspend fun setOnboardingCompleted(done: Boolean) = edit {
        it[Keys.ONBOARDING_DONE] = done
    }

    suspend fun setMealStarted(atMs: Long) = edit {
        it[Keys.MEAL_STARTED_AT] = atMs
    }

    suspend fun pruneMealLog(nowMs: Long) = edit {
        val raw = it[Keys.MEAL_LOG_JSON] ?: ""
        val kept = MealGuard.prune(raw, nowMs)
        if (kept != raw) it[Keys.MEAL_LOG_JSON] = kept
        if ((it[Keys.HYDRATION_ML] ?: 0) > 0 && hydrationToday(it) == 0) it[Keys.HYDRATION_ML] = 0
    }

    /** Changes the log in one step, so quick taps never overwrite each other. */
    suspend fun updateMealLog(transform: (String) -> String) = edit {
        it[Keys.MEAL_LOG_JSON] = transform(it[Keys.MEAL_LOG_JSON] ?: "")
        it[Keys.MEAL_STARTED_AT] = 0L
    }

    private fun hydrationToday(prefs: Preferences): Int =
        if (prefs[Keys.HYDRATION_DATE] == platformCurrentDateIso()) prefs[Keys.HYDRATION_ML] ?: 0 else 0

    /** Adds in one step, so quick taps are all counted. Returns the amount before and after. */
    suspend fun addHydration(deltaMl: Int): Pair<Int, Int> {
        var before = 0
        var after = 0
        edit {
            before = hydrationToday(it)
            after = (before + deltaMl).coerceAtLeast(0)
            it[Keys.HYDRATION_ML] = after
            it[Keys.HYDRATION_DATE] = platformCurrentDateIso()
        }
        return before to after
    }

    suspend fun setTripReminders(enabled: Boolean) = edit { it[Keys.TRIP_REMINDERS] = enabled }

    suspend fun setHydration(ml: Int, targetMl: Int? = null) = edit {
        it[Keys.HYDRATION_ML] = ml.coerceAtLeast(0)
        it[Keys.HYDRATION_DATE] = platformCurrentDateIso()
        if (targetMl != null) it[Keys.HYDRATION_TARGET_ML] = targetMl.coerceAtLeast(500)
    }

    suspend fun setSafetyInterval(minutes: Int) = edit {
        it[Keys.SAFETY_INTERVAL] = minutes
    }

    suspend fun setAiConfig(model: String, persona: String, temp: Float, killSwitch: Boolean) = edit {
        it[Keys.AI_MODEL] = AiPresetsCatalog.normalizeModelName(model)
        it[Keys.AI_PERSONA] = persona
        it[Keys.AI_TEMP] = temp.coerceIn(0.0f, 1.5f)
        it[Keys.AI_KILL] = killSwitch
    }

    suspend fun setDataUpdateInfo(
        revision: String,
        updatedAtMs: Long,
        sizeBytes: Long,
        notice: String
    ) = edit {
        it[Keys.DATA_REVISION] = revision.ifBlank { "bundled" }
        it[Keys.LAST_DATA_UPDATE_AT] = updatedAtMs.coerceAtLeast(0L)
        it[Keys.LAST_DATA_UPDATE_BYTES] = sizeBytes.coerceAtLeast(0L)
        it[Keys.DATA_UPDATE_NOTICE] = notice
    }

    /** Returns once every change made before this call is on the disk. */
    suspend fun settle() = edit { }

    suspend fun setDataUpdateBundle(
        revision: String,
        updatedAtMs: Long,
        sizeBytes: Long,
        notice: String,
        sduiThemeJson: String,
        cachedPacksJson: String
    ) = edit {
        it[Keys.DATA_REVISION] = revision.ifBlank { "bundled" }
        it[Keys.LAST_DATA_UPDATE_AT] = updatedAtMs.coerceAtLeast(0L)
        it[Keys.LAST_DATA_UPDATE_BYTES] = sizeBytes.coerceAtLeast(0L)
        it[Keys.DATA_UPDATE_NOTICE] = notice
        it[Keys.DATA_UPDATE_SDUI_JSON] = sduiThemeJson
        it[Keys.CACHED_DATA_PACKS_JSON] = cachedPacksJson
    }

    suspend fun setUseDefaultUpdateScreen(useDefault: Boolean) = edit {
        it[Keys.USE_DEFAULT_UPDATE_SCREEN] = useDefault
    }

    suspend fun setTripModeState(
        enabled: Boolean,
        presetCode: String,
        snapshotJson: String? = null
    ) = edit {
        it[Keys.TRIP_MODE_ENABLED] = enabled
        it[Keys.TRIP_MODE_PRESET] = presetCode.ifBlank { "OFF" }
        if (snapshotJson != null) {
            it[Keys.TRIP_MODE_SNAPSHOT_JSON] = snapshotJson
        }
    }

    suspend fun setTripModeSnapshot(snapshotJson: String) = edit {
        it[Keys.TRIP_MODE_SNAPSHOT_JSON] = snapshotJson
    }

    suspend fun setTripAutoMode(enabled: Boolean) = edit {
        it[Keys.TRIP_AUTO_MODE] = enabled
    }

    suspend fun setTripAutoPreset(presetCode: String) = edit {
        it[Keys.TRIP_AUTO_PRESET] = presetCode
    }

    suspend fun setTripAutoKeys(activeKey: String, suppressedKey: String? = null) = edit {
        it[Keys.TRIP_AUTO_ACTIVE_KEY] = activeKey
        if (suppressedKey != null) it[Keys.TRIP_AUTO_SUPPRESSED_KEY] = suppressedKey
    }

    suspend fun setTripSmartMode(enabled: Boolean) = edit {
        it[Keys.TRIP_SMART_MODE] = enabled
    }

    suspend fun setTripLook(look: TripLook) = edit {
        it[Keys.TRIP_COLOR] = look.color.code
        it[Keys.TRIP_TEXT_SIZE] = look.textSize.code
        it[Keys.TRIP_THEME] = look.theme.code
    }

    suspend fun setTripPhoneApplied(signature: String) = edit {
        it[Keys.TRIP_PHONE_APPLIED] = signature
    }

    suspend fun setTripAppTheme(enabled: Boolean) = edit {
        it[Keys.TRIP_APP_THEME] = enabled
    }

    suspend fun setTripKeepScreenOn(enabled: Boolean) = edit {
        it[Keys.TRIP_KEEP_SCREEN_ON] = enabled
    }

    suspend fun setExpLowPowerGlass(enabled: Boolean) = edit {
        it[Keys.EXP_LOW_POWER_GLASS] = enabled
    }

    suspend fun setExpDepartureBufferRadar(enabled: Boolean) = edit {
        it[Keys.EXP_DEPARTURE_BUFFER_RADAR] = enabled
    }

    suspend fun setExpAutoRepairOrder(enabled: Boolean) = edit {
        it[Keys.EXP_AUTO_REPAIR_ORDER] = enabled
    }

    suspend fun setShioriConfig(templateId: Int, color: String, title: String, stickersCsv: String) {
        legacyPrefs.edit()
            .putInt("shiori_template", templateId)
            .putString("shiori_theme_color", color)
            .putString("shiori_custom_title", title)
            .putString("shiori_stickers", stickersCsv)
            .apply()
        edit {
            it[Keys.SHIORI_TEMPLATE] = templateId
            it[Keys.SHIORI_COLOR] = color
            it[Keys.SHIORI_TITLE] = title
            it[Keys.SHIORI_STICKERS] = stickersCsv
        }
    }

    suspend fun setCustomBathTypes(types: List<String>) {
        val cleaned = types.map { it.trim() }.filter { it.isNotEmpty() }.distinct().ifEmpty { listOf("内湯") }
        edit {
            it[Keys.CUSTOM_BATH_TYPES_JSON] = stringListAdapter.toJson(cleaned)
        }
    }

    suspend fun setFullCloudAutoSaveEnabled(enabled: Boolean) = edit {
        it[Keys.FULL_CLOUD_AUTOSAVE] = enabled
    }

    suspend fun setLastCloudBackupAt(epochMs: Long) = edit {
        it[Keys.LAST_CLOUD_BACKUP_AT] = epochMs
    }

    suspend fun saveChildPassports(list: List<ChildHealthPassport>) = edit {
        it[Keys.PASSPORTS_JSON] = passportAdapter.toJson(list)
    }

    suspend fun saveTimeCapsules(list: List<TimeCapsuleEntry>) = edit {
        it[Keys.CAPSULES_JSON] = capsuleAdapter.toJson(list)
    }

    suspend fun saveBingoItems(list: List<BingoCellItem>) = edit {
        it[Keys.BINGO_JSON] = bingoAdapter.toJson(list)
    }

    suspend fun saveCustomSpots(list: List<RendezvousSpot>) = edit {
        it[Keys.CUSTOM_SPOTS_JSON] = spotAdapter.toJson(list)
    }

    suspend fun saveEnabledExtensions(set: Set<String>) = edit {
        it[Keys.EXTENSIONS_JSON] = stringListAdapter.toJson(set.toList())
    }

    suspend fun saveCustomStickers(list: List<String>) = edit {
        it[Keys.CUSTOM_STICKERS_JSON] = stringListAdapter.toJson(list)
    }

    suspend fun saveShioriEditions(list: List<SavedShioriEdition>) = edit {
        val capped = list.sortedByDescending { item -> item.updatedAt }.take(24)
        it[Keys.SAVED_SHIORI_EDITIONS_JSON] = shioriEditionAdapter.toJson(capped)
    }

    fun exportPreferencesJson(prefs: AppPreferencesState): String {
        val payload = PreferencesCloudBackupPayload(
            themeId = prefs.themeId.name,
            isDarkMode = prefs.isDarkMode,
            oledBlack = prefs.oledBlack,
            uiStyleCode = prefs.uiStyleCode,
            useDynamicColor = prefs.useDynamicColor,
            fontScale = prefs.fontScale,
            disableInAppBrowser = prefs.disableInAppBrowser,
            useDefaultExternalBrowser = prefs.useDefaultExternalBrowser,
            flowingGradientsEnabled = prefs.flowingGradientsEnabled,
            gradientFlowSpeed = prefs.gradientFlowSpeed,
            hapticsEnabled = prefs.hapticsEnabled,
            appLanguageCode = prefs.appLanguageCode,
            shizukuAutoCheckUpdates = prefs.shizukuAutoCheckUpdates,
            activeFamilyGroupCode = prefs.activeFamilyGroupCode,
            activeTravelId = prefs.activeTravelId,
            selectedAccountId = prefs.selectedAccountId,
            hydrationMl = prefs.hydrationMl,
            hydrationTargetMl = prefs.hydrationTargetMl,
            activeSafetyIntervalMin = prefs.activeSafetyIntervalMin,
            aiModel = prefs.aiModel,
            aiPersona = prefs.aiPersona,
            aiTemperature = prefs.aiTemperature,
            aiKillSwitchActive = prefs.aiKillSwitchActive,
            dataRevision = prefs.dataRevision,
            lastDataUpdateAt = prefs.lastDataUpdateAt,
            lastDataUpdateBytes = prefs.lastDataUpdateBytes,
            dataUpdateNotice = prefs.dataUpdateNotice,
            shioriTemplateId = prefs.shioriTemplateId,
            shioriThemeColor = prefs.shioriThemeColor,
            shioriCustomTitle = prefs.shioriCustomTitle,
            shioriStickersCsv = prefs.shioriStickersCsv,
            customBathTypes = prefs.customBathTypes,
            fullCloudAutoSaveEnabled = prefs.fullCloudAutoSaveEnabled,
            childPassports = prefs.childPassports,
            timeCapsules = prefs.timeCapsules,
            bingoItems = prefs.bingoItems,
            customRendezvousSpots = prefs.customRendezvousSpots,
            enabledExtensions = prefs.enabledExtensions.toList(),
            customStickers = prefs.customStickers,
            savedShioriEditions = prefs.savedShioriEditions
        )
        return backupPrefsAdapter.toJson(payload)
    }

    suspend fun restorePreferencesFromJson(json: String) {
        val payload = runCatching { backupPrefsAdapter.fromJson(json) }.getOrNull() ?: return
        val bathTypes = payload.customBathTypes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { listOf("内湯", "露天") }
        edit { prefs ->
            prefs[Keys.THEME_ID] = payload.themeId
            prefs[Keys.DARK_MODE] = payload.isDarkMode
            prefs[Keys.OLED_BLACK] = payload.oledBlack
            prefs[Keys.UI_STYLE] = UiStyle.fromCode(payload.uiStyleCode).code
            prefs[Keys.DYNAMIC_COLOR] = payload.useDynamicColor
            prefs[Keys.FONT_SCALE] = payload.fontScale.coerceIn(0.85f, 1.35f)
            prefs[Keys.DISABLE_IN_APP_BROWSER] = payload.disableInAppBrowser
            prefs[Keys.USE_DEFAULT_EXTERNAL_BROWSER] = payload.useDefaultExternalBrowser
            prefs[Keys.FLOWING_GRADIENTS] = payload.flowingGradientsEnabled
            prefs[Keys.GRADIENT_FLOW_SPEED] = payload.gradientFlowSpeed.coerceIn(0.4f, 2.5f)
            prefs[Keys.HAPTICS_ENABLED] = payload.hapticsEnabled
            if (payload.appLanguageCode.isNotBlank()) {
                prefs[Keys.APP_LANGUAGE] = payload.appLanguageCode
            }
            prefs[Keys.SHIZUKU_AUTO_CHECK_UPDATES] = payload.shizukuAutoCheckUpdates
            if (payload.activeFamilyGroupCode.isNotBlank()) {
                prefs[Keys.ACTIVE_FAMILY_GROUP_CODE] = payload.activeFamilyGroupCode
            }
            prefs[Keys.SELECTED_ACCOUNT_ID] = payload.selectedAccountId.ifBlank { "main_user" }
            prefs[Keys.HYDRATION_TARGET_ML] = payload.hydrationTargetMl.coerceAtLeast(500)
            prefs[Keys.SAFETY_INTERVAL] = payload.activeSafetyIntervalMin
            prefs[Keys.AI_MODEL] = AiPresetsCatalog.normalizeModelName(payload.aiModel)
            prefs[Keys.AI_PERSONA] = payload.aiPersona
            prefs[Keys.AI_TEMP] = payload.aiTemperature.coerceIn(0.0f, 1.5f)
            prefs[Keys.AI_KILL] = payload.aiKillSwitchActive
            if (payload.dataRevision.isNotBlank()) {
                prefs[Keys.DATA_REVISION] = payload.dataRevision
            }
            prefs[Keys.LAST_DATA_UPDATE_AT] = payload.lastDataUpdateAt.coerceAtLeast(0L)
            prefs[Keys.LAST_DATA_UPDATE_BYTES] = payload.lastDataUpdateBytes.coerceAtLeast(0L)
            prefs[Keys.DATA_UPDATE_NOTICE] = payload.dataUpdateNotice
            prefs[Keys.SHIORI_TEMPLATE] = payload.shioriTemplateId
            prefs[Keys.SHIORI_COLOR] = payload.shioriThemeColor
            prefs[Keys.SHIORI_TITLE] = payload.shioriCustomTitle
            prefs[Keys.SHIORI_STICKERS] = payload.shioriStickersCsv
            prefs[Keys.CUSTOM_BATH_TYPES_JSON] = stringListAdapter.toJson(bathTypes)
            prefs[Keys.FULL_CLOUD_AUTOSAVE] = payload.fullCloudAutoSaveEnabled
            prefs[Keys.PASSPORTS_JSON] = passportAdapter.toJson(payload.childPassports)
            prefs[Keys.CAPSULES_JSON] = capsuleAdapter.toJson(payload.timeCapsules)
            if (payload.bingoItems.isNotEmpty()) {
                prefs[Keys.BINGO_JSON] = bingoAdapter.toJson(payload.bingoItems)
            }
            prefs[Keys.CUSTOM_SPOTS_JSON] = spotAdapter.toJson(payload.customRendezvousSpots)
            if (payload.enabledExtensions.isNotEmpty()) {
                prefs[Keys.EXTENSIONS_JSON] = stringListAdapter.toJson(payload.enabledExtensions)
            }
            if (payload.customStickers.isNotEmpty()) {
                prefs[Keys.CUSTOM_STICKERS_JSON] = stringListAdapter.toJson(payload.customStickers)
            }
            if (payload.savedShioriEditions.isNotEmpty()) {
                prefs[Keys.SAVED_SHIORI_EDITIONS_JSON] = shioriEditionAdapter.toJson(payload.savedShioriEditions.take(24))
            }
        }
    }
}
