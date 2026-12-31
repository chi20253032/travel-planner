package com.example.car

import com.example.domain.asPlace
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.domain.MeetingPlaces
import com.example.domain.TripDay
import com.example.core.i18n.SaidText
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.SaidText
import com.example.core.i18n.localizeCrowdSpotCategory
import com.example.data.catalog.RendezvousSpot
import com.example.data.db.AppDatabase
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TravelCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session = TravelCarSession()
}

class TravelCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = CarTripOverviewScreen(carContext)
}

private data class CarTripSnapshot(
    val plan: TravelPlan? = null,
    val timeline: List<TimelineItem> = emptyList(),
    val spots: List<RendezvousSpot> = emptyList(),
    val next: TimelineItem? = null,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val loaded: Boolean = false
)

class CarTripOverviewScreen(carContext: CarContext) : Screen(carContext) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var snapshot = CarTripSnapshot()

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        // A drive takes hours: the next stop has to change by itself, and so does what the family changes on a phone.
        scope.launch {
            while (true) {
                delay(REFRESH_MS)
                if (snapshot.loaded) loadData(onlyWhenChanged = true)
            }
        }
        loadData()
    }

    private fun loadData(onlyWhenChanged: Boolean = false) {
        scope.launch {
            val loadedSnapshot = runCatching {
                val db = AppDatabase.getDatabase(carContext)
                val dao = db.travelDao()
                val prefs = AppSettingsDataStore(carContext).stateFlow.first()
                val lang = AppLanguage.fromCode(prefs.appLanguageCode)
                val plans = dao.getAllTravelPlans().first()
                val activePlan = plans.find { it.id == prefs.activeTravelId } ?: plans.firstOrNull()
                val timeline = if (activePlan != null) {
                    dao.getTimelineForTravel(activePlan.id).first()
                } else {
                    emptyList()
                }
                val spots = MeetingPlaces.known(prefs.customRendezvousSpots, timeline, TripDay.current(activePlan, timeline)).distinctBy { it.name }
                CarTripSnapshot(
                    plan = activePlan,
                    timeline = timeline,
                    spots = spots,
                    next = TripDay.upcoming(activePlan, timeline),
                    language = lang,
                    loaded = true
                )
            }.getOrDefault(if (onlyWhenChanged) snapshot else CarTripSnapshot(loaded = true))
            if (onlyWhenChanged && loadedSnapshot == snapshot) return@launch
            snapshot = loadedSnapshot
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val strings = AppLocalization.stringsFor(snapshot.language)
        if (!snapshot.loaded) {
            val loadingHeader = Header.Builder()
                .setTitle(strings.extra.carScreenTitle)
                .setStartHeaderAction(Action.APP_ICON)
                .build()
            return MessageTemplate.Builder(strings.services.syncInProgress)
                .setHeader(loadingHeader)
                .setLoading(true)
                .build()
        }

        val plan = snapshot.plan
        // One drives to the next stop, where its place is known, and only else to the town.
        val goal = snapshot.next?.takeIf { it.latitude != null && it.longitude != null }
        val listBuilder = ItemList.Builder()

        if (plan != null) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(strings.extra.carActiveTripFmt.format(plan.title, plan.days))
                    .addText("${plan.destinations} / ${plan.transport}")
                    .build()
            )
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${strings.toolsGames.hudOpenNavBtn}: ${goal?.activity ?: plan.destinations}")
                    .addText("${strings.extra.printMetaLodging}: ${plan.accommodation.ifBlank { strings.services.defaultPlanUnset }}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        val place = goal?.activity ?: plan.destinations.asPlace()
                        if (place.isEmpty()) CarToast.makeText(carContext, SaidText.say("行き先がまだ決まっていません", snapshot.language), CarToast.LENGTH_LONG).show()
                        else navigate(carNavigationUri(goal?.latitude, goal?.longitude, place))
                    }
                    .build()
            )
        } else {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(strings.extra.carNoTrip)
                    .addText(strings.extra.carDrivingRestrictedHint)
                    .build()
            )
        }

        listBuilder.addItem(
            Row.Builder()
                .setTitle("${strings.itinerary.subTabTimeline} (${snapshot.timeline.size})")
                .addText(
                    snapshot.next?.let {
                        strings.extra.carNextStopFmt.format("${strings.itinerary.dayLabelFmt.format(it.day)} ${it.time}", it.activity)
                    } ?: strings.extra.carNoNextStop
                )
                .setBrowsable(true)
                .setOnClickListener {
                    screenManager.push(
                        CarItineraryScreen(carContext, snapshot.plan, snapshot.timeline, snapshot.language)
                    )
                }
                .build()
        )

        listBuilder.addItem(
            Row.Builder()
                .setTitle("${strings.extra.carRendezvousTitle} (${snapshot.spots.size})")
                .addText(strings.extra.carDriveHudSub)
                .setBrowsable(true)
                .setOnClickListener {
                    screenManager.push(CarRendezvousScreen(carContext, snapshot.spots, snapshot.language))
                }
                .build()
        )

        val header = Header.Builder()
            .setTitle(strings.appTitle)
            .setStartHeaderAction(Action.APP_ICON)
            .addEndHeaderAction(
                Action.Builder()
                    .setTitle(strings.extra.carRefreshAction)
                    .setOnClickListener { loadData() }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }
}

