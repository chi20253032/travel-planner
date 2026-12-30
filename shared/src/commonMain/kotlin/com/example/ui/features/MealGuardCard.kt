package com.example.ui.features

import com.example.core.designsystem.titleWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import com.example.core.i18n.SaidText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.platformCurrentTimeMillis
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.domain.MealLevel
import com.example.domain.TripAutoMode
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.delay

/**
 * One-tap meal log that says when to eat again and warns about food stops planned too close together.
 * [showPlanWarnings] is for the planning screens; the home screen keeps only what matters right now.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealGuardCard(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier,
    showPlanWarnings: Boolean = true
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val prefs = state.prefs

    var tickMs by remember { mutableLongStateOf(platformCurrentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            controller.pruneMealLog()
            delay(30_000L)
            tickMs = platformCurrentTimeMillis()
        }
    }
    val nowMs = remember(tickMs, prefs.mealLogJson, prefs.mealStartedAtMs) { platformCurrentTimeMillis() }
    val status = remember(nowMs, prefs.mealLogJson, prefs.mealStartedAtMs) {
        MealGuard.status(prefs.mealLogJson, prefs.mealStartedAtMs, nowMs)
    }
    val stops = remember(state.foodPlans, state.timeline) { MealGuard.stops(state.foodPlans, state.timeline) }
    val day = state.activePlan?.takeIf { TripAutoMode.ongoingTrip(listOf(it), state.timeline) != null }?.let { TripAutoMode.dayNumber(it) }
    val nextWarning = MealGuard.nextStopWarning(status, stops, day, nowMs)
    val planWarnings = remember(stops, showPlanWarnings) { if (showPlanWarnings) MealGuard.planWarnings(stops) else emptyList() }
    val eating = status.level == MealLevel.EATING
    val sick = status.level == MealLevel.SICK

    LiquidGlassCard(cornerRadius = 28.dp, strong = sick, modifier = modifier.testTag("meal_guard_card")) {
        ExpressiveSectionHeader(
            title = "食べすぎ防止",
            subtitle = status.title,
            emoji = if (sick) "medical" else "food_bento"
        ) {
            if (status.todayPoints > 0) {
                ExpressiveBadgeChip(
                    text = "今日 ${status.todayPoints}/${MealGuard.DAILY_POINT_GUIDE}",
                    color = if (status.isOverDailyGuide) tokens.warningColor else tokens.successColor,
                    selected = true
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(text = status.advice, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("meal_guard_advice"))
        nextWarning?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = titleWeight(),
                color = tokens.warningColor,
                modifier = Modifier.testTag("meal_guard_next_warning")
            )
        }
        Spacer(Modifier.height(10.dp))
        if (!eating && !sick) {
            ExpressiveGradientButton(
                text = "いただきます（15分後にお知らせ）",
                onClick = { controller.startMeal() },
                modifier = Modifier.fillMaxWidth().testTag("meal_guard_start")
            )
            Spacer(Modifier.height(10.dp))
        }
        if (!sick) {
            Text(
                text = if (eating) "食べ終わったら、どのくらい食べたか押してください" else "もう食べた場合は、量を押すだけでも記録できます",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MealAmount.entries.filter { !sick && it != MealAmount.SICK }.forEach { amount ->
                ExpressiveActionChip(
                    text = amount.labelJa,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = { controller.logMeal(amount) },
                    modifier = Modifier.testTag("meal_guard_${amount.name.lowercase()}")
                )
            }
            if (!sick) {
                ExpressiveTonalButton(
                    text = MealAmount.SICK.labelJa,
                    tint = tokens.warningColor,
                    onClick = { controller.logMeal(MealAmount.SICK) },
                    modifier = Modifier.testTag("meal_guard_sick")
                )
            }
            if (eating || prefs.mealLogJson.length > 2) {
                ExpressiveTonalButton(
                    text = if (eating) "食事をやめる（記録しない）" else "直前の記録を取り消す",
                    onClick = { controller.undoMeal() },
                    modifier = Modifier.testTag("meal_guard_undo")
                )
            }
        }
        if (planWarnings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "食事の予定が詰まっています",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.warningColor
            )
            planWarnings.take(5).forEach { Text(text = "・$it", style = MaterialTheme.typography.bodySmall) }
            if (planWarnings.size > 5) Text(text = "ほか${planWarnings.size - 5}件", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "時間や量は一般的な目安です。記録は家族共有やアプリのクラウド保存には送らず、1日たつと削除します",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
