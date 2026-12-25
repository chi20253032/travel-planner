package com.example.core.uikit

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

    /** The pressed one and the one that it reaches out to. */
    var joined by mutableStateOf<Pair<Member, Member>?>(null)

    fun add(member: Member) {
        members += member
        count++
    }

    fun remove(member: Member) {
        members -= member
        count++
        if (joined?.let { it.first === member || it.second === member } == true) joined = null
    }

    fun placed(member: Member, at: LayoutCoordinates) {
        member.at = at
        val root = stage?.takeIf { it.isAttached } ?: return
        val now = runCatching { root.localBoundingBoxOf(at, clipBounds = false) }.getOrNull() ?: return
        // Swelling must not count as moving.
        if (member.touch.pressed < 0.01f && now != member.place) member.place = now
    }

    fun pressed(member: Member, within: Float) {
        joined = members.filter { it !== member && it.place.width > 1f }
            .map { it to gap(member.place, it.place) }
            .filter { it.second in 0.5f..within }
            .minByOrNull { it.second }?.let { member to it.first }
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
            drawRect(Brush.radialGradient(listOf(color.copy(alpha = part), color.copy(alpha = 0f)), from, reach * 1.6f))
        }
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
        val pair = group.joined ?: return@Box
        if (behind == null) return@Box
        val (from, to) = pair
        val dark = LocalLiquidGlassTokens.current.isDark
        val light = LocalGlassLight.current
        LaunchedEffect(pair) {
            // Only what is held is felt; a short tap has its click already.
            val held = withTimeoutOrNull(170) { snapshotFlow { from.touch.pressed }.first { it > 0.5f }; snapshotFlow { from.touch.held }.first { !it } } == null
            if (held && from.touch.held) platformPlayHaptic("DROP")
            snapshotFlow { from.touch.held }.first { !it }
            snapshotFlow { from.touch.pressed }.first { it < 0.35f }
            if (held) platformPlayHaptic("TEAR")
            snapshotFlow { from.touch.pressed }.first { it < 0.02f }
            if (group.joined === pair) group.joined = null
        }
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
}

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
        burst.time.animateTo(1f, tween(720, easing = LinearEasing))
        host.bursts -= burst
    }
    val room = 90.dp
    Box(
        Modifier.gliding { burst.at.inflate(room.toPx()) }.drawBackdrop(
            backdrop = behind,
            shape = { RectangleShape },
            effects = {
                val corner = burst.at.inflate(room.toPx())
                val place = burst.at.translate(padding - corner.left.roundToInt(), padding - corner.top.roundToInt())
                val t = burst.time.value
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
    private var top by mutableFloatStateOf(0f)
    private var height = 0f

    /** Where the finger has brought the upper edge. */
    private var wanted by mutableFloatStateOf(0f)
    private var carried by mutableStateOf(false)
    private var since = 0f
    private var asked = -1

    /** For the outermost part of the list item: what is carried lies above the others. */
    val above: Modifier get() = if (carried) Modifier.zIndex(1f) else Modifier

    val item: Modifier = if (!glass) Modifier else Modifier
        .onGloballyPositioned {
            top = it.positionInRoot().y
            height = it.size.height.toFloat()
        }
        .graphicsLayer {
            translationY = if (carried) wanted - top else left.value
            val s = 1f + 0.035f * raised.value
            scaleX = s
            scaleY = s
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
