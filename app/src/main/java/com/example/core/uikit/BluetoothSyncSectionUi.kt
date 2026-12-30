package com.example.core.uikit

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.i18n.SaidText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.service.BluetoothTravelSyncManager
import com.example.service.BtSyncStatus
import com.example.service.CloudShareCodeManager
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.launch

@Composable
fun BluetoothSyncSectionUi(
    controller: TravelPlannerController,
    selectedPlanIds: List<Int>,
    modifier: Modifier = Modifier
) {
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

    var afterAllowed by remember { mutableStateOf<(() -> Unit)?>(null) }
    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) afterAllowed?.invoke() else controller.showToast(strings.extra.modalBtPermissionMissing)
        afterAllowed = null
    }
    // Both questions are Android's own: whether to turn Bluetooth on, and whether others may find this phone for two minutes.
    val turnOn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { btManager.loadBondedDevicesAndScan() }
    val beFound = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        scope.launch { btManager.listenForIncomingPayload() }
    }
    fun whenAllowed(then: () -> Unit) {
        if (btManager.hasBluetoothPermissions()) then()
        else {
            afterAllowed = then
            btPermLauncher.launch(btManager.requiredPermissions())
        }
    }

    LiquidGlassCard(cornerRadius = 24.dp, strong = true, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomGlyphIcon(glyph = "bluetooth", size = 20.dp)
            Text(strings.modals.btTabNearby, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        val statusText = when (val s = btStatus) {
            BtSyncStatus.Idle -> strings.modals.btBundleReadyFmt.fmt(selectedPlanIds.size)
            BtSyncStatus.Scanning -> strings.modals.btScanningLabel
            BtSyncStatus.HostingServer -> SaidText.say("待っています。相手のスマホで「近くの端末を探す」を押し、このスマホを選んでもらってください", strings.language)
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
                            .onSuccess { controller.importPortableBundles(it) }
                            .onFailure { controller.showToast(it.localizedMessage ?: strings.extra.shareErrDecodeFail) }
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
                    whenAllowed {
                        if (btManager.isBluetoothAvailableAndEnabled()) btManager.loadBondedDevicesAndScan()
                        else runCatching { turnOn.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }.onFailure { btManager.loadBondedDevicesAndScan() }
                    }
                },
                modifier = Modifier.weight(1f)
            )
            ExpressiveTonalButton(
                text = strings.extra.modalBtListenBtn,
                onClick = {
                    whenAllowed {
                        // Without this no phone that was never paired before could find this one.
                        runCatching {
                            beFound.launch(
                                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, BluetoothTravelSyncManager.WAIT_SECONDS)
                            )
                        }.onFailure { scope.launch { btManager.listenForIncomingPayload() } }
                    }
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
                    // Only where the name does not tell which one it is.
                    if (peers.count { it.name == peer.name } > 1) Text(peer.address, style = MaterialTheme.typography.bodySmall)
                }
                ExpressiveBadgeChip("${strings.extra.modalBtSendChip} (${selectedPlanIds.size})", selected = true, onClick = {
                    scope.launch {
                        val bundles = controller.buildPortableBundlesForPlans(selectedPlanIds)
                        if (bundles.isEmpty()) {
                            controller.showToast(strings.modals.btToastSelectOnePlan)
                            return@launch
                        }
                        val payload = CloudShareCodeManager.encodeMultiToShareString(bundles)
                        btManager.sendPayloadToPeer(peer.address, peer.name, payload)
                    }
                })
            }
        }
    }
}
