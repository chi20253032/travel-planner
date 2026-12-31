package com.example.ui.screens

import com.example.core.uikit.LinkKeys
import com.example.core.i18n.said
import com.example.ui.features.UiStylePreviews
import com.example.data.prefs.UiStyle
import androidx.compose.animation.core.spring
import com.example.core.uikit.wellIn
import com.example.core.uikit.pureLiquid
import com.example.core.designsystem.LocalUiStyle
import com.example.core.designsystem.titleWeight
import com.example.core.designsystem.styleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.PureGlassMotion
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
import com.example.core.i18n.localizeRole
import com.example.core.platform.PlatformBackHandler
import com.example.core.platform.PlatformSplashEmblem
import com.example.core.platform.PlatformVerticalScrollbar
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveDirectionalTabContent
import com.example.core.uikit.ExpressiveGlassSwitch
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LanguageSelectorCard
import com.example.core.uikit.LiquidGlassCard
import com.example.core.uikit.customScallopShape
import com.example.core.uikit.rememberFlowingGradientBrush
import com.example.data.prefs.ExpressiveThemeId
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnimatedIntroSplash(onFinished: () -> Unit) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val currentOnFinished by rememberUpdatedState(onFinished)

    var revealStage1 by remember { mutableStateOf(false) }
    var revealStage2 by remember { mutableStateOf(false) }
    val sweepProgress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splash_kinetics")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "splash_ring_rot"
    )
    val emblemPulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash_emblem_pulse"
    )

    val ringBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 500f, verticalRatio = 0.5f)

    LaunchedEffect(Unit) {
        revealStage1 = true
        delay(180L)
        revealStage2 = true
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1480, easing = FastOutSlowInEasing)
        )
        delay(120L)
        currentOnFinished()
    }

    AuroraFlowBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { currentOnFinished() }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            val innerFlower = remember { customScallopShape(lobes = 12, depthRatio = 0.12f) }
            AnimatedVisibility(
                visible = revealStage1,
                enter = if (LocalUiStyle.current.pureLiquid) fadeIn(spring(1f, 300f)) + scaleIn(spring(0.5f, 170f), 0.3f)
                else fadeIn(tween(420)) + scaleIn(initialScale = 0.86f, animationSpec = PureGlassMotion.defaultSpatial())
            ) {
                LiquidGlassCard(
                    modifier = Modifier.widthIn(max = 420.dp),
                    cornerRadius = 40.dp,
                    strong = true,
                    glowAccent = true
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(196.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val pathCache = remember {
                                object {
                                    var size = androidx.compose.ui.geometry.Size.Zero
                                    var path: Path? = null
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(188.dp)
                                    .graphicsLayer { rotationZ = ringRotation }
                                    .drawBehind {
                                        if (size.minDimension <= 2f) return@drawBehind
                                        val strokePx = 2.5.dp.toPx()
                                        val scallopPath = if (pathCache.size == size && pathCache.path != null) {
                                            pathCache.path!!
                                        } else {
                                            val safeLobes = 9
                                            val safeDepth = 0.085f
                                            val cx = size.width / 2f
                                            val cy = size.height / 2f
                                            val maxR = (minOf(cx, cy) - strokePx * 0.5f).coerceAtLeast(1f)
                                            val steps = safeLobes * 16
                                            Path().apply {
                                                for (i in 0..steps) {
                                                    val angle = (2.0 * PI * i / steps) - (PI / 2.0)
                                                    val wave = 0.5 + 0.5 * cos(safeLobes * angle)
                                                    val r = maxR * (1f - safeDepth + safeDepth * wave.toFloat())
                                                    val x = cx + (r * cos(angle)).toFloat()
                                                    val y = cy + (r * sin(angle)).toFloat()
                                                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                                                }
                                                close()
                                            }.also {
                                                pathCache.size = size
                                                pathCache.path = it
                                            }
                                        }
                                        val radialWash = Brush.radialGradient(
                                            tokens.accentGradient.map { it.copy(alpha = 0.16f) } + Color.Transparent,
                                            radius = (size.maxDimension * 0.5f).coerceAtLeast(1f)
                                        )
                                        drawPath(path = scallopPath, brush = radialWash)
                                        drawPath(
                                            path = scallopPath,
                                            brush = ringBrush,
                                            style = Stroke(
                                                width = strokePx,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .graphicsLayer {
                                        scaleX = emblemPulse
                                        scaleY = emblemPulse
                                        rotationZ = -ringRotation * 0.35f
                                    }
                                    .clip(innerFlower)
                                    .drawBehind {
                                        if (size.minDimension > 2f) {
                                            drawRect(
                                                Brush.radialGradient(
                                                    tokens.accentGradient.map { it.copy(alpha = 0.28f) },
                                                    radius = (size.maxDimension * 0.5f).coerceAtLeast(1f)
                                                )
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PlatformSplashEmblem(
                                    modifier = Modifier
                                        .size(126.dp)
                                        .graphicsLayer { rotationZ = ringRotation * 0.35f }
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        AnimatedVisibility(
                            visible = revealStage2,
                            enter = if (LocalUiStyle.current.pureLiquid) wellIn() else fadeIn(tween(380)) + slideInVertically(
                                initialOffsetY = { it / 3 },
                                animationSpec = PureGlassMotion.defaultSpatial()
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = titleWeight(),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                ExpressiveBadgeChip(
                                    text = strings.appSubtitle,
                                    glyph = "sparkles",
                                    color = MaterialTheme.colorScheme.primary,
                                    selected = true
                                )
                                Spacer(Modifier.height(16.dp))
                                ExpressiveWaveProgressBar(
                                    progress = sweepProgress.value,
                                    height = 12.dp
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = strings.tapToSkip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedOnboardingScreen(
    currentThemeId: ExpressiveThemeId,
    isDarkMode: Boolean,
    isOledBlack: Boolean = false,
    autoCheckUpdates: Boolean = true,
    obtainiumInstalled: Boolean = false,
    selectedLanguageCode: String = "system",
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectTheme: (ExpressiveThemeId) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleOledBlack: (Boolean) -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    uiStyle: UiStyle? = null,
    onSelectStyle: (UiStyle) -> Unit = {},
    onComplete: (
        name: String,
        role: String,
        avatar: String,
        preferences: String,
        firstTripTitle: String,
        firstTripDest: String,
        importShareCode: String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("パパ") }
    var avatar by remember { mutableStateOf(CustomGlyphId.AVATAR_FOX.key) }
    var prefText by remember { mutableStateOf("") }
    var firstTripTitle by remember { mutableStateOf("") }
    var firstTripDest by remember { mutableStateOf("") }
    var importShareCode by remember { mutableStateOf("") }
    val scroll = rememberScrollState()

    val avatars = CustomGlyphs.avatarKeys
    val roles = listOf("パパ", "ママ", "子ども", "祖父母", "友人")
    val totalSteps = 4
    // Each step is read from its top.
    LaunchedEffect(step) { scroll.scrollTo(0) }

    PlatformBackHandler(enabled = step > 0) {
        step--
    }

    AuroraFlowBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiquidGlassCard(cornerRadius = 34.dp, strong = true, glowAccent = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STEP ${step + 1} / $totalSteps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        ExpressiveBadgeChip(
                            text = "${AppLanguage.fromCode(selectedLanguageCode).nativeLabel} • ${CatalogTranslations.localizedThemeName(currentThemeId, strings.language)}",
                            glyph = "palette",
                            color = MaterialTheme.colorScheme.primary,
                            selected = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ExpressiveWaveProgressBar(progress = (step + 1) / totalSteps.toFloat(), height = 12.dp)
                    Spacer(Modifier.height(14.dp))

                    ExpressiveDirectionalTabContent(
                        targetState = step,
                        indexOf = { it },
                        label = "onboarding_step"
                    ) { currentStep ->
                        when (currentStep) {
                            0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CustomGlyphIcon(glyph = "sparkles", size = 30.dp)
                                    Text(strings.onboardingWelcomeTitle, style = MaterialTheme.typography.headlineMedium)
                                }
                                Text(
                                    strings.onboardingWelcomeBody,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LanguageSelectorCard(
                                    selectedCode = selectedLanguageCode,
                                    onSelectLanguage = onSelectLanguage,
                                    compact = true
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExpressiveBadgeChip(strings.setupFamSync, glyph = "weather_cloud")
                                    ExpressiveBadgeChip(strings.toolsGames.mapTitle, glyph = "map")
                                    ExpressiveBadgeChip(strings.toolsGames.crowdSosTitle, glyph = "shield")
                                    ExpressiveBadgeChip(strings.tabAiConcierge, glyph = "sparkles")
                                    ExpressiveBadgeChip(strings.aiCodedShiori, glyph = "globe")
                                }
                            }

                            1 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CustomGlyphIcon(glyph = avatar, size = 28.dp)
                                    Text(strings.onboardingProfileTitle, style = MaterialTheme.typography.headlineSmall)
                                }
                                ExpressiveGlassTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text(strings.onboardingNameLabel) },
                                    singleLine = true,
                                    shape = styleShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_name_input")
                                )
                                Text(strings.onboardingAvatarLabel, style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val pickedAvatarShape = remember { customScallopShape(lobes = 9, depthRatio = 0.085f) }
                                    avatars.forEach { glyphKey ->
                                        val isPicked = avatar == glyphKey
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(if (isPicked) pickedAvatarShape else CircleShape)
                                                .background(
                                                    if (isPicked) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                )
                                                .clickable { avatar = glyphKey }
                                                .testTag("onboarding_avatar_$glyphKey"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CustomGlyphIcon(
                                                glyph = glyphKey,
                                                size = 30.dp,
                                                contentDescription = CatalogTranslations.localizedGlyphLabel(glyphKey, strings.language)
                                            )
                                        }
                                    }
                                }
                                Text(strings.onboardingRoleLabel, style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    roles.forEach { r ->
                                        ExpressiveBadgeChip(
                                            text = strings.localizeRole(r),
                                            selected = role == r,
                                            onClick = { role = r }
                                        )
                                    }
                                }
                                ExpressiveGlassTextField(
                                    value = prefText,
                                    onValueChange = { prefText = it },
                                    label = { Text(strings.onboardingNotesLabel) },
                                    shape = styleShape(22.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            2 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CustomGlyphIcon(glyph = "palette", size = 28.dp)
                                    Text(
                                        V61Translations.onboardingWorkspaceStepTitle(strings.language),
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                }
                                if (uiStyle != null) {
                                    Text(said("画面の見た目"), style = MaterialTheme.typography.titleSmall)
                                    UiStylePreviews(uiStyle, flowing = false, onStyle = onSelectStyle)
                                }
                                Text(strings.onboardingThemeHint, style = MaterialTheme.typography.bodySmall)
                                ExpressiveThemeId.entries.forEach { id ->
                                    val selected = id == currentThemeId
                                    LiquidGlassCard(
                                        cornerRadius = 24.dp,
                                        glowAccent = selected,
                                        onClick = { onSelectTheme(id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(CatalogTranslations.localizedThemeName(id, strings.language), style = MaterialTheme.typography.titleMedium)
                                                Text(CatalogTranslations.localizedThemeTagline(id, strings.language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (selected) {
                                                IconBoxCheck()
                                            }
                                        }
                                    }
                                }
                                ExpressiveSegmentedGroup(
                                    options = listOf(strings.lightGlassLabel, strings.darkGlassLabel),
                                    selectedIndex = if (isDarkMode) 1 else 0,
                                    onSelect = { onToggleDarkMode(it == 1) },
                                    scrollable = false
                                )
                                if (isDarkMode) {
                                    LiquidGlassCard(cornerRadius = 20.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                V61Translations.onboardingOledBlackLabel(strings.language),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ExpressiveGlassSwitch(
                                                checked = isOledBlack,
                                                onCheckedChange = onToggleOledBlack,
                                                modifier = Modifier.testTag("onboarding_oled_switch")
                                            )
                                        }
                                    }
                                }
                                LiquidGlassCard(cornerRadius = 22.dp, glowAccent = !obtainiumInstalled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    V61Translations.onboardingAutoUpdateTitle(strings.language),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = if (obtainiumInstalled) {
                                                        V61Translations.obtainiumManagedTitle(strings.language)
                                                    } else {
                                                        V61Translations.noObtainiumAutoCheckBadge(strings.language)
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (obtainiumInstalled) tokens.successColor else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (!obtainiumInstalled) {
                                                ExpressiveGlassSwitch(
                                                    checked = autoCheckUpdates,
                                                    onCheckedChange = onToggleAutoCheckUpdates,
                                                    modifier = Modifier.testTag("onboarding_autocheck_switch")
                                                )
                                            }
                                        }
                                        if (obtainiumInstalled) {
                                            Text(
                                                text = V61Translations.obtainiumManagedBody(strings.language),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CustomGlyphIcon(glyph = "airplane", size = 28.dp)
                                    Text(
                                        V61Translations.onboardingFirstTripTitle(strings.language),
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                }
                                ExpressiveGlassTextField(
                                    value = firstTripTitle,
                                    onValueChange = { firstTripTitle = it },
                                    label = { Text(V61Translations.onboardingFirstTripNameLabel(strings.language)) },
                                    singleLine = true,
                                    shape = styleShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_first_trip_title_input")
                                )
                                ExpressiveGlassTextField(
                                    value = firstTripDest,
                                    onValueChange = { firstTripDest = it },
                                    label = { Text(V61Translations.onboardingFirstTripDestLabel(strings.language)) },
                                    singleLine = true,
                                    shape = styleShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_first_trip_dest_input")
                                )
                                Text(
                                    V61Translations.onboardingRestoreTitle(strings.language),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                ExpressiveGlassTextField(
                                    value = importShareCode,
                                    onValueChange = { importShareCode = it },
                                    keyboardOptions = LinkKeys,
                                    label = { Text(V61Translations.onboardingRestoreHint(strings.language)) },
                                    maxLines = 3,
                                    shape = styleShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_restore_code_input")
                                )
                                LiquidGlassCard(cornerRadius = 22.dp, glowAccent = true) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            V61Translations.onboardingSummaryTitle(strings.language),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "${AppLanguage.fromCode(selectedLanguageCode).nativeLabel}  |  " +
                                                "${CatalogTranslations.localizedThemeName(currentThemeId, strings.language)}  |  " +
                                                if (isDarkMode) strings.darkGlassLabel else strings.lightGlassLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${name.ifBlank { strings.collab.defaultRole }} (${strings.localizeRole(role)})  •  " +
                                                if (obtainiumInstalled) {
                                                    V61Translations.obtainiumManagedTitle(strings.language)
                                                } else if (autoCheckUpdates) {
                                                    V61Translations.noObtainiumAutoCheckBadge(strings.language)
                                                } else {
                                                    V61Translations.onboardingAutoUpdateTitle(strings.language) + ": OFF"
                                                },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            V61Translations.onboardingSummaryReadyDesc(strings.language),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (step > 0) {
                            ExpressiveTonalButton(
                                text = strings.back,
                                onClick = { step-- },
                                modifier = Modifier.testTag("onboarding_back_button")
                            )
                        } else {
                            Spacer(Modifier.width(8.dp))
                        }

                        if (step < totalSteps - 1) {
                            ExpressiveGradientButton(
                                text = strings.next,
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                onClick = { step++ },
                                modifier = Modifier.testTag("onboarding_next_button")
                            )
                        } else {
                            ExpressiveGradientButton(
                                text = strings.startTrip,
                                icon = Icons.Default.Check,
                                onClick = {
                                    onComplete(
                                        name.ifBlank { strings.collab.defaultRole },
                                        role,
                                        avatar,
                                        prefText,
                                        firstTripTitle,
                                        firstTripDest,
                                        importShareCode
                                    )
                                },
                                modifier = Modifier.testTag("onboarding_finish_button")
                            )
                        }
                    }
                }
            }
            PlatformVerticalScrollbar(
                state = scroll,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun IconBoxCheck() {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = strings.home.liveProgressOn,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}
