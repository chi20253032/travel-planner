package com.example.desktop

import com.example.service.AiKeyState
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.file.Files

class DesktopAiKeyTest {
    @Test
    fun onlyAKeyThatWorksIsKept() = runBlocking {
        val good = "AIza" + "x".repeat(35)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1beta/models") {
            it.sendResponseHeaders(if (it.requestHeaders.getFirst("x-goog-api-key") == good) 200 else 400, -1)
            it.close()
        }
        server.start()
        val file = Files.createTempDirectory("ftp_key").resolve("in/ai_key")
        val service = "http://127.0.0.1:${server.address.port}"
        try {
            val key = DesktopAiKey(file, service)
            assertEquals(AiKeyState.MISSING, key.state.value)
            assertNotNull(key.keep("short"))
            assertNotNull(key.keep("AIza" + "y".repeat(35)))
            assertFalse(Files.exists(file))
            assertNull(key.keep(" $good\n"))
            assertEquals(good, Files.readString(file))
            // The next start knows it, and no saved trip holds it.
            assertEquals(good to AiKeyState.KEPT, DesktopAiKey(file, service).run { value to state.value })
            key.forget()
            assertEquals("" to AiKeyState.MISSING, key.value to key.state.value)
            assertFalse(Files.exists(file))
        } finally {
            server.stop(0)
        }
        assertNotNull("without a connection nothing is kept", DesktopAiKey(file, service).keep(good))
        assertFalse(Files.exists(file))
    }
}
