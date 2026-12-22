package com.meshlink.app.mesh.router

import com.meshlink.app.data.local.OutboxDao
import com.meshlink.app.data.local.OutboxPacketEntity
import com.meshlink.app.data.local.SeenPacketDao
import com.meshlink.app.data.local.SeenPacketEntity
import com.meshlink.app.domain.protocol.MeshPacket
import com.meshlink.app.domain.protocol.PacketType
import java.util.Collections

/**
 * Room-backed single-channel SOS flooding router.
 *
 * Uses a fast in-memory cache + Room SeenPacketDao & OutboxDao so
 * deduplication and store-and-forward survive app restarts.
 */
class MeshRouter(
    private val seenPacketDao: SeenPacketDao,
    private val outboxDao: OutboxDao,
    private val onDeliverLocal: suspend (MeshPacket) -> Unit,
    private val onForwardPacket: (MeshPacket) -> Unit,
    private val onLog: (tag: String, message: String, isError: Boolean) -> Unit
) {
    private val memorySeenCache: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

    suspend fun enqueueOutgoing(packet: MeshPacket) {
        val now = System.currentTimeMillis()
        synchronized(memorySeenCache) {
            memorySeenCache.add(packet.packetId)
        }
        seenPacketDao.markSeen(SeenPacketEntity(packet.packetId, now))
        outboxDao.enqueue(OutboxPacketEntity(packet.packetId, packet.toWireBytes(), now))

        onLog("ROUTER", "Persisted & queued ${packet.type} (${packet.packetId.take(6)}) ttl=${packet.ttl}", false)
        onForwardPacket(packet)
    }

    suspend fun onIncomingPacket(packet: MeshPacket): RoutingOutcome {
        val seenInMemory = synchronized(memorySeenCache) { memorySeenCache.contains(packet.packetId) }
        if (seenInMemory || seenPacketDao.hasSeen(packet.packetId)) {
            synchronized(memorySeenCache) { memorySeenCache.add(packet.packetId) }
            onLog("ROUTER", "Dropped duplicate ${packet.packetId.take(6)}", false)
            return RoutingOutcome.DROPPED_DUPLICATE
        }

        val now = System.currentTimeMillis()
        synchronized(memorySeenCache) {
            memorySeenCache.add(packet.packetId)
            if (memorySeenCache.size > 2_000) {
                memorySeenCache.iterator().let { it.next(); it.remove() }
            }
        }
        seenPacketDao.markSeen(SeenPacketEntity(packet.packetId, now))

        if (packet.type == PacketType.SOS_CHAT || packet.type == PacketType.SOS_ALERT) {
            onDeliverLocal(packet)
        }

        if (packet.ttl > 1) {
            val relayed = packet.copy(
                ttl = packet.ttl - 1,
                hopCount = packet.hopCount + 1
            )
            outboxDao.enqueue(OutboxPacketEntity(relayed.packetId, relayed.toWireBytes(), now))
            onForwardPacket(relayed)
            onLog("ROUTER", "Relaying ${packet.packetId.take(6)} -> ttl=${relayed.ttl}, hops=${relayed.hopCount}", false)
            return RoutingOutcome.DELIVERED_AND_RELAYED
        }

        return RoutingOutcome.DELIVERED_LOCAL
    }

    suspend fun flushOutboxForNewPeer() {
        val queued = outboxDao.getAll()
        if (queued.isNotEmpty()) {
            onLog("ROUTER", "Flushing ${queued.size} persisted SOS packets to new peer", false)
            queued.forEach { entity ->
                MeshPacket.fromWireBytes(entity.wireBytes)?.let { packet ->
                    onForwardPacket(packet)
                }
            }
        }
    }

    suspend fun pruneExpired(maxAgeMs: Long = 24 * 60 * 60 * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        seenPacketDao.pruneOlderThan(cutoff)
        outboxDao.pruneOlderThan(cutoff)
    }
}

enum class RoutingOutcome {
    DELIVERED_LOCAL,
    DELIVERED_AND_RELAYED,
    DROPPED_DUPLICATE
}
