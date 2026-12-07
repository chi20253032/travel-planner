package com.example.core.uikit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.PureGlassMotion
import com.example.core.platform.platformPlayHaptic

/**
 * Pure M3 Expressive × Liquid Glass Toggle Switch.
 * Features a flowing-gradient active capsule, spring-driven thumb morphing,
 * 48.dp minimum accessible touch target, and drawn vector checkmark inside the thumb.
 */
@Composable
fun ExpressiveGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 25.dp else 4.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_switch_offset"
    )
    val thumbHeight by animateDpAsState(
        targetValue = when {
            isPressed && enabled -> 26.dp
            checked -> 24.dp
            else -> 18.dp
        },
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_switch_thumb_h"
    )
    val thumbWidth by animateDpAsState(
        targetValue = when {
            isPressed && enabled -> 29.dp
            checked -> 24.dp
            else -> 18.dp
        },
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_switch_thumb_w"
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = PureGlassMotion.fastEffects(),
        label = "uikit_switch_check"
    )
    val flowingBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 180f, verticalRatio = 0.2f)
    val uncheckedColor = if (tokens.isDark) Color(0xFF1F2B47).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.72f)
    val trackBorder = if (checked) Color.White.copy(alpha = 0.56f) else tokens.glassBorderEnd.copy(alpha = 0.72f)
    val accentColor = tokens.accentGradient.first()

    Box(
        modifier = modifier
            .sizeIn(minWidth = 56.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { next ->
                    platformPlayHaptic("TICK")
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (checked) {
                        Modifier.background(flowingBrush)
                    } else {
                        Modifier.background(uncheckedColor)
                    }
                )
                .border(1.25.dp, trackBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset.coerceIn(2.dp, 27.dp))
                    .size(width = thumbWidth.coerceAtLeast(14.dp), height = thumbHeight.coerceAtLeast(14.dp))
                    .shadow(
                        elevation = if (checked) 4.dp else 2.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = accentColor.copy(alpha = 0.3f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (checked) Color.White
                        else if (tokens.isDark) Color(0xFFCBD5E1)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checkProgress > 0.05f) {
                    Canvas(modifier = Modifier.size(13.dp)) {
                        if (size.width <= 2f || size.height <= 2f) return@Canvas
                        val p = checkProgress.coerceIn(0f, 1f)
                        val stroke = 2.dp.toPx()
                        val path = Path().apply {
                            val start = Offset(size.width * 0.18f, size.height * 0.52f)
                            val mid = Offset(size.width * 0.43f, size.height * 0.76f)
                            val end = Offset(size.width * 0.84f, size.height * 0.24f)
                            moveTo(start.x, start.y)
                            val seg1 = (p * 2f).coerceIn(0f, 1f)
                            lineTo(
                                start.x + (mid.x - start.x) * seg1,
                                start.y + (mid.y - start.y) * seg1
                            )
                            if (p > 0.5f) {
                                val seg2 = ((p - 0.5f) * 2f).coerceIn(0f, 1f)
                                lineTo(
                                    mid.x + (end.x - mid.x) * seg2,
                                    mid.y + (end.y - mid.y) * seg2
                                )
                            }
                        }
                        drawPath(
                            path = path,
                            color = accentColor,
                            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pure M3 Expressive × Liquid Glass Slider.
 * Features a thick frosted capsule track, flowing-gradient active fill,
 * and M3E's signature tall morphing pill handle.
 */
@Composable
fun ExpressiveGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val tokens = LocalLiquidGlassTokens.current
    val density = LocalDensity.current

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0.0001f } ?: 1f
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val thumbWidthDp by animateDpAsState(
        targetValue = if (isDragging && enabled) 7.dp else 11.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_slider_thumb_w"
    )
    val thumbHeightDp by animateDpAsState(
        targetValue = if (isDragging && enabled) 34.dp else 28.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_slider_thumb_h"
    )

    val safeColors = if (tokens.accentGradient.size >= 2) {
        tokens.accentGradient
    } else {
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
    }
    val trackBg = if (tokens.isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    val thumbColor = if (tokens.isDark) Color.White else safeColors.first()
    val thumbCutoutColor = MaterialTheme.colorScheme.surface

    fun updateFromPx(xPx: Float) {
        val w = trackWidthPx
        if (w <= 2f) return
        val pad = with(density) { 8.dp.toPx() }
        val usable = (w - pad * 2f).coerceAtLeast(1f)
        val frac = ((xPx - pad) / usable).coerceIn(0f, 1f)
        val r = latestRange
        val nextVal = r.start + (r.endInclusive - r.start) * frac
        latestOnValueChange(nextVal.coerceIn(r.start, r.endInclusive))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .semantics(mergeDescendants = true) {
                setProgress { target ->
                    val clamped = target.coerceIn(valueRange.start, valueRange.endInclusive)
                    latestOnValueChange(clamped)
                    true
                }
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    platformPlayHaptic("TICK")
                    updateFromPx(offset.x)
                    latestOnFinished?.invoke()
                }
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        platformPlayHaptic("TICK")
                        updateFromPx(offset.x)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromPx(change.position.x)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            val pad = 8.dp.toPx().coerceAtMost(w * 0.2f)
            val usableW = (w - pad * 2f).coerceAtLeast(2f)
            val trackH = 14.dp.toPx()
            val trackTop = (h - trackH) / 2f
            val trackRadius = CornerRadius(trackH / 2f, trackH / 2f)

            drawRoundRect(
                color = trackBg,
                topLeft = Offset(pad, trackTop),
                size = Size(usableW, trackH),
                cornerRadius = trackRadius
            )
            drawRoundRect(
                color = tokens.glassBorderStart.copy(alpha = 0.52f),
                topLeft = Offset(pad, trackTop),
                size = Size(usableW, trackH),
                cornerRadius = trackRadius,
                style = Stroke(width = 1.dp.toPx())
            )

            val thumbCenterX = pad + usableW * normalized
            val activeW = (thumbCenterX - pad).coerceIn(0f, usableW)
            if (activeW > 2f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = safeColors,
                        startX = pad,
                        endX = (pad + activeW).coerceAtLeast(pad + 2f)
                    ),
                    topLeft = Offset(pad, trackTop),
                    size = Size(activeW, trackH),
                    cornerRadius = trackRadius
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.32f),
                    topLeft = Offset(pad + 2f, trackTop + 1.5f),
                    size = Size((activeW - 4f).coerceAtLeast(0f), (trackH * 0.34f).coerceAtLeast(1f)),
                    cornerRadius = trackRadius
                )
            }

            drawCircle(
                color = safeColors.last().copy(alpha = 0.55f),
                radius = 2.4.dp.toPx(),
                center = Offset(pad + usableW - 5.dp.toPx(), h / 2f)
            )

            val tw = thumbWidthDp.toPx()
            val th = thumbHeightDp.toPx()
            val haloPad = 3.dp.toPx()
            drawRoundRect(
                color = thumbCutoutColor.copy(alpha = 0.92f),
                topLeft = Offset(thumbCenterX - tw / 2f - haloPad, (h - th) / 2f - haloPad),
                size = Size(tw + haloPad * 2f, th + haloPad * 2f),
                cornerRadius = CornerRadius((tw + haloPad * 2f) / 2f, (tw + haloPad * 2f) / 2f)
            )
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbCenterX - tw / 2f, (h - th) / 2f),
                size = Size(tw, th),
                cornerRadius = CornerRadius(tw / 2f, tw / 2f)
            )
        }
    }
}

