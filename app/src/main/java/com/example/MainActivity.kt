package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.domain.model.ThemePreference
import com.example.ui.OmniVaultViewModel
import com.example.ui.components.AssistantOrb
import com.example.ui.components.OmniVaultBackdrop
import com.example.ui.navigation.ConnectorsRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.MemoryRoute
import com.example.ui.navigation.ModelKeysRoute
import com.example.ui.navigation.ProjectsRoute
import com.example.ui.navigation.SkillsRoute
import com.example.ui.navigation.TasksRoute
import com.example.ui.navigation.WorkspaceRoute
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelKeysScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.LocalOmniColors
import com.example.ui.theme.OmniVaultTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as OmniVaultApp).container

        setContent {
            val viewModel: OmniVaultViewModel = viewModel(
                factory = OmniVaultViewModel.Factory(appContainer),
            )
            val ready by viewModel.ready.collectAsStateWithLifecycle()
            val profile by viewModel.profile.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val themePref = ThemePreference.fromWire(settings?.theme)
            val motionPref = MotionPreference.fromWire(settings?.motionPreference)

            OmniVaultTheme(themePreference = themePref) {
                when {
                    !ready -> {
                        val colors = LocalOmniColors.current
                        OmniVaultBackdrop {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    AssistantOrb(
                                        state = OrbState.THINKING,
                                        size = 128.dp,
                                        motionPreference = motionPref,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = "Loading your OmniVault account…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }
                    }

                    profile?.signedIn != true -> {
                        SignInScreen(viewModel = viewModel)
                    }

                    else -> {
                        val navController = rememberNavController()
                        val navigateTo: (Any) -> Unit = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(viewModel = viewModel, onNavigate = navigateTo)
                            }
                            composable<WorkspaceRoute> {
                                WorkspaceScreen(viewModel = viewModel, onNavigate = navigateTo)
                            }
                            composable<TasksRoute> {
                                TasksScreen(viewModel = viewModel, onNavigate = navigateTo)
                            }
                            composable<MemoryRoute> {
                                MemoryScreen(viewModel = viewModel, onNavigate = navigateTo)
                            }
                            composable<ConnectorsRoute> {
                                ConnectorsScreen(viewModel = viewModel, onNavigate = navigateTo)
                            }
                            composable<ProjectsRoute> {
                                ProjectsScreen(
                                    viewModel = viewModel,
                                    onNavigate = navigateTo,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable<SkillsRoute> {
                                SkillsScreen(
                                    viewModel = viewModel,
                                    onNavigate = navigateTo,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable<ModelKeysRoute> {
                                ModelKeysScreen(
                                    viewModel = viewModel,
                                    onNavigate = navigateTo,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
