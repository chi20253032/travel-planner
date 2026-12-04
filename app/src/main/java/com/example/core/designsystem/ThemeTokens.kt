package com.example.core.designsystem

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.prefs.ExpressiveThemeId
import java.util.Locale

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
        auroraColors = listOf(Color(0xFFE0E7FF), Color(0xFFFCE7F3), Color(0xFFD1FAE5), Color(0xFFDBEAFE)),
        glassContainer = Color.White.copy(alpha = 0.72f),
        glassContainerStrong = Color.White.copy(alpha = 0.88f),
        glassBorderStart = Color.White.copy(alpha = 0.92f),
        glassBorderEnd = Color(0xFFA5B4FC).copy(alpha = 0.45f),
        accentGradient = listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFFEC4899)),
        secondaryGradient = listOf(Color(0xFF06B6D4), Color(0xFF6366F1)),
        successColor = Color(0xFF10B981),
        warningColor = Color(0xFFF59E0B),
        dangerColor = Color(0xFFEF4444)
    )
}

val RoundedAppFontFamily = FontFamily(
    Font(R.font.m_plus_rounded_1c, FontWeight.Normal),
    Font(R.font.m_plus_rounded_1c, FontWeight.Medium),
    Font(R.font.m_plus_rounded_1c, FontWeight.Bold)
)

val DisplayLatinFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val ExpressiveAppShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(22.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(34.dp),
    extraLarge = RoundedCornerShape(40.dp)
)

