package com.example.core.uikit

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.example.core.i18n.said
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import com.example.core.designsystem.titleWeight
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.core.designsystem.m3Corner
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalFlowGradientConfig
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformCopyToClipboard
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object HapticUtils {
    fun performClick(haptic: HapticFeedback) {
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}

object ClipboardUtils {

    fun copyText(@Suppress("UNUSED_PARAMETER") context: Any?, label: String, text: String) {
        platformCopyToClipboard(label, text)
    }
}

/** A gradient that drifts along its colors. Reading it in the draw phase keeps every frame free of recomposition. */
@Composable
fun rememberFlowingGradient(
    colors: List<Color>,
    spanPx: Float = 720f,
    verticalRatio: Float = 0.28f
): () -> Brush {
    val flowConfig = LocalFlowGradientConfig.current
    val safeColors = if (colors.size >= 2) colors else listOf(Color(0xFF4F46E5), Color(0xFFEC4899))
    if (!flowConfig.enabled || UiActivity.putAway) {
        return remember(safeColors, spanPx, verticalRatio) {
            val still = Brush.linearGradient(
                colors = safeColors,
                start = Offset.Zero,
                end = Offset(spanPx, spanPx * verticalRatio),
                tileMode = TileMode.Mirror
            );
            { still }
        }
    }

    val durationMs = (5400f / flowConfig.speedMultiplier.coerceIn(0.4f, 2.5f)).toInt().coerceIn(1800, 14000)
    val transition = rememberInfiniteTransition(label = "uikit_m3e_gradient_brush")
    val shift = transition.animateFloat(
        initialValue = 0f,
        targetValue = spanPx * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "uikit_gradient_shift"
    )
    return remember(safeColors, spanPx, verticalRatio, shift) {
        {
            val at = shift.value
            Brush.linearGradient(
                colors = safeColors,
                start = Offset(at - spanPx, (at - spanPx) * verticalRatio),
                end = Offset(at, at * verticalRatio),
                tileMode = TileMode.Mirror
            )
        }
    }
}

/** [rememberFlowingGradient] for callers that need the brush itself. */
@Composable
fun rememberFlowingGradientBrush(
    colors: List<Color>,
    spanPx: Float = 720f,
    verticalRatio: Float = 0.28f
): Brush = rememberFlowingGradient(colors, spanPx, verticalRatio)()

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

    val pure = isPureGlass()
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            // Glass does not slide sideways: the next screen lands as a drop and spreads over the old one.
            if (pure) return@AnimatedContent (EnterTransition.None togetherWith ExitTransition.None).using(SizeTransform(clip = false))
            val fromIdx = indexOf(initialState)
            val toIdx = indexOf(targetState)
            val direction = if (toIdx >= fromIdx) 1 else -1
            val enter = slideInHorizontally(animationSpec = spatialOffsetSpec) { fullWidth ->
                direction * (fullWidth / 5)
            } + fadeIn(animationSpec = effectsSpec) + scaleIn(
                initialScale = 0.972f,
                animationSpec = spatialFloatSpec
            )
            val exit = slideOutHorizontally(animationSpec = spatialOffsetSpec) { fullWidth ->
                -direction * (fullWidth / 6)
            } + fadeOut(animationSpec = effectsSpec) + scaleOut(
                targetScale = 0.98f,
                animationSpec = spatialFloatSpec
            )
            (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = label
    ) { state ->
        if (pure) Box(spreading(transition), propagateMinConstraints = true) { content(state) } else content(state)
    }
}

/**
 * Draws a crisp rounded-rect gradient border directly via Canvas `drawRoundRect(..., style = Stroke)`
 * to avoid Android Compose `Modifier.border(..., Brush, ...)` Alpha8 mask / thick black border bugs.
 */
fun Modifier.safeGradientRoundedBorder(
    brush: () -> Brush,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.25.dp
): Modifier = movesAlone().drawWithContent {
    drawContent()
    if (size.minDimension > 2f) {
        val strokePx = strokeWidth.toPx().coerceAtLeast(1f)
        val half = strokePx / 2f
        val rPx = (cornerRadius.toPx() - half).coerceAtLeast(0f)
        drawRoundRect(
            brush = brush(),
            topLeft = Offset(half, half),
            size = Size(
                width = (size.width - strokePx).coerceAtLeast(1f),
                height = (size.height - strokePx).coerceAtLeast(1f)
            ),
            cornerRadius = CornerRadius(rPx, rPx),
            style = Stroke(width = strokePx)
        )
    }
}.movesAlone()

