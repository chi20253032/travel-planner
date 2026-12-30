package com.example.domain

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

/**
 * What part of the world a map shows. The world is a square from 0 to 1 both ways, as map servers cut it;
 * [x] and [y] are what lies in the middle of the map, and [zoom] doubles the size of everything with each step. Pure.
 */
data class MapSight(val x: Double, val y: Double, val zoom: Double) {
    val latitude: Double get() = latitudeOf(y)
    val longitude: Double get() = x * 360.0 - 180.0

    /** How wide the whole world would be, when a square of the server is [square] wide at a whole zoom. */
    fun world(square: Double): Double = square * 2.0.pow(zoom)

    /** Where a place of the world lies, from the top left of a map of [width] by [height]. */
    fun left(px: Double, width: Double, square: Double): Double = (px - x) * world(square) + width / 2
    fun top(py: Double, height: Double, square: Double): Double = (py - y) * world(square) + height / 2

    /** The map drawn aside by [dx] and [dy]. */
    fun moved(dx: Double, dy: Double, square: Double): MapSight =
        copy(x = (x - dx / world(square)).coerceIn(0.0, 1.0), y = (y - dy / world(square)).coerceIn(0.0, 1.0))

    /** Nearer or farther by [steps], while what lies [fromMiddleX], [fromMiddleY] off the middle stays where it is. */
    fun nearer(steps: Double, fromMiddleX: Double, fromMiddleY: Double, square: Double): MapSight {
        val next = copy(zoom = (zoom + steps).coerceIn(FARTHEST, NEAREST))
        val was = 1 / world(square)
        val now = 1 / next.world(square)
        return next.copy(x = (x + fromMiddleX * (was - now)).coerceIn(0.0, 1.0), y = (y + fromMiddleY * (was - now)).coerceIn(0.0, 1.0))
    }

    /** The squares to ask the server for: those that are drawn nearest to their own size, and a coarse layer to lie below while they load. */
    fun squares(width: Double, height: Double, square: Double, coarser: Int = 0): MapSquares {
        val z = (zoom.roundToInt() - coarser).coerceIn(0, SHARPEST)
        val n = 1 shl z
        val world = world(square)
        fun cell(at: Double) = floor(at * n).toInt().coerceIn(0, n - 1)
        return MapSquares(
            z, cell(x - width / 2 / world), cell(x + width / 2 / world), cell(y - height / 2 / world), cell(y + height / 2 / world)
        )
    }

    companion object {
        const val FARTHEST = 3.0
        const val NEAREST = 19.0
        /** The finest squares the server has. */
        const val SHARPEST = 19

        fun of(latitude: Double, longitude: Double, zoom: Double) = MapSight(xOf(longitude), yOf(latitude), zoom.coerceIn(FARTHEST, NEAREST))

        fun xOf(longitude: Double): Double = (longitude.coerceIn(-180.0, 180.0) + 180.0) / 360.0

        fun yOf(latitude: Double): Double {
            val r = latitude.coerceIn(-85.0, 85.0) * PI / 180.0
            return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0
        }

        fun latitudeOf(y: Double): Double = atan(sinh(PI * (1 - 2 * y))) * 180.0 / PI

        /** The nearest sight that shows all of [places] (latitude to longitude) with [edge] left free around them. */
        fun over(places: List<Pair<Double, Double>>, width: Double, height: Double, square: Double, edge: Double): MapSight? {
            if (places.isEmpty() || width <= 0 || height <= 0) return null
            val xs = places.map { xOf(it.second) }
            val ys = places.map { yOf(it.first) }
            val wide = xs.max() - xs.min()
            val high = ys.max() - ys.min()
            fun zoomFor(part: Double, room: Double) = if (part <= 0) NEAREST else log2(room.coerceAtLeast(square / 4) / (part * square))
            // One place alone, or two next door, need their streets around them.
            val zoom = min(zoomFor(wide, width - 2 * edge), zoomFor(high, height - 2 * edge)).coerceIn(FARTHEST, 16.0)
            return MapSight((xs.max() + xs.min()) / 2, (ys.max() + ys.min()) / 2, zoom)
        }
    }
}

data class MapSquares(val z: Int, val left: Int, val right: Int, val top: Int, val bottom: Int) {
    val all: List<Pair<Int, Int>> get() = (top..bottom).flatMap { y -> (left..right).map { x -> x to y } }
}
