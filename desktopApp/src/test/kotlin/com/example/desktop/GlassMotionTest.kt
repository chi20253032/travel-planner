package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.prefs.ExpressiveThemeId
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveCircularWavyProgress
import com.example.core.uikit.ExpressiveConfirmDialog
import com.example.core.uikit.ExpressiveDirectionalTabContent
import com.example.core.uikit.ExpressiveGlassDropdownItem
import com.example.core.uikit.ExpressiveGlassDropdownMenu
import com.example.core.uikit.ExpressiveGlassSnackbarHost
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.core.uikit.LocalOverlayHost
import com.example.core.uikit.OverlayHostState
import com.example.data.prefs.UiStyle
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Liquid Glass on its own moves like glass. Each test also leaves its frames as one picture. */
class GlassMotionTest {
    private val out = File("build/ui-styles").apply { mkdirs() }

    private class Film(val scene: ImageComposeScene, val width: Int, val height: Int) {
        var now = 0L
        val shots = mutableListOf<Image>()

        fun run(frames: Int, every: Int = 0) = repeat(frames) {
            now += 16_000_000L
            val image = scene.render(now)
            if (every > 0 && it % every == 0) shots += image
        }

        fun touch(type: PointerEventType, x: Float, y: Float) =
            scene.sendPointerEvent(type, Offset(x, y), timeMillis = now / 1_000_000, type = PointerType.Touch)

        fun tap(x: Float, y: Float) {
            touch(PointerEventType.Press, x, y)
            run(2)
            touch(PointerEventType.Release, x, y)
        }
    }

    private fun film(name: String, width: Int, height: Int, content: @Composable () -> Unit, play: Film.() -> Unit) {
        val scene = ImageComposeScene(width, height, Density(1f)) {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO, isDark = false, oledBlack = false, fontScale = 1f,
                uiStyle = UiStyle.fromCode("LIQUID"), appLanguage = AppLanguage.JA
            ) { AuroraFlowBackground { content() } }
        }
        try {
            val film = Film(scene, width, height)
            film.play()
            if (film.shots.isNotEmpty()) {
                val columns = minOf(film.shots.size, 6)
                val rows = (film.shots.size + columns - 1) / columns
                val sheet = Surface.makeRasterN32Premul(columns * width, rows * height)
                film.shots.forEachIndexed { i, shot -> sheet.canvas.drawImage(shot, (i % columns * width).toFloat(), (i / columns * height).toFloat()) }
                File(out, "motion_$name.png").writeBytes(sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        } finally {
            scene.close()
        }
    }

    /** The dialog opens from the button and runs back to it, though what it was about is gone at once. */
    @Test
    fun dialogGrowsOutOfTheButtonAndRunsBackWithoutItsData() {
        val item = mutableStateOf<String?>(null)
        var host: OverlayHostState? = null
        var composedAfterClosing = 0
        film("dialog", 330, 420, {
            host = LocalOverlayHost.current
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard { Text("カードの見出し") }
                ExpressiveTonalButton("この予定を消す", { item.value = "姫路城" })
            }
            item.value?.let { name -> ExpressiveConfirmDialog(
                onDismissRequest = { item.value = null },
                title = { Text("消しますか？") },
                text = {
                    if (item.value == null) composedAfterClosing++
                    Text(name)
                },
                confirmButton = { ExpressiveGradientButton("消す", { item.value = null }) },
                dismissButton = { ExpressiveTonalButton("やめる", { item.value = null }) }
            ) }
        }) {
            run(60)
            tap(70f, 100f)
            run(48, every = 4)
            assertEquals("姫路城", item.value)
            item.value = null
            run(24, every = 2)
            // Open it again while the glass is still on its way back.
            item.value = "淀川"
            run(60)
            assertTrue(host!!.dismissTop())
            assertEquals(null, item.value)
            run(3)
            assertFalse("closing glass cannot be closed twice", host!!.dismissTop())
            run(90)
            // Once in the very frame it closes in, for each of the two closings, and never again.
            assertTrue("composed $composedAfterClosing times without its data", composedAfterClosing <= 2)
            assertFalse(host!!.dismissTop())
        }
    }

