package com.example.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/**
 * The quarter of an hour in the hot spring. It goes by the clock and belongs to no screen: counting down on the screen
 * itself, it was lost with a change of tab and stood still while the phone lay in the changing room.
 */
object BathTimer {
    const val WHOLE_MS = 15 * 60_000L

    /** When the time is up, or 0 while it does not run. */
    var endsAt by mutableLongStateOf(0L)
        private set
    private var kept by mutableLongStateOf(WHOLE_MS)

    val running get() = endsAt > 0L

    fun left(now: Long): Long = if (running) (endsAt - now).coerceIn(0L, WHOLE_MS) else kept

    fun start(now: Long) {
        if (!running) endsAt = now + kept
    }

    fun pause(now: Long) {
        kept = left(now).takeIf { it > 0L } ?: WHOLE_MS
        endsAt = 0L
    }

    fun reset() {
        endsAt = 0L
        kept = WHOLE_MS
    }
}
