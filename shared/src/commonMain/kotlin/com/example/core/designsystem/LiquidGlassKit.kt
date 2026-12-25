package com.example.core.designsystem

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.uikit.AuroraFlowBackground as UiKitAuroraFlowBackground
import com.example.core.uikit.ClipboardUtils as UiKitClipboardUtils
import com.example.core.uikit.ExpressiveActionChip as UiKitExpressiveActionChip
import com.example.core.uikit.ExpressiveBadgeChip as UiKitExpressiveBadgeChip
import com.example.core.uikit.ExpressiveCircularWavyProgress as UiKitExpressiveCircularWavyProgress
import com.example.core.uikit.ExpressiveConfirmDialog as UiKitExpressiveConfirmDialog
import com.example.core.uikit.ExpressiveDialogShell as UiKitExpressiveDialogShell
import com.example.core.uikit.ExpressiveDirectionalTabContent as UiKitExpressiveDirectionalTabContent
import com.example.core.uikit.ExpressiveEmptyState as UiKitExpressiveEmptyState
import com.example.core.uikit.ExpressiveGlassDivider as UiKitExpressiveGlassDivider
import com.example.core.uikit.ExpressiveGlassDropdownItem as UiKitExpressiveGlassDropdownItem
import com.example.core.uikit.ExpressiveGlassDropdownMenu as UiKitExpressiveGlassDropdownMenu
import com.example.core.uikit.ExpressiveGlassIconButton as UiKitExpressiveGlassIconButton
import com.example.core.uikit.ExpressiveGlassSlider as UiKitExpressiveGlassSlider
import com.example.core.uikit.ExpressiveGlassSnackbarHost as UiKitExpressiveGlassSnackbarHost
import com.example.core.uikit.ExpressiveGlassSwitch as UiKitExpressiveGlassSwitch
import com.example.core.uikit.ExpressiveGlassTextField as UiKitExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton as UiKitExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse as UiKitExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSectionHeader as UiKitExpressiveSectionHeader
import com.example.core.uikit.ExpressiveSegmentedGroup as UiKitExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveShapeMedallion as UiKitExpressiveShapeMedallion
import com.example.core.uikit.ExpressiveStatPill as UiKitExpressiveStatPill
import com.example.core.uikit.ExpressiveTonalButton as UiKitExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar as UiKitExpressiveWaveProgressBar
import com.example.core.uikit.HapticUtils as UiKitHapticUtils
import com.example.core.uikit.LiquidGlassCard as UiKitLiquidGlassCard
import com.example.core.uikit.rememberFlowingGradientBrush as uiKitRememberFlowingGradientBrush

/**
 * Compatibility delegates forwarding to the unified `com.example.core.uikit` package.
 */
typealias HapticUtils = UiKitHapticUtils
typealias ClipboardUtils = UiKitClipboardUtils

@Composable
fun rememberFlowingGradientBrush(
    colors: List<Color>,
    spanPx: Float = 720f,
    verticalRatio: Float = 0.28f
): Brush = uiKitRememberFlowingGradientBrush(
    colors = colors,
    spanPx = spanPx,
    verticalRatio = verticalRatio
)

@Composable
fun <T> ExpressiveDirectionalTabContent(
    targetState: T,
    indexOf: (T) -> Int,
    modifier: Modifier = Modifier,
    label: String = "expressive_tab_content",
    content: @Composable (T) -> Unit
) = UiKitExpressiveDirectionalTabContent(
    targetState = targetState,
    indexOf = indexOf,
    modifier = modifier,
    label = label,
    content = content
)

@Composable
fun AuroraFlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) = UiKitAuroraFlowBackground(
    modifier = modifier,
    content = content
)

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    strong: Boolean = false,
    glowAccent: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = UiKitLiquidGlassCard(
    modifier = modifier,
    cornerRadius = cornerRadius,
    strong = strong,
    glowAccent = glowAccent,
    contentPadding = contentPadding,
    onClick = onClick,
    content = content
)

@Composable
fun ExpressiveGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    gradientColors: List<Color>? = null
) = UiKitExpressiveGradientButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    enabled = enabled,
    gradientColors = gradientColors
)

@Composable
fun ExpressiveTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true
) = UiKitExpressiveTonalButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    tint = tint,
    enabled = enabled
)

