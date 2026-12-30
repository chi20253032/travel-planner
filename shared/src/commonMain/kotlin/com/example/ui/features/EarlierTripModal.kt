package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.i18n.SaidText as Text
import com.example.core.i18n.said
import com.example.core.platform.platformAddDaysIsoDate
import com.example.domain.EarlierTrip
import com.example.domain.TripCopy
import com.example.ui.state.TravelPlannerController

/** A new trip from one that was taken before: choose it, leave out what was not used, done. */
@Composable
fun EarlierTripModal(controller: TravelPlannerController, onNewTrip: () -> Unit, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    var chosen by remember { mutableStateOf<Int?>(null) }
    var trip by remember { mutableStateOf<TripCopy?>(null) }
    LaunchedEffect(chosen) { trip = chosen?.let { controller.lookAtTrip(it) } }

    ExpressiveDialogShell(title = "前の旅行から作る", subtitle = "予定と持ち物を引き継ぎます", emoji = "backpack", onDismiss = onDismiss) {
        Column(
            Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()).testTag("earlier_trip"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val from = trip
            if (state.plans.isEmpty()) {
                ExpressiveEmptyState(
                    glyph = "travel_plane", title = said("引き継げる旅行がまだありません"), subtitle = said("最初の旅行を作ると、次からここで使えます"),
                    actionLabel = said("新しい旅行を作る"), onAction = onNewTrip
                )
            } else if (from == null) {
                Text("どの旅行をもとにしますか", style = MaterialTheme.typography.titleMedium)
                state.plans.sortedByDescending { it.startDateString }.forEach { plan ->
                    ExpressiveTonalButton(
                        text = "${plan.title}　${plan.startDateString}".trim(), onClick = { chosen = plan.id },
                        modifier = Modifier.fillMaxWidth().testTag("earlier_${plan.id}")
                    )
                }
            } else {
                Choices(controller, from, onBack = { chosen = null; trip = null }, onDismiss)
            }
        }
    }
}

@Composable
private fun Choices(controller: TravelPlannerController, from: TripCopy, onBack: () -> Unit, onDone: () -> Unit) {
    val offer = remember(from) { EarlierTrip.offer(from) }
    var title by remember(from) { mutableStateOf(from.plan.title) }
    var date by remember(from) { mutableStateOf(platformAddDaysIsoDate(14)) }
    var noStops by remember(from) { mutableStateOf(offer.unusedStops) }
    var noPacking by remember(from) { mutableStateOf(offer.unusedPacking) }
    ExpressiveGlassTextField(value = title, onValueChange = { title = it }, label = { Text("旅行の名前") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("earlier_title"))
    ExpressiveGlassTextField(value = date, onValueChange = { date = it }, label = { Text("出発日") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    DateSays(date)
    val unused = offer.unusedStops.size + offer.unusedPacking.size
    if (unused > 0) {
        Text(
            "前回使わなかった ${unused}件は、外してあります。必要なものは付け直してください",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("earlier_unused")
        )
    }
    if (offer.packing.isNotEmpty()) {
        Text("持ち物 ${offer.packing.size - noPacking.size} / ${offer.packing.size}件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        offer.packing.forEach { thing ->
            val out = thing.id in noPacking
            Choice(thing.name, thing.id in offer.unusedPacking, !out) { noPacking = if (out) noPacking - thing.id else noPacking + thing.id }
        }
    }
    if (offer.stops.isNotEmpty()) {
        Text("予定 ${offer.stops.size - noStops.size} / ${offer.stops.size}件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        offer.stops.forEach { stop ->
            val out = stop.id in noStops
            Choice("${stop.day}日目 ${stop.time} ${stop.activity}", stop.id in offer.unusedStops, !out) {
                noStops = if (out) noStops - stop.id else noStops + stop.id
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveTonalButton(text = "もどる", onClick = onBack)
        ExpressiveGradientButton(
            text = "この内容で作る", icon = Icons.Default.Check,
            onClick = { controller.createFromEarlierTrip(from, title, date, noStops, noPacking); onDone() },
            modifier = Modifier.testTag("earlier_create")
        )
    }
}

@Composable
private fun Choice(name: String, wasUnused: Boolean, taken: Boolean, onChange: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().toggleable(taken, role = Role.Checkbox, onValueChange = { onChange() }).heightIn(min = 48.dp)
    ) {
        Checkbox(checked = taken, onCheckedChange = null)
        Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (wasUnused) Text("前回は使いませんでした", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