/**
 * Pure M3 Expressive × Liquid Glass Input Field.
 * Preserves BasicTextField semantics & testTags directly on the editable node while wrapping
 * the input inside a specular frosted glass capsule with spring focus corner morphing.
 */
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
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    shape: Shape? = null
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val cornerDp by animateDpAsState(
        targetValue = if (isFocused) 15.dp else 20.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_textfield_corner"
    )
    val resolvedShape = shape ?: RoundedCornerShape(cornerDp.coerceAtLeast(10.dp))
    val labelColor by animateColorAsState(
        targetValue = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = PureGlassMotion.fastEffects(),
        label = "uikit_textfield_label"
    )
    val focusBrush = rememberFlowingGradientBrush(
        colors = if (isFocused) tokens.accentGradient else listOf(tokens.glassBorderStart, tokens.glassBorderEnd),
        spanPx = 420f,
        verticalRatio = 0.2f
    )
    val bgColor = if (isFocused) tokens.glassContainerStrong else tokens.glassContainer
    val effectiveTextStyle = textStyle.copy(
        color = if (textStyle.color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else textStyle.color
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = effectiveTextStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(tokens.accentGradient.first()),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = if (minLines > 1) (22 * minLines + 30).dp else 54.dp)
                    .graphicsLayer { alpha = if (enabled) 1f else 0.52f }
                    .clip(resolvedShape)
                    .background(bgColor, resolvedShape)
                    .border(
                        width = if (isFocused) 1.75.dp else 1.15.dp,
                        brush = focusBrush,
                        shape = resolvedShape
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (size.width <= 4f || size.height <= 4f) return@drawBehind
                            val glintAlpha = if (tokens.isDark) 0.12f else 0.45f
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = glintAlpha), Color.Transparent)
                                ),
                                start = Offset(size.width * 0.1f, 1.5f),
                                end = Offset(size.width * 0.9f, 1.5f),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = if (minLines > 2) Alignment.Top else Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Box(modifier = Modifier.padding(top = if (minLines > 2) 4.dp else 0.dp)) {
                                leadingIcon()
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (label != null) {
                            ProvideTextStyle(
                                MaterialTheme.typography.labelSmall.copy(
                                    color = labelColor,
                                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold
                                )
                            ) {
                                label()
                            }
                        }
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty() && placeholder != null) {
                                ProvideTextStyle(
                                    effectiveTextStyle.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                ) {
                                    placeholder()
                                }
                            }
                            innerTextField()
                        }
                    }

                    if (trailingIcon != null) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                            trailingIcon()
                        }
                    }
                }
            }
        }
    )
}

