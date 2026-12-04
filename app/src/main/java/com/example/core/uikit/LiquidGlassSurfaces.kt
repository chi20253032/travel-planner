package com.example.core.uikit

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.LocalFlowGradientConfig
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.PureGlassMotion
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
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
    val transition = rememberInfiniteTransition(label = "uikit_flowing_gradient_brush")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = spanPx * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "uikit_gradient_shift"
    )
    return Brush.linearGradient(
        colors = safeColors,
        start = Offset(shift - spanPx, (shift - spanPx) * verticalRatio),
        end = Offset(shift, shift * verticalRatio),
        tileMode = TileMode.Mirror
    )
}

@Composable
fun <T> ExpressiveDirectionalTabContent(
    targetState: T,
    indexOf: (T) -> Int,
    modifier: Modifier = Modifier,
    label: String = "expressive_tab_content",
    content: @Composable (T) -> Unit
) {
    val spatialOffsetSpec = PureGlassMotion.defaultSpatial<IntOffset>()
    val spatialFloatSpec = PureGlassMotion.defaultSpatial<Float>()
    val effectsSpec = PureGlassMotion.defaultEffects<Float>()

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

/**
 * Multi-harmonic ambient aurora background paired with Liquid Glass × M3 Expressive surfaces.
 */
@Composable
fun AuroraFlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val flowConfig = LocalFlowGradientConfig.current
    val baseBg = MaterialTheme.colorScheme.background
    val speed = flowConfig.speedMultiplier.coerceIn(0.4f, 2.5f)
    val transition = rememberInfiniteTransition(label = "uikit_aurora_flow")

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
        label = "uikit_aurora_phase"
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
        label = "uikit_aurora_wave_norm"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                if (size.width <= 2f || size.height <= 2f) return@drawBehind
                val c0 = tokens.auroraColors.getOrElse(0) { baseBg }
                val c1 = tokens.auroraColors.getOrElse(1) { c0 }
                val c2 = tokens.auroraColors.getOrElse(2) { c1 }
                val c3 = tokens.auroraColors.getOrElse(3) { c0 }
                val activeNorm = if (flowConfig.enabled) flowNorm else 0f
                val activePhase = if (flowConfig.enabled) phase else 0.7f

                if (!tokens.isOled) {
                    val vx = size.width * 0.92f
                    val vy = size.height * 0.72f
                    val offsetFactor = activeNorm * 2f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(c0, c1.copy(alpha = 0.92f), c2.copy(alpha = 0.86f), c3),
                            start = Offset((-1f + offsetFactor) * vx, (-1f + offsetFactor) * vy),
                            end = Offset(offsetFactor * vx, offsetFactor * vy),
                            tileMode = TileMode.Mirror
                        )
                    )
                }

                val orb1Center = Offset(
                    x = size.width * (0.20f + 0.21f * cos(activePhase)),
                    y = size.height * (0.16f + 0.14f * sin(activePhase))
                )
                val orb2Center = Offset(
                    x = size.width * (0.78f - 0.18f * sin(activePhase)),
                    y = size.height * (0.45f + 0.19f * cos(2f * activePhase))
                )
                val orb3Center = Offset(
                    x = size.width * (0.38f + 0.22f * sin(2f * activePhase)),
                    y = size.height * (0.85f - 0.14f * cos(activePhase))
                )

                val orbAlpha = if (tokens.isOled) 0.28f else if (tokens.isDark) 0.58f else 0.82f
                val r1 = (size.maxDimension * 0.64f).coerceAtLeast(1f)
                val r2 = (size.maxDimension * 0.68f).coerceAtLeast(1f)
                val r3 = (size.maxDimension * 0.60f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = orbAlpha), Color.Transparent),
                        center = orb1Center,
                        radius = r1
                    ),
                    center = orb1Center,
                    radius = r1
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c2.copy(alpha = orbAlpha), Color.Transparent),
                        center = orb2Center,
                        radius = r2
                    ),
                    center = orb2Center,
                    radius = r2
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.accentGradient.first().copy(alpha = orbAlpha * 0.44f), Color.Transparent),
                        center = orb3Center,
                        radius = r3
                    ),
                    center = orb3Center,
                    radius = r3
                )
            },
        content = content
    )
}

/**
 * Pure Custom Liquid Glass container card with dual-layer prismatic refraction,
 * specular top highlight, inner luminance wash, and spring-driven press corner morphing.
 */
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
        targetValue = if (isPressed && onClick != null) 0.964f else 1f,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_card_scale"
    )
    val morphedCorner by animateDpAsState(
        targetValue = if (isPressed && onClick != null) (cornerRadius - 10.dp).coerceAtLeast(14.dp) else cornerRadius,
        animationSpec = PureGlassMotion.fastSpatial(),
        label = "uikit_card_corner"
    )

    val safeCorner = morphedCorner.coerceAtLeast(0.dp)
    val shape = RoundedCornerShape(safeCorner)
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
            Color.White.copy(alpha = if (tokens.isDark) 0.13f else 0.54f),
            tokens.accentGradient.first().copy(alpha = if (tokens.isDark) 0.10f else 0.08f),
            Color.Transparent
        )
    } else {
        listOf(
            Color.White.copy(alpha = if (tokens.isDark) 0.08f else 0.42f),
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
                elevation = if (tokens.isDark) 8.dp else 12.dp,
                shape = shape,
                ambientColor = tokens.accentGradient.first().copy(alpha = 0.24f),
                spotColor = tokens.accentGradient.last().copy(alpha = 0.20f)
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
                        verticalRatio = 0.72f
                    )
                )
                .drawBehind {
                    if (size.width <= 4f || size.height <= 4f) return@drawBehind
                    val cornerPx = safeCorner.toPx()
                    val innerInset = 2.dp.toPx()
                    // Subtle inner prismatic depth rim
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (tokens.isDark) 0.12f else 0.46f),
                                Color.Transparent,
                                tokens.accentGradient.last().copy(alpha = if (tokens.isDark) 0.08f else 0.05f)
                            )
                        ),
                        topLeft = Offset(innerInset, innerInset),
                        size = size.copy(
                            width = (size.width - innerInset * 2f).coerceAtLeast(0f),
                            height = (size.height - innerInset * 2f).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius((cornerPx - innerInset).coerceAtLeast(0f)),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // Specular top caustic glint
                    val sheenAlpha = when {
                        tokens.isOled -> 0.16f
                        tokens.isDark -> 0.20f
                        else -> 0.72f
                    }
                    val startX = size.width * 0.09f
                    val endX = size.width * 0.91f
                    if (endX > startX + 1f) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = sheenAlpha),
                                    Color.Transparent
                                ),
                                startX = startX,
                                endX = endX
                            ),
                            start = Offset(startX, 1.5f),
                            end = Offset(endX, 1.5f),
                            strokeWidth = 2.4f
                        )
                    }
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

