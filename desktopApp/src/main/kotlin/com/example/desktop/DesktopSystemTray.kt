package com.example.desktop

import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicReference

/**
 * Headless-safe AWT SystemTray integration for Family Travel Planner Desktop.
 * Provides quick tray controls (Open Window, Sync Now, Open Map/Shiori/Chat, Exit)
 * and native balloon toast notifications for family check-ins and urgent alerts.
 */
object DesktopSystemTray {

    private val trayIconRef = AtomicReference<TrayIcon?>(null)

    fun isSupportedSafe(): Boolean = runCatching {
        !GraphicsEnvironment.isHeadless() && SystemTray.isSupported()
    }.getOrDefault(false)

    fun install(
        appTitle: String,
        onShowMainWindow: () -> Unit,
        onSyncNow: () -> Unit,
        onOpenDetached: (String) -> Unit,
        onExit: () -> Unit
    ): Boolean {
        if (!isSupportedSafe()) return false
        return runCatching {
            val tray = SystemTray.getSystemTray()
            trayIconRef.getAndSet(null)?.let { old ->
                runCatching { tray.remove(old) }
            }

            val popup = PopupMenu().apply {
                add(MenuItem("Open $appTitle").apply {
                    addActionListener { onShowMainWindow() }
                })
                add(MenuItem("Sync Family Now").apply {
                    addActionListener { onSyncNow() }
                })
                addSeparator()
                add(MenuItem("Pop-Out Route Map").apply {
                    addActionListener { onOpenDetached("map") }
                })
                add(MenuItem("Pop-Out Shiori Preview").apply {
                    addActionListener { onOpenDetached("shiori") }
                })
                add(MenuItem("Pop-Out Family Chat").apply {
                    addActionListener { onOpenDetached("chat") }
                })
                addSeparator()
                add(MenuItem("Exit").apply {
                    addActionListener { onExit() }
                })
            }

            val icon = TrayIcon(renderTrayGlyphImage(), appTitle, popup).apply {
                isImageAutoSize = true
                addActionListener { onShowMainWindow() }
            }
            tray.add(icon)
            trayIconRef.set(icon)
            true
        }.getOrDefault(false)
    }

    fun notify(title: String, body: String, urgent: Boolean = false) {
        val icon = trayIconRef.get() ?: return
        runCatching {
            val type = if (urgent) TrayIcon.MessageType.WARNING else TrayIcon.MessageType.INFO
            icon.displayMessage(title, body, type)
        }
    }

    fun dispose() {
        val icon = trayIconRef.getAndSet(null) ?: return
        if (!isSupportedSafe()) return
        runCatching {
            SystemTray.getSystemTray().remove(icon)
        }
    }

    private fun renderTrayGlyphImage(): BufferedImage {
        val size = 32
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.color = Color(0x4F, 0x46, 0xE5)
            g.fillRoundRect(2, 2, size - 4, size - 4, 10, 10)
            g.color = Color(0xFF, 0xFF, 0xFF)
            g.fillOval(9, 8, 14, 14)
            g.color = Color(0xEA, 0x58, 0x0C)
            g.fillOval(13, 12, 6, 6)
        } finally {
            g.dispose()
        }
        return img
    }
}
