package com.example.desktop

import com.example.core.platform.platformTicketDots
import com.example.domain.TicketCode
import com.example.service.pc.PcHost
import com.example.service.pc.PcInvitation
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.Socket

class PcPairingTest {
    private val here = listOf("127.0.0.1")
    private fun seen(host: PcHost) = PcInvitation.read(host.invitation.code())!!

    @Test
    fun theProofReachesTheComputerOnceAndOnlyWithTheKey() {
        val proof = "eyJ" + "a.b-c_".repeat(300)
        val got = mutableListOf<String>()
        PcHost("居間|のPC", here) { got += it; if (got.size == 1) "まだ" else null }.use { host ->
            assertNotNull("it fits into a code", platformTicketDots(TicketCode("QR_CODE", host.invitation.code())))
            val phone = seen(host)
            assertEquals("居間 のPC", phone.name)
            // Noise from a stranger in the same Wi-Fi, and the right door with a wrong key.
            Socket(InetAddress.getLoopbackAddress(), phone.port).use { it.getOutputStream().write(ByteArray(64) { 1 }) }
            val stranger = PcInvitation(here, phone.port, ByteArray(32), "x")
            assertTrue(runCatching { stranger.hand(proof) }.exceptionOrNull() is IOException)
            assertTrue(got.isEmpty())
            assertEquals("まだ", phone.hand(proof))
            assertNull(phone.hand(proof))
            assertEquals(listOf(proof, proof), got)
            // Signed in: the code on the screen is worth nothing any more.
            assertTrue(runCatching { phone.hand(proof) }.exceptionOrNull() is IOException)
        }
    }

    @Test
    fun aCodeNeverLeadsOutOfTheHomeNetwork() {
        val key = ByteArray(32) { it.toByte() }
        fun read(vararg places: String) = PcInvitation.read(PcInvitation(places.toList(), 40000, key, "PC").code())
        assertNull(read("8.8.8.8"))
        assertNull(read("evil.example"))
        assertNull(read("192.168.1.300"))
        assertEquals(listOf("192.168.1.20", "172.20.0.5"), read("8.8.8.8", "192.168.1.20", "172.20.0.5")!!.places)
        assertArrayEquals(key, read("10.0.0.2")!!.key)
        listOf("", "https://example.com", "TABI-PC1|10.0.0.2|80|AAAA|PC").forEach { assertNull(PcInvitation.read(it)) }
    }

    @Test
    fun whatGoogleAnswersIsSaidPlainly() {
        assertEquals("メールアドレスかパスワードがちがいます", signInProblem("INVALID_LOGIN_CREDENTIALS"))
        assertEquals("something new", signInProblem("something new"))
    }
}
