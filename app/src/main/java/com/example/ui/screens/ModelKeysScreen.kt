package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ProviderKeyEntity
import com.example.domain.model.MODEL_PROVIDERS
import com.example.domain.model.ModelProviderId
import com.example.domain.model.findModelProvider
import com.example.domain.model.findModelProviderByWire
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniTextField
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusPillTone
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.theme.LocalOmniColors

private fun labelForKey(key: ProviderKeyEntity): String =
    if (key.provider == "custom") "Custom endpoint"
    else findModelProviderByWire(key.provider)?.label ?: key.provider

@Composable
fun ModelKeysScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOmniColors.current
    val context = LocalContext.current
    val keys by viewModel.providerKeys.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var providerWire by rememberSaveable { mutableStateOf(ModelProviderId.FREEBUFF.wireId) }
    var model by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var providerMenuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProviderKeyEntity?>(null) }

    val selectedProvider = findModelProvider(ModelProviderId.fromWire(providerWire))

    LaunchedEffect(Unit) {
        viewModel.clearFeedback()
    }

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Model provider",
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
                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EyebrowText("Provider -> keys")
                        Text(
                            text = "Keys on this account",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text,
                        )
                        Text(
                            text = "Any OpenAI-compatible or Anthropic key. One is in use at a time; keys are encrypted with Android Keystore before storage and never displayed again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )

                        if (keys.isEmpty()) {
                            Text(
                                text = "No keys yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                keys.forEach { key ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.surface2,
                                        border = BorderStroke(
                                            1.dp,
                                            if (key.isActive) colors.accentLine else colors.line,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = "${labelForKey(key)} · ${key.model}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = colors.text,
                                                )
                                                Text(
                                                    text = buildString {
                                                        append("••••${key.keyHint}")
                                                        if (key.baseUrl.isNotBlank()) append(" · ${key.baseUrl}")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.muted,
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (key.isActive) {
                                                    StatusPill(text = "In use", tone = StatusPillTone.OK)
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { viewModel.activateProviderKey(key.id) },
                                                        enabled = !busy,
                                                        colors = secondaryButtonColors(),
                                                        modifier = Modifier.testTag("model_key_use_${key.id}"),
                                                    ) {
                                                        Text("Use")
                                                    }
                                                }
                                                TextButton(
                                                    onClick = { pendingDelete = key },
                                                    enabled = !busy,
                                                    modifier = Modifier.testTag("model_key_delete_${key.id}"),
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

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Connect an account",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                        Text(
                            text = "Claude, ChatGPT and Gemini require an API key created in their own console. Only the last four characters are ever shown here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )

                        Box {
                            OutlinedButton(
                                onClick = { providerMenuOpen = true },
                                colors = secondaryButtonColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("model_provider_dropdown"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Provider: ${selectedProvider.label}")
                                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Choose provider")
                                }
                            }
                            DropdownMenu(
                                expanded = providerMenuOpen,
                                onDismissRequest = { providerMenuOpen = false },
                            ) {
                                MODEL_PROVIDERS.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            providerWire = option.id.wireId
                                            providerMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }

                        if (selectedProvider.id == ModelProviderId.CUSTOM) {
                            OmniTextField(
                                value = baseUrl,
                                onValueChange = { if (it.length <= 300) baseUrl = it },
                                label = "Endpoint (https, or http on localhost)",
                                placeholder = "https://api.example.com/v1",
                                modifier = Modifier.testTag("model_base_url_input"),
                            )
                        }

                        OmniTextField(
                            value = model,
                            onValueChange = { if (it.length <= 120) model = it },
                            label = "Model",
                            placeholder = selectedProvider.defaultModel.ifEmpty { "model name" },
                            modifier = Modifier.testTag("model_name_input"),
                        )

                        OmniTextField(
                            value = apiKey,
                            onValueChange = { if (it.length <= 400) apiKey = it },
                            label = "API key",
                            placeholder = "Paste the key",
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.testTag("model_api_key_input"),
                        )

                        selectedProvider.note?.let { note ->
                            Text(text = note, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        }

                        if (selectedProvider.keyUrl.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(selectedProvider.keyUrl)))
                                    }
                                },
                                modifier = Modifier.testTag("model_console_link"),
                            ) {
                                Icon(
                                    Icons.Outlined.OpenInNew,
                                    contentDescription = "Open provider console",
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                                Text("Create a ${selectedProvider.label} key")
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.addProviderKey(
                                    provider = selectedProvider.id,
                                    model = model.trim().ifEmpty { selectedProvider.defaultModel },
                                    apiKey = apiKey,
                                    baseUrl = baseUrl,
                                )
                                apiKey = ""
                                baseUrl = ""
                                model = ""
                            },
                            enabled = !busy && apiKey.trim().isNotEmpty(),
                            colors = primaryButtonColors(),
                            modifier = Modifier.testTag("model_add_key_button"),
                        ) {
                            Text(if (busy) "Saving…" else "Add key")
                        }

                        if (notice != null) {
                            Text(text = notice.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.ok)
                        }
                        if (error != null) {
                            Text(text = error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.danger)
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
            title = { Text("Delete key?") },
            text = { Text("Delete the ${labelForKey(target)} key ending in ${target.keyHint}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProviderKey(target.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}
