package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.sync.FamilySyncTripPayload
import com.example.service.SyncConflictDiffUi
import com.example.ui.state.SyncConflictUi

@Immutable
data class SyncConflict(
    val docId: String,
    val planSyncId: String,
    val planTitle: String,
    val updatedByName: String,
    val remoteVersion: Int,
    val payload: FamilySyncTripPayload,
    val isCurrentlyOpen: Boolean,
    val signature: String = "",
    val diff: SyncConflictDiffUi? = null
) {
    fun toUi(): SyncConflictUi = SyncConflictUi(
        docId = docId,
        planSyncId = planSyncId,
        planTitle = planTitle,
        updatedByName = updatedByName,
        remoteVersion = remoteVersion,
        isCurrentlyOpen = isCurrentlyOpen,
        signature = signature,
        diff = diff
    )
}
