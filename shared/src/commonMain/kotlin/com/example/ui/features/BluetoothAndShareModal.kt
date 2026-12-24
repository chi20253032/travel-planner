package com.example.ui.features

import com.example.core.designsystem.styleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.PlatformBluetoothSyncSection
import com.example.core.platform.fmt
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformShareMarkdownText
import com.example.core.platform.rememberPlatformJsonExporter
import com.example.core.platform.rememberPlatformJsonImporter
import com.example.service.CloudShareCodeManager
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BluetoothAndShareModal(
    controller: TravelPlannerController,
    onDismiss: () -> Unit
) {
    val state by controller.uiState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val selectedPlanIds = remember { mutableStateListOf<Int>() }
    LaunchedEffect(state.plans, state.activePlan?.id) {
        if (selectedPlanIds.isEmpty()) {
            val defaultId = state.activePlan?.id ?: state.plans.firstOrNull()?.id
            if (defaultId != null) selectedPlanIds.add(defaultId)
        } else {
            val validIds = state.plans.map { it.id }.toSet()
            selectedPlanIds.removeAll { it !in validIds }
            if (selectedPlanIds.isEmpty()) {
                state.plans.firstOrNull()?.id?.let { selectedPlanIds.add(it) }
            }
        }
    }

    var importCodeInput by remember { mutableStateOf("") }
    var uploadedRelayUrl by remember { mutableStateOf<String?>(null) }
    var isCloudBusy by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberPlatformJsonExporter { ok, err ->
        if (ok) {
            controller.showToast(strings.extra.webSavedToast)
        } else {
            controller.showToast(err ?: strings.services.syncErrorShort)
        }
    }

    val importJsonLauncher = rememberPlatformJsonImporter(
        onLoaded = { text ->
            CloudShareCodeManager.importAnyFromJson(text, strings.language).onSuccess {
                controller.importPortableBundles(it)
            }.onFailure {
                controller.showToast(it.message ?: strings.extra.shareErrBadJson)
            }
        },
        onError = { msg ->
            controller.showToast(msg.ifBlank { strings.services.syncErrorShort })
        }
    )

    ExpressiveDialogShell(
        title = strings.modals.btTitle,
        subtitle = strings.modals.btSub,
        emoji = "sync",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.extra.modalBtSelectedPlansFmt.fmt(selectedPlanIds.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpressiveBadgeChip(
                            text = strings.modals.btSelectAll,
                            selected = selectedPlanIds.size == state.plans.size && state.plans.isNotEmpty(),
                            onClick = {
                                selectedPlanIds.clear()
                                selectedPlanIds.addAll(state.plans.map { it.id })
                            },
                            modifier = Modifier.testTag("select_all_share_plans")
                        )
                        ExpressiveActionChip(
                            text = strings.modals.btSelectNone,
                            onClick = {
                                selectedPlanIds.clear()
                                state.activePlan?.id?.let { selectedPlanIds.add(it) }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                state.plans.forEach { plan ->
                    val checked = selectedPlanIds.contains(plan.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(styleShape(14.dp))
                            .background(
                                if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
                            )
                            .clickable {
                                if (checked) selectedPlanIds.remove(plan.id) else selectedPlanIds.add(plan.id)
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("share_plan_checkbox_${plan.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = strings.modals.btSelectPlansLabel,
                            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.title, style = MaterialTheme.typography.titleSmall)
                            Text("${plan.destinations} (${plan.days})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                ExpressiveGradientButton(
                    text = strings.modals.btSendSelectedPlansBtn,
                    icon = Icons.Default.CloudSync,
                    enabled = selectedPlanIds.isNotEmpty(),
                    onClick = { controller.syncSelectedPlansNow(selectedPlanIds.toList()) },
                    modifier = Modifier.fillMaxWidth().testTag("sync_selected_plans_button")
                )
            }

            PlatformBluetoothSyncSection(
                controller = controller,
                selectedPlanIds = selectedPlanIds.toList()
            )

            LiquidGlassCard(cornerRadius = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "weather_cloud", size = 20.dp)
                    Text(strings.modals.btCodeMultiTitle, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = if (isCloudBusy) strings.collab.cloudCommunicating else "${strings.modals.btTabCode} (${selectedPlanIds.size})",
                        icon = Icons.Default.CloudUpload,
                        enabled = !isCloudBusy && selectedPlanIds.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val bundles = controller.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    controller.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                isCloudBusy = true
                                CloudShareCodeManager.uploadMultiToCloudRelay(bundles, strings.language)
                                    .onSuccess { url ->
                                        uploadedRelayUrl = url
                                        platformCopyToClipboard("Cloud Shiori URL", url)
                                        controller.showToast(strings.modals.btToastCopiedCode)
                                    }
                                    .onFailure { controller.showToast(it.message ?: strings.services.syncErrorShort) }
                                isCloudBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveTonalButton(
                        text = strings.modals.btCopyMultiBtn,
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            scope.launch {
                                val bundles = controller.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    controller.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                val code = CloudShareCodeManager.encodeMultiToShareString(bundles)
                                platformCopyToClipboard("SHIORI_SHARE", code)
                                controller.showToast(strings.modals.btToastCopiedCode)
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtExportMarkdownBtn,
                        icon = Icons.Default.Share,
                        onClick = {
                            scope.launch {
                                val bundles = controller.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    controller.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                val md = CloudShareCodeManager.exportMultiToMarkdown(bundles, strings.language)
                                platformShareMarkdownText(
                                    title = strings.modals.btShareTextBtn,
                                    markdown = md,
                                    chooserTitle = strings.modals.btShareTextBtn,
                                    onDone = {},
                                    onError = { controller.showToast(strings.services.syncErrorShort) }
                                )
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtExportJsonBtn,
                        icon = Icons.Default.FileUpload,
                        onClick = {
                            if (selectedPlanIds.isEmpty()) {
                                controller.showToast(strings.modals.btToastSelectOnePlan)
                            } else {
                                scope.launch {
                                    val bundles = controller.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                    if (bundles.isEmpty()) {
                                        controller.showToast(strings.modals.btToastSelectOnePlan)
                                    } else {
                                        val jsonText = CloudShareCodeManager.exportMultiToJson(bundles)
                                        exportJsonLauncher("family_shiori_backup.json", jsonText)
                                    }
                                }
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtImportBtn,
                        icon = Icons.Default.FileDownload,
                        onClick = { importJsonLauncher() }
                    )
                }

                uploadedRelayUrl?.let { url ->
                    Spacer(Modifier.height(8.dp))
                    ExpressiveBadgeChip(url, color = tokens.successColor, selected = true)
                }

                Spacer(Modifier.height(10.dp))
                ExpressiveGlassTextField(
                    value = importCodeInput,
                    onValueChange = { importCodeInput = it },
                    label = { Text(strings.extra.modalBtImportHint) },
                    modifier = Modifier.fillMaxWidth().testTag("import_share_code_input")
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.modals.btImportHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ExpressiveGradientButton(
                    text = strings.modals.btImportBtn,
                    icon = Icons.Default.CloudDownload,
                    enabled = !isCloudBusy && importCodeInput.isNotBlank(),
                    onClick = {
                        val trimmed = importCodeInput.trim()
                        if (trimmed.uppercase().startsWith("FAM-")) {
                            controller.redeemInviteCode(trimmed)
                            importCodeInput = ""
                        } else {
                            scope.launch {
                                isCloudBusy = true
                                CloudShareCodeManager.downloadAnyFromCloudRelay(trimmed, strings.language)
                                    .onSuccess {
                                        controller.importPortableBundles(it)
                                        importCodeInput = ""
                                    }
                                    .onFailure { controller.showToast(it.message ?: strings.extra.shareErrDecodeFail) }
                                isCloudBusy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("import_share_code_button")
                )
            }
        }
    }
}
