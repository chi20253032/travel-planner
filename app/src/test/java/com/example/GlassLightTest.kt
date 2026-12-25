package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.example.core.uikit.WallpaperLight
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class GlassLightTest {
    /** Each part of the picture is measured where it lies. */
    @Test
    fun pictureIsMeasuredPlaceByPlace() {
        val picture = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        for (y in 400 until 800) for (x in 0 until 400) picture.setPixel(x, y, Color.BLACK)
        val cells = WallpaperLight.measure(picture.asImageBitmap())
        assertEquals(1f, cells.first(), 0.01f)
        assertEquals(0f, cells.last(), 0.01f)
    }
}
