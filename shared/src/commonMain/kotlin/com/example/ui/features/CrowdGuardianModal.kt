package com.example.ui.features

import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.example.core.i18n.SaidText
import com.example.core.i18n.said
import com.example.domain.MeetingPlaces
import com.example.domain.TripDay
import com.example.core.designsystem.styleShape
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.PlatformEmergencyToneEffect
import com.example.core.platform.fmt
import com.example.core.platform.platformCheckNetworkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.core.platform.platformPlayHaptic
import com.example.core.platform.rememberPlatformRotationSensor
import com.example.data.catalog.TravelCatalogs
import com.example.service.TravelGeoMath
import com.example.ui.state.TravelPlannerController
import kotlin.math.roundToInt

@Composable
fun CrowdGuardianModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val userLoc by controller.userLocation.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var selectedSpotId by remember { mutableStateOf<String?>(null) }
    var customSpotName by remember { mutableStateOf("") }
    var sosAudioActive by remember { mutableStateOf(false) }
    var strobeActive by remember { mutableStateOf(false) }

    FollowLocation(controller)
    val own = state.prefs.customRendezvousSpots
    val allSpots = remember(own, state.timeline, state.activePlan, strings.language) {
        val known = MeetingPlaces.known(own, state.timeline, TripDay.current(state.activePlan, state.timeline))
        known + own.filterNot(MeetingPlaces::isKnown) + CatalogTranslationsC.localizedRendezvousSpots(
            TravelCatalogs.defaultCrowdRendezvousSpots,
            strings.language
        )
    }
    val currentSpot = allSpots.find { it.id == selectedSpotId } ?: allSpots.first()

    var netLabel by remember(strings.language) { mutableStateOf(strings.services.syncInProgress) }
    var netGlyph by remember { mutableStateOf("sync") }
    var netColor by remember { mutableStateOf(tokens.warningColor) }
    LaunchedEffect(strings.language) {
        val (label, glyph, statusKey) = withContext(Dispatchers.Default) { platformCheckNetworkStatus(strings.language) }
        netLabel = label
        netGlyph = glyph
        netColor = when (statusKey) {
            "danger" -> tokens.dangerColor
            "warn" -> tokens.warningColor
            else -> tokens.successColor
        }
    }

    val (orientPair, hasSensor) = rememberPlatformRotationSensor(highRate = false)
    val deviceAzimuth = (orientPair.first + 360f) % 360f

    PlatformEmergencyToneEffect(active = sosAudioActive)

    val known = MeetingPlaces.isKnown(currentSpot)
    // An arrow is only drawn where it is true: between a place that is known and a phone that knows where it is.
    val led = known && userLoc.isLiveGps
    fun keepHere(name: String) {
        if (!userLoc.isLiveGps) {
            controller.showToast(SaidText.say("今いる所がまだ分かりません。位置情報を許可して、もう一度押してください", strings.language))
            controller.refreshLocation()
            return
        }
        controller.addCustomRendezvousSpot(name, userLoc.latitude, userLoc.longitude, strings.services.defaultCustomSpotNote)
        // The newest stands first.
        selectedSpotId = null
        customSpotName = ""
    }
    val distanceKm = TravelGeoMath.calculateDistanceKm(
        userLoc.latitude, userLoc.longitude,
        currentSpot.latitude, currentSpot.longitude
    )
    val bearingToTarget = TravelGeoMath.calculateBearingDegrees(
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
                        .clip(styleShape(24.dp))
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

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allSpots.forEach { spot ->
                    ExpressiveBadgeChip(
                        text = if (spot.name.length > 18) spot.name.take(17) + "…" else spot.name,
                        glyph = spot.iconEmoji,
                        selected = spot.id == currentSpot.id,
                        onClick = {
                            selectedSpotId = spot.id
                            platformPlayHaptic("TICK")
                        }
                    )
                }
            }

            LiquidGlassCard(cornerRadius = 26.dp, strong = true) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomGlyphIcon(glyph = currentSpot.iconEmoji, size = 22.dp)
                        Text(currentSpot.name, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        when {
                            led -> (if (distanceKm < 1) "${(distanceKm * 1000).roundToInt()} m" else strings.extra.modalHudDistanceKmFmt.fmt(distanceKm)) +
                                " · ${strings.toolsGames.vrAzimuthFmt.fmt(bearingToTarget)}"
                            known -> said("今いる所がまだ分からないので、方向は出せません")
                            else -> said("この場所の位置はまだ登録されていません")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("meeting_says")
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.width <= 2f || size.height <= 2f) return@Canvas
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(Color(0xFF6366F1).copy(alpha = 0.14f), radius = size.minDimension / 2f)
                            drawCircle(Color(0xFF6366F1).copy(alpha = 0.30f), radius = size.minDimension / 3f, style = Stroke(3f))
                            if (led) rotate(degrees = relativeAngle, pivot = c) {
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
                    if (led) Text(
                        text = if (hasSensor) strings.toolsGames.vrSensorBadge else said("上が北です"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(currentSpot.note, style = MaterialTheme.typography.bodySmall)
                    FlowRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!known) {
                            ExpressiveTonalButton(
                                text = said("今いる所をここに登録する"), icon = Icons.Default.AddLocationAlt,
                                onClick = { keepHere(currentSpot.name) }, modifier = Modifier.testTag("meeting_here")
                            )
                        }
                        if (own.any { it.id == currentSpot.id }) {
                            ExpressiveTonalButton(
                                text = said("この場所を消す"), icon = Icons.Default.Delete, tint = tokens.dangerColor,
                                onClick = { controller.deleteRendezvousSpot(currentSpot.id); selectedSpotId = null },
                                modifier = Modifier.testTag("meeting_delete")
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val keepSpot: () -> Unit = {
                    if (customSpotName.isNotBlank()) {
                        keepHere(customSpotName)
                    } else {
                        controller.showToast(strings.toolsGames.crowdCustomNameHint)
                    }
                }
                ExpressiveGlassTextField(
                    value = customSpotName,
                    onValueChange = { customSpotName = it },
                    onEnter = keepSpot,
                    label = { Text(strings.toolsGames.crowdCustomNameHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ExpressiveTonalButton(
                    text = strings.save,
                    icon = Icons.Default.AddLocationAlt,
                    onClick = keepSpot
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveGradientButton(
                    text = if (sosAudioActive) strings.care.emergencySirenStop else strings.care.whistleBtn,
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    gradientColors = listOf(tokens.dangerColor, tokens.warningColor),
                    onClick = {
                        sosAudioActive = !sosAudioActive
                        platformPlayHaptic("HEAVY")
                    }
                )
                ExpressiveTonalButton(
                    text = if (strobeActive) strings.care.flashOff else strings.care.flashOn,
                    icon = Icons.Default.FlashlightOn,
                    tint = tokens.warningColor,
                    onClick = {
                        strobeActive = !strobeActive
                        platformPlayHaptic("WARNING")
                    }
                )
                ExpressiveTonalButton(
                    text = strings.toolsGames.mapGpsRefreshBtn,
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        platformPlayHaptic("TICK")
                        controller.refreshLocation()
                    }
                )
            }
        }
    }
}
