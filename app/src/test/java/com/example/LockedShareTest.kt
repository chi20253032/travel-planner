package com.example

import com.example.service.CloudShareCodeManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockedShareTest {
    @Test
    fun onlyTheLinkOpensATripThatWasSent() {
        val trip = CloudShareCodeManager.MULTI_PREFIX + "熱海 2泊3日 ホテル海"
        val (left, key) = CloudShareCodeManager.locked(trip)
        assertFalse("熱海" in left || key in left)
        assertEquals(trip, CloudShareCodeManager.unlocked(left, key))
        assertNull(CloudShareCodeManager.unlocked(left, ""))
        assertNull(CloudShareCodeManager.unlocked(left, key.reversed()))
        assertNull(CloudShareCodeManager.unlocked(left.dropLast(6) + "AAAA==", key))
        assertNotEquals("every trip has a key of its own", key, CloudShareCodeManager.locked(trip).second)
        assertEquals("links of earlier versions still open", trip, CloudShareCodeManager.unlocked(trip, ""))
    }
}
