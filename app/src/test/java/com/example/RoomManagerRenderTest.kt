package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.db.AppDatabase
import com.example.data.models.RoomAllocation
import com.example.data.models.TravelPlan
import com.example.domain.GlobalSearchAction
import com.example.domain.GlobalSearchEngine
import com.example.ui.features.RoomEditor
import com.example.ui.features.RoomSummaryCard
import com.example.ui.viewmodel.TravelViewModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h1200dp-xhdpi")
class RoomManagerRenderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roomCanBeAddedEditedAndEditedAgainAfterSyncChangedItsId() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = AppDatabase.getDatabase(app).travelDao()
        val planId = runBlocking {
            dao.insertTravelPlan(
                TravelPlan(
                    title = "部屋割りテスト", destinations = "箱根", year = "2027", days = "2日間", transport = "",
                    accommodation = "", reservationStatus = "", memo = ""
                )
            ).toInt()
        }
        val vm = TravelViewModel(app)
        vm.selectPlan(planId)
        fun waitFor(condition: (List<RoomAllocation>) -> Boolean) = composeRule.waitUntil(10_000L) {
            ShadowLooper.idleMainLooper()
            condition(vm.uiState.value.roomAllocations)
        }
        var opened = 0
        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            FamilyTravelExpressiveTheme(state.prefs.themeId, false, false, 1f) {
                Surface {
                    Column {
                        RoomSummaryCard(state.roomAllocations, onOpen = { opened++ })
                        RoomEditor(vm)
                    }
                }
            }
        }
        composeRule.waitUntil(10_000L) {
            ShadowLooper.idleMainLooper()
            vm.uiState.value.activePlan?.id == planId
        }
        composeRule.onNodeWithTag("room_summary_card").performClick()
        assertEquals(1, opened)
        composeRule.onNodeWithTag("room_save").assertIsNotEnabled()

        fun type(tag: String, text: String) = composeRule.onNodeWithTag(tag).performTextReplacement(text)
        type("room_number", "9901")
        type("room_members", "葵, 蓮")
        composeRule.onNodeWithTag("room_save").performClick()
        waitFor { rooms -> rooms.any { it.roomNumber == "9901" } }
        val count = vm.uiState.value.roomAllocations.size

        composeRule.onNodeWithTag("room_edit_9901").performClick()
        type("room_number", "9902")
        type("room_note", "鍵は葵")
        composeRule.onRoot().captureRoboImage("build/room_editor.png")
        composeRule.onNodeWithTag("room_save").performClick()
        waitFor { rooms -> rooms.any { it.roomNumber == "9902" && it.note == "鍵は葵" && it.members == "葵, 蓮" } }
        assertEquals(count, vm.uiState.value.roomAllocations.size)

        val stale = vm.uiState.value.roomAllocations.single { it.roomNumber == "9902" }.let { it.copy(id = it.id + 100_000) }
        vm.updateRoomAllocation(stale, stale.copy(members = "葵"))
        waitFor { rooms -> rooms.any { it.roomNumber == "9902" && it.members == "葵" } }
        assertEquals(count, vm.uiState.value.roomAllocations.size)
        vm.deleteRoomAllocation(vm.uiState.value.roomAllocations.single { it.roomNumber == "9902" })
        waitFor { rooms -> rooms.none { it.roomNumber == "9902" } }
    }

    @Test
    fun searchFindsTheRoomScreenAndEachRoom() {
        fun search(query: String, language: AppLanguage = AppLanguage.JA) = GlobalSearchEngine.search(
            query, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(),
            rooms = listOf(RoomAllocation(id = 7, travelId = 1, roomNumber = "305", members = "葵")),
            language = language
        )
        val rooms = GlobalSearchAction.OpenModalKey("rooms")
        listOf("部屋", "部屋割り", "部屋管理", "ホテル").forEach { assertEquals(it, rooms, search(it).first().action) }
        listOf("305", "葵").forEach { q -> assertTrue(q, search(q).any { it.id == "room_7" && it.action == rooms }) }
        AppLanguage.entries.forEach { lang ->
            val title = AppLocalization.stringsFor(lang).extra.webRoomsTitle
            assertTrue("$lang", search(title, lang).any { it.action == rooms })
        }
    }
}
