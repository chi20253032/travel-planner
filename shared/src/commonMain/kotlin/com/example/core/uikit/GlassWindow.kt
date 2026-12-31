package com.example.core.uikit

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

// The window the app is seen in front of. All of it lies behind the cards and is no part of what they bend: while
// something moves here nothing else is painted anew, and once nobody touches the screen it stands still.

/** What the weather does on the window and outside of it. */
@Composable
internal fun WindowWeatherLayers(stage: StageLayer, blurred: StageLayer?, breath: Breath, modifier: Modifier) {
    val sky = LocalGlassSky.current
    if (sky.snow) FallingSnow(modifier)
    if (LocalLiquidGlassTokens.current.isDark && sky.stars > 0.5f) ShootingStar(modifier)
    if (rainRuns()) RainOnWindow(stage, modifier)
    if (sky.fog) FoggedWindow(stage, blurred, breath, modifier)
    if (sky.ice && isRuntimeShaderSupported()) IceOnWindow(modifier)
}

/** Seconds that pass only while there is somebody to see it. */
@Composable
internal fun windowTime(from: Float = 37f): FloatState {
    val time = remember { mutableFloatStateOf(from) }
    LaunchedEffect(Unit) {
        if (!moves()) return@LaunchedEffect
        val opened = TimeSource.Monotonic.markNow()
        fun rests() = UiActivity.featureOpen || UiActivity.putAway ||
            minOf(UiActivity.millisSinceTouch, opened.elapsedNow().inWholeMilliseconds) > RESTS_AFTER_MS
        var last = withFrameNanos { it }
        while (true) {
            delay(FRAME_MS)
            if (rests()) {
                // Without asking for a frame: on a computer even an unused one paints the whole window.
                do delay(300) while (rests())
                last = withFrameNanos { it }
            }
            val now = withFrameNanos { it }
            time.floatValue = (time.floatValue + ((now - last) / 1e9f).coerceIn(0f, 0.1f)).let { if (it > 4000f) it - 3963f else it }
            last = now
        }
    }
    return time
}

private const val FRAME_MS = 24L
private const val RESTS_AFTER_MS = 30_000L

// ---- Snow

private class Flake(val x: Float, val y: Float, val near: Float, val fall: Float, val sway: Float, val turn: Float, val crystal: Boolean)

/** Snow outside: small far flakes, soft near ones, and a few so near that their six arms can be seen turning. */
@Composable
private fun FallingSnow(modifier: Modifier) {
    val time = windowTime()
    val dark = LocalLiquidGlassTokens.current.isDark
    val sky = LocalGlassSky.current
    val flow = LocalFlowingLight.current
    val flakes = remember {
        val r = Random(5)
        List(84) {
            val near = r.nextFloat().let { n -> n * n }
            Flake(r.nextFloat(), r.nextFloat(), near, 20f + 62f * near + 14f * r.nextFloat(), r.nextFloat() * 6.28f, (r.nextFloat() - 0.5f) * 1.3f, it % 11 == 0)
        }.sortedBy { it.near }
    }
    Box(modifier.movesAlone().drawWithCache {
        val white = if (dark) 0.62f else 0.95f
        val round = Brush.radialGradient(0f to Color.White, 0.45f to Color.White.copy(alpha = 0.85f), 1f to Color.White.copy(alpha = 0f), center = Offset.Zero, radius = 1f)
        val soft = Brush.radialGradient(*fading(Color.White), center = Offset.Zero, radius = 1f)
        val star = snowCrystal()
        val line = Stroke(0.085f, cap = StrokeCap.Round)
        onDrawBehind {
            if (size.width < 2f) return@onDrawBehind
            val now = time.floatValue
            // The nearer a flake is, the further it moves aside when the phone is tilted.
            val lean = ((flow() - sky.angle) / 45f).coerceIn(-1f, 1f)
            for (f in flakes) {
                val r = (if (f.crystal) 6.5f + 6f * f.near else 1.3f + 4.6f * f.near).dp.toPx()
                val way = size.height + r * 2f
                val y = (f.y * way + now * f.fall.dp.toPx()).mod(way) - r
                val wide = size.width + r * 2f
                val x = (f.x * wide + (9f + 15f * f.near).dp.toPx() * sin(now * (0.35f + 0.4f * f.x) + f.sway) + lean * (10f + 46f * f.near).dp.toPx()).mod(wide) - r
                withTransform({
                    translate(x, y)
                    if (f.crystal) rotate(now * f.turn * 40f + f.sway * 57f, Offset.Zero)
                    scale(r, r, Offset.Zero)
                }) {
                    if (f.crystal) drawPath(star, Color.White, alpha = white * (0.85f - 0.25f * f.near), style = line)
                    else drawCircle(if (f.near > 0.45f) soft else round, 1f, Offset.Zero, alpha = white * (0.9f - 0.3f * f.near))
                }
            }
        }
    })
}

