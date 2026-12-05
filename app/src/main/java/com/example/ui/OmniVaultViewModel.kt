package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AgentTaskEntity
import com.example.data.local.AgentTaskEventEntity
import com.example.data.local.ChatAttachmentEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.KaggleConnectionEntity
import com.example.data.local.MemoryDocumentEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.ProfileEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProviderKeyEntity
import com.example.data.local.StructuredMemoryEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.network.ProviderHttpException
import com.example.domain.model.AgentAccessLevel
import com.example.domain.model.ChatAttachmentDraft
import com.example.domain.model.MemoryCategory
import com.example.domain.model.ModelProviderId
import com.example.domain.model.MotionPreference
import com.example.domain.model.PermissionLevel
import com.example.domain.model.ThemePreference
import com.example.domain.model.agentAccessInstructions
import com.example.domain.model.findAgentSkill
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class OmniVaultViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val repo = container.repository
    private val chatClient = container.chatProviderClient
    private val agentRuntime = container.agentRuntime

    val profile: StateFlow<ProfileEntity?> = repo.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<UserSettingsEntity?> = repo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val providerKeys: StateFlow<List<ProviderKeyEntity>> = repo.observeProviderKeys()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repo.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val threads: StateFlow<List<ChatThreadEntity>> = repo.observeThreads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryDocuments: StateFlow<List<MemoryDocumentEntity>> = repo.observeMemoryDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val structuredMemories: StateFlow<List<StructuredMemoryEntity>> = repo.observeStructuredMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kaggleConnection: StateFlow<KaggleConnectionEntity?> = repo.observeKaggleConnection()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tasks: StateFlow<List<AgentTaskEntity>> = repo.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repo.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allAttachments: StateFlow<List<ChatAttachmentEntity>> = repo.observeAllAttachments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = _activeThreadId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attachmentsByMessageId: StateFlow<Map<String, List<ChatAttachmentEntity>>> =
        combine(messages, allAttachments) { msgs, atts ->
            val msgIds = msgs.map { it.id }.toSet()
            atts.filter { it.messageId in msgIds }.groupBy { it.messageId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _selectedTaskId = MutableStateFlow<String?>(null)
    val selectedTaskId: StateFlow<String?> = _selectedTaskId.asStateFlow()

    val selectedTask: StateFlow<AgentTaskEntity?> = _selectedTaskId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repo.observeTask(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedTaskEvents: StateFlow<List<AgentTaskEventEntity>> = _selectedTaskId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observeTaskEvents(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _streamText = MutableStateFlow<String?>(null)
    val streamText: StateFlow<String?> = _streamText.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _draftAttachments = MutableStateFlow<List<ChatAttachmentDraft>>(emptyList())
    val draftAttachments: StateFlow<List<ChatAttachmentDraft>> = _draftAttachments.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureDefaults()
            _ready.value = true
        }
    }

    fun clearFeedback() {
        _notice.value = null
        _error.value = null
    }

    fun dismissChatError() {
        _chatError.value = null
    }

    // -------------------------------------------------------------------------
    // Auth & Settings
    // -------------------------------------------------------------------------

    fun signIn(displayName: String, email: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.signIn(displayName, email)
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Sign in failed."
            } finally {
                _busy.value = false
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.signOut()
            _activeThreadId.value = null
            _selectedTaskId.value = null
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repo.updateDisplayName(name)
            _notice.value = "Display name saved."
        }
    }

    fun updateTheme(theme: ThemePreference) {
        viewModelScope.launch {
            repo.updateTheme(theme)
            _notice.value = "${theme.label} theme saved."
        }
    }

    fun updateMotion(motion: MotionPreference) {
        viewModelScope.launch {
            repo.updateMotion(motion)
        }
    }

    fun updateAccessLevel(level: AgentAccessLevel) {
        viewModelScope.launch {
            repo.updateAccessLevel(level)
        }
    }

    // -------------------------------------------------------------------------
    // Skills
    // -------------------------------------------------------------------------

    fun installAndActivateSkill(skillId: String) {
        viewModelScope.launch {
            val current = repo.parseInstalledSkills(settings.value)
            val next = if (skillId in current) current else current + skillId
            repo.updateSkills(next, skillId)
        }
    }

    fun activateSkill(skillId: String?) {
        viewModelScope.launch {
            val current = repo.parseInstalledSkills(settings.value)
            repo.updateSkills(current, skillId)
        }
    }

    fun removeSkill(skillId: String) {
        viewModelScope.launch {
            val current = repo.parseInstalledSkills(settings.value).filter { it != skillId }
            val active = if (settings.value?.activeSkillId == skillId) null else settings.value?.activeSkillId
            repo.updateSkills(current, active)
        }
    }

    fun installedSkillIds(): List<String> = repo.parseInstalledSkills(settings.value)

    // -------------------------------------------------------------------------
    // Model Keys
    // -------------------------------------------------------------------------

    fun addProviderKey(provider: ModelProviderId, model: String, apiKey: String, baseUrl: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                repo.addProviderKey(provider, model, apiKey, baseUrl)
                _notice.value = "Model key added."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "The key could not be saved."
            } finally {
                _busy.value = false
            }
        }
    }

    fun activateProviderKey(id: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.activateProviderKey(id)
                _notice.value = "Active model updated."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That key could not be selected."
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteProviderKey(id: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.deleteProviderKey(id)
                _notice.value = "The key was deleted."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "The key could not be deleted."
            } finally {
                _busy.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Workspace Chat & Attachments
    // -------------------------------------------------------------------------

    fun openThread(thread: ChatThreadEntity) {
        _chatError.value = null
        _selectedProjectId.value = thread.projectId
        _activeThreadId.value = thread.id
    }

    fun startNewChat() {
        _chatError.value = null
        _activeThreadId.value = null
        _streamText.value = null
    }

    fun selectProject(projectId: String?) {
        _chatError.value = null
        _selectedProjectId.value = projectId
        _activeThreadId.value = null
        _streamText.value = null
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            repo.deleteThread(threadId)
            if (_activeThreadId.value == threadId) {
                _activeThreadId.value = null
                _streamText.value = null
            }
        }
    }

    fun addAttachmentsFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _chatError.value = null
            val current = _draftAttachments.value.toMutableList()
            for (uri in uris) {
                if (current.size >= com.example.data.local.OmniVaultRepository.MAX_ATTACHMENTS) {
                    _chatError.value = "Up to 3 attachments per message."
                    break
                }
                try {
                    current.add(repo.stageAttachmentFromUri(uri))
                } catch (cause: Exception) {
                    _chatError.value = cause.message ?: "Could not attach file."
                }
            }
            _draftAttachments.value = current
        }
    }

    fun removeDraftAttachment(id: String) {
        _draftAttachments.value = _draftAttachments.value.filter { it.id != id }
    }

    fun sendMessage(contentInput: String) {
        val content = contentInput.trim()
        val drafts = _draftAttachments.value
        if (_sending.value || (content.isEmpty() && drafts.isEmpty())) return

        viewModelScope.launch {
            _chatError.value = null
            val provider = repo.resolveActiveProvider()
            if (provider == null) {
                _chatError.value = "No model is connected yet. Add an API key in Model keys to start replies."
                return@launch
            }

            _sending.value = true
            _streamText.value = ""
            _draftAttachments.value = emptyList()

            try {
                val threadId = _activeThreadId.value ?: run {
                    val created = repo.createThread(
                        title = content.take(64).ifEmpty { drafts.firstOrNull()?.name ?: "New chat" },
                        projectId = _selectedProjectId.value,
                    )
                    _activeThreadId.value = created.id
                    created.id
                }

                repo.saveUserMessage(threadId, content, drafts)

                val turns = repo.buildChatTurns(threadId)
                val memory = repo.buildCombinedMemoryForPrompt()
                val projectInstructions = _selectedProjectId.value?.let { pid ->
                    projects.value.firstOrNull { it.id == pid }?.instructions.orEmpty()
                }.orEmpty()

                val currentSettings = settings.value
                val installed = repo.parseInstalledSkills(currentSettings)
                val activeSkill = currentSettings?.activeSkillId
                    ?.takeIf { it in installed }
                    ?.let { findAgentSkill(it) }
                val accessLevel = AgentAccessLevel.fromWire(currentSettings?.accessLevel)

                val systemPrompt = chatClient.buildSystemPrompt(
                    memory = memory,
                    projectInstructions = projectInstructions,
                    skillInstructions = activeSkill?.instructions.orEmpty(),
                    accessInstructions = agentAccessInstructions(accessLevel),
                )

                val replyBuilder = StringBuilder()
                chatClient.streamChat(provider, systemPrompt, turns).collect { delta ->
                    replyBuilder.append(delta)
                    _streamText.value = replyBuilder.toString()
                }

                val finalReply = replyBuilder.toString().trim()
                if (finalReply.isNotEmpty()) {
                    repo.saveAssistantMessage(threadId, finalReply, provider.model)
                }
            } catch (cause: ProviderHttpException) {
                _chatError.value = when (cause.status) {
                    401, 403 -> "The model key was rejected. Update or replace it in Model keys."
                    429 -> "The model provider is rate limited. Try again shortly."
                    else -> "The assistant request failed (${cause.status})."
                }
            } catch (cause: Exception) {
                _chatError.value = cause.message ?: "The message could not be sent."
            } finally {
                _streamText.value = null
                _sending.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Projects
    // -------------------------------------------------------------------------

    fun saveProject(id: String?, name: String, instructions: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                val saved = repo.saveProject(id, name, instructions)
                _notice.value = "\"${saved.name}\" saved. New chats in this project will use its instructions."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "The project could not be saved."
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.deleteProject(project.id)
                if (_selectedProjectId.value == project.id) _selectedProjectId.value = null
                _notice.value = "\"${project.name}\" deleted. Its chats were kept."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "The project could not be deleted."
            } finally {
                _busy.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Memory
    // -------------------------------------------------------------------------

    fun addMemoryDocument(url: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                val doc = repo.addMemoryDocumentFromUrl(url)
                _notice.value = "\"${doc.name}\" added to agent storage."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That link could not be read."
            } finally {
                _busy.value = false
            }
        }
    }

    fun addMemoryDocumentFromUri(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                val doc = repo.addMemoryDocumentFromUri(uri)
                _notice.value = "\"${doc.name}\" added to agent storage."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Could not import that file."
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveLocalStorageFile(name: String, content: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                val doc = repo.saveLocalStorageFile(name, content)
                _notice.value = "\"${doc.name}\" saved to agent storage."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That storage file could not be saved."
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteMemoryDocument(id: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repo.deleteMemoryDocument(id)
                _notice.value = "Removed from agent storage."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That file could not be removed."
            } finally {
                _busy.value = false
            }
        }
    }

    fun addStructuredMemory(category: MemoryCategory, title: String, body: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.addStructuredMemory(category, title, body, importance = 3, source = "manual")
                _notice.value = "Memory saved."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That memory could not be saved."
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteStructuredMemory(id: String) {
        viewModelScope.launch {
            repo.deleteStructuredMemory(id)
        }
    }

    fun clearStructuredMemories() {
        viewModelScope.launch {
            repo.clearStructuredMemories()
        }
    }

    fun toggleMemoryCollectionPaused() {
        viewModelScope.launch {
            val paused = settings.value?.memoryCollectionPaused == true
            repo.setMemoryCollectionPaused(!paused)
        }
    }

    // -------------------------------------------------------------------------
    // Kaggle Connector
    // -------------------------------------------------------------------------

    fun connectKaggle(apiToken: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                repo.connectKaggle(apiToken)
                _notice.value = "Kaggle connected. GPU quota is read from Kaggle."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Kaggle could not be connected."
            } finally {
                _busy.value = false
            }
        }
    }

    fun refreshKaggleQuota() {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                repo.refreshKaggleQuota()
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Kaggle quota could not be read."
            } finally {
                _busy.value = false
            }
        }
    }

    fun disconnectKaggle() {
        viewModelScope.launch {
            _busy.value = true
            try {
                repo.disconnectKaggle()
                _notice.value = "Kaggle disconnected."
            } finally {
                _busy.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tasks & Agent Runtime
    // -------------------------------------------------------------------------

    fun selectTask(taskId: String?) {
        _selectedTaskId.value = taskId
    }

    fun createTask(title: String, objective: String, level: PermissionLevel) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            _notice.value = null
            try {
                val created = repo.createTask(title, objective, level)
                _selectedTaskId.value = created.id
                _notice.value = "Task created. Press Run to let the assistant start."
            } catch (cause: Exception) {
                _error.value = cause.message ?: "That task could not be created."
            } finally {
                _busy.value = false
            }
        }
    }

    fun runTask(taskId: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                agentRuntime.runTask(taskId, approved = false)
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Could not run task."
            } finally {
                _busy.value = false
            }
        }
    }

    fun decideTaskApproval(taskId: String, approve: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                if (approve) {
                    agentRuntime.runTask(taskId, approved = true)
                } else {
                    agentRuntime.rejectApproval(taskId)
                }
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Could not process approval."
            } finally {
                _busy.value = false
            }
        }
    }

    fun pauseTask(taskId: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                agentRuntime.pauseTask(taskId)
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancelTask(taskId: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                agentRuntime.cancelTask(taskId)
            } finally {
                _busy.value = false
            }
        }
    }

    fun retryTask(taskId: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                agentRuntime.retryTask(taskId)
            } catch (cause: Exception) {
                _error.value = cause.message ?: "Could not retry task."
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                if (_selectedTaskId.value == taskId) _selectedTaskId.value = null
                repo.deleteTask(taskId)
            } finally {
                _busy.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Notifications
    // -------------------------------------------------------------------------

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repo.markAllNotificationsRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { repo.clearNotifications() }
    }

    fun decodePendingCall(raw: String?) = repo.decodePendingCall(raw)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            OmniVaultViewModel(container) as T
    }
}
