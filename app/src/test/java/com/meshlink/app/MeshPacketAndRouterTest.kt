package com.meshlink.app

import com.meshlink.app.data.local.OutboxDao
import com.meshlink.app.data.local.OutboxPacketEntity
import com.meshlink.app.data.local.SeenPacketDao
import com.meshlink.app.data.local.SeenPacketEntity
import com.meshlink.app.domain.protocol.MeshPacket
import com.meshlink.app.domain.protocol.PacketType
import com.meshlink.app.mesh.router.MeshRouter
import com.meshlink.app.mesh.router.RoutingOutcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MeshPacketAndRouterTest {

    @Test
    fun `MeshPacket round-trips coordinates and SOS_ALERT type`() {
        val original = MeshPacket(
            type = PacketType.SOS_ALERT,
            ttl = 5,
            hopCount = 1,
            senderId = "A1B2C3D4",
            senderName = "Medic-1",
            senderLat = 37.7749,
            senderLon = -122.4194,
            payload = "SOS! Need medical kit".toByteArray(Charsets.UTF_8)
        )

        val decoded = MeshPacket.fromWireBytes(original.toWireBytes())
        assertNotNull(decoded)
        assertEquals(PacketType.SOS_ALERT, decoded!!.type)
        assertEquals(5, decoded.ttl)
        assertEquals(1, decoded.hopCount)
        assertEquals("A1B2C3D4", decoded.senderId)
        assertEquals("Medic-1", decoded.senderName)
        assertEquals(37.7749, decoded.senderLat!!, 0.00001)
        assertEquals(-122.4194, decoded.senderLon!!, 0.00001)
        assertEquals("SOS! Need medical kit", String(decoded.payload, Charsets.UTF_8))
    }

    @Test
    fun `MeshRouter drops duplicate packets and decrements TTL on relay`() = runBlocking {
        val seenStore = mutableSetOf<String>()
        val outboxStore = mutableListOf<OutboxPacketEntity>()
        val forwarded = mutableListOf<MeshPacket>()
        val delivered = mutableListOf<MeshPacket>()

        val fakeSeenDao = object : SeenPacketDao {
            override suspend fun hasSeen(packetId: String) = seenStore.contains(packetId)
            override suspend fun markSeen(entity: SeenPacketEntity) { seenStore.add(entity.packetId) }
            override suspend fun pruneOlderThan(olderThanMs: Long) {}
        }
        val fakeOutboxDao = object : OutboxDao {
            override suspend fun getAll() = outboxStore.toList()
            override suspend fun enqueue(packet: OutboxPacketEntity) { outboxStore.add(packet) }
            override suspend fun pruneOlderThan(olderThanMs: Long) {}
        }

        val router = MeshRouter(
            seenPacketDao = fakeSeenDao,
            outboxDao = fakeOutboxDao,
            onDeliverLocal = { delivered.add(it) },
            onForwardPacket = { forwarded.add(it) },
            onLog = { _, _, _ -> }
        )

        val incoming = MeshPacket(
            type = PacketType.SOS_CHAT,
            ttl = 4,
            hopCount = 0,
            senderId = "NODE1111",
            senderName = "Alex",
            payload = "Bridge is clear".toByteArray(Charsets.UTF_8)
        )

        val first = router.onIncomingPacket(incoming)
        val duplicate = router.onIncomingPacket(incoming)

        assertEquals(RoutingOutcome.DELIVERED_AND_RELAYED, first)
        assertEquals(RoutingOutcome.DROPPED_DUPLICATE, duplicate)
        assertEquals(1, delivered.size)
        assertEquals(1, forwarded.size)
        assertEquals(3, forwarded.first().ttl)
        assertEquals(1, forwarded.first().hopCount)
    }
}
