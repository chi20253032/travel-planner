package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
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
        language: AppLanguage,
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

            fun words(text: String) = SaidText.say(text, language)
            val popup = PopupMenu().apply {
                add(MenuItem(words("アプリを開く")).apply {
                    addActionListener { onShowMainWindow() }
                })
                add(MenuItem(words("家族といま合わせる")).apply {
                    addActionListener { onSyncNow() }
                })
                addSeparator()
                add(MenuItem(words("地図を別の窓で開く")).apply {
                    addActionListener { onOpenDetached("map") }
                })
                add(MenuItem(words("しおりを別の窓で開く")).apply {
                    addActionListener { onOpenDetached("shiori") }
                })
                add(MenuItem(words("チャットを別の窓で開く")).apply {
                    addActionListener { onOpenDetached("chat") }
                })
                addSeparator()
                add(MenuItem(words("終わる")).apply {
                    addActionListener { onExit() }
                })
            }

            val icon = TrayIcon(trayImage(tray), appTitle, popup).apply {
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

    private fun trayImage(tray: SystemTray): BufferedImage =
        DesktopAppIcon.images.run { firstOrNull { it.width >= tray.trayIconSize.width } ?: last() }
}
