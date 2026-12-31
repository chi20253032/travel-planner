package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformUrlEncode
import com.example.core.platform.platformUuid
import com.example.data.models.AiAgentMemory
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.GroupShareInvite
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TaxiBooking
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPhoto
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.UserAccount
import com.example.data.models.WishPlace
import com.example.data.prefs.PreferencesCloudBackupPayload
import com.example.service.FamilyChatEntryUi
import com.example.service.FamilyGroupMemberUi
import com.example.service.FamilyGroupUi
import com.example.shared.AppBuildInfo
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.awt.Desktop
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

@Serializable
data class DesktopAuthSession(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val idToken: String = "",
    val refreshToken: String = "",
    val expiresAtEpochMs: Long = 0L,
    val customOAuthClientId: String = "",
    val customOAuthClientSecret: String = ""
) {
    val isSignedIn: Boolean get() = uid.isNotBlank() && refreshToken.isNotBlank()
}

@Serializable
data class DesktopSyncTripPayload(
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
    val mutationToken: String = "",
    /** The tokens of the versions this one was built on, oldest first. */
    val builtOn: List<String> = emptyList()
)

@Serializable
data class DesktopFullBackupBundle(
    val schemaVersion: Int = 1,
    val backedUpAt: Long = 0L,
    val plans: List<TravelPlan> = emptyList(),
    val members: List<Member> = emptyList(),
    val accounts: List<UserAccount> = emptyList(),
    val invites: List<GroupShareInvite> = emptyList(),
    val onsenPlans: List<OnsenPlan> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val budgets: List<TravelBudget> = emptyList(),
    val photos: List<TravelPhoto> = emptyList(),
    val timelineItems: List<TimelineItem> = emptyList(),
    val chatMessages: List<GroupChatMessage> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val taxiBookings: List<TaxiBooking> = emptyList(),
    val agentMemories: List<AiAgentMemory> = emptyList(),
    val preferencesJson: String = "{}"
)

/** What a poll needs to decide whether a trip has to be downloaded. */
data class DesktopRemoteSyncHead(val id: String, val version: Int, val memberUids: List<String>)

/** Someone else saved a newer version that this PC has not seen yet; pushing would erase it. */
class DesktopStaleSyncException : Exception("Remote trip is newer")

class FirestoreApiException(val httpCode: Int, message: String) : IllegalStateException(message)

data class DesktopRemoteSyncStateDoc(
    val id: String,
    val groupCode: String,
    val memberUids: List<String>,
    val tripTitle: String,
    val payloadJson: String,
    val version: Int,
    val updatedByUid: String,
    val updatedByName: String
)

data class DesktopRemoteGroupDoc(
    val inviteCode: String,
    val name: String,
    val ownerId: String,
    val memberUids: List<String>,
    val members: List<FamilyGroupMemberUi>,
    val membersJson: String
) {
    fun toUi(): FamilyGroupUi = FamilyGroupUi(
        id = inviteCode,
        inviteCode = inviteCode,
        name = name,
        members = members
    )
}

internal object DesktopOAuthPkceHelper {
    private val secureRandom = SecureRandom()

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallengeS256(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun buildGoogleAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        state: String,
        codeChallenge: String
    ): String {
        return "https://accounts.google.com/o/oauth2/v2/auth" +
            "?client_id=${platformUrlEncode(clientId)}" +
            "&redirect_uri=${platformUrlEncode(redirectUri)}" +
            "&response_type=code" +
            "&scope=${platformUrlEncode("openid email profile")}" +
            "&code_challenge=${platformUrlEncode(codeChallenge)}" +
            "&code_challenge_method=S256" +
            "&state=${platformUrlEncode(state)}" +
            "&prompt=select_account"
    }

    fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val key = java.net.URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8)
            val valStr = java.net.URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
            key to valStr
        }.toMap()
    }
}

