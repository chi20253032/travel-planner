package com.example.ui.screens

import com.example.core.uikit.CodeKeys
import com.example.core.uikit.NumberKeys
import com.example.core.uikit.Bursts
import com.example.core.uikit.HeaderedScreen
import com.example.core.uikit.contentTop
import com.example.core.uikit.styledItem
import com.example.core.uikit.rememberLiftedItem
import com.example.core.uikit.LiftedItem
import com.example.core.designsystem.cardGap
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.core.uikit.StyledSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassSlider
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.TimelineSpineNode
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V70Translations
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.fmt
import com.example.core.platform.platformClickableCursor
import com.example.data.catalog.TripTool
import com.example.data.models.TimelineItem
import com.example.domain.TripAnalyticsEngine
import com.example.domain.GlobalSearchEngine
import com.example.domain.RainPlan
import com.example.domain.SpokenPlan
import com.example.domain.SpokenStop
import com.example.domain.TripDay
import com.example.ui.features.DayHead
import com.example.domain.TripAutoMode
import com.example.domain.TripStream
import com.example.domain.StreamLevel
import com.example.core.uikit.stream
import com.example.core.uikit.streamShown
import com.example.core.i18n.SaidText
import com.example.core.platform.rememberPlatformVoiceInput
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Mic
import com.example.service.TravelGeoMath
import com.example.ui.features.rememberTripClock
import com.example.service.web.ShinkansenSeatCodec
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItineraryScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Timeline, 1=Shinkansen, 2=AttractionHeight
    var dayFilter by remember { mutableIntStateOf(0) } // 0=All
    var searchQuery by remember { mutableStateOf("") }

    var inputDay by remember { mutableStateOf("1") }
    var inputTime by remember { mutableStateOf("10:30") }
    var inputActivity by remember { mutableStateOf("") }
    var inputNote by remember { mutableStateOf("") }

    // During the trip the screen opens on today, and new stops go to today.
    val tripClock = rememberTripClock()
    val streamed = streamShown()
    val dayNumber = remember(state.activePlan, tripClock.dateIso) { state.activePlan?.let { TripAutoMode.dayNumber(it) } }
    val today = remember(state.activePlan, state.timeline, tripClock.dateIso) {
        TripDay.current(state.activePlan, state.timeline)
    }
    LaunchedEffect(state.activePlan?.id, today) {
        dayFilter = today ?: 0
        inputDay = (today ?: 1).toString()
    }

    val dates = remember(state.activePlan) {
        SpokenPlan.datesOf(state.activePlan?.startDateString, state.activePlan?.let { TripDay.length(it) } ?: 1)
    }
    fun fillFrom(sentence: String): SpokenStop? = SpokenPlan.parse(sentence, today, dates)?.also { said ->
        said.day?.let { inputDay = it.toString() }
        said.time?.let { inputTime = it }
        inputActivity = said.activity
    }
    val listen = rememberPlatformVoiceInput(
        onHeard = { heard ->
            fillFrom(heard)
            controller.showToast(SaidText.say("聞き取りました。よければ「追加」を押してください", strings.language))
        },
        onUnavailable = { controller.showToast(SaidText.say("このスマホでは音声入力が使えません。文字で「3時にカフェ」と入れても追加できます", strings.language)) }
    )

    var editingItem by remember { mutableStateOf<TimelineItem?>(null) }

    var selectedCar by remember { mutableIntStateOf(11) }
    var seatRows by remember { mutableIntStateOf(0) }
    val seatAssignments = remember { mutableStateMapOf<String, String>() }
    val activePlanRouteJson = state.activePlan?.routeJson.orEmpty()
    val activePlanIdForSeats = state.activePlan?.id ?: -1
    LaunchedEffect(activePlanIdForSeats, activePlanRouteJson) {
        val parsed = ShinkansenSeatCodec.parseSeats(activePlanRouteJson)
        seatAssignments.clear()
        seatAssignments.putAll(parsed)
    }
    var activeSeatMember by remember {
        mutableStateOf(
            state.members.firstOrNull()?.name
                ?: state.accounts.firstOrNull()?.username
                ?: strings.services.defaultSelfAuthor
        )
    }

    LaunchedEffect(state.members) {
        if (state.members.isNotEmpty() && state.members.none { it.name == activeSeatMember }) {
            activeSeatMember = state.members.first().name
        }
    }

    var childHeightCm by remember { mutableFloatStateOf(105f) }

    val forecast by controller.tripForecast.collectAsState()
    val filteredTimeline = remember(state.timeline, dayFilter, searchQuery) {
        val words = GlobalSearchEngine.plain(searchQuery).split(' ')
        state.timeline.filter { item ->
            (dayFilter == 0 || item.day == dayFilter) &&
                GlobalSearchEngine.plain("${item.activity} ${item.note} ${item.bookingNo}").let { text -> words.all { it in text } }
        }
    }
    // How far the day has come, for the water in the tube beside the stops.
    val streams = if (streamed) remember(filteredTimeline, dayNumber, tripClock.minutes) { TripStream.levels(filteredTimeline, dayNumber, tripClock.minutes) } else emptyList()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        HeaderedScreen(Modifier, header = {
                    ExpressiveSegmentedGroup(
                        options = listOf(
                            strings.extra.itSubTimeline,
                            strings.extra.itSubShinkansen,
                            strings.extra.itSubAttractions
                        ),
                        selectedIndex = subTab,
                        onSelect = { subTab = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    val v70Top = remember(strings.language) { V70Translations.forLanguage(strings.language) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ExpressiveTonalButton(
                            text = strings.extra.itSortChronoBtn,
                            icon = Icons.AutoMirrored.Filled.Sort,
                            tint = if (!state.healthReport.isChronologicallySorted) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            onClick = { controller.autoSortTimelineChronologically() },
                            modifier = Modifier.testTag("timeline_autosort_button")
                        )
                        ExpressiveTonalButton(
                            text = "予約",
                            icon = Icons.Default.ConfirmationNumber,
                            onClick = { onOpenModal(ModalFeature.Bookings) },
                            modifier = Modifier.testTag("itinerary_bookings")
                        )
                        ExpressiveTonalButton(
                            text = v70Top.resolveCoordsBtn,
                            icon = Icons.Default.Route,
                            tint = MaterialTheme.colorScheme.secondary,
                            onClick = { controller.resolveTimelineCoordinatesForPlan() },
                            modifier = Modifier.testTag("timeline_resolve_coords_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.extra.itMapRouteBtn,
                            icon = Icons.Default.Map,
                            onClick = { onOpenModal(ModalFeature.InteractiveMap) }
                        )
                        if (TripTool.TAXI.shown(state.prefs.enabledExtensions)) ExpressiveTonalButton(
                            text = strings.extra.itTaxiBtn,
                            icon = Icons.Default.LocalTaxi,
                            onClick = { onOpenModal(ModalFeature.TaxiDispatch) }
                        )
                        if (TripTool.HUD.shown(state.prefs.enabledExtensions)) ExpressiveTonalButton(
                            text = strings.extra.itHudBtn,
                            icon = Icons.Default.DirectionsCar,
                            onClick = { onOpenModal(ModalFeature.DriverHud) }
                        )
                    }
                }) {

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "itinerary_subtab"
            ) { tab ->
                when (tab) {
                    0 -> {
                        val tlScroll = rememberLazyListState()
                        val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }
                        val routeLegs = remember(filteredTimeline) { TravelGeoMath.computeTimelineRouteLegs(filteredTimeline) }
                        val dayIndexLookup = remember(state.timeline) {
                            buildMap<Int, Pair<Int, Int>> {
                                state.timeline.groupBy { it.day }.forEach { (_, list) ->
                                    list.forEachIndexed { i, it -> put(it.id, i to list.size) }
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = tlScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.itinerary.addScheduleTitle,
                                    subtitle = "${strings.itinerary.scheduleEditDesc} · ${strings.itinerary.undoBtn}/${strings.itinerary.redoBtn}",
                                    emoji = "calendar"
                                ) {
                                    ExpressiveTonalButton(
                                        text = strings.extra.itRainyRerouteBtn,
                                        icon = Icons.Default.Umbrella,
                                        tint = tokens.warningColor,
                                        onClick = { controller.applyRainyDayReroute() }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveGlassTextField(
                                    value = inputActivity,
                                    onValueChange = { inputActivity = it },
                                    label = { Text(strings.itinerary.scheduleTitleLabel) },
                                    singleLine = true,
                                    shape = styleShape(18.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("timeline_activity_input")
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = inputDay,
                                        onValueChange = { inputDay = it.filter { c -> c.isDigit() }.take(2) },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.itinerary.dayInputHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.width(80.dp)
                                    )
                                    ExpressiveGlassTextField(
                                        value = inputTime,
                                        onValueChange = { inputTime = it },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.itinerary.scheduleTimeLabel) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.width(110.dp)
                                    )
                                    ExpressiveGlassTextField(
                                        value = inputNote,
                                        onValueChange = { inputNote = it },
                                        label = { Text(strings.itinerary.noteInputHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveGradientButton(
                                    text = strings.itinerary.addBtn,
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        // "3時にカフェ" typed as a title carries its time with it.
                                        if (SpokenPlan.parse(inputActivity, today, dates)?.let { it.time != null || (it.day != null && today != null) || it.isDated } == true) fillFrom(inputActivity)
                                        if (inputActivity.isBlank()) {
                                            controller.showToast(strings.itinerary.toastEnterScheduleTitle)
                                        } else {
                                            val day = (inputDay.toIntOrNull() ?: 1).coerceIn(1, 99)
                                            controller.addTimelineItem(
                                                day = day,
                                                time = inputTime,
                                                activity = inputActivity,
                                                note = inputNote
                                            )
                                            inputActivity = ""
                                            inputNote = ""
                                            // What was just added is there to see, and the next stop does not begin at the same minute.
                                            if (dayFilter != 0) dayFilter = day
                                            TripAnalyticsEngine.parseTimeMinutes(inputTime)?.takeIf { it < 22 * 60 }
                                                ?.let { inputTime = TripAnalyticsEngine.formatTimeMinutes(it + 60) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("timeline_add_button")
                                )
                                if (listen != null) {
                                    Spacer(Modifier.height(8.dp))
                                    ExpressiveTonalButton(
                                        text = SaidText.say("声で追加（「3時にカフェ」）", strings.language),
                                        icon = Icons.Default.Mic,
                                        onClick = listen,
                                        modifier = Modifier.fillMaxWidth().testTag("timeline_voice_button")
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                ExpressiveGlassTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    label = { Text(strings.extra.itSearchPlaceholder) },
                                    singleLine = true,
                                    shape = styleShape(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                val dynamicDays = remember(state.activePlan, state.timeline) {
                                    (1..(state.activePlan?.let { TripDay.length(it, state.timeline) } ?: 1)).toList()
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ExpressiveBadgeChip(
                                        text = strings.extra.itFilterAllFmt.fmt(state.timeline.size),
                                        selected = dayFilter == 0,
                                        onClick = { dayFilter = 0 }
                                    )
                                    dynamicDays.forEach { d ->
                                        val count = state.timeline.count { it.day == d }
                                        ExpressiveBadgeChip(
                                            text = "${strings.extra.itDayPickerFmt.fmt(d)} ($count)",
                                            selected = dayFilter == d,
                                            onClick = { dayFilter = d; inputDay = d.toString() },
                                            modifier = Modifier.testTag("day_filter_$d")
                                        )
                                    }
                                }
                            }
                        }

                        if (state.healthReport.overlapIssues.isNotEmpty() || !state.healthReport.isChronologicallySorted) {
                            item(key = "tl_diagnostics_banner") {
                                LiquidGlassCard(
                                    cornerRadius = 24.dp,
                                    strong = true,
                                    glowAccent = state.healthReport.overlapIssues.isNotEmpty(),
                                    modifier = styledItem()
                                ) {
                                    ExpressiveSectionHeader(
                                        title = if (state.healthReport.overlapIssues.isNotEmpty()) {
                                            strings.extra.itConflictTitleFmt.fmt(state.healthReport.overlapIssues.size)
                                        } else {
                                            strings.extra.itSortChronoBtn
                                        },
                                        subtitle = state.healthReport.overlapIssues.firstOrNull()?.let {
                                            val gapText = if (it.isExactCollision) strings.extra.itConflictExact else strings.extra.itConflictTightFmt.fmt(it.gapMinutes)
                                            "${strings.extra.itDayPickerFmt.fmt(it.day)}: ${it.firstLabel} ⇄ ${it.secondLabel} ($gapText)"
                                        } ?: strings.extra.itSortChronoBtn,
                                        emoji = "warn_amber"
                                    ) {
                                        ExpressiveActionChip(
                                            text = strings.extra.itSortNowBtn,
                                            glyph = "calendar",
                                            color = tokens.warningColor,
                                            selected = true,
                                            onClick = { controller.autoSortTimelineChronologically() }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredTimeline.isEmpty()) {
                            item(key = "tl_empty") {
                                ExpressiveEmptyState(
                                    glyph = "calendar",
                                    title = strings.itinerary.emptyTimelineTitle,
                                    subtitle = strings.itinerary.emptyTimelineSub,
                                    actionLabel = SaidText.say("雛形から作る", strings.language),
                                    onAction = { subTab = 1 },
                                    modifier = styledItem()
                                )
                            }
                        }

                        val conflictIds = state.healthReport.overlapIssues.flatMap { listOf(it.firstId, it.secondId) }.toSet()

                        if (filteredTimeline.isNotEmpty()) {
                            item(key = "tl_reorder_route_summary") {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ExpressiveBadgeChip(
                                        text = v70.dragReorderHint,
                                        glyph = "compass",
                                        selected = false
                                    )
                                    if (routeLegs.isNotEmpty()) {
                                        val totalKm = routeLegs.sumOf { it.distanceKm }
                                        ExpressiveBadgeChip(
                                            text = v70.routeTotalFmt.fmt(totalKm, routeLegs.size + 1),
                                            glyph = "pin",
                                            color = MaterialTheme.colorScheme.primary,
                                            selected = true
                                        )
                                    }
                                }
                            }
                        }

                        if (isWide) {
                            items(filteredTimeline.groupBy { it.day }.values.flatMap { it.chunked(2) }, key = { pair -> "tl_pair_${pair.first().id}" }) { pair ->
                                Column {
                                val first = pair.first()
                                if (first.id == filteredTimeline.first { it.day == first.day }.id) DayHead(first.day, state.activePlan?.startDateString, forecast)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { item ->
                                        val (idxInDay, daySize) = dayIndexLookup[item.id] ?: (0 to 1)
                                        val legToNext = filteredTimeline.indexOfFirst { it.id == item.id }.let { pos ->
                                            val nxt = filteredTimeline.getOrNull(pos + 1)
                                            legLabel(item, nxt, v70)
                                        }
                                        val moveUp = { controller.reorderTimelineItem(item.id, item.day, (idxInDay - 1).coerceAtLeast(0)) }
                                        val moveDown = { controller.reorderTimelineItem(item.id, item.day, (idxInDay + 1).coerceAtMost(daySize - 1)) }
                                        val lift = rememberLiftedItem(idxInDay, daySize, moveUp, moveDown)
                                        TimelineItemCard(
                                            item = item,
                                            strings = strings,
                                            v70 = v70,
                                            dangerColor = tokens.dangerColor,
                                            hasConflict = conflictIds.contains(item.id),
                                            indexInDay = idxInDay,
                                            dayItemCount = daySize,
                                            routeLegLabel = legToNext,
                                            lift = lift,
                                            modifier = Modifier.weight(1f),
                                            onMoveUp = moveUp,
                                            onMoveDown = moveDown,
                                            onSwapForRain = { controller.swapForRain(listOf(item)) },
                                            onMoveNextDay = { controller.reorderTimelineItem(item.id, (item.day + 1).coerceAtMost(99), 999) },
                                            onEdit = { editingItem = item },
                                            onDelete = { controller.deleteTimelineItem(item) }
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                                }
                            }
                        } else {
                            items(filteredTimeline.size, key = { idx -> "tl_${filteredTimeline[idx].id}" }) { idx ->
                                val item = filteredTimeline[idx]
                                val (idxInDay, daySize) = dayIndexLookup[item.id] ?: (0 to 1)
                                val nxt = filteredTimeline.getOrNull(idx + 1)
                                val legToNext = legLabel(item, nxt, v70)
                                val moveUp = { controller.reorderTimelineItem(item.id, item.day, (idxInDay - 1).coerceAtLeast(0)) }
                                val moveDown = { controller.reorderTimelineItem(item.id, item.day, (idxInDay + 1).coerceAtMost(daySize - 1)) }
                                val lift = rememberLiftedItem(idxInDay, daySize, moveUp, moveDown)
                                // Every day is a stretch of its own.
                                val opens = filteredTimeline.getOrNull(idx - 1)?.day != item.day
                                val closes = nxt?.day != item.day
                                Column(Modifier.then(lift.above)) {
                                if (opens) DayHead(item.day, state.activePlan?.startDateString, forecast)
                                Row(
                                    modifier = Modifier.fillMaxWidth().then(styledItem())
                                        .stream(
                                            streams.getOrNull(idx) ?: StreamLevel(0f, false), opens, closes, 22.dp, cardGap(14.dp),
                                            if (conflictIds.contains(item.id)) tokens.dangerColor else MaterialTheme.colorScheme.primary
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (streamed) Spacer(Modifier.width(22.dp)) else TimelineSpineNode(
                                        isFirst = opens,
                                        isLast = closes,
                                        hasConflict = conflictIds.contains(item.id)
                                    )
                                    TimelineItemCard(
                                        item = item,
                                        strings = strings,
                                        v70 = v70,
                                        dangerColor = tokens.dangerColor,
                                        hasConflict = conflictIds.contains(item.id),
                                        indexInDay = idxInDay,
                                        dayItemCount = daySize,
                                        routeLegLabel = legToNext,
                                        lift = lift,
                                        modifier = Modifier.weight(1f),
                                        onMoveUp = moveUp,
                                        onMoveDown = moveDown,
                                        onSwapForRain = { controller.swapForRain(listOf(item)) },
                                        onMoveNextDay = { controller.reorderTimelineItem(item.id, (item.day + 1).coerceAtMost(99), 999) },
                                        onEdit = { editingItem = item },
                                        onDelete = { controller.deleteTimelineItem(item) }
                                    )
                                }
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = tlScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    1 -> {
                        val seatScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = seatScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            val shinkansenCars = remember(strings.language) {
                                CatalogTranslationsB.localizedShinkansenCars(strings.language)
                            }
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.itinerary.shinkansenTitle,
                                    subtitle = strings.itinerary.shinkansenSubtitleFmt.fmt(state.activePlan?.transport ?: "Shinkansen"),
                                    emoji = "travel_shinkansen"
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    shinkansenCars.forEach { car ->
                                        ExpressiveBadgeChip(
                                            text = strings.extra.itShinkansenCarFmt.fmt(car.carNumber),
                                            glyph = if (car.hasMultiPurposeRoom) "star" else null,
                                            selected = selectedCar == car.carNumber,
                                            onClick = { selectedCar = car.carNumber }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val carInfo = shinkansenCars.find { it.carNumber == selectedCar }
                                carInfo?.let { c ->
                                    LiquidGlassCard(cornerRadius = 22.dp, strong = true) {
                                        Text("${strings.extra.itShinkansenCarFmt.fmt(c.carNumber)} (${c.carType})", style = MaterialTheme.typography.titleMedium)
                                        Text(c.highlightNote, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (c.hasMultiPurposeRoom) ExpressiveBadgeChip(strings.extra.itShinkansenMultipurpose, glyph = "baby", color = tokens.successColor)
                                            if (c.hasWheelchairStrollerSpace) ExpressiveBadgeChip(strings.extra.itShinkansenStroller, glyph = "travel_train", color = MaterialTheme.colorScheme.primary)
                                            if (c.hasDiaperChangingToilet) ExpressiveBadgeChip(strings.extra.itShinkansenChangingTable, glyph = "baby")
                                            if (c.hasPowerOutletAllSeats) ExpressiveBadgeChip(strings.extra.itShinkansenOutlets, glyph = "bolt")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(strings.extra.itSelectMemberSeatHint, style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.members.forEach { m ->
                                        ExpressiveBadgeChip(
                                            text = m.name,
                                            glyph = m.avatar,
                                            selected = activeSeatMember == m.name,
                                            onClick = { activeSeatMember = m.name }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val cols = if (ShinkansenSeatCodec.isGreenCar(selectedCar)) listOf("A", "B", "|", "C", "D") else listOf("A", "B", "C", "|", "D", "E")
                                // Five rows at a time: a car has up to twenty.
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (0..3).forEach { part ->
                                        ExpressiveBadgeChip(
                                            text = com.example.core.i18n.said("${part * 5 + 1}〜${part * 5 + 5}番"), selected = seatRows == part, onClick = { seatRows = part },
                                            modifier = Modifier.testTag("seat_rows_$part")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                (seatRows * 5 + 1..seatRows * 5 + 5).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.extra.itSeatRowFmt.fmt(row), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
                                        cols.forEach { col ->
                                            if (col == "|") {
                                                Text(strings.extra.itAisleLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
                                            } else {
                                                val key = "${selectedCar}_$row$col"
                                                val occupant = seatAssignments[key]
                                                val isAssigned = occupant != null
                                                StyledSurface(
                                                    onClick = {
                                                        if (occupant == activeSeatMember) seatAssignments.remove(key)
                                                        else seatAssignments[key] = activeSeatMember
                                                        controller.updateShinkansenSeats(seatAssignments.toMap())
                                                    },
                                                    shape = styleShape(14.dp),
                                                    color = if (isAssigned) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                                    },
                                                    contentColor = if (isAssigned) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f).testTag("seat_$row$col")
                                                        .height(48.dp)
                                                        .platformClickableCursor()
                                                ) {
                                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = occupant?.take(3) ?: "$row$col",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                val places = ShinkansenSeatCodec.places(seatAssignments.toMap())
                                if (places.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(com.example.core.i18n.said("決めた席（押すと、その車両を開きます）"), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        places.forEach { seat ->
                                            ExpressiveBadgeChip(
                                                text = com.example.core.i18n.said("$seat"), onClick = { selectedCar = seat.car; seatRows = (seat.row - 1) / 5 },
                                                modifier = Modifier.testTag("seat_place_${seat.car}_${seat.row}${seat.letter}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = seatScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    else -> {
                        val attScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = attScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        val attractions = CatalogTranslationsC.localizedAttractions(strings.language)
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.extra.itSubAttractions,
                                    subtitle = strings.extra.itRiderSwitchOk,
                                    emoji = "travel_park"
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(strings.extra.itChildHeightFmt.fmt(childHeightCm.roundToInt()), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                ExpressiveGlassSlider(
                                    value = childHeightCm,
                                    onValueChange = { childHeightCm = it },
                                    valueRange = 70f..150f
                                )
                            }
                        }
                        items(attractions, key = { it.id }) { att ->
                            val h = childHeightCm.roundToInt()
                            val (statusLabel, statusGlyph) = when {
                                h >= att.minHeightSoloCm -> strings.extra.itRideSoloOkFmt.fmt(att.minHeightSoloCm) to "check_green"
                                h >= att.minHeightWithAdultCm -> strings.extra.itRideCompanionOkFmt.fmt(att.minHeightWithAdultCm) to "avatar_family"
                                else -> strings.extra.itRideTooShortFmt.fmt(att.minHeightWithAdultCm - h) to "warn_amber"
                            }
                            val statusColor = when {
                                h >= att.minHeightSoloCm -> tokens.successColor
                                h >= att.minHeightWithAdultCm -> MaterialTheme.colorScheme.primary
                                else -> tokens.warningColor
                            }
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = styledItem()) {
                                Text("${att.name} [${att.parkCategory}]", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExpressiveBadgeChip(statusLabel, glyph = statusGlyph, color = statusColor, selected = true)
                                    ExpressiveBadgeChip(strings.extra.itWaitTimeFmt.fmt(att.currentWaitMinutes))
                                    if (att.supportsBabySwitch) ExpressiveBadgeChip(strings.extra.itRiderSwitchOk, glyph = "sync")
                                    if (att.supportsStrollerInLine) ExpressiveBadgeChip(strings.extra.itStrollerQueueOk, glyph = "baby")
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(strings.extra.itBestTimeFmt.fmt(att.bestTimeSlot), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(att.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = attScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        var editDay by remember(item.id) { mutableStateOf(item.day.toString()) }
        var editTime by remember(item.id) { mutableStateOf(item.time) }
        var editActivity by remember(item.id) { mutableStateOf(item.activity) }
        var editNote by remember(item.id) { mutableStateOf(item.note) }
        var editBooking by remember(item.id) { mutableStateOf(item.bookingNo) }
        var editRain by remember(item.id) { mutableStateOf(RainPlan.of(item)?.takeIf { !it.isSunny }?.activity.orEmpty()) }
        val rainShown = RainPlan.of(item)?.isSunny == true

        ExpressiveConfirmDialog(
            onDismissRequest = { editingItem = null },
            emoji = "calendar",
            title = { Text(strings.itinerary.editScheduleDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGlassTextField(
                            value = editDay,
                            onValueChange = { editDay = it.filter { c -> c.isDigit() }.take(2) },
                            keyboardOptions = NumberKeys,
                            label = { Text(strings.itinerary.scheduleDayLabel) },
                            singleLine = true,
                            modifier = Modifier.width(80.dp)
                        )
                        ExpressiveGlassTextField(
                            value = editTime,
                            onValueChange = { editTime = it },
                            keyboardOptions = NumberKeys,
                            label = { Text(strings.itinerary.scheduleTimeLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ExpressiveGlassTextField(
                        value = editActivity,
                        onValueChange = { editActivity = it },
                        label = { Text(strings.itinerary.scheduleTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_timeline_activity_input")
                    )
                    ExpressiveGlassTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text(strings.itinerary.scheduleNoteLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveGlassTextField(
                        value = editBooking,
                        onValueChange = { editBooking = it },
                        keyboardOptions = CodeKeys,
                        label = { SaidText("予約番号") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!rainShown) {
                        ExpressiveGlassTextField(
                            value = editRain,
                            onValueChange = { editRain = it },
                            label = { SaidText("雨のときの代わり（例：水族館）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_timeline_rain_input")
                        )
                    }
                }
            },
            confirmButton = {
                ExpressiveGradientButton(
                    text = strings.save,
                    onClick = {
                        controller.updateTimelineItem(
                            item.copy(
                                day = (editDay.toIntOrNull() ?: item.day).coerceIn(1, 99),
                                time = editTime,
                                activity = editActivity,
                                note = editNote,
                                bookingNo = editBooking.trim(),
                                rainPlan = if (rainShown) item.rainPlan else RainPlan.edited(item, editRain)
                            )
                        )
                        editingItem = null
                    },
                    modifier = Modifier.testTag("edit_timeline_save_button")
                )
            },
            dismissButton = {
                ExpressiveTonalButton(
                    text = strings.cancel,
                    onClick = { editingItem = null }
                )
            }
        )
    }
}

@Composable
private fun TimelineItemCard(
    item: TimelineItem,
    strings: AppStrings,
    v70: com.example.core.i18n.V70StringPack,
    dangerColor: Color,
    hasConflict: Boolean = false,
    indexInDay: Int = 0,
    dayItemCount: Int = 1,
    routeLegLabel: String? = null,
    lift: LiftedItem,
    modifier: Modifier,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveNextDay: () -> Unit,
    onSwapForRain: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Box(modifier, propagateMinConstraints = true) {
        LiquidGlassCard(
            cornerRadius = 24.dp,
            glowAccent = hasConflict,
            contentPadding = PaddingValues(14.dp),
            modifier = lift.item,
            onClick = onEdit
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .platformClickableCursor()
                        .then(lift.handle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.DragIndicator,
                        contentDescription = v70.dragReorderHint,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        ExpressiveBadgeChip("${strings.extra.itDayPickerFmt.fmt(item.day)} ${item.time}", selected = true)
                        if (item.isDone) ExpressiveBadgeChip("済", color = MaterialTheme.colorScheme.secondary)
                        if (hasConflict) {
                            ExpressiveBadgeChip(strings.extra.itTimeWarnBadge, glyph = "warn_amber", color = dangerColor, selected = true)
                        }
                        ExpressiveActionChip(
                            text = v70.moveNextDayBtn,
                            selected = false,
                            onClick = onMoveNextDay,
                            modifier = Modifier.testTag("timeline_move_next_day_${item.id}")
                        )
                    }
                    Text(item.activity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (item.note.isNotBlank()) {
                        Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (item.bookingNo.isNotBlank() || item.checkIn.isNotBlank()) {
                        SaidText(
                            listOfNotNull(
                                item.bookingNo.takeIf { it.isNotBlank() }?.let { "予約番号 $it" }, item.checkIn.takeIf { it.isNotBlank() }?.let { "チェックイン $it" }
                            ).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold
                        )
                    }
                    RainPlan.of(item)?.let { other ->
                        ExpressiveActionChip(
                            text = com.example.core.i18n.said(if (other.isSunny) "晴れの予定に戻す：${other.activity}" else "雨なら：${other.activity}"),
                            selected = other.isSunny,
                            onClick = onSwapForRain,
                            modifier = Modifier.testTag("timeline_rain_${item.id}")
                        )
                    }
                    if (!routeLegLabel.isNullOrBlank()) {
                        ExpressiveBadgeChip(
                            text = routeLegLabel,
                            glyph = "pin",
                            color = MaterialTheme.colorScheme.secondary,
                            selected = false
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveGlassIconButton(
                            onClick = onMoveUp,
                            enabled = indexInDay > 0,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(48.dp).testTag("timeline_move_up_${item.id}")
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = v70.moveUpDesc, tint = MaterialTheme.colorScheme.secondary)
                        }
                        ExpressiveGlassIconButton(
                            onClick = onMoveDown,
                            enabled = indexInDay < dayItemCount - 1,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(48.dp).testTag("timeline_move_down_${item.id}")
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = v70.moveDownDesc, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveGlassIconButton(
                            onClick = onEdit,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp).testTag("timeline_edit_${item.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = strings.itinerary.scheduleEditDesc, tint = MaterialTheme.colorScheme.primary)
                        }
                        ExpressiveGlassIconButton(
                            onClick = onDelete,
                            bursts = Bursts.CARD,
                            tint = dangerColor,
                            modifier = Modifier.size(48.dp).testTag("timeline_delete_${item.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = strings.itinerary.scheduleDeleteDesc, tint = dangerColor)
                        }
                    }
                }
            }
        }
        Box { lift.Necks() }
    }
}

/** How far the next stop of the same day is, and on foot how long; nobody walks from Osaka to Yokohama. */
private fun legLabel(from: TimelineItem, to: TimelineItem?, v70: com.example.core.i18n.V70StringPack): String? {
    if (to == null || to.day != from.day) return null
    val dist = TravelGeoMath.calculateDistanceKm(from.latitude ?: return null, from.longitude ?: return null, to.latitude ?: return null, to.longitude ?: return null)
    if (dist > WALK_KM) return v70.routeLegFmt.substringBefore('/').trim().fmt(dist)
    return v70.routeLegFmt.fmt(dist, ((dist / 4.0) * 60.0).roundToInt().coerceAtLeast(1))
}

private const val WALK_KM = 3.0
