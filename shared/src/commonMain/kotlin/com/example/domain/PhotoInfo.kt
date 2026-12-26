package com.example.domain

/** What the camera wrote into a JPEG about when and where it was taken. */
data class PhotoInfo(val takenAt: String?, val latitude: Double?, val longitude: Double?) {
    companion object {
        /** Stands for a photo that does not say when it was taken, so that it is not looked at again and again. */
        const val UNKNOWN = "-"
        const val HEAD_BYTES = 256 * 1024
        private const val EXIF_POINTER = 0x8769
        private const val GPS_POINTER = 0x8825
        private const val TAKEN = 0x9003
        private const val CHANGED = 0x0132

        /** "2026:05:03 14:20:11" of a camera as "2026-05-03T14:20". */
        fun isoTime(text: String?): String? {
            val m = Regex("^(\\d{4})[:/-](\\d{2})[:/-](\\d{2})[ T](\\d{2}):(\\d{2})").find(text?.trim() ?: return null) ?: return null
            val (year, month, day, hour, minute) = m.destructured
            if (year == "0000" || month.toInt() !in 1..12 || day.toInt() !in 1..31) return null
            return "$year-$month-${day}T$hour:$minute"
        }

        /** Reads the start of a JPEG; null when it is none or carries no such notes. */
        fun read(bytes: ByteArray): PhotoInfo? = runCatching {
            if (u16(bytes, 0, true) != 0xFFD8) return null
            var at = 2
            while (at + 4 < bytes.size && (bytes[at].toInt() and 0xFF) == 0xFF) {
                val marker = bytes[at + 1].toInt() and 0xFF
                val size = u16(bytes, at + 2, true)
                if (marker == 0xE1 && bytes.decodeToString(at + 4, at + 8) == "Exif") return Tiff(bytes, at + 10).info()
                if (marker == 0xDA || size < 2) return null
                at += 2 + size
            }
            null
        }.getOrNull()

        private fun u16(b: ByteArray, at: Int, big: Boolean): Int {
            val first = b[at].toInt() and 0xFF
            val second = b[at + 1].toInt() and 0xFF
            return if (big) first shl 8 or second else second shl 8 or first
        }
    }

    private class Tiff(val bytes: ByteArray, val start: Int) {
        val big = bytes[start].toInt().toChar() == 'M'
        fun u16(at: Int) = u16(bytes, start + at, big)
        fun u32(at: Int) = if (big) u16(at) shl 16 or u16(at + 2) else u16(at + 2) shl 16 or u16(at)

        fun entries(table: Int): Map<Int, Int> = (0 until u16(table)).associate { i -> (table + 2 + i * 12).let { u16(it) to it } }

        fun text(entry: Int): String {
            val length = u32(entry + 4)
            val at = start + if (length > 4) u32(entry + 8) else entry + 8
            return bytes.decodeToString(at, at + length).trimEnd('\u0000')
        }

        fun degrees(entry: Int): Double {
            val at = u32(entry + 8)
            return (0..2).sumOf { i ->
                val under = u32(at + i * 8 + 4)
                val value = if (under == 0) 0.0 else u32(at + i * 8).toDouble() / under
                value / listOf(1.0, 60.0, 3600.0)[i]
            }
        }

        fun info(): PhotoInfo {
            val main = entries(u32(4))
            val exif = main[EXIF_POINTER]?.let { entries(u32(it + 8)) }.orEmpty()
            val gps = main[GPS_POINTER]?.let { entries(u32(it + 8)) }.orEmpty()
            val time = (exif[TAKEN] ?: main[CHANGED])?.let(::text)
            val latitude = gps[2]?.let(::degrees)?.let { if (gps[1]?.let(::text) == "S") -it else it }
            val longitude = gps[4]?.let(::degrees)?.let { if (gps[3]?.let(::text) == "W") -it else it }
            val known = latitude != null && longitude != null && (latitude != 0.0 || longitude != 0.0)
            return PhotoInfo(isoTime(time), latitude.takeIf { known }, longitude.takeIf { known })
        }
    }
}
