package com.example.core.designsystem

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws a glyph on a field from 0 to 1. In one colour, as on a filled button, what is white inside a glyph
 * is cut out of it instead, or it would be a plain blot.
 */
private class GlyphPen(size: Size, private val oneColour: Boolean) {
    class Part(val path: Path, val color: Color, val faint: Float, val stroke: Stroke?)

    val parts = ArrayList<Part>()
    private val side = size.minDimension
    private val left = (size.width - side) / 2
    private val top = (size.height - side) / 2
    val line = maxOf(side * 0.08f, 1.6f) / side

    fun at(x: Float, y: Float) = Offset(left + side * x, top + side * y)

    fun box(l: Float, t: Float, r: Float, b: Float, corner: Float = 0f) = Path().apply {
        addRoundRect(RoundRect(Rect(at(l, t), at(r, b)), CornerRadius(corner * side)))
    }

    fun dot(x: Float, y: Float, radius: Float) = Path().apply { addOval(Rect(at(x, y), radius * side)) }

    fun poly(vararg xy: Float) = Path().apply {
        moveTo(at(xy[0], xy[1]).x, at(xy[0], xy[1]).y)
        for (i in 2 until xy.size step 2) at(xy[i], xy[i + 1]).let { lineTo(it.x, it.y) }
        close()
    }

    /** A stroke with round ends as an area. */
    fun bar(x1: Float, y1: Float, x2: Float, y2: Float, thick: Float) = Path().apply {
        val long = hypot(x2 - x1, y2 - y1).coerceAtLeast(0.0001f)
        val nx = -(y2 - y1) / long * thick / 2
        val ny = (x2 - x1) / long * thick / 2
        addPath(poly(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny))
        op(this, dot(x1, y1, thick / 2), PathOperation.Union)
        op(this, dot(x2, y2, thick / 2), PathOperation.Union)
    }

    operator fun Path.plus(other: Path): Path = Path.combine(PathOperation.Union, this, other)
    operator fun Path.minus(other: Path): Path = Path.combine(PathOperation.Difference, this, other)

    fun fill(path: Path, color: Color, faint: Float = 1f) { parts += Part(path, color, faint, null) }

    /** [body] with [holes], which are [inside] where there are colours. */
    fun fill(body: Path, holes: Path, color: Color, inside: Color = Color.White) {
        if (oneColour) return fill(body - holes, color)
        fill(body, color)
        fill(holes, inside)
    }

    /** Only where there are colours: in one colour it would hide what lies below. */
    fun extra(path: Path, color: Color) { if (!oneColour) fill(path, color) }

