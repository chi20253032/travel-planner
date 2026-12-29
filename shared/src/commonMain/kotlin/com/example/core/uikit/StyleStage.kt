package com.example.core.uikit

import com.example.core.designsystem.LocalLiquidGlassTokens
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.LocalOverscrollFactory
import kotlin.time.TimeSource
import kotlin.time.TimeMark
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.popup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import com.example.core.designsystem.LocalUiStyle
import com.example.core.platform.PlatformBackHandler
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Dialogs and menus drawn inside the app's own window, so glass can refract what is behind them. */
@Stable
class OverlayHostState internal constructor() {
    internal val entries = mutableStateListOf<OverlayEntry>()
    internal val bursts = mutableStateListOf<GlassBurst>()
    internal var origin by mutableStateOf<LayoutCoordinates?>(null)
    internal val pressed = PressedPlace()
    private var touch = Offset.Zero
    private var touchedAt: TimeMark? = null

    internal fun touched(at: Offset) {
        touch = at
        touchedAt = TimeSource.Monotonic.markNow()
        UiActivity.touched()
    }

    /** Pictures that the rims of the cards next to them show again. */
    internal val mirrored = mutableStateListOf<StageLayer>()

    /** Where the finger is, or was last. */
    internal val finger: Offset get() = touch

    /** Where the finger was that has opened something just now, or null if it was a key or the app itself. */
    internal fun recentTouch(): Offset? = touch.takeIf { (touchedAt ?: return null).elapsedNow().inWholeMilliseconds < 1200 }

    /** Closes the topmost dialog or menu. Returns false when nothing is open. */
    fun dismissTop(): Boolean {
        val top = entries.lastOrNull { !it.leaving } ?: return false
        top.onDismiss()
        return true
    }
}

