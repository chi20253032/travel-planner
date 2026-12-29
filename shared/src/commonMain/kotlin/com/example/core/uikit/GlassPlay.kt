package com.example.core.uikit

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.BlendMode
import kotlin.math.abs
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.contrastRatio
import com.example.core.platform.platformPlayHaptic
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.math.tanh

// Pieces of glass that know of each other: buttons side by side run together under the finger and tear apart
// again, colored glass throws its color on what lies next to it, what is deleted breaks into drops, and a drop
// is pulled out of the bar at the top to refresh.

/** The glass buttons on one card or dialog. */
internal class GlassGroup {
    class Member(val touch: GlassTouch, val group: GlassGroup) {
        var at: LayoutCoordinates? = null
        var place by mutableStateOf(Rect.Zero)
        var corner = 0f
        var tint = Color.Transparent

        /** Its color if it is deeply dyed. */
        var dyed: Color? by mutableStateOf(null)
    }

    private val members = mutableListOf<Member>()
    private var count by mutableIntStateOf(0)
    var stage: LayoutCoordinates? = null

    /** The pressed one, each time with one of those that it reaches out to. */
    var joined by mutableStateOf<List<Pair<Member, Member>>>(emptyList())

    fun add(member: Member) {
        members += member
        count++
    }

    fun remove(member: Member) {
        members -= member
        count++
        if (joined.any { it.first === member || it.second === member }) joined = emptyList()
    }

    fun placed(member: Member, at: LayoutCoordinates) {
        member.at = at
        val root = stage?.takeIf { it.isAttached } ?: return
        val now = runCatching { root.localBoundingBoxOf(at, clipBounds = false) }.getOrNull() ?: return
        // Swelling must not count as moving, but what the layout pushes away takes its neck along.
        val old = member.place
        if (member.touch.pressed < 0.01f) { if (now != old) member.place = now }
        else (now.center - old.center).let { if (it.getDistance() > 10f) member.place = old.translate(it) }
    }

    fun pressed(member: Member, within: Float) {
        joined = members.filter { it !== member && it.place.width > 1f }
            .map { it to gap(member.place, it.place) }
            .filter { it.second in 0.5f..within }
            .sortedBy { it.second }.take(3).map { member to it.first }
    }

    /** The colors of dyed neighbors shine into [me], as far as [ink] on it can still be read. */
    fun bleed(scope: DrawScope, me: Member, ink: Color): Unit = with(scope) {
        if (count == 0) return@with
        val here = me.place
        val reach = 30.dp.toPx()
        for (other in members) {
            val color = other.dyed ?: continue
            if (other === me || here.width <= 1f) continue
            val far = gap(here, other.place)
            if (far < 0f || far > reach) continue
            val part = 0.22f * (1f - far / reach)
            if (contrastRatio(ink, androidx.compose.ui.graphics.lerp(me.tint.copy(alpha = 1f), color.copy(alpha = 1f), part)) < 4.6f) continue
            val from = Offset(
                other.place.center.x.coerceIn(here.left, here.right) - here.left,
                other.place.center.y.coerceIn(here.top, here.bottom) - here.top
            )
            drawRect(Brush.radialGradient(*fading(color.copy(alpha = part)), center = from, radius = reach * 2f))
        }
    }

    /** Every deeply dyed one with its place on the card. */
    fun colors(with: (Rect, Color) -> Unit) {
        if (count > 0) for (member in members) member.dyed?.let { with(member.place, it) }
    }

    companion object {
        /** How far two boxes that lie side by side are apart, or -1 where they do not. */
        fun gap(a: Rect, b: Rect): Float {
            val x = maxOf(a.left - b.right, b.left - a.right)
            val y = maxOf(a.top - b.bottom, b.top - a.bottom)
            return if (x >= 0f && y < 0f) x else if (y >= 0f && x < 0f) y else -1f
        }
    }
}

internal val LocalGlassGroup = staticCompositionLocalOf<GlassGroup?> { null }

