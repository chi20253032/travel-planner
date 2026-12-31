package com.example.core.uikit

import com.example.core.i18n.said
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilterChip
import com.example.core.designsystem.contrastRatio
import com.example.core.designsystem.readableGradient
import com.example.core.designsystem.readableOn
import com.example.core.designsystem.inkOn
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformPlayHaptic

/** The words of a button: in one line where there is room, and rather in two than cut off. */
@Composable
private fun ButtonWords(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading),
    textAlign = TextAlign.Center,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis
)

/** The main action: an official M3E button, a flowing gradient, or tinted glass, depending on the style. */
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
    @Suppress("NAME_SHADOWING") val text = said(text)
    val style = LocalUiStyle.current
    val tokens = LocalLiquidGlassTokens.current
    val scheme = MaterialTheme.colorScheme
    val click = {
        platformPlayHaptic("CLICK")
        onClick()
    }
    val label: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        ButtonWords(text)
    }
    if (style.plainM3e && LocalDialogActions.current) {
        val container = scheme.surfaceContainerHigh
        DialogTextButton(text, click, modifier, enabled, readableOn(gradientColors?.firstOrNull() ?: scheme.primary, container))
        return
    }
    val flows = colorFlows()
    if (!style.liquid && !flows) {
        val accent = gradientColors?.firstOrNull() ?: scheme.primary
        Button(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.platformClickableCursor(enabled = enabled),
            enabled = enabled,
            contentPadding = ButtonDefaults.SmallContentPadding,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = if (accent == scheme.primary) scheme.onPrimary else inkOn(accent)
            ),
            content = label
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled && !style.pureLiquid) (if (style.solidBlend) 10.dp else 14.dp) else 28.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "button_corner"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !style.liquid && !style.m3e) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "button_scale"
    )
    val source = (gradientColors ?: tokens.accentGradient).ifEmpty { listOf(scheme.primary, scheme.secondary) }
    val glass = isGlassActive()
    val behind = rememberGlassPalette()
    val (palette, ink) = remember(source, glass, behind) {
        val (colors, ink) = readableGradient(source)
        // Clear enough to refract, dark or light enough to read.
        (if (glass) colors.map { solveGlassTint(it, ink, behind, 0.80f) } else colors) to ink
    }
    val brush = if (enabled && flows) {
        rememberFlowingGradient(colors = palette, spanPx = 560f, verticalRatio = 0.35f)
    } else null
    val color = when {
        !enabled -> scheme.surfaceContainerHighest
        flows -> palette.first().copy(alpha = 1f)
        else -> gradientColors?.firstOrNull() ?: scheme.primary
    }
    StyledSurface(
        onClick = click,
        modifier = modifier
            .heightIn(min = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .platformClickableCursor(enabled = enabled),
        enabled = enabled,
        shape = RoundedCornerShape(corner.coerceAtLeast(8.dp)),
        color = color,
        contentColor = when {
            !enabled -> scheme.onSurface.copy(alpha = 0.38f)
            flows -> ink
            color == scheme.primary -> scheme.onPrimary
            else -> inkOn(color)
        },
        shadowElevation = if (enabled && !style.liquid) 2.dp else 0.dp,
        brush = brush,
        role = Role.Button,
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = label
        )
    }
}

/** True for the buttons at the bottom of a dialog, which Material draws as text buttons. */
internal val LocalDialogActions = staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DialogTextButton(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, color: Color) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.platformClickableCursor(enabled = enabled),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The secondary action: an official M3E tonal button, or the same in glass. */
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
    @Suppress("NAME_SHADOWING") val text = said(text)
    val scheme = MaterialTheme.colorScheme
    val isDefault = tint == scheme.primary
    val containerColor = if (isDefault) scheme.secondaryContainer else tint.copy(alpha = 0.14f).compositeOver(scheme.surfaceContainerLow)
    val contentColor = if (isDefault) scheme.onSecondaryContainer else readableOn(tint, containerColor)
    val click = {
        platformPlayHaptic("TICK")
        onClick()
    }
    val label: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        ButtonWords(text)
    }
    if (LocalUiStyle.current.plainM3e && LocalDialogActions.current) {
        DialogTextButton(text, click, modifier, enabled, readableOn(tint, scheme.surfaceContainerHigh))
        return
    }
    if (isGlassActive()) {
        StyledSurface(
            onClick = click,
            modifier = modifier.heightIn(min = 48.dp).platformClickableCursor(enabled = enabled),
            enabled = enabled,
            shape = RoundedCornerShape(24.dp),
            color = containerColor,
            contentColor = if (enabled) contentColor else scheme.onSurface.copy(alpha = 0.38f),
            role = Role.Button
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = label
            )
        }
    } else {
        FilledTonalButton(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier
                .then(if (LocalUiStyle.current.original && !LocalUiStyle.current.solidBlend) Modifier.heightIn(min = 48.dp) else Modifier)
                .platformClickableCursor(enabled = enabled),
            enabled = enabled,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = containerColor, contentColor = contentColor),
            contentPadding = if (LocalUiStyle.current.original && !LocalUiStyle.current.solidBlend) PaddingValues(horizontal = 18.dp, vertical = 10.dp) else ButtonDefaults.SmallContentPadding,
            content = label
        )
    }
}

