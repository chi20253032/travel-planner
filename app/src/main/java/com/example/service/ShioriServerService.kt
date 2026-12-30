package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.data.db.AppDatabase
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.repository.TravelRepository
import com.example.service.web.ShioriSyncBridge
import com.example.service.web.ShioriWebApiHandler
import com.example.service.web.ShioriWebI18n
import com.example.service.web.WebDoor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.time.LocalDate

class ShioriServerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var serverJob: Job? = null

    companion object {
        const val CHANNEL_ID = "shiori_server_channel"
        const val NOTIFICATION_ID = 1001
        private const val MAX_BODY_BYTES = 6 * 1024 * 1024
        private const val MAX_HEADER_LINES = 64
        private const val KEY_DOOR = "shiori_server_key"
        private const val MAX_HEADER_LINE_BYTES = 8192

        val isServiceRunning = MutableStateFlow(false)
        val serverUrl = MutableStateFlow("")
        val dataRevision = MutableStateFlow(1)

        private var serverSocket: ServerSocket? = null

        fun start(context: Context) {
            val intent = Intent(context, ShioriServerService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ShioriServerService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel(AppLocalization.stringsFor(AppLanguage.SYSTEM))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initLang = AppLanguage.SYSTEM
        val initWeb = ShioriWebI18n.forLanguage(initLang)
        val notification = buildNotification(initWeb.serverStartingTitle, initWeb.serverStartingBody)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        if (started.isFailure) {
            isServiceRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        isServiceRunning.value = true
        startServer()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isServiceRunning.value = false
        serverUrl.value = ""
        stopServer()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startServer() {
        serverJob?.cancel()
        runCatching { serverSocket?.close() }
        serverJob = serviceScope.launch {
            val db = AppDatabase.getDatabase(applicationContext)
            val dao = db.travelDao()
            val settings = AppSettingsDataStore(applicationContext)
            val sharedPrefs = getSharedPreferences("family_travel_settings", Context.MODE_PRIVATE)
            val initPrefs = runCatching { settings.stateFlow.first() }.getOrElse { AppPreferencesState() }
            val initLang = AppLanguage.fromCode(initPrefs.appLanguageCode)
            val initStrings = AppLocalization.stringsFor(initLang)
            val initWeb = ShioriWebI18n.forLanguage(initLang)
            // The same key every time, so that a page the family has kept open or saved still opens.
            val key = sharedPrefs.getString(KEY_DOOR, null)?.takeIf { it.length >= 12 }
                ?: WebDoor.newKey().also { sharedPrefs.edit().putString(KEY_DOOR, it).apply() }
            val door = WebDoor(key)
            createNotificationChannel(initStrings)
            try {
                var boundSocket: ServerSocket? = null
                var boundPort = 8080
                for (candidate in 8080..8085) {
                    val attempt = runCatching {
                        ServerSocket().apply {
                            reuseAddress = true
                            bind(InetSocketAddress(candidate))
                        }
                    }.getOrNull()
                    if (attempt != null) {
                        boundSocket = attempt
                        boundPort = candidate
                        break
                    }
                }
                val socket = boundSocket ?: throw java.io.IOException(initWeb.serverPortError)
                serverSocket = socket
                val ip = getLocalIpAddress()
                val url = door.address("http://$ip:$boundPort")
                serverUrl.value = url
                updateNotification(initStrings.services.serverRunningTitle, initStrings.services.serverRunningBodyFmt.format(url))

                while (isServiceRunning.value) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        var responseSent = false
                        runCatching {
                            client.use { cl ->
                                runCatching { cl.soTimeout = 10000 }
                                val bis = BufferedInputStream(cl.getInputStream())
                                val os = cl.getOutputStream()

                                val requestLine = readAsciiLine(bis) ?: return@use
                                val parts = requestLine.split(" ")
                                if (parts.size < 2) return@use
                                val method = parts[0].uppercase()
                                val path = parts[1]

                                var contentLength = 0
                                var contentType = ""
                                var cookies = ""
                                var headerCount = 0
                                while (headerCount < MAX_HEADER_LINES) {
                                    val line = readAsciiLine(bis) ?: break
                                    if (line.isEmpty()) break
                                    headerCount++
                                    val colonIdx = line.indexOf(':')
                                    if (colonIdx > 0) {
                                        val name = line.substring(0, colonIdx).trim().lowercase()
                                        val value = line.substring(colonIdx + 1).trim()
                                        when (name) {
                                            "content-length" -> contentLength = (value.toIntOrNull() ?: 0).coerceAtLeast(0)
                                            "content-type" -> contentType = value
                                            "cookie" -> cookies = value
                                        }
                                    }
                                }

                                val answer = door.answer(path, cookies)
                                if (answer == WebDoor.Answer.SHUT) {
                                    val language = AppLanguage.fromCode(runCatching { settings.stateFlow.first() }.getOrElse { initPrefs }.appLanguageCode)
                                    writeHttpResponse(
                                        os = os,
                                        statusCode = 403,
                                        contentType = "text/html; charset=utf-8",
                                        body = WebDoor.shutPage(AppLanguage.resolveEffective(language) == AppLanguage.JA).toByteArray(Charsets.UTF_8)
                                    )
                                    responseSent = true
                                    return@use
                                }
                                val arrival = if (answer == WebDoor.Answer.WELCOME) mapOf("Set-Cookie" to door.cookie()) else emptyMap()

                                if (method == "OPTIONS") {
                                    writeHttpResponse(
                                        os = os,
                                        statusCode = 204,
                                        contentType = "text/plain; charset=utf-8",
                                        body = ByteArray(0)
                                    )
                                    responseSent = true
                                    return@use
                                }

                                if (contentLength > MAX_BODY_BYTES) {
                                    val errPrefs = runCatching { settings.stateFlow.first() }.getOrElse { initPrefs }
                                    val errWeb = ShioriWebI18n.forLanguage(AppLanguage.fromCode(errPrefs.appLanguageCode))
                                    val escapedErr = errWeb.payloadTooLargeError.replace("\"", "\\\"")
                                    writeHttpResponse(
                                        os = os,
                                        statusCode = 413,
                                        contentType = "application/json; charset=utf-8",
                                        body = """{"ok":false,"error":"$escapedErr"}""".toByteArray(Charsets.UTF_8)
                                    )
                                    responseSent = true
                                    return@use
                                }
                                val bodyBytes = if (contentLength in 1..MAX_BODY_BYTES) {
                                    readExactBytes(bis, contentLength)
                                } else {
                                    ByteArray(0)
                                }

                                if (path.startsWith("/api/")) {
                                    val apiResp = ShioriWebApiHandler.handle(
                                        context = applicationContext,
                                        dao = dao,
                                        settings = settings,
                                        sharedPrefs = sharedPrefs,
                                        rawPath = path,
                                        bodyBytes = bodyBytes,
                                        contentTypeHeader = contentType
                                    )
                                    val mergedHeaders = apiResp.extraHeaders + arrival
                                    writeHttpResponse(
                                        os = os,
                                        statusCode = apiResp.statusCode,
                                        contentType = apiResp.contentType,
                                        body = apiResp.body,
                                        isRedirect = apiResp.isRedirect,
                                        redirectLocation = apiResp.redirectLocation,
                                        extraHeaders = mergedHeaders
                                    )
                                    responseSent = true
                                    return@use
                                }

                                val prefsState = runCatching { settings.stateFlow.first() }
                                    .getOrElse { AppPreferencesState() }
                                val activeLanguage = AppLanguage.fromCode(prefsState.appLanguageCode)
                                val strings = AppLocalization.stringsFor(activeLanguage)
                                val web = ShioriWebI18n.forLanguage(activeLanguage)

                                val travelId = ShioriWebApiHandler.resolveActiveTravelId(dao, sharedPrefs, settings)
                                val realPlan = if (travelId > 0) dao.getTravelPlanById(travelId).first() else null
                                val hasRealPlan = (travelId > 0 && realPlan != null)
                                val plan = realPlan ?: TravelPlan(
                                    id = -1,
                                    title = strings.appTitle,
                                    destinations = strings.services.defaultPlanUnset,
                                    year = LocalDate.now().year.toString(),
                                    days = strings.services.defaultPlanDays,
                                    transport = web.defaultTransportBoth,
                                    accommodation = web.defaultUnplanned,
                                    reservationStatus = "計画中",
                                    memo = web.defaultNewPlanMemo,
                                    homeLocation = strings.services.defaultPlanDest
                                )

                                val members = dao.getAllMembers().first()
                                val allPlans = dao.getAllTravelPlans().first()

                                val timeline = if (hasRealPlan) dao.getTimelineForTravel(travelId).first() else emptyList()
                                val checklist = if (hasRealPlan) dao.getChecklistForTravel(travelId).first() else emptyList()
                                val stickyNotes = if (hasRealPlan) dao.getStickyNotesForTravel(travelId).first() else emptyList()
                                val budget = if (hasRealPlan) dao.getBudgetForTravel(travelId).first() else null
                                val foodPlans = if (hasRealPlan) dao.getFoodPlansForTravel(travelId).first() else emptyList()
                                val roomAllocations = if (hasRealPlan) dao.getRoomAllocationsForTravel(travelId).first() else emptyList()
                                val wishPlaces = if (hasRealPlan) dao.getWishPlacesForTravel(travelId).first() else emptyList()
                                val chatMessages = if (hasRealPlan) dao.getChatMessagesForTravel(travelId).first() else emptyList()
                                val expenses = if (hasRealPlan) dao.getExpensesForTravel(travelId).first() else emptyList()
                                val settlement = TravelRepository.calculateSettlement(expenses, members)
                                val onsenPlans = if (hasRealPlan) dao.getOnsenPlansForTravel(travelId).first() else emptyList()
                                val accounts = dao.getAllUserAccounts().first()
                                val invites = dao.getAllGroupShareInvites().first()
                                val stamps = if (hasRealPlan) dao.getStampsForTravel(travelId).first() else emptyList()
                                val photos = if (hasRealPlan) dao.getPhotosForTravel(travelId).first() else emptyList()
                                val taxiBookings = if (hasRealPlan) dao.getTaxiBookingsForTravel(travelId).first() else emptyList()
                                val agentMemories = dao.getAllAgentMemories().first()

                                val famCode = prefsState.activeFamilyGroupCode.ifBlank {
                                    sharedPrefs.getString("active_family_group_code", "") ?: ""
                                }
                                val bathTypes = prefsState.customBathTypes.ifEmpty { listOf("内湯", "露天") }
                                val customTitle = prefsState.shioriCustomTitle
                                    .ifBlank { sharedPrefs.getString("shiori_custom_title", "") ?: "" }
                                    .ifBlank { "${plan.title} — ${strings.extra.printCoverSubtitleDefault}" }
                                val stickersCsv = prefsState.shioriStickersCsv
                                    .ifBlank { sharedPrefs.getString("shiori_stickers", web.defaultStickersCsv) ?: "" }

                                val html = ShioriHtmlGenerator.generate(
                                    plan = plan,
                                    timeline = timeline,
                                    checklist = checklist,
                                    members = members,
                                    templateId = prefsState.shioriTemplateId,
                                    customColor = prefsState.shioriThemeColor.ifBlank { "#FFF8E1" },
                                    customTitle = customTitle,
                                    stickersList = stickersCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    sectionOrderList = (sharedPrefs.getString("shiori_section_order", "timeline,checklist,food,wish,onsen,rooms,budget,chat,members") ?: "")
                                        .split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    webServerDataRevision = dataRevision.value,
                                    stickyNotes = stickyNotes,
                                    budget = budget,
                                    foodPlans = foodPlans,
                                    roomAllocations = roomAllocations,
                                    wishPlaces = wishPlaces,
                                    chatMessages = chatMessages,
                                    expenses = expenses,
                                    settlementSummary = settlement,
                                    familyGroupCode = famCode,
                                    allPlans = allPlans,
                                    onsenPlans = onsenPlans,
                                    bathTypes = bathTypes,
                                    prefsState = prefsState,
                                    accounts = accounts,
                                    invites = invites,
                                    stamps = stamps,
                                    photos = photos,
                                    taxiBookings = taxiBookings,
                                    agentMemories = agentMemories,
                                    aiModels = GeminiService.RECOMMENDED_MODELS.map { it.id },
                                    hasGeminiKey = GeminiService.hasValidApiKey(),
                                    canUndoTimeline = hasRealPlan && ShioriSyncBridge.canUndo(travelId),
                                    canRedoTimeline = hasRealPlan && ShioriSyncBridge.canRedo(travelId),
                                    hasRealPlan = hasRealPlan,
                                    lastRevisionClientId = ShioriSyncBridge.lastRevisionClientId.value
                                )
                                val htmlBytes = html.toByteArray(Charsets.UTF_8)
                                writeHttpResponse(
                                    os = os,
                                    statusCode = 200,
                                    contentType = "text/html; charset=utf-8",
                                    body = htmlBytes,
                                    extraHeaders = mapOf("Cache-Control" to "no-store") + arrival
                                )
                                responseSent = true
                            }
                        }.onFailure { err ->
                            if (!responseSent && !client.isClosed) {
                                runCatching {
                                    writeHttpResponse(
                                        os = client.getOutputStream(),
                                        statusCode = 500,
                                        contentType = "application/json; charset=utf-8",
                                        body = """{"ok":false,"error":"Internal server error"}""".toByteArray(Charsets.UTF_8)
                                    )
                                }
                            }
                            com.example.core.foundation.AppDiagnosticsLog.error(
                                com.example.core.foundation.DiagnosticCategory.SYSTEM,
                                "Shiori HTTP handler error: ${err.message}"
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isServiceRunning.value = false
                serverUrl.value = ""
                updateNotification(initWeb.serverErrorTitle, e.message ?: initWeb.serverErrorFallback)
                stopSelf()
            }
        }
    }

    private fun readAsciiLine(bis: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        var readAny = false
        while (out.size() < MAX_HEADER_LINE_BYTES) {
            val b = bis.read()
            if (b == -1) {
                return if (readAny) out.toString(Charsets.ISO_8859_1.name()).trimEnd('\r') else null
            }
            readAny = true
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        return out.toString(Charsets.ISO_8859_1.name())
    }

    private fun readExactBytes(bis: BufferedInputStream, total: Int): ByteArray {
        if (total <= 0) return ByteArray(0)
        val buffer = ByteArray(total)
        var offset = 0
        while (offset < total) {
            val count = bis.read(buffer, offset, total - offset)
            if (count <= 0) break
            offset += count
        }
        return if (offset == total) buffer else buffer.copyOf(offset)
    }

    private fun writeHttpResponse(
        os: OutputStream,
        statusCode: Int,
        contentType: String,
        body: ByteArray,
        isRedirect: Boolean = false,
        redirectLocation: String = "/",
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val statusText = when (statusCode) {
            204 -> "204 No Content"
            303 -> "303 See Other"
            400 -> "400 Bad Request"
            401 -> "401 Unauthorized"
            403 -> "403 Forbidden"
            404 -> "404 Not Found"
            413 -> "413 Payload Too Large"
            500 -> "500 Internal Server Error"
            else -> "200 OK"
        }
        val headers = buildString {
            append("HTTP/1.1 ").append(statusText).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            if (isRedirect) {
                append("Location: ").append(redirectLocation).append("\r\n")
            }
            if (!extraHeaders.containsKey("Cache-Control")) {
                append("Cache-Control: no-store\r\n")
            }
            if (!extraHeaders.containsKey("X-Content-Type-Options")) {
                append("X-Content-Type-Options: nosniff\r\n")
            }
            if (!extraHeaders.containsKey("Referrer-Policy")) {
                append("Referrer-Policy: no-referrer\r\n")
            }
            if (!extraHeaders.containsKey("X-Frame-Options")) {
                append("X-Frame-Options: SAMEORIGIN\r\n")
            }
            extraHeaders.forEach { (k, v) ->
                append(k).append(": ").append(v).append("\r\n")
            }
            append("Content-Length: ").append(body.size).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        os.write(headers.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) {
            os.write(body)
        }
        os.flush()
    }

    private fun stopServer() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
    }

    private fun getLocalIpAddress(): String {
        var bestAddress: String? = null
        var bestScore = Int.MIN_VALUE
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                val isActivePhysical = runCatching {
                    iface.isUp && !iface.isLoopback && !iface.isVirtual
                }.getOrDefault(false)
                if (!isActivePhysical) continue

                val ifName = iface.name.lowercase()
                val ifaceBaseScore = when {
                    ifName.startsWith("wlan") || ifName.startsWith("wifi") || ifName.startsWith("ap") -> 100
                    ifName.startsWith("eth") || ifName.startsWith("en") -> 80
                    ifName.startsWith("rmnet") || ifName.startsWith("ccmni") || ifName.startsWith("pdp") -> 10
                    ifName.startsWith("tun") || ifName.startsWith("ppp") || ifName.startsWith("wg") || ifName.startsWith("dummy") -> 5
                    else -> 50
                }

                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress ?: continue
                        val siteBonus = if (addr.isSiteLocalAddress) 25 else 0
                        val score = ifaceBaseScore + siteBonus
                        if (score > bestScore) {
                            bestScore = score
                            bestAddress = host
                        }
                    }
                }
            }
        }
        return bestAddress ?: "127.0.0.1"
    }

    private fun createNotificationChannel(strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.services.serverChannelName,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = strings.services.serverChannelDesc
                }
                (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        runCatching {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(NOTIFICATION_ID, buildNotification(title, text))
        }
    }
}
