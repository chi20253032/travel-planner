package com.example.desktop

import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.service.AiPresetsCatalog
import com.example.service.ShioriHtmlGenerator
import com.example.service.ShioriPortableBundle
import com.example.service.web.WebDoor
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.encodeToString
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

internal class DesktopShioriHttpServer(
    private val door: WebDoor = WebDoor(WebDoor.newKey()),
    private val actions: () -> DesktopWebActions? = { null },
    private val stateProvider: () -> DesktopPlannerState
) {
    private var server: HttpServer? = null
    private var executorService: ExecutorService? = null
    private var boundPort: Int = 18080

    val isRunning: Boolean
        get() = server != null

    fun currentUrl(): String = door.address("http://${resolveLocalIpv4()}:$boundPort")

    fun start(): String {
        if (server != null) return currentUrl()
        var lastErr: Throwable? = null
        for (port in 18080..18090) {
            var candidatePool: ExecutorService? = null
            val created = runCatching {
                candidatePool = Executors.newCachedThreadPool { r ->
                    Thread(r, "DesktopShioriHttp").apply { isDaemon = true }
                }
                HttpServer.create(InetSocketAddress("0.0.0.0", port), 8).apply {
                    createContext("/") { exchange ->
                        runCatching { if (letIn(exchange)) handleRoot(exchange) }.onFailure { err ->
                            runCatching { sendText(exchange, 500, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Internal server error\"}") }
                            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Desktop HTTP / error: ${err.message}")
                        }
                    }
                    createContext("/api/") { exchange ->
                        runCatching { if (letIn(exchange)) handleAction(exchange) }.onFailure { err ->
                            runCatching { sendText(exchange, 500, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Internal server error\"}") }
                            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Desktop HTTP action error: ${err.message}")
                        }
                    }
                    createContext("/api/desktop-snapshot") { exchange ->
                        runCatching { if (letIn(exchange)) handleSnapshot(exchange) }.onFailure { err ->
                            runCatching { sendText(exchange, 500, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Snapshot error\"}") }
                            AppDiagnosticsLog.error(DiagnosticCategory.SYSTEM, "Desktop HTTP snapshot error: ${err.message}")
                        }
                    }
                    createContext("/api/health") { exchange ->
                        runCatching { sendText(exchange, 200, "application/json; charset=utf-8", "{\"ok\":true}") }
                            .onFailure { exchange.close() }
                    }
                    executor = candidatePool
                    start()
                }
            }.onFailure {
                lastErr = it
                runCatching { candidatePool?.shutdownNow() }
            }.getOrNull()
            if (created != null) {
                server = created
                executorService = candidatePool
                boundPort = port
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Desktop Web Shiori server started on port $port")
                return currentUrl()
            }
        }
        throw IllegalStateException("Could not bind local Web Shiori server port (18080..18090)", lastErr)
    }

    fun stop() {
        runCatching { server?.stop(0) }
        runCatching { executorService?.shutdownNow() }
        server = null
        executorService = null
        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Desktop Web Shiori server stopped")
    }

    private fun letIn(exchange: HttpExchange): Boolean {
        val answer = door.answer(exchange.requestURI.toString(), exchange.requestHeaders.getFirst("Cookie"))
        if (answer == WebDoor.Answer.SHUT) {
            val language = AppLanguage.fromCode(stateProvider().prefs.appLanguageCode)
            sendText(exchange, 403, "text/html; charset=utf-8", WebDoor.shutPage(AppLanguage.resolveEffective(language) == AppLanguage.JA))
            return false
        }
        if (answer == WebDoor.Answer.WELCOME) exchange.responseHeaders.set("Set-Cookie", door.cookie())
        return true
    }

    private fun handleRoot(exchange: HttpExchange) {
        val state = stateProvider()
        val activePlan = state.plans.find { it.id == state.prefs.activeTravelId } ?: state.plans.firstOrNull()
        val lang = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val html = if (activePlan != null) {
            val tl = state.timeline.filter { it.travelId == activePlan.id }
            val cl = state.checklist.filter { it.travelId == activePlan.id }
            val food = state.foodPlans.filter { it.travelId == activePlan.id }
            val wish = state.wishPlaces.filter { it.travelId == activePlan.id }
            val exp = state.expenses.filter { it.travelId == activePlan.id }
            val budget = state.budgets.find { it.travelId == activePlan.id }
            val stickers = state.prefs.shioriStickersCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            ShioriHtmlGenerator.generate(
                plan = activePlan,
                timeline = tl,
                checklist = cl,
                members = state.members,
                templateId = state.prefs.shioriTemplateId,
                customColor = state.prefs.shioriThemeColor,
                customTitle = state.prefs.shioriCustomTitle,
                stickersList = stickers,
                sectionOrderList = listOf("timeline", "food", "packing", "budget", "notes"),
                webServerDataRevision = actions()?.revision() ?: 1,
                stickyNotes = state.stickyNotes.filter { it.travelId == activePlan.id },
                budget = budget,
                foodPlans = food,
                roomAllocations = state.roomAllocations.filter { it.travelId == activePlan.id },
                wishPlaces = wish,
                chatMessages = state.chatMessages.filter { it.travelId == activePlan.id },
                expenses = exp,
                settlementSummary = SettlementCalculator.compute(exp, state.members),
                familyGroupCode = state.prefs.activeFamilyGroupCode,
                allPlans = state.plans,
                onsenPlans = state.onsenPlans.filter { it.travelId == activePlan.id },
                bathTypes = state.prefs.customBathTypes,
                prefsState = state.prefs,
                accounts = state.accounts,
                invites = state.invites,
                stamps = state.stamps.filter { it.travelId == activePlan.id },
                photos = state.photos.filter { it.travelId == activePlan.id },
                taxiBookings = state.taxiBookings.filter { it.travelId == activePlan.id },
                agentMemories = state.agentMemories,
                aiModels = AiPresetsCatalog.RECOMMENDED_MODELS.map { it.id },
                hasGeminiKey = DesktopAiAndUpdateService.hasConfiguredGeminiKey(),
                hasRealPlan = true,
                languageOverride = lang
            )
        } else {
            val text = if (AppLanguage.resolveEffective(lang) == AppLanguage.JA) "まだ旅行がありません。アプリで旅行を作ると、ここに出ます。" else "There is no trip yet. Once one is made in the app, it shows here."
            "<!doctype html><html><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><body style=\"font-family:sans-serif;max-width:28em;margin:18vh auto;padding:0 1.5em\"><p>$text</p></body></html>"
        }
        sendText(exchange, 200, "text/html; charset=utf-8", html)
    }

    private fun handleAction(exchange: HttpExchange) {
        val web = actions() ?: return sendText(exchange, 404, "application/json; charset=utf-8", "{\"ok\":false}")
        val body = exchange.requestBody.readNBytes(MAX_BODY + 1)
        if (body.size > MAX_BODY) return sendText(exchange, 413, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"Too large\"}")
        val text = body.toString(StandardCharsets.UTF_8).trim()
        val json = if (text.startsWith("{")) DesktopStorage.json.parseToJsonElement(text) as? JsonObject else null
        val params = HashMap<String, String>()
        fun take(query: String?) = query.orEmpty().split('&').filter { it.isNotEmpty() }.forEach { pair ->
            fun plain(part: String) = URLDecoder.decode(part, StandardCharsets.UTF_8)
            params[plain(pair.substringBefore('='))] = plain(pair.substringAfter('=', ""))
        }
        take(exchange.requestURI.rawQuery)
        json?.forEach { (name, value) -> (value as? JsonPrimitive)?.contentOrNull?.let { params[name] = it } } ?: take(text)
        val reply = runBlocking { web.answer(exchange.requestURI.path, params, json) }
        reply.fileName?.let { exchange.responseHeaders.set("Content-Disposition", "attachment; filename=\"$it\"") }
        // A form sent without the script of the page: back to the page, as a link would.
        if (exchange.requestMethod == "POST" && json == null && params["ajax"] != "1" && reply.status == 200) {
            exchange.responseHeaders.set("Location", "/")
            exchange.sendResponseHeaders(303, -1L)
            return exchange.close()
        }
        sendText(exchange, reply.status, reply.type, reply.body)
    }

    private fun handleSnapshot(exchange: HttpExchange) {
        val state = stateProvider()
        val bundles = state.plans.map { plan ->
            ShioriPortableBundle(
                plan = plan,
                timeline = state.timeline.filter { it.travelId == plan.id },
                checklist = state.checklist.filter { it.travelId == plan.id },
                foodPlans = state.foodPlans.filter { it.travelId == plan.id },
                wishPlaces = state.wishPlaces.filter { it.travelId == plan.id },
                budget = state.budgets.find { it.travelId == plan.id }
            )
        }
        val payload = DesktopStorage.json.encodeToString(bundles)
        sendText(exchange, 200, "application/json; charset=utf-8", payload)
    }

    private fun sendText(exchange: HttpExchange, status: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", contentType)
        exchange.responseHeaders.set("Cache-Control", "no-store")
        exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1L else bytes.size.toLong())
        if (bytes.isNotEmpty()) {
            exchange.responseBody.use { it.write(bytes) }
        } else {
            exchange.close()
        }
    }

    private companion object {
        const val MAX_BODY = 8 * 1024 * 1024
    }

    private fun resolveLocalIpv4(): String {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && addr.isSiteLocalAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        }
        return "127.0.0.1"
    }
}