/** Six arms with two pairs of needles each, one unit long. */
private fun snowCrystal() = Path().apply {
    for (arm in 0 until 6) {
        val a = arm * PI / 3
        fun at(along: Double, turned: Double = 0.0, further: Double = 0.0) =
            Offset((along * cos(a) + further * cos(a + turned)).toFloat(), (along * sin(a) + further * sin(a + turned)).toFloat())
        moveTo(0f, 0f)
        at(1.0).let { lineTo(it.x, it.y) }
        for ((from, long) in listOf(0.42 to 0.36, 0.70 to 0.24)) for (side in listOf(-PI / 3, PI / 3)) {
            at(from).let { moveTo(it.x, it.y) }
            at(from, side, long).let { lineTo(it.x, it.y) }
        }
    }
}

// ---- Ice

/**
 * Ice on a cold window: ferns of needles that grow from the frame inwards, most of them from the lower corners.
 * Only the light and the shade it adds are painted, so that one picture of it can lie over everything.
 */
private const val ICE = """
uniform float2 area;
uniform float dp;
uniform float lit;
uniform float3 light;

float2 two(float2 c) {
    float n = dot(c, float2(27.17, 111.73));
    return fract(sin(float2(n, n + 19.19)) * float2(4758.5453, 2747.3127));
}
float soft(float2 p) {
    float2 i = floor(p);
    float2 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    float a = two(i).x;
    float b = two(i + float2(1.0, 0.0)).x;
    float c = two(i + float2(0.0, 1.0)).x;
    float d = two(i + float2(1.0, 1.0)).x;
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// How high the ice stands at q: ferns of needles, each grown from a seed of its own.
float ice(float2 q) {
    float2 w = q + 0.55 * float2(soft(q * 0.9), soft(q * 0.9 + 31.0));
    float2 cell = floor(w);
    float high = 0.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            float2 c = cell + float2(float(x), float(y));
            float2 h = two(c);
            float2 v = w - c - h;
            float l = length(v);
            if (l > 1.25) continue;
            float turn = 6.2832 * h.x;
            // Six arms, folded into one, with side needles at sixty degrees.
            float a = atan(v.y, v.x) + turn;
            a = abs(mod(a, 1.0472) - 0.5236);
            float2 arm = l * float2(cos(a), sin(a));
            float spine = 1.0 - smoothstep(0.0, 0.045 * (1.25 - l), arm.y);
            float along = arm.x * 9.0;
            float k = fract(along - arm.y * 5.2);
            float side = (1.0 - smoothstep(0.0, 0.34, abs(k - 0.5) * 2.0 * 0.62)) * (1.0 - smoothstep(0.10, 0.42, arm.y / max(1.15 - l, 0.05)));
            high = max(high, max(spine, side * 0.72) * (1.0 - smoothstep(0.55, 1.2, l)));
        }
    }
    return high;
}

half4 main(float2 p) {
    float2 e = min(p, area - p);
    // Ice comes from the frame of the window, most of it from the lower corners.
    float side = min(e.x, area.x) / dp;
    float below = (area.y - p.y) / dp;
    float above = p.y / dp;
    float far = min(min(side * 1.25, below * 0.72), above * 1.5);
    float corner = length(float2(side, below)) * 0.52;
    far = min(far, corner);
    float rough = soft(p / (46.0 * dp)) * 52.0 + soft(p / (13.0 * dp)) * 16.0;
    float much = 1.0 - smoothstep(6.0, 78.0, far + rough - 14.0);
    if (much < 0.004) return half4(0.0);
    float2 q = p / (40.0 * dp);
    float s = 0.8 / 40.0;
    float h0 = ice(q);
    float hx = ice(q + float2(s, 0.0)) - h0;
    float hy = ice(q + float2(0.0, s)) - h0;
    float2 slope = float2(hx, hy);
    float grow = smoothstep(1.0 - much, 1.0 - much * 0.55, h0 * 0.8 + 0.2 * much);
    float cover = clamp(max(grow * 0.92, much * much * 0.62), 0.0, 1.0);
    float toward = dot(slope, float2(-0.6, -0.8));
    float white = clamp((0.20 + 0.40 * much + 0.62 * clamp(toward, 0.0, 1.0) + 0.10 * h0 * much) * lit, 0.0, 1.0) * cover;
    float black = 0.20 * lit * clamp(-toward, 0.0, 1.0) * cover;
    return half4(half3(light * white), half(min(white + black, 1.0)));
}"""

