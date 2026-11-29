package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

data class BtPeerDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean
)

sealed interface BtSyncStatus {
    data object Idle : BtSyncStatus
    data object Scanning : BtSyncStatus
    data object HostingServer : BtSyncStatus
    data class Transferring(val peerName: String) : BtSyncStatus
    data class Success(val message: String, val receivedPayload: String? = null) : BtSyncStatus
    data class Error(val message: String) : BtSyncStatus
}

class BluetoothTravelSyncManager(private val context: Context) {

    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("8a9d2c10-4b7f-4e8a-9f1a-3d7e2b5c6a01")
        const val SERVICE_NAME = "FamilyTravelShioriSync"
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _peers = MutableStateFlow<List<BtPeerDevice>>(emptyList())
    val peers = _peers.asStateFlow()

    private val _status = MutableStateFlow<BtSyncStatus>(BtSyncStatus.Idle)
    val status = _status.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var receiverRegistered = false

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = intent.getParcelableExtra(
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    )
                    device?.let { dev ->
                        val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Bluetooth端末"
                        val addr = dev.address ?: return
                        val bonded = runCatching { dev.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                        val updated = _peers.value.toMutableList()
                        if (updated.none { it.address == addr }) {
                            updated.add(BtPeerDevice(name = name, address = addr, isBonded = bonded))
                            _peers.value = updated
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    if (_status.value is BtSyncStatus.Scanning) {
                        _status.value = BtSyncStatus.Idle
                    }
                }
            }
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun isBluetoothAvailableAndEnabled(): Boolean = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun loadBondedDevicesAndScan() {
        val btAdapter = adapter
        if (btAdapter == null) {
            _status.value = BtSyncStatus.Error("この端末にはBluetoothハードウェアが搭載されていません（エミュレータ等）。LANサーバーまたは共有コードをご利用ください。")
            return
        }
        if (!hasBluetoothPermissions()) {
            _status.value = BtSyncStatus.Error("Bluetoothスキャン／接続権限が必要です。")
            return
        }
        if (!isBluetoothAvailableAndEnabled()) {
            _status.value = BtSyncStatus.Error("端末のBluetoothがOFFです。設定からONにしてください。")
            return
        }

        val bonded = runCatching {
            btAdapter.bondedDevices.orEmpty().map { dev ->
                BtPeerDevice(
                    name = dev.name ?: "ペアリング済み端末",
                    address = dev.address,
                    isBonded = true
                )
            }
        }.getOrDefault(emptyList())
        _peers.value = bonded

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            runCatching {
                ContextCompat.registerReceiver(context, discoveryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
                receiverRegistered = true
            }
        }

        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            btAdapter.startDiscovery()
            _status.value = BtSyncStatus.Scanning
        }.onFailure { e ->
            _status.value = BtSyncStatus.Error("Bluetoothスキャン開始に失敗: ${e.localizedMessage}")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun sendPayloadToPeer(address: String, peerName: String, payload: String) = withContext(Dispatchers.IO) {
        val btAdapter = adapter
        if (btAdapter == null || !isBluetoothAvailableAndEnabled() || !hasBluetoothPermissions()) {
            _status.value = BtSyncStatus.Error("Bluetooth送信を実行できません（権限または電源を確認してください）。")
            return@withContext
        }
        _status.value = BtSyncStatus.Transferring(peerName)
        var socket: BluetoothSocket? = null
        try {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            val device = btAdapter.getRemoteDevice(address)
            socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
            socket.connect()
            socket.outputStream.use { os ->
                os.write((payload + "\n").toByteArray(Charsets.UTF_8))
                os.flush()
            }
            _status.value = BtSyncStatus.Success("「$peerName」へリアルBluetooth転送が完了しました！")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = BtSyncStatus.Error(
                "RFCOMM接続に失敗しました: ${e.localizedMessage}\n相手端末側で「受信待機」がONになっているか確認してください。"
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun listenForIncomingPayload() = withContext(Dispatchers.IO) {
        val btAdapter = adapter
        if (btAdapter == null || !isBluetoothAvailableAndEnabled() || !hasBluetoothPermissions()) {
            _status.value = BtSyncStatus.Error("Bluetooth受信待機を開始できません（端末設定と権限を確認してください）。")
            return@withContext
        }
        _status.value = BtSyncStatus.HostingServer
        var clientSocket: BluetoothSocket? = null
        try {
            serverSocket?.close()
            serverSocket = btAdapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
            clientSocket = serverSocket?.accept(30_000)
            val data = clientSocket?.inputStream?.let { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readLine()
            }
            if (!data.isNullOrBlank()) {
                _status.value = BtSyncStatus.Success(
                    message = "家族端末からしおりデータを受信しました！",
                    receivedPayload = data
                )
            } else {
                _status.value = BtSyncStatus.Error("受信データが空でした。")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = BtSyncStatus.Error("待機タイムアウトまたはエラー: ${e.localizedMessage}")
        } finally {
            runCatching { clientSocket?.close() }
            runCatching { serverSocket?.close() }
            serverSocket = null
        }
    }

    @SuppressLint("MissingPermission")
    fun release() {
        runCatching {
            if (hasBluetoothPermissions() && adapter?.isDiscovering == true) {
                adapter.cancelDiscovery()
            }
        }
        runCatching { serverSocket?.close() }
        serverSocket = null
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(discoveryReceiver) }
            receiverRegistered = false
        }
    }
}
