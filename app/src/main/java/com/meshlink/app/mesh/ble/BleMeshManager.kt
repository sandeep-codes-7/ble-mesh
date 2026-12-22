package com.meshlink.app.mesh.ble

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.meshlink.app.domain.model.MeshConstants
import com.meshlink.app.domain.model.MeshEngineState
import com.meshlink.app.domain.model.PeerNode
import com.meshlink.app.domain.protocol.MeshPacket
import com.meshlink.app.mesh.receiver.BleWakeReceiver
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Complete BLE Mesh Transport Layer:
 * - Phase 3: Advertising (31-byte split + ScanResponse) & Scanning
 * - Phase 4: GATT Server (chunk reassembly) & GATT Client (MTU + sequential write queue)
 */
class BleMeshManager(
    private val context: Context,
    private val onStateChanged: (MeshEngineState) -> Unit,
    private val onPeerDiscovered: (PeerNode) -> Unit,
    private val onPacketReceived: (MeshPacket) -> Unit,
    private val onPacketTransmitted: (packetId: String) -> Unit,
    private val onConnectionCountChanged: (Int) -> Unit,
    private val onLog: (tag: String, message: String, isError: Boolean) -> Unit
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val meshServiceUuid = UUID.fromString(MeshConstants.MESH_SERVICE_UUID)
    private val rxCharUuid = UUID.fromString(MeshConstants.MESH_RX_CHAR_UUID)
    private val meshServiceParcelUuid = ParcelUuid(meshServiceUuid)
    private val manufacturerId = 0xFFFF // Experimental/internal BLE manufacturer ID for SOS metadata

    private var advertiser: BluetoothLeAdvertiser? = null
    private var scanner: BluetoothLeScanner? = null
    private var gattServer: BluetoothGattServer? = null
    private var isAdvertising = false
    private var isScanning = false

    // Discovered devices keyed by Bluetooth MAC address (prevents duplicates before/after ScanResponse)
    private val discoveredDevices = ConcurrentHashMap<String, BluetoothDevice>()

    // GATT Server: per-sender reassembly buffer for chunked MeshPackets
    private val incomingBuffers = ConcurrentHashMap<String, ByteArrayOutputStream>()

    // GATT Client: per-address sequential write state (only 1 GATT op in flight at a time!)
    private val peerWriteStates = ConcurrentHashMap<String, PeerGattState>()

    private data class QueuedChunk(
        val packetId: String,
        val bytes: ByteArray,
        val isLastChunk: Boolean
    )

    private data class PeerGattState(
        var gatt: BluetoothGatt? = null,
        var rxCharacteristic: BluetoothGattCharacteristic? = null,
        var negotiatedMtu: Int = 23,
        var isConnected: Boolean = false,
        var isConnecting: Boolean = false,
        var isWriting: Boolean = false,
        var activePacketId: String? = null,
        var activeIsLastChunk: Boolean = false,
        val chunkQueue: ArrayDeque<QueuedChunk> = ArrayDeque()
    )

    // -------------------------------------------------------------------------
    // GATT Server (Receives incoming MeshPackets from nearby peers)
    // -------------------------------------------------------------------------
    private val gattServerCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                incomingBuffers.remove(device.address)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (characteristic.uuid == rxCharUuid && value != null) {
                processIncomingChunk(device.address, value)
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
                }
            } else if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
            }
        }
    }

    private fun processIncomingChunk(address: String, chunk: ByteArray) {
        val buffer = incomingBuffers.getOrPut(address) { ByteArrayOutputStream() }
        synchronized(buffer) {
            buffer.write(chunk)
            while (true) {
                val allBytes = buffer.toByteArray()
                if (allBytes.size < 4) return

                val frameLen = ByteBuffer.wrap(allBytes, 0, 4).order(ByteOrder.BIG_ENDIAN).int
                if (frameLen <= 0 || frameLen > 64 * 1024) {
                    buffer.reset()
                    return
                }

                if (allBytes.size < 4 + frameLen) return

                val packetBytes = allBytes.copyOfRange(4, 4 + frameLen)
                val remaining = allBytes.copyOfRange(4 + frameLen, allBytes.size)
                buffer.reset()
                if (remaining.isNotEmpty()) buffer.write(remaining)

                val packet = MeshPacket.fromWireBytes(packetBytes)
                if (packet != null) {
                    onLog("GATT-RX", "Received ${packet.type} (${packet.packetId.take(6)}) from ${packet.senderName}", false)
                    onPacketReceived(packet)
                } else {
                    onLog("GATT-RX", "Failed to parse incoming MeshPacket (${packetBytes.size}B)", true)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // GATT Client (Connects, negotiates MTU, and writes chunked MeshPackets)
    // -------------------------------------------------------------------------
    @SuppressLint("MissingPermission")
    private fun enqueueWriteToDevice(device: BluetoothDevice, packetId: String, framedBytes: ByteArray) {
        val state = peerWriteStates.getOrPut(device.address) { PeerGattState() }
        synchronized(state) {
            val chunkSize = (state.negotiatedMtu - 3).coerceAtLeast(20)
            var offset = 0
            while (offset < framedBytes.size) {
                val end = (offset + chunkSize).coerceAtMost(framedBytes.size)
                val isLast = end >= framedBytes.size
                state.chunkQueue.addLast(
                    QueuedChunk(
                        packetId = packetId,
                        bytes = framedBytes.copyOfRange(offset, end),
                        isLastChunk = isLast
                    )
                )
                offset = end
            }

            if (state.isConnected && state.rxCharacteristic != null) {
                drainNextChunkLocked(state)
            } else if (!state.isConnecting && !state.isConnected) {
                state.isConnecting = true
                state.gatt = device.connectGatt(context, false, createGattClientCallback(device.address), BluetoothDevice.TRANSPORT_LE)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createGattClientCallback(address: String) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val state = peerWriteStates[address] ?: return
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                synchronized(state) {
                    state.isConnecting = false
                    state.isConnected = true
                }
                notifyConnectionCount()
                onLog("GATT-TX", "Connected to $address, requesting MTU 512", false)
                gatt.requestMtu(512)
            } else {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    onLog("GATT-TX", "GATT error status=$status for $address, closing link", true)
                }
                synchronized(state) {
                    state.isConnecting = false
                    state.isConnected = false
                    state.isWriting = false
                    state.rxCharacteristic = null
                }
                gatt.close()
                peerWriteStates.remove(address)
                notifyConnectionCount()
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val state = peerWriteStates[address] ?: return
            synchronized(state) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    state.negotiatedMtu = mtu
                }
            }
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val state = peerWriteStates[address] ?: return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                gatt.disconnect()
                return
            }
            val rxChar = gatt.getService(meshServiceUuid)?.getCharacteristic(rxCharUuid)
            if (rxChar == null) {
                onLog("GATT-TX", "Peer $address has no Mesh RX characteristic", true)
                gatt.disconnect()
                return
            }
            synchronized(state) {
                state.rxCharacteristic = rxChar
                drainNextChunkLocked(state)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            val state = peerWriteStates[address] ?: return
            var completedPacketId: String? = null
            synchronized(state) {
                state.isWriting = false
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    if (state.activeIsLastChunk) {
                        completedPacketId = state.activePacketId
                    }
                    drainNextChunkLocked(state)
                } else {
                    onLog("GATT-TX", "Write failed to $address (status=$status)", true)
                    state.chunkQueue.clear()
                }
            }
            completedPacketId?.let { onPacketTransmitted(it) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun drainNextChunkLocked(state: PeerGattState) {
        if (state.isWriting) return
        val nextChunk = state.chunkQueue.removeFirstOrNull() ?: return
        val gatt = state.gatt ?: return
        val rxChar = state.rxCharacteristic ?: return

        state.isWriting = true
        state.activePacketId = nextChunk.packetId
        state.activeIsLastChunk = nextChunk.isLastChunk
        val ok = writeCharacteristicCompat(gatt, rxChar, nextChunk.bytes)
        if (!ok) {
            state.isWriting = false
            onLog("GATT-TX", "writeCharacteristic returned false", true)
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun writeCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                characteristic,
                data,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            ) == BluetoothGatt.GATT_SUCCESS
        } else {
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            characteristic.value = data
            gatt.writeCharacteristic(characteristic)
        }
    }

    // -------------------------------------------------------------------------
    // Advertising & Scanning (Phase 3)
    // -------------------------------------------------------------------------
    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            isAdvertising = true
            onLog("ADV", "BLE advertising started (Service UUID + ScanResponse)", false)
            updateActiveStateIfReady()
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            onLog("ADV", "Advertising failed with errorCode=$errorCode", true)
            onStateChanged(MeshEngineState.ERROR)
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleScanResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { handleScanResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            onLog("SCAN", "BLE scan failed with errorCode=$errorCode", true)
            onStateChanged(MeshEngineState.ERROR)
        }
    }

    @SuppressLint("MissingPermission")
    fun start(localNodeId: String, displayName: String) {
        if (!hasRequiredBlePermissions()) {
            onStateChanged(MeshEngineState.MISSING_PERMISSIONS)
            onLog("BLE", "Missing runtime BLE permissions", true)
            return
        }

        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            onStateChanged(MeshEngineState.BLUETOOTH_OFF)
            onLog("BLE", "Bluetooth adapter is disabled or unavailable", true)
            return
        }

        onStateChanged(MeshEngineState.STARTING)
        // Clean up any prior scan/advertise/GATT handles to prevent SCAN_FAILED_ALREADY_STARTED (errorCode=1)
        cancelBackgroundWakeScan()
        cleanupResources()
        onLog("BLE", "Starting BLE mesh for #$localNodeId ($displayName)", false)

        // 1. Open GATT Server
        gattServer = bluetoothManager?.openGattServer(context, gattServerCallback)?.also { server ->
            val service = BluetoothGattService(meshServiceUuid, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            val rxChar = BluetoothGattCharacteristic(
                rxCharUuid,
                BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
                BluetoothGattCharacteristic.PERMISSION_WRITE
            )
            service.addCharacteristic(rxChar)
            server.addService(service)
            onLog("GATT", "GATT Server started (SOS RX characteristic ready)", false)
        }

        // 2. Start Advertising
        advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) {
            onLog("ADV", "Device does not support BLE peripheral advertising", true)
        } else {
            val advSettings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true)
                .build()

            // Primary packet (18 bytes): 128-bit Service UUID only (fits well under 31-byte BLE limit)
            val primaryData = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .setIncludeTxPowerLevel(false)
                .addServiceUuid(meshServiceParcelUuid)
                .build()

            // Scan response (max 29 bytes): 4-byte manufacturer header + "nodeId|username"
            val cleanName = displayName.replace("|", "").take(16)
            val metaBytes = "${localNodeId.take(8)}|$cleanName".toByteArray(Charsets.UTF_8)
            val scanResponseData = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .setIncludeTxPowerLevel(false)
                .addManufacturerData(manufacturerId, metaBytes)
                .build()

            advertiser?.startAdvertising(advSettings, primaryData, scanResponseData, advertiseCallback)
        }

        // 3. Start Scanning
        scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onLog("SCAN", "BLE scanner unavailable", true)
            onStateChanged(MeshEngineState.ERROR)
            return
        }

        val filter = ScanFilter.Builder()
            .setServiceUuid(meshServiceParcelUuid)
            .build()

        val scanSettings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner?.startScan(listOf(filter), scanSettings, scanCallback)
        isScanning = true
        onLog("SCAN", "BLE scanner started with SOS UUID filter", false)
        updateActiveStateIfReady()
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        cleanupResources()
        onStateChanged(MeshEngineState.STOPPED)
        onLog("BLE", "BLE mesh radio stopped", false)
    }

    /**
     * Registers a low-power, hardware-offloaded PendingIntent BLE scan (API 26+).
     * Even when the app is closed or swiped away, Android wakes BleWakeReceiver
     * as soon as a nearby SOS node advertises MESH_SERVICE_UUID.
     */
    @SuppressLint("MissingPermission")
    fun registerBackgroundWakeScan() {
        if (!hasRequiredBlePermissions()) return
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return
        val bleScanner = adapter.bluetoothLeScanner ?: return

        val filter = ScanFilter.Builder()
            .setServiceUuid(meshServiceParcelUuid)
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .build()

        runCatching {
            bleScanner.startScan(listOf(filter), settings, backgroundWakePendingIntent())
            onLog("WAKE", "Passive background BLE wake scan armed", false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun cancelBackgroundWakeScan() {
        if (!hasRequiredBlePermissions()) return
        runCatching {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(backgroundWakePendingIntent())
        }
    }

    private fun backgroundWakePendingIntent(): PendingIntent {
        val intent = Intent(context, BleWakeReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, 4201, intent, flags)
    }

    @SuppressLint("MissingPermission")
    private fun cleanupResources() {
        if (hasRequiredBlePermissions()) {
            if (isScanning) runCatching { scanner?.stopScan(scanCallback) }
            if (isAdvertising) runCatching { advertiser?.stopAdvertising(advertiseCallback) }
            runCatching { gattServer?.close() }
            peerWriteStates.values.forEach { state ->
                runCatching { state.gatt?.close() }
            }
        }
        gattServer = null
        isScanning = false
        isAdvertising = false
        discoveredDevices.clear()
        incomingBuffers.clear()
        peerWriteStates.clear()
        notifyConnectionCount()
    }

    private fun notifyConnectionCount() {
        val active = peerWriteStates.values.count { it.isConnected }
        onConnectionCountChanged(active)
    }

    fun broadcastPacket(packet: MeshPacket) {
        if (!hasRequiredBlePermissions()) return
        val wireBytes = packet.toWireBytes()
        val framed = ByteBuffer.allocate(4 + wireBytes.size)
            .order(ByteOrder.BIG_ENDIAN)
            .putInt(wireBytes.size)
            .put(wireBytes)
            .array()

        val targets = discoveredDevices.values.toList()
        if (targets.isEmpty()) {
            onLog("GATT-TX", "No neighbors in range yet — ${packet.packetId.take(6)} stays in outbox", false)
            return
        }

        onLog("GATT-TX", "Sending ${packet.packetId.take(6)} (${framed.size}B) to ${targets.size} neighbor(s)", false)
        targets.forEach { device ->
            enqueueWriteToDevice(device, packet.packetId, framed)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val record = result.scanRecord ?: return
        val mfgBytes = record.getManufacturerSpecificData(manufacturerId)
        val rawMeta = mfgBytes?.toString(Charsets.UTF_8)?.trim().orEmpty()
        val parts = rawMeta.split("|", limit = 2)

        val address = result.device.address
        val nodeId = parts.getOrNull(0)?.takeIf { it.isNotBlank() }
            ?: address.replace(":", "").takeLast(8)
        val username = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: result.device.name?.takeIf { it.isNotBlank() }
            ?: "SOS-$nodeId"

        discoveredDevices[address] = result.device

        onPeerDiscovered(
            PeerNode(
                nodeId = nodeId,
                username = username,
                bluetoothAddress = address,
                rssi = result.rssi,
                hopCount = 1,
                lastSeenMs = System.currentTimeMillis()
            )
        )
    }

    private fun updateActiveStateIfReady() {
        if (isScanning) {
            onStateChanged(MeshEngineState.ACTIVE)
        }
    }

    private fun hasRequiredBlePermissions(): Boolean {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return required.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }
}
