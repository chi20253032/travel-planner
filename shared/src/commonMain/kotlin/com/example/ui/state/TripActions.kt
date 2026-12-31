package com.example.ui.state

import com.example.domain.homeOf
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformCurrentYear
import com.example.core.platform.platformUuid
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.catalog.ChildHealthPassport
import com.example.data.catalog.TimeCapsuleEntry
import com.example.data.models.Member
import com.example.data.models.SettlementPayment
import com.example.domain.AiChange
import com.example.domain.Settlement
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.TripRow
import com.example.data.models.TripRows
import com.example.data.models.WishPlace
import com.example.domain.EarlierTrip
import com.example.domain.GlobalSearchEngine
import com.example.domain.GlobalSearchHit
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripDates
import com.example.domain.TripDay
import com.example.domain.TripDelay
import com.example.domain.TripDuplicates
import com.example.domain.TripIcs
import com.example.domain.TripModeEngine
import com.example.domain.TripStore
import com.example.domain.CopyFolder
import com.example.domain.RainPlan
import com.example.domain.SavedCopy
import com.example.domain.TripCopies
import com.example.domain.TripCopy
import com.example.core.platform.platformFormatIntGrouped
import com.example.domain.TripRoles
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.example.domain.current
import com.example.service.AiActionProposal
import com.example.service.CloudShareCodeManager
import com.example.service.OsmPoiResult
import com.example.service.PlanScriptDryRunReport
import com.example.service.PlanScriptEngine
import com.example.service.PlanScriptSnapshot
import com.example.service.RemoteSeasonalSpot
import com.example.service.RemoteTemplateBlueprint
import com.example.service.shiori.ShioriTripSnapshot

/** A row that was just deleted, and what was said about it. */
data class DeletedRow(val row: TripRow, val shared: Boolean, val message: String)

/** What an app has to offer so that [TripActions] can work on its trips. */
interface TripDesk {
    /** The trip on screen, or null when there is none. */
    fun activeTripId(): Int?

    /** Who is using this device. */
    fun actorName(): String

    /**
     * Runs [work] on the saved trips as one step, after the edits before it, and then tells the family, the
     * notifications and the backup. [work] says whether it changed anything. Things that are only [shared] with the
     * user's own backup (chat, stamps, photos) are not sent to the family.
     */
    fun edit(travelId: Int, shared: Boolean = true, feel: String? = "TICK", work: suspend TripStore.() -> Boolean)

    /** Reads the saved trips. */
    suspend fun <T> look(work: suspend TripStore.(List<TravelPlan>) -> T): T

    /** Runs something slow, such as working with files, away from the screen. */
    fun inBackground(work: suspend () -> Unit)

    val copies: CopyFolder
    val savedCopies: MutableStateFlow<List<SavedCopy>>
    val deleted: MutableStateFlow<DeletedRow?>

    suspend fun rememberForUndo(travelId: Int, timeline: List<TimelineItem>)
    suspend fun takeUndo(travelId: Int, timeline: List<TimelineItem>): List<TimelineItem>?
    suspend fun takeRedo(travelId: Int, timeline: List<TimelineItem>): List<TimelineItem>?
}

/** Everything a user does to a trip that is the same on the phone and on the computer. */
interface TripActions : TravelPlannerController {
    val desk: TripDesk

    private val language: AppLanguage get() = AppLanguage.fromCode(uiState.value.prefs.appLanguageCode)
    private val strings: AppStrings get() = AppLocalization.stringsFor(language)

    private fun activeTripOrToast(): Int? =
        desk.activeTripId().also { if (it == null) showToast(strings.services.toastNeedPlanFirst) }

    /** Edits the itinerary so that it can be undone. [change] returns null to leave it as it is. */
    private fun editTimeline(travelId: Int, feel: String = "TICK", change: suspend TripStore.(List<TimelineItem>) -> List<TimelineItem>?) =
        desk.edit(travelId, feel = feel) {
            val before = rows(TripRows.TIMELINE, travelId)
            val after = change(before)?.takeIf { it != before } ?: return@edit false
            desk.rememberForUndo(travelId, before)
            setTimeline(travelId, after)
            true
        }

    private fun <T : TripRow> change(kind: TripRows<T>, row: T, with: (T) -> T) = desk.edit(row.travelId) {
        val saved = current(kind, row) ?: return@edit false
        put(with(saved))
        true
    }

    private fun <T : TripRow> remove(kind: TripRows<T>, row: T, shared: Boolean = true) =
        desk.edit(row.travelId, shared, feel = null) {
            // Only the row that was pressed: a second press must not take away another one that says the same.
            val saved = rows(kind, row.travelId).find { it.id == row.id } ?: return@edit false
            delete(saved)
            offerBack(saved, shared)
            true
        }

    /** One slip of a finger takes a row away, so the message about it can bring it back. */
    private fun offerBack(row: TripRow, shared: Boolean) {
        val name = when (row) {
            is TimelineItem -> row.activity
            is ChecklistItem -> row.name
            is FoodPlan -> row.restaurantName
            is WishPlace -> row.name
            is StickyNote -> row.content
            is RoomAllocation -> row.roomNumber
            is ExpenseRecord -> row.title
            is TravelStamp -> row.title
            else -> ""
        }.trim().replace('\n', ' ').let { if (it.length > 24) it.take(23) + "…" else it }
        val message = com.example.core.i18n.SaidText.say(if (name.isEmpty()) "消しました" else "「$name」を消しました", language)
        desk.deleted.value = DeletedRow(row, shared, message)
        showToast(message)
    }

