package com.example.core.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The squares of the map that were looked at once, so that they are there again without a connection. Nothing is
 * fetched ahead: the servers of OpenStreetMap are for people who look at a map, not for copying it.
 */
class MapTiles(
    private val dir: File,
    private val maxBytes: Long = 120L * 1024 * 1024,
    private val now: () -> Long = System::currentTimeMillis,
    private val fetch: (String) -> ByteArray? = ::download
) {
    private fun file(x: Int, y: Int, z: Int) = File(dir, "$z/$x/$y.png")

    /** The square, from here if it is young enough, else from the network, else however old it is. */
    fun load(x: Int, y: Int, z: Int): ByteArray? {
        val kept = file(x, y, z)
        if (kept.isFile && now() - kept.lastModified() < FRESH_MS) return kept.readBytes()
        val fresh = runCatching { fetch("https://tile.openstreetmap.org/$z/$x/$y.png") }.getOrNull()?.takeIf(::isPicture)
        if (fresh == null) return if (kept.isFile) kept.readBytes() else null
        runCatching {
            kept.parentFile?.mkdirs()
            // Written beside it first: half a picture would stay half for weeks.
            val part = File(kept.parentFile, "${kept.name}.${Thread.currentThread().id}.part")
            part.writeBytes(fresh)
            if (!part.renameTo(kept)) {
                kept.delete()
                if (!part.renameTo(kept)) part.delete()
            }
            kept.setLastModified(now())
            if (++written % 40 == 1) trim()
        }
        return fresh
    }

    private var written = 0

    /** Lets go of the oldest once there are too many. */
    internal fun trim() {
        val all = dir.walkTopDown().filter { it.isFile }.map { Triple(it, it.length(), it.lastModified()) }.toList()
        var size = all.sumOf { it.second }
        for ((file, bytes, _) in all.sortedBy { it.third }) {
            if (size <= maxBytes) break
            if (file.delete()) size -= bytes
        }
    }

    companion object {
        private const val FRESH_MS = 14L * 24 * 60 * 60 * 1000

        private fun isPicture(bytes: ByteArray) = bytes.size > 60 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()

        private fun download(url: String): ByteArray? {
            val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("User-Agent", "FamilyTravelPlanner/${com.example.shared.AppBuildInfo.APP_VERSION_NAME}")
            }
            return try {
                if (conn.responseCode == 200) conn.inputStream.use { it.readBytes() } else null
            } finally {
                conn.disconnect()
            }
        }
    }
}

@Composable
internal fun StoredTile(tiles: MapTiles?, x: Int, y: Int, z: Int, contentDescription: String, modifier: Modifier, decode: (ByteArray) -> ImageBitmap?) {
    val picture by produceState<ImageBitmap?>(null, tiles, x, y, z) {
        value = withContext(Dispatchers.IO) { runCatching { tiles?.load(x, y, z)?.let(decode) }.getOrNull() }
    }
    val shown = picture
    if (shown != null) Image(shown, contentDescription, modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}
