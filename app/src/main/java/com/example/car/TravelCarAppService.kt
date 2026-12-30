package com.example.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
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
import com.example.domain.TripDay
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeCrowdSpotCategory
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TravelCatalogs
import com.example.data.db.AppDatabase
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        loadData()
    }

    private fun loadData() {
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
                val spots = (prefs.customRendezvousSpots + CatalogTranslationsC.localizedRendezvousSpots(
                    TravelCatalogs.defaultCrowdRendezvousSpots,
                    lang
                )).distinctBy { it.name }
                CarTripSnapshot(
                    plan = activePlan,
                    timeline = timeline,
                    spots = spots,
                    language = lang,
                    loaded = true
                )
            }.getOrDefault(CarTripSnapshot(loaded = true))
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
                    .setTitle("${strings.toolsGames.hudOpenNavBtn}: ${plan.destinations}")
                    .addText("${strings.extra.printMetaLodging}: ${plan.accommodation.ifBlank { strings.services.defaultPlanUnset }}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        startCarNavigation(plan.destinations, snapshot.language)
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
                    nextStop(snapshot.plan, snapshot.timeline)?.let {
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

    private fun startCarNavigation(destination: String, language: AppLanguage) {
        val fallback = if (AppLanguage.resolveEffective(language) == AppLanguage.JA) "東京駅" else "Tokyo"
        val query = Uri.encode(destination.ifBlank { fallback })
        val navIntent = Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=$query"))
        runCatching { carContext.startCarApp(navIntent) }
    }
}

private fun nextStop(plan: TravelPlan?, timeline: List<TimelineItem>): TimelineItem? {
    val today = TripDay.current(plan, timeline) ?: return timeline.firstOrNull()
    return TripDay.nextStop(timeline, today, TripDay.nowMinutes())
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
        val next = nextStop(plan, timeline)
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
                        val q = Uri.encode(item.activity)
                        runCatching {
                            carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=$q")))
                        }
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
        val listBuilder = ItemList.Builder()
        spots.take(6).forEach { spot ->
            val category = strings.localizeCrowdSpotCategory(spot.category)
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(strings.extra.carRendezvousSubFmt.format(spot.name, category))
                    .addText(spot.note)
                    .setBrowsable(true)
                    .setOnClickListener {
                        val uri = Uri.parse("geo:${spot.latitude},${spot.longitude}?q=${Uri.encode(spot.name)}")
                        runCatching { carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, uri)) }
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
