package com.example.ui.features

import com.example.core.designsystem.styleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.rememberPlatformRotationSensor

@Composable
fun VrPanoramaModal(onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val presets = remember(strings.language) {
        listOf(
            Triple(Panorama.LAKE_FUJI, strings.toolsGames.vrSceneFuji, "travel_mount"),
            Triple(Panorama.MILKY_WAY, strings.toolsGames.vrSceneStarry, "travel_fireworks"),
            Triple(Panorama.ATAMI, strings.toolsGames.vrSceneAtami, "travel_onsen"),
            Triple(Panorama.ARASHIYAMA, strings.toolsGames.vrSceneArashiyama, "travel_torii")
        )
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var cardboardStereo by remember { mutableStateOf(false) }
    var yawOffset by remember { mutableFloatStateOf(0f) }
    var pitchOffset by remember { mutableFloatStateOf(HORIZON_LOOK) }

    val (sensorOrient, hasGyro) = rememberPlatformRotationSensor(highRate = true)
    val sensorYaw = sensorOrient.first
    val sensorPitch = sensorOrient.second

    // What a scene is named after stands before one's eyes, whichever way one sits; from there the phone leads.
    var started by remember { mutableStateOf(false) }
    if (!started && sensorOrient != (0f to 0f)) {
        started = true
        yawOffset = -sensorYaw
        pitchOffset = HORIZON_LOOK - sensorPitch
    }
    val totalYaw = yawOffset + sensorYaw
    val scene = presets[selectedIndex.coerceIn(presets.indices)].first
    val totalPitch = (pitchOffset + sensorPitch).coerceIn(scene.ups)
    val seen by rememberUpdatedState(scene to sensorPitch)

    ExpressiveDialogShell(
        wide = true,
        title = strings.toolsGames.vrTitle,
        subtitle = if (hasGyro) strings.extra.modalVrTiltHint else strings.extra.modalVrManualDragHint,
        emoji = "vr_goggles",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEachIndexed { idx, (_, title, glyph) ->
                    ExpressiveBadgeChip(
                        text = title,
                        glyph = glyph,
                        selected = idx == selectedIndex,
                        onClick = { selectedIndex = idx },
                        modifier = Modifier.testTag("vr_preset_$idx")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(com.example.core.i18n.said("左右に分けて見る（VRゴーグル用）"), modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                ExpressiveGlassSwitch(
                    checked = cardboardStereo,
                    onCheckedChange = { cardboardStereo = it },
                    modifier = Modifier.testTag("vr_stereo_switch")
                )
            }

            val dragModifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(styleShape(26.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        // The world sticks to the finger.
                        val degree = size.height / PANORAMA_HEIGHT_DEGREES
                        yawOffset = (yawOffset - dragAmount.x / degree) % 360f
                        // Pulled on past the end, it would have to be pulled back as far before anything moves.
                        val (place, held) = seen
                        pitchOffset = (pitchOffset + held + dragAmount.y / degree).coerceIn(place.ups) - held
                    }
                }

            Box(modifier = dragModifier) {
                if (cardboardStereo) Row(modifier = Modifier.fillMaxSize()) {
                    Canvas(Modifier.weight(1f).fillMaxHeight()) { drawPanorama(scene, totalYaw - 1f, totalPitch) }
                    Canvas(Modifier.weight(1f).fillMaxHeight()) { drawPanorama(scene, totalYaw + 1f, totalPitch) }
                } else Canvas(Modifier.fillMaxSize()) { drawPanorama(scene, totalYaw, totalPitch) }
            }

            LiquidGlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${strings.toolsGames.vrAzimuthFmt.fmt((totalYaw % 360f + 360f) % 360f)} / ${totalPitch.formatDecimal(0)}°",
                        style = MaterialTheme.typography.bodySmall
                    )
                    ExpressiveActionChip(
                        text = strings.toolsGames.vrResetBtn,
                        onClick = { yawOffset = -sensorYaw; pitchOffset = HORIZON_LOOK - sensorPitch }
                    )
                }
            }
        }
    }
}

/** Slightly above the horizon, where there is as much to see of the sky as of the ground. */
private const val HORIZON_LOOK = 4f
