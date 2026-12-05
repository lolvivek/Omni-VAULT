package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.network.ChatTurn
import com.example.data.network.KaggleClient
import com.example.data.network.MemorySourceClient
import com.example.data.network.ResolvedProviderConfig
import com.example.data.security.KeyVault
import com.example.domain.model.AgentAccessLevel
import com.example.domain.model.ChatAttachmentDraft
import com.example.domain.model.KaggleQuota
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.ModelProviderId
import com.example.domain.model.MotionPreference
import com.example.domain.model.NotificationKind
import com.example.domain.model.PendingToolCall
import com.example.domain.model.PermissionLevel
import com.example.domain.model.TaskEventKind
import com.example.domain.model.TaskStatus
import com.example.domain.model.ThemePreference
import com.example.domain.model.findModelProvider
import com.example.domain.model.findModelProviderByWire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class OmniVaultRepository(
    private val context: Context,
    private val db: OmniVaultDatabase,
    private val memorySourceClient: MemorySourceClient,
    private val kaggleClient: KaggleClient,
) {
    companion object {
        const val MAX_ATTACHMENTS = 3
        const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
        const val MAX_TEXT_BYTES = 200 * 1024
        const val MAX_STORAGE_FILES = 40
        private const val MAX_STORAGE_BYTES = 512 * 1024
        private const val MAX_STORAGE_CHARS_PER_FILE = 20_000
        private const val MAX_MEMORY_PROMPT_CHARS = 12_000
        private const val MAX_CONTEXT_IMAGES = 4
        private const val MAX_CONTEXT_IMAGE_BYTES = 12 * 1024 * 1024
        private const val MAX_CONTEXT_TEXT_CHARS = 40_000
        private const val MAX_TEXT_CHARS_PER_FILE = 20_000
        private val IMAGE_MIME_TYPES = setOf("image/png", "image/jpeg", "image/webp", "image/gif")
    }

    private val json = Json { ignoreUnknownKeys = true }

    // -------------------------------------------------------------------------
    // Profile & Settings
    // -------------------------------------------------------------------------

    fun observeProfile(): Flow<ProfileEntity?> = db.profileDao().observeProfile()
    fun observeSettings(): Flow<UserSettingsEntity?> = db.settingsDao().observeSettings()

    suspend fun ensureDefaults() {
        val now = System.currentTimeMillis()
        if (db.profileDao().getProfile() == null) {
            db.profileDao().upsert(
                ProfileEntity(
                    id = "local-user",
                    email = "owner@omnivault.local",
                    displayName = "OmniVault User",
                    signedIn = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        if (db.settingsDao().getSettings() == null) {
            db.settingsDao().upsert(
                UserSettingsEntity(
                    userId = "local-user",
                    theme = ThemePreference.DARK.wireId,
                    motionPreference = MotionPreference.SYSTEM.wireId,
                    memoryCollectionPaused = false,
                    installedSkillsJson = "[]",
                    activeSkillId = null,
                    accessLevel = AgentAccessLevel.CHAT_ONLY.wireId,
                    updatedAt = now,
                ),
            )
        }
    }

    suspend fun signIn(displayName: String, email: String) {
        val existing = db.profileDao().getProfile()
        val now = System.currentTimeMillis()
        val cleanName = displayName.trim().ifEmpty { "OmniVault User" }.take(120)
        val cleanEmail = email.trim().ifEmpty { "owner@omnivault.local" }.take(160)
        db.profileDao().upsert(
            ProfileEntity(
                id = existing?.id ?: "local-user",
                email = cleanEmail,
                displayName = cleanName,
                signedIn = true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        ensureDefaults()
    }

    suspend fun signOut() {
        val existing = db.profileDao().getProfile() ?: return
        db.profileDao().upsert(existing.copy(signedIn = false, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateDisplayName(name: String) {
        val existing = db.profileDao().getProfile() ?: return
        val clean = name.trim().take(120)
        if (clean.isEmpty()) return
        db.profileDao().upsert(existing.copy(displayName = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateTheme(theme: ThemePreference) {
        ensureDefaults()
        val current = db.settingsDao().getSettings() ?: return
        db.settingsDao().upsert(current.copy(theme = theme.wireId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateMotion(motion: MotionPreference) {
        ensureDefaults()
        val current = db.settingsDao().getSettings() ?: return
        db.settingsDao().upsert(current.copy(motionPreference = motion.wireId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateAccessLevel(level: AgentAccessLevel) {
        ensureDefaults()
        val current = db.settingsDao().getSettings() ?: return
        db.settingsDao().upsert(current.copy(accessLevel = level.wireId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateSkills(installedIds: List<String>, activeId: String?) {
        ensureDefaults()
        val current = db.settingsDao().getSettings() ?: return
        db.settingsDao().upsert(
            current.copy(
                installedSkillsJson = json.encodeToString(installedIds.distinct()),
                activeSkillId = activeId,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    fun parseInstalledSkills(settings: UserSettingsEntity?): List<String> {
        val raw = settings?.installedSkillsJson ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    // -------------------------------------------------------------------------
    // Model Provider Keys
    // -------------------------------------------------------------------------

    fun observeProviderKeys(): Flow<List<ProviderKeyEntity>> = db.providerKeyDao().observeKeys()

    suspend fun addProviderKey(
        provider: ModelProviderId,
        modelInput: String,
        apiKeyInput: String,
        baseUrlInput: String,
    ) {
        val option = findModelProvider(provider)
        val trimmedKey = apiKeyInput.trim()
        require(trimmedKey.length in 8..400 && !trimmedKey.any { it.isWhitespace() }) {
            "The key must be 8 to 400 characters with no spaces."
        }
        val baseUrl = baseUrlInput.trim().trimEnd('/').ifEmpty { option.baseUrl }
        require(baseUrl.isNotEmpty() && (baseUrl.startsWith("https://") || baseUrl.startsWith("http://localhost") || baseUrl.startsWith("http://127.0.0.1"))) {
            "Endpoint must start with https:// (or http://localhost)."
        }
        val model = modelInput.trim().ifEmpty { option.defaultModel }
        require(model.isNotEmpty() && model.length <= 120) {
            "Model name is required."
        }

        val hasActive = db.providerKeyDao().getActiveKey() != null
        val entity = ProviderKeyEntity(
            id = UUID.randomUUID().toString(),
            provider = provider.wireId,
            model = model,
            baseUrl = baseUrl,
            keyCiphertext = KeyVault.encrypt(trimmedKey),
            keyHint = trimmedKey.takeLast(4),
            isActive = !hasActive,
            updatedAt = System.currentTimeMillis(),
        )
        db.providerKeyDao().insert(entity)
    }

    suspend fun activateProviderKey(id: String) {
        db.providerKeyDao().clearActive()
        db.providerKeyDao().setActive(id, System.currentTimeMillis())
    }

    suspend fun deleteProviderKey(id: String) {
        db.providerKeyDao().deleteById(id)
        if (db.providerKeyDao().getActiveKey() == null) {
            db.providerKeyDao().getKeys().firstOrNull()?.let { next ->
                db.providerKeyDao().setActive(next.id, System.currentTimeMillis())
            }
        }
    }

    suspend fun resolveActiveProvider(): ResolvedProviderConfig? {
        val active = db.providerKeyDao().getActiveKey() ?: db.providerKeyDao().getKeys().firstOrNull() ?: return null
        val apiKey = KeyVault.decrypt(active.keyCiphertext) ?: return null
        val option = findModelProviderByWire(active.provider)
        val baseUrl = active.baseUrl.ifBlank { option?.baseUrl.orEmpty() }
        if (baseUrl.isBlank()) return null
        return ResolvedProviderConfig(
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = active.model.ifBlank { option?.defaultModel.orEmpty() },
            api = option?.api ?: com.example.domain.model.ProviderApi.OPENAI,
        )
    }

    // -------------------------------------------------------------------------
    // Projects
    // -------------------------------------------------------------------------

    fun observeProjects(): Flow<List<ProjectEntity>> = db.projectDao().observeProjects()

    suspend fun saveProject(id: String?, name: String, instructions: String): ProjectEntity {
        val cleanName = name.trim().take(120)
        require(cleanName.isNotEmpty()) { "Project name is required." }
        val cleanInstructions = instructions.trim().take(12_000)
        val now = System.currentTimeMillis()
        val existing = if (id != null) db.projectDao().getProjectById(id) else null
        val entity = ProjectEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            instructions = cleanInstructions,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        db.projectDao().upsert(entity)
        return entity
    }

    suspend fun deleteProject(id: String) {
        db.projectDao().detachThreadsFromProject(id)
        db.projectDao().deleteById(id)
    }

    // -------------------------------------------------------------------------
    // Chat Threads, Messages, Attachments
    // -------------------------------------------------------------------------

    fun observeThreads(): Flow<List<ChatThreadEntity>> = db.chatDao().observeThreads()
    fun observeMessages(threadId: String): Flow<List<ChatMessageEntity>> = db.chatDao().observeMessages(threadId)
    fun observeAllAttachments(): Flow<List<ChatAttachmentEntity>> = db.chatDao().observeAllAttachments()

    suspend fun createThread(title: String, projectId: String?): ChatThreadEntity {
        val now = System.currentTimeMillis()
        val thread = ChatThreadEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim().take(120).ifEmpty { "New chat" },
            projectId = projectId,
            createdAt = now,
            updatedAt = now,
        )
        db.chatDao().upsertThread(thread)
        return thread
    }

    suspend fun deleteThread(id: String) = withContext(Dispatchers.IO) {
        val msgIds = db.chatDao().getRecentMessages(id, 500).map { it.id }
        if (msgIds.isNotEmpty()) {
            val attachments = db.chatDao().getAttachmentsForMessages(msgIds)
            for (att in attachments) {
                runCatching { File(att.localPath).delete() }
            }
        }
        db.chatDao().deleteThread(id)
    }

    suspend fun saveUserMessage(
        threadId: String,
        content: String,
        attachments: List<ChatAttachmentDraft>,
    ): ChatMessageEntity {
        val now = System.currentTimeMillis()
        val msg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            role = "user",
            content = content,
            model = null,
            createdAt = now,
        )
        db.chatDao().insertMessage(msg)
        if (attachments.isNotEmpty()) {
            db.chatDao().insertAttachments(
                attachments.map { draft ->
                    ChatAttachmentEntity(
                        id = draft.id,
                        messageId = msg.id,
                        name = draft.name,
                        mimeType = draft.mimeType,
                        sizeBytes = draft.sizeBytes,
                        localPath = draft.localPath,
                        createdAt = now,
                    )
                },
            )
        }
        db.chatDao().touchThread(threadId, now)
        return msg
    }

    suspend fun saveAssistantMessage(threadId: String, content: String, model: String): ChatMessageEntity {
        val now = System.currentTimeMillis()
        val msg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            role = "assistant",
            content = content,
            model = model,
            createdAt = now,
        )
        db.chatDao().insertMessage(msg)
        db.chatDao().touchThread(threadId, now)
        return msg
    }

    suspend fun stageAttachmentFromUri(uri: Uri): ChatAttachmentDraft = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "attachment"
        var size = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }

        val mime = normalizeMime(rawMime, name)
        val isImage = mime in IMAGE_MIME_TYPES
        val isText = isTextMime(mime, name)
        require(isImage || isText) {
            "$name is not a supported image (PNG, JPG, WebP, GIF) or text file."
        }

        val maxBytes = if (isImage) MAX_IMAGE_BYTES else MAX_TEXT_BYTES
        require(size <= maxBytes) {
            "$name exceeds the ${if (isImage) "5 MB" else "200 KB"} attachment limit."
        }

        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val dest = File(dir, "${id}_$safeName")

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val buf = input.readBytes()
            require(buf.size <= maxBytes) {
                "$name exceeds the ${if (isImage) "5 MB" else "200 KB"} attachment limit."
            }
            dest.writeBytes(buf)
            buf.size.toLong()
        } ?: error("Could not read $name.")

        ChatAttachmentDraft(
            id = id,
            name = name.take(200),
            mimeType = mime,
            sizeBytes = bytes,
            localPath = dest.absolutePath,
        )
    }

    private fun normalizeMime(rawMime: String, name: String): String {
        val lower = rawMime.lowercase()
        if (lower in IMAGE_MIME_TYPES || lower.startsWith("text/")) return lower
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "md", "markdown" -> "text/markdown"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "txt", "kt", "ts", "tsx", "js", "py", "xml", "yaml", "yml", "sql", "log" -> "text/plain"
            else -> lower
        }
    }

    private fun isTextMime(mime: String, name: String): Boolean {
        if (mime.startsWith("text/")) return true
        if (mime == "application/json" || mime == "application/xml" || mime == "application/javascript") return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("txt", "md", "json", "csv", "log", "kt", "py", "ts", "js", "xml", "yaml", "yml", "sql")
    }

    suspend fun buildChatTurns(threadId: String): List<ChatTurn> = withContext(Dispatchers.IO) {
        val rows = db.chatDao().getRecentMessages(threadId, 20).reversed()
        val ids = rows.map { it.id }
        val attachments = if (ids.isEmpty()) emptyList() else db.chatDao().getAttachmentsForMessages(ids)
        val grouped = attachments.groupBy { it.messageId }

        var imageBudget = MAX_CONTEXT_IMAGES
        var imageBytes = 0L
        var textBudget = MAX_CONTEXT_TEXT_CHARS

        rows.map { row ->
            val files = grouped[row.id].orEmpty()
            if (row.role == "assistant" || files.isEmpty()) {
                ChatTurn(row.role, row.content)
            } else {
                val images = mutableListOf<String>()
                var text = row.content
                for (file in files) {
                    val f = File(file.localPath)
                    if (!f.exists()) continue
                    if (file.mimeType in IMAGE_MIME_TYPES) {
                        if (imageBudget <= 0 || imageBytes + file.sizeBytes > MAX_CONTEXT_IMAGE_BYTES) continue
                        runCatching {
                            val bytes = f.readBytes()
                            imageBytes += bytes.size
                            imageBudget -= 1
                            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            images.add("data:${file.mimeType};base64,$b64")
                        }
                    } else if (textBudget > 0) {
                        runCatching {
                            val body = f.readText(Charsets.UTF_8).take(minOf(textBudget, MAX_TEXT_CHARS_PER_FILE))
                            textBudget -= body.length
                            text += "\n\nFile: ${file.name}\n```\n$body\n```"
                        }
                    }
                }
                ChatTurn(row.role, text.trim(), images)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Memory Documents + Structured Memories
    // -------------------------------------------------------------------------

    fun observeMemoryDocuments(): Flow<List<MemoryDocumentEntity>> = db.memoryDao().observeDocuments()
    fun observeStructuredMemories(): Flow<List<StructuredMemoryEntity>> = db.memoryDao().observeStructuredMemories()

    suspend fun addMemoryDocumentFromUrl(url: String): MemoryDocumentEntity {
        val doc = memorySourceClient.readMemoryDocument(url)
        db.memoryDao().deleteDocumentByUrl(doc.sourceUrl)
        val count = db.memoryDao().countDocuments()
        require(count < MAX_STORAGE_FILES) { "Storage is full ($MAX_STORAGE_FILES files max). Remove a file first." }
        val entity = MemoryDocumentEntity(
            id = UUID.randomUUID().toString(),
            source = doc.source.wireId,
            name = doc.name,
            sourceUrl = doc.sourceUrl,
            preview = doc.text.take(160),
            content = doc.text,
            charCount = doc.text.length,
            createdAt = System.currentTimeMillis(),
        )
        db.memoryDao().insertDocument(entity)
        return entity
    }

    suspend fun addMemoryDocumentFromUri(uri: Uri): MemoryDocumentEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "storage-file.txt"
        var size = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }

        val mime = normalizeMime(rawMime, name)
        require(isTextMime(mime, name)) {
            "$name is not a plain-text, markdown, JSON, CSV, or code file."
        }
        require(size <= MAX_STORAGE_BYTES) {
            "$name is larger than 512 KB."
        }

        val rawBytes = resolver.openInputStream(uri)?.use { input ->
            val buf = input.readBytes()
            require(buf.size <= MAX_STORAGE_BYTES) { "$name is larger than 512 KB." }
            buf
        } ?: error("Could not read $name.")

        val text = rawBytes.toString(Charsets.UTF_8)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
            .take(MAX_STORAGE_CHARS_PER_FILE)

        require(text.isNotEmpty()) { "$name has no readable text." }

        saveLocalStorageFile(
            name = name.take(120),
            content = text,
            source = MemorySourceType.DEVICE_FILE,
        )
    }

    suspend fun saveLocalStorageFile(
        name: String,
        content: String,
        source: MemorySourceType = MemorySourceType.LOCAL_NOTE,
    ): MemoryDocumentEntity {
        val cleanName = name.trim().take(120)
        val cleanBody = content
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
            .take(MAX_STORAGE_CHARS_PER_FILE)
        require(cleanName.isNotEmpty()) { "Give the storage file a name." }
        require(cleanBody.isNotEmpty()) { "Storage file content cannot be empty." }

        val existing = db.memoryDao().getDocumentByName(cleanName)
        if (existing == null) {
            val count = db.memoryDao().countDocuments()
            require(count < MAX_STORAGE_FILES) {
                "Storage is full ($MAX_STORAGE_FILES files max). Remove a file first."
            }
        }

        val entity = MemoryDocumentEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            source = source.wireId,
            name = cleanName,
            sourceUrl = "vault://${cleanName.lowercase()}",
            preview = cleanBody.take(160),
            content = cleanBody,
            charCount = cleanBody.length,
            createdAt = System.currentTimeMillis(),
        )
        db.memoryDao().insertDocument(entity)
        return entity
    }

    suspend fun deleteMemoryDocument(id: String) {
        db.memoryDao().deleteDocumentById(id)
    }

    suspend fun addStructuredMemory(
        category: MemoryCategory,
        title: String,
        body: String,
        importance: Int = 3,
        source: String = "manual",
    ): StructuredMemoryEntity? {
        val cleanTitle = title.trim().take(160)
        val cleanBody = body.trim().take(4000)
        require(cleanTitle.isNotEmpty() && cleanBody.isNotEmpty()) { "Title and detail are required." }

        val settings = db.settingsDao().getSettings()
        if (settings?.memoryCollectionPaused == true && source != "manual") {
            return null
        }

        val dup = db.memoryDao().findDuplicateStructuredMemory(cleanTitle, category.wireId)
        if (dup != null && source == "tool") {
            return null
        }

        val now = System.currentTimeMillis()
        val entity = StructuredMemoryEntity(
            id = UUID.randomUUID().toString(),
            category = category.wireId,
            title = cleanTitle,
            body = cleanBody,
            source = source,
            sourceThreadId = null,
            projectId = null,
            importance = importance.coerceIn(1, 5),
            expiresAt = null,
            createdAt = now,
            updatedAt = now,
        )
        db.memoryDao().insertStructuredMemory(entity)
        return entity
    }

    suspend fun deleteStructuredMemory(id: String) {
        db.memoryDao().deleteStructuredMemoryById(id)
    }

    suspend fun clearStructuredMemories() {
        db.memoryDao().clearStructuredMemories()
    }

    suspend fun setMemoryCollectionPaused(paused: Boolean) {
        ensureDefaults()
        val current = db.settingsDao().getSettings() ?: return
        db.settingsDao().upsert(current.copy(memoryCollectionPaused = paused, updatedAt = System.currentTimeMillis()))
    }

    suspend fun buildCombinedMemoryForPrompt(): String {
        val now = System.currentTimeMillis()
        val structured = db.memoryDao().getStructuredMemories(20)
            .filter { it.expiresAt == null || it.expiresAt > now }
            .take(10)
            .joinToString("\n") { "- [${it.category}] ${it.title}: ${it.body.take(400)}" }
            .take(3000)

        val docs = db.memoryDao().getRecentDocuments(8)
        var budget = MAX_MEMORY_PROMPT_CHARS
        val docParts = mutableListOf<String>()
        for (doc in docs) {
            if (budget <= 0) break
            val body = doc.content.take(budget)
            if (body.isBlank()) continue
            budget -= body.length
            docParts.add("### ${doc.name}\n$body")
        }
        val docsText = docParts.joinToString("\n\n")

        return listOf(structured, docsText).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    // -------------------------------------------------------------------------
    // Kaggle Quota
    // -------------------------------------------------------------------------

    fun observeKaggleConnection(): Flow<KaggleConnectionEntity?> = db.kaggleDao().observeConnection()

    suspend fun connectKaggle(apiToken: String): KaggleQuota {
        val clean = apiToken.trim()
        require(clean.length in 16..4096 && !clean.any { it.isWhitespace() }) {
            "Kaggle API token must be 16 to 4096 characters with no spaces."
        }
        val quota = kaggleClient.fetchQuota(clean)
        db.kaggleDao().upsert(
            KaggleConnectionEntity(
                id = "kaggle",
                tokenCiphertext = KeyVault.encrypt(clean),
                tokenHint = clean.takeLast(4),
                gpuUsedHours = quota.gpuUsedHours,
                gpuReservedHours = quota.gpuReservedHours,
                gpuTotalHours = quota.gpuTotalHours,
                gpuRemainingHours = quota.gpuRemainingHours,
                refreshAt = quota.refreshAt,
                fetchedAt = quota.fetchedAt,
            ),
        )
        return quota
    }

    suspend fun refreshKaggleQuota(): KaggleQuota? {
        val current = db.kaggleDao().getConnection() ?: return null
        val token = KeyVault.decrypt(current.tokenCiphertext) ?: return null
        val quota = kaggleClient.fetchQuota(token)
        db.kaggleDao().upsert(
            current.copy(
                gpuUsedHours = quota.gpuUsedHours,
                gpuReservedHours = quota.gpuReservedHours,
                gpuTotalHours = quota.gpuTotalHours,
                gpuRemainingHours = quota.gpuRemainingHours,
                refreshAt = quota.refreshAt,
                fetchedAt = quota.fetchedAt,
            ),
        )
        return quota
    }

    suspend fun disconnectKaggle() {
        db.kaggleDao().deleteAll()
    }

    // -------------------------------------------------------------------------
    // Tasks & Notifications
    // -------------------------------------------------------------------------

    fun observeTasks(): Flow<List<AgentTaskEntity>> = db.agentTaskDao().observeTasks()
    fun observeTask(id: String): Flow<AgentTaskEntity?> = db.agentTaskDao().observeTask(id)
    fun observeTaskEvents(taskId: String): Flow<List<AgentTaskEventEntity>> = db.agentTaskDao().observeEvents(taskId)
    fun observeNotifications(): Flow<List<NotificationEntity>> = db.notificationDao().observeNotifications()

    suspend fun createTask(title: String, objective: String, permissionLevel: PermissionLevel): AgentTaskEntity {
        val cleanTitle = title.trim().take(160)
        val cleanObjective = objective.trim().take(4000)
        require(cleanTitle.isNotEmpty() && cleanObjective.isNotEmpty()) {
            "A task needs a title and a description of what finishing looks like."
        }
        val now = System.currentTimeMillis()
        val task = AgentTaskEntity(
            id = UUID.randomUUID().toString(),
            threadId = null,
            projectId = null,
            title = cleanTitle,
            objective = cleanObjective,
            mode = if (permissionLevel == PermissionLevel.AUTONOMOUS) "autonomous" else "agent",
            status = TaskStatus.QUEUED.wireId,
            permissionLevel = permissionLevel.level,
            progress = 0,
            currentStep = null,
            result = null,
            error = null,
            model = null,
            stepCount = 0,
            pendingCallJson = null,
            cancelRequested = false,
            createdAt = now,
            updatedAt = now,
            startedAt = null,
            finishedAt = null,
        )
        db.agentTaskDao().upsertTask(task)
        return task
    }

    suspend fun deleteTask(id: String) = db.agentTaskDao().deleteTask(id)

    suspend fun pushTaskEvent(taskId: String, kind: TaskEventKind, message: String, payloadJson: String? = null) {
        val nextSeq = db.agentTaskDao().maxSeq(taskId) + 1
        db.agentTaskDao().insertEvent(
            AgentTaskEventEntity(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                seq = nextSeq,
                kind = kind.wireId,
                message = message.take(4000),
                payloadJson = payloadJson,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addNotification(
        kind: NotificationKind,
        title: String,
        body: String?,
        taskId: String? = null,
        destination: String? = "tasks",
    ) {
        db.notificationDao().insert(
            NotificationEntity(
                id = UUID.randomUUID().toString(),
                kind = kind.wireId,
                title = title,
                body = body,
                taskId = taskId,
                destination = destination,
                readAt = null,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun markNotificationRead(id: String) = db.notificationDao().markRead(id, System.currentTimeMillis())
    suspend fun markAllNotificationsRead() = db.notificationDao().markAllRead(System.currentTimeMillis())
    suspend fun clearNotifications() = db.notificationDao().clearAll()

    fun decodePendingCall(raw: String?): PendingToolCall? =
        if (raw.isNullOrBlank()) null else runCatching { json.decodeFromString<PendingToolCall>(raw) }.getOrNull()

    fun encodePendingCall(call: PendingToolCall?): String? =
        if (call == null) null else json.encodeToString(call)
}
