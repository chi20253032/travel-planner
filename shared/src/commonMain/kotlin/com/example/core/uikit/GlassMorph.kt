package com.example.core.uikit

import androidx.compose.animation.core.tween
import com.kyant.backdrop.backdrops.LayerBackdrop
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.requireLayoutCoordinates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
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
internal fun isPureStyle(): Boolean = LocalUiStyle.current.pureLiquid

@Composable
internal fun isPureGlass(): Boolean = LocalUiStyle.current.pureLiquid && LocalGlassBackdrop.current != null

/**
 * Glass that grows out of [from], the thing that was pressed, into its full size, and back. The glass itself
 * changes size and is never scaled, so what is behind it is bent correctly at every moment. It is drawn by
 * [GooGlass]; what it holds is only uncovered.
 */
internal class GlassMorph(
    val progress: () -> Float,
    private val stage: () -> LayoutCoordinates?,
    val exported: LayerBackdrop? = null,
    /** Its height swings on its own, later than its width: a body of water, not a sheet. */
    private val tall: () -> Float = progress,
    /** How fast it changes, which ruffles its edge. */
    val haste: () -> Float = { 0f },
    val from: () -> Rect?
) {
    private var asked = Constraints()

    /** Where the open glass lies on the stage, and what it is made of. Kept for the way back. */
    var bounds by mutableStateOf<Rect?>(null)
    var shape: CornerBasedShape by mutableStateOf(RoundedCornerShape(30.dp))
    var tint: Color by mutableStateOf(Color.Transparent)
    private var room by mutableStateOf(0f)

    /** The pressed glass itself is what grows: it must be there from the first moment. */
    var replaces by mutableStateOf(false)

    private fun start(full: Rect): Rect {
        val own = from() ?: return Rect(full.center, room * 0.4f)
        // Something as large as a card gives way to the glass where that will lie.
        return own
    }

    /** The glass at this moment. Width runs a little ahead of height, the way a drop spreads. */
    fun glassNow(): Rect? {
        val full = bounds ?: return null
        val start = start(full)
        val t = progress()
        val h = tall().let { if (it in 0f..1f) it * (0.62f + 0.38f * it) else it }
        val width = lerp(minOf(start.width, full.width), full.width, t).coerceAtLeast(1f)
        val height = lerp(minOf(start.height, full.height), full.height, h).coerceAtLeast(1f)
        val x = lerp(start.center.x, full.center.x, t)
        val y = lerp(start.center.y, full.center.y, t)
        return Rect(x - width / 2f, y - height / 2f, x + width / 2f, y + height / 2f)
    }

    /** What is left of the thing it came from: it hangs on the glass by a neck and is drawn in. */
    fun dropNow(): Rect? {
        val full = bounds ?: return null
        val left = 1f - progress() / 0.72f
        if (left <= 0.02f) return null
        val own = from() ?: return null
        // Something large becomes the glass itself and leaves nothing behind.
        if (own.width > full.width * 0.6f) return null
        val size = left.coerceAtMost(1f)
        val w = minOf(own.width, full.width) * size
        val h = minOf(own.height, full.height) * size
        return Rect(own.center.x - w / 2f, own.center.y - h / 2f, own.center.x + w / 2f, own.center.y + h / 2f)
    }

    fun cornerNow(now: Rect, density: Density): Float {
        val full = bounds ?: return 0f
        return shape.topStart.toPx(full.size, density).coerceAtMost(now.minDimension / 2f)
    }

    /** All of the stage that the glass touches on its way. */
    fun area(): Rect? {
        val full = bounds ?: return null
        val start = start(full)
        return Rect(minOf(full.left, start.left), minOf(full.top, start.top), maxOf(full.right, start.right), maxOf(full.bottom, start.bottom))
            .inflate(maxOf(room, full.maxDimension * 0.07f))
    }

    /** Goes around the content: keeps the room of the full size and puts what is uncovered on its way there. */
    val around: Modifier = Modifier.layout { measurable, constraints ->
        asked = constraints
        room = 44.dp.toPx()
        val glass = measurable.measure(Constraints())
        val full = size
        layout(full.width, full.height) {
            val here = coordinates
            val root = stage()
            var corner = Offset.Zero
            if (here != null && root != null && here.isAttached && root.isAttached) {
                corner = root.localPositionOf(here, Offset.Zero)
                bounds = Rect(corner, androidx.compose.ui.geometry.Size(full.width.toFloat(), full.height.toFloat()))
            }
            val now = glassNow()?.translate(-corner.x, -corner.y) ?: Rect.Zero
            glass.place((now.center.x - glass.width / 2f).roundToInt(), (now.center.y - glass.height / 2f).roundToInt())
        }
    }
    private var size = IntSize.Zero

    /** Goes inside: the content always has its full size. */
    val inside: Modifier = Modifier.layout { measurable, _ ->
        val content = measurable.measure(asked)
        size = IntSize(content.width, content.height)
        val now = glassNow()
        val width = now?.width?.roundToInt() ?: content.width
        val height = now?.height?.roundToInt() ?: content.height
        layout(width, height) { content.place((width - content.width) / 2, (height - content.height) / 2) }
    }.graphicsLayer {
        val t = progress()
        alpha = ((t - 0.30f) / 0.45f).coerceIn(0f, 1f)
        val s = lerp(0.82f, 1f, t.coerceIn(0f, 1.1f))
        // Once it is full, what it holds swings with it.
        val now = glassNow()
        scaleX = s * ((now?.width ?: 0f) / this@GlassMorph.size.width.coerceAtLeast(1)).coerceIn(1f, 1.1f)
        scaleY = s * ((now?.height ?: 0f) / this@GlassMorph.size.height.coerceAtLeast(1)).coerceIn(1f, 1.1f)
        // It comes into focus as the glass around it settles.
        val radius = 10.dp.toPx() * (1f - t).coerceIn(0f, 1f)
        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius) else null
    }

    companion object {
        val BLUR = 14.dp
    }
}

