package com.example.core.uikit

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import com.kyant.backdrop.Backdrop
import androidx.compose.ui.unit.LayoutDirection
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.PI
import kotlin.math.ceil

// The shadow, the glint and the inner glow of a piece of glass, drawn exactly as the library Backdrop does.
// That paints all three anew whenever the glass moves in front of its background, so for every card in every
// frame of a scroll; here each is kept until it itself changes. Adapted from ShadowModifier, HighlightModifier,
// InnerShadowModifier and Shaders of AndroidLiquidGlass (https://github.com/Kyant0/AndroidLiquidGlass),
// Copyright Kyant, Apache License 2.0.

/** Gives everything painted a soft edge of [radius]. */
internal expect fun Paint.softens(radius: Float)

internal expect fun Paint.shadesWith(shader: RuntimeShader?)

/** Shadow below what follows, and [highlight] and [glow] above it. */
internal fun Modifier.glassEdges(shape: () -> Shape, shadow: () -> Shadow?, highlight: () -> Highlight?, glow: (() -> InnerShadow?)?, passed: (() -> PassedLight)? = null, rim: GlassRim? = null, prism: Boolean = false): Modifier =
    this then EdgesElement(shape, shadow, highlight, glow, passed, rim, prism)

/** Light that falls through glass into its own shadow, [offset] from the glass. */
internal data class PassedLight(val color: Color, val offset: DpOffset, val blur: Dp, val flow: Float = 0f)

/** The lit rim of a pane, for glass that lies on it. */
internal class GlassRim : Backdrop {
    override val isCoordinatesDependent = true
    internal var place by mutableStateOf<LayoutCoordinates?>(null)
    internal var paint: (DrawScope.() -> Unit)? = null

    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        val glass = coordinates?.takeIf { it.isAttached } ?: return
        val pane = place?.takeIf { it.isAttached } ?: return
        val at = pane.localPositionOf(glass, Offset.Zero)
        translate(-at.x, -at.y) { paint?.invoke(this) }
    }
}

private data class EdgesElement(val shape: () -> Shape, val shadow: () -> Shadow?, val highlight: () -> Highlight?, val glow: (() -> InnerShadow?)?, val passed: (() -> PassedLight)?, val rim: GlassRim?, val prism: Boolean) :
    ModifierNodeElement<EdgesNode>() {
    override fun create() = EdgesNode(shape, shadow, highlight, glow, passed, rim, prism)
    override fun update(node: EdgesNode) {
        node.shape = shape
        node.shadow = shadow
        node.highlight = highlight
        node.glow = glow
        node.passed = passed
        node.rim = rim
        node.prism = prism
    }
}

