package com.example.ui.features

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** How much of the world fits from the upper edge to the lower one. */
internal const val PANORAMA_HEIGHT_DEGREES = 58f

/** The places one can look around in. Everything stands at a true direction, so it comes round again after a full turn. */
enum class Panorama(highest: Float) {
    LAKE_FUJI(40f), MILKY_WAY(58f), ATAMI(48f), ARASHIYAMA(32f);

    /** How far down and up there is something to see. */
    val ups = -19f..highest
}

/**
 * Where one looks: [turn] degrees to the right and [up] degrees above the horizon. A degree is as wide as it is high,
 * and as wide for one eye as for two.
 */
private class Look(private val scope: DrawScope, val turn: Float, val up: Float) {
    val w = scope.size.width
    val h = scope.size.height
    val degree = h / PANORAMA_HEIGHT_DEGREES
    val left = turn - w / 2 / degree
    val right = turn + w / 2 / degree

    /** The nearest of the turns at which something at [at] degrees is seen. */
    private fun near(at: Float): Float = ((at - turn) % 360f + 540f) % 360f - 180f

    fun x(at: Float) = w / 2 + near(at) * degree
    fun y(high: Float) = h / 2 - (high - up) * degree
    fun sees(at: Float, wide: Float) = abs(near(at)) < w / 2 / degree + wide

    /** From the left edge to the right one, in steps that a line needs to look smooth. */
    inline fun across(step: Float, each: (at: Float, x: Float) -> Unit) {
        // Whole steps of the world, not of the window: points that wander along a slope would make it shiver.
        var i = kotlin.math.floor(left / step).toInt()
        while (i * step <= right + step) {
            each(i * step, w / 2 + (i * step - turn) * degree)
            i++
        }
    }
}

private fun rad(degrees: Float) = degrees * PI.toFloat() / 180f

/** Hills that close after a full turn. */
private fun ridge(at: Float, seed: Int, rough: Float = 1f): Float {
    val a = rad(at)
    return sin(a * 3 + seed) * .42f + sin(a * 7 + seed * 2.3f) * .28f + (sin(a * 17 + seed * 1.7f) * .17f + sin(a * 41 + seed * .9f) * .08f + sin(a * 97 + seed * 3.1f) * .035f) * rough
}

private fun DrawScope.sky(look: Look, vararg stops: Pair<Float, Color>) {
    val top = stops.maxOf { it.first }
    drawRect(Brush.verticalGradient(*stops.sortedByDescending { it.first }.map { (high, color) -> (top - high) / top to color }.toTypedArray(), startY = look.y(top), endY = look.y(0f)))
}

private fun DrawScope.below(look: Look, high: Float, colors: List<Color>, depth: Float = 34f) {
    val y = look.y(high)
    if (y < size.height) drawRect(Brush.verticalGradient(colors, y, look.y(high - depth)), Offset(0f, y.coerceAtLeast(0f)), Size(size.width, size.height - y.coerceAtLeast(0f)))
}

