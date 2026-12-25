package com.example.core.uikit

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.designsystem.LocalUiStyle
import com.example.data.prefs.UiStyle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Liquid Glass on its own, with nothing of the other two styles mixed in: its motion is all glass, too. */
internal val UiStyle.pureLiquid: Boolean get() = liquid && !m3e && !original

@Composable
internal fun isPureGlass(): Boolean = LocalUiStyle.current.pureLiquid && LocalGlassBackdrop.current != null

private const val DROP_DP = 46

/**
 * Glass that grows out of a drop at [origin] into its full size, and back. The glass itself changes size
 * and is never scaled, so what is behind it is bent correctly at every moment.
 */
internal class GlassMorph(val progress: () -> Float, private val stage: () -> LayoutCoordinates?, val origin: () -> Offset?) {
    private var asked = Constraints()
    private var size = IntSize.Zero

    /** Where the open glass lies on the stage, and what it is made of. Kept for the way back. */
    var bounds: Rect? = null
    var shape: CornerBasedShape = RoundedCornerShape(30.dp)
    var tint: Color = Color.Transparent

    /** Goes around the glass: keeps the room of the full size and puts the glass on its way there. */
    val around: Modifier = Modifier.layout { measurable, constraints ->
        asked = constraints
        val glass = measurable.measure(Constraints())
        val full = size
        layout(full.width, full.height) {
            val center = Offset(full.width / 2f, full.height / 2f)
            val here = coordinates
            val root = stage()
            var from = center
            if (here != null && root != null && here.isAttached && root.isAttached) {
                val corner = root.localPositionOf(here, Offset.Zero)
                bounds = Rect(corner, androidx.compose.ui.geometry.Size(full.width.toFloat(), full.height.toFloat()))
                origin()?.let { from = it - corner }
            }
            val t = progress()
            glass.place(
                (lerp(from.x, center.x, t) - glass.width / 2f).roundToInt(),
                (lerp(from.y, center.y, t) - glass.height / 2f).roundToInt()
            )
        }
    }

    /** Goes inside the glass: the content always has its full size and is only uncovered. */
    val inside: Modifier = Modifier.layout { measurable, _ ->
        val content = measurable.measure(asked)
        size = IntSize(content.width, content.height)
        val now = grown(content.width.toFloat(), content.height.toFloat(), DROP_DP.dp.toPx(), progress())
        layout(now.width, now.height) {
            content.place((now.width - content.width) / 2, (now.height - content.height) / 2)
        }
    }.graphicsLayer {
        val t = progress()
        alpha = ((t - 0.25f) / 0.45f).coerceIn(0f, 1f)
        val s = lerp(0.9f, 1f, t.coerceIn(0f, 1f))
        scaleX = s
        scaleY = s
    }
}

/** Width runs a little ahead of height, the way a drop spreads. */
private fun grown(width: Float, height: Float, drop: Float, t: Float): IntSize {
    val h = if (t in 0f..1f) t * (0.7f + 0.3f * t) else t
    return IntSize(
        lerp(minOf(drop, width), width, t).roundToInt().coerceAtLeast(1),
        lerp(minOf(drop, height), height, h).roundToInt().coerceAtLeast(1)
    )
}

internal val LocalGlassMorph = staticCompositionLocalOf<GlassMorph?> { null }

/** The way back: the same glass with a [still] of what it held, whose data may be gone by now. */
@Composable
internal fun GlassGhost(morph: GlassMorph, still: ImageBitmap?) {
    val full = morph.bounds ?: return
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val t = morph.progress()
                    val now = grown(full.width, full.height, DROP_DP.dp.toPx(), t)
                    val glass = measurable.measure(Constraints.fixed(now.width, now.height))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val from = morph.origin() ?: full.center
                        glass.place(
                            IntOffset(
                                (lerp(from.x, full.center.x, t) - now.width / 2f).roundToInt(),
                                (lerp(from.y, full.center.y, t) - now.height / 2f).roundToInt()
                            )
                        )
                    }
                }
                .liquidGlass(morph.shape, morph.tint, floating = true)
                .drawBehind {
                    val alpha = ((morph.progress() - 0.35f) / 0.6f).coerceIn(0f, 1f)
                    if (still != null && alpha > 0f) {
                        drawImage(still, Offset(size.width / 2f - full.center.x, size.height / 2f - full.center.y), alpha = alpha)
                    }
                }
        )
    }
}

/** A press on something without glass of its own: light under the finger, and it swells with a spring. */
internal object GlassIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)
    override fun hashCode(): Int = 7919
    override fun equals(other: Any?): Boolean = other === this

    private class Node(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val press = Animatable(0f, 0.001f)
        private var at = Offset.Zero

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> {
                            at = it.pressPosition
                            launch { press.animateTo(1f, spring(0.5f, 300f, 0.001f)) }
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel ->
                            launch { press.animateTo(0f, spring(0.5f, 300f, 0.001f)) }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val p = press.value
            // Tapping the backdrop of a whole screen is no press on a piece of glass.
            if (abs(p) < 0.001f || size.minDimension <= 0f || size.minDimension > 300.dp.toPx()) {
                drawContent()
                return
            }
            val light = p.coerceIn(0f, 1f)
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.26f * light), Color.White.copy(alpha = 0.08f * light)),
                    center = at,
                    radius = size.minDimension * 1.5f
                ),
                blendMode = BlendMode.Plus
            )
            scale(1f + 3.dp.toPx() / size.height * p, at) { this@draw.drawContent() }
        }
    }
}

/** A screen coming into focus, or falling out of it, while glass screens change places. */
@Composable
internal fun AnimatedVisibilityScope.focusing(): Modifier {
    if (!isPureGlass()) return Modifier
    val blur by transition.animateFloat(
        transitionSpec = { spring(1f, 260f, 0.05f) },
        label = "glass_focus"
    ) { if (it == EnterExitState.Visible) 0f else 16f }
    return Modifier.graphicsLayer {
        val radius = blur.dp.toPx()
        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius) else null
    }
}

/** [animateItem] with the springs of the style: glass makes room and settles like a drop. */
@Composable
fun LazyItemScope.styledItem(): Modifier =
    if (!LocalUiStyle.current.pureLiquid) Modifier.animateItem()
    else Modifier.animateItem(
        fadeInSpec = spring(1f, 260f),
        placementSpec = spring(0.62f, 300f, IntOffset(1, 1)),
        fadeOutSpec = spring(1f, 420f)
    )

/** How fast [value] is moving, in units per second, smoothed so that glass can be stretched by it. */
@Composable
internal fun rememberSpeed(value: () -> Float): () -> Float {
    val speed = remember { Animatable(0f, 0.01f) }
    val settle: FiniteAnimationSpec<Float> = remember { spring(0.5f, 300f, 0.01f) }
    LaunchedEffect(value) {
        var last = value()
        var at = withFrameNanos { it }
        snapshotFlow(value).collectLatest { now ->
            val time = withFrameNanos { it }
            val seconds = (time - at) / 1_000_000_000f
            val moved = now - last
            last = now
            at = time
            // After a rest the first step has no speed of its own yet.
            if (seconds in 0.0001f..0.1f) speed.animateTo(moved / seconds, spring(1f, 1200f, 0.01f), speed.velocity)
            speed.animateTo(0f, settle)
        }
    }
    return remember(speed) { { speed.value } }
}

internal fun Modifier.positioned(report: (LayoutCoordinates) -> Unit): Modifier = onGloballyPositioned(report)
