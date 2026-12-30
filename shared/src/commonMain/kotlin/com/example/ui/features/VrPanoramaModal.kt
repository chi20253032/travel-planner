package com.example.ui.features

import com.example.core.designsystem.styleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class VrScenePreset(
    val title: String,
    val glyph: String,
    val skyColors: List<Color>,
    val mountainColor: Color,
    val accentColor: Color
)

@Composable
fun VrPanoramaModal(onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val presets = remember(strings.language) {
        listOf(
            VrScenePreset(strings.toolsGames.vrSceneFuji, "travel_mount", listOf(Color(0xFF1E1B4B), Color(0xFFEA580C), Color(0xFFFDE68A)), Color(0xFF1E293B), Color(0xFF38BDF8)),
            VrScenePreset(strings.toolsGames.vrSceneStarry, "travel_fireworks", listOf(Color(0xFF020617), Color(0xFF312E81), Color(0xFF4C1D95)), Color(0xFF0F172A), Color(0xFFF472B6)),
            VrScenePreset(strings.toolsGames.vrSceneAtami, "travel_onsen", listOf(Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFFBAE6FD)), Color(0xFF065F46), Color(0xFFFBBF24)),
            VrScenePreset(strings.toolsGames.vrSceneArashiyama, "travel_torii", listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFFA7F3D0)), Color(0xFF14532D), Color(0xFFFDE047))
        )
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var cardboardStereo by remember { mutableStateOf(false) }
    var yawOffset by remember { mutableFloatStateOf(0f) }
    var pitchOffset by remember { mutableFloatStateOf(0f) }

    val (sensorOrient, hasGyro) = rememberPlatformRotationSensor(highRate = true)
    val sensorYaw = sensorOrient.first
    val sensorPitch = sensorOrient.second

    val totalYaw = yawOffset + sensorYaw
    val totalPitch = (pitchOffset + sensorPitch).coerceIn(-45f, 45f)
    val scene = presets[selectedIndex.coerceIn(presets.indices)]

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
                presets.forEachIndexed { idx, p ->
                    ExpressiveBadgeChip(
                        text = p.title,
                        glyph = p.glyph,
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
                .height(270.dp)
                .clip(styleShape(26.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yawOffset = (yawOffset - dragAmount.x * 0.35f) % 360f
                        pitchOffset = (pitchOffset + dragAmount.y * 0.25f).coerceIn(-45f, 45f)
                    }
                }

            Box(modifier = dragModifier) {
                if (cardboardStereo) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        VrEyeCanvas(scene, totalYaw - 2f, totalPitch, Modifier.weight(1f).fillMaxSize())
                        VrEyeCanvas(scene, totalYaw + 2f, totalPitch, Modifier.weight(1f).fillMaxSize())
                    }
                } else {
                    VrEyeCanvas(scene, totalYaw, totalPitch, Modifier.fillMaxSize())
                }
            }

            LiquidGlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${strings.toolsGames.vrAzimuthFmt.fmt((totalYaw + 360f) % 360f)} / ${totalPitch.formatDecimal(0)}°",
                        style = MaterialTheme.typography.bodySmall
                    )
                    ExpressiveActionChip(
                        text = strings.toolsGames.vrResetBtn,
                        onClick = { yawOffset = -sensorYaw; pitchOffset = -sensorPitch }
                    )
                }
            }
        }
    }
}

@Composable
private fun VrEyeCanvas(
    scene: VrScenePreset,
    yawDeg: Float,
    pitchDeg: Float,
    modifier: Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 2f || size.height <= 2f) return@Canvas
        val horizonY = (size.height * (0.55f + pitchDeg / 140f)).coerceIn(4f, size.height - 4f)
        drawRect(Brush.verticalGradient(scene.skyColors))

        val shift = ((yawDeg % 360f) / 360f) * size.width
        val skySpan = (horizonY * 0.65f).coerceAtLeast(1f)
        for (i in 0..14) {
            val px = ((i * 97f - shift) % size.width + size.width) % size.width
            val py = (horizonY * 0.18f) + ((i * 53f) % skySpan)
            drawCircle(
                color = if (i % 3 == 0) scene.accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.7f),
                radius = if (i % 4 == 0) 8f else 4f,
                center = Offset(px, py)
            )
        }

        val mountainPath = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, horizonY)
            val steps = 16
            for (s in 0..steps) {
                val x = size.width * s / steps
                val angle = (yawDeg + s * 22.5) * PI / 180.0
                val peak = (sin(angle * 2.0) * 44.0 + cos(angle * 3.0) * 24.0).toFloat()
                lineTo(x, horizonY - abs(peak))
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(mountainPath, color = scene.mountainColor)

        drawRect(
            brush = Brush.verticalGradient(
                listOf(scene.accentColor.copy(alpha = 0.25f), scene.mountainColor.copy(alpha = 0.92f)),
                startY = horizonY,
                endY = maxOf(horizonY + 1f, size.height)
            ),
            topLeft = Offset(0f, horizonY)
        )
    }
}
