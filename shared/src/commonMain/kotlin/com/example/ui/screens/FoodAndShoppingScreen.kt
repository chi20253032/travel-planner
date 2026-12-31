package com.example.ui.screens

import com.example.core.uikit.NumberKeys
import com.example.core.uikit.Bursts
import com.example.core.uikit.HeaderedScreen
import com.example.core.uikit.contentTop
import com.example.core.uikit.styledItem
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.uikit.OverflowWhenDone
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeAllergen
import com.example.core.i18n.localizeChecklistPreset
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeRegion
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.fmt
import com.example.core.platform.formatGrouped
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TripRow
import com.example.domain.MealGuard
import com.example.ui.features.DayChips
import com.example.ui.features.EditRowDialog
import com.example.ui.features.MEAL_TYPES
import com.example.domain.TripDay
import com.example.ui.navigation.ModalFeature
import com.example.domain.TripRoles
import com.example.ui.state.TravelPlannerController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodAndShoppingScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by controller.uiState.collectAsState()
    val nearbyPois by controller.nearbyPois.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Meals & Delivery, 1=Ekiben & Souvenirs, 2=Smart Packing
    val today = TripDay.current(state.activePlan, state.timeline) ?: 1
    var mealDay by remember(state.activePlan?.id, today) { mutableStateOf(today) }
    var editing by remember(state.activePlan?.id) { mutableStateOf<TripRow?>(null) }
    editing?.let { EditRowDialog(it, state, controller) { editing = null } }
    val meals = remember(state.foodPlans) { MealGuard.inOrder(state.foodPlans) }
    var restaurantInput by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("昼食") }
    var foodNote by remember { mutableStateOf("") }
    var mealTime by remember { mutableStateOf(MealGuard.usualTime(mealType)) }

    val selectedAllergens = remember { mutableStateListOf<String>() }
    val sevenAllergens = listOf("卵", "乳", "小麦", "そば", "落花生", "えび", "かに")
    var regionFilter by remember { mutableStateOf("すべて") }

    var newCheckItem by remember { mutableStateOf("") }
    var packingFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Unchecked, 2=Checked
    var packingPerson by remember { mutableStateOf("") }
    val localizedGourmets = remember(strings.language) {
        CatalogTranslationsC.localizedRegionalGourmets(strings.language)
    }

    HeaderedScreen(modifier, header = {
                ExpressiveSegmentedGroup(
                    options = listOf(
                        strings.extra.foodSubMeals,
                        strings.extra.foodSubGourmet,
                        strings.extra.foodSubPacking
                    ),
                    selectedIndex = subTab,
                    onSelect = { subTab = it }
                )
            }) {

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.fillMaxSize(),
                label = "food_goods_subtab"
            ) { tab ->
                when (tab) {
                    0 -> {
                        val mealsScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = mealsScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item(key = "food_meal_guard") {
                            com.example.ui.features.MealGuardCard(controller = controller)
                        }
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.food.mealPlanTitle,
                                    subtitle = strings.food.mealAllergyHint,
                                    emoji = "food_bento"
                                ) {
                                    val reservedCount = state.foodPlans.count { it.isReserved }
                                    ExpressiveBadgeChip(
                                        text = strings.extra.foodReservedRatioFmt.fmt(reservedCount, state.foodPlans.size),
                                        color = if (state.foodPlans.isNotEmpty() && reservedCount == state.foodPlans.size) tokens.successColor else MaterialTheme.colorScheme.primary,
                                        selected = state.foodPlans.isNotEmpty()
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sevenAllergens.forEach { al ->
                                        val isPicked = selectedAllergens.contains(al)
                                        ExpressiveBadgeChip(
                                            text = strings.localizeAllergen(al),
                                            glyph = if (isPicked) "warn_amber" else null,
                                            color = tokens.warningColor,
                                            selected = isPicked,
                                            onClick = {
                                                if (isPicked) selectedAllergens.remove(al)
                                                else selectedAllergens.add(al)
                                            }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = restaurantInput,
                                        onValueChange = { restaurantInput = it },
                                        label = { Text(strings.food.mealVenueHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("food_restaurant_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = strings.itinerary.addBtn,
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (restaurantInput.isNotBlank()) {
                                                val localizedAl = selectedAllergens.joinToString(", ") { strings.localizeAllergen(it) }
                                                val noteWithAllergen = buildString {
                                                    if (foodNote.isNotBlank()) append(foodNote)
                                                    if (selectedAllergens.isNotEmpty()) {
                                                        if (isNotEmpty()) append(" / ")
                                                        append(strings.food.mealAllergyPrefixFmt.fmt(localizedAl))
                                                    }
                                                }
                                                controller.addFoodPlan(mealDay, mealType, restaurantInput, mealTime, false, noteWithAllergen, 0L)
                                                restaurantInput = ""
                                                foodNote = ""
                                            } else {
                                                controller.showToast(strings.food.toastEnterVenue)
                                            }
                                        },
                                        modifier = Modifier.testTag("food_add_button")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveSegmentedGroup(
                                    options = MEAL_TYPES.map { strings.localizeMealType(it) },
                                    selectedIndex = MEAL_TYPES.indexOf(mealType).coerceAtLeast(0),
                                    onSelect = {
                                        // The usual hour goes with the meal, unless another one was typed.
                                        if (mealTime == MealGuard.usualTime(mealType)) mealTime = MealGuard.usualTime(MEAL_TYPES[it])
                                        mealType = MEAL_TYPES[it]
                                    },
                                    scrollable = false
                                )
                                Spacer(Modifier.height(8.dp))
                                DayChips(state, mealDay, "food_day") { mealDay = it }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = mealTime,
                                        onValueChange = { mealTime = it },
                                        keyboardOptions = NumberKeys,
                                        label = { Text(strings.itinerary.scheduleTimeLabel) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("food_time_input")
                                    )
                                    ExpressiveGlassTextField(
                                        value = foodNote,
                                        onValueChange = { foodNote = it },
                                        label = { Text(strings.food.mealMenuHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1.6f)
                                    )
                                }
                            }
                        }

                        // Real Delivery & Restaurant Search Launchers
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.extra.foodDeliveryHubTitle,
                                    subtitle = strings.extra.foodDeliverySub,
                                    emoji = "travel_car"
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveTonalButton(
                                        text = strings.extra.foodFetchNearbyBtn,
                                        icon = Icons.Default.Search,
                                        onClick = { controller.searchNearbyPois("food") }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.extra.foodOpenUberBtn,
                                        icon = Icons.Default.OpenInBrowser,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("Uber Eats", "https://www.ubereats.com/jp")) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.extra.foodOpenDemaekanBtn,
                                        icon = Icons.Default.OpenInBrowser,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("Demae-can", "https://demae-can.com/")) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.extra.foodSearchTabelogBtn,
                                        icon = Icons.Default.Restaurant,
                                        onClick = { onOpenModal(ModalFeature.InAppBrowser("Tabelog", "https://tabelog.com/")) }
                                    )
                                }

                                if (nearbyPois.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    nearbyPois.take(4).forEach { poi ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(poi.name, style = MaterialTheme.typography.titleSmall)
                                                Text((if (poi.metres >= 0) "${com.example.domain.NearbyPlaces.away(poi.metres)} · " else "") + poi.addressOrNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            ExpressiveActionChip(strings.extra.foodAddToScheduleShort, glyph = "pin", onClick = {
                                                controller.addFoodPlan(mealDay, mealType, poi.name, mealTime, false, poi.addressOrNote, 0L)
                                                controller.showToast(strings.services.toastSpotSavedFmt.fmt(poi.name))
                                            })
                                        }
                                    }
                                }
                            }
                        }

                        if (state.foodPlans.isEmpty()) {
                            item(key = "food_empty") {
                                ExpressiveEmptyState(
                                    glyph = "food_bento",
                                    title = strings.food.emptyMealsTitle,
                                    subtitle = strings.food.emptyMealsSub,
                                    actionLabel = strings.extra.foodFetchNearbyBtn,
                                    onAction = { controller.searchNearbyPois("food") }
                                )
                            }
                        } else if (isWide) {
                            items(meals.chunked(2), key = { pair -> pair.joinToString("_") { "fd_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().then(styledItem()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { food ->
                                        FoodPlanItemCard(
                                            food = food,
                                            strings = strings,
                                            onToggle = { controller.toggleFoodReserved(food) },
                                            onEdit = { editing = food },
                                            onDelete = { controller.deleteFoodPlan(food) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(meals, key = { "food_${it.id}" }) { food ->
                                FoodPlanItemCard(
                                    food = food,
                                    strings = strings,
                                    onToggle = { controller.toggleFoodReserved(food) },
                                    onEdit = { editing = food },
                                    onDelete = { controller.deleteFoodPlan(food) },
                                    modifier = styledItem()
                                )
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = mealsScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    1 -> {
                        val gourmetScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = gourmetScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.food.localGourmetTitle,
                                    subtitle = strings.food.localGourmetSub,
                                    emoji = "food_bento"
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("すべて", "関東・箱根", "関西・京都", "北海道・東北").forEach { reg ->
                                        ExpressiveBadgeChip(strings.localizeRegion(reg), selected = regionFilter == reg, onClick = { regionFilter = reg })
                                    }
                                }
                            }
                        }

                        val filtered = localizedGourmets.filter {
                            (regionFilter == "すべて" || it.region == regionFilter) &&
                                selectedAllergens.none { al -> it.allergens.contains(al) }
                        }

                        if (isWide) {
                            items(filtered.chunked(2), key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().then(styledItem()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { item ->
                                        RegionalGourmetCard(
                                            item = item,
                                            strings = strings,
                                            onAdd = {
                                                controller.addFoodPlan(today, "昼食", item.name, "", false, item.stationOrSpot, item.priceYen.toLong())
                                                controller.showToast(strings.services.toastSpotSavedFmt.fmt(item.name))
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                RegionalGourmetCard(
                                    item = item,
                                    strings = strings,
                                    onAdd = {
                                        controller.addFoodPlan(today, "昼食", item.name, "", false, item.stationOrSpot, item.priceYen.toLong())
                                        controller.showToast(strings.services.toastSpotSavedFmt.fmt(item.name))
                                    },
                                    modifier = styledItem()
                                )
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = gourmetScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    else -> {
                        val packScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = packScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
                            ) {
                        item {
                            val done = state.checklist.count { it.isChecked }
                            val total = state.checklist.size.coerceAtLeast(1)
                            val pct = if (state.checklist.isNotEmpty()) (done * 100 / state.checklist.size) else 0
                            OverflowWhenDone(state.checklist.isNotEmpty() && done == state.checklist.size, tokens.successColor, 28.dp) { LiquidGlassCard(cornerRadius = 28.dp, strong = true) {
                                ExpressiveSectionHeader(
                                    title = strings.itinerary.packingTitle,
                                    subtitle = strings.itinerary.packingCompletedFmt.fmt(done, state.checklist.size),
                                    emoji = "backpack"
                                ) {
                                    AnimatedCounterText(
                                        targetValue = pct,
                                        suffix = "%",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (pct == 100 && state.checklist.isNotEmpty()) tokens.successColor else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveWaveProgressBar(progress = done.toFloat() / total)
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExpressiveBadgeChip(strings.extra.foodFilterAllFmt.fmt(state.checklist.size), selected = packingFilter == 0, onClick = { packingFilter = 0 })
                                    ExpressiveBadgeChip(strings.extra.foodFilterUncheckedFmt.fmt(state.checklist.size - done), color = tokens.warningColor, selected = packingFilter == 1, onClick = { packingFilter = 1 })
                                    ExpressiveBadgeChip(strings.extra.foodFilterCheckedFmt.fmt(done), color = tokens.successColor, selected = packingFilter == 2, onClick = { packingFilter = 2 })
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val addThing: () -> Unit = {
                                        if (newCheckItem.isNotBlank()) {
                                            controller.addChecklistItem(newCheckItem)
                                            newCheckItem = ""
                                        } else {
                                            controller.showToast(strings.itinerary.toastEnterItemName)
                                        }
                                    }
                                    ExpressiveGlassTextField(
                                        value = newCheckItem,
                                        onValueChange = { newCheckItem = it },
                                        onEnter = addThing,
                                        label = { Text(strings.itinerary.packingNameHint) },
                                        singleLine = true,
                                        shape = styleShape(18.dp),
                                        modifier = Modifier.weight(1f).testTag("checklist_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = strings.itinerary.addBtn,
                                        icon = Icons.Default.Add,
                                        onClick = addThing,
                                        modifier = Modifier.testTag("checklist_add_button")
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(strings.extra.foodPresetQuickLabel, style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("乳幼児", "温泉", "花火・夏", "基本セット").forEach { preset ->
                                        ExpressiveTonalButton(
                                            text = "+ ${strings.localizeChecklistPreset(preset)}",
                                            onClick = { controller.generateSmartChecklistTemplate(preset) }
                                        )
                                    }
                                }
                            } }
                        }

                        val people = state.members.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
                        val roles = TripRoles.byPerson(state.checklist)
                        if (roles.isNotEmpty()) {
                            item(key = "chk_roles") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.testTag("packing_people")
                                ) {
                                    roles.forEach { (person, things) ->
                                        ExpressiveBadgeChip(
                                            com.example.core.i18n.said("${person}の分 あと${things.count { !it.isChecked }}件"), selected = person == packingPerson,
                                            onClick = { packingPerson = if (person == packingPerson) "" else person },
                                            modifier = Modifier.testTag("packing_person_$person")
                                        )
                                    }
                                }
                            }
                        }
                        // The person may have been taken off everything meanwhile.
                        val onlyFor = packingPerson.takeIf { chosen -> roles.any { it.first == chosen } }
                        val displayedChecklist = state.checklist.filter {
                            (onlyFor == null || it.assignee.trim() == onlyFor) && when (packingFilter) {
                                1 -> !it.isChecked
                                2 -> it.isChecked
                                else -> true
                            }
                        }

                        if (displayedChecklist.isEmpty()) {
                            item(key = "chk_empty") {
                                ExpressiveEmptyState(
                                    glyph = "backpack",
                                    title = if (packingFilter == 0) strings.itinerary.emptyPackingTitle else com.example.core.i18n.said("この条件の持ち物はありません"),
                                    subtitle = if (packingFilter == 0) strings.itinerary.emptyPackingSub else com.example.core.i18n.said("ほかの持ち物は「すべて」で見られます"),
                                    actionLabel = if (packingFilter == 0) "+ ${strings.localizeChecklistPreset("基本セット")}" else com.example.core.i18n.said("すべて表示"),
                                    onAction = { if (packingFilter == 0) controller.generateSmartChecklistTemplate("基本セット") else packingFilter = 0 }
                                )
                            }
                        } else if (isWide) {
                            items(displayedChecklist.chunked(2), key = { pair -> pair.joinToString("_") { "c_${it.id}" } }) { pair ->
                                Row(modifier = Modifier.fillMaxWidth().then(styledItem()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { item ->
                                        ChecklistItemCard(
                                            item = item,
                                            people = people,
                                            onAssign = { controller.assignChecklistItem(item, it) },
                                            strings = strings,
                                            onToggle = { controller.toggleChecklistItem(item) },
                                            onEdit = { editing = item },
                                            onDelete = { controller.deleteChecklistItem(item) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(displayedChecklist, key = { "chk_${it.id}" }) { item ->
                                ChecklistItemCard(
                                    item = item,
                                    people = people,
                                    onAssign = { controller.assignChecklistItem(item, it) },
                                    strings = strings,
                                    onToggle = { controller.toggleChecklistItem(item) },
                                    onEdit = { editing = item },
                                    onDelete = { controller.deleteChecklistItem(item) },
                                    modifier = styledItem()
                                )
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = packScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodPlanItemCard(
    food: FoodPlan,
    strings: AppStrings,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExpressiveBadgeChip("${strings.extra.itDayPickerFmt.fmt(food.day)} ${strings.localizeMealType(food.mealType)} ${food.time}".trim(), selected = true)
                    ExpressiveBadgeChip(
                        if (food.isReserved) strings.extra.foodReservedChip else strings.extra.foodUnreservedChip,
                        color = if (food.isReserved) tokens.successColor else tokens.warningColor
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(food.restaurantName, style = MaterialTheme.typography.titleMedium)
                if (food.note.isNotBlank()) {
                    Text(food.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ExpressiveGlassIconButton(onClick = onEdit, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp).testTag("food_edit_${food.id}")) {
                Icon(Icons.Default.Edit, contentDescription = strings.extra.homeEditBtn, tint = MaterialTheme.colorScheme.primary)
            }
            ExpressiveGlassIconButton(onClick = onDelete, bursts = Bursts.CARD, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.food.deleteMealDesc, tint = tokens.dangerColor)
            }
        }
    }
}

@Composable
private fun RegionalGourmetCard(
    item: com.example.data.catalog.RegionalSouvenirGourmet,
    strings: AppStrings,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(cornerRadius = 24.dp, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveBadgeChip("${item.category} | ${strings.localizeRegion(item.region)}", glyph = "food_bento", selected = true, modifier = Modifier.weight(1f, fill = false))
            Text("¥${item.priceYen.formatGrouped()}", softWrap = false, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        Text(item.name, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CustomGlyphIcon(glyph = "pin", size = 14.dp)
            Text("${item.stationOrSpot} ｜ ${strings.extra.foodShelfLifeDaysFmt.fmt(item.shelfLifeDays)}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(4.dp))
        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val localizedAllergens = item.allergens.joinToString(", ") { strings.localizeAllergen(it) }
            Text(strings.extra.foodAllergenFmt.fmt(localizedAllergens), modifier = Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.labelSmall, color = tokens.warningColor)
            ExpressiveTonalButton(text = strings.extra.foodAddToPlanBtn, onClick = onAdd)
        }
    }
}

@Composable
private fun ChecklistItemCard(
    item: ChecklistItem,
    people: List<String>,
    strings: AppStrings,
    onAssign: (String) -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (item.isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = strings.extra.foodToggleCheckDesc,
                    tint = if (item.isChecked) tokens.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                    color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (people.size > 1 || item.assignee.isNotBlank()) {
                    // Each tap goes to the next person, and after the last one back to nobody.
                    val next = (people + "").let { all -> all[(all.indexOf(item.assignee.trim()) + 1) % all.size] }
                    ExpressiveActionChip(
                        text = item.assignee.ifBlank { com.example.core.i18n.said("担当") }, selected = item.assignee.isNotBlank(),
                        onClick = { onAssign(next) }, modifier = Modifier.testTag("packing_assign_${item.id}")
                    )
                }
                }
            }
            ExpressiveGlassIconButton(onClick = onEdit, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp).testTag("packing_edit_${item.id}")) {
                Icon(Icons.Default.Edit, contentDescription = strings.extra.homeEditBtn, tint = MaterialTheme.colorScheme.primary)
            }
            ExpressiveGlassIconButton(onClick = onDelete, bursts = Bursts.CARD, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.home.deleteDesc, tint = tokens.dangerColor)
            }
        }
    }
}
