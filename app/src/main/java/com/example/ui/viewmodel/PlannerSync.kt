package com.example.ui.viewmodel

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V70Translations
import com.example.data.db.AppDatabase
import com.example.data.models.TravelPlan
import com.example.data.sync.FamilyGroupDoc
import com.example.data.sync.FamilySyncStateDoc
import com.example.data.sync.FamilySyncTripPayload
import com.example.data.sync.FirestoreFamilySyncRepository
import com.example.data.sync.StaleSyncException
import com.example.data.sync.isTransientFirestoreError
import com.example.domain.SyncConflictMergeEngine
import com.example.domain.TripAnalyticsEngine
import com.example.domain.TripSnapshotBundle
import com.example.domain.TripThreeWayMerge
import com.example.service.AppNotificationHelper
import com.example.service.FamilyNotificationEventUi
import com.example.service.web.ShioriSyncBridge
import com.example.ui.state.SyncConflictUi
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Sends edits to the family, receives theirs and combines both. */
abstract class PlannerSync(application: Application) : PlannerBackup(application) {
    private val _isOffline = MutableStateFlow(false)
    private val _familyNotificationFeed = MutableStateFlow<List<FamilyNotificationEventUi>>(emptyList())
    protected val _unreadFamilyAlertCount = MutableStateFlow(0)
    private val syncApplyMutex = Mutex()
    private val syncPushMutex = Mutex()
    private val remoteMutex = Mutex()
    protected val _syncStatusLabel = MutableStateFlow(
        AppLocalization.stringsFor(AppLanguage.SYSTEM).services.syncLocalOnly
    )
    protected val _isFamilySyncBusy = MutableStateFlow(false)
    protected val _pendingSyncConflicts = MutableStateFlow<List<SyncConflict>>(emptyList())
    protected val _dirtyPlanSyncIds = MutableStateFlow<Set<String>>(emptySet())

    private var autoPushJob: Job? = null
    protected var pushRetryJob: Job? = null
    protected var pushRetryAttempt: Int = 0
    protected var sharedDocMembersById: Map<String, List<String>> = emptyMap()
    protected val sharedWithMembers = mutableSetOf<String>()
    protected var networkCallback: ConnectivityManager.NetworkCallback? = null
    internal var pushTransportForTest: (suspend (FamilySyncTripPayload, Int) -> Result<Int>)? = null
    protected val pendingPushPlanIds = LinkedHashSet<Int>()
    private val syncBaseWriter = Dispatchers.IO.limitedParallelism(1)
    private val lastSyncedPayloadBySyncId = mutableMapOf<String, String>()
    private val baselineVersions = mutableMapOf<String, Int>()

    private class Sent(val payload: FamilySyncTripPayload, val version: Int)

    /** Versions that were sent without an answer, so they may or may not be in the cloud. */
    private val unansweredBySyncId = mutableMapOf<String, List<Sent>>()
    private val lastSyncedContentHashBySyncId = mutableMapOf<String, Int>()
    private val lastSyncedSemanticBySyncId = mutableMapOf<String, String>()
    private val lastKnownVersionBySyncId = mutableMapOf<String, Int>()
    protected val lastObservedDocSigById = mutableMapOf<String, String>()
    private val recentLocalMutationTokens = LinkedHashSet<String>()
    private val recentLocalSemanticDigestsBySyncId = mutableMapOf<String, LinkedHashSet<String>>()
    private val latestEditSeqByPlanId = mutableMapOf<Int, Long>()
    private val latestEditSeqBySyncId = mutableMapOf<String, Long>()
    private val inFlightPushSyncIds = mutableSetOf<String>()
    private val editSeqGenerator = AtomicLong(1L)
    private val acknowledgedConflictSignatures = mutableSetOf<String>()
    @Volatile
    protected var testAuthOverride: Pair<String, String>? = null

    @Synchronized
    private fun rememberLocalMutationToken(token: String) {
        if (token.isBlank()) return
        recentLocalMutationTokens.add(token)
        while (recentLocalMutationTokens.size > 120) {
            val first = recentLocalMutationTokens.firstOrNull() ?: break
            recentLocalMutationTokens.remove(first)
        }
        ShioriSyncBridge.rememberLocalMutationToken(appContext, token)
    }

    @Synchronized
    private fun isKnownLocalMutationToken(token: String): Boolean =
        token.isNotBlank() && (
            recentLocalMutationTokens.contains(token) ||
                ShioriSyncBridge.isKnownLocalMutationToken(appContext, token)
            )

    @Synchronized
    private fun rememberLocalSemanticDigest(syncId: String, semanticDigest: String) {
        if (syncId.isBlank() || semanticDigest.isBlank()) return
        val set = recentLocalSemanticDigestsBySyncId.getOrPut(syncId) { LinkedHashSet() }
        set.remove(semanticDigest)
        set.add(semanticDigest)
        while (set.size > 16) {
            val first = set.firstOrNull() ?: break
            set.remove(first)
        }
        ShioriSyncBridge.rememberLocalSemanticDigest(appContext, syncId, semanticDigest)
    }

    @Synchronized
    private fun isKnownLocalSemanticDigest(syncId: String, semanticDigest: String): Boolean =
        syncId.isNotBlank() && semanticDigest.isNotBlank() && (
            recentLocalSemanticDigestsBySyncId[syncId]?.contains(semanticDigest) == true ||
                ShioriSyncBridge.isKnownLocalSemanticDigest(appContext, syncId, semanticDigest)
            )

    private fun versionStorageKey(groupCode: String, syncId: String): String =
        if (groupCode.isNotBlank()) "$groupCode:$syncId" else syncId

    @Synchronized
    private fun getKnownVersion(syncId: String, groupCode: String = ""): Int {
        if (syncId.isBlank()) return 0
        val key = versionStorageKey(groupCode, syncId)
        val mem = lastKnownVersionBySyncId[key] ?: 0
        val persisted = ShioriSyncBridge.getKnownSyncVersion(appContext, key)
        val best = maxOf(mem, persisted)
        if (best > mem) lastKnownVersionBySyncId[key] = best
        return best
    }

