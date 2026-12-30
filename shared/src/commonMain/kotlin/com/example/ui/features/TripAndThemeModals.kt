package com.example.ui.features

import com.example.domain.TripDates
import androidx.compose.material.icons.filled.Event
import com.example.core.uikit.insetPanel
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassSlider
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeRole
import com.example.core.platform.PlatformKeepAndroidOpenCard
import com.example.core.platform.PlatformShizukuUpdaterSection
import com.example.core.platform.PlatformWebBrowserContent
import com.example.core.platform.fmt
import com.example.core.platform.platformAddDaysIsoDate
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformFormatDateYmdHm
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.uikit.LanguageSelectorCard
import com.example.data.prefs.ExpressiveThemeId
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController

@Composable
fun TripEditorModal(
    controller: TravelPlannerController,
    isEditExisting: Boolean,
    onFromEarlierTrip: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val existing = if (isEditExisting) state.activePlan else null
    val effectiveLang = AppLanguage.resolveEffective(strings.language)
    val defaultHomeStation = when (effectiveLang) {
        AppLanguage.JA -> "東京駅"
        AppLanguage.EN -> "Tokyo Station"
        AppLanguage.ZH_CN -> "东京站"
        AppLanguage.ZH_TW -> "東京車站"
        AppLanguage.KO -> "도쿄역"
        AppLanguage.ES -> "Estación de Tokio"
        AppLanguage.FR -> "Gare de Tokyo"
        AppLanguage.DE -> "Bahnhof Tokio"
        AppLanguage.PT -> "Estação de Tóquio"
        else -> "Tokyo Station"
    }
    val defaultTransportMode = when (effectiveLang) {
        AppLanguage.JA -> "新幹線・車"
        AppLanguage.EN -> "Rail & Car"
        AppLanguage.ZH_CN -> "高铁·自驾"
        AppLanguage.ZH_TW -> "高鐵·自駕"
        AppLanguage.KO -> "열차·자동차"
        AppLanguage.ES -> "Tren y Coche"
        AppLanguage.FR -> "Train & Voiture"
        AppLanguage.DE -> "Bahn & Auto"
        AppLanguage.PT -> "Trem e Carro"
        else -> "Rail & Car"
    }

    val formKey = existing?.id ?: if (isEditExisting) -1 else 0
    var title by remember(formKey) { mutableStateOf(existing?.title ?: "") }
    var destination by remember(formKey) { mutableStateOf(existing?.destinations ?: "") }
    var days by remember(formKey) { mutableStateOf(existing?.days ?: strings.services.defaultPlanDays) }
    var transport by remember(formKey) {
        mutableStateOf(existing?.transport ?: defaultTransportMode)
    }
    var accommodation by remember(formKey) { mutableStateOf(existing?.accommodation ?: "") }
    var status by remember(formKey) { mutableStateOf(existing?.reservationStatus ?: "計画中") }
    var startDate by remember(formKey) { mutableStateOf(existing?.startDateString ?: platformAddDaysIsoDate(14)) }
    var homeLocation by remember(formKey) {
        mutableStateOf(existing?.homeLocation ?: defaultHomeStation)
    }
    var memo by remember(formKey) { mutableStateOf(existing?.memo ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }

    if (showDeleteConfirm && existing != null) {
        ExpressiveConfirmDialog(
            onDismissRequest = { showDeleteConfirm = false },
            emoji = "warn_amber",
            accentColor = tokens.dangerColor,
            title = { Text(strings.home.deletePlanDialogTitle) },
            text = {
                Text(strings.home.deletePlanDialogBodyFmt.fmt(existing.title))
            },
            confirmButton = {
                ExpressiveGradientButton(
                    text = strings.home.deleteConfirmBtn,
                    gradientColors = listOf(tokens.dangerColor, tokens.warningColor),
                    onClick = {
                        showDeleteConfirm = false
                        controller.deleteTravelPlan(existing)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("confirm_delete_trip_button")
                )
            },
            dismissButton = {
                ExpressiveTonalButton(
                    text = strings.cancel,
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.testTag("cancel_delete_trip_button")
                )
            }
        )
    }

    ExpressiveDialogShell(
        title = if (isEditExisting) strings.modals.tripEditTitle else strings.modals.tripNewTitle,
        subtitle = strings.modals.tripSub,
        emoji = "travel_plane",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isEditExisting && state.plans.isNotEmpty()) {
                ExpressiveTonalButton(
                    text = "前の旅行から作る", icon = Icons.Default.ContentCopy, onClick = onFromEarlierTrip,
                    modifier = Modifier.fillMaxWidth().testTag("trip_from_earlier")
                )
            }
            ExpressiveGlassTextField(value = title, onValueChange = { title = it }, label = { Text(strings.modals.tripTitleHint) }, modifier = Modifier.fillMaxWidth())
            ExpressiveGlassTextField(value = destination, onValueChange = { destination = it }, label = { Text(strings.modals.tripDestHint) }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveGlassTextField(value = days, onValueChange = { days = it }, label = { Text(strings.modals.tripDaysHint) }, modifier = Modifier.weight(1f))
                ExpressiveGlassTextField(value = startDate, onValueChange = { startDate = it }, label = { Text(strings.modals.tripStartHint) }, modifier = Modifier.weight(1f).testTag("trip_start"))
            }
            DateSays(startDate)
            ExpressiveTonalButton(
                text = "カレンダーで選ぶ", icon = Icons.Default.Event, onClick = { showCalendar = true }, modifier = Modifier.fillMaxWidth().testTag("trip_calendar_open")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveGlassTextField(value = transport, onValueChange = { transport = it }, label = { Text(strings.modals.tripTransportHint) }, modifier = Modifier.weight(1f))
                ExpressiveGlassTextField(value = homeLocation, onValueChange = { homeLocation = it }, label = { Text(strings.modals.tripHomeHint) }, modifier = Modifier.weight(1f))
            }
            ExpressiveGlassTextField(value = accommodation, onValueChange = { accommodation = it }, label = { Text(strings.modals.tripLodgingHint) }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("予約済み", "検討中", "計画中").forEach { st ->
                    ExpressiveBadgeChip(
                        text = strings.localizeReservationStatus(st),
                        selected = status == st,
                        onClick = { status = st }
                    )
                }
            }
            ExpressiveGlassTextField(value = memo, onValueChange = { memo = it }, label = { Text(strings.itinerary.noteInputHint) }, modifier = Modifier.fillMaxWidth())

            ExpressiveGradientButton(
                text = strings.modals.tripSaveBtn,
                icon = Icons.Default.Check,
                onClick = {
                    if (existing != null) {
                        controller.updateTravelPlan(
                            existing.copy(
                                title = title.ifBlank { existing.title },
                                destinations = destination,
                                days = days,
                                transport = transport,
                                accommodation = accommodation,
                                reservationStatus = status,
                                startDateString = startDate,
                                homeLocation = homeLocation,
                                memo = memo
                            )
                        )
                    } else {
                        controller.createTravelPlan(title, destination, days, transport, accommodation, status, startDate, homeLocation, memo)
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (showCalendar) {
                TripCalendarDialog(TripDates.tidy(startDate), days, { iso, length ->
                    startDate = iso
                    days = TripDates.lengthLabel(length, strings.language)
                }) { showCalendar = false }
            }

            if (existing != null) {
                ExpressiveTonalButton(
                    text = strings.home.deletePlanBtn,
                    icon = Icons.Default.Delete,
                    tint = tokens.dangerColor,
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth().testTag("delete_trip_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettingsModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val googleAuth by controller.googleAuthState.collectAsState()
    val activeGroup by controller.activeFamilyGroup.collectAsState()
    val isCloudBackupBusy by controller.isCloudBackupBusy.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    val prefs = state.prefs
    var shioriTitle by remember(prefs.shioriCustomTitle) { mutableStateOf(prefs.shioriCustomTitle) }

    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccId by remember { mutableStateOf<String?>(null) }
    var accName by remember { mutableStateOf("") }
    var accRole by remember { mutableStateOf("パパ") }
    var accAvatar by remember { mutableStateOf(CustomGlyphId.AVATAR_FOX.key) }
    var accPrefs by remember { mutableStateOf("") }
    var accPin by remember { mutableStateOf("") }

    val lastBackupText = remember(prefs.lastCloudBackupAt, strings.language) {
        if (prefs.lastCloudBackupAt > 0L) {
            platformFormatDateYmdHm(prefs.lastCloudBackupAt)
        } else {
            strings.collab.neverBackedUp
        }
    }

    ExpressiveDialogShell(
        title = strings.settingsTitle,
        subtitle = strings.settingsSubtitle,
        emoji = "settings",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LanguageSelectorCard(
                selectedCode = prefs.appLanguageCode,
                onSelectLanguage = { controller.setAppLanguage(it) }
            )

            UiStyleCard(prefs = prefs, controller = controller)

            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "globe", size = 20.dp)
                    Text(strings.modals.settingsBrowserTitle, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.modals.settingsExternalBrowserLabel, style = MaterialTheme.typography.titleSmall)
                        Text(strings.modals.settingsExternalBrowserSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ExpressiveGlassSwitch(
                        checked = prefs.disableInAppBrowser,
                        onCheckedChange = { controller.setDisableInAppBrowser(it) },
                        modifier = Modifier.testTag("setting_disable_inapp_browser")
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.openExternalBrowser, style = MaterialTheme.typography.titleSmall)
                        Text(strings.modals.browserOpenExternalBtn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ExpressiveGlassSwitch(
                        checked = prefs.useDefaultExternalBrowser,
                        onCheckedChange = { controller.setUseDefaultExternalBrowser(it) },
                        modifier = Modifier.testTag("setting_use_external_browser")
                    )
                }
            }

            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "sparkles", size = 20.dp)
                    Text(strings.modals.settingsThemeSectionTitle, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.modals.settingsHapticsLabel, modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                    ExpressiveGlassSwitch(
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { controller.setHapticsEnabled(it) },
                        modifier = Modifier.testTag("setting_haptics_enabled")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.modals.settingsFlowBgLabel, modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                    ExpressiveGlassSwitch(
                        checked = prefs.flowingGradientsEnabled,
                        onCheckedChange = { controller.setFlowingGradients(it, prefs.gradientFlowSpeed) },
                        modifier = Modifier.testTag("setting_flowing_gradient")
                    )
                }
                if (prefs.flowingGradientsEnabled) {
                    Text(strings.modals.settingsGradientSpeedFmt.fmt(prefs.gradientFlowSpeed), style = MaterialTheme.typography.bodySmall)
                    ExpressiveGlassSlider(
                        value = prefs.gradientFlowSpeed,
                        onValueChange = { controller.setFlowingGradients(true, it) },
                        valueRange = 0.4f..2.5f
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.darkGlassLabel, modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                    ExpressiveGlassSwitch(checked = prefs.isDarkMode, onCheckedChange = { controller.setDarkMode(it) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.modals.settingsOledLabel, modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                    ExpressiveGlassSwitch(checked = prefs.oledBlack, onCheckedChange = { controller.setOledBlack(it) })
                }
                Text(strings.modals.settingsFontScaleFmt.fmt(prefs.fontScale), style = MaterialTheme.typography.titleSmall)
                ExpressiveGlassSlider(
                    value = prefs.fontScale,
                    onValueChange = { controller.setFontScale(it) },
                    valueRange = 0.85f..1.35f
                )
            }

            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomGlyphIcon(glyph = "avatar_family", size = 22.dp)
                        Text(strings.modals.settingsAccountTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    ExpressiveTonalButton(
                        text = if (showAccountEditor) strings.close else strings.collab.manageAddBtn,
                        icon = Icons.Default.Add,
                        onClick = {
                            if (showAccountEditor) {
                                showAccountEditor = false
                            } else {
                                editingAccId = null
                                accName = ""
                                accRole = "家族"
                                accAvatar = CustomGlyphId.AVATAR_FOX.key
                                accPrefs = ""
                                accPin = ""
                                showAccountEditor = true
                            }
                        },
                        modifier = Modifier.testTag("add_local_account_button")
                    )
                }
                Spacer(Modifier.height(8.dp))

                state.accounts.forEach { acc ->
                    val isActive = acc.id == prefs.selectedAccountId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .insetPanel(styleShape(16.dp), if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), onClick = { controller.switchActiveAccount(acc.id) })
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            CustomGlyphIcon(glyph = acc.avatarEmoji, size = 24.dp)
                            Column {
                                Text(acc.username, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${strings.localizeRole(acc.familyRole)}${if (acc.preferences.isNotBlank()) " ｜ ${acc.preferences}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isActive) {
                                ExpressiveBadgeChip(strings.home.liveProgressOn, color = tokens.successColor, selected = true)
                            }
                            ExpressiveGlassIconButton(
                                onClick = {
                                    editingAccId = acc.id
                                    accName = acc.username
                                    accRole = acc.familyRole
                                    accAvatar = CustomGlyphs.normalizeKey(acc.avatarEmoji)
                                    accPrefs = acc.preferences
                                    accPin = acc.pinCode
                                    showAccountEditor = true
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = strings.home.editPlanDesc)
                            }
                            if (state.accounts.size > 1) {
                                ExpressiveGlassIconButton(
                                    onClick = { controller.deleteLocalAccount(acc.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.modals.settingsDeleteDesc, tint = tokens.dangerColor)
                                }
                            }
                        }
                    }
                }

                if (showAccountEditor) {
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGlassTextField(
                        value = accName,
                        onValueChange = { accName = it },
                        label = { Text(strings.modals.settingsNewNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("パパ", "ママ", "子ども", "祖父母", "家族").forEach { r ->
                            ExpressiveBadgeChip(strings.localizeRole(r), selected = accRole == r, onClick = { accRole = r })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CustomGlyphs.avatarKeys.forEach { key ->
                            val picked = accAvatar == key
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .insetPanel(CircleShape, if (picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), onClick = { accAvatar = key }),
                                contentAlignment = Alignment.Center
                            ) {
                                CustomGlyphIcon(glyph = key, size = 24.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGlassTextField(
                            value = accPrefs,
                            onValueChange = { accPrefs = it },
                            label = { Text(strings.modals.settingsBioHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        ExpressiveGlassTextField(
                            value = accPin,
                            onValueChange = { accPin = it.take(8) },
                            label = { Text("PIN") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = if (editingAccId != null) strings.save else strings.modals.settingsAddAccountBtn,
                        icon = Icons.Default.Check,
                        onClick = {
                            controller.addOrUpdateAccount(
                                id = editingAccId,
                                username = accName,
                                familyRole = accRole,
                                avatar = accAvatar,
                                preferences = accPrefs,
                                isAdmin = editingAccId == "main_user",
                                pinCode = accPin,
                                colorHex = "#6366F1"
                            )
                            showAccountEditor = false
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_account_button")
                    )
                }

                Spacer(Modifier.height(10.dp))
                if (googleAuth.isSignedIn) {
                    Text(
                        text = "${strings.collab.badgeSignedIn}: ${googleAuth.displayName.ifBlank { googleAuth.email }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.successColor
                    )
                    val code = activeGroup?.inviteCode ?: prefs.activeFamilyGroupCode
                    if (code.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        ExpressiveActionChip(strings.collab.famCodeLabelFmt.fmt(code), selected = true, onClick = {
                            platformCopyToClipboard("FAM", code)
                            controller.showToast(strings.collab.toastCopiedCodeFmt.fmt(code))
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveTonalButton(
                        text = strings.collab.signOutDesc,
                        tint = tokens.dangerColor,
                        onClick = { controller.signOutFromGoogle() },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = strings.collab.famGroupSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = if (googleAuth.isBusy) strings.collab.cloudBusy else strings.modals.settingsSignInBtn,
                        icon = Icons.Default.AccountCircle,
                        enabled = !googleAuth.isBusy,
                        onClick = { controller.requestGoogleSignIn() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_google_signin")
                    )
                }
            }

            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "weather_cloud", size = 20.dp)
                    Text(strings.collab.fullBackupTitle, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.collab.autoSaveToggleLabel, style = MaterialTheme.typography.titleSmall)
                        Text(strings.collab.lastBackupFmt.fmt(lastBackupText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ExpressiveGlassSwitch(
                        checked = prefs.fullCloudAutoSaveEnabled,
                        onCheckedChange = { controller.setFullCloudAutoSaveEnabled(it) },
                        modifier = Modifier.testTag("setting_full_cloud_autosave")
                    )
                }
                if (isCloudBackupBusy) {
                    ExpressiveLoadingPulse(strings.collab.cloudCommunicating)
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = strings.collab.backupNowBtn,
                        icon = Icons.Default.Backup,
                        enabled = !isCloudBackupBusy,
                        onClick = { controller.backupAllToCloudNow() }
                    )
                    ExpressiveTonalButton(
                        text = strings.collab.restoreNowBtn,
                        icon = Icons.Default.CloudDownload,
                        onClick = { controller.restoreAllFromCloudNow() }
                    )
                }
            }

            SavedCopiesCard(controller)

            LiquidGlassCard(cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = "Android Auto", tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(strings.extra.carScreenTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                strings.extra.carDriveHudSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpressiveBadgeChip(strings.extra.collabExtensionActive, glyph = "check_green", color = tokens.successColor, selected = true)
                }
            }

            PlatformShizukuUpdaterSection(controller = controller)

            PlatformKeepAndroidOpenCard(onShowToast = { controller.showToast(it) })

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "palette", size = 20.dp)
                Text(strings.onboardingThemeTitle, style = MaterialTheme.typography.titleMedium)
            }
            ExpressiveThemeId.entries.forEach { id ->
                val selected = id == prefs.themeId
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    strong = selected,
                    glowAccent = selected,
                    onClick = { controller.setTheme(id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(CatalogTranslations.localizedThemeName(id, strings.language), style = MaterialTheme.typography.titleMedium)
                            Text(CatalogTranslations.localizedThemeTagline(id, strings.language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) ExpressiveBadgeChip(strings.home.liveProgressOn, selected = true)
                    }
                }
            }

            ExpressiveGlassTextField(
                value = shioriTitle,
                onValueChange = { shioriTitle = it },
                label = { Text(strings.extra.modalShioriTitlePlaceholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            ExpressiveGradientButton(
                text = strings.save,
                onClick = {
                    controller.updateShioriConfig(prefs.shioriTemplateId, prefs.shioriThemeColor, shioriTitle, prefs.shioriStickersCsv)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatureCatalogModal(
    onNavigateTab: (MainTab) -> Unit,
    onOpenModal: (ModalFeature) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var filter by remember { mutableStateOf("") }
    val currentNavigateTab by rememberUpdatedState(onNavigateTab)
    val currentOpenModal by rememberUpdatedState(onOpenModal)

    data class QuickEntry(val glyph: String, val label: String, val category: String, val onClick: () -> Unit)
    val entries = remember(strings) {
        listOf(
            QuickEntry("home", "${strings.tabHome} · ${strings.home.weatherTitle}", strings.tabHomeShort, { currentNavigateTab(MainTab.HOME) }),
            QuickEntry("calendar", "${strings.itinerary.subTabTimeline} · ${strings.itinerary.undoBtn}/${strings.itinerary.redoBtn}", strings.tabItineraryShort, { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("travel_shinkansen", strings.extra.itSubShinkansen, strings.tabItineraryShort, { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("travel_park", strings.extra.itSubAttractions, strings.tabItineraryShort, { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("map", strings.toolsGames.mapTitle, strings.extra.homeToolMapLabel, { currentOpenModal(ModalFeature.InteractiveMap) }),
            QuickEntry("travel_taxi", strings.toolsGames.taxiTitle, strings.extra.homeToolTaxiLabel, { currentOpenModal(ModalFeature.TaxiDispatch) }),
            QuickEntry("travel_car", strings.toolsGames.hudTitle, strings.extra.homeToolHudLabel, { currentOpenModal(ModalFeature.DriverHud) }),
            QuickEntry("shield", strings.toolsGames.crowdTitle, strings.tabCareShort, { currentOpenModal(ModalFeature.CrowdGuardian) }),
            QuickEntry("shield", "${strings.care.onsenTitle} · ${strings.care.triageTitle}", strings.tabCareShort, { currentNavigateTab(MainTab.CARE) }),
            QuickEntry("food_bento", "${strings.food.mealPlanTitle} · ${strings.food.localGourmetTitle}", strings.tabFoodGoodsShort, { currentNavigateTab(MainTab.FOOD_GOODS) }),
            QuickEntry("backpack", strings.extra.foodSubPacking, strings.tabFoodGoodsShort, { currentNavigateTab(MainTab.FOOD_GOODS) }),
            QuickEntry("wallet", "${strings.wallet.budgetSummaryTitle} · ${strings.wallet.splitBillTitle}", strings.tabWalletLogShort, { currentNavigateTab(MainTab.WALLET_LOG) }),
            QuickEntry("weather_cloud", strings.collab.famGroupTitle, strings.tabCollabToolsShort, { currentNavigateTab(MainTab.COLLAB_TOOLS) }),
            QuickEntry("compass", com.example.core.i18n.SaidText.say("今日モード（大きく表示）", strings.language), com.example.core.i18n.SaidText.say("旅行中だけ使えます", strings.language), { currentOpenModal(ModalFeature.TodayMode) }),
            QuickEntry("camera", com.example.core.i18n.SaidText.say("旅の振り返り", strings.language), strings.tabWalletLogShort, { currentOpenModal(ModalFeature.TripRecap) }),
            QuickEntry("travel_hotel", strings.extra.webRoomsTitle, strings.tabCollabToolsShort, { currentOpenModal(ModalFeature.RoomManager) }),
            QuickEntry("sync", strings.modals.btTitle, strings.tabCollabToolsShort, { currentOpenModal(ModalFeature.BluetoothAndShare) }),
            QuickEntry("printer", strings.modals.shioriStudioTitle, strings.extra.homeToolShioriLabel, { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) }),
            QuickEntry("code_spark", strings.aiShioriCardTitle, strings.extra.homeToolAiCodeLabel, { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = true)) }),
            QuickEntry("sparkles", strings.aiTitle, strings.tabAiConciergeShort, { currentNavigateTab(MainTab.AI_CONCIERGE) }),
            QuickEntry("vr_goggles", strings.toolsGames.vrTitle, strings.home.tileVrTitle, { currentOpenModal(ModalFeature.VrPanorama) }),
            QuickEntry("headphones", strings.toolsGames.wikiTitle, strings.extra.homeToolWikiLabel, { currentOpenModal(ModalFeature.WikipediaAudioGuide) }),
            QuickEntry("telescope", strings.toolsGames.astroTitle, strings.home.tileAstroTitle, { currentOpenModal(ModalFeature.TelemetryAstronomy) }),
            QuickEntry("gamepad", strings.toolsGames.gamesHubTitle, strings.extra.homeToolGamesLabel, { currentOpenModal(ModalFeature.MiniGamesHub) }),
            QuickEntry("settings", com.example.core.i18n.SaidText.say("実機チェック", strings.language), com.example.core.i18n.SaidText.say("動きを順に確かめる", strings.language), { currentOpenModal(ModalFeature.DeviceCheck) }),
            QuickEntry("settings", strings.settingsTitle, strings.openSettings, { currentOpenModal(ModalFeature.ThemeSettings) })
        )
    }

    val filtered = entries.filter { filter.isBlank() || it.label.contains(filter, true) || it.category.contains(filter, true) }

    ExpressiveDialogShell(
        title = strings.modals.catalogTitle,
        subtitle = strings.modals.catalogSub,
        emoji = "puzzle",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveGlassTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(strings.modals.cmdSearchHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            filtered.forEach { item ->
                LiquidGlassCard(cornerRadius = 20.dp, onClick = item.onClick) {
                    // The name keeps room for its words; where there is too little, the group goes below it.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).widthIn(min = 160.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CustomGlyphIcon(glyph = item.glyph, size = 20.dp)
                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                        }
                        ExpressiveBadgeChip(item.category)
                    }
                }
            }
        }
    }
}

private fun isAllowedBrowserUrl(rawUrl: String): Boolean {
    val normalized = rawUrl.trim().lowercase()
    return normalized.startsWith("https://") || normalized.startsWith("http://")
}

@Composable
fun InAppBrowserModal(
    title: String,
    url: String,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isSafeUrl = remember(url) { isAllowedBrowserUrl(url) }

    ExpressiveDialogShell(
        title = title,
        subtitle = url,
        emoji = "globe",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isSafeUrl) {
                ExpressiveTonalButton(
                    text = strings.modals.browserOpenExternalBtn,
                    icon = Icons.Default.OpenInBrowser,
                    onClick = {
                        platformOpenExternalUrl(url)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!isSafeUrl) {
                Text(
                    text = strings.modals.browserFallbackMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                PlatformWebBrowserContent(
                    url = url,
                    fallbackMessage = strings.modals.browserFallbackMsg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp)
                        .clip(styleShape(22.dp))
                )
            }
        }
    }
}
