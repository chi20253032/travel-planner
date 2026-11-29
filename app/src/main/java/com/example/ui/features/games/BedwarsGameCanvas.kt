package com.example.ui.features.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun BedwarsGameCanvas(onBack: () -> Unit) {
    val context = LocalContext.current
    var playerX by remember { mutableFloatStateOf(0.15f) }
    var playerY by remember { mutableFloatStateOf(0.50f) }
    var enemyX by remember { mutableFloatStateOf(0.82f) }
    var enemyY by remember { mutableFloatStateOf(0.50f) }

    var playerHp by remember { mutableIntStateOf(100) }
    var enemyHp by remember { mutableIntStateOf(100) }
    var playerBedAlive by remember { mutableStateOf(true) }
    var enemyBedAlive by remember { mutableStateOf(true) }
    var irons by remember { mutableIntStateOf(8) }
    var emeralds by remember { mutableIntStateOf(0) }
    var blocksCount by remember { mutableIntStateOf(6) }
    var bedShieldTicks by remember { mutableIntStateOf(0) }
    var gameLog by remember { mutableStateOf("鉄とエメラルドを集めて敵の赤いベッドを破壊しよう！") }
    var victoryState by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(victoryState) {
        while (victoryState == null) {
            delay(300L)
            irons += 1
            if (bedShieldTicks > 0) bedShieldTicks -= 1
            if (abs(playerX - 0.5f) < 0.12f && abs(playerY - 0.5f) < 0.16f) {
                emeralds += 1
            }
            // Enemy chase & bed-raiding AI
            if (enemyHp > 0) {
                val dx = playerX - enemyX
                val dy = playerY - enemyY
                if (abs(dx) + abs(dy) < 0.35f) {
                    enemyX = (enemyX + dx * 0.12f).coerceIn(0.08f, 0.92f)
                    enemyY = (enemyY + dy * 0.12f).coerceIn(0.15f, 0.85f)
                    if (abs(dx) < 0.08f && abs(dy) < 0.12f) {
                        playerHp = (playerHp - 6).coerceAtLeast(0)
                    }
                } else if (playerBedAlive && playerX > 0.45f) {
                    enemyX = (enemyX - 0.025f).coerceAtLeast(0.08f)
                    enemyY = (enemyY + (0.50f - enemyY) * 0.15f).coerceIn(0.15f, 0.85f)
                    if (abs(enemyX - 0.08f) < 0.05f && bedShieldTicks == 0) {
                        playerBedAlive = false
                        gameLog = "注意: 敵が自陣の青いベッドを破壊しました！！"
                        AppHapticsManager.play(context, HapticPattern.WARNING)
                    }
                } else {
                    enemyX = (enemyX + (0.78f - enemyX) * 0.1f).coerceIn(0.08f, 0.92f)
                }
            }
            if (playerHp <= 0) {
                if (playerBedAlive) {
                    playerHp = 100
                    playerX = 0.15f
                    playerY = 0.50f
                    gameLog = "自陣ベッドでリスポーン！"
                } else {
                    victoryState = "敗北… 自陣ベッドが破壊された後に倒されました"
                    AppHapticsManager.play(context, HapticPattern.WARNING)
                }
            }
            if (!enemyBedAlive && enemyHp <= 0) {
                victoryState = "VICTORY! 敵のベッド破壊＆制圧完了！"
                AppHapticsManager.play(context, HapticPattern.CELEBRATE)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiquidGlassCard(cornerRadius = 22.dp, strong = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomGlyphIcon(glyph = "sword", size = 20.dp, contentDescription = "バトル")
                    Text("2D Hive Bedwars", style = MaterialTheme.typography.titleMedium)
                }
                ExpressiveBadgeChip("戻る", onClick = onBack, modifier = Modifier.testTag("bedwars_back_button"))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomGlyphIcon(glyph = "coin", size = 16.dp)
                Text(
                    "HP:$playerHp | 鉄:$irons | エメラルド:$emeralds | 防壁:$blocksCount",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(gameLog, style = MaterialTheme.typography.bodySmall)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0F172A))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E1B4B))))
                drawRect(Color(0xFF334155), Offset(size.width * 0.04f, size.height * 0.2f), Size(size.width * 0.22f, size.height * 0.6f))
                drawRect(Color(0xFF065F46), Offset(size.width * 0.40f, size.height * 0.25f), Size(size.width * 0.20f, size.height * 0.5f))
                drawRect(Color(0xFF334155), Offset(size.width * 0.74f, size.height * 0.2f), Size(size.width * 0.22f, size.height * 0.6f))
                drawRect(Color(0xFFE2E8F0).copy(alpha = 0.65f), Offset(size.width * 0.26f, size.height * 0.45f), Size(size.width * 0.48f, size.height * 0.10f))

                if (playerBedAlive) {
                    drawRect(Color(0xFF3B82F6), Offset(size.width * 0.07f, size.height * 0.43f), Size(28f, 20f))
                }
                if (enemyBedAlive) {
                    drawRect(Color(0xFFEF4444), Offset(size.width * 0.89f, size.height * 0.43f), Size(28f, 20f))
                }
                drawCircle(Color(0xFF10B981), radius = 14f, center = Offset(size.width * 0.50f, size.height * 0.50f))
                drawCircle(Color(0xFF38BDF8), radius = 16f, center = Offset(size.width * playerX, size.height * playerY))
                if (enemyHp > 0) {
                    drawCircle(Color(0xFFF43F5E), radius = 16f, center = Offset(size.width * enemyX, size.height * enemyY))
                }
            }

            victoryState?.let { msg ->
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        CustomGlyphIcon(
                            glyph = if (msg.startsWith("VICTORY")) "trophy" else "alert_red",
                            size = 36.dp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(msg, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveGradientButton(
                            text = "もう一度遊ぶ",
                            onClick = {
                                playerHp = 100; enemyHp = 100
                                playerBedAlive = true; enemyBedAlive = true
                                playerX = 0.15f; playerY = 0.50f
                                enemyX = 0.82f; enemyY = 0.50f
                                irons = 8; emeralds = 0; blocksCount = 6; bedShieldTicks = 0
                                victoryState = null
                                gameLog = "新マッチ開始！"
                            }
                        )
                    }
                }
            }
        }

        // Directional D-Pad Controls
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpressiveTonalButton(
                text = "左",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                onClick = { playerX = (playerX - 0.10f).coerceAtLeast(0.06f) },
                modifier = Modifier.weight(1f).testTag("bedwars_left")
            )
            ExpressiveTonalButton(
                text = "上",
                icon = Icons.Default.KeyboardArrowUp,
                onClick = { playerY = (playerY - 0.10f).coerceAtLeast(0.18f) },
                modifier = Modifier.weight(1f).testTag("bedwars_up")
            )
            ExpressiveTonalButton(
                text = "下",
                icon = Icons.Default.KeyboardArrowDown,
                onClick = { playerY = (playerY + 0.10f).coerceAtMost(0.82f) },
                modifier = Modifier.weight(1f).testTag("bedwars_down")
            )
            ExpressiveTonalButton(
                text = "右",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                onClick = { playerX = (playerX + 0.10f).coerceAtMost(0.94f) },
                modifier = Modifier.weight(1f).testTag("bedwars_right")
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGradientButton(
                text = "攻撃/ベッド破壊",
                onClick = {
                    if (abs(playerX - 0.89f) < 0.12f && enemyBedAlive) {
                        enemyBedAlive = false
                        gameLog = "敵の赤ベッドを破壊しました！！"
                        AppHapticsManager.play(context, HapticPattern.HEAVY)
                    } else if (abs(playerX - enemyX) < 0.15f && enemyHp > 0) {
                        enemyHp = (enemyHp - 35).coerceAtLeast(0)
                        gameLog = if (enemyHp == 0) "敵を撃破！ (ベッド状態: ${if (enemyBedAlive) "残存" else "破壊済"})" else "敵に35ダメージ！残HP:$enemyHp"
                        AppHapticsManager.play(context, if (enemyHp == 0) HapticPattern.SUCCESS else HapticPattern.HEAVY)
                    } else {
                        gameLog = "敵または赤ベッドに近づいて攻撃してください！"
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("bedwars_attack")
            )
            ExpressiveTonalButton(
                text = "防衛/回復",
                icon = Icons.Default.Shield,
                onClick = {
                    if (blocksCount >= 4 && playerBedAlive && bedShieldTicks == 0) {
                        blocksCount -= 4
                        bedShieldTicks = 15
                        gameLog = "ウールで自陣ベッドを防衛バリア展開！"
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else if (irons >= 10) {
                        irons -= 10
                        playerHp = (playerHp + 40).coerceAtMost(100)
                        blocksCount += 4
                        gameLog = "HP回復＆ウール補給！"
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else {
                        gameLog = "ウール4個または鉄10個が必要です"
                    }
                },
                modifier = Modifier.weight(1f).testTag("bedwars_defend")
            )
        }
    }
}
