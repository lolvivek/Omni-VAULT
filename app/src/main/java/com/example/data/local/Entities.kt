package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val email: String,
    val displayName: String,
    val signedIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val theme: String,
    val motionPreference: String,
    val memoryCollectionPaused: Boolean,
    val installedSkillsJson: String,
    val activeSkillId: String?,
    val accessLevel: String,
    val updatedAt: Long,
)

@Entity(tableName = "provider_keys")
data class ProviderKeyEntity(
    @PrimaryKey val id: String,
    val provider: String,
    val model: String,
    val baseUrl: String,
    val keyCiphertext: String,
    val keyHint: String,
    val isActive: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val instructions: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectId: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("threadId")],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val role: String,
    val content: String,
    val model: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "chat_attachments",
    foreignKeys = [
        ForeignKey(
            entity = ChatMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("messageId")],
)
data class ChatAttachmentEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String,
    val createdAt: Long,
)

@Entity(tableName = "vault_memories")
data class MemoryDocumentEntity(
    @PrimaryKey val id: String,
    val source: String,
    val name: String,
    val sourceUrl: String,
    val preview: String,
    val content: String,
    val charCount: Int,
    val createdAt: Long,
)

@Entity(tableName = "assistant_memories")
data class StructuredMemoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val body: String,
    val source: String,
    val sourceThreadId: String?,
    val projectId: String?,
    val importance: Int,
    val expiresAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "kaggle_connections")
data class KaggleConnectionEntity(
    @PrimaryKey val id: String,
    val tokenCiphertext: String,
    val tokenHint: String,
    val gpuUsedHours: Double?,
    val gpuReservedHours: Double?,
    val gpuTotalHours: Double?,
    val gpuRemainingHours: Double?,
    val refreshAt: String?,
    val fetchedAt: String?,
)

@Entity(tableName = "agent_tasks")
data class AgentTaskEntity(
    @PrimaryKey val id: String,
    val threadId: String?,
    val projectId: String?,
    val title: String,
    val objective: String,
    val mode: String,
    val status: String,
    val permissionLevel: Int,
    val progress: Int,
    val currentStep: String?,
    val result: String?,
    val error: String?,
    val model: String?,
    val stepCount: Int,
    val pendingCallJson: String?,
    val cancelRequested: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val startedAt: Long?,
    val finishedAt: Long?,
)

@Entity(
    tableName = "agent_task_events",
    foreignKeys = [
        ForeignKey(
            entity = AgentTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class AgentTaskEventEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val seq: Int,
    val kind: String,
    val message: String,
    val payloadJson: String?,
    val createdAt: Long,
)

@Entity(tableName = "notification_events")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    val body: String?,
    val taskId: String?,
    val destination: String?,
    val readAt: Long?,
    val createdAt: Long,
)