    @Test
    fun menuGrowsOutOfItsButton() {
        val open = mutableStateOf(false)
        var chosen = ""
        film("menu", 330, 300, {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Box {
                    ExpressiveTonalButton("メニュー", { open.value = true })
                    ExpressiveGlassDropdownMenu(open.value, { open.value = false }) {
                        listOf("編集", "複製", "共有").forEach { name ->
                            ExpressiveGlassDropdownItem({ Text(name) }, { chosen = name; open.value = false })
                        }
                    }
                }
            }
        }) {
            run(60)
            tap(60f, 40f)
            run(36, every = 3)
            run(40)
            tap(80f, 150f)
            run(18, every = 3)
            run(60)
            assertTrue("a menu item was hit", chosen.isNotEmpty())
            assertFalse(open.value)
        }
    }

    /** The lens glides on a tap, follows a pull, and lets a refused choice go back. */
    @Test
    fun segmentLensGlidesAndCanBePulled() {
        val index = mutableIntStateOf(0)
        var refuse = false
        film("segments", 330, 90, {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                // Equal cells: Japanese text comes from the system's own font, whose width differs from one to the next.
                ExpressiveSegmentedGroup(listOf("タイムライン", "席", "身長"), index.intValue, { if (!refuse) index.intValue = it }, scrollable = false)
            }
        }) {
            run(60, every = 59)
            tap(165f, 45f)
            assertEquals(1, index.intValue)
            run(36, every = 3)
            run(40)
            touch(PointerEventType.Press, 165f, 45f)
            for (step in 1..16) {
                run(1, every = if (step % 2 == 0) 1 else 0)
                touch(PointerEventType.Move, 165f - step * 8f, 45f)
            }
            assertEquals("nothing is chosen before the finger lifts", 1, index.intValue)
            touch(PointerEventType.Release, 37f, 45f)
            run(12, every = 3)
            assertEquals(0, index.intValue)
            run(60)
            refuse = true
            tap(165f, 45f)
            run(60, every = 59)
            assertEquals(0, index.intValue)
        }
    }

    /** What is chosen far to the right is scrolled into view. */
    @Test
    fun chosenSegmentIsKeptInView() {
        val index = mutableIntStateOf(0)
        film("segments_long", 330, 90, {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                ExpressiveSegmentedGroup(List(8) { "とても長い項目$it" }, index.intValue, { index.intValue = it })
            }
        }) {
            run(60, every = 59)
            index.intValue = 6
            run(30, every = 5)
            run(60, every = 59)
            index.intValue = 0
            run(120, every = 119)
        }
    }

    @Test
    fun screensChangeFocusInsteadOfSliding() {
        val tab = mutableIntStateOf(0)
        film("tabs", 330, 260, {
            ExpressiveDirectionalTabContent(tab.intValue, { it }) { t ->
                Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    repeat(3) { LiquidGlassCard { Text("画面${t + 1} カード$it") } }
                }
            }
        }) {
            run(60, every = 59)
            tab.intValue = 1
            run(33, every = 3)
            tab.intValue = 0
            run(6)
            tab.intValue = 1
            run(90)
        }
    }

    @Test
    fun feedbackIsGlass() {
        val state = SnackbarHostState()
        val fill = mutableStateOf(0.2f)
        film("feedback", 330, 330, {
            LaunchedEffect(Unit) { state.showSnackbar("保存しました", "元に戻す") }
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                LiquidGlassCard {
                    ExpressiveLoadingPulse("読み込み中")
                    ExpressiveWaveProgressBar(fill.value)
                    ExpressiveCircularWavyProgress(fill.value)
                }
                ExpressiveBadgeChip("押す", onClick = {})
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { ExpressiveGlassSnackbarHost(state) }
        }) {
            run(20, every = 4)
            fill.value = 0.7f
            touch(PointerEventType.Press, 40f, 230f)
            run(28, every = 4)
            touch(PointerEventType.Release, 40f, 230f)
            state.currentSnackbarData!!.dismiss()
            run(24, every = 4)
            run(60)
            assertEquals(null, state.currentSnackbarData)
        }
    }
}