@Stable
internal class OverlayEntry(
    val isMenu: Boolean,
    context: CompositionLocalContext,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    var context by mutableStateOf(context)
    var onDismiss by mutableStateOf(onDismiss)
    var content by mutableStateOf(content)
    var anchor by mutableStateOf(Rect.Zero)

    /** Set where closing is animated: the caller is gone, but the glass still has to run together. */
    var animatesExit = false
    var leaving by mutableStateOf(false)
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHostState?> { null }

/** Holds the app content and, above it, every open dialog and menu. */
@Composable
internal fun StyleStage(content: @Composable () -> Unit) {
    val host = remember { OverlayHostState() }
    val liquid = LocalUiStyle.current.liquid
    val plainColor = MaterialTheme.colorScheme.background
    val plain = rememberCanvasBackdrop { drawRect(plainColor) }
    val contentLayer = rememberStageLayer()
    val pure = LocalUiStyle.current.pureLiquid
    val dark = LocalLiquidGlassTokens.current.isDark
    var held by remember { mutableStateOf<Offset?>(null) }
    val pull = rememberScrollPull()
    val scope = rememberCoroutineScope()
    val rubber = remember(scope) { LiquidOverscroll(scope) }
    val tilted = if (pure) rememberGlassLight() else null
    val light = tilted?.first ?: LocalGlassLight.current
    val swinging = remember(light, pull, pure) { if (pure) ({ light() + 34f * pull.value() }) else light }
    if (pure) LaunchedEffect(Unit) { prepareGlass() }
    val open = host.entries.any { !it.leaving }
    SideEffect { UiActivity.openOverlays = host.entries.size }

    Box(
        modifier = Modifier.onGloballyPositioned { host.origin = it }.pointerInput(host) {
            awaitEachGesture { host.touched(awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position) }
        },
        propagateMinConstraints = true
    ) {
        CompositionLocalProvider(
            LocalOverlayHost provides host,
            LocalGlassBackdrop provides plain,
            LocalGlassLight provides light,
            LocalFloatingLight provides swinging,
            LocalFlowingLight provides (tilted?.second ?: LocalFlowingLight.current),
            LocalScrollPull provides if (pure) pull.value else LocalScrollPull.current,
            LocalScrollSway provides if (pure) pull.sway else LocalScrollSway.current,
            LocalOverscrollFactory provides if (pure) rubber else LocalOverscrollFactory.current
        ) {
            Box(
                modifier = Modifier
                    .then(if (liquid) Modifier.stageLayer(contentLayer) else Modifier)
                    .then(if (pure) Modifier.pulledBy(pull) else Modifier)
                    .loupeOnHold(pure) { held = it }
                    // A screen reader must not wander into what the dialog covers.
                    .then(if (open) Modifier.clearAndSetSemantics { } else Modifier),
                propagateMinConstraints = true
            ) { content() }

            var behind: Backdrop = rememberCombinedBackdrop(plain, contentLayer)
            host.entries.forEach { entry ->
                key(entry) { behind = OverlayLayer(host, entry, behind, liquid) }
            }
            if (pure) host.bursts.forEach { key(it) { BurstingGlass(host, it, behind) } }
            if (pure) Loupe(behind, { held }, dark)
        }
    }
}

/** Draws one entry and returns what the next one is held in front of. */
@Composable
private fun OverlayLayer(host: OverlayHostState, entry: OverlayEntry, behind: Backdrop, liquid: Boolean): Backdrop {
    val scrimLayer = rememberStageLayer()
    val rubberScope = rememberCoroutineScope()
    val rubber = remember(rubberScope) { LiquidOverscroll(rubberScope) }
    val ownLayer = rememberStageLayer()
    val glassLayer = rememberStageLayer()
    val exported = rememberLayerBackdrop()
    val dark = LocalLiquidGlassTokens.current.isDark
    val withScrim = rememberCombinedBackdrop(behind, scrimLayer)
    val focus = remember { FocusRequester() }
    val blends = LocalUiStyle.current.solidBlend && !entry.isMenu
    val shown = remember { Animatable(0f) }
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    // Glass does not just fade in: it swells out of its anchor while its lens grows.
    val swell = remember { Animatable(if (liquid || blends) 0f else 1f) }
    val tall = remember { Animatable(if (liquid) 0f else 1f) }
    val growth = remember(swell) { { swell.value.coerceIn(0f, 1f) } }
    val pure = LocalUiStyle.current.pureLiquid
    // Alone, Liquid Glass opens as a drop where it was touched, and runs back there when it closes.
    var source by remember { mutableStateOf<GlassTouch?>(null) }
    val morph = remember {
        val touched = host.recentTouch()
        // Kept from the start: what was pressed may be gone, or lie elsewhere, when the glass runs back.
        val pressed = PressedGlass.on(host.origin, touched)
        // A dialog is the pressed glass itself, grown; a menu only hangs on what stays where it is.
        if (pure && !entry.isMenu && pressed != null) source = PressedGlass.owner
        GlassMorph({ swell.value }, { host.origin }, exported, { tall.value }, { swell.velocity }) {
            val anchor = entry.anchor.takeIf { entry.isMenu }?.let { a ->
                host.origin?.takeIf { it.isAttached }?.boundsInWindow()?.let { a.translate(-it.left, -it.top) }
            }
            pressed?.takeIf { anchor == null || anchor.inflate(24f).overlaps(it) } ?: anchor?.takeIf { it.width > 1f } ?: touched?.let { Rect(it, 60f) }
        }
    }
    DisposableEffect(source) {
        val lent = source
        lent?.lent = { swell.value }
        morph.replaces = lent != null
        onDispose { lent?.lent = null }
    }
    val scope = rememberCoroutineScope()
    val rebound = {
        scope.launch { tall.animateTo(1f, spring(0.46f, 185f, 0.001f)) }
        scope.launch { swell.animateTo(1f, spring(0.60f, 240f, 0.001f)) }
        Unit
    }
    var still by remember { mutableStateOf<ImageBitmap?>(null) }
    var gone by remember { mutableStateOf(false) }
    val unfolding = remember { CardGrowth(host.recentTouch()?.let { host.pressed.on(host.origin, it) ?: Rect(it, 60f) }, swell) { host.origin } }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    SideEffect { entry.animatesExit = pure || blends }
    LaunchedEffect(entry.leaving) {
        if (!entry.leaving) {
            if (pure) launch { tall.animateTo(1f, spring(0.46f, 185f, 0.001f)) }
            swell.animateTo(1f, if (pure) spring(0.66f, 220f, 0.001f) else if (blends) spatial else spring(0.62f, 380f, 0.001f))
        } else {
            // From here on the content may no longer be composed: what it showed can be deleted by now.
            still = withTimeoutOrNull(150) { ownLayer.graphicsLayer.pictureOrNull() }
            gone = true
            launch { shown.animateTo(0f, spring(1f, 500f)) }
            launch { tall.animateTo(0f, spring(1f, 380f, 0.004f)) }
            swell.animateTo(0f, spring(1f, if (blends) 420f else 300f, 0.004f))
            host.entries.remove(entry)
        }
    }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        shown.animateTo(1f, fade)
    }
    PlatformBackHandler(
        enabled = !entry.leaving && host.entries.lastOrNull { !it.leaving } === entry,
        // Swiping back draws the glass together under the finger; let go too early, it springs open again.
        onProgress = if (!pure && !blends) null else { part ->
            if (part == null) rebound() else scope.launch {
                swell.snapTo(1f - (if (blends) 0.22f else 0.56f) * part)
                tall.snapTo(1f - 0.62f * part)
            }
        }
    ) {
        entry.onDismiss()
        if (pure || blends) scope.launch {
            // Something may have kept it open.
            repeat(4) { withFrameNanos { } }
            if (!entry.leaving) rebound()
        }
    }

    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = if (entry.isMenu) 0f else if (pure) 0.20f else 0.32f)
    Box(
        Modifier
            .fillMaxSize()
            .then(if (liquid) Modifier.stageLayer(scrimLayer) else Modifier)
            .graphicsLayer { alpha = shown.value }
            .background(scrim)
            .then(if (entry.leaving) Modifier else Modifier.pointerInput(entry) { detectTapGestures { entry.onDismiss() } })
    )
    CompositionLocalProvider(entry.context) {
        CompositionLocalProvider(LocalGlassBackdrop provides withScrim, LocalInOverlay provides true, LocalInGlass provides false, LocalGlassGrowth provides growth, LocalGlassMorph provides morph.takeIf { pure }, LocalGlassGroup provides null, LocalCardBurst provides null, LocalOverscrollFactory provides if (pure) rubber else LocalOverscrollFactory.current) {
            if (pure) Box(Modifier.fillMaxSize().stageLayer(glassLayer)) { GooGlass(morph, withScrim, exported, dark) }
            source?.let { GlassWords(morph, it) }
            if (gone) {
                Box(Modifier.fillMaxSize().stageLayer(ownLayer)) { if (blends) unfolding.Closing(still) else GlassGhost(morph, still) }
            } else if (entry.isMenu) {
                MenuPlacement(host, entry, if (liquid) Modifier.stageLayer(ownLayer) else Modifier) {
                    Box(
                        Modifier.leaving(entry.leaving).graphicsLayer {
                            if (pure) return@graphicsLayer
                            transformOrigin = TransformOrigin(0.15f, 0f)
                            scaleX = lerp(0.6f, 1f, swell.value)
                            scaleY = lerp(0.35f, 1f, swell.value)
                        }.focusRequester(focus).focusGroup().focusable().semantics { popup() }
                    ) { entry.content() }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (liquid || blends) Modifier.stageLayer(ownLayer) else Modifier)
                        .systemBarsPadding()
                        .imePadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .leaving(entry.leaving)
                            .then(if (blends) Modifier.onGloballyPositioned(unfolding.placed) else Modifier)
                            .graphicsLayer {
                                if (blends) unfolding.opening(this)
                                if (pure || blends) return@graphicsLayer
                                // Out of step on purpose, the way a drop settles.
                                scaleX = lerp(0.86f, 1f, swell.value)
                                scaleY = lerp(0.74f, 1f, swell.value)
                            }
                            .focusRequester(focus)
                            .focusGroup()
                            .focusable()
                            .semantics { dialog() }
                            .pointerInput(Unit) { detectTapGestures { } }
                    ) { entry.content() }
                }
            }
        }
    }
    return rememberCombinedBackdrop(if (pure) rememberCombinedBackdrop(withScrim, glassLayer) else withScrim, ownLayer)
}

