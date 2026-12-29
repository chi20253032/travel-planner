package com.example.core.platform

import android.graphics.BitmapFactory
import com.example.domain.TicketCode

private const val LARGEST = 1600

actual fun platformReadTicket(picture: ByteArray): TicketCode? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(picture, 0, picture.size, size)
    if (size.outWidth <= 0) return null
    val shrink = generateSequence(1) { it * 2 }.first { maxOf(size.outWidth, size.outHeight) / it <= LARGEST }
    // A large photo is tried small first, which is quicker and steadier. A small code in it needs all of it.
    return listOf(shrink, 1).distinct().firstNotNullOfOrNull { step ->
        val bitmap = BitmapFactory.decodeByteArray(picture, 0, picture.size, BitmapFactory.Options().apply { inSampleSize = step })
            ?: return@firstNotNullOfOrNull null
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val found = findTicketCode(pixels, bitmap.width, bitmap.height)
        bitmap.recycle()
        found
    }
}
