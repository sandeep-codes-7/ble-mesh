package com.meshlink.app.domain.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

enum class PacketType(val code: Byte) {
    SOS_CHAT(0x01),
    SOS_ALERT(0x02),
    PEER_ANNOUNCE(0x03);

    companion object {
        fun fromCode(code: Byte): PacketType? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Every packet in the single SOS channel carries the sender's username
 * and coordinates so responders can locate them offline.
 */
data class MeshPacket(
    val version: Byte = 1,
    val type: PacketType,
    val ttl: Int,
    val hopCount: Int = 0,
    val packetId: String = UUID.randomUUID().toString(),
    val senderId: String,
    val senderName: String,
    val senderLat: Double? = null,
    val senderLon: Double? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val payload: ByteArray
) {
    fun toWireBytes(): ByteArray {
        val meta = listOf(
            version.toString(),
            type.code.toString(),
            ttl.toString(),
            hopCount.toString(),
            packetId,
            senderId,
            senderName.replace("|", ""),
            senderLat?.toString() ?: "",
            senderLon?.toString() ?: "",
            timestampMs.toString()
        ).joinToString("|").toByteArray(Charsets.UTF_8)

        val buffer = ByteBuffer.allocate(4 + meta.size + payload.size)
            .order(ByteOrder.BIG_ENDIAN)
        buffer.putInt(meta.size)
        buffer.put(meta)
        buffer.put(payload)
        return buffer.array()
    }

    companion object {
        fun fromWireBytes(bytes: ByteArray): MeshPacket? {
            return runCatching {
                val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
                val metaSize = buffer.int
                if (metaSize <= 0 || metaSize > bytes.size - 4) return null
                val metaBytes = ByteArray(metaSize)
                buffer.get(metaBytes)
                val payloadBytes = ByteArray(buffer.remaining())
                buffer.get(payloadBytes)

                val parts = String(metaBytes, Charsets.UTF_8).split("|")
                if (parts.size < 10) return null

                val type = PacketType.fromCode(parts[1].toByte()) ?: return null
                MeshPacket(
                    version = parts[0].toByte(),
                    type = type,
                    ttl = parts[2].toInt(),
                    hopCount = parts[3].toInt(),
                    packetId = parts[4],
                    senderId = parts[5],
                    senderName = parts[6],
                    senderLat = parts[7].toDoubleOrNull(),
                    senderLon = parts[8].toDoubleOrNull(),
                    timestampMs = parts[9].toLong(),
                    payload = payloadBytes
                )
            }.getOrNull()
        }
    }
}