    @Synchronized
    private fun recordKnownVersion(syncId: String, version: Int, groupCode: String = "") {
        if (syncId.isBlank() || version <= 0) return
        val key = versionStorageKey(groupCode, syncId)
        val prev = getKnownVersion(syncId, groupCode)
        val best = maxOf(prev, version)
        lastKnownVersionBySyncId[key] = best
        ShioriSyncBridge.rememberKnownSyncVersion(appContext, key, best)
    }

    private fun isPlanPendingOrInFlight(planId: Int?, syncId: String?): Boolean = synchronized(pendingPushPlanIds) {
        val pendingById = planId != null && planId > 0 && pendingPushPlanIds.contains(planId)
        val inFlight = !syncId.isNullOrBlank() && inFlightPushSyncIds.contains(syncId)
        pendingById || inFlight
    }

    protected fun setTripUnsynced(syncId: String, unsynced: Boolean) {
        _dirtyPlanSyncIds.value = if (unsynced) _dirtyPlanSyncIds.value + syncId else _dirtyPlanSyncIds.value - syncId
        ShioriSyncBridge.setTripUnsynced(appContext, observedGroupCode, syncId, unsynced)
    }

    /** Forgets what was synced with the previous group. Its unsent edits stay saved under that group. */
    protected fun resetSyncStateForGroupChange() {
        lastKnownVersionBySyncId.clear()
        lastSyncedPayloadBySyncId.clear()
        synchronized(unansweredBySyncId) { unansweredBySyncId.clear() }
        synchronized(baselineVersions) { baselineVersions.clear() }
        lastSyncedContentHashBySyncId.clear()
        lastSyncedSemanticBySyncId.clear()
        synchronized(pendingPushPlanIds) { pendingPushPlanIds.clear() }
        _dirtyPlanSyncIds.value = emptySet()
        _pendingSyncConflicts.value = emptyList()
    }

    private fun rememberAcknowledgedConflict(sig: String) {
        if (sig.isBlank()) return
        acknowledgedConflictSignatures.add(sig)
        ShioriSyncBridge.addAcknowledgedConflictSignature(appContext, sig)
    }

    private fun isConflictAcknowledged(sig: String): Boolean =
        sig.isNotBlank() && (
            acknowledgedConflictSignatures.contains(sig) ||
                ShioriSyncBridge.isConflictSignatureAcknowledged(appContext, sig)
            )

