package com.example

import android.app.Application
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.prefs.ExpressiveThemeId
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.data.prefs.UiStyle
import com.example.ui.screens.DesktopCommandSignal
import com.example.ui.screens.MainShellScreen
import com.example.ui.navigation.MainTab
import com.example.ui.state.PlannerWidthClass
import com.example.ui.viewmodel.TravelViewModel
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Draws every tab of the glass style the way Android itself draws it: its shaders and layers differ from those of a computer. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h860dp-xhdpi")
class GlassScreensRenderTest(private val tab: MainTab, private val dark: Boolean) {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun drawsOnAndroid() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        rule.mainClock.autoAdvance = false
        val vm = TravelViewModel(ApplicationProvider.getApplicationContext<Application>())
        rule.setContent {
            FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, dark, false, 1f, uiStyle = UiStyle.fromCode("LIQUID")) {
                MainShellScreen(vm, PlannerWidthClass.COMPACT, desktopSignal = DesktopCommandSignal(nonce = 1, targetTab = tab))
            }
        }
        repeat(20) {
            rule.mainClock.advanceTimeBy(100)
            ShadowLooper.idleMainLooper()
        }
        val view = rule.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(rule.activity.window, picture, {}, Handler(Looper.getMainLooper()))
        ShadowLooper.idleMainLooper()
        val file = File("build/ui-android/${tab.name}_${if (dark) "dark" else "light"}.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // An empty or one-colored screen is what a shader that Android refuses leaves behind.
        val colors = HashSet<Int>()
        for (y in 0 until picture.height step 7) for (x in 0 until picture.width step 7) colors += picture.getPixel(x, y) or 0x030303
        assertTrue("only ${colors.size} colors", colors.size > 400)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1}")
        fun screens(): List<Array<Any>> = MainTab.entries.map { arrayOf<Any>(it, it.ordinal % 2 == 1) }
    }
}
