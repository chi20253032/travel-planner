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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveSegmentedGroup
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

/** Touched glass moves on Android as well, whose shaders are compiled by the system itself. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h300dp-xhdpi")
class GlassTouchRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun touchedGlassMovesAndComesToRest() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, false, false, 1f, uiStyle = UiStyle.fromCode("LIQUID")) {
                AuroraFlowBackground {
                    var on by remember { mutableStateOf(false) }
                    var place by remember { mutableStateOf(0) }
                    Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                        ExpressiveBadgeChip("家族で行きたい場所を選ぶ", selected = on, onClick = { on = !on }, modifier = Modifier.testTag("chip"))
                        LiquidGlassCard(Modifier.testTag("card"), onClick = { place = 2 - place }) { repeat(3) { Text("姫路城と淀川の花火を見に行く $it") } }
                        ExpressiveSegmentedGroup(listOf("予定", "席", "宿"), place, { place = it }, scrollable = false)
                    }
                }
            }
        }
        repeat(10) { run(6); shot() }
        val rest = shot()
        val strip = mutableListOf<Bitmap>()
        rule.onNodeWithTag("card").performTouchInput { down(Offset(width * 0.4f, height * 0.5f)) }
        repeat(4) { run(1); strip += shot() }
        val held = strip.last()
        rule.onNodeWithTag("card").performTouchInput { up() }
        rule.onNodeWithTag("chip").performTouchInput { down(Offset(width * 0.2f, height * 0.5f)); up() }
        repeat(10) { run(1); strip += shot() }
        rule.onNodeWithTag("card").performTouchInput { down(Offset(width * 0.4f, height * 0.5f)); up() }
        rule.onNodeWithTag("chip").performTouchInput { down(Offset(width * 0.2f, height * 0.5f)); up() }
        run(200)
        val after = shot().also { strip += it }

        val sheet = Bitmap.createBitmap(rest.width * 3, rest.height * 5, Bitmap.Config.ARGB_8888)
        strip.forEachIndexed { i, it -> Canvas(sheet).drawBitmap(it, (i % 3 * rest.width).toFloat(), (i / 3 * rest.height).toFloat(), null) }
        File("build/ui-android/touch.png").apply { parentFile!!.mkdirs() }.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("no frame loses its words: ${unlike(rest, strip.first())}", unlike(rest, strip.first()) < 0.01f)
        assertTrue("held glass moves", unlike(rest, held) > 0.02f)
        assertTrue("and comes to rest: ${unlike(rest, after)}", unlike(rest, after) < 0.005f)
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

    /** How much of the two pictures differs clearly. */
    private fun unlike(a: Bitmap, b: Bitmap): Float {
        var different = 0
        var all = 0
        for (y in 0 until a.height step 3) for (x in 0 until a.width step 3) {
            val p = a.getPixel(x, y)
            val q = b.getPixel(x, y)
            all++
            if ((0..16 step 8).any { kotlin.math.abs((p shr it and 255) - (q shr it and 255)) > 12 }) different++
        }
        return different.toFloat() / all
    }
}