    override val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()
    override val familyNotificationFeed: StateFlow<List<FamilyNotificationEventUi>> = _familyNotificationFeed.asStateFlow()
    override val unreadFamilyAlertCount: StateFlow<Int> = _unreadFamilyAlertCount.asStateFlow()
    override val syncStatusLabel: StateFlow<String> = _syncStatusLabel.asStateFlow()
    override val isFamilySyncBusy: StateFlow<Boolean> = _isFamilySyncBusy.asStateFlow()
    override val pendingSyncConflicts: StateFlow<List<SyncConflictUi>> = _pendingSyncConflicts
        .map { list -> list.map { it.toUi() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dirtyPlanSyncIds: StateFlow<Set<String>> = _dirtyPlanSyncIds.asStateFlow()

    protected var savedGroupJob: Job? = null

    protected var observedGroupCode: String = ""

    protected fun pushFamilyNotificationEvent(
        title: String,
        body: String,
        category: String = "SYNC",
        isAlert: Boolean = false
    ) {
        val evt = FamilyNotificationEventUi(
            id = UUID.randomUUID().toString().take(12),
            title = title,
            body = body,
            category = category,
            isAlert = isAlert,
            timestampMs = System.currentTimeMillis()
        )
        _familyNotificationFeed.value = (listOf(evt) + _familyNotificationFeed.value).take(30)
        _unreadFamilyAlertCount.value = (_unreadFamilyAlertCount.value + 1).coerceAtMost(99)
        if (isAlert) {
            AppNotificationHelper.showCareAlert(appContext, title, body, currentLanguage())
        }
    }

    protected fun flushPendingPushesIfAny(group: FamilyGroupDoc) {
        val idsToFlush = synchronized(pendingPushPlanIds) {
            if (pendingPushPlanIds.isEmpty()) emptyList()
            else {
                val copy = pendingPushPlanIds.toList()
                pendingPushPlanIds.clear()
                copy
            }
        }
        if (idsToFlush.isEmpty()) return
        viewModelScope.launch {
            idsToFlush.forEach { pid ->
                pushPlanByIdToCloudInternal(group, pid, notifyOnSuccess = false)
            }
        }
    }

    override fun markPlanDirty(planId: Int) = markPlanDirty(planId, editSeqGenerator.getAndIncrement())

    private fun markPlanDirty(planId: Int, seq: Long) {
        if (planId <= 0) return
        val immediatePlan = uiState.value.plans.find { it.id == planId }
            ?: uiState.value.activePlan?.takeIf { it.id == planId }
        synchronized(pendingPushPlanIds) {
            pendingPushPlanIds.add(planId)
            latestEditSeqByPlanId[planId] = maxOf(latestEditSeqByPlanId[planId] ?: 0L, seq)
            if (immediatePlan != null && immediatePlan.syncId.isNotBlank()) {
                latestEditSeqBySyncId[immediatePlan.syncId] = maxOf(latestEditSeqBySyncId[immediatePlan.syncId] ?: 0L, seq)
            }
        }
        if (immediatePlan != null && immediatePlan.syncId.isNotBlank()) {
            setTripUnsynced(immediatePlan.syncId, true)
        }
        viewModelScope.launch {
            val plan = repo.allTravelPlans.first().find { it.id == planId } ?: return@launch
            if (plan.syncId.isNotBlank()) {
                val shouldMarkDirty = synchronized(pendingPushPlanIds) {
                    latestEditSeqByPlanId[planId] = maxOf(latestEditSeqByPlanId[planId] ?: 0L, seq)
                    val latestSyncSeq = latestEditSeqBySyncId[plan.syncId] ?: 0L
                    latestEditSeqBySyncId[plan.syncId] = maxOf(latestSyncSeq, seq)
                    planId in pendingPushPlanIds && latestSyncSeq <= seq
                }
                if (shouldMarkDirty) {
                    setTripUnsynced(plan.syncId, true)
                }
            }
        }
    }

    private fun syncBaseFile(groupCode: String, syncId: String) = java.io.File(
        java.io.File(appContext.filesDir, "sync_base"),
        "${groupCode}_$syncId".replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"
    )

    /** What the cloud holds, kept across restarts so that edits made offline can still be combined with others'. */
    private fun rememberSyncedBaseline(
        syncId: String,
        payloadJson: String,
        semantic: String,
        groupCode: String,
        version: Int
    ) {
        synchronized(baselineVersions) {
            val key = versionStorageKey(groupCode, syncId)
            // Answers and news overtake each other, and an older version must not become the common ground again.
            if (version < (baselineVersions[key] ?: 0)) return
            baselineVersions[key] = version
        }
        // This says nothing about what was sent to follow it, however late or often it is heard.
        synchronized(unansweredBySyncId) {
            unansweredBySyncId[syncId] = unansweredBySyncId[syncId].orEmpty().filter { it.version > version }
        }
        viewModelScope.launch(syncBaseWriter) {
            runCatching {
                val file = syncBaseFile(groupCode, syncId)
                file.parentFile?.mkdirs()
                val temp = java.io.File(file.path + ".tmp")
                temp.writeText(payloadJson)
                temp.renameTo(file)
            }
        }
        lastSyncedPayloadBySyncId[syncId] = payloadJson
        lastSyncedContentHashBySyncId[syncId] = semantic.hashCode()
        lastSyncedSemanticBySyncId[syncId] = semantic
    }

    /** The user chose to keep the local trip, so the next push may replace this remote version. */
    private fun acceptLocalOver(conflict: SyncConflict) {
        recordKnownVersion(conflict.planSyncId, conflict.remoteVersion, _activeFamilyGroup.value?.inviteCode ?: observedGroupCode)
        rememberSyncedBaseline(
            conflict.planSyncId,
            FirestoreFamilySyncRepository.encodeSyncPayload(conflict.payload),
            semanticDigestOf(conflict.payload),
            _activeFamilyGroup.value?.inviteCode ?: observedGroupCode,
            conflict.remoteVersion
        )
    }

    private fun buildConflictSignature(remoteSyncId: String, version: Int, semanticDigest: String): String =
        "$remoteSyncId:$version:$semanticDigest"

    internal fun setAuthStateForTest(uid: String, displayName: String = "Test User") {
        testAuthOverride = if (uid.isBlank()) null else uid to displayName
        _googleAuthState.value = _googleAuthState.value.copy(
            isSignedIn = uid.isNotBlank(),
            uid = uid,
            displayName = displayName
        )
    }

    internal suspend fun handleIncomingRemoteSyncDoc(syncDoc: FamilySyncStateDoc) {
        applyRemoteTripSnapshotIfNew(syncDoc)
    }

    /** One at a time: news and the answer to a push may bring two versions of the same trip at once. */
    protected suspend fun applyRemoteTripSnapshotIfNew(syncDoc: FamilySyncStateDoc, askAgain: Boolean = false) =
        remoteMutex.withLock { takeInRemoteTrip(syncDoc, askAgain) }

    private suspend fun takeInRemoteTrip(syncDoc: FamilySyncStateDoc, askAgain: Boolean) {
        val currentUid = _googleAuthState.value.uid
            .ifBlank { familySyncRepo.currentUserUid().orEmpty() }
            .ifBlank { testAuthOverride?.first.orEmpty() }
        val localDeviceId = ShioriSyncBridge.getOrCreateDeviceId(appContext)
        val payload = withContext(Dispatchers.Default) {
            FirestoreFamilySyncRepository.decodeSyncPayload(syncDoc.payloadJson)
        }?.let { withWhatIsKnownHere(it) } ?: return
        val remoteSyncId = payload.plan.syncId.ifBlank { syncDoc.id.removePrefix("plan_") }

        // Local optimistic Firestore write echo before server ack must never trigger a remote notification or conflict
        if (syncDoc.hasPendingWrites) {
            return
        }

        val knownVer = getKnownVersion(remoteSyncId, syncDoc.groupCode)
        val knownJson = lastSyncedPayloadBySyncId[remoteSyncId]
        val remoteSemantic = withContext(Dispatchers.Default) { semanticDigestOf(payload) }
        val contentHash = remoteSemantic.hashCode()
        val knownHash = lastSyncedContentHashBySyncId[remoteSyncId]
        val knownSemantic = lastSyncedSemanticBySyncId[remoteSyncId]

        val isSameUid = currentUid.isNotBlank() &&
            syncDoc.updatedByUid.isNotBlank() &&
            syncDoc.updatedByUid == currentUid

        val existingPlans = repo.allTravelPlans.first()
        val exactSyncMatch = existingPlans.find { it.syncId.isNotBlank() && it.syncId == remoteSyncId }
        val fallbackMatch = if (exactSyncMatch == null) {
            existingPlans.find {
                it.title == payload.plan.title && it.startDateString == payload.plan.startDateString
            }
        } else null

        // Do not let an orphaned legacy Firestore doc (different syncId with same title/date) override or conflict with an already-synced local plan
        if (fallbackMatch != null && fallbackMatch.syncId.isNotBlank() && fallbackMatch.syncId != remoteSyncId) {
            val localAlreadyTrackedSeparately = getKnownVersion(fallbackMatch.syncId, syncDoc.groupCode) > 0 ||
                lastSyncedSemanticBySyncId.containsKey(fallbackMatch.syncId) ||
                _dirtyPlanSyncIds.value.contains(fallbackMatch.syncId) ||
                isPlanPendingOrInFlight(fallbackMatch.id, fallbackMatch.syncId)
            if (localAlreadyTrackedSeparately) {
                return
            }
        }
        val matchPlan = exactSyncMatch ?: fallbackMatch

        val localSemantic = if (matchPlan != null) semanticDigestOf(buildPayloadForPlan(matchPlan)) else null
        val isPendingOrInFlight = isPlanPendingOrInFlight(matchPlan?.id, matchPlan?.syncId ?: remoteSyncId)
        val isDirty = _dirtyPlanSyncIds.value.contains(remoteSyncId) ||
            (matchPlan != null && _dirtyPlanSyncIds.value.contains(matchPlan.syncId)) ||
            // An edit whose mark was just cleared by the answer to the push before it.
            (knownSemantic != null && localSemantic != null && localSemantic != knownSemantic)

        val isOwnDeviceEcho =
            (payload.clientDeviceId.isNotBlank() && payload.clientDeviceId == localDeviceId) ||
                isKnownLocalMutationToken(payload.mutationToken) ||
                // Only versions from before devices were named: anyone may bring back what this phone once sent.
                (payload.clientDeviceId.isBlank() && isKnownLocalSemanticDigest(remoteSyncId, remoteSemantic))

        if (isOwnDeviceEcho) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            // Edits made since are built on this version, also when its answer was lost on the way back.
            if (syncDoc.version >= knownVer) {
                rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode, syncDoc.version)
            }
            if (!isPendingOrInFlight && (localSemantic == null || localSemantic == remoteSemantic)) {
                setTripUnsynced(remoteSyncId, false)
            }
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.format(syncDoc.groupCode)
            return
        }

        // Never regress onto a strictly older Firestore version
        if (knownVer > 0 && syncDoc.version < knownVer) {
            return
        }

        if (syncDoc.version <= knownVer &&
            (syncDoc.payloadJson == knownJson || remoteSemantic == knownSemantic || contentHash == knownHash)
        ) {
            return
        }

        if (isSameUid && syncDoc.version <= knownVer && (isDirty || isPendingOrInFlight)) {
            return
        }

        // Semantic DB guard: if the local Room DB ALREADY has identical semantic content, this snapshot is a harmless self/duplicate echo!
        if (matchPlan != null && localSemantic == remoteSemantic) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode, syncDoc.version)
            if (!isPendingOrInFlight) setTripUnsynced(remoteSyncId, false)
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            _syncStatusLabel.value = currentStrings().services.syncCompleteFmt.format(syncDoc.groupCode)
            return
        }

        // The cloud still holds the version these unsent edits were built on, so there is nothing to merge.
        if (syncDoc.version <= knownVer && (isDirty || isPendingOrInFlight)) {
            rememberSyncedBaseline(remoteSyncId, syncDoc.payloadJson, remoteSemantic, syncDoc.groupCode, syncDoc.version)
            return
        }

        val currentOpenId = _selectedTravelId.value.takeIf { it > 0 } ?: uiState.value.activePlan?.id ?: -1
        val isCurrentlyOpen = matchPlan != null && matchPlan.id == currentOpenId
        val isLocallyDirty = isDirty || isPendingOrInFlight
        val s = currentStrings()

        val landed = TripThreeWayMerge.landed(
            synchronized(unansweredBySyncId) { unansweredBySyncId[remoteSyncId].orEmpty() },
            { it.payload.mutationToken }, payload.mutationToken, payload.builtOn
        )?.payload
        val mergedWithLocal = if (isLocallyDirty && matchPlan != null) {
            (knownJson ?: withContext(Dispatchers.IO) { syncBaseFile(syncDoc.groupCode, remoteSyncId).takeIf { it.isFile }?.readText() })
                ?.let { base ->
                    val localPayload = buildPayloadForPlan(matchPlan)
                    withContext(Dispatchers.Default) {
                        (landed ?: FirestoreFamilySyncRepository.decodeSyncPayload(base))
                            ?.let { mergeWithRemote(base = it, local = localPayload, remote = payload, sameUser = isSameUid) }
                    }
                }
        } else null
        if (mergedWithLocal != null && matchPlan != null) {
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
            val hasLocalDelta = withContext(Dispatchers.Default) { semanticDigestOf(mergedWithLocal) } != remoteSemantic
            val applied = applyPayloadToDatabase(
                payload = mergedWithLocal,
                existingMatch = matchPlan,
                syncIdKey = remoteSyncId,
                version = syncDoc.version,
                rawJson = syncDoc.payloadJson,
                switchSelectionIfNone = (currentOpenId <= 0),
                statusMessage = s.services.syncRealtimeActiveFmt.format(syncDoc.groupCode),
                groupCode = syncDoc.groupCode,
                preserveLocalDirty = hasLocalDelta,
                syncedSemantic = remoteSemantic,
                expectedLocal = localSemantic
            )
            if (!applied) return takeInRemoteTrip(syncDoc, askAgain)
            if (hasLocalDelta) scheduleCloudSync(matchPlan.id)
            return
        }

        // Own Google account edits from another install/device or pre-push server state MUST NEVER trigger an external-person conflict toast.
        if (isSameUid) {
            recordKnownVersion(remoteSyncId, syncDoc.version, syncDoc.groupCode)
            if (isLocallyDirty) {
                // Keep unpushed local changes protected; bumped knownVer guarantees our upcoming push supersedes cloud.
                return
            }
            if (syncDoc.version <= knownVer && isCurrentlyOpen) {
                return
            }
            val applied = applyPayloadToDatabase(
                payload = payload,
                existingMatch = matchPlan,
                syncIdKey = remoteSyncId,
                version = syncDoc.version,
                rawJson = syncDoc.payloadJson,
                switchSelectionIfNone = (currentOpenId <= 0),
                statusMessage = s.services.syncCompleteFmt.format(syncDoc.groupCode),
                groupCode = syncDoc.groupCode,
                expectedLocal = localSemantic
            )
            if (!applied) return takeInRemoteTrip(syncDoc, askAgain)
            return
        }

        // External actor: only raise confirmation when local unpushed edits ACTUALLY conflict with incoming remote changes.
        val isDifferentUid = syncDoc.updatedByUid.isNotBlank() &&
            (currentUid.isBlank() || syncDoc.updatedByUid != currentUid)

        if (isDifferentUid && isLocallyDirty) {
            val sig = buildConflictSignature(remoteSyncId, syncDoc.version, remoteSemantic)
            if (_pendingSyncConflicts.value.any { it.signature == sig }) return
            // "Decide later" hides the question until the next local edit would overwrite the remote one.
            if (!askAgain && isConflictAcknowledged(sig)) return

            val localSnap = if (matchPlan != null) {
                val lp = buildPayloadForPlan(matchPlan)
                TripSnapshotBundle(
                    plan = lp.plan,
                    timeline = lp.timeline,
                    checklist = lp.checklist,
                    foodPlans = lp.foodPlans,
                    wishPlaces = lp.wishPlaces,
                    stickyNotes = lp.stickyNotes,
                    roomAllocations = lp.roomAllocations,
                    expenses = lp.expenses,
                    budget = lp.budget
                )
            } else null
            val remoteSnap = TripSnapshotBundle(
                plan = payload.plan,
                timeline = payload.timeline,
                checklist = payload.checklist,
                foodPlans = payload.foodPlans,
                wishPlaces = payload.wishPlaces,
                stickyNotes = payload.stickyNotes,
                roomAllocations = payload.roomAllocations,
                expenses = payload.expenses,
                budget = payload.budget
            )
            val diffUi = localSnap?.let { SyncConflictMergeEngine.computeDiffUi(it, remoteSnap) { day -> AppLocalization.stringsFor(AppLanguage.SYSTEM).itinerary.dayLabelFmt.format(day) } }

            val conflict = SyncConflict(
                docId = syncDoc.id,
                planSyncId = remoteSyncId,
                planTitle = payload.plan.title,
                updatedByName = syncDoc.updatedByName.ifBlank { s.services.defaultRoleFamily },
                remoteVersion = syncDoc.version,
                payload = payload,
                isCurrentlyOpen = isCurrentlyOpen,
                signature = sig,
                diff = diffUi
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value
                .filterNot { it.planSyncId == remoteSyncId } + conflict
            AppHapticsManager.play(appContext, HapticPattern.WARNING)
            pushFamilyNotificationEvent(
                title = conflict.planTitle,
                body = s.collab.conflictGuardSubFmt.format(conflict.updatedByName, conflict.planTitle),
                category = "ALERT",
                isAlert = true
            )
            showToast(s.collab.conflictGuardSubFmt.format(conflict.updatedByName, conflict.planTitle))
            return
        }

        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == remoteSyncId }
        val applied = applyPayloadToDatabase(
            payload = payload,
            existingMatch = matchPlan,
            syncIdKey = remoteSyncId,
            version = syncDoc.version,
            rawJson = syncDoc.payloadJson,
            switchSelectionIfNone = (currentOpenId <= 0),
            statusMessage = s.services.syncCompleteFmt.format(syncDoc.groupCode),
            groupCode = syncDoc.groupCode,
            expectedLocal = localSemantic
        )
        if (!applied) return takeInRemoteTrip(syncDoc, askAgain)
    }

    /** Returns false, changing nothing, when the trip was edited here since [expectedLocal] was read. */
    private suspend fun applyPayloadToDatabase(
        payload: FamilySyncTripPayload,
        existingMatch: TravelPlan?,
        syncIdKey: String,
        version: Int,
        rawJson: String,
        switchSelectionIfNone: Boolean,
        statusMessage: String,
        groupCode: String = "",
        preserveLocalDirty: Boolean = false,
        syncedSemantic: String? = null,
        expectedLocal: String? = null
    ): Boolean {
        syncApplyMutex.withLock {
            suppressAutoPush = true
            suppressAutoBackup = true
            try {
                val nowMs = System.currentTimeMillis()
                val normalizedPlan = if (payload.plan.syncId.isBlank()) payload.plan.copy(syncId = syncIdKey) else payload.plan
                val repairedTimeline = TripAnalyticsEngine.repairLegacyTimelineSortOrders(payload.timeline)
                val targetId = AppDatabase.getDatabase(appContext).withTransaction {
                    if (existingMatch != null && expectedLocal != null) {
                        // A push that was answered meanwhile already holds something newer.
                        if (version < getKnownVersion(syncIdKey, groupCode)) return@withTransaction null
                        val local = repo.dao.getTravelPlanById(existingMatch.id).first()
                        if (local == null || semanticDigestOf(buildPayloadForPlan(local)) != expectedLocal) return@withTransaction null
                    }
                    repo.dao.replaceTripSyncData(
                        targetPlan = normalizedPlan.copy(id = existingMatch?.id ?: 0, updatedAt = nowMs),
                        insertNewPlan = existingMatch == null,
                        timeline = repairedTimeline,
                        checklist = payload.checklist,
                        foodPlans = payload.foodPlans,
                        wishPlaces = payload.wishPlaces,
                        stickyNotes = payload.stickyNotes,
                        roomAllocations = payload.roomAllocations,
                        expenses = payload.expenses,
                        budget = payload.budget
                    )
                } ?: return false
                val semantic = syncedSemantic ?: withContext(Dispatchers.Default) { semanticDigestOf(payload) }
                // Both at once: a push in between would name the wrong version as the one it was built on.
                recordKnownVersion(syncIdKey, version, groupCode)
                // The baseline is what the cloud holds. With a merged payload that differs from what is saved
                // here; recording the merged one would make the follow-up push look already done.
                rememberSyncedBaseline(
                    syncIdKey,
                    rawJson,
                    semantic,
                    groupCode,
                    version
                )

                if (!preserveLocalDirty) {
                    setTripUnsynced(syncIdKey, false)
                }
                if (switchSelectionIfNone) {
                    _selectedTravelId.value = targetId
                    settings.setActiveTravelId(targetId)
                }
                ShioriSyncBridge.notifyAppRevision()
                _syncStatusLabel.value = statusMessage
            } finally {
                suppressAutoPush = false
                suppressAutoBackup = false
            }
        }
        scheduleFullCloudAutoBackup()
        return true
    }

    override fun dismissSyncConflict(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        }
        val sig = internal?.signature?.ifBlank { conflict.signature } ?: conflict.signature
        if (sig.isNotBlank()) {
            rememberAcknowledgedConflict(sig)
        }
        _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
    }

    override fun resolveSyncConflictApplyRemote(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        viewModelScope.launch {
            val s = currentStrings()
            val existingPlans = repo.allTravelPlans.first()
            val matchPlan = existingPlans.find { it.syncId == internal.planSyncId }
                ?: existingPlans.find {
                    it.title == internal.payload.plan.title &&
                        it.startDateString == internal.payload.plan.startDateString
                }
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(internal.payload)
            val msg = s.services.toastConflictsApplyRemoteFmt.format(internal.planTitle, internal.updatedByName)
            applyPayloadToDatabase(
                payload = internal.payload,
                existingMatch = matchPlan,
                syncIdKey = internal.planSyncId,
                version = internal.remoteVersion,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = msg,
                groupCode = _activeFamilyGroup.value?.inviteCode.orEmpty()
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    override fun resolveSyncConflictKeepLocal(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        }
        val sig = internal?.signature?.ifBlank { conflict.signature } ?: conflict.signature
        if (sig.isNotBlank()) rememberAcknowledgedConflict(sig)
        internal?.let { acceptLocalOver(it) }
        viewModelScope.launch {
            val s = currentStrings()
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == conflict.planSyncId }
            val matchPlan = repo.allTravelPlans.first().find { it.syncId == conflict.planSyncId }
            val group = _activeFamilyGroup.value
            if (matchPlan != null && group != null && _googleAuthState.value.isSignedIn) {
                pushPlanByIdToCloudInternal(group, matchPlan.id, notifyOnSuccess = false)
            }
            AppHapticsManager.play(appContext, HapticPattern.CLICK)
            showToast(s.services.toastConflictsKeepLocalFmt.format(conflict.planTitle))
        }
    }

    override fun resolveSyncConflictDuplicate(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        acceptLocalOver(internal)
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val newSyncId = UUID.randomUUID().toString()
            val clonedPlan = internal.payload.plan.copy(
                id = 0,
                syncId = newSyncId,
                title = "${internal.payload.plan.title} ${sharedCopySuffix(lang)}"
            )
            val clonedPayload = internal.payload.copy(plan = clonedPlan)
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(clonedPayload)
            val msg = s.services.toastConflictsDuplicateFmt.format(clonedPlan.title)
            applyPayloadToDatabase(
                payload = clonedPayload,
                existingMatch = null,
                syncIdKey = newSyncId,
                version = 1,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = msg
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    override fun resolveSyncConflictMergeBoth(conflict: SyncConflictUi) {
        val internal = _pendingSyncConflicts.value.find {
            it.planSyncId == conflict.planSyncId && it.docId == conflict.docId
        } ?: return
        if (internal.signature.isNotBlank()) rememberAcknowledgedConflict(internal.signature)
        viewModelScope.launch {
            val lang = currentLanguage()
            val s = currentStrings(lang)
            val existingPlans = repo.allTravelPlans.first()
            val matchPlan = existingPlans.find { it.syncId == internal.planSyncId }
                ?: existingPlans.find {
                    it.title == internal.payload.plan.title &&
                        it.startDateString == internal.payload.plan.startDateString
                }
            val localSnap = if (matchPlan != null) {
                val lp = buildPayloadForPlan(matchPlan)
                TripSnapshotBundle(
                    plan = lp.plan,
                    timeline = lp.timeline,
                    checklist = lp.checklist,
                    foodPlans = lp.foodPlans,
                    wishPlaces = lp.wishPlaces,
                    stickyNotes = lp.stickyNotes,
                    roomAllocations = lp.roomAllocations,
                    expenses = lp.expenses,
                    budget = lp.budget
                )
            } else {
                TripSnapshotBundle(plan = internal.payload.plan)
            }
            val remoteSnap = TripSnapshotBundle(
                plan = internal.payload.plan,
                timeline = internal.payload.timeline,
                checklist = internal.payload.checklist,
                foodPlans = internal.payload.foodPlans,
                wishPlaces = internal.payload.wishPlaces,
                stickyNotes = internal.payload.stickyNotes,
                roomAllocations = internal.payload.roomAllocations,
                expenses = internal.payload.expenses,
                budget = internal.payload.budget
            )
            val merged = SyncConflictMergeEngine.mergeNonDuplicates(localSnap, remoteSnap)
            val mergedPayload = internal.payload.copy(
                plan = merged.plan,
                timeline = merged.timeline,
                checklist = merged.checklist,
                foodPlans = merged.foodPlans,
                wishPlaces = merged.wishPlaces,
                stickyNotes = merged.stickyNotes,
                roomAllocations = merged.roomAllocations,
                expenses = merged.expenses,
                budget = merged.budget
            )
            val rawJson = FirestoreFamilySyncRepository.encodeSyncPayload(internal.payload)
            val msg = V70Translations.forLanguage(lang).conflictMergeBothBtn + ": ${merged.plan.title}"
            applyPayloadToDatabase(
                payload = mergedPayload,
                existingMatch = matchPlan,
                syncIdKey = internal.planSyncId,
                version = internal.remoteVersion,
                rawJson = rawJson,
                switchSelectionIfNone = false,
                statusMessage = s.services.syncRealtimeActiveFmt.format(_activeFamilyGroup.value?.inviteCode.orEmpty()),
                groupCode = _activeFamilyGroup.value?.inviteCode.orEmpty(),
                preserveLocalDirty = true,
                syncedSemantic = semanticDigestOf(internal.payload)
            )
            _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == internal.planSyncId }
            if (matchPlan != null) scheduleCloudSync(matchPlan.id)
            AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
            showToast(msg)
        }
    }

    override fun scheduleCloudSync(editedPlanId: Int?) {
        val targetId = editedPlanId ?: resolveActiveTravelId()
        val editSeq = editSeqGenerator.getAndIncrement()
        if (targetId != null && targetId > 0) {
            synchronized(pendingPushPlanIds) {
                pendingPushPlanIds.add(targetId)
                latestEditSeqByPlanId[targetId] = maxOf(latestEditSeqByPlanId[targetId] ?: 0L, editSeq)
            }
            markPlanDirty(targetId, editSeq)
        }
        scheduleFullCloudAutoBackup()

        if (suppressAutoPush) return
        val group = _activeFamilyGroup.value ?: return
        if (!_googleAuthState.value.isSignedIn) return

        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            delay(150L)
            val idsToPush = synchronized(pendingPushPlanIds) {
                val copy = pendingPushPlanIds.toList()
                pendingPushPlanIds.clear()
                copy
            }
            val currentGroup = _activeFamilyGroup.value ?: group
            withContext(NonCancellable) {
                if (idsToPush.isEmpty()) {
                    pushActiveTripToCloudInternal(currentGroup, notifyOnSuccess = false)
                } else {
                    idsToPush.forEach { pid ->
                        pushPlanByIdToCloudInternal(currentGroup, pid, notifyOnSuccess = false)
                    }
                }
            }
        }
    }

    private suspend fun withWhatIsKnownHere(payload: FamilySyncTripPayload): FamilySyncTripPayload {
        if (payload.schemaVersion >= TripThreeWayMerge.FORMAT || payload.plan.syncId.isBlank()) return payload
        val mine = repo.allTravelPlans.first().find { it.syncId == payload.plan.syncId } ?: return payload
        return payload.copy(
            timeline = TripThreeWayMerge.knownStops(payload.timeline, repo.getTimeline(mine.id).first()),
            checklist = TripThreeWayMerge.knownThings(payload.checklist, repo.getChecklist(mine.id).first())
        )
    }

    private suspend fun buildPayloadForPlan(plan: TravelPlan): FamilySyncTripPayload = coroutineScope {
        val timelineDef = async { repo.getTimeline(plan.id).first() }
        val checklistDef = async { repo.getChecklist(plan.id).first() }
        val foodDef = async { repo.getFoodPlans(plan.id).first() }
        val wishDef = async { repo.getWishPlaces(plan.id).first() }
        val stickyDef = async { repo.getStickyNotes(plan.id).first() }
        val roomDef = async { repo.getRoomAllocations(plan.id).first() }
        val expensesDef = async { repo.getExpenses(plan.id).first() }
        val budgetDef = async { repo.getBudget(plan.id).first() }
        FamilySyncTripPayload(
            schemaVersion = TripThreeWayMerge.FORMAT,
            plan = plan,
            timeline = timelineDef.await(),
            checklist = checklistDef.await(),
            foodPlans = foodDef.await(),
            wishPlaces = wishDef.await(),
            stickyNotes = stickyDef.await(),
            roomAllocations = roomDef.await(),
            expenses = expensesDef.await(),
            budget = budgetDef.await()
        )
    }

    protected suspend fun pushActiveTripToCloudInternal(group: FamilyGroupDoc, notifyOnSuccess: Boolean) {
        pushPlanByIdToCloudInternal(group, resolveActiveTravelId() ?: return, notifyOnSuccess)
    }

    private suspend fun pushPlanByIdToCloudInternal(
        group: FamilyGroupDoc,
        planId: Int,
        notifyOnSuccess: Boolean
    ): Boolean = syncPushMutex.withLock {
        withContext(NonCancellable) {
            val syncKey = repo.allTravelPlans.first().find { it.id == planId }?.syncId?.ifBlank { "shared_trip" }
                ?: return@withContext false
            // Both are read before the trip: what arrives or is edited while it is being read then makes the cloud
            // refuse this push, or gets a push of its own, and is never overwritten or taken as sent.
            val prevVer = getKnownVersion(syncKey, group.inviteCode)
            val pushSeq = synchronized(pendingPushPlanIds) {
                maxOf(latestEditSeqBySyncId[syncKey] ?: 0L, latestEditSeqByPlanId[planId] ?: 0L)
            }
            val plan = repo.allTravelPlans.first().find { it.id == planId } ?: return@withContext false
            val payload = buildPayloadForPlan(plan)
            val semantic = withContext(Dispatchers.Default) { semanticDigestOf(payload) }
            val latestKnownSyncSeq = synchronized(pendingPushPlanIds) { latestEditSeqBySyncId[syncKey] ?: 0L }
            if (!notifyOnSuccess && semantic == lastSyncedSemanticBySyncId[syncKey] && latestKnownSyncSeq <= pushSeq) {
                setTripUnsynced(syncKey, false)
                return@withContext true
            }

            // Pushing now would overwrite the other person's edit before the user has chosen what to keep.
            if (_pendingSyncConflicts.value.any { it.planSyncId == syncKey }) return@withContext false

            val localDeviceId = ShioriSyncBridge.getOrCreateDeviceId(appContext)
            val previousJson = lastSyncedPayloadBySyncId[syncKey]
            val previous = withContext(Dispatchers.Default) { previousJson?.let(FirestoreFamilySyncRepository::decodeSyncPayload) }
            val builtOn = previous?.let { it.builtOn + it.mutationToken }.orEmpty()
                .filter { it.isNotBlank() }.takeLast(TripThreeWayMerge.TOKENS_KEPT)
            // The same thing tried again is still the same version. A long outage would otherwise push out of the
            // list the one that did arrive, and rows deleted since would come back.
            val waiting = synchronized(unansweredBySyncId) { unansweredBySyncId[syncKey].orEmpty() }
            val token = waiting.lastOrNull()?.payload?.takeIf { it.builtOn == builtOn && semanticDigestOf(it) == semantic }?.mutationToken
                ?: UUID.randomUUID().toString()
            val taggedPayload = payload.copy(clientDeviceId = localDeviceId, mutationToken = token, builtOn = builtOn)
            val encoded = withContext(Dispatchers.Default) {
                FirestoreFamilySyncRepository.encodeSyncPayload(taggedPayload)
            }

            val nextVer = prevVer + 1

            // Record BEFORE awaiting Firestore write so optimistic/echo snapshot callbacks recognize our own edit immediately
            rememberLocalMutationToken(token)
            rememberLocalSemanticDigest(syncKey, semantic)
            synchronized(pendingPushPlanIds) { inFlightPushSyncIds.add(syncKey) }
            // It stays noted when the cloud refuses it: a request repeated after a lost answer is refused as well.
            synchronized(unansweredBySyncId) {
                unansweredBySyncId[syncKey] = TripThreeWayMerge.nowSent(unansweredBySyncId[syncKey].orEmpty(), Sent(taggedPayload, nextVer)) { it.payload.mutationToken }
            }

            val s = currentStrings()
            _syncStatusLabel.value = s.services.syncInProgress
            var succeeded = false
            try {
                val transport = pushTransportForTest
                val result = if (transport != null) transport(taggedPayload, nextVer) else familySyncRepo.pushSharedTripState(
                    group = group,
                    payload = taggedPayload,
                    updatedByName = resolveDefaultActorName(),
                    nextVersion = nextVer,
                    deviceId = localDeviceId,
                    language = currentLanguage()
                )
                result.onSuccess { writtenVer ->
                    succeeded = true
                    // Someone may already have built on this version, and that may have arrived before this answer.
                    recordKnownVersion(syncKey, writtenVer, group.inviteCode)
                    rememberSyncedBaseline(syncKey, encoded, semantic, group.inviteCode, writtenVer)
                    val hasNewerLocalEdits = synchronized(pendingPushPlanIds) {
                        (latestEditSeqBySyncId[syncKey] ?: 0L) > pushSeq ||
                            (payload.plan.id > 0 && pendingPushPlanIds.contains(payload.plan.id))
                    }
                    if (hasNewerLocalEdits) {
                        setTripUnsynced(syncKey, true)
                        if (payload.plan.id > 0) scheduleCloudSync(payload.plan.id)
                    } else {
                        setTripUnsynced(syncKey, false)
                    }
                    pushRetryAttempt = 0
                    pushRetryJob?.cancel()
                    _pendingSyncConflicts.value = _pendingSyncConflicts.value.filterNot { it.planSyncId == syncKey }
                    _syncStatusLabel.value = s.services.syncCompleteFmt.format(group.inviteCode)
                    if (notifyOnSuccess) showToast(s.services.toastSyncSuccessFmt.format(group.inviteCode))
                }.onFailure { err ->
                    if (err is StaleSyncException) {
                        setTripUnsynced(syncKey, true)
                        applyRemoteTripSnapshotIfNew(err.remote, askAgain = true)
                        val canRetry = getKnownVersion(syncKey, group.inviteCode) >= err.remote.version &&
                            _pendingSyncConflicts.value.none { it.planSyncId == syncKey }
                        if (canRetry && syncKey in _dirtyPlanSyncIds.value && payload.plan.id > 0) {
                            scheduleCloudSync(payload.plan.id)
                        }
                        return@onFailure
                    }
                    if (isTransientFirestoreError(err) && payload.plan.id > 0) {
                        synchronized(pendingPushPlanIds) { pendingPushPlanIds.add(payload.plan.id) }
                        setTripUnsynced(syncKey, true)
                        scheduleTransientPushRetry(group)
                    }
                    _syncStatusLabel.value = s.services.syncErrorShort
                    if (notifyOnSuccess) showToast(s.services.toastSyncFailFmt.format(err.localizedMessage ?: err.message ?: ""))
                }
            } finally {
                synchronized(pendingPushPlanIds) { inFlightPushSyncIds.remove(syncKey) }
            }
            succeeded
        }
    }

    protected fun observeNetworkForPendingPushes() {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                _isOffline.value = true
            }

            override fun onAvailable(network: Network) {
                val wasOffline = _isOffline.value
                _isOffline.value = false
                if (wasOffline) refreshWeather(currentLanguage())
                viewModelScope.launch {
                    val group = _activeFamilyGroup.value ?: return@launch
                    if (!_googleAuthState.value.isSignedIn) return@launch
                    pushRetryAttempt = 0
                    flushPendingPushesIfAny(group)
                }
            }
        }
        // The callback says nothing at all when there is no network from the start.
        _isOffline.value = manager.activeNetwork == null
        runCatching { manager.registerDefaultNetworkCallback(callback) }.onSuccess { networkCallback = callback }
    }

    internal fun setActiveFamilyGroupForTest(group: FamilyGroupDoc) {
        savedGroupJob?.cancel()
        observedGroupCode = group.inviteCode
        _dirtyPlanSyncIds.value += ShioriSyncBridge.getUnsyncedTrips(appContext, group.inviteCode)
        _activeFamilyGroup.value = group
    }

    private fun scheduleTransientPushRetry(group: FamilyGroupDoc) {
        // Never give up: a crowded venue can stay offline far longer than a few retries.
        val backoffMs = listOf(1_500L, 4_000L, 10_000L, 25_000L).getOrElse(pushRetryAttempt) { 60_000L }
        pushRetryAttempt++
        pushRetryJob?.cancel()
        pushRetryJob = viewModelScope.launch {
            delay(backoffMs)
            val currentGroup = _activeFamilyGroup.value ?: group
            if (!_googleAuthState.value.isSignedIn || observedGroupCode != currentGroup.inviteCode) return@launch
            flushPendingPushesIfAny(currentGroup)
        }
    }

    override fun syncSelectedPlansNow(planIds: List<Int>) {
        val s = currentStrings()
        val group = _activeFamilyGroup.value
        if (!_googleAuthState.value.isSignedIn || group == null) {
            showToast(s.services.toastNeedAuthAndGroup)
            return
        }
        if (planIds.isEmpty()) {
            showToast(s.services.toastSelectOnePlan)
            return
        }
        viewModelScope.launch {
            _isFamilySyncBusy.value = true
            var count = 0
            planIds.distinct().forEach { pid ->
                if (pushPlanByIdToCloudInternal(group, pid, notifyOnSuccess = false)) count++
            }
            _isFamilySyncBusy.value = false
            if (count > 0) {
                AppHapticsManager.play(appContext, HapticPattern.SUCCESS)
                showToast(s.services.toastMultiSyncSuccessFmt.format(count, group.inviteCode))
            }
        }
    }
}
