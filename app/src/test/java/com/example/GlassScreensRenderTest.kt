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
import com.example.ui.navigation.ModalFeature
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

/** Draws every tab and dialog of the glass style the way Android itself draws it: its shaders and layers differ from those of a computer. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h860dp-xhdpi")
class GlassScreensRenderTest(private val name: String, private val target: DesktopCommandSignal, private val dark: Boolean) {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun drawsOnAndroid() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        rule.mainClock.autoAdvance = false
        val vm = TravelViewModel(ApplicationProvider.getApplicationContext<Application>())
        rule.setContent {
            FamilyTravelExpressiveTheme(ExpressiveThemeId.SAKURA_INDIGO, dark, false, 1f, uiStyle = UiStyle.fromCode("LIQUID")) {
                MainShellScreen(vm, PlannerWidthClass.COMPACT, desktopSignal = target)
            }
        }
        val view = rule.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        // Drawn while it opens as well, since what stands on the screen is measured there.
        repeat(20) { step ->
            if (step % 5 == 0) PixelCopy.request(rule.activity.window, picture, {}, Handler(Looper.getMainLooper()))
            rule.mainClock.advanceTimeBy(100)
            ShadowLooper.idleMainLooper()
        }
        PixelCopy.request(rule.activity.window, picture, {}, Handler(Looper.getMainLooper()))
        ShadowLooper.idleMainLooper()
        val file = File("build/ui-android/${name}_${if (dark) "dark" else "light"}.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // An empty or one-colored screen is what a shader that Android refuses leaves behind.
        val colors = HashSet<Int>()
        for (y in 0 until picture.height step 7) for (x in 0 until picture.width step 7) colors += picture.getPixel(x, y) or 0x030303
        assertTrue("only ${colors.size} colors", colors.size > 400)
        // Glass takes on some of what is behind it: nearly nothing on the screen is plain white or black.
        var plain = 0
        var all = 0
        for (y in 0 until picture.height step 7) for (x in 0 until picture.width step 7) {
            val c = picture.getPixel(x, y) and 0xFFFFFF
            all++
            if (c == 0xFFFFFF || c == 0) plain++
        }
        assertTrue("${plain * 100 / all}% is plain", plain * 100 / all < 12)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1}")
        fun screens(): List<Array<Any>> = MainTab.entries.map { arrayOf<Any>(it.name, DesktopCommandSignal(nonce = 1, targetTab = it), it.ordinal % 2 == 1) } +
            listOf(
                ModalFeature.ThemeSettings, ModalFeature.RoomManager, ModalFeature.CommandPalette, ModalFeature.FeatureCatalog,
                ModalFeature.InteractiveMap, ModalFeature.MiniGamesHub, ModalFeature.ShioriStudio(), ModalFeature.TripEditor(isEditExisting = false),
                ModalFeature.TaxiDispatch, ModalFeature.CrowdGuardian, ModalFeature.TelemetryAstronomy, ModalFeature.BluetoothAndShare
            ).mapIndexed { i, it -> arrayOf<Any>(it::class.java.simpleName, DesktopCommandSignal(nonce = 1, targetModal = it), i % 2 == 1) }
    }
}
