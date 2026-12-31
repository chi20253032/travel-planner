package com.example

import com.example.service.CurrencyRates
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyRatesTest {
    private val answer = """[{"date":"2026-12-31","base":"JPY","quote":"EUR","rate":0.0057758},{"date":"2026-12-30","base":"JPY","quote":"KRW","rate":8.1956},
        {"date":"2026-12-30","base":"JPY","quote":"TWD","rate":0.20311},{"date":"2026-12-31","base":"JPY","quote":"USD","rate":0.0061468}]"""

    @Test
    fun everyRateIsTheOneOfTheDayAndNoneIsMadeUp() {
        assertEquals(CurrencyRates("JPY", 0.0061468, 0.0057758, 8.1956, 0.20311, "2026-12-30"), CurrencyRates.parse(Json.parseToJsonElement(answer).jsonArray))
        val without = Json.parseToJsonElement(answer.replace("TWD", "THB")).jsonArray
        assertTrue(runCatching { CurrencyRates.parse(without) }.isFailure)
    }
}
