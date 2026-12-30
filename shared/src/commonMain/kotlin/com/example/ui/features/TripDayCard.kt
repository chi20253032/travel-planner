package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import com.example.core.uikit.ExpressiveWaveProgressBar
import androidx.compose.material3.MaterialTheme
import com.example.core.i18n.SaidText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.uikit.LiquidText
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.platformCurrentDateIso
import com.example.data.models.TimelineItem
import com.example.domain.TripDay
import com.example.domain.TripForecast
import com.example.domain.TripDayStatus
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.delay

data class TripClock(val dateIso: String, val minutes: Int)

/** Today's date and time, kept up to date while the screen is open, across midnight too. */
@Composable
fun rememberTripClock(): TripClock {
    var clock by remember { mutableStateOf(TripClock(platformCurrentDateIso(), TripDay.nowMinutes())) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = TripClock(platformCurrentDateIso(), TripDay.nowMinutes())
            delay(10_000L)
        }
    }
    return clock
}

private const val EVENING_MINUTES = 18 * 60
private const val CHECKOUT_UNTIL_MINUTES = 12 * 60

/** Everything about today of a trip that is under way: what is next, what is left, money and tomorrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripDayCard(controller: TravelPlannerController, status: TripDayStatus, modifier: Modifier = Modifier, onOpenModal: (ModalFeature) -> Unit = {}) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val money = remember(state.budget, state.expenses, status.day, status.totalDays, platformCurrentDateIso()) {
        TripDay.dailyBudget(state.budget, state.expenses, status)
    }
    val open = status.todayItems.filterNot { it.isDone }

    LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true, modifier = modifier.testTag("trip_day_card")) {
        ExpressiveSectionHeader(
            title = "${status.day}日目の旅行",
            subtitle = when {
                status.totalDays == 1 -> "日帰り"
                status.isLastDay -> "最終日です"
                else -> "全${status.totalDays}日・残り${status.totalDays - status.day}日"
            },
            emoji = "compass"
        ) {
            if (status.todayItems.isNotEmpty()) {
                ExpressiveBadgeChip("${status.doneCount}/${status.todayItems.size} 済", color = tokens.successColor, selected = true)
            }
        }

        if (status.todayItems.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            ExpressiveWaveProgressBar(progress = status.doneCount.toFloat() / status.todayItems.size)
        }

        Spacer(Modifier.height(10.dp))
        status.current?.let {
            Text(
                "いま　${label(it)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("trip_day_current")
            )
        }
        val next = status.next
        Text(
            text = when {
                next == null && open.isEmpty() -> if (status.isLastDay) "予定はすべて終わりました。気をつけて帰りましょう" else "このあとの予定はありません"
                next == null -> "時刻の決まった予定はもうありません"
                next.day == status.day -> "つぎ　${label(next)}（あと${TripDay.duration(status.minutesToNext ?: 0)}）"
                else -> "つぎ　${next.day}日目 ${label(next)}"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("trip_day_next")
        )
        remember(status) { com.example.domain.TodayGuide.departure(status) }?.let { hint ->
            LiquidText(
                com.example.core.i18n.said(departureText(hint)),
                maxLines = 2,
                style = MaterialTheme.typography.titleSmall,
                color = if (hint.minutesLeft <= 10) tokens.warningColor else Color.Unspecified,
                modifier = Modifier.testTag("trip_day_leave")
            )
        }
        remember(status) { com.example.domain.TripBookings.atHand(status) }?.let { stop ->
            Text("予約：${stop.activity}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            BookingFacts(stop.copy(ticketCode = ""), large = false, Modifier.testTag("trip_day_booking"))
        }
        val weather by controller.destWeather.collectAsState()
        val forecast by controller.tripForecast.collectAsState()
        val start = state.activePlan?.startDateString
        forecast?.on(TripForecast.dateOf(start, status.day))?.let { TripForecast.rainSays(it, status.nowMinutes / 60) }?.let {
            Text(it, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp).testTag("trip_day_rain"))
        }
        RainSwap(controller, status, weather)
        ExpressiveTonalButton(
            text = "今日モード（大きく表示）",
            onClick = { onOpenModal(ModalFeature.TodayMode) },
            modifier = Modifier.padding(top = 8.dp).testTag("trip_day_today_mode")
        )

        if (status.todayItems.isEmpty()) {
            Text(
                "今日の予定はまだ入っていません。のんびりするのもいい一日です",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Heading("今日の予定（終わったらタップ）")
            status.todayItems.forEach { item ->
                CheckRow(
                    text = label(item),
                    detail = item.note.trim(),
                    checked = item.isDone,
                    testTag = "trip_day_item_${item.id}",
                    onChange = { controller.setTimelineItemDone(item, it) }
                )
            }
        }

        if (open.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val hasLater = open.any { (com.example.domain.TripAnalyticsEngine.parseTimeMinutes(it.time) ?: -1) >= status.nowMinutes }
                if (hasLater) {
                    ExpressiveTonalButton(
                        text = "遅れたら全部ずらす",
                        tint = tokens.warningColor,
                        onClick = { onOpenModal(ModalFeature.DelayDay) },
                        modifier = Modifier.testTag("trip_day_delay")
                    )
                }
                if (!status.isLastDay && status.nowMinutes >= CHECKOUT_UNTIL_MINUTES) {
                    ExpressiveTonalButton(
                        text = "残り${open.size}件を明日へ",
                        onClick = { controller.moveTimelineItemsToDay(open.map { it.id }.toSet(), status.day + 1) },
                        modifier = Modifier.testTag("trip_day_move_tomorrow")
                    )
                }
            }
        }

        if (status.leftovers.isNotEmpty()) {
            Heading("昨日までに行けなかった場所")
            status.leftovers.take(5).forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(item.activity, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    ExpressiveTonalButton(
                        text = "今日行く",
                        onClick = { controller.moveTimelineItemsToDay(setOf(item.id), status.day) },
                        modifier = Modifier.testTag("trip_day_today_${item.id}")
                    )
                }
            }
        }

        money?.let {
            Heading("今日のお金")
            val over = it.spentToday > it.perDay
            Text(
                "使った額 ¥${it.spentToday.grouped()} ／ 目安 ¥${it.perDay.grouped()}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (over) tokens.warningColor else Color.Unspecified,
                modifier = Modifier.testTag("trip_day_money")
            )
            Text(
                if (it.leftTotal < 0) "食費・お土産・その他の予算を ¥${(-it.leftTotal).grouped()} 超えています"
                else "予算の残り ¥${it.leftTotal.grouped()}（食費・お土産・その他）" +
                    if (it.daysLeft > 1) "を、残り${it.daysLeft}日で割った目安です" else "。今日が最終日です",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        remember(state.budget, money, status) { TripDay.budgetOutlook(state.budget, money, status) }?.let {
            Text(
                "このままだと、予算を約 ¥${it.over.grouped()} 超えそうです",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.warningColor,
                modifier = Modifier.testTag("trip_day_budget_outlook")
            )
            Text(
                "明日から1日 ¥${it.perDay.grouped()} までにすると、予算に収まります",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (status.isCheckoutDay && status.nowMinutes < CHECKOUT_UNTIL_MINUTES) CheckoutSection(controller)

        if (status.nowMinutes >= EVENING_MINUTES && !status.isLastDay) {
            Heading("明日（${status.day + 1}日目）の準備")
            val tomorrow = status.tomorrowItems.filterNot { it.isDone }
            if (tomorrow.isEmpty()) {
                Text("明日の予定はまだありません", style = MaterialTheme.typography.bodyMedium)
            } else {
                tomorrow.take(4).forEach { Text("・${label(it)}", style = MaterialTheme.typography.bodyMedium) }
                if (tomorrow.size > 4) Text("ほか${tomorrow.size - 4}件", style = MaterialTheme.typography.bodySmall)
            }
            DayHead(status.day + 1, start, forecast)
            Text(
                "スマホとバッテリーの充電、明日の服と荷物の用意をして、早めに休みましょう",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CheckoutSection(controller: TravelPlannerController) {
    val state by controller.uiState.collectAsState()
    val items = remember(state.checklist) { TripDay.checkoutItems(state.checklist) }
    Heading("部屋の忘れ物チェック")
    when {
        items.isEmpty() -> ExpressiveTonalButton(
            text = "チェックリストを出す",
            onClick = { controller.addCheckoutChecklist() },
            modifier = Modifier.testTag("trip_day_checkout_start")
        )
        items.all { it.isChecked } -> Text("すべて確認しました", style = MaterialTheme.typography.bodyMedium)
        else -> items.forEach { item ->
            CheckRow(
                text = item.name.removePrefix(TripDay.CHECKOUT_PREFIX),
                detail = "",
                checked = item.isChecked,
                testTag = "trip_day_checkout_${item.id}",
                onChange = { controller.toggleChecklistItem(item) }
            )
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
)

@Composable
private fun CheckRow(text: String, detail: String, checked: Boolean, testTag: String, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            if (detail.isNotEmpty() && !checked) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

private fun label(item: TimelineItem): String = "${item.time.trim()} ${item.activity.trim()}".trim()

private fun Long.grouped(): String = toString().reversed().chunked(3).joinToString(",").reversed()
