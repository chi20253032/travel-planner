package com.example.core.uikit

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffset
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import com.example.ui.navigation.MainTab
import kotlinx.coroutines.delay

// A whole screen takes several frames' worth of work to build. Between putting a finger on a tab and lifting
// it there is time for that, so the screen is built then, a part with every frame, and only shown afterwards.

/** Told which tab a finger has come down on. */
internal val LocalTabTouched = staticCompositionLocalOf<(MainTab) -> Unit> { { } }

/** False for what is being built where nobody sees it yet: what plays on appearing waits for it. */
internal val LocalShown = staticCompositionLocalOf<() -> Boolean> { { true } }

/** Reports the finger that comes down here as one that is about to open [tab]. */
@Composable
internal fun Modifier.readies(tab: MainTab): Modifier {
    val touched = LocalTabTouched.current
    return pointerInput(tab, touched) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touched(tab)
        }
    }
}

/** The tab to build ahead of time. A finger that slides away again leaves nothing behind. */
@Stable
internal class ReadyTab {
    var tab by mutableStateOf<MainTab?>(null)
        private set
    val touched: (MainTab) -> Unit = { tab = it }

    fun forget() {
        tab = null
    }
}

@Composable
internal fun rememberReadyTab(current: MainTab): ReadyTab {
    val ready = remember { ReadyTab() }
    LaunchedEffect(ready.tab, current) {
        if (ready.tab != null && ready.tab != current) delay(1_000)
        ready.forget()
    }
    // The first time a screen is built takes several times as long as every later one. So each is built once,
    // unseen and piece by piece, while nobody touches the app, and thrown away again.
    LaunchedEffect(Unit) {
        val shown = current
        for (tab in MainTab.entries) {
            if (tab == shown) continue
            do delay(1_100) while (!UiActivity.isQuiet || ready.tab != null)
            ready.touched(tab)
        }
    }
    return ready
}

private const val STEPS = 5

@Stable
private class HeldScreen(val tab: MainTab, first: EnterExitState, complete: Boolean = first == EnterExitState.Visible) {
    val state = MutableTransitionState(first)
    var seen by mutableStateOf(first == EnterExitState.Visible)
    /** How many parts of its height are being built already. */
    var step by mutableIntStateOf(if (complete) STEPS else 1)

    /** Which side it comes from or leaves to. */
    var way by mutableIntStateOf(1)
    var offset: State<IntOffset>? = null
    var alpha: State<Float>? = null
    var scale: State<Float>? = null

    /** The card this change of screens comes out of or goes back into, if there is one. */
    var card by mutableStateOf<CardWay?>(null)
}

/** What led to another tab: the bar, a card on the screen before, or going back. */
enum class TabWay { BAR, CARD, BACK }

