package com.example.core.uikit

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asSkikoRuntimeShader
import org.jetbrains.skia.ImageFilter

internal actual fun shaderEffect(shader: RuntimeShader, content: String): RenderEffect =
    ImageFilter.makeRuntimeShader(shader.asSkikoRuntimeShader(), content, null).asComposeRenderEffect()

@Composable
internal actual fun PhoneTilt(onTilt: (x: Float, y: Float) -> Unit) = Unit

internal actual val KEEPS_LAYERS: Boolean = false

internal actual fun readable(picture: ImageBitmap): ImageBitmap = picture