private fun DrawScope.land(look: Look, color: Brush, foot: Float = -90f, step: Float = .5f, height: (Float) -> Float) {
    val path = Path()
    var first = true
    look.across(step) { at, x ->
        val y = look.y(height(at))
        if (first) path.moveTo(x, y) else path.lineTo(x, y)
        first = false
    }
    val y = look.y(foot).coerceAtLeast(size.height * -1f)
    path.lineTo(size.width * 1.2f, y)
    path.lineTo(size.width * -.2f, y)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.glow(center: Offset, radius: Float, color: Color) =
    drawCircle(Brush.radialGradient(0f to color, .35f to color.copy(alpha = color.alpha * .38f), 1f to color.copy(alpha = 0f), center = center, radius = radius), radius, center)

/** A bank of cloud: puffs over a flat foot, lit from above. */
private class Cloud(val at: Float, val high: Float, val wide: Float, seed: Int) {
    val puffs = Random(seed).let { r -> List(11) { i -> Triple((i / 10f - .5f) * wide, (sin(i / 10f * PI.toFloat()) * .13f + r.nextFloat() * .05f) * wide, (.09f + sin(i / 10f * PI.toFloat()) * .1f + r.nextFloat() * .03f) * wide) } }
}

private fun DrawScope.cloud(look: Look, cloud: Cloud, light: Color, shade: Color) {
    if (!look.sees(cloud.at, cloud.wide)) return
    val foot = look.y(cloud.high)
    clipRect(bottom = foot.coerceAtLeast(0f)) {
        val lit = Brush.verticalGradient(0f to light, .55f to light, 1f to shade, startY = foot - cloud.wide * .34f * look.degree, endY = foot)
        cloud.puffs.forEach { (dx, dy, r) -> drawCircle(lit, r * look.degree, Offset(look.x(cloud.at) + dx * look.degree, look.y(cloud.high + dy))) }
    }
}

// ---------------------------------------------------------------------------------------------------------------------

private object LakeFuji {
    const val SUN = 38f
    val clouds = List(9) { i -> Triple(Random(i).nextFloat() * 360f, 9f + Random(i + 50).nextFloat() * 24f, 12f + Random(i + 90).nextFloat() * 22f) }
    val glitter = Random(5).let { r -> List(260) { Triple((r.nextFloat() - .5f) * (r.nextFloat() * 2f), r.nextFloat().pow(1.4f), r.nextFloat()) } }
    val waves = Random(8).let { r -> List(240) { Triple(r.nextFloat() * 360f, r.nextFloat().pow(1.7f), .6f + r.nextFloat() * 2f) } }

    /** The long even flanks and the small flat crown that make it Fuji and no other mountain. */
    fun fuji(at: Float): Float {
        val d = abs(((at % 360f) + 540f) % 360f - 180f)
        val crown = 21.5f + sin(at * 2.1f) * .22f + sin(at * 5.3f) * .12f
        return if (d < 2f) crown else (crown + 1.2f) * exp(-(d - 2f) / 13.5f) - 1.2f
    }

    fun snow(at: Float): Float = 14.2f + 1.7f * sin(at * 1.3f + 1f) + 1.3f * abs(sin(at * 2.6f)) - .5f * abs(sin(at * 6.1f))
}

private fun DrawScope.lakeFuji(look: Look) {
    sky(look, 62f to Color(0xFF26356F), 34f to Color(0xFF6C6BA8), 18f to Color(0xFFE59A9C), 8f to Color(0xFFFFC48A), 0f to Color(0xFFFFE6B0))
    if (look.y(0f) > 0f) {
        val sun = Offset(look.x(LakeFuji.SUN), look.y(5.5f))
        if (look.sees(LakeFuji.SUN, 60f)) glow(sun, look.degree * 46f, Color(0xFFFFE3A0).copy(alpha = .85f))
        // Bands of cloud lit from below.
        LakeFuji.clouds.forEach { (at, high, wide) ->
            if (look.sees(at, wide)) for (i in 0..3) {
                val w = wide * (1f - i * .2f) * look.degree
                val t = (.5f + .3f * i) * look.degree
                val c = Offset(look.x(at + i * 1.7f - 2f), look.y(high + i * .55f))
                drawOval(lerp(Color(0xFFFF9E86), Color(0xFFB79AC8), high / 34f).copy(alpha = .30f), Offset(c.x - w / 2, c.y - t / 2), Size(w, t))
            }
        }
        if (look.sees(LakeFuji.SUN, 6f)) drawCircle(Color(0xFFFFFBEA), look.degree * 1.7f, sun)
        land(look, Brush.verticalGradient(listOf(Color(0xFF7F86B8), Color(0xFFB9A3BD)), look.y(7f), look.y(0f))) { 3.1f + ridge(it, 4) * 2.4f }
        land(look, Brush.verticalGradient(0f to Color(0xFF46538F), .7f to Color(0xFF6E6FA3), 1f to Color(0xFFA58FB2), startY = look.y(22f), endY = look.y(0f)), step = .25f) { LakeFuji.fuji(it) }
        fujiSnow(look)
        land(look, Brush.verticalGradient(listOf(Color(0xFF3C4A73), Color(0xFF6A6A93)), look.y(4f), look.y(0f))) { 1.3f + ridge(it, 9) * 1.5f + abs(sin(rad(it) * 90)) * .12f }
    }
    // The lake, with the mountain standing on its head in it.
    below(look, 0f, listOf(Color(0xFFFFD9A6), Color(0xFFD79AA2), Color(0xFF6E6CA0), Color(0xFF34406F)), depth = 32f)
    val shore = look.y(0f)
    if (shore < size.height) {
        clipRect(top = shore.coerceAtLeast(0f)) {
            val mirrored = Path()
            var first = true
            look.across(.4f) { at, x ->
                val deep = LakeFuji.fuji(at).coerceAtLeast(0f) * .62f
                val y = look.y(-deep) 
                val shiver = sin(deep * 5f + at) * deep * .02f * look.degree
                if (first) mirrored.moveTo(x, shore) else mirrored.lineTo(x + shiver, y)
                first = false
            }
            mirrored.lineTo(size.width * 1.2f, shore)
            mirrored.close()
            drawPath(mirrored, Brush.verticalGradient(0f to Color(0xFF5C5F95).copy(alpha = .75f), .58f to Color(0xFF55609A).copy(alpha = .55f), .74f to Color(0xFFE3D3E6).copy(alpha = .62f), 1f to Color(0xFFF2DDE2).copy(alpha = .5f), startY = shore, endY = look.y(-14f)))
            LakeFuji.waves.forEach { (at, deep, wide) ->
                if (look.sees(at, wide * 3)) {
                    val y = look.y(-.4f - deep * 24f)
                    val half = wide * (.5f + deep * 2.4f) * look.degree / 2
                    drawLine(Color.White.copy(alpha = .10f + .10f * (1 - deep)), Offset(look.x(at) - half, y), Offset(look.x(at) + half, y), (.05f + deep * .16f) * look.degree)
                }
            }
            if (look.sees(LakeFuji.SUN, 14f)) LakeFuji.glitter.forEach { (side, deep, wide) ->
                val y = look.y(-.3f - deep * 26f)
                val x = look.x(LakeFuji.SUN + side * (1.4f + deep * 9f))
                val half = (.18f + wide * .5f) * (.5f + deep * 1.8f) * look.degree
                drawLine(Color(0xFFFFF0C4).copy(alpha = .85f - deep * .5f), Offset(x - half, y), Offset(x + half, y), (.07f + deep * .22f) * look.degree, StrokeCap.Round)
            }
        }
    }
    // Pines on the near shore, open where the mountain is.
    land(look, Brush.verticalGradient(listOf(Color(0xFF1B2340), Color(0xFF0E1428)), look.y(-14f), look.y(-32f)), step = .22f) { at ->
        val d = abs(((at % 360f) + 540f) % 360f - 180f)
        val wood = ((d - 26f) / 40f).coerceIn(0f, 1f)
        // Three rows of firs of their own breadth, the taller one hides the others.
        val firs = maxOf(fir(at, 3f, 1, 11f), fir(at + 1.1f, 4.5f, 2, 14.5f), fir(at + 2.3f, 7.2f, 3, 17f))
        -21f + ridge(at, 2) * 1.2f + wood * (4f + firs)
    }
}

/** The outline of one row of firs: every tree has its own height, and boughs that hang in steps. */
private fun fir(at: Float, wide: Float, row: Int, tall: Float): Float {
    val number = kotlin.math.floor(at / wide)
    // After a full turn the same tree stands there again.
    val tree = ((number % (360f / wide)) + 360f / wide) % (360f / wide)
    fun chance(of: Int) = (sin(tree * 12.99f + row * 78.2f + of * 37.7f) * 437.58f).let { it - kotlin.math.floor(it) }
    val high = tall * (.45f + .55f * chance(1))
    val side = abs(at / wide - number - .5f - (chance(2) - .5f) * .3f) * 2.6f
    val bough = 1f - side
    return (high * (bough + .055f * sin(bough * 34f))).coerceAtLeast(0f)
}

private fun DrawScope.fujiSnow(look: Look) {
    if (!look.sees(0f, 12f)) return
    val snow = Path()
    val rim = mutableListOf<Offset>()
    val hem = mutableListOf<Offset>()
    var at = -9f
    while (at <= 9f) {
        val top = LakeFuji.fuji(at)
        val low = LakeFuji.snow(at)
        if (top > low) {
            rim += Offset(look.x(at), look.y(top) - 1f)
            hem += Offset(look.x(at), look.y(low))
        }
        at += .15f
    }
    if (rim.size < 3) return
    snow.moveTo(rim[0].x, rim[0].y)
    rim.forEach { snow.lineTo(it.x, it.y) }
    hem.asReversed().forEach { snow.lineTo(it.x, it.y) }
    snow.close()
    // Morning light comes from the right.
    drawPath(snow, Brush.horizontalGradient(listOf(Color(0xFFB9BEE6), Color(0xFFE7D7E8), Color(0xFFFFEBDD)), look.x(-7f), look.x(7f)))
}

// ---------------------------------------------------------------------------------------------------------------------

private object MilkyWay {
    class Star(val at: Float, val high: Float, val size: Float, val color: Color)

    private val tints = listOf(Color.White, Color(0xFFDCE6FF), Color(0xFFFFF1D6), Color(0xFFBFD3FF), Color(0xFFFFDCC2))

    /** The river of stars rises in the east, passes high and sets in the west, where a full turn finds it again. */
    fun river(at: Float) = 30f + 34f * sin(rad(at))

    val stars = Random(11).let { r ->
        List(1500) {
            val at = r.nextFloat() * 360f
            // Evenly over the sky, not crowded overhead.
            val high = asin(r.nextFloat()) * 180f / PI.toFloat()
            Star(at, high, .065f + r.nextFloat().pow(6f) * .2f, tints[r.nextInt(tints.size)])
        }
    }
    val dust = Random(3).let { r ->
        List(4200) {
            val at = r.nextFloat() * 360f
            val away = (r.nextFloat() + r.nextFloat() + r.nextFloat() - 1.5f) * 11f
            Star(at, river(at) + away, .03f + r.nextFloat() * .05f, tints[r.nextInt(3)])
        }
    }
    val haze = Random(7).let { r ->
        List(80) { i ->
            val at = i * 4.5f + r.nextFloat() * 3f
            Star(at, river(at) + (r.nextFloat() - .5f) * 7f, 7f + r.nextFloat() * 7f, listOf(Color(0xFF7C8FE0), Color(0xFFB48BD8), Color(0xFFE6B7B0))[r.nextInt(3)])
        }
    }
    /** The dark lane down its middle. */
    val lane = Random(9).let { r -> List(70) { i -> (i * 5.15f).let { at -> Star(at, river(at) + (r.nextFloat() - .5f) * 2.6f, 2.2f + r.nextFloat() * 2.4f, Color(0xFF0A1030)) } } }
    val dipper = listOf(-34f to 24f, -28f to 27.5f, -23f to 26f, -17.5f to 24.5f, -15.5f to 19f, -7.5f to 18.5f, -6f to 24.8f)
}

private fun DrawScope.milkyWay(look: Look) {
    sky(look, 80f to Color(0xFF050817), 40f to Color(0xFF0C1433), 14f to Color(0xFF1B2A56), 4f to Color(0xFF39507C), 0f to Color(0xFF6A7C96))
    MilkyWay.haze.forEach { if (look.sees(it.at, it.size)) glow(Offset(look.x(it.at), look.y(it.high)), it.size * look.degree, it.color.copy(alpha = .30f)) }
    MilkyWay.lane.forEach { if (look.sees(it.at, it.size)) glow(Offset(look.x(it.at), look.y(it.high)), it.size * look.degree, it.color.copy(alpha = .34f)) }
    // Thousands of faint ones, as a few bundles of points instead of one circle each.
    val faint = Array(3) { mutableListOf<Offset>() }
    MilkyWay.dust.forEachIndexed { i, s -> if (look.sees(s.at, 1f)) faint[i % 3] += Offset(look.x(s.at), look.y(s.high)) }
    faint.forEachIndexed { i, points -> drawPoints(points, PointMode.Points, Color(0xFFE6ECFF).copy(alpha = .35f + .2f * i), look.degree * (.12f + .04f * i), StrokeCap.Round) }
    MilkyWay.stars.forEach { s ->
        if (look.sees(s.at, 2f)) {
            val c = Offset(look.x(s.at), look.y(s.high))
            // Low ones drown in the haze over the hills.
            val clear = (s.high / 12f).coerceIn(.15f, 1f)
            if (s.size > .16f) glow(c, s.size * look.degree * 7f, s.color.copy(alpha = .30f * clear))
            drawCircle(s.color.copy(alpha = clear), s.size * look.degree, c)
        }
    }
    if (look.sees(-20f, 20f)) MilkyWay.dipper.forEach { (at, high) ->
        val c = Offset(look.x(at), look.y(high))
        glow(c, look.degree * 1.5f, Color(0xFFCFE0FF).copy(alpha = .5f))
        drawCircle(Color.White, look.degree * .24f, c)
    }
    if (look.sees(26f, 14f)) {
        val head = Offset(look.x(20f), look.y(33f))
        val tail = Offset(look.x(33f), look.y(41f))
        drawLine(Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), head, tail), head, tail, look.degree * .2f, StrokeCap.Round)
    }
    land(look, Brush.verticalGradient(listOf(Color(0xFF22304F), Color(0xFF31415F)), look.y(8f), look.y(0f))) { 4.2f + ridge(it, 6) * 3.6f }
    land(look, Brush.verticalGradient(listOf(Color(0xFF131C33), Color(0xFF1B2740)), look.y(4f), look.y(-4f))) { 1f + ridge(it, 13) * 2f }
    land(look, Brush.verticalGradient(listOf(Color(0xFF0D1624), Color(0xFF070B12)), look.y(-3f), look.y(-26f)), step = .3f) { -5f + ridge(it, 1, .4f) * 2f + abs(sin(it * 11f)) * .35f }
    if (look.sees(6f, 14f)) tent(look)
}

