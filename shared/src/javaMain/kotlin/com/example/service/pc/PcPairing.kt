package com.example.service.pc

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The phone signs the computer in. The computer shows a code with its place in the Wi-Fi and a key that exists only
 * while the code is on its screen; the phone reads it, asks Google for a proof of who holds it, and hands that proof
 * over, locked with the key. Whoever listens in the same Wi-Fi sees noise, and nothing goes to any other network.
 */
class PcInvitation(val places: List<String>, val port: Int, val key: ByteArray, val name: String) {

    fun code(): String = listOf(MARK, places.joinToString(","), port, Base64.getUrlEncoder().withoutPadding().encodeToString(key), name).joinToString("|")

    /** Hands [proof] to the computer. Returns what the computer could not do, or null when it is signed in. */
    fun hand(proof: String): String? {
        var last: IOException? = null
        for (place in places) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(InetAddress.getByAddress(bytesOf(place)), port), REACH_MS)
                    socket.soTimeout = ANSWER_MS
                    DataOutputStream(socket.getOutputStream()).put(lock(proof, key, TO_PC))
                    val answer = open(DataInputStream(socket.getInputStream()).take(), key, TO_PHONE) ?: throw IOException("connection closed")
                    return answer.removePrefix("+").ifEmpty { null }
                }
            } catch (e: IOException) {
                last = e
            }
        }
        throw last ?: IOException("no place to reach")
    }

    companion object {
        private const val MARK = "TABI-PC1"
        private const val REACH_MS = 2_500
        private const val ANSWER_MS = 60_000

        /** Null for every other code, and for one that leads out of the home network. */
        fun read(text: String): PcInvitation? = runCatching {
            val parts = text.split("|", limit = 5)
            if (parts.size != 5 || parts[0] != MARK) return null
            val places = parts[1].split(",").filter { isAtHome(it) }.take(MOST_PLACES)
            val port = parts[2].toInt()
            val key = Base64.getUrlDecoder().decode(parts[3])
            if (places.isEmpty() || port !in 1024..65535 || key.size != KEY_BYTES) return null
            PcInvitation(places, port, key, parts[4].filterNot(Char::isISOControl).take(40))
        }.getOrNull()

        private fun bytesOf(place: String): ByteArray = place.split(".").map { it.toInt().toByte() }.toByteArray()

        private fun isAtHome(place: String): Boolean {
            val n = place.split(".").map { it.toIntOrNull()?.takeIf { part -> part in 0..255 } ?: return false }
            return n.size == 4 && (n[0] == 10 || n[0] == 192 && n[1] == 168 || n[0] == 172 && n[1] in 16..31 || n[0] == 127)
        }
    }
}

/** The computer's side: waits for one phone that has read the code. [signIn] returns what went wrong, or null. */
class PcHost(name: String, places: List<String> = homePlaces(), private val signIn: (String) -> String?) : AutoCloseable {
    private val door = ServerSocket(0, 4)
    val invitation = PcInvitation(places, door.localPort, ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes), name.replace('|', ' ').take(40))

    init {
        Thread({
            while (!door.isClosed) {
                val phone = try { door.accept() } catch (_: IOException) { break }
                // A stranger without the key gets no answer at all.
                runCatching { phone.use(::serve) }
            }
        }, "pc-sign-in").apply { isDaemon = true }.start()
    }

    private fun serve(phone: Socket) {
        phone.soTimeout = 10_000
        val proof = open(DataInputStream(phone.getInputStream()).take(), invitation.key, TO_PC) ?: return
        val problem = signIn(proof)
        DataOutputStream(phone.getOutputStream()).put(lock("+" + problem.orEmpty(), invitation.key, TO_PHONE))
        if (problem == null) close()
    }

    override fun close() { runCatching { door.close() } }
}

/** The addresses of this device in its own network, the one that leads to the internet first. */
fun homePlaces(): List<String> {
    // Nothing is sent: the system only says which of its ways it would take.
    val main = runCatching { DatagramSocket().use { it.connect(InetSocketAddress(InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8)), 53)); it.localAddress } }.getOrNull()
    val all = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence().filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.asSequence() }.toList()
    }.getOrDefault(emptyList())
    return (listOfNotNull(main) + all).filter { it is Inet4Address && it.isSiteLocalAddress }.mapNotNull { it.hostAddress }.distinct().take(MOST_PLACES)
}

private const val MOST_PLACES = 4
private const val KEY_BYTES = 32
private const val NONCE_BYTES = 12
private const val MOST_BYTES = 16 * 1024
private const val TO_PC = "to pc"
private const val TO_PHONE = "to phone"

private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray, way: String): Cipher =
    Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        updateAAD(way.toByteArray())
    }

private fun lock(text: String, key: ByteArray, way: String): ByteArray {
    val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
    return nonce + cipher(Cipher.ENCRYPT_MODE, key, nonce, way).doFinal(text.toByteArray())
}

/** Null when it was not locked with this key, or meant for the other side. */
private fun open(sealed: ByteArray, key: ByteArray, way: String): String? = runCatching {
    cipher(Cipher.DECRYPT_MODE, key, sealed.copyOf(NONCE_BYTES), way).doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES).decodeToString()
}.getOrNull()

private fun DataOutputStream.put(bytes: ByteArray) {
    writeInt(bytes.size)
    write(bytes)
    flush()
}

private fun DataInputStream.take(): ByteArray {
    val size = readInt()
    if (size !in NONCE_BYTES + 16..MOST_BYTES) throw IOException("unexpected size")
    return ByteArray(size).also(::readFully)
}