private val LocalPhotoTinted = staticCompositionLocalOf { false }

/**
 * Animated flowing aurora backdrop powered by [LocalFlowGradientConfig] and `tokens.auroraColors`,
 * with smooth orbital radial washes + subtle diagonal gradient drift.
 */
@Composable
fun AuroraFlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val flowConfig = LocalFlowGradientConfig.current
    val baseBg = MaterialTheme.colorScheme.background
    val auroraPalette = tokens.auroraColors.ifEmpty {
        listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer
        )
    }
    val primaryColor = auroraPalette.getOrElse(0) { MaterialTheme.colorScheme.primaryContainer }
    val secondaryColor = auroraPalette.getOrElse(1) { MaterialTheme.colorScheme.secondaryContainer }
    val tertiaryColor = auroraPalette.getOrElse(2) { MaterialTheme.colorScheme.tertiaryContainer }

    val style = LocalUiStyle.current
    if (style.blend && !LocalPhotoTinted.current) {
        CompositionLocalProvider(LocalPhotoTinted provides true) { PhotoColors { AuroraFlowBackground(modifier, content) } }
        return
    }
    if (!style.original) {
        BackgroundStage(modifier, content) {
            if (style.liquid) GlassPictureOrWallpaper(style.pureLiquid) else Box(Modifier.fillMaxSize().background(baseBg))
        }
        return
    }

    val primaryAlpha = when {
        tokens.isOled -> 0.16f
        tokens.isDark -> 0.42f
        else -> 0.56f
    }
    val secondaryAlpha = when {
        tokens.isOled -> 0.12f
        tokens.isDark -> 0.34f
        else -> 0.46f
    }
    val tertiaryAlpha = when {
        tokens.isOled -> 0.10f
        tokens.isDark -> 0.30f
        else -> 0.42f
    }

    val phaseState = if (flowConfig.enabled && !tokens.isOled && !UiActivity.putAway) {
        val durationMs = (14000f / flowConfig.speedMultiplier.coerceIn(0.4f, 2.5f)).toInt().coerceIn(4000, 32000)
        val transition = rememberInfiniteTransition(label = "aurora_flow_bg")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        )
    } else {
        remember { mutableFloatStateOf(0.55f) }
    }

    BackgroundStage(modifier, content) {
      if (style.liquid) GlassWallpaper { phaseState.value } else Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                // Read here, so a frame of the animation only redraws and never recomposes.
                val phase = phaseState.value
                if (size.width <= 2f || size.height <= 2f || tokens.isOled) return@drawBehind
                val cx1 = size.width * (0.76f + 0.16f * cos(phase.toDouble()).toFloat())
                val cy1 = size.height * (0.14f + 0.10f * sin(phase.toDouble()).toFloat())
                val cx2 = size.width * (0.18f + 0.14f * sin((phase + 1.4f).toDouble()).toFloat())
                val cy2 = size.height * (0.82f + 0.11f * cos((phase + 0.8f).toDouble()).toFloat())
                val cx3 = size.width * (0.50f + 0.22f * cos((phase * 0.7f + 2.2f).toDouble()).toFloat())
                val cy3 = size.height * (0.48f + 0.16f * sin((phase * 0.7f + 2.2f).toDouble()).toFloat())

                val r1 = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                val r2 = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                val r3 = (size.maxDimension * 0.50f).coerceAtLeast(1f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = primaryAlpha), Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = r1
                    ),
                    center = Offset(cx1, cy1),
                    radius = r1
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = secondaryAlpha), Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = r2
                    ),
                    center = Offset(cx2, cy2),
                    radius = r2
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiaryColor.copy(alpha = tertiaryAlpha), Color.Transparent),
                        center = Offset(cx3, cy3),
                        radius = r3
                    ),
                    center = Offset(cx3, cy3),
                    radius = r3
                )
            }
      )
    }
}

