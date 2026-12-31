package com.example.ui.features

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.styleShape
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SaidText as Text
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.said
import com.example.core.platform.PlatformPhotoImage
import com.example.core.platform.formatGrouped
import com.example.core.platform.rememberPlatformImagePicker
import com.example.data.models.TravelPhoto
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.domain.TripDay
import com.example.domain.TripRecap
import com.example.ui.state.TravelPlannerController
import kotlin.math.roundToInt

/** The whole trip looked back on, made from its photos, money and places. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripRecapModal(controller: TravelPlannerController, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    val strings = LocalAppStrings.current
    val plan = state.activePlan ?: return onDismiss()
    LaunchedEffect(Unit) { controller.readPhotoDetails() }
    val pickPhotos = rememberPlatformImagePicker(maxItems = 40, includeBase64 = false) { picked ->
        picked.forEach { controller.addPhotoUri(it.uriString) }
    }
    val recap = remember(plan, state.timeline, state.photos, state.expenses) {
        val day = platformDaysBetweenIsoDate(plan.startDateString)?.let { 1 - it.toInt() }
        TripRecap.build(plan, state.timeline, state.photos, state.expenses, day?.takeIf { it <= TripDay.length(plan, state.timeline) }?.let { it to TripDay.nowMinutes() })
    }
    var open by remember { mutableStateOf<Int?>(null) }
    open?.let { PhotoViewer(it, controller) { open = null } }
    ExpressiveDialogShell(title = "旅の振り返り", subtitle = plan.title, emoji = "camera", onDismiss = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).testTag("trip_recap"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (recap.isEmpty) {
                item {
                    ExpressiveEmptyState(
                        glyph = "camera", title = "まだ振り返るものがありません",
                        subtitle = "予定・写真・使ったお金を入れると、ここに旅のまとめができます",
                        actionLabel = strings.wallet.pickPhotosBtn,
                        onAction = pickPhotos
                    )
                }
                return@LazyColumn
            }
            item {
                LiquidGlassCard(cornerRadius = 28.dp, glowAccent = true) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Figure("${recap.placeCount}", "行った場所")
                        Figure("${recap.photoCount}", "写真")
                        if (recap.totalSpent > 0) Figure("¥${recap.totalSpent.formatGrouped()}", "使ったお金")
                        recap.distanceKm?.takeIf { it >= 1 }?.let { Figure("約${it.roundToInt()} km", "移動（直線）") }
                    }
                }
            }
            if (recap.byCategory.isNotEmpty()) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recap.byCategory.forEach { (name, amount) ->
                            ExpressiveBadgeChip(text = "${strings.localizeExpenseCategory(name)} ¥${amount.formatGrouped()}")
                        }
                    }
                }
            }
            items(recap.days, key = { it.day }) { day ->
                LiquidGlassCard(cornerRadius = 28.dp) {
                    ExpressiveSectionHeader(
                        title = "${day.day}日目",
                        subtitle = if (day.spent > 0) "¥${day.spent.formatGrouped()}" else "",
                        emoji = "compass"
                    )
                    day.stops.forEach {
                        Text(stopText(it), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
                    }
                    if (day.photos.isNotEmpty()) Photos(day.photos) { open = it }
                }
            }
            if (recap.undatedPhotos.isNotEmpty()) {
                item {
                    LiquidGlassCard(cornerRadius = 28.dp) {
                        ExpressiveSectionHeader(title = "ほかの写真", subtitle = "撮った日時が写真に入っていません", emoji = "camera")
                        Photos(recap.undatedPhotos) { open = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun Figure(value: String, label: String) = Column {
    Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Photos(photos: List<TravelPhoto>, onOpen: (Int) -> Unit) = LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(photos, key = { it.id }) { photo ->
        PlatformPhotoImage(photo.photoUri, said("旅の写真"), Modifier.size(132.dp).clip(styleShape(18.dp)).clickable { onOpen(photo.id) })
    }
}
