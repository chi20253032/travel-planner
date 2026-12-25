package com.example.core.designsystem

import androidx.compose.animation.core.spring
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.prefs.UiStyle
import kotlin.math.abs

val LocalUiStyle = staticCompositionLocalOf { UiStyle.DEFAULT }

/** Material 3 corner scale: none, XS, S, M, L, L-increased, XL, XL-increased, XXL. */
private val M3CornerScale = listOf(0f, 4f, 8f, 12f, 16f, 20f, 28f, 32f, 48f)

/** The Material 3 corner token closest to [corner]; ties go to the rounder one. */
fun m3Corner(corner: Dp): Dp =
    if (corner.value >= 60f) corner
    else M3CornerScale.reversed().minBy { abs(it - corner.value) }.dp

/** Rounded shape that follows the Material corner scale whenever the M3E style is on. */
@Composable
@ReadOnlyComposable
fun styleShape(corner: Dp): RoundedCornerShape =
    RoundedCornerShape(
        when {
            // What lies inside a 12dp Material card has to be less round than the card itself.
            LocalUiStyle.current.plainM3e && corner.value < 60f -> m3Corner(corner).coerceAtMost(8.dp)
            LocalUiStyle.current.m3e -> m3Corner(corner)
            else -> corner
        }
    )

/** Space between cards in a list: Material allows 8dp at most. */
@Composable
@ReadOnlyComposable
fun cardGap(own: Dp): Dp = if (LocalUiStyle.current.plainM3e) 8.dp else own

/** Strong weight for a title; Material's emphasized headline and large title are medium, not bold. */
@Composable
@ReadOnlyComposable
fun titleWeight(): FontWeight = if (LocalUiStyle.current.plainM3e) FontWeight.Medium else FontWeight.Bold

/** The official Material 3 type scale, including the emphasized styles, in the app's own font. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun buildM3Typography(fontScale: Float, family: FontFamily): Typography {
    val s = fontScale.coerceIn(0.85f, 1.35f)
    fun TextStyle.app() = copy(fontFamily = family, fontSize = fontSize * s, lineHeight = lineHeight * s)
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.app(),
        displayMedium = t.displayMedium.app(),
        displaySmall = t.displaySmall.app(),
        headlineLarge = t.headlineLarge.app(),
        headlineMedium = t.headlineMedium.app(),
        headlineSmall = t.headlineSmall.app(),
        titleLarge = t.titleLarge.app(),
        titleMedium = t.titleMedium.app(),
        titleSmall = t.titleSmall.app(),
        bodyLarge = t.bodyLarge.app(),
        bodyMedium = t.bodyMedium.app(),
        bodySmall = t.bodySmall.app(),
        labelLarge = t.labelLarge.app(),
        labelMedium = t.labelMedium.app(),
        labelSmall = t.labelSmall.app(),
        displayLargeEmphasized = t.displayLargeEmphasized.app(),
        displayMediumEmphasized = t.displayMediumEmphasized.app(),
        displaySmallEmphasized = t.displaySmallEmphasized.app(),
        headlineLargeEmphasized = t.headlineLargeEmphasized.app(),
        headlineMediumEmphasized = t.headlineMediumEmphasized.app(),
        headlineSmallEmphasized = t.headlineSmallEmphasized.app(),
        titleLargeEmphasized = t.titleLargeEmphasized.app(),
        titleMediumEmphasized = t.titleMediumEmphasized.app(),
        titleSmallEmphasized = t.titleSmallEmphasized.app(),
        bodyLargeEmphasized = t.bodyLargeEmphasized.app(),
        bodyMediumEmphasized = t.bodyMediumEmphasized.app(),
        bodySmallEmphasized = t.bodySmallEmphasized.app(),
        labelLargeEmphasized = t.labelLargeEmphasized.app(),
        labelMediumEmphasized = t.labelMediumEmphasized.app(),
        labelSmallEmphasized = t.labelSmallEmphasized.app()
    )
}

/** Motion used when the M3E style is off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object OriginalMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = PureGlassMotion.defaultSpatial()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = PureGlassMotion.fastSpatial()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = PureGlassMotion.defaultSpatial()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = PureGlassMotion.defaultEffects()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = PureGlassMotion.fastEffects()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = PureGlassMotion.defaultEffects()
}

/** WCAG AA for normal text. */
const val MIN_TEXT_CONTRAST = 4.5f

private val DarkInk = Color(0xFF0F172A)

fun contrastRatio(a: Color, b: Color): Float {
    val hi = maxOf(a.luminance(), b.luminance())
    val lo = minOf(a.luminance(), b.luminance())
    return (hi + 0.05f) / (lo + 0.05f)
}

/** White or dark text, whichever is readable on a solid [background]. */
fun inkOn(background: Color): Color {
    val solid = background.copy(alpha = 1f)
    if (contrastRatio(Color.White, solid) >= MIN_TEXT_CONTRAST) return Color.White
    if (contrastRatio(DarkInk, solid) >= MIN_TEXT_CONTRAST) return DarkInk
    return Color.Black
}

/** [color] moved just far enough away from [background] to be readable on it. */
fun readableOn(color: Color, background: Color): Color {
    val solid = background.copy(alpha = 1f)
    val target = if (contrastRatio(Color.White, solid) > contrastRatio(Color.Black, solid)) Color.White else Color.Black
    var out = color.copy(alpha = 1f)
    var step = 0
    while (contrastRatio(out, solid) < MIN_TEXT_CONTRAST && step < 20) {
        step++
        out = lerp(color.copy(alpha = 1f), target, step / 20f)
    }
    return out
}

/** Text color plus the gradient, nudged so the text is readable over every part of it. */
fun readableGradient(palette: List<Color>): Pair<List<Color>, Color> {
    val ink = listOf(Color.White, DarkInk).maxBy { c -> palette.minOf { contrastRatio(c, it) } }
    return palette.map { readableOn(it, ink) } to ink
}

/** Liquid Glass on its own: quick off the mark, a little too far, and then settling like a drop. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object LiquidMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.62f, stiffness = 300f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.58f, stiffness = 560f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.68f, stiffness = 180f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 420f)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 900f)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 220f)
}
