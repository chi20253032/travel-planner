package com.example.ui.features

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.data.catalog.TravelCatalogs
import com.example.service.LocationService
import com.example.ui.viewmodel.TravelViewModel
import kotlin.math.roundToInt

@Composable
fun CrowdGuardianModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var selectedSpotId by remember { mutableStateOf(TravelCatalogs.defaultCrowdRendezvousSpots.first().id) }
    var customSpotName by remember { mutableStateOf("") }
    var sosAudioActive by remember { mutableStateOf(false) }
    var strobeActive by remember { mutableStateOf(false) }

    val allSpots = remember(state.prefs.customRendezvousSpots, strings.language) {
        state.prefs.customRendezvousSpots + CatalogTranslationsC.localizedRendezvousSpots(
            TravelCatalogs.defaultCrowdRendezvousSpots,
            strings.language
        )
    }
    val currentSpot = allSpots.find { it.id == selectedSpotId } ?: allSpots.first()

    // Real Network Congestion Check
    var netLabel by remember(strings.language) { mutableStateOf(strings.services.syncInProgress) }
    var netGlyph by remember { mutableStateOf("sync") }
    var netColor by remember { mutableStateOf(tokens.warningColor) }
    LaunchedEffect(strings.language) {
        val cap = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.getNetworkCapabilities(cm.activeNetwork)
        }.getOrNull()
        when {
            cap == null -> {
                netLabel = strings.extra.netOfflineChip
                netGlyph = "alert_red"
                netColor = tokens.dangerColor
            }
            !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> {
                netLabel = strings.extra.netCellularSlowChip
                netGlyph = "warn_amber"
                netColor = tokens.warningColor
            }
            else -> {
                netLabel = strings.extra.netCellularOkChip
                netGlyph = "check_green"
                netColor = tokens.successColor
            }
        }
    }

    // Real Magnetic/Rotation Vector Compass Sensor
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val sm = runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
        val rot = runCatching { sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }.getOrNull()
        if (sm == null || rot == null) {
            hasSensor = false
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                val rMat = FloatArray(9)
                val orient = FloatArray(3)
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                        runCatching {
                            SensorManager.getRotationMatrixFromVector(rMat, event.values)
                            SensorManager.getOrientation(rMat, orient)
                            val deg = Math.toDegrees(orient[0].toDouble()).toFloat()
                            deviceAzimuth = (deg + 360f) % 360f
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            runCatching { sm.registerListener(listener, rot, SensorManager.SENSOR_DELAY_UI) }
                .onFailure { hasSensor = false }
            onDispose { runCatching { sm.unregisterListener(listener) } }
        }
    }

    // Real ToneGenerator SOS Whistle
    DisposableEffect(sosAudioActive) {
        var tone: ToneGenerator? = null
        if (sosAudioActive) {
            tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100) }.getOrNull()
            tone?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 4500)
        }
        onDispose {
            runCatching {
                tone?.stopTone()
                tone?.release()
            }
        }
    }

    val distanceKm = LocationService.calculateDistanceKm(
        userLoc.latitude, userLoc.longitude,
        currentSpot.latitude, currentSpot.longitude
    )
    val bearingToTarget = LocationService.calculateBearingDegrees(
        userLoc.latitude, userLoc.longitude,
        currentSpot.latitude, currentSpot.longitude
    )
    val relativeAngle = (bearingToTarget - deviceAzimuth + 360f) % 360f

    val strobeAnim = rememberInfiniteTransition(label = "sos_strobe")
    val strobeColor by strobeAnim.animateColor(
        initialValue = Color.White,
        targetValue = Color(0xFFFF1744),
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
        label = "strobe_color"
    )

    ExpressiveDialogShell(
        title = strings.toolsGames.crowdTitle,
        subtitle = strings.toolsGames.crowdSub,
        emoji = "shield",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 590.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (strobeActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(strobeColor)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    CustomGlyphIcon(glyph = "flashlight", size = 28.dp, tintOverride = Color.Black)
                    Text(strings.care.sirenActiveBadge, color = Color.Black, style = MaterialTheme.typography.titleMedium)
                }
            }

            ExpressiveBadgeChip(netLabel, glyph = netGlyph, color = netColor, selected = true)

            // Spot Selector
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allSpots.forEach { spot ->
                    ExpressiveBadgeChip(
                        text = spot.name.take(14),
                        glyph = spot.iconEmoji,
                        selected = spot.id == selectedSpotId,
                        onClick = {
                            selectedSpotId = spot.id
                            AppHapticsManager.play(context, HapticPattern.TICK)
                        }
                    )
                }
            }

            // Hardware Compass Radar
            LiquidGlassCard(cornerRadius = 26.dp, strong = true) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomGlyphIcon(glyph = currentSpot.iconEmoji, size = 22.dp)
                        Text(currentSpot.name, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "${strings.extra.modalHudDistanceKmFmt.format(distanceKm)} (${(distanceKm * 1000).roundToInt()} m) · ${strings.toolsGames.vrAzimuthFmt.format(bearingToTarget)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.width <= 2f || size.height <= 2f) return@Canvas
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(Color(0xFF6366F1).copy(alpha = 0.14f), radius = size.minDimension / 2f)
                            drawCircle(Color(0xFF6366F1).copy(alpha = 0.30f), radius = size.minDimension / 3f, style = Stroke(3f))
                            rotate(degrees = relativeAngle, pivot = c) {
                                drawLine(
                                    color = Color(0xFFEF4444),
                                    start = c,
                                    end = Offset(c.x, 14f),
                                    strokeWidth = 10f
                                )
                                drawCircle(Color(0xFFEF4444), radius = 12f, center = Offset(c.x, 16f))
                            }
                            drawCircle(Color(0xFF3B82F6), radius = 10f, center = c)
                        }
                    }
                    Text(
                        text = if (hasSensor) strings.toolsGames.vrSensorBadge else strings.toolsGames.vrSensorWaiting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(currentSpot.note, style = MaterialTheme.typography.bodySmall)
                }
            }

            // Save Current GPS as Custom Rendezvous Point
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customSpotName,
                    onValueChange = { customSpotName = it },
                    label = { Text(strings.toolsGames.crowdCustomNameHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                ExpressiveTonalButton(
                    text = strings.save,
                    icon = Icons.Default.AddLocationAlt,
                    onClick = {
                        if (customSpotName.isNotBlank()) {
                            viewModel.addCustomRendezvousSpot(
                                customSpotName,
                                userLoc.latitude,
                                userLoc.longitude,
                                strings.services.defaultCustomSpotNote
                            )
                            customSpotName = ""
                        } else {
                            viewModel.showToast(strings.toolsGames.crowdCustomNameHint)
                        }
                    }
                )
            }

            // Emergency SOS Whistle & Strobe & GPS Refresh
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveGradientButton(
                    text = if (sosAudioActive) strings.care.emergencySirenStop else strings.care.whistleBtn,
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    gradientColors = listOf(tokens.dangerColor, tokens.warningColor),
                    onClick = {
                        sosAudioActive = !sosAudioActive
                        AppHapticsManager.play(context, HapticPattern.HEAVY)
                    },
                    modifier = Modifier.weight(1f)
                )
                ExpressiveTonalButton(
                    text = if (strobeActive) strings.care.flashOff else strings.care.flashOn,
                    icon = Icons.Default.FlashlightOn,
                    tint = tokens.warningColor,
                    onClick = {
                        strobeActive = !strobeActive
                        AppHapticsManager.play(context, HapticPattern.WARNING)
                    }
                )
                ExpressiveTonalButton(
                    text = strings.toolsGames.mapGpsRefreshBtn,
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        AppHapticsManager.play(context, HapticPattern.TICK)
                        viewModel.refreshLocation()
                    }
                )
            }
        }
    }
}
