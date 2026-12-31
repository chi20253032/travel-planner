package com.example.core.platform

expect fun platformRandomBytes(count: Int): ByteArray

/** Locks [plain] with a [key] of 16 or 32 bytes (AES-GCM), so that nobody without the key can read or change it. */
expect fun platformLock(plain: ByteArray, key: ByteArray): ByteArray

/** Null when it was locked with another key or has been changed. */
expect fun platformUnlock(sealed: ByteArray, key: ByteArray): ByteArray?
