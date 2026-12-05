package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.AssistantOrb
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniTextField
import com.example.ui.components.OmniVaultBackdrop
import com.example.ui.components.primaryButtonColors
import com.example.ui.theme.LocalOmniColors

@Composable
fun SignInScreen(viewModel: OmniVaultViewModel) {
    val colors = LocalOmniColors.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var displayName by rememberSaveable(profile?.displayName) {
        mutableStateOf(profile?.displayName?.takeIf { it != "OmniVault User" }.orEmpty())
    }
    var email by rememberSaveable(profile?.email) {
        mutableStateOf(profile?.email?.takeIf { it != "owner@omnivault.local" }.orEmpty())
    }

    val motionPref = MotionPreference.fromWire(settings?.motionPreference)

    OmniVaultBackdrop {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AssistantOrb(
                        state = OrbState.IDLE,
                        size = 132.dp,
                        motionPreference = motionPref,
                    )
                    EyebrowText("OmniVault")
                    Text(
                        text = "One quiet place for your AI work.",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.text,
                    )
                    Text(
                        text = "Your assistant, the models you connect, the files it may read and the compute you already own — together, in one private Android workspace.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSoft,
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(
                        "Replies from the model key you add",
                        "Memory files read into every answer",
                        "Projects, skills, tasks and Kaggle GPU quota",
                    ).forEach { point ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSoft,
                            )
                        }
                    }
                }

                GlassPanel(highlighted = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        EyebrowText("Welcome")
                        Text(
                            text = "Sign in to your local vault",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                        Text(
                            text = "Your profile, encrypted keys, threads, and memories stay encrypted on this device inside OmniVault.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )

                        OmniTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = "Display name",
                            placeholder = "Alex Rivera",
                            modifier = Modifier.testTag("signin_name_input"),
                        )

                        OmniTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email (optional)",
                            placeholder = "alex@example.com",
                            modifier = Modifier.testTag("signin_email_input"),
                        )

                        if (error != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = error.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.danger,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::clearFeedback) {
                                    Text("Dismiss")
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        Button(
                            onClick = { viewModel.signIn(displayName, email) },
                            enabled = !busy,
                            colors = primaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("signin_continue_button"),
                        ) {
                            Text(if (busy) "Opening vault…" else "Continue")
                        }
                    }
                }
            }
        }
    }
}
