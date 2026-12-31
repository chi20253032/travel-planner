package com.example.core.uikit

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val RESTS_AFTER_MS = 30_000L

/** True when nobody has touched the app for half a minute or can see it. Turns false again with the next touch. */
@Composable
internal fun rests(): Boolean {
    var rests by remember { mutableStateOf(UiActivity.putAway) }
    LaunchedEffect(Unit) {
        val opened = TimeSource.Monotonic.markNow()
        while (true) {
            rests = restsSince(opened)
            delay(300)
        }
    }
    return rests
}

/**
 * A slow heartbeat between [from] and [to], [half] milliseconds each way. While one dot beats, a computer paints its
 * whole window sixty times a second, glass and all. So it rests when nobody has touched the app for half a minute, or
 * when the window is put away, and beats again with the next touch.
 */
@Composable
internal fun heartbeat(from: Float, to: Float, half: Int): FloatState {
    val size = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(from, to, half) {
        if (!moves()) return@LaunchedEffect
        val opened = TimeSource.Monotonic.markNow()
        while (true) {
            // Always from the smallest to the largest and back, so that it stops and starts without a jump.
            val start = withInfiniteAnimationFrameNanos { it }
            var at: Float
            do {
                at = (withInfiniteAnimationFrameNanos { it } - start) / 1e6f / half
                size.floatValue = lerp(from, to, FastOutSlowInEasing.transform((if (at < 1f) at else 2f - at).coerceIn(0f, 1f)))
            } while (at < 2f)
            while (restsSince(opened)) delay(300)
        }
    }
    return size
}

/** From 0 to 1 again and again, [millis] for each round, for water that nobody waits for: it rests as [heartbeat] does and flows on from where it stood. */
@Composable
internal fun restingTurn(millis: Int): () -> Float {
    val turn = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(millis) {
        if (!moves()) return@LaunchedEffect
        val opened = TimeSource.Monotonic.markNow()
        while (true) {
            var last = withInfiniteAnimationFrameNanos { it }
            while (!restsSince(opened)) {
                val now = withInfiniteAnimationFrameNanos { it }
                turn.floatValue = (turn.floatValue + (now - last) / 1e6f / millis) % 1f
                last = now
            }
            do delay(300) while (restsSince(opened))
        }
    }
    return remember(turn) { { turn.floatValue } }
}

private fun restsSince(opened: TimeMark) = UiActivity.putAway || minOf(UiActivity.millisSinceTouch, opened.elapsedNow().inWholeMilliseconds) > RESTS_AFTER_MS