    fun stroke(path: Path, color: Color, thick: Float = line) {
        parts += Part(path, color, 1f, Stroke(thick * side, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun arc(x: Float, y: Float, radius: Float, from: Float, sweep: Float, color: Color, thick: Float = line) =
        stroke(Path().apply { if (sweep >= 360f) addOval(Rect(at(x, y), radius * side)) else addArc(Rect(at(x, y), radius * side), from, sweep) }, color, thick)
}

/** Cutting shapes out of each other takes time, so each glyph is made once for a size. */
private val made = LinkedHashMap<Triple<CustomGlyphId, Size, Boolean>, List<GlyphPen.Part>?>()

/** The glyphs that have a picture of their own here; false for all others. */
internal fun DrawScope.drawPenGlyph(id: CustomGlyphId, tint: Color?): Boolean {
    val key = Triple(id, size, tint != null)
    if (key !in made) {
        if (made.size > 300) made.clear()
        made[key] = GlyphPen(size, tint != null).let { pen -> if (pen.make(id)) pen.parts else null }
    }
    val parts = made[key] ?: return false
    parts.forEach { part -> drawPath(part.path, tint?.copy(alpha = tint.alpha * part.faint) ?: part.color, style = part.stroke ?: Fill) }
    return true
}

private val INDIGO = Color(0xFF6366F1)
private val RED = Color(0xFFEF4444)
private val GOLD = Color(0xFFF59E0B)
private val SKY = Color(0xFF0EA5E9)
private val GREEN = Color(0xFF10B981)
private val SLATE = Color(0xFF64748B)

private fun GlyphPen.make(id: CustomGlyphId): Boolean {
    when (id) {
        CustomGlyphId.HOME -> fill(poly(0.5f, 0.1f, 0.94f, 0.52f, 0.06f, 0.52f) + box(0.19f, 0.46f, 0.81f, 0.88f, 0.06f), box(0.41f, 0.6f, 0.59f, 0.88f, 0.03f), INDIGO)
        CustomGlyphId.CALENDAR -> {
            fill(box(0.12f, 0.18f, 0.88f, 0.88f, 0.13f) + bar(0.33f, 0.13f, 0.33f, 0.24f, 0.09f) + bar(0.67f, 0.13f, 0.67f, 0.24f, 0.09f), box(0.2f, 0.4f, 0.8f, 0.8f, 0.06f), RED)
            for (row in 0..1) for (column in 0..2) fill(dot(0.33f + column * 0.17f, 0.51f + row * 0.17f, 0.05f), if (row == 1 && column == 1) RED else SLATE)
        }
        CustomGlyphId.CHAT -> fill(
            box(0.08f, 0.14f, 0.92f, 0.7f, 0.2f) + poly(0.24f, 0.62f, 0.24f, 0.92f, 0.52f, 0.66f),
            dot(0.3f, 0.42f, 0.055f) + dot(0.5f, 0.42f, 0.055f) + dot(0.7f, 0.42f, 0.055f), GREEN
        )
        CustomGlyphId.STICKY -> {
            fill(poly(0.14f, 0.14f, 0.86f, 0.14f, 0.86f, 0.58f, 0.58f, 0.86f, 0.14f, 0.86f), bar(0.28f, 0.34f, 0.72f, 0.34f, 0.07f) + bar(0.28f, 0.5f, 0.56f, 0.5f, 0.07f), Color(0xFFFACC15), Color(0xFFA16207))
            extra(poly(0.58f, 0.86f, 0.58f, 0.58f, 0.86f, 0.58f), Color(0xFFCA8A04))
        }
        CustomGlyphId.TELESCOPE -> {
            fill(bar(0.46f, 0.52f, 0.3f, 0.9f, 0.07f) + bar(0.46f, 0.52f, 0.64f, 0.9f, 0.07f), SLATE)
            fill(bar(0.22f, 0.56f, 0.72f, 0.3f, 0.2f) + bar(0.68f, 0.15f, 0.83f, 0.42f, 0.08f), INDIGO)
            fill(dot(0.2f, 0.2f, 0.055f), GOLD)
            fill(dot(0.4f, 0.12f, 0.035f), GOLD)
        }
        CustomGlyphId.PALETTE -> {
            val paints = listOf(Triple(0.34f, 0.32f, RED), Triple(0.58f, 0.27f, GOLD), Triple(0.75f, 0.45f, GREEN), Triple(0.26f, 0.55f, SKY))
            fill(dot(0.5f, 0.5f, 0.41f), paints.fold(dot(0.56f, 0.69f, 0.1f)) { all, (x, y, _) -> all + dot(x, y, 0.075f) }, Color(0xFFD6A77A))
            paints.forEach { (x, y, color) -> extra(dot(x, y, 0.075f), color) }
        }
        CustomGlyphId.SETTINGS -> {
            val gear = (0 until 8).fold(dot(0.5f, 0.5f, 0.3f)) { all, i ->
                val turn = i * PI / 4
                all + bar(0.5f, 0.5f, 0.5f + 0.36f * cos(turn).toFloat(), 0.5f + 0.36f * sin(turn).toFloat(), 0.14f)
            }
            fill(gear, dot(0.5f, 0.5f, 0.13f), SLATE)
        }
        CustomGlyphId.LOCK -> {
            arc(0.5f, 0.38f, 0.19f, 180f, 180f, SLATE, 0.1f)
            fill(box(0.26f, 0.36f, 0.36f, 0.5f) + box(0.64f, 0.36f, 0.74f, 0.5f), SLATE)
            fill(box(0.17f, 0.44f, 0.83f, 0.9f, 0.1f), dot(0.5f, 0.62f, 0.07f) + bar(0.5f, 0.64f, 0.5f, 0.75f, 0.06f), GOLD)
        }
        CustomGlyphId.SYNC -> for (half in 0..1) {
            arc(0.5f, 0.5f, 0.31f, 200f + half * 180f, 120f, SKY, 0.1f)
            val a = ((320f + half * 180f) * PI / 180).toFloat()
            val x = 0.5f + 0.31f * cos(a)
            val y = 0.5f + 0.31f * sin(a)
            fill(
                poly(x - sin(a) * 0.22f, y + cos(a) * 0.22f, x + cos(a) * 0.17f, y + sin(a) * 0.17f, x - cos(a) * 0.17f, y - sin(a) * 0.17f), SKY
            )
        }
        CustomGlyphId.BLUETOOTH -> stroke(Path().apply {
            listOf(0.28f to 0.32f, 0.72f to 0.68f, 0.5f to 0.9f, 0.5f to 0.1f, 0.72f to 0.32f, 0.28f to 0.68f).forEachIndexed { i, (x, y) ->
                at(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
            }
        }, Color(0xFF2563EB), 0.09f)
        CustomGlyphId.DEVICE -> {
            fill(box(0.24f, 0.06f, 0.76f, 0.94f, 0.12f), box(0.31f, 0.17f, 0.69f, 0.77f, 0.03f), Color(0xFF475569), Color(0xFF7DD3FC))
            extra(bar(0.45f, 0.855f, 0.55f, 0.855f, 0.045f), Color.White)
        }
        CustomGlyphId.SEARCH -> {
            fill(bar(0.62f, 0.62f, 0.84f, 0.84f, 0.14f), INDIGO)
            arc(0.42f, 0.42f, 0.26f, 0f, 360f, INDIGO, 0.11f)
        }
        CustomGlyphId.PIN -> fill(dot(0.5f, 0.38f, 0.3f) + poly(0.235f, 0.52f, 0.765f, 0.52f, 0.5f, 0.94f), dot(0.5f, 0.38f, 0.12f), RED)
        CustomGlyphId.MAP -> {
            fill(poly(0.08f, 0.22f, 0.36f, 0.12f, 0.36f, 0.78f, 0.08f, 0.88f), GREEN)
            fill(poly(0.36f, 0.12f, 0.64f, 0.22f, 0.64f, 0.88f, 0.36f, 0.78f), Color(0xFF6EE7B7), 0.55f)
            fill(poly(0.64f, 0.22f, 0.92f, 0.12f, 0.92f, 0.78f, 0.64f, 0.88f), GREEN)
            extra(dot(0.7f, 0.42f, 0.085f), RED)
            extra(dot(0.24f, 0.62f, 0.045f) + dot(0.38f, 0.56f, 0.04f) + dot(0.54f, 0.5f, 0.04f), Color(0xFF1E293B))
        }
        CustomGlyphId.TROPHY -> {
            arc(0.29f, 0.29f, 0.14f, 70f, 220f, GOLD, 0.07f)
            arc(0.71f, 0.29f, 0.14f, 250f, 220f, GOLD, 0.07f)
            fill(box(0.28f, 0.12f, 0.72f, 0.6f, 0.2f) + box(0.28f, 0.12f, 0.72f, 0.34f, 0.04f) + box(0.45f, 0.56f, 0.55f, 0.78f), GOLD)
            fill(box(0.3f, 0.76f, 0.7f, 0.9f, 0.05f), Color(0xFFB45309))
            extra(bar(0.38f, 0.22f, 0.38f, 0.42f, 0.06f), Color(0xFFFDE68A))
        }
        CustomGlyphId.STAR -> fill(Path().apply {
            for (i in 0 until 10) {
                val a = -PI / 2 + i * PI / 5
                val far = if (i % 2 == 0) 0.44f else 0.19f
                at(0.5f + far * cos(a).toFloat(), 0.53f + far * sin(a).toFloat()).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
            }
            close()
        }, GOLD)
        CustomGlyphId.THERMOMETER -> fill(
            box(0.38f, 0.07f, 0.62f, 0.76f, 0.12f) + dot(0.5f, 0.75f, 0.2f), bar(0.5f, 0.36f, 0.5f, 0.74f, 0.09f) + dot(0.5f, 0.75f, 0.12f), Color(0xFFCBD5E1), RED
        )
        CustomGlyphId.HOSPITAL -> {
            fill(box(0.16f, 0.14f, 0.84f, 0.88f, 0.08f), dot(0.5f, 0.39f, 0.19f) + box(0.41f, 0.68f, 0.59f, 0.88f, 0.03f), Color(0xFF60A5FA))
            fill(bar(0.5f, 0.31f, 0.5f, 0.47f, 0.075f) + bar(0.42f, 0.39f, 0.58f, 0.39f, 0.075f), RED)
        }
        CustomGlyphId.WALLET -> {
            extra(box(0.22f, 0.14f, 0.74f, 0.4f, 0.04f), GREEN)
            fill(box(0.08f, 0.24f, 0.86f, 0.84f, 0.12f), box(0.58f, 0.45f, 0.86f, 0.63f, 0.08f), Color(0xFFB45309), Color(0xFFFDE68A))
            fill(dot(0.68f, 0.54f, 0.045f), Color(0xFF92400E))
        }
        CustomGlyphId.CURRENCY -> {
            fill(bar(0.16f, 0.34f, 0.66f, 0.34f, 0.12f) + poly(0.62f, 0.14f, 0.9f, 0.34f, 0.62f, 0.54f), GREEN)
            fill(bar(0.34f, 0.68f, 0.84f, 0.68f, 0.12f) + poly(0.38f, 0.48f, 0.1f, 0.68f, 0.38f, 0.88f), GOLD)
        }
        CustomGlyphId.BINGO -> for (row in 0..2) for (column in 0..2) {
            val hit = row == column
            fill(box(0.12f + column * 0.27f, 0.12f + row * 0.27f, 0.34f + column * 0.27f, 0.34f + row * 0.27f, 0.05f), if (hit) RED else Color(0xFFA5B4FC), if (hit) 1f else 0.5f)
        }
        CustomGlyphId.DICE -> fill(
            box(0.14f, 0.14f, 0.86f, 0.86f, 0.16f),
            dot(0.33f, 0.33f, 0.075f) + dot(0.67f, 0.33f, 0.075f) + dot(0.5f, 0.5f, 0.075f) + dot(0.33f, 0.67f, 0.075f) + dot(0.67f, 0.67f, 0.075f), INDIGO
        )
        CustomGlyphId.PUZZLE -> fill(
            box(0.12f, 0.28f, 0.72f, 0.88f, 0.05f) + dot(0.42f, 0.24f, 0.115f) + dot(0.77f, 0.58f, 0.115f) - dot(0.16f, 0.58f, 0.1f) - dot(0.42f, 0.84f, 0.1f), Color(0xFF22C55E)
        )
        CustomGlyphId.SWORD -> {
            fill(bar(0.34f, 0.66f, 0.76f, 0.24f, 0.13f) + poly(0.7f, 0.2f, 0.9f, 0.1f, 0.8f, 0.3f), Color(0xFF94A3B8))
            fill(bar(0.3f, 0.7f, 0.16f, 0.84f, 0.11f), Color(0xFF92400E))
            fill(bar(0.2f, 0.54f, 0.46f, 0.8f, 0.09f), GOLD)
        }
        CustomGlyphId.BRAIN -> {
            arc(0.5f, 0.5f, 0.39f, 0f, 360f, Color(0xFF8B5CF6), 0.08f)
            arc(0.5f, 0.39f, 0.125f, 170f, 230f, Color(0xFF8B5CF6), 0.09f)
            fill(bar(0.5f, 0.52f, 0.5f, 0.58f, 0.09f) + dot(0.5f, 0.71f, 0.055f), Color(0xFF8B5CF6))
        }
        CustomGlyphId.WHISTLE -> {
            fill(dot(0.38f, 0.6f, 0.26f) + box(0.38f, 0.34f, 0.92f, 0.54f, 0.05f), dot(0.38f, 0.6f, 0.1f), GOLD)
            fill(bar(0.56f, 0.12f, 0.6f, 0.22f, 0.06f) + bar(0.36f, 0.1f, 0.36f, 0.21f, 0.06f), SLATE)
        }
        CustomGlyphId.FLASHLIGHT -> {
            fill(box(0.06f, 0.4f, 0.48f, 0.6f, 0.05f) + poly(0.44f, 0.4f, 0.62f, 0.26f, 0.62f, 0.74f, 0.44f, 0.6f), Color(0xFF475569))
            fill(bar(0.74f, 0.5f, 0.92f, 0.5f, 0.07f) + bar(0.73f, 0.32f, 0.88f, 0.22f, 0.07f) + bar(0.73f, 0.68f, 0.88f, 0.78f, 0.07f), GOLD)
        }
        CustomGlyphId.SIREN -> {
            fill(box(0.28f, 0.32f, 0.72f, 0.86f, 0.22f) - box(0.2f, 0.72f, 0.8f, 0.9f), RED)
            fill(box(0.18f, 0.74f, 0.82f, 0.88f, 0.05f), Color(0xFF475569))
            fill(bar(0.5f, 0.08f, 0.5f, 0.2f, 0.07f) + bar(0.18f, 0.2f, 0.26f, 0.29f, 0.07f) + bar(0.82f, 0.2f, 0.74f, 0.29f, 0.07f), GOLD)
        }
        CustomGlyphId.AVATAR_PANDA -> {
            val ink = Color(0xFF1E293B)
            val face = dot(0.5f, 0.56f, 0.34f)
            val marks = dot(0.36f, 0.52f, 0.09f) + dot(0.64f, 0.52f, 0.09f) + dot(0.5f, 0.66f, 0.045f)
            fill(dot(0.24f, 0.26f, 0.11f) + dot(0.76f, 0.26f, 0.11f), ink)
            fill(face, marks, Color.White, ink)
            extra(dot(0.37f, 0.51f, 0.03f) + dot(0.63f, 0.51f, 0.03f), Color.White)
        }
        CustomGlyphId.MEDICAL -> {
            val cross = box(0.42f, 0.28f, 0.58f, 0.72f) + box(0.28f, 0.42f, 0.72f, 0.58f)
            fill(box(0.18f, 0.18f, 0.82f, 0.82f, 0.12f), cross, Color.White, RED)
        }
        CustomGlyphId.ALERT_RED -> fill(dot(0.5f, 0.5f, 0.37f), bar(0.36f, 0.36f, 0.64f, 0.64f, 0.1f) + bar(0.64f, 0.36f, 0.36f, 0.64f, 0.1f), RED)
        CustomGlyphId.CHECK_GREEN -> fill(dot(0.5f, 0.5f, 0.37f), bar(0.32f, 0.52f, 0.45f, 0.65f, 0.1f) + bar(0.45f, 0.65f, 0.69f, 0.37f, 0.1f), GREEN)
        CustomGlyphId.WARN_AMBER -> fill(poly(0.5f, 0.14f, 0.88f, 0.82f, 0.12f, 0.82f), bar(0.5f, 0.41f, 0.5f, 0.59f, 0.085f) + dot(0.5f, 0.72f, 0.045f), GOLD)
        CustomGlyphId.CHECK_SHIELD -> fill(
            poly(0.5f, 0.1f, 0.84f, 0.24f, 0.78f, 0.64f, 0.5f, 0.88f, 0.22f, 0.64f, 0.16f, 0.24f),
            bar(0.35f, 0.49f, 0.46f, 0.6f, 0.095f) + bar(0.46f, 0.6f, 0.66f, 0.36f, 0.095f), GREEN
        )
        CustomGlyphId.COIN -> {
            fill(
                dot(0.5f, 0.5f, 0.39f),
                bar(0.37f, 0.29f, 0.5f, 0.48f, 0.085f) + bar(0.63f, 0.29f, 0.5f, 0.48f, 0.085f) + bar(0.5f, 0.48f, 0.5f, 0.72f, 0.085f) +
                    bar(0.38f, 0.51f, 0.62f, 0.51f, 0.06f) + bar(0.38f, 0.62f, 0.62f, 0.62f, 0.06f), GOLD
            )
        }
        else -> return false
    }
    return true
}
