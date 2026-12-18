package com.example.core.uikit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformPlayHaptic

/**
 * Primary Material 3 Expressive Filled Button with spring press-shape morphing
 * (capsule `36.dp` -> squircle `14.dp`) and native Material ripple.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_btn_scale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed && enabled) 14.dp else 36.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_btn_shape_morph"
    )
    val palette = (gradientColors ?: tokens.accentGradient).ifEmpty { listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary) }
    val avgLuminance = palette.map { it.luminance() }.average().toFloat()
    val resolvedContentColor = if (!enabled) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    } else if (avgLuminance > 0.52f) {
        Color(0xFF0F172A)
    } else {
        Color.White
    }
    val shape = RoundedCornerShape(cornerRadius.coerceAtLeast(8.dp))
    val flowingBrush = if (enabled) {
        rememberFlowingGradientBrush(
            colors = palette,
            spanPx = 560f,
            verticalRatio = 0.35f
        )
    } else null

    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (enabled) 2.dp.toPx() else 0f
                this.shape = shape
                clip = true
            }
            .then(
                if (flowingBrush != null) {
                    Modifier.background(flowingBrush)
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
                }
            )
            .platformClickableCursor(enabled = enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = resolvedContentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    platformPlayHaptic("CLICK")
                    onClick()
                }
            )
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Secondary Material 3 Expressive Tonal Button (`FilledTonalButton`) with shape morphing & ripple.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_tonal_scale"
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled) 12.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_tonal_corner"
    )
    val useSchemeSecondary = tint == MaterialTheme.colorScheme.primary
    val containerColor = if (useSchemeSecondary) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        tint.copy(alpha = 0.14f)
    }
    val contentColor = if (useSchemeSecondary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        tint
    }

    FilledTonalButton(
        onClick = {
            platformPlayHaptic("TICK")
            onClick()
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .platformClickableCursor(enabled = enabled),
        enabled = enabled,
        shape = RoundedCornerShape(corner.coerceAtLeast(8.dp)),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        interactionSource = interactionSource
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Material 3 Expressive Connected Button Group (`ButtonGroup` aesthetic):
 * Outer corners stay round while unselected inner edges use tight `8.dp` connectors,
 * and the selected item morphs into a bold contrasting full capsule (`24.dp`).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSegmentedGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp
    ) {
        val rowMod = if (scrollable) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(5.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(5.dp)
        }
        Row(
            modifier = rowMod,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val isFirst = index == 0
                val isLast = index == options.lastIndex
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val topStart by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        isSelected || isFirst -> 24.dp
                        else -> 8.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "m3e_seg_ts_$index"
                )
                val bottomStart by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        isSelected || isFirst -> 24.dp
                        else -> 8.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "m3e_seg_bs_$index"
                )
                val topEnd by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        isSelected || isLast -> 24.dp
                        else -> 8.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "m3e_seg_te_$index"
                )
                val bottomEnd by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        isSelected || isLast -> 24.dp
                        else -> 8.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "m3e_seg_be_$index"
                )
                val itemBg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "m3e_seg_bg_$index"
                )
                val itemFg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "m3e_seg_fg_$index"
                )
                val itemShape = RoundedCornerShape(
                    topStart = topStart.coerceAtLeast(6.dp),
                    topEnd = topEnd.coerceAtLeast(6.dp),
                    bottomEnd = bottomEnd.coerceAtLeast(6.dp),
                    bottomStart = bottomStart.coerceAtLeast(6.dp)
                )

                Surface(
                    onClick = {
                        platformPlayHaptic("TICK")
                        onSelect(index)
                    },
                    modifier = (if (scrollable) Modifier else Modifier.weight(1f))
                        .heightIn(min = 46.dp)
                        .platformClickableCursor(),
                    shape = itemShape,
                    color = itemBg,
                    contentColor = itemFg,
                    tonalElevation = if (isSelected) 2.dp else 0.dp,
                    interactionSource = interactionSource
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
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
}

/**
 * Material 3 Expressive Morphing Chip / Tonal Badge with shape transition and ripple.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveBadgeChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    glyph: String? = null,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = when {
            isPressed && onClick != null -> 10.dp
            selected -> 14.dp
            else -> 24.dp
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_badge_morph"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(6.dp))
    val usePrimaryDefault = color == MaterialTheme.colorScheme.primary
    val bg = when {
        selected -> color
        usePrimaryDefault -> MaterialTheme.colorScheme.secondaryContainer
        else -> color.copy(alpha = 0.14f)
    }
    val fg = when {
        selected -> if (color.luminance() > 0.55f) Color(0xFF0F172A) else Color.White
        usePrimaryDefault -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> color
    }
    val border = if (selected) null else BorderStroke(0.9.dp, color.copy(alpha = 0.28f))

    val chipContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (!glyph.isNullOrBlank()) {
                CustomGlyphIcon(
                    glyph = glyph,
                    size = 15.dp,
                    tintOverride = if (selected) fg else null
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

    if (onClick != null) {
        Surface(
            onClick = {
                platformPlayHaptic("TICK")
                onClick()
            },
            modifier = modifier
                .heightIn(min = 44.dp)
                .platformClickableCursor(),
            shape = shape,
            color = bg,
            contentColor = fg,
            border = border,
            interactionSource = interactionSource,
            content = chipContent
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = bg,
            contentColor = fg,
            border = border,
            content = chipContent
        )
    }
}

/**
 * Signature Material 3 Expressive Wavy Linear Progress Indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveWaveProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    gradientColors: List<Color>? = null
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_wavy_linear_progress"
    )
    val activeColor = gradientColors?.firstOrNull() ?: MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    LinearWavyProgressIndicator(
        progress = { animProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(height.coerceAtLeast(10.dp)),
        color = activeColor,
        trackColor = trackColor
    )
}

/**
 * Signature Material 3 Expressive Wavy Circular Progress Indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCircularWavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_wavy_circular_progress"
    )

    CircularWavyProgressIndicator(
        progress = { animProgress },
        modifier = modifier.size(size),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    )
}

/**
 * Material 3 Expressive Dialog Shell built on genuine `Surface` (`surfaceContainerHigh`) with tonal elevation.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveDialogShell(
    title: String,
    subtitle: String? = null,
    emoji: String = "sparkles",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val strings = LocalAppStrings.current
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val scaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(animationSpec = fadeSpec) + scaleIn(initialScale = 0.92f, animationSpec = scaleSpec),
            exit = fadeOut(animationSpec = fadeSpec)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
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
                                        size = 46.dp,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = title,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!subtitle.isNullOrBlank()) {
                                            Text(
                                                text = subtitle,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                ExpressiveGlassIconButton(
                                    onClick = onDismiss,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("dialog_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.close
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
}
