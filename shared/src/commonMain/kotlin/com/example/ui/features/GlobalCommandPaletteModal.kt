package com.example.ui.features

import com.example.core.uikit.insetPanel
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.domain.GlobalSearchAction
import com.example.domain.GlobalSearchEngine
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.TravelPlannerController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalCommandPaletteModal(
    controller: TravelPlannerController,
    onNavigateTab: (MainTab) -> Unit,
    onOpenModal: (ModalFeature) -> Unit,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }

    val hits = remember(
        query,
        strings.language,
        state.plans,
        state.timeline,
        state.checklist,
        state.foodPlans,
        state.wishPlaces,
        state.members,
        state.stickyNotes,
        state.expenses,
        state.roomAllocations,
        state.prefs.savedShioriEditions
    ) {
        GlobalSearchEngine.search(
            query = query,
            plans = state.plans,
            timeline = state.timeline,
            checklist = state.checklist,
            foodPlans = state.foodPlans,
            wishPlaces = state.wishPlaces,
            members = state.members,
            stickyNotes = state.stickyNotes,
            expenses = state.expenses,
            savedShioris = state.prefs.savedShioriEditions,
            rooms = state.roomAllocations,
            language = strings.language
        )
    }

    ExpressiveDialogShell(
        title = strings.modals.cmdTitle,
        subtitle = strings.modals.cmdSub,
        emoji = "sparkles",
        onDismiss = onDismiss
    ) {
        ExpressiveGlassTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(strings.modals.cmdSearchHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    ExpressiveGlassIconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Clear, contentDescription = strings.modals.cmdSearchClear)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("command_palette_search_input")
        )

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                strings.extra.homeToolShioriLabel,
                strings.extra.homeToolAiCodeLabel,
                strings.itinerary.sortChronoBtn,
                strings.extra.homeToolCrowdLabel,
                strings.onboardingThemeTitle,
                strings.extra.searchTypeChecklist,
                strings.extra.webRoomsTitle
            ).forEach { quick ->
                ExpressiveBadgeChip(
                    text = quick,
                    selected = query == quick,
                    onClick = { query = if (query == quick) "" else quick }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "${strings.searchBadge} (${hits.size})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(6.dp))

        if (hits.isEmpty()) {
            ExpressiveEmptyState(
                glyph = "sparkles",
                title = strings.modals.cmdEmptyTitle,
                subtitle = strings.modals.cmdEmptySub,
                actionLabel = strings.modals.cmdSearchClear,
                onAction = { query = "" }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(hits, key = { it.id }) { hit ->
                    val hitShape = styleShape(20.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .insetPanel(hitShape, tokens.glassContainerStrong, border = tokens.glassBorderStart.copy(alpha = 0.45f), onClick = {
                                when (val act = hit.action) {
                                    is GlobalSearchAction.NavigateTab -> {
                                        val tab = MainTab.entries.find { it.route == act.route } ?: MainTab.HOME
                                        onNavigateTab(tab)
                                        onDismiss()
                                    }
                                    is GlobalSearchAction.SelectPlan -> {
                                        controller.selectPlan(act.planId)
                                        onNavigateTab(MainTab.HOME)
                                        onDismiss()
                                    }
                                    is GlobalSearchAction.OpenModalKey -> {
                                        when (act.modalKey) {
                                            "shiori_print" -> onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false))
                                            "shiori_ai" -> onOpenModal(ModalFeature.ShioriStudio(initialAiMode = true))
                                            "crowd_guardian" -> onOpenModal(ModalFeature.CrowdGuardian)
                                            "map" -> onOpenModal(ModalFeature.InteractiveMap)
                                            "new_trip" -> onOpenModal(ModalFeature.TripEditor(isEditExisting = false))
                                            "theme_settings" -> onOpenModal(ModalFeature.ThemeSettings)
                                            "bookings" -> onOpenModal(ModalFeature.Bookings)
                                            "earlier_trip" -> onOpenModal(ModalFeature.EarlierTrip)
                                            "rooms" -> onOpenModal(ModalFeature.RoomManager)
                                            "games" -> onOpenModal(ModalFeature.MiniGamesHub)
                                            "taxi" -> onOpenModal(ModalFeature.TaxiDispatch)
                                            "hud" -> onOpenModal(ModalFeature.DriverHud)
                                            "wiki" -> onOpenModal(ModalFeature.WikipediaAudioGuide)
                                            "astro" -> onOpenModal(ModalFeature.TelemetryAstronomy)
                                            "vr" -> onOpenModal(ModalFeature.VrPanorama)
                                            "share" -> onOpenModal(ModalFeature.BluetoothAndShare)
                                            "recap" -> onOpenModal(ModalFeature.TripRecap)
                                            "device_check" -> onOpenModal(ModalFeature.DeviceCheck)
                                            else -> onDismiss()
                                        }
                                    }
                                    is GlobalSearchAction.QuickCommand -> {
                                        when (act.commandId) {
                                            "sort_timeline" -> controller.autoSortTimelineChronologically()
                                            "rainy_reroute" -> controller.applyRainyDayReroute()
                                            "deduplicate" -> controller.deduplicateCurrentTrip()
                                            "sync_now" -> controller.syncNow()
                                        }
                                        onDismiss()
                                    }
                                }
                            })
                            .testTag("cmd_hit_${hit.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CustomGlyphIcon(glyph = hit.glyph, size = 22.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = hit.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        ExpressiveBadgeChip(text = hit.category)
                                    }
                                    if (hit.subtitle.isNotBlank()) Text(
                                        text = hit.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
