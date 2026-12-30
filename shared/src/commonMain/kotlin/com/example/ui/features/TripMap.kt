package com.example.ui.features

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.platform.PlatformOsmTileImage
import com.example.core.uikit.GlassOnMap
import com.example.core.uikit.MapDrop
import com.example.core.uikit.gliding
import com.example.core.uikit.rememberStageLayer
import com.example.core.uikit.stageLayer
import com.example.core.uikit.streamShown
import com.example.domain.MapSight
import kotlin.math.log2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A place on the map. [number] is its turn in the day; places without one are drawn small. */
data class MapPlace(val id: Int, val latitude: Double, val longitude: Double, val color: Color, val number: Int? = null, val large: Boolean = false)

/** Where a [TripMap] looks, and how it gets elsewhere. */
@Stable
class TripMapState(private val scope: CoroutineScope, start: MapSight, private val square: Double) {
    var sight by mutableStateOf(start)
        internal set
    var size by mutableStateOf(IntSize.Zero)
        internal set
    private var going: Job? = null

    fun stop() = going?.cancel()

    fun at(latitude: Double, longitude: Double): Offset = Offset(
        sight.left(MapSight.xOf(longitude), size.width.toDouble(), square).toFloat(),
        sight.top(MapSight.yOf(latitude), size.height.toDouble(), square).toFloat()
    )

    internal fun drag(by: Offset) {
        sight = sight.moved(by.x.toDouble(), by.y.toDouble(), square)
    }

    internal fun zoom(steps: Double, at: Offset) {
        sight = sight.nearer(steps, at.x - size.width / 2.0, at.y - size.height / 2.0, square)
    }

    internal fun fling(x: Float, y: Float) {
        stop()
        going = scope.launch {
            var was = Offset.Zero
            val speed = Offset(x, y)
            val whole = speed.getDistance()
            if (whole < 60f) return@launch
            AnimationState(0f, whole).animateDecay(exponentialDecay(1.6f)) {
                val now = speed / whole * value
                drag(now - was)
                was = now
            }
        }
    }

    /** One step nearer or farther, around [at] or the middle. */
    fun step(steps: Double, at: Offset? = null) {
        stop()
        going = scope.launch {
            var done = 0.0
            Animatable(0f).animateTo(1f, tween(260, easing = FastOutSlowInEasing)) {
                zoom(steps * value - done, at ?: Offset(size.width / 2f, size.height / 2f))
                done = steps * value
            }
        }
    }

    fun glideTo(target: MapSight) {
        stop()
        val from = sight
        going = scope.launch {
            Animatable(0f).animateTo(1f, tween(620, easing = FastOutSlowInEasing)) {
                val t = value.toDouble()
                sight = MapSight(from.x + (target.x - from.x) * t, from.y + (target.y - from.y) * t, from.zoom + (target.zoom - from.zoom) * t)
            }
        }
    }

    /** Shows all of [places], left of the buttons that stand on the map. */
    fun show(places: List<Pair<Double, Double>>, edge: Double = square * 0.2, buttons: Double = square * 0.22) {
        MapSight.over(places, size.width - buttons, size.height.toDouble(), square, edge)?.let { glideTo(it.moved(-buttons / 2, 0.0, square)) }
    }
}

@Composable
fun rememberTripMapState(latitude: Double, longitude: Double, zoom: Double = 14.0): TripMapState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    return remember { TripMapState(scope, MapSight.of(latitude, longitude, zoom), 256.0 * density) }
}