internal val ICE_SHADER = ICE

private class IceToKeep(val size: Size, val density: Density, val paint: DrawScope.() -> Unit)
private class KeptIce(val of: IceToKeep, val picture: ImageBitmap)

/** The ice never moves: it is painted once, and only laid over the window from then on. */
@Composable
private fun IceOnWindow(modifier: Modifier) {
    val dark = LocalLiquidGlassTokens.current.isDark
    val sky = LocalGlassSky.current
    // The phone keeps the layer. Elsewhere the picture is made beside the work of the screen.
    var wanted by remember { mutableStateOf<IceToKeep?>(null) }
    var kept by remember { mutableStateOf<KeptIce?>(null) }
    if (!KEEPS_LAYERS) LaunchedEffect(wanted) {
        val it = wanted ?: return@LaunchedEffect
        // A window that is being resized does not need one for every size on the way.
        delay(250)
        kept = withContext(Dispatchers.Default) {
            val picture = ImageBitmap(ceil(it.size.width).toInt(), ceil(it.size.height).toInt())
            CanvasDrawScope().draw(it.density, LayoutDirection.Ltr, Canvas(picture), it.size) { it.paint(this) }
            KeptIce(it, picture)
        }
    }
    Box(modifier.graphicsLayer { if (KEEPS_LAYERS) compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val light = sky.on(if (dark) Color(0xFFC4D4FF) else Color.White, if (dark) 0.3f else 0.12f)
        val unit = 1.dp.toPx()
        val paint: DrawScope.() -> Unit = {
            val shader = RuntimeShader(ICE)
            shader.setFloatUniform("area", size.width, size.height)
            shader.setFloatUniform("dp", unit)
            shader.setFloatUniform("lit", if (dark) 0.58f else 1f)
            shader.setFloatUniform("light", light.red, light.green, light.blue)
            drawRect(ShaderBrush(shader.asComposeShader()))
        }
        val own = if (size.width >= 2f && size.height >= 2f) IceToKeep(size, Density(density, fontScale), paint) else null
        if (!KEEPS_LAYERS) wanted = own
        onDrawBehind {
            if (own == null) return@onDrawBehind
            if (KEEPS_LAYERS) paint() else kept?.takeIf { it.of.size == own.size }?.let { drawImage(it.picture) }
        }
    })
}

// ---- A fogged window

/** Where fingers have wiped the fogged window, and the drops that run from there. Seconds count from the first touch. */
internal class Breath {
    class Swipe(at: Offset, var since: Float) {
        val path = Path().apply { moveTo(at.x, at.y); lineTo(at.x + 0.1f, at.y) }
        var last = at
        var lowest = at
    }

    class Drop(val from: Offset, val way: Float, val since: Float, val big: Float)

    val swipes = ArrayDeque<Swipe>()
    val drops = ArrayDeque<Drop>()
    private val open = HashMap<Long, Swipe>()
    var now by mutableFloatStateOf(0f)
        private set
    var wet by mutableStateOf(false)
        private set
    private val random = Random(3)

