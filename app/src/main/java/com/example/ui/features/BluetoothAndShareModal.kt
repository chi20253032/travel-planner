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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val btManager = remember { BluetoothTravelSyncManager(context.applicationContext) }
    val peers by btManager.peers.collectAsStateWithLifecycle()
    val btStatus by btManager.status.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { btManager.release() }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            btManager.loadBondedDevicesAndScan()
        } else {
            viewModel.showToast("Bluetooth権限が許可されませんでした")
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
                viewModel.showToast("共有できる旅行プランを選択してください")
                return@launch
            }
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(CloudShareCodeManager.exportMultiToJson(bundles))
                }
                viewModel.showToast("${bundles.size}件のプランをJSON保存しました")
            }.onFailure { viewModel.showToast("保存エラー: ${it.localizedMessage}") }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("ファイルを読み込めませんでした")
                CloudShareCodeManager.importAnyFromJson(text).onSuccess {
                    viewModel.importPortableBundles(it)
                }.onFailure {
                    viewModel.showToast("読込エラー: ${it.localizedMessage}")
                }
            }.onFailure {
                viewModel.showToast("ファイル読込エラー: ${it.localizedMessage}")
            }
        }
    }

    ExpressiveDialogShell(
        title = "Bluetooth＆複数プラン一括共有",
        subtitle = "複数プラン対応 (SHIORI_MULTI3) / paste.rs / Bluetooth RFCOMM / FAM同期",
        emoji = "sync",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 0. Multi-Plan Selector
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "共有するプランを選択 (${selectedPlanIds.size}/${state.plans.size}件)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpressiveBadgeChip(
                            text = "全選択",
                            selected = selectedPlanIds.size == state.plans.size && state.plans.isNotEmpty(),
                            onClick = {
                                selectedPlanIds.clear()
                                selectedPlanIds.addAll(state.plans.map { it.id })
                            },
                            modifier = Modifier.testTag("select_all_share_plans")
                        )
                        ExpressiveBadgeChip(
                            text = "現在の1件",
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
                            contentDescription = "共有選択",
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
                    text = "選択プランをFAM家族グループへ一括同期",
                    icon = Icons.Default.CloudSync,
                    enabled = selectedPlanIds.isNotEmpty(),
                    onClick = { viewModel.syncSelectedPlansNow(selectedPlanIds.toList()) },
                    modifier = Modifier.fillMaxWidth().testTag("sync_selected_plans_button")
                )
            }

            // 1. Real Bluetooth P2P Section
            LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "bluetooth", size = 20.dp)
                    Text("Bluetooth P2P (SPP / RFCOMM)", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                val statusText = when (val s = btStatus) {
                    BtSyncStatus.Idle -> "待機中（選択中の${selectedPlanIds.size}件を一括送信可能）"
                    BtSyncStatus.Scanning -> "周辺のBluetooth端末を実スキャン中..."
                    BtSyncStatus.HostingServer -> "RFCOMM受信サーバー待機中 (30秒タイムアウト)..."
                    is BtSyncStatus.Transferring -> "${s.peerName} へ送信中..."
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
                            text = "受信したしおりを取り込む",
                            onClick = {
                                CloudShareCodeManager.decodeAnyFromShareString(payload)
                                    .onSuccess { viewModel.importPortableBundles(it) }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: "解析エラー") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveTonalButton(
                        text = "端末をスキャン",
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
                        text = "受信待機",
                        onClick = {
                            scope.launch { btManager.listenForIncomingPayload() }
                        },
                        modifier = Modifier.weight(1f)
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
                            Text("${peer.name} ${if (peer.isBonded) "(ペア済)" else ""}", style = MaterialTheme.typography.titleSmall)
                            Text(peer.address, style = MaterialTheme.typography.bodySmall)
                        }
                        ExpressiveBadgeChip("送信(${selectedPlanIds.size}件)", selected = true, onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast("送信するプランを選択してください")
                                    return@launch
                                }
                                val payload = CloudShareCodeManager.encodeMultiToShareString(bundles)
                                btManager.sendPayloadToPeer(peer.address, peer.name, payload)
                            }
                        })
                    }
                }
            }

            // 2. Real Cloud Relay (paste.rs) + SHIORI3/SHIORI_MULTI3 Copy/Paste + SAF JSON
            LiquidGlassCard(cornerRadius = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomGlyphIcon(glyph = "weather_cloud", size = 20.dp)
                    Text("クラウド共有URL＆SHIORI共有コード", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = if (isCloudBusy) "通信中..." else "クラウドURL発行 (${selectedPlanIds.size}件)",
                        icon = Icons.Default.CloudUpload,
                        enabled = !isCloudBusy && selectedPlanIds.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast("共有できる旅行プランを選択してください")
                                    return@launch
                                }
                                isCloudBusy = true
                                CloudShareCodeManager.uploadMultiToCloudRelay(bundles)
                                    .onSuccess { url ->
                                        uploadedRelayUrl = url
                                        ClipboardUtils.copyText(context, "Cloud Shiori URL", url)
                                        viewModel.showToast("${bundles.size}件のプランURLを発行＆コピーしました")
                                    }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: "アップロード失敗") }
                                isCloudBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveTonalButton(
                        text = if (selectedPlanIds.size > 1) "複数共有コードをコピー (${selectedPlanIds.size}件)" else "共有コードをコピー",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast("共有できる旅行プランを選択してください")
                                    return@launch
                                }
                                val code = CloudShareCodeManager.encodeMultiToShareString(bundles)
                                ClipboardUtils.copyText(context, "SHIORI_SHARE", code)
                                viewModel.showToast("${bundles.size}件の共有コードをコピーしました")
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = "Markdown共有",
                        icon = Icons.Default.Share,
                        onClick = {
                            scope.launch {
                                val bundles = viewModel.buildPortableBundlesForPlans(selectedPlanIds.toList())
                                if (bundles.isEmpty()) {
                                    viewModel.showToast("共有できる旅行プランを選択してください")
                                    return@launch
                                }
                                val md = CloudShareCodeManager.exportMultiToMarkdown(bundles)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, md)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "旅のしおりを共有")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    viewModel.showToast("共有先のアプリが見つかりませんでした")
                                }
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = "JSON書き出し",
                        icon = Icons.Default.FileUpload,
                        onClick = {
                            if (selectedPlanIds.isEmpty()) {
                                viewModel.showToast("書き出せる旅行プランを選択してください")
                            } else {
                                saveJsonLauncher.launch("family_shiori_backup.json")
                            }
                        }
                    )
                    ExpressiveTonalButton(
                        text = "JSON読み込み",
                        icon = Icons.Default.FileDownload,
                        onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/plain")) }
                    )
                }

                uploadedRelayUrl?.let { url ->
                    Spacer(Modifier.height(8.dp))
                    ExpressiveBadgeChip("発行済URL: $url", color = tokens.successColor, selected = true)
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = importCodeInput,
                    onValueChange = { importCodeInput = it },
                    label = { Text("FAM-XXXXXX / 共有URL / SHIORI3 / SHIORI_MULTI3") },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("import_share_code_input")
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "※ FAM-XXXXXX はリアルタイム家族同期、paste.rs / SHIORI3 / SHIORI_MULTI3 は単発・複数プランの一括取り込みに対応しています。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ExpressiveGradientButton(
                    text = "コード / URL から取り込む",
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
                                CloudShareCodeManager.downloadAnyFromCloudRelay(trimmed)
                                    .onSuccess {
                                        viewModel.importPortableBundles(it)
                                        importCodeInput = ""
                                    }
                                    .onFailure { viewModel.showToast(it.localizedMessage ?: "取り込み失敗") }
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
