package com.example.data.prefs

import com.example.core.platform.platformCurrentTimeMillis
import com.example.data.catalog.BingoCellItem
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.catalog.TravelCatalogs
import com.example.service.AiPresetsCatalog
import kotlinx.serialization.Serializable

@Serializable
enum class ExpressiveThemeId(val displayName: String, val tagline: String) {
    SAKURA_INDIGO("サクラ・インディゴ", "春風と夜空の澄んだグラデーション"),
    TAISHO_ROMAN("大正ロマン・茜", "和のぬくもりと琥珀の湯けむり"),
    CYBER_NEON("オーロラ・サイバー", "鮮烈なシアンとネオンバイオレット"),
    FOREST_PICNIC("フォレスト・ピクニック", "新緑と陽光が弾むアウトドア"),
    COSMIC_SPACE("コズミック・ナイト", "深海と星空の静謐なガラス"),
    SUNSET_RESORT("サンセット・リゾート", "夕凪とコーラルが溶ける海辺の光"),
    KYOTO_MATCHA("京都・抹茶モダン", "深緑の茶庭と金箔の上質な静けさ")
}

@Serializable
data class SavedShioriEdition(
    val id: String,
    val planId: Int,
    val title: String,
    val mode: String, // "TEMPLATE" or "AI_CODED"
    val stylePrompt: String = "",
    val htmlContent: String,
    val createdAt: Long = platformCurrentTimeMillis(),
    val updatedAt: Long = platformCurrentTimeMillis()
)

@Serializable
data class AppPreferencesState(
    val themeId: ExpressiveThemeId = ExpressiveThemeId.SAKURA_INDIGO,
    val isDarkMode: Boolean = false,
    val oledBlack: Boolean = false,
    val uiStyleCode: String = "M3E+ORIGINAL",
    val useDynamicColor: Boolean = false,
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
    val aiModel: String = AiPresetsCatalog.DEFAULT_MODEL,
    val aiPersona: String = "優しい家族コンシェルジュ",
    val aiTemperature: Float = 0.7f,
    val aiKillSwitchActive: Boolean = false,
    val dataRevision: String = "bundled",
    val lastDataUpdateAt: Long = 0L,
    val lastDataUpdateBytes: Long = 0L,
    val dataUpdateNotice: String = "",
    val dataUpdateSduiJson: String = "",
    val useDefaultUpdateScreen: Boolean = false,
    val cachedDataPacksJson: String = "",
    val tripModeEnabled: Boolean = false,
    val tripModePreset: String = "OFF",
    val tripModeSnapshotJson: String = "",
    val tripKeepScreenOn: Boolean = false,
    val expLowPowerGlass: Boolean = false,
    /** [WindowWeather] by name. */
    val windowWeatherCode: String = WindowWeather.AUTO.name,
    val expDepartureBufferRadar: Boolean = true,
    val tripAutoMode: Boolean = true,
    val tripAutoPreset: String = "",
    val tripAutoActiveKey: String = "",
    val tripAutoSuppressedKey: String = "",
    val tripAppTheme: Boolean = true,
    val tripSmartMode: Boolean = false,
    val tripColorCode: String = "SEA",
    val tripTextSizeCode: String = "LARGE",
    val tripThemeCode: String = "BY_PRESET",
    /** What the phone was last set to ([com.example.domain.TripLook.signature]); blank when nothing. */
    val tripPhoneApplied: String = "",
    val mealLogJson: String = "",
    /** When the current meal began; 0 when not eating. */
    val mealStartedAtMs: Long = 0L,
    /** The date [hydrationMl] belongs to; it starts over every day. */
    val hydrationDate: String = "",
    val tripReminders: Boolean = true,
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

@Serializable
data class PreferencesCloudBackupPayload(
    val themeId: String = ExpressiveThemeId.SAKURA_INDIGO.name,
    val isDarkMode: Boolean = false,
    val oledBlack: Boolean = false,
    val uiStyleCode: String = "M3E+ORIGINAL",
    val useDynamicColor: Boolean = false,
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
    val aiModel: String = AiPresetsCatalog.DEFAULT_MODEL,
    val aiPersona: String = "優しい家族コンシェルジュ",
    val aiTemperature: Float = 0.7f,
    val aiKillSwitchActive: Boolean = false,
    val dataRevision: String = "bundled",
    val lastDataUpdateAt: Long = 0L,
    val lastDataUpdateBytes: Long = 0L,
    val dataUpdateNotice: String = "",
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
