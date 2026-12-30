package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.service.web.ShinkansenSeatCodec
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.uikit.LiquidClock
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.uikit.LiquidText
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.SaidText as Text
import com.example.data.models.TimelineItem
import com.example.domain.TripForecast
import com.example.domain.DepartureHint
import com.example.domain.TodayGuide
import com.example.domain.TripAnalyticsEngine
import com.example.domain.RainPlan
import com.example.domain.TripBookings
import com.example.domain.TripDay
import com.example.domain.TripDayStatus
import com.example.domain.TripDelay
import com.example.domain.TripDelayPlan
import com.example.service.WeatherForecastData
import com.example.ui.state.TravelPlannerController

/** "13:20に出発（あと25分）" */
internal fun departureText(hint: DepartureHint): String = when {
    hint.minutesLeft <= 0 -> "そろそろ出発の時間です"
    else -> "${TripAnalyticsEngine.formatTimeMinutes(hint.leaveAtMinutes)}に出発（あと${TripDay.duration(hint.minutesLeft)}）"
}

internal fun stopText(item: TimelineItem): String = "${item.time.trim()} ${item.activity.trim()}".trim()

/** Today at a glance, large enough to read while walking. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayModeModal(controller: TravelPlannerController, status: TripDayStatus, onDelay: () -> Unit, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    val weather by controller.destWeather.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val leave = remember(status) { TodayGuide.departure(status) }
    val bring = remember(status, weather, state.checklist) { TodayGuide.toBring(status, weather, state.checklist) }

    ExpressiveDialogShell(title = "今日モード", subtitle = "${status.day}日目の旅行", emoji = "compass", onDismiss = onDismiss) {
        Column(
            modifier = Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()).testTag("today_mode"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            status.current?.let { now ->
                Text("いま　${stopText(now)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            LiquidGlassCard(cornerRadius = 28.dp, glowAccent = true, modifier = Modifier.fillMaxWidth()) {
                val next = status.next
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (next == null) {
                        Text("このあとの予定はありません", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    } else {
                        Text(if (next.day == status.day) "つぎ" else "${next.day}日目", style = MaterialTheme.typography.titleMedium)
                        LiquidClock(next.time, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text(next.activity, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (next.note.isNotBlank()) Text(next.note, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                }
            }
            leave?.let {
                LiquidText(
                    com.example.core.i18n.said(departureText(it)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 3,
                    color = if (it.minutesLeft <= 10) tokens.warningColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("today_leave")
                )
                Text(
                    it.travelMinutes?.let { way -> "移動 約${way}分と、支度の10分を見ています（目安）" } ?: "場所が分からないため、支度の10分だけ見ています",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val booking = remember(status) { TripBookings.atHand(status) }
            booking?.let { stop ->
                LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth().testTag("today_booking")) {
                    Text("予約：${stop.activity}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    BookingFacts(stop, large = true)
                }
            }
            val seats = remember(status, state.activePlan?.routeJson) {
                if (listOfNotNull(status.current, status.next).none { it.day == status.day && "新幹線" in it.activity }) emptyList()
                else ShinkansenSeatCodec.places(ShinkansenSeatCodec.parseSeats(state.activePlan?.routeJson.orEmpty()))
            }
            if (seats.isNotEmpty()) {
                LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth().testTag("today_seats")) {
                    Text("新幹線の席", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    seats.forEach { Text("$it", style = MaterialTheme.typography.titleMedium) }
                }
            }
            val forecast by controller.tripForecast.collectAsState()
            forecast?.on(TripForecast.dateOf(state.activePlan?.startDateString, status.day))?.let { TripForecast.rainSays(it, status.nowMinutes / 60) }?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("today_rain_hours"))
            }
            RainSwap(controller, status, weather)
            Text("持っていくもの", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (bring.isEmpty()) {
                Text("スマホと財布があれば大丈夫です", style = MaterialTheme.typography.bodyLarge)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bring.forEach { ExpressiveBadgeChip(text = com.example.core.i18n.said(it)) }
                }
            }
            status.current?.let { now ->
                ExpressiveGradientButton(
                    text = "「${now.activity}」を終わりにする", icon = Icons.Default.Check,
                    onClick = { controller.setTimelineItemDone(now, true) },
                    modifier = Modifier.fillMaxWidth().testTag("today_done")
                )
            }
            if (status.todayItems.any { !it.isDone }) {
                ExpressiveTonalButton(
                    text = "遅れたので予定をずらす", icon = Icons.Default.Schedule, tint = tokens.warningColor,
                    onClick = onDelay, modifier = Modifier.fillMaxWidth().testTag("today_delay")
                )
            }
        }
    }
}

/** Offers what was planned for rain when it is likely to rain, and the way back when the sun comes out. */
@Composable
internal fun RainSwap(controller: TravelPlannerController, status: TripDayStatus, weather: WeatherForecastData?) {
    val wet = remember(status) { RainPlan.waiting(status.todayItems, status.day) }
    val swapped = remember(status) { status.todayItems.filter { !it.isDone && RainPlan.of(it)?.isSunny == true } }
    val rain = weather?.precipitationProbPercent ?: 0
    if (wet.isNotEmpty() && rain >= RAIN_LIKELY_PERCENT) {
        ExpressiveTonalButton(
            text = "雨 ${rain}%：雨の予定に入れ替える（${wet.size}件）", icon = Icons.Default.Umbrella,
            onClick = { controller.swapForRain(wet) }, modifier = Modifier.fillMaxWidth().testTag("today_rain_swap")
        )
    } else if (swapped.isNotEmpty() && rain < RAIN_LIKELY_PERCENT) {
        ExpressiveTonalButton(
            text = "晴れの予定に戻す（${swapped.size}件）", icon = Icons.Default.WbSunny,
            onClick = { controller.swapForRain(swapped) }, modifier = Modifier.fillMaxWidth().testTag("today_sun_swap")
        )
    }
}

