package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

// Writing on water: every sign drips into the field and sends a ring out, and the cursor is a drop that runs along the line.

/** Up to four rings on still water, seen only by the light on their slopes. The words above stay as they are. */
internal const val RIPPLES = """
uniform float2 size;
uniform float4 drops[4];
uniform float unit;
uniform float dark;

half4 main(float2 p) {
    float slope = 0.0;
    for (int i = 0; i < 4; i++) {
        float4 drop = drops[i];
        if (drop.w > 0.0) {
            float2 v = p - drop.xy;
            float l = max(length(v), 0.001);
            float x = (l - drop.z) / (unit * 7.0);
            float ring = cos(x * 2.2) * exp(-x * x * 0.55);
            slope += ring * dot(v / l, float2(-0.55, -0.83)) * drop.w * smoothstep(0.0, unit * 6.0, l);
        }
    }
    float up = max(slope, 0.0);
    float down = max(-slope, 0.0);
    float light = up * up / (up + 0.35) * mix(1.0, 0.55, dark);
    float shade = down * mix(0.13, 0.30, dark);
    float a = clamp(light + shade * (1.0 - light), 0.0, 1.0);
    return half4(half3(half(min(light, a))), half(a));
}"""

/** The water in one field. */
internal class FieldWater(private val scope: CoroutineScope) {
    private class Ring {
        val run = Animatable(1f, 0.001f)
        var at = Offset.Zero
        var power = 1f
    }

    private val rings = List(4) { Ring() }
    private var next = 0
    private val shader = RuntimeShader(RIPPLES)
    private val numbers = FloatArray(16)
    var place: LayoutCoordinates? = null

    /** Something falls in at [at], in the coordinates of [from]. */
    fun drip(from: LayoutCoordinates?, at: Offset, power: Float) {
        if (!scope.moves()) return
        val here = place?.takeIf { it.isAttached } ?: return
        val there = from?.takeIf { it.isAttached } ?: return
        val ring = rings[next]
        next = (next + 1) % rings.size
        ring.at = here.localPositionOf(there, at)
        ring.power = power
        scope.launch {
            ring.run.snapTo(0f)
            ring.run.animateTo(1f, tween(1050, easing = LinearOutSlowInEasing))
        }
    }

    fun draw(scope: DrawScope, dark: Boolean): Unit = with(scope) {
        var any = false
        rings.forEachIndexed { i, ring ->
            val t = ring.run.value
            if (t < 1f) any = true
            val far = hypot(maxOf(ring.at.x, size.width - ring.at.x), size.height).coerceAtMost(260.dp.toPx())
            numbers[i * 4] = ring.at.x
            numbers[i * 4 + 1] = ring.at.y
            numbers[i * 4 + 2] = far * t
            numbers[i * 4 + 3] = if (t < 1f) ring.power * (t * 9f).coerceAtMost(1f) * (1f - t) * (1f - t) else 0f
        }
        if (!any) return@with
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("drops", numbers)
        shader.setFloatUniform("unit", 1.dp.toPx())
        shader.setFloatUniform("dark", if (dark) 1f else 0f)
        drawRect(ShaderBrush(shader.asComposeShader()))
    }
}

/** The cursor: a drop that hangs at the foot of the line, runs ahead when it moves and draws its tail after it. */
internal class CursorDrop(private val scope: CoroutineScope) {
    private val front = Animatable(Offset.Zero, Offset.VectorConverter, Offset(0.5f, 0.5f))
    private val tail = Animatable(0f, 0.5f)
    private val glow = Animatable(1f, 0.005f)
    private var high = 0f
    private var shown = false

    fun to(place: Rect) {
        val at = Offset(place.left, place.bottom)
        high = place.height
        if (!shown || at.y != front.targetValue.y) {
            // On another line it does not run across the words between.
            scope.launch { front.snapTo(at) }
            scope.launch { tail.snapTo(at.x) }
        } else if (at != front.targetValue) {
            scope.launch { front.animateTo(at, spring(0.72f, 1500f, Offset(0.5f, 0.5f))) }
            scope.launch { tail.animateTo(at.x, spring(1f, 380f, 0.5f)) }
        }
        shown = true
    }

    fun gone() {
        shown = false
    }

    /** Breathes instead of blinking. */
    suspend fun breathe() {
        glow.snapTo(1f)
        while (true) {
            delay(700)
            glow.animateTo(0.30f, tween(260))
            delay(180)
            glow.animateTo(1f, tween(260))
        }
    }