/** Lies below the buttons of [group] and draws the neck between two of them. */
@Composable
internal fun BoxScope.GlassNecks(group: GlassGroup, behind: Backdrop?) {
    Box(Modifier.matchParentSize().onPlaced { group.stage = it }, contentAlignment = AbsoluteAlignment.TopLeft) {
        val pairs = group.joined
        if (behind == null || pairs.isEmpty()) return@Box
        val from = pairs.first().first
        val dark = LocalLiquidGlassTokens.current.isDark
        val light = LocalGlassLight.current
        LaunchedEffect(pairs) {
            // Only what is held is felt; a short tap has its click already.
            val held = withTimeoutOrNull(170) { snapshotFlow { from.touch.pressed }.first { it > 0.5f }; snapshotFlow { from.touch.held }.first { !it } } == null
            if (held && from.touch.held) platformPlayHaptic("DROP")
            snapshotFlow { from.touch.held }.first { !it }
            snapshotFlow { from.touch.pressed }.first { it < 0.35f }
            if (held) platformPlayHaptic("TEAR")
            snapshotFlow { from.touch.pressed }.first { it < 0.02f }
            if (group.joined === pairs) group.joined = emptyList()
        }
        pairs.forEach { (_, to) -> key(to) { GlassNeck(from, to, behind, dark, light) } }
    }
}

@Composable
private fun GlassNeck(from: GlassGroup.Member, to: GlassGroup.Member, behind: Backdrop, dark: Boolean, light: () -> Float) {
    val a = from.place
    val b = to.place
    val area = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
    val room = 14.dp
    Box(
        Modifier.gliding { area.inflate(room.toPx()) }.drawBackdrop(
            backdrop = behind,
            shape = { RectangleShape },
            effects = {
                val corner = area.inflate(room.toPx())
                val shift = Offset(padding - corner.left.roundToInt(), padding - corner.top.roundToInt())
                val p = from.touch.pressed.coerceIn(0f, 1f)
                val apart = GlassGroup.gap(a, b).coerceAtLeast(1f)
                goo(
                    a = a.inflate(-1.5.dp.toPx()).translate(shift), ra = from.corner,
                    b = b.inflate(-1.dp.toPx()).translate(shift), rb = to.corner,
                    // Below three times the gap the two do not touch: there the neck tears.
                    neck = (apart + 2.5.dp.toPx()) * 7.5f * p,
                    reach = 9.dp.toPx(), amount = 16.dp.toPx(), light = light(),
                    shine = if (dark) 0.5f else 0.8f, line = 1.2.dp.toPx(), shade = 0f, shadeReach = 6.dp.toPx(),
                    solid = (p * 6f).coerceAtMost(1f), tint = from.tint, other = to.tint
                )
            },
            highlight = null,
            shadow = null
        )
    )
}

/** The part of its time in which what is deleted draws together. */
private const val GATHERS = 0.16f

/** What has been deleted, breaking into drops that fall and are gone. */
internal class GlassBurst(val at: Rect, val tint: Color) {
    val time = Animatable(0f, 0.001f)
}

/** Lets the card around it burst. */
internal class CardBurst(private val host: OverlayHostState) {
    var at: LayoutCoordinates? = null
    var tint = Color.Transparent

    /** [row] is given where only a part of the card is deleted. */
    fun go(row: LayoutCoordinates? = null) {
        val root = host.origin?.takeIf { it.isAttached } ?: return
        val here = (row ?: at)?.takeIf { it.isAttached } ?: return
        val place = runCatching { root.localBoundingBoxOf(here) }.getOrNull()?.takeIf { it.width > 4f && it.height > 4f } ?: return
        host.bursts += GlassBurst(place, tint)
        platformPlayHaptic("TEAR")
    }
}

/** What breaks into drops when it is deleted: the card that a button lies on, or only its row. */
enum class Bursts { CARD, ROW }

internal val LocalCardBurst = staticCompositionLocalOf<CardBurst?> { null }