private class EdgesNode(var shape: () -> Shape, var shadow: () -> Shadow?, var highlight: () -> Highlight?, var glow: (() -> InnerShadow?)?, var passed: (() -> PassedLight)?, var rim: GlassRim?, var prism: Boolean) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var shadowLayer: GraphicsLayer? = null
    private var highlightLayer: GraphicsLayer? = null
    private var glowLayer: GraphicsLayer? = null

    // What each layer shows at the moment.
    private var shadowNow: Shadow? = null
    private var highlightNow: Highlight? = null
    private var glowNow: InnerShadow? = null
    private var passedNow: PassedLight? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        rim?.place = coordinates
    }

    private var outline: Outline? = null
    private var path: Path? = null
    private var shaped: Shape? = null
    private var size = Size.Unspecified
    private var density = 0f
    private var direction = LayoutDirection.Ltr

    private val paint = Paint()
    private val line = Paint().apply { style = PaintingStyle.Stroke }
    private var glint: RuntimeShader? = null
    private var net: RuntimeShader? = null

    override fun onDetach() {
        val graphics = requireGraphicsContext()
        rim?.paint = null
        rim?.place = null
        listOfNotNull(shadowLayer, highlightLayer, glowLayer).forEach(graphics::releaseGraphicsLayer)
        shadowLayer = null
        highlightLayer = null
        glowLayer = null
        forget()
    }

    private fun forget() {
        shadowNow = null
        highlightNow = null
        glowNow = null
    }

    private fun Canvas.clipsTo(outline: Outline) = when (outline) {
        is Outline.Rectangle -> clipRect(outline.rect)
        is Outline.Rounded -> clipPath(path!!)
        is Outline.Generic -> clipPath(outline.path)
    }

    override fun ContentDrawScope.draw() {
        val form = shape()
        if (shaped != form || this@EdgesNode.size != size || this@EdgesNode.density != density || direction != layoutDirection) {
            shaped = form
            this@EdgesNode.size = size
            this@EdgesNode.density = density
            direction = layoutDirection
            val made = form.createOutline(size, layoutDirection, this)
            outline = made
            path = (made as? Outline.Rounded)?.let { Path().apply { addRoundRect(it.roundRect) } }
            forget()
        }
        val outline = outline!!
        shadow()?.let { drawShadow(it, outline) }
        drawContent()
        highlight()?.takeIf { it.width.value > 0f }?.let { drawHighlight(it, outline) }
        if (isRenderEffectSupported()) glow?.invoke()?.let { drawGlow(it, outline) }
        rim?.paint = {
            highlightLayer?.let { translate(-1f, -1f) { drawLayer(it) } }
            glowLayer?.let { drawLayer(it) }
        }
    }

    private fun ContentDrawScope.drawShadow(shadow: Shadow, outline: Outline) {
        val layer = shadowLayer ?: requireGraphicsContext().createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            shadowLayer = it
        }
        val radius = shadow.radius.toPx()
        val light = passed?.invoke()
        if (shadowNow != shadow || passedNow != light) {
            shadowNow = shadow
            passedNow = light
            val x = shadow.offset.x.toPx()
            val y = shadow.offset.y.toPx()
            // Lengths have to be known before: while a layer is recorded, this scope cannot convert them.
            val cell = 21.dp.toPx()
            val blur = light?.blur?.toPx() ?: 0f
            val dx = (light?.offset?.x?.toPx() ?: 0f) - x
            val dy = (light?.offset?.y?.toPx() ?: 0f) - y
            // Narrower than the glass, so that shadow stays around it.
            val wide = size.width
            val slim = 1f - 12.dp.toPx() / wide.coerceAtLeast(1f)
            paint.color = shadow.color
            paint.softens(radius)
            layer.alpha = shadow.alpha
            layer.blendMode = shadow.blendMode
            layer.record(size = IntSize(ceil(size.width + radius * 4f + x).toInt(), ceil(size.height + radius * 4f + y).toInt())) {
                translate(radius * 2f + x, radius * 2f + y) {
                    val canvas = drawContext.canvas
                    canvas.drawOutline(outline, paint)
                    if (light != null) {
                        paint.color = light.color
                        paint.softens(blur)
                        if (isRuntimeShaderSupported()) paint.shadesWith((net ?: RuntimeShader(CAUSTIC).also { net = it }).apply {
                            setFloatUniform("hue", light.color.red, light.color.green, light.color.blue)
                            setFloatUniform("cell", cell)
                            setFloatUniform("flow", light.flow)
                        })
                        canvas.save()
                        canvas.translate(dx + wide * (1f - slim) / 2f, dy)
                        canvas.scale(slim, 1f)
                        canvas.drawOutline(outline, paint)
                        canvas.restore()
                        paint.shadesWith(null)
                    }
                    // Nothing of it shows through the glass itself.
                    canvas.translate(-x, -y)
                    canvas.drawOutline(outline, CUT)
                    canvas.translate(x, y)
                }
            }
        }
        translate(-radius * 2f, -radius * 2f) { drawLayer(layer) }
    }

    private fun ContentDrawScope.drawHighlight(highlight: Highlight, outline: Outline) {
        val layer = highlightLayer ?: requireGraphicsContext().createGraphicsLayer().also { highlightLayer = it }
        if (highlightNow != highlight) {
            highlightNow = highlight
            line.color = highlight.style.color
            line.strokeWidth = ceil(highlight.width.toPx().coerceAtMost(size.minDimension / 2f)) * 2f
            line.softens(highlight.blurRadius.toPx())
            val style = highlight.style
            if (isRuntimeShaderSupported() && style is HighlightStyle.Default) {
                val shader = glint ?: RuntimeShader(GLINT).also { glint = it }
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", size.minDimension / 2f)
                shader.setColorUniform("color", style.color.copy(alpha = 1f))
                shader.setFloatUniform("angle", style.angle * (PI / 180f).toFloat())
                shader.setFloatUniform("falloff", style.falloff)
                shader.setFloatUniform("prism", if (prism) 0.38f else 0f)
                line.shadesWith(shader)
            }
            layer.alpha = highlight.alpha
            layer.blendMode = style.blendMode
            layer.record(size = IntSize(ceil(size.width).toInt() + 2, ceil(size.height).toInt() + 2)) {
                translate(1f, 1f) {
                    val canvas = drawContext.canvas
                    canvas.save()
                    canvas.clipsTo(outline)
                    canvas.drawOutline(outline, line)
                    canvas.restore()
                }
            }
        }
        translate(-1f, -1f) { drawLayer(layer) }
    }

    private fun ContentDrawScope.drawGlow(glow: InnerShadow, outline: Outline) {
        val layer = glowLayer ?: requireGraphicsContext().createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            glowLayer = it
        }
        if (glowNow != glow) {
            val radius = glow.radius.toPx()
            if (glowNow?.radius != glow.radius) layer.renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
            glowNow = glow
            val x = glow.offset.x.toPx()
            val y = glow.offset.y.toPx()
            paint.color = glow.color
            paint.softens(0f)
            layer.alpha = glow.alpha
            layer.blendMode = glow.blendMode
            layer.record {
                val canvas = drawContext.canvas
                canvas.save()
                canvas.clipsTo(outline)
                canvas.drawOutline(outline, paint)
                canvas.translate(x, y)
                canvas.drawOutline(outline, CUT)
                canvas.translate(-x, -y)
                canvas.restore()
            }
        }
        val canvas = drawContext.canvas
        canvas.save()
        canvas.clipsTo(outline)
        drawLayer(layer)
        canvas.restore()
    }
}

