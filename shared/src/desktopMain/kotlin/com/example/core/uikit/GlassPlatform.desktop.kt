package com.example.core.uikit

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asSkikoRuntimeShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.skiaPaint
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.MaskFilter

internal actual fun shaderEffect(shader: RuntimeShader, content: String): RenderEffect =
    ImageFilter.makeRuntimeShader(shader.asSkikoRuntimeShader(), content, null).asComposeRenderEffect()

internal actual fun shaderBrush(shader: RuntimeShader): ShaderBrush = ShaderBrush(shader.asSkikoRuntimeShader().makeShader())

@Composable
internal actual fun PhoneTilt(onTilt: (x: Float, y: Float) -> Unit) = Unit

internal actual val KEEPS_LAYERS: Boolean = false

internal actual fun readable(picture: ImageBitmap): ImageBitmap = picture

internal actual fun Paint.softens(radius: Float) {
    skiaPaint.maskFilter = if (radius > 0f) MaskFilter.makeBlur(FilterBlurMode.NORMAL, radius) else null
}

internal actual fun Paint.shadesWith(shader: RuntimeShader?) {
    skiaPaint.shader = shader?.asSkikoRuntimeShader()?.makeShader()
}