    val touched: Modifier = Modifier.pointerInput(this) {
        val step = 3.dp.toPx()
        val unit = 1.dp.toPx()
        awaitPointerEventScope {
            while (true) for (change in awaitPointerEvent(PointerEventPass.Initial).changes) {
                if (change.pressed) wipe(change.id.value, change.position, step) else lift(change.id.value, unit)
            }
        }
    }

    fun wipe(finger: Long, at: Offset, step: Float = 0f) {
        val swipe = open.getOrPut(finger) {
            // Nobody wipes that much; whoever does finds the first of it fogged again.
            if (swipes.size >= 24) swipes.removeFirst()
            Swipe(at, now).also { swipes.addLast(it) }
        }
        if ((at - swipe.last).getDistance() >= step) {
            swipe.path.lineTo(at.x, at.y)
            swipe.last = at
            if (at.y > swipe.lowest.y) swipe.lowest = at
        }
        swipe.since = now
        wet = true
    }

    fun lift(finger: Long, unit: Float) {
        val swipe = open.remove(finger) ?: return
        // The water that was pushed aside gathers and runs.
        for (at in setOf(swipe.last, swipe.lowest)) {
            if (drops.size >= 16) drops.removeFirst()
            drops.addLast(Drop(at + Offset((random.nextFloat() - 0.5f) * 16f * unit, 12f * unit), (90f + 190f * random.nextFloat()) * unit, now + 0.25f * random.nextFloat(), (2.6f + 1.6f * random.nextFloat()) * unit))
        }
    }

    /** Lets [seconds] pass. What has fogged over again is forgotten. */
    fun pass(seconds: Float) {
        now += seconds
        open.values.forEach { it.since = now }
        while (swipes.firstOrNull()?.let { clear(now - it.since) == 0f && it !in open.values } == true) swipes.removeFirst()
        while (drops.firstOrNull()?.let { clear(now - it.since) == 0f } == true) drops.removeFirst()
        if (swipes.isEmpty() && drops.isEmpty()) {
            wet = false
            now = 0f
        }
    }

    companion object {
        /** How clear the pane still is [age] seconds after it was wiped. */
        fun clear(age: Float): Float = ((17f - age) / 10f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

        /** How much of its way a drop has run after [age] seconds: it sticks and lets go. */
        fun run(age: Float): Float {
            val t = (age / 5.5f).coerceIn(0f, 1f)
            return (t + 0.055f * sin(t * 4f * PI.toFloat()) * (1f - t) * 2f).coerceIn(0f, 1f)
        }
    }
}

/** Breath on the window: everything behind it is a blur, except where a finger has wiped. It closes again by itself. */
@Composable
private fun FoggedWindow(stage: StageLayer, blurred: StageLayer?, breath: Breath, modifier: Modifier) {
    val dark = LocalLiquidGlassTokens.current.isDark
    val sky = LocalGlassSky.current
    val density = LocalDensity.current
    val dew = remember(density) { dew(density) }
    LaunchedEffect(breath) {
        snapshotFlow { breath.wet }.collect { wet ->
            if (!wet) return@collect
            var last = withFrameNanos { it }
            while (breath.wet) {
                delay(FRAME_MS)
                val now = withFrameNanos { it }
                breath.pass(((now - last) / 1e9f).coerceIn(0f, 0.1f))
                last = now
            }
        }
    }
    Box(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val white = sky.on(Color.White, if (dark) 0.5f else 0.25f)
        val much = if (dark) 0.17f else 0.50f
        val veil = Brush.verticalGradient(0f to white.copy(alpha = much * 0.72f), 0.5f to white.copy(alpha = much * 0.86f), 1f to white.copy(alpha = much), startY = 0f, endY = size.height.coerceAtLeast(1f))
        val beads = ShaderBrush(ImageShader(dew, TileMode.Repeated, TileMode.Repeated))
        val wide = 46.dp.toPx()
        val soft = List(4) { i -> Stroke(wide * (1f - 0.13f * i), cap = StrokeCap.Round, join = StrokeJoin.Round) }
        val rim = 1.dp.toPx()
        onDrawBehind {
            if (!stage.drawn) return@onDrawBehind
            drawLayer((blurred ?: stage).graphicsLayer)
            drawRect(veil)
            drawRect(beads, alpha = if (dark) 0.55f else 1f)
            val now = breath.now
            for (swipe in breath.swipes) {
                val clear = Breath.clear(now - swipe.since)
                if (clear <= 0f) continue
                // Four strokes on top of each other leave a soft border.
                for ((i, line) in soft.withIndex()) drawPath(swipe.path, Color.Black, alpha = if (i == soft.lastIndex) clear else 0.36f * clear, style = line, blendMode = BlendMode.DstOut)
            }
            for (drop in breath.drops) {
                val age = now - drop.since
                val clear = Breath.clear(age)
                if (age <= 0f || clear <= 0f) continue
                val y = drop.from.y + drop.way * Breath.run(age)
                val at = Offset(drop.from.x + 1.6f * rim * sin(y / (23f * rim)), y)
                drawLine(Color.Black, drop.from, at, drop.big * 1.5f, StrokeCap.Round, alpha = clear, blendMode = BlendMode.DstOut)
                val r = drop.big * 1.35f
                drawCircle(Brush.linearGradient(0f to Color.Black.copy(alpha = 0.22f), 0.5f to white.copy(alpha = 0.10f), 1f to white.copy(alpha = if (dark) 0.55f else 0.95f), start = at - Offset(r, r), end = at + Offset(r, r)), r, at, alpha = clear)
                drawCircle(Color.White, r * 0.24f, at - Offset(r * 0.34f, r * 0.38f), alpha = clear * if (dark) 0.6f else 0.95f)
            }
        }
    })
}

