package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveShapeMedallion
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.service.DeviceTelemetryAndAstronomyEngine
import com.example.service.MoonAndSkyReport
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.launch

@Composable
fun TelemetryAstronomyModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val userLoc by viewModel.userLocation.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var telemetry by remember { mutableStateOf(DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context)) }
    var skyReport by remember { mutableStateOf<MoonAndSkyReport?>(null) }

    LaunchedEffect(userLoc.latitude, userLoc.longitude) {
        skyReport = DeviceTelemetryAndAstronomyEngine.fetchSkyReport(userLoc.latitude, userLoc.longitude)
    }

    ExpressiveDialogShell(
        title = "実機OS診断＆天体・月齢モニター",
        subtitle = "ハードウェア実数値＋ユリウス日計算＋Open-Meteo天体予報",
        emoji = "telescope",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 570.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveCircularWavyProgress(
                            progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f),
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        CustomGlyphIcon(glyph = "device", size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("端末ハードウェア実測", style = MaterialTheme.typography.titleMedium)
                    }
                    ExpressiveBadgeChip("実測値", selected = true)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "バッテリー: ${telemetry.batteryPercent}% ${if (telemetry.isCharging) "(充電中)" else ""} ｜ 電池温度 ${"%.1f".format(telemetry.batteryTempCelsius)}°C",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                ExpressiveWaveProgressBar(progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f), height = 12.dp)
                Spacer(Modifier.height(8.dp))
                Text("通信状態: ${telemetry.networkLabel} (${"%.1f".format(telemetry.networkDownstreamMbps)} Mbps)", style = MaterialTheme.typography.bodySmall)
                Text("JVMヒープ: ${"%.1f".format(telemetry.jvmUsedMb)} / ${"%.0f".format(telemetry.jvmMaxMb)} MB ｜ Native: ${"%.1f".format(telemetry.nativeHeapMb)} MB", style = MaterialTheme.typography.bodySmall)
                Text("内蔵ストレージ空き: ${"%.2f".format(telemetry.internalFreeGb)} GB", style = MaterialTheme.typography.bodySmall)
                Text("アプリ通信量: 受信 ${"%.2f".format(telemetry.rxTotalMb)} MB / 送信 ${"%.2f".format(telemetry.txTotalMb)} MB", style = MaterialTheme.typography.bodySmall)
            }

            skyReport?.let { sky ->
                LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        ExpressiveShapeMedallion(
                            emoji = sky.phaseEmoji,
                            polygon = MaterialShapes.Sunny,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("今夜の星空・月齢＆日照レポート", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("月齢: ${"%.1f".format(sky.moonAgeDays)}日 (${sky.phaseName}) ｜ 輝面率 ${sky.illuminationPercent}%", style = MaterialTheme.typography.bodyMedium)
                    Text("日の出: ${sky.sunriseTime} ｜ 日の入: ${sky.sunsetTime}", style = MaterialTheme.typography.bodySmall)
                    Text("雲量: ${sky.cloudCoverPercent?.let { "$it%" } ?: "圏外"} ｜ 星空適性: ${sky.stargazingScore}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            ExpressiveTonalButton(
                text = "実機メトリクス＆天体データを再計測",
                icon = Icons.Default.Refresh,
                onClick = {
                    telemetry = DeviceTelemetryAndAstronomyEngine.collectDeviceTelemetry(context)
                    scope.launch {
                        skyReport = DeviceTelemetryAndAstronomyEngine.fetchSkyReport(userLoc.latitude, userLoc.longitude)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
