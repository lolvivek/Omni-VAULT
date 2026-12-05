package com.example.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.OmniVaultViewModel

@Composable
fun OmniVaultBoundShell(
    viewModel: OmniVaultViewModel,
    title: String,
    currentDestination: ShellDestination?,
    onNavigate: (Any) -> Unit,
    onBack: (() -> Unit)? = null,
    paletteTrigger: Int = 0,
    topBarActions: @Composable RowScope.() -> Unit = {},
    drawerSidebarContent: (@Composable ColumnScope.(closeDrawer: () -> Unit) -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    OmniVaultShell(
        title = title,
        currentDestination = currentDestination,
        profile = profile,
        settings = settings,
        notifications = notifications,
        onNavigate = onNavigate,
        onBack = onBack,
        paletteTrigger = paletteTrigger,
        topBarActions = topBarActions,
        drawerSidebarContent = drawerSidebarContent,
        onSaveDisplayName = viewModel::updateDisplayName,
        onSelectTheme = viewModel::updateTheme,
        onSelectMotion = viewModel::updateMotion,
        onSignOut = viewModel::signOut,
        onMarkNotificationRead = viewModel::markNotificationRead,
        onMarkAllNotificationsRead = viewModel::markAllNotificationsRead,
        onClearNotifications = viewModel::clearNotifications,
        content = content,
    )
}