/** Puts [content] over [background] and lets glass in the content refract the background. */
@Composable
private fun BackgroundStage(
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
    background: @Composable () -> Unit
) {
    val liquid = LocalUiStyle.current.liquid
    val resting = LocalUiStyle.current.pureLiquid
    val layer = rememberStageLayer(rests = resting)
    val frost = if (resting) rememberFrost(layer) else null
    val picture = LocalGlassPicture.current
    val light = if (resting) rememberWallpaperLight(layer, Triple(LocalLiquidGlassTokens.current, picture, LocalGlassSky.current), picture != null) else null
    val breath = remember { Breath() }
    Box(modifier.fillMaxSize().then(if (resting && LocalGlassSky.current.fog) breath.touched else Modifier)) {
        Box(Modifier.matchParentSize().movesAlone().then(if (liquid) Modifier.stageLayer(layer) else Modifier)) { background() }
        if (resting) WindowWeatherLayers(layer, frost?.blurred as? StageLayer, breath, Modifier.matchParentSize())
        CompositionLocalProvider(LocalGlassBackdrop provides if (liquid) layer else LocalGlassBackdrop.current, LocalWallpaperLight provides light, LocalFrost provides frost) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

/**
 * The card everything sits on. M3E: a filled card with a Material color role. Original: gradient
 * outline on accented cards. Liquid Glass: refracting glass that nested glass refracts in turn.
 */
/** True inside a dialog, whose own surface has the color that cards have on a screen. */
internal val LocalInsideDialog = staticCompositionLocalOf { false }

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
    val style = LocalUiStyle.current
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressed = isPressed && onClick != null

    val plain = style.plainM3e
    val restCorner = if (plain) 12.dp else if (style.m3e) m3Corner(cornerRadius) else cornerRadius
    val scale by animateFloatAsState(
        targetValue = if (pressed && !style.liquid && !style.m3e) 0.976f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "card_scale"
    )
    val morphedCorner by animateDpAsState(
        targetValue = if (pressed && !plain && !style.pureLiquid) (restCorner - 10.dp).coerceAtLeast(12.dp) else restCorner,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "card_corner"
    )
    val corner = morphedCorner.coerceAtLeast(4.dp)
    val shape = RoundedCornerShape(corner)

    val containerColor = when {
        style.pureLiquid -> (if (tokens.isDark) scheme.surfaceContainer else scheme.surfaceContainerLowest).let {
            if (glowAccent) scheme.primary.copy(alpha = 0.10f).compositeOver(it) else it
        }
        // Material's own steps of color; only the edge of the main card is not hers.
        style.solidBlend -> when {
            glowAccent -> scheme.primaryContainer.copy(alpha = if (tokens.isDark) 0.75f else 0.6f).compositeOver(scheme.surfaceContainerLow)
            else -> scheme.surfaceContainerLow
        }
        style.original -> when {
            glowAccent -> scheme.primaryContainer.copy(alpha = if (tokens.isDark) 0.55f else 0.42f)
            strong -> scheme.surfaceContainerLow
            else -> scheme.surfaceContainerLowest
        }
        glowAccent -> scheme.primaryContainer
        LocalInsideDialog.current -> scheme.surfaceContainerLow
        plain -> scheme.surfaceContainerLow
        strong -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainer
    }
    val outlined = style.original && !style.liquid && !style.m3e
    val border = when {
        glowAccent || !outlined -> null
        tokens.isOled -> BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f))
        else -> BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.55f))
    }
    // Material's elevated card: one resting height for the whole collection.
    val shadow = if ((plain || style.solidBlend && !glowAccent && !tokens.isOled) && !LocalInsideDialog.current) 1.dp else if (strong && outlined && !tokens.isOled && !glowAccent) 3.dp else 0.dp
    val glow = if (glowAccent && style.original) {
        Modifier.safeGradientRoundedBorder(
            brush = rememberFlowingGradient(
                colors = tokens.accentGradient.map { it.copy(alpha = if (style.liquid) 0.30f else if (tokens.isDark) 0.70f else 0.58f) },
                spanPx = 680f,
                verticalRatio = 0.25f
            ),
            cornerRadius = corner,
            strokeWidth = 1.25.dp
        )
    } else Modifier
    val host = LocalOverlayHost.current
    val burst = remember(host, style.pureLiquid) { if (host != null && style.pureLiquid) CardBurst(host) else null }
    burst?.tint = containerColor.copy(alpha = 0.34f)
    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(glow)
        .then(if (burst != null) Modifier.positioned { burst.at = it } else Modifier)
        .platformClickableCursor(enabled = onClick != null)
    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(if (plain && contentPadding != PaddingValues(0.dp)) PaddingValues(16.dp) else contentPadding), content = content)
    }
    val forming = rememberForming()
    CompositionLocalProvider(LocalGlassForming provides forming, LocalCardBurst provides burst, LocalInHero provides (glowAccent && style.blend)) { if (onClick != null) {
        StyledSurface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            contentColor = scheme.onSurface,
            shadowElevation = shadow,
            border = border,
            nestsGlass = true,
            interactionSource = interactionSource,
            content = body
        )
    } else {
        StyledSurface(
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            contentColor = scheme.onSurface,
            shadowElevation = shadow,
            border = border,
            nestsGlass = true,
            content = body
        )
    } }
}

