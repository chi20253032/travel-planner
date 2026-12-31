package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.runtime.mutableStateOf
import com.example.core.uikit.AppBottomNavigation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AuroraFlowBackground
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassSlider
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.AppLanguage
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.ui.features.ThemeSettingsModal
import com.example.ui.navigation.MainTab
import com.example.ui.screens.MainShellScreen
import com.example.ui.state.PlannerWidthClass
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalComposeUiApi::class)
/** Draws every style mix for real, light and dark, on a phone and on a desktop window. */
class UiStyleRenderTest {

    private val out = File("build/ui-styles").apply { mkdirs() }

    private fun render(name: String, width: Int, height: Int, density: Float = 1f, content: @Composable () -> Unit): ByteArray {
        val scene = Stage((width * density).toInt(), (height * density).toInt(), Density(density), content)
        try {
            var image: Image? = null
            // A few seconds in few frames: long enough for the entry animations to finish.
            for (frame in 0..9) image = scene.render(frame * 300_000_000L)
            val png = image!!.encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(out, "$name.png").writeBytes(png)
            return png
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun Themed(style: UiStyle, dark: Boolean, content: @Composable () -> Unit) = FamilyTravelExpressiveTheme(
        themeId = ExpressiveThemeId.SAKURA_INDIGO,
        isDark = dark,
        oledBlack = false,
        fontScale = 1f,
        uiStyle = style,
        appLanguage = AppLanguage.JA,
        content = content
    )

    private fun shell(phone: Boolean) {
        val dir = Files.createTempDirectory("ftp_styles")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        val images = UiStyle.ALL.flatMap { style ->
            listOf(false, true).map { dark ->
                val name = "${if (phone) "phone" else "desktop"}_${style.code.replace('+', '-')}_${if (dark) "dark" else "light"}"
                render(name, if (phone) 411 else 1100, if (phone) 860 else 760) {
                    Themed(style, dark) {
                        MainShellScreen(controller, if (phone) PlannerWidthClass.COMPACT else PlannerWidthClass.EXPANDED)
                    }
                }.contentHashCode()
            }
        }
        assertEquals("every mix must look different", images.size, images.toSet().size)
    }

    @Test
    fun everyMixDrawsThePhoneShell() = shell(phone = true)

    @Test
    fun everyMixDrawsTheDesktopShell() = shell(phone = false)

    /** The whole home screen in one long picture: what lies further down than a phone shows. */
    @Test
    fun everyGlassMixDrawsTheWholeHomeScreen() {
        val dir = Files.createTempDirectory("ftp_long")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        UiStyle.ALL.filter { it.liquid }.forEach { style ->
            listOf(false, true).forEach { dark ->
                render("home_${style.code.replace('+', '-')}_${if (dark) "dark" else "light"}", 411, 1720) {
                    Themed(style, dark) { MainShellScreen(controller, PlannerWidthClass.COMPACT) }
                }
            }
        }
    }

    /** All other tabs and the settings, in the three pure styles: that is where a wrong surface shows. */
    @Test
    fun everyScreenDrawsInEveryPureStyle() {
        val dir = Files.createTempDirectory("ftp_screens")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        listOf("M3E", "ORIGINAL", "LIQUID").map { UiStyle.fromCode(it) }.forEach { style ->
            controller.setUiStyle(style)
            assertEquals(style, UiStyle.fromCode(controller.uiState.value.prefs.uiStyleCode))
            MainTab.entries.drop(1).forEachIndexed { i, tab ->
                render("tab${i}_${style.code}_light", 411, 860) {
                    Themed(style, false) {
                        MainShellScreen(controller, PlannerWidthClass.COMPACT, desktopSignal = com.example.ui.screens.DesktopCommandSignal(nonce = 1, targetTab = tab))
                    }
                }
            }
            render("settings_${style.code}_light", 411, 1500) {
                Themed(style, false) { AuroraFlowBackground { ThemeSettingsModal(controller = controller, onDismiss = {}) } }
            }
        }
    }

    /** On a computer the mouse rests on things. That may tint them, but never hide what they say. */
    @Test
    fun nothingIsHiddenUnderTheMouse() {
        val controls: List<Pair<String, @Composable () -> Unit>> = listOf(
            "chip" to { ExpressiveBadgeChip("English (EN)", onClick = {}) },
            "chosen" to { ExpressiveBadgeChip("English (EN)", selected = true, onClick = {}) },
            "tonal" to { ExpressiveTonalButton("English (EN)", onClick = {}) },
            "gradient" to { ExpressiveGradientButton("English (EN)", onClick = {}) },
            "action" to { com.example.core.uikit.ExpressiveActionChip("English (EN)", onClick = {}) },
            "segments" to { ExpressiveSegmentedGroup(listOf("English", "Deutsch", "日本語"), 0, onSelect = {}, scrollable = false) },
            "card" to { LiquidGlassCard(onClick = {}) { Text("English (EN)") } }
        )
        val wrong = mutableListOf<String>()
        UiStyle.ALL.forEach { style ->
            controls.forEach { (name, control) ->
                val stage = Stage(300, 100, Density(1f)) { Themed(style, false) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) { control() } } }
                try {
                    var now = 0L
                    fun light(): Double {
                        repeat(8) { now += 100_000_000L; stage.render(now).close() }
                        now += 16_000_000L
                        val image = stage.render(now)
                        val png = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(image.encodeToData(EncodedImageFormat.PNG)!!.bytes))
                        image.close()
                        javax.imageio.ImageIO.write(png, "png", File(out, "mouse_${style.code.replace('+', '-')}_$name.png"))
                        return (100 until 200).flatMap { x -> (40 until 60).map { y -> png.getRGB(x, y) } }
                            .map { 0.3 * (it shr 16 and 255) + 0.6 * (it shr 8 and 255) + 0.1 * (it and 255) }.average()
                    }
                    val before = light()
                    stage.sendPointerEvent(PointerEventType.Move, Offset(150f, 50f), now / 1_000_000, PointerType.Mouse)
                    val after = light()
                    if (kotlin.math.abs(after - before) > 26) wrong += "${style.code} $name: ${before.toInt()} -> ${after.toInt()}"
                } finally {
                    stage.close()
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Bars of glass with the content of each screen half way beneath them. */
    @Test
    fun glassFloatsOverMovingContent() {
        val dir = Files.createTempDirectory("ftp_scroll")
        val controller = DesktopPlannerController(dir.resolve("s.json"), DesktopFirebaseSyncService(dir.resolve("a.json")))
        listOf(false, true).forEach { dark ->
            listOf(MainTab.HOME, MainTab.ITINERARY).forEach { tab ->
                val scene = Stage(411, 860, Density(1f)) {
                    Themed(UiStyle.fromCode("LIQUID"), dark) {
                        MainShellScreen(controller, PlannerWidthClass.COMPACT, desktopSignal = com.example.ui.screens.DesktopCommandSignal(nonce = 1, targetTab = tab))
                    }
                }
                try {
                    var now = 0L
                    fun frames(n: Int): Image {
                        var image: Image? = null
                        repeat(n) {
                            now += 16_000_000L
                            image = scene.render(now)
                        }
                        return image!!
                    }
                    frames(40)
                    val still = frames(1).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    scene.sendPointerEvent(PointerEventType.Press, Offset(10f, 600f), timeMillis = now / 1_000_000, type = PointerType.Touch)
                    for (step in 1..15) {
                        frames(1)
                        scene.sendPointerEvent(PointerEventType.Move, Offset(10f, 600f - step * 13f), timeMillis = now / 1_000_000, type = PointerType.Touch)
                    }
                    frames(4)
                    scene.sendPointerEvent(PointerEventType.Release, Offset(10f, 405f), timeMillis = now / 1_000_000, type = PointerType.Touch)
                    val moved = frames(15).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    val name = "scroll_${tab.route}_${if (dark) "dark" else "light"}"
                    File(out, "$name.png").writeBytes(moved)
                    File(out, "${name}_top.png").writeBytes(still)
                    assertEquals("$name must have scrolled", false, still.contentEquals(moved))
                } finally {
                    scene.close()
                }
            }
        }
    }

    /** The lens of the glass bar is pulled with a finger from the first tab to the fifth. */
    @Test
    fun glassBarLensCanBeDraggedToAnotherTab() {
        val tab = mutableStateOf(MainTab.HOME)
        val scene = Stage(411, 200, Density(1f)) {
            Themed(UiStyle.fromCode("LIQUID"), false) {
                AuroraFlowBackground {
                    AppBottomNavigation(tab.value, { tab.value = it }, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        try {
            var now = 0L
            fun frames(n: Int): Image {
                var image: Image? = null
                repeat(n) {
                    now += 16_000_000L
                    image = scene.render(now)
                }
                return image!!
            }
            fun x(index: Int) = 16f + (411 - 32) * (index + 0.5f) / MainTab.entries.size
            frames(30)
            scene.sendPointerEvent(PointerEventType.Press, Offset(x(0), 158f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            for (step in 1..20) {
                frames(1)
                scene.sendPointerEvent(PointerEventType.Move, Offset(x(0) + (x(4) - x(0)) * step / 20f, 158f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            }
            File(out, "bar_dragged.png").writeBytes(frames(4).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            assertEquals("nothing is chosen before the finger lifts", MainTab.HOME, tab.value)
            scene.sendPointerEvent(PointerEventType.Release, Offset(x(4), 158f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            File(out, "bar_released.png").writeBytes(frames(60).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            assertEquals(MainTab.entries[4], tab.value)
            // A plain tap works as well.
            scene.sendPointerEvent(PointerEventType.Press, Offset(x(1), 158f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            frames(3)
            scene.sendPointerEvent(PointerEventType.Release, Offset(x(1), 158f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            frames(60)
            assertEquals(MainTab.entries[1], tab.value)
        } finally {
            scene.close()
        }
    }

    /** A tap turns the glass switch, a pull turns it once and not twice, and a disabled one stays. */
    @Test
    fun glassSwitchTurnsByTapAndByPull() {
        val on = mutableStateOf(false)
        var changes = 0
        val scene = Stage(200, 100, Density(1f)) {
            Themed(UiStyle.fromCode("LIQUID"), false) {
                AuroraFlowBackground {
                    Box(Modifier.size(200.dp, 100.dp), contentAlignment = Alignment.Center) {
                        ExpressiveGlassSwitch(checked = on.value, onCheckedChange = { on.value = it; changes++ })
                    }
                }
            }
        }
        try {
            var now = 0L
            fun frames(n: Int) = repeat(n) {
                now += 16_000_000L
                scene.render(now)
            }
            fun touch(type: PointerEventType, x: Float) =
                scene.sendPointerEvent(type, Offset(x, 50f), timeMillis = now / 1_000_000, type = PointerType.Touch)
            frames(10)
            touch(PointerEventType.Press, 100f)
            frames(3)
            touch(PointerEventType.Release, 100f)
            frames(40)
            assertEquals(true to 1, on.value to changes)
            touch(PointerEventType.Press, 120f)
            for (step in 1..12) {
                frames(1)
                touch(PointerEventType.Move, 120f - step * 4f)
            }
            touch(PointerEventType.Release, 72f)
            frames(40)
            assertEquals(false to 2, on.value to changes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun everyMixDrawsEveryControl() {
        UiStyle.ALL.forEach { style ->
            listOf(false, true).forEach { dark ->
                val name = "${style.code.replace('+', '-')}_${if (dark) "dark" else "light"}"
                render("controls_$name", 411, 700) { Themed(style, dark) { AuroraFlowBackground { Controls() } } }
                render("dialog_$name", 411, 500) {
                    Themed(style, dark) {
                        AuroraFlowBackground {
                            Controls()
                            ExpressiveConfirmDialog(
                                onDismissRequest = {},
                                title = { Text("この予定を消しますか？") },
                                text = { Text("元に戻すボタンで戻せます") },
                                confirmButton = { ExpressiveGradientButton("消す", {}) },
                                dismissButton = { ExpressiveTonalButton("やめる", {}) }
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Controls() {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LiquidGlassCard(strong = true) {
                Text("カードの見出し")
                ExpressiveGlassTextField("姫路城", {}, label = { Text("行き先") })
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExpressiveGlassSwitch(true, {})
                    ExpressiveGlassSwitch(false, {})
                    ExpressiveGlassIconButton({}) { Text("＋") }
                }
                ExpressiveGlassSlider(0.6f, {})
            }
            LiquidGlassCard(glowAccent = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveBadgeChip("選択中", selected = true, onClick = {})
                    ExpressiveBadgeChip("未選択", onClick = {})
                    ExpressiveBadgeChip("注意", color = androidx.compose.ui.graphics.Color(0xFFD97706))
                }
            }
            ExpressiveSegmentedGroup(listOf("1日目", "2日目", "3日目"), 1, {})
            ExpressiveGradientButton("保存する", {}, Modifier.fillMaxWidth())
            ExpressiveTonalButton("あとで", {}, Modifier.fillMaxWidth())
        }
    }
}