internal const val BURST = """
uniform shader content;
uniform float4 area;
uniform float time;
uniform float fall;
uniform float reach;
uniform float amount;
uniform float4 tint;

float field(float2 p) {
    float2 whole = area.zw - area.xy;
    float2 cell = whole / float2(5.0, 3.0);
    float d = 100000.0;
    float k = max(length(cell) * 0.55 * (1.0 - time * 1.5), 0.01);
    for (int i = 0; i < 15; i++) {
        float n = float(i);
        float column = mod(n, 5.0);
        float row = floor(n / 5.0);
        float chance = fract(sin(n * 12.9898 + 4.1) * 43758.5453);
        float other = fract(sin(n * 78.233 + 1.7) * 24634.6345);
        float2 rest = area.xy + (float2(column, row) + 0.5) * cell;
        float2 way = (float2(column, row) - float2(2.0, 1.0)) * float2(0.16, 0.22) + (float2(chance, other) - 0.5) * 0.5;
        float2 at = rest + way * fall * time + float2(0.0, fall * (0.35 + 0.65 * other) * time * time);
        float size = min(cell.x, cell.y) * (0.60 - 0.28 * chance * min(time * 3.0, 1.0));
        float2 spread = max(cell * 0.5 - size, 0.0) * max(1.0 - time * 4.0, 0.0);
        float2 q = max(abs(p - at) - spread, 0.0);
        float x = length(q) - size * (1.0 - time * time);
        float h = max(k - abs(d - x), 0.0) / k;
        d = min(d, x) - h * h * h * k / 6.0;
    }
    return d;
}

half4 main(float2 p) {
    float d = field(p);
    if (d > 0.5) return half4(0.0);
    if (d < -max(reach, 3.0)) {
        // Behind the flat middle nothing is bent, so there is no need to work out which way.
        half3 plain = mix(content.eval(p).rgb, half3(tint.rgb), half(tint.a));
        float full = clamp((1.0 - time) * 5.0, 0.0, 1.0);
        return half4(min(plain, half3(1.0)) * half(full), half(full));
    }
    float2 g = float2(field(p + float2(1.0, 0.0)) - field(p - float2(1.0, 0.0)), field(p + float2(0.0, 1.0)) - field(p - float2(0.0, 1.0)));
    float2 n = g / max(length(g), 0.001);
    float t = clamp(1.0 + d / reach, 0.0, 1.0);
    float bend = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * amount;
    half3 c = half3(content.eval(p - n * bend * 1.1).r, content.eval(p - n * bend).g, content.eval(p - n * bend * 0.9).b);
    c = mix(c, half3(tint.rgb), half(tint.a));
    c += half3(half(clamp(1.0 + d / 3.0, 0.0, 1.0) * pow(abs(dot(n, float2(0.7071))), 1.6) * 0.8));
    float cover = clamp(0.5 - d, 0.0, 1.0) * clamp((1.0 - time) * 5.0, 0.0, 1.0);
    return half4(min(c, half3(1.0)) * half(cover), half(cover));
}"""

@Composable
internal fun BurstingGlass(host: OverlayHostState, burst: GlassBurst, behind: Backdrop) {
    LaunchedEffect(burst) {
        burst.time.animateTo(1f, tween(860, easing = LinearEasing))
        host.bursts -= burst
    }
    val room = 90.dp
    Box(
        Modifier.gliding { burst.at.inflate(room.toPx()) }.drawBackdrop(
            backdrop = behind,
            shape = { RectangleShape },
            effects = {
                val corner = burst.at.inflate(room.toPx())
                val whole = burst.at.translate(padding - corner.left.roundToInt(), padding - corner.top.roundToInt())
                // First it draws together like a drop, and only then it breaks.
                val drawn = (burst.time.value / GATHERS).coerceAtMost(1f)
                val t = ((burst.time.value - GATHERS) / (1f - GATHERS)).coerceAtLeast(0f)
                val place = whole.inflate(-minOf(16.dp.toPx(), whole.minDimension * 0.22f) * drawn * drawn * (3f - 2f * drawn))
                vibrancy()
                runtimeShaderEffect("Burst", BURST, "content") {
                    setFloatUniform("area", place.left, place.top, place.right, place.bottom)
                    setFloatUniform("time", t)
                    setFloatUniform("fall", 80.dp.toPx())
                    setFloatUniform("reach", 12.dp.toPx())
                    setFloatUniform("amount", 24.dp.toPx())
                    setFloatUniform("tint", burst.tint.red, burst.tint.green, burst.tint.blue, burst.tint.alpha)
                }
            },
            highlight = null,
            shadow = null
        )
    )
}

