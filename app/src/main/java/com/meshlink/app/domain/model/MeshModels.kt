package com.meshlink.app.domain.model

enum class MessageStatus {
    QUEUED,        // Saved locally, waiting for a nearby BLE peer
    BROADCASTING,  // Actively transmitting via BLE
    RELAYED,       // Forwarded across mesh
    FAILED
}

enum class MeshEngineState {
    STOPPED,
    STARTING,
    ACTIVE,
    BLUETOOTH_OFF,
    MISSING_PERMISSIONS,
    ERROR
}

/**
 * No login required: user is identified by their chosen username
 * and their last known location coordinates.
 */
data class UserProfile(
    val nodeId: String,
    val username: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationUpdatedAtMs: Long? = null
) {
    val isConfigured: Boolean
        get() = username.isNotBlank()

    fun formattedCoordinates(): String {
        val lat = latitude ?: return "Location unavailable"
        val lon = longitude ?: return "Location unavailable"
        return String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon)
    }
}

data class SosMessage(
    val packetId: String,
    val senderId: String,
    val senderName: String,
    val senderLat: Double?,
    val senderLon: Double?,
    val body: String,
    val isSosAlert: Boolean,
    val timestamp: Long,
    val ttl: Int,
    val hops: Int,
    val isOutgoing: Boolean,
    val status: MessageStatus
)

data class PeerNode(
    val nodeId: String,
    val username: String,
    val bluetoothAddress: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val rssi: Int,
    val hopCount: Int = 1,
    val lastSeenMs: Long
)

data class MeshLogEntry(
    val timestampMs: Long,
    val tag: String,
    val message: String,
    val isError: Boolean = false
)

data class MeshDiagnostics(
    val engineState: MeshEngineState = MeshEngineState.STOPPED,
    val packetsSent: Int = 0,
    val packetsReceived: Int = 0,
    val packetsRelayed: Int = 0,
    val packetsDroppedDuplicate: Int = 0,
    val activeGattConnections: Int = 0,
    val recentLogs: List<MeshLogEntry> = emptyList()
)

object MeshConstants {
    const val DEFAULT_TTL = 5

    // Custom 128-bit UUIDs for the SOS BLE Mesh GATT Service & Characteristics
    const val MESH_SERVICE_UUID = "6e400001-b5a3-f393-e0a9-e50e24dcca9e"
    const val MESH_RX_CHAR_UUID = "6e400002-b5a3-f393-e0a9-e50e24dcca9e"
    const val MESH_TX_CHAR_UUID = "6e400003-b5a3-f393-e0a9-e50e24dcca9e"
}
