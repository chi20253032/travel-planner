package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.domain.TripGlance
import com.example.widget.TripWidget
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widget is put together by the home screen, not by the app: only what such views may do is allowed in it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TripWidgetTest {
    @Test
    @Config(sdk = [36], qualifiers = "ja-rJP-xhdpi")
    fun theHomeScreenCanDrawIt() {
        draw("widget_light", 300, 184, small = false)
        draw("widget_light_small", 180, 112, small = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "ja-rJP-night-xhdpi")
    fun theHomeScreenCanDrawItInTheDark() {
        draw("widget_dark", 300, 184, small = false)
        draw("widget_dark_small", 180, 112, small = true)
    }

    private fun draw(name: String, wideDp: Int, highDp: Int, small: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val glance = TripGlance.of(emptyList(), emptyList(), 600)
        val home = FrameLayout(context)
        val view = TripWidget.views(context, glance, 450, 1500, AppLanguage.fromCode("ja"), small).apply(context, home)
        home.addView(view)
        val wide = wideDp * 2
        val high = highDp * 2
        home.measure(View.MeasureSpec.makeMeasureSpec(wide, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(high, View.MeasureSpec.EXACTLY))
        home.layout(0, 0, wide, high)
        assertEquals(if (small) "水分 450" else "水分 450 / 1500 ml", home.findViewById<TextView>(R.id.widget_water).text.toString())
        val drink = home.findViewById<View>(R.id.widget_drink)
        assertTrue("the button can be reached", drink.hasOnClickListeners() && drink.contentDescription.isNotEmpty() && drink.width > 0 && drink.height == 96)
        listOf(R.id.widget_drink, R.id.widget_headline, R.id.widget_next, R.id.widget_water_bar).map { home.findViewById<View>(it) }.forEach {
            val seen = Rect()
            it.getLocalVisibleRect(seen)
            assertEquals("nothing is cut off", it.height, seen.height())
        }
        val picture = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888)
        home.draw(Canvas(picture))
        File("build/ui-android/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
