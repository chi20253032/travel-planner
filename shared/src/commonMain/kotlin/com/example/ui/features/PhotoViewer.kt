package com.example.ui.features

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.styleShape
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.core.platform.PlatformPhotoImage
import com.example.domain.PhotoPlaces
import com.example.domain.TripDay
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

/** One photo large, with the others beside it: swipe for the next, pinch or tap twice to come nearer. */
@Composable
fun PhotoViewer(startId: Int, controller: TravelPlannerController, onClose: () -> Unit) {
    val state by controller.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val shown = remember(state.activePlan, state.timeline, state.photos) {
        val groups = PhotoPlaces.group(state.activePlan, state.timeline, state.photos)
        groups.flatMap { group -> group.photos.map { it to group } }.ifEmpty { state.photos.map { it to null } }
    }
    if (shown.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val pages = rememberPagerState(initialPage = shown.indexOfFirst { it.first.id == startId }.coerceAtLeast(0)) { shown.size }
    val scope = rememberCoroutineScope()
    var near by remember { mutableStateOf(false) }
    val (photo, group) = shown[pages.currentPage.coerceIn(shown.indices)]
    val at = photo.takenAt.takeIf { 'T' in it }?.substringAfter('T')?.take(5)
    ExpressiveDialogShell(
        title = listOfNotNull(group?.day?.let { TripDay.dayLabel(it, strings) }, group?.stop?.activity).joinToString("　").ifEmpty { said("旅の写真") },
        subtitle = listOfNotNull(at, "${pages.currentPage + 1} / ${shown.size}").joinToString("　"),
        emoji = "camera", onDismiss = onClose, wide = true, modifier = Modifier.testTag("photo_viewer")
    ) {
        HorizontalPager(
            pages, Modifier.weight(1f, fill = false).fillMaxWidth().height(620.dp).clip(styleShape(22.dp)).testTag("photo_pages"),
            userScrollEnabled = !near, pageSpacing = 12.dp, key = { page -> shown.getOrNull(page)?.first?.id ?: -page }
        ) { page ->
            Nearer(isShown = page == pages.settledPage, onNear = { if (page == pages.currentPage) near = it }) {
                shown.getOrNull(page)?.let { PlatformPhotoImage(it.first.photoUri, strings.wallet.tripPhotoDesc, Modifier.fillMaxSize(), whole = true) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            fun turn(by: Int) = scope.launch { pages.animateScrollToPage((pages.currentPage + by).coerceIn(shown.indices)) }
            ExpressiveGlassIconButton(onClick = { turn(-1) }, modifier = Modifier.size(52.dp).testTag("photo_before")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = said("前の写真"))
            }
            ExpressiveGlassIconButton(
                onClick = { controller.deletePhoto(photo) }, tint = LocalLiquidGlassTokens.current.dangerColor, modifier = Modifier.size(52.dp).testTag("photo_delete")
            ) { Icon(Icons.Default.Delete, contentDescription = strings.wallet.deletePhotoDesc) }
            ExpressiveGlassIconButton(onClick = { turn(1) }, modifier = Modifier.size(52.dp).testTag("photo_after")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = said("次の写真"))
            }
        }
    }
}

private const val NEAREST = 5f

/** Lets [content] be drawn nearer with two fingers, two taps or the wheel, and moved about while it is. */
@Composable
private fun Nearer(isShown: Boolean, onNear: (Boolean) -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val zoom = remember { Animatable(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(isShown) {
        if (!isShown) {
            zoom.snapTo(1f)
            shift = Offset.Zero
        }
    }

    /** Comes nearer by [factor] around [at], so that what is under the fingers stays there. */
    suspend fun come(factor: Float, at: Offset, pan: Offset, size: IntSize) {
        val old = zoom.value
        val new = (old * factor).coerceIn(1f, NEAREST)
        val fromMiddle = at - Offset(size.width / 2f, size.height / 2f)
        val moved = (shift - fromMiddle) * (new / old) + fromMiddle + pan
        val roomX = size.width * (new - 1f) / 2f
        val roomY = size.height * (new - 1f) / 2f
        shift = Offset(moved.x.coerceIn(-roomX, roomX), moved.y.coerceIn(-roomY, roomY))
        zoom.snapTo(new)
        onNear(new > 1.01f)
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var way = 0f
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        val pan = event.calculatePan()
                        way += pan.getDistance()
                        // A finger that only trembles is still tapping: two taps bring the whole photo back.
                        if (fingers > 1 || (fingers == 1 && zoom.value > 1.01f && way > viewConfiguration.touchSlop)) {
                            val factor = event.calculateZoom()
                            val middle = event.calculateCentroid()
                            if (middle != Offset.Unspecified) scope.launch { come(factor, middle, pan, size) }
                            // Also a finger that rests, or what lies around this would take it over.
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val wheel = event.changes.firstOrNull() ?: continue
                        if (event.type != PointerEventType.Scroll || wheel.scrollDelta.y == 0f) continue
                        wheel.consume()
                        scope.launch { come(if (wheel.scrollDelta.y < 0) 1.2f else 1 / 1.2f, wheel.position, Offset.Zero, size) }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { at ->
                    scope.launch {
                        val target = if (zoom.value > 1.01f) 1f else 2.5f
                        val fromMiddle = at - Offset(size.width / 2f, size.height / 2f)
                        val start = zoom.value
                        val from = shift
                        val to = if (target == 1f) Offset.Zero else fromMiddle * (1f - target)
                        onNear(target > 1f)
                        zoom.animateTo(target, spring(0.78f, 320f)) {
                            val way = if (target == start) 1f else (value - start) / (target - start)
                            shift = from + (to - from) * way
                        }
                    }
                })
            }
            .graphicsLayer {
                scaleX = zoom.value
                scaleY = zoom.value
                translationX = shift.x
                translationY = shift.y
            }
    ) { content() }
}