/**
 * The screens of the tabs, changing like [ExpressiveDirectionalTabContent]. [next] is built below the
 * current one, at its real place because glass looks there for what it lies in front of, and unseen until
 * it is opened. It never moves to another parent, which Compose cannot be trusted with.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TabScreens(current: MainTab, next: MainTab?, by: () -> TabWay = { TabWay.BAR }, content: @Composable (MainTab) -> Unit) {
    val pure = isPureGlass()
    val whole = LocalShown.current
    val screens = remember { mutableStateListOf(HeldScreen(current, EnterExitState.Visible, complete = whole())) }
    val last = remember { arrayOf(current) }
    var wide by remember { mutableIntStateOf(0) }
    val host = LocalOverlayHost.current
    // Which card each tab was opened from.
    val cards = remember { mutableMapOf<MainTab, Rect>() }
    val places = rememberSaveableStateHolder()
    if (last[0] != current) {
        val way = if (current.ordinal >= last[0].ordinal) 1 else -1
        val left = last[0]
        val card = when {
            !pure -> null
            by() == TabWay.CARD -> PressedGlass.on(host?.origin, host?.recentTouch())?.also { cards[current] = it }
            by() == TabWay.BACK -> cards.remove(left)
            else -> null
        }
        if (by() == TabWay.BAR) cards.clear()
        val back = by() == TabWay.BACK
        last[0] = current
        val opened = screens.firstOrNull { it.tab == current } ?: HeldScreen(current, EnterExitState.PreEnter).also { screens += it }
        if (!opened.seen) {
            opened.seen = true
            opened.step = STEPS
            opened.way = way
        }
        opened.card = card?.let { CardWay(it, inner = !back) }
        opened.state.targetState = EnterExitState.Visible
        screens.forEach {
            if (it !== opened && it.seen) {
                it.way = way
                it.card = card?.let { place -> CardWay(place, inner = back) }
                it.state.targetState = EnterExitState.PostExit
            }
        }
    }
    if (next != null && next != current && screens.none { it.tab == next }) screens += HeldScreen(next, EnterExitState.PreEnter)
    screens.removeAll { !it.seen && it.tab != next || it.state.isIdle && it.state.currentState == EnterExitState.PostExit }

    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val held = screens.toList()
    Layout(content = {
        held.forEach { screen ->
            key(screen.tab) {
                val transition = rememberTransition(screen.state, "tab_${screen.tab.route}")
                if (!pure) {
                    screen.offset = transition.animateIntOffset({ slide }, "slide") {
                        when (it) {
                            EnterExitState.PreEnter -> IntOffset(screen.way * (wide / 5), 0)
                            EnterExitState.Visible -> IntOffset.Zero
                            EnterExitState.PostExit -> IntOffset(-screen.way * (wide / 6), 0)
                        }
                    }
                    screen.alpha = transition.animateFloat({ effects }, "fade") { if (it == EnterExitState.Visible) 1f else 0f }
                    screen.scale = transition.animateFloat({ spatial }, "scale") {
                        when (it) {
                            EnterExitState.PreEnter -> 0.972f
                            EnterExitState.Visible -> 1f
                            EnterExitState.PostExit -> 0.98f
                        }
                    }
                }
                if (screen.step < STEPS) LaunchedEffect(Unit) {
                    while (screen.step < STEPS) {
                        withFrameNanos { }
                        screen.step++
                    }
                }
                Box(
                    (if (screen.seen) Modifier else Modifier.clearAndSetSemantics { }).drawWithContent { if (screen.seen) drawContent() },
                    propagateMinConstraints = true
                ) {
                    CompositionLocalProvider(LocalShown provides remember(whole) { { screen.seen && whole() } }) {
                        if (pure) Box(spreading(transition) { screen.card }, propagateMinConstraints = true) {
                            // Scrolled as it was left: the card that a screen goes back into is still where it was.
                            places.SaveableStateProvider(screen.tab.route) { content(screen.tab) }
                        } else content(screen.tab)
                    }
                }
            }
        }
    }) { measurables, constraints ->
        wide = constraints.maxWidth
        val placed = measurables.mapIndexed { i, it ->
            val high = if (held[i].seen && whole()) constraints.maxHeight else constraints.maxHeight * (2 * held[i].step - 1) / (2 * STEPS - 1)
            it.measure(constraints.copy(minHeight = minOf(constraints.minHeight, high), maxHeight = high))
        }
        layout(placed.maxOf { it.width }, placed.maxOf { it.height }) {
            placed.forEachIndexed { i, it ->
                val screen = held[i]
                if (pure || !screen.seen) it.place(0, 0, if (screen.seen) i.toFloat() else -1f)
                else it.placeWithLayer(screen.offset?.value ?: IntOffset.Zero, i.toFloat()) {
                    alpha = screen.alpha?.value ?: 1f
                    scaleX = screen.scale?.value ?: 1f
                    scaleY = scaleX
                }
            }
        }
    }
}

/**
 * Shows [splash] while it is [splashing] and [content] afterwards. As soon as the splash has unfolded and
 * [known] says what comes next, that is built beneath it, so that it is there at once when the splash ends.
 */
@Composable
fun BehindSplash(splashing: Boolean, known: Boolean, splash: @Composable () -> Unit, content: @Composable () -> Unit) {
    val now by rememberUpdatedState(splashing)
    var early by remember { mutableStateOf(false) }
    val shown = remember { { !now } }
    if (splashing && known) LaunchedEffect(Unit) {
        delay(UNFOLDED)
        early = true
    }
    Box(propagateMinConstraints = true) {
        if (!splashing || early) Box(
            (if (splashing) Modifier.clearAndSetSemantics { } else Modifier).drawWithContent { if (!now) drawContent() },
            propagateMinConstraints = true
        ) { CompositionLocalProvider(LocalShown provides shown, content = content) }
        if (splashing) splash()
    }
}

/** By then everything on the splash screen has come in, and only its bar still runs. */
private const val UNFOLDED = 900L
