package com.example.core.uikit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.PureGlassMotion
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformPlayHaptic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExpressiveGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    gradientColors: List<Color>? = null
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_btn_scale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed && enabled) 16.dp else 40.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_btn_shape_morph"
    )
    val colors = gradientColors ?: tokens.accentGradient
    val flowingBrush = rememberFlowingGradientBrush(colors = colors, spanPx = 420f, verticalRatio = 0.15f)
    val shape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))

    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .shadow(
                elevation = if (enabled) 9.dp else 0.dp,
                shape = shape,
                ambientColor = colors.first().copy(alpha = 0.36f),
                spotColor = colors.last().copy(alpha = 0.36f)
            )
            .clip(shape)
            .background(flowingBrush)
            .border(1.1.dp, Color.White.copy(alpha = 0.42f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    platformPlayHaptic("CLICK")
                    onClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpressiveTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_tonal_scale"
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled) 14.dp else 26.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_tonal_corner"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val containerColor = tint.copy(alpha = if (tokens.isDark) 0.22f else 0.13f)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(containerColor, shape)
            .border(1.dp, tint.copy(alpha = 0.34f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    platformPlayHaptic("TICK")
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = tint,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpressiveSegmentedGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val tokens = LocalLiquidGlassTokens.current
    val activePillBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 320f, verticalRatio = 0.25f)
    val trackShape = RoundedCornerShape(24.dp)
    val trackBg = if (tokens.isDark) tokens.glassContainer else Color.White.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(trackBg, trackShape)
            .border(1.1.dp, tokens.glassBorderStart.copy(alpha = 0.7f), trackShape)
    ) {
        val rowMod = if (scrollable) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(4.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(4.dp)
        }
        Row(
            modifier = rowMod,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.96f else 1f,
                    animationSpec = PureGlassMotion.fastSpatial(),
                    label = "uikit_seg_scale_$index"
                )
                val pillCorner by animateDpAsState(
                    targetValue = if (isSelected) 20.dp else 14.dp,
                    animationSpec = PureGlassMotion.fastSpatial(),
                    label = "uikit_seg_corner_$index"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = PureGlassMotion.fastEffects(),
                    label = "uikit_seg_fg_$index"
                )
                val pillShape = RoundedCornerShape(pillCorner.coerceAtLeast(8.dp))
                val itemModifier = (if (scrollable) Modifier else Modifier.weight(1f))
                    .heightIn(min = 48.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(pillShape)
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(activePillBrush)
                                .border(1.dp, Color.White.copy(alpha = 0.42f), pillShape)
                        } else {
                            Modifier.background(Color.Transparent)
                        }
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        platformPlayHaptic("TICK")
                        onSelect(index)
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)

                Box(
                    modifier = itemModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ExpressiveBadgeChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    glyph: String? = null,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = when {
            isPressed && onClick != null -> 10.dp
            selected -> 14.dp
            else -> 32.dp
        },
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_badge_morph"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val bg = when {
        selected -> color
        tokens.isDark -> color.copy(alpha = 0.22f)
        else -> color.copy(alpha = 0.13f)
    }
    val fg = if (selected) Color.White else color
    val borderColor = if (selected) Color.White.copy(alpha = 0.45f) else color.copy(alpha = 0.30f)

    Box(
        modifier = modifier
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            platformPlayHaptic("TICK")
                            onClick()
                        }
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (!glyph.isNullOrBlank()) {
                CustomGlyphIcon(
                    glyph = glyph,
                    size = 15.dp,
                    tintOverride = if (selected) Color.White else null
                )
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpressiveWaveProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    gradientColors: List<Color>? = null
) {
    val tokens = LocalLiquidGlassTokens.current
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = PureGlassMotion.defaultSpatial(),
        label = "uikit_glass_wave_progress"
    )
    val phaseTransition = rememberInfiniteTransition(label = "uikit_wave_bar_shimmer")
    val wavePhase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "uikit_wave_phase"
    )
    val fillColors = gradientColors ?: tokens.accentGradient
    val safeColors = if (fillColors.size >= 2) fillColors else listOf(fillColors.first(), fillColors.first())
    val trackColor = if (tokens.isDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val borderColor = tokens.glassBorderStart.copy(alpha = 0.55f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height.coerceAtLeast(10.dp))
    ) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas
        val radius = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = trackColor, size = Size(w, h), cornerRadius = radius)
        drawRoundRect(color = borderColor, size = Size(w, h), cornerRadius = radius, style = Stroke(width = 1.dp.toPx()))

        val fillW = (w * animProgress.coerceIn(0f, 1f))
        if (fillW > 2f) {
            val clampedFillW = fillW.coerceIn(h.coerceAtMost(w).coerceAtLeast(2f), w)
            val activeBrush = Brush.horizontalGradient(colors = safeColors, startX = 0f, endX = clampedFillW.coerceAtLeast(2f))
            drawRoundRect(
                brush = activeBrush,
                size = Size(clampedFillW, h),
                cornerRadius = radius
            )
            val minCrest = minOf(h * 0.4f, clampedFillW * 0.5f)
            val crestX = (clampedFillW * (0.5f + 0.35f * sin(wavePhase))).coerceIn(minCrest, clampedFillW)
            val glintStart = (crestX - h * 2.2f).coerceAtLeast(0f)
            val glintEnd = (crestX + h * 2.2f).coerceAtMost(clampedFillW)
            if (glintEnd > glintStart + 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.48f), Color.Transparent),
                        startX = glintStart,
                        endX = glintEnd
                    ),
                    topLeft = Offset(0f, 1f),
                    size = Size(clampedFillW, (h * 0.44f).coerceAtLeast(2f)),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
