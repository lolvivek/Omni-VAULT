package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProjectEntity
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniTextField
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.navigation.WorkspaceRoute
import com.example.ui.theme.LocalOmniColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOmniColors.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var instructions by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<ProjectEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.clearFeedback()
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Projects",
        currentDestination = null,
        onNavigate = onNavigate,
        onBack = onBack,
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
                    .widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EyebrowText("Project workspaces")
                    Text(
                        text = "Give a project its own context",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                    )
                    Text(
                        text = "Each project keeps chats together and adds your instructions to every reply in those chats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (editingId != null) "Edit project" else "Create a project",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                        OmniTextField(
                            value = name,
                            onValueChange = { if (it.length <= 120) name = it },
                            label = "Project name",
                            placeholder = "Research, product launch, study plan…",
                            modifier = Modifier.testTag("project_name_input"),
                        )
                        OmniTextField(
                            value = instructions,
                            onValueChange = { if (it.length <= 12_000) instructions = it },
                            label = "Project instructions",
                            placeholder = "Describe the goal, useful context, preferred format, and constraints.",
                            singleLine = false,
                            minLines = 5,
                            maxLines = 9,
                            modifier = Modifier.testTag("project_instructions_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${instructions.length} / 12,000 characters",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (editingId != null) {
                                    OutlinedButton(
                                        onClick = {
                                            editingId = null
                                            name = ""
                                            instructions = ""
                                        },
                                        colors = secondaryButtonColors(),
                                        enabled = !busy,
                                        modifier = Modifier.testTag("project_cancel_edit_button"),
                                    ) {
                                        Text("Cancel edit")
                                    }
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveProject(editingId, name, instructions)
                                        editingId = null
                                        name = ""
                                        instructions = ""
                                    },
                                    enabled = !busy && name.trim().isNotEmpty(),
                                    colors = primaryButtonColors(),
                                    modifier = Modifier.testTag("project_save_button"),
                                ) {
                                    Text(if (busy) "Saving…" else if (editingId != null) "Save changes" else "Create project")
                                }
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Your projects", style = MaterialTheme.typography.titleLarge, color = colors.text)
                    Text("${projects.size} saved", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }

                if (projects.isEmpty()) {
                    GlassPanel {
                        Text(
                            text = "No projects yet. Create one above to set context for a group of chats.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                    }
                } else {
                    projects.forEach { project ->
                        GlassPanel {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text,
                                )
                                Text(
                                    text = project.instructions.trim().ifEmpty { "No project instructions yet." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.selectProject(project.id)
                                            onNavigate(WorkspaceRoute)
                                        },
                                        colors = primaryButtonColors(),
                                        modifier = Modifier.testTag("project_open_${project.id}"),
                                    ) {
                                        Text("Open in chat")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            editingId = project.id
                                            name = project.name
                                            instructions = project.instructions
                                            viewModel.clearFeedback()
                                        },
                                        colors = secondaryButtonColors(),
                                        enabled = !busy,
                                        modifier = Modifier.testTag("project_edit_${project.id}"),
                                    ) {
                                        Text("Edit")
                                    }
                                    TextButton(
                                        onClick = { pendingDelete = project },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("project_delete_${project.id}"),
                                    ) {
                                        Text("Delete", color = colors.danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surfaceSolid,
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("Its chats will remain in All chats.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProject(target)
                        if (editingId == target.id) {
                            editingId = null
                            name = ""
                            instructions = ""
                        }
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
