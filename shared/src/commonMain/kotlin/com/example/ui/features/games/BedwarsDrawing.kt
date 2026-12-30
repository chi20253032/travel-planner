package com.example.ui.features.games

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.example.domain.Bedwars
import com.example.domain.Bedwars.Happening
import com.example.domain.Bedwars.Tile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Seen from above at a slant: every tile shows its top, and at its edge the wall that falls into the deep. */
private class Field(size: Size) {
    val tile = minOf(size.width / (Bedwars.W + .2f), size.height / (Bedwars.H * TILT + 1.7f))
    val row = tile * TILT
    val left = (size.width - tile * Bedwars.W) / 2
    val top = (size.height - row * Bedwars.H) / 2 + tile * .12f

    fun x(x: Float) = left + x * tile
    fun y(y: Float) = top + y * row

    companion object {
        const val TILT = .84f
    }
}

private val BLUE = Color(0xFF3D7BF0)
private val RED = Color(0xFFE8483F)
private fun dark(color: Color, by: Float = .28f) = lerp(color, Color(0xFF0B1230), by)
private fun light(color: Color, by: Float = .25f) = lerp(color, Color.White, by)

/** A number that is always the same for the same tile. */
private fun grain(x: Int, y: Int, of: Int) = (sin(x * 12.9898f + y * 78.233f + of * 37.719f) * 4375.85f).let { it - kotlin.math.floor(it) }

/** Which tile lies under a finger. */
internal fun bedwarsTileAt(at: Offset, size: Size): Pair<Int, Int> = Field(size).let { f ->
    kotlin.math.floor((at.x - f.left) / f.tile).toInt() to kotlin.math.floor((at.y - f.top) / f.row).toInt()
}

/** The game as it stands; [part] of the way from this tick to the next, [seconds] on the clock for what moves by itself. */
internal fun DrawScope.drawBedwars(game: Bedwars, part: Float, seconds: Float) {
    if (size.width < 20f || size.height < 20f) return
    clipRect {
        val f = Field(size)
        deep(seconds)
        for (y in 0 until Bedwars.H) for (x in 0 until Bedwars.W) if (game.tile(x, y) != Tile.VOID && game.tile(x, y + 1) == Tile.VOID) wall(f, game.tile(x, y), x, y)
        for (y in 0 until Bedwars.H) for (x in 0 until Bedwars.W) if (game.tile(x, y) != Tile.VOID) top(f, game, x, y)
        game.goal?.let { (x, y) ->
            val r = f.tile * (.36f + .05f * sin(seconds * 7f))
            drawCircle(Color.White.copy(alpha = .8f), r, Offset(f.x(x + .5f), f.y(y + .5f)), style = Stroke(f.tile * .07f))
        }
        // From back to front, so that what stands nearer hides what stands behind it.
        val things = mutableListOf<Pair<Float, DrawScope.() -> Unit>>()
        for (blue in listOf(true, false)) {
            val (ox, oy) = game.ironOf(blue)
            things += oy + .9f to { oven(f, ox, oy, seconds) }
            val (bx, by) = game.bedOf(blue)
            val fighter = if (blue) game.blue else game.red
            if (fighter.bed) things += by + .95f to { bed(f, bx, by, blue, fighter.cover) } else things += by + .5f to { ashes(f, bx, by) }
            if (fighter.alive) {
                val t = fighter.along(part)
                val x = fighter.fromX + (fighter.x - fighter.fromX) * t
                val y = fighter.fromY + (fighter.y - fighter.fromY) * t
                things += y + .7f to { person(f, fighter, x, y, seconds, part) }
            }
        }
        if (game.gems > 0) things += Bedwars.MIDDLE.second + .4f to { gem(f, Bedwars.MIDDLE.first, Bedwars.MIDDLE.second, game.gems, seconds) }
        things.sortedBy { it.first }.forEach { (_, draw) -> draw() }
        game.events.forEach { e -> happening(f, e, game.ticks - e.tick + part) }
    }
}

