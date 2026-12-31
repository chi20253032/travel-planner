package com.example.core.uikit

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import com.example.core.designsystem.LocalLiquidGlassTokens
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import com.example.core.designsystem.CustomGlyphIcon
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Snackbar
import com.example.core.designsystem.styleShape
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformPlayHaptic

/**
 * Genuine Material 3 Switch with expressive checkmark thumb icon and native ripple.
 */
@Composable
fun ExpressiveGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (isGlassActive()) {
        GlassSwitch(checked, onCheckedChange, modifier, enabled)
        return
    }
    Switch(
        checked = checked,
        onCheckedChange = { next ->
            platformPlayHaptic("TICK")
            onCheckedChange(next)
        },
        modifier = modifier
            .sizeIn(minWidth = 52.dp, minHeight = 48.dp)
            .platformClickableCursor(enabled = enabled),
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        } else null
    )
}

/**
 * Genuine Material 3 Slider with expressive color scheme and desktop hand cursor.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    if (isGlassActive()) {
        GlassSlider(value, onValueChange, modifier, valueRange, enabled, onValueChangeFinished)
        return
    }
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        onValueChangeFinished = {
            platformPlayHaptic("TICK")
            onValueChangeFinished?.invoke()
        },
        valueRange = valueRange,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = if (LocalUiStyle.current.m3e) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        modifier = modifier
            .fillMaxWidth()
            .platformClickableCursor(enabled = enabled)
    )
}

/**
 * Genuine Material 3 OutlinedTextField with M3E rounded corner morphing on focus and tonal container fill.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** What the button beside the field does, for whoever presses Enter instead. */
    onEnter: (() -> Unit)? = null,
    shape: Shape? = null
) {
    val keyboardActions = if (onEnter == null) KeyboardActions.Default else KeyboardActions(onAny = {
        // The keyboard makes room for what was looked up. After an item or a message the next one may follow.
        if (keyboardOptions.imeAction == ImeAction.Search) defaultKeyboardAction(ImeAction.Done)
        onEnter()
    })
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    // A field of several lines keeps Enter with Shift for the next line.
    @Suppress("NAME_SHADOWING")
    val modifier = if (onEnter == null || singleLine) modifier else modifier.onPreviewKeyEvent {
        val enter = it.key == Key.Enter && !it.isShiftPressed
        if (enter && it.type == KeyEventType.KeyDown) onEnter()
        enter
    }

    val cornerDp by animateDpAsState(
        targetValue = if (isFocused && !LocalUiStyle.current.pureLiquid) 14.dp else 20.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_textfield_corner"
    )
    val style = LocalUiStyle.current
    // Material's expressive field has fixed round corners; the others tighten on focus.
    val resolvedShape = when {
        shape != null && !style.plainM3e -> shape
        style.plainM3e -> MaterialTheme.shapes.large
        else -> RoundedCornerShape(cornerDp.coerceAtLeast(10.dp))
    }
    if (isGlassActive()) {
        val scheme = MaterialTheme.colorScheme
        val pure = isPureGlass()
        val glow = animateFloatAsState(if (isFocused) 1f else 0f, spring(0.6f, 240f), label = "field_glow")
        val glassShape = resolvedShape as? CornerBasedShape ?: RoundedCornerShape(cornerDp.coerceAtLeast(10.dp))
        val colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
        // Something to read and write in belongs to the content, so it is a hollow and not glass.
        val basin = if (pure) modifier.fillMaxWidth().hollow(glassShape, scheme.onSurface.copy(alpha = 0.05f), LocalLiquidGlassTokens.current.isDark, glow = { scheme.primary.copy(alpha = 0.85f * glow.value.coerceIn(0f, 1f)) }) else modifier
        if (pure && waterFieldWorks()) {
            WaterField(
                value, onValueChange, basin, enabled, readOnly, textStyle, label, placeholder, leadingIcon, trailingIcon, singleLine, minLines, maxLines,
                visualTransformation, keyboardOptions, keyboardActions, interactionSource, glassShape, colors, LocalLiquidGlassTokens.current.isDark
            )
            return
        }
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = if (pure) basin else modifier
                .fillMaxWidth()
                .liquidGlass(glassShape, glassTint(scheme.surfaceContainerLowest, scheme.onSurface), shadowRadius = 6.dp)
                .border(
                    width = if (isFocused) 1.5.dp else 1.dp,
                    color = if (isFocused) scheme.primary.copy(alpha = 0.8f) else scheme.outline.copy(alpha = 0.18f),
                    shape = glassShape
                ),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            shape = glassShape,
            colors = colors
        )
        return
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // With the 8dp its label needs, this keeps fields the 20dp apart that Material asks for.
        modifier = modifier.fillMaxWidth().then(if (style.plainM3e && label != null) Modifier.padding(vertical = 2.dp) else Modifier),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        shape = resolvedShape,
        colors = OutlinedTextFieldDefaults.colors(
            // All forms lie on tinted cards and dialogs, where Material asks for the outlined field, which has no fill.
            focusedContainerColor = if (style.plainM3e) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = if (style.plainM3e) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = if (style.plainM3e) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = if (style.original) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline
        )
    )
}

