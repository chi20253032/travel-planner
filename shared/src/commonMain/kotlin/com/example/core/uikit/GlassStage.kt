package com.example.core.uikit

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.DefaultCameraDistance
import androidx.compose.ui.graphics.DefaultShadowColor
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerStrategy
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Density
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.RuntimeShader

/** True where a layer that is drawn into a buffer of its own keeps that until its content changes. */
internal expect val KEEPS_LAYERS: Boolean

/** [shader] as a filter over a layer, whose picture it reads through its uniform [content]. */
internal expect fun shaderEffect(shader: RuntimeShader, content: String): RenderEffect

/** [shader] as something to paint with. */
internal expect fun shaderBrush(shader: RuntimeShader): ShaderBrush

/**
 * Something that glass in front of it can refract. It is recorded once and that one recording is both what
 * is seen and what the glass bends, where `layerBackdrop` of the library draws its content twice.
 */
@Stable
internal class StageLayer(val graphicsLayer: GraphicsLayer) : Backdrop {
    override val isCoordinatesDependent: Boolean = true
    internal var copy: StageLayer? = null

    /** False until there is something to look at: behind a splash screen or outside the window nothing is drawn. */
    internal var drawn by mutableStateOf(false)
    internal var place by mutableStateOf<LayoutCoordinates?>(null)
    private val scope = ScaleReader()

    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        val glass = coordinates?.takeIf { it.isAttached } ?: return
        val stage = place?.takeIf { it.isAttached } ?: return
        val glassSize = size
        withTransform({
            if (layerBlock != null) {
                // The glass is stretched as a whole, and what is seen through it must stay in its place.
                scope.read(glassSize, density, layerBlock)
                if (scope.scaleX != 0f && scope.scaleY != 0f) scale(1f / scope.scaleX, 1f / scope.scaleY, Offset.Zero)
            }
            val at = runCatching { stage.localPositionOf(glass, Offset.Zero) }.getOrElse { glass.positionInWindow() - stage.positionInWindow() }
            translate(-at.x, -at.y)
        }) { drawLayer(graphicsLayer) }
    }
}

@Composable
internal fun rememberStageLayer(rests: Boolean = false): StageLayer {
    val layer = rememberGraphicsLayer()
    // What stands still is painted once by the graphics chip, at full size, and only copied from then on.
    if (rests && KEEPS_LAYERS) SideEffect { layer.compositingStrategy = LayerStrategy.Offscreen }
    return remember(layer) { StageLayer(layer) }
}

/** [of] as frosted glass shows it: blurred once for everything that lies in front of it. */
internal class Frost(val of: Backdrop, val blurred: Backdrop)

internal val LocalFrost = staticCompositionLocalOf<Frost?> { null }

/** Keeps a blurred copy of [stage], which is made anew only when that is painted anew. */
@Composable
internal fun rememberFrost(stage: StageLayer): Frost {
    val layer = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { FROST.toPx() }
    SideEffect {
        layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
    }
    return remember(stage, layer) {
        val copy = StageLayer(layer)
        stage.copy = copy
        Frost(stage, copy)
    }
}

private val FROST = 18.dp

/**
 * A layer for something that moves on its own. Only it is painted anew then; without one everything it lies
 * on would be as well, and a pane of glass bends its whole background again each time.
 */
internal fun Modifier.movesAlone(): Modifier = graphicsLayer()

/** Draws the content into [stage] and from there onto the screen. */
internal fun Modifier.stageLayer(stage: StageLayer): Modifier = this then StageElement(stage)

private data class StageElement(val stage: StageLayer) : ModifierNodeElement<StageNode>() {
    override fun create() = StageNode(stage)
    override fun update(node: StageNode) {
        if (node.stage !== stage) {
            node.stage.place = null
            node.stage = stage
        }
    }
}

private class StageNode(var stage: StageLayer) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun ContentDrawScope.draw() {
        val own = this
        stage.graphicsLayer.record { own.drawContent() }
        stage.copy?.graphicsLayer?.record { drawLayer(stage.graphicsLayer) }
        drawLayer(stage.graphicsLayer)
        if (!stage.drawn) stage.drawn = true
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            stage.place = coordinates
            stage.copy?.place = coordinates
        }
    }

    override fun onDetach() {
        stage.place = null
    }
}

/** Runs a layer block only to learn how far it scales. */
private class ScaleReader : GraphicsLayerScope {
    override var size: Size = Size.Unspecified
    override var density = 1f
    override var fontScale = 1f
    override var scaleX = 1f
    override var scaleY = 1f
    override var alpha = 1f
    override var translationX = 0f
    override var translationY = 0f
    override var shadowElevation = 0f
    override var ambientShadowColor: Color = DefaultShadowColor
    override var spotShadowColor: Color = DefaultShadowColor
    override var rotationX = 0f
    override var rotationY = 0f
    override var rotationZ = 0f
    override var cameraDistance = DefaultCameraDistance
    override var transformOrigin: TransformOrigin = TransformOrigin.Center
    override var shape: Shape = RectangleShape
    override var clip = false
    override var renderEffect: RenderEffect? = null
    override var blendMode: BlendMode = BlendMode.SrcOver
    override var colorFilter: ColorFilter? = null
    override var compositingStrategy: CompositingStrategy = CompositingStrategy.Auto

    fun read(size: Size, density: Density, block: GraphicsLayerScope.() -> Unit) {
        this.size = size
        this.density = density.density
        fontScale = density.fontScale
        scaleX = 1f
        scaleY = 1f
        block()
    }
}
