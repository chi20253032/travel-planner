package com.example.core.designsystem

import androidx.compose.ui.graphics.lerp
import com.example.core.uikit.pureLiquid
import com.example.core.uikit.GlassIndication
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.provideDisplayLatinFontFamily
import com.example.core.platform.provideRoundedAppFontFamily
import com.example.core.uikit.StyleStage
import com.example.data.prefs.ExpressiveThemeId
import com.example.data.prefs.UiStyle

@Immutable
data class FlowGradientConfig(
    val enabled: Boolean = true,
    val speedMultiplier: Float = 1.0f
)

val LocalFlowGradientConfig = staticCompositionLocalOf { FlowGradientConfig() }

@Immutable
data class LiquidGlassTokens(
    val themeId: ExpressiveThemeId,
    val isDark: Boolean,
    val isOled: Boolean,
    val auroraColors: List<Color>,
    val glassContainer: Color,
    val glassContainerStrong: Color,
    val glassBorderStart: Color,
    val glassBorderEnd: Color,
    val accentGradient: List<Color>,
    val secondaryGradient: List<Color>,
    val successColor: Color,
    val warningColor: Color,
    val dangerColor: Color
)

val LocalLiquidGlassTokens = staticCompositionLocalOf {
    LiquidGlassTokens(
        themeId = ExpressiveThemeId.SAKURA_INDIGO,
        isDark = false,
        isOled = false,
        auroraColors = listOf(Color(0xFFE0E7FF), Color(0xFFFCE7F3), Color(0xFFE0F2FE), Color(0xFFF3E8FF)),
        glassContainer = Color(0xFFF5F7FF),
        glassContainerStrong = Color(0xFFEDF0FF),
        glassBorderStart = Color(0xFFC7D2FE),
        glassBorderEnd = Color(0xFFE2E8F0),
        accentGradient = listOf(Color(0xFF4338CA), Color(0xFF7E22CE), Color(0xFFDB2777)),
        secondaryGradient = listOf(Color(0xFF0284C7), Color(0xFF4F46E5)),
        successColor = Color(0xFF059669),
        warningColor = Color(0xFFD97706),
        dangerColor = Color(0xFFDC2626)
    )
}

val RoundedAppFontFamily: FontFamily by lazy { provideRoundedAppFontFamily() }

val DisplayLatinFontFamily: FontFamily by lazy { provideDisplayLatinFontFamily() }

val ExpressiveAppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/**
 * Material 3 Expressive typography scale with clear editorial contrast between
 * display/headline headers and crisp body/label hierarchy.
 */
fun buildExpressiveTypography(fontScale: Float): Typography {
    val s = fontScale.coerceIn(0.85f, 1.35f)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = DisplayLatinFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (44f * s).sp,
            lineHeight = (50f * s).sp,
            letterSpacing = (-1.0).sp
        ),
        displayMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (38f * s).sp,
            lineHeight = (44f * s).sp,
            letterSpacing = (-0.8).sp
        ),
        displaySmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (34f * s).sp,
            lineHeight = (40f * s).sp,
            letterSpacing = (-0.6).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (28f * s).sp,
            lineHeight = (34f * s).sp,
            letterSpacing = (-0.4).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (23f * s).sp,
            lineHeight = (30f * s).sp,
            letterSpacing = (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20f * s).sp,
            lineHeight = (27f * s).sp,
            letterSpacing = (-0.1).sp
        ),
        titleMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (16.5f * s).sp,
            lineHeight = (23f * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14.5f * s).sp,
            lineHeight = (20f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (22f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * s).sp,
            lineHeight = (19.5f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * s).sp,
            lineHeight = (17f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (14f * s).sp,
            lineHeight = (18f * s).sp
        ),
        labelMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp
        ),
        labelSmall = TextStyle(
            fontFamily = DisplayLatinFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp
        )
    )
}

