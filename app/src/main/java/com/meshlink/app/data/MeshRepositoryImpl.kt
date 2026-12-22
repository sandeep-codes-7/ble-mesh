package com.meshlink.app.data

import android.content.Context
import android.os.Build
import com.meshlink.app.data.local.MeshDatabase
import com.meshlink.app.data.local.MessageEntity
import com.meshlink.app.data.local.UserProfileStore
import com.meshlink.app.domain.model.MeshConstants
import com.meshlink.app.domain.model.MeshDiagnostics
import com.meshlink.app.domain.model.MeshEngineState
import com.meshlink.app.domain.model.MeshLogEntry
import com.meshlink.app.domain.model.MessageStatus
import com.meshlink.app.domain.model.PeerNode
import com.meshlink.app.domain.model.SosMessage
import com.meshlink.app.domain.model.UserProfile
import com.meshlink.app.domain.protocol.MeshPacket
import com.meshlink.app.domain.protocol.PacketType
import com.meshlink.app.domain.repository.MeshRepository
import com.meshlink.app.mesh.ble.BleMeshManager
import com.meshlink.app.mesh.notification.MeshNotificationManager
import com.meshlink.app.mesh.router.MeshRouter
import com.meshlink.app.mesh.router.RoutingOutcome
import com.meshlink.app.mesh.service.BleMeshService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MeshRepositoryImpl(
    private val context: Context
) : MeshRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val database = MeshDatabase.getInstance(context)
    private val messageDao = database.messageDao()
    private val profileStore = UserProfileStore(context)
    private val notificationManager = MeshNotificationManager(context)

    private val _userProfile = MutableStateFlow(UserProfile(nodeId = "PENDING"))
    override val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _isProfileLoaded = MutableStateFlow(false)
    override val isProfileLoaded: StateFlow<Boolean> = _isProfileLoaded.asStateFlow()

    private val _engineState = MutableStateFlow(MeshEngineState.STOPPED)
    override val engineState: StateFlow<MeshEngineState> = _engineState.asStateFlow()

    override val messages: StateFlow<List<SosMessage>> = messageDao.observeAllMessages()
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(repoScope, SharingStarted.Eagerly, emptyList())

    private val _peers = MutableStateFlow<List<PeerNode>>(emptyList())
    override val peers: StateFlow<List<PeerNode>> = _peers.asStateFlow()

    private val _diagnostics = MutableStateFlow(MeshDiagnostics())
    override val diagnostics: StateFlow<MeshDiagnostics> = _diagnostics.asStateFlow()

    private val bleManager = BleMeshManager(
        context = context,
        onStateChanged = { state ->
            _engineState.value = state
            _diagnostics.update { it.copy(engineState = state) }
        },
        onPeerDiscovered = { peer -> onPeerDiscovered(peer) },
        onPacketReceived = { packet -> onRawPacketReceived(packet) },
        onPacketTransmitted = { packetId ->
            repoScope.launch {
                messageDao.updateStatus(packetId, MessageStatus.RELAYED.name)
            }
        },
        onConnectionCountChanged = { count ->
            _diagnostics.update { it.copy(activeGattConnections = count) }
        },
        onLog = { tag, msg, isErr -> appendLog(tag, msg, isErr) }
    )

    private val router = MeshRouter(
        seenPacketDao = database.seenPacketDao(),
        outboxDao = database.outboxDao(),
        onDeliverLocal = { packet -> storeIncomingPacket(packet) },
        onForwardPacket = { packet -> bleManager.broadcastPacket(packet) },
        onLog = { tag, msg, isErr -> appendLog(tag, msg, isErr) }
    )

    init {
        repoScope.launch {
            profileStore.ensureNodeId()
            router.pruneExpired()
            profileStore.profileFlow.collect { profile ->
                _userProfile.value = profile
                _isProfileLoaded.value = true
            }
        }
    }

    override suspend fun saveProfile(username: String, latitude: Double?, longitude: Double?) {
        profileStore.saveProfile(username, latitude, longitude)
        appendLog("PROFILE", "Saved profile: $username", false)
    }

    override suspend fun updateCoordinates(latitude: Double, longitude: Double) {
        profileStore.updateCoordinates(latitude, longitude)
    }

    override suspend fun sendMessage(body: String, isSosAlert: Boolean) {
        val profile = _userProfile.value
        val senderName = profile.username.ifBlank { "Node-${profile.nodeId.take(4)}" }

        val packet = MeshPacket(
            type = if (isSosAlert) PacketType.SOS_ALERT else PacketType.SOS_CHAT,
            ttl = MeshConstants.DEFAULT_TTL,
            hopCount = 0,
            senderId = profile.nodeId,
            senderName = senderName,
            senderLat = profile.latitude,
            senderLon = profile.longitude,
            payload = body.toByteArray(Charsets.UTF_8)
        )

        val message = SosMessage(
            packetId = packet.packetId,
            senderId = profile.nodeId,
            senderName = senderName,
            senderLat = profile.latitude,
            senderLon = profile.longitude,
            body = body,
            isSosAlert = isSosAlert,
            timestamp = packet.timestampMs,
            ttl = packet.ttl,
            hops = 0,
            isOutgoing = true,
            status = if (_engineState.value == MeshEngineState.ACTIVE) {
                MessageStatus.BROADCASTING
            } else {
                MessageStatus.QUEUED
            }
        )

        // 1. Offline-first: persist to Room immediately so UI updates & survives reboot
        messageDao.insertMessage(MessageEntity.fromDomain(message))
        _diagnostics.update { it.copy(packetsSent = it.packetsSent + 1) }

        // 2. Persist to Outbox & hand off to BLE transport
        router.enqueueOutgoing(packet)
    }

    override fun startMesh() {
        val intent = BleMeshService.startIntent(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    override fun stopMesh() {
        context.startService(BleMeshService.stopIntent(context))
    }

    internal fun startBleEngineInternal() {
        val profile = _userProfile.value
        bleManager.start(profile.nodeId, profile.username.ifBlank { "SOS-Node" })
    }

    internal fun stopBleEngineInternal() {
        bleManager.stop()
    }

    internal fun registerBackgroundWakeScanInternal() {
        bleManager.registerBackgroundWakeScan()
    }

    private fun onPeerDiscovered(peer: PeerNode) {
        val isNewPeer = _peers.value.none {
            it.bluetoothAddress == peer.bluetoothAddress || it.nodeId == peer.nodeId
        }
        _peers.update { existing ->
            val without = existing.filterNot {
                it.bluetoothAddress == peer.bluetoothAddress || it.nodeId == peer.nodeId
            }
            (without + peer).sortedByDescending { it.rssi }
        }
        if (isNewPeer) {
            appendLog("SCAN", "Discovered ${peer.username} (#${peer.nodeId.take(6)}) rssi=${peer.rssi}", false)
            repoScope.launch {
                router.flushOutboxForNewPeer()
            }
        }
    }

    private fun onRawPacketReceived(packet: MeshPacket) {
        repoScope.launch {
            when (router.onIncomingPacket(packet)) {
                RoutingOutcome.DELIVERED_LOCAL -> {
                    _diagnostics.update { it.copy(packetsReceived = it.packetsReceived + 1) }
                }
                RoutingOutcome.DELIVERED_AND_RELAYED -> {
                    _diagnostics.update {
                        it.copy(
                            packetsReceived = it.packetsReceived + 1,
                            packetsRelayed = it.packetsRelayed + 1
                        )
                    }
                }
                RoutingOutcome.DROPPED_DUPLICATE -> {
                    _diagnostics.update { it.copy(packetsDroppedDuplicate = it.packetsDroppedDuplicate + 1) }
                }
            }
        }
    }

    private suspend fun storeIncomingPacket(packet: MeshPacket) {
        val message = SosMessage(
            packetId = packet.packetId,
            senderId = packet.senderId,
            senderName = packet.senderName,
            senderLat = packet.senderLat,
            senderLon = packet.senderLon,
            body = String(packet.payload, Charsets.UTF_8),
            isSosAlert = packet.type == PacketType.SOS_ALERT,
            timestamp = packet.timestampMs,
            ttl = packet.ttl,
            hops = packet.hopCount,
            isOutgoing = false,
            status = MessageStatus.RELAYED
        )
        messageDao.insertMessage(MessageEntity.fromDomain(message))
        notificationManager.notifyIncomingMessage(message)
    }

    private fun appendLog(tag: String, message: String, isError: Boolean) {
        val entry = MeshLogEntry(
            timestampMs = System.currentTimeMillis(),
            tag = tag,
            message = message,
            isError = isError
        )
        _diagnostics.update { diag ->
            diag.copy(recentLogs = (listOf(entry) + diag.recentLogs).take(100))
        }
    }
}