/** A drop that a list pulled past its top draws out of the bar above. Torn off, it refreshes. */
internal class PullDrop(private val scope: CoroutineScope, density: Density, private val refresh: suspend () -> Unit) {
    private val enough = with(density) { 56.dp.toPx() }
    private val held = with(density) { 58.dp.toPx() }
    private val way = Animatable(0f, 0.5f)
    private var armed = false
    var torn by mutableFloatStateOf(0f)
        private set
    var busy by mutableStateOf(false)
        private set

    val y: Float get() = way.value

    /** How much of the way to refreshing is done. */
    val part: Float get() = (way.value / enough).coerceIn(0f, 1f)

    fun pulled(to: Float) {
        if (busy) return
        val far = to.coerceAtLeast(0f)
        if (far == 0f && way.value == 0f) return
        if (far >= enough && !armed) platformPlayHaptic("DROP")
        armed = far >= enough
        scope.launch { way.snapTo(far * 1.05f) }
    }

    fun released() {
        if (busy || way.value <= 0f) return
        if (!armed) {
            scope.launch { way.animateTo(0f, spring(1f, 300f, 0.5f)) }
            return
        }
        armed = false
        busy = true
        platformPlayHaptic("TEAR")
        scope.launch {
            launch { Animatable(0f, 0.001f).animateTo(1f, spring(1f, 300f, 0.001f)) { torn = value } }
            launch { way.animateTo(held, spring(0.45f, 210f, 0.5f)) }
            try {
                withTimeoutOrNull(12_000) { refresh() }
                // Seen at least for a moment, or nobody would know that it has happened.
                delay(650)
            } finally {
                launch { Animatable(1f, 0.001f).animateTo(0f, spring(1f, 500f, 0.001f)) { torn = value } }
                way.animateTo(0f, spring(1f, 260f, 0.5f))
                busy = false
            }
        }
    }
}

/** Draws [drop] below the edge of the bar that ends at [top]. */
@Composable
internal fun BoxScope.PulledDrop(drop: PullDrop, top: Dp, ink: Color, tint: Color) {
    val behind = LocalGlassBackdrop.current ?: return
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val under by rememberUpdatedState(top)
    if (drop.y <= 0.5f) return
    // Reaches up behind the bar, so that nothing is looked for outside of it.
    val above = 60f
    val area = Size(150f, 260f)
    // The middle of the drop, and how large it is.
    fun Density.middle() = Offset(area.width.dp.toPx() / 2f, above.dp.toPx() - 4.dp.toPx() + 110.dp.toPx() * tanh(drop.y / 130.dp.toPx()))
    fun Density.radius() = 21.dp.toPx() * (0.35f + 0.65f * drop.part) * (drop.y / 8.dp.toPx()).coerceIn(0f, 1f)
    val turn = if (drop.busy) rememberInfiniteTransition(label = "refresh").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), "refresh_turn") else null
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .offset { IntOffset(0, (under - above.dp).roundToPx()) }
                .size(area.width.dp, area.height.dp)
                .drawBackdrop(
                    backdrop = behind,
                    shape = { RectangleShape },
                    effects = {
                        val shift = Offset(padding, padding)
                        val at = middle() + shift
                        val r = radius()
                        val mid = area.width.dp.toPx() / 2f
                        val bar = Rect(mid - 34.dp.toPx(), above.dp.toPx() - 40.dp.toPx(), mid + 34.dp.toPx(), above.dp.toPx() - 14.dp.toPx()).translate(shift)
                        vibrancy()
                        goo(
                            a = Rect(at, r), ra = r,
                            b = if (drop.torn > 0.98f) Rect.Zero else bar, rb = 13.dp.toPx(),
                            neck = 120.dp.toPx() * (1f - drop.torn) * (1f - 0.35f * drop.part),
                            reach = 14.dp.toPx(), amount = 26.dp.toPx(), light = light(),
                            shine = if (dark) 0.6f else 0.95f, line = 1.8.dp.toPx(), shade = (if (dark) 0.34f else 0.18f) * drop.torn, shadeReach = 12.dp.toPx(),
                            tint = tint, other = tint.copy(alpha = 0f)
                        )
                    },
                    highlight = null,
                    shadow = null
                )
                .drawBehind {
                    val r = radius() * 0.48f
                    if (r < 2f) return@drawBehind
                    drawArc(
                        ink, startAngle = (turn?.value ?: 0f) - 90f + drop.part * 180f, sweepAngle = if (drop.busy) 280f else 300f * drop.part, useCenter = false,
                        topLeft = middle() - Offset(r, r), size = Size(r * 2f, r * 2f),
                        alpha = drop.part, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
        )
    }
}

