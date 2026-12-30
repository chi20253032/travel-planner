package com.example.domain

import kotlin.math.PI
import kotlin.math.sin

/**
 * The sound that says "here I am" in a crowd: three blasts of a whistle and a breath, to be played over and over until
 * it is stopped. Around 3 kHz the ear hears best and a small loudspeaker is loudest; two notes that rub against each
 * other and the rattle of the pea carry further than one clean note.
 */
object Whistle {
    const val RATE = 22_050
    private const val BLAST = 0.55
    private const val GAP = 0.18
    private const val BREATH = 0.6

    fun samples(): ShortArray {
        val seconds = 3 * (BLAST + GAP) + BREATH
        return ShortArray((seconds * RATE).toInt()) { i ->
            val t = i.toDouble() / RATE
            val within = t % (BLAST + GAP)
            if (t >= 3 * (BLAST + GAP) || within >= BLAST) 0
            else {
                // A few thousandths of a second to swell and to fade, or every blast would begin with a crack.
                val edge = minOf(within, BLAST - within) / 0.012
                val rattle = 0.72 + 0.28 * sin(2 * PI * 32 * within)
                val tone = (sin(2 * PI * 2_850 * within) + sin(2 * PI * 3_120 * within)) / 2
                (tone * rattle * edge.coerceAtMost(1.0) * 32_000).toInt().toShort()
            }
        }
    }
}