fun buildExpressiveTypography(fontScale: Float): Typography {
    val s = fontScale.coerceIn(0.85f, 1.35f)
    return Typography(
        displaySmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (32f * s).sp,
            lineHeight = (40f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * s).sp,
            lineHeight = (32f * s).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20f * s).sp,
            lineHeight = (28f * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (18f * s).sp,
            lineHeight = (26f * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = RoundedAppFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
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
            lineHeight = (19f * s).sp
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
    val bgDark = if (oledBlack) Color(0xFF000000) else Color(0xFF0B1020)
    val surfaceDark = if (oledBlack) Color(0xFF080A12) else Color(0xFF131B31)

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
                    secondaryContainer = Color(0xFF831843),
                    onSecondaryContainer = Color(0xFFFCE7F3),
                    tertiary = Color(0xFF67E8F9),
                    background = bgDark,
                    surface = surfaceDark,
                    surfaceContainerLowest = if (oledBlack) Color(0xFF000000) else Color(0xFF090E1B),
                    surfaceContainerLow = Color(0xFF141C33),
                    surfaceContainer = Color(0xFF192340),
                    surfaceContainerHigh = Color(0xFF212E52),
                    surfaceContainerHighest = Color(0xFF2B3A66),
                    surfaceVariant = Color(0xFF1E293B),
                    onBackground = Color(0xFFF8FAFC),
                    onSurface = Color(0xFFF8FAFC),
                    onSurfaceVariant = Color(0xFFCBD5E1)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF4F46E5),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0E7FF),
                    onPrimaryContainer = Color(0xFF1E1B4B),
                    secondary = Color(0xFFEC4899),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFCE7F3),
                    onSecondaryContainer = Color(0xFF500724),
                    tertiary = Color(0xFF0EA5E9),
                    tertiaryContainer = Color(0xFFE0F2FE),
                    onTertiaryContainer = Color(0xFF0C4A6E),
                    background = Color(0xFFF4F6FF),
                    surface = Color(0xFFFBFCFF),
                    surfaceContainerLowest = Color.White,
                    surfaceContainerLow = Color(0xFFF5F7FF),
                    surfaceContainer = Color(0xFFEDF0FF),
                    surfaceContainerHigh = Color(0xFFE3E8FF),
                    surfaceContainerHighest = Color(0xFFD9DFFF),
                    surfaceVariant = Color(0xFFE8EDFF),
                    onBackground = Color(0xFF0F172A),
                    onSurface = Color(0xFF0F172A),
                    onSurfaceVariant = Color(0xFF475569)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF1E1B4B), Color(0xFF4C1D95), Color(0xFF831843), Color(0xFF0F172A))
                } else {
                    listOf(Color(0xFFDCE4FF), Color(0xFFFCE0F3), Color(0xFFCFFAFE), Color(0xFFEDE9FE))
                },
                glassContainer = if (isDark) Color(0xFF172038).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.74f),
                glassContainerStrong = if (isDark) Color(0xFF1E2946).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f),
                glassBorderStart = if (isDark) Color(0xFFA5B4FC).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.95f),
                glassBorderEnd = if (isDark) Color(0xFFF472B6).copy(alpha = 0.30f) else Color(0xFFA5B4FC).copy(alpha = 0.48f),
                accentGradient = listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFFEC4899)),
                secondaryGradient = listOf(Color(0xFF06B6D4), Color(0xFF4F46E5), Color(0xFF8B5CF6)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFEF4444)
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
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFFEFCE8),
                    onSurface = Color(0xFFFEFCE8)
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
                    tertiary = Color(0xFF0D9488),
                    background = Color(0xFFFFF8F0),
                    surface = Color(0xFFFFFBF5),
                    onBackground = Color(0xFF29180D),
                    onSurface = Color(0xFF29180D),
                    onSurfaceVariant = Color(0xFF6B4F3A)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF451A03), Color(0xFF7F1D1D), Color(0xFF134E4A), Color(0xFF1C1917))
                } else {
                    listOf(Color(0xFFFDE68A), Color(0xFFFECDD3), Color(0xFFCCFBF1), Color(0xFFFEF3C7))
                },
                glassContainer = if (isDark) Color(0xFF271B18).copy(alpha = 0.74f) else Color.White.copy(alpha = 0.75f),
                glassContainerStrong = if (isDark) Color(0xFF34231E).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f),
                glassBorderStart = if (isDark) Color(0xFFFBBF24).copy(alpha = 0.48f) else Color.White.copy(alpha = 0.96f),
                glassBorderEnd = if (isDark) Color(0xFFFB7185).copy(alpha = 0.34f) else Color(0xFFF59E0B).copy(alpha = 0.45f),
                accentGradient = listOf(Color(0xFFD97706), Color(0xFFE11D48), Color(0xFFF59E0B)),
                secondaryGradient = listOf(Color(0xFF0D9488), Color(0xFFD97706)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFEF4444)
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
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFF0FDFA),
                    onSurface = Color(0xFFF0FDFA)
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
                    background = Color(0xFFF0F9FF),
                    surface = Color(0xFFF8FCFF),
                    onBackground = Color(0xFF082F49),
                    onSurface = Color(0xFF082F49)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF083344), Color(0xFF3B0764), Color(0xFF064E3B), Color(0xFF090D16))
                } else {
                    listOf(Color(0xFFA5F3FC), Color(0xFFDDD6FE), Color(0xFFBAE6FD), Color(0xFFA7F3D0))
                },
                glassContainer = if (isDark) Color(0xFF0F2032).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.72f),
                glassContainerStrong = if (isDark) Color(0xFF152C44).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.90f),
                glassBorderStart = if (isDark) Color(0xFF22D3EE).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.95f),
                glassBorderEnd = if (isDark) Color(0xFFC084FC).copy(alpha = 0.42f) else Color(0xFF06B6D4).copy(alpha = 0.45f),
                accentGradient = listOf(Color(0xFF06B6D4), Color(0xFF7C3AED), Color(0xFF2563EB)),
                secondaryGradient = listOf(Color(0xFF10B981), Color(0xFF0284C7)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFFB7185)
            )
            scheme to tokens
        }

        ExpressiveThemeId.FOREST_PICNIC -> {
            val scheme = if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF6EE7B7),
                    onPrimary = Color(0xFF064E3B),
                    primaryContainer = Color(0xFF065F46),
                    onPrimaryContainer = Color(0xFFD1FAE5),
                    secondary = Color(0xFFFCD34D),
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFECFDF5),
                    onSurface = Color(0xFFECFDF5)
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
                    background = Color(0xFFF1FDF7),
                    surface = Color(0xFFF8FFFB),
                    onBackground = Color(0xFF064E3B),
                    onSurface = Color(0xFF064E3B)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF064E3B), Color(0xFF14532D), Color(0xFF713F12), Color(0xFF0A1612))
                } else {
                    listOf(Color(0xFFA7F3D0), Color(0xFFFEF08A), Color(0xFFBAE6FD), Color(0xFFDCFCE7))
                },
                glassContainer = if (isDark) Color(0xFF11261E).copy(alpha = 0.74f) else Color.White.copy(alpha = 0.74f),
                glassContainerStrong = if (isDark) Color(0xFF173429).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.90f),
                glassBorderStart = if (isDark) Color(0xFF34D399).copy(alpha = 0.48f) else Color.White.copy(alpha = 0.95f),
                glassBorderEnd = if (isDark) Color(0xFFFBBF24).copy(alpha = 0.35f) else Color(0xFF10B981).copy(alpha = 0.42f),
                accentGradient = listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFFD97706)),
                secondaryGradient = listOf(Color(0xFF16A34A), Color(0xFF0EA5E9)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFEF4444)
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
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFF1F5F9),
                    onSurface = Color(0xFFF1F5F9)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF3730A3),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0E7FF),
                    onPrimaryContainer = Color(0xFF1E1B4B),
                    secondary = Color(0xFF0284C7),
                    onSecondary = Color.White,
                    background = Color(0xFFEEF2FF),
                    surface = Color(0xFFF8FAFF),
                    onBackground = Color(0xFF0F172A),
                    onSurface = Color(0xFF0F172A)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0C4A6E), Color(0xFF020617))
                } else {
                    listOf(Color(0xFFC7D2FE), Color(0xFFBAE6FD), Color(0xFFE0E7FF), Color(0xFFF3E8FF))
                },
                glassContainer = if (isDark) Color(0xFF121A2F).copy(alpha = 0.76f) else Color.White.copy(alpha = 0.74f),
                glassContainerStrong = if (isDark) Color(0xFF192440).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.91f),
                glassBorderStart = if (isDark) Color(0xFF818CF8).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.95f),
                glassBorderEnd = if (isDark) Color(0xFF38BDF8).copy(alpha = 0.36f) else Color(0xFF6366F1).copy(alpha = 0.42f),
                accentGradient = listOf(Color(0xFF3730A3), Color(0xFF6366F1), Color(0xFF0284C7)),
                secondaryGradient = listOf(Color(0xFF6366F1), Color(0xFF8B5CF6)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFEF4444)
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
                    tertiary = Color(0xFF2DD4BF),
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFFFF7ED),
                    onSurface = Color(0xFFFFF7ED),
                    onSurfaceVariant = Color(0xFFFED7AA)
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
                    tertiary = Color(0xFF0D9488),
                    background = Color(0xFFFFF7F2),
                    surface = Color(0xFFFFFBF8),
                    onBackground = Color(0xFF2E1208),
                    onSurface = Color(0xFF2E1208),
                    onSurfaceVariant = Color(0xFF7C4A33)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF431407), Color(0xFF831843), Color(0xFF134E4A), Color(0xFF1C1018))
                } else {
                    listOf(Color(0xFFFED7AA), Color(0xFFFBCFE8), Color(0xFFCCFBF1), Color(0xFFFEF08A))
                },
                glassContainer = if (isDark) Color(0xFF281617).copy(alpha = 0.74f) else Color.White.copy(alpha = 0.74f),
                glassContainerStrong = if (isDark) Color(0xFF351D1E).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.91f),
                glassBorderStart = if (isDark) Color(0xFFFB923C).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.96f),
                glassBorderEnd = if (isDark) Color(0xFFF472B6).copy(alpha = 0.36f) else Color(0xFFFB923C).copy(alpha = 0.45f),
                accentGradient = listOf(Color(0xFFEA580C), Color(0xFFEC4899), Color(0xFFF59E0B)),
                secondaryGradient = listOf(Color(0xFF0D9488), Color(0xFFEA580C)),
                successColor = Color(0xFF10B981),
                warningColor = Color(0xFFF59E0B),
                dangerColor = Color(0xFFEF4444)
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
                    tertiary = Color(0xFFFCA5A5),
                    background = bgDark,
                    surface = surfaceDark,
                    onBackground = Color(0xFFF7FEE7),
                    onSurface = Color(0xFFF7FEE7),
                    onSurfaceVariant = Color(0xFFBBF7D0)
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
                    tertiary = Color(0xFFB91C1C),
                    background = Color(0xFFF7F8F3),
                    surface = Color(0xFFFCFDF9),
                    onBackground = Color(0xFF1A281E),
                    onSurface = Color(0xFF1A281E),
                    onSurfaceVariant = Color(0xFF4B6052)
                )
            }
            val tokens = LiquidGlassTokens(
                themeId = themeId,
                isDark = isDark,
                isOled = oledBlack,
                auroraColors = if (isDark) {
                    listOf(Color(0xFF143825), Color(0xFF422006), Color(0xFF1E293B), Color(0xFF0B1410))
                } else {
                    listOf(Color(0xFFDCFCE7), Color(0xFFFEF3C7), Color(0xFFE7E5E4), Color(0xFFECFCCB))
                },
                glassContainer = if (isDark) Color(0xFF14241B).copy(alpha = 0.76f) else Color.White.copy(alpha = 0.78f),
                glassContainerStrong = if (isDark) Color(0xFF1B3024).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.93f),
                glassBorderStart = if (isDark) Color(0xFF86EFAC).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.96f),
                glassBorderEnd = if (isDark) Color(0xFFFDE047).copy(alpha = 0.30f) else Color(0xFF2F6F4E).copy(alpha = 0.38f),
                accentGradient = listOf(Color(0xFF2F6F4E), Color(0xFF4D7C0F), Color(0xFFA16207)),
                secondaryGradient = listOf(Color(0xFFA16207), Color(0xFF2F6F4E)),
                successColor = Color(0xFF16A34A),
                warningColor = Color(0xFFD97706),
                dangerColor = Color(0xFFDC2626)
            )
            scheme to tokens
        }
    }
}

object PureGlassMotion {
    private val SmoothEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.74f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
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

@Composable
fun FamilyTravelExpressiveTheme(
    themeId: ExpressiveThemeId,
    isDark: Boolean,
    oledBlack: Boolean,
    fontScale: Float,
    flowingGradientsEnabled: Boolean = true,
    gradientFlowSpeed: Float = 1.0f,
    useDynamicColor: Boolean = false,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val (baseScheme, tokens) = resolvePalette(themeId, isDark, oledBlack)
    val finalScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        baseScheme
    }
    val deviceLocale = context.resources.configuration.locales.get(0) ?: Locale.getDefault()
    val appStrings = AppLocalization.stringsFor(appLanguage, deviceLocale)

    CompositionLocalProvider(
        LocalLiquidGlassTokens provides tokens,
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides appStrings,
        LocalFlowGradientConfig provides FlowGradientConfig(
            enabled = flowingGradientsEnabled,
            speedMultiplier = gradientFlowSpeed.coerceIn(0.4f, 2.5f)
        )
    ) {
        MaterialTheme(
            colorScheme = finalScheme,
            shapes = ExpressiveAppShapes,
            typography = buildExpressiveTypography(fontScale),
            content = content
        )
    }
}
