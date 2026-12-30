package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.formatGrouped
import com.example.domain.BudgetCategorySegment
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.drawBackdrop
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Water that stands for something else: how much was spent on what, and where on the map things are.

/** What has been spent, as water in standing glasses: the fullest one is what most of it went to. */
@Composable
internal fun WaterLevels(segments: List<BudgetCategorySegment>, modifier: Modifier = Modifier) {
    val most = segments.maxOf { it.ratio }.coerceAtLeast(0.01f)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        segments.forEachIndexed { i, part ->
            key(part.label) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Room for the wall of the glass above the highest water.
                    StandingGlass(part.ratio / most * 0.88f, Color(part.colorHex), i)
                    Text("${(part.ratio * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(part.label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "¥${part.amount.formatGrouped()}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
            }
        }
    }
}

/** A tube of [GlassTube] that stands upright. The water runs in from below, a little too far, and settles. */
@Composable
private fun StandingGlass(level: Float, color: Color, place: Int) {
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val turn = rememberTurn(3400 + 260 * place)
    val filled = remember { Animatable(0f, 0.001f) }
    LaunchedEffect(level) {
        if (filled.value == 0f) delay(90L * place)
        filled.animateTo(level, spring(0.58f, 46f, 0.001f))
    }
    val sway = LocalScrollSway.current
    Box(
        Modifier.width(44.dp).height(118.dp).movesAlone().drawWithCache {
            val shader = RuntimeShader(VESSEL)
            shader.setFloatUniform("size", size.height, size.width)
            shader.setFloatUniform("wide", size.width)
            shader.setFloatUniform("ring", 0f)
            shader.setFloatUniform("dark", if (dark) 1f else 0f)
            shader.setFloatUniform("hue", color.red, color.green, color.blue)
            onDrawBehind {
                val now = (filled.value + 0.05f * sway()).coerceIn(0f, 0.97f)
                val away = light() * 0.017453292f
                shader.setFloatUniform("filled", if (level <= 0f) 0f else now)
                shader.setFloatUniform("turn", if (level > 0f) turn() * 6.2831855f else 0f)
                // Its own up is to our right.
                shader.setFloatUniform("light", -sin(away), cos(away))
                withTransform({
                    translate(0f, size.height)
                    rotate(-90f, Offset.Zero)
                }) { drawRect(ShaderBrush(shader.asComposeShader()), Offset.Zero, Size(size.height, size.width)) }
            }
        }
    )
}

/** A drop of water that lies on [map] with its tip at [at] and shows, bent and larger, what is below it. */
@Composable
internal fun MapDrop(at: () -> Offset, color: Color, map: Backdrop, place: Int = 0, large: Boolean = false) {
    val fallen = remember { Animatable(0f, 0.001f) }
    LaunchedEffect(Unit) {
        delay(120L + 70L * place)
        fallen.animateTo(1f, spring(0.46f, 210f, 0.001f))
    }
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val radius = if (large) 15.dp else 12.dp
    val room = 10.dp
    Box(
        Modifier.gliding {
            val r = radius.toPx()
            val by = room.toPx()
            val tip = at()
            Rect(tip.x - r - by, tip.y - r * 2.75f - by, tip.x + r + by, tip.y + by)
        }.drawBackdrop(
            backdrop = map,
            shape = { RectangleShape },
            effects = {
                val t = fallen.value
                val r = radius.toPx() * t.coerceAtLeast(0.02f)
                val tip = Offset(padding + size.width / 2f, padding + size.height - room.toPx())
                // Coming down it is long, and when it lands it is flat for a moment.
                val body = tip - Offset(0f, radius.toPx() * (1.75f + 1.6f * (1f - t)))
                val point = radius.toPx() * 0.16f
                goo(
                    a = Rect(body.x - r, body.y - r * (2f - t).coerceIn(0.8f, 1.2f), body.x + r, body.y + r * (2f - t).coerceIn(0.8f, 1.2f)), ra = r,
                    b = Rect(tip - Offset(0f, point), point), rb = point,
                    neck = radius.toPx() * 2.6f * t.coerceIn(0f, 1f),
                    reach = r * 0.85f, amount = r * 1.1f, light = light(), shine = if (dark) 0.75f else 1f, line = 1.6.dp.toPx(),
                    shade = 0.42f, shadeReach = 9.dp.toPx(), solid = (t * 5f).coerceIn(0f, 1f), tint = color.copy(alpha = 0.58f)
                )
            },
            highlight = null,
            shadow = null
        )
    )
}

/** Glass that lies on the [map] itself and bends its streets, not the wallpaper far behind it. */
@Composable
internal fun GlassOnMap(map: StageLayer?, content: @Composable () -> Unit) {
    if (map == null) return content()
    CompositionLocalProvider(
        LocalGlassBackdrop provides map, LocalOnMap provides true, LocalInGlass provides false, LocalInOverlay provides false,
        LocalWallpaperLight provides null, LocalFrost provides null, content = content
    )
}