/** A tile of the fine drops that fog is made of. */
private fun dew(density: Density): ImageBitmap {
    val side = ceil(148f * density.density).toInt().coerceIn(32, 900)
    val tile = ImageBitmap(side, side)
    val r = Random(9)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(tile), Size(side.toFloat(), side.toFloat())) {
        repeat(620) {
            val big = (0.35f + 1.15f * r.nextFloat().let { n -> n * n * n }).dp.toPx()
            val at = Offset(big + r.nextFloat() * (side - 2 * big), big + r.nextFloat() * (side - 2 * big))
            drawCircle(Color.Black.copy(alpha = 0.07f), big, at + Offset(big * 0.3f, big * 0.4f))
            drawCircle(Color.White.copy(alpha = 0.10f + 0.24f * r.nextFloat()), big, at)
        }
    }
    return tile
}

// ---- A shooting star

/** In a clear night, now and then, while somebody is looking. */
@Composable
private fun ShootingStar(modifier: Modifier) {
    val at = remember { mutableFloatStateOf(-1f) }
    var from by remember { mutableStateOf(Offset(0.2f, 0.1f)) }
    LaunchedEffect(Unit) {
        if (!moves()) return@LaunchedEffect
        val r = Random.Default
        while (true) {
            delay(14_000L + r.nextLong(26_000L))
            if (UiActivity.featureOpen || UiActivity.millisSinceTouch > RESTS_AFTER_MS) continue
            from = Offset(0.10f + 0.65f * r.nextFloat(), 0.03f + 0.20f * r.nextFloat())
            val start = withFrameNanos { it }
            do at.floatValue = (withFrameNanos { it } - start) / 1e9f while (at.floatValue < 1f)
            at.floatValue = -1f
        }
    }
    Box(modifier.movesAlone().drawBehind {
        val t = at.floatValue
        if (t < 0f || size.width < 2f) return@drawBehind
        val long = size.minDimension
        val way = Offset(0.84f, 0.54f) * long * 0.72f
        val head = Offset(from.x * size.width, from.y * size.height) + way * (1f - (1f - t) * (1f - t))
        val tail = head - Offset(0.84f, 0.54f) * long * 0.34f * sin(t * PI.toFloat())
        val shine = sin(t * PI.toFloat())
        drawLine(Brush.linearGradient(0f to Color.White.copy(alpha = 0f), 1f to Color.White.copy(alpha = 0.9f * shine), start = tail, end = head), tail, head, 1.6.dp.toPx(), StrokeCap.Round)
        drawCircle(Brush.radialGradient(*fading(Color.White.copy(alpha = 0.8f * shine)), center = head, radius = 5.dp.toPx()), 5.dp.toPx(), head)
    })
}
