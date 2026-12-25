package com.example.core.uikit

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import kotlin.math.abs
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.SliderState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformPlayHaptic
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

/** A white knob at rest that turns into a clear lens over [track] while it is held. */
@Composable
private fun Modifier.glassKnob(track: Backdrop, press: () -> Float, speed: () -> Float, place: GraphicsLayerScope.() -> Unit = {}): Modifier {
    val behind = LocalGlassBackdrop.current ?: return this
    return drawBackdrop(
        backdrop = rememberCombinedBackdrop(behind, track),
        shape = { CircleShape },
        effects = {
            val p = press()
            blur(6.dp.toPx() * (1f - p))
            lens(8.dp.toPx() * p, 14.dp.toPx() * p, chromaticAberration = true)
        },
        highlight = { Highlight.Ambient.copy(alpha = press()) },
        shadow = { Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.18f)) },
        innerShadow = { InnerShadow(radius = 4.dp * press(), alpha = press()) },
        layerBlock = {
            place()
            val scale = lerp(1f, 1.35f, press())
            // Fast glass is drawn out along its way and grows thinner across it.
            val pull = (abs(speed()) * 0.05f).coerceAtMost(0.28f)
            scaleX = scale * (1f + pull)
            scaleY = scale * (1f - pull * 0.45f)
        },
        onDrawSurface = { drawRect(Color.White.copy(alpha = 1f - 0.92f * press())) }
    )
}

@Composable
internal fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
    enabled: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val dragged by source.collectIsDraggedAsState()
    val press = animateFloatAsState(if (pressed || dragged) 1f else 0f, knobSpring(), label = "switch_press")
    var pulled by remember { mutableStateOf<Float?>(null) }
    val position = animateFloatAsState(pulled ?: if (checked) 1f else 0f, knobSpring(), label = "switch_position")
    // The knob is a lens while it is held, and also all the way across after a quick tap.
    val lensed = {
        val x = position.value.coerceIn(0f, 1f)
        maxOf(press.value, 4f * x * (1f - x)).coerceIn(0f, 1f)
    }
    val speed = rememberSpeed(remember(position) { { position.value } })
    val track by animateColorAsState(
        if (checked) scheme.primary else scheme.outline.copy(alpha = 0.55f),
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "switch_track"
    )
    val trackLayer = rememberLayerBackdrop()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val travel = with(LocalDensity.current) { 20.dp.toPx() } * direction
    val change = { to: Boolean ->
        platformPlayHaptic("TICK")
        onCheckedChange(to)
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = change
            )
            // The knob can be pulled across as well; once it is, the tap above no longer counts.
            .draggable(
                state = rememberDraggableState { by -> pulled = ((pulled ?: 0f) + by / travel).coerceIn(0f, 1f) },
                orientation = Orientation.Horizontal,
                enabled = enabled,
                interactionSource = source,
                onDragStarted = { pulled = if (checked) 1f else 0f },
                onDragStopped = {
                    val on = (pulled ?: 0f) > 0.5f
                    pulled = null
                    if (on != checked) change(on)
                }
            )
            .platformClickableCursor(enabled = enabled)
            .alpha(if (enabled) 1f else 0.38f)
            .size(width = 64.dp, height = 28.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.layerBackdrop(trackLayer).clip(CircleShape).background(track).size(64.dp, 28.dp))
        Box(
            Modifier
                .glassKnob(trackLayer, lensed, speed) {
                    translationX = lerp(2.dp.toPx(), 22.dp.toPx(), position.value) * direction
                }
                .size(40.dp, 24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChangeFinished: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val dragged by source.collectIsDraggedAsState()
    val press = animateFloatAsState(if (pressed || dragged) 1f else 0f, knobSpring(), label = "slider_press")
    val trackLayer = rememberLayerBackdrop()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val inactive = scheme.outline.copy(alpha = 0.4f)
    val current = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val sliderState = remember(valueRange.start, valueRange.endInclusive) { SliderState(value = current, trackRange = valueRange) }
    SideEffect { sliderState.value = current }
    val width = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val speed = rememberSpeed(remember(sliderState) { { sliderState.value / width } })
    Slider(
        state = sliderState,
        onValueChange = onValueChange,
        onValueChangeFinished = {
            platformPlayHaptic("TICK")
            onValueChangeFinished?.invoke()
        },
        enabled = enabled,
        interactionSource = source,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .platformClickableCursor(enabled = enabled),
        thumb = {
            Box(Modifier.glassKnob(trackLayer, { press.value.coerceIn(0f, 1f) }, speed).size(40.dp, 24.dp))
        },
        track = { state ->
            val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
            Box(
                Modifier
                    .layerBackdrop(trackLayer)
                    .fillMaxWidth()
                    .height(8.dp)
                    .graphicsLayer { scaleX = if (rtl) -1f else 1f }
                    .drawBehind {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(inactive, cornerRadius = r)
                        val done = ((state.value - valueRange.start) / span).coerceIn(0f, 1f)
                        drawRoundRect(scheme.primary, size = Size(size.width * done, size.height), cornerRadius = r)
                    }
            )
        }
    )
}

/** Knobs of pure glass swing; mixed with other styles they keep the motion of those. */
@Composable
private fun knobSpring(): FiniteAnimationSpec<Float> = if (isPureGlass()) spring(0.48f, 360f) else MaterialTheme.motionScheme.fastSpatialSpec()