class DesktopFirebaseSyncService(
    private val sessionPath: Path = defaultSessionPath(),
    private val firestoreOrigin: String = "https://firestore.googleapis.com"
) {
    companion object {
        const val FIREBASE_PROJECT_ID = "gen-lang-client-0490413365"
        const val FIRESTORE_DATABASE_ID = "ai-studio-android-2c640168-104a-4994-a334-e4aefa92ed43"
        const val FIREBASE_API_KEY = "AIzaSyDU45Pve-48o6FtRUTI9JfmjalSBilV5D4"
        const val DEFAULT_GOOGLE_WEB_CLIENT_ID = "127996580981-cdet0asheojphd8314lbdbek903ltonh.apps.googleusercontent.com"

        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val CODE_REGEX = Regex("^FAM-[A-Z0-9]{6}$")
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val secureRandom = SecureRandom()

        val jsonCodec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        internal fun encodeBoundedMembersJson(
            members: List<FamilyGroupMemberUi>,
            maxChars: Int = 11900
        ): String {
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
            var encoded = jsonCodec.encodeToString(current)
            if (encoded.length <= maxChars) return encoded

            current = current.map {
                it.copy(
                    checkInNote = it.checkInNote.take(40),
                    checkInArea = it.checkInArea.take(24),
                    name = it.name.take(24)
                )
            }
            encoded = jsonCodec.encodeToString(current)
            if (encoded.length <= maxChars) return encoded

            current = current.map { it.copy(checkInNote = "", checkInArea = "", name = it.name.take(16)) }
            encoded = jsonCodec.encodeToString(current)
            while (encoded.length > maxChars && current.size > 1) {
                val oldestIdx = current.dropLast(1).indices.minByOrNull { current[it].checkInAtMs } ?: 0
                current = current.filterIndexed { index, _ -> index != oldestIdx }
                encoded = jsonCodec.encodeToString(current)
            }
            if (encoded.length > maxChars && current.isNotEmpty()) {
                encoded = jsonCodec.encodeToString(listOf(current.last().copy(checkInNote = "", checkInArea = "", name = "Member")))
            }
            return encoded
        }

        private fun escapeHtml(raw: String): String = buildString(raw.length) {
            raw.forEach { ch ->
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }

        fun defaultSessionPath(): Path {
            val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            return if (appData != null) {
                Path.of(appData, "FamilyTravelPlanner", "auth_session.json")
            } else {
                Path.of(System.getProperty("user.home", "."), ".family_travel_planner", "auth_session.json")
            }
        }

        fun docPathPrefix(): String =
            "projects/$FIREBASE_PROJECT_ID/databases/$FIRESTORE_DATABASE_ID/documents"

        fun normalizeFamCode(raw: String): String {
            val cleaned = raw.trim().uppercase().replace("　", "").replace(" ", "")
            return when {
                CODE_REGEX.matches(cleaned) -> cleaned
                cleaned.matches(Regex("^[A-Z0-9]{6}$")) -> "FAM-$cleaned"
                else -> cleaned
            }
        }

        fun isValidFamCode(code: String): Boolean = CODE_REGEX.matches(code)

        fun generateFamCode(): String = buildString(10) {
            append("FAM-")
            repeat(6) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    private val changeStream by lazy {
        FirestoreChangeStream(firestoreOrigin, "projects/$FIREBASE_PROJECT_ID/databases/$FIRESTORE_DATABASE_ID")
    }

    /** Watches one group until the connection ends; [onChange] says that something in it is new. */
    suspend fun watchGroup(groupCode: String, onReady: () -> Unit, onChange: () -> Unit) {
        val token = withContext(Dispatchers.IO) { ensureFreshIdToken().getOrThrow() }
        changeStream.listen(token, session.uid, normalizeFamCode(groupCode), onReady, onChange)
    }

    internal fun firestoreBaseUrl(): String = "$firestoreOrigin/v1/${docPathPrefix()}"

    private val tokenMutex = Mutex()
    @Volatile
    private var chatNewestFirst = true

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var session: DesktopAuthSession = loadSession()

    fun currentSession(): DesktopAuthSession = session

    fun effectiveGoogleClientId(overrideClientId: String = ""): String =
        overrideClientId.trim().ifBlank {
            session.customOAuthClientId.trim().ifBlank {
                System.getenv("GOOGLE_DESKTOP_CLIENT_ID")?.trim().orEmpty().ifBlank {
                    DEFAULT_GOOGLE_WEB_CLIENT_ID
                }
            }
        }

    fun effectiveGoogleClientSecret(overrideSecret: String = ""): String =
        overrideSecret.trim().ifBlank {
            session.customOAuthClientSecret.trim().ifBlank {
                System.getenv("GOOGLE_DESKTOP_CLIENT_SECRET")?.trim().orEmpty()
            }
        }

    /** Google lets a browser come back to a computer only for a client made for computers; the app's own is one for the web. */
    fun hasClientForComputers(): Boolean = effectiveGoogleClientId() != DEFAULT_GOOGLE_WEB_CLIENT_ID

    private fun loadSession(): DesktopAuthSession {
        if (!Files.exists(sessionPath)) return DesktopAuthSession()
        return runCatching {
            val raw = Files.readString(sessionPath, StandardCharsets.UTF_8)
            jsonCodec.decodeFromString<DesktopAuthSession>(raw)
        }.getOrDefault(DesktopAuthSession())
    }

    private fun saveSession(next: DesktopAuthSession) {
        session = next
        runCatching {
            sessionPath.parent?.let { Files.createDirectories(it) }
            Files.writeString(sessionPath, jsonCodec.encodeToString(next), StandardCharsets.UTF_8)
        }
    }

    fun clearSession() {
        val keptClientId = session.customOAuthClientId
        val keptSecret = session.customOAuthClientSecret
        saveSession(
            DesktopAuthSession(
                customOAuthClientId = keptClientId,
                customOAuthClientSecret = keptSecret
            )
        )
    }

    suspend fun signInWithEmailPassword(
        email: String,
        password: String,
        createAccount: Boolean,
        displayNameHint: String = ""
    ): Result<DesktopAuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanEmail = email.trim()
            require(cleanEmail.contains("@")) { "Invalid email address" }
            require(password.length >= 6) { "Password must be at least 6 characters" }
            val endpoint = if (createAccount) "accounts:signUp" else "accounts:signInWithPassword"
            val bodyJson = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()
            val respObj = postJson("https://identitytoolkit.googleapis.com/v1/$endpoint?key=$FIREBASE_API_KEY", bodyJson)
            val idToken = respObj["idToken"]?.jsonPrimitive?.content.orEmpty()
            val refreshToken = respObj["refreshToken"]?.jsonPrimitive?.content.orEmpty()
            val uid = respObj["localId"]?.jsonPrimitive?.content.orEmpty()
            val expiresSec = respObj["expiresIn"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600L
            var resolvedName = respObj["displayName"]?.jsonPrimitive?.content.orEmpty()
            if (resolvedName.isBlank()) {
                resolvedName = displayNameHint.trim().ifBlank { cleanEmail.substringBefore('@') }
                if (createAccount && idToken.isNotBlank()) {
                    runCatching {
                        val upd = buildJsonObject {
                            put("idToken", idToken)
                            put("displayName", resolvedName)
                            put("returnSecureToken", false)
                        }.toString()
                        postJson("https://identitytoolkit.googleapis.com/v1/accounts:update?key=$FIREBASE_API_KEY", upd)
                    }
                }
            }
            val next = DesktopAuthSession(
                uid = uid,
                email = respObj["email"]?.jsonPrimitive?.content.orEmpty().ifBlank { cleanEmail },
                displayName = resolvedName,
                idToken = idToken,
                refreshToken = refreshToken,
                expiresAtEpochMs = platformCurrentTimeMillis() + (expiresSec * 1000L) - 60_000L,
                customOAuthClientId = session.customOAuthClientId,
                customOAuthClientSecret = session.customOAuthClientSecret
            )
            saveSession(next)
            next
        }
    }

    suspend fun signInWithGoogleBrowserLoopback(
        clientIdInput: String = "",
        clientSecretInput: String = "",
        language: AppLanguage = AppLanguage.JA
    ): Result<DesktopAuthSession> = withContext(Dispatchers.IO) {
        val effLang = AppLanguage.resolveEffective(language)
        val verifier = DesktopOAuthPkceHelper.generateCodeVerifier()
        val challenge = DesktopOAuthPkceHelper.generateCodeChallengeS256(verifier)
        val stateToken = platformUuid().replace("-", "")
        val clientId = effectiveGoogleClientId(clientIdInput)
        val clientSecret = effectiveGoogleClientSecret(clientSecretInput)

        val callbackDeferred = CompletableDeferred<Map<String, String>>()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        val port = server.address.port
        val redirectUri = "http://127.0.0.1:$port/callback"

        server.createContext("/favicon.ico") { exchange ->
            exchange.sendResponseHeaders(204, -1L)
            exchange.close()
        }
        server.createContext("/callback") { exchange ->
            val params = DesktopOAuthPkceHelper.parseQueryParams(exchange.requestURI.rawQuery)
            val errParam = params["error"]?.trim()
            val codeParam = params["code"]?.trim()
            val hasTerminalOutcome = !errParam.isNullOrEmpty() || !codeParam.isNullOrEmpty()
            val ok = errParam.isNullOrEmpty() && !codeParam.isNullOrEmpty() && params["state"] == stateToken
            val safeError = escapeHtml(errParam?.ifBlank { null } ?: if (params["state"] != stateToken && !codeParam.isNullOrEmpty()) "state_mismatch" else "cancelled")
            val html = if (effLang == AppLanguage.JA) {
                if (ok) {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Googleサインインが完了しました</h2><p>このブラウザータブを閉じて、アプリに戻ってください。</p></body></html>"
                } else {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>サインインを完了できませんでした</h2><p>$safeError</p></body></html>"
                }
            } else {
                if (ok) {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Google Sign-In Complete</h2><p>You may close this browser tab and return to Family Travel Planner.</p></body></html>"
                } else {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Sign-In Error</h2><p>$safeError</p></body></html>"
                }
            }
            val bytes = html.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", "text/html; charset=utf-8")
            exchange.sendResponseHeaders(if (hasTerminalOutcome) 200 else 400, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
            if (hasTerminalOutcome) {
                callbackDeferred.complete(params)
            }
        }
        server.start()

        try {
            runCatching {
                val authUrl = DesktopOAuthPkceHelper.buildGoogleAuthorizeUrl(
                    clientId = clientId,
                    redirectUri = redirectUri,
                    state = stateToken,
                    codeChallenge = challenge
                )
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI(authUrl))
                } else {
                    error("System browser launch is unavailable on this desktop environment.")
                }

                val params = withTimeoutOrNull(180_000L) { callbackDeferred.await() }
                    ?: error(if (effLang == AppLanguage.JA) "Googleサインインがタイムアウトしました" else "Google sign-in timed out")

                val oauthErr = params["error"]
                if (!oauthErr.isNullOrBlank()) {
                    error("Google OAuth error: $oauthErr")
                }
                if (params["state"] != stateToken) {
                    error("OAuth state mismatch")
                }
                val code = params["code"]?.takeIf { it.isNotBlank() } ?: error("Authorization code missing")

                val formBody = buildString {
                    append("code=").append(platformUrlEncode(code))
                    append("&client_id=").append(platformUrlEncode(clientId))
                    if (clientSecret.isNotBlank()) {
                        append("&client_secret=").append(platformUrlEncode(clientSecret))
                    }
                    append("&redirect_uri=").append(platformUrlEncode(redirectUri))
                    append("&grant_type=authorization_code")
                    append("&code_verifier=").append(platformUrlEncode(verifier))
                }
                val tokenJson = postForm("https://oauth2.googleapis.com/token", formBody)
                val googleIdToken = tokenJson["id_token"]?.jsonPrimitive?.content.orEmpty()
                val googleAccessToken = tokenJson["access_token"]?.jsonPrimitive?.content.orEmpty()
                require(googleIdToken.isNotBlank() || googleAccessToken.isNotBlank()) {
                    "Google token exchange succeeded without id_token or access_token"
                }
                val postBody = buildString {
                    if (googleIdToken.isNotBlank()) append("id_token=").append(platformUrlEncode(googleIdToken)).append("&")
                    if (googleAccessToken.isNotBlank()) append("access_token=").append(platformUrlEncode(googleAccessToken)).append("&")
                    append("providerId=google.com")
                }
                signInWithFirebaseIdp(
                    postBody = postBody,
                    requestUri = redirectUri,
                    customClientId = clientIdInput.trim(),
                    customClientSecret = clientSecretInput.trim()
                ).getOrThrow()
            }
        } finally {
            server.stop(0)
        }
    }

    suspend fun signInWithGoogleIdTokenPaste(rawToken: String): Result<DesktopAuthSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = rawToken.trim()
                require(clean.isNotBlank()) { "ID token cannot be blank" }
                signInWithFirebaseIdp(
                    postBody = "id_token=${platformUrlEncode(clean)}&providerId=google.com",
                    requestUri = "http://localhost"
                ).getOrThrow()
            }
        }

    private fun signInWithFirebaseIdp(
        postBody: String,
        requestUri: String,
        customClientId: String = session.customOAuthClientId,
        customClientSecret: String = session.customOAuthClientSecret
    ): Result<DesktopAuthSession> = runCatching {
        val bodyJson = buildJsonObject {
            put("postBody", postBody)
            put("requestUri", requestUri)
            put("returnIdpCredential", true)
            put("returnSecureToken", true)
        }.toString()
        val respObj = postJson(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$FIREBASE_API_KEY",
            bodyJson
        )
        val expiresSec = respObj["expiresIn"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600L
        val next = DesktopAuthSession(
            uid = respObj["localId"]?.jsonPrimitive?.content.orEmpty(),
            email = respObj["email"]?.jsonPrimitive?.content.orEmpty(),
            displayName = respObj["displayName"]?.jsonPrimitive?.content.orEmpty()
                .ifBlank { respObj["fullName"]?.jsonPrimitive?.content.orEmpty() }
                .ifBlank { respObj["email"]?.jsonPrimitive?.content.orEmpty().substringBefore('@') },
            idToken = respObj["idToken"]?.jsonPrimitive?.content.orEmpty(),
            refreshToken = respObj["refreshToken"]?.jsonPrimitive?.content.orEmpty(),
            expiresAtEpochMs = platformCurrentTimeMillis() + (expiresSec * 1000L) - 60_000L,
            customOAuthClientId = customClientId,
            customOAuthClientSecret = customClientSecret
        )
        require(next.uid.isNotBlank() && next.idToken.isNotBlank()) { "Firebase IDP sign-in returned empty UID/token" }
        saveSession(next)
        next
    }

    suspend fun ensureFreshIdToken(): Result<String> = withContext(Dispatchers.IO) {
        // Parallel requests wait here, so an expired token is refreshed once and not once per request.
        tokenMutex.withLock { runCatching {
            val cur = session
            require(cur.refreshToken.isNotBlank()) { "Not signed in" }
            if (cur.idToken.isNotBlank() && platformCurrentTimeMillis() < cur.expiresAtEpochMs) {
                return@runCatching cur.idToken
            }
            val form = "grant_type=refresh_token&refresh_token=${platformUrlEncode(cur.refreshToken)}"
            val resp = postForm("https://securetoken.googleapis.com/v1/token?key=$FIREBASE_API_KEY", form)
            val nextIdToken = resp["id_token"]?.jsonPrimitive?.content.orEmpty()
            val nextRefresh = resp["refresh_token"]?.jsonPrimitive?.content.orEmpty().ifBlank { cur.refreshToken }
            val nextUid = resp["user_id"]?.jsonPrimitive?.content.orEmpty().ifBlank { cur.uid }
            val expiresSec = resp["expires_in"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600L
            require(nextIdToken.isNotBlank()) { "Failed to refresh Firebase token" }
            saveSession(
                cur.copy(
                    uid = nextUid,
                    idToken = nextIdToken,
                    refreshToken = nextRefresh,
                    expiresAtEpochMs = platformCurrentTimeMillis() + (expiresSec * 1000L) - 60_000L
                )
            )
            nextIdToken
        } }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        avatarEmoji: String,
        activeFamilyGroupCode: String,
        familyRole: String,
        preferences: String,
        themeColorHex: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val docPath = "${docPathPrefix()}/users/$uid"
            val existing = firestoreGet(docPath, token)
            val safeCode = activeFamilyGroupCode.takeIf { isValidFamCode(it) }.orEmpty()
            val fieldsMap = linkedMapOf<String, JsonElement>(
                "displayName" to fsString(displayName.trim().ifBlank { "Member" }.take(50)),
                "avatarEmoji" to fsString(avatarEmoji.ifBlank { "avatar_fox" }.take(32)),
                "activeFamilyGroupCode" to fsString(safeCode),
                "familyRole" to fsString(familyRole.ifBlank { "家族" }.take(40)),
                "preferences" to fsString(preferences.take(500)),
                "themeColorHex" to fsString(themeColorHex.ifBlank { "#FF6F91" }.take(16))
            )
            if (existing == null) {
                fieldsMap["userId"] = fsString(uid)
                firestoreCommitWrite(
                    token = token,
                    docPath = docPath,
                    fields = fieldsMap,
                    exists = false,
                    updateMaskFields = null,
                    serverTimeFields = listOf("createdAt", "updatedAt")
                )
            } else {
                firestoreCommitWrite(
                    token = token,
                    docPath = docPath,
                    fields = fieldsMap,
                    exists = true,
                    updateMaskFields = fieldsMap.keys.toList(),
                    serverTimeFields = listOf("updatedAt")
                )
            }
        }
    }

    suspend fun saveFullUserBackup(
        bundle: DesktopFullBackupBundle,
        appVersion: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val payloadJson = jsonCodec.encodeToString(bundle)
            require(payloadJson.length <= 890_000) { "Backup size exceeds 890KB Firestore document limit" }
            val docPath = "${docPathPrefix()}/users/$uid/backups/full_state"
            val existing = firestoreGet(docPath, token, listOf("schemaVersion"))
            val fields = linkedMapOf<String, JsonElement>(
                "schemaVersion" to fsInt(bundle.schemaVersion.coerceAtLeast(1)),
                "payloadJson" to fsString(payloadJson),
                "planCount" to fsInt(bundle.plans.size.coerceAtLeast(0)),
                "appVersion" to fsString(appVersion.ifBlank { AppBuildInfo.APP_VERSION_NAME }.take(40))
            )
            if (existing == null) {
                fields["userId"] = fsString(uid)
                firestoreCommitWrite(
                    token = token,
                    docPath = docPath,
                    fields = fields,
                    exists = false,
                    updateMaskFields = null,
                    serverTimeFields = listOf("createdAt", "updatedAt")
                )
            } else {
                firestoreCommitWrite(
                    token = token,
                    docPath = docPath,
                    fields = fields,
                    exists = true,
                    updateMaskFields = fields.keys.toList(),
                    serverTimeFields = listOf("updatedAt")
                )
            }
        }
    }

    suspend fun fetchFullUserBackup(): Result<DesktopFullBackupBundle?> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val docPath = "${docPathPrefix()}/users/$uid/backups/full_state"
            val doc = firestoreGet(docPath, token) ?: return@runCatching null
            val payloadJson = doc.readString("payloadJson") ?: return@runCatching null
            jsonCodec.decodeFromString<DesktopFullBackupBundle>(payloadJson)
        }
    }

    suspend fun listMyFamilyGroups(): Result<List<DesktopRemoteGroupDoc>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val queryBody = buildJsonObject {
                put("structuredQuery", buildJsonObject {
                    put("from", buildJsonArray {
                        add(buildJsonObject { put("collectionId", "familyGroups") })
                    })
                    put("where", buildJsonObject {
                        put("fieldFilter", buildJsonObject {
                            put("field", buildJsonObject { put("fieldPath", "memberUids") })
                            put("op", "ARRAY_CONTAINS")
                            put("value", fsString(uid))
                        })
                    })
                })
            }.toString()
            firestoreRunQuery("${firestoreBaseUrl()}:runQuery", queryBody, token)
                .mapNotNull(::parseGroupDoc)
        }
    }

    suspend fun fetchFamilyGroup(groupCode: String): Result<DesktopRemoteGroupDoc?> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeFamCode(groupCode)
            require(isValidFamCode(clean)) { "Invalid group code" }
            val token = ensureFreshIdToken().getOrThrow()
            val doc = firestoreGet("${docPathPrefix()}/familyGroups/$clean", token) ?: return@runCatching null
            parseGroupDoc(doc)
        }
    }

    suspend fun createFamilyGroup(
        groupName: String,
        ownerName: String,
        ownerRole: String,
        ownerAvatar: String,
        language: AppLanguage
    ): Result<DesktopRemoteGroupDoc> = withContext(Dispatchers.IO) {
        runCatching {
            val strings = AppLocalization.stringsFor(language)
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val code = generateFamCode()
            val cleanName = groupName.trim().ifBlank { strings.services.defaultGroupName }.take(60)
            val initialMembers = listOf(
                FamilyGroupMemberUi(
                    uid = uid,
                    name = ownerName.trim().ifBlank { strings.services.defaultSelfAuthor }.take(40),
                    role = ownerRole.ifBlank { "代表" },
                    avatar = ownerAvatar.ifBlank { "avatar_fox" }
                )
            )
            val membersJson = encodeBoundedMembersJson(initialMembers)
            val fields = linkedMapOf<String, JsonElement>(
                "inviteCode" to fsString(code),
                "name" to fsString(cleanName),
                "ownerId" to fsString(uid),
                "memberUids" to fsStringArray(listOf(uid)),
                "membersJson" to fsString(membersJson),
                "updatedByUid" to fsString(uid)
            )
            firestoreCommitWrite(
                token = token,
                docPath = "${docPathPrefix()}/familyGroups/$code",
                fields = fields,
                exists = false,
                updateMaskFields = null,
                serverTimeFields = listOf("createdAt", "updatedAt")
            )
            DesktopRemoteGroupDoc(
                inviteCode = code,
                name = cleanName,
                ownerId = uid,
                memberUids = listOf(uid),
                members = initialMembers,
                membersJson = membersJson
            )
        }
    }

    suspend fun joinFamilyGroupByCode(
        rawCode: String,
        memberName: String,
        memberRole: String,
        memberAvatar: String,
        language: AppLanguage
    ): Result<DesktopRemoteGroupDoc> = withContext(Dispatchers.IO) {
        runCatching {
            val strings = AppLocalization.stringsFor(language)
            val cleanCode = normalizeFamCode(rawCode)
            require(isValidFamCode(cleanCode)) { strings.services.toastInvalidFamCode }
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val existing = fetchFamilyGroup(cleanCode).getOrThrow()
                ?: error("Family group $cleanCode not found")
            if (uid in existing.memberUids) return@runCatching existing
            val nextUids = (existing.memberUids + uid).distinct()
            val nextMeta = existing.members.filter { it.uid != uid } + FamilyGroupMemberUi(
                uid = uid,
                name = memberName.trim().ifBlank { strings.services.defaultRoleFamily }.take(40),
                role = memberRole.ifBlank { "家族" },
                avatar = memberAvatar.ifBlank { "avatar_fox" }
            )
            val nextMembersJson = encodeBoundedMembersJson(nextMeta)
            val fields = linkedMapOf<String, JsonElement>(
                "memberUids" to fsStringArray(nextUids),
                "membersJson" to fsString(nextMembersJson),
                "updatedByUid" to fsString(uid)
            )
            firestoreCommitWrite(
                token = token,
                docPath = "${docPathPrefix()}/familyGroups/$cleanCode",
                fields = fields,
                exists = true,
                updateMaskFields = listOf("memberUids", "membersJson", "updatedByUid"),
                serverTimeFields = listOf("updatedAt")
            )
            existing.copy(memberUids = nextUids, members = nextMeta, membersJson = nextMembersJson)
        }
    }

    suspend fun updateMemberCheckIn(
        groupCode: String,
        memberName: String,
        memberRole: String,
        memberAvatar: String,
        checkInState: String,
        checkInNote: String,
        checkInArea: String
    ): Result<DesktopRemoteGroupDoc> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCode = normalizeFamCode(groupCode)
            require(isValidFamCode(cleanCode)) { "Invalid group code" }
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val existing = fetchFamilyGroup(cleanCode).getOrThrow()
                ?: error("Family group $cleanCode not found")
            val existingSelf = existing.members.find { it.uid == uid }
            val updatedSelf = FamilyGroupMemberUi(
                uid = uid,
                name = memberName.trim().ifBlank { existingSelf?.name ?: "Member" }.take(40),
                role = memberRole.ifBlank { existingSelf?.role ?: "家族" }.take(30),
                avatar = memberAvatar.ifBlank { existingSelf?.avatar ?: "avatar_fox" }.take(32),
                checkInState = checkInState.ifBlank { "SAFE" }.take(24),
                checkInNote = checkInNote.trim().take(120),
                checkInArea = checkInArea.trim().take(60),
                checkInAtMs = platformCurrentTimeMillis()
            )
            val nextMeta = existing.members.filterNot { it.uid == uid } + updatedSelf
            val nextMembersJson = encodeBoundedMembersJson(nextMeta)
            val fields = linkedMapOf<String, JsonElement>(
                "membersJson" to fsString(nextMembersJson),
                "updatedByUid" to fsString(uid)
            )
            firestoreCommitWrite(
                token = token,
                docPath = "${docPathPrefix()}/familyGroups/$cleanCode",
                fields = fields,
                exists = true,
                updateMaskFields = listOf("membersJson", "updatedByUid"),
                serverTimeFields = listOf("updatedAt")
            )
            existing.copy(members = nextMeta, membersJson = nextMembersJson)
        }
    }

    /** Versions only: the trips themselves can be hundreds of KB and are fetched when they changed. */
    suspend fun listGroupSyncHeads(groupCode: String): Result<List<DesktopRemoteSyncHead>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = normalizeFamCode(groupCode)
                require(isValidFamCode(clean)) { "Invalid group code" }
                val token = ensureFreshIdToken().getOrThrow()
                val query = memberQuery("syncState", select = listOf("version", "memberUids"))
                firestoreRunQuery("${firestoreBaseUrl()}/familyGroups/$clean:runQuery", query, token).map { doc ->
                    DesktopRemoteSyncHead(
                        id = docId(doc),
                        version = doc.readInt("version") ?: 1,
                        memberUids = doc.readStringArray("memberUids")
                    )
                }
            }
        }

    suspend fun fetchGroupSyncState(groupCode: String, docId: String): Result<DesktopRemoteSyncStateDoc?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureFreshIdToken().getOrThrow()
                val doc = firestoreGet("${docPathPrefix()}/familyGroups/$groupCode/syncState/$docId", token)
                    ?: return@runCatching null
                DesktopRemoteSyncStateDoc(
                    id = docId,
                    groupCode = doc.readString("groupCode") ?: groupCode,
                    memberUids = doc.readStringArray("memberUids"),
                    tripTitle = doc.readString("tripTitle").orEmpty(),
                    payloadJson = doc.readString("payloadJson") ?: "{}",
                    version = doc.readInt("version") ?: 1,
                    updatedByUid = doc.readString("updatedByUid").orEmpty(),
                    updatedByName = doc.readString("updatedByName").orEmpty()
                )
            }
        }

    /** Lets members who joined after a trip was shared see it, without touching its content or version. */
    suspend fun shareTripWithMembers(groupCode: String, docId: String, memberUids: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureFreshIdToken().getOrThrow()
                firestoreCommitWrite(
                    token = token,
                    docPath = "${docPathPrefix()}/familyGroups/$groupCode/syncState/$docId",
                    fields = mapOf("memberUids" to fsStringArray(memberUids), "updatedByUid" to fsString(session.uid)),
                    exists = true,
                    updateMaskFields = listOf("memberUids", "updatedByUid"),
                    serverTimeFields = listOf("updatedAt")
                )
            }
        }

    private fun docId(doc: JsonObject): String =
        doc["name"]?.jsonPrimitive?.content.orEmpty().substringAfterLast('/')

    private fun memberQuery(
        collection: String,
        select: List<String> = emptyList(),
        newestFirst: Boolean? = null,
        limit: Int? = null
    ): String = buildJsonObject {
        put("structuredQuery", buildJsonObject {
            if (select.isNotEmpty()) {
                put("select", buildJsonObject {
                    put("fields", buildJsonArray {
                        select.forEach { add(buildJsonObject { put("fieldPath", it) }) }
                    })
                })
            }
            put("from", buildJsonArray { add(buildJsonObject { put("collectionId", collection) }) })
            put("where", buildJsonObject {
                put("fieldFilter", buildJsonObject {
                    put("field", buildJsonObject { put("fieldPath", "memberUids") })
                    put("op", "ARRAY_CONTAINS")
                    put("value", fsString(session.uid))
                })
            })
            if (newestFirst != null) {
                put("orderBy", buildJsonArray {
                    add(buildJsonObject {
                        put("field", buildJsonObject { put("fieldPath", "createdAt") })
                        put("direction", if (newestFirst) "DESCENDING" else "ASCENDING")
                    })
                })
            }
            if (limit != null) put("limit", limit)
        })
    }.toString()

    suspend fun pushSyncTripState(
        group: DesktopRemoteGroupDoc,
        payload: DesktopSyncTripPayload,
        updatedByName: String,
        nextVersion: Int,
        explicitDocId: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val targetDocId = explicitDocId?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
                ?: sanitizeSyncDocId(payload.plan.syncId)
            val docPath = "${docPathPrefix()}/familyGroups/${group.inviteCode}/syncState/$targetDocId"
            val existing = firestoreGet(docPath, token, listOf("version"))
            val existingVer = existing?.readInt("version") ?: 0
            if (existingVer >= nextVersion) throw DesktopStaleSyncException()
            val resolvedVer = maxOf(nextVersion, existingVer + 1).coerceAtLeast(1)
            val encodedPayload = jsonCodec.encodeToString(payload)
            require(encodedPayload.length <= 480_000) { "Sync payload exceeds 480KB limit" }
            val safeTitle = payload.plan.title.take(120).ifBlank { "Travel Plan" }
            val safeActor = updatedByName.ifBlank { "Family" }.take(50)

            val memberUids = (group.memberUids + uid).distinct()
            val fields = linkedMapOf<String, JsonElement>(
                "memberUids" to fsStringArray(memberUids),
                "tripTitle" to fsString(safeTitle),
                "payloadJson" to fsString(encodedPayload),
                "version" to fsInt(resolvedVer),
                "updatedByUid" to fsString(uid),
                "updatedByName" to fsString(safeActor)
            )
            try {
                if (existing == null) {
                    fields["groupCode"] = fsString(group.inviteCode)
                    firestoreCommitWrite(
                        token = token,
                        docPath = docPath,
                        fields = fields,
                        exists = false,
                        updateMaskFields = null,
                        serverTimeFields = listOf("createdAt", "updatedAt")
                    )
                } else {
                    firestoreCommitWrite(
                        token = token,
                        docPath = docPath,
                        fields = fields,
                        exists = true,
                        updateMaskFields = fields.keys.toList(),
                        serverTimeFields = listOf("updatedAt"),
                        unchangedSince = existing["updateTime"]?.jsonPrimitive?.content
                    )
                }
            } catch (e: FirestoreApiException) {
                // Someone saved between the check above and this write (Firestore answers 400 or 409).
                val nowVer = if (e.httpCode == 400 || e.httpCode == 409) {
                    firestoreGet(docPath, token, listOf("version"))?.readInt("version") ?: 0
                } else 0
                if (nowVer > existingVer) throw DesktopStaleSyncException()
                throw e
            }
            resolvedVer
        }
    }

    /** Id of the newest message, so that a poll reads one document while nobody is chatting. */
    suspend fun latestFamilyChatId(groupCode: String): Result<String?> = withContext(Dispatchers.IO) {
        runCatching { queryChat(groupCode, limit = 1).lastOrNull()?.id }
    }

    /** The newest 40 messages, oldest first. */
    suspend fun listFamilyChat(groupCode: String): Result<List<FamilyChatEntryUi>> = withContext(Dispatchers.IO) {
        runCatching { queryChat(groupCode, limit = 40) }
    }

    private suspend fun queryChat(groupCode: String, limit: Int): List<FamilyChatEntryUi> {
        val clean = normalizeFamCode(groupCode)
        require(isValidFamCode(clean)) { "Invalid group code" }
        val token = ensureFreshIdToken().getOrThrow()
        val url = "${firestoreBaseUrl()}/familyGroups/$clean:runQuery"
        fun run(newestFirst: Boolean, max: Int?) =
            firestoreRunQuery(url, memberQuery("chatMessages", newestFirst = newestFirst, limit = max), token)
        val docs = if (chatNewestFirst) {
            try {
                run(newestFirst = true, max = limit).reversed()
            } catch (e: FirestoreApiException) {
                // This database may only have the ascending index, which is what older versions used.
                if (e.httpCode != 400) throw e
                run(newestFirst = false, max = null).takeLast(limit).also { chatNewestFirst = false }
            }
        } else {
            run(newestFirst = false, max = null).takeLast(limit)
        }
        return docs.map { doc ->
            FamilyChatEntryUi(
                id = docId(doc),
                senderName = doc.readString("senderName") ?: "Family",
                text = doc.readString("text").orEmpty(),
                isImportant = doc.readBool("isImportant") ?: false
            )
        }
    }

    suspend fun sendFamilyChatMessage(
        group: DesktopRemoteGroupDoc,
        senderName: String,
        senderAvatar: String,
        text: String,
        isImportant: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = text.trim().take(1000)
            if (cleaned.isBlank()) return@runCatching
            val token = ensureFreshIdToken().getOrThrow()
            val uid = session.uid
            val messageId = "msg_${platformUuid().replace("-", "").take(20)}"
            val docPath = "${docPathPrefix()}/familyGroups/${group.inviteCode}/chatMessages/$messageId"
            val fields = linkedMapOf<String, JsonElement>(
                "groupCode" to fsString(group.inviteCode),
                "memberUids" to fsStringArray((group.memberUids + uid).distinct()),
                "senderUid" to fsString(uid),
                "senderName" to fsString(senderName.ifBlank { "Family" }.take(50)),
                "senderAvatar" to fsString(senderAvatar.ifBlank { "chat" }.take(32)),
                "text" to fsString(cleaned),
                "isImportant" to fsBool(isImportant)
            )
            firestoreCommitWrite(
                token = token,
                docPath = docPath,
                fields = fields,
                exists = false,
                updateMaskFields = null,
                serverTimeFields = listOf("createdAt")
            )
        }
    }

    internal fun sanitizeSyncDocId(syncId: String?): String {
        val raw = syncId?.trim().orEmpty()
        if (raw.isBlank()) return "shared_trip"
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return if (cleaned.isBlank()) "shared_trip" else "plan_$cleaned"
    }

    private fun parseGroupDoc(doc: JsonObject): DesktopRemoteGroupDoc? {
        val fields = doc["fields"]?.jsonObject ?: return null
        val inviteCode = fields.readString("inviteCode")
            ?: doc["name"]?.jsonPrimitive?.content.orEmpty().substringAfterLast('/')
        if (inviteCode.isBlank()) return null
        val membersJson = fields.readString("membersJson") ?: "[]"
        val members = runCatching {
            jsonCodec.decodeFromString<List<FamilyGroupMemberUi>>(membersJson)
        }.getOrDefault(emptyList())
        return DesktopRemoteGroupDoc(
            inviteCode = inviteCode,
            name = fields.readString("name") ?: inviteCode,
            ownerId = fields.readString("ownerId").orEmpty(),
            memberUids = fields.readStringArray("memberUids"),
            members = members,
            membersJson = membersJson
        )
    }

    private fun firestoreGet(fullDocPath: String, idToken: String, onlyFields: List<String> = emptyList()): JsonObject? {
        val rel = fullDocPath.removePrefix("${docPathPrefix()}/")
        val mask = onlyFields.joinToString("&") { "mask.fieldPaths=$it" }
        val url = "${firestoreBaseUrl()}/$rel" + if (mask.isEmpty()) "" else "?$mask"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $idToken")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (resp.code == 404) return null
            if (!resp.isSuccessful) throw FirestoreApiException(resp.code, extractApiError(raw, resp.code))
            return jsonCodec.parseToJsonElement(raw).jsonObject
        }
    }

    private fun firestoreRunQuery(url: String, queryJson: String, idToken: String): List<JsonObject> {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $idToken")
            .post(queryJson.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) throw FirestoreApiException(resp.code, extractApiError(raw, resp.code))
            val arr = jsonCodec.parseToJsonElement(raw).jsonArray
            return arr.mapNotNull { elem ->
                (elem as? JsonObject)?.get("document") as? JsonObject
            }
        }
    }

    private fun firestoreCommitWrite(
        token: String,
        docPath: String,
        fields: Map<String, JsonElement>,
        exists: Boolean,
        updateMaskFields: List<String>?,
        serverTimeFields: List<String>,
        unchangedSince: String? = null
    ) {
        val body = buildJsonObject {
            put("writes", buildJsonArray {
                add(buildJsonObject {
                    put("update", buildJsonObject {
                        put("name", docPath)
                        put("fields", JsonObject(fields))
                    })
                    if (!updateMaskFields.isNullOrEmpty()) {
                        put("updateMask", buildJsonObject {
                            put("fieldPaths", buildJsonArray {
                                updateMaskFields.forEach { add(JsonPrimitive(it)) }
                            })
                        })
                    }
                    put("currentDocument", buildJsonObject {
                        if (unchangedSince != null) put("updateTime", unchangedSince) else put("exists", exists)
                    })
                    if (serverTimeFields.isNotEmpty()) {
                        put("updateTransforms", buildJsonArray {
                            serverTimeFields.forEach { fp ->
                                add(buildJsonObject {
                                    put("fieldPath", fp)
                                    put("setToServerValue", "REQUEST_TIME")
                                })
                            }
                        })
                    }
                })
            })
        }.toString()
        val url = "${firestoreBaseUrl()}:commit"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .post(body.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) throw FirestoreApiException(resp.code, extractApiError(raw, resp.code))
        }
    }

    private fun postJson(url: String, jsonBody: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) throw FirestoreApiException(resp.code, extractApiError(raw, resp.code))
            return jsonCodec.parseToJsonElement(raw).jsonObject
        }
    }

    private fun postForm(url: String, formBody: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .post(formBody.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) throw FirestoreApiException(resp.code, extractApiError(raw, resp.code))
            return jsonCodec.parseToJsonElement(raw).jsonObject
        }
    }

    private fun extractApiError(raw: String, code: Int): String {
        val parsed = runCatching {
            val root = jsonCodec.parseToJsonElement(raw).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                ?: root["error_description"]?.jsonPrimitive?.content
                ?: root["error"]?.jsonPrimitive?.content
        }.getOrNull()
        return parsed ?: "HTTP $code: ${raw.take(220)}"
    }

    private fun JsonObject.readString(key: String): String? {
        val fieldsObj = (this["fields"] as? JsonObject) ?: this
        val v = fieldsObj[key] as? JsonObject ?: return null
        return (v["stringValue"] as? JsonPrimitive)?.content
    }

    private fun JsonObject.readInt(key: String): Int? {
        val fieldsObj = (this["fields"] as? JsonObject) ?: this
        val v = fieldsObj[key] as? JsonObject ?: return null
        return (v["integerValue"] as? JsonPrimitive)?.content?.toIntOrNull()
    }

    private fun JsonObject.readBool(key: String): Boolean? {
        val fieldsObj = (this["fields"] as? JsonObject) ?: this
        val v = fieldsObj[key] as? JsonObject ?: return null
        return (v["booleanValue"] as? JsonPrimitive)?.booleanOrNull
    }

    private fun JsonObject.readStringArray(key: String): List<String> {
        val fieldsObj = (this["fields"] as? JsonObject) ?: this
        val arr = (fieldsObj[key] as? JsonObject)
            ?.get("arrayValue") as? JsonObject ?: return emptyList()
        val values = arr["values"] as? JsonArray ?: return emptyList()
        return values.mapNotNull { elem ->
            ((elem as? JsonObject)?.get("stringValue") as? JsonPrimitive)?.content
        }
    }

    private fun fsString(v: String): JsonObject = buildJsonObject { put("stringValue", v) }
    private fun fsInt(v: Int): JsonObject = buildJsonObject { put("integerValue", v.toString()) }
    private fun fsBool(v: Boolean): JsonObject = buildJsonObject { put("booleanValue", v) }
    private fun fsStringArray(list: List<String>): JsonObject = buildJsonObject {
        put("arrayValue", buildJsonObject {
            put("values", buildJsonArray {
                list.forEach { add(fsString(it)) }
            })
        })
    }
}