/**
 * Genuine Material 3 IconButton / FilledTonalIconButton with native ripple and spring morphing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    containerColor: Color? = null,
    /** For what deletes something: Liquid Glass lets that break into drops. */
    bursts: Bursts? = null,
    content: @Composable () -> Unit
) {
    if (LocalUiStyle.current.plainM3e) {
        val click = {
            platformPlayHaptic("TICK")
            onClick()
        }
        // A 40dp button in a 48dp target, also where the caller reserves the 48dp itself.
        val place = modifier.wrapContentSize().platformClickableCursor(enabled = enabled)
        val ink = tint ?: LocalContentColor.current
        if (containerColor != null) {
            FilledTonalIconButton(
                onClick = click,
                shapes = IconButtonDefaults.shapes(),
                modifier = place,
                enabled = enabled,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = containerColor, contentColor = ink),
                content = content
            )
        } else {
            IconButton(
                onClick = click,
                shapes = IconButtonDefaults.shapes(),
                modifier = place,
                enabled = enabled,
                colors = IconButtonDefaults.iconButtonColors(contentColor = ink),
                content = content
            )
        }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled && !LocalUiStyle.current.pureLiquid) 12.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_iconbtn_corner"
    )
    val resolvedShape = RoundedCornerShape(corner.coerceAtLeast(8.dp))
    val contentColor = tint ?: LocalContentColor.current
    val btnMod = modifier
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .platformClickableCursor(enabled = enabled)

    if (isGlassActive()) {
        val burst = LocalCardBurst.current.takeIf { bursts != null }
        var at by remember { mutableStateOf<LayoutCoordinates?>(null) }
        StyledSurface(
            onClick = {
                platformPlayHaptic("TICK")
                burst?.go(if (bursts == Bursts.ROW) at?.takeIf { it.isAttached }?.parentLayoutCoordinates else null)
                onClick()
            },
            modifier = if (burst != null) btnMod.onGloballyPositioned { at = it } else btnMod,
            enabled = enabled,
            shape = resolvedShape,
            // On glass an uncolored icon stands alone; glass rings on glass only add outlines.
            color = containerColor ?: if (LocalInGlass.current) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.4f),
            contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
            role = Role.Button,
            interactionSource = interactionSource
        ) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    } else if (containerColor != null) {
        FilledTonalIconButton(
            onClick = {
                platformPlayHaptic("TICK")
                onClick()
            },
            modifier = btnMod,
            enabled = enabled,
            shape = resolvedShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            interactionSource = interactionSource,
            content = content
        )
    } else {
        IconButton(
            onClick = {
                platformPlayHaptic("TICK")
                onClick()
            },
            modifier = btnMod,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = contentColor
            ),
            interactionSource = interactionSource
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

/**
 * Material 3 Expressive Confirmation Dialog built on genuine M3 `Surface` & `ExpressiveShapeMedallion`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveConfirmDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    emoji: String = "sparkles",
    accentColor: Color? = null
) {
    val resolvedAccent = accentColor ?: MaterialTheme.colorScheme.primary
    val pure = isPureGlass()
    val blends = LocalUiStyle.current.solidBlend
    var entered by remember { mutableStateOf(pure || blends) }
    LaunchedEffect(Unit) { entered = true }

    val scaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    val style = LocalUiStyle.current
    StyledDialog(onDismissRequest = onDismissRequest) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(fadeSpec) + scaleIn(initialScale = 0.91f, animationSpec = scaleSpec),
            exit = fadeOut(fadeSpec) + scaleOut(targetScale = 0.93f, animationSpec = scaleSpec)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(min = 280.dp, max = if (style.plainM3e) 560.dp else 520.dp)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                StyledSurface(
                    modifier = modifier.fillMaxWidth(),
                    nestsGlass = true,
                    floating = true,
                    shape = if (style.m3e) MaterialTheme.shapes.extraLarge else RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 6.dp,
                    border = if (style.original && !style.m3e && !style.liquid) BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)) else null
                ) {
                    if (style.plainM3e) MaterialDialogBody(title, text, confirmButton, dismissButton, emoji, accentColor) else Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExpressiveShapeMedallion(
                                emoji = emoji,
                                lobes = 8,
                                size = 46.dp,
                                containerColor = resolvedAccent.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLowest)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                ProvideTextStyle(
                                    MaterialTheme.typography.titleLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    title()
                                }
                            }
                        }

                        if (text != null) {
                            Spacer(Modifier.height(14.dp))
                            ProvideTextStyle(
                                MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                text()
                            }
                        }

                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dismissButton != null) {
                                dismissButton()
                            }
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

/** The official basic dialog: icon and headline in the middle, 24dp around, text buttons at the end. */
@Composable
private fun MaterialDialogBody(
    title: @Composable () -> Unit,
    text: (@Composable () -> Unit)?,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    emoji: String,
    accentColor: Color?
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(24.dp)) {
        CustomGlyphIcon(
            glyph = emoji,
            size = 24.dp,
            tintOverride = accentColor ?: scheme.secondary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(color = scheme.onSurface, textAlign = TextAlign.Center)) { title() }
        }
        if (text != null) {
            Spacer(Modifier.height(16.dp))
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant)) { text() }
        }
        Spacer(Modifier.height(24.dp))
        CompositionLocalProvider(LocalDialogActions provides true) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}