/** Closed for touch and for screen readers, though still drawn for a moment. */
private fun Modifier.leaving(leaving: Boolean): Modifier = if (!leaving) this else clearAndSetSemantics { }.pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}

/** Below the anchor, or above it when there is no room, and always inside the window. */
@Composable
private fun MenuPlacement(
    host: OverlayHostState,
    entry: OverlayEntry,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier.fillMaxSize().systemBarsPadding().imePadding()) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val own = coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: host.origin?.boundsInWindow() ?: Rect.Zero
            val gap = 4.dp.roundToPx()
            val x = (entry.anchor.left - own.left).toInt()
                .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
            val below = (entry.anchor.bottom - own.top).toInt() + gap
            val above = (entry.anchor.top - own.top).toInt() - gap - placeable.height
            val y = if (below + placeable.height <= constraints.maxHeight || above < 0) below else above
            placeable.place(x, y.coerceIn(0, (constraints.maxHeight - placeable.height).coerceAtLeast(0)))
        }
    }
}

@Composable
private fun RegisterOverlay(
    host: OverlayHostState,
    isMenu: Boolean,
    anchor: Rect,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = currentCompositionLocalContext
    val entry = remember(host) { OverlayEntry(isMenu, context, onDismiss, content) }
    SideEffect {
        entry.context = context
        entry.onDismiss = onDismiss
        entry.content = content
        entry.anchor = anchor
    }
    DisposableEffect(entry) {
        host.entries.add(entry)
        onDispose { if (entry.animatesExit) entry.leaving = true else host.entries.remove(entry) }
    }
}