private val clouds = Random(4).let { r -> List(9) { Triple(r.nextFloat(), r.nextFloat(), .5f + r.nextFloat()) } }

private fun DrawScope.deep(seconds: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2F6FD6), Color(0xFF69B0F2), Color(0xFFC4E6FB))))
    clouds.forEach { (x, y, big) ->
        val w = size.width * .26f * big
        val cx = ((x + seconds * .006f * big) % 1.3f - .15f) * size.width
        val cy = y * size.height
        val puffs = Path().apply { for ((dx, dy, r) in CLOUD) addOval(Rect(cx + (dx - r) * w, cy + (dy - r * .5f) * w, cx + (dx + r) * w, cy + (dy + r * .5f) * w)) }
        drawPath(puffs, Brush.verticalGradient(listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .12f)), cy - w * .2f, cy + w * .26f))
    }
}

private val CLOUD = listOf(Triple(-.3f, .03f, .26f), Triple(0f, -.04f, .34f), Triple(.32f, .02f, .24f), Triple(.08f, .06f, .42f))

private fun wool(tile: Tile) = if (tile == Tile.WOOL_BLUE) BLUE else RED

private fun DrawScope.wall(f: Field, tile: Tile, x: Int, y: Int) {
    val at = Offset(f.x(x.toFloat()), f.y(y + 1f))
    val t = f.tile
    when (tile) {
        Tile.WOOL_BLUE, Tile.WOOL_RED -> {
            val color = wool(tile)
            drawRect(Brush.verticalGradient(listOf(dark(color, .22f), dark(color, .45f)), at.y, at.y + t * .5f), at, Size(t + .6f, t * .5f))
            drawLine(dark(color, .55f), Offset(at.x, at.y + t * .25f), Offset(at.x + t, at.y + t * .25f), t * .03f)
        }
        else -> {
            // Islands hang down in stones that grow thinner; no two columns end alike.
            val soil = if (tile == Tile.GRASS) Color(0xFF9A6A42) else Color(0xFF8C93A3)
            for (half in 0..1) {
                val deep = t * (.75f + .75f * grain(x * 2 + half, y, 1))
                val from = Offset(at.x + half * t / 2, at.y)
                drawRect(Brush.verticalGradient(0f to dark(soil, .10f), .4f to dark(soil, .32f), 1f to dark(Color(0xFF6C7488), .4f), startY = at.y, endY = at.y + deep), from, Size(t / 2 + .6f, deep))
                for (i in 0..2) {
                    val sx = from.x + grain(x, y + i, half + 3) * t * .32f
                    drawRect((if (i % 2 == 0) Color.Black else Color.White).copy(alpha = .10f), Offset(sx, at.y + t * (.3f + i * .2f)), Size(t * .16f, t * .1f))
                }
            }
            if (tile == Tile.GRASS) for (i in 0..3) drawRect(Color(0xFF57A83F), Offset(at.x + i * t / 4, at.y), Size(t / 4 + .6f, t * (.10f + .12f * grain(x * 4 + i, y, 2))))
        }
    }
}