/**
 * Material 3 Expressive Popup Menu (`Surface` container in `surfaceContainerHigh`).
 */
@Composable
fun ExpressiveGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val style = LocalUiStyle.current
    StyledMenu(onDismissRequest = onDismissRequest) {
        StyledSurface(
            modifier = modifier
                .then(if (style.plainM3e) Modifier.widthIn(min = 112.dp, max = 280.dp).width(IntrinsicSize.Max) else Modifier.widthIn(min = 216.dp, max = 320.dp).padding(4.dp)),
            shape = if (style.plainM3e) MaterialTheme.shapes.large else styleShape(20.dp),
            floating = true,
            color = if (style.plainM3e) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 3.dp,
            border = if (style.original && !style.liquid) BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null
        ) {
            Column(
                modifier = Modifier.padding(if (style.plainM3e) 4.dp else 6.dp),
                content = content
            )
        }
    }
}

@Composable
fun ExpressiveGlassDropdownItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    selected: Boolean = false
) {
    val plain = LocalUiStyle.current.plainM3e
    val scheme = MaterialTheme.colorScheme
    val itemBg = if (!selected) Color.Transparent else if (plain) scheme.tertiaryContainer else scheme.primaryContainer
    val itemFg = if (!selected) scheme.onSurface else if (plain) scheme.onTertiaryContainer else scheme.onPrimaryContainer

    if (isPureGlass()) {
        StyledSurface(
            onClick = {
                platformPlayHaptic("TICK")
                onClick()
            },
            modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).platformClickableCursor(),
            shape = RoundedCornerShape(16.dp),
            color = itemBg,
            contentColor = itemFg
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                leadingIcon?.invoke()
                ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = itemFg, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)) { text() }
            }
        }
        return
    }
    DropdownMenuItem(
        text = {
            ProvideTextStyle(
                if (plain) MaterialTheme.typography.labelLarge.copy(color = itemFg) else MaterialTheme.typography.bodyMedium.copy(
                    color = itemFg,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            ) {
                text()
            }
        },
        onClick = {
            platformPlayHaptic("TICK")
            onClick()
        },
        leadingIcon = leadingIcon,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(if (plain) 12.dp else 14.dp))
            .background(itemBg)
            .platformClickableCursor()
    )
}

/**
 * Genuine Material 3 HorizontalDivider.
 */
@Composable
fun ExpressiveGlassDivider(
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (LocalUiStyle.current.plainM3e) 1f else 0.65f)
    )
}

/**
 * Genuine Material 3 SnackbarHost with rounded expressive container and tonal styling.
 */
@Composable
fun ExpressiveGlassSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val place = modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    if (isPureGlass()) GlassSnackbars(hostState, place) { StyledSnackbar(it) }
    else SnackbarHost(hostState = hostState, modifier = place) { StyledSnackbar(it) }
}

@Composable
private fun StyledSnackbar(data: SnackbarData) {
        if (LocalUiStyle.current.plainM3e) {
            val label = data.visuals.actionLabel
            Snackbar(
                modifier = Modifier.widthIn(max = 600.dp).padding(12.dp),
                action = if (label.isNullOrBlank()) null else {
                    { TextButton(onClick = { data.performAction() }) { Text(label, color = MaterialTheme.colorScheme.inversePrimary) } }
                }
            ) { Text(com.example.core.i18n.said(data.visuals.message)) }
            return
        }
        val scheme = MaterialTheme.colorScheme
        // A message in clear glass like the bar it comes out of; the other styles set it apart by turning light and dark round.
        val clear = LocalUiStyle.current.pureLiquid
        StyledSurface(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            floating = true,
            shape = if (LocalUiStyle.current.pureLiquid) RoundedCornerShape(30.dp) else styleShape(if (LocalUiStyle.current.original) 20.dp else 4.dp),
            color = if (clear) scheme.surface else scheme.inverseSurface,
            contentColor = if (clear) scheme.onSurface else scheme.inverseOnSurface,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = com.example.core.i18n.said(data.visuals.message),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp)
                )
                val actionLabel = data.visuals.actionLabel
                if (!actionLabel.isNullOrBlank()) {
                    if (isPureGlass()) StyledSurface(
                        onClick = { data.performAction() },
                        modifier = Modifier.platformClickableCursor(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        contentColor = if (clear) scheme.primary else scheme.inversePrimary,
                        role = Role.Button
                    ) {
                        Text(actionLabel, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    } else TextButton(onClick = { data.performAction() }, modifier = Modifier.platformClickableCursor()) {
                        Text(text = actionLabel, color = scheme.inversePrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
