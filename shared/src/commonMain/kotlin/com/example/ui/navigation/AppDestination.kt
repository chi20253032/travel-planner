package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainTab(
    val route: String,
    val label: String,
    val shortLabel: String,
    val glyphKey: String,
    val icon: ImageVector,
    /** Material marks the current destination with the filled icon and the others with this one. */
    val outlinedIcon: ImageVector
) {
    HOME("home", "ホーム", "ホーム", "home", Icons.Default.Home, Icons.Outlined.Home),
    ITINERARY("itinerary", "行程・移動", "行程", "calendar", Icons.Default.CalendarMonth, Icons.Outlined.CalendarMonth),
    CARE("care", "家族・安全", "安全", "shield", Icons.Default.Favorite, Icons.Outlined.FavoriteBorder),
    FOOD_GOODS("food_goods", "食・持ち物", "食・買", "food_bento", Icons.Default.Restaurant, Icons.Outlined.Restaurant),
    WALLET_LOG("wallet_log", "財布・思い出", "財布", "wallet", Icons.Default.Wallet, Icons.Outlined.Wallet),
    COLLAB_TOOLS("collab_tools", "共有・ラボ", "共有", "globe", Icons.Default.Share, Icons.Outlined.Share),
    AI_CONCIERGE("ai_concierge", "AI旅ナビ", "AI", "sparkles", Icons.Default.AutoAwesome, Icons.Outlined.AutoAwesome)
}

sealed interface ModalFeature {
    data object InteractiveMap : ModalFeature
    data object TaxiDispatch : ModalFeature
    data object CrowdGuardian : ModalFeature
    data object VrPanorama : ModalFeature
    data object DriverHud : ModalFeature
    data object TelemetryAstronomy : ModalFeature
    data object WikipediaAudioGuide : ModalFeature
    data object BluetoothAndShare : ModalFeature
    data object MiniGamesHub : ModalFeature
    data object FeatureCatalog : ModalFeature
    data object ThemeSettings : ModalFeature
    data object RoomManager : ModalFeature
    data object TodayMode : ModalFeature
    data object DelayDay : ModalFeature
    data object TripRecap : ModalFeature
    data object Bookings : ModalFeature
    data object DeviceCheck : ModalFeature
    data object EarlierTrip : ModalFeature
    data object CommandPalette : ModalFeature
    data class ShioriStudio(val initialAiMode: Boolean = false) : ModalFeature
    data class TripEditor(val isEditExisting: Boolean) : ModalFeature
    data class InAppBrowser(val title: String, val url: String) : ModalFeature
}
