package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * A picture to be read by the AI or for its code: every kind the phone can show, as a JPEG that is sharp enough for
 * small print. Photos straight from a camera are 5 to 15 MB, and were turned away as too large before.
 */
object PictureToRead {
    const val LONGEST_SIDE = 2600

    fun jpeg(context: Context, uri: Uri): ByteArray? = runCatching {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > LONGEST_SIDE) decoder.setTargetSize(
                (info.size.width.toLong() * LONGEST_SIDE / longest).toInt().coerceAtLeast(1),
                (info.size.height.toLong() * LONGEST_SIDE / longest).toInt().coerceAtLeast(1)
            )
        }
        ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }.getOrNull()
}