private fun resolvePalette(
    themeId: ExpressiveThemeId,
    isDark: Boolean,
    oledBlack: Boolean
): Pair<ColorScheme, LiquidGlassTokens> {
    val bgDark = if (oledBlack) Color(0xFF000000) else Color(0xFF0B101D)
    val surfaceDark = if (oledBlack) Color(0xFF05070E) else Color(0xFF101728)

    return when (themeId) {
        ExpressiveThemeId.SAKURA_INDIGO -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFA5B4FC),
                    onPrimary = Color(0xFF1E1B4B),
                    primaryContainer = Color(0xFF312E81),
                    onPrimaryContainer = Color(0xFFE0E7FF),
                    secondary = Color(0xFFF9A8D4),
                    onSecondary = Color(0xFF500724),
                    secondaryContainer = Color(0xFF701A43),
                    onSecondaryContainer = Color(0xFFFCE7F3),
                    tertiary = Color(0xFF67E8F9),
                    onTertiary = Color(0xFF083344),
                    tertiaryContainer = Color(0xFF155E75),
                    onTertiaryContainer = Color(0xFFCFFAFE),
                    background = bgDark,
                    surface = surfaceDark,
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF0A0F1C),
                    surfaceContainerLow = if (oledBlack) Color(0xFF0D111E) else Color(0xFF151E34),
                    surfaceContainer = if (oledBlack) Color(0xFF121829) else Color(0xFF1B2641),
                    surfaceContainerHigh = if (oledBlack) Color(0xFF182036) else Color(0xFF233052),
                    surfaceContainerHighest = if (oledBlack) Color(0xFF1F2A46) else Color(0xFF2C3B63),
                    surfaceVariant = Color(0xFF1E293B),
                    onBackground = Color(0xFFF8FAFC),
                    onSurface = Color(0xFFF8FAFC),
                    onSurfaceVariant = Color(0xFFCBD5E1),
                    outline = Color(0xFF64748B),
                    outlineVariant = Color(0xFF334155)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF4338CA),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0E7FF),
                    onPrimaryContainer = Color(0xFF1E1B4B),
                    secondary = Color(0xFFDB2777),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFCE7F3),
                    onSecondaryContainer = Color(0xFF500724),
                    tertiary = Color(0xFF0284C7),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFE0F2FE),
                    onTertiaryContainer = Color(0xFF0C4A6E),
                    background = Color(0xFFF4F6FF),
                    surface = Color(0xFFFBFCFF),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFF2F5FF),
                    surfaceContainer = Color(0xFFE9EEFF),
                    surfaceContainerHigh = Color(0xFFDFE6FF),
                    surfaceContainerHighest = Color(0xFFD4DDFF),
                    surfaceVariant = Color(0xFFE6ECFF),
                    onBackground = Color(0xFF0F172A),
                    onSurface = Color(0xFF0F172A),
                    onSurfaceVariant = Color(0xFF475569),
                    outline = Color(0xFF74819B),
                    outlineVariant = Color(0xFFCBD5E1)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }

        ExpressiveThemeId.TAISHO_ROMAN -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFFBBF24),
                    onPrimary = Color(0xFF451A03),
                    primaryContainer = Color(0xFF78350F),
                    onPrimaryContainer = Color(0xFFFEF3C7),
                    secondary = Color(0xFFFB7185),
                    onSecondary = Color(0xFF4C0519),
                    secondaryContainer = Color(0xFF881337),
                    onSecondaryContainer = Color(0xFFFFE4E6),
                    tertiary = Color(0xFF2DD4BF),
                    onTertiary = Color(0xFF042F2E),
                    tertiaryContainer = Color(0xFF115E59),
                    onTertiaryContainer = Color(0xFFCCFBF1),
                    background = if (oledBlack) Color(0xFF000000) else Color(0xFF16100E),
                    surface = if (oledBlack) Color(0xFF0A0706) else Color(0xFF1E1612),
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF120C0A),
                    surfaceContainerLow = Color(0xFF261C17),
                    surfaceContainer = Color(0xFF2F221C),
                    surfaceContainerHigh = Color(0xFF3A2A22),
                    surfaceContainerHighest = Color(0xFF46342A),
                    surfaceVariant = Color(0xFF362820),
                    onBackground = Color(0xFFFEFCE8),
                    onSurface = Color(0xFFFEFCE8),
                    onSurfaceVariant = Color(0xFFE7D3C5),
                    outline = Color(0xFF9C8170),
                    outlineVariant = Color(0xFF533F34)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFB45309),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFEF3C7),
                    onPrimaryContainer = Color(0xFF451A03),
                    secondary = Color(0xFFBE123C),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFFE4E6),
                    onSecondaryContainer = Color(0xFF4C0519),
                    tertiary = Color(0xFF0D9488),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFCCFBF1),
                    onTertiaryContainer = Color(0xFF134E4A),
                    background = Color(0xFFFFF8F1),
                    surface = Color(0xFFFFFCF7),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFFFF4E8),
                    surfaceContainer = Color(0xFFFEEDDB),
                    surfaceContainerHigh = Color(0xFFFDE4CA),
                    surfaceContainerHighest = Color(0xFFFBD9B8),
                    surfaceVariant = Color(0xFFF7E5D3),
                    onBackground = Color(0xFF29180D),
                    onSurface = Color(0xFF29180D),
                    onSurfaceVariant = Color(0xFF6B4F3A),
                    outline = Color(0xFF9E7B64),
                    outlineVariant = Color(0xFFE4C8B4)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }

        ExpressiveThemeId.CYBER_NEON -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF22D3EE),
                    onPrimary = Color(0xFF083344),
                    primaryContainer = Color(0xFF164E63),
                    onPrimaryContainer = Color(0xFFCFFAFE),
                    secondary = Color(0xFFC084FC),
                    onSecondary = Color(0xFF3B0764),
                    secondaryContainer = Color(0xFF581C87),
                    onSecondaryContainer = Color(0xFFF3E8FF),
                    tertiary = Color(0xFF34D399),
                    onTertiary = Color(0xFF022C22),
                    tertiaryContainer = Color(0xFF065F46),
                    onTertiaryContainer = Color(0xFFD1FAE5),
                    background = if (oledBlack) Color(0xFF000000) else Color(0xFF07111A),
                    surface = if (oledBlack) Color(0xFF040910) else Color(0xFF0C1826),
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF060E17),
                    surfaceContainerLow = Color(0xFF112031),
                    surfaceContainer = Color(0xFF16283D),
                    surfaceContainerHigh = Color(0xFF1C324B),
                    surfaceContainerHighest = Color(0xFF233C5A),
                    surfaceVariant = Color(0xFF162B3E),
                    onBackground = Color(0xFFF0FDFA),
                    onSurface = Color(0xFFF0FDFA),
                    onSurfaceVariant = Color(0xFFBAE6FD),
                    outline = Color(0xFF527999),
                    outlineVariant = Color(0xFF24435C)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0284C7),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0F2FE),
                    onPrimaryContainer = Color(0xFF0C4A6E),
                    secondary = Color(0xFF7C3AED),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFEDE9FE),
                    onSecondaryContainer = Color(0xFF3B0764),
                    tertiary = Color(0xFF059669),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFD1FAE5),
                    onTertiaryContainer = Color(0xFF064E3B),
                    background = Color(0xFFF0F9FF),
                    surface = Color(0xFFF8FCFF),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFEEF7FF),
                    surfaceContainer = Color(0xFFE3F2FF),
                    surfaceContainerHigh = Color(0xFFD5EBFF),
                    surfaceContainerHighest = Color(0xFFC5E3FF),
                    surfaceVariant = Color(0xFFDCEFFF),
                    onBackground = Color(0xFF082F49),
                    onSurface = Color(0xFF082F49),
                    onSurfaceVariant = Color(0xFF345975),
                    outline = Color(0xFF6B92B0),
                    outlineVariant = Color(0xFFBDD8EE)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
            )
            scheme to tokens
        }

        ExpressiveThemeId.FOREST_PICNIC -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF6EE7B7),
                    onPrimary = Color(0xFF022C22),
                    primaryContainer = Color(0xFF065F46),
                    onPrimaryContainer = Color(0xFFD1FAE5),
                    secondary = Color(0xFFFCD34D),
                    onSecondary = Color(0xFF422006),
                    secondaryContainer = Color(0xFF713F12),
                    onSecondaryContainer = Color(0xFFFEF3C7),
                    tertiary = Color(0xFF38BDF8),
                    onTertiary = Color(0xFF082F49),
                    tertiaryContainer = Color(0xFF075985),
                    onTertiaryContainer = Color(0xFFE0F2FE),
                    background = if (oledBlack) Color(0xFF000000) else Color(0xFF091410),
                    surface = if (oledBlack) Color(0xFF040A08) else Color(0xFF0F1D17),
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF08110D),
                    surfaceContainerLow = Color(0xFF13261E),
                    surfaceContainer = Color(0xFF193026),
                    surfaceContainerHigh = Color(0xFF203B2F),
                    surfaceContainerHighest = Color(0xFF284738),
                    surfaceVariant = Color(0xFF183126),
                    onBackground = Color(0xFFECFDF5),
                    onSurface = Color(0xFFECFDF5),
                    onSurfaceVariant = Color(0xFFA7F3D0),
                    outline = Color(0xFF4E8068),
                    outlineVariant = Color(0xFF244939)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF059669),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFD1FAE5),
                    onPrimaryContainer = Color(0xFF064E3B),
                    secondary = Color(0xFFD97706),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF3C7),
                    onSecondaryContainer = Color(0xFF78350F),
                    tertiary = Color(0xFF0284C7),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFE0F2FE),
                    onTertiaryContainer = Color(0xFF0C4A6E),
                    background = Color(0xFFF1FDF7),
                    surface = Color(0xFFF8FFFB),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFECFBF2),
                    surfaceContainer = Color(0xFFE2F7EB),
                    surfaceContainerHigh = Color(0xFFD6F2E2),
                    surfaceContainerHighest = Color(0xFFC8ECD8),
                    surfaceVariant = Color(0xFFDCF3E6),
                    onBackground = Color(0xFF064E3B),
                    onSurface = Color(0xFF064E3B),
                    onSurfaceVariant = Color(0xFF2E6B58),
                    outline = Color(0xFF5D927D),
                    outlineVariant = Color(0xFFB7DEC9)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }

        ExpressiveThemeId.COSMIC_SPACE -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF818CF8),
                    onPrimary = Color(0xFF1E1B4B),
                    primaryContainer = Color(0xFF312E81),
                    onPrimaryContainer = Color(0xFFE0E7FF),
                    secondary = Color(0xFF38BDF8),
                    onSecondary = Color(0xFF082F49),
                    secondaryContainer = Color(0xFF0C4A6E),
                    onSecondaryContainer = Color(0xFFE0F2FE),
                    tertiary = Color(0xFFD8B4FE),
                    onTertiary = Color(0xFF3B0764),
                    tertiaryContainer = Color(0xFF581C87),
                    onTertiaryContainer = Color(0xFFF3E8FF),
                    background = bgDark,
                    surface = surfaceDark,
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF080D1B),
                    surfaceContainerLow = Color(0xFF121A30),
                    surfaceContainer = Color(0xFF17223D),
                    surfaceContainerHigh = Color(0xFF1E2B4C),
                    surfaceContainerHighest = Color(0xFF26365D),
                    surfaceVariant = Color(0xFF1B2745),
                    onBackground = Color(0xFFF1F5F9),
                    onSurface = Color(0xFFF1F5F9),
                    onSurfaceVariant = Color(0xFFC7D2FE),
                    outline = Color(0xFF64748B),
                    outlineVariant = Color(0xFF314166)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF3730A3),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0E7FF),
                    onPrimaryContainer = Color(0xFF1E1B4B),
                    secondary = Color(0xFF0284C7),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFE0F2FE),
                    onSecondaryContainer = Color(0xFF0C4A6E),
                    tertiary = Color(0xFF7E22CE),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFF3E8FF),
                    onTertiaryContainer = Color(0xFF3B0764),
                    background = Color(0xFFEEF2FF),
                    surface = Color(0xFFF8FAFF),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFEDF1FF),
                    surfaceContainer = Color(0xFFE3E9FF),
                    surfaceContainerHigh = Color(0xFFD8E0FF),
                    surfaceContainerHighest = Color(0xFFCCD6FF),
                    surfaceVariant = Color(0xFFE2E8FC),
                    onBackground = Color(0xFF0F172A),
                    onSurface = Color(0xFF0F172A),
                    onSurfaceVariant = Color(0xFF3E4C6E),
                    outline = Color(0xFF707FA3),
                    outlineVariant = Color(0xFFC4CEE8)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }

        ExpressiveThemeId.SUNSET_RESORT -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFFB923C),
                    onPrimary = Color(0xFF431407),
                    primaryContainer = Color(0xFF9A3412),
                    onPrimaryContainer = Color(0xFFFFEDD5),
                    secondary = Color(0xFFF472B6),
                    onSecondary = Color(0xFF500724),
                    secondaryContainer = Color(0xFF831843),
                    onSecondaryContainer = Color(0xFFFCE7F3),
                    tertiary = Color(0xFF2DD4BF),
                    onTertiary = Color(0xFF042F2E),
                    tertiaryContainer = Color(0xFF115E59),
                    onTertiaryContainer = Color(0xFFCCFBF1),
                    background = if (oledBlack) Color(0xFF000000) else Color(0xFF170D0E),
                    surface = if (oledBlack) Color(0xFF0A0506) else Color(0xFF201314),
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF130A0B),
                    surfaceContainerLow = Color(0xFF281718),
                    surfaceContainer = Color(0xFF321D1E),
                    surfaceContainerHigh = Color(0xFF3E2426),
                    surfaceContainerHighest = Color(0xFF4B2C2E),
                    surfaceVariant = Color(0xFF382022),
                    onBackground = Color(0xFFFFF7ED),
                    onSurface = Color(0xFFFFF7ED),
                    onSurfaceVariant = Color(0xFFFED7AA),
                    outline = Color(0xFFA0705E),
                    outlineVariant = Color(0xFF573632)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFEA580C),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFFEDD5),
                    onPrimaryContainer = Color(0xFF7C2D12),
                    secondary = Color(0xFFDB2777),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFCE7F3),
                    onSecondaryContainer = Color(0xFF500724),
                    tertiary = Color(0xFF0D9488),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFCCFBF1),
                    onTertiaryContainer = Color(0xFF134E4A),
                    background = Color(0xFFFFF7F2),
                    surface = Color(0xFFFFFBF8),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFFFF3EB),
                    surfaceContainer = Color(0xFFFFEADF),
                    surfaceContainerHigh = Color(0xFFFEE0D0),
                    surfaceContainerHighest = Color(0xFFFCD5C0),
                    surfaceVariant = Color(0xFFFBE4D8),
                    onBackground = Color(0xFF2E1208),
                    onSurface = Color(0xFF2E1208),
                    onSurfaceVariant = Color(0xFF7C4A33),
                    outline = Color(0xFFA87862),
                    outlineVariant = Color(0xFFEAC8B8)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.tertiary, scheme.primary),
                successColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }

        ExpressiveThemeId.KYOTO_MATCHA -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF86EFAC),
                    onPrimary = Color(0xFF052E16),
                    primaryContainer = Color(0xFF166534),
                    onPrimaryContainer = Color(0xFFDCFCE7),
                    secondary = Color(0xFFFDE047),
                    onSecondary = Color(0xFF422006),
                    secondaryContainer = Color(0xFF713F12),
                    onSecondaryContainer = Color(0xFFFEF9C3),
                    tertiary = Color(0xFFFCA5A5),
                    onTertiary = Color(0xFF450A0A),
                    tertiaryContainer = Color(0xFF7F1D1D),
                    onTertiaryContainer = Color(0xFFFEE2E2),
                    background = if (oledBlack) Color(0xFF000000) else Color(0xFF0B130E),
                    surface = if (oledBlack) Color(0xFF050907) else Color(0xFF111D15),
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF0A110C),
                    surfaceContainerLow = Color(0xFF16251B),
                    surfaceContainer = Color(0xFF1C2F22),
                    surfaceContainerHigh = Color(0xFF233A2A),
                    surfaceContainerHighest = Color(0xFF2B4633),
                    surfaceVariant = Color(0xFF1B2D21),
                    onBackground = Color(0xFFF7FEE7),
                    onSurface = Color(0xFFF7FEE7),
                    onSurfaceVariant = Color(0xFFBBF7D0),
                    outline = Color(0xFF5D8067),
                    outlineVariant = Color(0xFF2D4935)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF2F6F4E),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFDCFCE7),
                    onPrimaryContainer = Color(0xFF143825),
                    secondary = Color(0xFFA16207),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF9C3),
                    onSecondaryContainer = Color(0xFF422006),
                    tertiary = Color(0xFFB91C1C),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFEE2E2),
                    onTertiaryContainer = Color(0xFF450A0A),
                    background = Color(0xFFF6F8F1),
                    surface = Color(0xFFFCFDF9),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFF0F4EA),
                    surfaceContainer = Color(0xFFE7EDE0),
                    surfaceContainerHigh = Color(0xFFDDE5D4),
                    surfaceContainerHighest = Color(0xFFD2DCC8),
                    surfaceVariant = Color(0xFFE4EBE0),
                    onBackground = Color(0xFF1A281E),
                    onSurface = Color(0xFF1A281E),
                    onSurfaceVariant = Color(0xFF4B6052),
                    outline = Color(0xFF718776),
                    outlineVariant = Color(0xFFC5D2C2)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainer),
                glassContainer = scheme.surfaceContainerLow,
                glassContainerStrong = scheme.surfaceContainerHigh,
                glassBorderStart = scheme.outlineVariant,
                glassBorderEnd = scheme.primary.copy(alpha = 0.35f),
                accentGradient = listOf(scheme.primary, scheme.secondary, scheme.tertiary),
                secondaryGradient = listOf(scheme.secondary, scheme.primary),
                successColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A),
                warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                dangerColor = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
            )
            scheme to tokens
        }
    }
}

