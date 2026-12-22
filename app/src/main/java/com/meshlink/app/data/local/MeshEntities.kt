package com.meshlink.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.meshlink.app.domain.model.MessageStatus
import com.meshlink.app.domain.model.SosMessage

@Entity(tableName = "sos_messages")
data class MessageEntity(
    @PrimaryKey val packetId: String,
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
    val status: String
) {
    fun toDomain(): SosMessage = SosMessage(
        packetId = packetId,
        senderId = senderId,
        senderName = senderName,
        senderLat = senderLat,
        senderLon = senderLon,
        body = body,
        isSosAlert = isSosAlert,
        timestamp = timestamp,
        ttl = ttl,
        hops = hops,
        isOutgoing = isOutgoing,
        status = runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.QUEUED)
    )

    companion object {
        fun fromDomain(msg: SosMessage): MessageEntity = MessageEntity(
            packetId = msg.packetId,
            senderId = msg.senderId,
            senderName = msg.senderName,
            senderLat = msg.senderLat,
            senderLon = msg.senderLon,
            body = msg.body,
            isSosAlert = msg.isSosAlert,
            timestamp = msg.timestamp,
            ttl = msg.ttl,
            hops = msg.hops,
            isOutgoing = msg.isOutgoing,
            status = msg.status.name
        )
    }
}

@Entity(tableName = "seen_packets")
data class SeenPacketEntity(
    @PrimaryKey val packetId: String,
    val seenAtMs: Long
)

@Entity(tableName = "outbox_packets")
data class OutboxPacketEntity(
    @PrimaryKey val packetId: String,
    val wireBytes: ByteArray,
    val createdAtMs: Long
)
