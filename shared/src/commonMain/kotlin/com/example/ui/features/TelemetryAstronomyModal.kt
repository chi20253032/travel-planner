package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveShapeMedallion
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.platformCollectDeviceTelemetry
import com.example.service.MoonAndSkyReport
import com.example.service.SharedAstronomyEngine
import com.example.domain.MeetingPlaces
import com.example.domain.TripDay
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

@Composable
fun TelemetryAstronomyModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val userLoc by controller.userLocation.collectAsState()
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var telemetry by remember(strings.language) {
        mutableStateOf(platformCollectDeviceTelemetry(strings.language))
    }
    var skyReport by remember { mutableStateOf<MoonAndSkyReport?>(null) }

    // Without a position it is the sky over the trip.
    val place = if (userLoc.isLiveGps) null else MeetingPlaces.ofTrip(state.timeline, TripDay.current(state.activePlan, state.timeline)).firstOrNull()
    val lat = place?.latitude ?: userLoc.latitude
    val lon = place?.longitude ?: userLoc.longitude
    LaunchedEffect(lat, lon, strings.language) {
        skyReport = SharedAstronomyEngine.fetchSkyReport(lat, lon, strings.language)
    }

    ExpressiveDialogShell(
        wide = true,
        title = strings.toolsGames.astroTitle,
        subtitle = strings.toolsGames.astroSub,
        emoji = "telescope",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 570.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveCircularWavyProgress(
                            progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f),
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        CustomGlyphIcon(glyph = "device", size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.toolsGames.astroDeviceSection, style = MaterialTheme.typography.titleMedium)
                    }
                    ExpressiveBadgeChip(
                        com.example.core.i18n.said(if (telemetry.isCharging) "充電中" else "今の様子"),
                        selected = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "${strings.toolsGames.astroBatteryFmt.fmt(telemetry.batteryPercent)} | ${strings.extra.modalAstroTempFmt.fmt(telemetry.batteryTempCelsius)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                ExpressiveWaveProgressBar(progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f), height = 12.dp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "${strings.toolsGames.astroNetworkLabel}: ${telemetry.networkLabel} (${telemetry.networkDownstreamMbps.formatDecimal(1)} Mbps)",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "${com.example.core.i18n.said("アプリが使うメモリー")}: ${strings.extra.modalAstroMemoryFmt.fmt(telemetry.jvmUsedMb, telemetry.jvmMaxMb)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    strings.extra.modalAstroStorageFmt.fmt(telemetry.internalFreeGb),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    strings.extra.modalAstroTrafficFmt.fmt(telemetry.rxTotalMb, telemetry.txTotalMb),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            skyReport?.let { sky ->
                LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveShapeMedallion(
                            emoji = sky.phaseEmoji,
                            lobes = 12,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strings.toolsGames.astroMoonSection, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${strings.toolsGames.astroMoonAgeFmt.fmt(sky.moonAgeDays, sky.illuminationPercent)} (${sky.phaseName})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        strings.extra.modalAstroSunTimesFmt.fmt(sky.sunriseTime, sky.sunsetTime),
                        style = MaterialTheme.typography.bodySmall
                    )
                    val cloudLabel = sky.cloudCoverPercent?.let { strings.extra.modalAstroCloudCoverFmt.fmt(it) }
                        ?: strings.services.networkOffline
                    Text(
                        "$cloudLabel | ${strings.toolsGames.astroStargazingScore}: ${sky.stargazingScore}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            ExpressiveTonalButton(
                text = strings.collab.diagnosticsTitle,
                icon = Icons.Default.Refresh,
                onClick = {
                    telemetry = platformCollectDeviceTelemetry(strings.language)
                    scope.launch {
                        skyReport = SharedAstronomyEngine.fetchSkyReport(lat, lon, strings.language)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
