package com.example.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.core.uikit.AdaptiveBentoPair as UiKitAdaptiveBentoPair
import com.example.core.uikit.AnimatedCounterText as UiKitAnimatedCounterText
import com.example.core.uikit.BudgetBreakdownBar as UiKitBudgetBreakdownBar
import com.example.core.uikit.ExpressiveQuickSearchBar as UiKitExpressiveQuickSearchBar
import com.example.core.uikit.ExpressiveTripProgressStrip as UiKitExpressiveTripProgressStrip
import com.example.core.uikit.TimelineSpineNode as UiKitTimelineSpineNode
import com.example.core.uikit.TripHealthDiagnosticsCard as UiKitTripHealthDiagnosticsCard
import com.example.domain.BudgetCategorySegment
import com.example.domain.TripHealthAlert
import com.example.domain.TripHealthReport

@Composable
fun AnimatedCounterText(
    targetValue: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    formatThousands: Boolean = false,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.Bold
) = UiKitAnimatedCounterText(
    targetValue = targetValue,
    modifier = modifier,
    prefix = prefix,
    suffix = suffix,
    formatThousands = formatThousands,
    style = style,
    color = color,
    fontWeight = fontWeight
)

@Composable
fun ExpressiveQuickSearchBar(
    placeholder: String? = null,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) = UiKitExpressiveQuickSearchBar(
    placeholder = placeholder,
    badgeText = badgeText,
    onClick = onClick,
    modifier = modifier
)

@Composable
fun TripHealthDiagnosticsCard(
    report: TripHealthReport,
    onAlertClick: (TripHealthAlert) -> Unit,
    onOpenItinerary: () -> Unit,
    modifier: Modifier = Modifier
) = UiKitTripHealthDiagnosticsCard(
    report = report,
    onAlertClick = onAlertClick,
    onOpenItinerary = onOpenItinerary,
    modifier = modifier
)

@Composable
fun BudgetBreakdownBar(
    segments: List<BudgetCategorySegment>,
    modifier: Modifier = Modifier
) = UiKitBudgetBreakdownBar(
    segments = segments,
    modifier = modifier
)

@Composable
fun TimelineSpineNode(
    isFirst: Boolean,
    isLast: Boolean,
    hasConflict: Boolean,
    modifier: Modifier = Modifier
) = UiKitTimelineSpineNode(
    isFirst = isFirst,
    isLast = isLast,
    hasConflict = hasConflict,
    modifier = modifier
)

@Composable
fun AdaptiveBentoPair(
    isWide: Boolean,
    firstWeight: Float = 1f,
    secondWeight: Float = 1f,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) = UiKitAdaptiveBentoPair(
    isWide = isWide,
    firstWeight = firstWeight,
    secondWeight = secondWeight,
    first = first,
    second = second
)

@Composable
fun ExpressiveTripProgressStrip(
    readinessScore: Int,
    readinessGrade: String,
    packingDone: Int,
    packingTotal: Int,
    alertCount: Int,
    onAiOptimizeClick: () -> Unit,
    modifier: Modifier = Modifier
) = UiKitExpressiveTripProgressStrip(
    readinessScore = readinessScore,
    readinessGrade = readinessGrade,
    packingDone = packingDone,
    packingTotal = packingTotal,
    alertCount = alertCount,
    onAiOptimizeClick = onAiOptimizeClick,
    modifier = modifier
)
