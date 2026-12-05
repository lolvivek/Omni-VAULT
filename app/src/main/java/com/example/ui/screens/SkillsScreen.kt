package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AGENT_SKILLS
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.EyebrowText
import com.example.ui.components.GlassPanel
import com.example.ui.components.OmniVaultBoundShell
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusPillTone
import com.example.ui.components.primaryButtonColors
import com.example.ui.components.secondaryButtonColors
import com.example.ui.theme.LocalOmniColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsScreen(
    viewModel: OmniVaultViewModel,
    onNavigate: (Any) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOmniColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val installedIds = viewModel.installedSkillIds()
    val activeSkillId = settings?.activeSkillId

    OmniVaultBoundShell(
        viewModel = viewModel,
        title = "Skills",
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
                    EyebrowText("Agent skills")
                    Text(
                        text = "Choose how your assistant works",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                    )
                    Text(
                        text = "Install a built-in skill to add focused instructions to future messages. Skills are stored locally for your account; they do not grant control over other apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                }

                GlassPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Skill library",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.text,
                            )
                            Text(
                                text = "${installedIds.size} installed",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }

                        AGENT_SKILLS.forEach { skill ->
                            val installed = skill.id in installedIds
                            val active = activeSkillId == skill.id

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, if (active) colors.accentLine else colors.line),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        itemVerticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = skill.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.text,
                                        )
                                        StatusPill(text = skill.category, tone = StatusPillTone.NEUTRAL)
                                        if (active) {
                                            StatusPill(text = "Active", tone = StatusPillTone.OK)
                                        }
                                    }

                                    Text(
                                        text = skill.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        when {
                                            !installed -> Button(
                                                onClick = { viewModel.installAndActivateSkill(skill.id) },
                                                colors = primaryButtonColors(),
                                                modifier = Modifier.testTag("skill_install_${skill.id}"),
                                            ) { Text("Install and use") }
                                            active -> OutlinedButton(
                                                onClick = { viewModel.activateSkill(null) },
                                                colors = secondaryButtonColors(),
                                                modifier = Modifier.testTag("skill_deactivate_${skill.id}"),
                                            ) { Text("Turn off") }
                                            else -> OutlinedButton(
                                                onClick = { viewModel.activateSkill(skill.id) },
                                                colors = secondaryButtonColors(),
                                                modifier = Modifier.testTag("skill_activate_${skill.id}"),
                                            ) { Text("Use skill") }
                                        }
                                        if (installed) {
                                            TextButton(
                                                onClick = { viewModel.removeSkill(skill.id) },
                                                modifier = Modifier.testTag("skill_remove_${skill.id}"),
                                            ) {
                                                Text("Remove", color = colors.danger)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.line)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EyebrowText("Phone control")
                            Text(
                                text = "OmniVault can guide you through phone tasks step by step, but it never taps or reads other apps automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
