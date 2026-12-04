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
import com.example.core.i18n.LocalAppStrings
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class BedwarsLogKey {
    START,
    ENEMY_BROKE_BLUE,
    RESPAWN,
    ENEMY_BED_BROKEN,
    ENEMY_HIT,
    APPROACH_ENEMY,
    SHIELD_UP,
    REPAIRED,
    NEED_RESOURCES,
    RESET
}

@Composable
fun BedwarsGameCanvas(onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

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
    var turns by remember { mutableIntStateOf(1) }
    var logKey by remember { mutableStateOf(BedwarsLogKey.START) }
    // null = ongoing, true = Blue wins, false = Red wins
    var blueWon by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(blueWon) {
        while (blueWon == null) {
            delay(300L)
            irons += 1
            if (bedShieldTicks > 0) bedShieldTicks -= 1
            if (abs(playerX - 0.5f) < 0.12f && abs(playerY - 0.5f) < 0.16f) {
                emeralds += 1
            }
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
                        logKey = BedwarsLogKey.ENEMY_BROKE_BLUE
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
                    logKey = BedwarsLogKey.RESPAWN
                } else {
                    blueWon = false
                    AppHapticsManager.play(context, HapticPattern.WARNING)
                }
            }
            if (!enemyBedAlive && enemyHp <= 0) {
                blueWon = true
                AppHapticsManager.play(context, HapticPattern.CELEBRATE)
            }
        }
    }

    val gameLog = when (logKey) {
        BedwarsLogKey.START -> strings.extra.bedwarsMsgStart
        BedwarsLogKey.ENEMY_BROKE_BLUE -> strings.extra.bedwarsMsgAiAttackBreak
        BedwarsLogKey.RESPAWN -> strings.extra.bedwarsMsgAiAttackHit
        BedwarsLogKey.ENEMY_BED_BROKEN -> strings.extra.bedwarsMsgAttackWinFmt.format(turns)
        BedwarsLogKey.ENEMY_HIT -> "${strings.extra.bedwarsMsgAttackBlocked} (HP:$enemyHp)"
        BedwarsLogKey.APPROACH_ENEMY -> strings.extra.bedwarsMsgNoGoldAttack
        BedwarsLogKey.SHIELD_UP -> strings.extra.bedwarsMsgBuildOk
        BedwarsLogKey.REPAIRED -> strings.extra.bedwarsMsgRepairOk
        BedwarsLogKey.NEED_RESOURCES -> strings.extra.bedwarsMsgNoGoldBuild
        BedwarsLogKey.RESET -> strings.extra.bedwarsMsgReset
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
                    CustomGlyphIcon(glyph = "sword", size = 20.dp, contentDescription = strings.toolsGames.gameTabBedwars)
                    Text(strings.toolsGames.bedwarsTitle, style = MaterialTheme.typography.titleMedium)
                }
                ExpressiveBadgeChip(strings.back, onClick = onBack, modifier = Modifier.testTag("bedwars_back_button"))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomGlyphIcon(glyph = "coin", size = 16.dp)
                Text(
                    "HP:$playerHp | ${strings.extra.bedwarsGoldFmt.format(irons)} (+$emeralds) | $blocksCount",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${strings.toolsGames.bedwarsBlueBed}: ${if (playerBedAlive) strings.toolsGames.bedwarsAlive else strings.toolsGames.bedwarsBroken}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${strings.toolsGames.bedwarsRedBed}: ${if (enemyBedAlive) strings.toolsGames.bedwarsAlive else strings.toolsGames.bedwarsBroken}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                if (size.width <= 2f || size.height <= 2f) return@Canvas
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

            blueWon?.let { won ->
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        CustomGlyphIcon(
                            glyph = if (won) "trophy" else "alert_red",
                            size = 36.dp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (won) strings.extra.bedwarsPhaseWinBlue else strings.extra.bedwarsPhaseWinRed,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(10.dp))
                        ExpressiveGradientButton(
                            text = strings.toolsGames.bedwarsResetBtn,
                            onClick = {
                                playerHp = 100; enemyHp = 100
                                playerBedAlive = true; enemyBedAlive = true
                                playerX = 0.15f; playerY = 0.50f
                                enemyX = 0.82f; enemyY = 0.50f
                                irons = 8; emeralds = 0; blocksCount = 6; bedShieldTicks = 0
                                turns = 1
                                blueWon = null
                                logKey = BedwarsLogKey.RESET
                            }
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpressiveTonalButton(
                text = "←",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                onClick = { playerX = (playerX - 0.10f).coerceAtLeast(0.06f) },
                modifier = Modifier.weight(1f).testTag("bedwars_left")
            )
            ExpressiveTonalButton(
                text = "↑",
                icon = Icons.Default.KeyboardArrowUp,
                onClick = { playerY = (playerY - 0.10f).coerceAtLeast(0.18f) },
                modifier = Modifier.weight(1f).testTag("bedwars_up")
            )
            ExpressiveTonalButton(
                text = "↓",
                icon = Icons.Default.KeyboardArrowDown,
                onClick = { playerY = (playerY + 0.10f).coerceAtMost(0.82f) },
                modifier = Modifier.weight(1f).testTag("bedwars_down")
            )
            ExpressiveTonalButton(
                text = "→",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                onClick = { playerX = (playerX + 0.10f).coerceAtMost(0.94f) },
                modifier = Modifier.weight(1f).testTag("bedwars_right")
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressiveGradientButton(
                text = strings.toolsGames.bedwarsAttackBtn,
                onClick = {
                    turns += 1
                    if (abs(playerX - 0.89f) < 0.12f && enemyBedAlive) {
                        enemyBedAlive = false
                        logKey = BedwarsLogKey.ENEMY_BED_BROKEN
                        AppHapticsManager.play(context, HapticPattern.HEAVY)
                    } else if (abs(playerX - enemyX) < 0.15f && enemyHp > 0) {
                        enemyHp = (enemyHp - 35).coerceAtLeast(0)
                        logKey = BedwarsLogKey.ENEMY_HIT
                        AppHapticsManager.play(context, if (enemyHp == 0) HapticPattern.SUCCESS else HapticPattern.HEAVY)
                    } else {
                        logKey = BedwarsLogKey.APPROACH_ENEMY
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("bedwars_attack")
            )
            ExpressiveTonalButton(
                text = strings.toolsGames.bedwarsBuildBtn,
                icon = Icons.Default.Shield,
                onClick = {
                    turns += 1
                    if (blocksCount >= 4 && playerBedAlive && bedShieldTicks == 0) {
                        blocksCount -= 4
                        bedShieldTicks = 15
                        logKey = BedwarsLogKey.SHIELD_UP
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else if (irons >= 10) {
                        irons -= 10
                        playerHp = (playerHp + 40).coerceAtMost(100)
                        blocksCount += 4
                        logKey = BedwarsLogKey.REPAIRED
                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                    } else {
                        logKey = BedwarsLogKey.NEED_RESOURCES
                    }
                },
                modifier = Modifier.weight(1f).testTag("bedwars_defend")
            )
        }
    }
}
