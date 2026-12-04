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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveShapeMedallion
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.LocalAppStrings
import com.example.service.DeviceTelemetryAndAstronomyEngine
import com.example.service.MoonAndSkyReport
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.launch

@Composable
fun TelemetryAstronomyModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var telemetry by remember(strings.language) {
        mutableStateOf(DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context, strings.language))
    }
    var skyReport by remember { mutableStateOf<MoonAndSkyReport?>(null) }

    LaunchedEffect(userLoc.latitude, userLoc.longitude, strings.language) {
        skyReport = DeviceTelemetryAndAstronomyEngine.fetchSkyReport(userLoc.latitude, userLoc.longitude, strings.language)
    }

    ExpressiveDialogShell(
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                        if (telemetry.isCharging) "LIVE · AC" else "LIVE",
                        selected = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "${strings.toolsGames.astroBatteryFmt.format(telemetry.batteryPercent)} | ${strings.extra.modalAstroTempFmt.format(telemetry.batteryTempCelsius)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                ExpressiveWaveProgressBar(progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f), height = 12.dp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "${strings.toolsGames.astroNetworkLabel}: ${telemetry.networkLabel} (${"%.1f".format(telemetry.networkDownstreamMbps)} Mbps)",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "RAM: ${strings.extra.modalAstroMemoryFmt.format(telemetry.jvmUsedMb, telemetry.jvmMaxMb)} | Native: ${"%.1f".format(telemetry.nativeHeapMb)} MB",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    strings.extra.modalAstroStorageFmt.format(telemetry.internalFreeGb),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    strings.extra.modalAstroTrafficFmt.format(telemetry.rxTotalMb, telemetry.txTotalMb),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            skyReport?.let { sky ->
                LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        ExpressiveShapeMedallion(
                            emoji = sky.phaseEmoji,
                            polygon = MaterialShapes.Sunny,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strings.toolsGames.astroMoonSection, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${strings.toolsGames.astroMoonAgeFmt.format(sky.moonAgeDays, sky.illuminationPercent)} (${sky.phaseName})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        strings.extra.modalAstroSunTimesFmt.format(sky.sunriseTime, sky.sunsetTime),
                        style = MaterialTheme.typography.bodySmall
                    )
                    val cloudLabel = sky.cloudCoverPercent?.let { strings.extra.modalAstroCloudCoverFmt.format(it) }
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
                    telemetry = DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context, strings.language)
                    scope.launch {
                        skyReport = DeviceTelemetryAndAstronomyEngine.fetchSkyReport(userLoc.latitude, userLoc.longitude, strings.language)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
