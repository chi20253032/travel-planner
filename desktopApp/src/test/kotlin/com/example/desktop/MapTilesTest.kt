package com.example.desktop

import com.example.core.platform.MapTiles
import com.example.domain.Smoothness
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTilesTest {
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()) + ByteArray(200) { it.toByte() }

    @Test
    fun whatWasSeenOnceIsThereWithoutAConnection() {
        val dir = Files.createTempDirectory("tiles").toFile()
        var asked = 0
        var online = true
        var answer = png
        var now = System.currentTimeMillis()
        val tiles = MapTiles(dir, now = { now }) { asked++; if (online) answer else throw IOException("offline") }
        assertArrayEquals(png, tiles.load(1, 2, 14))
        assertArrayEquals(png, tiles.load(1, 2, 14))
        assertEquals("not asked twice", 1, asked)
        online = false
        assertNull("never seen", tiles.load(5, 5, 14))
        now += 30L * 24 * 3600 * 1000
        assertArrayEquals("old is better than nothing", png, tiles.load(1, 2, 14))
        online = true
        answer = "<html>sorry</html>".toByteArray()
        assertArrayEquals("no picture is not kept", png, tiles.load(1, 2, 14))
    }

    @Test
    fun theOldestGoesFirst() {
        val dir = Files.createTempDirectory("tiles").toFile()
        var now = 1_700_000_000_000L
        val tiles = MapTiles(dir, maxBytes = png.size * 3L, now = { now }) { png }
        repeat(5) { now += 60_000; tiles.load(it, 0, 14) }
        tiles.trim()
        assertEquals(setOf("2", "3", "4"), dir.walkTopDown().filter { it.isFile }.map { it.parentFile.name }.toSet())
    }

    @Test
    fun evenPicturesAreSmoothAndGapsAreNot() {
        val beat = 8_333_333L
        val even = Smoothness.of(List(600) { beat + it % 3 * 100_000 })!!
        assertEquals(120, even.screen)
        assertTrue(even.toString(), even.perSecond in 115..121 && even.missed == 0.0 && even.grade == Smoothness.Grade.SMOOTH)
        val rough = Smoothness.of(List(600) { if (it % 6 == 0) beat * 3 else beat })!!
        assertEquals(120, rough.screen)
        assertTrue(rough.toString(), rough.missed > 20 && rough.grade == Smoothness.Grade.ROUGH)
        assertNull("too few to tell", Smoothness.of(List(10) { beat }))
    }
}
