package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainTab(
    val route: String,
    val label: String,
    val shortLabel: String,
    val glyphKey: String,
    val icon: ImageVector
) {
    HOME("home", "ホーム", "ホーム", "home", Icons.Default.Home),
    ITINERARY("itinerary", "行程・移動", "行程", "calendar", Icons.Default.CalendarMonth),
    CARE("care", "家族・安全", "安全", "shield", Icons.Default.Favorite),
    FOOD_GOODS("food_goods", "食・持ち物", "食・買", "food_bento", Icons.Default.Restaurant),
    WALLET_LOG("wallet_log", "財布・思い出", "財布", "wallet", Icons.Default.Wallet),
    COLLAB_TOOLS("collab_tools", "共有・ラボ", "共有", "globe", Icons.Default.Share),
    AI_CONCIERGE("ai_concierge", "AI旅ナビ", "AI", "sparkles", Icons.Default.AutoAwesome)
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
    data object CommandPalette : ModalFeature
    data class ShioriStudio(val initialAiMode: Boolean = false) : ModalFeature
    data class TripEditor(val isEditExisting: Boolean) : ModalFeature
    data class InAppBrowser(val title: String, val url: String) : ModalFeature
}
