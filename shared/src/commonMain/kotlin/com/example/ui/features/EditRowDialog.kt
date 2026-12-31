package com.example.ui.features

import com.example.domain.TripDates
import com.example.core.uikit.DecimalKeys
import com.example.core.uikit.NumberKeys
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeRole
import com.example.core.i18n.localizeWishCategory
import com.example.core.i18n.said
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.data.catalog.ChildHealthPassport
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.TripRow
import com.example.data.models.WishPlace
import com.example.domain.Settlement
import com.example.domain.TripDay
import com.example.domain.TripRoles
import com.example.ui.state.TravelPlannerController
import com.example.ui.state.TravelUiState

internal val MEAL_TYPES = listOf("朝食", "昼食", "夕食", "おやつ")
internal val EXPENSE_CATEGORIES = listOf("飲食", "交通", "宿泊", "観光", "お土産", "その他")
internal val WISH_CATEGORIES = listOf("観光", "グルメ", "温泉", "体験")
internal val MEMBER_ROLES = listOf("パパ", "ママ", "子ども", "祖父母", "友人")

/** What was entered before, open to be put right: an expense, a meal, a place to go or a thing to pack. */
@Composable
fun EditRowDialog(row: TripRow, state: TravelUiState, controller: TravelPlannerController, onDone: () -> Unit) {
    when (row) {
        is ExpenseRecord -> ExpenseEdit(row, state, controller, onDone)
        is FoodPlan -> FoodEdit(row, state, controller, onDone)
        is WishPlace -> WishEdit(row, controller, onDone)
        is ChecklistItem -> PackingEdit(row, state, controller, onDone)
        else -> Unit
    }
}

@Composable
private fun EditShell(title: String, glyph: String, ready: Boolean, onSave: () -> Unit, onDone: () -> Unit, content: @Composable () -> Unit) {
    val strings = LocalAppStrings.current
    ExpressiveConfirmDialog(
        onDismissRequest = onDone,
        emoji = glyph,
        title = { Text(said(title)) },
        modifier = Modifier.testTag("edit_row_dialog"),
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        },
        confirmButton = {
            ExpressiveGradientButton(
                text = strings.save, enabled = ready, onClick = { onSave(); onDone() }, modifier = Modifier.testTag("edit_row_save")
            )
        },
        dismissButton = { ExpressiveTonalButton(text = strings.cancel, onClick = onDone) }
    )
}

@Composable
private fun Field(value: String, label: String, tag: String, keys: KeyboardOptions = KeyboardOptions.Default, onChange: (String) -> Unit) = ExpressiveGlassTextField(
    keyboardOptions = keys, value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag(tag)
)

/** Chips of which one or, with an empty [chosen], none is on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceChips(title: String, options: List<Pair<String, String>>, chosen: (String) -> Boolean, tag: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(said(title), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (key, label) ->
                ExpressiveBadgeChip(text = label, selected = chosen(key), onClick = { onPick(key) }, modifier = Modifier.testTag("${tag}_$key"))
            }
        }
    }
}

/** On which day of the trip. Not shown when there is only one. */
@Composable
internal fun DayChips(state: TravelUiState, day: Int, tag: String, onPick: (Int) -> Unit) {
    val strings = LocalAppStrings.current
    val days = maxOf(state.activePlan?.let { TripDay.length(it, state.timeline) } ?: 1, day)
    if (days > 1) ChoiceChips(
        "何日目", (1..days).map { "$it" to strings.itinerary.dayLabelFmt.fmt(it) }, { it == "$day" }, tag
    ) { onPick(it.toInt()) }
}

