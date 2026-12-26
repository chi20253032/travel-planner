package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

/** Draws what has been blurred together with one clear edge again: signs run into each other like drops. */
internal const val MELT = """
uniform shader content;
uniform float melted;
uniform float4 ink;

half4 main(float2 p) {
    half a = content.eval(p).a;
    half drop = half(smoothstep(0.09, 0.27, float(a)));
    a = mix(a, drop, half(melted));
    return half4(half3(ink.rgb), 1.0) * (a * half(ink.a));
}"""

/** Turns one text into the next: the old signs melt, flow over, and set as the new ones. */
private class Melting(private val scope: CoroutineScope, private val pace: Float) {
    private val run = Animatable(1f, 0.001f)
    private var last: TextLayoutResult? = null
    private var before: TextLayoutResult? = null
    private var waiting = false
    private var flow: Job? = null
    private val shader = RuntimeShader(MELT)
    var ink = Color.Unspecified

    fun laid(out: TextLayoutResult) {
        val old = last
        last = out
        if (old == null || old.layoutInput.text.text == out.layoutInput.text.text) return
        before = old
        waiting = true
        // Started from here, not by the change of the text: only now both texts are laid out.
        flow?.cancel()
        flow = scope.launch {
            run.snapTo(0f)
            waiting = false
            run.animateTo(1f, spring(1f, pace, 0.01f))
            before = null
        }
    }

    val signs: Modifier = Modifier.drawWithCache {
        val fresh = obtainGraphicsLayer()
        val soft = obtainGraphicsLayer()
        val whole = obtainGraphicsLayer()
        var ready = false
        onDrawWithContent {
            // Always read, also while waiting: otherwise nothing draws this anew once it starts.
            val now = run.value
            val t = if (waiting) 0f else now
            val old = before
            if (old == null || t >= 1f) {
                ready = false
                drawContent()
                return@onDrawWithContent
            }
            // Android shows a layer that has just got an effect only one frame later.
            if (!ready) drawText(old, ink)
            ready = true
            val pad = 8.dp.toPx()
            val melted = sin(PI * t).toFloat()
            val blur = (old.layoutInput.style.fontSize.toPx() * 0.13f).coerceIn(1.5f, pad / 2f) * melted
            fresh.record { this@onDrawWithContent.drawContent() }
            fresh.alpha = t * t * (3f - 2f * t)
            soft.renderEffect = if (blur > 0.3f) BlurEffect(blur, blur, TileMode.Decal) else null
            val room = IntSize(ceil(maxOf(size.width, old.size.width.toFloat()) + pad * 2f).toInt(), ceil(maxOf(size.height, old.size.height.toFloat()) + pad * 2f).toInt())
            soft.record(size = room) {
                translate(pad, pad) {
                    drawText(old, ink, alpha = 1f - fresh.alpha)
                    drawLayer(fresh)
                }
            }
            shader.setFloatUniform("melted", melted)
            shader.setFloatUniform("ink", ink.red, ink.green, ink.blue, ink.alpha)
            whole.renderEffect = shaderEffect(shader, "content")
            whole.record(size = room) { drawLayer(soft) }
            translate(-pad, -pad) { drawLayer(whole) }
        }
    }
}

/** A short text, most of all a number, that flows from what it was into what it is now. In other styles a plain text. */
@Composable
fun LiquidText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    /** How quickly it flows. */
    pace: Float = 62f
) {
    if (!isPureGlass() || !isRuntimeShaderSupported()) {
        Text(text, modifier, color, style = style, fontWeight = fontWeight, maxLines = maxLines, overflow = overflow)
        return
    }
    val scope = rememberCoroutineScope()
    val melting = remember { Melting(scope, pace) }
    melting.ink = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    Text(text, modifier.then(melting.signs), color, style = style, fontWeight = fontWeight, maxLines = maxLines, overflow = overflow, onTextLayout = melting::laid)
}

/** A time that runs: only the signs that change flow over, and the others stay in their places. */
@Composable
fun LiquidClock(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle = LocalTextStyle.current, fontWeight: FontWeight? = null) {
    if (!isPureGlass() || !isRuntimeShaderSupported()) {
        Text(text, modifier, color, style = style, fontWeight = fontWeight)
        return
    }
    // All digits are equally wide, so that nothing moves aside for them.
    val even = style.copy(fontFeatureSettings = "tnum")
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        text.forEachIndexed { i, sign ->
            key(text.length - i) { LiquidText(sign.toString(), color = color, style = even, fontWeight = fontWeight, overflow = TextOverflow.Visible, pace = 130f) }
        }
    }
}
