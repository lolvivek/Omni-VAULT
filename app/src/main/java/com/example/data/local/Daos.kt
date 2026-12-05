package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles LIMIT 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles LIMIT 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings LIMIT 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)
}

@Dao
interface ProviderKeyDao {
    @Query("SELECT * FROM provider_keys ORDER BY updatedAt DESC")
    fun observeKeys(): Flow<List<ProviderKeyEntity>>

    @Query("SELECT * FROM provider_keys ORDER BY updatedAt DESC")
    suspend fun getKeys(): List<ProviderKeyEntity>

    @Query("SELECT * FROM provider_keys WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveKey(): ProviderKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ProviderKeyEntity)

    @Query("UPDATE provider_keys SET isActive = 0 WHERE isActive = 1")
    suspend fun clearActive()

    @Query("UPDATE provider_keys SET isActive = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setActive(id: String, updatedAt: Long)

    @Query("DELETE FROM provider_keys WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getProjects(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE chat_threads SET projectId = NULL WHERE projectId = :projectId")
    suspend fun detachThreadsFromProject(projectId: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_threads WHERE id = :id LIMIT 1")
    suspend fun getThread(id: String): ChatThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: ChatThreadEntity)

    @Query("UPDATE chat_threads SET updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun touchThread(threadId: String, updatedAt: Long)

    @Query("DELETE FROM chat_threads WHERE id = :id")
    suspend fun deleteThread(id: String)

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC")
    fun observeMessages(threadId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentMessages(threadId: String, limit: Int): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("SELECT * FROM chat_attachments WHERE messageId IN (:messageIds) ORDER BY createdAt ASC")
    suspend fun getAttachmentsForMessages(messageIds: List<String>): List<ChatAttachmentEntity>

    @Query("SELECT * FROM chat_attachments")
    fun observeAllAttachments(): Flow<List<ChatAttachmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(attachments: List<ChatAttachmentEntity>)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM vault_memories ORDER BY createdAt DESC")
    fun observeDocuments(): Flow<List<MemoryDocumentEntity>>

    @Query("SELECT * FROM vault_memories ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentDocuments(limit: Int): List<MemoryDocumentEntity>

    @Query("SELECT * FROM vault_memories WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: String): MemoryDocumentEntity?

    @Query("SELECT * FROM vault_memories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getDocumentByName(name: String): MemoryDocumentEntity?

    @Query("SELECT COUNT(*) FROM vault_memories")
    suspend fun countDocuments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: MemoryDocumentEntity)

    @Query("DELETE FROM vault_memories WHERE sourceUrl = :sourceUrl")
    suspend fun deleteDocumentByUrl(sourceUrl: String)

    @Query("DELETE FROM vault_memories WHERE id = :id")
    suspend fun deleteDocumentById(id: String)

    @Query("SELECT * FROM assistant_memories ORDER BY importance DESC, updatedAt DESC")
    fun observeStructuredMemories(): Flow<List<StructuredMemoryEntity>>

    @Query("SELECT * FROM assistant_memories ORDER BY importance DESC, updatedAt DESC LIMIT :limit")
    suspend fun getStructuredMemories(limit: Int): List<StructuredMemoryEntity>

    @Query("SELECT * FROM assistant_memories WHERE LOWER(title) = LOWER(:title) AND category = :category LIMIT 1")
    suspend fun findDuplicateStructuredMemory(title: String, category: String): StructuredMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStructuredMemory(entity: StructuredMemoryEntity)

    @Query("DELETE FROM assistant_memories WHERE id = :id")
    suspend fun deleteStructuredMemoryById(id: String)

    @Query("DELETE FROM assistant_memories")
    suspend fun clearStructuredMemories()
}

@Dao
interface KaggleDao {
    @Query("SELECT * FROM kaggle_connections LIMIT 1")
    fun observeConnection(): Flow<KaggleConnectionEntity?>

    @Query("SELECT * FROM kaggle_connections LIMIT 1")
    suspend fun getConnection(): KaggleConnectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: KaggleConnectionEntity)

    @Query("DELETE FROM kaggle_connections")
    suspend fun deleteAll()
}

@Dao
interface AgentTaskDao {
    @Query("SELECT * FROM agent_tasks ORDER BY updatedAt DESC")
    fun observeTasks(): Flow<List<AgentTaskEntity>>

    @Query("SELECT * FROM agent_tasks ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentTasks(limit: Int): List<AgentTaskEntity>

    @Query("SELECT * FROM agent_tasks WHERE id = :id LIMIT 1")
    fun observeTask(id: String): Flow<AgentTaskEntity?>

    @Query("SELECT * FROM agent_tasks WHERE id = :id LIMIT 1")
    suspend fun getTask(id: String): AgentTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: AgentTaskEntity)

    @Update
    suspend fun updateTask(task: AgentTaskEntity)

    @Query("DELETE FROM agent_tasks WHERE id = :id")
    suspend fun deleteTask(id: String)

    @Query("SELECT * FROM agent_task_events WHERE taskId = :taskId ORDER BY seq ASC")
    fun observeEvents(taskId: String): Flow<List<AgentTaskEventEntity>>

    @Query("SELECT * FROM agent_task_events WHERE taskId = :taskId ORDER BY seq ASC LIMIT :limit")
    suspend fun getEvents(taskId: String, limit: Int): List<AgentTaskEventEntity>

    @Query("SELECT COALESCE(MAX(seq), 0) FROM agent_task_events WHERE taskId = :taskId")
    suspend fun maxSeq(taskId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: AgentTaskEventEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notification_events ORDER BY createdAt DESC LIMIT 50")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NotificationEntity)

    @Query("UPDATE notification_events SET readAt = :readAt WHERE id = :id AND readAt IS NULL")
    suspend fun markRead(id: String, readAt: Long)

    @Query("UPDATE notification_events SET readAt = :readAt WHERE readAt IS NULL")
    suspend fun markAllRead(readAt: Long)

    @Query("DELETE FROM notification_events")
    suspend fun clearAll()
}