@Composable
private fun ExpenseEdit(row: ExpenseRecord, state: TravelUiState, controller: TravelPlannerController, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    var title by remember(row.id) { mutableStateOf(row.title) }
    var amount by remember(row.id) { mutableStateOf(row.amount.toString()) }
    var date by remember(row.id) { mutableStateOf(row.date) }
    var paidBy by remember(row.id) { mutableStateOf(row.paidByMember) }
    var category by remember(row.id) { mutableStateOf(row.category) }
    var among by remember(row.id) { mutableStateOf(Settlement.namesOf(row.splitForMembers).toSet()) }
    // Someone who has left the list since still counts here.
    val people = (state.members.map { it.name.trim() } + row.paidByMember.trim() + Settlement.namesOf(row.splitForMembers)).filter { it.isNotEmpty() }.distinct()
    val yen = amount.toLongOrNull() ?: 0L
    EditShell("記録した出費を直す", "coin", title.isNotBlank() && yen > 0L, {
        controller.updateExpense(row, row.copy(
            title = title.trim(), amount = yen, date = TripDates.tidy(date), paidByMember = paidBy, category = category,
            splitForMembers = among.joinToString(",").ifEmpty { "全員" }
        ))
    }, onDone) {
        Field(title, strings.wallet.expenseTitleHint, "edit_expense_title") { title = it }
        Field(amount, strings.wallet.expenseAmountHint, "edit_expense_amount", NumberKeys) { text -> amount = text.filter { it.isDigit() }.take(12) }
        Field(date, said("日付（例：2027-05-02）"), "edit_expense_date", NumberKeys) { date = it }
        ChoiceChips(strings.wallet.paidByLabel, people.map { it to it }, { it == paidBy.trim() }, "edit_paid") { paidBy = it }
        ChoiceChips("種類", (EXPENSE_CATEGORIES + category).distinct().map { it to strings.localizeExpenseCategory(it) }, { it == category }, "edit_category") { category = it }
        if (people.size > 1) ChoiceChips(
            "だれの分", listOf("" to said("全員")) + people.map { it to it }, { if (it.isEmpty()) among.isEmpty() else it in among }, "edit_split"
        ) { among = if (it.isEmpty()) emptySet() else if (it in among) among - it else among + it }
    }
}

@Composable
private fun FoodEdit(row: FoodPlan, state: TravelUiState, controller: TravelPlannerController, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    var name by remember(row.id) { mutableStateOf(row.restaurantName) }
    var day by remember(row.id) { mutableStateOf(row.day) }
    var time by remember(row.id) { mutableStateOf(row.time) }
    var meal by remember(row.id) { mutableStateOf(row.mealType) }
    var note by remember(row.id) { mutableStateOf(row.note) }
    var cost by remember(row.id) { mutableStateOf(if (row.cost > 0) row.cost.toString() else "") }
    EditShell("食事の予定を直す", "food_bento", name.isNotBlank(), {
        controller.updateFoodPlan(row, row.copy(
            restaurantName = name.trim(), day = day, time = time.trim(), mealType = meal, note = note.trim(), cost = cost.toLongOrNull() ?: 0L
        ))
    }, onDone) {
        Field(name, strings.food.mealVenueHint, "edit_food_name") { name = it }
        DayChips(state, day, "edit_food_day") { day = it }
        ExpressiveSegmentedGroup(
            options = MEAL_TYPES.map { strings.localizeMealType(it) }, selectedIndex = MEAL_TYPES.indexOf(meal).coerceAtLeast(0),
            onSelect = { meal = MEAL_TYPES[it] }, scrollable = false
        )
        Field(time, strings.itinerary.scheduleTimeLabel, "edit_food_time", NumberKeys) { time = it }
        Field(note, strings.food.mealMenuHint, "edit_food_note") { note = it }
        Field(cost, strings.wallet.expenseAmountHint, "edit_food_cost", NumberKeys) { text -> cost = text.filter { it.isDigit() }.take(9) }
    }
}

@Composable
internal fun WishEdit(row: WishPlace, controller: TravelPlannerController, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    var name by remember(row.id) { mutableStateOf(row.name) }
    var category by remember(row.id) { mutableStateOf(row.category) }
    var note by remember(row.id) { mutableStateOf(row.note) }
    EditShell("行きたい場所を直す", "pin", name.isNotBlank(), {
        controller.updateWishPlace(row, row.copy(name = name.trim(), category = category, note = note.trim()))
    }, onDone) {
        Field(name, strings.extra.homeAddSpotTitleHint, "edit_wish_name") { name = it }
        ExpressiveSegmentedGroup(
            options = WISH_CATEGORIES.map { strings.localizeWishCategory(it) }, selectedIndex = WISH_CATEGORIES.indexOf(category).coerceAtLeast(0),
            onSelect = { category = WISH_CATEGORIES[it] }, scrollable = false
        )
        Field(note, strings.itinerary.scheduleNoteLabel, "edit_wish_note") { note = it }
    }
}