private fun DrawScope.top(f: Field, game: Bedwars, x: Int, y: Int) {
    val tile = game.tile(x, y)
    val at = Offset(f.x(x.toFloat()), f.y(y.toFloat()))
    val whole = Size(f.tile + .6f, f.row + .6f)
    val t = f.tile
    val shade = if ((x + y) % 2 == 0) 0f else .05f
    when (tile) {
        Tile.GRASS -> {
            drawRect(dark(Color(0xFF79CB55), shade + grain(x, y, 5) * .05f), at, whole)
            for (i in 0..3) {
                val p = Offset(at.x + t * (.12f + .72f * grain(x, y, 10 + i)), at.y + f.row * (.14f + .66f * grain(x, y, 20 + i)))
                drawRect(if (i % 2 == 0) Color(0xFF9BE070) else Color(0xFF5DB042), p, Size(t * .1f, t * .07f))
            }
            if (grain(x, y, 30) > .86f) {
                val p = Offset(at.x + t * .3f, at.y + f.row * .4f)
                drawCircle(Color(0xFFFFF3B0), t * .09f, p)
                drawCircle(Color(0xFFFFB03A), t * .045f, p)
            }
        }
        Tile.STONE -> {
            drawRect(dark(Color(0xFFCBD2DE), shade), at, whole)
            drawLine(Color(0xFF9AA3B5), Offset(at.x + t * .5f, at.y), Offset(at.x + t * .5f, at.y + f.row * .5f), t * .035f)
            drawLine(Color(0xFF9AA3B5), Offset(at.x, at.y + f.row * .5f), Offset(at.x + t, at.y + f.row * .5f), t * .035f)
            if (x to y == Bedwars.MIDDLE) drawRoundRect(Color(0xFF2FBF7A).copy(alpha = .45f), Offset(at.x + t * .14f, at.y + f.row * .14f), Size(t * .72f, f.row * .72f), CornerRadius(t * .1f))
        }
        else -> {
            val color = wool(tile)
            drawRect(light(color, .10f - shade), at, whole)
            for (i in 1..3) drawLine(light(color, .3f).copy(alpha = .55f), Offset(at.x + t * .1f, at.y + f.row * i / 4), Offset(at.x + t * .9f, at.y + f.row * i / 4), t * .035f)
            drawRect(dark(color, .25f), at, whole, style = Stroke(t * .03f))
        }
    }
    // Light on the far edge of an island.
    if (game.tile(x, y - 1) == Tile.VOID) drawRect(Color.White.copy(alpha = .28f), at, Size(whole.width, t * .06f))
}

/** A block that stands on [foot], the middle of its front edge. */
private fun DrawScope.block(foot: Offset, wide: Float, deep: Float, high: Float, color: Color, top: Color = light(color)) {
    drawRect(top, Offset(foot.x - wide / 2, foot.y - high - deep), Size(wide, deep + .5f))
    drawRect(color, Offset(foot.x - wide / 2, foot.y - high), Size(wide, high))
}

private fun DrawScope.shadow(at: Offset, wide: Float) = drawOval(Color(0xFF0B1230).copy(alpha = .28f), Offset(at.x - wide / 2, at.y - wide * .2f), Size(wide, wide * .4f))

private fun DrawScope.oven(f: Field, x: Int, y: Int, seconds: Float) {
    val t = f.tile
    val foot = Offset(f.x(x + .5f), f.y(y + .94f))
    block(foot, t * .86f, t * .5f, t * .42f, Color(0xFF6B7285), Color(0xFF949CB0))
    drawRoundRect(Color(0xFF20263A), Offset(foot.x - t * .22f, foot.y - t * .3f), Size(t * .44f, t * .24f), CornerRadius(t * .05f))
    drawRoundRect(lerp(Color(0xFFFF8A2B), Color(0xFFFFD35C), .5f + .5f * sin(seconds * 9f)), Offset(foot.x - t * .15f, foot.y - t * .17f), Size(t * .3f, t * .11f), CornerRadius(t * .05f))
    // Iron that turns above it.
    val turn = cos(seconds * 2.4f)
    val c = Offset(foot.x, foot.y - t * (1.12f + .05f * sin(seconds * 3f)))
    val half = t * .22f * abs(turn).coerceAtLeast(.18f)
    drawPath(Path().apply { moveTo(c.x - half, c.y + t * .1f); lineTo(c.x - half * .6f, c.y - t * .1f); lineTo(c.x + half * .6f, c.y - t * .1f); lineTo(c.x + half, c.y + t * .1f); close() }, Color(0xFFE9EEF6))
    drawLine(Color(0xFFA7B1C4), Offset(c.x - half, c.y + t * .1f), Offset(c.x + half, c.y + t * .1f), t * .05f)
}

