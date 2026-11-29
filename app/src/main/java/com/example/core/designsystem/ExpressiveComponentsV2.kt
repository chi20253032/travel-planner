package com.example.core.designsystem

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AlertSeverity
import com.example.domain.BudgetCategorySegment
import com.example.domain.TripHealthAlert
import com.example.domain.TripHealthReport

/**
 * Spring-animated integer readout for smooth KPI transitions (scores, counts, JPY totals).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
) {
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "animated_counter"
    )
    val formatted = if (formatThousands) "%,d".format(animated) else animated.toString()
    Text(
        text = "$prefix$formatted$suffix",
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Spotlight-style universal search trigger bar that launches the Global Command Palette.
 */
@Composable
fun ExpressiveQuickSearchBar(
    placeholder: String = "旅程・持ち物・食事・機能を一括検索...",
    badgeText: String = "検索ハブ",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("quick_search_trigger_bar"),
        shape = RoundedCornerShape(24.dp),
        color = tokens.glassContainerStrong,
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.horizontalGradient(
                listOf(tokens.glassBorderStart, tokens.accentGradient.first().copy(alpha = 0.45f), tokens.glassBorderEnd)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "一括検索",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ExpressiveBadgeChip(
                text = badgeText,
                glyph = "sparkles",
                selected = true
            )
        }
    }
}

/**
 * Executive Trip Health & Diagnostics Bento Card backed by [TripAnalyticsEngine].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripHealthDiagnosticsCard(
    report: TripHealthReport,
    onAlertClick: (TripHealthAlert) -> Unit,
    onOpenItinerary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val scoreColor = when {
        report.readinessScore >= 80 -> tokens.successColor
        report.readinessScore >= 50 -> MaterialTheme.colorScheme.primary
        else -> tokens.warningColor
    }

    LiquidGlassCard(
        cornerRadius = 30.dp,
        strong = true,
        glowAccent = report.alerts.any { it.severity == AlertSeverity.ACTION_REQUIRED },
        modifier = modifier.testTag("trip_health_diagnostics_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ExpressiveCircularWavyProgress(
                        progress = report.readinessScore / 100f,
                        size = 64.dp,
                        color = scoreColor
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedCounterText(
                            targetValue = report.readinessScore,
                            suffix = "%",
                            style = MaterialTheme.typography.labelLarge,
                            color = scoreColor
                        )
                        Text(
                            text = "Rank ${report.readinessGrade}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("旅のヘルス診断＆準備度", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ExpressiveBadgeChip(
                            text = if (report.alerts.isEmpty()) "オールクリア" else "確認 ${report.alerts.size}件",
                            color = if (report.alerts.isEmpty()) tokens.successColor else tokens.warningColor,
                            selected = report.alerts.isNotEmpty()
                        )
                    }
                    Text(
                        text = report.readinessSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    report.nextEvent?.let { next ->
                        Text(
                            text = "次の予定: Day${next.day} ${next.time} ${next.activity}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveStatPill(
                label = "行程",
                value = "${report.timelineCount}件",
                glyph = "calendar",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = "持ち物",
                value = "${report.packingPercent}%",
                accent = if (report.packingPercent == 100) tokens.successColor else MaterialTheme.colorScheme.secondary,
                glyph = "backpack",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = "メンバー",
                value = "${report.memberCount}名",
                accent = tokens.successColor,
                glyph = "avatar_family",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = "しおり",
                value = "${report.savedShioriCount}冊",
                accent = MaterialTheme.colorScheme.tertiary,
                glyph = "book_open",
                modifier = Modifier.weight(1f)
            )
        }

        if (report.alerts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.alerts.take(3).forEach { alert ->
                    val accent = when (alert.severity) {
                        AlertSeverity.ACTION_REQUIRED -> tokens.dangerColor
                        AlertSeverity.WARNING -> tokens.warningColor
                        AlertSeverity.INFO -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onAlertClick(alert) }
                            .testTag("health_alert_${alert.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = accent.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                CustomGlyphIcon(glyph = alert.glyph, size = 18.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alert.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = alert.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = alert.actionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (report.timelineCount > 0) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ExpressiveBadgeChip(
                    text = "行程タイムラインを見る",
                    glyph = "calendar",
                    selected = true,
                    onClick = onOpenItinerary
                )
            }
        }
    }
}

/**
 * Multi-segment visual stacked horizontal bar chart + legend for planned travel budget.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetBreakdownBar(
    segments: List<BudgetCategorySegment>,
    modifier: Modifier = Modifier
) {
    if (segments.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
        ) {
            val w = size.width
            val h = size.height
            var cursorX = 0f
            val gapPx = 4f
            val usableW = (w - gapPx * (segments.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
            segments.forEachIndexed { idx, seg ->
                val segW = (usableW * seg.ratio).coerceAtLeast(6f)
                drawRoundRect(
                    color = Color(seg.colorHex),
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segW.coerceAtMost(w - cursorX), h),
                    cornerRadius = CornerRadius(h / 2f, h / 2f)
                )
                cursorX += segW + if (idx < segments.lastIndex) gapPx else 0f
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            segments.forEach { seg ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(seg.colorHex))
                    )
                    Text(
                        text = "${seg.label} ${(seg.ratio * 100).toInt()}% (¥${"%,d".format(seg.amount)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Connected vertical timeline rail column with glowing node dot & top/bottom connectors.
 */
@Composable
fun TimelineSpineNode(
    isFirst: Boolean,
    isLast: Boolean,
    hasConflict: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val nodeColor = if (hasConflict) tokens.dangerColor else MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)

    Canvas(
        modifier = modifier
            .width(22.dp)
            .height(74.dp)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        if (!isFirst) {
            drawLine(
                color = lineColor,
                start = Offset(cx, 0f),
                end = Offset(cx, cy - 8.dp.toPx()),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        if (!isLast) {
            drawLine(
                color = lineColor,
                start = Offset(cx, cy + 8.dp.toPx()),
                end = Offset(cx, size.height),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        drawCircle(
            color = nodeColor.copy(alpha = 0.22f),
            radius = 9.dp.toPx(),
            center = Offset(cx, cy)
        )
        drawCircle(
            color = nodeColor,
            radius = 5.dp.toPx(),
            center = Offset(cx, cy)
        )
    }
}

/**
 * Responsive 2-column Bento layout helper for Medium/Expanded windows with graceful 1-column fallback.
 */
@Composable
fun AdaptiveBentoPair(
    isWide: Boolean,
    firstWeight: Float = 1f,
    secondWeight: Float = 1f,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            first(Modifier.weight(firstWeight))
            second(Modifier.weight(secondWeight))
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    }
}
