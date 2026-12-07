package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class CustomGlyphId(val key: String, val label: String) {
    // Avatars
    AVATAR_FOX("avatar_fox", "キツネ"),
    AVATAR_BEAR("avatar_bear", "クマ"),
    AVATAR_RABBIT("avatar_rabbit", "ウサギ"),
    AVATAR_PANDA("avatar_panda", "パンダ"),
    AVATAR_LION("avatar_lion", "ライオン"),
    AVATAR_PENGUIN("avatar_penguin", "ペンギン"),
    AVATAR_CAT("avatar_cat", "ネコ"),
    AVATAR_OWL("avatar_owl", "フクロウ"),
    AVATAR_CHICK("avatar_chick", "ひよこ"),
    AVATAR_MEMBER("avatar_member", "メンバー"),
    AVATAR_FAMILY("avatar_family", "家族"),

    // Weather & Sky
    WEATHER_SUN("weather_sun", "快晴"),
    WEATHER_PARTLY_CLOUDY("weather_partly_cloudy", "晴れ・くもり"),
    WEATHER_CLOUD("weather_cloud", "くもり"),
    WEATHER_FOG("weather_fog", "霧"),
    WEATHER_RAIN("weather_rain", "雨"),
    WEATHER_SNOW("weather_snow", "雪"),
    WEATHER_THUNDER("weather_thunder", "雷雨"),

    // Moon phases
    MOON_NEW("moon_new", "新月"),
    MOON_CRESCENT("moon_crescent", "三日月"),
    MOON_HALF("moon_half", "半月"),
    MOON_GIBBOUS("moon_gibbous", "十三夜"),
    MOON_FULL("moon_full", "満月"),

    // Travel & Transport
    TRAVEL_PLANE("travel_plane", "飛行機"),
    TRAVEL_SHINKANSEN("travel_shinkansen", "新幹線"),
    TRAVEL_TRAIN("travel_train", "電車"),
    TRAVEL_CAR("travel_car", "クルマ"),
    TRAVEL_TAXI("travel_taxi", "タクシー"),
    TRAVEL_HOTEL("travel_hotel", "宿・ホテル"),
    TRAVEL_TORII("travel_torii", "神社・名所"),
    TRAVEL_ONSEN("travel_onsen", "温泉"),
    TRAVEL_FIREWORKS("travel_fireworks", "花火"),
    TRAVEL_PARK("travel_park", "遊園地"),
    TRAVEL_MOUNT("travel_mount", "山・絶景"),

    // Food & Shopping
    FOOD_BENTO("food_bento", "食事・駅弁"),
    FOOD_SWEET("food_sweet", "スイーツ"),
    GIFT("gift", "お土産"),
    BACKPACK("backpack", "持ち物"),
    BABY("baby", "キッズ・ベビー"),

    // Safety & Care
    SHIELD("shield", "安全・防衛"),
    THERMOMETER("thermometer", "発熱・体調"),
    HOSPITAL("hospital", "病院・救急"),
    MEDICAL("medical", "応急手当"),
    WATER("water", "水分補給"),
    SIREN("siren", "緊急警報"),
    WHISTLE("whistle", "ホイッスル音"),
    FLASHLIGHT("flashlight", "ライト"),
    CHECK_GREEN("check_green", "完了・安全"),
    WARN_AMBER("warn_amber", "注意"),
    ALERT_RED("alert_red", "警戒・停止"),

    // Wallet & Memories & Time
    WALLET("wallet", "財布・会計"),
    COIN("coin", "コイン・費用"),
    CURRENCY("currency", "為替換算"),
    CAMERA("camera", "写真"),
    STAMP("stamp", "スタンプ"),
    CAPSULE("capsule", "タイムカプセル"),
    BINGO("bingo", "ビンゴ"),

    // Navigation & Tools & Games
    HOME("home", "ホーム"),
    CALENDAR("calendar", "行程・カレンダー"),
    MAP("map", "地図"),
    PIN("pin", "スポット"),
    GLOBE("globe", "Web共有"),
    CHAT("chat", "チャット"),
    STICKY("sticky", "付箋メモ"),
    SPARKLES("sparkles", "AI旅ナビ"),
    TELESCOPE("telescope", "星空・天体"),
    HEADPHONES("headphones", "音声ガイド"),
    VR_GOGGLES("vr_goggles", "VRビュー"),
    GAMEPAD("gamepad", "ミニゲーム"),
    SWORD("sword", "バトル"),
    BRAIN("brain", "クイズ"),
    PUZZLE("puzzle", "パズル"),
    DICE("dice", "サイコロ"),
    TROPHY("trophy", "達成"),
    PALETTE("palette", "テーマ・装飾"),
    SETTINGS("settings", "設定"),
    LOCK("lock", "ロック"),
    SYNC("sync", "同期"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    DEVICE("device", "端末"),
    BOLT("bolt", "充電・電源"),
    STAR("star", "お気に入り"),
    SEARCH("search", "探索"),
    PRINTER("printer", "印刷・製本"),
    BOOK_OPEN("book_open", "しおり冊子"),
    CODE_SPARK("code_spark", "AIコード生成"),
    COMPASS_ROSE("compass_rose", "旅コンパス"),
    CHECK_SHIELD("check_shield", "公開品質")
}

object CustomGlyphs {

    val avatarKeys = listOf(
        CustomGlyphId.AVATAR_FOX.key,
        CustomGlyphId.AVATAR_BEAR.key,
        CustomGlyphId.AVATAR_RABBIT.key,
        CustomGlyphId.AVATAR_PANDA.key,
        CustomGlyphId.AVATAR_LION.key,
        CustomGlyphId.AVATAR_PENGUIN.key,
        CustomGlyphId.AVATAR_CAT.key,
        CustomGlyphId.AVATAR_OWL.key
    )

    val stickerKeys = listOf(
        CustomGlyphId.BACKPACK.key,
        CustomGlyphId.TRAVEL_ONSEN.key,
        CustomGlyphId.FOOD_SWEET.key,
        CustomGlyphId.TRAVEL_CAR.key,
        CustomGlyphId.TRAVEL_TORII.key,
        CustomGlyphId.TRAVEL_FIREWORKS.key,
        CustomGlyphId.CAMERA.key,
        CustomGlyphId.TRAVEL_SHINKANSEN.key,
        CustomGlyphId.AVATAR_BEAR.key,
        CustomGlyphId.SPARKLES.key
    )

    val stampIconKeys = listOf(
        CustomGlyphId.TRAVEL_ONSEN.key,
        CustomGlyphId.TRAVEL_TORII.key,
        CustomGlyphId.TRAVEL_FIREWORKS.key,
        CustomGlyphId.TRAVEL_PARK.key,
        CustomGlyphId.TRAVEL_MOUNT.key,
        CustomGlyphId.FOOD_BENTO.key,
        CustomGlyphId.TRAVEL_SHINKANSEN.key,
        CustomGlyphId.STAMP.key
    )

    private val legacyMap: Map<String, CustomGlyphId> = mapOf(
        "🦊" to CustomGlyphId.AVATAR_FOX,
        "🐻" to CustomGlyphId.AVATAR_BEAR,
        "🐰" to CustomGlyphId.AVATAR_RABBIT,
        "🐼" to CustomGlyphId.AVATAR_PANDA,
        "🦁" to CustomGlyphId.AVATAR_LION,
        "🐧" to CustomGlyphId.AVATAR_PENGUIN,
        "🐱" to CustomGlyphId.AVATAR_CAT,
        "🦉" to CustomGlyphId.AVATAR_OWL,
        "🐣" to CustomGlyphId.AVATAR_CHICK,
        "🧸" to CustomGlyphId.AVATAR_BEAR,
        "👤" to CustomGlyphId.AVATAR_MEMBER,
        "👨" to CustomGlyphId.AVATAR_MEMBER,
        "👩" to CustomGlyphId.AVATAR_MEMBER,
        "🧒" to CustomGlyphId.AVATAR_CHICK,
        "👶" to CustomGlyphId.BABY,
        "👨‍👩‍👧‍👦" to CustomGlyphId.AVATAR_FAMILY,

        "☀️" to CustomGlyphId.WEATHER_SUN,
        "⛅" to CustomGlyphId.WEATHER_PARTLY_CLOUDY,
        "🌤️" to CustomGlyphId.WEATHER_PARTLY_CLOUDY,
        "🌤" to CustomGlyphId.WEATHER_PARTLY_CLOUDY,
        "☁️" to CustomGlyphId.WEATHER_CLOUD,
        "🌫️" to CustomGlyphId.WEATHER_FOG,
        "🌧️" to CustomGlyphId.WEATHER_RAIN,
        "🌦️" to CustomGlyphId.WEATHER_RAIN,
        "☔" to CustomGlyphId.WEATHER_RAIN,
        "❄️" to CustomGlyphId.WEATHER_SNOW,
        "⛈️" to CustomGlyphId.WEATHER_THUNDER,

        "🌑" to CustomGlyphId.MOON_NEW,
        "🌒" to CustomGlyphId.MOON_CRESCENT,
        "🌓" to CustomGlyphId.MOON_HALF,
        "🌔" to CustomGlyphId.MOON_GIBBOUS,
        "🌕" to CustomGlyphId.MOON_FULL,
        "🌖" to CustomGlyphId.MOON_GIBBOUS,
        "🌗" to CustomGlyphId.MOON_HALF,
        "🌘" to CustomGlyphId.MOON_CRESCENT,
        "🌙" to CustomGlyphId.MOON_CRESCENT,

        "✈️" to CustomGlyphId.TRAVEL_PLANE,
        "🚅" to CustomGlyphId.TRAVEL_SHINKANSEN,
        "🚄" to CustomGlyphId.TRAVEL_SHINKANSEN,
        "🚆" to CustomGlyphId.TRAVEL_TRAIN,
        "🚉" to CustomGlyphId.TRAVEL_TRAIN,
        "🚇" to CustomGlyphId.TRAVEL_TRAIN,
        "🚗" to CustomGlyphId.TRAVEL_CAR,
        "🚕" to CustomGlyphId.TRAVEL_TAXI,
        "🏨" to CustomGlyphId.TRAVEL_HOTEL,
        "⛩️" to CustomGlyphId.TRAVEL_TORII,
        "♨️" to CustomGlyphId.TRAVEL_ONSEN,
        "🎆" to CustomGlyphId.TRAVEL_FIREWORKS,
        "🎡" to CustomGlyphId.TRAVEL_PARK,
        "🎢" to CustomGlyphId.TRAVEL_PARK,
        "🗻" to CustomGlyphId.TRAVEL_MOUNT,

        "🍱" to CustomGlyphId.FOOD_BENTO,
        "🍽️" to CustomGlyphId.FOOD_BENTO,
        "🍦" to CustomGlyphId.FOOD_SWEET,
        "🎁" to CustomGlyphId.GIFT,
        "🎒" to CustomGlyphId.BACKPACK,
        "🧳" to CustomGlyphId.BACKPACK,

        "🛡️" to CustomGlyphId.SHIELD,
        "🌡️" to CustomGlyphId.THERMOMETER,
        "🏥" to CustomGlyphId.HOSPITAL,
        "🩺" to CustomGlyphId.MEDICAL,
        "💧" to CustomGlyphId.WATER,
        "🚨" to CustomGlyphId.SIREN,
        "🔊" to CustomGlyphId.WHISTLE,
        "🔦" to CustomGlyphId.FLASHLIGHT,
        "✅" to CustomGlyphId.CHECK_GREEN,
        "🟢" to CustomGlyphId.CHECK_GREEN,
        "🟡" to CustomGlyphId.WARN_AMBER,
        "🟠" to CustomGlyphId.WARN_AMBER,
        "⚠️" to CustomGlyphId.WARN_AMBER,
        "🔴" to CustomGlyphId.ALERT_RED,
        "❌" to CustomGlyphId.ALERT_RED,

        "💰" to CustomGlyphId.WALLET,
        "🪙" to CustomGlyphId.COIN,
        "💎" to CustomGlyphId.COIN,
        "💱" to CustomGlyphId.CURRENCY,
        "📸" to CustomGlyphId.CAMERA,
        "💮" to CustomGlyphId.STAMP,
        "⏳" to CustomGlyphId.CAPSULE,
        "🎯" to CustomGlyphId.BINGO,

        "🏠" to CustomGlyphId.HOME,
        "🗓️" to CustomGlyphId.CALENDAR,
        "📅" to CustomGlyphId.CALENDAR,
        "🗺️" to CustomGlyphId.MAP,
        "📍" to CustomGlyphId.PIN,
        "🏢" to CustomGlyphId.PIN,
        "🌐" to CustomGlyphId.GLOBE,
        "📡" to CustomGlyphId.SYNC,
        "💬" to CustomGlyphId.CHAT,
        "📝" to CustomGlyphId.STICKY,
        "✨" to CustomGlyphId.SPARKLES,
        "🌟" to CustomGlyphId.STAR,
        "⭐" to CustomGlyphId.STAR,
        "🌈" to CustomGlyphId.SPARKLES,
        "🔭" to CustomGlyphId.TELESCOPE,
        "🎧" to CustomGlyphId.HEADPHONES,
        "🥽" to CustomGlyphId.VR_GOGGLES,
        "🎮" to CustomGlyphId.GAMEPAD,
        "⚔️" to CustomGlyphId.SWORD,
        "🧠" to CustomGlyphId.BRAIN,
        "🧩" to CustomGlyphId.PUZZLE,
        "🎲" to CustomGlyphId.DICE,
        "🏆" to CustomGlyphId.TROPHY,
        "🎨" to CustomGlyphId.PALETTE,
        "⚙️" to CustomGlyphId.SETTINGS,
        "🧪" to CustomGlyphId.SPARKLES,
        "🔒" to CustomGlyphId.LOCK,
        "📱" to CustomGlyphId.DEVICE,
        "⚡" to CustomGlyphId.BOLT,
        "❓" to CustomGlyphId.SEARCH,
        "🔢" to CustomGlyphId.PUZZLE,
        "⭕" to CustomGlyphId.CHECK_GREEN,
        "🏁" to CustomGlyphId.TROPHY,
        "🧱" to CustomGlyphId.SHIELD,
        "💥" to CustomGlyphId.TRAVEL_FIREWORKS
    )

    private val aliasMap: Map<String, CustomGlyphId> = mapOf(
        "fireworks" to CustomGlyphId.TRAVEL_FIREWORKS,
        "food_icecream" to CustomGlyphId.FOOD_SWEET,
        "travel_shrine" to CustomGlyphId.TRAVEL_TORII,
        "check" to CustomGlyphId.CHECK_GREEN,
        "travel_station" to CustomGlyphId.TRAVEL_TRAIN,
        "travel_metro" to CustomGlyphId.TRAVEL_TRAIN,
        "travel_building" to CustomGlyphId.TRAVEL_HOTEL,
        "packing" to CustomGlyphId.BACKPACK,
        "weather_partly" to CustomGlyphId.WEATHER_PARTLY_CLOUDY,
        "audio" to CustomGlyphId.HEADPHONES,
        "temp" to CustomGlyphId.THERMOMETER,
        "warning" to CustomGlyphId.WARN_AMBER,
        "rainbow" to CustomGlyphId.SPARKLES,
        "ticket" to CustomGlyphId.STAMP,
        "avatar_user" to CustomGlyphId.AVATAR_MEMBER,
        "car" to CustomGlyphId.TRAVEL_CAR,
        "vr" to CustomGlyphId.VR_GOGGLES,
        "weather_cloudy" to CustomGlyphId.WEATHER_CLOUD,
        "weather_thunder" to CustomGlyphId.WEATHER_THUNDER
    )

    private val byKey: Map<String, CustomGlyphId> = CustomGlyphId.entries.associateBy { it.key }

    fun resolveOrNull(keyOrLegacy: String): CustomGlyphId? {
        val trimmed = keyOrLegacy.trim()
        return byKey[trimmed] ?: aliasMap[trimmed] ?: legacyMap[trimmed]
    }

    fun resolve(keyOrLegacy: String): CustomGlyphId {
        return resolveOrNull(keyOrLegacy) ?: CustomGlyphId.SPARKLES
    }

    fun normalizeKey(keyOrLegacy: String): String = resolve(keyOrLegacy).key
}

@Composable
fun CustomGlyphIcon(
    glyph: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tintOverride: androidx.compose.ui.graphics.Color? = null,
    contentDescription: String? = null
) {
    val resolved = CustomGlyphs.resolve(glyph)
    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = semanticsModifier.size(size)) {
        drawCustomGlyph(resolved, tintOverride)
    }
}
