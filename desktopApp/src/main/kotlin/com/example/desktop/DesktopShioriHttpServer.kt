package com.example.desktop

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.data.models.SettlementSummary
import com.example.service.AiPresetsCatalog
import com.example.service.ShioriHtmlGenerator
import com.example.service.ShioriPortableBundle
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.encodeToString
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class DesktopShioriHttpServer(
    private val stateProvider: () -> DesktopPlannerState
) {
    private var server: HttpServer? = null
    private var boundPort: Int = 18080

    val isRunning: Boolean
        get() = server != null

    fun currentUrl(): String = "http://${resolveLocalIpv4()}:$boundPort"

    fun start(): String {
        if (server != null) return currentUrl()
        var lastErr: Throwable? = null
        for (port in 18080..18090) {
            val created = runCatching {
                HttpServer.create(InetSocketAddress("0.0.0.0", port), 8).apply {
                    createContext("/") { exchange -> handleRoot(exchange) }
                    createContext("/api/desktop-snapshot") { exchange -> handleSnapshot(exchange) }
                    createContext("/api/health") { exchange -> sendText(exchange, 200, "application/json", "{\"ok\":true}") }
                    executor = Executors.newCachedThreadPool()
                    start()
                }
            }.onFailure { lastErr = it }.getOrNull()
            if (created != null) {
                server = created
                boundPort = port
                AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Desktop Web Shiori server started on ${currentUrl()}")
                return currentUrl()
            }
        }
        throw IllegalStateException("Could not bind local Web Shiori server port (18080..18090)", lastErr)
    }

    fun stop() {
        runCatching { server?.stop(0) }
        server = null
        AppDiagnosticsLog.info(DiagnosticCategory.SYSTEM, "Desktop Web Shiori server stopped")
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
                webServerDataRevision = 1,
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
                hasGeminiKey = !System.getenv("GEMINI_API_KEY").isNullOrBlank(),
                hasRealPlan = true,
                languageOverride = lang
            )
        } else {
            "<!doctype html><html><body><h2>Family Travel Planner Web Shiori</h2><p>No active plan yet.</p></body></html>"
        }
        sendText(exchange, 200, "text/html; charset=utf-8", html)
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
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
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