private const val REFRESH_MS = 60_000L

/** With a known place the words are left out: a search for "back of the food court" would lead somewhere else. */
internal fun carNavigationUri(latitude: Double?, longitude: Double?, words: String): String =
    if (latitude != null && longitude != null) "geo:$latitude,$longitude" else "geo:0,0?q=${Uri.encode(words)}"

private fun Screen.navigate(uri: String) {
    runCatching { carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, Uri.parse(uri))) }
}

class CarItineraryScreen(
    carContext: CarContext,
    private val plan: TravelPlan?,
    private val timeline: List<TimelineItem>,
    private val language: AppLanguage = AppLanguage.SYSTEM
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val strings = AppLocalization.stringsFor(language)
        if (timeline.isEmpty()) {
            val emptyHeader = Header.Builder()
                .setTitle(plan?.title ?: strings.itinerary.subTabTimeline)
                .setStartHeaderAction(Action.BACK)
                .build()
            return MessageTemplate.Builder(strings.extra.carNoNextStop)
                .setHeader(emptyHeader)
                .build()
        }

        val listBuilder = ItemList.Builder()
        // The screen holds six rows: start at the next stop once the trip is under way.
        val next = TripDay.upcoming(plan, timeline)
        val shown = timeline.drop(timeline.indexOf(next).coerceAtLeast(0)).ifEmpty { timeline }
        shown.take(6).forEach { item ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${strings.itinerary.dayLabelFmt.format(item.day)} ${item.time}  ${item.activity}")
                    .addText(item.note.ifBlank { strings.extra.carDriveHudTitle })
                    .setOnClickListener {
                        screenManager.push(CarScheduleDetailScreen(carContext, item, language))
                    }
                    .build()
            )
        }

        val header = Header.Builder()
            .setTitle("${plan?.title ?: strings.appTitle} - ${strings.itinerary.subTabTimeline}")
            .setStartHeaderAction(Action.BACK)
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }
}

class CarScheduleDetailScreen(
    carContext: CarContext,
    private val item: TimelineItem,
    private val language: AppLanguage = AppLanguage.SYSTEM
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val strings = AppLocalization.stringsFor(language)
        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("${strings.itinerary.dayLabelFmt.format(item.day)}  ${item.time}")
                    .addText(item.activity)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(strings.extra.printColNote)
                    .addText(item.note.ifBlank { strings.care.noneLabel })
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(strings.toolsGames.hudOpenNavBtn)
                    .setBackgroundColor(CarColor.PRIMARY)
                    .setOnClickListener {
                        navigate(carNavigationUri(item.latitude, item.longitude, item.activity))
                    }
                    .build()
            )
            .build()

        val header = Header.Builder()
            .setTitle(item.activity)
            .setStartHeaderAction(Action.BACK)
            .build()

        return PaneTemplate.Builder(pane)
            .setHeader(header)
            .build()
    }
}

class CarRendezvousScreen(
    carContext: CarContext,
    private val spots: List<RendezvousSpot>,
    private val language: AppLanguage = AppLanguage.SYSTEM
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val strings = AppLocalization.stringsFor(language)
        val listBuilder = ItemList.Builder().setNoItemsMessage(SaidText.say("集合場所はまだありません。スマホの「混雑時モード」で、今いる所を保存できます", language))
        spots.take(6).forEach { spot ->
            val category = strings.localizeCrowdSpotCategory(spot.category)
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(strings.extra.carRendezvousSubFmt.format(spot.name, category))
                    .addText(spot.note)
                    .setBrowsable(true)
                    .setOnClickListener {
                        navigate(carNavigationUri(spot.latitude, spot.longitude, spot.name))
                    }
                    .build()
            )
        }
        val header = Header.Builder()
            .setTitle(strings.extra.carRendezvousTitle)
            .setStartHeaderAction(Action.BACK)
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }
}