@Composable
fun ExpressiveSegmentedGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) = UiKitExpressiveSegmentedGroup(
    options = options,
    selectedIndex = selectedIndex,
    onSelect = onSelect,
    modifier = modifier,
    scrollable = scrollable
)

@Composable
fun ExpressiveShapeMedallion(
    emoji: String,
    lobes: Int = 9,
    size: Dp = 46.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier
) = UiKitExpressiveShapeMedallion(
    emoji = emoji,
    lobes = lobes,
    size = size,
    containerColor = containerColor,
    modifier = modifier
)

@Composable
fun ExpressiveActionChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    glyph: String? = null,
    onClick: () -> Unit
) = UiKitExpressiveActionChip(text, modifier, color, selected, glyph, onClick)

@Composable
fun ExpressiveBadgeChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    glyph: String? = null,
    onClick: (() -> Unit)? = null
) = UiKitExpressiveBadgeChip(
    text = text,
    modifier = modifier,
    color = color,
    selected = selected,
    glyph = glyph,
    onClick = onClick
)

@Composable
fun ExpressiveWaveProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    gradientColors: List<Color>? = null
) = UiKitExpressiveWaveProgressBar(
    progress = progress,
    modifier = modifier,
    height = height,
    gradientColors = gradientColors
)

@Composable
fun ExpressiveCircularWavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    color: Color = MaterialTheme.colorScheme.primary
) = UiKitExpressiveCircularWavyProgress(
    progress = progress,
    modifier = modifier,
    size = size,
    color = color
)

@Composable
fun ExpressiveSectionHeader(
    title: String,
    subtitle: String? = null,
    emoji: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) = UiKitExpressiveSectionHeader(
    title = title,
    subtitle = subtitle,
    emoji = emoji,
    trailing = trailing
)

@Composable
fun ExpressiveDialogShell(
    title: String,
    subtitle: String? = null,
    emoji: String = "sparkles",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) = UiKitExpressiveDialogShell(
    title = title,
    subtitle = subtitle,
    emoji = emoji,
    onDismiss = onDismiss,
    modifier = modifier,
    wide = wide,
    content = content
)

@Composable
fun ExpressiveLoadingPulse(
    label: String,
    modifier: Modifier = Modifier
) = UiKitExpressiveLoadingPulse(
    label = label,
    modifier = modifier
)

@Composable
fun ExpressiveEmptyState(
    glyph: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) = UiKitExpressiveEmptyState(
    glyph = glyph,
    title = title,
    subtitle = subtitle,
    modifier = modifier,
    actionLabel = actionLabel,
    onAction = onAction
)

@Composable
fun ExpressiveStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    glyph: String? = null
) = UiKitExpressiveStatPill(
    label = label,
    value = value,
    modifier = modifier,
    accent = accent,
    glyph = glyph
)

@Composable
fun ExpressiveGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = UiKitExpressiveGlassSwitch(
    checked = checked,
    onCheckedChange = onCheckedChange,
    modifier = modifier,
    enabled = enabled
)

@Composable
fun ExpressiveGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) = UiKitExpressiveGlassSlider(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    valueRange = valueRange,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished
)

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
) = UiKitExpressiveGlassTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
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
    shape = shape
)

@Composable
fun ExpressiveGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    containerColor: Color? = null,
    bursts: com.example.core.uikit.Bursts? = null,
    content: @Composable () -> Unit
) = UiKitExpressiveGlassIconButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    tint = tint,
    containerColor = containerColor,
    bursts = bursts,
    content = content
)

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
) = UiKitExpressiveConfirmDialog(
    onDismissRequest = onDismissRequest,
    title = title,
    confirmButton = confirmButton,
    modifier = modifier,
    dismissButton = dismissButton,
    text = text,
    emoji = emoji,
    accentColor = accentColor
)

@Composable
fun ExpressiveGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) = UiKitExpressiveGlassDropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    content = content
)

@Composable
fun ExpressiveGlassDropdownItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    selected: Boolean = false
) = UiKitExpressiveGlassDropdownItem(
    text = text,
    onClick = onClick,
    modifier = modifier,
    leadingIcon = leadingIcon,
    selected = selected
)

@Composable
fun ExpressiveGlassDivider(
    modifier: Modifier = Modifier
) = UiKitExpressiveGlassDivider(modifier = modifier)

@Composable
fun ExpressiveGlassSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) = UiKitExpressiveGlassSnackbarHost(
    hostState = hostState,
    modifier = modifier
)