@Composable
private fun PackingEdit(row: ChecklistItem, state: TravelUiState, controller: TravelPlannerController, onDone: () -> Unit) {
    var name by remember(row.id) { mutableStateOf(row.name) }
    var person by remember(row.id) { mutableStateOf(row.assignee.trim()) }
    val people = (state.members.map { it.name.trim() } + row.assignee.trim()).filter { it.isNotEmpty() }.distinct()
    EditShell("持ち物を直す", "backpack", name.isNotBlank(), {
        controller.updateChecklistItem(row, row.copy(name = name.trim(), assignee = person))
    }, onDone) {
        Field(name, said("持ち物の名前"), "edit_packing_name") { name = it }
        if (people.isNotEmpty()) ChoiceChips("担当", listOf("" to said("決めない")) + people.map { it to it }, { it == person }, "edit_packing_person") { person = it }
    }
}

/** A new name is taken over wherever the old one stands: in expenses, packing lists and rooms. */
@Composable
fun EditMemberDialog(member: Member, controller: TravelPlannerController, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    var name by remember(member.code) { mutableStateOf(member.name) }
    var role by remember(member.code) { mutableStateOf(member.role) }
    EditShell("メンバーを直す", "avatar_family", name.isNotBlank(), { controller.updateMember(member, name.trim(), role) }, onDone) {
        Field(name, strings.care.memberNameHint, "edit_member_name") { name = it }
        ChoiceChips("続柄", (MEMBER_ROLES + role).distinct().map { it to strings.localizeRole(it) }, { it == role }, "edit_member_role") { role = it }
    }
}

/** Puts whoever uses the app into the family, when they are not there yet. */
@Composable
internal fun AddMyselfButton(state: TravelUiState, controller: TravelPlannerController) {
    val me = TripRoles.missing(state.activeAccount, state.members) ?: return
    ExpressiveTonalButton(
        text = said("自分（${me.username}）もメンバーに入れる"), icon = Icons.Default.Add,
        onClick = { controller.addMember(me.username, me.familyRole, me.avatarEmoji, "#4F46E5") }, modifier = Modifier.fillMaxWidth().testTag("add_myself")
    )
}

/** What a doctor would ask about a child. A new one when there is no [passport]. */
@Composable
fun EditPassportDialog(passport: ChildHealthPassport?, controller: TravelPlannerController, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    var name by remember(passport) { mutableStateOf(passport?.memberName.orEmpty()) }
    var age by remember(passport) { mutableStateOf(passport?.ageLabel.orEmpty()) }
    var weight by remember(passport) { mutableStateOf(passport?.weightKg?.formatDecimal(1).orEmpty()) }
    var normal by remember(passport) { mutableStateOf((passport?.normalTempC ?: 36.6f).formatDecimal(1)) }
    var medicine by remember(passport) { mutableStateOf(passport?.regularMedications.orEmpty()) }
    var allergies by remember(passport) { mutableStateOf(passport?.allergiesNote.orEmpty()) }
    var sick by remember(passport) { mutableStateOf(passport?.motionSicknessProne ?: false) }
    fun number(text: String) = text.map { if (it in '０'..'９') '0' + (it - '０') else if (it == '．' || it == ',') '.' else it }.joinToString("").toFloatOrNull()
    EditShell(if (passport == null) "お子さまの健康メモを足す" else "お子さまの健康メモを直す", "baby", name.isNotBlank(), {
        val usual = number(normal)?.coerceIn(34f, 42.5f) ?: 36.6f
        controller.saveChildPassport(passport, ChildHealthPassport(
            memberName = name.trim(), ageLabel = age.trim(), weightKg = number(weight)?.coerceIn(0f, 200f) ?: 0f, normalTempC = usual,
            latestTempC = passport?.latestTempC ?: usual, regularMedications = medicine.trim(), allergiesNote = allergies.trim(), motionSicknessProne = sick
        ))
    }, onDone) {
        Field(name, strings.care.memberNameHint, "passport_name") { name = it }
        Field(age, said("年齢（例：8歳）"), "passport_age") { age = it }
        Field(weight, said("体重（kg）"), "passport_weight", DecimalKeys) { weight = it }
        Field(normal, said("ふだんの体温（℃）"), "passport_normal", DecimalKeys) { normal = it }
        Field(medicine, said("飲んでいる薬"), "passport_medicine") { medicine = it }
        Field(allergies, said("アレルギー"), "passport_allergies") { allergies = it }
        ExpressiveBadgeChip(text = said("乗り物に酔いやすい"), selected = sick, onClick = { sick = !sick }, modifier = Modifier.testTag("passport_sick"))
        if (passport != null) ExpressiveTonalButton(text = said("このメモを消す"), onClick = { controller.saveChildPassport(passport, null); onDone() }, modifier = Modifier.testTag("passport_delete"))
    }
}
