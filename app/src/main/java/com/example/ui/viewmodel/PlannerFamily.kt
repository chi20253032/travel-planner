package com.example.ui.viewmodel

import com.example.core.i18n.PlainErrors
import com.example.core.i18n.SaidText
import com.example.service.pc.PcInvitation
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.IOException
import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.V70Translations
import com.example.core.platform.PlatformAndroidBridge
import com.example.data.sync.FamilyChatMessageDoc
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.data.sync.OperationType
import com.example.data.sync.handleFirestoreError
import com.example.data.sync.isTransientFirestoreError
import com.example.service.CheckInStateCode
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupMemberUi
import com.example.service.FamilyGroupUi
import com.example.service.GoogleAuthAndCredHelper
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.GoogleAuthUiState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How far back an important family message still alerts when the app starts. */
private const val CHAT_CATCH_UP_MS = 30 * 60_000L

/** Signing in, the family group, its chat and check-ins. */
abstract class PlannerFamily(application: Application) : PlannerSync(application) {
    private val lastCheckInAtByUid = mutableMapOf<String, Long>()
    private val seenImportantChatIds = mutableSetOf<String>()
    private val _myFamilyGroups = MutableStateFlow<List<FamilyGroupDoc>>(emptyList())
    private val _familyChatMessages = MutableStateFlow<List<FamilyChatMessageDoc>>(emptyList())
    protected var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var myGroupsJob: Job? = null
    private var activeGroupObserversJob: Job? = null
    private var chatLoadedOnce = false
    override val googleAuthState: StateFlow<GoogleAuthUiState> = _googleAuthState.asStateFlow()
    override val activeFamilyGroup: StateFlow<FamilyGroupUi?> = _activeFamilyGroup
        .map { doc ->
            doc?.let {
                FamilyGroupUi(
                    id = it.id,
                    inviteCode = it.inviteCode,
                    name = it.name,
                    members = FirestoreFamilySyncRepository.parseMembersMeta(it.membersJson).map { m ->
                        FamilyGroupMemberUi(
                            uid = m.uid,
                            name = m.name,
                            role = m.role,
                            avatar = m.avatar,
                            checkInState = m.checkInState,
                            checkInNote = m.checkInNote,
                            checkInArea = m.checkInArea,
                            checkInAtMs = m.checkInAtMs
                        )
                    }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    override val myFamilyGroups: StateFlow<List<FamilyGroupUi>> = _myFamilyGroups
        .map { list ->
            list.map { doc ->
                FamilyGroupUi(
                    id = doc.id,
                    inviteCode = doc.inviteCode,
                    name = doc.name,
                    members = FirestoreFamilySyncRepository.parseMembersMeta(doc.membersJson).map { m ->
                        FamilyGroupMemberUi(
                            uid = m.uid,
                            name = m.name,
                            role = m.role,
                            avatar = m.avatar,
                            checkInState = m.checkInState,
                            checkInNote = m.checkInNote,
                            checkInArea = m.checkInArea,
                            checkInAtMs = m.checkInAtMs
                        )
                    }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    override val familyChatMessages: StateFlow<List<FamilyChatEntryUi>> = _familyChatMessages
        .map { msgs ->
            msgs.map { m ->
                FamilyChatEntryUi(
                    id = m.id,
                    senderName = m.senderName,
                    text = m.text,
                    isImportant = m.isImportant
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    protected fun initFirebaseObserversIfAvailable() {
        if (!GoogleAuthAndCredHelper.isFirebaseAvailable(appContext)) return
        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull() ?: return

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            updateAuthSnapshot(firebaseAuth.currentUser)
        }
        authStateListener = listener
        auth.addAuthStateListener(listener)
        updateAuthSnapshot(auth.currentUser)

        savedGroupJob = viewModelScope.launch {
            settings.stateFlow.collect { prefs ->
                val uid = _googleAuthState.value.uid
                val code = prefs.activeFamilyGroupCode
                if (uid.isNotBlank() && FirestoreFamilySyncRepository.isValidFamCode(code)) {
                    ensureGroupObservers(code)
                } else if (uid.isBlank() || code.isBlank()) {
                    stopGroupObservers()
                }
            }
        }
    }

    private fun updateAuthSnapshot(user: FirebaseUser?) {
        val current = _googleAuthState.value
        val override = testAuthOverride
        if (user == null && override != null) {
            _googleAuthState.value = current.copy(
                isAvailable = familySyncRepo.isAvailable(),
                isSignedIn = override.first.isNotBlank(),
                uid = override.first,
                displayName = override.second,
                isBusy = false
            )
            return
        }
        val signedIn = user != null
        _googleAuthState.value = current.copy(
            isAvailable = familySyncRepo.isAvailable(),
            isSignedIn = signedIn,
            uid = user?.uid.orEmpty(),
            displayName = user?.displayName.orEmpty(),
            email = user?.email.orEmpty(),
            isBusy = false
        )
        if (user != null) {
            startMyGroupsObserver()
            val activeCode = uiState.value.prefs.activeFamilyGroupCode
            val s = currentStrings()
            if (FirestoreFamilySyncRepository.isValidFamCode(activeCode)) {
                ensureGroupObservers(activeCode)
            } else {
                _syncStatusLabel.value = s.services.syncSignedInNoGroup
            }
            viewModelScope.launch {
                val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
                runCatching {
                    familySyncRepo.upsertUserProfile(
                        displayName = user.displayName ?: acc?.username ?: s.services.defaultRoleFamily,
                        avatarEmoji = acc?.avatarEmoji ?: "avatar_fox",
                        activeFamilyGroupCode = activeCode,
                        familyRole = acc?.familyRole ?: "代表",
                        preferences = acc?.preferences ?: "",
                        themeColorHex = acc?.themeColorHex ?: "#FF6F91",
                        language = currentLanguage()
                    )
                }
                if (uiState.value.prefs.fullCloudAutoSaveEnabled) {
                    scheduleFullCloudAutoBackup()
                }
            }
        } else {
            myGroupsJob?.cancel()
            myGroupsJob = null
            _myFamilyGroups.value = emptyList()
            stopGroupObservers()
            val s = currentStrings()
            _syncStatusLabel.value = if (familySyncRepo.isAvailable()) s.services.syncSignInHint else s.services.syncLocalOnly
        }
    }

    private fun startMyGroupsObserver() {
        myGroupsJob?.cancel()
        myGroupsJob = viewModelScope.launch {
            familySyncRepo.observeMyFamilyGroups()
                .catch { /* logged inside repository or ignored cleanly on signout */ }
                .collect { groups ->
                    _myFamilyGroups.value = groups
                    val currentCode = uiState.value.prefs.activeFamilyGroupCode
                    if (currentCode.isBlank() && groups.isNotEmpty()) {
                        val firstCode = groups.first().inviteCode
                        if (FirestoreFamilySyncRepository.isValidFamCode(firstCode)) {
                            settings.setActiveFamilyGroupCode(firstCode)
                        }
                    }
                }
        }
    }

    private fun ensureGroupObservers(groupCode: String) {
        if (observedGroupCode == groupCode && activeGroupObserversJob?.isActive == true) return
        observedGroupCode = groupCode
        activeGroupObserversJob?.cancel()
        lastObservedDocSigById.clear()
        sharedDocMembersById = emptyMap()
        chatLoadedOnce = false
        _dirtyPlanSyncIds.value += ShioriSyncBridge.getUnsyncedTrips(appContext, groupCode)
        _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
        activeGroupObserversJob = viewModelScope.launch {
            launch {
                familySyncRepo.observeFamilyGroup(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
                            delay(minOf(30_000L, 1_500L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.GET, "familyGroups/$groupCode")
                            false
                        }
                    }
                    .catch { _syncStatusLabel.value = currentStrings().services.syncLoadGroupError }
                    .collect { group ->
                        val wasDisconnected = _activeFamilyGroup.value == null
                        _activeFamilyGroup.value = group
                        if (group != null) {
                            _syncStatusLabel.value = currentStrings().services.syncRealtimeActiveFmt.format(group.inviteCode)
                            if (wasDisconnected) {
                                pushUnsyncedTrips(group)
                            }
                            shareTripsWithNewMembers(group)
                            val myUid = _googleAuthState.value.uid
                            val lang = currentLanguage()
                            FirestoreFamilySyncRepository.parseMembersMeta(group.membersJson).forEach { m ->
                                if (m.checkInAtMs > 0L) {
                                    val prevTs = lastCheckInAtByUid[m.uid]
                                    if (prevTs == null) {
                                        lastCheckInAtByUid[m.uid] = m.checkInAtMs
                                    } else if (m.checkInAtMs > prevTs && m.uid != myUid) {
                                        lastCheckInAtByUid[m.uid] = m.checkInAtMs
                                        val codeEnum = runCatching { CheckInStateCode.valueOf(m.checkInState) }
                                            .getOrDefault(CheckInStateCode.SAFE)
                                        val statusLabel = V70Translations.checkInLabel(codeEnum, lang)
                                        val detail = listOf(statusLabel, m.checkInArea, m.checkInNote)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                        val urgent = codeEnum == CheckInStateCode.NEED_HELP || codeEnum == CheckInStateCode.ARRIVED
                                        pushFamilyNotificationEvent(
                                            title = "${m.name}: $statusLabel",
                                            body = detail,
                                            category = if (codeEnum == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                                            isAlert = urgent
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
            launch {
                familySyncRepo.observeAllSharedTripStates(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            _syncStatusLabel.value = currentStrings().services.syncConnectingFmt.format(groupCode)
                            delay(minOf(30_000L, 1_500L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.LIST, "familyGroups/$groupCode/syncState")
                            false
                        }
                    }
                    .catch { _syncStatusLabel.value = currentStrings().services.syncShioriError }
                    .collect { syncDocs ->
                        sharedDocMembersById = syncDocs.associate { it.id to it.memberUids }
                        _activeFamilyGroup.value?.takeIf { it.inviteCode == groupCode }?.let { shareTripsWithNewMembers(it) }
                        // Fast-skip unchanged server-acked documents BEFORE JSON decode, SHA-256, or Room reads
                        val changedDocs = syncDocs.filter { doc ->
                            if (doc.hasPendingWrites) return@filter false
                            val sig = "${doc.version}:${doc.payloadJson.length}:${doc.payloadJson.hashCode()}"
                            if (lastObservedDocSigById[doc.id] == sig) false
                            else true
                        }
                        if (changedDocs.isEmpty()) return@collect
                        changedDocs.forEach { syncDoc ->
                            val sig = "${syncDoc.version}:${syncDoc.payloadJson.length}:${syncDoc.payloadJson.hashCode()}"
                            applyRemoteTripSnapshotIfNew(syncDoc)
                            lastObservedDocSigById[syncDoc.id] = sig
                        }
                    }
            }
            launch {
                familySyncRepo.observeFamilyChat(groupCode)
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) false
                        else if (isTransientFirestoreError(cause)) {
                            delay(minOf(30_000L, 2_000L shl attempt.toInt().coerceAtMost(4)))
                            true
                        } else {
                            handleFirestoreError(cause, OperationType.LIST, "familyGroups/$groupCode/chatMessages")
                            false
                        }
                    }
                    .catch { }
                    .collect { msgs ->
                        _familyChatMessages.value = msgs
                        val myUid = _googleAuthState.value.uid
                        // On the first load only recent messages alert, so old ones do not ring at every app start.
                        val alertAfterMs = if (chatLoadedOnce) 0L else System.currentTimeMillis() - CHAT_CATCH_UP_MS
                        chatLoadedOnce = true
                        msgs.filter { it.isImportant && it.id.isNotBlank() && it.senderUid != myUid }.forEach { m ->
                            val sentAtMs = m.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                            if (seenImportantChatIds.add(m.id) && sentAtMs >= alertAfterMs) {
                                pushFamilyNotificationEvent(
                                    title = m.senderName,
                                    body = m.text,
                                    category = "CHAT",
                                    isAlert = true
                                )
                            }
                        }
                    }
            }
        }
    }

    private suspend fun pushUnsyncedTrips(group: FamilyGroupDoc) {
        val unsynced = _dirtyPlanSyncIds.value
        if (unsynced.isNotEmpty()) {
            val ids = repo.allTravelPlans.first().filter { it.syncId in unsynced }.map { it.id }
            synchronized(pendingPushPlanIds) { pendingPushPlanIds.addAll(ids) }
        }
        flushPendingPushesIfAny(group)
    }

    private fun shareTripsWithNewMembers(group: FamilyGroupDoc) {
        val members = group.memberUids.toSet()
        sharedDocMembersById.forEach { (docId, sharedWith) ->
            val key = "${group.inviteCode}/$docId/${members.sorted()}"
            if (sharedWith.containsAll(members)) {
                // Done, but a push that was under way when someone joined can still bring the old list back.
                sharedWithMembers.remove(key)
                return@forEach
            }
            if (!sharedWithMembers.add(key)) return@forEach
            viewModelScope.launch { familySyncRepo.shareTripWithMembers(group.inviteCode, docId, group.memberUids) }
        }
    }

    private fun stopGroupObservers() {
        observedGroupCode = ""
        activeGroupObserversJob?.cancel()
        activeGroupObserversJob = null
        pushRetryJob?.cancel()
        pushRetryJob = null
        pushRetryAttempt = 0
        lastObservedDocSigById.clear()
        _activeFamilyGroup.value = null
        _familyChatMessages.value = emptyList()
        _pendingSyncConflicts.value = emptyList()
    }

    override fun requestGoogleSignIn() {
        PlatformAndroidBridge.googleSignInHandler?.invoke()
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_googleAuthState.value.isBusy) return
        val s = currentStrings()
        viewModelScope.launch {
            _googleAuthState.value = _googleAuthState.value.copy(isBusy = true)
            GoogleAuthAndCredHelper.signInInteractiveWithGoogle(activityContext)
                .onSuccess { user ->
                    updateAuthSnapshot(user)
                    AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                    showToast(s.services.toastSignInDoneFmt.format(user.displayName ?: user.email ?: s.services.defaultSelfAuthor))
                }
                .onFailure { err ->
                    _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
                    AppHapticsManager.play(appContext, HapticPattern.WARNING)
                    showToast(err.localizedMessage ?: s.services.toastSignInError)
                }
        }
    }

    override val signsInComputers: Boolean get() = true

    override fun signInComputer() {
        PlatformAndroidBridge.computerSignInHandler?.invoke()
    }

    /** Reads the code on the computer's screen, lets the person choose the account, and hands the computer the proof. */
    fun signInComputer(activityContext: Context) {
        if (_googleAuthState.value.isBusy) return
        val lang = currentLanguage()
        fun say(text: String) = showToast(PlainErrors.plain(SaidText.say(text, lang), lang))
        viewModelScope.launch {
            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
            val read = try {
                GmsBarcodeScanning.getClient(activityContext, options).startScan().await().rawValue.orEmpty()
            } catch (e: CancellationException) {
                return@launch
            } catch (e: Exception) {
                return@launch say("コードを読むカメラの準備ができていません。電波のある所で、少し待ってからもう一度試してください")
            }
            val computer = PcInvitation.read(read) ?: return@launch say("パソコンのアプリの「スマホで」の画面に出ているQRコードを読んでください")
            _googleAuthState.value = _googleAuthState.value.copy(isBusy = true)
            try {
                val proof = GoogleAuthAndCredHelper.askGoogle(activityContext, lang).getOrElse { return@launch say(it.localizedMessage.orEmpty()) }
                val problem = try {
                    withContext(Dispatchers.IO) { computer.hand(proof) }
                } catch (e: IOException) {
                    "パソコンに届きませんでした。スマホとパソコンを同じWi-Fiにつなぎ、パソコンに「許可」の窓が出ていたら許可してください"
                }
                AppHapticsManager.play(appContext, if (problem == null) HapticPattern.SUCCESS else HapticPattern.WARNING)
                say(problem ?: "パソコン「${computer.name}」でもサインインしました")
            } finally {
                _googleAuthState.value = _googleAuthState.value.copy(isBusy = false)
            }
        }
    }

    override fun signOutFromGoogle() {
        viewModelScope.launch {
            GoogleAuthAndCredHelper.signOut(appContext)
            settings.setActiveFamilyGroupCode("")
            updateAuthSnapshot(null)
            showToast(currentStrings().services.toastSignedOut)
        }
    }

    override fun createFamilyGroup(groupName: String) {
        val s = currentStrings()
        if (!_googleAuthState.value.isSignedIn) {
            showToast(s.services.toastCreateGroupNeedAuth)
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
            val ownerName = resolveDefaultActorName()
            val ownerRole = acc?.familyRole ?: "代表"
            val ownerAvatar = acc?.avatarEmoji ?: "avatar_fox"

            familySyncRepo.createFamilyGroup(
                groupName = groupName.ifBlank { s.services.defaultGroupName },
                ownerName = ownerName,
                ownerRole = ownerRole,
                ownerAvatar = ownerAvatar,
                language = currentLanguage()
            ).onSuccess { created ->
                resetSyncStateForGroupChange()
                settings.setActiveFamilyGroupCode(created.inviteCode)
                ensureGroupObservers(created.inviteCode)
                _activeFamilyGroup.value = created
                if (uiState.value.activePlan != null) {
                    pushActiveTripToCloudInternal(created, notifyOnSuccess = false)
                }
                ShioriSyncBridge.notifyAppRevision()
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastGroupCreatedFmt.format(created.inviteCode))
            }.onFailure { err ->
                showToast(s.services.toastCreateErrorFmt.format(err.localizedMessage ?: err.message ?: ""))
            }
            _isFamilySyncBusy.value = false
        }
    }

    fun joinFamilyGroupByCode(rawCode: String) {
        val s = currentStrings()
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(rawCode)
        if (!FirestoreFamilySyncRepository.isValidFamCode(normalized)) {
            showToast(s.services.toastInvalidFamCode)
            return
        }
        if (!_googleAuthState.value.isSignedIn) {
            showToast(s.services.toastJoinNeedAuthFmt.format(normalized))
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
            familySyncRepo.joinFamilyGroupByCode(
                rawCode = normalized,
                memberName = resolveDefaultActorName(),
                memberRole = acc?.familyRole ?: "家族",
                memberAvatar = acc?.avatarEmoji ?: "avatar_fox",
                language = currentLanguage()
            ).onSuccess { group ->
                resetSyncStateForGroupChange()
                settings.setActiveFamilyGroupCode(group.inviteCode)
                ensureGroupObservers(group.inviteCode)
                _activeFamilyGroup.value = group
                ShioriSyncBridge.notifyAppRevision()
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastJoinedGroupFmt.format(group.name, group.inviteCode))
            }.onFailure { err ->
                showToast(err.localizedMessage ?: s.services.toastJoinError)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun selectFamilyGroup(code: String) {
        val normalized = FirestoreFamilySyncRepository.normalizeFamCode(code)
        if (!FirestoreFamilySyncRepository.isValidFamCode(normalized)) return
        viewModelScope.launch {
            resetSyncStateForGroupChange()
            settings.setActiveFamilyGroupCode(normalized)
            ensureGroupObservers(normalized)
            ShioriSyncBridge.notifyAppRevision()
            showToast(currentStrings().services.toastSwitchedGroupFmt.format(normalized))
        }
    }

    override fun leaveActiveFamilyGroup() {
        viewModelScope.launch {
            val s = currentStrings()
            stopGroupObservers()
            settings.setActiveFamilyGroupCode("")
            _syncStatusLabel.value = when {
                _googleAuthState.value.isSignedIn -> s.services.syncSignedInNoGroup
                familySyncRepo.isAvailable() -> s.services.syncSignInHint
                else -> s.services.syncLocalOnly
            }
            showToast(s.services.toastStoppedGroupSync)
        }
    }

    override fun syncNow() {
        val group = _activeFamilyGroup.value
        if (!_googleAuthState.value.isSignedIn || group == null) {
            showToast(currentStrings().services.toastNeedAuthAndGroup)
            return
        }
        if (activeGroupObserversJob?.isActive != true) {
            ensureGroupObservers(group.inviteCode)
        }
        viewModelScope.launch {
            pushRetryAttempt = 0
            pushActiveTripToCloudInternal(group, notifyOnSuccess = true)
        }
    }

    override fun sendFamilyGroupChat(text: String, isImportant: Boolean) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        val sender = resolveDefaultActorName()
        val avatar = (uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull())?.avatarEmoji ?: "chat"
        val group = _activeFamilyGroup.value
        AppHapticsManager.play(appContext, HapticPattern.TICK)
        if (group != null && _googleAuthState.value.isSignedIn) {
            viewModelScope.launch {
                familySyncRepo.sendFamilyChatMessage(group, sender, avatar, cleaned, isImportant, currentLanguage())
                    .onFailure {
                        showToast(currentStrings().services.toastChatSendErrorFmt.format(it.localizedMessage ?: it.message ?: ""))
                    }
            }
        } else {
            sendChatMessage(sender, cleaned)
        }
    }

    override fun sendFamilyCheckIn(state: CheckInStateCode, note: String, areaLabel: String) {
        val lang = currentLanguage()
        val s = currentStrings(lang)
        val group = _activeFamilyGroup.value
        val actor = resolveDefaultActorName()
        val acc = uiState.value.activeAccount ?: uiState.value.accounts.firstOrNull()
        val role = acc?.familyRole ?: "家族"
        val avatar = acc?.avatarEmoji ?: "avatar_fox"
        val statusLabel = V70Translations.checkInLabel(state, lang)
        val detail = listOf(statusLabel, areaLabel.trim(), note.trim()).filter { it.isNotBlank() }.joinToString(" · ")

        if (group == null || !_googleAuthState.value.isSignedIn) {
            pushFamilyNotificationEvent(
                title = "$actor: $statusLabel",
                body = detail,
                category = if (state == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                isAlert = state == CheckInStateCode.NEED_HELP
            )
            sendChatMessage(actor, "[$statusLabel] $detail")
            showToast(statusLabel)
            return
        }

        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            familySyncRepo.updateMemberCheckIn(
                groupCode = group.inviteCode,
                memberName = actor,
                memberRole = role,
                memberAvatar = avatar,
                checkInState = state.name,
                checkInNote = note,
                checkInArea = areaLabel,
                language = lang
            ).onSuccess { updatedGroup ->
                _activeFamilyGroup.value = updatedGroup
                pushFamilyNotificationEvent(
                    title = "$actor: $statusLabel",
                    body = detail,
                    category = if (state == CheckInStateCode.NEED_HELP) "ALERT" else "CHECKIN",
                    isAlert = state == CheckInStateCode.NEED_HELP
                )
                AppHapticsManager.play(
                    appContext,
                    if (state == CheckInStateCode.NEED_HELP) HapticPattern.WARNING else HapticPattern.SUCCESS
                )
                showToast(statusLabel)
            }.onFailure { err ->
                showToast(err.localizedMessage ?: s.services.syncErrorShort)
            }
            _isFamilySyncBusy.value = false
        }
    }

    override fun markFamilyAlertsRead() {
        _unreadFamilyAlertCount.value = 0
    }
}
