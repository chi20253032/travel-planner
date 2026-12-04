package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    tintOverride: Color? = null,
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

private fun DrawScope.drawCustomGlyph(id: CustomGlyphId, tintOverride: Color?) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return
    val c = Offset(w / 2f, h / 2f)
    val r = size.minDimension / 2f
    val stroke = (size.minDimension * 0.08f).coerceAtLeast(1.6f)

    when (id) {
        CustomGlyphId.AVATAR_FOX -> {
            val orange = tintOverride ?: Color(0xFFF97316)
            // Ears
            drawPath(Path().apply {
                moveTo(w * 0.16f, h * 0.44f); lineTo(w * 0.24f, h * 0.12f); lineTo(w * 0.44f, h * 0.28f); close()
            }, orange)
            drawPath(Path().apply {
                moveTo(w * 0.84f, h * 0.44f); lineTo(w * 0.76f, h * 0.12f); lineTo(w * 0.56f, h * 0.28f); close()
            }, orange)
            // Face
            drawCircle(orange, radius = r * 0.68f, center = Offset(c.x, h * 0.56f))
            // Cheeks
            drawCircle(Color(0xFFFFEDD5), radius = r * 0.24f, center = Offset(w * 0.34f, h * 0.64f))
            drawCircle(Color(0xFFFFEDD5), radius = r * 0.24f, center = Offset(w * 0.66f, h * 0.64f))
            // Eyes & Nose
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.37f, h * 0.52f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.63f, h * 0.52f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.09f, center = Offset(w * 0.50f, h * 0.68f))
        }
        CustomGlyphId.AVATAR_BEAR -> {
            val brown = tintOverride ?: Color(0xFFB45309)
            drawCircle(brown, radius = r * 0.24f, center = Offset(w * 0.24f, h * 0.26f))
            drawCircle(brown, radius = r * 0.24f, center = Offset(w * 0.76f, h * 0.26f))
            drawCircle(Color(0xFFFDE68A), radius = r * 0.12f, center = Offset(w * 0.24f, h * 0.26f))
            drawCircle(Color(0xFFFDE68A), radius = r * 0.12f, center = Offset(w * 0.76f, h * 0.26f))
            drawCircle(brown, radius = r * 0.68f, center = Offset(c.x, h * 0.56f))
            drawCircle(Color(0xFFFEF3C7), radius = r * 0.28f, center = Offset(c.x, h * 0.64f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.38f, h * 0.49f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.62f, h * 0.49f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.10f, center = Offset(c.x, h * 0.61f))
        }
        CustomGlyphId.AVATAR_RABBIT -> {
            val pink = tintOverride ?: Color(0xFFF472B6)
            drawRoundRect(pink, Offset(w * 0.26f, h * 0.06f), Size(w * 0.18f, h * 0.42f), CornerRadius(r * 0.3f))
            drawRoundRect(pink, Offset(w * 0.56f, h * 0.06f), Size(w * 0.18f, h * 0.42f), CornerRadius(r * 0.3f))
            drawCircle(Color(0xFFFCE7F3), radius = r * 0.62f, center = Offset(c.x, h * 0.60f))
            drawCircle(Color(0xFF334155), radius = r * 0.08f, center = Offset(w * 0.38f, h * 0.56f))
            drawCircle(Color(0xFF334155), radius = r * 0.08f, center = Offset(w * 0.62f, h * 0.56f))
            drawCircle(pink, radius = r * 0.09f, center = Offset(c.x, h * 0.67f))
        }
        CustomGlyphId.AVATAR_PANDA -> {
            val ink = tintOverride ?: Color(0xFF1E293B)
            drawCircle(ink, radius = r * 0.22f, center = Offset(w * 0.24f, h * 0.26f))
            drawCircle(ink, radius = r * 0.22f, center = Offset(w * 0.76f, h * 0.26f))
            drawCircle(Color.White, radius = r * 0.68f, center = Offset(c.x, h * 0.56f))
            drawCircle(ink, radius = r * 0.18f, center = Offset(w * 0.36f, h * 0.52f))
            drawCircle(ink, radius = r * 0.18f, center = Offset(w * 0.64f, h * 0.52f))
            drawCircle(Color.White, radius = r * 0.06f, center = Offset(w * 0.37f, h * 0.51f))
            drawCircle(Color.White, radius = r * 0.06f, center = Offset(w * 0.63f, h * 0.51f))
            drawCircle(ink, radius = r * 0.09f, center = Offset(c.x, h * 0.66f))
        }
        CustomGlyphId.AVATAR_LION -> {
            val mane = tintOverride ?: Color(0xFFD97706)
            drawCircle(mane, radius = r * 0.86f, center = Offset(c.x, h * 0.54f))
            drawCircle(Color(0xFFFDE68A), radius = r * 0.56f, center = Offset(c.x, h * 0.56f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.39f, h * 0.52f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.61f, h * 0.52f))
            drawCircle(Color(0xFF92400E), radius = r * 0.10f, center = Offset(c.x, h * 0.64f))
        }
        CustomGlyphId.AVATAR_PENGUIN -> {
            val navy = tintOverride ?: Color(0xFF0F172A)
            drawCircle(navy, radius = r * 0.78f, center = Offset(c.x, h * 0.54f))
            drawCircle(Color.White, radius = r * 0.56f, center = Offset(c.x, h * 0.60f))
            drawCircle(navy, radius = r * 0.08f, center = Offset(w * 0.37f, h * 0.50f))
            drawCircle(navy, radius = r * 0.08f, center = Offset(w * 0.63f, h * 0.50f))
            drawPath(Path().apply {
                moveTo(w * 0.42f, h * 0.59f); lineTo(w * 0.58f, h * 0.59f); lineTo(w * 0.50f, h * 0.70f); close()
            }, Color(0xFFF59E0B))
        }
        CustomGlyphId.AVATAR_CAT -> {
            val lavender = tintOverride ?: Color(0xFFA855F7)
            drawPath(Path().apply {
                moveTo(w * 0.18f, h * 0.45f); lineTo(w * 0.25f, h * 0.14f); lineTo(w * 0.44f, h * 0.32f); close()
            }, lavender)
            drawPath(Path().apply {
                moveTo(w * 0.82f, h * 0.45f); lineTo(w * 0.75f, h * 0.14f); lineTo(w * 0.56f, h * 0.32f); close()
            }, lavender)
            drawCircle(Color(0xFFF3E8FF), radius = r * 0.64f, center = Offset(c.x, h * 0.56f))
            drawCircle(lavender, radius = r * 0.08f, center = Offset(w * 0.38f, h * 0.54f))
            drawCircle(lavender, radius = r * 0.08f, center = Offset(w * 0.62f, h * 0.54f))
            drawCircle(Color(0xFFEC4899), radius = r * 0.08f, center = Offset(c.x, h * 0.64f))
        }
        CustomGlyphId.AVATAR_OWL -> {
            val teal = tintOverride ?: Color(0xFF0D9488)
            drawCircle(teal, radius = r * 0.74f, center = Offset(c.x, h * 0.54f))
            drawCircle(Color.White, radius = r * 0.24f, center = Offset(w * 0.35f, h * 0.49f))
            drawCircle(Color.White, radius = r * 0.24f, center = Offset(w * 0.65f, h * 0.49f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.10f, center = Offset(w * 0.36f, h * 0.49f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.10f, center = Offset(w * 0.64f, h * 0.49f))
            drawPath(Path().apply {
                moveTo(w * 0.45f, h * 0.58f); lineTo(w * 0.55f, h * 0.58f); lineTo(w * 0.50f, h * 0.70f); close()
            }, Color(0xFFF59E0B))
        }
        CustomGlyphId.AVATAR_CHICK -> {
            val gold = tintOverride ?: Color(0xFFFACC15)
            drawCircle(gold, radius = r * 0.68f, center = Offset(c.x, h * 0.56f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.38f, h * 0.50f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.62f, h * 0.50f))
            drawPath(Path().apply {
                moveTo(w * 0.43f, h * 0.59f); lineTo(w * 0.57f, h * 0.59f); lineTo(w * 0.50f, h * 0.69f); close()
            }, Color(0xFFEA580C))
        }
        CustomGlyphId.AVATAR_MEMBER -> {
            val col = tintOverride ?: Color(0xFF3B82F6)
            drawCircle(col, radius = r * 0.32f, center = Offset(c.x, h * 0.33f))
            drawArc(
                color = col,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(w * 0.16f, h * 0.54f),
                size = Size(w * 0.68f, h * 0.66f)
            )
        }
        CustomGlyphId.AVATAR_FAMILY -> {
            val c1 = tintOverride ?: Color(0xFF6366F1)
            val c2 = tintOverride ?: Color(0xFFEC4899)
            val c3 = tintOverride ?: Color(0xFF10B981)
            drawCircle(c1, radius = r * 0.22f, center = Offset(w * 0.28f, h * 0.32f))
            drawCircle(c2, radius = r * 0.22f, center = Offset(w * 0.72f, h * 0.32f))
            drawCircle(c3, radius = r * 0.18f, center = Offset(w * 0.50f, h * 0.46f))
            drawRoundRect(c1, Offset(w * 0.14f, h * 0.54f), Size(w * 0.26f, h * 0.32f), CornerRadius(r * 0.25f))
            drawRoundRect(c2, Offset(w * 0.60f, h * 0.54f), Size(w * 0.26f, h * 0.32f), CornerRadius(r * 0.25f))
            drawRoundRect(c3, Offset(w * 0.36f, h * 0.62f), Size(w * 0.28f, h * 0.26f), CornerRadius(r * 0.25f))
        }
        CustomGlyphId.WEATHER_SUN -> {
            val sun = tintOverride ?: Color(0xFFF59E0B)
            drawCircle(sun, radius = r * 0.44f, center = c)
            for (i in 0 until 8) {
                val a = (i * 45.0) * PI / 180.0
                val p1 = Offset(c.x + (r * 0.60f * cos(a)).toFloat(), c.y + (r * 0.60f * sin(a)).toFloat())
                val p2 = Offset(c.x + (r * 0.86f * cos(a)).toFloat(), c.y + (r * 0.86f * sin(a)).toFloat())
                drawLine(sun, p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
        CustomGlyphId.WEATHER_PARTLY_CLOUDY -> {
            val sun = tintOverride ?: Color(0xFFF59E0B)
            val cloud = Color(0xFFE2E8F0)
            drawCircle(sun, radius = r * 0.34f, center = Offset(w * 0.68f, h * 0.34f))
            drawCircle(cloud, radius = r * 0.32f, center = Offset(w * 0.36f, h * 0.62f))
            drawCircle(cloud, radius = r * 0.36f, center = Offset(w * 0.56f, h * 0.56f))
            drawCircle(cloud, radius = r * 0.28f, center = Offset(w * 0.72f, h * 0.64f))
            drawRoundRect(cloud, Offset(w * 0.20f, h * 0.58f), Size(w * 0.60f, h * 0.24f), CornerRadius(r * 0.2f))
        }
        CustomGlyphId.WEATHER_CLOUD -> {
            val cloud = tintOverride ?: Color(0xFF94A3B8)
            drawCircle(cloud, radius = r * 0.34f, center = Offset(w * 0.35f, h * 0.56f))
            drawCircle(cloud, radius = r * 0.40f, center = Offset(w * 0.54f, h * 0.48f))
            drawCircle(cloud, radius = r * 0.30f, center = Offset(w * 0.72f, h * 0.58f))
            drawRoundRect(cloud, Offset(w * 0.18f, h * 0.52f), Size(w * 0.64f, h * 0.26f), CornerRadius(r * 0.2f))
        }
        CustomGlyphId.WEATHER_FOG -> {
            val fog = tintOverride ?: Color(0xFF64748B)
            drawLine(fog, Offset(w * 0.16f, h * 0.34f), Offset(w * 0.84f, h * 0.34f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(fog, Offset(w * 0.12f, h * 0.52f), Offset(w * 0.76f, h * 0.52f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(fog, Offset(w * 0.22f, h * 0.70f), Offset(w * 0.88f, h * 0.70f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        CustomGlyphId.WEATHER_RAIN -> {
            val cloud = Color(0xFF64748B)
            val drop = tintOverride ?: Color(0xFF38BDF8)
            drawCircle(cloud, radius = r * 0.30f, center = Offset(w * 0.36f, h * 0.40f))
            drawCircle(cloud, radius = r * 0.34f, center = Offset(w * 0.56f, h * 0.36f))
            drawRoundRect(cloud, Offset(w * 0.20f, h * 0.38f), Size(w * 0.60f, h * 0.20f), CornerRadius(r * 0.2f))
            listOf(0.32f, 0.50f, 0.68f).forEach { xRatio ->
                drawLine(drop, Offset(w * xRatio, h * 0.66f), Offset(w * (xRatio - 0.06f), h * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
        CustomGlyphId.WEATHER_SNOW -> {
            val ice = tintOverride ?: Color(0xFF38BDF8)
            for (i in 0 until 3) {
                val a = (i * 60.0) * PI / 180.0
                val dx = (r * 0.75f * cos(a)).toFloat()
                val dy = (r * 0.75f * sin(a)).toFloat()
                drawLine(ice, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            drawCircle(Color.White, radius = r * 0.18f, center = c)
        }
        CustomGlyphId.WEATHER_THUNDER -> {
            val cloud = Color(0xFF475569)
            val bolt = tintOverride ?: Color(0xFFFACC15)
            drawCircle(cloud, radius = r * 0.30f, center = Offset(w * 0.36f, h * 0.36f))
            drawCircle(cloud, radius = r * 0.34f, center = Offset(w * 0.56f, h * 0.32f))
            drawRoundRect(cloud, Offset(w * 0.20f, h * 0.34f), Size(w * 0.60f, h * 0.20f), CornerRadius(r * 0.2f))
            drawPath(Path().apply {
                moveTo(w * 0.54f, h * 0.54f); lineTo(w * 0.40f, h * 0.72f)
                lineTo(w * 0.54f, h * 0.72f); lineTo(w * 0.44f, h * 0.90f)
                lineTo(w * 0.64f, h * 0.66f); lineTo(w * 0.50f, h * 0.66f); close()
            }, bolt)
        }
        CustomGlyphId.MOON_NEW -> {
            drawCircle(Color(0xFF1E293B), radius = r * 0.74f, center = c)
            drawCircle(tintOverride ?: Color(0xFF64748B), radius = r * 0.74f, center = c, style = Stroke(stroke))
        }
        CustomGlyphId.MOON_CRESCENT -> {
            val gold = tintOverride ?: Color(0xFFFDE047)
            drawCircle(gold, radius = r * 0.72f, center = c)
            drawCircle(Color(0xFF0F172A), radius = r * 0.60f, center = Offset(c.x + r * 0.32f, c.y - r * 0.12f))
        }
        CustomGlyphId.MOON_HALF -> {
            val gold = tintOverride ?: Color(0xFFFDE047)
            drawCircle(Color(0xFF1E293B), radius = r * 0.72f, center = c)
            drawArc(gold, startAngle = -90f, sweepAngle = 180f, useCenter = true, topLeft = Offset(c.x - r * 0.72f, c.y - r * 0.72f), size = Size(r * 1.44f, r * 1.44f))
        }
        CustomGlyphId.MOON_GIBBOUS, CustomGlyphId.MOON_FULL -> {
            val gold = tintOverride ?: Color(0xFFFDE047)
            drawCircle(gold, radius = r * 0.74f, center = c)
            drawCircle(Color(0xFFFACC15), radius = r * 0.16f, center = Offset(w * 0.38f, h * 0.40f))
            drawCircle(Color(0xFFFACC15), radius = r * 0.11f, center = Offset(w * 0.62f, h * 0.62f))
        }
        CustomGlyphId.TRAVEL_PLANE -> {
            val sky = tintOverride ?: Color(0xFF3B82F6)
            drawPath(Path().apply {
                moveTo(w * 0.12f, h * 0.56f); lineTo(w * 0.86f, h * 0.24f)
                lineTo(w * 0.54f, h * 0.82f); lineTo(w * 0.44f, h * 0.58f); close()
            }, sky)
        }
        CustomGlyphId.TRAVEL_SHINKANSEN, CustomGlyphId.TRAVEL_TRAIN -> {
            val col = tintOverride ?: Color(0xFF0EA5E9)
            drawRoundRect(Color.White, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.66f), CornerRadius(r * 0.36f))
            drawRoundRect(col, Offset(w * 0.22f, h * 0.42f), Size(w * 0.56f, h * 0.18f), CornerRadius(r * 0.1f))
            drawRoundRect(Color(0xFF1E293B), Offset(w * 0.30f, h * 0.22f), Size(w * 0.40f, h * 0.16f), CornerRadius(r * 0.1f))
            drawCircle(Color(0xFFFACC15), radius = r * 0.08f, center = Offset(w * 0.34f, h * 0.70f))
            drawCircle(Color(0xFFFACC15), radius = r * 0.08f, center = Offset(w * 0.66f, h * 0.70f))
        }
        CustomGlyphId.TRAVEL_CAR, CustomGlyphId.TRAVEL_TAXI -> {
            val body = tintOverride ?: if (id == CustomGlyphId.TRAVEL_TAXI) Color(0xFFF59E0B) else Color(0xFF3B82F6)
            drawRoundRect(body, Offset(w * 0.14f, h * 0.42f), Size(w * 0.72f, h * 0.30f), CornerRadius(r * 0.20f))
            drawPath(Path().apply {
                moveTo(w * 0.26f, h * 0.44f); lineTo(w * 0.36f, h * 0.24f)
                lineTo(w * 0.66f, h * 0.24f); lineTo(w * 0.74f, h * 0.44f); close()
            }, body.copy(alpha = 0.85f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.16f, center = Offset(w * 0.30f, h * 0.74f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.16f, center = Offset(w * 0.70f, h * 0.74f))
        }
        CustomGlyphId.TRAVEL_HOTEL -> {
            val col = tintOverride ?: Color(0xFF6366F1)
            drawRoundRect(col, Offset(w * 0.20f, h * 0.16f), Size(w * 0.60f, h * 0.72f), CornerRadius(r * 0.16f))
            for (row in 0..1) {
                for (colIdx in 0..1) {
                    drawRect(Color(0xFFFEF08A), Offset(w * (0.30f + colIdx * 0.26f), h * (0.28f + row * 0.20f)), Size(w * 0.14f, h * 0.12f))
                }
            }
            drawRect(Color.White, Offset(w * 0.42f, h * 0.70f), Size(w * 0.16f, h * 0.18f))
        }
        CustomGlyphId.TRAVEL_TORII -> {
            val red = tintOverride ?: Color(0xFFEF4444)
            drawRoundRect(red, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.12f), CornerRadius(r * 0.1f))
            drawRect(red, Offset(w * 0.18f, h * 0.34f), Size(w * 0.64f, h * 0.10f))
            drawRect(red, Offset(w * 0.26f, h * 0.24f), Size(w * 0.12f, h * 0.64f))
            drawRect(red, Offset(w * 0.62f, h * 0.24f), Size(w * 0.12f, h * 0.64f))
        }
        CustomGlyphId.TRAVEL_ONSEN -> {
            val steam = Color(0xFFFB7185)
            val water = tintOverride ?: Color(0xFF06B6D4)
            drawLine(steam, Offset(w * 0.30f, h * 0.42f), Offset(w * 0.34f, h * 0.18f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(steam, Offset(w * 0.50f, h * 0.40f), Offset(w * 0.50f, h * 0.14f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(steam, Offset(w * 0.70f, h * 0.42f), Offset(w * 0.66f, h * 0.18f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawArc(water, 0f, 180f, true, topLeft = Offset(w * 0.14f, h * 0.44f), size = Size(w * 0.72f, h * 0.44f))
        }
        CustomGlyphId.TRAVEL_FIREWORKS -> {
            val palette = listOf(Color(0xFFF43F5E), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFA855F7))
            for (i in 0 until 8) {
                val a = (i * 45.0) * PI / 180.0
                val p1 = Offset(c.x + (r * 0.20f * cos(a)).toFloat(), c.y + (r * 0.20f * sin(a)).toFloat())
                val p2 = Offset(c.x + (r * 0.85f * cos(a)).toFloat(), c.y + (r * 0.85f * sin(a)).toFloat())
                drawLine(tintOverride ?: palette[i % palette.size], p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(tintOverride ?: palette[i % palette.size], radius = r * 0.09f, center = p2)
            }
        }
        CustomGlyphId.TRAVEL_PARK -> {
            val wheel = tintOverride ?: Color(0xFFEC4899)
            drawCircle(wheel, radius = r * 0.66f, center = Offset(c.x, h * 0.46f), style = Stroke(stroke))
            for (i in 0 until 6) {
                val a = (i * 60.0) * PI / 180.0
                drawLine(wheel, Offset(c.x, h * 0.46f), Offset(c.x + (r * 0.66f * cos(a)).toFloat(), h * 0.46f + (r * 0.66f * sin(a)).toFloat()), strokeWidth = stroke * 0.7f)
            }
            drawLine(wheel, Offset(c.x, h * 0.46f), Offset(w * 0.28f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(wheel, Offset(c.x, h * 0.46f), Offset(w * 0.72f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        CustomGlyphId.TRAVEL_MOUNT -> {
            val col = tintOverride ?: Color(0xFF0EA5E9)
            drawPath(Path().apply {
                moveTo(w * 0.08f, h * 0.84f); lineTo(w * 0.50f, h * 0.18f); lineTo(w * 0.92f, h * 0.84f); close()
            }, col)
            drawPath(Path().apply {
                moveTo(w * 0.37f, h * 0.38f); lineTo(w * 0.50f, h * 0.18f); lineTo(w * 0.63f, h * 0.38f); close()
            }, Color.White)
        }
        CustomGlyphId.FOOD_BENTO -> {
            val box = tintOverride ?: Color(0xFFEA580C)
            drawRoundRect(box, Offset(w * 0.12f, h * 0.24f), Size(w * 0.76f, h * 0.54f), CornerRadius(r * 0.22f))
            drawRoundRect(Color(0xFFFEF3C7), Offset(w * 0.18f, h * 0.30f), Size(w * 0.30f, h * 0.42f), CornerRadius(r * 0.1f))
            drawCircle(Color(0xFFEF4444), radius = r * 0.16f, center = Offset(w * 0.66f, h * 0.44f))
            drawCircle(Color(0xFF22C55E), radius = r * 0.14f, center = Offset(w * 0.68f, h * 0.64f))
        }
        CustomGlyphId.FOOD_SWEET -> {
            val scoop = tintOverride ?: Color(0xFFF472B6)
            drawPath(Path().apply {
                moveTo(w * 0.32f, h * 0.48f); lineTo(w * 0.68f, h * 0.48f); lineTo(w * 0.50f, h * 0.90f); close()
            }, Color(0xFFF59E0B))
            drawCircle(scoop, radius = r * 0.42f, center = Offset(c.x, h * 0.38f))
            drawCircle(Color(0xFFEF4444), radius = r * 0.12f, center = Offset(w * 0.54f, h * 0.18f))
        }
        CustomGlyphId.GIFT -> {
            val box = tintOverride ?: Color(0xFFEC4899)
            drawRoundRect(box, Offset(w * 0.18f, h * 0.34f), Size(w * 0.64f, h * 0.52f), CornerRadius(r * 0.16f))
            drawRect(Color(0xFFFACC15), Offset(w * 0.45f, h * 0.34f), Size(w * 0.10f, h * 0.52f))
            drawRect(Color(0xFFFACC15), Offset(w * 0.18f, h * 0.54f), Size(w * 0.64f, h * 0.10f))
        }
        CustomGlyphId.BACKPACK -> {
            val bag = tintOverride ?: Color(0xFF2563EB)
            drawArc(bag, 180f, 180f, false, Offset(w * 0.34f, h * 0.12f), Size(w * 0.32f, h * 0.24f), style = Stroke(stroke))
            drawRoundRect(bag, Offset(w * 0.20f, h * 0.24f), Size(w * 0.60f, h * 0.64f), CornerRadius(r * 0.26f))
            drawRoundRect(Color(0xFF93C5FD), Offset(w * 0.30f, h * 0.52f), Size(w * 0.40f, h * 0.26f), CornerRadius(r * 0.16f))
        }
        CustomGlyphId.BABY -> {
            val col = tintOverride ?: Color(0xFFF472B6)
            drawCircle(Color(0xFFFDE68A), radius = r * 0.64f, center = Offset(c.x, h * 0.54f))
            drawArc(col, 200f, 140f, false, Offset(w * 0.36f, h * 0.16f), Size(w * 0.28f, h * 0.16f), style = Stroke(stroke))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.38f, h * 0.52f))
            drawCircle(Color(0xFF1E293B), radius = r * 0.08f, center = Offset(w * 0.62f, h * 0.52f))
        }
        CustomGlyphId.SHIELD -> {
            val col = tintOverride ?: Color(0xFF10B981)
            drawPath(Path().apply {
                moveTo(w * 0.50f, h * 0.12f); lineTo(w * 0.84f, h * 0.26f)
                lineTo(w * 0.78f, h * 0.64f); lineTo(w * 0.50f, h * 0.88f)
                lineTo(w * 0.22f, h * 0.64f); lineTo(w * 0.16f, h * 0.26f); close()
            }, col)
        }
        CustomGlyphId.THERMOMETER, CustomGlyphId.HOSPITAL, CustomGlyphId.MEDICAL -> {
            val red = tintOverride ?: Color(0xFFEF4444)
            drawRoundRect(Color.White, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), CornerRadius(r * 0.24f))
            drawRect(red, Offset(w * 0.42f, h * 0.28f), Size(w * 0.16f, h * 0.44f))
            drawRect(red, Offset(w * 0.28f, h * 0.42f), Size(w * 0.44f, h * 0.16f))
        }
        CustomGlyphId.WATER -> {
            val cyan = tintOverride ?: Color(0xFF06B6D4)
            drawPath(Path().apply {
                moveTo(w * 0.50f, h * 0.12f)
                cubicTo(w * 0.82f, h * 0.48f, w * 0.82f, h * 0.86f, w * 0.50f, h * 0.86f)
                cubicTo(w * 0.18f, h * 0.86f, w * 0.18f, h * 0.48f, w * 0.50f, h * 0.12f)
                close()
            }, cyan)
        }
        CustomGlyphId.SIREN, CustomGlyphId.ALERT_RED -> {
            val red = tintOverride ?: Color(0xFFEF4444)
            drawCircle(red, radius = r * 0.72f, center = c)
            drawLine(Color.White, Offset(w * 0.34f, h * 0.34f), Offset(w * 0.66f, h * 0.66f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.66f, h * 0.34f), Offset(w * 0.34f, h * 0.66f), strokeWidth = stroke * 1.1f, cap = StrokeCap.Round)
        }
        CustomGlyphId.CHECK_GREEN -> {
            val green = tintOverride ?: Color(0xFF10B981)
            drawCircle(green, radius = r * 0.74f, center = c)
            drawPath(Path().apply {
                moveTo(w * 0.30f, h * 0.52f); lineTo(w * 0.45f, h * 0.68f); lineTo(w * 0.72f, h * 0.34f)
            }, Color.White, style = Stroke(stroke * 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        CustomGlyphId.WARN_AMBER -> {
            val amber = tintOverride ?: Color(0xFFF59E0B)
            drawPath(Path().apply {
                moveTo(w * 0.50f, h * 0.14f); lineTo(w * 0.88f, h * 0.82f); lineTo(w * 0.12f, h * 0.82f); close()
            }, amber)
            drawLine(Color.White, Offset(c.x, h * 0.38f), Offset(c.x, h * 0.60f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = r * 0.08f, center = Offset(c.x, h * 0.72f))
        }
        CustomGlyphId.WALLET, CustomGlyphId.COIN, CustomGlyphId.CURRENCY -> {
            val gold = tintOverride ?: Color(0xFFF59E0B)
            drawCircle(gold, radius = r * 0.74f, center = c)
            drawCircle(Color(0xFFFDE68A), radius = r * 0.54f, center = c, style = Stroke(stroke * 0.8f))
            drawLine(Color.White, Offset(w * 0.36f, h * 0.34f), Offset(w * 0.50f, h * 0.52f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.64f, h * 0.34f), Offset(w * 0.50f, h * 0.52f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.50f, h * 0.72f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        CustomGlyphId.CAMERA -> {
            val cam = tintOverride ?: Color(0xFF4F46E5)
            drawRoundRect(cam, Offset(w * 0.12f, h * 0.28f), Size(w * 0.76f, h * 0.52f), CornerRadius(r * 0.24f))
            drawCircle(Color.White, radius = r * 0.30f, center = Offset(c.x, h * 0.54f))
            drawCircle(Color(0xFF38BDF8), radius = r * 0.18f, center = Offset(c.x, h * 0.54f))
        }
        CustomGlyphId.STAMP -> {
            val ink = tintOverride ?: Color(0xFFDC2626)
            for (i in 0 until 5) {
                val a = (i * 72.0 - 90.0) * PI / 180.0
                drawCircle(ink.copy(alpha = 0.85f), radius = r * 0.24f, center = Offset(c.x + (r * 0.42f * cos(a)).toFloat(), c.y + (r * 0.42f * sin(a)).toFloat()))
            }
            drawCircle(Color(0xFFFECACA), radius = r * 0.22f, center = c)
        }
        CustomGlyphId.CAPSULE -> {
            val col = tintOverride ?: Color(0xFF8B5CF6)
            drawRoundRect(col, Offset(w * 0.24f, h * 0.16f), Size(w * 0.52f, h * 0.68f), CornerRadius(r * 0.5f))
            drawRect(Color(0xFFC4B5FD), Offset(w * 0.24f, h * 0.50f), Size(w * 0.52f, h * 0.08f))
        }
        CustomGlyphId.BINGO, CustomGlyphId.DICE, CustomGlyphId.PUZZLE -> {
            val col = tintOverride ?: Color(0xFF6366F1)
            drawRoundRect(col, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), CornerRadius(r * 0.22f))
            drawCircle(Color.White, radius = r * 0.10f, center = Offset(w * 0.36f, h * 0.36f))
            drawCircle(Color.White, radius = r * 0.10f, center = c)
            drawCircle(Color.White, radius = r * 0.10f, center = Offset(w * 0.64f, h * 0.64f))
        }
        CustomGlyphId.MAP, CustomGlyphId.GLOBE, CustomGlyphId.PIN -> {
            val col = tintOverride ?: Color(0xFF0EA5E9)
            drawCircle(col, radius = r * 0.70f, center = c, style = Stroke(stroke))
            drawLine(col, Offset(w * 0.15f, c.y), Offset(w * 0.85f, c.y), strokeWidth = stroke * 0.7f)
            drawOval(col, Offset(w * 0.32f, h * 0.15f), Size(w * 0.36f, h * 0.70f), style = Stroke(stroke * 0.7f))
        }
        CustomGlyphId.STAR, CustomGlyphId.SPARKLES, CustomGlyphId.TROPHY -> {
            val gold = tintOverride ?: Color(0xFF8B5CF6)
            drawPath(Path().apply {
                moveTo(c.x, h * 0.10f)
                quadraticTo(c.x, c.y, w * 0.90f, c.y)
                quadraticTo(c.x, c.y, c.x, h * 0.90f)
                quadraticTo(c.x, c.y, w * 0.10f, c.y)
                quadraticTo(c.x, c.y, c.x, h * 0.10f)
                close()
            }, gold)
        }
        CustomGlyphId.WHISTLE, CustomGlyphId.HEADPHONES -> {
            val col = tintOverride ?: Color(0xFFEC4899)
            drawArc(col, 180f, 180f, false, Offset(w * 0.18f, h * 0.16f), Size(w * 0.64f, h * 0.56f), style = Stroke(stroke * 1.1f))
            drawRoundRect(col, Offset(w * 0.14f, h * 0.46f), Size(w * 0.18f, h * 0.34f), CornerRadius(r * 0.2f))
            drawRoundRect(col, Offset(w * 0.68f, h * 0.46f), Size(w * 0.18f, h * 0.34f), CornerRadius(r * 0.2f))
        }
        CustomGlyphId.VR_GOGGLES -> {
            val col = tintOverride ?: Color(0xFF06B6D4)
            drawRoundRect(col, Offset(w * 0.10f, h * 0.30f), Size(w * 0.80f, h * 0.42f), CornerRadius(r * 0.24f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.20f, center = Offset(w * 0.34f, h * 0.51f))
            drawCircle(Color(0xFF0F172A), radius = r * 0.20f, center = Offset(w * 0.66f, h * 0.51f))
        }
        CustomGlyphId.GAMEPAD, CustomGlyphId.SWORD, CustomGlyphId.BRAIN -> {
            val col = tintOverride ?: Color(0xFF6366F1)
            drawRoundRect(col, Offset(w * 0.12f, h * 0.28f), Size(w * 0.76f, h * 0.46f), CornerRadius(r * 0.4f))
            drawCircle(Color.White, radius = r * 0.11f, center = Offset(w * 0.32f, h * 0.50f))
            drawCircle(Color(0xFFFACC15), radius = r * 0.10f, center = Offset(w * 0.68f, h * 0.44f))
            drawCircle(Color(0xFF34D399), radius = r * 0.10f, center = Offset(w * 0.68f, h * 0.58f))
        }
        CustomGlyphId.FLASHLIGHT, CustomGlyphId.BOLT -> {
            val bolt = tintOverride ?: Color(0xFFF59E0B)
            drawPath(Path().apply {
                moveTo(w * 0.56f, h * 0.12f); lineTo(w * 0.28f, h * 0.54f)
                lineTo(w * 0.50f, h * 0.54f); lineTo(w * 0.42f, h * 0.88f)
                lineTo(w * 0.72f, h * 0.44f); lineTo(w * 0.50f, h * 0.44f); close()
            }, bolt)
        }
        CustomGlyphId.PRINTER -> {
            val col = tintOverride ?: Color(0xFF4F46E5)
            drawRoundRect(col.copy(alpha = 0.22f), Offset(w * 0.24f, h * 0.12f), Size(w * 0.52f, h * 0.26f), CornerRadius(r * 0.12f))
            drawRoundRect(col, Offset(w * 0.12f, h * 0.34f), Size(w * 0.76f, h * 0.34f), CornerRadius(r * 0.20f))
            drawRoundRect(Color.White, Offset(w * 0.24f, h * 0.54f), Size(w * 0.52f, h * 0.34f), CornerRadius(r * 0.10f))
            drawRoundRect(col, Offset(w * 0.24f, h * 0.54f), Size(w * 0.52f, h * 0.34f), CornerRadius(r * 0.10f), style = Stroke(stroke * 0.85f))
            drawLine(col, Offset(w * 0.33f, h * 0.67f), Offset(w * 0.67f, h * 0.67f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
            drawLine(col, Offset(w * 0.33f, h * 0.78f), Offset(w * 0.58f, h * 0.78f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
        }
        CustomGlyphId.BOOK_OPEN -> {
            val col = tintOverride ?: Color(0xFF0EA5E9)
            drawRoundRect(col, Offset(w * 0.10f, h * 0.20f), Size(w * 0.38f, h * 0.62f), CornerRadius(r * 0.16f))
            drawRoundRect(col.copy(alpha = 0.82f), Offset(w * 0.52f, h * 0.20f), Size(w * 0.38f, h * 0.62f), CornerRadius(r * 0.16f))
            drawLine(Color.White, Offset(w * 0.18f, h * 0.36f), Offset(w * 0.40f, h * 0.36f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.38f, h * 0.50f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.60f, h * 0.36f), Offset(w * 0.82f, h * 0.36f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.60f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = stroke * 0.7f, cap = StrokeCap.Round)
        }
        CustomGlyphId.CODE_SPARK -> {
            val col = tintOverride ?: Color(0xFF9333EA)
            drawPath(Path().apply {
                moveTo(w * 0.34f, h * 0.26f); lineTo(w * 0.14f, h * 0.50f); lineTo(w * 0.34f, h * 0.74f)
            }, col, style = Stroke(stroke * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply {
                moveTo(w * 0.66f, h * 0.26f); lineTo(w * 0.86f, h * 0.50f); lineTo(w * 0.66f, h * 0.74f)
            }, col, style = Stroke(stroke * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(Color(0xFFEC4899), Offset(w * 0.56f, h * 0.22f), Offset(w * 0.44f, h * 0.78f), strokeWidth = stroke * 1.05f, cap = StrokeCap.Round)
        }
        CustomGlyphId.COMPASS_ROSE -> {
            val col = tintOverride ?: Color(0xFFEA580C)
            drawCircle(col, radius = r * 0.74f, center = c, style = Stroke(stroke))
            drawPath(Path().apply {
                moveTo(c.x, h * 0.16f); lineTo(w * 0.60f, c.y); lineTo(c.x, h * 0.84f); lineTo(w * 0.40f, c.y); close()
            }, col.copy(alpha = 0.25f))
            drawPath(Path().apply {
                moveTo(c.x, h * 0.18f); lineTo(w * 0.58f, c.y); lineTo(w * 0.42f, c.y); close()
            }, col)
            drawCircle(Color.White, radius = r * 0.11f, center = c)
        }
        CustomGlyphId.CHECK_SHIELD -> {
            val col = tintOverride ?: Color(0xFF10B981)
            drawPath(Path().apply {
                moveTo(w * 0.50f, h * 0.10f); lineTo(w * 0.84f, h * 0.24f)
                lineTo(w * 0.78f, h * 0.64f); lineTo(w * 0.50f, h * 0.88f)
                lineTo(w * 0.22f, h * 0.64f); lineTo(w * 0.16f, h * 0.24f); close()
            }, col)
            drawPath(Path().apply {
                moveTo(w * 0.34f, h * 0.50f); lineTo(w * 0.46f, h * 0.62f); lineTo(w * 0.68f, h * 0.36f)
            }, Color.White, style = Stroke(stroke * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        else -> {
            val accent = tintOverride ?: Color(0xFF6366F1)
            drawCircle(accent.copy(alpha = 0.20f), radius = r * 0.78f, center = c)
            drawCircle(accent, radius = r * 0.46f, center = c)
        }
    }
}
