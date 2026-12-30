package com.example.data.catalog

import com.example.core.i18n.AppStrings

/**
 * The tools a family can put away. What is put away leaves the screens, and the search still opens it.
 * [away] is what is kept in the settings, so that a tool nobody touched is shown.
 */
enum class TripTool(val glyph: String) {
    TAXI("travel_taxi"), HUD("travel_car"), VR("vr_goggles"), WIKI("headphones"), ASTRO("telescope"), GAMES("gamepad");

    val away = "away_${name.lowercase()}"

    fun title(strings: AppStrings): String = when (this) {
        TAXI -> strings.toolsGames.taxiTitle
        HUD -> strings.toolsGames.hudTitle
        VR -> strings.toolsGames.vrTitle
        WIKI -> strings.toolsGames.wikiTitle
        ASTRO -> strings.toolsGames.astroTitle
        GAMES -> strings.toolsGames.gamesHubTitle
    }

    fun shown(settings: Set<String>): Boolean = away !in settings
}
