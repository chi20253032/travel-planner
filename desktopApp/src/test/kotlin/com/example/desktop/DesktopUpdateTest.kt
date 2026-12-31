package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.ReleaseNotes
import com.example.service.GitHubReleaseInfo
import com.example.shared.AppBuildInfo
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class DesktopUpdateTest {
    private fun Path.put(name: String, text: String) = resolve(name).also { Files.createDirectories(it.parent) }.toFile().writeText(text)
    private fun files(dir: Path) = dir.toFile().walk().filter(File::isFile).associate { it.relativeTo(dir.toFile()).invariantSeparatorsPath to it.readText() }

    @Test
    fun aNewVersionTakesThePlaceOfTheOldOne() {
        val old = Files.createTempDirectory("ftp_old")
        val new = Files.createTempDirectory("ftp_new")
        mapOf("FamilyTravelPlanner.exe" to "1", "app/app.jar" to "1", "app/startup.jsa" to "1", "runtime/bin/gone.dll" to "1", "わが家のメモ.txt" to "mine")
            .forEach { (name, text) -> old.put(name, text) }
        val fresh = mapOf("FamilyTravelPlanner.exe" to "2", "FamilyTravelPlannerSetup.exe" to "2", "app/app.jar" to "2", "runtime/bin/java.dll" to "2")
        fresh.forEach { (name, text) -> new.put(name, text) }
        assertTrue(DesktopUpdater.isInstalledIn(old))
        val told = mutableListOf<Int>()
        DesktopInstallerOps.replaceInstalled(new, old, waitMs = 0) { percent, _ -> told += percent }
        assertEquals(fresh + ("わが家のメモ.txt" to "mine"), files(old))
        assertEquals(100, told.last())
        assertEquals(told.sorted(), told)
    }

    @Test
    fun theInstallerIsOnlyStartedWhenItIsTheRightOne() = runBlocking {
        val bytes = ByteArray(700_000) { (it % 251).toByte() }
        val sum = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        fun serve(path: String, body: ByteArray) = server.createContext(path) { it.sendResponseHeaders(200, body.size.toLong()); it.responseBody.use { out -> out.write(body) } }
        serve("/setup.exe", bytes)
        serve("/right", "$sum  FamilyTravelPlanner-Setup.exe".toByteArray())
        serve("/wrong", "${"0".repeat(64)}  FamilyTravelPlanner-Setup.exe".toByteArray())
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            fun release(check: String?) = GitHubReleaseInfo("v99.0.0", "99.0.0", "", "", "", "", "$base/setup.exe", "FamilyTravelPlanner-Setup.exe", bytes.size.toLong(), check?.let { base + it })
            val into = Files.createTempDirectory("ftp_fetch")
            var last = 0L to 0L
            val file = DesktopUpdater.fetchInstaller(release("/right"), into) { done, total -> last = done to total }
            assertTrue(Files.readAllBytes(file).contentEquals(bytes))
            assertEquals(bytes.size.toLong() to bytes.size.toLong(), last)
            for (check in listOf("/wrong", null)) {
                assertTrue(runCatching { DesktopUpdater.fetchInstaller(release(check), into) { _, _ -> } }.isFailure)
                assertFalse("a file nobody vouches for stays", Files.exists(file))
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun theInstallerKnowsWhatItIsAskedFor() {
        val command = DesktopUpdater.installerCommand(Path.of("setup.exe"), Path.of("my trips"))
        // The bootstrapper puts its own folder in front and hands the rest on.
        val asked = parseDesktopLaunchFlags(arrayOf("--source-dir", "/tmp/new") + command.drop(1))
        assertTrue(asked.setupMode)
        assertEquals("my trips", asked.updateDir?.fileName?.toString())
        assertEquals("new", asked.sourceDir?.fileName?.toString())
        assertNull(parseDesktopLaunchFlags(arrayOf("--install-dir", "/x")).updateDir)
    }

    @Test
    fun anUnreadableFileIsKeptWhenTheAppIsInstalledAgain() {
        val dir = Files.createTempDirectory("ftp_again")
        val path = dir.resolve("s.json")
        Files.writeString(path, "{ broken")
        assertNull(DesktopStorage.readExisting(path))
        DesktopStorage.writePreInstallConfig(path, AppLanguage.JA, ExpressiveThemeId.SAKURA_INDIGO, false, false, "", true)
        assertEquals("{ broken", Files.list(dir).use { all -> all.filter { ".broken-" in it.fileName.toString() }.toList() }.single().toFile().readText())
        assertEquals("ja", DesktopStorage.readExisting(path)!!.prefs.appLanguageCode)
    }

    @Test
    fun whatIsNewIsReadFromTheReleasePage() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "RELEASE_NOTES.md").isFile }
        val notes = File(root, "RELEASE_NOTES.md").readText()
        assertTrue("the notes are those of another version", AppBuildInfo.APP_VERSION_NAME in notes.lines().first())
        val ja = ReleaseNotes.changes(notes, AppLanguage.JA)
        val en = ReleaseNotes.changes(notes, AppLanguage.EN)
        assertTrue(ja.isNotEmpty() && ja.size == en.size)
        assertTrue(ja.all { line -> line.any { it in 'ぁ'..'ん' } } && en.none { line -> line.any { it in 'ぁ'..'ん' } })
        val github = "## What's Changed\n* Fix it by @someone in https://github.com/x/y/pull/1\n**Full Changelog**: https://github.com/x/y/compare/a...b"
        assertEquals(emptyList<String>(), ReleaseNotes.changes(github, AppLanguage.EN))
        assertEquals(listOf("Snow and a link"), ReleaseNotes.changes("- **Snow** and a [link](https://e.x)", AppLanguage.EN))
    }
}

class DesktopIconTest {
    @Test
    fun everySizeOfTheIconIsThere() {
        assertEquals(listOf(16, 24, 32, 48, 64, 128, 256), DesktopAppIcon.images.map { it.width })
        // Round corners: nothing in the corner, something in the middle.
        DesktopAppIcon.images.forEach { assertTrue("${it.width}", it.getRGB(0, 0) ushr 24 < 16 && it.getRGB(it.width / 2, it.width / 2) ushr 24 == 255) }
    }
}
