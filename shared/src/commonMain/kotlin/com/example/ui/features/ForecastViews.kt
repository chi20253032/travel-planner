package com.example.ui.features

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.styleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.said
import com.example.core.i18n.weatherForCode
import com.example.core.uikit.insetPanel
import com.example.data.models.TravelPlan
import com.example.domain.DayForecast
import com.example.domain.TripDates
import com.example.domain.TripDay
import com.example.domain.TripForecast
import com.example.service.SharedTravelApisService
import kotlin.math.roundToInt

private fun degrees(day: DayForecast) = "${day.maxC.roundToInt()}° / ${day.minC.roundToInt()}°"

/** The day a stretch of the schedule belongs to, with its date and its weather. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayHead(day: Int, start: String?, forecast: TripForecast?) {
    val strings = LocalAppStrings.current
    val date = remember(start, day) { TripForecast.dateOf(start, day) }
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp).testTag("day_head_$day"),
        horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(TripDay.dayLabel(day, strings), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        date?.let { Text(dayName(TripDates.epochDay(it), strings.language), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        forecast?.on(date)?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.testTag("day_weather_$day")) {
                CustomGlyphIcon(glyph = SharedTravelApisService.interpretWmoCode(it.weatherCode, strings.language).second, size = 20.dp, contentDescription = strings.weatherForCode(it.weatherCode))
                Text(degrees(it), style = MaterialTheme.typography.labelLarge)
                if (it.rainPercent >= 20) Text(said("雨") + " ${it.rainPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** The weather of every day of the trip, or when it can be known. */
@Composable
fun TripWeatherStrip(
    plan: TravelPlan, length: Int, forecast: TripForecast?, today: String, modifier: Modifier = Modifier,
    packed: List<String> = emptyList(), onPack: ((List<String>) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val wait = remember(plan.startDateString, length, today) { TripForecast.daysUntilKnown(plan.startDateString, length, today) } ?: return
    val days = (1..length).mapNotNull { day -> forecast?.on(TripForecast.dateOf(plan.startDateString, day))?.let { day to it } }
    if (days.isEmpty()) {
        if (wait > 0) Text(
            said("旅行の日の天気は、${wait}日後から出ます"), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.testTag("trip_weather_wait")
        )
        return
    }
    Column(modifier.testTag("trip_weather"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(said("旅行の日の天気"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { (day, weather) ->
                Column(
                    Modifier.widthIn(min = 92.dp).insetPanel(styleShape(18.dp), MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(dayName(TripDates.epochDay(weather.dateIso), strings.language), style = MaterialTheme.typography.labelMedium, fontWeight = if (weather.dateIso == today) FontWeight.Bold else null)
                    CustomGlyphIcon(
                        glyph = SharedTravelApisService.interpretWmoCode(weather.weatherCode, strings.language).second, size = 30.dp,
                        contentDescription = "${TripDay.dayLabel(day, strings)} ${strings.weatherForCode(weather.weatherCode)}"
                    )
                    Text(degrees(weather), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(said("雨") + " ${weather.rainPercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        // The first wet day says when; the others are asked for when they come.
        days.firstNotNullOfOrNull { (day, weather) -> TripForecast.rainSays(weather)?.let { day to it } }?.let { (day, says) ->
            Text("${TripDay.dayLabel(day, strings)}：${said(says)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("trip_weather_rain"))
        }
        if (onPack != null) {
            val need = remember(forecast, plan.startDateString, length, packed) { TripForecast.toPack(days.map { it.second }.filter { it.dateIso >= today }, packed) }
            if (need.isNotEmpty()) {
                val names = need.map { said(it) }
                ExpressiveTonalButton(
                    text = said("持ち物に足す") + "：" + names.joinToString("・"), icon = Icons.Default.Add,
                    onClick = { onPack(names) }, modifier = Modifier.testTag("trip_weather_pack")
                )
            }
        }
    }
}
