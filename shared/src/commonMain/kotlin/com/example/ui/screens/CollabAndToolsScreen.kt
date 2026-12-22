package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.core.i18n.localizeDiagnosticCategory
import com.example.core.i18n.localizeInviteStatus
import com.example.core.i18n.localizeRole
import com.example.core.platform.PlatformKeepAndroidOpenCard
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.PlatformShizukuUpdaterSection
import com.example.core.platform.fmt
import com.example.core.platform.isDesktopPlatform
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformFormatDateYmdHm
import com.example.core.platform.platformIsDesktopTarget
import com.example.core.platform.platformOpenDetachedWindow
import com.example.core.platform.rememberPlatformFileExporter
import com.example.core.platform.rememberPlatformGenericFileImporter
import com.example.service.CheckInStateCode
import com.example.service.FamilyChatEntryUi
import com.example.ui.navigation.ModalFeature
import com.example.ui.features.QuickDataUpdateCard
import com.example.ui.state.TravelPlannerController
import com.example.ui.state.TravelUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollabAndToolsScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by controller.uiState.collectAsState()
    val serverRunning by controller.isShioriServerRunning.collectAsState()
    val serverUrl by controller.shioriServerUrl.collectAsState()
    val googleAuthState by controller.googleAuthState.collectAsState()
    val activeFamilyGroup by controller.activeFamilyGroup.collectAsState()
    val myFamilyGroups by controller.myFamilyGroups.collectAsState()
    val familyChatMessages by controller.familyChatMessages.collectAsState()
    val syncStatusLabel by controller.syncStatusLabel.collectAsState()
    val isFamilySyncBusy by controller.isFamilySyncBusy.collectAsState()
    val isCloudBackupBusy by controller.isCloudBackupBusy.collectAsState()
    val pendingConflicts by controller.pendingSyncConflicts.collectAsState()
    val familyNotificationFeed by controller.familyNotificationFeed.collectAsState()
    val unreadFamilyAlertCount by controller.unreadFamilyAlertCount.collectAsState()
    val diagnosticsLog by controller.diagnosticsLog.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }

    var subTab by remember { mutableIntStateOf(0) } // 0=Collab(Family/Sticky/Chat/Room), 1=Share&Server, 2=Lab&Extensions

    val defaultAuthor = state.activeAccount?.username
        ?: state.members.firstOrNull()?.name
        ?: googleAuthState.displayName.takeIf { it.isNotBlank() }
        ?: state.accounts.firstOrNull()?.username
        ?: strings.services.defaultSelfAuthor
    var stickyAuthor by remember { mutableStateOf(defaultAuthor) }
    var stickyContent by remember { mutableStateOf("") }
    var stickyGlyph by remember { mutableStateOf(CustomGlyphId.PIN.key) }
    var chatInput by remember { mutableStateOf("") }
    var checkInState by remember { mutableStateOf(CheckInStateCode.SAFE) }
    var checkInArea by remember { mutableStateOf("") }
    var checkInNote by remember { mutableStateOf("") }
    var roomNum by remember { mutableStateOf("301") }
    var roomMembers by remember { mutableStateOf("") }
    var newGroupName by remember { mutableStateOf("") }
    var inviteContact by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var customStickerInput by remember { mutableStateOf("") }

    val genericFileImporter = rememberPlatformGenericFileImporter(
        onLoaded = { name, text, base64 ->
            controller.importExternalFileContent(name, text, base64)
        },
        onError = { err -> controller.showToast(err) }
    )
    val icsExporter = rememberPlatformFileExporter(
        mimeType = "text/calendar",
        dialogTitle = v70.desktopExportIcsBtn,
        onResult = { ok, err ->
            if (ok) {
                controller.showToast(v70.desktopFileExportedFmt.fmt("trip.ics"))
            } else if (!err.isNullOrBlank()) {
                controller.showToast(err)
            }
        }
    )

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
                    options = listOf(
                        strings.collab.subTabFamily,
                        strings.collab.subTabShare,
                        strings.collab.subTabLab
                    ),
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
                    0 -> {
                        val collabScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = collabScroll,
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
                                        title = strings.collab.conflictGuardTitle,
                                        subtitle = strings.collab.conflictGuardSubFmt.fmt(conflict.updatedByName, conflict.planTitle),
                                        emoji = "warn_amber"
                                    )
                                    conflict.diff?.let { diff ->
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = v70.conflictDiffFmt.fmt(
                                                diff.localTimelineCount,
                                                diff.localChecklistCount,
                                                diff.localExpenseCount,
                                                diff.remoteTimelineCount,
                                                diff.remoteChecklistCount,
                                                diff.remoteExpenseCount
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ExpressiveGradientButton(
                                            text = v70.conflictMergeBothBtn,
                                            onClick = { controller.resolveSyncConflictMergeBoth(conflict) },
                                            modifier = Modifier.testTag("collab_conflict_merge_both")
                                        )
                                        ExpressiveTonalButton(
                                            text = strings.collab.conflictApplyRemote,
                                            onClick = { controller.resolveSyncConflictApplyRemote(conflict) }
                                        )
                                        ExpressiveTonalButton(
                                            text = strings.collab.conflictKeepLocal,
                                            onClick = { controller.resolveSyncConflictKeepLocal(conflict) }
                                        )
                                        ExpressiveTonalButton(
                                            text = strings.collab.conflictDuplicate,
                                            onClick = { controller.resolveSyncConflictDuplicate(conflict) }
                                        )
                                    }
                                }
                            }
                        }

                        // Multi-account & profile quick hub
                        item(key = "account_quick_hub") {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.accountHubTitle,
                                    subtitle = strings.collab.accountHubSubFmt.fmt(
                                        state.activeAccount?.username ?: strings.collab.unsetName,
                                        strings.localizeRole(state.activeAccount?.familyRole ?: strings.collab.defaultRole)
                                    ),
                                    emoji = state.activeAccount?.avatarEmoji ?: "avatar_fox"
                                ) {
                                    ExpressiveTonalButton(
                                        text = strings.collab.manageAddBtn,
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
                                                text = "${acc.username} (${strings.localizeRole(acc.familyRole)})",
                                                glyph = acc.avatarEmoji,
                                                selected = acc.id == state.prefs.selectedAccountId,
                                                onClick = { controller.switchActiveAccount(acc.id) }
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
                                    title = strings.collab.famGroupTitle,
                                    subtitle = strings.collab.famGroupSub,
                                    emoji = "weather_cloud"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = if (activeFamilyGroup != null) strings.collab.badgeLiveSync else if (googleAuthState.isSignedIn) strings.collab.badgeSignedIn else strings.collab.badgeSignedOut,
                                        glyph = if (activeFamilyGroup != null) "check_green" else null,
                                        color = if (activeFamilyGroup != null) tokens.successColor else MaterialTheme.colorScheme.primary,
                                        selected = activeFamilyGroup != null
                                    )
                                }
                                Spacer(Modifier.height(8.dp))

                                if (isFamilySyncBusy) {
                                    ExpressiveLoadingPulse(strings.collab.cloudBusy)
                                    Spacer(Modifier.height(6.dp))
                                }

                                if (!googleAuthState.isSignedIn) {
                                    Text(
                                        text = strings.collab.googleSignInDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    ExpressiveGradientButton(
                                        text = strings.collab.googleSignInBtn,
                                        icon = Icons.AutoMirrored.Filled.Login,
                                        enabled = !isFamilySyncBusy,
                                        onClick = { controller.requestGoogleSignIn() },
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
                                        ExpressiveGlassIconButton(
                                            onClick = { controller.signOutFromGoogle() },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.collab.signOutDesc)
                                        }
                                    }

                                    activeFamilyGroup?.let { group ->
                                        val groupMembers = group.members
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
                                                        Text(strings.collab.famCodeLabelFmt.fmt(group.inviteCode), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                ExpressiveTonalButton(
                                                    text = strings.copy,
                                                    icon = Icons.Default.ContentCopy,
                                                    onClick = {
                                                        platformCopyToClipboard(strings.collab.famGroupTitle, group.inviteCode)
                                                        controller.showToast(strings.collab.toastCopiedCodeFmt.fmt(group.inviteCode))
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
                                                    text = strings.collab.syncNowBtn,
                                                    icon = Icons.Default.CloudSync,
                                                    enabled = !isFamilySyncBusy,
                                                    onClick = { controller.syncNow() },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                ExpressiveTonalButton(
                                                    text = strings.collab.leaveSyncBtn,
                                                    tint = tokens.dangerColor,
                                                    onClick = { controller.leaveActiveFamilyGroup() }
                                                )
                                            }
                                        }
                                    }

                                    if (myFamilyGroups.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(strings.collab.joinedGroupsLabel, style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            myFamilyGroups.forEach { g ->
                                                ExpressiveBadgeChip(
                                                    text = "${g.name} [${g.inviteCode}]",
                                                    selected = g.inviteCode == activeFamilyGroup?.inviteCode,
                                                    onClick = { controller.selectFamilyGroup(g.inviteCode) }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        ExpressiveGlassTextField(
                                            value = newGroupName,
                                            onValueChange = { newGroupName = it },
                                            label = { Text(strings.collab.newGroupHint) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        ExpressiveGradientButton(
                                            text = strings.collab.createFamBtn,
                                            icon = Icons.Default.GroupAdd,
                                            enabled = !isFamilySyncBusy,
                                            onClick = {
                                                controller.createFamilyGroup(newGroupName)
                                                newGroupName = ""
                                            }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = inviteCodeInput,
                                        onValueChange = { inviteCodeInput = it.uppercase() },
                                        label = { Text(strings.collab.joinCodeHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).testTag("fam_code_input")
                                    )
                                    ExpressiveGradientButton(
                                        text = strings.collab.joinBtn,
                                        icon = Icons.Default.CloudDone,
                                        onClick = {
                                            if (inviteCodeInput.isNotBlank()) {
                                                controller.redeemInviteCode(inviteCodeInput)
                                                inviteCodeInput = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterFamCode)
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
                                                controller.addStickyNote(stickyAuthor, stickyContent, "#FEF08A", stickyGlyph)
                                                stickyContent = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterSticky)
                                            }
                                        },
                                        onDeleteSticky = { controller.deleteStickyNote(it) },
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
                                                    controller.sendFamilyGroupChat(chatInput)
                                                } else {
                                                    controller.sendChatMessage(stickyAuthor, chatInput)
                                                }
                                                chatInput = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterMessage)
                                            }
                                        },
                                        onPopOutWindow = if (platformIsDesktopTarget()) {
                                            { platformOpenDetachedWindow("chat") }
                                        } else null,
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
                                            controller.addStickyNote(stickyAuthor, stickyContent, "#FEF08A", stickyGlyph)
                                            stickyContent = ""
                                        } else {
                                            controller.showToast(strings.collab.toastEnterSticky)
                                        }
                                    },
                                    onDeleteSticky = { controller.deleteStickyNote(it) }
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
                                                controller.sendFamilyGroupChat(chatInput)
                                            } else {
                                                controller.sendChatMessage(stickyAuthor, chatInput)
                                            }
                                            chatInput = ""
                                        } else {
                                            controller.showToast(strings.collab.toastEnterMessage)
                                        }
                                    },
                                    onPopOutWindow = if (platformIsDesktopTarget()) {
                                        { platformOpenDetachedWindow("chat") }
                                    } else null
                                )
                            }
                        }

                        // Live Family Check-Ins & Activity Notifications Feed
                        item(key = "family_checkin_alerts_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, strong = true, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = v70.checkInSectionTitle,
                                    emoji = "bell"
                                ) {
                                    if (unreadFamilyAlertCount > 0) {
                                        ExpressiveBadgeChip(
                                            text = "$unreadFamilyAlertCount",
                                            glyph = "bell",
                                            color = tokens.warningColor,
                                            selected = true,
                                            onClick = { controller.markFamilyAlertsRead() }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CheckInStateCode.entries.forEach { code ->
                                        val isUrgent = code == CheckInStateCode.NEED_HELP
                                        ExpressiveBadgeChip(
                                            text = V70Translations.checkInLabel(code, strings.language),
                                            glyph = if (isUrgent) "warn_amber" else "check_green",
                                            color = if (isUrgent) tokens.dangerColor else MaterialTheme.colorScheme.primary,
                                            selected = checkInState == code,
                                            onClick = { checkInState = code },
                                            modifier = Modifier.testTag("checkin_state_${code.name.lowercase()}")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGlassTextField(
                                        value = checkInArea,
                                        onValueChange = { checkInArea = it },
                                        label = { Text(v70.checkInAreaHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).testTag("checkin_area_input")
                                    )
                                    ExpressiveGlassTextField(
                                        value = checkInNote,
                                        onValueChange = { checkInNote = it },
                                        label = { Text(v70.checkInNoteHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f).testTag("checkin_note_input")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                ExpressiveGradientButton(
                                    text = v70.checkInSendBtn,
                                    onClick = {
                                        controller.sendFamilyCheckIn(
                                            state = checkInState,
                                            note = checkInNote,
                                            areaLabel = checkInArea
                                        )
                                        checkInNote = ""
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("send_checkin_button")
                                )

                                val groupMembers = activeFamilyGroup?.members.orEmpty()
                                if (groupMembers.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        groupMembers.forEach { m ->
                                            val parsedState = CheckInStateCode.entries.firstOrNull {
                                                it.name.equals(m.checkInState, ignoreCase = true)
                                            } ?: CheckInStateCode.SAFE
                                            val label = buildString {
                                                append(m.name)
                                                append(": ")
                                                append(V70Translations.checkInLabel(parsedState, strings.language))
                                                if (m.checkInArea.isNotBlank()) append(" @${m.checkInArea}")
                                            }
                                            ExpressiveBadgeChip(
                                                text = label,
                                                glyph = m.avatar,
                                                color = if (parsedState == CheckInStateCode.NEED_HELP) tokens.dangerColor else tokens.successColor,
                                                selected = true
                                            )
                                        }
                                    }
                                }

                                if (familyNotificationFeed.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(v70.familyAlertsTitle, style = MaterialTheme.typography.titleSmall)
                                        if (unreadFamilyAlertCount > 0) {
                                            ExpressiveTonalButton(
                                                text = v70.markAlertsReadBtn,
                                                icon = Icons.Default.DoneAll,
                                                onClick = { controller.markFamilyAlertsRead() },
                                                modifier = Modifier.testTag("mark_alerts_read_button")
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    familyNotificationFeed.take(6).forEachIndexed { idx, ev ->
                                        val isUnread = idx < unreadFamilyAlertCount
                                        val tint = if (ev.isAlert) tokens.dangerColor else MaterialTheme.colorScheme.primary
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(tint.copy(alpha = if (isUnread) 0.14f else 0.06f))
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CustomGlyphIcon(glyph = if (ev.isAlert) "warn_amber" else "bell", size = 16.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ev.title, style = MaterialTheme.typography.labelMedium, color = tint)
                                                Text(ev.body, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Room Allocations & Local Invites
                        item(key = "room_invites_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(title = strings.collab.roomInviteTitle, emoji = "travel_hotel")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = roomNum,
                                        onValueChange = { roomNum = it },
                                        label = { Text(strings.collab.roomNumHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.width(96.dp)
                                    )
                                    ExpressiveGlassTextField(
                                        value = roomMembers,
                                        onValueChange = { roomMembers = it },
                                        label = { Text(strings.collab.roomMembersHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.addBtn,
                                        onClick = {
                                            if (roomMembers.isNotBlank()) {
                                                controller.addRoomAllocation(roomNum, strings.services.defaultRoomName, roomMembers, "")
                                                roomMembers = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterRoomMembers)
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
                                        ExpressiveGlassIconButton(onClick = { controller.deleteRoomAllocation(r) }, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.collab.deleteRoomDesc)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = inviteContact,
                                        onValueChange = { inviteContact = it },
                                        label = { Text(strings.collab.inviteHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.issueInviteBtn,
                                        onClick = {
                                            if (inviteContact.isNotBlank()) {
                                                controller.addInvite(inviteContact, "家族", "編集可")
                                                inviteContact = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterInvite)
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
                                                Text(strings.localizeInviteStatus(inv.status), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ExpressiveBadgeChip(strings.copy, onClick = {
                                                platformCopyToClipboard(strings.collab.famGroupTitle, inv.inviteCode)
                                                controller.showToast(strings.collab.toastCopiedInviteFmt.fmt(inv.inviteCode))
                                            })
                                            ExpressiveGlassIconButton(onClick = { controller.deleteInvite(inv) }, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.collab.deleteInviteDesc)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = collabScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    1 -> {
                        val shareScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = shareScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                        // Full Data Cloud Auto-Save Card
                        item(key = "full_cloud_autosave_card") {
                            val lastSaved = remember(state.prefs.lastCloudBackupAt, strings.language) {
                                if (state.prefs.lastCloudBackupAt > 0L) {
                                    platformFormatDateYmdHm(state.prefs.lastCloudBackupAt)
                                } else {
                                    strings.collab.neverBackedUp
                                }
                            }
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.fullBackupTitle,
                                    subtitle = strings.collab.fullBackupSub,
                                    emoji = "weather_cloud"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = if (state.prefs.fullCloudAutoSaveEnabled) strings.collab.badgeAutoSaveOn else strings.collab.badgeManualOnly,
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
                                        Text(strings.collab.autoSaveToggleLabel, style = MaterialTheme.typography.titleSmall)
                                        Text(strings.collab.lastBackupFmt.fmt(lastSaved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    ExpressiveGlassSwitch(
                                        checked = state.prefs.fullCloudAutoSaveEnabled,
                                        onCheckedChange = { controller.setFullCloudAutoSaveEnabled(it) },
                                        modifier = Modifier.testTag("full_cloud_autosave_switch")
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
                                        onClick = { controller.backupAllToCloudNow() },
                                        modifier = Modifier.weight(1f).testTag("backup_all_now_button")
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.restoreNowBtn,
                                        icon = Icons.Default.CloudDownload,
                                        onClick = { controller.restoreAllFromCloudNow() },
                                        modifier = Modifier.weight(1f).testTag("restore_all_now_button")
                                    )
                                }
                            }
                        }

                        // Local Web Shiori Server
                        item(key = "shiori_server_card") {
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.lanServerTitle,
                                    subtitle = strings.collab.lanServerSub,
                                    emoji = "globe"
                                )
                                Spacer(Modifier.height(8.dp))
                                ExpressiveBadgeChip(
                                    text = V61Translations.windowsCompanionBadge(strings.language),
                                    glyph = "sync",
                                    color = MaterialTheme.colorScheme.secondary,
                                    selected = serverRunning
                                )
                                Spacer(Modifier.height(10.dp))
                                if (serverRunning && serverUrl.isNotBlank()) {
                                    ExpressiveBadgeChip(strings.collab.serverPublishingFmt.fmt(serverUrl), glyph = "check_green", color = tokens.successColor, selected = true)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ExpressiveTonalButton(
                                            text = strings.collab.copyUrlBtn,
                                            onClick = {
                                                platformCopyToClipboard("Shiori URL", serverUrl)
                                                controller.showToast(strings.collab.toastCopiedUrlFmt.fmt(serverUrl))
                                            }
                                        )
                                        ExpressiveTonalButton(
                                            text = strings.collab.openInBrowserBtn,
                                            icon = Icons.Default.Public,
                                            onClick = { onOpenModal(ModalFeature.InAppBrowser(strings.extra.webAppTitle, serverUrl)) }
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                                ExpressiveGradientButton(
                                    text = if (serverRunning) strings.collab.stopServerBtn else strings.collab.startServerBtn,
                                    icon = Icons.Default.Public,
                                    gradientColors = if (serverRunning) listOf(tokens.dangerColor, tokens.warningColor) else null,
                                    onClick = { controller.toggleShioriServer() },
                                    modifier = Modifier.fillMaxWidth().testTag("shiori_server_toggle")
                                )
                            }
                        }

                        // Print & AI-Coded Shiori Studio Card
                        item(key = "shiori_print_studio_collab_card") {
                            LiquidGlassCard(cornerRadius = 30.dp, strong = true, glowAccent = true) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.shioriStudioCardTitle,
                                    subtitle = strings.collab.shioriStudioCardSub,
                                    emoji = "printer"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = strings.collab.savedCountFmt.fmt(state.prefs.savedShioriEditions.size),
                                        glyph = "book_open",
                                        selected = state.prefs.savedShioriEditions.isNotEmpty()
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveGradientButton(
                                        text = strings.collab.openPrintStudioBtn,
                                        icon = Icons.Default.Print,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.openAiCodeStudioBtn,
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
                                    title = strings.collab.syncHubTitle,
                                    subtitle = strings.collab.syncHubSub,
                                    emoji = "sync"
                                )
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveGradientButton(
                                        text = strings.collab.openBtHubBtn,
                                        icon = Icons.Default.Bluetooth,
                                        onClick = { onOpenModal(ModalFeature.BluetoothAndShare) },
                                        modifier = Modifier.fillMaxWidth().testTag("open_bt_share_modal")
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.addToGoogleCalendarBtn,
                                        icon = Icons.Default.Event,
                                        onClick = {
                                            val plan = state.activePlan
                                            if (plan == null) {
                                                controller.showToast(strings.collab.toastNeedPlanFirst)
                                            } else {
                                                val ok = controller.addTripToCalendar(plan)
                                                if (!ok) controller.showToast(strings.collab.toastNoCalendarApp)
                                            }
                                        }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.deduplicateBtn,
                                        icon = Icons.Default.CleaningServices,
                                        onClick = { controller.deduplicateCurrentTrip() }
                                    )
                                    ExpressiveTonalButton(
                                        text = v70.desktopImportFileBtn,
                                        icon = Icons.Default.UploadFile,
                                        onClick = { genericFileImporter() },
                                        modifier = Modifier.testTag("import_external_file_button")
                                    )
                                    ExpressiveTonalButton(
                                        text = v70.desktopExportIcsBtn,
                                        icon = Icons.Default.Event,
                                        onClick = {
                                            val plan = state.activePlan
                                            val ics = buildTripIcsCalendar(plan, state.timeline)
                                            val baseName = (plan?.title ?: "travel-plan").replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                            icsExporter("$baseName.ics", ics)
                                        },
                                        modifier = Modifier.testTag("export_ics_file_button")
                                    )
                                }
                                if (platformIsDesktopTarget()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = v70.desktopDragDropHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = shareScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    else -> {
                        val labScroll = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = labScroll,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                        item(key = "lab_settings_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, strong = true, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.labCardTitle,
                                    subtitle = strings.collab.labCardSub,
                                    emoji = "sparkles"
                                )
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveGradientButton(
                                        text = strings.collab.openAllSettingsBtn,
                                        icon = Icons.Default.Settings,
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) },
                                        modifier = Modifier.fillMaxWidth().testTag("open_theme_settings")
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.themeQuickSwitchBtn,
                                        icon = Icons.Default.Palette,
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.miniGamesBtn,
                                        icon = Icons.Default.Games,
                                        onClick = { onOpenModal(ModalFeature.MiniGamesHub) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.vrPanoramaBtn,
                                        onClick = { onOpenModal(ModalFeature.VrPanorama) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.driverHudBtn,
                                        onClick = { onOpenModal(ModalFeature.DriverHud) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.wikiAudioBtn,
                                        onClick = { onOpenModal(ModalFeature.WikipediaAudioGuide) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.shioriPrintBtn,
                                        icon = Icons.Default.Print,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.telemetryAstroBtn,
                                        onClick = { onOpenModal(ModalFeature.TelemetryAstronomy) }
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveBadgeChip(strings.collab.statPlansFmt.fmt(state.plans.size), glyph = "travel_plane")
                                    ExpressiveBadgeChip(strings.collab.statShiorisFmt.fmt(state.prefs.savedShioriEditions.size), glyph = "book_open")
                                    ExpressiveBadgeChip(strings.collab.statExtensionsFmt.fmt(state.prefs.enabledExtensions.size), glyph = "check_shield")
                                    ExpressiveBadgeChip(
                                        strings.collab.statReadinessFmt.fmt(state.healthReport.readinessGrade, state.healthReport.readinessScore),
                                        glyph = "sparkles",
                                        color = tokens.successColor,
                                        selected = state.healthReport.readinessScore >= 75
                                    )
                                }
                            }
                        }

                        item(key = "lab_trip_mode_control_center_card") {
                            com.example.ui.features.TripModeControlCenterCard(
                                controller = controller,
                                modifier = Modifier.animateItem()
                            )
                        }

                        item(key = "lab_quick_data_update_card") {
                            com.example.ui.features.UnifiedUpdateCenterCard(
                                controller = controller,
                                modifier = Modifier.animateItem()
                            )
                        }

                        if (!isDesktopPlatform) {
                            item(key = "lab_shizuku_updater_card") {
                                PlatformShizukuUpdaterSection(
                                    controller = controller,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        // Keep Android Open Campaign Card
                        item(key = "lab_keep_android_open_card") {
                            PlatformKeepAndroidOpenCard(
                                onShowToast = { controller.showToast(it) },
                                modifier = Modifier.animateItem()
                            )
                        }

                        // System Foundation & Real-time Diagnostics Card
                        item(key = "lab_system_diagnostics_card") {
                            LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.diagnosticsTitle,
                                    subtitle = strings.collab.diagnosticsSub,
                                    emoji = "check_shield"
                                ) {
                                    if (diagnosticsLog.isNotEmpty()) {
                                        ExpressiveBadgeChip(
                                            text = strings.collab.clearLogBtn,
                                            color = tokens.warningColor,
                                            onClick = { controller.clearDiagnosticsLog() }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveBadgeChip(strings.collab.statTimelineFmt.fmt(state.timeline.size), glyph = "calendar")
                                    ExpressiveBadgeChip(strings.collab.statPackingFmt.fmt(state.checklist.size), glyph = "backpack")
                                    ExpressiveBadgeChip(strings.collab.statMealsFmt.fmt(state.foodPlans.size), glyph = "food_bento")
                                    ExpressiveBadgeChip(strings.collab.statExpensesFmt.fmt(state.expenses.size), glyph = "coin")
                                    ExpressiveBadgeChip(strings.collab.statEventsFmt.fmt(diagnosticsLog.size), glyph = "bolt")
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ExpressiveTonalButton(
                                        text = strings.collab.deduplicateBtn,
                                        icon = Icons.Default.CleaningServices,
                                        onClick = { controller.deduplicateCurrentTrip() }
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.sortTimelineBtn,
                                        onClick = { controller.autoSortTimelineChronologically() }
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
                                                text = "${entry.formattedTime()} [${strings.localizeDiagnosticCategory(entry.category)}]",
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
                                        text = strings.collab.emptyDiagnostics,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Custom Sticker Studio
                        item {
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(title = strings.collab.customStickerTitle, emoji = "palette")
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ExpressiveGlassTextField(
                                        value = customStickerInput,
                                        onValueChange = { customStickerInput = it },
                                        label = { Text(strings.collab.customStickerHint) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.collab.addBtn,
                                        icon = Icons.Default.Add,
                                        onClick = {
                                            if (customStickerInput.isNotBlank()) {
                                                controller.addCustomSticker(customStickerInput)
                                                customStickerInput = ""
                                            } else {
                                                controller.showToast(strings.collab.toastEnterSticker)
                                            }
                                        }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    state.prefs.customStickers.forEach { st ->
                                        val glyph = CustomGlyphs.resolveOrNull(st)
                                        if (glyph != null) {
                                            ExpressiveBadgeChip(text = CatalogTranslations.localizedGlyphLabel(glyph.key, strings.language), glyph = glyph.key)
                                        } else {
                                            ExpressiveBadgeChip(text = st, glyph = "sparkles")
                                        }
                                    }
                                }
                            }
                        }

                        // Extension Modules Store
                        item {
                            val localizedExtensions = remember(strings.language) {
                                CatalogTranslationsC.localizedExtensionModules(strings.language)
                            }
                            LiquidGlassCard(cornerRadius = 28.dp) {
                                ExpressiveSectionHeader(
                                    title = strings.collab.extensionsTitle,
                                    subtitle = strings.collab.extensionsSub,
                                    emoji = "puzzle"
                                )
                                Spacer(Modifier.height(8.dp))
                                localizedExtensions.forEach { ext ->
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
                                        ExpressiveGlassSwitch(
                                            checked = enabled,
                                            onCheckedChange = { controller.toggleExtension(ext.id) }
                                        )
                                    }
                                }
                            }
                        }
                            }
                            PlatformLazyVerticalScrollbar(
                                state = labScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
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
    state: TravelUiState,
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
    val strings = LocalAppStrings.current
    LiquidGlassCard(cornerRadius = 28.dp, modifier = modifier) {
        ExpressiveSectionHeader(title = strings.collab.stickyTitle, emoji = "sticky")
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
                    text = if (resolved != null) CatalogTranslations.localizedGlyphLabel(resolved.key, strings.language) else st,
                    glyph = resolved?.key ?: "sparkles",
                    selected = stickyGlyph == st,
                    onClick = { onSelectGlyph(st) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveGlassTextField(
                value = stickyContent,
                onValueChange = onContentChange,
                label = { Text(strings.collab.stickyHint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            ExpressiveGradientButton(text = strings.collab.stickyPostBtn, onClick = onAddSticky)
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
                ExpressiveGlassIconButton(onClick = { onDeleteSticky(note) }, tint = tokens.dangerColor, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = strings.collab.deleteStickyDesc, tint = tokens.dangerColor)
                }
            }
        }
    }
}

@Composable
private fun FamilyChatCard(
    isCloudChat: Boolean,
    groupCode: String,
    cloudMessages: List<FamilyChatEntryUi>,
    localMessages: List<com.example.data.models.GroupChatMessage>,
    chatInput: String,
    onChatInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onPopOutWindow: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }
    LiquidGlassCard(cornerRadius = 28.dp, modifier = modifier) {
        ExpressiveSectionHeader(
            title = if (isCloudChat) strings.collab.liveChatTitleFmt.fmt(groupCode) else strings.collab.memoChatTitle,
            emoji = "chat"
        ) {
            if (onPopOutWindow != null) {
                ExpressiveGlassIconButton(
                    onClick = onPopOutWindow,
                    modifier = Modifier.size(48.dp).testTag("chat_detach_window_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = v70.mapDetachWindowBtn)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (isCloudChat) {
            if (cloudMessages.isEmpty()) {
                Text(strings.collab.emptyCloudChat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text(strings.collab.emptyLocalChat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            ExpressiveGlassTextField(
                value = chatInput,
                onValueChange = onChatInputChange,
                label = { Text(strings.collab.chatInputHint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            ExpressiveGradientButton(
                text = strings.collab.chatSendBtn,
                icon = Icons.AutoMirrored.Filled.Send,
                onClick = onSend
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetachedFamilyChatWindowContent(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val googleAuthState by controller.googleAuthState.collectAsState()
    val activeFamilyGroup by controller.activeFamilyGroup.collectAsState()
    val familyChatMessages by controller.familyChatMessages.collectAsState()
    val familyNotificationFeed by controller.familyNotificationFeed.collectAsState()
    val unreadFamilyAlertCount by controller.unreadFamilyAlertCount.collectAsState()
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }

    var chatInput by remember { mutableStateOf("") }
    var checkInState by remember { mutableStateOf(CheckInStateCode.SAFE) }
    var checkInArea by remember { mutableStateOf("") }
    var checkInNote by remember { mutableStateOf("") }
    val authorFallback = state.activeAccount?.username
        ?: state.members.firstOrNull()?.name
        ?: googleAuthState.displayName.ifBlank { strings.services.defaultSelfAuthor }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "detached_checkin") {
            LiquidGlassCard(cornerRadius = 26.dp, strong = true) {
                ExpressiveSectionHeader(title = v70.checkInSectionTitle, emoji = "bell") {
                    if (unreadFamilyAlertCount > 0) {
                        ExpressiveBadgeChip(
                            text = v70.markAlertsReadBtn,
                            glyph = "bell",
                            color = tokens.warningColor,
                            selected = true,
                            onClick = { controller.markFamilyAlertsRead() }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CheckInStateCode.entries.forEach { code ->
                        ExpressiveBadgeChip(
                            text = V70Translations.checkInLabel(code, strings.language),
                            color = if (code == CheckInStateCode.NEED_HELP) tokens.dangerColor else MaterialTheme.colorScheme.primary,
                            selected = checkInState == code,
                            onClick = { checkInState = code }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGlassTextField(
                        value = checkInArea,
                        onValueChange = { checkInArea = it },
                        label = { Text(v70.checkInAreaHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveGlassTextField(
                        value = checkInNote,
                        onValueChange = { checkInNote = it },
                        label = { Text(v70.checkInNoteHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveGradientButton(
                        text = v70.checkInSendBtn,
                        onClick = {
                            controller.sendFamilyCheckIn(
                                state = checkInState,
                                note = checkInNote,
                                areaLabel = checkInArea
                            )
                            checkInNote = ""
                        }
                    )
                }
                if (familyNotificationFeed.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    familyNotificationFeed.take(4).forEach { ev ->
                        Text("${ev.title}: ${ev.body}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item(key = "detached_chat") {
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
                            controller.sendFamilyGroupChat(chatInput)
                        } else {
                            controller.sendChatMessage(authorFallback, chatInput)
                        }
                        chatInput = ""
                    } else {
                        controller.showToast(strings.collab.toastEnterMessage)
                    }
                }
            )
        }
    }
}

internal fun buildTripIcsCalendar(
    plan: com.example.data.models.TravelPlan?,
    timeline: List<com.example.data.models.TimelineItem>
): String {
    val startBase = (plan?.startDateString?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: "2026-08-01")
    val y = startBase.substring(0, 4).toIntOrNull() ?: 2026
    val m = startBase.substring(5, 7).toIntOrNull() ?: 8
    val d = startBase.substring(8, 10).toIntOrNull() ?: 1
    fun formatDayYmd(dayOffset: Int): String {
        val rawDay = d + dayOffset
        val monthAdd = (rawDay - 1) / 28
        val dayNum = ((rawDay - 1) % 28) + 1
        val finalMonth = ((m - 1 + monthAdd) % 12) + 1
        val finalYear = y + (m - 1 + monthAdd) / 12
        return finalYear.toString().padStart(4, '0') +
            finalMonth.toString().padStart(2, '0') +
            dayNum.toString().padStart(2, '0')
    }
    return buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//FamilyTravelPlanner//v7.0.0//EN")
        timeline.forEach { item ->
            val ymd = formatDayYmd((item.day - 1).coerceAtLeast(0))
            val hhmm = item.time.replace(":", "").filter { it.isDigit() }.take(4).padStart(4, '0')
            val cleanTitle = item.activity.replace("\n", " ").replace("\r", " ")
            appendLine("BEGIN:VEVENT")
            appendLine("UID:ftp-stop-${item.id}@familytravelplanner")
            appendLine("DTSTART:${ymd}T${hhmm}00")
            appendLine("SUMMARY:$cleanTitle")
            if (item.note.isNotBlank()) appendLine("DESCRIPTION:${item.note.replace("\n", " ")}")
            appendLine("END:VEVENT")
        }
        appendLine("END:VCALENDAR")
    }
}

