package com.example.ui.features

import com.example.core.uikit.Bursts
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.data.models.RoomAllocation
import com.example.ui.state.TravelPlannerController

private const val HOME_ROOM_LIMIT = 4

/** Room list of the open trip for the home screen. Tapping it opens [RoomManagerModal]. */
@Composable
fun RoomSummaryCard(rooms: List<RoomAllocation>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    LiquidGlassCard(modifier = modifier.testTag("room_summary_card"), onClick = onOpen) {
        ExpressiveSectionHeader(title = strings.extra.webRoomsTitle, emoji = "travel_hotel")
        if (rooms.isEmpty()) {
            Text(
                strings.extra.collabNoRoomsYet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        rooms.take(HOME_ROOM_LIMIT).forEach { RoomText(it, Modifier.fillMaxWidth().padding(top = 6.dp)) }
        if (rooms.size > HOME_ROOM_LIMIT) {
            Text(
                "+${rooms.size - HOME_ROOM_LIMIT}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
fun RoomManagerModal(controller: TravelPlannerController, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    ExpressiveDialogShell(
        title = LocalAppStrings.current.extra.webRoomsTitle,
        subtitle = state.activePlan?.title,
        emoji = "travel_hotel",
        onDismiss = onDismiss
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            RoomEditor(controller)
        }
    }
}

/** Add, edit and delete the rooms of the open trip. One form serves both adding and editing. */
@Composable
fun RoomEditor(controller: TravelPlannerController, modifier: Modifier = Modifier) {
    val state by controller.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val planId = state.activePlan?.id

    // Keyed by trip so a half-typed edit can never be saved into another trip.
    var editing by remember(planId) { mutableStateOf<RoomAllocation?>(null) }
    var number by remember(planId) { mutableStateOf("") }
    var members by remember(planId) { mutableStateOf("") }
    var type by remember(planId) { mutableStateOf("") }
    var note by remember(planId) { mutableStateOf("") }
    fun load(room: RoomAllocation?) {
        editing = room
        number = room?.roomNumber.orEmpty()
        members = room?.members.orEmpty()
        type = room?.roomName.orEmpty()
        note = room?.note.orEmpty()
    }

    val fieldShape = styleShape(16.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGlassTextField(
                value = number,
                onValueChange = { number = it },
                label = { Text(strings.collab.roomNumHint, maxLines = 1) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier.width(120.dp).testTag("room_number")
            )
            ExpressiveGlassTextField(
                value = members,
                onValueChange = { members = it },
                label = { Text(strings.collab.roomMembersHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier.weight(1f).testTag("room_members")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGlassTextField(
                value = type,
                onValueChange = { type = it },
                label = { Text(strings.services.defaultRoomName, maxLines = 1) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier.width(120.dp).testTag("room_type")
            )
            ExpressiveGlassTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.itinerary.scheduleNoteLabel, maxLines = 1) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier.weight(1f).testTag("room_note")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            if (editing != null) {
                ExpressiveTonalButton(
                    text = strings.cancel,
                    onClick = { load(null) },
                    modifier = Modifier.testTag("room_cancel")
                )
            }
            ExpressiveTonalButton(
                text = if (editing != null) strings.save else strings.collab.addBtn,
                enabled = planId != null && number.isNotBlank() && members.isNotBlank(),
                onClick = {
                    val roomName = type.trim().ifBlank { strings.services.defaultRoomName }
                    val original = editing
                    if (original == null) {
                        controller.addRoomAllocation(number.trim(), roomName, members.trim(), note.trim())
                    } else {
                        controller.updateRoomAllocation(
                            original,
                            original.copy(
                                roomNumber = number.trim(),
                                roomName = roomName,
                                members = members.trim(),
                                note = note.trim()
                            )
                        )
                    }
                    load(null)
                },
                modifier = Modifier.testTag("room_save")
            )
        }
        if (state.roomAllocations.isEmpty()) {
            Text(
                strings.extra.collabNoRoomsYet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        state.roomAllocations.forEach { room ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoomText(room, Modifier.weight(1f))
                ExpressiveGlassIconButton(
                    onClick = { load(room) },
                    modifier = Modifier.size(48.dp).testTag("room_edit_${room.roomNumber}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "${strings.extra.homeEditBtn} ${room.roomNumber}")
                }
                ExpressiveGlassIconButton(
                    bursts = Bursts.ROW,
                    onClick = {
                        if (editing?.id == room.id) load(null)
                        controller.deleteRoomAllocation(room)
                    },
                    tint = tokens.dangerColor,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "${strings.collab.deleteRoomDesc} ${room.roomNumber}")
                }
            }
        }
    }
}

@Composable
private fun RoomText(room: RoomAllocation, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CustomGlyphIcon(glyph = "travel_hotel", size = 18.dp)
        Column {
            Text(
                if (room.roomName.isBlank()) "${room.roomNumber}: ${room.members}"
                else "${room.roomNumber} (${room.roomName}): ${room.members}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (room.note.isNotBlank()) {
                Text(
                    room.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
