package com.example.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.awt.GraphicsEnvironment
import java.awt.Window
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/** The icon of the app, the same as on the phone; without it Windows shows the cup of Java. */
internal object DesktopAppIcon {
    private val sizes = listOf(16, 24, 32, 48, 64, 128, 256)

    /** Each size was drawn for itself, so that the small ones stay clear. */
    val images: List<BufferedImage> by lazy {
        sizes.mapNotNull { size -> javaClass.getResourceAsStream("/icon/icon-$size.png")?.use(ImageIO::read) }
    }

    val painter: Painter by lazy { BitmapPainter(images.last().toComposeImageBitmap()) }

    fun putOn(window: Window) {
        window.setIconImages(images)
    }
}

/** [width] by [height], or what the screen has room for: a window larger than the screen hides its own buttons. */
internal fun fitted(width: Int, height: Int): DpSize {
    val room = runCatching { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }.getOrNull()
    return DpSize(
        minOf(width, room?.width ?: width).dp,
        minOf(height, room?.height ?: height).dp
    )
}
