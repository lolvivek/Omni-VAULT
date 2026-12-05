package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.MODEL_PROVIDERS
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
import com.example.ui.navigation.MemoryRoute
import com.example.ui.navigation.ModelKeysRoute
import com.example.ui.theme.LocalOmniColors

private val PLANNED_CONNECTORS = listOf(
    "GitHub" to "Code",
    "Slack" to "Communication",
    "Notion" to "Knowledge",
    "Gmail" to "Communication",
    "Google Calendar" to "Productivity",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectorsScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
) {
    val colors = LocalOmniColors.current
    val context = LocalContext.current
    val providerKeys by viewModel.providerKeys.collectAsStateWithLifecycle()
    val memoryDocs by viewModel.memoryDocuments.collectAsStateWithLifecycle()
    val kaggle by viewModel.kaggleConnection.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var kaggleToken by rememberSaveable { mutableStateOf("") }
    var confirmDisconnect by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.clearFeedback()
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Connectors",
        currentDestination = ShellDestination.CONNECTORS,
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EyebrowText("Integrations")
                    Text(
                        text = "Connect the tools you use",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                    )
                    Text(
                        text = "Each connector states what it can actually do. Credentials are encrypted on-device with Android Keystore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                }

                if (notice != null) {
                    Text(text = notice.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.ok)
                }
                if (error != null) {
                    Text(text = error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Model providers", style = MaterialTheme.typography.titleLarge, color = colors.text)
                        Text(
                            text = "Claude, ChatGPT, Gemini and any OpenAI-compatible API",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MODEL_PROVIDERS.forEach { option ->
                                StatusPill(text = option.label, tone = StatusPillTone.NEUTRAL)
                            }
                        }
                        Text(
                            text = "${providerKeys.size} API key${if (providerKeys.size == 1) "" else "s"} saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSoft,
                        )
                        OutlinedButton(
                            onClick = { onNavigate(ModelKeysRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier.testTag("connectors_manage_models_button"),
                        ) {
                            Text("Manage model keys")
                        }
                    }
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Agent storage & sources", style = MaterialTheme.typography.titleLarge, color = colors.text)
                        Text(
                            text = "Device files, notes, Google Drive / Docs and Dropbox",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        Text(
                            text = "${memoryDocs.size} file${if (memoryDocs.size == 1) "" else "s"} in agent storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSoft,
                        )
                        Text(
                            text = "Files stored here are readable across chats and accessible to the agent during tasks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        OutlinedButton(
                            onClick = { onNavigate(MemoryRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier.testTag("connectors_manage_memory_button"),
                        ) {
                            Text("Manage agent storage")
                        }
                    }
                }

                GlassPanel(highlighted = kaggle != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Kaggle", style = MaterialTheme.typography.titleLarge, color = colors.text)
                                Text("Account GPU quota", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            }
                            StatusPill(
                                text = if (kaggle != null) "Connected" else "Not connected",
                                tone = if (kaggle != null) StatusPillTone.OK else StatusPillTone.NEUTRAL,
                            )
                        }

                        val activeKaggle = kaggle
                        if (activeKaggle != null) {
                            val total = activeKaggle.gpuTotalHours ?: 0.0
                            val remaining = activeKaggle.gpuRemainingHours ?: 0.0
                            val used = activeKaggle.gpuUsedHours ?: 0.0
                            val reserved = activeKaggle.gpuReservedHours ?: 0.0
                            val ratio = if (total > 0.0) (remaining / total).toFloat().coerceIn(0f, 1f) else 0f

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = String.format("%.2f h left", remaining),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.text,
                                    )
                                    Text(
                                        text = String.format("of %.2f h GPU quota", total),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = colors.accent,
                                    trackColor = colors.surface3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                                Text(
                                    text = String.format("%.2f h used · %.2f h reserved", used, reserved),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.refreshKaggleQuota() },
                                    enabled = !busy,
                                    colors = secondaryButtonColors(),
                                    modifier = Modifier.testTag("connectors_kaggle_refresh_button"),
                                ) {
                                    Text(if (busy) "Refreshing…" else "Refresh quota")
                                }
                                Text(
                                    text = "Token ending ${activeKaggle.tokenHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                                TextButton(
                                    onClick = { confirmDisconnect = true },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("connectors_kaggle_disconnect_button"),
                                ) {
                                    Text("Disconnect", color = colors.danger)
                                }
                            }
                        } else {
                            Text(
                                text = "OmniVault checks quota directly through Kaggle's official API and encrypts your token in Android Keystore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                            OmniTextField(
                                value = kaggleToken,
                                onValueChange = { kaggleToken = it },
                                label = "Kaggle API token",
                                placeholder = "Paste a Kaggle API token",
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.testTag("connectors_kaggle_token_input"),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.connectKaggle(kaggleToken.trim())
                                        kaggleToken = ""
                                    },
                                    enabled = !busy && kaggleToken.trim().length >= 16,
                                    colors = primaryButtonColors(),
                                    modifier = Modifier.testTag("connectors_kaggle_connect_button"),
                                ) {
                                    Text(if (busy) "Connecting…" else "Connect Kaggle")
                                }
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.kaggle.com/settings/account")),
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("connectors_kaggle_create_token_link"),
                                ) {
                                    Text("Create a token")
                                }
                            }
                        }
                    }
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EyebrowText("Connector catalog")
                        Text("More app connectors", style = MaterialTheme.typography.titleLarge, color = colors.text)
                        Text(
                            text = "These need individual OAuth/API adapters before OmniVault can access their data. They are listed here as planned; no account access is claimed yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        PLANNED_CONNECTORS.forEachIndexed { idx, (name, group) ->
                            if (idx > 0) HorizontalDivider(color = colors.line)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(name, style = MaterialTheme.typography.bodyLarge, color = colors.text)
                                    Text(group, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                }
                                StatusPill(text = "Adapter needed", tone = StatusPillTone.NEUTRAL)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = colors.surfaceSolid,
            title = { Text("Disconnect Kaggle?") },
            text = { Text("Disconnect Kaggle and remove its encrypted API token?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.disconnectKaggle()
                        confirmDisconnect = false
                    },
                ) { Text("Disconnect", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") }
            },
        )
    }
}
