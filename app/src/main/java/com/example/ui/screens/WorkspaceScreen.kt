package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.ChatAttachmentEntity
import com.example.data.local.ChatThreadEntity
import com.example.domain.model.AgentAccessLevel
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.domain.model.findAgentSkill
import com.example.domain.model.findModelProviderByWire
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.AssistantOrb
import com.example.ui.components.EyebrowText
import com.example.ui.components.OmniTextField
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.ShellDestination
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusPillTone
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.navigation.ModelKeysRoute
import com.example.ui.navigation.ProjectsRoute
import com.example.ui.navigation.SkillsRoute
import com.example.ui.theme.LocalOmniColors
import com.example.voice.VoiceEngine
import java.io.File

private val PROMPT_SUGGESTIONS = listOf(
    "Summarise what is in my memory files.",
    "Draft a plan for a project I describe.",
    "Explain this error and how to fix it.",
)

private fun estimateContextWindow(modelName: String): Int {
    val lower = modelName.lowercase()
    return when {
        "gemini" in lower -> 1_000_000
        "claude" in lower -> 200_000
        "gpt-4o" in lower || "gpt-4.1" in lower || "llama-3" in lower || "qwen3" in lower || "deepseek" in lower -> 128_000
        else -> 32_000
    }
}

private fun compactTokens(value: Int): String = when {
    value >= 1_000_000 -> String.format("%.1fm", value / 1_000_000f)
    value >= 10_000 -> "${Math.round(value / 1000f)}k"
    else -> value.toString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
) {
    val colors = LocalOmniColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val voiceEngine = remember(context) { VoiceEngine(context) }

    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.release() }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val providerKeys by viewModel.providerKeys.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val attachmentsByMsg by viewModel.attachmentsByMessageId.collectAsStateWithLifecycle()
    val streamText by viewModel.streamText.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val drafts by viewModel.draftAttachments.collectAsStateWithLifecycle()
    val kaggle by viewModel.kaggleConnection.collectAsStateWithLifecycle()

    val listening by voiceEngine.listening.collectAsStateWithLifecycle()
    val speaking by voiceEngine.speaking.collectAsStateWithLifecycle()
    val voiceTranscript by voiceEngine.transcript.collectAsStateWithLifecycle()
    val voiceError by voiceEngine.error.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var voiceMode by rememberSaveable { mutableStateOf(false) }
    var swipeArmed by remember { mutableStateOf(false) }
    var lastSpokenMsgId by remember { mutableStateOf<String?>(null) }

    var threadSearch by rememberSaveable { mutableStateOf("") }
    var confirmDeleteThread by remember { mutableStateOf<ChatThreadEntity?>(null) }

    var attachMenuOpen by remember { mutableStateOf(false) }
    var modelMenuOpen by remember { mutableStateOf(false) }
    var accessMenuOpen by remember { mutableStateOf(false) }
    var projectMenuOpen by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val motionPref = MotionPreference.fromWire(settings?.motionPreference)
    val installedSkills = viewModel.installedSkillIds()
    val activeSkill = settings?.activeSkillId?.takeIf { it in installedSkills }?.let { findAgentSkill(it) }
    val accessLevel = AgentAccessLevel.fromWire(settings?.accessLevel)
    val activeKey = providerKeys.firstOrNull { it.isActive } ?: providerKeys.firstOrNull()

    val conversationChars = remember(messages, streamText) {
        messages.sumOf { it.content.length } + (streamText?.length ?: 0)
    }

    val orbState = when {
        speaking -> OrbState.SPEAKING
        listening -> OrbState.LISTENING
        sending || streamText != null -> OrbState.THINKING
        activeKey == null -> OrbState.ERROR
        else -> OrbState.IDLE
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(3),
    ) { uris ->
        viewModel.addAttachmentsFromUris(uris)
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addAttachmentsFromUris(uris)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voiceEngine.startListening(inputText) { spoken ->
                if (spoken.isNotBlank()) {
                    inputText = ""
                    viewModel.sendMessage(spoken)
                }
            }
        }
    }

    LaunchedEffect(voiceTranscript, listening) {
        if (listening && voiceTranscript.isNotBlank()) {
            inputText = voiceTranscript
        }
    }

    LaunchedEffect(messages.size, streamText) {
        val count = messages.size + (if (streamText != null || sending) 1 else 0)
        if (count > 0) {
            runCatching { listState.animateScrollToItem(count - 1) }
        }
    }

    LaunchedEffect(voiceMode, sending, streamText, messages) {
        if (!voiceMode || sending || streamText != null) return@LaunchedEffect
        val latest = messages.lastOrNull { it.role == "assistant" } ?: return@LaunchedEffect
        if (latest.id == lastSpokenMsgId || latest.content.isBlank()) return@LaunchedEffect
        lastSpokenMsgId = latest.id
        voiceEngine.speak(latest.content) {
            if (voiceMode) {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    voiceEngine.startListening("") { spoken ->
                        if (spoken.isNotBlank()) {
                            inputText = ""
                            viewModel.sendMessage(spoken)
                        }
                    }
                }
            }
        }
    }

    fun triggerVoiceStart() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        voiceEngine.startListening(inputText) { spoken ->
            if (spoken.isNotBlank()) {
                inputText = ""
                viewModel.sendMessage(spoken)
            }
        }
    }

    val swipeThresholdPx = with(density) { 70.dp.toPx() }
    val filteredThreads = remember(threads, selectedProjectId, threadSearch) {
        val needle = threadSearch.trim().lowercase()
        threads.filter { t ->
            (selectedProjectId == null || t.projectId == selectedProjectId) &&
                (needle.isEmpty() || t.title.lowercase().contains(needle))
        }
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = activeKey?.model ?: "Workspace",
        currentDestination = ShellDestination.WORKSPACE,
        onNavigate = onNavigate,
        topBarActions = {
            if (activeKey != null || kaggle != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    activeKey?.let { key ->
                        val limit = estimateContextWindow(key.model)
                        val estUsed = (conversationChars / 4) + 1800
                        val left = (limit - estUsed).coerceAtLeast(0)
                        StatusPill(text = "≈ ${compactTokens(left)}", tone = StatusPillTone.NEUTRAL)
                    }
                    kaggle?.gpuRemainingHours?.let { hrs ->
                        StatusPill(text = String.format("GPU %.1fh", hrs), tone = StatusPillTone.ACCENT)
                    }
                }
            }
        },
        drawerSidebarContent = { closeDrawer ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EyebrowText("Conversations")
                Button(
                    onClick = {
                        viewModel.startNewChat()
                        closeDrawer()
                    },
                    colors = primaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sidebar_new_chat_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New chat")
                    Spacer(Modifier.width(6.dp))
                    Text("New chat")
                }

                OmniTextField(
                    value = threadSearch,
                    onValueChange = { threadSearch = it },
                    placeholder = "Search chats",
                    modifier = Modifier.testTag("sidebar_search_chats_input"),
                )

                val selectedProj = projects.firstOrNull { it.id == selectedProjectId }
                Box {
                    OutlinedButton(
                        onClick = { projectMenuOpen = true },
                        colors = secondaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sidebar_project_filter"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(selectedProj?.name ?: "All chats", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Filter by project")
                        }
                    }
                    DropdownMenu(
                        expanded = projectMenuOpen,
                        onDismissRequest = { projectMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("All chats") },
                            onClick = {
                                viewModel.selectProject(null)
                                projectMenuOpen = false
                            },
                        )
                        projects.forEach { proj ->
                            DropdownMenuItem(
                                text = { Text(proj.name) },
                                onClick = {
                                    viewModel.selectProject(proj.id)
                                    projectMenuOpen = false
                                },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            closeDrawer()
                            onNavigate(ProjectsRoute)
                        },
                        modifier = Modifier.testTag("sidebar_projects_link"),
                    ) { Text("Projects") }
                    TextButton(
                        onClick = {
                            closeDrawer()
                            onNavigate(SkillsRoute)
                        },
                        modifier = Modifier.testTag("sidebar_skills_link"),
                    ) { Text("Skills") }
                }

                if (filteredThreads.isEmpty()) {
                    Text(
                        text = "No conversations here yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    filteredThreads.forEach { thread ->
                        val active = thread.id == activeThreadId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.accentSoft else colors.surface2,
                            border = BorderStroke(1.dp, if (active) colors.accentLine else colors.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.openThread(thread)
                                    closeDrawer()
                                }
                                .testTag("sidebar_thread_${thread.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = thread.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { confirmDeleteThread = thread },
                                    modifier = Modifier.testTag("sidebar_delete_thread_${thread.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete chat",
                                        tint = colors.muted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val empty = messages.isEmpty() && streamText == null && !sending

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 860.dp),
            ) {
                if (empty) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AssistantOrb(
                            state = orbState,
                            size = 128.dp,
                            amplitude = voiceEngine.envelope,
                            motionPreference = motionPref,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Ask OmniVault anything",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Your assistant answers with your connected model and reads your saved memory and project instructions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        Spacer(Modifier.height(18.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PROMPT_SUGGESTIONS.forEachIndexed { idx, prompt ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.line),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { inputText = prompt }
                                        .testTag("workspace_suggestion_$idx"),
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSoft,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isUser = msg.role == "user"
                            val msgAttachments = attachmentsByMsg[msg.id].orEmpty()
                            ChatBubble(
                                content = msg.content,
                                isUser = isUser,
                                modelName = msg.model,
                                attachments = msgAttachments,
                            )
                        }
                        if (streamText != null) {
                            item(key = "streaming") {
                                ChatBubble(
                                    content = streamText.orEmpty().ifEmpty { "…" },
                                    isUser = false,
                                    modelName = activeKey?.model,
                                    attachments = emptyList(),
                                )
                            }
                        } else if (sending) {
                            item(key = "thinking") {
                                ChatBubble(
                                    content = "Thinking…",
                                    isUser = false,
                                    modelName = activeKey?.model,
                                    attachments = emptyList(),
                                )
                            }
                        }
                    }
                }
            }

            val banner = voiceError ?: chatError
            if (banner != null) {
                Surface(
                    color = colors.danger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 860.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                voiceEngine.clearError()
                                viewModel.dismissChatError()
                            },
                        ) { Text("Dismiss") }
                    }
                }
            }

            Surface(
                color = colors.surfaceSolid.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, colors.line),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 860.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (drafts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            drafts.forEach { draft ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surface2,
                                    border = BorderStroke(1.dp, colors.line),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    ) {
                                        if (draft.mimeType.startsWith("image/")) {
                                            AsyncImage(
                                                model = File(draft.localPath),
                                                contentDescription = draft.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                            )
                                        } else {
                                            Icon(
                                                Icons.Outlined.Description,
                                                contentDescription = draft.name,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = draft.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 120.dp),
                                        )
                                        IconButton(
                                            onClick = { viewModel.removeDraftAttachment(draft.id) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remove ${draft.name}",
                                                tint = colors.muted,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box {
                            IconButton(
                                onClick = { attachMenuOpen = true },
                                enabled = drafts.size < 3 && !sending,
                                modifier = Modifier.testTag("workspace_attach_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.AttachFile,
                                    contentDescription = "Attach image or text file",
                                    tint = colors.textSoft,
                                )
                            }
                            DropdownMenu(
                                expanded = attachMenuOpen,
                                onDismissRequest = { attachMenuOpen = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Attach image") },
                                    onClick = {
                                        attachMenuOpen = false
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Attach text file") },
                                    onClick = {
                                        attachMenuOpen = false
                                        documentPicker.launch(arrayOf("*/*"))
                                    },
                                )
                            }
                        }

                        if (voiceMode) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.accentSoft,
                                border = BorderStroke(1.dp, colors.accentLine),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                ) {
                                    Text(
                                        text = when {
                                            inputText.isNotBlank() -> inputText
                                            listening -> "Listening…"
                                            sending || streamText != null -> "Answering…"
                                            speaking -> "Speaking…"
                                            else -> "Hold mic and talk"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            OmniTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = "Message",
                                singleLine = false,
                                maxLines = 4,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("workspace_message_input"),
                            )
                        }

                        if (!voiceMode) {
                            IconButton(
                                onClick = {
                                    val outgoing = inputText
                                    inputText = ""
                                    viewModel.sendMessage(outgoing)
                                },
                                enabled = !sending && (inputText.trim().isNotEmpty() || drafts.isNotEmpty()),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (!sending && (inputText.trim().isNotEmpty() || drafts.isNotEmpty())) {
                                            colors.accent
                                        } else {
                                            colors.surface3
                                        },
                                    )
                                    .testTag("workspace_send_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = colors.text,
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    voiceEngine.cancelListening()
                                    voiceEngine.stopSpeaking()
                                    voiceMode = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.surface2)
                                    .testTag("workspace_exit_voice_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Keyboard,
                                    contentDescription = "Switch to typing",
                                    tint = colors.text,
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        swipeArmed -> colors.accent2
                                        listening -> colors.accent
                                        else -> colors.surface2
                                    },
                                )
                                .pointerInput(sending) {
                                    if (sending) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val startY = down.position.y
                                        var armed = false
                                        swipeArmed = false
                                        triggerVoiceStart()
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            if (!armed && startY - change.position.y >= swipeThresholdPx) {
                                                armed = true
                                                swipeArmed = true
                                            }
                                        }
                                        if (armed) {
                                            lastSpokenMsgId = messages.lastOrNull { it.role == "assistant" }?.id
                                            voiceMode = true
                                        }
                                        swipeArmed = false
                                        voiceEngine.stopListeningAndSend()
                                    }
                                }
                                .testTag("workspace_mic_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Mic,
                                contentDescription = "Hold to talk, swipe up for voice mode",
                                tint = if (listening || swipeArmed) colors.text else colors.textSoft,
                            )
                        }
                    }

                    if (listening && !voiceMode) {
                        Text(
                            text = if (swipeArmed) "Release for hands-free voice mode" else "Swipe up while holding for voice mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accent,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!empty) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AssistantOrb(
                                    state = orbState,
                                    size = 22.dp,
                                    amplitude = voiceEngine.envelope,
                                    motionPreference = motionPref,
                                )
                                Text(orbState.shortText, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            }
                        }

                        val activeProject = projects.firstOrNull { it.id == selectedProjectId }
                        if (activeProject != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.accentSoft,
                                border = BorderStroke(1.dp, colors.accentLine),
                                modifier = Modifier
                                    .clickable { viewModel.selectProject(null) }
                                    .testTag("workspace_active_project_pill"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Project · ${activeProject.name} ✕",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }

                        if (activeSkill != null) {
                            StatusPill(text = "Skill · ${activeSkill.name}", tone = StatusPillTone.ACCENT)
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier
                                    .clickable { modelMenuOpen = true }
                                    .testTag("workspace_model_picker"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    val label = activeKey?.let {
                                        "${findModelProviderByWire(it.provider)?.label ?: it.provider} / ${it.model}"
                                    } ?: "Choose a model"
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Switch model", tint = colors.muted)
                                }
                            }
                            DropdownMenu(
                                expanded = modelMenuOpen,
                                onDismissRequest = { modelMenuOpen = false },
                            ) {
                                if (providerKeys.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Add a model key…") },
                                        onClick = {
                                            modelMenuOpen = false
                                            onNavigate(ModelKeysRoute)
                                        },
                                    )
                                } else {
                                    providerKeys.forEach { key ->
                                        val provName = findModelProviderByWire(key.provider)?.label ?: key.provider
                                        DropdownMenuItem(
                                            text = { Text("$provName · ${key.model}${if (key.isActive) " (Active)" else ""}") },
                                            onClick = {
                                                viewModel.activateProviderKey(key.id)
                                                modelMenuOpen = false
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Manage model keys…") },
                                        onClick = {
                                            modelMenuOpen = false
                                            onNavigate(ModelKeysRoute)
                                        },
                                    )
                                }
                            }
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier
                                    .clickable { accessMenuOpen = true }
                                    .testTag("workspace_access_picker"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(accessLevel.label, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Access level", tint = colors.muted)
                                }
                            }
                            DropdownMenu(
                                expanded = accessMenuOpen,
                                onDismissRequest = { accessMenuOpen = false },
                            ) {
                                AgentAccessLevel.entries.forEach { lvl ->
                                    DropdownMenuItem(
                                        text = { Text(lvl.label) },
                                        onClick = {
                                            viewModel.updateAccessLevel(lvl)
                                            accessMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDeleteThread?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteThread = null },
            containerColor = colors.surfaceSolid,
            title = { Text("Delete \"${target.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteThread(target.id)
                        confirmDeleteThread = null
                    },
                ) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteThread = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ChatBubble(
    content: String,
    isUser: Boolean,
    modelName: String?,
    attachments: List<ChatAttachmentEntity>,
) {
    val colors = LocalOmniColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 18.dp,
            ),
            color = if (isUser) colors.accentSoft else colors.surface,
            border = BorderStroke(1.dp, if (isUser) colors.accentLine else colors.line),
            modifier = Modifier.widthIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (attachments.isNotEmpty()) {
                    attachments.forEach { att ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = att.name,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(att.name, style = MaterialTheme.typography.bodySmall, color = colors.textSoft)
                        }
                    }
                }
                if (content.isNotBlank()) {
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.text,
                    )
                }
                if (!isUser && !modelName.isNullOrBlank()) {
                    Text(
                        text = modelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            }
        }
    }
}
