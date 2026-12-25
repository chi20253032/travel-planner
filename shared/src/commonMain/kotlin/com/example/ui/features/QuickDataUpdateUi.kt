package com.example.ui.features

import com.example.core.uikit.glassHero
import com.example.core.uikit.wellOut
import com.example.core.uikit.wellIn
import com.example.core.uikit.pureLiquid
import com.example.core.designsystem.LocalUiStyle
import com.example.core.uikit.isPureGlass
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.example.core.uikit.StyledSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.UpdateProgressStyle
import com.example.service.UpdateScreenLayout
import com.example.service.UpdateScreenMotif
import com.example.service.UpdateScreenThemeConfig
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Safe Server-Driven UI (SDUI) startup overlay for Data Update v2.
 * Supports 4 declarative layouts, 5 animated Canvas motifs, 3 progress bar styles,
 * validated hex accent/gradient colors, localized tips & highlights, and an instant
 * safety fallback to the default Liquid Glass appearance when [useDefaultTheme] is enabled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickDataUpdateStartupOverlay(
    phase: QuickDataUpdatePhase,
    currentRevision: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sduiTheme: UpdateScreenThemeConfig = UpdateScreenThemeConfig.DEFAULT,
    useDefaultTheme: Boolean = false
) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val language = strings.language
    val isJa = AppLanguage.resolveEffective(language) == AppLanguage.JA
    val visible = phase !is QuickDataUpdatePhase.Idle

    val activeTheme = if (useDefaultTheme) UpdateScreenThemeConfig.DEFAULT else sduiTheme.sanitized()
    val layout = activeTheme.resolveLayout()
    val motif = activeTheme.resolveMotif()
    val progressStyle = activeTheme.resolveProgressStyle()

    LaunchedEffect(phase) {
        when (phase) {
            is QuickDataUpdatePhase.Completed -> {
                delay(if (phase.wasUpdated) 1700L else 850L)
                onDismiss()
            }
            is QuickDataUpdatePhase.OfflineFallback -> {
                delay(950L)
                onDismiss()
            }
            else -> Unit
        }
    }

    val pure = LocalUiStyle.current.pureLiquid
    val enterAnim = if (pure) wellIn() else if (layout == UpdateScreenLayout.MINIMAL_STRIP) {
        fadeIn() + slideInVertically { -it / 2 }
    } else {
        fadeIn() + scaleIn(initialScale = 0.94f)
    }
    val exitAnim = if (pure) wellOut() else if (layout == UpdateScreenLayout.MINIMAL_STRIP) {
        fadeOut() + slideOutVertically { -it / 2 }
    } else {
        fadeOut()
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterAnim,
        exit = exitAnim,
        modifier = modifier
    ) {
        val progress = when (phase) {
            is QuickDataUpdatePhase.Idle -> 0f
            is QuickDataUpdatePhase.Checking -> phase.progress
            is QuickDataUpdatePhase.Downloading -> phase.progress
            is QuickDataUpdatePhase.Applying -> phase.progress
            is QuickDataUpdatePhase.Completed -> 1f
            is QuickDataUpdatePhase.OfflineFallback -> 1f
        }.coerceIn(0f, 1f)

        val defaultTitle = when (phase) {
            is QuickDataUpdatePhase.Completed -> if (phase.wasUpdated) {
                if (isJa) "データ更新完了" else "Data Updated"
            } else {
                if (isJa) "データは最新です" else "Data Up to Date"
            }
            is QuickDataUpdatePhase.OfflineFallback -> if (isJa) "オフラインモード" else "Offline Cache Active"
            else -> if (isJa) "データ更新チェック" else "Checking Data Update"
        }
        val title = when (phase) {
            is QuickDataUpdatePhase.Checking,
            is QuickDataUpdatePhase.Downloading,
            is QuickDataUpdatePhase.Applying -> activeTheme.localizedTitle(language, defaultTitle)
            else -> defaultTitle
        }
        val statusText = when (phase) {
            is QuickDataUpdatePhase.Checking -> activeTheme.localizedSubtitle(
                language,
                if (isJa) "新しいデータがあるか確認しています" else "Checking lightweight data manifest..."
            )
            is QuickDataUpdatePhase.Downloading -> when {
                phase.totalCount > 0 -> if (isJa) {
                    "差分パックを取得中 (${phase.completedCount}/${phase.totalCount} · ${QuickDataUpdateService.formatBytes(phase.sizeBytes)})"
                } else {
                    "Downloading packs (${phase.completedCount}/${phase.totalCount} · ${QuickDataUpdateService.formatBytes(phase.sizeBytes)})"
                }
                else -> if (isJa) {
                    "差分データを取得中 (${QuickDataUpdateService.formatBytes(phase.sizeBytes)})..."
                } else {
                    "Downloading patch (${QuickDataUpdateService.formatBytes(phase.sizeBytes)})..."
                }
            }
            is QuickDataUpdatePhase.Applying -> if (isJa) "安全なテーマとデータを反映しています..." else "Applying safe theme & content packs..."
            is QuickDataUpdatePhase.Completed -> when {
                phase.needsAppUpdate -> if (isJa) "新しいデータにはアプリ本体の更新が必要です" else "The new data needs a newer app"
                phase.changes.isNotEmpty() -> dataChangesText(phase.changes, isJa)
                phase.remoteMissing -> if (isJa) "同梱データで起動します" else "Using bundled data"
                phase.wasUpdated -> {
                    val packInfo = if (phase.updatedPackCount > 0) {
                        if (isJa) " · パック${phase.updatedPackCount}件" else " · ${phase.updatedPackCount} packs"
                    } else ""
                    if (isJa) {
                        "${QuickDataUpdateService.formatBytes(phase.sizeBytes)}$packInfo · ${phase.elapsedMs}ms で更新"
                    } else {
                        "Updated ${QuickDataUpdateService.formatBytes(phase.sizeBytes)}$packInfo in ${phase.elapsedMs}ms"
                    }
                }
                else -> if (isJa) "確認完了 (${phase.elapsedMs}ms)" else "Verified in ${phase.elapsedMs}ms"
            }
            is QuickDataUpdatePhase.OfflineFallback -> if (isJa) {
                "通信できないためローカルデータを使用します"
            } else {
                "Using cached local data"
            }
            is QuickDataUpdatePhase.Idle -> ""
        }
        val revisionLabel = when (phase) {
            is QuickDataUpdatePhase.Downloading -> phase.revision
            is QuickDataUpdatePhase.Applying -> phase.revision
            is QuickDataUpdatePhase.Completed -> phase.revision
            is QuickDataUpdatePhase.OfflineFallback -> phase.revision
            else -> currentRevision.ifBlank { QuickDataUpdateService.BUNDLED_DATA_REVISION }
        }
        val noticeText = (phase as? QuickDataUpdatePhase.Completed)?.notice.orEmpty()
        val accentColor = UpdateScreenThemeConfig.parseHexToArgbLong(activeTheme.validAccentHex())
            ?.let { Color(it) }
            ?: MaterialTheme.colorScheme.primary
        val gradStart = UpdateScreenThemeConfig.parseHexToArgbLong(activeTheme.validGradientStartHex())
            ?.let { Color(it) }
        val gradEnd = UpdateScreenThemeConfig.parseHexToArgbLong(activeTheme.validGradientEndHex())
            ?.let { Color(it) }
        val hasCustomHeroGradient = gradStart != null && gradEnd != null &&
            (layout == UpdateScreenLayout.SEASONAL_HERO || layout == UpdateScreenLayout.EDITORIAL)
        val tipText = activeTheme.localizedTips(language).let { tips ->
            if (tips.isEmpty()) "" else tips[(progress * tips.size).toInt().coerceIn(0, tips.lastIndex)]
        }
        val highlights = activeTheme.sanitizedHighlights()

        val alignment = if (layout == UpdateScreenLayout.MINIMAL_STRIP) {
            Alignment.TopCenter
        } else {
            Alignment.Center
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (layout == UpdateScreenLayout.MINIMAL_STRIP) Color.Transparent
                    else Color.Black.copy(alpha = 0.34f)
                )
                .clickable { onDismiss() }
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = alignment
        ) {
            when (layout) {
                UpdateScreenLayout.SEASONAL_HERO, UpdateScreenLayout.EDITORIAL -> {
                    val start = gradStart ?: MaterialTheme.colorScheme.primaryContainer
                    val end = gradEnd ?: MaterialTheme.colorScheme.secondaryContainer
                    val onHero = if ((start.luminance() + end.luminance()) / 2f < 0.45f) {
                        Color.White
                    } else {
                        Color(0xFF0F172A)
                    }
                    val cardShape = RoundedCornerShape(
                        if (layout == UpdateScreenLayout.EDITORIAL) 20.dp else 30.dp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .then(
                                if (pure) Modifier.glassHero(cardShape, listOf(start, end), onHero)
                                else Modifier.clip(cardShape).background(Brush.linearGradient(listOf(start, end)))
                                    .border(1.dp, accentColor.copy(alpha = 0.42f), cardShape)
                            )
                            .testTag("quick_data_update_overlay")
                    ) {
                        SduiMotifCanvas(
                            motif = motif,
                            accent = accentColor,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StyledSurface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = accentColor.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = activeTheme.badgeLabel.ifBlank { "Rev. $revisionLabel" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasCustomHeroGradient) onHero else accentColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "Rev. $revisionLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onHero.copy(alpha = 0.78f)
                                )
                            }
                            Text(
                                text = title,
                                style = if (layout == UpdateScreenLayout.EDITORIAL) {
                                    MaterialTheme.typography.headlineSmall
                                } else {
                                    MaterialTheme.typography.titleLarge
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = onHero
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = onHero.copy(alpha = 0.88f)
                            )
                            SduiProgressBar(
                                style = progressStyle,
                                progress = progress,
                                accentColor = if (phase is QuickDataUpdatePhase.OfflineFallback) tokens.warningColor else accentColor,
                                trackColor = onHero.copy(alpha = 0.20f)
                            )
                            if (highlights.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    highlights.forEach { hl ->
                                        ExpressiveBadgeChip(
                                            text = hl.localizedLabel(language),
                                            glyph = hl.glyph,
                                            color = accentColor,
                                            selected = false
                                        )
                                    }
                                }
                            }
                            if (noticeText.isNotBlank()) {
                                Text(
                                    text = noticeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onHero.copy(alpha = 0.92f)
                                )
                            } else if (tipText.isNotBlank()) {
                                Text(
                                    text = "TIP: $tipText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onHero.copy(alpha = 0.76f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = strings.tapToSkip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onHero.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }

                UpdateScreenLayout.MINIMAL_STRIP -> {
                    LiquidGlassCard(
                        cornerRadius = 22.dp,
                        strong = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                            .testTag("quick_data_update_overlay")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExpressiveBadgeChip(
                                text = "Rev. $revisionLabel",
                                glyph = "sparkles",
                                color = accentColor,
                                selected = phase is QuickDataUpdatePhase.Completed
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        SduiProgressBar(
                            style = progressStyle,
                            progress = progress,
                            accentColor = if (phase is QuickDataUpdatePhase.OfflineFallback) tokens.warningColor else accentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                UpdateScreenLayout.GLASS_CARD -> {
                    LiquidGlassCard(
                        cornerRadius = 28.dp,
                        strong = true,
                        glowAccent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 390.dp)
                            .testTag("quick_data_update_overlay")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            ExpressiveBadgeChip(
                                text = "Rev. $revisionLabel",
                                glyph = "sparkles",
                                selected = phase is QuickDataUpdatePhase.Completed,
                                color = if (phase is QuickDataUpdatePhase.OfflineFallback) tokens.warningColor else accentColor
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SduiProgressBar(
                            style = progressStyle,
                            progress = progress,
                            accentColor = if (phase is QuickDataUpdatePhase.OfflineFallback) tokens.warningColor else accentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (noticeText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = noticeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else if (tipText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "TIP: $tipText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.tapToSkip,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SduiProgressBar(
    style: UpdateProgressStyle,
    progress: Float,
    accentColor: Color,
    trackColor: Color
) {
    when (style) {
        UpdateProgressStyle.WAVE -> {
            ExpressiveWaveProgressBar(progress = progress, height = 10.dp)
        }
        UpdateProgressStyle.SEGMENTED -> {
            val segments = 8
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (i in 0 until segments) {
                    val threshold = (i + 1).toFloat() / segments.toFloat()
                    val fillAlpha = when {
                        progress >= threshold -> 1f
                        progress > i.toFloat() / segments.toFloat() -> 0.55f
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (fillAlpha > 0f) accentColor.copy(alpha = fillAlpha) else trackColor)
                    )
                }
            }
        }
        UpdateProgressStyle.LINEAR -> {
            if (isPureGlass()) ExpressiveWaveProgressBar(progress, gradientColors = listOf(accentColor))
            else LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
            )
        }
    }
}

@Composable
private fun SduiMotifCanvas(
    motif: UpdateScreenMotif,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sdui_motif")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sdui_drift"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val phase = drift * 2f * PI.toFloat()
        when (motif) {
            UpdateScreenMotif.AURORA -> {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * (0.25f + 0.14f * sin(phase)), h * 0.18f),
                        radius = w * 0.65f
                    ),
                    topLeft = Offset(-w * 0.2f, -h * 0.35f),
                    size = Size(w * 1.1f, h * 0.9f)
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF818CF8).copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * (0.78f - 0.12f * sin(phase)), h * 0.85f),
                        radius = w * 0.55f
                    ),
                    topLeft = Offset(w * 0.2f, h * 0.25f),
                    size = Size(w * 0.95f, h * 0.8f)
                )
            }
            UpdateScreenMotif.SNOW -> {
                for (i in 0 until 14) {
                    val x = ((i * 73 % 100) / 100f) * w + 10f * sin(phase + i)
                    val y = (((i * 29 / 100f) + drift) % 1f) * h
                    drawCircle(
                        color = Color.White.copy(alpha = 0.30f),
                        radius = (2.5f + (i % 3) * 1.6f),
                        center = Offset(x, y)
                    )
                }
            }
            UpdateScreenMotif.SAKURA -> {
                for (i in 0 until 10) {
                    val x = ((i * 83 % 100) / 100f) * w + 14f * sin(phase + i)
                    val y = (((i * 19 / 100f) + drift) % 1f) * h
                    drawOval(
                        color = accent.copy(alpha = 0.24f),
                        topLeft = Offset(x, y),
                        size = Size(12f, 7f)
                    )
                }
            }
            UpdateScreenMotif.SUNSET -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.18f),
                        radius = w * 0.52f
                    ),
                    radius = w * 0.52f,
                    center = Offset(w * 0.82f, h * 0.18f)
                )
            }
            UpdateScreenMotif.WAVE -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(w * 0.85f, h * (0.25f + 0.08f * sin(phase))),
                        radius = w * 0.6f
                    ),
                    radius = w * 0.6f,
                    center = Offset(w * 0.85f, h * (0.25f + 0.08f * sin(phase)))
                )
            }
        }
    }
}

/**
 * Backward-compatible alias that delegates to the unified Data + App Update Center.
 */
@Composable
fun QuickDataUpdateCard(
    controller: com.example.ui.state.TravelPlannerController,
    modifier: Modifier = Modifier
) {
    UnifiedUpdateCenterCard(controller = controller, modifier = modifier)
}

/** What an update has brought, for example 季節スポット +16・お知らせ +1. */
internal fun dataChangesText(changes: Map<String, Int>, isJa: Boolean): String =
    changes.entries.joinToString(if (isJa) "・" else ", ") { (id, count) ->
        val name = when (id) {
            com.example.service.RemotePackIds.TEMPLATES -> if (isJa) "テンプレート" else "Templates"
            com.example.service.RemotePackIds.SEASONAL_SPOTS -> if (isJa) "季節スポット" else "Seasonal spots"
            com.example.service.RemotePackIds.SHIORI_AI_PROMPTS -> if (isJa) "AI・しおり" else "AI & booklet"
            else -> if (isJa) "お知らせ" else "Notices"
        }
        if (count > 0) "$name +$count" else name
    }