/** True while a card is carried: then a long press has its use, and no loupe comes. */
internal object Carrying {
    var now = false

    /** Every card that can be carried and is on the screen. */
    val cards = mutableSetOf<LiftedItem>()
}

/** A card that is carried by its handle to another place in its list. */
@Stable
class LiftedItem internal constructor(internal val scope: CoroutineScope, private val glass: Boolean) {
    internal var index = 0
    internal var count = 0
    internal var up: () -> Unit = {}
    internal var down: () -> Unit = {}
    private val raised = Animatable(0f, 0.001f)
    private val left = Animatable(0f, 0.5f)
    private val speed = Animatable(0f, 0.002f)
    private var top by mutableFloatStateOf(0f)
    private var height = 0f

    /** Where the finger has brought the upper edge. */
    private var wanted by mutableFloatStateOf(0f)
    private var carried by mutableStateOf(false)
    private var since = 0f
    private var asked = -1

    /** Where the card has its place in the list, whether it is there or on its way. */
    private var home: LayoutCoordinates? = null

    /** False while nothing holds on to it, so that at rest there is nothing to draw. */
    private val lifted by derivedStateOf { carried || raised.value > 0.02f || abs(left.value) > 1f }

    /** For the outermost part of the list item: what is carried lies above the others. */
    val above: Modifier get() = if (carried) Modifier.zIndex(1f) else Modifier

    val item: Modifier = if (!glass) Modifier else Modifier
        .onGloballyPositioned {
            home = it.parentLayoutCoordinates
            top = it.positionInRoot().y
            height = it.size.height.toFloat()
        }
        .graphicsLayer {
            translationY = if (carried) wanted - top else left.value
            val s = 1f + 0.045f * raised.value
            // Drawn out along its way, and round again when it rests.
            val out = tanh(speed.value)
            scaleX = s * (1f - 0.030f * abs(out))
            scaleY = s * (1f + 0.060f * abs(out))
        }

    val handle: Modifier = Modifier.pointerInput(this) {
        // Without glass a card moves in steps; the glass one stays under the finger.
        val step = if (glass) 24.dp.toPx() else 54f
        detectDragGesturesAfterLongPress(
            onDragStart = {
                since = 0f
                asked = -1
                Carrying.now = true
                if (glass) {
                    wanted = top
                    carried = true
                    platformPlayHaptic("DROP")
                    scope.launch { raised.animateTo(1f, spring(0.45f, 320f, 0.001f)) }
                }
            },
            onDragEnd = { dropped() },
            onDragCancel = { dropped() },
            onDrag = { change, amount ->
                change.consume()
                if (glass) scope.launch {
                    speed.animateTo(amount.y / 22.dp.toPx(), spring(1f, 700f, 0.002f), speed.velocity)
                    speed.animateTo(0f, spring(0.34f, 260f, 0.002f))
                }
                since += amount.y
                wanted += amount.y
                val far = if (glass) wanted - top else since
                val enough = if (glass) height * 0.5f else step
                if (asked != index) asked = -1
                if (asked == -1 && since < -step && far < -enough && index > 0) moved(up)
                else if (asked == -1 && since > step && far > enough && index < count - 1) moved(down)
            }
        )
    }

