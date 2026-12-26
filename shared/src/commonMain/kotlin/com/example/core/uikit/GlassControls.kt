package com.example.core.uikit

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import kotlin.math.abs
import kotlin.math.tanh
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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.designsystem.LocalLiquidGlassTokens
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
import com.kyant.backdrop.isRuntimeShaderSupported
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

/**
 * The knob of pure glass: a drop. On its way the front runs ahead and the rest hangs on by a neck, and where it
 * stops the two run together again. [front] and [tail] are the left edges of the knob, from the left of the box.
 */
@Composable
private fun BoxScope.KnobDrop(track: Backdrop, width: Dp, height: Dp, room: Dp, press: () -> Float, front: Density.() -> Float, tail: Density.() -> Float) {
    val behind = LocalGlassBackdrop.current ?: return
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val above = 14.dp
    Box(Modifier.matchParentSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        Box(
            Modifier
                .gliding { Rect(-room.toPx(), -above.toPx(), (width + room).toPx(), (height + above).toPx()) }
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(behind, track),
                    shape = { RectangleShape },
                    effects = {
                        val p = press().coerceIn(0f, 1f)
                        val at = front()
                        // However quick it is, it stays one drop.
                        val apart = 26.dp.toPx().let { long -> long * tanh((tail() - at) / long) }
                        val far = abs(apart)
                        val wide = KNOB_WIDTH.toPx()
                        val high = KNOB_HEIGHT.toPx()
                        val scale = lerp(1f, 1.35f, p)
                        // The water that hangs behind is missing in front.
                        val less = 1f - 0.16f * (far / wide).coerceAtMost(1f)
                        val middle = Offset(at + wide / 2f, height.toPx() / 2f)
                        val shift = Offset(padding + room.toPx(), padding + above.toPx())
                        val drop = Rect(middle.x - wide * scale / 2f, middle.y - high * scale * less / 2f, middle.x + wide * scale / 2f, middle.y + high * scale * less / 2f).translate(shift)
                        val r = high * 0.36f * scale * (1f - 0.35f * (far / wide).coerceAtMost(1f))
                        val rear = if (far < 0.5f) Rect.Zero
                        else Rect(middle + shift + Offset(apart + if (apart > 0f) wide * scale / 2f - r else r - wide * scale / 2f, 0f), r)
                        goo(
                            a = drop, ra = drop.minDimension / 2f, b = rear, rb = r,
                            neck = 30.dp.toPx() * (far / 12.dp.toPx()).coerceAtMost(1f),
                            reach = (8.dp.toPx() * p).coerceAtLeast(1f), amount = 14.dp.toPx() * p, light = light(),
                            shine = 0.9f * p, line = 1.4.dp.toPx(), shade = if (dark) 0.30f else 0.20f, shadeReach = 8.dp.toPx(),
                            tint = Color.White.copy(alpha = 1f - 0.92f * p)
                        )
                    },
                    highlight = null,
                    shadow = null
                )
        )
    }
}

private val KNOB_WIDTH = 40.dp
private val KNOB_HEIGHT = 24.dp

/** What hangs behind a knob comes after it slowly. */
private val TAIL = spring<Float>(1f, 190f)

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
    val drop = isPureGlass() && isRuntimeShaderSupported()
    val tail = animateFloatAsState(pulled ?: if (checked) 1f else 0f, TAIL, label = "switch_tail")
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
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
        if (drop) KnobDrop(
            trackLayer, 64.dp, 28.dp, 14.dp, lensed,
            front = { lerp(2.dp.toPx(), 22.dp.toPx(), if (ltr) position.value else 1f - position.value) },
            tail = { lerp(2.dp.toPx(), 22.dp.toPx(), if (ltr) tail.value else 1f - tail.value) }
        ) else Box(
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
    val drop = isPureGlass() && isRuntimeShaderSupported()
    val share = remember(sliderState, width) { { (sliderState.value - valueRange.start) / width } }
    val tail = animateFloatAsState((current - valueRange.start) / width, TAIL, label = "slider_tail")
    val long = remember { FloatArray(1) }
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
            if (drop) Box(Modifier.size(KNOB_WIDTH, KNOB_HEIGHT)) {
                KnobDrop(
                    trackLayer, KNOB_WIDTH, KNOB_HEIGHT, 64.dp, { press.value },
                    front = { 0f },
                    tail = { (tail.value - share()) * (long[0] - KNOB_WIDTH.toPx()).coerceAtLeast(0f) * if (rtl) -1f else 1f }
                )
            }
            else Box(Modifier.glassKnob(trackLayer, { press.value.coerceIn(0f, 1f) }, speed).size(40.dp, 24.dp))
        },
        track = { state ->
            val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
            Box(
                Modifier
                    .layerBackdrop(trackLayer)
                    .onSizeChanged { long[0] = it.width.toFloat() }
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
