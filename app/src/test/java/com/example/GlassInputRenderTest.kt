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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveGlassSwitch
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.LiquidClock
import com.example.core.uikit.OverflowWhenDone
import com.example.core.uikit.LiquidGlassCard
import com.example.core.uikit.stream
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle
import com.example.domain.StreamLevel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Writing on water works like writing anywhere else, and what else is water is drawn by Android's own shader compiler. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h500dp-xhdpi")
@OptIn(ExperimentalTestApi::class)
class GlassInputRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var text by mutableStateOf("京都")
    private var secret by mutableStateOf("")
    private var on by mutableStateOf(false)
    private var done by mutableStateOf(false)
    private var time by mutableStateOf("12:59")
    private var level by mutableStateOf(0.2f)

    @Test
    fun writingOnWaterWorksAsUsual() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, false, false, 1f, uiStyle = UiStyle.fromCode("LIQUID")) {
                AuroraFlowBackground {
                    Column(Modifier.fillMaxSize().padding(16.dp).stream(StreamLevel(level, true), true, true, 22.dp, 0.dp, Color.Blue), Arrangement.spacedBy(12.dp)) {
                        ExpressiveGlassTextField(text, { text = it }, Modifier.testTag("field"), singleLine = true, label = { Text("やること") })
                        ExpressiveGlassTextField(secret, { secret = it }, Modifier.testTag("secret"), singleLine = true, visualTransformation = PasswordVisualTransformation())
                        OverflowWhenDone(done, Color.Cyan, 28.dp, Modifier.fillMaxWidth()) { LiquidGlassCard(Modifier.fillMaxWidth().height(120.dp)) { LiquidClock(time) } }
                        ExpressiveGlassSwitch(on, { on = it }, Modifier.testTag("switch"))
                    }
                }
            }
        }
        repeat(10) { run(6); shot() }
        val rest = shot()
        val field = rule.onNodeWithTag("field")
        field.performClick(); run(3)
        field.assertIsFocused()
        field.performTextInputSelection(TextRange(2)); run(2)
        field.performTextInput("の抹茶"); run(4)
        assertEquals("京都の抹茶", text)
        // In the middle, as well.
        field.performTextInputSelection(TextRange(0)); run(2)
        field.performTextInput("夏の"); run(6)
        assertEquals("夏の京都の抹茶", text)
        val written = shot()
        // What the app itself puts there is shown, too.
        text = "姫路"; run(4)
        field.assertTextContains("姫路")
        field.performTextInputSelection(TextRange(2)); run(2)
        field.performTextInput("城"); run(2)
        assertEquals("姫路城", text)
        field.performTextClearance(); run(2)
        assertEquals("", text)
        rule.onNodeWithTag("secret").performClick(); run(2)
        rule.onNodeWithTag("secret").performTextInput("abc"); run(4)
        assertEquals("abc", secret)
        rule.onNodeWithTag("switch").performClick(); run(6)
        assertTrue(on)
        done = true; time = "13:00"; level = 0.8f; Thread.sleep(800); run(2)
        val strip = mutableListOf(rest, written)
        repeat(5) { run(16); strip += shot() }
        run(120); val after = shot(); strip += after
        val pictures = Bitmap.createBitmap(rest.width * strip.size, rest.height, Bitmap.Config.ARGB_8888)
        Canvas(pictures).let { c -> strip.forEachIndexed { i, b -> c.drawBitmap(b, (i * rest.width).toFloat(), 0f, null) } }
        File("build/ui-android/input.png").apply { parentFile!!.mkdirs() }.outputStream().use { pictures.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("the water must have been seen", unlike(strip[4], after) > 0.02f)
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