/** The official M3E connected button group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectedToggleGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    scrollable: Boolean
) {
    Row(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, label ->
            ToggleButton(
                checked = index == selectedIndex,
                onCheckedChange = {
                    platformPlayHaptic("TICK")
                    onSelect(index)
                },
                modifier = (if (scrollable) Modifier.shownWhenChosen(index == selectedIndex) else Modifier.weight(1f))
                    .semantics { role = Role.RadioButton }
                    .platformClickableCursor(),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
            ) {
                Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The row moves along when a piece at its edge is chosen, so that all of that piece can be read. */
@Composable
private fun Modifier.shownWhenChosen(chosen: Boolean): Modifier {
    val piece = remember { BringIntoViewRequester() }
    var before by remember { mutableStateOf(chosen) }
    LaunchedEffect(chosen) {
        // Not when the screen opens: that would move the whole page.
        if (chosen && !before) {
            withFrameNanos { }
            piece.bringIntoView()
        }
        before = chosen
    }
    return bringIntoViewRequester(piece)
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
    if (LocalUiStyle.current.m3e && !LocalUiStyle.current.liquid) {
        ConnectedToggleGroup(options, selectedIndex, onSelect, modifier, scrollable)
        return
    }
    if (isPureGlass()) {
        GlassSegmentedGroup(options, selectedIndex, onSelect, modifier, scrollable)
        return
    }
    StyledSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        nestsGlass = true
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
                    targetValue = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        // Only the chosen one is a piece of glass; the others are words on the glass below.
                        isGlassActive() -> MaterialTheme.colorScheme.primary.copy(alpha = 0f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                    },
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

                StyledSurface(
                    onClick = {
                        platformPlayHaptic("TICK")
                        onSelect(index)
                    },
                    role = Role.Tab,
                    selected = isSelected,
                    modifier = (if (scrollable) Modifier.shownWhenChosen(isSelected) else Modifier.weight(1f))
                        .heightIn(min = 48.dp)
                        .platformClickableCursor(),
                    shape = itemShape,
                    color = itemBg,
                    contentColor = itemFg,
                    tonalElevation = if (isSelected) 2.dp else 0.dp,
                    interactionSource = interactionSource
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = if (scrollable) 16.dp else 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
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
    @Suppress("NAME_SHADOWING") val text = said(text)
    if (LocalUiStyle.current.m3e && !LocalUiStyle.current.liquid) {
        if (onClick != null) MaterialFilterChip(text, modifier, color, selected, glyph, onClick) else MaterialLabel(text, modifier, color, selected, glyph)
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = when {
            LocalUiStyle.current.pureLiquid -> 24.dp
            isPressed && onClick != null -> 10.dp
            selected -> 14.dp
            else -> 24.dp
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_badge_morph"
    )
    val style = LocalUiStyle.current
    val shape = RoundedCornerShape(corner.coerceAtLeast(6.dp))
    val usePrimaryDefault = color == MaterialTheme.colorScheme.primary
    // On a picture the glass is smoky and the writing light, so that the picture is seen through it.
    val smoky = style.pureLiquid && LocalOnPicture.current && !selected
    val plainBg = when {
        smoky -> Color(0xFF0B1220)
        // White on a slightly deeper mid-tone reads better than black on it.
        selected && !usePrimaryDefault && contrastRatio(Color.White, color) >= 3f -> readableOn(color, Color.White)
        selected -> color
        usePrimaryDefault -> MaterialTheme.colorScheme.secondaryContainer
        else -> color.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    val plainFg = when {
        smoky -> lerp(if (usePrimaryDefault) MaterialTheme.colorScheme.primaryContainer else color, Color.White, 0.66f)
        selected && usePrimaryDefault -> MaterialTheme.colorScheme.onPrimary
        selected -> inkOn(plainBg)
        usePrimaryDefault -> MaterialTheme.colorScheme.onSecondaryContainer
        color == Color.White && style.pureLiquid -> MaterialTheme.colorScheme.onSurface
        else -> readableOn(color, plainBg)
    }
    // The words of a chip have their color from here, so the deep dye of the night is chosen here as well.
    val night = if (selected && isPureGlass() && LocalLiquidGlassTokens.current.isDark) nightDye(plainBg, plainFg) else null
    val bg = night ?: plainBg
    val fg = if (night != null) Color.White else plainFg
    val border = if (selected || style.liquid || !style.original) null else BorderStroke(0.9.dp, color.copy(alpha = 0.28f))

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
            LiquidText(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        StyledSurface(
            selected = selected,
            onClick = {
                platformPlayHaptic("TICK")
                onClick()
            },
            modifier = modifier
                .heightIn(min = 48.dp)
                .platformClickableCursor(),
            shape = shape,
            color = bg,
            contentColor = fg,
            border = border,
            interactionSource = interactionSource,
            content = chipContent
        )
    } else {
        StyledSurface(
            modifier = modifier,
            shape = shape,
            color = bg,
            contentColor = fg,
            border = border,
            content = chipContent
        )
    }
}

/** The official M3E filter chip: outlined, and rounding off in the secondary container color when chosen. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialFilterChip(text: String, modifier: Modifier, color: Color, selected: Boolean, glyph: String?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val isDefault = color == scheme.primary
    val chosen = if (isDefault) scheme.secondaryContainer else color.copy(alpha = 0.24f).compositeOver(scheme.surfaceContainerLow)
    val ink = if (isDefault) scheme.onSecondaryContainer else readableOn(color, chosen)
    FilterChip(
        selected = selected,
        onClick = {
            platformPlayHaptic("TICK")
            onClick()
        },
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        shapes = FilterChipDefaults.shapes(),
        modifier = modifier.platformClickableCursor(),
        leadingIcon = when {
            !glyph.isNullOrBlank() -> {
                { CustomGlyphIcon(glyph = glyph, size = FilterChipDefaults.IconSize) }
            }
            selected -> {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            }
            else -> null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = chosen,
            selectedLabelColor = ink,
            selectedLeadingIconColor = ink
        ),
        // The chip is clear: the shadow that Material puts under it when the mouse is over it would show through and hide the words.
        elevation = FilterChipDefaults.filterChipElevation(hoveredElevation = 0.dp, draggedElevation = 0.dp)
    )
}

/** A status label. It is flat and small, so that it cannot be taken for something to press. */
@Composable
private fun MaterialLabel(text: String, modifier: Modifier, color: Color, selected: Boolean, glyph: String?) {
    val scheme = MaterialTheme.colorScheme
    val isDefault = color == scheme.primary
    val container = when {
        isDefault && selected -> scheme.primary
        isDefault -> scheme.secondaryContainer
        selected -> if (contrastRatio(Color.White, color) >= 3f) readableOn(color, Color.White) else color
        else -> color.copy(alpha = 0.14f).compositeOver(scheme.surfaceContainerLow)
    }
    val ink = when {
        isDefault && selected -> scheme.onPrimary
        isDefault -> scheme.onSecondaryContainer
        selected -> inkOn(container)
        else -> readableOn(color, container)
    }
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = container, contentColor = ink) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            if (!glyph.isNullOrBlank()) CustomGlyphIcon(glyph = glyph, size = 16.dp, tintOverride = if (selected) ink else null)
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * A small action beside other content. Material no longer uses chips for single actions but extra
 * small buttons; the other styles keep their chip look. [selected] makes it the stronger, filled one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveActionChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    glyph: String? = null,
    onClick: () -> Unit
) {
    @Suppress("NAME_SHADOWING") val text = said(text)
    if (!LocalUiStyle.current.m3e || LocalUiStyle.current.liquid) {
        ExpressiveBadgeChip(text, modifier, color, selected, glyph, onClick)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val isDefault = color == scheme.primary
    val container = when {
        isDefault && selected -> scheme.primary
        isDefault -> scheme.secondaryContainer
        selected -> if (contrastRatio(Color.White, color) >= 3f) readableOn(color, Color.White) else color
        else -> color.copy(alpha = 0.14f).compositeOver(scheme.surfaceContainerLow)
    }
    val ink = when {
        isDefault && selected -> scheme.onPrimary
        isDefault -> scheme.onSecondaryContainer
        selected -> inkOn(container)
        else -> readableOn(color, container)
    }
    val height = ButtonDefaults.ExtraSmallContainerHeight
    Button(
        onClick = {
            platformPlayHaptic("TICK")
            onClick()
        },
        shapes = ButtonDefaults.shapesFor(height),
        modifier = modifier.heightIn(min = height).platformClickableCursor(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink)
    ) {
        if (!glyph.isNullOrBlank()) {
            CustomGlyphIcon(glyph = glyph, size = 20.dp, tintOverride = if (selected) ink else null)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** What is left of a progress track: Material's own color, or the paler one of the other styles. */
@Composable
private fun progressTrack(): Color =
    if (LocalUiStyle.current.plainM3e) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest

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
    if (isPureGlass()) {
        GlassTube(clamped, { animProgress }, modifier, height, activeColor)
        return
    }
    val trackColor = progressTrack()

    LinearWavyProgressIndicator(
        progress = { animProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(height.coerceAtLeast(10.dp))
            .movesAlone(),
        color = activeColor,
        trackColor = trackColor,
        // A wave that rolls on for ever keeps a whole window being painted.
        waveSpeed = if (rests()) 0.dp else WavyProgressIndicatorDefaults.LinearDeterminateWavelength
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

    if (isPureGlass()) {
        GlassRing(clamped, { animProgress }, modifier, size, color)
        return
    }
    CircularWavyProgressIndicator(
        progress = { animProgress },
        modifier = modifier.size(size).movesAlone(),
        color = color,
        trackColor = progressTrack(),
        waveSpeed = if (rests()) 0.dp else WavyProgressIndicatorDefaults.CircularWavelength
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
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    @Suppress("NAME_SHADOWING") val title = said(title)
    @Suppress("NAME_SHADOWING") val subtitle = subtitle?.let { said(it) }
    val strings = LocalAppStrings.current
    val pure = isPureGlass()
    val blends = LocalUiStyle.current.solidBlend
    var entered by remember { mutableStateOf(pure || blends) }
    LaunchedEffect(Unit) { entered = true }

    val scaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    val style = LocalUiStyle.current
    val headerColor = if (style.original && !style.solidBlend) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val headerInk = if (style.original && !style.solidBlend) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    StyledDialog(onDismissRequest = onDismiss) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(animationSpec = fadeSpec) + scaleIn(initialScale = 0.92f, animationSpec = scaleSpec),
            exit = fadeOut(animationSpec = fadeSpec)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .then(if (style.plainM3e && !wide) Modifier.widthIn(max = 560.dp) else Modifier)
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                StyledSurface(
                    modifier = modifier.fillMaxWidth(),
                    shape = if (style.m3e) MaterialTheme.shapes.extraLarge else RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 6.dp,
                    border = if (style.original && !style.m3e && !style.liquid) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) else null,
                    floating = true,
                    nestsGlass = true
                ) {
                    CompositionLocalProvider(LocalInsideDialog provides true) { Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = if (style.liquid) headerColor.copy(alpha = headerColor.alpha * 0.5f) else headerColor,
                            contentColor = headerInk
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (style.plainM3e) Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp, bottom = 8.dp)
                                        else Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (style.plainM3e) {
                                        CustomGlyphIcon(glyph = emoji, size = 24.dp, tintOverride = MaterialTheme.colorScheme.secondary)
                                        Spacer(Modifier.width(16.dp))
                                    } else {
                                        ExpressiveShapeMedallion(
                                            emoji = emoji,
                                            lobes = 7,
                                            size = 46.dp,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Column {
                                        Text(
                                            text = title,
                                            color = headerInk,
                                            style = if (style.m3e) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                                            fontWeight = if (style.plainM3e) null else FontWeight.Bold,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!subtitle.isNullOrBlank()) {
                                            Text(
                                                text = subtitle,
                                                color = headerInk.copy(alpha = 0.8f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                ExpressiveGlassIconButton(
                                    onClick = onDismiss,
                                    tint = headerInk,
                                    containerColor = if (style.plainM3e) null else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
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
                                .then(
                                    if (style.plainM3e) Modifier.padding(start = 24.dp, top = 8.dp, end = 24.dp, bottom = 24.dp)
                                    else Modifier.padding(18.dp)
                                ),
                            content = content
                        )
                    } }
                }
            }
        }
    }
}
