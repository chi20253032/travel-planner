package com.example.ui.features

import com.example.domain.asPlace
import com.example.core.designsystem.titleWeight
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.CatalogTranslationsHud
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.rememberPlatformTtsPlayer
import com.example.service.SharedTravelApisService
import com.example.service.TravelGeoMath
import com.example.domain.TripDay
import com.example.ui.state.TravelPlannerController
import kotlin.math.roundToInt

@Composable
fun DriverHudModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val userLoc by controller.userLocation.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var destLat by remember { mutableStateOf<Double?>(null) }
    var destLon by remember { mutableStateOf<Double?>(null) }
    val tts = rememberPlatformTtsPlayer(
        language = strings.language,
        onError = { controller.showToast(it) }
    )

    LaunchedEffect(state.activePlan?.destinations, strings.language) {
        val dest = state.activePlan?.destinations.asPlace()
        if (dest.isNotBlank()) {
            SharedTravelApisService.geocodePlaceNominatim(dest, strings.language).onSuccess { (lat, lon) ->
                destLat = lat
                destLon = lon
            }
        }
    }

    // Worked out here and not taken from the report, which is as old as the last change to the trip.
    val clock = rememberTripClock()
    FollowLocation(controller)
    val nextEvent = remember(state.activePlan, state.timeline, clock) { TripDay.upcoming(state.activePlan, state.timeline, clock.minutes) }
    // One drives to the next stop, where it is known, and only else to the town.
    val stop = nextEvent?.takeIf { it.latitude != null && it.longitude != null }
    val lat = stop?.latitude ?: destLat
    val lon = stop?.longitude ?: destLon
    val distKm = if (lat != null && lon != null && userLoc.isKnown) {
        TravelGeoMath.calculateDistanceKm(userLoc.latitude, userLoc.longitude, lat, lon)
    } else null
    val effectiveSpeedKmh = if (userLoc.isLiveGps && userLoc.speedKmh > 2f) userLoc.speedKmh else 0f
    val etaMin = if (distKm != null) {
        val refSpeed = when {
            effectiveSpeedKmh > 5f -> effectiveSpeedKmh.toDouble()
            // Not under way yet: in town, on country roads, on the motorway.
            distKm < 15 -> 25.0
            distKm < 80 -> 40.0
            else -> 75.0
        }
        ((distKm / refSpeed) * 60.0).roundToInt().coerceAtLeast(1)
    } else null

    ExpressiveDialogShell(
        wide = true,
        title = strings.toolsGames.hudTitle,
        subtitle = strings.toolsGames.hudSub,
        emoji = "travel_car",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(styleShape(26.dp))
                    .background(Color(0xFF090D16))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // The two stand side by side where there is room for both, and below each other otherwise.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column {
                        Text(strings.toolsGames.hudSpeedLabel, color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = if (userLoc.isLiveGps) "${effectiveSpeedKmh.roundToInt()} ${strings.extra.modalHudKmhUnit}" else strings.extra.locWaitingGps,
                            color = Color(0xFF38BDF8),
                            style = if (userLoc.isLiveGps) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(CatalogTranslationsHud.timeLabel(strings.language), color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = etaMin?.let { CatalogTranslationsHud.time(it, strings.language) } ?: "--",
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = titleWeight()
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomGlyphIcon(glyph = "pin", size = 16.dp)
                    Text(
                        text = userLoc.addressName,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomGlyphIcon(glyph = "bingo", size = 16.dp)
                    Text(
                        text = "${strings.extra.printMetaDest}: ${stop?.activity ?: state.activePlan?.destinations ?: strings.services.defaultPlanUnset}" +
                            (distKm?.let { " (${strings.extra.modalHudDistanceKmFmt.fmt(it)})" } ?: ""),
                        color = Color(0xFFCBD5E1),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            LiquidGlassCard(cornerRadius = 22.dp) {
                Text(strings.toolsGames.hudNextStopPrefix, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = nextEvent?.let { "${it.time} ${it.activity}" } ?: strings.toolsGames.hudNextNone,
                    style = MaterialTheme.typography.titleMedium
                )
                nextEvent?.note?.takeIf { it.isNotBlank() }?.let { noteText ->
                    Text(noteText, style = MaterialTheme.typography.bodySmall)
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTonalButton(
                    text = strings.toolsGames.mapGpsRefreshBtn,
                    icon = Icons.Default.MyLocation,
                    onClick = { controller.refreshLocation() }
                )
                ExpressiveTonalButton(
                    text = strings.toolsGames.hudReadNextBtn,
                    icon = Icons.Default.RecordVoiceOver,
                    tint = tokens.successColor,
                    onClick = {
                        val speechText = if (nextEvent != null) {
                            strings.extra.modalHudSpeakNextFmt.fmt(nextEvent.activity, nextEvent.time)
                        } else {
                            strings.extra.modalHudSpeakReady
                        }
                        if (!tts.isReady || !tts.speak(speechText, 1.0f)) {
                            controller.showToast(speechText)
                        }
                    }
                )
            }

            ExpressiveGradientButton(
                text = strings.toolsGames.hudOpenNavBtn,
                icon = Icons.Default.Navigation,
                onClick = {
                    val destQuery = if (stop != null) "" else state.activePlan?.destinations.asPlace()
                    if (destQuery.isEmpty() && (lat == null || lon == null)) controller.showToast("行き先がまだ決まっていません")
                    else if (!controller.launchExternalMapNavigation(lat ?: 0.0, lon ?: 0.0, destQuery, turnByTurn = true)) {
                        controller.showToast(strings.toolsGames.hudNoNavApp)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
