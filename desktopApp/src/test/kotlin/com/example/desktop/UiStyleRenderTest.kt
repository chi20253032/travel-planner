package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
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

/** Draws every style mix for real, light and dark, on a phone and on a desktop window. */
class UiStyleRenderTest {

    private val out = File("build/ui-styles").apply { mkdirs() }

    private fun render(name: String, width: Int, height: Int, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene(width, height, Density(1f), content = content)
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
