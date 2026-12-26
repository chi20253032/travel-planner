package com.example.service

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import com.example.data.models.TravelPhoto
import com.example.domain.PhotoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Finds out when and, where Android lets the app know it, where a photo was taken. */
object PhotoTaken {
    suspend fun read(context: Context, photo: TravelPhoto): TravelPhoto = withContext(Dispatchers.IO) {
        val exif = runCatching { context.contentResolver.openInputStream(Uri.parse(photo.photoUri))?.use { ExifInterface(it) } }.getOrNull()
        val place = FloatArray(2)
        val known = exif?.getLatLong(place) == true && (place[0] != 0f || place[1] != 0f)
        photo.copy(
            takenAt = PhotoInfo.isoTime(exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif?.getAttribute(ExifInterface.TAG_DATETIME))
                ?: PhotoInfo.UNKNOWN,
            latitude = place[0].toDouble().takeIf { known },
            longitude = place[1].toDouble().takeIf { known }
        )
    }
}
