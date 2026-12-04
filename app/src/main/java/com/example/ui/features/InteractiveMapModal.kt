package com.example.ui.features

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeOsmCategory
import com.example.service.LocationService
import com.example.service.OfficialTravelApisService
import com.example.ui.viewmodel.TravelViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveMapModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val pois by viewModel.nearbyPois.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var centerLat by remember { mutableDoubleStateOf(userLoc.latitude) }
    var centerLon by remember { mutableDoubleStateOf(userLoc.longitude) }
    var destLat by remember { mutableStateOf<Double?>(null) }
    var destLon by remember { mutableStateOf<Double?>(null) }
    var poiCategory by remember { mutableStateOf("all") }
    var followGps by remember { mutableStateOf(false) }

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
            OfficialTravelApisService.geocodePlaceNominatim(destName, strings.language).onSuccess { (lat, lon) ->
                destLat = lat
                destLon = lon
                if (!userLoc.isLiveGps) {
                    centerLat = lat
                    centerLon = lon
                }
            }
        }
    }

    val zoom = 14
    val n = 1 shl zoom
    val safeLat = centerLat.coerceIn(-85.0, 85.0)
    val safeLon = centerLon.coerceIn(-180.0, 180.0)
    val xTile = floor((safeLon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
    val latRad = safeLat * PI / 180.0
    val yTile = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)

    val lat = destLat
    val lon = destLon
    val distToDestKm = if (lat != null && lon != null) {
        LocationService.calculateDistanceKm(centerLat, centerLon, lat, lon)
    } else null

    ExpressiveDialogShell(
        title = strings.toolsGames.mapTitle,
        subtitle = strings.toolsGames.mapSub,
        emoji = "map",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        OsmTileImage(xTile, yTile, zoom, Modifier.weight(1f).fillMaxSize())
                        OsmTileImage((xTile + 1).coerceAtMost(n - 1), yTile, zoom, Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        OsmTileImage(xTile, (yTile + 1).coerceAtMost(n - 1), zoom, Modifier.weight(1f).fillMaxSize())
                        OsmTileImage((xTile + 1).coerceAtMost(n - 1), (yTile + 1).coerceAtMost(n - 1), zoom, Modifier.weight(1f).fillMaxSize())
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
                    val userPt = Offset(size.width * 0.42f, size.height * 0.50f)
                    val targetPt = Offset(size.width * 0.72f, size.height * 0.36f)
                    if (destLat != null) {
                        drawLine(
                            color = Color(0xFF4F46E5),
                            start = userPt,
                            end = targetPt,
                            strokeWidth = 6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                        )
                        drawCircle(color = Color(0xFFEC4899), radius = 14f, center = targetPt)
                    }
                    drawCircle(color = Color(0xFF2563EB), radius = 16f, center = userPt)
                    drawCircle(color = Color.White, radius = 7f, center = userPt)
                }

                ExpressiveBadgeChip(
                    text = if (userLoc.isLiveGps) strings.extra.modalHudGpsPermGranted else strings.extra.modalMapCenterBtn,
                    glyph = if (userLoc.isLiveGps) "sync" else "pin",
                    color = if (userLoc.isLiveGps) tokens.successColor else tokens.warningColor,
                    selected = true,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
            }

            LiquidGlassCard(cornerRadius = 22.dp) {
                Text(userLoc.addressName, style = MaterialTheme.typography.titleSmall)
                Text(
                    strings.toolsGames.mapCoordsFmt.format(centerLat, centerLon) +
                        (distToDestKm?.let { " · ${strings.extra.modalHudDistanceKmFmt.format(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    strings.extra.modalMapOsmAttribution,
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
                        viewModel.refreshLocation()
                    },
                    modifier = Modifier.weight(1f)
                )
                ExpressiveGradientButton(
                    text = strings.extra.modalMapOpenExternalNavBtn,
                    icon = Icons.Default.Navigation,
                    onClick = {
                        val destQuery = Uri.encode(state.activePlan?.destinations ?: strings.extra.modalWikiDefaultQuery)
                        runCatching {
                            val uri = Uri.parse("geo:$centerLat,$centerLon?q=$destQuery")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure {
                            viewModel.showToast(strings.toolsGames.hudNoNavApp)
                        }
                    },
                    modifier = Modifier.weight(1.2f)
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
                            viewModel.searchNearbyPois(key)
                        }
                    )
                }
            }

            ExpressiveTonalButton(
                text = strings.toolsGames.mapOsmTitle,
                icon = Icons.Default.Search,
                onClick = { viewModel.searchNearbyPois(poiCategory) },
                modifier = Modifier.fillMaxWidth()
            )

            pois.take(8).forEach { poi ->
                val dKm = LocationService.calculateDistanceKm(centerLat, centerLon, poi.latitude, poi.longitude)
                LiquidGlassCard(cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${poi.name} [${strings.localizeOsmCategory(poi.category)}]", style = MaterialTheme.typography.titleSmall)
                            Text("${poi.addressOrNote} (${strings.extra.modalHudDistanceKmFmt.format(dKm)})", style = MaterialTheme.typography.bodySmall)
                        }
                        ExpressiveBadgeChip(strings.itinerary.addToWishBtn, onClick = {
                            viewModel.addWishPlace(poi.name, "観光", state.activePlan?.destinations ?: "", 3, poi.addressOrNote)
                            viewModel.showToast(strings.extra.modalCrowdAddedToastFmt.format(poi.name))
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun OsmTileImage(x: Int, y: Int, z: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val request = remember(x, y, z) {
        ImageRequest.Builder(context)
            .data("https://tile.openstreetmap.org/$z/$x/$y.png")
            .addHeader("User-Agent", "FamilyTravelPlanner/6.0 (Android Compose)")
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = strings.toolsGames.mapTitle,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