private fun DrawScope.tent(look: Look) {
    val d = look.degree
    fun p(at: Float, high: Float) = Offset(look.x(6f) + at * d, look.y(high))
    glow(p(0f, -7f), d * 17f, Color(0xFFFFB45C).copy(alpha = .42f))
    fun shape(points: List<Offset>) = Path().apply { points.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
    drawPath(shape(listOf(p(-5.6f, -10f), p(0f, -3.4f), p(5.6f, -10f))), Brush.radialGradient(listOf(Color(0xFFFFE2A0), Color(0xFFF08A3C), Color(0xFFB4502A)), p(0f, -8.6f), d * 6.4f))
    drawPath(shape(listOf(p(-1.5f, -10f), p(0f, -4.6f), p(1.5f, -10f))), Color(0xFFFFF1C9))
    drawLine(Color(0xFF7A3520), p(0f, -3.2f), p(-5.8f, -10.1f), d * .16f)
    drawLine(Color(0xFF7A3520), p(0f, -3.2f), p(5.8f, -10.1f), d * .16f)
    // Two who look up.
    for ((x, tall) in listOf(8.6f to 3.1f, 10.5f to 2.1f)) {
        drawRoundRect(Color(0xFF05080E), p(x - .55f, -10.2f + tall * .72f), Size(1.1f * d, tall * .72f * d), CornerRadius(.5f * d))
        drawCircle(Color(0xFF05080E), .5f * d, p(x, -10.2f + tall * .92f))
    }
}

// ---------------------------------------------------------------------------------------------------------------------

private object Atami {
    val clouds = listOf(Cloud(-28f, 8f, 26f, 1), Cloud(24f, 13f, 34f, 2), Cloud(72f, 7f, 22f, 3), Cloud(118f, 16f, 30f, 4), Cloud(-75f, 14f, 30f, 5), Cloud(-120f, 9f, 24f, 6), Cloud(168f, 24f, 28f, 7))
    val sparkle = Random(21).let { r -> List(520) { Triple(r.nextFloat() * 360f, r.nextFloat().pow(1.8f), r.nextFloat()) } }

    class House(val at: Float, val foot: Float, val wide: Float, val tall: Float, val color: Color, val floors: Int)

    val houses = Random(4).let { r ->
        List(64) {
            val at = 118f + r.nextFloat() * 132f
            val up = r.nextFloat()
            House(at, .4f + up * 7.5f, 1.6f + r.nextFloat() * 2.6f, 1.6f + r.nextFloat() * (3.4f - up * 1.6f), listOf(Color(0xFFFDF8EF), Color(0xFFF2E3CC), Color(0xFFFFFFFF), Color(0xFFE7D3C3), Color(0xFFD9E3E8))[r.nextInt(5)], 3 + r.nextInt(5))
        }.sortedByDescending { it.foot }
    }

    /** The town climbs the hills behind the beach. */
    fun hill(at: Float): Float {
        val d = abs(((at - 184f) % 360f + 540f) % 360f - 180f)
        val rise = ((86f - d) / 40f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        return -1f + rise * (13f + ridge(at, 5) * 5f)
    }
}

private fun DrawScope.atami(look: Look) {
    sky(look, 70f to Color(0xFF1C6FD0), 30f to Color(0xFF55A8EE), 10f to Color(0xFFA9DBF8), 0f to Color(0xFFE2F5FA))
    if (look.sees(50f, 40f)) {
        val sun = Offset(look.x(50f), look.y(36f))
        glow(sun, look.degree * 30f, Color.White.copy(alpha = .85f))
        drawCircle(Color.White, look.degree * 2.2f, sun)
    }
    Atami.clouds.forEach { cloud(look, it, Color.White, Color(0xFFBFD9EC)) }
    land(look, Brush.verticalGradient(listOf(Color(0xFF9CC3DA), Color(0xFFC4DFE9)), look.y(3f), look.y(0f))) { at -> (1f - (abs(((at + 60f) % 360f + 540f) % 360f - 180f) / 34f).pow(2)) * (2.4f + ridge(at, 8) * 1.4f) }
    below(look, 0f, listOf(Color(0xFF3F9FD0), Color(0xFF1B86C4), Color(0xFF1FA6C6), Color(0xFF5FD0CF), Color(0xFFA9E6D8)), depth = 22f)
    Atami.sparkle.forEach { (at, deep, wide) ->
        if (look.sees(at, 4f)) {
            val towardSun = (1f - abs(((at - 50f) % 360f + 540f) % 360f - 180f) / 40f).coerceIn(0f, 1f)
            val half = (.25f + wide * .8f) * (.4f + deep * 1.6f) * look.degree
            val y = look.y(-.3f - deep * 17f)
            drawLine(Color.White.copy(alpha = .16f + towardSun * .6f), Offset(look.x(at) - half, y), Offset(look.x(at) + half, y), (.05f + deep * .13f) * look.degree, StrokeCap.Round)
        }
    }
    hatsushima(look)
    if (look.sees(26f, 6f)) sail(look, 27f, 1f)
    if (look.sees(-22f, 6f)) sail(look, -24f, .6f)
    // The hill with the town, and its trees.
    land(look, Brush.verticalGradient(listOf(Color(0xFF3F8A57), Color(0xFF2C6B49)), look.y(16f), look.y(0f)), foot = -.6f, step = .3f) { at -> Atami.hill(at).coerceAtLeast(-.6f) + if (Atami.hill(at) > 0f) abs(sin(at * 5.1f)) * .5f + abs(sin(at * 2.3f)) * .5f else 0f }
    Atami.houses.forEach { house ->
        if (house.foot < Atami.hill(house.at) - .6f && look.sees(house.at, house.wide)) {
            val d = look.degree
            val x = look.x(house.at) - house.wide * d / 2
            val y = look.y(house.foot + house.tall)
            drawRect(house.color, Offset(x, y), Size(house.wide * d, house.tall * d))
            drawRect(Color.Black.copy(alpha = .10f), Offset(x + house.wide * d * .72f, y), Size(house.wide * d * .28f, house.tall * d))
            val rows = (house.tall / .62f).toInt().coerceAtLeast(1)
            for (row in 0 until rows) for (col in 0 until house.floors)
                drawRect(Color(0xFF6E9DB8), Offset(x + (col + .25f) * house.wide * d / house.floors, y + (row + .3f) * house.tall * d / rows), Size(house.wide * d / house.floors * .5f, house.tall * d / rows * .42f))
        }
    }
    // The beach runs all the way round where one stands.
    fun edge(at: Float, seed: Int) = sin(rad(at) * 9 + seed) * .7f + sin(rad(at) * 23 + seed * 2f) * .3f
    land(look, Brush.verticalGradient(listOf(Color.White.copy(alpha = .85f), Color.White.copy(alpha = .35f)), look.y(-14f), look.y(-19f))) { -15.2f + edge(it, 1) }
    land(look, Brush.verticalGradient(listOf(Color(0xFFD9BE92), Color(0xFFEED9AE), Color(0xFFF7E8C6)), look.y(-15.5f), look.y(-34f))) { -16.4f + edge(it, 1) }
    land(look, Brush.verticalGradient(listOf(Color(0xFFF1DDB4), Color(0xFFF9ECCD)), look.y(-19f), look.y(-34f))) { -19.6f + edge(it, 3) * .8f }
    if (look.sees(12f, 10f)) parasol(look, 13f)
    palm(look, -41f, 1f, 1f)
    palm(look, 43f, .86f, -1f)
    palm(look, 96f, 1.05f, 1f)
    palm(look, -110f, .95f, -1f)
}

private fun DrawScope.hatsushima(look: Look) {
    if (!look.sees(0f, 14f)) return
    val path = Path().apply {
        moveTo(look.x(-9.5f), look.y(0f))
        var at = -9.5f
        while (at <= 9.5f) {
            val edge = (1f - (abs(at) / 9.5f).pow(5f))
            lineTo(look.x(at), look.y(edge * (1.9f + .3f * sin(at * .8f) + .16f * abs(sin(at * 6f)))))
            at += .15f
        }
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(Color(0xFF4E9B63), Color(0xFF2F7352)), look.y(2.4f), look.y(0f)))
    drawLine(Color(0xFFE9DFC4), Offset(look.x(-8.8f), look.y(.12f)), Offset(look.x(8.8f), look.y(.12f)), look.degree * .24f)
    drawRect(Color.White, Offset(look.x(4f), look.y(3.5f)), Size(look.degree * .5f, look.degree * 1.7f))
    drawRect(Color(0xFFE05A4C), Offset(look.x(4f), look.y(3.9f)), Size(look.degree * .5f, look.degree * .45f))
}

private fun DrawScope.sail(look: Look, at: Float, big: Float) {
    val d = look.degree * big
    val x = look.x(at)
    val y = look.y(-1.6f * big)
    drawPath(Path().apply { moveTo(x, y); lineTo(x, y - 5f * d); lineTo(x + 2.7f * d, y); close() }, Color.White)
    drawPath(Path().apply { moveTo(x - .25f * d, y); lineTo(x - .25f * d, y - 4.2f * d); lineTo(x - 1.9f * d, y); close() }, Color(0xFFFFD9CF))
    drawPath(Path().apply { moveTo(x - 2.3f * d, y + .2f * d); lineTo(x + 3f * d, y + .2f * d); lineTo(x + 2.2f * d, y + 1f * d); lineTo(x - 1.6f * d, y + 1f * d); close() }, Color(0xFFDB4B3F))
}

private fun DrawScope.parasol(look: Look, at: Float) {
    val d = look.degree
    val c = Offset(look.x(at), look.y(-14.5f))
    drawOval(Color(0xFFB99A6B).copy(alpha = .45f), Offset(c.x - 1f * d, c.y + 7.6f * d), Size(8f * d, 1.3f * d))
    drawLine(Color(0xFFF5F2EA), c, Offset(c.x + .7f * d, c.y + 8f * d), d * .3f)
    for (i in 0..5) drawArc(if (i % 2 == 0) Color(0xFFFF6B5E) else Color.White, 180f + i * 30f, 30f, true, Offset(c.x - 5f * d, c.y - 2.6f * d), Size(10f * d, 6.2f * d))
    drawRoundRect(Color(0xFF3CB9C6), Offset(c.x + 2.6f * d, c.y + 7.1f * d), Size(5.6f * d, .8f * d), CornerRadius(.4f * d))
}

private fun DrawScope.palm(look: Look, at: Float, big: Float, lean: Float) {
    if (!look.sees(at, 26f)) return
    val d = look.degree * big
    val foot = Offset(look.x(at), look.y(-25f))
    val head = Offset(foot.x + 5.5f * d * lean, foot.y - 33f * d)
    val trunk = Path().apply {
        moveTo(foot.x - 1f * d, foot.y)
        quadraticTo(foot.x - 1.2f * d + .6f * d * lean, foot.y - 18f * d, head.x - .45f * d, head.y)
        lineTo(head.x + .45f * d, head.y)
        quadraticTo(foot.x + .9f * d + .6f * d * lean, foot.y - 18f * d, foot.x + 1.1f * d, foot.y)
        close()
    }
    drawPath(trunk, Brush.horizontalGradient(listOf(Color(0xFF7B5B3E), Color(0xFFB08A5E)), foot.x - d, foot.x + 5f * d))
    for (i in 0..8) {
        val a = rad(200f + i * 17.5f)
        val reach = (11.5f + 2f * sin(i * 2.4f)) * d
        val tip = Offset(head.x + cos(a) * reach, head.y + sin(a) * reach * .55f + 4.6f * d * abs(cos(a)))
        val bend = Offset(head.x + cos(a) * reach * .55f, head.y + sin(a) * reach * .85f - 1.6f * d)
        val leaf = Path().apply {
            moveTo(head.x, head.y)
            quadraticTo(bend.x, bend.y - 1.1f * d, tip.x, tip.y)
            quadraticTo(bend.x, bend.y + 1.9f * d, head.x, head.y)
            close()
        }
        drawPath(leaf, if (i % 2 == 0) Color(0xFF2F8F57) else Color(0xFF45AE67))
        drawPath(Path().apply { moveTo(head.x, head.y); quadraticTo(bend.x, bend.y, tip.x, tip.y) }, Color(0xFFB4E08D).copy(alpha = .7f), style = Stroke(.16f * d))
    }
    for (i in -1..1) drawCircle(Color(0xFF6B4A2C), .75f * d, Offset(head.x + i * 1f * d, head.y + (1f - abs(i) * .4f) * d))
}

// ---------------------------------------------------------------------------------------------------------------------

private object Arashiyama {
    class Cane(val foot: Float, val at: Float, val wide: Float, val lean: Float, val shade: Float, val joint: Float)

    /** Open toward the river, thick everywhere else, and a path straight ahead. */
    private fun canes(seed: Int, count: Int, wide: Float, clear: Float) = Random(seed).let { r ->
        List(count) { Cane(r.nextFloat(), clear + r.nextFloat() * (120f - 2 * clear) + if (r.nextBoolean()) 0f else -120f, wide * (.7f + r.nextFloat() * .6f), (r.nextFloat() - .5f) * 3f, r.nextFloat(), 5f + r.nextFloat() * 3f) }
    }

    val far = canes(1, 260, .55f, 2.4f)
    val middle = canes(2, 130, 1.05f, 6.5f)
    val near = canes(3, 46, 2.1f, 15f)
    val leaves = Random(6).let { r -> List(620) { floatArrayOf(-122f + r.nextFloat() * 244f, 20f + r.nextFloat().pow(.7f) * 34f, 25f + r.nextFloat() * 130f, 1.3f + r.nextFloat() * 2.2f, r.nextFloat()) } }
    val woods = Random(12).let { r -> List(420) { floatArrayOf(118f + r.nextFloat() * 124f, r.nextFloat(), .8f + r.nextFloat() * 1.5f, r.nextFloat()) }.sortedByDescending { it[1] } }
    val ripples = Random(14).let { r -> List(150) { Triple(116f + r.nextFloat() * 128f, r.nextFloat().pow(1.5f), .5f + r.nextFloat() * 1.8f) } }

    fun mountain(at: Float) = 12f + ridge(at, 3) * 7f
}

private fun DrawScope.arashiyama(look: Look) {
    sky(look, 62f to Color(0xFF8CC6E8), 26f to Color(0xFFC6E6F0), 8f to Color(0xFFEAF4E4), 0f to Color(0xFFF8F6DE))
    if (look.sees(180f, 66f)) river(look)
    if (!look.sees(0f, 122f)) return
    // The light falls in at the end of the path.
    glow(Offset(look.x(0f), look.y(4f)), look.degree * 40f, Color(0xFFFFFBD8).copy(alpha = .9f))
    land(look, Brush.verticalGradient(listOf(Color(0xFFB9D68A), Color(0xFF8DB763)), look.y(3f), look.y(-4f)), step = .4f) { .8f + abs(sin(it * 1.9f)) * .5f - ((abs(((it % 360f) + 540f) % 360f - 180f) - 112f) / 8f).coerceIn(0f, 1f) * 60f }
    canes(look, Arashiyama.far, Color(0xFFCDE59A), Color(0xFFA2C973), -1.2f)
    ground(look)
    canes(look, Arashiyama.middle, Color(0xFF9CCB5C), Color(0xFF5E9A3C), -2.5f, 8f)
    // Shafts of light between the canes.
    for (i in -3..3) if (look.sees(i * 9f, 20f)) {
        val x = look.x(i * 9f + 3f)
        drawPath(
            Path().apply { moveTo(x + 9f * look.degree, look.y(46f)); lineTo(x + 13f * look.degree, look.y(46f)); lineTo(x + 1f * look.degree, look.y(-12f)); lineTo(x - 6f * look.degree, look.y(-12f)); close() },
            Brush.verticalGradient(listOf(Color(0xFFFFFFE0).copy(alpha = .26f), Color(0xFFFFFFE0).copy(alpha = 0f)), look.y(46f), look.y(-12f))
        )
    }
    fence(look)
    canes(look, Arashiyama.near, Color(0xFF7DB648), Color(0xFF3B7429), -52f)
    val leaf = Path()
    val bright = Path()
    Arashiyama.leaves.forEach { (at, high, turned, long, tint) ->
        if (look.sees(at, 4f)) {
            val c = Offset(look.x(at), look.y(high))
            val a = rad(turned)
            val tip = Offset(c.x + cos(a) * long * look.degree, c.y + sin(a) * long * look.degree)
            val side = Offset(-sin(a), cos(a)) * (long * .13f * look.degree)
            val half = Offset((c.x + tip.x) / 2, (c.y + tip.y) / 2)
            (if (tint > .5f) bright else leaf).run {
                moveTo(c.x, c.y)
                quadraticTo(half.x + side.x, half.y + side.y, tip.x, tip.y)
                quadraticTo(half.x - side.x, half.y - side.y, c.x, c.y)
            }
        }
    }
    drawPath(leaf, Color(0xFF3F8A34))
    drawPath(bright, Color(0xFF8FCB55))
}

private operator fun FloatArray.component5() = this[4]

private fun DrawScope.canes(look: Look, all: List<Arashiyama.Cane>, light: Color, dark: Color, nearest: Float, spread: Float = 0f) {
    all.forEach { cane ->
        val foot = nearest - cane.foot * spread
        if (!look.sees(cane.at, cane.wide + 4f)) return@forEach
        val d = look.degree
        val low = Offset(look.x(cane.at), look.y(foot))
        val top = Offset(low.x + cane.lean * d, look.y(62f))
        val lit = lerp(light, dark, cane.shade * .7f)
        // A little moss about its foot, so that it stands in the ground and not on it.
        if (spread > 0f) drawOval(Color(0xFF6FA045), Offset(low.x - cane.wide * d * 1.5f, low.y - cane.wide * d * .35f), Size(cane.wide * d * 3f, cane.wide * d * .9f))
        drawLine(Brush.horizontalGradient(0f to dark, .35f to lit, .6f to lerp(lit, Color.White, .28f), 1f to dark, startX = low.x - cane.wide * d / 2, endX = low.x + cane.wide * d / 2 + abs(cane.lean) * .01f), low, top, cane.wide * d)
        var high = foot + cane.joint * .6f
        while (high < 60f) {
            val along = (high - foot) / (62f - foot)
            val x = low.x + (top.x - low.x) * along
            val y = look.y(high)
            if (y in 0f..size.height) {
                drawLine(dark.copy(alpha = .8f), Offset(x - cane.wide * d * .54f, y), Offset(x + cane.wide * d * .54f, y), cane.wide * d * .13f)
                if (spread > 0f || cane.wide > 1.4f) drawLine(Color.White.copy(alpha = .35f), Offset(x - cane.wide * d * .5f, y + cane.wide * d * .13f), Offset(x + cane.wide * d * .5f, y + cane.wide * d * .13f), cane.wide * d * .09f)
            }
            high += cane.joint
        }
    }
}

/** Moss to both sides, and the path that runs into the light. */
private fun DrawScope.ground(look: Look) {
    land(look, Brush.verticalGradient(listOf(Color(0xFF8FB760), Color(0xFF5B8A3B), Color(0xFF35622B)), look.y(-1f), look.y(-30f)), step = .4f) { at ->
        // At its end the ground falls away to the river.
        val past = ((abs(((at % 360f) + 540f) % 360f - 180f) - 112f) / 13f).coerceIn(0f, 1f)
        -.8f + abs(sin(at * 2.7f)) * .35f - past * past * 52f
    }
    if (!look.sees(0f, 40f)) return
    val path = Path().apply {
        moveTo(look.x(0f) - 1.5f * look.degree, look.y(-.6f))
        lineTo(look.x(0f) + 1.5f * look.degree, look.y(-.6f))
        lineTo(look.x(0f) + 34f * look.degree, look.y(-60f))
        lineTo(look.x(0f) - 34f * look.degree, look.y(-60f))
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFBF3D2), Color(0xFFD9C79C), Color(0xFFA9946B)), look.y(-.6f), look.y(-34f)))
}

