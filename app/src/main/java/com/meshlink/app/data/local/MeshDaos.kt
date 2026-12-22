package com.meshlink.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM sos_messages ORDER BY timestamp ASC")
    fun observeAllMessages(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE sos_messages SET status = :status WHERE packetId = :packetId")
    suspend fun updateStatus(packetId: String, status: String)
}

@Dao
interface SeenPacketDao {
    @Query("SELECT EXISTS(SELECT 1 FROM seen_packets WHERE packetId = :packetId)")
    suspend fun hasSeen(packetId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markSeen(entity: SeenPacketEntity)

    @Query("DELETE FROM seen_packets WHERE seenAtMs < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox_packets ORDER BY createdAtMs ASC")
    suspend fun getAll(): List<OutboxPacketEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(packet: OutboxPacketEntity)

    @Query("DELETE FROM outbox_packets WHERE createdAtMs < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)
}
