package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.platform.platformSha256Hex
import com.example.service.DataUpdateCodec
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.RemotePackIds
import com.example.service.UpdateProgressStyle
import com.example.service.UpdateScreenLayout
import com.example.service.UpdateScreenMotif
import com.example.service.UpdateScreenThemeConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QuickDataUpdateSduiTest {

    private fun resolveDataPatchDir(): File {
        val candidates = listOf(File("data-patch"), File("../data-patch"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate data-patch directory from ${File(".").absolutePath}")
    }

    @Test
    fun repositoryManifestAndAllFourPacksHaveMatchingSha256AndSizes() = runBlocking {
        val root = resolveDataPatchDir()
        val manifestText = File(root, "manifest.json").readText(Charsets.UTF_8)
        val manifest = QuickDataUpdateService.parseManifest(manifestText)
        assertNotNull("manifest.json must parse", manifest)
        manifest!!
        assertEquals(2, manifest.schemaVersion)
        assertEquals(4, manifest.packs.size)
        assertNotNull(manifest.updateScreen)
        assertEquals(UpdateScreenLayout.SEASONAL_HERO, manifest.updateScreen!!.resolveLayout())
        assertEquals(UpdateScreenMotif.AURORA, manifest.updateScreen!!.resolveMotif())
        assertEquals(UpdateProgressStyle.SEGMENTED, manifest.updateScreen!!.resolveProgressStyle())

        manifest.packs.forEach { descriptor ->
            val file = File(root, descriptor.path)
            assertTrue("Pack file must exist: ${file.path}", file.isFile)
            val content = file.readText(Charsets.UTF_8)
            val actualSize = content.encodeToByteArray().size.toLong()
            val actualHash = platformSha256Hex(content)
            assertEquals("Size mismatch for ${descriptor.id}", descriptor.sizeBytes, actualSize)
            assertEquals("SHA-256 mismatch for ${descriptor.id}", descriptor.sha256.lowercase(), actualHash.lowercase())
        }

        val fetchedUrls = mutableListOf<String>()
        val outcome = QuickDataUpdateService.checkAndApply(
            currentRevision = "bundled",
            language = AppLanguage.JA,
            httpFetcher = { url ->
                fetchedUrls += url
                val rel = url.removePrefix(QuickDataUpdateService.BASE_URL)
                Result.success(200 to File(root, rel).readText(Charsets.UTF_8))
            }
        )

        assertTrue(outcome.shouldPersist)
        assertTrue(outcome.rejectedPackIds.isEmpty())
        assertEquals(RemotePackIds.ALL.toSet(), outcome.updatedPackIds.toSet())
        assertEquals(2, outcome.appliedContentBundle.templates.blueprints.size)
        assertEquals(2, outcome.appliedContentBundle.templates.packingPresets.size)
        assertEquals(4, outcome.appliedContentBundle.seasonalSpots.spots.size)
        assertEquals(2, outcome.appliedContentBundle.shioriAiPrompts.planScripts.size)
        assertEquals(2, outcome.appliedContentBundle.notices.notices.size)
        assertEquals(5, fetchedUrls.size) // manifest + 4 packs

        // Second sync with same revisions skips all 4 pack downloads (differential!)
        fetchedUrls.clear()
        val secondOutcome = QuickDataUpdateService.checkAndApply(
            currentRevision = outcome.appliedRevision,
            language = AppLanguage.JA,
            existingThemeJson = outcome.appliedSduiThemeJson,
            existingBundle = outcome.appliedContentBundle,
            httpFetcher = { url ->
                fetchedUrls += url
                val rel = url.removePrefix(QuickDataUpdateService.BASE_URL)
                Result.success(200 to File(root, rel).readText(Charsets.UTF_8))
            }
        )
        assertEquals(listOf(QuickDataUpdateService.MANIFEST_URL), fetchedUrls)
        assertTrue(secondOutcome.updatedPackIds.isEmpty())
        assertTrue(secondOutcome.rejectedPackIds.isEmpty())
    }

    @Test
    fun corruptedPackFailsSha256AndPreservesPreviousCache() = runBlocking {
        val root = resolveDataPatchDir()
        val manifestText = File(root, "manifest.json").readText(Charsets.UTF_8)
        val initial = QuickDataUpdateService.checkAndApply(
            currentRevision = "bundled",
            language = AppLanguage.JA,
            httpFetcher = { url ->
                val rel = url.removePrefix(QuickDataUpdateService.BASE_URL)
                Result.success(200 to File(root, rel).readText(Charsets.UTF_8))
            }
        )
        assertEquals(4, initial.appliedContentBundle.seasonalSpots.spots.size)

        val bumpedManifest = manifestText.replace(
            "\"revision\": \"2026.12.22.1\"",
            "\"revision\": \"2026.12.23.1\""
        )
        val outcome = QuickDataUpdateService.checkAndApply(
            currentRevision = initial.appliedRevision,
            language = AppLanguage.JA,
            existingThemeJson = initial.appliedSduiThemeJson,
            existingBundle = initial.appliedContentBundle,
            httpFetcher = { url ->
                if (url.endsWith("manifest.json")) {
                    Result.success(200 to bumpedManifest)
                } else {
                    Result.success(200 to """{"revision":"2026.12.23.1","spots":[]}""")
                }
            }
        )
        assertEquals(RemotePackIds.ALL.toSet(), outcome.rejectedPackIds.toSet())
        // Previous cached data stays untouched
        assertEquals(4, outcome.appliedContentBundle.seasonalSpots.spots.size)
        assertEquals("2026.12.22.1", outcome.appliedContentBundle.packRevisions[RemotePackIds.SEASONAL_SPOTS])
    }

    @Test
    fun sduiValidationRejectsBadColorsAndUnknownEnumsSafely() {
        assertNull(UpdateScreenThemeConfig.validateHexColorOrNull("javascript:alert(1)"))
        assertNull(UpdateScreenThemeConfig.validateHexColorOrNull("#12345"))
        assertEquals("#38BDF8", UpdateScreenThemeConfig.validateHexColorOrNull(" #38bdf8 "))

        val dirty = UpdateScreenThemeConfig(
            layout = "UNKNOWN_LAYOUT",
            motif = "NOT_A_MOTIF",
            progressStyle = "CUSTOM_JS",
            accentHex = "red",
            gradientStartHex = "#0F172A",
            gradientEndHex = "invalid"
        ).sanitized()
        assertEquals(UpdateScreenLayout.GLASS_CARD.name, dirty.layout)
        assertEquals(UpdateScreenMotif.WAVE.name, dirty.motif)
        assertEquals(UpdateProgressStyle.WAVE.name, dirty.progressStyle)
        assertEquals("", dirty.accentHex)
        assertEquals("#0F172A", dirty.gradientStartHex)
        assertEquals("", dirty.gradientEndHex)

        // Broken JSON safely falls back to DEFAULT without throwing
        assertEquals(UpdateScreenThemeConfig.DEFAULT, DataUpdateCodec.decodeTheme("{broken json"))
    }

    @Test
    fun offlineFallbackLeavesStateIntact() = runBlocking {
        val outcome = QuickDataUpdateService.checkAndApply(
            currentRevision = "2026.12.22.1",
            language = AppLanguage.JA,
            httpFetcher = { Result.failure(RuntimeException("offline")) }
        )
        assertTrue(outcome.phase is QuickDataUpdatePhase.OfflineFallback)
        assertEquals(false, outcome.shouldPersist)
        assertEquals("2026.12.22.1", outcome.appliedRevision)
    }
}