private val CUT = Paint().apply { blendMode = BlendMode.Clear }

/** The net of bright lines that light draws after it went through moving water. */
internal const val CAUSTIC = """
uniform float3 hue;
uniform float cell;
uniform float flow;

half4 main(float2 p) {
    // Water bends light more the steeper it is, and where many rays meet a bright thread appears. Folding the plane
    // over itself a few times finds those places: threads that branch and run together.
    float2 q = p / cell;
    // Folded alone they would come back every 6.28 cells, as three equal smudges under one card. Slow waves in the
    // plane stretch and bend each stretch of it differently, and some places get more light than others.
    float swell = 0.74 + 0.61 * sin(q.x * 0.53 + 1.0) * sin(q.x * 0.19 + 0.4);
    q += float2(1.9 * sin(q.x * 0.23 + 0.6) + 1.3 * sin(q.x * 0.091 + 2.0), 1.6 * sin(q.x * 0.31 + q.y * 0.2) + 0.9 * sin(q.x * 0.127));
    float2 u = q;
    float t = flow * 0.8 + 23.0;
    float sum = 1.0;
    for (int n = 0; n < 5; n++) {
        float k = t * (1.0 - 3.5 / (float(n) + 1.0));
        u = q + float2(cos(k - u.x) + sin(k + u.y), sin(k - u.y) + cos(k + u.x));
        float2 way = float2(sin(u.x + k), cos(u.y + k));
        way = max(abs(way), float2(0.001));
        sum += 0.8 / length(1.0 / way);
    }
    float net = pow(clamp(abs(1.17 - pow(sum / 5.0, 1.4)), 0.0, 1.0), 8.0) * swell;
    float k = clamp(0.40 + net * 0.75, 0.0, 1.0);
    return half4(half3(mix(hue, float3(1.0), min(net * 0.55, 0.65)) * k), half(k));
}"""

internal const val GLINT = """
uniform float2 size;
uniform float radius;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;
uniform float prism;

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    half4 lit = color * intensity;
    // Glass parts white light: along the rim it runs through all colors, faintly.
    float3 rainbow = 0.5 + 0.5 * cos(6.2831853 * (dot(grad, float2(-normal.y, normal.x)) * 0.8 + (coord.x - coord.y) / 420.0 + float3(0.0, 0.33, 0.67)));
    lit.rgb *= half3(mix(float3(1.0), min(rainbow * 1.5, float3(1.0)), prism));
    return lit;
}"""