private fun DrawScope.bed(f: Field, x: Int, y: Int, blue: Boolean, cover: Int) {
    val t = f.tile
    val color = if (blue) BLUE else RED
    val foot = Offset(f.x(x + .5f), f.y(y + .92f))
    shadow(Offset(foot.x, foot.y), t * 1.05f)
    val wide = t * .9f
    val deep = f.row * .72f
    block(foot, wide, deep, t * .2f, Color(0xFF9C6B3F), Color(0xFFB98654))
    val up = Offset(foot.x, foot.y - t * .2f)
    block(up, wide, deep, t * .14f, dark(color, .12f), light(color, .08f))
    // The pillow lies toward the outside.
    val side = if (blue) -1f else 1f
    drawRoundRect(Color.White, Offset(foot.x + side * wide * .3f - wide * .15f, up.y - t * .14f - deep * .84f), Size(wide * .3f, deep * .68f), CornerRadius(t * .07f))
    drawRect(Color.White.copy(alpha = .85f), Offset(foot.x + side * wide * .06f - t * .035f, up.y - t * .14f - deep), Size(t * .07f, deep))
    if (cover > 0) {
        // Wool around it, one row of it for every blow it still takes.
        val high = t * (.18f + .13f * cover)
        drawRect(light(color, .35f).copy(alpha = .34f), Offset(foot.x - t * .5f, foot.y - high - f.row * .84f), Size(t, f.row * .84f))
        drawRect(light(color, .15f).copy(alpha = .5f), Offset(foot.x - t * .5f, foot.y + t * .03f - high), Size(t, high))
        for (i in 0..cover) drawLine(Color.White.copy(alpha = .5f), Offset(foot.x - t * .5f, foot.y + t * .03f - high * i / cover), Offset(foot.x + t * .5f, foot.y + t * .03f - high * i / cover), t * .03f)
        for (i in 0..1) drawLine(Color.White.copy(alpha = .35f), Offset(foot.x + (i - .5f) * t * .34f, foot.y - high + t * .03f), Offset(foot.x + (i - .5f) * t * .34f, foot.y + t * .03f), t * .025f)
    }
}

private fun DrawScope.ashes(f: Field, x: Int, y: Int) {
    val c = Offset(f.x(x + .5f), f.y(y + .55f))
    drawOval(Color(0xFF3A2E2A).copy(alpha = .6f), Offset(c.x - f.tile * .42f, c.y - f.tile * .2f), Size(f.tile * .84f, f.tile * .4f))
    for (i in 0..4) drawRect(Color(0xFF7A5236), Offset(c.x + (grain(x, y, i) - .5f) * f.tile * .7f, c.y + (grain(x, y, i + 9) - .6f) * f.tile * .3f), Size(f.tile * .16f, f.tile * .07f))
}

private fun DrawScope.gem(f: Field, x: Int, y: Int, count: Int, seconds: Float) {
    val t = f.tile
    val base = Offset(f.x(x + .5f), f.y(y + .55f))
    shadow(base, t * .5f)
    for (i in 0 until count) {
        val a = seconds * 1.6f + i * 2 * PI.toFloat() / count
        val out = if (count == 1) 0f else t * .27f
        val c = Offset(base.x + cos(a) * out, base.y - t * (.42f + .06f * sin(seconds * 3f + i)) + sin(a) * out * .4f)
        val w = t * .17f
        val h = t * .24f
        drawPath(Path().apply { moveTo(c.x, c.y - h); lineTo(c.x + w, c.y); lineTo(c.x, c.y + h); lineTo(c.x - w, c.y); close() }, Color(0xFF1FC97B))
        drawPath(Path().apply { moveTo(c.x, c.y - h); lineTo(c.x, c.y + h); lineTo(c.x - w, c.y); close() }, Color(0xFF7DF2B8))
        drawCircle(Color.White.copy(alpha = .9f), t * .03f, Offset(c.x - w * .3f, c.y - h * .25f))
    }
}