/**
 * Pure M3 Expressive × Liquid Glass Icon Action Pill.
 * Enforces 48.dp touch target, spring press scale + circle-to-squircle morph, and haptic feedback.
 */
@Composable
fun ExpressiveGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    containerColor: Color? = null,
    content: @Composable () -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.88f else 1f,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_iconbtn_scale"
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled) 14.dp else 24.dp,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_iconbtn_corner"
    )
    val resolvedShape = RoundedCornerShape(corner.coerceAtLeast(8.dp))
    val resolvedBg = when {
        containerColor != null -> containerColor
        isPressed && enabled -> tokens.accentGradient.first().copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
        else -> Color.Transparent
    }
    val showBorder = containerColor != null || (isPressed && enabled)

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.40f
            }
            .clip(resolvedShape)
            .background(resolvedBg)
            .then(
                if (showBorder) {
                    Modifier.border(1.dp, tokens.glassBorderStart.copy(alpha = 0.55f), resolvedShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    platformPlayHaptic("TICK")
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val contentColor = tint ?: LocalContentColor.current
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Custom M3 Expressive × Liquid Glass Confirmation Dialog (replaces stock AlertDialog).
 */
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
    val tokens = LocalLiquidGlassTokens.current
    val resolvedAccent = accentColor ?: tokens.accentGradient.first()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val scaleSpec = PureGlassMotion.defaultSpatial<Float>()
    val fadeSpec = PureGlassMotion.defaultEffects<Float>()

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(fadeSpec) + scaleIn(initialScale = 0.90f, animationSpec = scaleSpec),
            exit = fadeOut(fadeSpec) + scaleOut(targetScale = 0.92f, animationSpec = scaleSpec)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 520.dp)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    modifier = modifier.fillMaxWidth(),
                    cornerRadius = 34.dp,
                    strong = true,
                    glowAccent = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveShapeMedallion(
                            emoji = emoji,
                            lobes = 8,
                            size = 46.dp,
                            containerColor = resolvedAccent.copy(alpha = if (tokens.isDark) 0.28f else 0.16f)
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

                    Spacer(Modifier.height(18.dp))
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

/**
 * Custom M3 Expressive × Liquid Glass Dropdown Popup (replaces stock DropdownMenu).
 */
@Composable
fun ExpressiveGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val density = LocalDensity.current
    val offsetY = with(density) { 4.dp.roundToPx() }
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        LiquidGlassCard(
            modifier = modifier
                .widthIn(min = 216.dp, max = 320.dp)
                .padding(4.dp),
            cornerRadius = 24.dp,
            strong = true,
            glowAccent = true,
            contentPadding = PaddingValues(6.dp),
            content = content
        )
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
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_dropitem_scale"
    )
    val itemShape = RoundedCornerShape(16.dp)
    val bg = when {
        selected -> tokens.accentGradient.first().copy(alpha = if (tokens.isDark) 0.28f else 0.14f)
        isPressed -> tokens.glassContainer
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(itemShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    platformPlayHaptic("TICK")
                    onClick()
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                leadingIcon()
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            ProvideTextStyle(
                MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            ) {
                text()
            }
        }
    }
}

/**
 * Prismatic hairline gradient divider replacing flat HorizontalDivider.
 */
@Composable
fun ExpressiveGlassDivider(
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        tokens.glassBorderStart.copy(alpha = 0.72f),
                        tokens.accentGradient.first().copy(alpha = 0.34f),
                        tokens.glassBorderEnd.copy(alpha = 0.65f),
                        Color.Transparent
                    )
                )
            )
    )
}

/**
 * Custom Liquid Glass × M3E Floating Snackbar capsule renderer.
 */
@Composable
fun ExpressiveGlassSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 10.dp)
    ) { data ->
        LiquidGlassCard(
            cornerRadius = 24.dp,
            strong = true,
            glowAccent = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(tokens.accentGradient.first().copy(alpha = if (tokens.isDark) 0.28f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    CustomGlyphIcon(glyph = "sparkles", size = 16.dp, tintOverride = tokens.accentGradient.first())
                }
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val actionLabel = data.visuals.actionLabel
                if (!actionLabel.isNullOrBlank()) {
                    ExpressiveTonalButton(
                        text = actionLabel,
                        onClick = { data.performAction() }
                    )
                }
            }
        }
    }
}
