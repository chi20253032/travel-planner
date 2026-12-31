package com.example.ui.features

import com.example.core.designsystem.LocalUiStyle
import com.example.domain.asPlace
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.IntSize
import com.example.data.models.TimelineItem
import com.example.domain.MapSight
import com.example.core.uikit.pureLiquid
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.TripDay
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V70Translations
import com.example.core.i18n.localizeOsmCategory
import com.example.core.i18n.said
import com.example.core.platform.fmt
import com.example.core.platform.platformIsDesktopTarget
import com.example.core.platform.platformOpenDetachedWindow
import com.example.domain.TripAnalyticsEngine
import com.example.service.SharedTravelApisService
import com.example.service.TravelGeoMath
import com.example.ui.state.TravelPlannerController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveMapModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit,
    isDetachedWindow: Boolean = false
) {
    val state by controller.uiState.collectAsState()
    val userLoc by controller.userLocation.collectAsState()
    val pois by controller.nearbyPois.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }

    val today = remember(state.activePlan, state.timeline) { TripDay.current(state.activePlan, state.timeline) }
    val placed = remember(state.timeline) {
        TripAnalyticsEngine.sortTimelineForDisplay(state.timeline).filter { it.latitude != null && it.longitude != null }
    }
    val days = remember(placed) { placed.map { it.day }.distinct() }
    // 0 is the whole trip. On the way it opens on today.
    var day by remember(state.activePlan?.id) { mutableIntStateOf(today?.takeIf { it in days } ?: 0) }
    val stops = remember(placed, day) { placed.filter { day == 0 || it.day == day } }
    var chosen by remember(state.activePlan?.id) { mutableStateOf<TimelineItem?>(null) }
    var goal by remember(state.activePlan?.destinations) { mutableStateOf<Pair<Double, Double>?>(null) }
    var poiCategory by remember { mutableStateOf("all") }
    var followGps by remember { mutableStateOf(false) }
    var cameHere by remember { mutableStateOf(false) }
    FollowLocation(controller)
    val me = if (userLoc.isLiveGps) userLoc.latitude to userLoc.longitude else null
    val map = rememberTripMapState(placed.firstOrNull()?.latitude ?: userLoc.latitude, placed.firstOrNull()?.longitude ?: userLoc.longitude)

    LaunchedEffect(userLoc) {
        if (userLoc.isLiveGps && (followGps || (placed.isEmpty() && goal == null && !cameHere))) {
            followGps = false
            cameHere = true
            map.glideTo(MapSight.of(userLoc.latitude, userLoc.longitude, map.sight.zoom.coerceAtLeast(14.0)))
        }
    }
    LaunchedEffect(state.activePlan?.destinations, strings.language) {
        val destName = state.activePlan?.destinations.asPlace()
        if (destName.isNotBlank()) {
            SharedTravelApisService.geocodePlaceNominatim(destName, strings.language).onSuccess { (lat, lon) ->
                goal = lat to lon
                if (placed.isEmpty()) map.glideTo(MapSight.of(lat, lon, 13.0))
            }
        }
    }
    fun showStops() = map.show(stops.map { it.latitude!! to it.longitude!! })
    LaunchedEffect(stops, map.size == IntSize.Zero) { if (stops.isNotEmpty()) showStops() }

    val routeLegs = remember(stops) { TravelGeoMath.computeTimelineRouteLegs(stops) }
    val places = remember(stops, pois, goal) {
        buildList {
            pois.take(POIS_SHOWN).forEach { add(MapPlace("poi_${it.name}_${it.latitude}".hashCode(), it.latitude, it.longitude, Color(0xFFF59E0B))) }
            goal?.let { (lat, lon) -> if (stops.isEmpty()) add(MapPlace(-1, lat, lon, Color(0xFFEC4899), large = true)) }
            stops.forEachIndexed { i, stop -> add(MapPlace(stop.id, stop.latitude!!, stop.longitude!!, Color(0xFF0369A1), number = i + 1)) }
        }
    }
    val distToDestKm = goal?.let { (lat, lon) -> me?.let { TravelGeoMath.calculateDistanceKm(it.first, it.second, lat, lon) } }

    val contentBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .heightIn(max = if (isDetachedWindow) 900.dp else 640.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (platformIsDesktopTarget() && !isDetachedWindow) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    ExpressiveTonalButton(
                        text = v70.mapDetachWindowBtn,
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { platformOpenDetachedWindow("map") },
                        modifier = Modifier.testTag("map_detach_window_button")
                    )
                }
            }
            if (days.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(0) + days).forEach { d ->
                        ExpressiveBadgeChip(
                            text = if (d == 0) said("旅行ぜんぶ") else TripDay.dayLabel(d, strings), selected = day == d, onClick = { day = d; chosen = null },
                            modifier = Modifier.testTag("map_day_$d")
                        )
                    }
                }
            }
            TripMap(
                map, places, stops.map { it.latitude!! to it.longitude!! }, me, strings.toolsGames.mapTitle,
                Modifier.fillMaxWidth().height(if (isDetachedWindow) 460.dp else 340.dp).clip(styleShape(24.dp)),
                onPlace = { place -> chosen = stops.find { it.id == place?.id } }
            ) {
                // Glass works out by itself how dense it has to be over a map, which is light at night as well.
                val key = MaterialTheme.colorScheme.surface.let { if (LocalUiStyle.current.pureLiquid) it else it.copy(alpha = 0.82f) }
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (stops.isNotEmpty()) {
                        ExpressiveGlassIconButton(
                            onClick = { showStops() }, tint = MaterialTheme.colorScheme.primary, containerColor = key, modifier = Modifier.size(48.dp).testTag("map_show_all")
                        ) { Icon(Icons.Default.Route, contentDescription = said("予定の場所を全部見る"), tint = MaterialTheme.colorScheme.primary) }
                    }
                    ExpressiveGlassIconButton(
                        onClick = { map.step(1.0) }, tint = MaterialTheme.colorScheme.primary, containerColor = key, modifier = Modifier.size(48.dp).testTag("map_zoom_in_button")
                    ) { Icon(Icons.Default.ZoomIn, contentDescription = v70.mapZoomInDesc, tint = MaterialTheme.colorScheme.primary) }
                    ExpressiveGlassIconButton(
                        onClick = { map.step(-1.0) }, tint = MaterialTheme.colorScheme.primary, containerColor = key, modifier = Modifier.size(48.dp).testTag("map_zoom_out_button")
                    ) { Icon(Icons.Default.ZoomOut, contentDescription = v70.mapZoomOutDesc, tint = MaterialTheme.colorScheme.primary) }
                }
            }

            val stop = chosen?.takeIf { it in stops }
            if (stop != null) {
                LiquidGlassCard(cornerRadius = 22.dp, strong = true, modifier = Modifier.testTag("map_stop")) {
                    Text("${stops.indexOf(stop) + 1}　${TripDay.dayLabel(stop.day, strings)} ${stop.time}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stop.activity, style = MaterialTheme.typography.titleMedium)
                    if (stop.note.isNotBlank()) Text(stop.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExpressiveTonalButton(
                        text = said("ここまでの道を調べる"), icon = Icons.Default.Navigation, modifier = Modifier.padding(top = 8.dp).testTag("map_stop_way"),
                        onClick = {
                            if (!controller.launchExternalMapNavigation(stop.latitude!!, stop.longitude!!, "", turnByTurn = false)) controller.showToast(strings.toolsGames.hudNoNavApp)
                        }
                    )
                }
            } else if (stops.isNotEmpty()) {
                Text(said("番号の場所を押すと、時刻と名前が出ます"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            LiquidGlassCard(cornerRadius = 22.dp) {
                Text(if (userLoc.isLiveGps) userLoc.addressName else said("今いる所はまだ分かりません"), style = MaterialTheme.typography.titleSmall)
                distToDestKm?.let { Text(said("行き先まで 直線で約") + " " + strings.extra.modalHudDistanceKmFmt.fmt(it), style = MaterialTheme.typography.bodySmall) }
                if (routeLegs.isNotEmpty()) {
                    val totalKm = routeLegs.sumOf { it.distanceKm }
                    Text(
                        "${v70.mapRouteTitle}: ${v70.routeTotalFmt.fmt(totalKm, routeLegs.size + 1)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    strings.extra.modalMapOsmAttribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    said("一度見た場所は、圏外でも表示できます"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTonalButton(
                    text = strings.toolsGames.mapGpsRefreshBtn,
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        followGps = true
                        me?.let { map.glideTo(MapSight.of(it.first, it.second, map.sight.zoom.coerceAtLeast(14.0))) }
                        controller.refreshLocation()
                    }
                )
                ExpressiveTonalButton(
                    text = v70.resolveCoordsBtn,
                    icon = Icons.Default.Route,
                    onClick = { controller.resolveTimelineCoordinatesForPlan() },
                    modifier = Modifier.testTag("map_resolve_route_button")
                )
                ExpressiveGradientButton(
                    text = strings.extra.modalMapOpenExternalNavBtn,
                    icon = Icons.Default.Navigation,
                    onClick = {
                        val destQuery = state.activePlan?.destinations.asPlace()
                        if (!controller.launchExternalMapNavigation(goal?.first ?: map.sight.latitude, goal?.second ?: map.sight.longitude, destQuery, turnByTurn = false)) {
                            controller.showToast(strings.toolsGames.hudNoNavApp)
                        }
                    }
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "all" to strings.toolsGames.mapFilterAll,
                    "food" to strings.toolsGames.mapFilterFood,
                    "care" to strings.toolsGames.mapFilterShop
                ).forEach { (key, label) ->
                    ExpressiveBadgeChip(
                        text = label,
                        selected = poiCategory == key,
                        onClick = {
                            poiCategory = key
                            controller.searchNearbyPois(key, map.sight.latitude to map.sight.longitude)
                        }
                    )
                }
            }

            ExpressiveTonalButton(
                text = strings.toolsGames.mapOsmTitle,
                icon = Icons.Default.Search,
                onClick = { controller.searchNearbyPois(poiCategory, map.sight.latitude to map.sight.longitude) },
                modifier = Modifier.fillMaxWidth()
            )

            // A find goes to the day that is on the map.
            val intoDay = day.takeIf { it > 0 } ?: today ?: 1
            pois.take(POIS_SHOWN).forEach { poi ->
                val dKm = (me ?: goal)?.let { TravelGeoMath.calculateDistanceKm(it.first, it.second, poi.latitude, poi.longitude) }
                LiquidGlassCard(cornerRadius = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${poi.name} [${strings.localizeOsmCategory(poi.category)}]", style = MaterialTheme.typography.titleSmall)
                        Text(poi.addressOrNote + dKm?.let { " (${strings.extra.modalHudDistanceKmFmt.fmt(it)})" }.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveActionChip(
                                text = v70.mapAddToDayBtn.fmt(intoDay),
                                glyph = "calendar",
                                color = MaterialTheme.colorScheme.primary,
                                selected = true,
                                onClick = { controller.addPoiFromMapToTrip(poi, day = intoDay, addToItinerary = true) },
                                modifier = Modifier.testTag("map_poi_add_day_${poi.name}")
                            )
                            ExpressiveActionChip(
                                text = v70.mapAddToWishBtn,
                                onClick = { controller.addPoiFromMapToTrip(poi, day = intoDay, addToItinerary = false) },
                                modifier = Modifier.testTag("map_poi_add_wish_${poi.name}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (isDetachedWindow) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            contentBody()
        }
    } else {
        ExpressiveDialogShell(
            title = strings.toolsGames.mapTitle,
            subtitle = strings.toolsGames.mapSub,
            emoji = "map",
            onDismiss = onDismiss
        ) {
            contentBody()
        }
    }
}

private const val POIS_SHOWN = 8