/** The low fences of brushwood along the path. */
private fun DrawScope.fence(look: Look) {
    for (side in listOf(-1f, 1f)) for (i in 0..15) {
        // Nearer ones stand further out, lower and larger.
        val near = (i / 15f).pow(1.8f)
        val at = side * (2.2f + near * 50f)
        if (!look.sees(at, 8f)) continue
        val foot = look.y(-1.4f - near * 26f)
        val tall = (1.1f + near * 11f) * look.degree
        val x = look.x(at)
        val next = ((i + 1) / 15f).pow(1.8f)
        val x2 = look.x(side * (2.2f + next * 50f))
        val foot2 = look.y(-1.4f - next * 26f)
        val tall2 = (1.1f + next * 11f) * look.degree
        if (abs(x2 - x) < size.width) {
            drawPath(Path().apply { moveTo(x, foot); lineTo(x, foot - tall); lineTo(x2, foot2 - tall2); lineTo(x2, foot2); close() }, if (i % 2 == 0) Color(0xFF8A7146) else Color(0xFF967C4E))
            drawLine(Color(0xFF5D4A2B), Offset(x, foot - tall * .97f), Offset(x2, foot2 - tall2 * .97f), tall * .09f, StrokeCap.Round)
            drawLine(Color(0xFF5D4A2B).copy(alpha = .7f), Offset(x, foot - tall * .45f), Offset(x2, foot2 - tall2 * .45f), tall * .05f)
        }
    }
}

