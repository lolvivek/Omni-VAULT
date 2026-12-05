package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MemoryDocumentEntity
import com.example.data.local.OmniVaultRepository
import com.example.data.local.StructuredMemoryEntity
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniTextField
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.ShellDestination
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusPillTone
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalOmniColors

private fun pillToneForSource(source: MemorySourceType): StatusPillTone = when (source) {
    MemorySourceType.AGENT_WRITTEN -> StatusPillTone.ACCENT
    MemorySourceType.DEVICE_FILE, MemorySourceType.LOCAL_NOTE -> StatusPillTone.OK
    MemorySourceType.GOOGLE_DRIVE, MemorySourceType.DROPBOX -> StatusPillTone.NEUTRAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
) {
    val colors = LocalOmniColors.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val structuredMemories by viewModel.structuredMemories.collectAsStateWithLifecycle()
    val documents by viewModel.memoryDocuments.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    // Agent storage input mode: 0 = Device file, 1 = New file / paste, 2 = Cloud link
    var storageTab by rememberSaveable { mutableIntStateOf(0) }
    var fileNameInput by rememberSaveable { mutableStateOf("") }
    var fileBodyInput by rememberSaveable { mutableStateOf("") }
    var shareUrl by rememberSaveable { mutableStateOf("") }
    var storageSearch by rememberSaveable { mutableStateOf("") }
    var inspectDoc by remember { mutableStateOf<MemoryDocumentEntity?>(null) }

    // Structured memory controls
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var memTitle by rememberSaveable { mutableStateOf("") }
    var memBody by rememberSaveable { mutableStateOf("") }
    var categoryWire by rememberSaveable { mutableStateOf(MemoryCategory.PREFERENCE.wireId) }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    var confirmForget by remember { mutableStateOf<StructuredMemoryEntity?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmRemoveDoc by remember { mutableStateOf<MemoryDocumentEntity?>(null) }

    val deviceFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.addMemoryDocumentFromUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.clearFeedback()
    }

    val collectionPaused = settings?.memoryCollectionPaused == true
    val selectedCategory = MemoryCategory.fromWire(categoryWire) ?: MemoryCategory.PREFERENCE

    val totalChars = remember(documents) { documents.sumOf { it.charCount } }
    val totalKb = totalChars / 1024.0
    val estTokens = totalChars / 4
    val storageRatio = (documents.size.toFloat() / OmniVaultRepository.MAX_STORAGE_FILES.toFloat()).coerceIn(0f, 1f)

    val filteredDocs = remember(documents, storageSearch) {
        val needle = storageSearch.trim().lowercase()
        if (needle.isEmpty()) documents
        else documents.filter {
            it.name.lowercase().contains(needle) ||
                it.content.lowercase().contains(needle) ||
                it.source.lowercase().contains(needle)
        }
    }

    val filteredMemories = remember(structuredMemories, searchQuery) {
        val needle = searchQuery.trim().lowercase()
        if (needle.isEmpty()) structuredMemories
        else structuredMemories.filter {
            it.title.lowercase().contains(needle) ||
                it.body.lowercase().contains(needle) ||
                it.category.lowercase().contains(needle)
        }
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Memory",
        currentDestination = ShellDestination.MEMORY,
        onNavigate = onNavigate,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 860.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // -----------------------------------------------------------------
                // Section 1: AI Agent Persistent Storage (Primary)
                // -----------------------------------------------------------------
                GlassPanel(highlighted = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        EyebrowText("AI agent -> storage")
                        Text(
                            text = "Persistent storage for your agent",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text,
                        )
                        Text(
                            text = "Give your AI agent files, notes, specs, and cloud docs. Anything stored here is readable in every chat and accessible to your agent via list, read, and write storage tools during tasks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )

                        // Capacity bar
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface2,
                            border = BorderStroke(1.dp, colors.line),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${documents.size} / ${OmniVaultRepository.MAX_STORAGE_FILES} files stored",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.text,
                                    )
                                    Text(
                                        text = String.format("%.1f KB · ≈ %d tokens", totalKb, estTokens),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { storageRatio },
                                    color = colors.accent,
                                    trackColor = colors.surface3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                            }
                        }

                        // Segmented input tabs
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = storageTab == 0,
                                onClick = { storageTab = 0 },
                                label = { Text("From device") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.testTag("storage_tab_device"),
                            )
                            FilterChip(
                                selected = storageTab == 1,
                                onClick = { storageTab = 1 },
                                label = { Text("Create / paste file") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.testTag("storage_tab_create"),
                            )
                            FilterChip(
                                selected = storageTab == 2,
                                onClick = { storageTab = 2 },
                                label = { Text("Drive / Dropbox link") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.testTag("storage_tab_link"),
                            )
                        }

                        when (storageTab) {
                            0 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Import plain text, markdown, JSON, CSV, logs, or source code files directly from your Android device into agent storage (up to 512 KB).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                    Button(
                                        onClick = {
                                            deviceFilePicker.launch(
                                                arrayOf("text/*", "application/json", "application/xml", "*/*"),
                                            )
                                        },
                                        enabled = !busy,
                                        colors = primaryButtonColors(),
                                        modifier = Modifier.testTag("storage_pick_device_file_button"),
                                    ) {
                                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (busy) "Importing…" else "Choose file from device")
                                    }
                                }
                            }
                            1 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OmniTextField(
                                        value = fileNameInput,
                                        onValueChange = { if (it.length <= 120) fileNameInput = it },
                                        label = "File name",
                                        placeholder = "project-spec.md",
                                        modifier = Modifier.testTag("storage_new_filename_input"),
                                    )
                                    OmniTextField(
                                        value = fileBodyInput,
                                        onValueChange = { if (it.length <= 20_000) fileBodyInput = it },
                                        label = "Contents",
                                        placeholder = "Paste notes, documentation, JSON, or reference data for your AI agent…",
                                        singleLine = false,
                                        minLines = 4,
                                        maxLines = 8,
                                        modifier = Modifier.testTag("storage_new_content_input"),
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.saveLocalStorageFile(fileNameInput, fileBodyInput)
                                            fileNameInput = ""
                                            fileBodyInput = ""
                                        },
                                        enabled = !busy && fileNameInput.trim().isNotEmpty() && fileBodyInput.trim().isNotEmpty(),
                                        colors = primaryButtonColors(),
                                        modifier = Modifier.testTag("storage_save_local_file_button"),
                                    ) {
                                        Icon(Icons.Outlined.NoteAdd, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (busy) "Saving…" else "Save to agent storage")
                                    }
                                }
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OmniTextField(
                                        value = shareUrl,
                                        onValueChange = { if (it.length <= 2000) shareUrl = it },
                                        label = "Google Drive, Google Docs or Dropbox share link",
                                        placeholder = "https://docs.google.com/document/d/…",
                                        modifier = Modifier.testTag("memory_share_url_input"),
                                    )
                                    Text(
                                        text = "Use Share -> Anyone with the link -> Copy link. Text is fetched once and kept in agent storage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.addMemoryDocument(shareUrl)
                                            shareUrl = ""
                                        },
                                        enabled = !busy && shareUrl.trim().isNotEmpty(),
                                        colors = primaryButtonColors(),
                                        modifier = Modifier.testTag("memory_add_file_button"),
                                    ) {
                                        Text(if (busy) "Reading…" else "Fetch & store")
                                    }
                                }
                            }
                        }

                        if (notice != null) {
                            Text(text = notice.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.ok)
                        }
                        if (error != null) {
                            Text(text = error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.danger)
                        }

                        if (documents.isNotEmpty()) {
                            OmniTextField(
                                value = storageSearch,
                                onValueChange = { storageSearch = it },
                                placeholder = "Search stored files",
                                modifier = Modifier.testTag("storage_search_input"),
                            )
                        }

                        if (filteredDocs.isEmpty()) {
                            Text(
                                text = if (documents.isEmpty()) {
                                    "Agent storage is empty. Import a file from your device, create one above, or fetch a Drive/Dropbox link."
                                } else {
                                    "No stored files match \"$storageSearch\"."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                filteredDocs.forEach { doc ->
                                    val srcType = MemorySourceType.fromWire(doc.source)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.surface2,
                                        border = BorderStroke(1.dp, colors.line),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { inspectDoc = doc }
                                            .testTag("storage_file_${doc.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    itemVerticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = doc.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = colors.text,
                                                    )
                                                    StatusPill(
                                                        text = srcType.label,
                                                        tone = pillToneForSource(srcType),
                                                    )
                                                }
                                                Text(
                                                    text = "${doc.charCount} characters · tap to inspect",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.muted,
                                                )
                                                Text(
                                                    text = "${doc.preview}…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSoft,
                                                )
                                            }
                                            TextButton(
                                                onClick = { confirmRemoveDoc = doc },
                                                modifier = Modifier.testTag("memory_doc_remove_${doc.id}"),
                                            ) {
                                                Text("Remove", color = colors.danger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // -----------------------------------------------------------------
                // Section 2: Structured Memories (Facts & Preferences)
                // -----------------------------------------------------------------
                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EyebrowText("Agent -> facts & rules")
                        Text(
                            text = "Structured memories",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                        Text(
                            text = "Short preferences, facts, and instructions saved by you or your agent. Read into every reply alongside your stored files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )

                        OmniTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search facts & rules",
                            modifier = Modifier.testTag("memory_search_input"),
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val exported = structuredMemories.joinToString("\n\n") {
                                        "[${it.category}] ${it.title}\n${it.body}"
                                    }
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "OmniVault Memories")
                                        putExtra(Intent.EXTRA_TEXT, exported)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Export memories"))
                                },
                                enabled = structuredMemories.isNotEmpty(),
                                colors = secondaryButtonColors(),
                                modifier = Modifier.testTag("memory_export_button"),
                            ) { Text("Export") }

                            OutlinedButton(
                                onClick = { viewModel.toggleMemoryCollectionPaused() },
                                enabled = !busy,
                                colors = secondaryButtonColors(),
                                modifier = Modifier.testTag("memory_pause_toggle_button"),
                            ) { Text(if (collectionPaused) "Resume collection" else "Pause collection") }

                            TextButton(
                                onClick = { confirmClearAll = true },
                                enabled = !busy && structuredMemories.isNotEmpty(),
                                modifier = Modifier.testTag("memory_clear_all_button"),
                            ) {
                                Text("Clear all", color = colors.danger)
                            }
                        }

                        Text(
                            text = if (collectionPaused) {
                                "Collection is paused: the agent will not auto-save new facts, existing ones are still used."
                            } else {
                                "${structuredMemories.size} saved fact${if (structuredMemories.size == 1) "" else "s"} · collection is on."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )

                        if (filteredMemories.isEmpty()) {
                            Text(
                                text = "No facts saved yet. Add one below, or let the assistant save one in a task.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                filteredMemories.forEach { item ->
                                    val catLabel = MemoryCategory.fromWire(item.category)?.label ?: item.category
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.surface2,
                                        border = BorderStroke(1.dp, colors.line),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.text,
                                                )
                                                Text(
                                                    text = "$catLabel · importance ${item.importance} · ${item.source}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.muted,
                                                )
                                                Text(
                                                    text = item.body,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSoft,
                                                )
                                            }
                                            TextButton(
                                                onClick = { confirmForget = item },
                                                modifier = Modifier.testTag("memory_forget_${item.id}"),
                                            ) {
                                                Text("Forget", color = colors.danger)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Add a fact or rule",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            modifier = Modifier.padding(top = 6.dp),
                        )

                        OmniTextField(
                            value = memTitle,
                            onValueChange = { if (it.length <= 160) memTitle = it },
                            label = "Title",
                            placeholder = "Prefers short answers in the morning",
                            modifier = Modifier.testTag("memory_add_title_input"),
                        )

                        OmniTextField(
                            value = memBody,
                            onValueChange = { if (it.length <= 4000) memBody = it },
                            label = "Detail",
                            placeholder = "I like one-line summaries before 10am, detail after that.",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.testTag("memory_add_body_input"),
                        )

                        Box {
                            OutlinedButton(
                                onClick = { categoryMenuOpen = true },
                                colors = secondaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("memory_category_dropdown"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Category: ${selectedCategory.label}")
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Select category")
                                }
                            }
                            DropdownMenu(
                                expanded = categoryMenuOpen,
                                onDismissRequest = { categoryMenuOpen = false },
                            ) {
                                MemoryCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            categoryWire = cat.wireId
                                            categoryMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.addStructuredMemory(selectedCategory, memTitle, memBody)
                                memTitle = ""
                                memBody = ""
                            },
                            enabled = !busy && memTitle.trim().isNotEmpty() && memBody.trim().isNotEmpty(),
                            colors = primaryButtonColors(),
                            modifier = Modifier.testTag("memory_save_structured_button"),
                        ) {
                            Text(if (busy) "Saving…" else "Save fact")
                        }
                    }
                }
            }
        }
    }

    inspectDoc?.let { doc ->
        val srcType = MemorySourceType.fromWire(doc.source)
        Dialog(
            onDismissRequest = { inspectDoc = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceSolid,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 560.dp)
                    .heightIn(max = 640.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            EyebrowText(srcType.label)
                            Text(
                                text = doc.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text,
                            )
                            Text(
                                text = "${doc.charCount} characters",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, doc.name)
                                        putExtra(Intent.EXTRA_TEXT, doc.content)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share ${doc.name}"))
                                },
                                modifier = Modifier.testTag("storage_inspect_share"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share file text", tint = colors.textSoft)
                            }
                            IconButton(
                                onClick = { inspectDoc = null },
                                modifier = Modifier.testTag("storage_inspect_close"),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.muted)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceInput,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 420.dp),
                    ) {
                        Text(
                            text = doc.content,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSoft,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (srcType == MemorySourceType.LOCAL_NOTE || srcType == MemorySourceType.DEVICE_FILE || srcType == MemorySourceType.AGENT_WRITTEN) {
                            OutlinedButton(
                                onClick = {
                                    fileNameInput = doc.name
                                    fileBodyInput = doc.content
                                    storageTab = 1
                                    inspectDoc = null
                                },
                                colors = secondaryButtonColors(),
                                modifier = Modifier.testTag("storage_inspect_edit"),
                            ) {
                                Text("Edit file")
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        TextButton(
                            onClick = {
                                val target = doc
                                inspectDoc = null
                                confirmRemoveDoc = target
                            },
                        ) {
                            Text("Remove from storage", color = colors.danger)
                        }
                    }
                }
            }
        }
    }

    confirmForget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmForget = null },
            containerColor = colors.surfaceSolid,
            title = { Text("Forget \"${target.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStructuredMemory(target.id)
                        confirmForget = null
                    },
                ) { Text("Forget", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmForget = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = colors.surfaceSolid,
            title = { Text("Delete all ${structuredMemories.size} saved facts?") },
            text = { Text("This removes structured memories only; files in agent storage will be kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearStructuredMemories()
                        confirmClearAll = false
                    },
                ) { Text("Delete all", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") }
            },
        )
    }

    confirmRemoveDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { confirmRemoveDoc = null },
            containerColor = colors.surfaceSolid,
            title = { Text("Remove \"${doc.name}\"?") },
            text = { Text("Remove this file from your AI agent's storage?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMemoryDocument(doc.id)
                        confirmRemoveDoc = null
                    },
                ) { Text("Remove", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveDoc = null }) { Text("Cancel") }
            },
        )
    }
}
