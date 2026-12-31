package com.example

import com.example.data.models.TimelineItem
import com.example.domain.StopPlaces
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopPlacesTest {
    private var next = 0
    private fun stop(activity: String, lat: Double? = null, lon: Double? = null) =
        TimelineItem(id = ++next, travelId = 1, day = 1, time = "10:00", activity = activity, latitude = lat, longitude = lon)

    @Test
    fun everyStopGetsItsOwnPlaceAndNotTheMiddleOfTheTown() = runTest {
        val map = mapOf(
            "熱海サンビーチ 熱海" to (35.0943 to 139.0775), "来宮神社" to (35.0998 to 139.0660), "ホテル海 熱海" to (35.09 to 139.08),
            // The same name, but far away from 熱海.
            "清水寺" to (34.9949 to 135.7850), "起雲閣 熱海" to (35.0905 to 139.0716)
        )
        val stops = listOf(
            stop("新幹線で熱海へ"), stop("熱海サンビーチを散策"), stop("来宮神社に参拝"), stop("チェックイン"), stop("清水寺"), stop("朝食"),
            // As an earlier version left it: on the middle of the town.
            stop("起雲閣", 35.0962, 139.0717), stop("もう分かっている所", 35.1, 139.1)
        )
        val asked = mutableListOf<String>()
        val found = StopPlaces.find(stops, "熱海", "ホテル海") { asked += it; map[it] }
        assertEquals(setOf(2, 3, 4, 7), found.places.keys)
        assertEquals("each its own", 4, found.places.values.toSet().size)
        assertEquals(1, found.missing)
        assertEquals("nothing is asked twice", asked.size, asked.toSet().size)
        assertFalse(asked.any { "朝食" in it || "新幹線" in it })
        assertEquals("4か所を地図に出しました（あと1か所は見つかりませんでした）", StopPlaces.words(found))
    }

    @Test
    fun aStopOfManyWordsIsAboutItsFirstPlace() = runTest {
        suspend fun asked(activity: String): List<String> = mutableListOf<String>().also { all -> StopPlaces.find(listOf(stop(activity)), "大阪", "") { all += it; null } }
        assertEquals("海遊館 大阪", asked("海遊館・天保山マーケットプレース").first())
        assertEquals("黒門市場 大阪", asked("黒門市場・なんばグルメ散策").first())
        assertEquals("まるや 大阪", asked("昼食：まるや").first())
        assertEquals("ユニバーサル・スタジオ・ジャパン 大阪", asked("ユニバーサル・スタジオ・ジャパンで遊ぶ").first())
        assertTrue("コスモワールド 大阪" in asked("コスモワールド・カップヌードルミュージアム"))
        assertEquals("のと里山空港 大阪", asked("のと里山空港").first())
        assertTrue("淀川河川敷 大阪" in asked("淀川河川敷 集合"))
        assertTrue("half a sentence is not looked for in the whole country", asked("昼食：まるや").none { it == "まるや" })
    }

    @Test
    fun theWeatherIsThatOfTheTownItself() {
        val tokyo = 35.6812 to 139.7671
        listOf("東京", "東京都", "東京・箱根", "Tokyo", "tokyo trip").forEach { assertEquals(it, tokyo, StopPlaces.known(it)) }
        assertEquals(35.0116 to 135.7681, StopPlaces.known("京都府"))
        assertEquals(35.0962 to 139.0717, StopPlaces.known("熱海温泉"))
        listOf("東京都八丈町", "大阪狭山市", "横浜・鎌倉", "").forEach { assertEquals(it, null, StopPlaces.known(it)) }
        assertEquals(listOf("横浜", "鎌倉", "横浜・鎌倉"), StopPlaces.questions("横浜・鎌倉"))
        assertEquals("New York", StopPlaces.questions("New York").first())
    }

    @Test
    fun aTripWithoutATownIsLookedForByNameAlone() = runTest {
        val found = StopPlaces.find(listOf(stop("清水寺")), "未定", "未設定") { if (it == "清水寺") 34.9949 to 135.7850 else error("asked $it") }
        assertEquals(1, found.places.size)
        assertTrue(StopPlaces.isMissing(stop("x", 34.6937, 135.5023)))
    }
}
