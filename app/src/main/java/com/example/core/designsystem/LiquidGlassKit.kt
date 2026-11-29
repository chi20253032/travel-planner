package com.example.core.designsystem

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.graphics.shapes.RoundedPolygon
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object HapticUtils {
    fun performClick(haptic: HapticFeedback) {
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    fun performHeavyImpact(haptic: HapticFeedback) {
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
}

object ClipboardUtils {
    fun copyText(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

/**
 * Seamless, continuous flowing linear gradient using TileMode.Mirror and spatial translation.
 * Never snaps abruptly when resetting phase because the mirrored period aligns smoothly across 0..2*spanPx.
 */
@Composable
fun rememberFlowingGradientBrush(
    colors: List<Color>,
    spanPx: Float = 720f,
    verticalRatio: Float = 0.28f
): Brush {
    val flowConfig = LocalFlowGradientConfig.current
    val safeColors = if (colors.size >= 2) colors else listOf(Color(0xFF4F46E5), Color(0xFFEC4899))
    if (!flowConfig.enabled) {
        return remember(safeColors, spanPx, verticalRatio) {
            Brush.linearGradient(
                colors = safeColors,
                start = Offset.Zero,
                end = Offset(spanPx, spanPx * verticalRatio),
                tileMode = TileMode.Mirror
            )
        }
    }

    val durationMs = (4200f / flowConfig.speedMultiplier.coerceIn(0.4f, 2.5f)).toInt().coerceIn(1400, 12000)
    val transition = rememberInfiniteTransition(label = "flowing_gradient_brush")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = spanPx * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gradient_shift"
    )
    return Brush.linearGradient(
        colors = safeColors,
        start = Offset(shift - spanPx, (shift - spanPx) * verticalRatio),
        end = Offset(shift, shift * verticalRatio),
        tileMode = TileMode.Mirror
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveDirectionalTabContent(
    targetState: T,
    indexOf: (T) -> Int,
    modifier: Modifier = Modifier,
    label: String = "expressive_tab_content",
    content: @Composable (T) -> Unit
) {
    val spatialOffsetSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val spatialFloatSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            val fromIdx = indexOf(initialState)
            val toIdx = indexOf(targetState)
            val direction = if (toIdx >= fromIdx) 1 else -1
            val enter = slideInHorizontally(animationSpec = spatialOffsetSpec) { fullWidth ->
                direction * (fullWidth / 4)
            } + fadeIn(animationSpec = effectsSpec) + scaleIn(
                initialScale = 0.968f,
                animationSpec = spatialFloatSpec
            )
            val exit = slideOutHorizontally(animationSpec = spatialOffsetSpec) { fullWidth ->
                -direction * (fullWidth / 5)
            } + fadeOut(animationSpec = effectsSpec) + scaleOut(
                targetScale = 0.975f,
                animationSpec = spatialFloatSpec
            )
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = label
    ) { state ->
        content(state)
    }
}

@Composable
fun AuroraFlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val flowConfig = LocalFlowGradientConfig.current
    val baseBg = MaterialTheme.colorScheme.background
    val speed = flowConfig.speedMultiplier.coerceIn(0.4f, 2.5f)
    val transition = rememberInfiniteTransition(label = "aurora_flow")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (11500f / speed).toInt().coerceIn(3500, 26000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )
    val flowNorm by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (9000f / speed).toInt().coerceIn(2800, 22000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_wave_norm"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                val c0 = tokens.auroraColors.getOrElse(0) { baseBg }
                val c1 = tokens.auroraColors.getOrElse(1) { c0 }
                val c2 = tokens.auroraColors.getOrElse(2) { c1 }
                val c3 = tokens.auroraColors.getOrElse(3) { c0 }
                val activeNorm = if (flowConfig.enabled) flowNorm else 0f
                val activePhase = if (flowConfig.enabled) phase else 0.7f

                if (!tokens.isOled && size.width > 1f && size.height > 1f) {
                    // Translate along the exact gradient vector V by 2*V across 0..1
                    // so TileMode.Mirror wraps seamlessly without any reset jump.
                    val vx = size.width * 0.92f
                    val vy = size.height * 0.72f
                    val offsetFactor = activeNorm * 2f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(c0, c1.copy(alpha = 0.90f), c2.copy(alpha = 0.85f), c3),
                            start = Offset((-1f + offsetFactor) * vx, (-1f + offsetFactor) * vy),
                            end = Offset(offsetFactor * vx, offsetFactor * vy),
                            tileMode = TileMode.Mirror
                        )
                    )
                }

                // Integer harmonics guarantee f(0) == f(2*PI) on every loop restart
                val orb1Center = Offset(
                    x = size.width * (0.22f + 0.20f * cos(activePhase)),
                    y = size.height * (0.18f + 0.14f * sin(activePhase))
                )
                val orb2Center = Offset(
                    x = size.width * (0.76f - 0.18f * sin(activePhase)),
                    y = size.height * (0.46f + 0.18f * cos(2f * activePhase))
                )
                val orb3Center = Offset(
                    x = size.width * (0.38f + 0.22f * sin(2f * activePhase)),
                    y = size.height * (0.84f - 0.14f * cos(activePhase))
                )

                val orbAlpha = if (tokens.isOled) 0.26f else if (tokens.isDark) 0.56f else 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = orbAlpha), Color.Transparent),
                        center = orb1Center,
                        radius = size.maxDimension * 0.62f
                    ),
                    center = orb1Center,
                    radius = size.maxDimension * 0.62f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c2.copy(alpha = orbAlpha), Color.Transparent),
                        center = orb2Center,
                        radius = size.maxDimension * 0.66f
                    ),
                    center = orb2Center,
                    radius = size.maxDimension * 0.66f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.accentGradient.first().copy(alpha = orbAlpha * 0.42f), Color.Transparent),
                        center = orb3Center,
                        radius = size.maxDimension * 0.58f
                    ),
                    center = orb3Center,
                    radius = size.maxDimension * 0.58f
                )
            },
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    strong: Boolean = false,
    glowAccent: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.962f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "glass_card_press"
    )
    val morphedCorner by animateDpAsState(
        targetValue = if (isPressed && onClick != null) (cornerRadius - 10.dp).coerceAtLeast(14.dp) else cornerRadius,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "glass_card_corner"
    )

    val shape = RoundedCornerShape(morphedCorner.coerceAtLeast(0.dp))
    val containerColor = if (strong) tokens.glassContainerStrong else tokens.glassContainer
    val borderBrush = rememberFlowingGradientBrush(
        colors = if (glowAccent) {
            tokens.accentGradient + tokens.glassBorderStart
        } else {
            listOf(tokens.glassBorderStart, tokens.glassBorderEnd, tokens.glassBorderStart)
        },
        spanPx = 560f,
        verticalRatio = 0.4f
    )
    val innerSheenColors = if (glowAccent) {
        listOf(
            Color.White.copy(alpha = if (tokens.isDark) 0.11f else 0.46f),
            tokens.accentGradient.first().copy(alpha = if (tokens.isDark) 0.08f else 0.06f),
            Color.Transparent
        )
    } else {
        listOf(
            Color.White.copy(alpha = if (tokens.isDark) 0.07f else 0.38f),
            Color.Transparent
        )
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (tokens.isDark) 6.dp else 10.dp,
                shape = shape,
                ambientColor = tokens.accentGradient.first().copy(alpha = 0.22f),
                spotColor = tokens.accentGradient.last().copy(alpha = 0.18f)
            )
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(width = if (glowAccent) 1.75.dp else 1.25.dp, brush = borderBrush)
    ) {
        Box(
            modifier = Modifier
                .background(
                    rememberFlowingGradientBrush(
                        colors = innerSheenColors,
                        spanPx = 800f,
                        verticalRatio = 0.7f
                    )
                )
                .drawBehind {
                    // Liquid Glass v2 top-edge specular refraction highlight
                    val sheenAlpha = when {
                        tokens.isOled -> 0.14f
                        tokens.isDark -> 0.16f
                        else -> 0.62f
                    }
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = sheenAlpha),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.10f, 1.5f),
                        end = Offset(size.width * 0.90f, 1.5f),
                        strokeWidth = 2.2f
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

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
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "btn_scale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed && enabled) 16.dp else 40.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "btn_shape_morph"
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
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = colors.first().copy(alpha = 0.35f),
                spotColor = colors.last().copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(flowingBrush)
            .border(1.dp, Color.White.copy(alpha = 0.38f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticsManager.play(context, HapticPattern.CLICK)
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
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tonal_scale"
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled) 14.dp else 26.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tonal_corner"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    AppHapticsManager.play(context, HapticPattern.TICK)
                    onClick()
                }
            ),
        shape = shape,
        color = tint.copy(alpha = if (tokens.isDark) 0.22f else 0.13f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f))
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSegmentedGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val tokens = LocalLiquidGlassTokens.current
    val rowMod = if (scrollable) {
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    } else {
        modifier.fillMaxWidth()
    }

    Box(modifier = rowMod) {
        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            }
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                customItem(
                    buttonGroupContent = {
                        val shapes = when {
                            options.size == 1 -> ToggleButtonDefaults.shapes()
                            index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        TonalToggleButton(
                            checked = isSelected,
                            onCheckedChange = { onSelect(index) },
                            shapes = shapes,
                            colors = ToggleButtonDefaults.tonalToggleButtonColors(
                                containerColor = if (tokens.isDark) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.80f)
                                } else {
                                    Color.White.copy(alpha = 0.72f)
                                },
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            interactionSource = interactionSource,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .animateWidth(interactionSource)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    menuContent = {}
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveShapeMedallion(
    emoji: String,
    polygon: RoundedPolygon = MaterialShapes.Cookie9Sided,
    size: Dp = 46.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier
) {
    val shape: Shape = polygon.toShape()
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        CustomGlyphIcon(
            glyph = emoji,
            size = (size * 0.56f).coerceAtLeast(18.dp),
            contentDescription = CustomGlyphs.resolve(emoji).label
        )
    }
}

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
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = when {
            isPressed && onClick != null -> 10.dp
            selected -> 14.dp
            else -> 32.dp
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "badge_morph"
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val bg = when {
        selected -> color
        tokens.isDark -> color.copy(alpha = 0.22f)
        else -> color.copy(alpha = 0.13f)
    }
    val fg = if (selected) Color.White else color

    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            AppHapticsManager.play(context, HapticPattern.TICK)
                            onClick()
                        }
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.45f) else color.copy(alpha = 0.28f))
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_wave_progress"
    )
    val activeColor = gradientColors?.firstOrNull() ?: tokens.accentGradient.first()
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

    LinearWavyProgressIndicator(
        progress = { animProgress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height.coerceAtLeast(12.dp)),
        color = activeColor,
        trackColor = trackColor,
        wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    )
}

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
        label = "m3e_circular_wavy"
    )
    CircularWavyProgressIndicator(
        progress = { animProgress.coerceIn(0f, 1f) },
        modifier = modifier.size(size),
        color = color,
        trackColor = color.copy(alpha = 0.18f)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSectionHeader(
    title: String,
    subtitle: String? = null,
    emoji: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!emoji.isNullOrBlank()) {
                ExpressiveShapeMedallion(
                    emoji = emoji,
                    polygon = MaterialShapes.Cookie9Sided,
                    size = 42.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                )
                Spacer(Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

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
    val tokens = LocalLiquidGlassTokens.current
    val headerBrush = rememberFlowingGradientBrush(colors = tokens.accentGradient, spanPx = 620f, verticalRatio = 0.25f)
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
                                    polygon = MaterialShapes.Cookie7Sided,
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
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("dialog_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "閉じる",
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingPulse(
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        ContainedLoadingIndicator(
            modifier = Modifier.size(46.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            indicatorColor = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveEmptyState(
    glyph: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveShapeMedallion(
                emoji = glyph,
                polygon = MaterialShapes.Cookie9Sided,
                size = 56.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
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
    val tokens = LocalLiquidGlassTokens.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = if (tokens.isDark) 0.20f else 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.26f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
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