object PureGlassMotion {
    private val SmoothEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> defaultEffects(): FiniteAnimationSpec<T> = tween(
        durationMillis = 240,
        easing = SmoothEase
    )

    fun <T> fastEffects(): FiniteAnimationSpec<T> = tween(
        durationMillis = 150,
        easing = SmoothEase
    )
}

/** [color] as words on clear glass, which is never darker by day, or brighter by night, than this gray. */
private fun clearInk(color: Color, dark: Boolean): Color = readableOn(color, if (dark) Color(0xFF585858) else Color(0xFFA3A3A3))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FamilyTravelExpressiveTheme(
    themeId: ExpressiveThemeId,
    isDark: Boolean,
    oledBlack: Boolean,
    fontScale: Float,
    flowingGradientsEnabled: Boolean = true,
    gradientFlowSpeed: Float = 1.0f,
    useDynamicColor: Boolean = false,
    dynamicSchemeOverride: ColorScheme? = null,
    uiStyle: UiStyle = UiStyle.DEFAULT,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val (baseScheme, baseTokens) = resolvePalette(themeId, isDark, oledBlack)
    val wallpaper = dynamicSchemeOverride?.takeIf { useDynamicColor }
        ?.let { if (isDark && oledBlack) it.copy(background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black) else it }
    // Quiet text gets a little more ink in front of clear glass, so that the glass itself needs less.
    val finalScheme = (wallpaper ?: baseScheme).let {
        if (!uiStyle.pureLiquid) it else it.copy(
            onSurfaceVariant = lerp(it.onSurfaceVariant, it.onSurface, 0.6f),
            primary = clearInk(it.primary, isDark), secondary = clearInk(it.secondary, isDark),
            tertiary = clearInk(it.tertiary, isDark), error = clearInk(it.error, isDark)
        )
    }
    // Gradients and the flowing background follow the wallpaper colors too.
    val themeTokens = if (wallpaper == null) baseTokens else baseTokens.copy(
        auroraColors = listOf(wallpaper.primaryContainer, wallpaper.secondaryContainer, wallpaper.tertiaryContainer, wallpaper.surfaceContainer),
        glassContainer = wallpaper.surfaceContainerLow,
        glassContainerStrong = wallpaper.surfaceContainerHigh,
        glassBorderStart = wallpaper.outlineVariant,
        glassBorderEnd = wallpaper.primary.copy(alpha = 0.35f),
        accentGradient = listOf(wallpaper.primary, wallpaper.secondary, wallpaper.tertiary),
        secondaryGradient = listOf(wallpaper.tertiary, wallpaper.primary)
    )
    val tokens = if (!uiStyle.pureLiquid) themeTokens else themeTokens.copy(
        successColor = clearInk(themeTokens.successColor, isDark),
        warningColor = clearInk(themeTokens.warningColor, isDark),
        dangerColor = clearInk(themeTokens.dangerColor, isDark)
    )
    val appStrings = AppLocalization.stringsFor(appLanguage)
    val pureLiquid = uiStyle.pureLiquid

    CompositionLocalProvider(
        LocalUiStyle provides uiStyle,
        LocalLiquidGlassTokens provides tokens,
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides appStrings,
        LocalFlowGradientConfig provides FlowGradientConfig(
            enabled = flowingGradientsEnabled && uiStyle.original,
            speedMultiplier = gradientFlowSpeed.coerceIn(0.4f, 2.5f)
        )
    ) {
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            motionScheme = if (uiStyle.m3e) MotionScheme.expressive() else if (pureLiquid) LiquidMotionScheme else OriginalMotionScheme,
            shapes = if (uiStyle.m3e) Shapes() else ExpressiveAppShapes,
            typography = if (uiStyle.m3e) buildM3Typography(fontScale, RoundedAppFontFamily) else buildExpressiveTypography(fontScale)
        ) {
            // Liquid Glass alone knows no ripples: what is pressed lights up and gives way.
            if (pureLiquid) CompositionLocalProvider(LocalIndication provides GlassIndication, LocalRippleConfiguration provides null) { StyleStage(content) }
            else StyleStage(content)
        }
    }
}
