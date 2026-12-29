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

    @Test
    @Config(sdk = [36], qualifiers = "ja-rJP-xhdpi")
    fun theSmallOnesFitTheirCells() {
        val ja = AppLanguage.fromCode("ja")
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val trip = com.example.data.models.TravelPlan(
            id = 1, title = "沖縄の海とお城", destinations = "那覇", year = "2027", days = "3", transport = "", accommodation = "",
            reservationStatus = "予約済み", memo = "", startDateString = "2027-05-01"
        )
        val soon = TripGlance.of(listOf(trip), emptyList(), 600) { 123L }
        assertEquals("123日", soon.short)
        show("widget_one_cell", com.example.widget.SmallTripWidget.views(context, soon, ja), 57, 66)
        val things = listOf("帽子", "水着と着替え", "日焼け止め", "充電器").mapIndexed { i, n -> com.example.data.models.ChecklistItem(i + 1, 1, n, i == 0) }
        val eta = TripGlance("", "", "", null, 1, "14:00", "首里城", "つぎ")
        show("widget_one_cell_next", com.example.widget.SmallTripWidget.views(context, eta, ja), 57, 66)
        val packing = show("widget_packing", com.example.widget.PackingWidget.views(context, things, ja), 146, 146)
        assertEquals("あと3件", packing.findViewById<TextView>(R.id.widget_headline).text.toString())
        show("widget_packing_done", com.example.widget.PackingWidget.views(context, things.map { it.copy(isChecked = true) }, ja), 146, 146)
    }

    private fun show(name: String, views: android.widget.RemoteViews, wideDp: Int, highDp: Int): View {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val home = FrameLayout(context)
        home.addView(views.apply(context, home))
        val (wide, high) = wideDp * 2 to highDp * 2
        home.measure(View.MeasureSpec.makeMeasureSpec(wide, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(high, View.MeasureSpec.EXACTLY))
        home.layout(0, 0, wide, high)
        listOf(R.id.widget_headline, R.id.widget_next).map { home.findViewById<View>(it) }.forEach {
            val seen = Rect()
            it.getLocalVisibleRect(seen)
            assertEquals("nothing is cut off in $name", it.height, seen.height())
            assertTrue("all lines fit in $name", (it as TextView).layout.height <= it.height)
        }
        val picture = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888)
        home.draw(Canvas(picture))
        File("build/ui-android/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return home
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