/** A dialog in the app's own window, or a platform dialog where there is no [StyleStage]. */
@Composable
fun StyledDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    val host = LocalOverlayHost.current
    if (host != null) {
        RegisterOverlay(host, isMenu = false, anchor = Rect.Zero, onDismiss = onDismissRequest, content = content)
    } else {
        Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
            CompositionLocalProvider(LocalGlassBackdrop provides null, content = content)
        }
    }
}

/** A menu that opens next to where it is placed in the layout. */
@Composable
internal fun StyledMenu(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    val host = LocalOverlayHost.current
    if (host != null) {
        var anchor by remember { mutableStateOf<Rect?>(null) }
        Box(Modifier.onGloballyPositioned { c -> anchor = (c.parentLayoutCoordinates ?: c).boundsInWindow() })
        anchor?.let { RegisterOverlay(host, isMenu = true, anchor = it, onDismiss = onDismissRequest, content = content) }
    } else {
        Popup(offset = IntOffset(0, 4), onDismissRequest = onDismissRequest, properties = PopupProperties(focusable = true)) {
            CompositionLocalProvider(LocalGlassBackdrop provides null, content = content)
        }
    }
}

/**
 * Lets scrolling content dissolve as it goes under a floating glass bar that begins [barTop] above the
 * bottom, so that shapes in the content never collide with the icons of the bar.
 */
@Composable
fun Modifier.dissolveUnderBar(barTop: Dp): Modifier {
    if (!isGlassActive()) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val start = size.height - (barTop + 14.dp).toPx()
        val end = size.height - (barTop - 26.dp).toPx()
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black,
                0.5f to Color.Black.copy(alpha = 0.42f),
                1f to Color.Transparent,
                startY = start,
                endY = end
            ),
            topLeft = Offset(0f, start),
            blendMode = BlendMode.DstIn
        )
    }
}

/**
 * Screen [content] with [bars] floating over it. The content must apply the modifier it is given, which
 * records it, so that glass in the bars refracts the content as well as what is behind the content.
 */
@Composable
fun GlassContentScope(
    modifier: Modifier,
    bars: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.(recorded: Modifier) -> Unit
) {
    val liquid = LocalUiStyle.current.liquid
    val behind = LocalGlassBackdrop.current
    val layer = rememberStageLayer()
    val floating = if (behind != null) rememberCombinedBackdrop(behind, layer) else layer
    Box(modifier) {
        content(if (liquid) Modifier.stageLayer(layer) else Modifier)
        val scope = this
        CompositionLocalProvider(LocalGlassBackdrop provides floating) { scope.bars() }
    }
}
