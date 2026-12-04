package com.example.ui.features

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.bcp47Locale
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeRole
import com.example.core.uikit.LanguageSelectorCard
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.ExternalBrowserHelper
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TripEditorModal(
    viewModel: TravelViewModel,
    isEditExisting: Boolean,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
    var startDate by remember(formKey) { mutableStateOf(existing?.startDateString ?: java.time.LocalDate.now().plusDays(14).toString()) }
    var homeLocation by remember(formKey) {
        mutableStateOf(existing?.homeLocation ?: defaultHomeStation)
    }
    var memo by remember(formKey) { mutableStateOf(existing?.memo ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { CustomGlyphIcon(glyph = "warn_amber", size = 28.dp) },
            title = { Text(strings.home.deletePlanDialogTitle) },
            text = {
                Text(strings.home.deletePlanDialogBodyFmt.format(existing.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteTravelPlan(existing)
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = tokens.dangerColor),
                    modifier = Modifier.testTag("confirm_delete_trip_button")
                ) {
                    Text(strings.home.deleteConfirmBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.testTag("cancel_delete_trip_button")
                ) {
                    Text(strings.cancel)
                }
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
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.modals.tripTitleHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text(strings.modals.tripDestHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = days, onValueChange = { days = it }, label = { Text(strings.modals.tripDaysHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text(strings.modals.tripStartHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = transport, onValueChange = { transport = it }, label = { Text(strings.modals.tripTransportHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(value = homeLocation, onValueChange = { homeLocation = it }, label = { Text(strings.modals.tripHomeHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = accommodation, onValueChange = { accommodation = it }, label = { Text(strings.modals.tripLodgingHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("予約済み", "検討中", "計画中").forEach { st ->
                    ExpressiveBadgeChip(
                        text = strings.localizeReservationStatus(st),
                        selected = status == st,
                        onClick = { status = st }
                    )
                }
            }
            OutlinedTextField(value = memo, onValueChange = { memo = it }, label = { Text(strings.itinerary.noteInputHint) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())

            ExpressiveGradientButton(
                text = strings.modals.tripSaveBtn,
                icon = Icons.Default.Check,
                onClick = {
                    if (existing != null) {
                        viewModel.updateTravelPlan(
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
                        viewModel.createTravelPlan(title, destination, days, transport, accommodation, status, startDate, homeLocation, memo)
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )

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
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val googleAuth by viewModel.googleAuthState.collectAsStateWithLifecycle()
    val activeGroup by viewModel.activeFamilyGroup.collectAsStateWithLifecycle()
    val isCloudBackupBusy by viewModel.isCloudBackupBusy.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val prefs = state.prefs
    var shioriTitle by remember(prefs.shioriCustomTitle) { mutableStateOf(prefs.shioriCustomTitle) }

    // Account editor states
    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccId by remember { mutableStateOf<String?>(null) }
    var accName by remember { mutableStateOf("") }
    var accRole by remember { mutableStateOf("パパ") }
    var accAvatar by remember { mutableStateOf(CustomGlyphId.AVATAR_FOX.key) }
    var accPrefs by remember { mutableStateOf("") }
    var accPin by remember { mutableStateOf("") }

    val locale = strings.bcp47Locale()
    val lastBackupText = remember(prefs.lastCloudBackupAt, strings.language) {
        if (prefs.lastCloudBackupAt > 0L) {
            SimpleDateFormat("yyyy/MM/dd HH:mm", locale).format(Date(prefs.lastCloudBackupAt))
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
            // 0. Global Multi-Language Selector
            LanguageSelectorCard(
                selectedCode = prefs.appLanguageCode,
                onSelectLanguage = { viewModel.setAppLanguage(it) }
            )

            // 1. Browser & External Link Settings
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
                    Switch(
                        checked = prefs.disableInAppBrowser,
                        onCheckedChange = { viewModel.setDisableInAppBrowser(it) },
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
                    Switch(
                        checked = prefs.useDefaultExternalBrowser,
                        onCheckedChange = { viewModel.setUseDefaultExternalBrowser(it) },
                        modifier = Modifier.testTag("setting_use_external_browser")
                    )
                }
            }

            // 2. Flowing Gradients, Display & Haptics Settings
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
                    Text(strings.modals.settingsHapticsLabel, style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { viewModel.setHapticsEnabled(it) },
                        modifier = Modifier.testTag("setting_haptics_enabled")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.modals.settingsFlowBgLabel, style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = prefs.flowingGradientsEnabled,
                        onCheckedChange = { viewModel.setFlowingGradients(it, prefs.gradientFlowSpeed) },
                        modifier = Modifier.testTag("setting_flowing_gradient")
                    )
                }
                if (prefs.flowingGradientsEnabled) {
                    Text(strings.modals.settingsGradientSpeedFmt.format(prefs.gradientFlowSpeed), style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.gradientFlowSpeed,
                        onValueChange = { viewModel.setFlowingGradients(true, it) },
                        valueRange = 0.4f..2.5f
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.darkGlassLabel, style = MaterialTheme.typography.titleSmall)
                    Switch(checked = prefs.isDarkMode, onCheckedChange = { viewModel.setDarkMode(it) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.modals.settingsOledLabel, style = MaterialTheme.typography.titleSmall)
                    Switch(checked = prefs.oledBlack, onCheckedChange = { viewModel.setOledBlack(it) })
                }
                Text(strings.modals.settingsFontScaleFmt.format(prefs.fontScale), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.fontScale,
                    onValueChange = { viewModel.setFontScale(it) },
                    valueRange = 0.85f..1.35f
                )
            }

            // 3. Strengthened Multi-Account System + Google Sign-In
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                            )
                            .clickable { viewModel.switchActiveAccount(acc.id) }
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
                            IconButton(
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
                                IconButton(
                                    onClick = { viewModel.deleteLocalAccount(acc.id) },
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
                    OutlinedTextField(
                        value = accName,
                        onValueChange = { accName = it },
                        label = { Text(strings.modals.settingsNewNameHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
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
                                    .clip(CircleShape)
                                    .background(
                                        if (picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                    )
                                    .clickable { accAvatar = key },
                                contentAlignment = Alignment.Center
                            ) {
                                CustomGlyphIcon(glyph = key, size = 24.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = accPrefs,
                            onValueChange = { accPrefs = it },
                            label = { Text(strings.modals.settingsBioHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = accPin,
                            onValueChange = { accPin = it.take(8) },
                            label = { Text("PIN") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = if (editingAccId != null) strings.save else strings.modals.settingsAddAccountBtn,
                        icon = Icons.Default.Check,
                        onClick = {
                            viewModel.addOrUpdateAccount(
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
                        ExpressiveBadgeChip(strings.collab.famCodeLabelFmt.format(code), selected = true, onClick = {
                            ClipboardUtils.copyText(context, "FAM", code)
                            viewModel.showToast(strings.collab.toastCopiedCodeFmt.format(code))
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveTonalButton(
                        text = strings.collab.signOutDesc,
                        tint = tokens.dangerColor,
                        onClick = { viewModel.signOutFromGoogle() },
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
                        onClick = { viewModel.signInWithGoogle(context) },
                        modifier = Modifier.fillMaxWidth().testTag("settings_google_signin")
                    )
                }
            }

            // 4. Full Data Cloud Auto-Save & Restore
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
                        Text(strings.collab.lastBackupFmt.format(lastBackupText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.fullCloudAutoSaveEnabled,
                        onCheckedChange = { viewModel.setFullCloudAutoSaveEnabled(it) },
                        modifier = Modifier.testTag("setting_full_cloud_autosave")
                    )
                }
                if (isCloudBackupBusy) {
                    ExpressiveLoadingPulse(strings.collab.cloudCommunicating)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = strings.collab.backupNowBtn,
                        icon = Icons.Default.Backup,
                        enabled = !isCloudBackupBusy,
                        onClick = { viewModel.backupAllToCloudNow() },
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveTonalButton(
                        text = strings.collab.restoreNowBtn,
                        icon = Icons.Default.CloudDownload,
                        onClick = { viewModel.restoreAllFromCloudNow() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 5. Official Android Auto Status Card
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

            // 5.5 Shizuku Integration & Shizuku-Only In-App Updater
            ShizukuUpdaterCard(viewModel = viewModel)

            // 5.6 Keep Android Open Campaign Card
            KeepAndroidOpenCard(onShowToast = { viewModel.showToast(it) })

            // 6. Color Theme Selection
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
                    onClick = { viewModel.setTheme(id) }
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

            // 7. Shiori Title Customization
            OutlinedTextField(
                value = shioriTitle,
                onValueChange = { shioriTitle = it },
                label = { Text(strings.extra.modalShioriTitlePlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            ExpressiveGradientButton(
                text = strings.save,
                onClick = {
                    viewModel.updateShioriConfig(prefs.shioriTemplateId, prefs.shioriThemeColor, shioriTitle, prefs.shioriStickersCsv)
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
            QuickEntry("sync", strings.modals.btTitle, strings.tabCollabToolsShort, { currentOpenModal(ModalFeature.BluetoothAndShare) }),
            QuickEntry("printer", strings.modals.shioriStudioTitle, strings.extra.homeToolShioriLabel, { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) }),
            QuickEntry("code_spark", strings.aiShioriCardTitle, strings.extra.homeToolAiCodeLabel, { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = true)) }),
            QuickEntry("sparkles", strings.aiTitle, strings.tabAiConciergeShort, { currentNavigateTab(MainTab.AI_CONCIERGE) }),
            QuickEntry("vr_goggles", strings.toolsGames.vrTitle, strings.home.tileVrTitle, { currentOpenModal(ModalFeature.VrPanorama) }),
            QuickEntry("headphones", strings.toolsGames.wikiTitle, strings.extra.homeToolWikiLabel, { currentOpenModal(ModalFeature.WikipediaAudioGuide) }),
            QuickEntry("telescope", strings.toolsGames.astroTitle, strings.home.tileAstroTitle, { currentOpenModal(ModalFeature.TelemetryAstronomy) }),
            QuickEntry("gamepad", strings.toolsGames.gamesHubTitle, strings.extra.homeToolGamesLabel, { currentOpenModal(ModalFeature.MiniGamesHub) }),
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
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(strings.modals.cmdSearchHint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            filtered.forEach { item ->
                LiquidGlassCard(cornerRadius = 20.dp, onClick = item.onClick) {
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
                            CustomGlyphIcon(glyph = item.glyph, size = 20.dp)
                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.width(6.dp))
                        ExpressiveBadgeChip(item.category)
                    }
                }
            }
        }
    }
}

private fun isAllowedBrowserUrl(rawUrl: String): Boolean {
    val scheme = runCatching { Uri.parse(rawUrl).scheme?.lowercase(Locale.ROOT) }.getOrNull()
    return scheme == "https" || scheme == "http"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserModal(
    title: String,
    url: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isSafeUrl = remember(url) { isAllowedBrowserUrl(url) }
    var webViewError by remember(url) {
        mutableStateOf(if (isSafeUrl) null else strings.modals.browserFallbackMsg)
    }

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
                        ExternalBrowserHelper.launchSystemBrowser(context, url)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (webViewError != null) {
                Text(
                    text = "$webViewError (${strings.modals.browserFallbackMsg})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val createdWebView = remember(url) {
                    runCatching {
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.domStorageEnabled = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    return !isAllowedBrowserUrl(target)
                                }
                            }
                            loadUrl(url)
                        }
                    }.getOrElse { err ->
                        webViewError = err.localizedMessage ?: strings.services.syncErrorShort
                        null
                    }
                }
                if (createdWebView != null) {
                    AndroidView(
                        factory = { createdWebView },
                        onRelease = { webView ->
                            runCatching {
                                webView.stopLoading()
                                webView.destroy()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                }
            }
        }
    }
}
