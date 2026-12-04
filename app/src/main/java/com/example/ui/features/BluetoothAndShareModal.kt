package com.example.ui.features

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.service.BluetoothTravelSyncManager
import com.example.service.BtSyncStatus
import com.example.service.CloudShareCodeManager
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BluetoothAndShareModal(
    viewModel: TravelViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val btManager = remember { BluetoothTravelSyncManager(context.applicationContext) }
    val peers by btManager.peers.collectAsStateWithLifecycle()
    val btStatus by btManager.status.collectAsStateWithLifecycle()

    LaunchedEffect(strings.language) {
        btManager.setLanguage(strings.language)
    }

    DisposableEffect(Unit) {
        onDispose { btManager.release() }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            btManager.loadBondedDevicesAndScan()
        } else {
            viewModel.showToast(strings.extra.modalBtPermissionMissing)
        }
    }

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

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
            if (bundles.isEmpty()) {
                viewModel.showToast(strings.modals.btToastSelectOnePlan)
                return@launch
            }
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(CloudShareCodeManager.exportMultiToJson(bundles))
                }
                viewModel.showToast(strings.extra.webSavedToast)
            }.onFailure { viewModel.showToast(it.localizedMessage ?: strings.services.syncErrorShort) }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error(strings.extra.shareErrDecodeFail)
                CloudShareCodeManager.importAnyFromJson(text, strings.language).onSuccess {
                    viewModel.importPortableBundles(it)
                }.onFailure {
                    viewModel.showToast(it.localizedMessage ?: strings.extra.shareErrBadJson)
                }
            }.onFailure {
                viewModel.showToast(it.localizedMessage ?: strings.services.syncErrorShort)
            }
        }
    }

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
                        text = strings.extra.modalBtSelectedPlansFmt.format(selectedPlanIds.size),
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
                        ExpressiveBadgeChip(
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
                            .clip(RoundedCornerShape(14.dp))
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
                    onClick = { viewModel.syncSelectedPlansNow(selectedPlanIds.toList()) },
                    modifier = Modifier.fillMaxWidth().testTag("sync_selected_plans_button")
                )
            }

            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "bluetooth", size = 20.dp)
                    Text(strings.modals.btTabNearby, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                val statusText = when (val s = btStatus) {
                    BtSyncStatus.Idle -> strings.modals.btBundleReadyFmt.format(selectedPlanIds.size)
                    BtSyncStatus.Scanning -> strings.modals.btScanningLabel
                    BtSyncStatus.HostingServer -> strings.modals.btOpenAdvertiseBtn
                    is BtSyncStatus.Transferring -> "${s.peerName} — ${strings.services.syncInProgress}"
                    is BtSyncStatus.Success -> s.message
                    is BtSyncStatus.Error -> s.message
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (btStatus is BtSyncStatus.Error) tokens.dangerColor else MaterialTheme.colorScheme.primary
                )

                if (btStatus is BtSyncStatus.Success) {
                    val payload = (btStatus as BtSyncStatus.Success).receivedPayload
                    if (!payload.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        ExpressiveGradientButton(
                            text = strings.extra.modalBtImportBtn,
                            onClick = {
                                CloudShareCodeManager.decodeAnyFromShareString(payload, strings.language)
                                    .onSuccess { viewModel.importPortableBundles(it) }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: strings.extra.shareErrDecodeFail) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtScanBtn,
                        icon = Icons.Default.Bluetooth,
                        onClick = {
                            if (btManager.hasBluetoothPermissions()) {
                                btManager.loadBondedDevicesAndScan()
                            } else {
                                btPermLauncher.launch(btManager.requiredPermissions())
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtListenBtn,
                        onClick = {
                            scope.launch { btManager.listenForIncomingPayload() }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (peers.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.extra.modalBtNoPeers,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                peers.forEach { peer ->
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${peer.name}${if (peer.isBonded) " (${strings.extra.modalBtBondedChip})" else ""}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(peer.address, style = MaterialTheme.typography.bodySmall)
                        }
                        ExpressiveBadgeChip("${strings.extra.modalBtSendChip} (${selectedPlanIds.size})", selected = true, onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                val payload = CloudShareCodeManager.encodeMultiToShareString(bundles)
                                btManager.sendPayloadToPeer(peer.address, peer.name, payload)
                            }
                        })
                    }
                }
            }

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
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                isCloudBusy = true
                                CloudShareCodeManager.uploadMultiToCloudRelay(bundles, strings.language)
                                    .onSuccess { url ->
                                        uploadedRelayUrl = url
                                        ClipboardUtils.copyText(context, "Cloud Shiori URL", url)
                                        viewModel.showToast(strings.modals.btToastCopiedCode)
                                    }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: strings.services.syncErrorShort) }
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
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                val code = CloudShareCodeManager.encodeMultiToShareString(bundles)
                                ClipboardUtils.copyText(context, "SHIORI_SHARE", code)
                                viewModel.showToast(strings.modals.btToastCopiedCode)
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtExportMarkdownBtn,
                        icon = Icons.Default.Share,
                        onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast(strings.modals.btToastSelectOnePlan)
                                    return@launch
                                }
                                val md = CloudShareCodeManager.exportMultiToMarkdown(bundles, strings.language)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, md)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, strings.modals.btShareTextBtn)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    viewModel.showToast(strings.services.syncErrorShort)
                                }
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtExportJsonBtn,
                        icon = Icons.Default.FileUpload,
                        onClick = {
                            if (selectedPlanIds.isEmpty()) {
                                viewModel.showToast(strings.modals.btToastSelectOnePlan)
                            } else {
                                saveJsonLauncher.launch("family_shiori_backup.json")
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = strings.extra.modalBtImportBtn,
                        icon = Icons.Default.FileDownload,
                        onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/plain")) }
                    )
                }

                uploadedRelayUrl?.let { url ->
                    Spacer(Modifier.height(8.dp))
                    ExpressiveBadgeChip(url, color = tokens.successColor, selected = true)
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = importCodeInput,
                    onValueChange = { importCodeInput = it },
                    label = { Text(strings.extra.modalBtImportHint) },
                    shape = RoundedCornerShape(18.dp),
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
                            viewModel.redeemInviteCode(trimmed)
                            importCodeInput = ""
                        } else {
                            scope.launch {
                                isCloudBusy = true
                                CloudShareCodeManager.downloadAnyFromCloudRelay(trimmed, strings.language)
                                    .onSuccess {
                                        viewModel.importPortableBundles(it)
                                        importCodeInput = ""
                                    }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: strings.extra.shareErrDecodeFail) }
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
