package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import com.example.core.uikit.AppBottomNavigation
import com.example.core.uikit.Bursts
import com.example.core.uikit.ExpressiveConfirmDialog
import com.example.core.uikit.ExpressiveGlassIconButton
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveTonalButton
import com.example.ui.navigation.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.LiquidGlassCard
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Glass that merges, grows into a dialog, breaks into drops, and a bar that draws together, on Android's own shaders. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h420dp-xhdpi")
class GlassPlayRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun glassPlays() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        rule.mainClock.autoAdvance = false
        var small by mutableStateOf(false)
        var tab by mutableStateOf(MainTab.entries[2])
        var open by mutableStateOf(false)
        var there by mutableStateOf(true)
        rule.setContent {
            FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, false, false, 1f, uiStyle = UiStyle.fromCode("LIQUID")) {
                AuroraFlowBackground {
                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                            LiquidGlassCard(Modifier.testTag("card"), onClick = { open = true }) { Text("姫路城へ行く"); Text("10:30 入城口に集合") }
                            if (there) LiquidGlassCard {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGradientButton("保存する", { }, modifier = Modifier.testTag("save"))
                                    ExpressiveTonalButton("やめる", { })
                                    ExpressiveGlassIconButton({ there = false }, Modifier.testTag("delete"), bursts = Bursts.CARD) { Text("消") }
                                }
                            }
                        }
                        AppBottomNavigation(tab, { tab = it }, Modifier.align(Alignment.BottomCenter), small, { small = false })
                    }
                    if (open) ExpressiveConfirmDialog({ open = false }, title = { Text("姫路城へ行く") }, text = { Text("くわしい予定") },
                        confirmButton = { ExpressiveGradientButton("閉じる", { open = false }, modifier = Modifier.testTag("close")) })
                }
            }
        }
        repeat(10) { run(6); shot() }
        val strip = mutableListOf(shot())
        fun film(shots: Int, every: Int) = repeat(shots) { run(every); strip += shot() }
        rule.onNodeWithTag("save").performTouchInput { down(center) }
        film(5, 2)
        rule.onNodeWithTag("save").performTouchInput { up() }
        film(5, 3)
        run(80)
        small = true
        film(6, 3)
        run(60)
        rule.onNodeWithTag("nav_grow").performTouchInput { down(center); up() }
        film(5, 3)
        assertFalse(small)
        run(80)
        rule.onNodeWithTag("card").performTouchInput { down(center); up() }
        film(9, 2)
        assertTrue(open)
        run(80)
        rule.onNodeWithTag("close").performTouchInput { down(center); up() }
        film(9, 2)
        run(80)
        rule.onNodeWithTag("delete").performTouchInput { down(center); up() }
        film(9, 3)
        run(60)
        film(1, 1)
        assertFalse(there)
        assertEquals(MainTab.entries[2], tab)
        val columns = 8
        val one = strip.first()
        val sheet = Bitmap.createBitmap(one.width / 2 * columns, one.height / 2 * ((strip.size + columns - 1) / columns), Bitmap.Config.ARGB_8888)
        strip.forEachIndexed { i, it ->
            Canvas(sheet).drawBitmap(Bitmap.createScaledBitmap(it, one.width / 2, one.height / 2, true), (i % columns * (one.width / 2)).toFloat(), (i / columns * (one.height / 2)).toFloat(), null)
        }
        File("build/ui-android/play.png").apply { parentFile!!.mkdirs() }.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(frames: Int) = repeat(frames) {
        rule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
    }

    private fun shot(): Bitmap {
        val view = rule.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(rule.activity.window, picture, {}, Handler(Looper.getMainLooper()))
        ShadowLooper.idleMainLooper()
        return picture
    }
}