internal val LocalGlassMorph = staticCompositionLocalOf<GlassMorph?> { null }

/** What was written on [source] goes along while its glass grows into something else, and comes back with it. */
@Composable
internal fun GlassWords(morph: GlassMorph, source: GlassTouch) {
    val path = remember { Path() }
    val paint = remember { Paint() }
    Box(
        Modifier.fillMaxSize().drawBehind {
            val words = source.words?.takeIf { !it.isReleased } ?: return@drawBehind
            val now = morph.glassNow() ?: return@drawBehind
            val alpha = 1f - morph.progress() / 0.42f
            if (alpha <= 0f) return@drawBehind
            path.rewind()
            path.addRoundRect(RoundRect(now, CornerRadius(morph.cornerNow(now, this))))
            paint.alpha = alpha.coerceAtMost(1f)
            clipPath(path) {
                drawContext.canvas.saveLayer(now, paint)
                translate(now.center.x - words.size.width / 2f, now.center.y - words.size.height / 2f) { drawLayer(words) }
                drawContext.canvas.restore()
            }
        }
    )
}

/** The way back: a [still] of what the glass held, whose data may be gone by now. */
@Composable
internal fun GlassGhost(morph: GlassMorph, still: ImageBitmap?) {
    val full = morph.bounds ?: return
    val path = remember { Path() }
    Box(
        Modifier.fillMaxSize().drawBehind {
            val now = morph.glassNow() ?: return@drawBehind
            val alpha = ((morph.progress() - 0.35f) / 0.6f).coerceIn(0f, 1f)
            if (still == null || alpha <= 0f) return@drawBehind
            path.rewind()
            path.addRoundRect(RoundRect(now, CornerRadius(morph.cornerNow(now, this))))
            clipPath(path) { drawImage(still, now.center - full.center, alpha = alpha) }
        }
    )
}

/** A press on something without glass of its own: light under the finger, and it swells with a spring. */
internal object GlassIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)
    override fun hashCode(): Int = 7919
    override fun equals(other: Any?): Boolean = other === this

    private class Node(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val press = Animatable(0f, 0.001f)
        private val spread = Animatable(0f, 0.001f)
        private var at = Offset.Zero
        private var going: Job? = null

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> {
                            at = it.pressPosition
                            PressedGlass.pressed(runCatching { requireLayoutCoordinates() }.getOrNull())
                            going?.cancel()
                            launch {
                                spread.snapTo(0f)
                                spread.animateTo(1f, tween(900, easing = SPREADS))
                            }
                            going = launch { press.animateTo(1f, spring(0.5f, 520f, 0.001f)) }
                        }
                        is PressInteraction.Release -> {
                            val swelling = going
                            going = launch {
                                swellFully { press.value }
                                swelling?.cancel()
                                press.animateTo(0f, spring(0.28f, 260f, 0.001f))
                            }
                        }
                        is PressInteraction.Cancel -> {
                            going?.cancel()
                            going = launch { press.animateTo(0f, spring(0.5f, 300f, 0.001f)) }
                        }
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
                    *fading(Color.White.copy(alpha = 0.34f * light)),
                    center = at,
                    radius = lerp(size.minDimension * 0.4f, size.maxDimension + size.minDimension, spread.value)
                ),
                blendMode = BlendMode.Screen
            )
            scale(1f + (6.dp.toPx() / size.height).coerceAtMost(0.16f) * p, at) { this@draw.drawContent() }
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
