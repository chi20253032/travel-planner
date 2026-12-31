package com.example.ui.features

import com.example.domain.asPlace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.text.KeyboardActions
import com.example.core.uikit.SearchKeys
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassSlider
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.PlainErrors
import com.example.domain.PlaceGuide
import com.example.core.platform.formatDecimal
import com.example.core.platform.platformPlayHaptic
import com.example.core.platform.rememberPlatformTtsPlayer
import com.example.service.SharedTravelApisService
import com.example.service.WikipediaSummary
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun WikipediaAudioGuideModal(
    controller: TravelPlannerController,
    onOpenBrowser: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    // The places of the trip themselves, not only the town.
    val places = remember(state.timeline) { PlaceGuide.places(state.timeline) }
    var query by remember {
        mutableStateOf(
            places.firstOrNull() ?: state.activePlan?.destinations.asPlace()
                .split("・", " ", "　", ",", "/")
                .firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: strings.extra.modalWikiDefaultQuery
        )
    }
    var summary by remember { mutableStateOf<WikipediaSummary?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var speechRate by remember { mutableFloatStateOf(1.0f) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val tts = rememberPlatformTtsPlayer(
        language = strings.language,
        onError = { controller.showToast(it) }
    )

    DisposableEffect(Unit) {
        onDispose { searchJob?.cancel() }
    }

    fun fetchWiki(q: String) {
        val trimmed = q.trim()
        if (trimmed.isBlank()) {
            controller.showToast(strings.toolsGames.wikiQueryHint)
            return
        }
        searchJob?.cancel()
        searchJob = scope.launch {
            loading = true
            errorMsg = null
            summary = null
            SharedTravelApisService.fetchWikipediaSummary(trimmed, strings.language)
                .onSuccess { summary = it }
                .onFailure { e ->
                    errorMsg = PlainErrors.plain(e.message ?: e::class.simpleName.orEmpty(), strings.language)
                }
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
                ExpressiveGlassTextField(
                    value = query,
                    onValueChange = { query = it },
                    keyboardOptions = SearchKeys,
                    keyboardActions = KeyboardActions(onSearch = { fetchWiki(query) }),
                    label = { Text(strings.toolsGames.wikiQueryHint) },
                    singleLine = true,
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

            if (places.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                places.forEach { place ->
                    ExpressiveTonalButton(text = place, onClick = {
                        query = place
                        tts.stop()
                        fetchWiki(place)
                    })
                }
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
                    Text("${strings.extra.modalWikiSpeechRateLabel}: ${speechRate.formatDecimal(1)}x", style = MaterialTheme.typography.labelMedium)
                    ExpressiveGlassSlider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.6f..1.6f)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGradientButton(
                            text = strings.toolsGames.wikiSpeakBtn,
                            icon = Icons.Default.RecordVoiceOver,
                            onClick = {
                                if (!tts.isReady) {
                                    controller.showToast(strings.toolsGames.wikiLoading)
                                } else if (tts.speak(PlaceGuide.aloud(wiki.title, wiki.extract), speechRate)) {
                                    platformPlayHaptic("SUCCESS")
                                } else {
                                    platformPlayHaptic("WARNING")
                                    controller.showToast(strings.services.syncErrorShort)
                                }
                            },
                            modifier = Modifier.testTag("wiki_tts_play_button")
                        )
                        ExpressiveTonalButton(
                            text = strings.toolsGames.wikiStopSpeakBtn,
                            icon = Icons.Default.Stop,
                            tint = tokens.dangerColor,
                            onClick = { tts.stop() },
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