/** A map that follows the finger: drag, throw, pinch, turn the wheel or tap twice. A tap on one of [places] chooses it. */
@Composable
fun TripMap(
    map: TripMapState, places: List<MapPlace>, route: List<Pair<Double, Double>>, me: Pair<Double, Double>?, description: String,
    modifier: Modifier = Modifier, onPlace: (MapPlace?) -> Unit = {}, over: @Composable BoxScope.() -> Unit = {}
) {
    val drops = streamShown()
    val ground = rememberStageLayer()
    val square = 256.0 * LocalDensity.current.density
    val sharp by remember(square) { derivedStateOf { map.sight.squares(map.size.width.toDouble(), map.size.height.toDouble(), square) } }
    val coarse by remember(square) { derivedStateOf { map.sight.squares(map.size.width.toDouble(), map.size.height.toDouble(), square, coarser = 3) } }
    val shownPlaces by rememberUpdatedState(places)
    val choose by rememberUpdatedState(onPlace)

    Box(
        modifier.clipToBounds().background(MaterialTheme.colorScheme.surfaceVariant).onSizeChanged { map.size = it }.testTag("trip_map")
            .pointerInput(map) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    map.stop()
                    val speed = VelocityTracker().apply { addPointerInputChange(down) }
                    var way = 0f
                    var alone = true
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        val pan = event.calculatePan()
                        way += pan.getDistance()
                        if (fingers > 1) alone = false
                        if (!alone || way > viewConfiguration.touchSlop) {
                            val middle = event.calculateCentroid()
                            map.drag(pan)
                            val factor = event.calculateZoom()
                            if (factor != 1f && middle != Offset.Unspecified) map.zoom(log2(factor.toDouble()), middle)
                            // Also a finger that rests: the list around this would take it over.
                            event.changes.forEach { it.consume() }
                        }
                        event.changes.firstOrNull { it.id == down.id }?.let { speed.addPointerInputChange(it) }
                    } while (event.changes.any { it.pressed })
                    if (alone && way > viewConfiguration.touchSlop) speed.calculateVelocity().let { map.fling(it.x, it.y) }
                }
            }
            .pointerInput(map) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val wheel = event.changes.firstOrNull() ?: continue
                        if (event.type != PointerEventType.Scroll || wheel.scrollDelta.y == 0f) continue
                        wheel.consume()
                        map.stop()
                        map.zoom(-0.25 * wheel.scrollDelta.y.coerceIn(-3f, 3f), wheel.position)
                    }
                }
            }
            .pointerInput(map) {
                detectTapGestures(
                    onDoubleTap = { map.step(1.0, it) },
                    onTap = { at ->
                        // The body of a drop lies above the place itself.
                        choose(shownPlaces.map { it to (map.at(it.latitude, it.longitude) - Offset(0f, 14.dp.toPx()) - at).getDistance() }
                            .filter { it.second < 30.dp.toPx() }.minByOrNull { it.second }?.first)
                    }
                )
            }
    ) {
        Box(Modifier.fillMaxSize().then(if (drops) Modifier.stageLayer(ground) else Modifier)) {
            listOf(coarse, sharp).distinct().forEach { layer ->
                val n = 1 shl layer.z
                layer.all.forEach { (x, y) ->
                    key(layer.z, x, y) {
                        // Whole pixels at both edges, so that no line shows between two squares.
                        PlatformOsmTileImage(x, y, layer.z, description, Modifier.gliding {
                            Rect(
                                map.sight.left(x.toDouble() / n, map.size.width.toDouble(), square).toFloat(), map.sight.top(y.toDouble() / n, map.size.height.toDouble(), square).toFloat(),
                                map.sight.left((x + 1.0) / n, map.size.width.toDouble(), square).toFloat(), map.sight.top((y + 1.0) / n, map.size.height.toDouble(), square).toFloat()
                            )
                        })
                    }
                }
            }
        }
        val line = MaterialTheme.colorScheme.primary
        Canvas(Modifier.fillMaxSize()) {
            if (route.size >= 2) {
                val path = Path()
                route.forEachIndexed { i, (lat, lon) -> map.at(lat, lon).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
                drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(
                    path, line, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx())))
                )
            }
            places.filter { it.number == null && !it.large || !drops }.forEach { place ->
                val at = map.at(place.latitude, place.longitude)
                val radius = (if (place.large) 9.dp else if (place.number != null) 12.dp else 6.dp).toPx()
                drawCircle(Color.White, radius + 2.dp.toPx(), at)
                drawCircle(place.color, radius, at)
            }
            me?.let { (lat, lon) ->
                val at = map.at(lat, lon)
                drawCircle(Color(0xFF2563EB).copy(alpha = 0.20f), 20.dp.toPx(), at)
                drawCircle(Color.White, 9.dp.toPx(), at)
                drawCircle(Color(0xFF2563EB), 6.5.dp.toPx(), at)
            }
        }
        // In glass every place is a drop of water that lies on the map.
        if (drops) places.filter { it.number != null || it.large }.forEachIndexed { i, place ->
            key(place.id) { MapDrop({ map.at(place.latitude, place.longitude) }, place.color, ground, i, large = place.large) }
        }
        places.filter { it.number != null }.forEach { place ->
            key(place.id) {
                Box(
                    Modifier.gliding {
                        val at = map.at(place.latitude, place.longitude) - if (drops) Offset(0f, 21.dp.toPx()) else Offset.Zero
                        val half = 14.dp.toPx()
                        Rect(at.x - half, at.y - half, at.x + half, at.y + half)
                    }, contentAlignment = Alignment.Center
                ) { Text("${place.number}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
        GlassOnMap(ground.takeIf { drops }) { over() }
    }
}
