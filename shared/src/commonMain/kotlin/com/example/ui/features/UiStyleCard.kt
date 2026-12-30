package com.example.ui.features

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import com.example.core.i18n.SaidText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.AuroraFlowBackground
import com.example.core.i18n.LocalAppLanguage
import com.example.core.platform.isWallpaperColorAvailable
import com.example.core.platform.platformClickableCursor
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.UiStyle
import com.example.data.prefs.UiStyleLayer
import com.example.data.prefs.WindowWeather
import com.example.ui.state.TravelPlannerController

/** Chooses the look: each style on its own, or any mix of them, with a live preview of every mix. */
@Composable
fun UiStyleCard(prefs: AppPreferencesState, controller: TravelPlannerController) {
    val style = UiStyle.fromCode(prefs.uiStyleCode)
    LiquidGlassCard(cornerRadius = 24.dp, strong = true, modifier = Modifier.testTag("ui_style_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomGlyphIcon(glyph = "sparkles", size = 20.dp)
            Text("UIスタイル", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "1つだけでも、組み合わせても使えます（最低1つはオン）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        UiStyleLayer.entries.forEach { layer ->
            SettingRow(layer.label, layer.description) {
                ExpressiveGlassSwitch(
                    checked = style.has(layer),
                    onCheckedChange = { controller.setUiStyle(style.toggled(layer)) },
                    enabled = !(style.has(layer) && style.toggled(layer) == style),
                    modifier = Modifier.testTag("ui_style_${layer.name.lowercase()}")
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        UiStylePreviews(style, prefs.flowingGradientsEnabled && !prefs.expLowPowerGlass, controller::setUiStyle)
        if (style.liquid && !style.m3e && !style.original) WindowWeatherChoice(prefs, controller)
        if (style.liquid) {
            Text(
                "Liquid Glass: AndroidLiquidGlass © Kyant（Apache License 2.0）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (isWallpaperColorAvailable) {
            Spacer(Modifier.height(8.dp))
            SettingRow("壁紙の色に合わせる", "スマホの壁紙から配色を作ります") {
                ExpressiveGlassSwitch(
                    checked = prefs.useDynamicColor,
                    onCheckedChange = { controller.setUseDynamicColor(it) },
                    modifier = Modifier.testTag("setting_dynamic_color")
                )
            }
        }
    }
}

/** Every look and every mix of them, side by side to choose from. */
@Composable
internal fun UiStylePreviews(style: UiStyle, flowing: Boolean, onStyle: (UiStyle) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UiStyle.ALL.forEach { option -> StylePreview(option, flowing, option == style) { onStyle(option) } }
    }
}

/** Which weather the window behind the glass shows. */
@Composable
private fun WindowWeatherChoice(prefs: AppPreferencesState, controller: TravelPlannerController) {
    val chosen = WindowWeather.fromCode(prefs.windowWeatherCode)
    Text("窓の外の天気", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    Text(
        if (chosen == WindowWeather.FOG) "くもったガラスは指でふけます。しばらくすると、またくもります" else "ガラスの後ろに、雨粒や雪、霜、夜の星が見えます",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
    ExpressiveSegmentedGroup(
        options = WindowWeather.entries.map { com.example.core.i18n.said(it.label) },
        selectedIndex = chosen.ordinal,
        onSelect = { controller.setWindowWeather(WindowWeather.entries[it]) },
        modifier = Modifier.testTag("setting_window_weather")
    )
}

@Composable
private fun SettingRow(title: String, subtitle: String, control: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        control()
    }
}

/** Real components drawn in [option], not a picture of them. */
@Composable
private fun StylePreview(option: UiStyle, flowing: Boolean, selected: Boolean, onClick: () -> Unit) {
    val tokens = LocalLiquidGlassTokens.current
    val name = UiStyleLayer.entries.filter { option.has(it) }.map { com.example.core.i18n.said(it.label) }.joinToString("＋")
    Column(
        modifier = Modifier
            .width(168.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .platformClickableCursor()
            .testTag("ui_style_option_${option.code}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val shape = MaterialTheme.shapes.large
        Box(
            Modifier
                .width(168.dp)
                .height(148.dp)
                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                .clip(shape)
        ) {
            FamilyTravelExpressiveTheme(
                themeId = tokens.themeId,
                isDark = tokens.isDark,
                oledBlack = tokens.isOled,
                fontScale = 0.85f,
                flowingGradientsEnabled = flowing,
                uiStyle = option,
                appLanguage = LocalAppLanguage.current
            ) {
                AuroraFlowBackground(Modifier.clearAndSetSemantics { }) {
                    LiquidGlassCard(Modifier.fillMaxWidth().padding(12.dp), contentPadding = PaddingValues(10.dp)) {
                        ExpressiveBadgeChip("2日目", selected = true)
                        Spacer(Modifier.height(8.dp))
                        ExpressiveGradientButton("出発", onClick = onClick, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
