package com.example.ui.features

import android.speech.tts.TextToSpeech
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
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.bcp47Locale
import com.example.service.OfficialTravelApisService
import com.example.service.WikipediaSummary
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun WikipediaAudioGuideModal(
    viewModel: TravelViewModel,
    onOpenBrowser: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember {
        mutableStateOf(
            state.activePlan?.destinations
                ?.split("・", " ", "　", ",", "/")
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: strings.extra.modalWikiDefaultQuery
        )
    }
    var summary by remember { mutableStateOf<WikipediaSummary?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(context) {
        var disposed = false
        var localEngine: TextToSpeech? = null
        runCatching {
            localEngine = TextToSpeech(context.applicationContext) { status ->
                if (!disposed && status == TextToSpeech.SUCCESS) {
                    runCatching { localEngine?.language = strings.bcp47Locale() }
                    ttsReady = true
                }
            }
            ttsEngine = localEngine
        }
        onDispose {
            disposed = true
            ttsReady = false
            searchJob?.cancel()
            runCatching {
                localEngine?.stop()
                localEngine?.shutdown()
            }
            if (ttsEngine === localEngine) ttsEngine = null
        }
    }

    LaunchedEffect(strings.language, ttsReady) {
        if (ttsReady) {
            runCatching { ttsEngine?.language = strings.bcp47Locale() }
        }
    }

    fun fetchWiki(q: String) {
        val trimmed = q.trim()
        if (trimmed.isBlank()) {
            viewModel.showToast(strings.toolsGames.wikiQueryHint)
            return
        }
        searchJob?.cancel()
        searchJob = scope.launch {
            loading = true
            errorMsg = null
            OfficialTravelApisService.fetchWikipediaSummary(trimmed, strings.language)
                .onSuccess { summary = it }
                .onFailure { errorMsg = it.localizedMessage }
            loading = false
        }
    }

    LaunchedEffect(strings.language) {
        if (query.isNotBlank()) {
            fetchWiki(query)
        }
    }

    ExpressiveDialogShell(
        title = strings.toolsGames.wikiTitle,
        subtitle = strings.toolsGames.wikiSub,
        emoji = "headphones",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 570.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(strings.toolsGames.wikiQueryHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wiki_query_input")
                )
                ExpressiveGradientButton(
                    text = strings.toolsGames.wikiSearchBtn,
                    icon = Icons.Default.Search,
                    onClick = { fetchWiki(query) },
                    modifier = Modifier.testTag("wiki_search_button")
                )
            }

            if (loading) {
                ExpressiveLoadingPulse(strings.toolsGames.wikiLoading)
            }
            errorMsg?.let {
                LiquidGlassCard(cornerRadius = 20.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CustomGlyphIcon(glyph = "warn_amber", size = 18.dp, contentDescription = strings.services.syncErrorShort)
                        Text(
                            it,
                            color = tokens.dangerColor,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            summary?.let { wiki ->
                LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                    Text(wiki.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(wiki.extract, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Text("${strings.extra.modalWikiSpeechRateLabel}: ${"%.1f".format(speechRate)}x", style = MaterialTheme.typography.labelMedium)
                    Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.6f..1.6f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGradientButton(
                            text = strings.toolsGames.wikiSpeakBtn,
                            icon = Icons.Default.RecordVoiceOver,
                            onClick = {
                                val currentTts = ttsEngine
                                if (ttsReady && currentTts != null) {
                                    runCatching {
                                        currentTts.language = strings.bcp47Locale()
                                        currentTts.setSpeechRate(speechRate)
                                        currentTts.speak("${wiki.title}. ${wiki.extract}", TextToSpeech.QUEUE_FLUSH, null, "wiki_tour")
                                        AppHapticsManager.play(context, HapticPattern.SUCCESS)
                                    }.onFailure {
                                        AppHapticsManager.play(context, HapticPattern.WARNING)
                                        viewModel.showToast(strings.services.syncErrorShort)
                                    }
                                } else {
                                    viewModel.showToast(strings.toolsGames.wikiLoading)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wiki_tts_play_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.toolsGames.wikiStopSpeakBtn,
                            icon = Icons.Default.Stop,
                            tint = tokens.dangerColor,
                            onClick = { runCatching { ttsEngine?.stop() } },
                            modifier = Modifier.testTag("wiki_tts_stop_button")
                        )
                    }
                    if (wiki.pageUrl.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        ExpressiveTonalButton(
                            text = strings.extra.modalWikiOpenBrowserBtn,
                            icon = Icons.Default.OpenInBrowser,
                            onClick = { onOpenBrowser(wiki.title, wiki.pageUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wiki_open_browser_button")
                        )
                    }
                }
            }
        }
    }
}