fun ExpressiveCircularWavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val tokens = LocalLiquidGlassTokens.current
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = PureGlassMotion.defaultSpatial(),
        label = "uikit_glass_circular_ring"
    )
    val sweepColors = listOf(color, tokens.accentGradient.last())

    Canvas(modifier = modifier.size(size)) {
        if (this.size.width <= 4f || this.size.height <= 4f) return@Canvas
        val minStroke = 4.dp.toPx()
        val maxStroke = maxOf(minStroke, 8.dp.toPx())
        val strokeWidth = (this.size.minDimension * 0.125f).coerceIn(minStroke, maxStroke)
        val pad = strokeWidth / 2f + 1.5.dp.toPx()
        val arcW = this.size.width - pad * 2f
        val arcH = this.size.height - pad * 2f
        if (arcW <= 2f || arcH <= 2f) return@Canvas
        val arcSize = Size(arcW, arcH)
        val topLeft = Offset(pad, pad)

        drawArc(
            color = color.copy(alpha = if (tokens.isDark) 0.22f else 0.14f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        val sweep = 360f * animProgress.coerceIn(0f, 1f)
        if (sweep > 1f) {
            drawArc(
                color = color.copy(alpha = 0.24f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth * 1.55f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(sweepColors),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            val endRad = ((-90f + sweep) * PI / 180.0)
            val rx = topLeft.x + arcSize.width / 2f + (arcSize.width / 2f * cos(endRad)).toFloat()
            val ry = topLeft.y + arcSize.height / 2f + (arcSize.height / 2f * sin(endRad)).toFloat()
            drawCircle(color = Color.White.copy(alpha = 0.92f), radius = strokeWidth * 0.34f, center = Offset(rx, ry))
        }
    }
}

@Composable
fun ExpressiveDialogShell(
    title: String,
    subtitle: String? = null,
    emoji: String = "sparkles",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val headerBrush = rememberFlowingGradientBrush(colors = tokens.accentGradient, spanPx = 620f, verticalRatio = 0.25f)
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val scaleSpec = PureGlassMotion.defaultSpatial<Float>()
    val fadeSpec = PureGlassMotion.defaultEffects<Float>()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(animationSpec = fadeSpec) + scaleIn(initialScale = 0.91f, animationSpec = scaleSpec),
            exit = fadeOut(animationSpec = fadeSpec)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    modifier = modifier.fillMaxWidth(),
                    cornerRadius = 34.dp,
                    strong = true,
                    glowAccent = true,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerBrush)
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExpressiveShapeMedallion(
                                    emoji = emoji,
                                    lobes = 7,
                                    size = 48.dp,
                                    containerColor = Color.White.copy(alpha = 0.24f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            text = subtitle,
                                            color = Color.White.copy(alpha = 0.86f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            ExpressiveGlassIconButton(
                                onClick = onDismiss,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("dialog_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.close,
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        content = content
                    )
                }
            }
        }
    }
}
