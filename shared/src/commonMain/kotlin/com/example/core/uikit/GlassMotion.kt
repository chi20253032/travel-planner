package com.example.core.uikit

import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.platform.platformPlayHaptic
import com.kyant.backdrop.BackdropEffectScope
import kotlinx.coroutines.Job
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.tanh

// The motion in this file is adapted from the catalog app of AndroidLiquidGlass
// (https://github.com/Kyant0/AndroidLiquidGlass), Copyright Kyant, Apache License 2.0.

/**
 * Follows a finger without taking the gesture away from clicks or scrolling, unless it [takes] what is
 * clearly a sideways pull.
 */
private suspend fun PointerInputScope.inspectDrag(
    takes: Boolean = false,
    onStart: (Offset) -> Unit,
    onEnd: (tapped: Boolean) -> Unit,
    onMove: (position: Offset, amount: Offset) -> Unit
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    onStart(down.position)
    var way = Offset.Zero
    var taken = !takes
    var tapped = false
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                tapped = true
                break
            }
            if (change.isConsumed) break
            val step = change.positionChange()
            way += step
            if (!taken && abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) taken = true
            if (!taken) continue
            onMove(change.position, step)
            if (takes) change.consume()
        }
    } finally {
        onEnd(tapped)
    }
}

/** Waits until a swelling has reached its full size, or for a quarter of a second at most. */
internal suspend fun swellFully(size: () -> Float) {
    val from = withFrameNanos { it }
    while (size() < 0.94f && withFrameNanos { it } - from < 250_000_000L) Unit
}

/** What was pressed last, so that a menu or dialog can come out of it. */
internal object PressedGlass {
    private var place: LayoutCoordinates? = null

    /** The glass itself, if it was glass. */
    var owner: GlassTouch? = null
        private set

    fun pressed(at: LayoutCoordinates?, by: GlassTouch? = null) {
        place = at
        owner = by
    }

    /** Where that lies on [stage], if the finger was on it at [touch]. */
    fun on(stage: LayoutCoordinates?, touch: Offset?): Rect? {
        val here = place?.takeIf { it.isAttached } ?: return null
        val root = stage?.takeIf { it.isAttached } ?: return null
        val bounds = runCatching { root.localBoundingBoxOf(here) }.getOrNull() ?: return null
        return bounds.takeIf { touch != null && it.inflate(2f).contains(touch) && it.width > 1f && it.height > 1f }
    }
}

/** Fast at first, then slower and slower, like a ring on water. */
internal val SPREADS = CubicBezierEasing(0.12f, 0.72f, 0.20f, 1f)

/** Glass that lights up under the finger, swells, wobbles, and gives way in the direction it is pulled. */
internal class GlassTouch(private val scope: CoroutineScope, private val quiet: Boolean = false, private val waves: Boolean = false) {
    private val wave = GlassWave()
    private val press = Animatable(0f, 0.001f)

    /** How far its light has run out from the finger. */
    private val spread = Animatable(0f, 0.001f)

    // Out of step, the way a drop swings: wide while it is low, and high while it is narrow.
    private val wide = Animatable(0f, 0.001f)
    private val high = Animatable(0f, 0.001f)
    private val at = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var start = Offset.Zero
    private var place: LayoutCoordinates? = null
    private var going: Job? = null
    private val shader = if (isRuntimeShaderSupported()) RuntimeShader(GLOW) else null

