package com.example.ui.screens

import com.example.core.platform.isDesktopPlatform
import com.example.core.uikit.Bursts
import com.example.core.uikit.contentTop
import com.example.core.uikit.styledItem
import com.example.core.uikit.insetPanel
import com.example.core.designsystem.cardGap
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AdaptiveBentoPair
import com.example.core.designsystem.AnimatedCounterText
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveStatPill
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidClock
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.uikit.OverflowWhenDone
import com.example.core.designsystem.LiquidGlassTokens
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeBathType
import com.example.core.i18n.localizeRole
import com.example.core.platform.PlatformEmergencyToneEffect
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.fmt
import com.example.core.platform.platformCallEmergencyPhone
import com.example.core.platform.platformBathNotice
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformPlayHaptic
import com.example.core.i18n.SaidText
import com.example.domain.BathTimer
import com.example.ui.features.AddMyselfButton
import com.example.ui.features.EditMemberDialog
import com.example.ui.features.MEMBER_ROLES
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareAndSafetyScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var newMemberName by remember { mutableStateOf("") }
    var editingMember by remember { mutableStateOf<com.example.data.models.Member?>(null) }
    var editingPassport by remember { mutableStateOf<Pair<com.example.data.catalog.ChildHealthPassport?, Boolean>?>(null) }
    editingPassport?.let { (passport, _) -> com.example.ui.features.EditPassportDialog(passport, controller) { editingPassport = null } }
    editingMember?.let { EditMemberDialog(it, controller) { editingMember = null } }
    var newMemberRole by remember { mutableStateOf("子ども") }
    var newBathTypeName by remember { mutableStateOf("") }
    var bathNow by remember { mutableLongStateOf(platformCurrentTimeMillis()) }
    val bathTimerRunning = BathTimer.running
    // Rounded up, so that the clock begins with 15:00 and rings on reaching 00:00.
    val bathSecondsLeft = ((BathTimer.left(bathNow) + 999L) / 1000L).toInt()
    var bathAlarmActive by remember { mutableStateOf(false) }

    PlatformEmergencyToneEffect(active = bathAlarmActive)

    LaunchedEffect(bathAlarmActive) {
        if (bathAlarmActive) {
            delay(2_700L) // one round of three blasts; less is easily missed
            bathAlarmActive = false
        }
    }

    LaunchedEffect(bathTimerRunning) {
        while (BathTimer.running && BathTimer.left(bathNow) > 0L) {
            delay(BathTimer.left(bathNow) % 1000L + 1L)
            bathNow = platformCurrentTimeMillis()
        }
        if (BathTimer.running) {
            val lately = bathNow - BathTimer.endsAt < 60_000L
            BathTimer.reset()
            if (!lately) return@LaunchedEffect // seen long after: the notice has told it
            platformPlayHaptic("CELEBRATE")
            bathAlarmActive = true
            controller.showToast(strings.extra.careBathDoneToast)
        }
    }

    val hydrationProgress = (state.prefs.hydrationMl.toFloat() / state.prefs.hydrationTargetMl.coerceAtLeast(1))
        .coerceIn(0f, 1f)
    val bathTypes = state.prefs.customBathTypes.ifEmpty { listOf("内湯", "露天") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val listState = rememberLazyListState()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(cardGap(14.dp))
        ) {
            // 0. Safety Command Bento Strip
            item(key = "care_kpi_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth().then(styledItem()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressiveStatPill(
                        label = strings.extra.careKpiHydration,
                        value = "${(hydrationProgress * 100).toInt()}%",
                        accent = MaterialTheme.colorScheme.tertiary,
                        glyph = "water",
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveStatPill(
                        label = strings.extra.careKpiMembers,
                        value = strings.extra.careMemberCountFmt.fmt(state.members.size),
                        accent = tokens.successColor,
                        glyph = "avatar_family",
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveStatPill(
                        label = strings.extra.careKpiPassports,
                        value = strings.extra.careItemCountFmt.fmt(state.prefs.childPassports.size),
                        accent = MaterialTheme.colorScheme.secondary,
                        glyph = "medical",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 1 & 2. Offline Crowd Mode + Hydration Wave Monitor (Responsive 2-Column Bento on Wide)
            item(key = "care_guardian") {
                AdaptiveBentoPair(
                    isWide = isWide,
                    first = { cardMod ->
                        LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true, modifier = cardMod.then(styledItem())) {
                            ExpressiveSectionHeader(
                                title = strings.care.crowdGuardianBtn,
                                subtitle = strings.toolsGames.crowdSub,
                                emoji = "shield"
                            )
                            Spacer(Modifier.height(10.dp))
                            ExpressiveGradientButton(
                                text = strings.extra.careCrowdModeBtn,
                                icon = Icons.Default.Shield,
                                gradientColors = listOf(tokens.dangerColor, MaterialTheme.colorScheme.secondary),
                                onClick = { onOpenModal(ModalFeature.CrowdGuardian) },
                                modifier = Modifier.fillMaxWidth().testTag("care_open_crowd_guardian")
                            )
                        }
                    },
                    second = { cardMod ->
                        OverflowWhenDone(hydrationProgress >= 1f, MaterialTheme.colorScheme.tertiary, 28.dp, cardMod.then(styledItem())) { LiquidGlassCard(cornerRadius = 28.dp) {
                            ExpressiveSectionHeader(
                                title = strings.care.hydrationCardTitle,
                                subtitle = strings.extra.careTargetMlFmt.fmt(state.prefs.hydrationTargetMl),
                                emoji = "water"
                            ) {
                                AnimatedCounterText(
                                    targetValue = state.prefs.hydrationMl,
                                    suffix = " ml",
                                    formatThousands = true,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ExpressiveWaveProgressBar(
                                progress = hydrationProgress,
                                height = 18.dp,
                                gradientColors = listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveTonalButton(text = strings.care.drink150Btn, icon = Icons.Default.WaterDrop, onClick = { controller.addHydration(150) })
                                ExpressiveTonalButton(text = "+350ml", icon = Icons.Default.WaterDrop, onClick = { controller.addHydration(350) })
                                ExpressiveTonalButton(text = strings.extra.careResetBtn, tint = tokens.warningColor, onClick = { controller.resetHydration() })
                            }
                        } }
                    }
                )
            }

            item(key = "care_meal_guard") {
                com.example.ui.features.MealGuardCard(controller = controller, modifier = styledItem())
            }

            // 3. Dynamic Onsen Tracker (+1/-1 & Custom Bath Types) & Bath Timer
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(
                        title = strings.care.onsenTitle,
                        subtitle = strings.care.onsenSubtitle,
                        emoji = "travel_onsen"
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val mins = bathSecondsLeft / 60
                        val secs = bathSecondsLeft % 60
                        val timeText = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveCircularWavyProgress(
                                progress = (bathSecondsLeft / (15f * 60f)).coerceIn(0f, 1f),
                                size = 48.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            LiquidClock(
                                text = strings.extra.careTimerRemainFmt.fmt(timeText),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveGradientButton(
                                text = if (bathTimerRunning) strings.extra.careTimerPauseBtn else strings.extra.careTimer15StartBtn,
                                icon = Icons.Default.Timer,
                                onClick = {
                                    platformPlayHaptic("TICK")
                                    bathNow = platformCurrentTimeMillis()
                                    if (bathTimerRunning) {
                                        BathTimer.pause(bathNow)
                                        platformBathNotice(null, "", "", strings.language)
                                    } else {
                                        BathTimer.start(bathNow)
                                        val comes = platformBathNotice(BathTimer.endsAt, SaidText.say("お風呂タイマー", strings.language), strings.extra.careBathDoneToast, strings.language)
                                        if (!comes) controller.showToast(SaidText.say("通知が許可されていないため、15分後のお知らせは届きません", strings.language))
                                    }
                                }
                            )
                            ExpressiveTonalButton(
                                text = strings.extra.careTimer15ResetBtn,
                                onClick = {
                                    BathTimer.reset()
                                    platformBathNotice(null, "", "", strings.language)
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(strings.extra.careRegisteredBathsFmt.fmt(bathTypes.size), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bathTypes.forEach { bType ->
                            val bLabel = strings.localizeBathType(bType)
                            val pillShape = RoundedCornerShape(999.dp)
                            Box(
                                modifier = Modifier
                                    .insetPanel(pillShape, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), border = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    Text(bLabel, style = MaterialTheme.typography.labelLarge)
                                    if (bathTypes.size > 1) {
                                        ExpressiveGlassIconButton(
                                            onClick = { controller.deleteBathType(bType) },
                                            tint = tokens.dangerColor,
                                            modifier = Modifier.size(48.dp).testTag("delete_bath_type_$bType")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "${strings.care.deleteBathDesc} $bLabel",
                                                modifier = Modifier.size(16.dp),
                                                tint = tokens.dangerColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val addBath: () -> Unit = {
                            if (newBathTypeName.isNotBlank()) {
                                controller.addBathType(newBathTypeName)
                                newBathTypeName = ""
                            } else {
                                controller.showToast(strings.services.toastEnterBathType)
                            }
                        }
                        ExpressiveGlassTextField(
                            value = newBathTypeName,
                            onValueChange = { newBathTypeName = it },
                            onEnter = addBath,
                            label = { Text(strings.care.bathTypeHint) },
                            singleLine = true,
                            shape = styleShape(18.dp),
                            modifier = Modifier.weight(1f).testTag("bath_type_input")
                        )
                        ExpressiveTonalButton(
                            text = strings.collab.addBtn,
                            icon = Icons.Default.Add,
                            onClick = addBath,
                            modifier = Modifier.testTag("add_bath_type_button")
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (state.members.isEmpty()) {
                        Text(
                            text = strings.extra.careEmptyMembers,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.members.forEach { member ->
                        val onsen = state.onsenPlans.find { it.memberCode == member.code }
                        val parsed = onsen?.parsedBathCounts(bathTypes) ?: bathTypes.associateWith { 0 }
                        val total = parsed.values.sum()
                        LiquidGlassCard(
                            cornerRadius = 20.dp,
                            strong = true,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CustomGlyphIcon(glyph = member.avatar, size = 20.dp)
                                    Text(member.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                ExpressiveBadgeChip(strings.extra.careBathTotalFmt.fmt(total), selected = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                bathTypes.forEach { bType ->
                                    val count = parsed[bType] ?: 0
                                    val countShape = styleShape(18.dp)
                                    Box(
                                        modifier = Modifier
                                            .insetPanel(countShape, MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f), border = tokens.glassBorderStart.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("${strings.localizeBathType(bType)}: $count", style = MaterialTheme.typography.labelLarge)
                                            ExpressiveActionChip(
                                                text = "-1",
                                                color = tokens.dangerColor,
                                                onClick = { controller.adjustOnsenCount(member.code, bType, -1) },
                                                modifier = Modifier.testTag("onsen_minus_${member.code}_$bType")
                                            )
                                            ExpressiveActionChip(
                                                text = "+1",
                                                color = tokens.successColor,
                                                selected = true,
                                                onClick = { controller.adjustOnsenCount(member.code, bType, +1) },
                                                modifier = Modifier.testTag("onsen_plus_${member.code}_$bType")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Pediatric Health Passports & Emergency Calls (#8000 / 119)
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(
                        title = strings.care.allergyPassportTitle,
                        subtitle = strings.care.allergyPassportSub,
                        emoji = "medical"
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveTonalButton(
                            text = strings.extra.careNurse8000Btn,
                            icon = Icons.Default.Call,
                            tint = tokens.warningColor,
                            onClick = {
                                platformCallEmergencyPhone("#8000") {
                                    controller.showToast(strings.extra.careDialErrorFmt.fmt("#8000"))
                                }
                            }
                        )
                        ExpressiveTonalButton(
                            text = strings.extra.careCall119Btn,
                            icon = Icons.Default.LocalHospital,
                            tint = tokens.dangerColor,
                            onClick = {
                                platformCallEmergencyPhone("119") {
                                    controller.showToast(strings.extra.careDialErrorFmt.fmt("119"))
                                }
                            }
                        )
                        ExpressiveTonalButton(
                            text = strings.extra.carePharmacySearchBtn,
                            onClick = {
                                controller.searchNearbyPois("care")
                                onOpenModal(ModalFeature.InteractiveMap)
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (state.prefs.childPassports.isEmpty()) {
                        Text(
                            text = com.example.core.i18n.said("年齢や体重、アレルギーを入れておくと、病院ですぐ見せられます"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.prefs.childPassports.forEach { p ->
                        LiquidGlassCard(cornerRadius = 20.dp, strong = true, modifier = Modifier.padding(vertical = 4.dp).testTag("passport_${p.memberName}"), onClick = { editingPassport = p to true }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val facts = listOfNotNull(p.ageLabel.ifBlank { null }, if (p.weightKg > 0f) "${p.weightKg.toString().removeSuffix(".0")}kg" else null, if (p.motionSicknessProne) com.example.core.i18n.said("乗り物に酔いやすい") else null)
                                    Text(p.memberName + if (facts.isEmpty()) "" else facts.joinToString(" / ", " (", ")"), style = MaterialTheme.typography.titleMedium)
                                    Text(com.example.core.i18n.said("平熱 ${"%.1f".fmt(p.normalTempC)}℃、いま ${"%.1f".fmt(p.latestTempC)}℃"), style = MaterialTheme.typography.bodySmall)
                                    Text(strings.extra.careMedsAllergyFmt.fmt("${p.regularMedications.ifBlank { strings.extra.careNoAllergy }} / ${p.allergiesNote.ifBlank { strings.extra.careNoAllergy }}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ExpressiveActionChip("-0.2°", onClick = { controller.updateChildTemp(p.memberName, p.latestTempC - 0.2f) })
                                    ExpressiveActionChip("+0.2°", onClick = { controller.updateChildTemp(p.memberName, p.latestTempC + 0.2f) })
                                }
                            }
                        }
                    }
                    ExpressiveTonalButton(
                        text = com.example.core.i18n.said("お子さまの健康メモを足す"), icon = Icons.Default.Add, onClick = { editingPassport = null to true },
                        modifier = Modifier.padding(top = 6.dp).testTag("passport_add")
                    )
                }
            }

            // 5. Pediatric Triage Guide Cards
            val triageGuides = CatalogTranslationsC.localizedTriageGuides(strings.language)
            if (isWide) {
                items(triageGuides.chunked(2), key = { it.first().id }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { guide ->
                            TriageGuideCard(guide = guide, strings = strings, tokens = tokens, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                items(triageGuides, key = { it.id }) { guide ->
                    TriageGuideCard(guide = guide, strings = strings, tokens = tokens, modifier = Modifier.fillMaxWidth().then(styledItem()))
                }
            }

            // 6. Family Members Manager
            item {
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(title = strings.care.addMemberTitle, emoji = "avatar_family")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val addPerson: () -> Unit = {
                            if (newMemberName.isNotBlank()) {
                                controller.addMember(newMemberName, newMemberRole, "avatar_member", "#6366F1")
                                newMemberName = ""
                            } else {
                                controller.showToast(strings.care.toastEnterMemberName)
                            }
                        }
                        ExpressiveGlassTextField(
                            value = newMemberName,
                            onValueChange = { newMemberName = it },
                            onEnter = addPerson.takeIf { isDesktopPlatform },
                            label = { Text(strings.care.memberNameHint) },
                            singleLine = true,
                            shape = styleShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGradientButton(
                            text = strings.collab.addBtn,
                            icon = Icons.Default.Add,
                            onClick = addPerson
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MEMBER_ROLES.forEach { r ->
                            ExpressiveBadgeChip(strings.localizeRole(r), selected = newMemberRole == r, onClick = { newMemberRole = r })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AddMyselfButton(state, controller)
                    if (state.members.isEmpty()) {
                        Text(
                            text = strings.extra.careEmptyMembers,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.members.forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                CustomGlyphIcon(glyph = m.avatar, size = 20.dp)
                                Text("${m.name} (${strings.localizeRole(m.role)})", style = MaterialTheme.typography.bodyLarge)
                            }
                            ExpressiveGlassIconButton(onClick = { editingMember = m }, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp).testTag("member_edit_${m.code}")) {
                                Icon(Icons.Default.Edit, contentDescription = "${strings.extra.homeEditBtn} ${m.name}", tint = MaterialTheme.colorScheme.primary)
                            }
                            ExpressiveGlassIconButton(onClick = { controller.deleteMember(m) }, bursts = Bursts.ROW, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = strings.care.deleteMemberDesc, tint = tokens.dangerColor)
                            }
                        }
                    }
                }
            }
        }
        PlatformLazyVerticalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun TriageGuideCard(
    guide: com.example.data.catalog.PediatricTriageGuide,
    strings: AppStrings,
    tokens: LiquidGlassTokens,
    modifier: Modifier
) {
    val uColor = when (guide.urgencyCode) {
        2 -> tokens.dangerColor
        1 -> tokens.warningColor
        else -> tokens.successColor
    }
    LiquidGlassCard(cornerRadius = 24.dp, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CustomGlyphIcon(glyph = guide.emoji, size = 26.dp, contentDescription = guide.symptomTitle)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(guide.symptomTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                ExpressiveBadgeChip(guide.urgencyLevel, color = uColor, selected = true)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(strings.extra.careTriageCheckHeading, style = MaterialTheme.typography.labelLarge)
        guide.checkPoints.forEach { cp -> Text("• $cp", style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(6.dp))
        Text(strings.extra.careTriageActionHeading, style = MaterialTheme.typography.labelLarge)
        guide.immediateActions.forEach { act ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CustomGlyphIcon(glyph = "check_green", size = 14.dp)
                Text(act, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
