package com.example.service.web

import android.content.Context
import com.example.data.models.TimelineItem
import com.example.service.ShioriServerService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

object ShioriSyncBridge {

    sealed interface WebMutationEvent {
        data class PlanSelected(val planId: Int) : WebMutationEvent
        data class TripChanged(val planId: Int) : WebMutationEvent
        data object GlobalChanged : WebMutationEvent
    }

    private const val PREFS_NAME = "family_travel_settings"
    private const val KEY_DEVICE_ID = "sync_client_device_id"
    private const val KEY_ACK_CONFLICT_SIGS = "sync_acknowledged_conflict_sigs"
    private const val KEY_LOCAL_MUTATION_TOKENS = "sync_local_mutation_tokens"
    private const val KEY_LOCAL_SEMANTIC_DIGESTS = "sync_local_semantic_digests"
    private const val KEY_KNOWN_SYNC_VERSIONS = "sync_known_versions"
    private const val KEY_UNSYNCED_TRIPS = "sync_unsynced_trips"
    private const val MAX_HISTORY_PER_PLAN = 16
    private const val MAX_REVISION_ORIGINS = 240
    private const val MAX_PERSISTENT_TOKENS = 80
    private const val MAX_PERSISTENT_SIGS = 120
    private const val MAX_PERSISTENT_DIGESTS = 160
    private const val MAX_PERSISTENT_VERSIONS = 80

    data class RevisionDeltaStatus(
        val currentVersion: Int,
        val lastClientId: String,
        val hasExternalUpdate: Boolean,
        val updateOrigin: String
    )

    val lastRevisionClientId = MutableStateFlow("init")
    val timelineHistoryRevision = MutableStateFlow(0)

    private val revisionLock = Any()
    private val revisionOrigins = LinkedHashMap<Int, String>()

    private val _events = MutableSharedFlow<WebMutationEvent>(extraBufferCapacity = 64)
    val events = _events.asSharedFlow()

    private val historyMutex = Mutex()
    private val undoStacks = mutableMapOf<Int, MutableList<List<TimelineItem>>>()
    private val redoStacks = mutableMapOf<Int, MutableList<List<TimelineItem>>>()

