package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.service.TaxiDispatchService
import com.example.ui.viewmodel.TravelViewModel

@Composable
fun TaxiDispatchModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var origin by remember { mutableStateOf(userLoc.addressName.ifBlank { strings.extra.modalMapCenterBtn }) }
    var destination by remember { mutableStateOf(state.activePlan?.destinations ?: strings.services.defaultPlanDest) }
    LaunchedEffect(strings.language) {
        if (origin.isBlank()) origin = strings.extra.modalMapCenterBtn
        if (destination.isBlank()) destination = strings.services.defaultPlanDest
    }
    var distanceText by remember { mutableStateOf("4.5") }
    var hasChildSeat by remember { mutableStateOf(true) }

    val quotes = remember(origin, destination, distanceText, hasChildSeat, strings.language) {
        TaxiDispatchService.buildQuotes(
            context = context,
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
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text(strings.toolsGames.taxiPickupHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text(strings.toolsGames.taxiDestHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { raw ->
                        var dotSeen = false
                        distanceText = buildString {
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
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.weight(0.15f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CustomGlyphIcon(glyph = "baby", size = 18.dp)
                    Text(strings.extra.modalTaxiChildSeatToggle, style = MaterialTheme.typography.labelMedium)
                    Switch(checked = hasChildSeat, onCheckedChange = { hasChildSeat = it })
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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(quote.displayName, style = MaterialTheme.typography.titleMedium)
                                ExpressiveBadgeChip(
                                    text = if (quote.isAppInstalled) "APP" else "WEB",
                                    color = if (quote.isAppInstalled) tokens.successColor else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(quote.vehicleType, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${strings.extra.modalTaxiQuoteEtaFmt.format(quote.estimatedMinutes)} | ${strings.toolsGames.taxiAreaNoteFmt.format(quote.areaNote)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            strings.extra.modalTaxiQuoteFareFmt.format(quote.estimatedFareJpy),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = "${quote.providerId} · ${strings.toolsGames.taxiLaunchBtn}",
                        icon = Icons.Default.LocalTaxi,
                        onClick = { viewModel.recordTaxiBooking(quote, origin, destination, hasChildSeat) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.taxiBookings.isNotEmpty()) {
                Text(strings.toolsGames.taxiHistoryTitle, style = MaterialTheme.typography.titleSmall)
                state.taxiBookings.take(4).forEach { b ->
                    LiquidGlassCard(cornerRadius = 18.dp) {
                        Text(
                            strings.extra.modalTaxiHistoryRowFmt.format(b.provider, b.origin, b.destination, b.estimatedFareJpy),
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
