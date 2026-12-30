package com.example.core.uikit

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * [main] beside [side], as in a row. Where [side] would leave [main] less than [least] of its writing in one
 * line, because the writing is large or the words are long, or would make it higher than both on top of each other,
 * [side] goes below instead.
 */
@Composable
internal fun RoomyRow(modifier: Modifier = Modifier, least: TextUnit, gap: Dp = 0.dp, side: @Composable () -> Unit, main: @Composable () -> Unit) {
    Layout(contents = listOf(main, side), modifier = modifier) { (mains, sides), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val beside = sides.map { it.measure(loose) }
        val taken = beside.sumOf { it.width }
        val space = if (taken > 0) gap.roundToPx() else 0
        val left = (constraints.maxWidth - taken - space).coerceAtLeast(0)
        val between = 8.dp.roundToPx()
        val sideHigh = beside.maxOfOrNull { it.height } ?: 0
        val below = taken > 0 && mains.any { it.maxIntrinsicWidth(constraints.maxHeight) > left } && (
            left < least.toPx() ||
                // A narrow column of many short lines takes more room than two rows do.
                mains.maxOf { it.minIntrinsicHeight(left) } > mains.maxOf { it.minIntrinsicHeight(constraints.maxWidth) } + between + sideHigh
            )
        val body = mains.map { it.measure(loose.copy(minWidth = if (below) constraints.maxWidth else left, maxWidth = if (below) constraints.maxWidth else left)) }
        val bodyHigh = body.maxOfOrNull { it.height } ?: 0
        val high = (if (below) bodyHigh + between + sideHigh else maxOf(bodyHigh, sideHigh)).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(constraints.maxWidth, high) {
            body.forEach { it.placeRelative(0, if (below) 0 else Alignment.CenterVertically.align(it.height, high)) }
            var x = constraints.maxWidth - taken
            beside.forEach {
                it.placeRelative(x, if (below) bodyHigh + between else Alignment.CenterVertically.align(it.height, high))
                x += it.width
            }
        }
    }
}
