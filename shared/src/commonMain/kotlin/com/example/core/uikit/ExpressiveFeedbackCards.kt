package com.example.core.uikit

import kotlin.math.roundToInt
import com.example.core.i18n.said
import androidx.compose.foundation.layout.widthIn
import com.example.core.designsystem.styleShape
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformClickableCursor
import com.example.domain.AlertSeverity
import com.example.domain.BudgetCategorySegment
import com.example.domain.TripHealthAlert
import com.example.domain.TripHealthReport

/**
 * Signature Material 3 Expressive Morphing `ContainedLoadingIndicator`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingPulse(
    label: String,
    modifier: Modifier = Modifier
) {
    @Suppress("NAME_SHADOWING") val label = said(label)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isPureGlass()) GlassDrops(Modifier.size(48.dp), MaterialTheme.colorScheme.primary)
        else ContainedLoadingIndicator(
            modifier = Modifier.size(48.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ExpressiveEmptyState(
    glyph: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    @Suppress("NAME_SHADOWING") val title = said(title)
    @Suppress("NAME_SHADOWING") val subtitle = said(subtitle)
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveShapeMedallion(
                emoji = glyph,
                lobes = 9,
                size = 58.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                ExpressiveTonalButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun ExpressiveStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    glyph: String? = null
) {
    StyledSurface(
        modifier = modifier,
        shape = styleShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (LocalUiStyle.current.original) BorderStroke(0.9.dp, accent.copy(alpha = 0.25f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!glyph.isNullOrBlank()) {
                CustomGlyphIcon(glyph = glyph, size = 18.dp, tintOverride = accent)
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                LiquidText(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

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
    if (isPureGlass()) {
        // Glass does not count up: the signs flow over into the new number.
        LiquidText("$prefix${if (formatThousands) targetValue.formatGrouped() else targetValue}$suffix", modifier, color, style, fontWeight)
        return
    }
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_animated_counter"
    )
    val formatted = if (formatThousands) animated.formatGrouped() else animated.toString()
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

@Composable
fun ExpressiveQuickSearchBar(
    placeholder: String? = null,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val resolvedPlaceholder = placeholder ?: strings.searchPlaceholder
    val resolvedBadge = badgeText ?: strings.searchBadge
    val plain = LocalUiStyle.current.plainM3e

    StyledSurface(
        onClick = onClick,
        modifier = modifier
            // 24dp from the window edge at rest, of which the screen itself gives 16.
            .then(if (plain) Modifier.padding(horizontal = 8.dp).widthIn(max = 720.dp) else Modifier)
            .fillMaxWidth()
            .heightIn(min = if (plain) 56.dp else 54.dp)
            .platformClickableCursor()
            .testTag("quick_search_trigger_bar"),
        shape = if (plain) CircleShape else styleShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (plain) 0.dp else 2.dp,
        border = if (LocalUiStyle.current.original) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                    contentDescription = resolvedBadge,
                    tint = if (plain) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (plain) 24.dp else 20.dp)
                )
                Text(
                    text = resolvedPlaceholder,
                    style = if (plain) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (plain) CustomGlyphIcon(glyph = "sparkles", size = 24.dp, tintOverride = MaterialTheme.colorScheme.onSurfaceVariant) else ExpressiveBadgeChip(
                text = resolvedBadge,
                glyph = "sparkles",
                selected = true
            )
        }
    }
}

@Composable
fun TripHealthDiagnosticsCard(
    report: TripHealthReport,
    onAlertClick: (TripHealthAlert) -> Unit,
    onOpenItinerary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val ui = strings.uiKit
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
                        size = 66.dp,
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(ui.diagTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ExpressiveBadgeChip(
                            text = if (report.alerts.isEmpty()) ui.diagAllClear else ui.diagAlertCountFmt.fmt(report.alerts.size),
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
                            text = "${ui.diagNextPrefix} ${strings.itinerary.dayLabelFmt.fmt(next.day)} ${next.time} ${next.activity}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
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
                label = ui.diagTimelineLabel,
                value = "${report.timelineCount}",
                glyph = "calendar",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = ui.diagPackingLabel,
                value = "${report.packingPercent}%",
                accent = if (report.packingPercent == 100) tokens.successColor else MaterialTheme.colorScheme.secondary,
                glyph = "backpack",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = ui.diagMembersLabel,
                value = "${report.memberCount}",
                accent = tokens.successColor,
                glyph = "avatar_family",
                modifier = Modifier.weight(1f)
            )
            ExpressiveStatPill(
                label = ui.diagSavedShioriLabel,
                value = "${report.savedShioriCount}",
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
                    StyledSurface(
                        onClick = { onAlertClick(alert) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .platformClickableCursor()
                            .testTag("health_alert_${alert.id}"),
                        shape = styleShape(18.dp),
                        color = accent.copy(alpha = 0.12f),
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
                                        maxLines = 2,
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
                ExpressiveActionChip(
                    text = ui.diagActionTimeline,
                    glyph = "calendar",
                    selected = true,
                    onClick = onOpenItinerary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetBreakdownBar(
    segments: List<BudgetCategorySegment>,
    modifier: Modifier = Modifier
) {
    if (segments.isEmpty()) return
    if (streamShown()) {
        WaterLevels(segments, modifier)
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
        ) {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@Canvas
            var cursorX = 0f
            val gapPx = 4f
            val usableW = (w - gapPx * (segments.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
            segments.forEachIndexed { idx, seg ->
                val remaining = (w - cursorX).coerceAtLeast(0f)
                if (remaining <= 0f) return@forEachIndexed
                val segW = (usableW * seg.ratio).coerceAtLeast(6f).coerceAtMost(remaining)
                drawRoundRect(
                    color = Color(seg.colorHex),
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segW, h),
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
                        text = "${seg.label} ${(seg.ratio * 100).roundToInt()}% (¥${seg.amount.formatGrouped()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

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
        if (size.width <= 2f || size.height <= 2f) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        if (!isFirst) {
            drawLine(
                color = lineColor,
                start = Offset(cx, 0f),
                end = Offset(cx, (cy - 8.dp.toPx()).coerceAtLeast(0f)),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        if (!isLast) {
            drawLine(
                color = lineColor,
                start = Offset(cx, (cy + 8.dp.toPx()).coerceAtMost(size.height)),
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
