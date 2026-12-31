package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.domain.SavedCopy
import com.example.domain.TripCopies
import com.example.ui.state.TravelPlannerController

/** Names yesterday for the copy made when this day began, otherwise the date. */
internal fun copyLabel(copy: SavedCopy): String {
    val ago = -(platformDaysBetweenIsoDate(copy.date) ?: 0L)
    val (month, day) = copy.date.split('-').drop(1).map { it.toInt() }
    return when {
        copy.beforeRestore && ago == 0L -> "戻す前の状態（${copy.time}）"
        copy.beforeRestore -> "戻す前の状態（$month/$day ${copy.time}）"
        ago == 0L -> "昨日の終わりの状態"
        else -> "$month/$day の始まりの状態"
    }
}

/** Takes the trips back to how they were on an earlier day, also without a network. */
@Composable
fun SavedCopiesCard(controller: TravelPlannerController, modifier: Modifier = Modifier) {
    val copies by controller.savedCopies.collectAsState()
    var showAll by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<SavedCopy?>(null) }
    val strings = LocalAppStrings.current

    asked?.let { copy ->
        ExpressiveConfirmDialog(
            onDismissRequest = { asked = null },
            emoji = "sync",
            title = { Text(said("${copyLabel(copy)}に戻しますか？")) },
            text = {
                Text(said("この日より後に旅行へ入れた変更はなくなり、家族グループの旅行は家族の画面でも戻ります。新しく作った旅行と設定はそのまま残ります。戻す前の状態も残るので、取り消せます。"))
            },
            confirmButton = {
                ExpressiveGradientButton(
                    text = said("この状態に戻す"),
                    onClick = {
                        asked = null
                        controller.restoreSavedCopy(copy)
                    },
                    modifier = Modifier.testTag("confirm_restore_copy")
                )
            },
            dismissButton = { ExpressiveTonalButton(text = strings.cancel, onClick = { asked = null }) }
        )
    }

    LiquidGlassCard(cornerRadius = 24.dp, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomGlyphIcon(glyph = "sync", size = 20.dp)
            Text(said("昨日の状態に戻す"), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            said("毎日、その日の最初に旅行の内容を自動でこの端末へしまいます。サインインも電波もいりません（${TripCopies.DAYS_KEPT}日分）。"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        if (copies.isEmpty()) {
            Text(said("旅行を作ると、しまい始めます。"), style = MaterialTheme.typography.bodyMedium)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (if (showAll) copies else copies.take(3)).forEach { copy ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(said(copyLabel(copy)), style = MaterialTheme.typography.titleSmall)
                        Text(
                            said("旅行 ${copy.trips}件"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpressiveTonalButton(
                        text = said("戻す"),
                        onClick = { asked = copy },
                        modifier = Modifier.testTag("restore_copy_${copy.name}")
                    )
                }
            }
        }
        if (copies.size > 3) {
            Spacer(Modifier.height(6.dp))
            ExpressiveTonalButton(
                text = said(if (showAll) "閉じる" else "もっと前を見る"),
                onClick = { showAll = !showAll },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
