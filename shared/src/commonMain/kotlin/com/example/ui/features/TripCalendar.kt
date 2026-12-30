package com.example.ui.features

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveConfirmDialog
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.core.platform.platformCurrentDateIso
import com.example.core.platform.platformPlayHaptic
import com.example.core.uikit.pureLiquid
import com.example.domain.TripAutoMode
import com.example.domain.TripDates

/**
 * The days of a trip on a calendar: the first tap is the day one leaves, the second the day one is back.
 * The days between fill like water that runs from one to the other.
 */
@Composable
fun TripCalendarDialog(startIso: String, days: String, onPick: (startIso: String, length: Int) -> Unit, onDone: () -> Unit) {
    val strings = LocalAppStrings.current
    val today = remember { TripDates.epochDay(platformCurrentDateIso()) }
    var first by remember { mutableIntStateOf(startIso.takeIf(TripDates::isDate)?.let { TripDates.epochDay(it.trim()) } ?: today) }
    var last by remember { mutableIntStateOf(first + TripAutoMode.tripLengthDays(days) - 1) }
    // After a new first day the next tap is the last one.
    var picking by remember { mutableStateOf(false) }
    var month by remember { mutableIntStateOf(TripDates.iso(first).let { it.take(4).toInt() * 12 + it.substring(5, 7).toInt() - 1 }) }
    ExpressiveConfirmDialog(
        onDismissRequest = onDone,
        emoji = "calendar",
        title = { Text(said("いつ行きますか")) },
        modifier = Modifier.testTag("trip_calendar"),
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (picking) said("帰る日を押してください（日帰りなら同じ日）") else "${dayName(first, strings.language)}${if (last > first) " 〜 ${dayName(last, strings.language)}" else ""}  ${TripDates.lengthLabel(last - first + 1, strings.language)}",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("calendar_says")
                )
                MonthGrid(month, first, last, today, onMonth = { month += it }) { day ->
                    platformPlayHaptic("TICK")
                    if (picking && day >= first && day - first < 60) {
                        last = day
                        picking = false
                    } else {
                        first = day
                        last = day
                        picking = true
                    }
                }
            }
        },
        confirmButton = {
            ExpressiveGradientButton(text = said("この日にする"), onClick = { onPick(TripDates.iso(first), last - first + 1); onDone() }, modifier = Modifier.testTag("calendar_done"))
        },
        dismissButton = { ExpressiveTonalButton(text = strings.cancel, onClick = onDone) }
    )
}

private val WEEKDAYS_JA = listOf("日", "月", "火", "水", "木", "金", "土")
private val WEEKDAYS_EN = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private fun weekdays(language: AppLanguage) = when (AppLanguage.resolveEffective(language)) {
    AppLanguage.JA -> WEEKDAYS_JA
    AppLanguage.ZH_CN, AppLanguage.ZH_TW -> listOf("日", "一", "二", "三", "四", "五", "六")
    AppLanguage.KO -> listOf("일", "월", "화", "수", "목", "금", "토")
    AppLanguage.ES -> listOf("dom", "lun", "mar", "mié", "jue", "vie", "sáb")
    AppLanguage.FR -> listOf("dim", "lun", "mar", "mer", "jeu", "ven", "sam")
    AppLanguage.DE -> listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")
    AppLanguage.PT -> listOf("dom", "seg", "ter", "qua", "qui", "sex", "sáb")
    else -> WEEKDAYS_EN
}

/** "5月2日(日)", or "Sun 5/2". */
internal fun dayName(epochDay: Int, language: AppLanguage): String {
    val iso = TripDates.iso(epochDay)
    val month = iso.substring(5, 7).toInt()
    val day = iso.substring(8, 10).toInt()
    val weekday = weekdays(language)[TripDates.weekday(epochDay)]
    return when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA, AppLanguage.ZH_CN, AppLanguage.ZH_TW -> "${month}月${day}日($weekday)"
        AppLanguage.KO -> "${month}월 ${day}일($weekday)"
        AppLanguage.EN -> "$weekday $month/$day"
        else -> "$weekday $day/$month"
    }
}