/** Behind one's back: the river, the wooded hill and the bridge that carries the moon across. */
private fun DrawScope.river(look: Look) {
    land(look, Brush.verticalGradient(listOf(Color(0xFFA9C9C9), Color(0xFFCADFD2)), look.y(18f), look.y(0f))) { 12f + ridge(it, 7) * 5f }
    land(look, Brush.verticalGradient(listOf(Color(0xFF5B8B56), Color(0xFF3F6E45)), look.y(18f), look.y(0f)), step = .3f) { Arashiyama.mountain(it) }
    // Maples and cherries among the green.
    Arashiyama.woods.forEach { (at, along, big, tint) ->
        if (look.sees(at, 3f)) {
            val high = .6f + along * (Arashiyama.mountain(at) - 1f)
            val color = when {
                tint < .16f -> Color(0xFFD9632F)
                tint < .28f -> Color(0xFFE9A13B)
                tint < .36f -> Color(0xFFC23B32)
                tint < .7f -> Color(0xFF5F9A55)
                else -> Color(0xFF7BB062)
            }
            val c = Offset(look.x(at), look.y(high))
            drawCircle(lerp(color, Color.Black, .22f), big * look.degree, c)
            drawCircle(lerp(color, Color.White, .10f), big * .72f * look.degree, Offset(c.x - big * .2f * look.degree, c.y - big * .26f * look.degree))
        }
    }
    below(look, 0f, listOf(Color(0xFF8FBDB2), Color(0xFF5F9DA6), Color(0xFF3F7F92)), depth = 26f)
    Arashiyama.ripples.forEach { (at, deep, wide) ->
        if (look.sees(at, 6f)) {
            val y = look.y(-.6f - deep * 24f)
            val half = wide * (.5f + deep * 2f) * look.degree
            drawLine(Color.White.copy(alpha = .22f), Offset(look.x(at) - half, y), Offset(look.x(at) + half, y), (.05f + deep * .14f) * look.degree, StrokeCap.Round)
        }
    }
    val d = look.degree
    // Rising very slightly toward its middle.
    fun deck(at: Float) = 2.6f + 1.1f * (1f - ((at - 180f) / 46f).pow(2))
    val brown = Color(0xFF6D4A32)
    val pale = Color(0xFFB08158)
    var at = 136f
    while (at <= 224f) {
        if (look.sees(at, 6f)) {
            val x = look.x(at)
            for (leg in listOf(-.9f, 0f, .9f)) drawLine(brown, Offset(x + leg * d * .8f, look.y(deck(at))), Offset(x + leg * d * 1.15f, look.y(-1.9f)), d * .42f)
            drawLine(pale, Offset(x - 1.3f * d, look.y(.5f)), Offset(x + 1.3f * d, look.y(.5f)), d * .34f)
            drawOval(Color.White.copy(alpha = .5f), Offset(x - 1.7f * d, look.y(-1.7f)), Size(3.4f * d, .5f * d))
        }
        at += 5.5f
    }
    fun line(lift: Float, wide: Float, color: Color) {
        val path = Path()
        var first = true
        var a = 132f
        while (a <= 228f) {
            if (look.sees(a, 8f)) {
                if (first) path.moveTo(look.x(a), look.y(deck(a) + lift)) else path.lineTo(look.x(a), look.y(deck(a) + lift))
                first = false
            }
            a += 2f
        }
        if (!first) drawPath(path, color, style = Stroke(wide * d))
    }
    line(0f, .95f, brown)
    line(.45f, .3f, pale)
    line(1.35f, .2f, brown)
    line(1.8f, .28f, pale)
    at = 132f
    while (at <= 228f) {
        if (look.sees(at, 1f)) drawLine(brown, Offset(look.x(at), look.y(deck(at) + .4f)), Offset(look.x(at), look.y(deck(at) + 1.9f)), d * .2f)
        at += 1.6f
    }
}

/** What one sees of [place] when looking [turn] degrees to the right and [up] degrees above the horizon. */
internal fun DrawScope.drawPanorama(place: Panorama, turn: Float, up: Float) {
    if (size.width <= 2f || size.height <= 2f) return
    clipRect {
        val look = Look(this, turn, up.coerceIn(place.ups))
        when (place) {
            Panorama.LAKE_FUJI -> lakeFuji(look)
            Panorama.MILKY_WAY -> milkyWay(look)
            Panorama.ATAMI -> atami(look)
            Panorama.ARASHIYAMA -> arashiyama(look)
        }
    }
}
