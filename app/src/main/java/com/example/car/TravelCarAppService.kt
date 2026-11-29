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
                val plans = dao.getAllTravelPlans().first()
                val activePlan = plans.find { it.id == prefs.activeTravelId } ?: plans.firstOrNull()
                val timeline = if (activePlan != null) {
                    dao.getTimelineForTravel(activePlan.id).first()
                } else {
                    emptyList()
                }
                val spots = (prefs.customRendezvousSpots + TravelCatalogs.defaultCrowdRendezvousSpots)
                    .distinctBy { it.name }
                CarTripSnapshot(
                    plan = activePlan,
                    timeline = timeline,
                    spots = spots,
                    loaded = true
                )
            }.getOrDefault(CarTripSnapshot(loaded = true))
            snapshot = loadedSnapshot
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        if (!snapshot.loaded) {
            val loadingHeader = Header.Builder()
                .setTitle("家族旅行プランナー Auto")
                .setStartHeaderAction(Action.APP_ICON)
                .build()
            return MessageTemplate.Builder("家族旅行しおりを読み込み中...")
                .setHeader(loadingHeader)
                .setLoading(true)
                .build()
        }

        val plan = snapshot.plan
        val listBuilder = ItemList.Builder()

        if (plan != null) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(plan.title)
                    .addText("${plan.destinations} / ${plan.days} / ${plan.transport}")
                    .build()
            )
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("目的地へナビ開始: ${plan.destinations}")
                    .addText("宿泊・交通: ${plan.accommodation.ifBlank { "未定" }}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        startCarNavigation(plan.destinations)
                    }
                    .build()
            )
        } else {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("有効な旅行プランがありません")
                    .addText("スマホ側で新しい家族旅行プランを作成してください")
                    .build()
            )
        }

        listBuilder.addItem(
            Row.Builder()
                .setTitle("タイムライン行程 (${snapshot.timeline.size}件)")
                .addText(
                    snapshot.timeline.firstOrNull()?.let { "次: Day${it.day} ${it.time} ${it.activity}" }
                        ?: "予定はまだ登録されていません"
                )
                .setBrowsable(true)
                .setOnClickListener {
                    screenManager.push(CarItineraryScreen(carContext, snapshot.plan, snapshot.timeline))
                }
                .build()
        )

        listBuilder.addItem(
            Row.Builder()
                .setTitle("家族集合・安心スポット (${snapshot.spots.size}件)")
                .addText("ワンタップでカーナビ案内を開始")
                .setBrowsable(true)
                .setOnClickListener {
                    screenManager.push(CarRendezvousScreen(carContext, snapshot.spots))
                }
                .build()
        )

        val header = Header.Builder()
            .setTitle("家族旅行プランナー")
            .setStartHeaderAction(Action.APP_ICON)
            .addEndHeaderAction(
                Action.Builder()
                    .setTitle("再読込")
                    .setOnClickListener { loadData() }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }

    private fun startCarNavigation(destination: String) {
        val query = Uri.encode(destination.ifBlank { "東京駅" })
        val navIntent = Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=$query"))
        runCatching { carContext.startCarApp(navIntent) }
    }
}

class CarItineraryScreen(
    carContext: CarContext,
    private val plan: TravelPlan?,
    private val timeline: List<TimelineItem>
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        if (timeline.isEmpty()) {
            val emptyHeader = Header.Builder()
                .setTitle(plan?.title ?: "行程タイムライン")
                .setStartHeaderAction(Action.BACK)
                .build()
            return MessageTemplate.Builder("この旅行プランのタイムライン予定はまだありません。")
                .setHeader(emptyHeader)
                .build()
        }

        val listBuilder = ItemList.Builder()
        timeline.take(8).forEach { item ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Day${item.day} ${item.time}  ${item.activity}")
                    .addText(item.note.ifBlank { "家族スケジュール" })
                    .setOnClickListener {
                        screenManager.push(CarScheduleDetailScreen(carContext, item))
                    }
                    .build()
            )
        }

        val header = Header.Builder()
            .setTitle("${plan?.title ?: "旅行"} 行程")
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
    private val item: TimelineItem
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("Day${item.day}  ${item.time}")
                    .addText(item.activity)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("メモ・集合情報")
                    .addText(item.note.ifBlank { "メモなし" })
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("ここへナビ開始")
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
    private val spots: List<RendezvousSpot>
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        spots.take(8).forEach { spot ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${spot.name} [${spot.category}]")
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
            .setTitle("集合・救護スポット案内")
            .setStartHeaderAction(Action.BACK)
            .build()

        return ListTemplate.Builder()
            .setHeader(header)
            .setSingleList(listBuilder.build())
            .build()
    }
}