private fun DrawScope.person(f: Field, who: Bedwars.Fighter, x: Float, y: Float, seconds: Float, part: Float, fade: Float = 1f) {
    val t = f.tile * fade
    val walking = who.stepLeft > 0
    val stride = if (walking) sin(who.along(part) * PI.toFloat()) else 0f
    val foot = Offset(f.x(x + .5f), f.y(y + .72f))
    shadow(foot, t * .66f)
    val lift = stride * t * .1f
    val color = (if (who.blue) BLUE else RED).let { if (who.hurt > 0) lerp(it, Color(0xFFFFD9D4), .6f) else it }
    val skin = (if (who.blue) Color(0xFFF6CDA4) else Color(0xFFE2AE80)).let { if (who.hurt > 0) lerp(it, Color(0xFFFF6B5E), .5f) else it }
    val trousers = Color(0xFF39425F)
    val ground = foot.y - lift
    // Legs, a trunk, arms, a head that is a little too large.
    val leg = t * .15f
    drawRect(trousers, Offset(foot.x - t * .19f, ground - t * .26f), Size(leg, t * .26f - (if (walking) lift * .8f else 0f)))
    drawRect(dark(trousers), Offset(foot.x + t * .04f, ground - t * .26f), Size(leg, t * .26f))
    val side = when { who.faceX != 0 -> who.faceX.toFloat(); else -> if (who.blue) 1f else -1f }
    val swung = if (who.swing > 0) (1f - (who.swing - part) / Bedwars.SWING_TICKS).coerceIn(0f, 1f) else 1f
    val hand = Offset(foot.x + side * t * .33f, ground - t * .42f)
    fun sword() = rotate(side * (if (swung < 1f) -70f + 160f * swung else 18f), hand) {
        val steel = when (who.sword) { 0 -> Color(0xFFB07A45); 1 -> Color(0xFFE6EBF4); else -> Color(0xFF4BEBA0) }
        drawLine(dark(steel, .3f), Offset(hand.x, hand.y + t * .06f), Offset(hand.x, hand.y - t * .58f), t * .13f, StrokeCap.Square)
        drawLine(steel, Offset(hand.x, hand.y - t * .06f), Offset(hand.x, hand.y - t * .58f), t * .075f, StrokeCap.Square)
        drawLine(Color(0xFF6B4A2C), Offset(hand.x - t * .12f, hand.y - t * .08f), Offset(hand.x + t * .12f, hand.y - t * .08f), t * .07f)
    }
    if (who.faceY < 0) sword()
    block(Offset(foot.x, ground - t * .26f), t * .44f, t * .06f, t * .34f, color, light(color))
    if (who.armor) {
        drawRect(Color(0xFFDCE4F0), Offset(foot.x - t * .22f, ground - t * .6f), Size(t * .44f, t * .22f))
        drawRect(Color(0xFF9FACC2), Offset(foot.x - t * .03f, ground - t * .6f), Size(t * .06f, t * .22f))
    }
    drawRect(dark(color, .12f), Offset(foot.x - side * t * .22f - t * .055f - side * t * .055f, ground - t * .59f), Size(t * .11f, t * .26f))
    drawRect(dark(color, .05f), Offset(foot.x + side * t * .22f - t * .055f + side * t * .055f, ground - t * .59f), Size(t * .11f, t * .2f))
    drawRect(skin, Offset(foot.x + side * t * .275f - t * .055f, ground - t * .42f), Size(t * .11f, t * .08f))
    val hair = if (who.blue) Color(0xFF5A3A22) else Color(0xFF2A2226)
    val head = Offset(foot.x, ground - t * .62f)
    block(head, t * .46f, t * .16f, t * .36f, skin, hair)
    drawRect(hair, Offset(head.x - t * .23f, head.y - t * .36f), Size(t * .46f, if (who.faceY < 0) t * .28f else t * .09f))
    if (who.faceY >= 0) {
        val look = if (who.faceY > 0) 0f else side * t * .08f
        val blink = (seconds + (if (who.blue) 0f else 1.3f)) % 3.7f < .12f
        for (eye in listOf(-1f, 1f)) drawRect(Color(0xFF1C2336), Offset(head.x + look + eye * t * .1f - t * .03f, head.y - t * .2f + (if (blink) t * .04f else 0f)), Size(t * .06f, if (blink) t * .025f else t * .1f))
        drawRect(Color(0xFFB9685A), Offset(head.x + look - t * .05f, head.y - t * .07f), Size(t * .1f, t * .03f))
    }
    if (who.faceY >= 0) sword()
    // Hearts would be too small to read here: a bar.
    if (who.hp < Bedwars.FULL_HP) {
        val bar = Offset(foot.x - t * .4f, ground - t * 1.32f)
        drawRoundRect(Color(0xFF0B1230).copy(alpha = .7f), bar, Size(t * .8f, t * .13f), CornerRadius(t * .06f))
        val left = (who.hp / Bedwars.FULL_HP.toFloat()).coerceIn(0f, 1f)
        drawRoundRect(lerp(Color(0xFFFF4D43), Color(0xFF57DB64), left), Offset(bar.x + t * .02f, bar.y + t * .02f), Size(t * .76f * left, t * .09f), CornerRadius(t * .045f))
    }
}

