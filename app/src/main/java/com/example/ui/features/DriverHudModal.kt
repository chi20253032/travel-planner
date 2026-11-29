package com.example.ui.features

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.service.LocationService
import com.example.service.OfficialTravelApisService
import com.example.ui.viewmodel.TravelViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DriverHudModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val context = LocalContext.current

    var destLat by remember { mutableStateOf<Double?>(null) }
    var destLon by remember { mutableStateOf<Double?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var disposed = false
        var localEngine: TextToSpeech? = null
        runCatching {
            localEngine = TextToSpeech(context.applicationContext) { status ->
                if (!disposed && status == TextToSpeech.SUCCESS) {
                    runCatching { localEngine?.language = Locale.JAPANESE }
                    ttsReady = true
                }
            }
            ttsEngine = localEngine
        }
        onDispose {
            disposed = true
            ttsReady = false
            runCatching {
                localEngine?.stop()
                localEngine?.shutdown()
            }
            if (ttsEngine === localEngine) ttsEngine = null
        }
    }

    LaunchedEffect(state.activePlan?.destinations) {
        val dest = state.activePlan?.destinations?.trim().orEmpty()
        if (dest.isNotBlank()) {
            OfficialTravelApisService.geocodePlaceNominatim(dest).onSuccess { (lat, lon) ->
                destLat = lat
                destLon = lon
            }
        }
    }

    val nextEvent = state.timeline.firstOrNull()
    val lat = destLat
    val lon = destLon
    val distKm = if (lat != null && lon != null) {
        LocationService.calculateDistanceKm(userLoc.latitude, userLoc.longitude, lat, lon)
    } else null
    val effectiveSpeedKmh = if (userLoc.isLiveGps && userLoc.speedKmh > 2f) userLoc.speedKmh else 0f
    val etaMin = if (distKm != null) {
        val refSpeed = if (effectiveSpeedKmh > 5f) effectiveSpeedKmh.toDouble() else 35.0
        ((distKm / refSpeed) * 60.0).roundToInt().coerceAtLeast(1)
    } else null

    ExpressiveDialogShell(
        title = "Android Auto 車載ドライバーHUD",
        subtitle = "100%リアルGPS速度・実距離ETA・音声ナビ案内",
        emoji = "travel_car",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF090D16))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("GPS実速度", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = if (userLoc.isLiveGps) "${effectiveSpeedKmh.roundToInt()} km/h" else "GPS未測位",
                            color = Color(0xFF38BDF8),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("目的地推定所要時間", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = etaMin?.let { "約 ${it}分" } ?: "-- 分",
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomGlyphIcon(glyph = "pin", size = 16.dp)
                    Text(
                        text = "現在地: ${userLoc.addressName}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomGlyphIcon(glyph = "bingo", size = 16.dp)
                    Text(
                        text = "目的地: ${state.activePlan?.destinations ?: "未設定"}" +
                            (distKm?.let { " (直線距離 ${"%.1f".format(it)} km)" } ?: ""),
                        color = Color(0xFFCBD5E1),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            LiquidGlassCard(cornerRadius = 22.dp) {
                Text("次の旅程ポイント", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = nextEvent?.let { "${it.time} ${it.activity}" } ?: "登録されている予定はありません",
                    style = MaterialTheme.typography.titleMedium
                )
                nextEvent?.note?.takeIf { it.isNotBlank() }?.let { noteText ->
                    Text(noteText, style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTonalButton(
                    text = "GPS更新",
                    icon = Icons.Default.MyLocation,
                    onClick = { viewModel.refreshLocation() }
                )
                ExpressiveTonalButton(
                    text = "音声案内 (TTS)",
                    icon = Icons.Default.RecordVoiceOver,
                    tint = tokens.successColor,
                    onClick = {
                        val destTitle = state.activePlan?.destinations ?: "目的地"
                        val speechText = buildString {
                            append("現在の場所は、${userLoc.addressName}です。")
                            if (distKm != null && etaMin != null) {
                                append("目的地、${destTitle}までは約${"%.1f".format(distKm)}キロ、所要時間はおよそ${etaMin}分です。")
                            }
                            nextEvent?.let { append("次の予定は${it.time}、${it.activity}です。安全運転でお出かけください。") }
                        }
                        val currentTts = ttsEngine
                        if (ttsReady && currentTts != null) {
                            runCatching {
                                currentTts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "driver_hud")
                            }.onFailure {
                                viewModel.showToast("音声案内を開始できませんでした")
                            }
                        } else {
                            viewModel.showToast("音声合成エンジン準備中: $speechText")
                        }
                    }
                )
            }

            ExpressiveGradientButton(
                text = "Googleマップ Turn-by-Turn 起動",
                icon = Icons.Default.Navigation,
                onClick = {
                    val q = Uri.encode(state.activePlan?.destinations ?: "箱根")
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$q")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            viewModel.showToast("地図・ナビアプリが見つかりませんでした")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
