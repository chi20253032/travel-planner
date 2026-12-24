package com.example.core.uikit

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
private fun Modifier.glassKnob(track: Backdrop, press: () -> Float, place: GraphicsLayerScope.() -> Unit = {}): Modifier {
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
            scaleX = scale
            scaleY = scale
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
    val press = animateFloatAsState(if (pressed) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "switch_press")
    val position = animateFloatAsState(if (checked) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "switch_position")
    val track by animateColorAsState(
        if (checked) scheme.primary else scheme.outline.copy(alpha = 0.55f),
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "switch_track"
    )
    val trackLayer = rememberLayerBackdrop()
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    platformPlayHaptic("TICK")
                    onCheckedChange(it)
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
                .glassKnob(trackLayer, { press.value.coerceIn(0f, 1f) }) {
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
    val press = animateFloatAsState(if (pressed || dragged) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "slider_press")
    val trackLayer = rememberLayerBackdrop()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val inactive = scheme.outline.copy(alpha = 0.4f)
    val current = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val sliderState = remember(valueRange.start, valueRange.endInclusive) { SliderState(value = current, trackRange = valueRange) }
    SideEffect { sliderState.value = current }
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
            Box(Modifier.glassKnob(trackLayer, { press.value.coerceIn(0f, 1f) }).size(40.dp, 24.dp))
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
