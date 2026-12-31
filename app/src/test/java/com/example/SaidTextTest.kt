package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SaidTextTest {
    private fun en(text: String) = SaidText.say(text, AppLanguage.EN)

    @Test
    fun sentencesWithChangingPartsAreTranslatedToo() {
        assertEquals("Day 2 of the trip", en("2日目の旅行"))
        assertEquals("Next: 14:00 清水寺 (in 1 h 5 min)", en("つぎ　14:00 清水寺（あと1時間5分）"))
        assertEquals("Trip Mode ON — Auto · Outdoors", en("旅行中モード ON — おまかせ・屋外満喫"))
    }

    @Test
    fun whatTheFamilyTypedAndJapaneseStayAsTheyAre() {
        listOf("清水寺で写真", "天守まで40分", "夕日の時間", "家族3人", "帰りの日").forEach { assertEquals(it, en(it)) }
        assertEquals("2日目の旅行", SaidText.say("2日目の旅行", AppLanguage.JA))
    }

    /** Every plain sentence the newer cards write themselves has its translation. */
    @Test
    fun nothingWasForgotten() {
        val root = listOf(File("../shared"), File("shared")).first { it.isDirectory }.resolve("src/commonMain/kotlin/com/example/ui/features")
        val cards = listOf("TripModeControlCenterCard", "UnifiedUpdateCenterCard", "AppUpdateSteps", "AiKeyCard", "TripDayCard", "MealGuardCard", "UiStyleCard", "PlanScriptStudioModal", "QuickDataUpdateUi", "TodayModeModal", "TripRecapModal", "BookingsModal", "EarlierTripModal", "SavedCopiesCard", "DeviceCheckModal")
        val plain = Regex("\"([^\"\\\\$]*[ぁ-んァ-ヶ一-龠][^\"\\\\$]*)\"")
        val samples = setOf("2日目", "出発", "配信", " 未取得", "新幹線")
        val desktop = root.parentFile.parentFile.parentFile.parentFile.parentFile.parentFile.parentFile.parentFile
            .resolve("desktopApp/src/main/kotlin/com/example/desktop")
        val files = cards.map { root.resolve("$it.kt") } + listOf("DesktopSignInDialog", "SignInProblem", "DesktopAiKey").map { desktop.resolve("$it.kt") }
        val missing = files.flatMap { file ->
            val source = file.readLines().filterNot { it.trim().startsWith("//") }.joinToString("\n")
            // The pieces of longer sentences are put together before they are shown.
            source.split("\n").filter { "\${" !in it && "append(" !in it && " + " !in it }.flatMap { l -> plain.findAll(l).map { it.groupValues[1] } }
        }.filter { it !in samples && en(it) == it }
        assertTrue("no English for $missing", missing.isEmpty())
        assertFalse(cards.isEmpty())
    }
}
