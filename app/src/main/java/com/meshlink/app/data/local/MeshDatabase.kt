package com.meshlink.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MessageEntity::class,
        SeenPacketEntity::class,
        OutboxPacketEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MeshDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun seenPacketDao(): SeenPacketDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile
        private var instance: MeshDatabase? = null

        fun getInstance(context: Context): MeshDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeshDatabase::class.java,
                    "meshlink_sos.db"
                ).build().also { instance = it }
            }
        }
    }
}