fun customScallopShape(
    lobes: Int = 9,
    depthRatio: Float = 0.085f
): Shape = GenericShape { size, _ ->
    val safeLobes = lobes.coerceAtLeast(3)
    val safeDepth = depthRatio.coerceIn(0.02f, 0.22f)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = minOf(cx, cy)
    val steps = safeLobes * 16
    for (i in 0..steps) {
        val angle = (2.0 * PI * i / steps) - (PI / 2.0)
        val wave = 0.5 + 0.5 * cos(safeLobes * angle)
        val r = maxR * (1f - safeDepth + safeDepth * wave.toFloat())
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
fun ExpressiveShapeMedallion(
    emoji: String,
    lobes: Int = 9,
    size: Dp = 46.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier
) {
    val shape: Shape = remember(lobes) { customScallopShape(lobes = lobes) }
    val strings = LocalAppStrings.current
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
            contentDescription = CatalogTranslations.localizedGlyphLabel(emoji, strings.language)
        )
    }
}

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
                    lobes = 9,
                    size = 42.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.76f)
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

/**
 * Reusable Liquid Glass × M3E multi-language picker card shared between Onboarding and Settings.
 */
@Composable
fun LanguageSelectorCard(
    selectedCode: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val strings = LocalAppStrings.current
    val activeLang = AppLanguage.fromCode(selectedCode)
    val effectiveLang = AppLanguage.resolveEffective(activeLang)

    LiquidGlassCard(
        cornerRadius = if (compact) 22.dp else 26.dp,
        strong = true,
        glowAccent = activeLang != AppLanguage.SYSTEM,
        contentPadding = PaddingValues(if (compact) 14.dp else 16.dp),
        modifier = modifier.testTag("uikit_language_selector_card")
    ) {
        ExpressiveSectionHeader(
            title = strings.languageSectionTitle,
            subtitle = if (compact) null else strings.languageSectionSubtitle,
            emoji = "globe"
        ) {
            ExpressiveBadgeChip(
                text = effectiveLang.shortBadge,
                selected = true
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = lang == activeLang
                val label = if (lang == AppLanguage.SYSTEM) {
                    strings.systemDefault
                } else {
                    "${lang.nativeLabel} (${lang.shortBadge})"
                }
                ExpressiveBadgeChip(
                    text = label,
                    selected = isSelected,
                    onClick = { onSelectLanguage(lang) },
                    modifier = Modifier.testTag("lang_chip_${lang.code}")
                )
            }
        }
    }
}

/**
 * v6.1 Liquid Glass × M3E readiness & packing progress strip with 1-tap AI optimization trigger.
 */
@Composable
fun ExpressiveTripProgressStrip(
    readinessScore: Int,
    readinessGrade: String,
    packingDone: Int,
    packingTotal: Int,
    alertCount: Int,
    onAiOptimizeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val safeScore = readinessScore.coerceIn(0, 100)
    val safeTotal = packingTotal.coerceAtLeast(1)
    val packingPct = ((packingDone * 100f) / safeTotal.toFloat()).toInt().coerceIn(0, 100)
    val scoreColor = when {
        safeScore >= 80 -> tokens.successColor
        safeScore >= 50 -> MaterialTheme.colorScheme.primary
        else -> tokens.warningColor
    }

    LiquidGlassCard(
        cornerRadius = 26.dp,
        strong = true,
        glowAccent = alertCount > 0,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier.testTag("trip_progress_strip_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                ExpressiveCircularWavyProgress(
                    progress = safeScore / 100f,
                    size = 52.dp,
                    color = scoreColor
                )
                Text(
                    text = readinessGrade,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = scoreColor
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${V61Translations.progressStripTitle(strings.language)} · $safeScore%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = V61Translations.progressStripPackingFmt(strings.language)
                        .format(packingDone, packingTotal, packingPct, alertCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ExpressiveWaveProgressBar(
                    progress = (safeScore / 100f).coerceIn(0f, 1f),
                    height = 10.dp
                )
            }
            ExpressiveGradientButton(
                text = V61Translations.progressStripAiFixBtn(strings.language),
                icon = Icons.Default.AutoAwesome,
                onClick = onAiOptimizeClick,
                modifier = Modifier.testTag("progress_strip_ai_fix_btn")
            )
        }
    }
}