@Composable
private fun MonthGrid(month: Int, first: Int, last: Int, today: Int, onMonth: (Int) -> Unit, onDay: (Int) -> Unit) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val scheme = MaterialTheme.colorScheme
    val year = month.floorDiv(12)
    val monthOfYear = month.mod(12) + 1
    val opens = TripDates.epochDay("${year.toString().padStart(4, '0')}-${monthOfYear.toString().padStart(2, '0')}-01")
    val lead = TripDates.weekday(opens)
    val length = TripDates.monthLength(year, monthOfYear)
    // Where the water begins and ends, in days since 1970, so that it keeps its place when the month turns.
    val from = remember { Animatable(first.toFloat()) }
    val to = remember { Animatable(last + 1f) }
    LaunchedEffect(first) { if (first > to.value || last < first + 1) from.snapTo(first.toFloat()) else from.animateTo(first.toFloat(), spring(0.8f, 320f, 0.01f)) }
    LaunchedEffect(first, last) { if (last == first) to.snapTo(last + 1f) else to.animateTo(last + 1f, spring(0.72f, 170f, 0.01f)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ExpressiveGlassIconButton(onClick = { onMonth(-1) }, modifier = Modifier.size(48.dp).testTag("calendar_before")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = said("前の月"))
        }
        Text(
            when (AppLanguage.resolveEffective(strings.language)) {
                AppLanguage.JA, AppLanguage.ZH_CN, AppLanguage.ZH_TW -> "${year}年${monthOfYear}月"
                AppLanguage.KO -> "${year}년 ${monthOfYear}월"
                else -> "$monthOfYear / $year"
            },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).testTag("calendar_month")
        )
        ExpressiveGlassIconButton(onClick = { onMonth(1) }, modifier = Modifier.size(48.dp).testTag("calendar_after")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = said("次の月"))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        weekdays(strings.language).forEachIndexed { i, name ->
            Text(name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = if (i == 0) tokens.dangerColor else if (i == 6) scheme.primary else scheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
        }
    }
    var dragged by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { dragged += it }
    val turn = with(LocalDensity.current) { 56.dp.toPx() }
    val water = scheme.primary
    val light = LocalUiStyle.current.pureLiquid
    // A finger drawn across turns the page.
    Column(
        Modifier.fillMaxWidth().draggable(drag, Orientation.Horizontal, onDragStopped = {
            if (dragged > turn) onMonth(-1) else if (dragged < -turn) onMonth(1)
            dragged = 0f
        })
    ) {
        for (week in 0 until (lead + length + 6) / 7) {
            val sunday = opens - lead + week * 7
            Row(
                Modifier.fillMaxWidth().drawBehind {
                    val cell = size.width / 7f
                    val left = (from.value - sunday).coerceIn(-1f, 8f) * cell
                    val right = (to.value - sunday).coerceIn(-1f, 8f) * cell
                    if (right <= left) return@drawBehind
                    val inset = 3.dp.toPx()
                    val high = size.height - 2 * inset
                    val round = CornerRadius(high / 2f)
                    val place = Offset(left, inset)
                    val room = Size(right - left, high)
                    clipRect {
                        if (light) {
                            // Water lying in the page: darker where it is deep, with the light on its rim.
                            drawRoundRect(Brush.verticalGradient(listOf(water.copy(alpha = 0.12f), water.copy(alpha = 0.34f)), inset, inset + high), place, room, round)
                            drawRoundRect(
                                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.40f)), inset, inset + high),
                                place, room, round, style = Stroke(1.2.dp.toPx())
                            )
                        } else drawRoundRect(water.copy(alpha = 0.20f), place, room, round)
                        // The drops at both ends glide with it, over the edge of one week into the next.
                        val radius = high / 2f
                        listOf(from.value + 0.5f, to.value - 0.5f).distinct().forEach { at ->
                            val middle = Offset((at - sunday) * cell, size.height / 2f)
                            if (middle.x < -radius || middle.x > size.width + radius) return@forEach
                            drawCircle(water, radius, middle)
                            if (light) drawCircle(
                                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.38f), Color.Transparent), middle + Offset(-radius * 0.35f, -radius * 0.45f), radius * 0.8f), radius, middle
                            )
                        }
                    }
                }
            ) {
                for (i in 0..6) {
                    val day = sunday + i
                    val here = day - opens + 1 in 1..length
                    val end = day == first || day == last
                    Box(
                        Modifier.weight(1f).heightIn(min = 46.dp)
                            .clickable(remember { MutableInteractionSource() }, null) { onDay(day) }
                            .semantics {
                                selected = day in first..last
                                contentDescription = dayName(day, strings.language)
                            }
                            .drawBehind {
                                if (day == today && !end) drawCircle(water, minOf(size.width, size.height) / 2f - 3.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                            }
                            .testTag("calendar_${TripDates.iso(day)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        val ink = when {
                            end -> scheme.onPrimary
                            i == 0 -> tokens.dangerColor
                            i == 6 -> scheme.primary
                            else -> scheme.onSurface
                        }
                        Text(
                            TripDates.iso(day).takeLast(2).trimStart('0'), style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                            fontWeight = if (end || day == today) FontWeight.Bold else FontWeight.Normal,
                            color = if (here || end) ink else ink.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

/** What the app makes of a date that was typed: the weekday, or how to write it. */
@Composable
fun DateSays(typed: String) {
    val strings = LocalAppStrings.current
    val iso = TripDates.tidy(typed)
    val good = TripDates.isDate(iso)
    if (typed.isBlank()) return
    Text(
        if (good) dayName(TripDates.epochDay(iso), strings.language) else said("日付として読めません（例：2027-05-02、5月2日）"),
        style = MaterialTheme.typography.bodySmall, color = if (good) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag("date_says")
    )
}
