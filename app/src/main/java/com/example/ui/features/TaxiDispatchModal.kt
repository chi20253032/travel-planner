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
    val context = LocalContext.current

    var origin by remember { mutableStateOf(userLoc.addressName.ifBlank { "現在地" }) }
    var destination by remember { mutableStateOf(state.activePlan?.destinations ?: "ホテル・目的地") }
    var distanceText by remember { mutableStateOf("4.5") }
    var hasChildSeat by remember { mutableStateOf(true) }

    val quotes = remember(origin, destination, distanceText, hasChildSeat) {
        TaxiDispatchService.buildQuotes(
            context = context,
            origin = origin,
            destination = destination,
            distanceKm = distanceText.toDoubleOrNull() ?: 4.5,
            hasChildSeat = hasChildSeat
        )
    }

    ExpressiveDialogShell(
        title = "タクシー配車＆料金比較ハブ",
        subtitle = "GO / Uber / DiDi / Waymo 実アプリ＆公式Web連携",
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
                    label = { Text("乗車地") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("降車地") },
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
                    label = { Text("想定距離 (km)") },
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
                    Text("チャイルドシート", style = MaterialTheme.typography.labelMedium)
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
                                    text = if (quote.isAppInstalled) "アプリ導入済" else "Web起動",
                                    color = if (quote.isAppInstalled) tokens.successColor else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(quote.vehicleType, style = MaterialTheme.typography.bodySmall)
                            Text("目安 ${quote.estimatedMinutes}分 ｜ ${quote.areaNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "約 ¥${"%,d".format(quote.estimatedFareJpy)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ExpressiveGradientButton(
                        text = "${quote.providerId} で配車する",
                        icon = Icons.Default.LocalTaxi,
                        onClick = { viewModel.recordTaxiBooking(quote, origin, destination, hasChildSeat) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.taxiBookings.isNotEmpty()) {
                Text("配車履歴", style = MaterialTheme.typography.titleSmall)
                state.taxiBookings.take(4).forEach { b ->
                    LiquidGlassCard(cornerRadius = 18.dp) {
                        Text("${b.provider}: ${b.origin} → ${b.destination} (約¥${"%,d".format(b.estimatedFareJpy)})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
