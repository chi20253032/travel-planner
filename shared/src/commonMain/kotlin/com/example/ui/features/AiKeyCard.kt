package com.example.ui.features

import com.example.core.uikit.SecretKeys
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.PlainErrors
import com.example.core.i18n.SaidText as Text
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard
import com.example.service.AI_KEY_PAGE
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

/** On a computer: where the key for the AI comes from, and the place to put it. */
@Composable
fun AiKeyCard(controller: TravelPlannerController, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LiquidGlassCard(cornerRadius = 26.dp, strong = true, modifier = modifier.testTag("ai_key_card")) {
        ExpressiveSectionHeader(title = "パソコンでAIを使う準備", subtitle = "はじめの1回だけです", emoji = "sparkles")
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. Googleのページで「APIキーを作成」を押し、できた鍵をコピーします", style = MaterialTheme.typography.bodyMedium)
            ExpressiveTonalButton(
                text = "Googleのページを開く",
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                onClick = { platformOpenExternalUrl(AI_KEY_PAGE) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("ai_key_page")
            )
            Text("2. ここに貼りつけます", style = MaterialTheme.typography.bodyMedium)
            ExpressiveGlassTextField(
                value = key,
                onValueChange = { key = it; problem = null },
                keyboardOptions = SecretKeys,
                label = { Text("AIの鍵") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("ai_key_field")
            )
            problem?.let {
                Text(PlainErrors.plain(it, LocalAppStrings.current.language), style = MaterialTheme.typography.bodySmall, color = LocalLiquidGlassTokens.current.dangerColor)
            }
            ExpressiveGradientButton(
                text = if (busy) "確かめています" else "確かめて使う",
                icon = Icons.Default.Check,
                enabled = key.isNotBlank() && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        problem = controller.keepAiKey(key)
                        busy = false
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("ai_key_save")
            )
            Text(
                "鍵はこのパソコンの中だけにしまいます。家族との共有やバックアップには入りません",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** In the settings of the AI, once there is a key. */
@Composable
fun AiKeyKeptRow(controller: TravelPlannerController) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("AIの鍵が入っています", modifier = Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium)
        ExpressiveTonalButton(text = "鍵を消す", onClick = controller::forgetAiKey, modifier = Modifier.testTag("ai_key_forget"))
    }
}
