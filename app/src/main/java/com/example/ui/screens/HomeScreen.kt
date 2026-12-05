package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.domain.model.findModelProviderByWire
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.AssistantOrb
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.ShellDestination
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusPillTone
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.navigation.ConnectorsRoute
import com.example.ui.navigation.MemoryRoute
import com.example.ui.navigation.ModelKeysRoute
import com.example.ui.navigation.WorkspaceRoute
import com.example.ui.theme.LocalOmniColors
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 5 -> "Still awake"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
}

private fun formatShortDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
) {
    val colors = LocalOmniColors.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val memories by viewModel.memoryDocuments.collectAsStateWithLifecycle()
    val structuredMemories by viewModel.structuredMemories.collectAsStateWithLifecycle()
    val providerKeys by viewModel.providerKeys.collectAsStateWithLifecycle()
    val kaggle by viewModel.kaggleConnection.collectAsStateWithLifecycle()

    var paletteTrigger by remember { mutableIntStateOf(0) }

    val activeKey = providerKeys.firstOrNull { it.isActive } ?: providerKeys.firstOrNull()
    val activeProviderLabel = activeKey?.let { findModelProviderByWire(it.provider)?.label ?: it.provider }
    val orbState = if (activeKey == null) OrbState.ERROR else OrbState.IDLE
    val motionPref = MotionPreference.fromWire(settings?.motionPreference)
    val greetingName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: profile?.email?.substringBefore('@')
        ?: "there"
    val recentThreads = remember(threads) { threads.take(5) }
    val totalMemoryCount = memories.size + structuredMemories.size

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Home",
        currentDestination = ShellDestination.HOME,
        onNavigate = onNavigate,
        paletteTrigger = paletteTrigger,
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
                    .widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GlassPanel(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EyebrowText(timeGreeting())
                            Text(
                                text = greetingName,
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.text,
                            )
                            Text(
                                text = "Your assistant, your models, your files and your compute — in one quiet place.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSoft,
                            )
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onNavigate(WorkspaceRoute) },
                                    colors = primaryButtonColors(),
                                    modifier = Modifier.testTag("home_start_chat_button"),
                                ) {
                                    Text("Start a conversation")
                                }
                                OutlinedButton(
                                    onClick = { paletteTrigger += 1 },
                                    colors = secondaryButtonColors(),
                                    modifier = Modifier.testTag("home_command_palette_button"),
                                ) {
                                    Text("Command palette")
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (activeKey != null) colors.ok else colors.warn),
                                )
                                Text(
                                    text = if (activeKey != null) {
                                        "$activeProviderLabel · ${activeKey.model}"
                                    } else {
                                        "No model is connected yet — add a key to start replies."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (activeKey != null) colors.textSoft else colors.warn,
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 12.dp),
                        ) {
                            AssistantOrb(
                                state = orbState,
                                size = 104.dp,
                                motionPreference = motionPref,
                            )
                            Text(
                                text = if (orbState == OrbState.ERROR) "Waiting for key" else "Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }

                val gpuValue = kaggle?.gpuRemainingHours?.let { String.format("%.1fh", it) } ?: "—"
                val gpuNote = if (kaggle != null) "Kaggle remaining" else "Kaggle not connected"

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 3,
                ) {
                    StatCard("Conversations", threads.size.toString(), "saved chats", Modifier.weight(1f))
                    StatCard("Projects", projects.size.toString(), "with instructions", Modifier.weight(1f))
                    StatCard("Agent storage", memories.size.toString(), "${structuredMemories.size} facts · files", Modifier.weight(1f))
                    StatCard(
                        "Model keys",
                        providerKeys.size.toString(),
                        activeKey?.model ?: "none connected",
                        Modifier.weight(1f),
                    )
                    StatCard("GPU quota", gpuValue, gpuNote, Modifier.weight(1f))
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent activity",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text,
                            )
                            TextButton(
                                onClick = { onNavigate(WorkspaceRoute) },
                                modifier = Modifier.testTag("home_open_workspace_link"),
                            ) {
                                Text("Open workspace")
                            }
                        }

                        if (recentThreads.isEmpty()) {
                            Text(
                                text = "No conversations yet. Your first chat will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                            OutlinedButton(
                                onClick = { onNavigate(WorkspaceRoute) },
                                colors = secondaryButtonColors(),
                                modifier = Modifier.testTag("home_empty_chat_button"),
                            ) {
                                Text("Start chatting")
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentThreads.forEach { thread ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surface2,
                                        border = BorderStroke(1.dp, colors.line),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.openThread(thread)
                                                onNavigate(WorkspaceRoute)
                                            }
                                            .testTag("home_recent_thread_${thread.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = thread.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = formatShortDate(thread.updatedAt),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.muted,
                                                modifier = Modifier.padding(start = 12.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Connections",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text,
                            )
                            TextButton(
                                onClick = { onNavigate(ConnectorsRoute) },
                                modifier = Modifier.testTag("home_all_connectors_link"),
                            ) {
                                Text("All connectors")
                            }
                        }

                        ConnectionStatusRow(
                            title = "Model provider",
                            subtitle = if (activeKey != null) "$activeProviderLabel · ${activeKey.model}" else "Add a key in Model keys",
                            pill = if (activeKey != null) "Ready" else "Not set",
                            tone = if (activeKey != null) StatusPillTone.OK else StatusPillTone.NEUTRAL,
                        )
                        HorizontalDivider(color = colors.line)
                        ConnectionStatusRow(
                            title = "Agent storage & memory",
                            subtitle = "${memories.size} file${if (memories.size == 1) "" else "s"} in storage · ${structuredMemories.size} facts",
                            pill = if (totalMemoryCount > 0) "Active" else "Empty",
                            tone = if (totalMemoryCount > 0) StatusPillTone.OK else StatusPillTone.NEUTRAL,
                        )
                        HorizontalDivider(color = colors.line)
                        ConnectionStatusRow(
                            title = "Kaggle compute",
                            subtitle = if (kaggle != null) "GPU quota is read from Kaggle" else "No Kaggle token saved",
                            pill = if (kaggle != null) "Connected" else "Not connected",
                            tone = if (kaggle != null) StatusPillTone.OK else StatusPillTone.NEUTRAL,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onNavigate(ModelKeysRoute) },
                                colors = secondaryButtonColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_models_button"),
                            ) { Text("Model keys") }
                            OutlinedButton(
                                onClick = { onNavigate(MemoryRoute) },
                                colors = secondaryButtonColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_memory_button"),
                            ) { Text("Memory") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOmniColors.current
    GlassPanel(modifier = modifier.widthIn(min = 140.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EyebrowText(label)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ConnectionStatusRow(
    title: String,
    subtitle: String,
    pill: String,
    tone: StatusPillTone,
) {
    val colors = LocalOmniColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        StatusPill(text = pill, tone = tone)
    }
}
