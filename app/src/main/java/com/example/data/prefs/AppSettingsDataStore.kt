package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.catalog.BingoCellItem
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.travelDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "travel_expressive_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

enum class ExpressiveThemeId(val displayName: String, val tagline: String) {
    SAKURA_INDIGO("サクラ・インディゴ", "春風と夜空の澄んだグラデーション"),
    TAISHO_ROMAN("大正ロマン・茜", "和のぬくもりと琥珀の湯けむり"),
    CYBER_NEON("オーロラ・サイバー", "鮮烈なシアンとネオンバイオレット"),
    FOREST_PICNIC("フォレスト・ピクニック", "新緑と陽光が弾むアウトドア"),
    COSMIC_SPACE("コズミック・ナイト", "深海と星空の静謐なガラス"),
    SUNSET_RESORT("サンセット・リゾート", "夕凪とコーラルが溶ける海辺の光"),
    KYOTO_MATCHA("京都・抹茶モダン", "深緑の茶庭と金箔の上質な静けさ")
}

data class SavedShioriEdition(
    val id: String,
    val planId: Int,
    val title: String,
    val mode: String, // "TEMPLATE" or "AI_CODED"
    val stylePrompt: String = "",
    val htmlContent: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class AppPreferencesState(
    val themeId: ExpressiveThemeId = ExpressiveThemeId.SAKURA_INDIGO,
    val isDarkMode: Boolean = false,
    val oledBlack: Boolean = false,
    val fontScale: Float = 1.0f,
    val disableInAppBrowser: Boolean = true,
    val useDefaultExternalBrowser: Boolean = true,
    val flowingGradientsEnabled: Boolean = true,
    val gradientFlowSpeed: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val appLanguageCode: String = "system",
    val shizukuAutoCheckUpdates: Boolean = true,
    val dynamicIslandExpanded: Boolean = false,
    val activeFamilyGroupCode: String = "",
    val activeTravelId: Int = -1,
    val selectedAccountId: String = "main_user",
    val onboardingCompleted: Boolean = false,
    val hydrationMl: Int = 0,
    val hydrationTargetMl: Int = 1500,
    val activeSafetyIntervalMin: Int = 0,
    val aiModel: String = "gemini-4-hydrogen",
    val aiPersona: String = "優しい家族コンシェルジュ",
    val aiTemperature: Float = 0.7f,
    val aiKillSwitchActive: Boolean = false,
    val shioriTemplateId: Int = 0,
    val shioriThemeColor: String = "#FFF8E1",
    val shioriCustomTitle: String = "",
    val shioriStickersCsv: String = "travel_onsen 温泉,food_bento グルメ,travel_car 安全第一,sparkles 思い出",
    val customBathTypes: List<String> = listOf("内湯", "露天"),
    val fullCloudAutoSaveEnabled: Boolean = true,
    val lastCloudBackupAt: Long = 0L,
    val childPassports: List<ChildHealthPassport> = emptyList(),
    val timeCapsules: List<TimeCapsuleEntry> = emptyList(),
    val bingoItems: List<BingoCellItem> = TravelCatalogs.cleanBingoItems,
    val customRendezvousSpots: List<RendezvousSpot> = emptyList(),
    val enabledExtensions: Set<String> = setOf(
        "ext_currency",
        "ext_packing_auto",
        "ext_weather_cache",
        "ext_calendar_sync",
        "ext_yodogawa_offline"
    ),
    val customStickers: List<String> = listOf(
        "packing",
        "travel_onsen",
        "food_icecream",
        "travel_car",
        "travel_shrine",
        "fireworks",
        "camera",
        "travel_train",
        "avatar_bear",
        "rainbow"
    ),
    val savedShioriEditions: List<SavedShioriEdition> = emptyList()
)

data class PreferencesCloudBackupPayload(
    val themeId: String = ExpressiveThemeId.SAKURA_INDIGO.name,
    val isDarkMode: Boolean = false,
    val oledBlack: Boolean = false,
    val fontScale: Float = 1.0f,
    val disableInAppBrowser: Boolean = true,
    val useDefaultExternalBrowser: Boolean = true,
    val flowingGradientsEnabled: Boolean = true,
    val gradientFlowSpeed: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val appLanguageCode: String = "system",
    val shizukuAutoCheckUpdates: Boolean = true,
    val activeFamilyGroupCode: String = "",
    val activeTravelId: Int = -1,
    val selectedAccountId: String = "main_user",
    val hydrationMl: Int = 0,
    val hydrationTargetMl: Int = 1500,
    val activeSafetyIntervalMin: Int = 0,
    val aiModel: String = "gemini-4-hydrogen",
    val aiPersona: String = "優しい家族コンシェルジュ",
    val aiTemperature: Float = 0.7f,
    val aiKillSwitchActive: Boolean = false,
    val shioriTemplateId: Int = 0,
    val shioriThemeColor: String = "#FFF8E1",
    val shioriCustomTitle: String = "",
    val shioriStickersCsv: String = "travel_onsen 温泉,food_bento グルメ,travel_car 安全第一,sparkles 思い出",
    val customBathTypes: List<String> = listOf("内湯", "露天"),
    val fullCloudAutoSaveEnabled: Boolean = true,
    val childPassports: List<ChildHealthPassport> = emptyList(),
    val timeCapsules: List<TimeCapsuleEntry> = emptyList(),
    val bingoItems: List<BingoCellItem> = TravelCatalogs.cleanBingoItems,
    val customRendezvousSpots: List<RendezvousSpot> = emptyList(),
    val enabledExtensions: List<String> = emptyList(),
    val customStickers: List<String> = emptyList(),
    val savedShioriEditions: List<SavedShioriEdition> = emptyList()
)

class AppSettingsDataStore(private val context: Context) {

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
        val HYDRATION_ML = intPreferencesKey("hydration_ml")
        val HYDRATION_TARGET_ML = intPreferencesKey("hydration_target_ml")
        val SAFETY_INTERVAL = intPreferencesKey("safety_interval")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_PERSONA = stringPreferencesKey("ai_persona")
        val AI_TEMP = floatPreferencesKey("ai_temp")
        val AI_KILL = booleanPreferencesKey("ai_kill")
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
                hydrationMl = prefs[Keys.HYDRATION_ML] ?: 0,
                hydrationTargetMl = prefs[Keys.HYDRATION_TARGET_ML] ?: 1500,
                activeSafetyIntervalMin = prefs[Keys.SAFETY_INTERVAL] ?: 0,
                aiModel = "gemini-4-hydrogen",
                aiPersona = prefs[Keys.AI_PERSONA] ?: "優しい家族コンシェルジュ",
                aiTemperature = prefs[Keys.AI_TEMP] ?: 0.7f,
                aiKillSwitchActive = prefs[Keys.AI_KILL] ?: false,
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

    suspend fun setTheme(themeId: ExpressiveThemeId) = context.travelDataStore.edit {
        it[Keys.THEME_ID] = themeId.name
    }

    suspend fun setDarkMode(dark: Boolean) = context.travelDataStore.edit {
        it[Keys.DARK_MODE] = dark
    }

    suspend fun setOledBlack(oled: Boolean) = context.travelDataStore.edit {
        it[Keys.OLED_BLACK] = oled
    }

    suspend fun setFontScale(scale: Float) = context.travelDataStore.edit {
        it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.35f)
    }

    suspend fun setDisableInAppBrowser(disabled: Boolean) = context.travelDataStore.edit {
        it[Keys.DISABLE_IN_APP_BROWSER] = disabled
    }

    suspend fun setUseDefaultExternalBrowser(useExternal: Boolean) = context.travelDataStore.edit {
        it[Keys.USE_DEFAULT_EXTERNAL_BROWSER] = useExternal
    }

    suspend fun setFlowingGradients(enabled: Boolean, speed: Float) = context.travelDataStore.edit {
        it[Keys.FLOWING_GRADIENTS] = enabled
        it[Keys.GRADIENT_FLOW_SPEED] = speed.coerceIn(0.4f, 2.5f)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) = context.travelDataStore.edit {
        it[Keys.HAPTICS_ENABLED] = enabled
    }

    suspend fun setAppLanguage(languageCode: String) = context.travelDataStore.edit {
        it[Keys.APP_LANGUAGE] = languageCode.ifBlank { "system" }
    }

    suspend fun setShizukuAutoCheckUpdates(enabled: Boolean) = context.travelDataStore.edit {
        it[Keys.SHIZUKU_AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setDynamicIslandExpanded(expanded: Boolean) = context.travelDataStore.edit {
        it[Keys.DYNAMIC_ISLAND_EXPANDED] = expanded
    }

    suspend fun setActiveFamilyGroupCode(code: String) {
        legacyPrefs.edit().putString("active_family_group_code", code).apply()
        context.travelDataStore.edit {
            it[Keys.ACTIVE_FAMILY_GROUP_CODE] = code
        }
    }

    suspend fun setActiveTravelId(id: Int) {
        legacyPrefs.edit().putInt("selected_travel_id", id).apply()
        context.travelDataStore.edit { it[Keys.ACTIVE_TRAVEL_ID] = id }
    }

    suspend fun setSelectedAccountId(accountId: String) = context.travelDataStore.edit {
        it[Keys.SELECTED_ACCOUNT_ID] = accountId.ifBlank { "main_user" }
    }

    suspend fun setOnboardingCompleted(done: Boolean) = context.travelDataStore.edit {
        it[Keys.ONBOARDING_DONE] = done
    }

    suspend fun setHydration(ml: Int, targetMl: Int? = null) = context.travelDataStore.edit {
        it[Keys.HYDRATION_ML] = ml.coerceAtLeast(0)
        if (targetMl != null) it[Keys.HYDRATION_TARGET_ML] = targetMl.coerceAtLeast(500)
    }

    suspend fun setSafetyInterval(minutes: Int) = context.travelDataStore.edit {
        it[Keys.SAFETY_INTERVAL] = minutes
    }

    suspend fun setAiConfig(model: String, persona: String, temp: Float, killSwitch: Boolean) = context.travelDataStore.edit {
        it[Keys.AI_MODEL] = model
        it[Keys.AI_PERSONA] = persona
        it[Keys.AI_TEMP] = temp.coerceIn(0.0f, 1.5f)
        it[Keys.AI_KILL] = killSwitch
    }

    suspend fun setShioriConfig(templateId: Int, color: String, title: String, stickersCsv: String) {
        legacyPrefs.edit()
            .putInt("shiori_template", templateId)
            .putString("shiori_theme_color", color)
            .putString("shiori_custom_title", title)
            .putString("shiori_stickers", stickersCsv)
            .apply()
        context.travelDataStore.edit {
            it[Keys.SHIORI_TEMPLATE] = templateId
            it[Keys.SHIORI_COLOR] = color
            it[Keys.SHIORI_TITLE] = title
            it[Keys.SHIORI_STICKERS] = stickersCsv
        }
    }

    suspend fun setCustomBathTypes(types: List<String>) {
        val cleaned = types.map { it.trim() }.filter { it.isNotEmpty() }.distinct().ifEmpty { listOf("内湯") }
        context.travelDataStore.edit {
            it[Keys.CUSTOM_BATH_TYPES_JSON] = stringListAdapter.toJson(cleaned)
        }
    }

    suspend fun setFullCloudAutoSaveEnabled(enabled: Boolean) = context.travelDataStore.edit {
        it[Keys.FULL_CLOUD_AUTOSAVE] = enabled
    }

    suspend fun setLastCloudBackupAt(epochMs: Long) = context.travelDataStore.edit {
        it[Keys.LAST_CLOUD_BACKUP_AT] = epochMs
    }

    suspend fun saveChildPassports(list: List<ChildHealthPassport>) = context.travelDataStore.edit {
        it[Keys.PASSPORTS_JSON] = passportAdapter.toJson(list)
    }

    suspend fun saveTimeCapsules(list: List<TimeCapsuleEntry>) = context.travelDataStore.edit {
        it[Keys.CAPSULES_JSON] = capsuleAdapter.toJson(list)
    }

    suspend fun saveBingoItems(list: List<BingoCellItem>) = context.travelDataStore.edit {
        it[Keys.BINGO_JSON] = bingoAdapter.toJson(list)
    }

    suspend fun saveCustomSpots(list: List<RendezvousSpot>) = context.travelDataStore.edit {
        it[Keys.CUSTOM_SPOTS_JSON] = spotAdapter.toJson(list)
    }

    suspend fun saveEnabledExtensions(set: Set<String>) = context.travelDataStore.edit {
        it[Keys.EXTENSIONS_JSON] = stringListAdapter.toJson(set.toList())
    }

    suspend fun saveCustomStickers(list: List<String>) = context.travelDataStore.edit {
        it[Keys.CUSTOM_STICKERS_JSON] = stringListAdapter.toJson(list)
    }

    suspend fun saveShioriEditions(list: List<SavedShioriEdition>) = context.travelDataStore.edit {
        val capped = list.sortedByDescending { item -> item.updatedAt }.take(24)
        it[Keys.SAVED_SHIORI_EDITIONS_JSON] = shioriEditionAdapter.toJson(capped)
    }

    fun exportPreferencesJson(prefs: AppPreferencesState): String {
        val payload = PreferencesCloudBackupPayload(
            themeId = prefs.themeId.name,
            isDarkMode = prefs.isDarkMode,
            oledBlack = prefs.oledBlack,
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
        context.travelDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = payload.themeId
            prefs[Keys.DARK_MODE] = payload.isDarkMode
            prefs[Keys.OLED_BLACK] = payload.oledBlack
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
            prefs[Keys.HYDRATION_ML] = payload.hydrationMl.coerceAtLeast(0)
            prefs[Keys.HYDRATION_TARGET_ML] = payload.hydrationTargetMl.coerceAtLeast(500)
            prefs[Keys.SAFETY_INTERVAL] = payload.activeSafetyIntervalMin
            prefs[Keys.AI_MODEL] = "gemini-4-hydrogen"
            prefs[Keys.AI_PERSONA] = payload.aiPersona
            prefs[Keys.AI_TEMP] = payload.aiTemperature.coerceIn(0.0f, 1.5f)
            prefs[Keys.AI_KILL] = payload.aiKillSwitchActive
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
