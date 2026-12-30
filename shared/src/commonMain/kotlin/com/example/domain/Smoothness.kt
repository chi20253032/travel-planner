package com.example.domain

/** How even the pictures came: [perSecond] of them, [missed] percent of those that should have come did not. */
data class Smoothness(val perSecond: Int, val screen: Int, val missed: Double, val longestMs: Int) {
    enum class Grade { SMOOTH, FAIR, ROUGH }

    val grade: Grade
        get() = when {
            missed < 3.0 && longestMs < 80 -> Grade.SMOOTH
            missed < 10.0 -> Grade.FAIR
            else -> Grade.ROUGH
        }

    companion object {
        private const val SECOND = 1_000_000_000.0

        /** From the time between one picture and the next, in nanoseconds; null when there are too few to tell. */
        fun of(gaps: List<Long>): Smoothness? {
            val real = gaps.filter { it > 0 }
            if (real.size < 30) return null
            // A screen shows pictures at a fixed beat, and the quick ones among the gaps give that away.
            val beat = real.sorted()[real.size / 5].toDouble()
            val skipped = real.sumOf { ((it / beat) + 0.45).toInt().coerceAtLeast(1) - 1 }
            return Smoothness(
                perSecond = (real.size * SECOND / real.sum()).toInt(),
                screen = (SECOND / beat).let { exact -> listOf(60, 90, 120, 144, 165).minByOrNull { kotlin.math.abs(it - exact) } ?: exact.toInt() },
                missed = skipped * 100.0 / (real.size + skipped),
                longestMs = (real.max() / 1_000_000).toInt()
            )
        }
    }
}