private const val RAIN_LIKELY_PERCENT = 50

/** Running late: shows what moves, what cannot, and what no longer fits, before anything changes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DelayDayModal(controller: TravelPlannerController, status: TripDayStatus, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    var minutes by remember { mutableIntStateOf(30) }
    val plan = remember(state.timeline, state.foodPlans, status.day, status.nowMinutes, minutes) {
        TripDelay.plan(state.timeline, status.day, status.nowMinutes, minutes, state.foodPlans)
    }
    ExpressiveDialogShell(title = "遅れたら全部ずらす", subtitle = "このあとの予定をまとめて後ろへ", emoji = "calendar", onDismiss = onDismiss) {
        Column(
            modifier = Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()).testTag("delay_day"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TripDelay.CHOICES.forEach { choice ->
                    ExpressiveBadgeChip(
                        text = com.example.core.i18n.said("${choice}分遅れ"), selected = minutes == choice, onClick = { minutes = choice },
                        modifier = Modifier.testTag("delay_$choice")
                    )
                }
            }
            if (plan.moved.isEmpty()) {
                Text("ずらせる予定がありません。時刻を入れた予定だけを動かします", style = MaterialTheme.typography.bodyLarge)
            }
            if (plan.problems.isNotEmpty()) {
                Title("間に合わないもの")
                plan.problems.forEach { problem ->
                    Text(problemText(problem), style = MaterialTheme.typography.bodyLarge, color = tokens.dangerColor)
                }
            }
            if (plan.moved.isNotEmpty()) {
                Title("ずらす予定")
                plan.moved.forEach { Text("${it.from} → ${it.to}　${it.item.activity}", style = MaterialTheme.typography.bodyLarge) }
            }
            if (plan.fixed.isNotEmpty()) {
                Title("時刻が決まっているので動かさないもの")
                plan.fixed.forEach { Text(stopText(it), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            ExpressiveGradientButton(
                text = "${plan.moved.size}件を${minutes}分ずらす", icon = Icons.Default.Schedule, enabled = plan.moved.isNotEmpty(),
                onClick = { controller.delayDay(status.day, status.nowMinutes, minutes); onDismiss() },
                modifier = Modifier.fillMaxWidth().testTag("delay_apply")
            )
            Text(
                "行程の画面の「元に戻す」で、いつでも戻せます",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun problemText(problem: TripDelayPlan.Problem): String = when (problem.reason) {
    TripDelayPlan.Reason.MISSES_FIXED -> "${problem.item.activity}：${problem.newTime}になり、${problem.blockedBy?.let(::stopText)}に間に合いません"
    TripDelayPlan.Reason.TOO_LATE -> "${problem.item.activity}：${problem.newTime}になり、夜遅くなります"
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
