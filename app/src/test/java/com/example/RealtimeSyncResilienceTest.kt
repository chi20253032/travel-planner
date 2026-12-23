package com.example

import com.example.data.sync.isTransientFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealtimeSyncResilienceTest {

    @Test
    fun transientFirestoreErrorsAreRetriedAndPermanentOrCancelErrorsAreNot() {
        val unavailable = FirebaseFirestoreException("offline", FirebaseFirestoreException.Code.UNAVAILABLE)
        val deadline = FirebaseFirestoreException("timeout", FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        val aborted = FirebaseFirestoreException("contention", FirebaseFirestoreException.Code.ABORTED)
        val resourceExhausted = FirebaseFirestoreException("quota", FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)

        assertTrue(isTransientFirestoreError(unavailable))
        assertTrue(isTransientFirestoreError(deadline))
        assertTrue(isTransientFirestoreError(aborted))
        assertTrue(isTransientFirestoreError(resourceExhausted))
        assertTrue(isTransientFirestoreError(IOException("network reset")))
        assertTrue(isTransientFirestoreError(SocketTimeoutException("read timed out")))

        // Wrapped cause should still be classified accurately
        assertTrue(isTransientFirestoreError(RuntimeException("wrapper", unavailable)))

        val denied = FirebaseFirestoreException("denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        val unauth = FirebaseFirestoreException("no auth", FirebaseFirestoreException.Code.UNAUTHENTICATED)
        val invalid = FirebaseFirestoreException("bad arg", FirebaseFirestoreException.Code.INVALID_ARGUMENT)

        assertFalse(isTransientFirestoreError(denied))
        assertFalse(isTransientFirestoreError(unauth))
        assertFalse(isTransientFirestoreError(invalid))
        assertFalse(isTransientFirestoreError(CancellationException("cancelled")))
        assertFalse(isTransientFirestoreError(IllegalStateException("logic error")))
    }
}
