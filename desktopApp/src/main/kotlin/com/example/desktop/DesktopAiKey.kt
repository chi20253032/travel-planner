package com.example.desktop

import com.example.service.AiKeyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path

/**
 * The key the family uses the AI with. It lies in a file of its own beside the trips, so that no backup, no shared
 * trip and no exported file ever holds it. A key in the environment, as developers set it, comes first.
 */
class DesktopAiKey(
    private val file: Path = DesktopStorage.defaultStoragePath().resolveSibling("ai_key"),
    private val service: String = "https://generativelanguage.googleapis.com"
) {
    private val fromSystem = (System.getenv("GEMINI_API_KEY") ?: System.getProperty("GEMINI_API_KEY")).orEmpty().trim()

    @Volatile
    var value: String = fromSystem.ifBlank { runCatching { Files.readString(file).trim() }.getOrDefault("") }
        private set

    private val _state = MutableStateFlow(if (value.isBlank()) AiKeyState.MISSING else AiKeyState.KEPT)
    val state: StateFlow<AiKeyState> = _state.asStateFlow()

    /** Keeps [raw] when Google knows it; otherwise what is wrong, in words for the family. */
    suspend fun keep(raw: String): String? = withContext(Dispatchers.IO) {
        val key = raw.filterNot(Char::isWhitespace)
        if (key.length !in 20..200 || key.any { it.code !in 33..126 }) return@withContext "鍵の形がちがいます。Googleのページで、もう一度コピーしてください"
        try {
            val conn = URI("$service/v1beta/models?pageSize=1").toURL().openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("x-goog-api-key", key)
            val code = try { conn.responseCode } finally { conn.disconnect() }
            when (code) {
                in 200..299 -> Unit
                400, 401, 403 -> return@withContext "この鍵は使えませんでした。Googleのページで、もう一度コピーしてください"
                else -> return@withContext "Googleから返事がありません（$code）。少し待ってからもう一度試してください"
            }
            file.parent?.let(Files::createDirectories)
            Files.writeString(file, key)
            // On Windows the folder belongs to the user alone already.
            file.toFile().run { setReadable(false, false); setReadable(true, true); setWritable(false, false); setWritable(true, true) }
        } catch (e: IOException) {
            return@withContext e.message ?: e.javaClass.simpleName
        }
        value = key
        _state.value = AiKeyState.KEPT
        null
    }

    fun forget() {
        runCatching { Files.deleteIfExists(file) }
        value = fromSystem
        _state.value = if (value.isBlank()) AiKeyState.MISSING else AiKeyState.KEPT
    }
}