/** The first time a card is seen its glass forms; after scrolling away and back it is simply there. */
@Composable
private fun rememberForming(): (() -> Float)? {
    if (!isPureGlass() || LocalInGlass.current || LocalInOverlay.current) return null
    var seen by rememberSaveable { mutableStateOf(false) }
    val growth = remember { Animatable(if (seen) 1f else 0f) }
    val shown = LocalShown.current
    LaunchedEffect(Unit) {
        if (!shown()) snapshotFlow { shown() }.first { it }
        seen = true
        growth.animateTo(1f, spring(0.52f, 130f, 0.001f))
    }
    return remember(growth) { { growth.value.coerceAtLeast(0f) } }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveShapeMedallion(
    emoji: String,
    lobes: Int = 9,
    size: Dp = 46.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier
) {
    val shape: Shape = if (LocalUiStyle.current.m3e) {
        (if (lobes <= 7) MaterialShapes.Cookie7Sided else MaterialShapes.Cookie9Sided).toShape()
    } else {
        remember(lobes) { customScallopShape(lobes = lobes) }
    }
    val strings = LocalAppStrings.current
    val isDefault = containerColor == MaterialTheme.colorScheme.primaryContainer
    val style = LocalUiStyle.current
    val glass = isGlassActive()
    val fill = if (glass && !style.m3e && !style.original) {
        Modifier.insetPanel(CircleShape, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
    } else {
        // Shapes the lens cannot follow stay see-through in a glass mix.
        val color = if (isDefault && !style.original) MaterialTheme.colorScheme.secondaryContainer else containerColor
        Modifier.clip(shape).background(if (glass) color.copy(alpha = 0.82f) else color)
    }
    Box(
        modifier = modifier
            .size(size)
            // Material draws highlighted cards in primaryContainer, where a badge of that color would vanish.
            .then(fill),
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
    @Suppress("NAME_SHADOWING") val title = said(title)
    @Suppress("NAME_SHADOWING") val subtitle = subtitle?.let { said(it) }
    RoomyRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        // The badge and seven characters of the title: most Japanese words fit there whole.
        least = MaterialTheme.typography.titleLarge.fontSize * (if (emoji.isNullOrBlank()) 7f else 9.6f),
        side = { if (trailing != null) Row(verticalAlignment = Alignment.CenterVertically, content = trailing) }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!emoji.isNullOrBlank()) {
                ExpressiveShapeMedallion(
                    emoji = emoji,
                    lobes = 9,
                    size = 44.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
                Spacer(Modifier.width(12.dp))
            }
            Column {
                LiquidText(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = titleWeight(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Clip
                )
                if (!subtitle.isNullOrBlank()) {
                    LiquidText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

/**
 * Reusable Material 3 Expressive multi-language picker card shared between Onboarding and Settings.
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
 * Material 3 Expressive readiness & packing progress strip with CircularWavy & LinearWavy indicators.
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
        val large = LocalDensity.current.fontScale > 1.14f || MaterialTheme.typography.titleSmall.fontSize.value > 16f
        RoomyRow(Modifier.fillMaxWidth(), least = if (large) 260.sp else 0.sp, gap = 12.dp, side = {
            ExpressiveGradientButton(
                text = V61Translations.progressStripAiFixBtn(strings.language),
                icon = Icons.Default.AutoAwesome,
                onClick = onAiOptimizeClick,
                modifier = Modifier.testTag("progress_strip_ai_fix_btn")
            )
        }) { Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                ExpressiveCircularWavyProgress(
                    progress = safeScore / 100f,
                    size = 56.dp,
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
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "${V61Translations.progressStripTitle(strings.language)} · $safeScore%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = V61Translations.progressStripPackingFmt(strings.language)
                        .fmt(packingDone, packingTotal, packingPct, alertCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                ExpressiveWaveProgressBar(
                    progress = (safeScore / 100f).coerceIn(0f, 1f),
                    height = 12.dp
                )
            }
        } }
    }
}
