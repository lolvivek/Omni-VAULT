package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        UserSettingsEntity::class,
        ProviderKeyEntity::class,
        ProjectEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        ChatAttachmentEntity::class,
        MemoryDocumentEntity::class,
        StructuredMemoryEntity::class,
        KaggleConnectionEntity::class,
        AgentTaskEntity::class,
        AgentTaskEventEntity::class,
        NotificationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class OmniVaultDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun settingsDao(): SettingsDao
    abstract fun providerKeyDao(): ProviderKeyDao
    abstract fun projectDao(): ProjectDao
    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao
    abstract fun kaggleDao(): KaggleDao
    abstract fun agentTaskDao(): AgentTaskDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var instance: OmniVaultDatabase? = null

        fun getInstance(context: Context): OmniVaultDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniVaultDatabase::class.java,
                    "omnivault.db",
                ).build().also { instance = it }
            }
    }
}