    /** This card and the next one above ([side] -1) or below it, as seen from the place of this one. */
    private fun pair(side: Int): Pair<Rect, Rect>? {
        val here = home?.takeIf { it.isAttached } ?: return null
        val y = if (carried) wanted - top else left.value
        val own = Rect(0f, y, here.size.width.toFloat(), y + here.size.height)
        val next = Carrying.cards.mapNotNull { other ->
            val there = other.home?.takeIf { other !== this && it.isAttached } ?: return@mapNotNull null
            runCatching { here.localBoundingBoxOf(there, clipBounds = false) }.getOrNull()?.takeIf {
                it.left < own.right && it.right > own.left && (it.center.y - own.center.y) * side > 0f
            }
        }.minByOrNull { abs(it.center.y - own.center.y) } ?: return null
        return own to next
    }

    /**
     * Lies above the card, over its edge. While that is carried, the glass of the cards next to it runs together with it like water;
     * pulled further away the neck grows thin and tears, and at the next card it closes again.
     */
    @Composable
    fun Necks() {
        if (!glass) return
        DisposableEffect(this) {
            Carrying.cards += this@LiftedItem
            onDispose { Carrying.cards -= this@LiftedItem }
        }
        if (!lifted) return
        val behind = LocalGlassBackdrop.current ?: return
        val dark = LocalLiquidGlassTokens.current.isDark
        val light = LocalGlassLight.current
        val tint = Color.White.copy(alpha = if (dark) 0.07f else 0.24f)
        val density = LocalDensity.current.density
        for (side in intArrayOf(-1, 1)) key(side) {
            LaunchedEffect(Unit) {
                var before: Boolean? = null
                val joins = 33f * density
                snapshotFlow { pair(side)?.let { (a, b) -> GlassGroup.gap(a, b) in 0f..joins } == true }.collect {
                    if (before != null && carried) platformPlayHaptic(if (it) "DROP" else "TEAR")
                    before = it
                }
            }
            CardNeck({ pair(side) }, { raised.value.coerceIn(0f, 1f) }, behind, tint, dark, light)
        }
    }

    private fun moved(by: () -> Unit) {
        since = 0f
        asked = index
        if (glass) platformPlayHaptic("TICK")
        by()
    }

    private fun dropped() {
        Carrying.now = false
        if (!glass) return
        val rest = wanted - top
        scope.launch {
            left.snapTo(rest)
            carried = false
            launch { raised.animateTo(0f, spring(0.4f, 260f, 0.001f)) }
            left.animateTo(0f, spring(0.60f, 240f, 0.5f))
        }
    }
}

@Composable
fun rememberLiftedItem(index: Int, count: Int, onUp: () -> Unit, onDown: () -> Unit): LiftedItem {
    val scope = rememberCoroutineScope()
    val glass = isPureGlass()
    val lifted = remember(scope, glass) { LiftedItem(scope, glass) }
    SideEffect {
        lifted.index = index
        lifted.count = count
        lifted.up = onUp
        lifted.down = onDown
    }
    return lifted
}

/** The water between two cards, seen only where neither of them lies. */
@Composable
private fun CardNeck(pair: () -> Pair<Rect, Rect>?, raised: () -> Float, behind: Backdrop, tint: Color, dark: Boolean, light: () -> Float) {
    val round = 24.dp
    fun Density.window(): Rect? {
        val (own, next) = pair() ?: return null
        val gap = GlassGroup.gap(own, next)
        if (gap < 0f || gap > 40.dp.toPx()) return null
        val above = if (own.center.y < next.center.y) own else next
        val below = if (above === own) next else own
        return Rect(minOf(own.left, next.left), above.bottom - round.toPx(), maxOf(own.right, next.right), below.top + round.toPx())
    }
    val cards = remember { Path() }
    Box(
        Modifier.gliding { window() }.drawWithContent {
            val at = window() ?: return@drawWithContent
            val (own, next) = pair() ?: return@drawWithContent
            cards.rewind()
            // Over the bright edges as well: where water runs together there is no edge left.
            val edge = 2.5.dp.toPx() * raised()
            val corner = CornerRadius(round.toPx() - edge)
            listOf(own, next).forEach { cards.addRoundRect(RoundRect(it.deflate(edge).translate(-at.left, -at.top), corner)) }
            clipPath(cards, ClipOp.Difference) { this@drawWithContent.drawContent() }
        }.drawBackdrop(
            backdrop = behind,
            shape = { RectangleShape },
            effects = {
                val at = window() ?: return@drawBackdrop
                val (own, next) = pair() ?: return@drawBackdrop
                vibrancy()
                blur(10.dp.toPx())
                // Blurring has made the picture larger on every side.
                val shift = Offset(padding - at.left.roundToInt(), padding - at.top.roundToInt())
                val gap = GlassGroup.gap(own, next)
                // Pulled out, only the middle of the two still holds on, until that lets go as well.
                val out = ((gap - 12.dp.toPx()) / 22.dp.toPx()).coerceIn(0f, 1f)
                val narrow = own.width * (0.07f + 0.31f * out * (2f - out))
                val k = raised()
                fun Rect.held() = Rect(left + narrow, top, right - narrow, bottom).translate(shift)
                goo(
                    a = own.held(), ra = round.toPx(), b = next.held(), rb = round.toPx(),
                    neck = (gap * (3.6f - 1.7f * out) + 26.dp.toPx() * (1f - out) * (1f - out)) * k,
                    reach = 9.dp.toPx(), amount = 9.dp.toPx(), light = light(), shine = if (dark) 0.40f else 0.62f, line = 1.4.dp.toPx(),
                    shade = 0f, shadeReach = 6.dp.toPx(), solid = (k * 4f).coerceAtMost(1f), tint = tint
                )
            },
            highlight = null,
            shadow = null
        )
    )
}