    val glow: Modifier = Modifier.drawWithContent {
        // Where other glass comes to what is pressed, it needs no light of its own.
        val p = press.value.coerceIn(0f, 1f) * if (quiet) 0.35f else 1f
        if (p > 0f) {
            if (shader != null) {
                drawRect(Color.White.copy(alpha = 0.05f * p), blendMode = BlendMode.Screen)
                shader.setFloatUniform("strength", (if (waves) 0.26f else 0.32f) * p)
                // The light runs out from the finger, quickly at first, and goes on doing so while it dies away.
                shader.setFloatUniform("radius", lerp(26.dp.toPx(), minOf(size.minDimension * 2.4f, size.maxDimension) + 70.dp.toPx(), spread.value))
                shader.setFloatUniform("water", if (waves && !quiet) 0.50f * p else 0f)
                shader.setFloatUniform("cell", 15.dp.toPx())
                shader.setFloatUniform("flow", spread.value)
                shader.setFloatUniform("position", at.value.x.coerceIn(0f, size.width), at.value.y.coerceIn(0f, size.height))
                // Screen, because glass that is bright already must not burn out to a white patch with a hard edge.
                drawRect(ShaderBrush(shader.asComposeShader()), blendMode = BlendMode.Screen)
            } else {
                drawRect(Brush.radialGradient(*fading(Color.White.copy(alpha = 0.3f * p)), center = at.value, radius = size.maxDimension * (0.3f + 0.9f * spread.value)), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    /** What is written on the glass moves with its surface. */
    val afloat: Modifier = if (!waves) Modifier else Modifier.drawWithCache {
        val layer = obtainGraphicsLayer()
        var ready = false
        onDrawWithContent {
            val effect = wave.effect(this, size, at.value, press.value.coerceIn(0f, 1f))
            // Android shows a layer that has just got an effect only one frame later; until then the words are drawn as they are.
            if (effect == null || !ready) drawContent()
            if (effect != null) {
                layer.renderEffect = effect
                layer.record { this@onDrawWithContent.drawContent() }
                words = layer
                drawLayer(layer)
            }
            ready = effect != null
        }
    }

    /** So does what is seen through it. */
    fun ripple(scope: BackdropEffectScope) = wave.bend(scope, at.value, press.value.coerceIn(0f, 1f))

    /** What is written on it, as it was when it was last pressed. */
    var words: GraphicsLayer? = null
        private set

    val pressed: Float get() = press.value

    /** How thick it is: pressed it spreads and gets thin, let go it draws together and is thicker than before for a moment. */
    val thickness: Float get() = (1f - 0.34f * wide.value).coerceIn(0.6f, 1.45f)

    /** True while the finger is down. */
    var held by mutableStateOf(false)
        private set
    var onPress: (() -> Unit)? = null

    /** Set while a dialog is made of this very glass: how far it has grown. */
    var lent: (() -> Float)? by mutableStateOf(null)

    /** Where it was touched last, or null before that. */
    val touched: Offset? get() = start.takeIf { it != Offset.Zero }

    val gesture: Modifier = Modifier.onPlaced { place = it }.pointerInput(this) {
        inspectDrag(
            onStart = {
                start = it
                PressedGlass.pressed(place, this@GlassTouch)
                held = true
                onPress?.invoke()
                if (waves) scope.launch { wave.start(it) }
                scope.launch {
                    // Light that is still there must not jump back to a point.
                    spread.snapTo(if (press.value < 0.05f) 0f else minOf(spread.value, 0.4f))
                    spread.animateTo(1f, tween(1100, easing = SPREADS))
                }
                going?.cancel()
                going = scope.launch {
                    launch { at.snapTo(it) }
                    launch { press.animateTo(1f, spring(0.7f, 520f, 0.001f)) }
                    launch { wide.animateTo(1f, spring(0.48f, 560f, 0.001f)) }
                    high.animateTo(1f, spring(0.52f, 430f, 0.001f))
                }
            },
            onEnd = { tapped ->
                val swelling = going
                held = false
                if (!tapped && waves) platformPlayHaptic("DROP")
                going = scope.launch {
                    // However short a tap is, the glass swells fully once before it swings back.
                    if (tapped) swellFully { minOf(wide.value, high.value) }
                    // Let go after a while, the surface falls back and rings once more.
                    else if (waves) scope.launch { wave.start(at.value) }
                    swelling?.cancel()
                    launch { press.animateTo(0f, spring(1f, 170f, 0.001f)) }
                    launch { at.animateTo(start, spring(0.42f, 260f, Offset.VisibilityThreshold)) }
                    launch { wide.animateTo(0f, spring(0.24f, 300f, 0.001f)) }
                    high.animateTo(0f, spring(0.30f, 210f, 0.001f))
                }
            },
            onMove = { position, step ->
                scope.launch { at.snapTo(position) }
                // A finger that is drawn through the water throws waves, the quicker the higher.
                val quick = step.getDistance() / 14.dp.toPx()
                if (waves && quick > 0.25f && wave.ready) scope.launch { wave.start(position, 0.30f + 0.85f * tanh(quick * 0.7f)) }
            }
        )
    }

    val stretch: GraphicsLayerScope.() -> Unit = {
        if (size.minDimension > 0f) {
            val offset = at.value - start
            // Small glass swells more than a whole card does.
            val by = lerp(9.dp.toPx(), 5.dp.toPx(), ((size.height - 56.dp.toPx()) / 120.dp.toPx()).coerceIn(0f, 1f))
            val reach = size.minDimension
            translationX = reach * tanh(0.07f * offset.x / reach)
            translationY = reach * tanh(0.07f * offset.y / reach)
            val pullX = 14.dp.toPx() * tanh(abs(offset.x) / 160.dp.toPx())
            val pullY = 14.dp.toPx() * tanh(abs(offset.y) / 160.dp.toPx())
            // Drawn out one way, it gets thinner the other.
            scaleX = (1f + (by * 1.3f * wide.value + pullX - pullY * 0.45f) / size.width).coerceIn(0.8f, 1.3f)
            scaleY = (1f + (by * high.value + pullY - pullX * 0.45f) / size.height).coerceIn(0.8f, 1.3f)
            alpha = 1f - ((lent?.invoke() ?: 0f) * 40f).coerceIn(0f, 1f)
        }
    }
}

/** A value that is dragged with a spring, and how far the thing being dragged is pressed and stretched. */
internal class GlassDrag(
    private val scope: CoroutineScope,
    initial: Float,
    private val last: Float,
    private val pressedScale: Float,
    private val takesGesture: Boolean = false,
    /** Drawn out between where it goes and where it comes from, like a drop, instead of moving in one piece. */
    private val flows: Boolean = false,
    private val onMove: GlassDrag.(amount: Offset) -> Unit,
    private val onStop: GlassDrag.() -> Unit
) {
    private val position = Animatable(initial, 0.001f)
    private val rear = Animatable(initial, 0.001f)
    private val pressed = Animatable(0f, 0.001f)
    private val stretchX = Animatable(1f, 0.001f)
    private val stretchY = Animatable(1f, 0.001f)

    val value: Float get() = position.value
    /** Where its rear end still is. */
    val tail: Float get() = if (flows) rear.value else position.value
    val target: Float get() = position.targetValue
    val press: Float get() = pressed.value.coerceIn(0f, 1f)
    val scaleX: Float get() = stretchX.value
    val scaleY: Float get() = stretchY.value
    
    /** Lengths of the whole way per second, on a pull and on a glide alike. */
    val velocity: Float get() = position.velocity / last.coerceAtLeast(1f)

    val gesture: Modifier = Modifier.pointerInput(this) {
        inspectDrag(
            takes = takesGesture,
            onStart = { press() },
            onEnd = {
                onStop()
                release()
            },
            onMove = { _, amount -> onMove(amount) }
        )
    }

    private fun press() {
        scope.launch { pressed.animateTo(1f, spring(1f, 1000f, 0.001f)) }
        scope.launch { stretchX.animateTo(pressedScale, spring(0.6f, 250f, 0.001f)) }
        scope.launch { stretchY.animateTo(pressedScale, spring(0.7f, 250f, 0.001f)) }
    }

    private fun release() {
        scope.launch {
            withFrameNanos { }
            // Stay a lens until the new place is almost reached.
            snapshotFlow { maxOf(abs(position.value - position.targetValue), if (flows) abs(rear.value - position.targetValue) else 0f) }.first { it < last * 0.025f + 0.001f }
            launch { pressed.animateTo(0f, spring(1f, 1000f, 0.001f)) }
            launch { stretchX.animateTo(1f, spring(0.34f, 260f, 0.001f)) }
            launch { stretchY.animateTo(1f, spring(0.42f, 220f, 0.001f)) }
        }
    }

    fun dragTo(to: Float) {
        scope.launch {
            position.animateTo(to.coerceIn(0f, last), spring(1f, 1000f, 0.001f))
        }
        if (flows) scope.launch { rear.animateTo(to.coerceIn(0f, last), spring(0.8f, 230f, 0.001f)) }
    }

    fun glideTo(to: Float) {
        press()
        scope.launch { position.animateTo(to.coerceIn(0f, last), spring(0.66f, if (flows) 420f else 330f, 0.001f)) }
        // The rear lets go late and catches up with a swing.
        if (flows) scope.launch { rear.animateTo(to.coerceIn(0f, last), spring(0.52f, 170f, 0.001f)) }
        release()
    }
}
