package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace
import com.example.service.GoogleAuthAndCredHelper
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

private const val BACKUP_TIMEOUT_MS = 45_000L

/** Someone else saved a newer version that this device has not seen yet; pushing would erase it. */
class StaleSyncException(val remote: FamilySyncStateDoc) : Exception("Remote trip is newer (v${remote.version})")

fun isTransientFirestoreError(exception: Throwable): Boolean {
    if (exception is CancellationException) return false
    val root = generateSequence(exception) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException
    if (root == null) {
        return exception is java.io.IOException || exception is java.net.SocketTimeoutException
    }
    return when (root.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        FirebaseFirestoreException.Code.ABORTED,
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
        FirebaseFirestoreException.Code.INTERNAL,
        FirebaseFirestoreException.Code.UNKNOWN -> true
        else -> false
    }
}

data class FamilyGroupMemberMeta(
    val uid: String = "",
    val name: String = "",
    val role: String = "家族",
    val avatar: String = "avatar_fox",
    val checkInState: String = "SAFE",
    val checkInNote: String = "",
    val checkInArea: String = "",
    val checkInAtMs: Long = 0L
)

data class FamilyGroupDoc(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val name: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val membersJson: String = "[]",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class FamilySyncTripPayload(
    val schemaVersion: Int = 5,
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val budget: TravelBudget? = null,
    val clientDeviceId: String = "",
    val mutationToken: String = ""
)

data class FamilySyncStateDoc(
    @DocumentId val id: String = "",
    val groupCode: String = "",
    val memberUids: List<String> = emptyList(),
    val tripTitle: String = "",
    val payloadJson: String = "{}",
    val version: Int = 1,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val hasPendingWrites: Boolean = false
)

internal fun DocumentSnapshot.toSyncStateDoc(fallbackGroupCode: String) = FamilySyncStateDoc(
    id = id,
    groupCode = getString("groupCode") ?: fallbackGroupCode,
    memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
    tripTitle = getString("tripTitle") ?: "",
    payloadJson = getString("payloadJson") ?: "{}",
    version = (getLong("version") ?: 1L).toInt(),
    updatedByUid = getString("updatedByUid") ?: "",
    updatedByName = getString("updatedByName") ?: "",
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    hasPendingWrites = metadata.hasPendingWrites()
)

data class FamilyChatMessageDoc(
    @DocumentId val id: String = "",
    val groupCode: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatar: String = "chat",
    val text: String = "",
    val isImportant: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class UserProfileDoc(
    val userId: String = "",
    val displayName: String = "",
    val avatarEmoji: String = "avatar_fox",
    val activeFamilyGroupCode: String = "",
    val familyRole: String = "代表",
    val preferences: String = "",
    val themeColorHex: String = "#FF6F91"
)

data class UserFullBackupDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schemaVersion: Int = 1,
    val payloadJson: String = "{}",
    val planCount: Int = 0,
    val appVersion: String = "1.0",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreFamilySyncRepository private constructor(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?
) {

    constructor(context: Context) : this(
        db = createFirestore(context),
        auth = createAuth(context)
    )

    companion object {
        private fun createFirestore(context: Context): FirebaseFirestore? {
            if (!GoogleAuthAndCredHelper.isFirebaseAvailable(context)) return null
            return try {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            } catch (_: Throwable) {
                null
            }
        }

        private fun createAuth(context: Context): FirebaseAuth? {
            if (!GoogleAuthAndCredHelper.isFirebaseAvailable(context)) return null
            return try {
                FirebaseAuth.getInstance()
            } catch (_: Throwable) {
                null
            }
        }

        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val CODE_REGEX = Regex("^FAM-[A-Z0-9]{6}$")
        private val random = SecureRandom()

        private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        private val membersListAdapter = moshi.adapter<List<FamilyGroupMemberMeta>>(
            Types.newParameterizedType(List::class.java, FamilyGroupMemberMeta::class.java)
        )
        private val syncPayloadAdapter = moshi.adapter(FamilySyncTripPayload::class.java)

        fun generateFamCode(): String {
            val suffix = buildString(6) {
                repeat(6) {
                    append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
                }
            }
            return "FAM-$suffix"
        }

        fun normalizeFamCode(raw: String): String {
            val cleaned = raw.trim().uppercase().replace("　", "").replace(" ", "")
            return when {
                CODE_REGEX.matches(cleaned) -> cleaned
                cleaned.matches(Regex("^[A-Z0-9]{6}$")) -> "FAM-$cleaned"
                cleaned.startsWith("FAM-") -> cleaned
                cleaned.all { it.isDigit() } && cleaned.length == 4 -> "FAM-$cleaned"
                else -> cleaned
            }
        }

        fun isValidFamCode(code: String): Boolean = CODE_REGEX.matches(code)

        fun parseMembersMeta(json: String): List<FamilyGroupMemberMeta> =
            runCatching { membersListAdapter.fromJson(json) }.getOrNull() ?: emptyList()

        fun encodeMembersMeta(members: List<FamilyGroupMemberMeta>, maxChars: Int = 11900): String {
            var current = members.map { m ->
                m.copy(
                    name = m.name.trim().take(40),
                    role = m.role.trim().take(30),
                    avatar = m.avatar.trim().take(32),
                    checkInState = m.checkInState.trim().take(24),
                    checkInNote = m.checkInNote.trim().take(120),
                    checkInArea = m.checkInArea.trim().take(60)
                )
            }
            var encoded = membersListAdapter.toJson(current)
            if (encoded.length <= maxChars) return encoded

            current = current.map {
                it.copy(
                    checkInNote = it.checkInNote.take(40),
                    checkInArea = it.checkInArea.take(24),
                    name = it.name.take(24)
                )
            }
            encoded = membersListAdapter.toJson(current)
            if (encoded.length <= maxChars) return encoded

            current = current.map { it.copy(checkInNote = "", checkInArea = "", name = it.name.take(16)) }
            encoded = membersListAdapter.toJson(current)
            while (encoded.length > maxChars && current.size > 1) {
                val oldestIdx = current.dropLast(1).indices.minByOrNull { current[it].checkInAtMs } ?: 0
                current = current.filterIndexed { index, _ -> index != oldestIdx }
                encoded = membersListAdapter.toJson(current)
            }
            if (encoded.length > maxChars && current.isNotEmpty()) {
                encoded = membersListAdapter.toJson(listOf(current.last().copy(checkInNote = "", checkInArea = "", name = "Member")))
            }
            return encoded
        }

        fun encodeSyncPayload(payload: FamilySyncTripPayload): String =
            syncPayloadAdapter.toJson(payload)

        fun decodeSyncPayload(json: String): FamilySyncTripPayload? =
            runCatching { syncPayloadAdapter.fromJson(json) }.getOrNull()
    }

    private fun localizedError(language: AppLanguage, ja: String, en: String): String =
        if (AppLanguage.resolveEffective(language) == AppLanguage.JA) ja else en

    private fun requireUserId(language: AppLanguage = AppLanguage.JA): String =
        auth?.currentUser?.uid ?: error(
            if (AppLanguage.resolveEffective(language) == AppLanguage.JA) "Firebase Googleサインインが必要です。"
            else AppLocalization.stringsFor(language).services.toastCreateGroupNeedAuth
        )

    fun isAvailable(): Boolean = db != null && auth != null

    fun currentUserUid(): String? = auth?.currentUser?.uid

    suspend fun upsertUserProfile(
        displayName: String,
        avatarEmoji: String,
        activeFamilyGroupCode: String,
        familyRole: String = "家族",
        preferences: String = "",
        themeColorHex: String = "#FF6F91",
        language: AppLanguage = AppLanguage.JA
    ) {
        val firestore = db ?: return
        val uid = requireUserId(language)
        val docRef = firestore.collection("users").document(uid)
        val safeCode = activeFamilyGroupCode.takeIf { isValidFamCode(it) }.orEmpty()
        val fallbackMember = AppLocalization.stringsFor(language).services.defaultRoleFamily
        try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.trim().ifBlank { fallbackMember }.take(50),
                        "avatarEmoji" to avatarEmoji.ifBlank { "avatar_fox" }.take(32),
                        "activeFamilyGroupCode" to safeCode,
                        "familyRole" to familyRole.ifBlank { "家族" }.take(40),
                        "preferences" to preferences.take(500),
                        "themeColorHex" to themeColorHex.ifBlank { "#FF6F91" }.take(16),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { fallbackMember }.take(50),
                        "avatarEmoji" to avatarEmoji.ifBlank { "avatar_fox" }.take(32),
                        "activeFamilyGroupCode" to safeCode,
                        "familyRole" to familyRole.ifBlank { "家族" }.take(40),
                        "preferences" to preferences.take(500),
                        "themeColorHex" to themeColorHex.ifBlank { "#FF6F91" }.take(16),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun fetchUserProfile(): Result<UserProfileDoc?> {
        val firestore = db ?: return Result.success(null)
        val uid = auth?.currentUser?.uid ?: return Result.success(null)
        val docRef = firestore.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    UserProfileDoc(
                        userId = snap.getString("userId") ?: uid,
                        displayName = snap.getString("displayName") ?: "",
                        avatarEmoji = snap.getString("avatarEmoji") ?: "avatar_fox",
                        activeFamilyGroupCode = snap.getString("activeFamilyGroupCode") ?: "",
                        familyRole = snap.getString("familyRole") ?: "代表",
                        preferences = snap.getString("preferences") ?: "",
                        themeColorHex = snap.getString("themeColorHex") ?: "#FF6F91"
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveFullUserBackup(
        schemaVersion: Int,
        payloadJson: String,
        planCount: Int,
        appVersion: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<Unit> {
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (payloadJson.length > 890_000) {
            return Result.failure(
                IllegalStateException(localizedError(language, "バックアップサイズが上限を超えています", "Backup size exceeds limit"))
            )
        }
        val docRef = firestore.collection("users")
            .document(uid)
            .collection("backups")
            .document("full_state")
        return try {
            // Firestore waits for the network without a limit, which would leave the backup marked busy offline.
            withTimeout(BACKUP_TIMEOUT_MS) {
                // Reading the old backup first would download up to 890KB just to learn that it exists.
                val updated = try {
                    docRef.update(
                        mapOf(
                            "schemaVersion" to schemaVersion.coerceAtLeast(1),
                            "payloadJson" to payloadJson,
                            "planCount" to planCount.coerceAtLeast(0),
                            "appVersion" to appVersion.ifBlank { "1.0" }.take(40),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    true
                } catch (e: FirebaseFirestoreException) {
                    // A missing document fails the update rule, so it is reported as either of these.
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND &&
                        e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) throw e
                    false
                }
                if (!updated) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "schemaVersion" to schemaVersion.coerceAtLeast(1),
                            "payloadJson" to payloadJson,
                            "planCount" to planCount.coerceAtLeast(0),
                            "appVersion" to appVersion.ifBlank { "1.0" }.take(40),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            Result.failure(java.io.IOException("Cloud backup timed out", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun fetchFullUserBackup(language: AppLanguage = AppLanguage.JA): Result<UserFullBackupDoc?> {
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = firestore.collection("users")
            .document(uid)
            .collection("backups")
            .document("full_state")
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    UserFullBackupDoc(
                        id = snap.id,
                        userId = snap.getString("userId") ?: uid,
                        schemaVersion = (snap.getLong("schemaVersion") ?: 1L).toInt(),
                        payloadJson = snap.getString("payloadJson") ?: "{}",
                        planCount = (snap.getLong("planCount") ?: 0L).toInt(),
                        appVersion = snap.getString("appVersion") ?: "1.0",
                        createdAt = snap.getTimestamp("createdAt"),
                        updatedAt = snap.getTimestamp("updatedAt")
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    fun observeMyFamilyGroups(): Flow<List<FamilyGroupDoc>> {
        val firestore = db ?: return emptyFlow()
        val uid = auth?.currentUser?.uid ?: return emptyFlow()
        val query = firestore.collection("familyGroups")
            .whereArrayContains("memberUids", uid)
        return query.snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                runCatching {
                    doc.toObject(FamilyGroupDoc::class.java)
                }.getOrNull()
            }
        }
    }

    fun observeFamilyGroup(groupCode: String): Flow<FamilyGroupDoc?> {
        val firestore = db ?: return emptyFlow()
        if (auth?.currentUser == null || !isValidFamCode(groupCode)) return emptyFlow()
        return firestore.collection("familyGroups").document(groupCode)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else runCatching { snapshot.toObject(FamilyGroupDoc::class.java) }.getOrNull()
            }
    }

    fun observeAllSharedTripStates(groupCode: String): Flow<List<FamilySyncStateDoc>> {
        val firestore = db ?: return emptyFlow()
        val uid = auth?.currentUser?.uid ?: return emptyFlow()
        if (!isValidFamCode(groupCode)) return emptyFlow()
        val query = firestore.collection("familyGroups")
            .document(groupCode)
            .collection("syncState")
            .whereArrayContains("memberUids", uid)
        return query.snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                runCatching { doc.toSyncStateDoc(groupCode) }.getOrNull()
            }
        }
    }

    fun observeFamilyChat(groupCode: String): Flow<List<FamilyChatMessageDoc>> {
        val firestore = db ?: return emptyFlow()
        val uid = auth?.currentUser?.uid ?: return emptyFlow()
        if (!isValidFamCode(groupCode)) return emptyFlow()
        val query = firestore.collection("familyGroups")
            .document(groupCode)
            .collection("chatMessages")
            .whereArrayContains("memberUids", uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(40)
        return query.snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                runCatching {
                    FamilyChatMessageDoc(
                        id = doc.id,
                        groupCode = doc.getString("groupCode") ?: groupCode,
                        memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        senderUid = doc.getString("senderUid") ?: "",
                        senderName = doc.getString("senderName") ?: "家族",
                        senderAvatar = doc.getString("senderAvatar") ?: "chat",
                        text = doc.getString("text") ?: "",
                        isImportant = doc.getBoolean("isImportant") ?: false,
                        createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }.getOrNull()
            }
        }
    }

    suspend fun createFamilyGroup(
        groupName: String,
        ownerName: String,
        ownerRole: String,
        ownerAvatar: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<FamilyGroupDoc> {
        val strings = AppLocalization.stringsFor(language)
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = generateFamCode()
        val docRef = firestore.collection("familyGroups").document(code)
        val initialMembers = listOf(
            FamilyGroupMemberMeta(
                uid = uid,
                name = ownerName.trim().ifBlank { strings.services.defaultSelfAuthor },
                role = ownerRole.ifBlank { "代表" },
                avatar = ownerAvatar.ifBlank { "avatar_fox" }
            )
        )
        val membersJson = encodeMembersMeta(initialMembers)
        val payload = mapOf(
            "inviteCode" to code,
            "name" to groupName.trim().ifBlank { strings.services.defaultGroupName }.take(60),
            "ownerId" to uid,
            "memberUids" to listOf(uid),
            "membersJson" to membersJson,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            upsertUserProfile(ownerName, ownerAvatar, code, ownerRole, language = language)
            Result.success(
                FamilyGroupDoc(
                    id = code,
                    inviteCode = code,
                    name = payload["name"] as String,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    membersJson = membersJson,
                    updatedByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinFamilyGroupByCode(
        rawCode: String,
        memberName: String,
        memberRole: String,
        memberAvatar: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<FamilyGroupDoc> {
        val strings = AppLocalization.stringsFor(language)
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = normalizeFamCode(rawCode)
        if (!isValidFamCode(code)) {
            return Result.failure(IllegalArgumentException(strings.services.toastInvalidFamCode))
        }
        val docRef = firestore.collection("familyGroups").document(code)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(
                    IllegalStateException(localizedError(language, "家族グループ「$code」が見つかりませんでした", "Family group $code not found"))
                )
            }
            val group = snap.toObject(FamilyGroupDoc::class.java)
                ?: return Result.failure(
                    IllegalStateException(localizedError(language, "家族グループ情報の読み込みに失敗しました", "Failed to load family group"))
                )

            if (uid !in group.memberUids) {
                val updatedUids = (group.memberUids + uid).distinct()
                val existingMeta = parseMembersMeta(group.membersJson).filter { it.uid != uid }
                val updatedMeta = existingMeta + FamilyGroupMemberMeta(
                    uid = uid,
                    name = memberName.trim().ifBlank { strings.services.defaultRoleFamily },
                    role = memberRole.ifBlank { "家族" },
                    avatar = memberAvatar.ifBlank { "avatar_fox" }
                )
                val updatedJson = encodeMembersMeta(updatedMeta)
                docRef.update(
                    mapOf(
                        "memberUids" to updatedUids,
                        "membersJson" to updatedJson,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                upsertUserProfile(memberName, memberAvatar, code, memberRole, language = language)
                Result.success(group.copy(memberUids = updatedUids, membersJson = updatedJson, updatedByUid = uid))
            } else {
                upsertUserProfile(memberName, memberAvatar, code, memberRole, language = language)
                Result.success(group)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberCheckIn(
        groupCode: String,
        memberName: String,
        memberRole: String,
        memberAvatar: String,
        checkInState: String,
        checkInNote: String,
        checkInArea: String,
        language: AppLanguage = AppLanguage.JA
    ): Result<FamilyGroupDoc> {
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = normalizeFamCode(groupCode)
        if (!isValidFamCode(code)) {
            return Result.failure(IllegalArgumentException(AppLocalization.stringsFor(language).services.toastInvalidFamCode))
        }
        val docRef = firestore.collection("familyGroups").document(code)
        val nowMs = System.currentTimeMillis()
        return try {
            val updatedDoc = firestore.runTransaction { transaction ->
                val snap = transaction.get(docRef)
                val group = snap.toObject(FamilyGroupDoc::class.java)
                    ?: error("Family group $code not found")
                val existingMeta = parseMembersMeta(group.membersJson)
                val existingSelf = existingMeta.find { it.uid == uid }
                val updatedSelf = FamilyGroupMemberMeta(
                    uid = uid,
                    name = memberName.trim().ifBlank { existingSelf?.name ?: "Member" }.take(40),
                    role = memberRole.ifBlank { existingSelf?.role ?: "家族" }.take(30),
                    avatar = memberAvatar.ifBlank { existingSelf?.avatar ?: "avatar_fox" }.take(32),
                    checkInState = checkInState.ifBlank { "SAFE" }.take(24),
                    checkInNote = checkInNote.trim().take(120),
                    checkInArea = checkInArea.trim().take(60),
                    checkInAtMs = nowMs
                )
                val nextMeta = existingMeta.filterNot { it.uid == uid } + updatedSelf
                val nextJson = encodeMembersMeta(nextMeta)
                transaction.update(
                    docRef,
                    mapOf(
                        "membersJson" to nextJson,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                group.copy(membersJson = nextJson, updatedByUid = uid)
            }.await()
            Result.success(updatedDoc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun sanitizeSyncDocId(syncId: String?): String {
        val raw = syncId?.trim().orEmpty()
        if (raw.isBlank()) return "shared_trip"
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return if (cleaned.isBlank()) "shared_trip" else "plan_$cleaned"
    }

    suspend fun pushSharedTripState(
        group: FamilyGroupDoc,
        payload: FamilySyncTripPayload,
        updatedByName: String,
        nextVersion: Int,
        deviceId: String,
        explicitDocId: String? = null,
        language: AppLanguage = AppLanguage.JA
    ): Result<Int> {
        val strings = AppLocalization.stringsFor(language)
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (!isValidFamCode(group.inviteCode)) {
            return Result.failure(IllegalArgumentException(strings.services.toastInvalidFamCode))
        }
        val targetDocId = explicitDocId?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
            ?: sanitizeSyncDocId(payload.plan.syncId)
        val docRef = firestore.collection("familyGroups")
            .document(group.inviteCode)
            .collection("syncState")
            .document(targetDocId)

        val json = encodeSyncPayload(payload)
        if (json.length > 480_000) {
            return Result.failure(
                IllegalStateException(localizedError(language, "同期データサイズが上限を超えています", "Sync payload exceeds limit"))
            )
        }

        return try {
            val safeTitle = payload.plan.title.take(120).ifBlank { strings.services.defaultPlanTitle }
            val safeActor = updatedByName.ifBlank { strings.services.defaultRoleFamily }.take(50)
            val outcome = firestore.runTransaction<Any> { transaction ->
                val existing = transaction.get(docRef)
                val existingVer = if (existing.exists()) (existing.getLong("version") ?: 0L).toInt() else 0
                val remoteJson = existing.getString("payloadJson").orEmpty()
                if (existingVer >= nextVersion && decodeSyncPayload(remoteJson)?.clientDeviceId != deviceId) {
                    return@runTransaction existing.toSyncStateDoc(group.inviteCode)
                }
                val resolvedVer = maxOf(nextVersion, existingVer + 1).coerceAtLeast(1)
                if (existing.exists()) {
                    transaction.update(
                        docRef,
                        mapOf(
                            "memberUids" to group.memberUids,
                            "tripTitle" to safeTitle,
                            "payloadJson" to json,
                            "version" to resolvedVer,
                            "updatedByUid" to uid,
                            "updatedByName" to safeActor,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        docRef,
                        mapOf(
                            "groupCode" to group.inviteCode,
                            "memberUids" to group.memberUids,
                            "tripTitle" to safeTitle,
                            "payloadJson" to json,
                            "version" to resolvedVer,
                            "updatedByUid" to uid,
                            "updatedByName" to safeActor,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                resolvedVer
            }.await()
            if (outcome is FamilySyncStateDoc) Result.failure(StaleSyncException(outcome))
            else Result.success(outcome as Int)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /** Lets members who joined after a trip was shared see it, without touching its content or version. */
    suspend fun shareTripWithMembers(groupCode: String, docId: String, memberUids: List<String>): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable"))
        val uid = currentUserUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = firestore.collection("familyGroups").document(groupCode).collection("syncState").document(docId)
        return try {
            docRef.update(
                mapOf(
                    "memberUids" to memberUids,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendFamilyChatMessage(
        group: FamilyGroupDoc,
        senderName: String,
        senderAvatar: String,
        text: String,
        isImportant: Boolean = false,
        language: AppLanguage = AppLanguage.JA
    ): Result<Unit> {
        val strings = AppLocalization.stringsFor(language)
        val firestore = db ?: return Result.failure(
            IllegalStateException(localizedError(language, "Firestoreが利用できません", "Cloud Firestore is unavailable"))
        )
        val uid = try {
            requireUserId(language)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleaned = text.trim().take(1000)
        if (cleaned.isBlank()) return Result.success(Unit)

        val docRef = firestore.collection("familyGroups")
            .document(group.inviteCode)
            .collection("chatMessages")
            .document()

        return try {
            docRef.set(
                mapOf(
                    "groupCode" to group.inviteCode,
                    "memberUids" to group.memberUids,
                    "senderUid" to uid,
                    "senderName" to senderName.ifBlank { strings.services.defaultRoleFamily }.take(50),
                    "senderAvatar" to senderAvatar.ifBlank { "chat" }.take(32),
                    "text" to cleaned,
                    "isImportant" to isImportant,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