private fun DrawScope.happening(f: Field, e: Bedwars.Event, age: Float) {
    val (x, y) = e.at
    val t = f.tile
    val c = Offset(f.x(x + .5f), f.y(y + .5f))
    val team = if (e.blue) BLUE else RED
    fun bits(count: Int, last: Float, color: (Int) -> Color, far: Float, big: Float = .13f) {
        val p = age / last
        if (p !in 0f..1f) return
        for (i in 0 until count) {
            val a = grain(x, y, i + e.tick) * 6.28f
            val out = far * t * p * (.5f + .5f * grain(y, x, i + e.tick))
            val at = Offset(c.x + cos(a) * out, c.y + sin(a) * out * .7f - t * (1.1f * p - 1.6f * p * p) - t * .3f)
            val s = t * big * (1f - p * .6f)
            drawRect(color(i).copy(alpha = 1f - p * p), Offset(at.x - s / 2, at.y - s / 2), Size(s, s))
        }
    }
    when (e.what) {
        Happening.BUILT -> bits(4, 4f, { light(team, .5f) }, .6f, .09f)
        Happening.HIT -> bits(7, 5f, { if (it % 2 == 0) Color(0xFFFFE27A) else Color(0xFFFF6B4D) }, 1.1f, .12f)
        Happening.BED_HIT -> bits(8, 6f, { light(team, .1f + .4f * (it % 2)) }, 1.2f)
        Happening.BED_GONE -> {
            bits(26, 14f, { listOf(team, Color.White, Color(0xFF9C6B3F), Color(0xFFFFC24A))[it % 4] }, 3f, .2f)
            if (age < 5f) drawCircle(Color.White.copy(alpha = .7f * (1 - age / 5f)), t * (.4f + age * .4f), c)
        }
        Happening.DIED -> bits(14, 9f, { listOf(team, Color(0xFFF6CDA4), Color(0xFF39425F))[it % 3] }, 1.6f, .17f)
        Happening.FELL -> if (age < 9f) {
            // Turning, smaller and smaller, into the deep.
            val p = age / 9f
            val at = Offset(c.x, c.y + t * p * p * 2.6f)
            rotate(p * 300f, at) {
                val s = t * (1f - p * .8f)
                drawRect(team.copy(alpha = 1f - p), Offset(at.x - s * .22f, at.y - s * .2f), Size(s * .44f, s * .5f))
                drawRect(Color(0xFFF6CDA4).copy(alpha = 1f - p), Offset(at.x - s * .23f, at.y - s * .62f), Size(s * .46f, s * .42f))
            }
        }
        Happening.EMERALD -> bits(8, 7f, { if (it % 2 == 0) Color(0xFF7DF2B8) else Color.White }, 1f, .1f)
        Happening.BACK -> if (age < 8f) for (i in 0..2) drawOval(light(team, .4f).copy(alpha = (1f - age / 8f) * .8f), Offset(c.x - t * .45f, c.y - t * (.1f + (age / 8f) * (.5f + i * .4f))), Size(t * .9f, t * .3f), style = Stroke(t * .07f))
        else -> Unit
    }
}
