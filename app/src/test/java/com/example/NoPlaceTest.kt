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
}