    @Synchronized
    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val created = "dev_${UUID.randomUUID()}"
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    @Synchronized
    fun rememberLocalMutationToken(context: Context, token: String) {
        if (token.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = readBoundedList(prefs.getString(KEY_LOCAL_MUTATION_TOKENS, ""))
        if (!list.contains(token)) list.add(token)
        while (list.size > MAX_PERSISTENT_TOKENS) list.removeAt(0)
        prefs.edit().putString(KEY_LOCAL_MUTATION_TOKENS, list.joinToString("\n")).apply()
    }

    @Synchronized
    fun isKnownLocalMutationToken(context: Context, token: String): Boolean {
        if (token.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return readBoundedList(prefs.getString(KEY_LOCAL_MUTATION_TOKENS, "")).contains(token)
    }

    @Synchronized
    fun rememberLocalSemanticDigest(context: Context, syncId: String, semanticDigest: String) {
        if (syncId.isBlank() || semanticDigest.isBlank()) return
        val entry = "$syncId:$semanticDigest"
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = readBoundedList(prefs.getString(KEY_LOCAL_SEMANTIC_DIGESTS, ""))
        list.remove(entry)
        list.add(entry)
        while (list.size > MAX_PERSISTENT_DIGESTS) list.removeAt(0)
        prefs.edit().putString(KEY_LOCAL_SEMANTIC_DIGESTS, list.joinToString("\n")).apply()
    }

    @Synchronized
    fun isKnownLocalSemanticDigest(context: Context, syncId: String, semanticDigest: String): Boolean {
        if (syncId.isBlank() || semanticDigest.isBlank()) return false
        val entry = "$syncId:$semanticDigest"
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return readBoundedList(prefs.getString(KEY_LOCAL_SEMANTIC_DIGESTS, "")).contains(entry)
    }

    @Synchronized
    fun rememberKnownSyncVersion(context: Context, syncId: String, version: Int) {
        if (syncId.isBlank() || version <= 0) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = linkedMapOf<String, Int>()
        readBoundedList(prefs.getString(KEY_KNOWN_SYNC_VERSIONS, "")).forEach { line ->
            val idx = line.lastIndexOf(':')
            if (idx > 0) {
                val k = line.substring(0, idx)
                val v = line.substring(idx + 1).toIntOrNull()
                if (k.isNotBlank() && v != null && v > 0) map[k] = v
            }
        }
        val prev = map[syncId] ?: 0
        map[syncId] = maxOf(prev, version)
        while (map.size > MAX_PERSISTENT_VERSIONS) {
            val oldest = map.keys.firstOrNull() ?: break
            map.remove(oldest)
        }
        val serialized = map.entries.joinToString("\n") { "${it.key}:${it.value}" }
        prefs.edit().putString(KEY_KNOWN_SYNC_VERSIONS, serialized).apply()
    }

    @Synchronized
    fun getKnownSyncVersion(context: Context, syncId: String): Int {
        if (syncId.isBlank()) return 0
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        readBoundedList(prefs.getString(KEY_KNOWN_SYNC_VERSIONS, "")).forEach { line ->
            val idx = line.lastIndexOf(':')
            if (idx > 0 && line.substring(0, idx) == syncId) {
                return line.substring(idx + 1).toIntOrNull() ?: 0
            }
        }
        return 0
    }

    @Synchronized
    fun addAcknowledgedConflictSignature(context: Context, sig: String) {
        if (sig.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = readBoundedList(prefs.getString(KEY_ACK_CONFLICT_SIGS, ""))
        if (!list.contains(sig)) list.add(sig)
        while (list.size > MAX_PERSISTENT_SIGS) list.removeAt(0)
        prefs.edit().putString(KEY_ACK_CONFLICT_SIGS, list.joinToString("\n")).apply()
    }

    @Synchronized
    fun isConflictSignatureAcknowledged(context: Context, sig: String): Boolean {
        if (sig.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return readBoundedList(prefs.getString(KEY_ACK_CONFLICT_SIGS, "")).contains(sig)
    }

    /** Trips of [groupCode] with edits the cloud has not received, kept so they survive an app restart. */
    @Synchronized
    fun getUnsyncedTrips(context: Context, groupCode: String): Set<String> =
        readBoundedList(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_UNSYNCED_TRIPS, "")
        ).filter { it.startsWith("$groupCode:") }.map { it.substringAfter(':') }.toSet()

    @Synchronized
    fun setTripUnsynced(context: Context, groupCode: String, syncId: String, unsynced: Boolean) {
        if (groupCode.isBlank() || syncId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = readBoundedList(prefs.getString(KEY_UNSYNCED_TRIPS, ""))
        val entry = "$groupCode:$syncId"
        val changed = if (!unsynced) list.remove(entry) else entry !in list && list.add(entry)
        if (changed) prefs.edit().putString(KEY_UNSYNCED_TRIPS, list.joinToString("\n")).apply()
    }

    private fun readBoundedList(raw: String?): MutableList<String> =
        raw.orEmpty().split("\n").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()

    private fun recordRevisionLocked(origin: String): Int {
        val next = ShioriServerService.dataRevision.value + 1
        revisionOrigins[next] = origin
        while (revisionOrigins.size > MAX_REVISION_ORIGINS) {
            val oldestKey = revisionOrigins.keys.firstOrNull() ?: break
            revisionOrigins.remove(oldestKey)
        }
        lastRevisionClientId.value = origin
        ShioriServerService.dataRevision.value = next
        return next
    }

    fun notifyAppRevision() {
        synchronized(revisionLock) {
            recordRevisionLocked("android_app")
        }
    }

    fun notifyWebRevision(clientId: String?) {
        val resolved = clientId?.trim().takeIf { !it.isNullOrBlank() } ?: "web_client"
        synchronized(revisionLock) {
            recordRevisionLocked(resolved)
        }
    }

    fun checkDeltaSince(sinceRev: Int?, requesterClientId: String?): RevisionDeltaStatus {
        synchronized(revisionLock) {
            val current = ShioriServerService.dataRevision.value
            val lastClient = lastRevisionClientId.value
            val reqClient = requesterClientId?.trim().orEmpty()
            if (sinceRev != null && sinceRev >= current) {
                return RevisionDeltaStatus(current, lastClient, hasExternalUpdate = false, updateOrigin = "self")
            }
            if (sinceRev == null || sinceRev <= 0) {
                val external = if (reqClient.isBlank()) {
                    lastClient != "init"
                } else {
                    lastClient != "init" && lastClient != reqClient
                }
                val origin = when {
                    !external -> "self"
                    lastClient == "android_app" -> "android_app"
                    else -> "other_web"
                }
                return RevisionDeltaStatus(current, lastClient, external, origin)
            }
            val foreignOrigins = ((sinceRev + 1)..current)
                .mapNotNull { rev -> revisionOrigins[rev] ?: lastClient.takeIf { origin -> origin != "init" } }
                .filter { origin -> reqClient.isBlank() || origin != reqClient }
            val hasExternal = foreignOrigins.isNotEmpty()
            val updateOrigin = when {
                !hasExternal -> "self"
                foreignOrigins.all { it == "android_app" } -> "android_app"
                else -> "other_web"
            }
            return RevisionDeltaStatus(current, lastClient, hasExternal, updateOrigin)
        }
    }

    fun emitEvent(event: WebMutationEvent) {
        _events.tryEmit(event)
    }

    suspend fun pushUndoSnapshot(travelId: Int, current: List<TimelineItem>) {
        if (travelId <= 0) return
        historyMutex.withLock {
            val u = undoStacks.getOrPut(travelId) { mutableListOf() }
            u.add(current)
            if (u.size > MAX_HISTORY_PER_PLAN) u.removeAt(0)
            redoStacks[travelId]?.clear()
        }
        timelineHistoryRevision.value += 1
    }

    suspend fun popUndo(travelId: Int, current: List<TimelineItem>): List<TimelineItem>? {
        if (travelId <= 0) return null
        val restored = historyMutex.withLock {
            val u = undoStacks[travelId] ?: return@withLock null
            if (u.isEmpty()) return@withLock null
            val prev = u.removeAt(u.lastIndex)
            val r = redoStacks.getOrPut(travelId) { mutableListOf() }
            r.add(current)
            if (r.size > MAX_HISTORY_PER_PLAN) r.removeAt(0)
            prev
        }
        if (restored != null) timelineHistoryRevision.value += 1
        return restored
    }

    suspend fun popRedo(travelId: Int, current: List<TimelineItem>): List<TimelineItem>? {
        if (travelId <= 0) return null
        val restored = historyMutex.withLock {
            val r = redoStacks[travelId] ?: return@withLock null
            if (r.isEmpty()) return@withLock null
            val next = r.removeAt(r.lastIndex)
            val u = undoStacks.getOrPut(travelId) { mutableListOf() }
            u.add(current)
            if (u.size > MAX_HISTORY_PER_PLAN) u.removeAt(0)
            next
        }
        if (restored != null) timelineHistoryRevision.value += 1
        return restored
    }

    suspend fun clearHistory(travelId: Int) {
        if (travelId <= 0) return
        historyMutex.withLock {
            undoStacks.remove(travelId)
            redoStacks.remove(travelId)
        }
        timelineHistoryRevision.value += 1
    }

    fun canUndo(travelId: Int): Boolean {
        if (travelId <= 0) return false
        return undoStacks[travelId]?.isNotEmpty() == true
    }

    fun canRedo(travelId: Int): Boolean {
        if (travelId <= 0) return false
        return redoStacks[travelId]?.isNotEmpty() == true
    }

    fun parseShinkansenSeats(routeJson: String): Map<String, String> =
        ShinkansenSeatCodec.parseSeats(routeJson)

    fun withShinkansenSeats(routeJson: String, seats: Map<String, String>): String =
        ShinkansenSeatCodec.withSeats(routeJson, seats)
}