internal fun DesktopPreferencesSnapshotToPayload(prefs: com.example.data.prefs.AppPreferencesState): PreferencesCloudBackupPayload =
    PreferencesCloudBackupPayload(
        themeId = prefs.themeId.name,
        isDarkMode = prefs.isDarkMode,
        oledBlack = prefs.oledBlack,
        uiStyleCode = prefs.uiStyleCode,
        useDynamicColor = prefs.useDynamicColor,
        fontScale = prefs.fontScale,
        disableInAppBrowser = prefs.disableInAppBrowser,
        useDefaultExternalBrowser = prefs.useDefaultExternalBrowser,
        flowingGradientsEnabled = prefs.flowingGradientsEnabled,
        gradientFlowSpeed = prefs.gradientFlowSpeed,
        hapticsEnabled = prefs.hapticsEnabled,
        appLanguageCode = prefs.appLanguageCode,
        shizukuAutoCheckUpdates = prefs.shizukuAutoCheckUpdates,
        activeFamilyGroupCode = prefs.activeFamilyGroupCode,
        activeTravelId = prefs.activeTravelId,
        selectedAccountId = prefs.selectedAccountId,
        hydrationMl = prefs.hydrationMl,
        hydrationTargetMl = prefs.hydrationTargetMl,
        activeSafetyIntervalMin = prefs.activeSafetyIntervalMin,
        aiModel = prefs.aiModel,
        aiPersona = prefs.aiPersona,
        aiTemperature = prefs.aiTemperature,
        aiKillSwitchActive = prefs.aiKillSwitchActive,
        shioriTemplateId = prefs.shioriTemplateId,
        shioriThemeColor = prefs.shioriThemeColor,
        shioriCustomTitle = prefs.shioriCustomTitle,
        shioriStickersCsv = prefs.shioriStickersCsv,
        customBathTypes = prefs.customBathTypes,
        fullCloudAutoSaveEnabled = prefs.fullCloudAutoSaveEnabled,
        childPassports = prefs.childPassports,
        timeCapsules = prefs.timeCapsules,
        bingoItems = prefs.bingoItems,
        customRendezvousSpots = prefs.customRendezvousSpots,
        enabledExtensions = prefs.enabledExtensions.toList(),
        customStickers = prefs.customStickers,
        savedShioriEditions = prefs.savedShioriEditions
    )
