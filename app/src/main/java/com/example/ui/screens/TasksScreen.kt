package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AgentTaskEntity
import com.example.domain.model.PermissionLevel
import com.example.domain.model.TaskStatus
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

private fun toneForStatus(status: TaskStatus): StatusPillTone = when (status) {
    TaskStatus.COMPLETED -> StatusPillTone.OK
    TaskStatus.AWAITING_APPROVAL -> StatusPillTone.WARN
    TaskStatus.FAILED -> StatusPillTone.DANGER
    TaskStatus.RUNNING -> StatusPillTone.ACCENT
    else -> StatusPillTone.NEUTRAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
) {
    val colors = LocalOmniColors.current
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val selectedTask by viewModel.selectedTask.collectAsStateWithLifecycle()
    val selectedEvents by viewModel.selectedTaskEvents.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var title by rememberSaveable { mutableStateOf("") }
    var objective by rememberSaveable { mutableStateOf("") }
    var levelValue by rememberSaveable { mutableIntStateOf(PermissionLevel.ASK_EVERY_ACTION.level) }
    var levelMenuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<AgentTaskEntity?>(null) }

    val selectedLevel = PermissionLevel.fromLevel(levelValue)

    LaunchedEffect(Unit) {
        viewModel.clearFeedback()
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Tasks",
        currentDestination = ShellDestination.TASKS,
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
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EyebrowText("Agent -> tasks")
                        Text(
                            text = "Work the assistant can carry out",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text,
                        )
                        Text(
                            text = "A task is a goal plus a permission level. The assistant plans it one step at a time, uses its tools, and writes every step to the log below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )

                        if (error != null) {
                            Text(text = error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.danger)
                        }
                        if (notice != null) {
                            Text(text = notice.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.ok)
                        }

                        OmniTextField(
                            value = title,
                            onValueChange = { if (it.length <= 160) title = it },
                            label = "Title",
                            placeholder = "Summarise this week's saved notes",
                            modifier = Modifier.testTag("task_title_input"),
                        )

                        OmniTextField(
                            value = objective,
                            onValueChange = { if (it.length <= 4000) objective = it },
                            label = "What finishing looks like",
                            placeholder = "Read my saved memories, then write a short weekly summary and save it as a memory.",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.testTag("task_objective_input"),
                        )

                        Box {
                            OutlinedButton(
                                onClick = { levelMenuOpen = true },
                                colors = secondaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("task_permission_dropdown"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${selectedLevel.level} — ${selectedLevel.label}")
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Select permission level")
                                }
                            }
                            DropdownMenu(
                                expanded = levelMenuOpen,
                                onDismissRequest = { levelMenuOpen = false },
                            ) {
                                PermissionLevel.entries.forEach { lvl ->
                                    DropdownMenuItem(
                                        text = { Text("${lvl.level} — ${lvl.label}") },
                                        onClick = {
                                            levelValue = lvl.level
                                            levelMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }

                        Text(
                            text = selectedLevel.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )

                        Button(
                            onClick = {
                                viewModel.createTask(title, objective, selectedLevel)
                                title = ""
                                objective = ""
                            },
                            enabled = !busy && title.trim().isNotEmpty() && objective.trim().isNotEmpty(),
                            colors = primaryButtonColors(),
                            modifier = Modifier.testTag("task_create_button"),
                        ) {
                            Text(if (busy) "Working…" else "Create task")
                        }
                    }
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your tasks", style = MaterialTheme.typography.titleLarge, color = colors.text)

                        if (tasks.isEmpty()) {
                            Text("No tasks yet.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        } else {
                            tasks.forEach { task ->
                                val status = TaskStatus.fromWire(task.status)
                                val isSelected = selectedTask?.id == task.id
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) colors.accentSoft else colors.surface2,
                                    border = BorderStroke(1.dp, if (isSelected) colors.accentLine else colors.line),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectTask(task.id) }
                                        .testTag("task_row_${task.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.text,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                            )
                                            StatusPill(text = status.label, tone = toneForStatus(status))
                                        }
                                        Text(
                                            text = buildString {
                                                append("${task.progress}% · ${task.stepCount} steps")
                                                task.currentStep?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                        )
                                        LinearProgressIndicator(
                                            progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                                            color = colors.accent,
                                            trackColor = colors.surface3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selectedTask?.let { task ->
                    val status = TaskStatus.fromWire(task.status)
                    val perm = PermissionLevel.fromLevel(task.permissionLevel)
                    val pendingCall = viewModel.decodePendingCall(task.pendingCallJson)

                    GlassPanel(highlighted = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.text,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { viewModel.selectTask(null) },
                                    modifier = Modifier.testTag("task_detail_close"),
                                ) { Text("Close") }
                            }

                            Text(task.objective, style = MaterialTheme.typography.bodyMedium, color = colors.textSoft)
                            Text(
                                text = "${status.label} · ${task.progress}% · permission ${perm.level} (${perm.label}) · ${task.stepCount} steps",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )

                            if (pendingCall != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.warn.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        EyebrowText("Approval required")
                                        Text(
                                            text = pendingCall.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.text,
                                        )
                                        Text(
                                            text = pendingCall.argsJson,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSoft,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = { viewModel.decideTaskApproval(task.id, approve = true) },
                                                enabled = !busy,
                                                colors = primaryButtonColors(),
                                                modifier = Modifier.testTag("task_approve_button"),
                                            ) { Text("Approve and run") }
                                            TextButton(
                                                onClick = { viewModel.decideTaskApproval(task.id, approve = false) },
                                                enabled = !busy,
                                                modifier = Modifier.testTag("task_reject_button"),
                                            ) { Text("Reject", color = colors.danger) }
                                        }
                                    }
                                }
                            }

                            task.error?.takeIf { it.isNotBlank() }?.let { err ->
                                Text(text = err, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                            }

                            task.result?.takeIf { it.isNotBlank() }?.let { res ->
                                Text("Result", style = MaterialTheme.typography.titleMedium, color = colors.text)
                                Text(res, style = MaterialTheme.typography.bodyMedium, color = colors.textSoft)
                            }

                            Text("Execution log", style = MaterialTheme.typography.titleMedium, color = colors.text)
                            if (selectedEvents.isEmpty()) {
                                Text("Nothing has run yet.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    selectedEvents.forEach { entry ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = "#${entry.seq}",
                                                fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.muted,
                                            )
                                            StatusPill(
                                                text = entry.kind.replace('_', ' '),
                                                tone = if (entry.kind == "error") StatusPillTone.DANGER else StatusPillTone.NEUTRAL,
                                            )
                                            Text(
                                                text = entry.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSoft,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val canRun = status == TaskStatus.QUEUED || status == TaskStatus.PAUSED
                                val canPause = status == TaskStatus.RUNNING
                                val canCancel = !status.isTerminal
                                val canRetry = status.isTerminal

                                Button(
                                    onClick = { viewModel.runTask(task.id) },
                                    enabled = !busy && canRun,
                                    colors = primaryButtonColors(),
                                    modifier = Modifier.testTag("task_run_button"),
                                ) { Text(if (status == TaskStatus.PAUSED) "Resume" else "Run") }

                                OutlinedButton(
                                    onClick = { viewModel.pauseTask(task.id) },
                                    enabled = !busy && canPause,
                                    colors = secondaryButtonColors(),
                                    modifier = Modifier.testTag("task_pause_button"),
                                ) { Text("Pause") }

                                OutlinedButton(
                                    onClick = { viewModel.cancelTask(task.id) },
                                    enabled = !busy && canCancel,
                                    colors = secondaryButtonColors(),
                                    modifier = Modifier.testTag("task_cancel_button"),
                                ) { Text("Cancel") }

                                OutlinedButton(
                                    onClick = { viewModel.retryTask(task.id) },
                                    enabled = !busy && canRetry,
                                    colors = secondaryButtonColors(),
                                    modifier = Modifier.testTag("task_retry_button"),
                                ) { Text("Retry") }

                                TextButton(
                                    onClick = { confirmDelete = task },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("task_delete_button"),
                                ) { Text("Delete", color = colors.danger) }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = colors.surfaceSolid,
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("Delete this task and its execution log?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTask(target.id)
                        confirmDelete = null
                    },
                ) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            },
        )
    }
}
