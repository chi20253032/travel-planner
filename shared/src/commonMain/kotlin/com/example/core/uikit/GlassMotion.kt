package com.example.core.uikit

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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.time.Clock

// The motion in this file is adapted from the catalog app of AndroidLiquidGlass
// (https://github.com/Kyant0/AndroidLiquidGlass), Copyright Kyant, Apache License 2.0.

/**
 * Follows a finger without taking the gesture away from clicks or scrolling, unless it [takes] what is
 * clearly a sideways pull.
 */
private suspend fun PointerInputScope.inspectDrag(
    takes: Boolean = false,
    onStart: (Offset) -> Unit,
    onEnd: () -> Unit,
    onMove: (position: Offset, amount: Offset) -> Unit
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    onStart(down.position)
    var way = Offset.Zero
    var taken = !takes
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed || change.changedToUpIgnoreConsumed() || !change.pressed) break
            val step = change.positionChange()
            way += step
            if (!taken && abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) taken = true
            if (!taken) continue
            onMove(change.position, step)
            if (takes) change.consume()
        }
    } finally {
        onEnd()
    }
}

private const val GLOW = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""

/** Glass that lights up under the finger, swells, and gives way in the direction it is pulled. */
internal class GlassTouch(private val scope: CoroutineScope) {
    private val press = Animatable(0f, 0.001f)
    private val at = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var start = Offset.Zero
    private val shader = if (isRuntimeShaderSupported()) RuntimeShader(GLOW) else null

    val glow: Modifier = Modifier.drawWithContent {
        val p = press.value.coerceIn(0f, 1f)
        if (p > 0f) {
            if (shader != null) {
                drawRect(Color.White.copy(alpha = 0.08f * p), blendMode = BlendMode.Plus)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setColorUniform("color", Color.White.copy(alpha = 0.15f * p))
                shader.setFloatUniform("radius", size.minDimension * 1.5f)
                shader.setFloatUniform("position", at.value.x.coerceIn(0f, size.width), at.value.y.coerceIn(0f, size.height))
                drawRect(ShaderBrush(shader.asComposeShader()), blendMode = BlendMode.Plus)
            } else {
                drawRect(Color.White.copy(alpha = 0.25f * p), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    val gesture: Modifier = Modifier.pointerInput(this) {
        inspectDrag(
            onStart = {
                start = it
                scope.launch { press.animateTo(1f, spring(0.5f, 300f, 0.001f)) }
                scope.launch { at.snapTo(it) }
            },
            onEnd = {
                scope.launch { press.animateTo(0f, spring(0.5f, 300f, 0.001f)) }
                scope.launch { at.animateTo(start, spring(0.5f, 300f, Offset.VisibilityThreshold)) }
            },
            onMove = { position, _ -> scope.launch { at.snapTo(position) } }
        )
    }

    val stretch: GraphicsLayerScope.() -> Unit = {
        if (size.minDimension > 0f) {
            val offset = at.value - start
            val pull = 4.dp.toPx() / size.height
            val scale = lerp(1f, 1f + pull, press.value)
            val reach = size.minDimension
            translationX = reach * tanh(0.05f * offset.x / reach)
            translationY = reach * tanh(0.05f * offset.y / reach)
            val angle = atan2(offset.y, offset.x)
            scaleX = scale + pull * abs(cos(angle) * offset.x / size.maxDimension) * (size.width / size.height).coerceAtMost(1f)
            scaleY = scale + pull * abs(sin(angle) * offset.y / size.maxDimension) * (size.height / size.width).coerceAtMost(1f)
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
    private val onMove: GlassDrag.(amount: Offset) -> Unit,
    private val onStop: GlassDrag.() -> Unit
) {
    private val position = Animatable(initial, 0.001f)
    private val speed = Animatable(0f, 5f)
    private val pressed = Animatable(0f, 0.001f)
    private val stretchX = Animatable(1f, 0.001f)
    private val stretchY = Animatable(1f, 0.001f)
    private val tracker = VelocityTracker()

    val value: Float get() = position.value
    val target: Float get() = position.targetValue
    val press: Float get() = pressed.value.coerceIn(0f, 1f)
    val scaleX: Float get() = stretchX.value
    val scaleY: Float get() = stretchY.value
    val velocity: Float get() = speed.value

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
        tracker.resetTracking()
        scope.launch { pressed.animateTo(1f, spring(1f, 1000f, 0.001f)) }
        scope.launch { stretchX.animateTo(pressedScale, spring(0.6f, 250f, 0.001f)) }
        scope.launch { stretchY.animateTo(pressedScale, spring(0.7f, 250f, 0.001f)) }
    }

    private fun release() {
        scope.launch {
            withFrameNanos { }
            // Stay a lens until the new place is almost reached.
            snapshotFlow { position.value }.first { abs(it - position.targetValue) < last * 0.025f + 0.001f }
            launch { pressed.animateTo(0f, spring(1f, 1000f, 0.001f)) }
            launch { stretchX.animateTo(1f, spring(0.6f, 250f, 0.001f)) }
            launch { stretchY.animateTo(1f, spring(0.7f, 250f, 0.001f)) }
        }
    }

    fun dragTo(to: Float) {
        scope.launch {
            position.animateTo(to.coerceIn(0f, last), spring(1f, 1000f, 0.001f)) {
                tracker.addPosition(Clock.System.now().toEpochMilliseconds(), Offset(value, 0f))
                val now = tracker.calculateVelocity().x / last.coerceAtLeast(1f)
                scope.launch { speed.animateTo(now, spring(0.5f, 300f, 0.01f)) }
            }
        }
    }

    fun glideTo(to: Float) {
        press()
        scope.launch { position.animateTo(to.coerceIn(0f, last), spring(1f, 1000f, 0.001f)) }
        scope.launch { speed.animateTo(0f, spring(0.5f, 300f, 0.01f)) }
        release()
    }
}
