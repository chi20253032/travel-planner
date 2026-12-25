package com.example

import com.example.optimize.OptimizeRecord
import com.example.optimize.OptimizeRules
import com.example.optimize.RestartConditions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOptimizerTest {
    @Test
    fun onlyACompletelyTranslatedAppCountsAsDone() {
        assertTrue(OptimizeRules.isFullyCompiled(" speed\n"))
        listOf("speed-profile", "verify", "quicken", "", "extract").forEach { assertFalse(it, OptimizeRules.isFullyCompiled(it)) }
    }

    @Test
    fun translatesOncePerInstalledBuildAndGivesUpAfterTwoFailures() {
        assertTrue(OptimizeRules.shouldCompile("verify", OptimizeRecord("a")))
        assertFalse(OptimizeRules.shouldCompile("speed", OptimizeRecord("a")))
        val failed = OptimizeRecord("a", attempts = OptimizeRules.MAX_ATTEMPTS)
        assertFalse(OptimizeRules.shouldCompile("verify", failed))
        assertTrue("an app update starts over", OptimizeRules.shouldCompile("verify", failed.forInstall("b")))
    }

    @Test
    fun restartsOnlyAfterSuccessAndNeverTwice() {
        assertTrue(OptimizeRules.shouldRestart("verify", "speed", OptimizeRecord("a")))
        assertFalse(OptimizeRules.shouldRestart("verify", "verify", OptimizeRecord("a")))
        assertFalse(OptimizeRules.shouldRestart("speed", "speed", OptimizeRecord("a")))
        assertFalse(OptimizeRules.shouldRestart("verify", "speed", OptimizeRecord("a", restarted = true)))
        assertEquals(false, OptimizeRecord("a", 2, true).forInstall("b").restarted)
    }

    @Test
    fun neverInterruptsAnything() {
        assertTrue(RestartConditions().mayRestart)
        listOf(
            RestartConditions(typing = true), RestartConditions(somethingOpen = true), RestartConditions(busy = true),
            RestartConditions(unsaved = true), RestartConditions(travelling = true), RestartConditions(serving = true),
            RestartConditions(millisSinceTouch = 500)
        ).forEach { assertFalse(it.toString(), it.mayRestart) }
    }
}
