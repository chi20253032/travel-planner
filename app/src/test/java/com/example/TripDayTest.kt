package com.example

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.data.db.AppDatabase
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripDay
import com.example.domain.TripIcs
import com.example.domain.TripReminders
import com.example.domain.TripSnapshotBundle
import com.example.domain.TripThreeWayMerge
import com.example.receiver.TripReminderReceiver
import com.example.service.LiveUpdatesManager
import com.example.service.LocationService
import com.example.ui.features.TripDayCard
import com.example.ui.viewmodel.TravelViewModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h1500dp-xhdpi")
class TripDayTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val plan = TravelPlan(
        id = 1, title = "旅", destinations = "箱根", year = "2027", days = "2泊3日", transport = "", accommodation = "",
        reservationStatus = "予約済み", memo = "", startDateString = "2027-05-01", syncId = "trip"
    )

    private fun stop(id: Int, day: Int, time: String, activity: String, done: Boolean = false) =
        TimelineItem(id = id, travelId = 1, day = day, time = time, activity = activity, sortOrder = id, isDone = done)

    private val timeline = listOf(
        stop(1, 1, "10:00", "神社", done = true), stop(2, 1, "15:00", "水族館"), stop(3, 1, "25:00", "夜の花火"),
        stop(4, 2, "09:00", "朝市"), stop(5, 2, "13:00", "昼食"), stop(6, 3, "11:00", "お土産")
    )

    private fun on(day: Int, minutes: Int, items: List<TimelineItem> = timeline) =
        TripDay.status(plan, items, minutes) { (1 - day).toLong() }

    @Test
    fun theNoticeThatStaysNamesWhatComesNextAndIsFoundAgain() {
        fun next(day: Int, minutes: Int) = TripDay.upcoming(plan, timeline, minutes) { (1 - day).toLong() }?.id
        assertEquals("before the trip", 1, TripDay.upcoming(plan, timeline, 600) { 5L }?.id)
        assertEquals(2, next(1, 11 * 60))
        assertEquals(5, next(2, 10 * 60))
        assertNull("all is over", next(3, 12 * 60))

        val context = ApplicationProvider.getApplicationContext<Application>()
        org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertNull(LiveUpdatesManager.shownTripId(context))
        val today = plan.copy(startDateString = LocalDate.now().minusDays(1).toString())
        val published = LiveUpdatesManager.publishTrip(context, today, listOf(stop(1, 1, "22:30", "夜行バス"), stop(2, 3, "09:00", "朝市")), emptyList(), com.example.core.i18n.AppLanguage.JA)
        assertTrue(com.example.core.foundation.AppDiagnosticsLog.entries.value.toString().take(1500), published)
        assertEquals(1, LiveUpdatesManager.shownTripId(context))
        val shown = context.getSystemService(android.app.NotificationManager::class.java).activeNotifications.single().notification
        val text = shown.extras.keySet().map { shown.extras.get(it).toString() }
        assertTrue(text.toString(), text.any { "朝市" in it } && text.none { "夜行バス" in it })
        LiveUpdatesManager.cancelTripLiveUpdate(context)
        assertNull(LiveUpdatesManager.shownTripId(context))
    }

    /** Photos of 5 to 15 MB, as every camera makes them, were turned away: no receipt could be read from them. */
    @Test
    fun aPhotoStraightFromTheCameraIsReadInItsTrueShape() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val file = java.io.File(context.cacheDir, "receipt.png")
        file.outputStream().use { android.graphics.Bitmap.createBitmap(3900, 1300, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val read = com.example.service.PictureToRead.jpeg(context, android.net.Uri.fromFile(file))!!
        assertEquals("a JPEG", 0xFF.toByte() to 0xD8.toByte(), read[0] to read[1])
        val size = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { android.graphics.BitmapFactory.decodeByteArray(read, 0, read.size, it) }
        assertEquals(2600 to 866, size.outWidth to size.outHeight)
        file.writeText("no picture")
        assertNull(com.example.service.PictureToRead.jpeg(context, android.net.Uri.fromFile(file)))
    }

    @Test
    fun theBathTimerRingsWithThePhoneLocked() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val alarms = org.robolectric.Shadows.shadowOf(context.getSystemService(android.app.AlarmManager::class.java))
        val at = System.currentTimeMillis() + 900_000L
        com.example.receiver.BathTimerReceiver.schedule(context, at, "お風呂タイマー", "上がって水を飲みましょう", com.example.core.i18n.AppLanguage.JA)
        val alarm = alarms.scheduledAlarms.single { it.triggerAtMs == at }
        val words = org.robolectric.Shadows.shadowOf(alarm.operation).savedIntent
        com.example.receiver.BathTimerReceiver().onReceive(context, words)
        val notices = org.robolectric.Shadows.shadowOf(context.getSystemService(android.app.NotificationManager::class.java)).allNotifications
        assertTrue(notices.any { it.extras.getCharSequence("android.title").toString() == "お風呂タイマー" })
        com.example.receiver.BathTimerReceiver.cancel(context)
        assertTrue(alarms.scheduledAlarms.none { it.triggerAtMs == at })
    }

    /** The speed, the arrow to the meeting place and the dot on the map stood still from the moment the app was opened. */
    @Test
    fun whereThePhoneIsMovesAlongAndYesterdayIsNotHere() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = context.getSystemService(android.location.LocationManager::class.java)
        val phone = org.robolectric.Shadows.shadowOf(manager)
        val gps = android.location.LocationManager.GPS_PROVIDER
        org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        phone.setProviderEnabled(gps, true)
        phone.setProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER, false)
        fun fix(latitude: Double, speed: Float, ageMs: Long = 0) = android.location.Location(gps).also {
            it.latitude = latitude; it.longitude = 139.63; it.speed = speed; it.accuracy = 5f
            it.time = System.currentTimeMillis() - ageMs
            it.elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        }
        phone.setLastKnownLocation(gps, fix(34.70, 0f, ageMs = 20 * 60 * 60_000L))
        val old = async(Dispatchers.Default) { LocationService.getCurrentLocation(context) }
        assertFalse("yesterday in Osaka is not here", old.await().isLiveGps)

        val seen = java.util.concurrent.CopyOnWriteArrayList<com.example.service.UserLocationData>()
        val job = launch(Dispatchers.Default) { LocationService.follow(context, com.example.core.i18n.AppLanguage.JA).collect { seen += it } }
        fun until(what: String, latitude: Double, speed: Float) {
            val end = System.currentTimeMillis() + 15_000
            while (seen.none { it.latitude == latitude } && System.currentTimeMillis() < end) {
                phone.simulateLocation(fix(latitude, speed))
                ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS)
                Thread.sleep(50)
            }
            assertTrue("$what: $seen", seen.any { it.latitude == latitude && it.speedMetersPerSec == speed && it.isLiveGps })
        }
        until("at the station", 35.4657, 0f)
        until("on the motorway", 35.4707, 25f)
        job.cancel()
    }

    @Test
    fun theSecondDayShowsItsOwnPlan() {
        assertEquals("the fireworks of the evening before are still on", 3, on(2, 2 * 60)!!.current?.id)
        val morning = on(2, 8 * 60)!!
        assertEquals(listOf(4, 5), morning.todayItems.map { it.id })
        assertNull(morning.current)
        assertEquals(4 to 60, morning.next?.id to morning.minutesToNext)
        assertEquals("only places of a day with ticks were missed", listOf(2, 3), morning.leftovers.map { it.id })
        assertFalse(morning.isCheckoutDay)

        assertEquals(4, on(2, 10 * 60)!!.current?.id)
        assertEquals("tomorrow's first stop comes next", 6, on(2, 14 * 60)!!.next?.id)
        assertEquals(emptyList<Int>(), on(2, 0, timeline.map { it.copy(isDone = false) })!!.leftovers.map { it.id })
        assertTrue(on(3, 8 * 60)!!.isCheckoutDay)
        assertNull("before", on(0, 0))
        assertNull("after", on(4, 0))
        assertNull(on(3, 12 * 60)!!.next)
        assertEquals("a longer itinerary than the label", 4, on(4, 0, timeline + stop(7, 4, "", "延泊"))!!.day)
    }

    @Test
    fun moneyIsSharedOutOverTheDaysLeft() {
        val budget = TravelBudget(travelId = 1, transportCost = 90_000, foodCost = 20_000, souvenirCost = 10_000)
        fun spent(amount: Long, date: String, category: String = "飲食") =
            ExpenseRecord(travelId = 1, title = "x", amount = amount, category = category, date = date)
        val day = on(2, 0)!!
        val money = TripDay.dailyBudget(
            budget, listOf(spent(10_000, "d1"), spent(4_000, "d2"), spent(50_000, "d2", "交通")), day, "d2"
        )!!
        assertEquals(16_000L, money.leftTotal)
        assertEquals("(30000 - 10000) / 2 days", 10_000L, money.perDay)
        assertEquals(4_000L, money.spentToday)
        assertNull(TripDay.dailyBudget(TravelBudget(travelId = 1), emptyList(), day))
    }

    @Test
    fun stopsCanBeMovedAndDelayedPastMidnight() {
        val moved = TripDay.moveToDay(timeline, setOf(2, 3), 2)
        assertEquals(listOf(4, 5, 2, 3), TripAnalyticsEngine.sortTimelineForDisplay(moved.filter { it.day == 2 }).map { it.id })
        assertTrue(moved.filter { it.id in setOf(2, 3) }.all { it.time.isEmpty() && !it.isDone })

        val late = listOf(stop(1, 1, "22:00", "済み", done = true), stop(2, 1, "23:50", "最終電車"))
        val (shifted, count) = TripAnalyticsEngine.shiftTimelineItems(late, 1, 21 * 60, 15)
        assertEquals(1, count)
        assertEquals(listOf("22:00", "24:05"), shifted.map { it.time })
    }

    @Test
    fun remindersCoverMorningStopsAndTheNextDay() {
        val items = listOf(stop(1, 1, "10:00", "神社"), stop(2, 2, "07:30", "朝市"), stop(3, 2, "13:00", "昼食", done = true))
        val reminders = TripReminders.forTrip(plan.copy(days = "1泊2日"), items)
        assertEquals(
            listOf(7 * 60, 10 * 60 - 15, 20 * 60 + 30, 1440 + 6 * 60 + 30, 1440 + 7 * 60 + 15),
            reminders.map { it.minute }
        )
        val stopAt = 10 * 60 - 15
        assertEquals(1, TripReminders.due(reminders, stopAt + 5, 0).size)
        assertEquals("not twice", 0, TripReminders.due(reminders, stopAt + 5, stopAt).size)
        assertEquals("not when far too late", 0, TripReminders.due(reminders, stopAt + 30, 0).size)

        val zone = ZoneId.of("Asia/Tokyo")
        fun at(date: String, h: Int, m: Int) = LocalDate.parse(date).atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        val trip = plan.copy(days = "1泊2日")
        assertEquals(at("2027-05-02", 6, 30), TripReminderReceiver.nextTime(listOf(trip), items, at("2027-05-01", 21, 0), zone))
        assertEquals(1, TripReminderReceiver.due(listOf(trip), items, at("2027-05-02", 7, 16), 0L, zone).size)
        assertNull(TripReminderReceiver.nextTime(listOf(trip.copy(reservationStatus = "検討中")), items, 0L, zone))
        assertNull(TripReminderReceiver.nextTime(listOf(trip), items, at("2027-05-03", 0, 0), zone))
    }

    @Test
    fun editsOfTwoPeopleAreCombinedRowByRow() {
        val base = TripSnapshotBundle(
            plan = plan, timeline = timeline,
            checklist = listOf(ChecklistItem(1, 1, "傘"), ChecklistItem(2, 1, "薬")),
            budget = TravelBudget(1, foodCost = 100)
        )
        fun ids(list: List<TimelineItem>) = list.map { it.copy(id = it.id + 500) }
        val mine = base.copy(
            timeline = TripAnalyticsEngine.sortTimelineChronologically(
                timeline.filterNot { it.id == 2 }.map { if (it.id == 4) it.copy(isDone = true) else it } + stop(9, 2, "11:00", "足湯")
            ),
            checklist = listOf(ChecklistItem(1, 1, "傘", true), ChecklistItem(2, 1, "薬"))
        )
        val theirs = base.copy(
            plan = plan.copy(id = 77, memo = "集合は駅"),
            timeline = ids(
                TripAnalyticsEngine.sortTimelineChronologically(
                    timeline.map { if (it.id == 4) it.copy(time = "09:30") else it } + stop(9, 2, "16:00", "美術館")
                )
            ),
            checklist = listOf(ChecklistItem(8, 1, "傘"), ChecklistItem(10, 1, "水着"))
        )
        val merged = TripThreeWayMerge.merge(base, mine, theirs)!!
        assertEquals(1 to "集合は駅", merged.plan.id to merged.plan.memo)
        assertEquals("deleted stays deleted", 0, merged.timeline.count { it.activity == "水族館" })
        assertEquals(
            listOf("09:30 朝市 true", "11:00 足湯 false", "13:00 昼食 false", "16:00 美術館 false"),
            merged.timeline.filter { it.day == 2 }.map { "${it.time} ${it.activity} ${it.isDone}" }
        )
        assertEquals(listOf("傘" to true, "水着" to false), merged.checklist.map { it.name to it.isChecked })

        fun at(time: String) = base.copy(timeline = timeline.map { if (it.id == 4) it.copy(time = time) else it })
        assertNull("both changed the same time", TripThreeWayMerge.merge(base, at("08:00"), at("08:30")))
        assertEquals("08:00", TripThreeWayMerge.merge(base, at("08:00"), at("08:30"), preferLocal = true)!!.timeline.single { it.activity == "朝市" }.time)
        assertEquals(timeline, TripThreeWayMerge.merge(base, base, base)!!.timeline.mapIndexed { i, t -> t.copy(sortOrder = i + 1) })
    }

    @Test
    fun calendarImportKeepsTheRealDays() {
        val ics = listOf("20270503T100000" to "C", "20270501T090000" to "A").joinToString("") { (at, name) ->
            "BEGIN:VEVENT\nDTSTART:$at\nSUMMARY:$name\nEND:VEVENT\n"
        }
        assertEquals(
            listOf("1 A", "3 C"),
            TripIcs.read("BEGIN:VCALENDAR\n$ics" + "END:VCALENDAR", 1).map { "${it.day} ${it.activity}" }
        )
    }

    @Test
    fun updatingKeepsTheSavedItinerary() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        fun open(name: String, create: String): SupportSQLiteDatabase = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app).name(name).callback(object : SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: SupportSQLiteDatabase) = db.execSQL(create)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        ).writableDatabase
        val db = open(
            "v14", "CREATE TABLE `timeline_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, `time` TEXT NOT NULL, `activity` TEXT NOT NULL, `note` TEXT NOT NULL)"
        )
        db.execSQL("INSERT INTO timeline_items VALUES (1, 1, 2, '09:00', '朝市', '')")
        AppDatabase.MIGRATION_13_14.migrate(db)
        AppDatabase.MIGRATION_13_14.migrate(db)
        AppDatabase.MIGRATION_14_15.migrate(db)
        db.execSQL("CREATE TABLE `travel_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `photoUri` TEXT NOT NULL)")
        db.execSQL("INSERT INTO travel_photos VALUES (1, 1, 'content://a')")
        AppDatabase.MIGRATION_15_16.migrate(db)
        AppDatabase.MIGRATION_15_16.migrate(db)
        db.query("SELECT photoUri, takenAt, latitude FROM travel_photos").use {
            assertTrue(it.moveToFirst())
            assertEquals(listOf("content://a", "", null), (0..2).map(it::getString))
        }
        db.query("SELECT activity, isDone, sortOrder FROM timeline_items").use {
            assertTrue(it.moveToFirst())
            assertEquals(listOf("朝市", "0", "0"), (0..2).map(it::getString))
        }
        db.execSQL("CREATE TABLE IF NOT EXISTS `checklist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `travelId` INTEGER NOT NULL, `name` TEXT NOT NULL, `isChecked` INTEGER NOT NULL)")
        db.execSQL("INSERT INTO checklist_items (travelId, name, isChecked) VALUES (1, '切符', 1)")
        AppDatabase.MIGRATION_16_17.migrate(db)
        AppDatabase.MIGRATION_16_17.migrate(db)
        db.query("SELECT activity, bookingNo, checkIn, ticketCode, rainPlan FROM timeline_items").use {
            assertTrue(it.moveToFirst())
            assertEquals(listOf("朝市", "", "", "", ""), (0..4).map(it::getString))
        }
        db.query("SELECT name, isChecked, assignee FROM checklist_items").use {
            assertTrue(it.moveToFirst())
            assertEquals(listOf("切符", "1", ""), (0..2).map(it::getString))
        }
        db.close()
    }

    @Test
    fun waterStartsOverEachDay(): Unit = runBlocking {
        val settings = AppSettingsDataStore(ApplicationProvider.getApplicationContext<Application>())
        settings.setHydration(300)
        assertEquals(300 to 500, settings.addHydration(200))
        assertEquals(500, settings.stateFlow.first().hydrationMl)
        assertEquals(LocalDate.now().toString(), settings.stateFlow.first().hydrationDate)
    }

    @Test
    fun theCardTicksOffAndMovesStops() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = AppDatabase.getDatabase(app).travelDao()
        val saved = plan.copy(id = 0, syncId = "card", startDateString = LocalDate.now().minusDays(1).toString(), days = "1泊2日")
        val id = runBlocking {
            dao.insertTravelPlan(saved).toInt().also { id ->
                dao.insertTimelineItems(timeline.filter { it.day < 3 }.map { it.copy(id = 0, travelId = id, note = if (it.id == 4) "入口は東側" else "") })
                dao.insertBudget(TravelBudget(id, foodCost = 20_000, souvenirCost = 10_000))
                dao.insertExpense(ExpenseRecord(travelId = id, title = "昼食", amount = 4_200, category = "飲食", date = LocalDate.now().toString()))
            }
        }
        val vm = TravelViewModel(app)
        vm.selectPlan(id)
        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            FamilyTravelExpressiveTheme(state.prefs.themeId, false, false, 1f) {
                Surface { TripDay.status(state.activePlan, state.timeline, 8 * 60)?.let { TripDayCard(vm, it) } }
            }
        }
        fun items() = vm.uiState.value.timeline.takeIf { vm.uiState.value.activePlan?.id == id }.orEmpty()
        fun waitFor(condition: () -> Boolean) = composeRule.waitUntil(10_000L) {
            ShadowLooper.idleMainLooper()
            condition()
        }
        waitFor { items().size == 5 && vm.uiState.value.budget != null && vm.uiState.value.expenses.isNotEmpty() }
        composeRule.onNodeWithTag("trip_day_checkout_start").performClick()
        waitFor { TripDay.checkoutItems(vm.uiState.value.checklist).size == TripDay.CHECKOUT_ITEMS.size }
        composeRule.onNodeWithTag("trip_day_item_${items().single { it.activity == "朝市" }.id}").performClick()
        waitFor { items().any { it.activity == "朝市" && it.isDone } }
        composeRule.onRoot().captureRoboImage("build/trip_day_card.png")
        composeRule.onNodeWithTag("trip_day_today_${items().single { it.activity == "水族館" }.id}").performClick()
        waitFor { items().any { it.activity == "水族館" && it.day == 2 } }
        assertEquals("ticks survive the move of another stop", 2, items().count { it.isDone })
    }
}