    override val deletedRow: StateFlow<DeletedRow?> get() = desk.deleted

    override fun bringBackDeleted() {
        val gone = desk.deleted.value ?: return
        desk.deleted.value = null
        desk.edit(gone.row.travelId, gone.shared) {
            put(gone.row)
            true
        }
    }

    private fun <T : TripRow> rewrite(kind: TripRows<T>, original: T, updated: T) = desk.edit(original.travelId, feel = "SUCCESS") {
        // Removed by the family while it was being edited: what the user just wrote is kept.
        val id = current(kind, original)?.id ?: 0
        put(with(kind) { updated.withIds(id, original.travelId) })
        true
    }

    /** Adds a row, and says so when the trip has it already. */
    private suspend fun TripStore.addOrSay(name: String, add: suspend TripStore.() -> Boolean): Boolean =
        add().also { if (!it) showToast(strings.services.toastAiDuplicateSingleFmt.fmt(name.trim())) }

    // Itinerary

    override fun addTimelineItem(day: Int, time: String, activity: String, note: String) {
        if (activity.isBlank()) return showToast(strings.services.toastEnterActivityTitle)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId) {
            val before = rows(TripRows.TIMELINE, travelId)
            val item = TimelineItem(
                travelId = travelId, day = day.coerceIn(1, 99), time = TripAnalyticsEngine.tidyTime(time).ifEmpty { "10:00" },
                activity = activity.trim(), note = note.trim()
            )
            addOrSay(activity) { TripDuplicates.add(this, item) }.also { if (it) desk.rememberForUndo(travelId, before) }
        }
    }

    override fun updateTimelineItem(updated: TimelineItem) {
        if (updated.activity.isBlank()) return showToast(strings.services.toastEnterActivityTitle)
        val travelId = updated.travelId.takeIf { it > 0 } ?: desk.activeTripId() ?: return
        val s = strings
        desk.edit(travelId) {
            val before = rows(TripRows.TIMELINE, travelId)
            val fixed = updated.copy(
                travelId = travelId, day = updated.day.coerceIn(1, 99), time = TripAnalyticsEngine.tidyTime(updated.time),
                checkIn = TripAnalyticsEngine.tidyTime(updated.checkIn), activity = updated.activity.trim(), note = updated.note.trim()
            )
            val saved = current(TripRows.TIMELINE, fixed)
            desk.rememberForUndo(travelId, before)
            // Removed by the family while it was being edited: what the user just wrote is kept.
            put(fixed.copy(id = saved?.id ?: 0))
            showToast(s.services.toastScheduleUpdatedFmt.fmt(fixed.activity))
            true
        }
    }

    override fun deleteTimelineItem(item: TimelineItem) {
        val travelId = item.travelId.takeIf { it > 0 } ?: desk.activeTripId() ?: return
        desk.edit(travelId) {
            val before = rows(TripRows.TIMELINE, travelId)
            val saved = before.find { it.id == item.id } ?: return@edit false
            desk.rememberForUndo(travelId, before)
            delete(saved)
            offerBack(saved, shared = true)
            true
        }
    }

    override fun setTimelineItemDone(item: TimelineItem, done: Boolean) =
        change(TripRows.TIMELINE, item) { it.copy(isDone = done) }

    override fun moveTimelineItemsToDay(itemIds: Set<Int>, toDay: Int) {
        val travelId = desk.activeTripId() ?: return
        editTimeline(travelId, "SUCCESS") { now ->
            if (now.none { it.id in itemIds }) return@editTimeline null
            showToast("${toDay}日目の予定に移しました")
            TripDay.moveToDay(now, itemIds, toDay)
        }
    }

    override fun undoTimeline() = stepThroughHistory(strings.services.toastTimelineUndo) { id, now -> desk.takeUndo(id, now) }
    override fun redoTimeline() = stepThroughHistory(strings.services.toastTimelineRedo) { id, now -> desk.takeRedo(id, now) }

    private fun stepThroughHistory(done: String, take: suspend (Int, List<TimelineItem>) -> List<TimelineItem>?) {
        val travelId = desk.activeTripId() ?: return
        desk.edit(travelId) {
            setTimeline(travelId, take(travelId, rows(TripRows.TIMELINE, travelId)) ?: return@edit false)
            showToast(done)
            true
        }
    }

    override fun applyRainyDayReroute() {
        val travelId = desk.activeTripId() ?: return
        val s = strings
        editTimeline(travelId, "SUCCESS") { now ->
            if (now.isEmpty()) {
                showToast(s.services.toastNoTimelineToReroute)
                return@editTimeline null
            }
            val (rerouted, changed) = TripAnalyticsEngine.rerouteForRain(now, s.itinerary.rainyRerouteBtn, s.extra.itRainyRerouteBtn)
            showToast(if (changed > 0) s.services.toastRainyRerouteDoneFmt.fmt(changed) else s.services.toastNoOutdoorSpots)
            rerouted
        }
    }

    override fun swapForRain(items: List<TimelineItem>) {
        val travelId = items.firstOrNull()?.travelId ?: return
        editTimeline(travelId, "SUCCESS") { now ->
            val chosen = items.mapNotNull { current(TripRows.TIMELINE, it)?.id }.toSet()
            now.map { if (it.id in chosen) RainPlan.swap(it) else it }
        }
    }

    override fun saveBooking(stop: TimelineItem) {
        if (stop.activity.isBlank()) return showToast(strings.services.toastEnterActivityTitle)
        val travelId = stop.travelId.takeIf { it > 0 } ?: activeTripOrToast() ?: return
        desk.edit(travelId, feel = "SUCCESS") {
            val before = rows(TripRows.TIMELINE, travelId)
            val saved = if (stop.id > 0) current(TripRows.TIMELINE, stop) else null
            desk.rememberForUndo(travelId, before)
            put(
                if (saved != null) stop.copy(id = saved.id)
                else stop.copy(id = 0, travelId = travelId, sortOrder = TripAnalyticsEngine.nextSortOrderForDay(before, stop.day))
            )
            true
        }
    }

    override suspend fun lookAtTrip(planId: Int): TripCopy? =
        desk.look { plans -> plans.find { it.id == planId }?.let { TripCopies.read(this, it) } }

    override fun createFromEarlierTrip(
        from: TripCopy, title: String, startDate: String, leaveOutStops: Set<Int>, leaveOutPacking: Set<Int>
    ) {
        val now = platformCurrentTimeMillis()
        val start = TripDates.tidy(startDate)
        val plan = from.plan.copy(
            id = 0, title = title.trim().ifEmpty { from.plan.title }, startDateString = start,
            year = start.take(4).ifEmpty { platformCurrentYear().toString() }, reservationStatus = "計画中",
            timestamp = now, updatedAt = now, syncId = platformUuid()
        )
        val trip = EarlierTrip.build(from, plan, leaveOutStops, leaveOutPacking)
        val made = CompletableDeferred<Int>()
        desk.edit(0, shared = false, feel = "SUCCESS") {
            val id = putPlan(trip.plan)
            trip.timeline.forEach { put(it.copy(travelId = id)) }
            trip.checklist.forEach { put(it.copy(travelId = id)) }
            setBudget((trip.budget ?: TravelBudget(travelId = id)).copy(travelId = id))
            made.complete(id)
        }
        desk.inBackground {
            val id = made.await()
            selectPlan(id)
            // Now that it has a number of its own, the family can be told about it.
            desk.edit(id, feel = null) { true }
            showToast("「${trip.plan.title}」を作りました。予定 ${trip.timeline.size}件、持ち物 ${trip.checklist.size}件")
        }
    }

    override fun autoSortTimelineChronologically() {
        val travelId = desk.activeTripId() ?: return
        val s = strings
        editTimeline(travelId, "SUCCESS") { saved ->
            val now = TripAnalyticsEngine.sortTimelineForDisplay(saved)
            val sorted = TripAnalyticsEngine.sortTimelineChronologically(now)
            when {
                now.size <= 1 -> showToast(s.services.toastSortNeedTwo)
                now.map { Triple(it.id, it.day, it.sortOrder) } == sorted.map { Triple(it.id, it.day, it.sortOrder) } ->
                    showToast(s.services.toastAlreadySorted)
                else -> {
                    showToast(s.services.toastSortedChrono)
                    return@editTimeline sorted
                }
            }
            null
        }
    }

    override fun reorderTimelineItem(itemId: Int, toDay: Int, targetIndexInDay: Int) {
        val travelId = desk.activeTripId() ?: return
        editTimeline(travelId) { TripAnalyticsEngine.reorderTimelineItems(it, itemId, toDay, targetIndexInDay) }
    }

    override fun delayDay(day: Int, fromTimeMinutes: Int, delayMinutes: Int) {
        val travelId = desk.activeTripId() ?: return
        val foodPlans = uiState.value.foodPlans
        editTimeline(travelId, "SUCCESS") { now ->
            val plan = TripDelay.plan(now, day, fromTimeMinutes, delayMinutes, foodPlans)
            if (plan.moved.isEmpty()) return@editTimeline null
            showToast(V70Translations.forLanguage(language).nowNextShiftDoneFmt.fmt(plan.moved.size, delayMinutes))
            plan.timeline
        }
    }

    override fun shiftRemainingTimelineToday(day: Int, fromTimeMinutes: Int, shiftMinutes: Int) {
        val travelId = desk.activeTripId() ?: return
        editTimeline(travelId, "SUCCESS") { now ->
            val (shifted, count) = TripAnalyticsEngine.shiftTimelineItems(now, day, fromTimeMinutes, shiftMinutes)
            if (count <= 0) return@editTimeline null
            showToast(V70Translations.forLanguage(language).nowNextShiftDoneFmt.fmt(count, shiftMinutes))
            shifted
        }
    }

    override fun addPoiFromMapToTrip(poi: OsmPoiResult, day: Int, addToItinerary: Boolean) {
        val travelId = desk.activeTripId() ?: return
        val s = strings
        val area = uiState.value.activePlan?.destinations.orEmpty()
        desk.edit(travelId, feel = null) {
            if (addToItinerary) {
                val before = rows(TripRows.TIMELINE, travelId)
                val added = TripDuplicates.add(
                    this,
                    TimelineItem(
                        travelId = travelId, day = day.coerceIn(1, 99), time = "13:00", activity = poi.name,
                        note = poi.addressOrNote, latitude = poi.latitude, longitude = poi.longitude
                    )
                )
                if (added) desk.rememberForUndo(travelId, before)
            } else {
                TripDuplicates.add(
                    this,
                    WishPlace(
                        travelId = travelId, name = poi.name, category = poi.category, area = area,
                        priority = 3, note = poi.addressOrNote
                    )
                )
            }
            showToast(s.extra.modalCrowdAddedToastFmt.fmt(poi.name))
            true
        }
    }

    override fun runPreTripAuditAndRepair(autoRepair: Boolean) {
        val state = uiState.value
        val travelId = state.activePlan?.id ?: return showToast("診断する旅行プランを選択してください")
        if (!autoRepair) {
            val report = TripModeEngine.runPreTripReadinessAudit(state.activePlan, state.timeline, state.checklist, state.foodPlans)
            return showToast("出発前診断: スコア ${report.score}/100（${report.issues.size}項目チェック済）")
        }
        desk.edit(travelId, feel = "SUCCESS") {
            val now = rows(TripRows.TIMELINE, travelId)
            val repaired = TripAnalyticsEngine.repairLegacyTimelineSortOrders(now)
            val fixedOrder = if (repaired.toSet() == now.toSet()) 0 else now.count { it.sortOrder <= 0 }
            if (fixedOrder > 0) setTimeline(travelId, repaired)
            val removed = TripDuplicates.removeAll(this, travelId)
            showToast(
                if (fixedOrder > 0 || removed > 0) "自動修復完了: 並び順${fixedOrder}件 / 重複${removed}件を整理しました"
                else "出発前チェック完了: 修復が必要なデータはありませんでした"
            )
            fixedOrder > 0 || removed > 0
        }
    }

    override fun deduplicateCurrentTrip() {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = strings
        desk.edit(travelId, feel = null) {
            val removed = TripDuplicates.removeAll(this, travelId)
            showToast(if (removed > 0) s.services.toastDeduplicateDoneFmt.fmt(removed) else s.services.toastDeduplicateNone)
            removed > 0
        }
    }

    // Packing

    override fun addChecklistItem(name: String) {
        if (name.isBlank()) return showToast(strings.itinerary.toastEnterItemName)
        val travelId = activeTripOrToast() ?: return
        val (thing, person) = TripRoles.split(name, uiState.value.members.map { it.name })
        desk.edit(travelId) {
            addOrSay(thing) { TripDuplicates.add(this, ChecklistItem(travelId = travelId, name = thing, assignee = person)) }
        }
    }

    override fun updateChecklistItem(original: ChecklistItem, updated: ChecklistItem) = rewrite(TripRows.CHECKLIST, original, updated)

    override fun assignChecklistItem(item: ChecklistItem, person: String) =
        change(TripRows.CHECKLIST, item) { it.copy(assignee = person.trim()) }

    override fun toggleChecklistItem(item: ChecklistItem) =
        change(TripRows.CHECKLIST, item) { it.copy(isChecked = !item.isChecked) }

    override fun deleteChecklistItem(item: ChecklistItem) = remove(TripRows.CHECKLIST, item)

    override fun generateSmartChecklistTemplate(preset: String) {
        val s = strings
        val travelId = activeTripOrToast() ?: return
        val items = when (preset) {
            "乳幼児" -> s.services.checklistInfant
            "温泉" -> s.services.checklistOnsen
            "花火・夏" -> s.services.checklistSummer
            else -> s.services.checklistBasic
        }
        addToChecklist(travelId, items, "SUCCESS") { showToast(s.services.toastPackingAddedFmt.fmt(it)) }
    }

    override fun addCheckoutChecklist() {
        addToChecklist(desk.activeTripId() ?: return, TripDay.CHECKOUT_ITEMS, "TICK")
    }

    override fun applyRemotePackingPreset(items: List<String>, label: String) {
        val travelId = desk.activeTripId() ?: return showToast("先に旅行プランを選択してください")
        addToChecklist(travelId, items, "TICK") { showToast("「$label」から持ち物 ${it}件を追加しました") }
    }

    private fun addToChecklist(travelId: Int, names: List<String>, feel: String, added: (Int) -> Unit = {}) =
        desk.edit(travelId, feel = feel) {
            val count = names.filter { it.isNotBlank() }
                .count { TripDuplicates.add(this, ChecklistItem(travelId = travelId, name = it.trim())) }
            added(count)
            count > 0
        }

    // Money

    override fun updateBudget(budget: TravelBudget) {
        val travelId = budget.travelId.takeIf { it > 0 } ?: desk.activeTripId() ?: return
        val s = strings
        desk.edit(travelId) {
            setBudget(budget.copy(travelId = travelId))
            showToast(s.services.toastBudgetUpdated)
            true
        }
    }

    override fun addExpense(title: String, amount: Long, paidBy: String, splitFor: String, category: String) {
        val s = strings
        if (title.isBlank() || amount <= 0L) return showToast(s.wallet.toastEnterExpense)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId, feel = "SUCCESS") {
            put(
                ExpenseRecord(
                    travelId = travelId, title = title.trim(), amount = amount, paidByMember = paidBy.ifBlank { desk.actorName() },
                    splitForMembers = splitFor, category = category, date = platformCurrentDateIso()
                )
            )
            val warning = budgetWarning(travelId)
            showToast(s.services.toastExpenseSavedFmt.fmt(amount) + if (warning == null) "" else "\n$warning")
            true
        }
    }

    /** What to say when the trip under way heads over its budget, as soon as that shows. */
    private suspend fun TripStore.budgetWarning(travelId: Int): String? {
        val plan = uiState.value.activePlan?.takeIf { it.id == travelId } ?: return null
        val status = TripDay.status(plan, rows(TripRows.TIMELINE, travelId), TripDay.nowMinutes()) ?: return null
        val budget = budget(travelId)
        val money = TripDay.dailyBudget(budget, rows(TripRows.EXPENSES, travelId), status)
        val outlook = TripDay.budgetOutlook(budget, money, status) ?: return null
        return com.example.core.i18n.SaidText.say("このままだと、予算を約 ¥${platformFormatIntGrouped(outlook.over)} 超えそうです", language)
    }

    override fun deleteExpense(record: ExpenseRecord) = remove(TripRows.EXPENSES, record)
    override fun updateExpense(original: ExpenseRecord, updated: ExpenseRecord) =
        rewrite(TripRows.EXPENSES, original, updated.copy(date = TripDates.tidy(updated.date)))

    override fun settlePayment(payment: SettlementPayment) {
        val travelId = desk.activeTripId() ?: return
        desk.edit(travelId, feel = "SUCCESS") {
            put(Settlement.repayment(travelId, payment, platformCurrentDateIso()))
            showToast(com.example.core.i18n.SaidText.say("精算を記録しました。下の一覧から取り消せます", language))
            true
        }
    }

    // Meals and places to go

    override fun addFoodPlan(day: Int, mealType: String, restaurant: String, time: String, reserved: Boolean, note: String, cost: Long) {
        if (restaurant.isBlank()) return showToast(strings.food.toastEnterVenue)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId) {
            addOrSay(restaurant) {
                TripDuplicates.add(
                    this,
                    FoodPlan(
                        travelId = travelId, day = day.coerceIn(1, 99), mealType = mealType, restaurantName = restaurant.trim(),
                        time = TripAnalyticsEngine.tidyTime(time), isReserved = reserved, note = note, cost = cost
                    )
                )
            }
        }
    }

    override fun updateFoodPlan(original: FoodPlan, updated: FoodPlan) =
        rewrite(TripRows.FOOD, original, updated.copy(day = updated.day.coerceIn(1, 99), time = TripAnalyticsEngine.tidyTime(updated.time)))

    override fun toggleFoodReserved(food: FoodPlan) = change(TripRows.FOOD, food) { it.copy(isReserved = !food.isReserved) }
    override fun deleteFoodPlan(food: FoodPlan) = remove(TripRows.FOOD, food)

    override fun addWishPlace(name: String, category: String, area: String, priority: Int, note: String) {
        if (name.isBlank()) return showToast(strings.wallet.toastEnterStampSpot)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId) {
            addOrSay(name) {
                TripDuplicates.add(
                    this,
                    WishPlace(travelId = travelId, name = name.trim(), category = category, area = area, priority = priority, note = note)
                )
            }
        }
    }

    override fun updateWishPlace(original: WishPlace, updated: WishPlace) = rewrite(TripRows.WISHES, original, updated)

    override fun toggleWishVisited(place: WishPlace) = change(TripRows.WISHES, place) { it.copy(isVisited = !place.isVisited) }
    override fun deleteWishPlace(place: WishPlace) = remove(TripRows.WISHES, place)

    override fun addRemoteSeasonalSpotToWish(spot: RemoteSeasonalSpot) {
        if (desk.activeTripId() == null) return showToast("先に旅行プランを選択してください")
        addWishPlace(spot.name, spot.category.ifBlank { "観光" }, spot.area, 2, spot.note)
        showToast("行きたい場所に「${spot.name}」を追加しました")
    }

    override fun createPlanFromRemoteTemplate(template: RemoteTemplateBlueprint) {
        createTravelPlan(
            title = template.title,
            destinations = template.destinations,
            days = template.days,
            transport = template.transport,
            accommodation = template.accommodation,
            reservationStatus = "未予約",
            startDateString = "",
            homeLocation = homeOf(uiState.value.plans, uiState.value.activePlan?.id),
            memo = template.memo
        )
        showToast("配信テンプレートからプランを作成しました: ${template.title}")
    }

    // Family

    /** Keeps [member], new or on the list already. */
    fun saveMember(member: Member)

    override fun addMember(name: String, role: String, avatar: String, colorHex: String) {
        val clean = name.trim()
        val state = uiState.value
        if (clean.isEmpty()) return showToast(strings.care.toastEnterMemberName)
        if (state.members.any { it.name.trim().equals(clean, ignoreCase = true) }) return showToast(strings.services.toastAiDuplicateSingleFmt.fmt(clean))
        val look = if (avatar.isBlank() || avatar == "avatar_member") TripRoles.avatarOf(role) else avatar
        // The app begins with a family that has no names. Whoever comes takes the place of the one with their role, so that costs are not
        // shared with somebody who is not there.
        val nameless = state.members.firstOrNull { it.role == role && TripRoles.isNameless(it.name) && !TripRoles.isUsed(it.name, state.expenses, state.checklist, state.roomAllocations) }
        saveMember(nameless?.copy(name = clean, avatar = look, colorHex = colorHex) ?: Member("m_${platformUuid().take(8)}", clean, role, look, colorHex))
        showToast(strings.services.toastMemberAddedFmt.fmt(clean))
    }

    override fun updateMember(member: Member, name: String, role: String) {
        val from = member.name.trim()
        val to = name.trim()
        if (to.isEmpty()) return showToast(strings.care.toastEnterMemberName)
        saveMember(member.copy(name = to, role = role))
        if (from == to || from.isEmpty() || uiState.value.members.any { it.code != member.code && it.name.trim() == from }) return
        uiState.value.plans.forEach { plan ->
            desk.edit(plan.id, feel = null) {
                val expenses = rows(TripRows.EXPENSES, plan.id).map { it to TripRoles.renamed(it, from, to) }
                val things = rows(TripRows.CHECKLIST, plan.id).map { it to TripRoles.renamed(it, from, to) }
                val rooms = rows(TripRows.ROOMS, plan.id).map { it to TripRoles.renamed(it, from, to) }
                (expenses + things + rooms).filter { (old, new) -> old != new }.onEach { (_, new) -> put(new) }.isNotEmpty()
            }
        }
    }

    override fun addStickyNote(author: String, content: String, colorHex: String, emoji: String) {
        if (content.isBlank()) return showToast(strings.collab.toastEnterSticky)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId) {
            put(
                StickyNote(
                    travelId = travelId, author = author.ifBlank { desk.actorName() }, content = content.trim(),
                    colorHex = colorHex, stickerEmoji = emoji.ifBlank { "pin" }
                )
            )
            true
        }
    }

    override fun deleteStickyNote(note: StickyNote) = remove(TripRows.STICKIES, note)

    override fun addRoomAllocation(roomNum: String, roomName: String, members: String, note: String) {
        if (roomNum.isBlank() || members.isBlank()) return showToast(strings.collab.toastEnterRoomMembers)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId) {
            put(RoomAllocation(travelId = travelId, roomNumber = roomNum.trim(), roomName = roomName, members = members.trim(), note = note))
            true
        }
    }

    override fun updateRoomAllocation(original: RoomAllocation, updated: RoomAllocation) = desk.edit(original.travelId) {
        // Removed by the family while it was being edited: what the user just wrote is kept.
        put(updated.copy(id = current(TripRows.ROOMS, original)?.id ?: 0, travelId = original.travelId))
        true
    }

    override fun deleteRoomAllocation(room: RoomAllocation) = remove(TripRows.ROOMS, room)

    override fun sendChatMessage(sender: String, text: String) {
        if (text.isBlank()) return
        val travelId = desk.activeTripId() ?: return
        desk.edit(travelId, shared = false, feel = null) {
            put(GroupChatMessage(travelId = travelId, sender = sender.ifBlank { desk.actorName() }, messageText = text.trim()))
            true
        }
    }

    // Time capsules

    fun keepTimeCapsules(change: (List<TimeCapsuleEntry>) -> List<TimeCapsuleEntry>)

    override fun addTimeCapsule(title: String, openYear: Int, author: String, message: String) {
        val s = strings
        if (title.isBlank() || message.isBlank()) return showToast(s.wallet.toastEnterCapsule)
        val entry = TimeCapsuleEntry(
            id = "cap_${platformUuid()}", title = title.trim(), targetOpenYear = openYear.coerceIn(platformCurrentYear(), 2100),
            author = author.ifBlank { desk.actorName() }, message = message.trim(),
            memorySummary = uiState.value.activePlan?.title ?: s.services.defaultMilestoneTitle, createdAt = platformCurrentDateIso()
        )
        keepTimeCapsules { listOf(entry) + it }
        showToast(s.services.toastCapsuleSealedFmt.fmt(entry.targetOpenYear))
    }

    override fun deleteTimeCapsule(capsule: TimeCapsuleEntry) = keepTimeCapsules { all -> all.filterNot { it.id == capsule.id } }

    // Children

    fun keepChildPassports(change: (List<ChildHealthPassport>) -> List<ChildHealthPassport>)

    override fun updateChildTemp(memberName: String, newTemp: Float) = keepChildPassports { all ->
        val tenths = (newTemp * 10f).roundToInt().coerceIn(340, 425) / 10f
        all.map { if (it.memberName == memberName) it.copy(latestTempC = tenths) else it }
    }

    override fun saveChildPassport(original: ChildHealthPassport?, updated: ChildHealthPassport?) = keepChildPassports { all ->
        val at = all.indexOf(original)
        when {
            at < 0 -> all + listOfNotNull(updated)
            updated == null -> all.filterIndexed { i, _ -> i != at }
            else -> all.mapIndexed { i, old -> if (i == at) updated else old }
        }
    }

    // Memories

    override fun addStamp(title: String, category: String, icon: String, byName: String, memo: String) {
        val s = strings
        if (title.isBlank()) return showToast(s.wallet.toastEnterStampSpot)
        val travelId = activeTripOrToast() ?: return
        desk.edit(travelId, shared = false, feel = "CELEBRATE") {
            put(
                TravelStamp(
                    travelId = travelId, title = title.trim(), spotCategory = category, stampIcon = icon.ifBlank { "travel_onsen" },
                    stampedByName = byName.ifBlank { desk.actorName() }, memo = memo
                )
            )
            showToast(s.services.toastStampAddedFmt.fmt(title.trim()))
            true
        }
    }

    override fun deleteStamp(stamp: TravelStamp) = remove(TripRows.STAMPS, stamp, shared = false)
    override fun deletePhoto(photo: TravelPhoto) = remove(TripRows.PHOTOS, photo, shared = false)

    override fun adjustOnsenCount(memberCode: String, bathType: String, delta: Int) {
        val travelId = desk.activeTripId() ?: return
        val bathTypes = uiState.value.prefs.customBathTypes.ifEmpty { OnsenPlan.DEFAULT_BATH_TYPES }
        desk.edit(travelId, shared = false) {
            val saved = rows(TripRows.ONSEN, travelId).find { it.memberCode == memberCode }
                ?: OnsenPlan(travelId = travelId, memberCode = memberCode, totalTimes = 0, typeATimes = 0, typeBTimes = 0)
            put(saved.withAdjustedBathCount(bathType, delta, bathTypes))
            true
        }
    }

    // What the assistant suggests

    /** Suggestions of the assistant that are still to be answered. */
    fun setPendingProposals(change: (List<AiActionProposal>) -> List<AiActionProposal>)

    override fun dismissPendingProposals() = setPendingProposals { emptyList() }

    override fun applySingleAiProposal(proposal: AiActionProposal) {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = strings
        val remembered = rememberProposals(listOf(proposal))
        desk.edit(travelId, feel = "SUCCESS") {
            val before = rows(TripRows.TIMELINE, travelId)
            val added = remembered > 0 || addProposal(travelId, proposal)
            if (rows(TripRows.TIMELINE, travelId) != before) desk.rememberForUndo(travelId, before)
            setPendingProposals { all -> all.filterNot { it == proposal } }
            showToast(
                if (added) s.services.toastAiAppliedSingleFmt.fmt(proposal.title)
                else s.services.toastAiDuplicateSingleFmt.fmt(proposal.title)
            )
            added
        }
    }

    override fun applyAiProposals(proposals: List<AiActionProposal>) {
        val travelId = uiState.value.activePlan?.id ?: return
        val s = strings
        val remembered = rememberProposals(proposals)
        desk.edit(travelId, feel = "SUCCESS") {
            val before = rows(TripRows.TIMELINE, travelId)
            val count = remembered + proposals.count { addProposal(travelId, it) }
            if (rows(TripRows.TIMELINE, travelId) != before) desk.rememberForUndo(travelId, before)
            setPendingProposals { emptyList() }
            showToast(s.services.toastAiAppliedMultiFmt.fmt(count))
            count > 0
        }
    }

    /** What the assistant should remember belongs to no trip. */
    private fun rememberProposals(proposals: List<AiActionProposal>): Int {
        val facts = proposals.filter { it.type.uppercase() == "SAVE_MEMORY" && it.title.isNotBlank() }
        facts.forEach { addAgentMemory(it.category.ifBlank { "FAMILY_PREFERENCE" }, it.title.trim(), it.note.ifBlank { it.title }) }
        return facts.size
    }

    private suspend fun TripStore.addProposal(travelId: Int, p: AiActionProposal): Boolean {
        val title = p.title.trim()
        if (title.isBlank()) return false
        val day = p.day.coerceIn(1, 99)
        return when (p.type.uppercase()) {
            "ADD_TIMELINE" -> TripDuplicates.add(
                this, TimelineItem(travelId = travelId, day = day, time = p.time.ifBlank { "12:00" }, activity = title, note = p.note)
            )
            "ADD_CHECKLIST" -> TripDuplicates.add(this, ChecklistItem(travelId = travelId, name = title))
            "ADD_FOOD" -> TripDuplicates.add(
                this,
                FoodPlan(
                    travelId = travelId, day = day, mealType = V61Translations.normalizeFoodMealType(p.category),
                    restaurantName = title, time = p.time, note = p.note, cost = p.amount.coerceAtLeast(0L)
                )
            )
            "ADD_WISH" -> TripDuplicates.add(
                this, WishPlace(travelId = travelId, name = title, category = V61Translations.normalizeWishCategory(p.category), note = p.note)
            )
            "ADD_EXPENSE" -> {
                put(
                    ExpenseRecord(
                        travelId = travelId, title = if (p.note.isNotBlank()) "$title (${p.note})" else title,
                        amount = p.amount.coerceAtLeast(0L), paidByMember = desk.actorName(),
                        category = V61Translations.normalizeExpenseCategory(p.category), date = platformCurrentDateIso()
                    )
                )
                true
            }
            AiChange.MOVE, AiChange.REMOVE -> {
                val stops = rows(TripRows.TIMELINE, travelId)
                val stop = AiChange.target(stops, p)
                val moved = stop?.let { AiChange.moved(it, stops, p) }
                when {
                    stop == null || p.type.uppercase() == AiChange.MOVE && moved == stop -> false
                    p.type.uppercase() == AiChange.REMOVE -> true.also { delete(stop) }
                    else -> true.also { put(moved!!) }
                }
            }
            else -> false
        }
    }

    // Looking at the whole trip

    override fun searchEverything(query: String): List<GlobalSearchHit> {
        val s = uiState.value
        return GlobalSearchEngine.search(
            query = query,
            plans = s.plans,
            timeline = s.timeline,
            checklist = s.checklist,
            foodPlans = s.foodPlans,
            wishPlaces = s.wishPlaces,
            members = s.members,
            stickyNotes = s.stickyNotes,
            expenses = s.expenses,
            savedShioris = s.prefs.savedShioriEditions,
            rooms = s.roomAllocations,
            language = language
        )
    }

    override fun buildPlanScriptSnapshot(): PlanScriptSnapshot {
        val s = uiState.value
        return PlanScriptSnapshot(
            plan = s.activePlan,
            timeline = s.timeline,
            checklist = s.checklist,
            foodPlans = s.foodPlans,
            wishPlaces = s.wishPlaces,
            expenses = s.expenses,
            budget = s.budget,
            members = s.members,
            rooms = s.roomAllocations,
            stickyNotes = s.stickyNotes,
            onsenPlans = s.onsenPlans,
            stamps = s.stamps,
            chatMessages = s.chatMessages,
            agentMemories = s.agentMemories,
            prefs = s.prefs
        )
    }

    override fun dryRunPlanScript(rawScript: String): PlanScriptDryRunReport =
        PlanScriptEngine.executeDryRun(buildPlanScriptSnapshot(), rawScript)

    override fun buildActiveShioriSnapshot(): ShioriTripSnapshot {
        val state = uiState.value
        val lang = language
        val s = strings
        val plan = state.activePlan ?: TravelPlan(
            id = 0,
            title = state.prefs.shioriCustomTitle.ifBlank { s.appTitle },
            destinations = s.services.defaultPlanDest,
            year = platformCurrentYear().toString(),
            days = s.services.defaultPlanDays,
            transport = s.services.defaultPlanUnset,
            accommodation = s.services.defaultPlanUnset,
            reservationStatus = "計画中",
            memo = ""
        )
        return ShioriTripSnapshot(
            plan = plan,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            wishPlaces = state.wishPlaces,
            members = state.members,
            roomAllocations = state.roomAllocations,
            stickyNotes = state.stickyNotes,
            budget = state.budget,
            expenses = state.expenses,
            settlement = state.settlementSummary,
            rendezvousSpots = CatalogTranslationsC.localizedRendezvousSpots(
                TravelCatalogs.defaultCrowdRendezvousSpots + state.prefs.customRendezvousSpots, lang
            ),
            bingoItems = state.prefs.bingoItems,
            familyGroupCode = activeFamilyGroup.value?.inviteCode ?: state.prefs.activeFamilyGroupCode
        )
    }

    // Copies of the trips on this device

    override val savedCopies: StateFlow<List<SavedCopy>> get() = desk.savedCopies

    /** To be called when the app starts and now and then after that. */
    suspend fun keepDailyCopy() {
        if (TripCopies.isDue(desk.copies)) {
            val trips = desk.look { TripCopies.read(this, it) }
            if (trips.isNotEmpty()) TripCopies.save(desk.copies, trips)
        }
        desk.savedCopies.value = TripCopies.list(desk.copies)
    }

    override fun restoreSavedCopy(copy: SavedCopy) = desk.inBackground {
        val trips = TripCopies.open(desk.copies, copy.name)
        if (trips == null) {
            showToast("このコピーは壊れていて開けませんでした")
            return@inBackground
        }
        val plans = desk.look { now ->
            TripCopies.save(desk.copies, TripCopies.read(this, now), beforeRestore = true)
            now
        }
        desk.savedCopies.value = TripCopies.list(desk.copies)
        trips.forEach { trip ->
            val current = plans.find { it.syncId == trip.plan.syncId }
            // Another trip may have taken the number of one that was deleted.
            val free = plans.none { it.id == trip.plan.id }
            desk.edit(current?.id ?: if (free) trip.plan.id else 0, feel = null) { TripCopies.putBack(this, trip, current, free) }
        }
        showToast("旅行 ${trips.size}件を戻しました。いまの操作も「戻す前の状態」から取り消せます")
    }

    // Files from elsewhere

    override fun importExternalFileContent(fileName: String, textContent: String?, imageBase64: String?) {
        val words = V70Translations.forLanguage(language)
        val name = fileName.trim().lowercase()
        when {
            name.endsWith(".json") && !textContent.isNullOrBlank() ->
                CloudShareCodeManager.importAnyFromJson(textContent, language)
                    .onSuccess { if (it.isEmpty()) showToast(words.desktopUnsupportedFile) else importPortableBundles(it) }
                    .onFailure { showToast(words.desktopUnsupportedFile) }
            name.endsWith(".ics") && !textContent.isNullOrBlank() -> {
                val travelId = activeTripOrToast() ?: return
                val stops = TripIcs.read(textContent, travelId, uiState.value.plans.find { it.id == travelId }?.startDateString.orEmpty())
                if (stops.isEmpty()) return showToast(words.desktopUnsupportedFile)
                val nothingNew = strings.services.toastDeduplicateNone
                desk.edit(travelId) {
                    val before = rows(TripRows.TIMELINE, travelId)
                    val added = stops.count { TripDuplicates.add(this, it.copy(id = 0, sortOrder = 0)) }
                    if (added > 0) desk.rememberForUndo(travelId, before)
                    showToast(if (added > 0) words.desktopFileImportedFmt.fmt(fileName) else nothingNew)
                    added > 0
                }
            }
            !imageBase64.isNullOrBlank() -> {
                scanReceiptAndProposeExpense(imageBase64)
                showToast(words.desktopFileImportedFmt.fmt(fileName))
            }
            else -> showToast(words.desktopUnsupportedFile)
        }
    }
}
