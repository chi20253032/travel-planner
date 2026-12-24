package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MIN_TEXT_CONTRAST
import com.example.core.designsystem.contrastRatio
import com.example.core.designsystem.inkOn
import com.example.core.designsystem.m3Corner
import com.example.core.designsystem.readableGradient
import com.example.core.designsystem.readableOn
import com.example.data.prefs.UiStyle
import com.example.data.prefs.UiStyleLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiStyleTest {

    @Test
    fun allSevenMixesSurviveBeingSaved() {
        assertEquals(7, UiStyle.ALL.toSet().size)
        UiStyle.ALL.forEach { assertEquals(it, UiStyle.fromCode(it.code)) }
        listOf(null, "", "???").forEach { assertEquals(UiStyle.DEFAULT, UiStyle.fromCode(it)) }
    }

    @Test
    fun theLastStyleCannotBeTurnedOff() {
        UiStyleLayer.entries.forEach { layer ->
            val only = UiStyle.fromCode(layer.name)
            assertEquals(only, only.toggled(layer))
        }
        assertEquals(UiStyle(true, true, true), UiStyle.DEFAULT.toggled(UiStyleLayer.LIQUID))
    }

    @Test
    fun textIsReadableOnEveryColor() {
        val steps = listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)
        val colors = steps.flatMap { r -> steps.flatMap { g -> steps.map { b -> Color(r, g, b) } } }
        colors.forEach { c ->
            assertTrue("ink on $c", contrastRatio(inkOn(c), c) >= MIN_TEXT_CONTRAST)
            assertTrue("text on $c", contrastRatio(readableOn(c, c), c) >= MIN_TEXT_CONTRAST)
        }
        colors.windowed(3, 7).forEach { palette ->
            val (gradient, ink) = readableGradient(palette)
            gradient.forEach { assertTrue("$ink on $it", contrastRatio(ink, it) >= MIN_TEXT_CONTRAST) }
        }
    }

    @Test
    fun cornersFollowTheMaterialScale() {
        assertEquals(listOf(4.dp, 12.dp, 16.dp, 20.dp, 28.dp, 32.dp), listOf(5.dp, 13.dp, 16.dp, 22.dp, 26.dp, 30.dp).map { m3Corner(it) })
    }
}