    fun draw(scope: DrawScope, color: Color): Unit = with(scope) {
        if (!shown || high <= 0f) return@with
        val at = front.value
        val wide = 2.4.dp.toPx()
        val r = 3.1.dp.toPx()
        val x = at.x.coerceIn(wide / 2f, maxOf(size.width - wide / 2f, wide / 2f))
        val foot = at.y - r
        val alpha = glow.value
        val far = abs(x - tail.value)
        if (far > 0.5f) {
            // Drawn out it gets thinner: there is only so much water in it.
            val thin = (r * 1.7f * (1f - far / 90.dp.toPx())).coerceAtLeast(wide * 0.5f)
            drawLine(color, Offset(tail.value.coerceIn(0f, size.width), foot), Offset(x, foot), thin, StrokeCap.Round, alpha = alpha * 0.8f)
        }
        // It leans back against its way.
        val lean = ((tail.value - x) * 0.10f).coerceIn(-high * 0.18f, high * 0.18f)
        drawLine(color, Offset(x + lean, at.y - high + wide), Offset(x, foot), wide, StrokeCap.Round, alpha = alpha)
        drawCircle(color, r, Offset(x, foot), alpha = alpha)
        drawRoundRect(
            Color.White, Offset(x - r * 0.52f, foot - r * 0.55f), Size(r * 0.62f, r * 0.62f), CornerRadius(r),
            alpha = 0.75f * alpha
        )
    }
}

/** A text field in water. Works as the plain one does; only its cursor and what lies below the words are its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WaterField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    readOnly: Boolean,
    textStyle: TextStyle,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    singleLine: Boolean,
    minLines: Int,
    maxLines: Int,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    source: MutableInteractionSource,
    shape: Shape,
    colors: TextFieldColors,
    dark: Boolean
) {
    // Selection and what the keyboard is composing are kept here, as the field for plain strings does it itself.
    var kept by remember { mutableStateOf(TextFieldValue(value)) }
    val now = kept.copy(text = value)
    SideEffect { if (now.selection != kept.selection || now.composition != kept.composition) kept = now }
    var last by remember(value) { mutableStateOf(value) }

    val scope = rememberCoroutineScope()
    val focused by source.collectIsFocusedAsState()
    val water = remember { FieldWater(scope) }
    val drop = remember { CursorDrop(scope) }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    var words by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var room by remember { mutableStateOf(Size.Zero) }
    val ink = textStyle.color.takeOrElse { if (enabled) (if (focused) colors.focusedTextColor else colors.unfocusedTextColor) else colors.disabledTextColor }.takeOrElse { LocalContentColor.current }

    // Where the words are longer than the field it scrolls them itself and does not tell how far: there its own cursor stays.
    val fits = laid?.let { it.size.width <= room.width + 1f && it.size.height <= room.height + 1f } == true
    val own = focused && !readOnly && enabled && now.selection.collapsed && fits
    fun cursor(): Rect? {
        val out = laid ?: return null
        val shown = visualTransformation.filter(now.annotatedString)
        val at = shown.offsetMapping.originalToTransformed(now.selection.end)
        // For a moment the words laid out are still the old ones.
        return if (at <= out.layoutInput.text.length && out.layoutInput.text.text == shown.text.text) out.getCursorRect(at) else null
    }
    LaunchedEffect(own, now.selection, laid, value) { if (own) cursor()?.let(drop::to) else drop.gone() }
    LaunchedEffect(own, now.selection, value) { if (own) drop.breathe() }
    val before = remember { arrayOf(value) }
    LaunchedEffect(value, laid) {
        if (before[0] != value && focused) cursor()?.let {
            water.drip(words, Offset(it.left, it.bottom - 3f), if (value.length < before[0].length) 0.55f else 0.9f)
            before[0] = value
        } else if (!focused) before[0] = value
    }
    LaunchedEffect(focused) { if (focused) water.drip(water.place, water.place?.size?.let { Offset(it.width * 0.12f, it.height * 0.6f) } ?: Offset.Zero, 0.7f) }

    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = now,
            onValueChange = {
                kept = it
                val changed = last != it.text
                last = it.text
                if (changed) onValueChange(it.text)
            },
            modifier = modifier
                .onGloballyPositioned { water.place = it }
                .drawBehind { water.draw(this, dark) }
                .defaultMinSize(TextFieldDefaults.MinWidth, TextFieldDefaults.MinHeight),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle.merge(TextStyle(color = ink)),
            cursorBrush = SolidColor(if (own) Color.Transparent else colors.cursorColor),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = source,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            onTextLayout = { laid = it },
            decorationBox = { inner ->
                TextFieldDefaults.DecorationBox(
                    value = value,
                    innerTextField = {
                        Box(
                            Modifier
                                .onGloballyPositioned {
                                    words = it
                                    room = Size(it.size.width.toFloat(), it.size.height.toFloat())
                                }
                                .drawWithContent {
                                    drawContent()
                                    if (own) drop.draw(this, colors.cursorColor)
                                },
                            propagateMinConstraints = true
                        ) { inner() }
                    },
                    enabled = enabled,
                    singleLine = singleLine,
                    visualTransformation = visualTransformation,
                    interactionSource = source,
                    label = label,
                    placeholder = placeholder,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    shape = shape,
                    colors = colors
                )
            }
        )
    }
}

/** Everywhere else the plain field is used. */
internal fun waterFieldWorks(): Boolean = isRuntimeShaderSupported()
