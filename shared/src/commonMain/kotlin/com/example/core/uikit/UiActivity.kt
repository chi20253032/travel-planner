package com.example.core.uikit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What the person is in the middle of, for things that must wait until nobody would be disturbed. */
object UiActivity {
    internal var openOverlays by mutableIntStateOf(0)

    /** True while a feature covers the screen: an editor, the map, the driver view, a game. */
    var featureOpen by mutableStateOf(false)
        internal set

    /** The [com.example.ui.navigation.MainTab.route] on screen. */
    var tabRoute by mutableStateOf("")
        internal set

    /** True while the window of a computer lies in the task bar: nothing moves where nobody can see it. */
    var putAway by mutableStateOf(false)

    private var lastTouch: TimeMark? = null

    internal fun touched() {
        lastTouch = TimeSource.Monotonic.markNow()
    }

    val hasOpenOverlay: Boolean get() = openOverlays > 0

    val millisSinceTouch: Long get() = lastTouch?.elapsedNow()?.inWholeMilliseconds ?: Long.MAX_VALUE

    /** True while nothing is open and nothing has been touched for a while. */
    internal val isQuiet: Boolean get() = !hasOpenOverlay && !featureOpen && millisSinceTouch > 1_500
}
