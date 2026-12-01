package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.data.catalog.TravelCatalogs
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.service.CalendarIntegrationHelper
import com.example.service.ShioriServerService
import com.example.ui.features.KeepAndroidOpenCard
import com.example.ui.features.ShizukuUpdaterCard
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollabAndToolsScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val serverRunning by ShioriServerService.isServiceRunning.collectAsStateWithLifecycle()
    val serverUrl by ShioriServerService.serverUrl.collectAsStateWithLifecycle()
    val googleAuthState by viewModel.googleAuthState.collectAsStateWithLifecycle()
    val activeFamilyGroup by viewModel.activeFamilyGroup.collectAsStateWithLifecycle()
    val myFamilyGroups by viewModel.myFamilyGroups.collectAsStateWithLifecycle()
    val familyChatMessages by viewModel.familyChatMessages.collectAsStateWithLifecycle()
    val syncStatusLabel by viewModel.syncStatusLabel.collectAsStateWithLifecycle()
    val isFamilySyncBusy by viewModel.isFamilySyncBusy.collectAsStateWithLifecycle()
    val isCloudBackupBusy by viewModel.isCloudBackupBusy.collectAsStateWithLifecycle()
    val pendingConflicts by viewModel.pendingSyncConflicts.collectAsStateWithLifecycle()
    val diagnosticsLog by viewModel.diagnosticsLog.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Collab(Family/Sticky/Chat/Room), 1=Share&Server, 2=Lab&Extensions

    val defaultAuthor = state.activeAccount?.username
        ?: state.members.firstOrNull()?.name
        ?: googleAuthState.displayName.takeIf { it.isNotBlank() }
        ?: state.accounts.firstOrNull()?.username
        ?: "自分"
    var stickyAuthor by remember { mutableStateOf(defaultAuthor) }
    var stickyContent by remember { mutableStateOf("") }
    var stickyGlyph by remember { mutableStateOf(CustomGlyphId.PIN.key) }
    var chatInput by remember { mutableStateOf("") }
    var roomNum by remember { mutableStateOf("301") }
    var roomMembers by remember { mutableStateOf("") }
    var newGroupName by remember { mutableStateOf("") }
    var inviteContact by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var customStickerInput by remember { mutableStateOf("") }

    LaunchedEffect(state.members, state.activeAccount, googleAuthState.displayName) {
        val activeName = state.activeAccount?.username
        if (!activeName.isNullOrBlank()) {
            stickyAuthor = activeName
        } else if (state.members.isNotEmpty() && state.members.none { it.name == stickyAuthor }) {
            stickyAuthor = state.members.first().name
        } else if (state.members.isEmpty() && googleAuthState.displayName.isNotBlank()) {
            stickyAuthor = googleAuthState.displayName
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
            LiquidGlassCard(cornerRadius = 28.dp) {
                ExpressiveSegmentedGroup(
                    options = listOf("家族SYNC・チャット", "LAN＆複数共有・クラウド保存", "旅ラボ＆設定"),
                    selectedIndex = subTab,
                    onSelect = { subTab = it }
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp

            ExpressiveDirectionalTabContent(
                targetState = subTab,
                indexOf = { it },
                modifier = Modifier.fillMaxSize(),
                label = "collab_tools_subtab"
            ) { tab ->
                when (tab) {
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Sync Conflict Guard Notice if another device pushed changes to currently open plan
                        if (pendingConflicts.isNotEmpty()) {
                            item(key = "sync_conflict_collab_card") {
                                val conflict = pendingConflicts.first()
                                LiquidGlassCard(cornerRadius = 26.dp, strong = true, glowAccent = true) {
                                    ExpressiveSectionHeader(
                                        title = "同期の競合ガード",
                                        subtitle = "${conflict.updatedByName}さんが「${conflict.planTitle}」を更新しました",
                                        emoji = "warn_amber"
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ExpressiveGradientButton(
                                            text = "更新を取り込む",
                                            onClick = { viewModel.resolveSyncConflictApplyRemote(conflict) }
                                        )
                                        ExpressiveTonalButton(
                                            text = "自分の編集を優先",
                                            onClick = { viewModel.resolveSyncConflictKeepLocal(conflict) }
                                        )
                                        ExpressiveTonalButton(
                                            text = "別プランに保存",
                                            onClick = { viewModel.resolveSyncConflictDuplicate(conflict) }
                                        )
                                    }
                                }
                            }
                        }

                        // Multi-account & profile quick hub
                        item(key = "account_quick_hub") {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "アカウント管理・プロフィール切替",
                                    subtitle = "現在: ${state.activeAccount?.username ?: "未設定"} (${state.activeAccount?.familyRole ?: "代表"})",
                                    emoji = state.activeAccount?.avatarEmoji ?: "avatar_fox"
                                ) {
                                    ExpressiveTonalButton(
                                        text = "管理・追加",
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) },
                                        modifier = Modifier.testTag("open_account_settings_btn")
                                    )
                                }
                                if (state.accounts.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.accounts.forEach { acc ->
                                            ExpressiveBadgeChip(
                                                text = "${acc.username} (${acc.familyRole})",
                                                glyph = acc.avatarEmoji,
                                                selected = acc.id == state.prefs.selectedAccountId,
                                                onClick = { viewModel.switchActiveAccount(acc.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Unified Real-time Family Group (FAM-XXXXXX) Hero Card
                        item(key = "family_group_sync_card") {
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                strong = true,
                                glowAccent = true,
                                modifier = Modifier.animateItem()
                            ) {
                                ExpressiveSectionHeader(
                                    title = "リアルタイム家族グループ (FAM-XXXXXX)",
                                    subtitle = "予定・持ち物・予算・食事・チャットを家族全員で常時クラウド同期",
                                    emoji = "weather_cloud"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = if (activeFamilyGroup != null) "LIVE同期中" else if (googleAuthState.isSignedIn) "認証済" else "未サインイン",
                                        glyph = if (activeFamilyGroup != null) "check_green" else null,
                                        color = if (activeFamilyGroup != null) tokens.successColor else MaterialTheme.colorScheme.primary,
                                        selected = activeFamilyGroup != null
                                    )
                                }
                                Spacer(Modifier.height(8.dp))

                                if (isFamilySyncBusy) {
                                    ExpressiveLoadingPulse("クラウド同期処理中...")
                                    Spacer(Modifier.height(6.dp))
                                }

                                if (!googleAuthState.isSignedIn) {
                                    Text(
                                        text = "Googleサインインすると、統一コード FAM-XXXXXX を使って家族のスマホ間でリアルタイム共同編集が永続的に有効になります。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    ExpressiveGradientButton(
                                        text = "Googleでサインインしてリアルタイム同期を開始",
                                        icon = Icons.AutoMirrored.Filled.Login,
                                        enabled = !isFamilySyncBusy,
                                        onClick = {
                                            val activity = context as? Activity
                                            if (activity != null) {
                                                viewModel.signInWithGoogle(activity)
                                            } else {
                                                viewModel.showToast("サインイン画面を起動できませんでした")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("google_signin_button")
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CustomGlyphIcon(glyph = state.activeAccount?.avatarEmoji ?: "avatar_member", size = 24.dp)
                                            Column {
                                                Text("${googleAuthState.displayName} (${googleAuthState.email})", style = MaterialTheme.typography.labelLarge)
                                                Text(syncStatusLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.signOutFromGoogle() },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "サインアウト")
                                        }
                                    }

                                    activeFamilyGroup?.let { group ->
                                        val groupMembers = remember(group.membersJson) {
                                            FirestoreFamilySyncRepository.parseMembersMeta(group.membersJson)
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        LiquidGlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CustomGlyphIcon(glyph = "home", size = 22.dp)
                                                    Column {
                                                        Text(group.name, style = MaterialTheme.typography.titleMedium)
                                                        Text("家族コード: ${group.inviteCode}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                ExpressiveTonalButton(
                                                    text = "コピー",
                                                    icon = Icons.Default.ContentCopy,
                                                    onClick = {
                                                        ClipboardUtils.copyText(context, "家族グループコード", group.inviteCode)
                                                        viewModel.showToast("コード ${group.inviteCode} をコピーしました")
                                                    }
                                                )
                                            }
                                            if (groupMembers.isNotEmpty()) {
                                                Spacer(Modifier.height(8.dp))
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    groupMembers.forEach { m ->
                                                        ExpressiveBadgeChip(text = m.name, glyph = m.avatar, selected = true)
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ExpressiveGradientButton(
                                                    text = "今すぐ同期",
                                                    icon = Icons.Default.CloudSync,
                                                    enabled = !isFamilySyncBusy,
                                                    onClick = { viewModel.syncNow() },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                ExpressiveTonalButton(
                                                    text = "同期を停止",
                                                    tint = tokens.dangerColor,
                                                    onClick = { viewModel.leaveActiveFamilyGroup() }
                                                )
                                            }
                                        }
                                    }

                                    if (myFamilyGroups.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text("参加済みの家族グループ:", style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            myFamilyGroups.forEach { g ->
                                                ExpressiveBadgeChip(
                                                    text = "${g.name} [${g.inviteCode}]",
                                                    selected = g.inviteCode == activeFamilyGroup?.inviteCode,
                                                    onClick = { viewModel.selectFamilyGroup(g.inviteCode) }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = newGroupName,
                                            onValueChange = { newGroupName = it },
                                            label = { Text("新規家族グループ名 (例: 我が家の旅)") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        ExpressiveGradientButton(
                                            text = "FAM発行",
                                            icon = Icons.Default.GroupAdd,
                                            enabled = !isFamilySyncBusy,
                                            onClick = {
                                                viewModel.createFamilyGroup(newGroupName)
                                                newGroupName = ""
                                            }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = inviteCodeInput,
                                        onValueChange = { inviteCodeInput = it.uppercase() },
                                        label = { Text("FAM-XXXXXX コードを入力して参加") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).testTag("fam_code_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = "参加",
                                        icon = Icons.Default.CloudDone,
                                        onClick = {
                                            if (inviteCodeInput.isNotBlank()) {
                                                viewModel.redeemInviteCode(inviteCodeInput)
                                                inviteCodeInput = ""
                                            } else {
                                                viewModel.showToast("FAM-XXXXXX コードを入力してください")
                                            }
                                        },
                                        modifier = Modifier.testTag("redeem_fam_code_button")
                                    )
                                }
                            }
                        }

                        // Sticky Notes + Family Chat (side-by-side on wide screens)
                        if (isWide) {
                            item(key = "sticky_chat_row_wide") {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StickyBoardCard(
                                        state = state,
                                        stickyAuthor = stickyAuthor,
                                        onSelectAuthor = { stickyAuthor = it },
                                        stickyGlyph = stickyGlyph,
                                        onSelectGlyph = { stickyGlyph = it },
                                        stickyContent = stickyContent,
                                        onContentChange = { stickyContent = it },
                                        onAddSticky = {
                                            if (stickyContent.isNotBlank()) {
                                                viewModel.addStickyNote(stickyAuthor, stickyContent, "#FEF08A", stickyGlyph)
                                                stickyContent = ""
                                            } else {
                                                viewModel.showToast("付箋の内容を入力してください")
                                            }
                                        },
                                        onDeleteSticky = { viewModel.deleteStickyNote(it) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FamilyChatCard(
                                        isCloudChat = activeFamilyGroup != null && googleAuthState.isSignedIn,
                                        groupCode = activeFamilyGroup?.inviteCode.orEmpty(),
                                        cloudMessages = familyChatMessages,
                                        localMessages = state.chatMessages,
                                        chatInput = chatInput,
                                        onChatInputChange = { chatInput = it },
                                        onSend = {
                                            if (chatInput.isNotBlank()) {
                                                if (activeFamilyGroup != null && googleAuthState.isSignedIn) {
                                                    viewModel.sendFamilyGroupChat(chatInput)
                                                } else {
                                                    viewModel.sendChatMessage(stickyAuthor, chatInput)
                                                }
                                                chatInput = ""
                                            } else {
                                                viewModel.showToast("メッセージを入力してください")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            item(key = "sticky_board_card") {
                                StickyBoardCard(
                                    state = state,
                                    stickyAuthor = stickyAuthor,
                                    onSelectAuthor = { stickyAuthor = it },
                                    stickyGlyph = stickyGlyph,
                                    onSelectGlyph = { stickyGlyph = it },
                                    stickyContent = stickyContent,
                                    onContentChange = { stickyContent = it },
                                    onAddSticky = {
                                        if (stickyContent.isNotBlank()) {
                                            viewModel.addStickyNote(stickyAuthor, stickyContent, "#FEF08A", stickyGlyph)
                                            stickyContent = ""
                                        } else {
                                            viewModel.showToast("付箋の内容を入力してください")
                                        }
                                    },
                                    onDeleteSticky = { viewModel.deleteStickyNote(it) }
                                )
                            }

                            item(key = "family_chat_card") {
                                FamilyChatCard(
                                    isCloudChat = activeFamilyGroup != null && googleAuthState.isSignedIn,
                                    groupCode = activeFamilyGroup?.inviteCode.orEmpty(),
                                    cloudMessages = familyChatMessages,
                                    localMessages = state.chatMessages,
                                    chatInput = chatInput,
                                    onChatInputChange = { chatInput = it },
                                    onSend = {
                                        if (chatInput.isNotBlank()) {
                                            if (activeFamilyGroup != null && googleAuthState.isSignedIn) {
                                                viewModel.sendFamilyGroupChat(chatInput)
                                            } else {
                                                viewModel.sendChatMessage(stickyAuthor, chatInput)
                                            }
                                            chatInput = ""
                                        } else {
                                            viewModel.showToast("メッセージを入力してください")
                                        }
                                    }
                                )
                            }
                        }

                        // Room Allocations & Local Invites
                        item(key = "room_invites_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(title = "部屋割り＆招待リスト", emoji = "travel_hotel")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = roomNum,
                                        onValueChange = { roomNum = it },
                                        label = { Text("部屋番号") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.width(96.dp)
                                    )
                                    OutlinedTextField(
                                        value = roomMembers,
                                        onValueChange = { roomMembers = it },
                                        label = { Text("宿泊者 (例: 太郎, 花子)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = "追加",
                                        onClick = {
                                            if (roomMembers.isNotBlank()) {
                                                viewModel.addRoomAllocation(roomNum, "客室", roomMembers, "")
                                                roomMembers = ""
                                            } else {
                                                viewModel.showToast("宿泊者を入力してください")
                                            }
                                        }
                                    )
                                }
                                state.roomAllocations.forEach { r ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            CustomGlyphIcon(glyph = "travel_hotel", size = 18.dp)
                                            Text("${r.roomNumber} (${r.roomName}): ${r.members}", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        IconButton(onClick = { viewModel.deleteRoomAllocation(r) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "部屋割削除")
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = inviteContact,
                                        onValueChange = { inviteContact = it },
                                        label = { Text("招待メモ (名前・連絡先)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = "招待発行",
                                        onClick = {
                                            if (inviteContact.isNotBlank()) {
                                                viewModel.addInvite(inviteContact, "家族", "編集可能")
                                                inviteContact = ""
                                            } else {
                                                viewModel.showToast("家族の名前または連絡先を入力してください")
                                            }
                                        }
                                    )
                                }
                                state.invites.forEach { inv ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            CustomGlyphIcon(glyph = "stamp", size = 18.dp)
                                            Column {
                                                Text("${inv.contactEmailOrPhone} [${inv.inviteCode}]", style = MaterialTheme.typography.bodySmall)
                                                Text(inv.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ExpressiveBadgeChip("コピー", onClick = {
                                                ClipboardUtils.copyText(context, "FAM招待コード", inv.inviteCode)
                                                viewModel.showToast("招待コード ${inv.inviteCode} をコピーしました")
                                            })
                                            IconButton(onClick = { viewModel.deleteInvite(inv) }, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "招待削除")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Full Data Cloud Auto-Save Card
                        item(key = "full_cloud_autosave_card") {
                            val lastSaved = remember(state.prefs.lastCloudBackupAt) {
                                if (state.prefs.lastCloudBackupAt > 0L) {
                                    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(state.prefs.lastCloudBackupAt))
                                } else {
                                    "未バックアップ"
                                }
                            }
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true) {
                                ExpressiveSectionHeader(
                                    title = "全データ クラウド自動保存・復元",
                                    subtitle = "全旅行プラン・温泉回数・メモ・写真URI・アカウント設定を一括バックアップ",
                                    emoji = "weather_cloud"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = if (state.prefs.fullCloudAutoSaveEnabled) "自動保存ON" else "手動のみ",
                                        glyph = "check_green",
                                        color = if (state.prefs.fullCloudAutoSaveEnabled) tokens.successColor else tokens.warningColor,
                                        selected = state.prefs.fullCloudAutoSaveEnabled
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("編集時の自動バックアップ", style = MaterialTheme.typography.titleSmall)
                                        Text("最終保存: $lastSaved", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = state.prefs.fullCloudAutoSaveEnabled,
                                        onCheckedChange = { viewModel.setFullCloudAutoSaveEnabled(it) },
                                        modifier = Modifier.testTag("full_cloud_autosave_switch")
                                    )
                                }
                                if (isCloudBackupBusy) {
                                    ExpressiveLoadingPulse("クラウドと通信中...")
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGradientButton(
                                        text = "今すぐ全保存",
                                        icon = Icons.Default.Backup,
                                        enabled = !isCloudBackupBusy,
                                        onClick = { viewModel.backupAllToCloudNow() },
                                        modifier = Modifier.weight(1f).testTag("backup_all_now_button")
                                    )
                                    ExpressiveTonalButton(
                                        text = "クラウドから復元",
                                        icon = Icons.Default.CloudDownload,
                                        onClick = { viewModel.restoreAllFromCloudNow() },
                                        modifier = Modifier.weight(1f).testTag("restore_all_now_button")
                                    )
                                }
                            }
                        }

                        // Local Web Shiori Server
                        item(key = "shiori_server_card") {
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = "ローカルWebしおり HTTPサーバー",
                                    subtitle = "同一Wi-Fi内の家族スマホ・PCブラウザからプラン切替・予定編集・温泉記録が可能",
                                    emoji = "globe"
                                )
                                Spacer(Modifier.height(10.dp))
                                if (serverRunning && serverUrl.isNotBlank()) {
                                    ExpressiveBadgeChip("公開中: $serverUrl", glyph = "check_green", color = tokens.successColor, selected = true)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ExpressiveTonalButton(
                                            text = "URLをコピー",
                                            onClick = {
                                                ClipboardUtils.copyText(context, "Shiori URL", serverUrl)
                                                viewModel.showToast("URLをコピーしました: $serverUrl")
                                            }
                                        )
                                        ExpressiveTonalButton(
                                            text = "ブラウザで確認",
                                            icon = Icons.Default.Public,
                                            onClick = { onOpenModal(ModalFeature.InAppBrowser("Webしおりサーバー", serverUrl)) }
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                                ExpressiveGradientButton(
                                    text = if (serverRunning) "サーバーを停止する" else "Webしおりサーバーを起動",
                                    icon = Icons.Default.Public,
                                    gradientColors = if (serverRunning) listOf(tokens.dangerColor, tokens.warningColor) else null,
                                    onClick = {
                                        if (serverRunning) ShioriServerService.stop(context) else ShioriServerService.start(context)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("shiori_server_toggle")
                                )
                            }
                        }

                        // Print & AI-Coded Shiori Studio Card
                        item(key = "shiori_print_studio_collab_card") {
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true) {
                                ExpressiveSectionHeader(
                                    title = "しおり印刷・AIコード製本スタジオ",
                                    subtitle = "6種の印刷テンプレート＋Gemini HTML/CSS/SVGコード生成でそのままPDF保存＆印刷",
                                    emoji = "printer"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = "保存 ${state.prefs.savedShioriEditions.size}冊",
                                        glyph = "book_open",
                                        selected = state.prefs.savedShioriEditions.isNotEmpty()
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGradientButton(
                                        text = "印刷 / PDFスタジオ",
                                        icon = Icons.Default.Print,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = "AIコードで設計",
                                        icon = Icons.Default.Code,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = true)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Multi-plan Share, Bluetooth, Calendar, Deduplication
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "端末間シンク・複数プラン共有・外部連携",
                                    subtitle = "複数プラン一括送信 (SHIORI_MULTI3) / Bluetooth / JSON・Markdown / Googleカレンダー",
                                    emoji = "sync"
                                )
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveGradientButton(
                                        text = "Bluetooth / 複数プラン共有ハブ",
                                        icon = Icons.Default.Bluetooth,
                                        onClick = { onOpenModal(ModalFeature.BluetoothAndShare) },
                                        modifier = Modifier.fillMaxWidth().testTag("open_bt_share_modal")
                                    )
                                    ExpressiveTonalButton(
                                        text = "Googleカレンダーへ登録",
                                        icon = Icons.Default.Event,
                                        onClick = {
                                            val plan = state.activePlan
                                            if (plan == null) {
                                                viewModel.showToast("先に旅行プランを作成・選択してください")
                                            } else {
                                                val ok = CalendarIntegrationHelper.launchAddToGoogleCalendar(context, plan)
                                                if (!ok) viewModel.showToast("カレンダーアプリが見つかりません")
                                            }
                                        }
                                    )
                                    ExpressiveTonalButton(
                                        text = "重複データを整理",
                                        icon = Icons.Default.CleaningServices,
                                        onClick = { viewModel.deduplicateCurrentTrip() }
                                    )
                                }
                            }
                        }
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "lab_settings_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, strong = true, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = "アプリ設定・トラベルラボ＆エンタメ",
                                    subtitle = "バイブレーション・流れるグラデーション・アカウント・Android Auto・実機ツール",
                                    emoji = "sparkles"
                                )
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveGradientButton(
                                        text = "アプリ・アカウント・外観・クラウド設定",
                                        icon = Icons.Default.Settings,
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) },
                                        modifier = Modifier.fillMaxWidth().testTag("open_theme_settings")
                                    )
                                    ExpressiveTonalButton(
                                        text = "外観・グラデ高速切替",
                                        icon = Icons.Default.Palette,
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "ミニゲームハブ (Bedwars等)",
                                        icon = Icons.Default.Games,
                                        onClick = { onOpenModal(ModalFeature.MiniGamesHub) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "360°VRパノラマ",
                                        onClick = { onOpenModal(ModalFeature.VrPanorama) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "GPS車載HUD / Android Auto",
                                        onClick = { onOpenModal(ModalFeature.DriverHud) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "Wikipedia音声ツアー",
                                        onClick = { onOpenModal(ModalFeature.WikipediaAudioGuide) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "しおり印刷・AIコード製本",
                                        icon = Icons.Default.Print,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) }
                                    )
                                    ExpressiveTonalButton(
                                        text = "実機診断＆天体・月齢",
                                        onClick = { onOpenModal(ModalFeature.TelemetryAstronomy) }
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveBadgeChip("旅行プラン: ${state.plans.size}件", glyph = "travel_plane")
                                    ExpressiveBadgeChip("保存しおり: ${state.prefs.savedShioriEditions.size}冊", glyph = "book_open")
                                    ExpressiveBadgeChip("有効拡張: ${state.prefs.enabledExtensions.size}個", glyph = "check_shield")
                                    ExpressiveBadgeChip(
                                        "準備度 Rank ${state.healthReport.readinessGrade} (${state.healthReport.readinessScore}%)",
                                        glyph = "sparkles",
                                        color = tokens.successColor,
                                        selected = state.healthReport.readinessScore >= 75
                                    )
                                }
                            }
                        }

                        // Shizuku Integration & Shizuku-Only In-App Updater Card
                        item(key = "lab_shizuku_updater_card") {
                            ShizukuUpdaterCard(
                                viewModel = viewModel,
                                modifier = Modifier.animateItem()
                            )
                        }

                        // Keep Android Open Campaign Card
                        item(key = "lab_keep_android_open_card") {
                            KeepAndroidOpenCard(
                                onShowToast = { viewModel.showToast(it) },
                                modifier = Modifier.animateItem()
                            )
                        }

                        // System Foundation & Real-time Diagnostics Card
                        item(key = "lab_system_diagnostics_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = "システム基盤ヘルス＆リアルタイム診断ログ",
                                    subtitle = "APIリトライ・同期・しおり製本・内部イベントをシークレット自動マスク記録",
                                    emoji = "check_shield"
                                ) {
                                    if (diagnosticsLog.isNotEmpty()) {
                                        ExpressiveBadgeChip(
                                            text = "ログ消去",
                                            color = tokens.warningColor,
                                            onClick = { viewModel.clearDiagnosticsLog() }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveBadgeChip("行程: ${state.timeline.size}", glyph = "calendar")
                                    ExpressiveBadgeChip("持ち物: ${state.checklist.size}", glyph = "backpack")
                                    ExpressiveBadgeChip("食事: ${state.foodPlans.size}", glyph = "food_bento")
                                    ExpressiveBadgeChip("支出: ${state.expenses.size}", glyph = "coin")
                                    ExpressiveBadgeChip("記録イベント: ${diagnosticsLog.size}件", glyph = "bolt")
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveTonalButton(
                                        text = "重複データ整理",
                                        icon = Icons.Default.CleaningServices,
                                        onClick = { viewModel.deduplicateCurrentTrip() }
                                    )
                                    ExpressiveTonalButton(
                                        text = "行程時刻順整列",
                                        onClick = { viewModel.autoSortTimelineChronologically() }
                                    )
                                }
                                if (diagnosticsLog.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    diagnosticsLog.take(6).forEach { entry ->
                                        val sevColor = when (entry.severity) {
                                            com.example.core.foundation.DiagnosticSeverity.ERROR -> tokens.dangerColor
                                            com.example.core.foundation.DiagnosticSeverity.WARN -> tokens.warningColor
                                            com.example.core.foundation.DiagnosticSeverity.INFO -> MaterialTheme.colorScheme.primary
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(sevColor.copy(alpha = 0.08f))
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "${entry.formattedTime()} [${entry.category.label}]",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sevColor
                                            )
                                            Text(
                                                text = entry.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "まだ記録されたイベントはありません。天気取得・同期・しおり製本等を実行するとここにリアルタイム表示されます。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Custom Sticker Studio
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(title = "カスタムステッカー工房", emoji = "palette")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = customStickerInput,
                                        onValueChange = { customStickerInput = it },
                                        label = { Text("好きなアイコンラベル・メモステッカーを追加") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = "追加",
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (customStickerInput.isNotBlank()) {
                                                viewModel.addCustomSticker(customStickerInput)
                                                customStickerInput = ""
                                            } else {
                                                viewModel.showToast("ステッカーを入力してください")
                                            }
                                        }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.prefs.customStickers.forEach { st ->
                                        val glyph = CustomGlyphs.resolveOrNull(st)
                                        if (glyph != null) {
                                            ExpressiveBadgeChip(text = glyph.label, glyph = glyph.key)
                                        } else {
                                            ExpressiveBadgeChip(text = st, glyph = "sparkles")
                                        }
                                    }
                                }
                            }
                        }

                        // Extension Modules Store
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = "拡張機能モジュールストア",
                                    subtitle = "必要な機能をワンタップで有効/無効化",
                                    emoji = "puzzle"
                                )
                                Spacer(Modifier.height(8.dp))
                                TravelCatalogs.extensionModules.forEach { ext ->
                                    val enabled = state.prefs.enabledExtensions.contains(ext.id)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CustomGlyphIcon(glyph = ext.emoji, size = 24.dp)
                                            Column {
                                                Text("${ext.name} [${ext.category}]", style = MaterialTheme.typography.titleSmall)
                                                Text(ext.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Switch(
                                            checked = enabled,
                                            onCheckedChange = { viewModel.toggleExtension(ext.id) }
                                        )
                                    }
                                }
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
private fun StickyBoardCard(
    state: com.example.ui.viewmodel.TravelUiState,
    stickyAuthor: String,
    onSelectAuthor: (String) -> Unit,
    stickyGlyph: String,
    onSelectGlyph: (String) -> Unit,
    stickyContent: String,
    onContentChange: (String) -> Unit,
    onAddSticky: () -> Unit,
    onDeleteSticky: (com.example.data.models.StickyNote) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    LiquidGlassCard(cornerRadius = 28.dp, modifier = modifier) {
        ExpressiveSectionHeader(title = "家族付箋ボード", emoji = "sticky")
        Spacer(Modifier.height(6.dp))
        if (state.members.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.members.forEach { m ->
                    ExpressiveBadgeChip(text = m.name, glyph = m.avatar, selected = stickyAuthor == m.name, onClick = { onSelectAuthor(m.name) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.prefs.customStickers.forEach { st ->
                val resolved = CustomGlyphs.resolveOrNull(st)
                ExpressiveBadgeChip(
                    text = resolved?.label ?: st,
                    glyph = resolved?.key ?: "sparkles",
                    selected = stickyGlyph == st,
                    onClick = { onSelectGlyph(st) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = stickyContent,
                onValueChange = onContentChange,
                label = { Text("メモを残す...") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            ExpressiveGradientButton(text = "貼る", onClick = onAddSticky)
        }
        Spacer(Modifier.height(8.dp))
        state.stickyNotes.forEach { note ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomGlyphIcon(glyph = note.stickerEmoji.ifBlank { "pin" }, size = 20.dp)
                    Column {
                        Text(note.author, style = MaterialTheme.typography.labelLarge)
                        Text(note.content, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                IconButton(onClick = { onDeleteSticky(note) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "付箋削除", tint = tokens.dangerColor)
                }
            }
        }
    }
}

@Composable
private fun FamilyChatCard(
    isCloudChat: Boolean,
    groupCode: String,
    cloudMessages: List<com.example.data.sync.FamilyChatMessageDoc>,
    localMessages: List<com.example.data.models.GroupChatMessage>,
    chatInput: String,
    onChatInputChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(cornerRadius = 28.dp, modifier = modifier) {
        ExpressiveSectionHeader(
            title = if (isCloudChat) "ファミリーライブチャット ($groupCode)" else "ファミリーメモチャット",
            emoji = "chat"
        )
        Spacer(Modifier.height(8.dp))
        if (isCloudChat) {
            if (cloudMessages.isEmpty()) {
                Text("まだメッセージはありません。家族に声をかけてみましょう！", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                cloudMessages.takeLast(12).forEach { msg ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(10.dp)
                    ) {
                        Text(msg.senderName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            if (localMessages.isEmpty()) {
                Text("まだメッセージはありません。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                localMessages.takeLast(8).forEach { msg ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(10.dp)
                    ) {
                        Text(msg.sender, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(msg.messageText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = chatInput,
                onValueChange = onChatInputChange,
                label = { Text("メッセージ...") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            ExpressiveGradientButton(
                text = "送信",
                icon = Icons.AutoMirrored.Filled.Send,
                onClick = onSend
            )
        }
    }
}
