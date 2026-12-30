package com.example.ui.features

import com.example.core.uikit.GlassOnMap
import com.example.core.uikit.MapDrop
import com.example.core.uikit.rememberStageLayer
import com.example.core.uikit.stageLayer
import com.example.core.uikit.streamShown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.key
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.core.platform.PlatformOsmTileImage
import com.example.core.platform.fmt
import com.example.core.platform.platformIsDesktopTarget
import com.example.core.platform.platformOpenDetachedWindow
import com.example.domain.TripAnalyticsEngine
import com.example.service.SharedTravelApisService
import com.example.service.TravelGeoMath
import com.example.ui.state.TravelPlannerController
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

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

    var centerLat by remember { mutableDoubleStateOf(userLoc.latitude) }
    var centerLon by remember { mutableDoubleStateOf(userLoc.longitude) }
    var destLat by remember { mutableStateOf<Double?>(null) }
    var destLon by remember { mutableStateOf<Double?>(null) }
    var poiCategory by remember { mutableStateOf("all") }
    var followGps by remember { mutableStateOf(false) }
    var zoom by remember { mutableIntStateOf(14) }

    LaunchedEffect(userLoc, followGps) {
        if (followGps || (userLoc.isLiveGps && destLat == null)) {
            centerLat = userLoc.latitude
            centerLon = userLoc.longitude
            followGps = false
        }
    }

    LaunchedEffect(state.activePlan?.destinations, strings.language) {
        val destName = state.activePlan?.destinations?.trim().orEmpty()
        if (destName.isNotBlank()) {
            SharedTravelApisService.geocodePlaceNominatim(destName, strings.language).onSuccess { (lat, lon) ->
                destLat = lat
                destLon = lon
                if (!userLoc.isLiveGps) {
                    centerLat = lat
                    centerLon = lon
                }
            }
        }
    }

    val safeZoom = zoom.coerceIn(11, 17)
    val n = 1 shl safeZoom
    val safeLat = centerLat.coerceIn(-85.0, 85.0)
    val safeLon = centerLon.coerceIn(-180.0, 180.0)
    val xTile = floor((safeLon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
    val latRad = safeLat * PI / 180.0
    val yTile = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)

    val sortedGeocodedStops = remember(state.timeline) {
        TripAnalyticsEngine.sortTimelineChronologically(state.timeline)
            .filter { it.latitude != null && it.longitude != null }
    }
    val routeLegs = remember(state.timeline) {
        TravelGeoMath.computeTimelineRouteLegs(state.timeline)
    }

    val lat = destLat
    val lon = destLon
    val distToDestKm = if (lat != null && lon != null) {
        TravelGeoMath.calculateDistanceKm(centerLat, centerLon, lat, lon)
    } else null

    val drops = streamShown()
    val ground = rememberStageLayer()
    fun onMap(pLat: Double, pLon: Double, size: Size): Offset {
        val pRad = pLat.coerceIn(-85.0, 85.0) * PI / 180.0
        val tx = (pLon.coerceIn(-180.0, 180.0) + 180.0) / 360.0 * n
        val ty = (1.0 - ln(tan(pRad) + 1.0 / cos(pRad)) / PI) / 2.0 * n
        val px = ((tx - xTile) / 2.0 * size.width).toFloat()
        val py = ((ty - yTile) / 2.0 * size.height).toFloat()
        return Offset(px.coerceIn(-40f, size.width + 40f), py.coerceIn(-40f, size.height + 40f))
    }

    val contentBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .heightIn(max = if (isDetachedWindow) 900.dp else 600.dp)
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isDetachedWindow) 340.dp else 240.dp)
                    .clip(styleShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(safeZoom) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val degPerPxLon = 360.0 / (256.0 * n)
                            val degPerPxLat = degPerPxLon * cos(centerLat * PI / 180.0).coerceAtLeast(0.2)
                            centerLon = (centerLon - dragAmount.x * degPerPxLon).coerceIn(-179.9, 179.9)
                            centerLat = (centerLat + dragAmount.y * degPerPxLat).coerceIn(-84.5, 84.5)
                        }
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize().then(if (drops) Modifier.stageLayer(ground) else Modifier)) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PlatformOsmTileImage(xTile, yTile, safeZoom, strings.toolsGames.mapTitle, Modifier.weight(1f).fillMaxSize())
                        PlatformOsmTileImage((xTile + 1).coerceAtMost(n - 1), yTile, safeZoom, strings.toolsGames.mapTitle, Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PlatformOsmTileImage(xTile, (yTile + 1).coerceAtMost(n - 1), safeZoom, strings.toolsGames.mapTitle, Modifier.weight(1f).fillMaxSize())
                        PlatformOsmTileImage((xTile + 1).coerceAtMost(n - 1), (yTile + 1).coerceAtMost(n - 1), safeZoom, strings.toolsGames.mapTitle, Modifier.weight(1f).fillMaxSize())
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 2f || size.height <= 2f) return@Canvas
                    val gridColor = Color(0xFF64748B).copy(alpha = 0.22f)
                    for (i in 1..3) {
                        val x = size.width * (i / 4f)
                        val y = size.height * (i / 4f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                    }

                    fun projectGeo(pLat: Double, pLon: Double): Offset = onMap(pLat, pLon, size)

                    val userPt = projectGeo(userLoc.latitude, userLoc.longitude)
                    val targetPt = if (lat != null && lon != null) projectGeo(lat, lon) else null

                    if (sortedGeocodedStops.size >= 2) {
                        val routePath = Path()
                        var hasStart = false
                        sortedGeocodedStops.forEach { stop ->
                            val sLat = stop.latitude ?: return@forEach
                            val sLon = stop.longitude ?: return@forEach
                            val pt = projectGeo(sLat, sLon)
                            if (!hasStart) {
                                routePath.moveTo(pt.x, pt.y)
                                hasStart = true
                            } else {
                                routePath.lineTo(pt.x, pt.y)
                            }
                        }
                        if (hasStart) {
                            drawPath(
                                path = routePath,
                                color = Color(0xFF0EA5E9),
                                style = Stroke(width = 6f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f)))
                            )
                        }
                        if (!drops) sortedGeocodedStops.forEach { stop ->
                            val sLat = stop.latitude ?: return@forEach
                            val sLon = stop.longitude ?: return@forEach
                            val pt = projectGeo(sLat, sLon)
                            drawCircle(color = Color(0xFF0EA5E9), radius = 12f, center = pt)
                            drawCircle(color = Color.White, radius = 5f, center = pt)
                        }
                    } else if (targetPt != null) {
                        drawLine(
                            color = Color(0xFF4F46E5),
                            start = userPt,
                            end = targetPt,
                            strokeWidth = 6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                        )
                    }

                    if (!drops) targetPt?.let {
                        drawCircle(color = Color(0xFFEC4899), radius = 14f, center = it)
                    }
                    drawCircle(color = Color(0xFF2563EB), radius = 15f, center = userPt)
                    drawCircle(color = Color.White, radius = 6f, center = userPt)
                }

                // In glass every place is a drop of water that lies on the map.
                if (drops) BoxWithConstraints(Modifier.matchParentSize().clipToBounds()) {
                    val whole = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                    sortedGeocodedStops.forEachIndexed { i, stop ->
                        key(stop.id) { MapDrop({ onMap(stop.latitude ?: 0.0, stop.longitude ?: 0.0, whole) }, Color(0xFF0EA5E9), ground, i) }
                    }
                    if (lat != null && lon != null) MapDrop({ onMap(lat, lon, whole) }, Color(0xFFEC4899), ground, sortedGeocodedStops.size, large = true)
                }

                GlassOnMap(ground.takeIf { drops }) {
                    ExpressiveBadgeChip(
                        text = "${if (userLoc.isLiveGps) strings.extra.modalHudGpsPermGranted else strings.extra.modalMapCenterBtn} · Z$safeZoom",
                        glyph = if (userLoc.isLiveGps) "sync" else "pin",
                        color = if (userLoc.isLiveGps) tokens.successColor else tokens.warningColor,
                        selected = true,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                    )

                    Column(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpressiveGlassIconButton(
                            onClick = { zoom = (zoom + 1).coerceAtMost(17) },
                            enabled = safeZoom < 17,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp).testTag("map_zoom_in_button")
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = v70.mapZoomInDesc, tint = MaterialTheme.colorScheme.primary)
                        }
                        ExpressiveGlassIconButton(
                            onClick = { zoom = (zoom - 1).coerceAtLeast(11) },
                            enabled = safeZoom > 11,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp).testTag("map_zoom_out_button")
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = v70.mapZoomOutDesc, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            LiquidGlassCard(cornerRadius = 22.dp) {
                Text(userLoc.addressName, style = MaterialTheme.typography.titleSmall)
                Text(
                    strings.toolsGames.mapCoordsFmt.fmt(centerLat, centerLon) +
                        (distToDestKm?.let { " · ${strings.extra.modalHudDistanceKmFmt.fmt(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTonalButton(
                    text = strings.toolsGames.mapGpsRefreshBtn,
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        followGps = true
                        centerLat = userLoc.latitude
                        centerLon = userLoc.longitude
                        controller.refreshLocation()
                    },
                    modifier = Modifier.weight(1f)
                )
                ExpressiveTonalButton(
                    text = v70.resolveCoordsBtn,
                    icon = Icons.Default.Route,
                    onClick = { controller.resolveTimelineCoordinatesForPlan() },
                    modifier = Modifier.weight(1f).testTag("map_resolve_route_button")
                )
                ExpressiveGradientButton(
                    text = strings.extra.modalMapOpenExternalNavBtn,
                    icon = Icons.Default.Navigation,
                    onClick = {
                        val destQuery = state.activePlan?.destinations ?: strings.extra.modalWikiDefaultQuery
                        if (!controller.launchExternalMapNavigation(centerLat, centerLon, destQuery, turnByTurn = false)) {
                            controller.showToast(strings.toolsGames.hudNoNavApp)
                        }
                    },
                    modifier = Modifier.weight(1.1f)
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
                            controller.searchNearbyPois(key)
                        }
                    )
                }
            }

            ExpressiveTonalButton(
                text = strings.toolsGames.mapOsmTitle,
                icon = Icons.Default.Search,
                onClick = { controller.searchNearbyPois(poiCategory) },
                modifier = Modifier.fillMaxWidth()
            )

            pois.take(8).forEach { poi ->
                val dKm = TravelGeoMath.calculateDistanceKm(centerLat, centerLon, poi.latitude, poi.longitude)
                LiquidGlassCard(cornerRadius = 20.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${poi.name} [${strings.localizeOsmCategory(poi.category)}]", style = MaterialTheme.typography.titleSmall)
                        Text("${poi.addressOrNote} (${strings.extra.modalHudDistanceKmFmt.fmt(dKm)})", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveActionChip(
                                text = v70.mapAddToDayBtn.fmt(1),
                                glyph = "calendar",
                                color = MaterialTheme.colorScheme.primary,
                                selected = true,
                                onClick = { controller.addPoiFromMapToTrip(poi, day = TripDay.current(state.activePlan, state.timeline) ?: 1, addToItinerary = true) },
                                modifier = Modifier.testTag("map_poi_add_day_${poi.name}")
                            )
                            ExpressiveActionChip(
                                text = v70.mapAddToWishBtn,
                                onClick = { controller.addPoiFromMapToTrip(poi, day = TripDay.current(state.activePlan, state.timeline) ?: 1, addToItinerary = false) },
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

