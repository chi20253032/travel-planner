package com.example.domain

import kotlin.random.Random

/** The sliding puzzle: [tiles] from the top left, 0 is the gap. */
data class SlideBoard(val side: Int, val tiles: List<Int>) {
    val isSolved: Boolean get() = tiles == solvedTiles(side)

    /** The board after a press on [index], or null where nothing can slide. A whole row or column slides at once. */
    fun pressed(index: Int): SlideBoard? {
        val gap = tiles.indexOf(0)
        if (index == gap || index !in tiles.indices) return null
        val step = when {
            index / side == gap / side -> if (index < gap) -1 else 1
            index % side == gap % side -> if (index < gap) -side else side
            else -> return null
        }
        val next = tiles.toMutableList()
        var at = gap
        while (at != index) {
            next[at] = next[at + step]
            at += step
        }
        next[index] = 0
        return copy(tiles = next)
    }

    companion object {
        private fun solvedTiles(side: Int) = (1 until side * side).toList() + 0

        fun solved(side: Int) = SlideBoard(side, solvedTiles(side))

        /** Mixed by sliding, so that it can always be put right again. */
        fun mixed(side: Int, random: Random = Random): SlideBoard {
            var board = solved(side)
            var before = -1
            var left = side * side * 14
            while (left > 0 || board.isSolved) {
                val gap = board.tiles.indexOf(0)
                val next = listOfNotNull(
                    (gap - side).takeIf { it >= 0 }, (gap + side).takeIf { it < side * side },
                    (gap - 1).takeIf { gap % side > 0 }, (gap + 1).takeIf { gap % side < side - 1 }
                ).filter { it != before }.random(random)
                board = checkNotNull(board.pressed(next))
                before = gap
                left--
            }
            return board
        }
    }
}

/** The board game of the trip: whoever is first at the end. */
data class TripBoard(
    val players: List<String>,
    val at: List<Int> = players.map { 0 },
    val turn: Int = 0,
    val rolls: Int = 0,
    /** Who has arrived, first to last. */
    val home: List<Int> = emptyList()
) {
    val isOver: Boolean get() = home.size >= players.size

    /** A throw by whoever's turn it is: first [land], then [settle] once the piece stands there. */
    fun land(dice: Int): TripBoard = copy(at = at.with(turn, (at[turn] + dice).coerceAtMost(GOAL)), rolls = rolls + 1)

    /** What the square does to who has just landed, and whose turn comes. */
    fun settle(): TripBoard {
        val place = (at[turn] + stepAt(at[turn])).coerceIn(0, GOAL)
        val arrived = if (place == GOAL) home + turn else home
        val next = (1..players.size).map { (turn + it) % players.size }.firstOrNull { it !in arrived } ?: turn
        return copy(at = at.with(turn, place), home = arrived, turn = next)
    }

    private fun List<Int>.with(index: Int, value: Int) = mapIndexed { i, v -> if (i == index) value else v }

    companion object {
        const val GOAL = 24

        /** Which of the six events of the texts stands on a square, or null. */
        fun eventAt(square: Int): Int? = if (square in 1 until GOAL && square % 3 == 0) square / 3 % 6 else null

        private val STEPS = listOf(2, 1, 0, 3, -1, 2)

        /** Steps forward or back; the texts of the events say the same numbers. */
        fun stepAt(square: Int): Int = eventAt(square)?.let(STEPS::get) ?: 0
    }
}