/** What lies close to a card is seen again in its rim: colored glass on it, and pictures next to it. */
internal fun Modifier.mirrors(shape: Shape, group: GlassGroup, lies: GlassPlace, host: OverlayHostState?): Modifier = drawWithCache {
    val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val near = 34.dp.toPx()
    val gap = 48.dp.toPx()
    // The rim down to a depth is one line along the edge, of which the outer half is cut off. Taking one shape
    // from another would give the same, but is slow work on a phone.
    val rings = List(6) { Stroke(9.dp.toPx() * (it + 1) / 6f * 2f) }
    val sheet = Paint()
    val deep = 15.dp.toPx()
    val clear = List(9) { i -> (i / 8f) to Color.Black.copy(alpha = 0.55f * (1f - i / 8f) * (1f - i / 8f)) }.toTypedArray()
    val atTop = Brush.verticalGradient(*clear, startY = 0f, endY = deep)
    val atBottom = Brush.verticalGradient(*clear, startY = size.height, endY = size.height - deep)
    onDrawWithContent {
        drawContent()
        group.colors { place, color ->
            val from = Offset(place.center.x, place.center.y)
            val far = minOf(place.left, place.top, size.width - place.right, size.height - place.bottom)
            if (far < near && place.width > 1f) {
                val brush = Brush.radialGradient(*fading(color.copy(alpha = 0.40f * (1f - far.coerceAtLeast(0f) / near))), center = from, radius = maxOf(place.width, place.height) / 2f + near)
                clipPath(outline) { rings.forEach { drawPath(outline, brush, alpha = 0.28f, style = it) } }
            }
        }
        val here = lies.here
        if (here != null) host?.mirrored?.forEach { picture ->
            val there = picture.place?.takeIf { it.isAttached && !picture.graphicsLayer.isReleased && picture.drawn } ?: return@forEach
            val at = runCatching { here.localPositionOf(there, Offset.Zero) }.getOrNull() ?: return@forEach
            val high = there.size.height.toFloat()
            val above = at.y + high <= 0f && at.y + high > -gap
            val below = at.y >= size.height && at.y < size.height + gap
            if (above || below) {
                // As in a mirror: what is nearest to the rim is seen nearest to it.
                val mirror = if (above) -(at.y + high) else 2f * size.height - at.y
                clipPath(outline) {
                    val band = Rect(0f, if (above) 0f else size.height - deep, size.width, if (above) deep else size.height)
                    drawContext.canvas.saveLayer(band, sheet)
                    withTransform({
                        translate(at.x, if (above) mirror + high else mirror)
                        scale(1f, -1f, Offset.Zero)
                    }) { drawLayer(picture.graphicsLayer) }
                    drawRect(if (above) atTop else atBottom, band.topLeft, band.size, blendMode = BlendMode.DstIn)
                    drawContext.canvas.restore()
                }
            }
        }
    }
}
