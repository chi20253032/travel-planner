package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.service.TravelGeoMath
import com.example.core.platform.formatDecimal
import com.example.domain.TripDay
import com.example.ui.state.TravelPlannerController

@Composable
fun TaxiDispatchModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val userLoc by controller.userLocation.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    // What was typed stays, also when the phone finds out where it is only after that.
    var typedOrigin by remember { mutableStateOf<String?>(null) }
    val origin = typedOrigin ?: userLoc.addressName.takeIf { userLoc.isLiveGps && it.isNotBlank() } ?: strings.extra.modalMapCenterBtn
    val nextStop = remember { TripDay.upcoming(state.activePlan, state.timeline)?.takeIf { it.latitude != null && it.longitude != null } }
    var destination by remember { mutableStateOf(nextStop?.activity ?: state.activePlan?.destinations ?: strings.services.defaultPlanDest) }
    LaunchedEffect(strings.language) {
        if (destination.isBlank()) destination = strings.services.defaultPlanDest
    }
    // By road it is about a third longer than straight across.
    val straight = remember(userLoc) {
        nextStop?.takeIf { userLoc.isLiveGps }?.let { TravelGeoMath.calculateDistanceKm(userLoc.latitude, userLoc.longitude, it.latitude!!, it.longitude!!) }
    }
    var typedDistance by remember { mutableStateOf<String?>(null) }
    val distanceText = typedDistance ?: straight?.let { (it * 1.3).coerceAtLeast(0.5).formatDecimal(1) } ?: "4.5"
    var hasChildSeat by remember { mutableStateOf(true) }

    val quotes = remember(origin, destination, distanceText, hasChildSeat, strings.language) {
        controller.buildTaxiQuotes(
            origin = origin,
            destination = destination,
            distanceKm = distanceText.toDoubleOrNull() ?: 4.5,
            hasChildSeat = hasChildSeat,
            language = strings.language
        )
    }

    ExpressiveDialogShell(
        title = strings.toolsGames.taxiTitle,
        subtitle = strings.toolsGames.taxiSub,
        emoji = "travel_taxi",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveGlassTextField(
                    value = origin,
                    onValueChange = { typedOrigin = it },
                    label = { Text(strings.toolsGames.taxiPickupHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ExpressiveGlassTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text(strings.toolsGames.taxiDestHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            // Beside each other where there is room for both, else the switch goes below.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveGlassTextField(
                    value = distanceText,
                    onValueChange = { raw ->
                        var dotSeen = false
                        typedDistance = buildString {
                            for (c in raw) {
                                if (c.isDigit()) append(c)
                                else if (c == '.' && !dotSeen) {
                                    dotSeen = true
                                    append(c)
                                }
                            }
                        }.take(7)
                    },
                    label = { Text("${strings.toolsGames.hudDistanceLabel} (km)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).widthIn(min = 150.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CustomGlyphIcon(glyph = "baby", size = 18.dp)
                    Text(strings.extra.modalTaxiChildSeatToggle, style = MaterialTheme.typography.labelMedium)
                    ExpressiveGlassSwitch(checked = hasChildSeat, onCheckedChange = { hasChildSeat = it })
                }
            }

            quotes.forEach { quote ->
                LiquidGlassCard(cornerRadius = 24.dp, strong = quote.providerId == "GO") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(quote.displayName, style = MaterialTheme.typography.titleMedium)
                                ExpressiveBadgeChip(
                                    text = if (quote.isAppInstalled) "APP" else "WEB",
                                    color = if (quote.isAppInstalled) tokens.successColor else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(quote.vehicleType, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${strings.extra.modalTaxiQuoteEtaFmt.fmt(quote.estimatedMinutes)} | ${strings.toolsGames.taxiAreaNoteFmt.fmt(quote.areaNote)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            strings.extra.modalTaxiQuoteFareFmt.fmt(quote.estimatedFareJpy),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = "${quote.providerId} · ${strings.toolsGames.taxiLaunchBtn}",
                        icon = Icons.Default.LocalTaxi,
                        onClick = { controller.recordTaxiBooking(quote, origin, destination, hasChildSeat) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.taxiBookings.isNotEmpty()) {
                Text(strings.toolsGames.taxiHistoryTitle, style = MaterialTheme.typography.titleSmall)
                state.taxiBookings.take(4).forEach { b ->
                    LiquidGlassCard(cornerRadius = 18.dp) {
                        Text(
                            strings.extra.modalTaxiHistoryRowFmt.fmt(b.provider, b.origin, b.destination, b.estimatedFareJpy),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                Text(
                    strings.extra.modalTaxiNoHistory,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
