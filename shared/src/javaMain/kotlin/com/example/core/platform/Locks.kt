package com.example.core.platform

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val NONCE = 12

actual fun platformRandomBytes(count: Int): ByteArray = ByteArray(count).also(SecureRandom()::nextBytes)

actual fun platformLock(plain: ByteArray, key: ByteArray): ByteArray {
    val nonce = platformRandomBytes(NONCE)
    return nonce + Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)) }.doFinal(plain)
}

actual fun platformUnlock(sealed: ByteArray, key: ByteArray): ByteArray? = runCatching {
    Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed.copyOf(NONCE))) }
        .doFinal(sealed, NONCE, sealed.size - NONCE)
}.getOrNull()
