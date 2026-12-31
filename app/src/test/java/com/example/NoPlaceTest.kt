package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.domain.asPlace
import org.junit.Assert.assertEquals
import org.junit.Test

class NoPlaceTest {
    @Test
    fun whatTheAppWritesForNoPlaceIsNoPlaceInAnyLanguage() {
        AppLanguage.entries.forEach { language ->
            val words = AppLocalization.stringsFor(language).services
            listOf(words.defaultPlanDest, words.defaultPlanUnset, " ", null).forEach { assertEquals("$language $it", "", it.asPlace()) }
        }
        assertEquals("熱海", " 熱海 ".asPlace())
    }

    @Test
    fun theFamilySetsOutFromWhereItDidBefore() {
        fun trip(id: Int, home: String) = com.example.data.models.TravelPlan(
            id = id, title = "", destinations = "", year = "", days = "", transport = "", accommodation = "", reservationStatus = "", memo = "", homeLocation = home
        )
        assertEquals("nobody is taken to live in Tokyo", "", com.example.domain.homeOf(emptyList()))
        assertEquals("", com.example.domain.homeOf(listOf(trip(1, "未定"), trip(2, ""))))
        assertEquals("大阪", com.example.domain.homeOf(listOf(trip(1, "京都"), trip(2, "大阪"), trip(3, ""))))
        assertEquals("京都", com.example.domain.homeOf(listOf(trip(1, "京都"), trip(2, "大阪")), openTrip = 1))
    }
}
