package com.example.core.uikit

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asAndroidRuntimeShader

internal actual fun shaderEffect(shader: RuntimeShader, content: String): RenderEffect =
    android.graphics.RenderEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), content).asComposeRenderEffect()

internal actual fun shaderBrush(shader: RuntimeShader): ShaderBrush = ShaderBrush(shader.asAndroidRuntimeShader())

/** Listens only while the app is in front. */
@Composable
internal actual fun PhoneTilt(onTilt: (x: Float, y: Float) -> Unit) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onTilt)
    LifecycleResumeEffect(context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravity = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) =
                report(event.values[0] / SensorManager.GRAVITY_EARTH, event.values[1] / SensorManager.GRAVITY_EARTH)
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (gravity != null) runCatching { sensors?.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI) }
        onPauseOrDispose { runCatching { sensors?.unregisterListener(listener) } }
    }
}

internal actual val KEEPS_LAYERS: Boolean = true

internal actual fun readable(picture: ImageBitmap): ImageBitmap =
    picture.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }.asImageBitmap()

internal actual fun Paint.softens(radius: Float) {
    nativePaint.maskFilter = if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null
}

internal actual fun Paint.shadesWith(shader: RuntimeShader?) {
    nativePaint.shader = shader?.asAndroidRuntimeShader()
}
