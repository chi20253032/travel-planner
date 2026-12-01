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
import com.example.core.i18n.LocalAppStrings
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
    val existing = if (isEditExisting) state.activePlan else null

    val formKey = existing?.id ?: if (isEditExisting) -1 else 0
    var title by remember(formKey) { mutableStateOf(existing?.title ?: "") }
    var destination by remember(formKey) { mutableStateOf(existing?.destinations ?: "") }
    var days by remember(formKey) { mutableStateOf(existing?.days ?: "1泊2日") }
    var transport by remember(formKey) { mutableStateOf(existing?.transport ?: "新幹線・車") }
    var accommodation by remember(formKey) { mutableStateOf(existing?.accommodation ?: "") }
    var status by remember(formKey) { mutableStateOf(existing?.reservationStatus ?: "計画中") }
    var startDate by remember(formKey) { mutableStateOf(existing?.startDateString ?: java.time.LocalDate.now().plusDays(14).toString()) }
    var homeLocation by remember(formKey) { mutableStateOf(existing?.homeLocation ?: "東京駅") }
    var memo by remember(formKey) { mutableStateOf(existing?.memo ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { CustomGlyphIcon(glyph = "warn_amber", size = 28.dp) },
            title = { Text("この旅行プランを削除しますか？") },
            text = {
                Text("「${existing.title}」と、それに紐づくタイムライン・持ち物・予算・メモが削除されます。この操作は取り消せません。")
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
                    Text("削除を実行")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.testTag("cancel_delete_trip_button")
                ) {
                    Text("キャンセル")
                }
            }
        )
    }

    ExpressiveDialogShell(
        title = if (isEditExisting) "旅行プランを編集" else "新しい家族旅行を作成",
        subtitle = "ローカルDB & 家族グループへ自動反映",
        emoji = "travel_plane",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("旅行タイトル") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text("目的地") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = days, onValueChange = { days = it }, label = { Text("日程 (例: 1泊2日)") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("出発日 (yyyy-MM-dd)") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = transport, onValueChange = { transport = it }, label = { Text("移動手段") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(value = homeLocation, onValueChange = { homeLocation = it }, label = { Text("自宅最寄(天気用)") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = accommodation, onValueChange = { accommodation = it }, label = { Text("宿泊先") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("予約済み", "検討中", "計画中").forEach { st ->
                    ExpressiveBadgeChip(st, selected = status == st, onClick = { status = st })
                }
            }
            OutlinedTextField(value = memo, onValueChange = { memo = it }, label = { Text("メモ") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())

            ExpressiveGradientButton(
                text = if (isEditExisting) "変更を保存" else "プランを作成",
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
                    text = "このプランを削除",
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

    val lastBackupText = remember(prefs.lastCloudBackupAt) {
        if (prefs.lastCloudBackupAt > 0L) {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(prefs.lastCloudBackupAt))
        } else {
            "未保存"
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
                    Text("ブラウザ・リンク動作設定", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("アプリ内ブラウザを無効化", style = MaterialTheme.typography.titleSmall)
                        Text("WebViewを使わず直接リンクを外部へ委譲", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text("標準ブラウザを使用する", style = MaterialTheme.typography.titleSmall)
                        Text("ChromeなどOS設定の標準ブラウザで快適に開く", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Text("流れるグラデーション・表示・振動", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("触覚バイブレーション (Haptics)", style = MaterialTheme.typography.titleSmall)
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
                    Text("シームレス流れるグラデーション有効", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = prefs.flowingGradientsEnabled,
                        onCheckedChange = { viewModel.setFlowingGradients(it, prefs.gradientFlowSpeed) },
                        modifier = Modifier.testTag("setting_flowing_gradient")
                    )
                }
                if (prefs.flowingGradientsEnabled) {
                    Text("グラデーション流動スピード: ${"%.1f".format(prefs.gradientFlowSpeed)}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = prefs.gradientFlowSpeed,
                        onValueChange = { viewModel.setFlowingGradients(true, it) },
                        valueRange = 0.4f..2.5f
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ダークガラスモード", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = prefs.isDarkMode, onCheckedChange = { viewModel.setDarkMode(it) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("OLED ピュアブラック (省電力)", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = prefs.oledBlack, onCheckedChange = { viewModel.setOledBlack(it) })
                }
                Text("文字サイズ倍率: ${"%.2f".format(prefs.fontScale)}x", style = MaterialTheme.typography.titleSmall)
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
                        Text("家族アカウント＆Google連携", style = MaterialTheme.typography.titleMedium)
                    }
                    ExpressiveTonalButton(
                        text = if (showAccountEditor) "閉じる" else "新規追加",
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
                                    "${acc.familyRole}${if (acc.preferences.isNotBlank()) " ｜ ${acc.preferences}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isActive) {
                                ExpressiveBadgeChip("使用中", color = tokens.successColor, selected = true)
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
                                Icon(Icons.Default.Edit, contentDescription = "アカウント編集")
                            }
                            if (state.accounts.size > 1) {
                                IconButton(
                                    onClick = { viewModel.deleteLocalAccount(acc.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "アカウント削除", tint = tokens.dangerColor)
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
                        label = { Text("アカウント表示名") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("パパ", "ママ", "子ども", "祖父母", "家族").forEach { r ->
                            ExpressiveBadgeChip(r, selected = accRole == r, onClick = { accRole = r })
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
                            label = { Text("好み・メモ") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = accPin,
                            onValueChange = { accPin = it.take(8) },
                            label = { Text("PIN(任意)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = if (editingAccId != null) "アカウントを更新" else "アカウントを追加",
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
                        text = "Google認証済: ${googleAuth.displayName.ifBlank { googleAuth.email }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.successColor
                    )
                    val code = activeGroup?.inviteCode ?: prefs.activeFamilyGroupCode
                    if (code.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        ExpressiveBadgeChip("家族コード: $code", selected = true, onClick = {
                            ClipboardUtils.copyText(context, "FAMコード", code)
                            viewModel.showToast("家族コード「$code」をコピーしました")
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveTonalButton(
                        text = "Googleサインアウト",
                        tint = tokens.dangerColor,
                        onClick = { viewModel.signOutFromGoogle() },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Googleでサインインすると、FAMコード家族同期および全データのクラウド自動バックアップが有効になります。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = if (googleAuth.isBusy) "認証中..." else "Googleでサインイン",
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
                    Text("全データ クラウド自動保存", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("全データの自動バックアップ", style = MaterialTheme.typography.titleSmall)
                        Text("最終バックアップ: $lastBackupText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.fullCloudAutoSaveEnabled,
                        onCheckedChange = { viewModel.setFullCloudAutoSaveEnabled(it) },
                        modifier = Modifier.testTag("setting_full_cloud_autosave")
                    )
                }
                if (isCloudBackupBusy) {
                    ExpressiveLoadingPulse("クラウドバックアップ処理中...")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = "今すぐ全保存",
                        icon = Icons.Default.Backup,
                        enabled = !isCloudBackupBusy,
                        onClick = { viewModel.backupAllToCloudNow() },
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveTonalButton(
                        text = "クラウドから復元",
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
                            Text("Android Auto 正式対応済", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Car App Library (TravelCarAppService) により車載ディスプレイで旅程・合流地点・ナビ連携を表示します。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ExpressiveBadgeChip("対応", glyph = "check_green", color = tokens.successColor, selected = true)
                }
            }

            // 5.5 Shizuku Integration & Shizuku-Only In-App Updater
            ShizukuUpdaterCard(viewModel = viewModel)

            // 5.6 Keep Android Open Campaign Card
            KeepAndroidOpenCard(onShowToast = { viewModel.showToast(it) })

            // 6. Color Theme Selection
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomGlyphIcon(glyph = "palette", size = 20.dp)
                Text("カラーテーマ", style = MaterialTheme.typography.titleMedium)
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
                            Text(id.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(id.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) ExpressiveBadgeChip("適用中", selected = true)
                    }
                }
            }

            // 7. Shiori Title Customization
            OutlinedTextField(
                value = shioriTitle,
                onValueChange = { shioriTitle = it },
                label = { Text("LAN Webしおり カスタムタイトル") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            ExpressiveGradientButton(
                text = "しおり設定を反映",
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
    var filter by remember { mutableStateOf("") }
    val currentNavigateTab by rememberUpdatedState(onNavigateTab)
    val currentOpenModal by rememberUpdatedState(onOpenModal)

    data class QuickEntry(val glyph: String, val label: String, val category: String, val onClick: () -> Unit)
    val entries = remember {
        listOf(
            QuickEntry("home", "ホームダッシュボード・天気・為替", "基本", { currentNavigateTab(MainTab.HOME) }),
            QuickEntry("calendar", "タイムライン編集・Undo/Redo・雨天ルート", "行程", { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("travel_shinkansen", "新幹線1〜16号車 ファミリー座席表", "行程", { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("travel_park", "アトラクション身長＆ライド判定", "行程", { currentNavigateTab(MainTab.ITINERARY) }),
            QuickEntry("map", "リアルOpenStreetMap地図・周辺POI", "地図", { currentOpenModal(ModalFeature.InteractiveMap) }),
            QuickEntry("travel_taxi", "タクシー配車 (GO / Uber / DiDi / Waymo)", "移動", { currentOpenModal(ModalFeature.TaxiDispatch) }),
            QuickEntry("travel_car", "GPS実速度 車載ドライバーHUD / Android Auto", "移動", { currentOpenModal(ModalFeature.DriverHud) }),
            QuickEntry("shield", "混雑時モード（オフライン防衛・合流レーダー）", "安全", { currentOpenModal(ModalFeature.CrowdGuardian) }),
            QuickEntry("shield", "温泉(増減/種類追加削除)・小児トリアージ・水分", "安全", { currentNavigateTab(MainTab.CARE) }),
            QuickEntry("food_bento", "アレルゲン安全ガード・駅弁図鑑・出前", "食・買", { currentNavigateTab(MainTab.FOOD_GOODS) }),
            QuickEntry("backpack", "スマート持ち物リスト自動生成", "食・買", { currentNavigateTab(MainTab.FOOD_GOODS) }),
            QuickEntry("wallet", "予算・最小送金割り勘・写真・ビンゴ", "記録", { currentNavigateTab(MainTab.WALLET_LOG) }),
            QuickEntry("weather_cloud", "リアルタイム家族グループ・クラウド自動保存", "共有", { currentNavigateTab(MainTab.COLLAB_TOOLS) }),
            QuickEntry("sync", "Bluetooth同期・複数プラン共有コード", "共有", { currentOpenModal(ModalFeature.BluetoothAndShare) }),
            QuickEntry("printer", "しおり印刷・PDF製本スタジオ (6テンプレート・省インク)", "製本", { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) }),
            QuickEntry("code_spark", "AIコードしおり工房 (GeminiがHTML/CSS/SVGを記述)", "AI製本", { currentOpenModal(ModalFeature.ShioriStudio(initialAiMode = true)) }),
            QuickEntry("sparkles", "Gemini AIコンシェルジュ (最新モデル対応)", "AI", { currentNavigateTab(MainTab.AI_CONCIERGE) }),
            QuickEntry("vr_goggles", "ジャイロ360° VRパノラマ", "体験", { currentOpenModal(ModalFeature.VrPanorama) }),
            QuickEntry("headphones", "Wikipedia豆知識＆TTS音声ツアー", "体験", { currentOpenModal(ModalFeature.WikipediaAudioGuide) }),
            QuickEntry("telescope", "OS実機診断・月齢・星空モニター", "計測", { currentOpenModal(ModalFeature.TelemetryAstronomy) }),
            QuickEntry("gamepad", "ミニゲームハブ (Bedwars等)", "遊び", { currentOpenModal(ModalFeature.MiniGamesHub) }),
            QuickEntry("settings", "設定 (バイブ・アカウント・全保存・Android Auto)", "設定", { currentOpenModal(ModalFeature.ThemeSettings) })
        )
    }

    val filtered = entries.filter { filter.isBlank() || it.label.contains(filter, true) || it.category.contains(filter, true) }

    ExpressiveDialogShell(
        title = "統合機能カタログハブ",
        subtitle = "全機能が統一Liquid Glassデザインで即時起動",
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
                label = { Text("機能を検索 (例: 混雑, 地図, 設定, 家族)") },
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
    val isSafeUrl = remember(url) { isAllowedBrowserUrl(url) }
    var webViewError by remember(url) {
        mutableStateOf(if (isSafeUrl) null else "安全のため http/https 以外のURLはアプリ内表示をブロックしました")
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
                    text = "標準ブラウザで開く",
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
                    text = "内蔵ビューを表示できませんでした ($webViewError)。上の「標準ブラウザで開く」をご利用ください。",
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
                        webViewError = err.localizedMessage ?: "初期化エラー"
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
