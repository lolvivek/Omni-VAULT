package com.example.ui.components

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.local.NotificationEntity
import com.example.data.local.ProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.domain.model.ThemePreference
import com.example.ui.navigation.ConnectorsRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.MemoryRoute
import com.example.ui.navigation.ModelKeysRoute
import com.example.ui.navigation.ProjectsRoute
import com.example.ui.navigation.SkillsRoute
import com.example.ui.navigation.TasksRoute
import com.example.ui.navigation.WorkspaceRoute
import com.example.ui.theme.LocalOmniColors
import kotlinx.coroutines.launch

enum class ShellDestination(
    val label: String,
    val icon: ImageVector,
    val routeObj: Any,
    val testTag: String,
) {
    HOME("Home", Icons.Outlined.Home, HomeRoute, "nav_home"),
    WORKSPACE("Workspace", Icons.AutoMirrored.Outlined.Chat, WorkspaceRoute, "nav_workspace"),
    TASKS("Tasks", Icons.Outlined.Checklist, TasksRoute, "nav_tasks"),
    MEMORY("Memory", Icons.Outlined.Psychology, MemoryRoute, "nav_memory"),
    CONNECTORS("Connectors", Icons.Outlined.Hub, ConnectorsRoute, "nav_connectors"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun OmniVaultShell(
    title: String,
    currentDestination: ShellDestination?,
    profile: ProfileEntity?,
    settings: UserSettingsEntity?,
    notifications: List<NotificationEntity>,
    onNavigate: (Any) -> Unit,
    onBack: (() -> Unit)? = null,
    topBarActions: @Composable RowScope.() -> Unit = {},
    drawerSidebarContent: (@Composable ColumnScope.(closeDrawer: () -> Unit) -> Unit)? = null,
    onSaveDisplayName: (String) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectMotion: (MotionPreference) -> Unit,
    onSignOut: () -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onClearNotifications: () -> Unit,
    paletteTrigger: Int = 0,
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = LocalOmniColors.current
    val context = LocalContext.current
    val widthClass = (context as? Activity)?.let { calculateWindowSizeClass(it).widthSizeClass }
        ?: WindowWidthSizeClass.Compact
    val isCompact = widthClass == WindowWidthSizeClass.Compact
    val isExpanded = widthClass == WindowWidthSizeClass.Expanded

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var showPalette by rememberSaveable { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(paletteTrigger) {
        if (paletteTrigger > 0) showPalette = true
    }

    val unreadCount = remember(notifications) { notifications.count { it.readAt == null } }
    val motionPref = MotionPreference.fromWire(settings?.motionPreference)

    val drawerSheet: @Composable () -> Unit = {
        ModalDrawerSheet(
            drawerContainerColor = colors.surfaceSolid,
            drawerContentColor = colors.text,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    AssistantOrb(
                        state = OrbState.IDLE,
                        size = 34.dp,
                        motionPreference = motionPref,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "OmniVault",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                        Text(
                            text = profile?.displayName ?: "Workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                HorizontalDivider(color = colors.line, modifier = Modifier.padding(vertical = 8.dp))

                ShellDestination.entries.forEach { dest ->
                    NavigationDrawerItem(
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                        selected = currentDestination == dest,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigate(dest.routeObj)
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = colors.accentSoft,
                            selectedIconColor = colors.accent,
                            selectedTextColor = colors.text,
                            unselectedIconColor = colors.muted,
                            unselectedTextColor = colors.textSoft,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_${dest.testTag}"),
                    )
                }

                if (drawerSidebarContent != null && !isExpanded) {
                    HorizontalDivider(color = colors.line, modifier = Modifier.padding(vertical = 10.dp))
                    drawerSidebarContent { scope.launch { drawerState.close() } }
                }

                HorizontalDivider(color = colors.line, modifier = Modifier.padding(vertical = 10.dp))

                EyebrowText(
                    text = "Library",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )

                DrawerActionItem(
                    label = "Projects",
                    icon = Icons.Outlined.Folder,
                    tag = "drawer_projects",
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(ProjectsRoute)
                    },
                )
                DrawerActionItem(
                    label = "Skills",
                    icon = Icons.Outlined.AutoAwesome,
                    tag = "drawer_skills",
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(SkillsRoute)
                    },
                )
                DrawerActionItem(
                    label = "Model keys",
                    icon = Icons.Outlined.Key,
                    tag = "drawer_model_keys",
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(ModelKeysRoute)
                    },
                )
                DrawerActionItem(
                    label = "Command palette",
                    icon = Icons.Outlined.Search,
                    tag = "drawer_palette",
                    onClick = {
                        scope.launch { drawerState.close() }
                        showPalette = true
                    },
                )
                DrawerActionItem(
                    label = "Settings",
                    icon = Icons.Outlined.Settings,
                    tag = "drawer_settings",
                    onClick = {
                        scope.launch { drawerState.close() }
                        showSettings = true
                    },
                )
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = drawerSheet,
    ) {
        OmniVaultBackdrop {
            Row(modifier = Modifier.fillMaxSize()) {
                if (!isCompact) {
                    NavigationRail(
                        containerColor = colors.surfaceSolid,
                        contentColor = colors.text,
                        header = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .testTag("rail_menu_button"),
                            ) {
                                Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu", tint = colors.textSoft)
                            }
                        },
                    ) {
                        ShellDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDestination == dest,
                                onClick = { onNavigate(dest.routeObj) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.accent,
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accentSoft,
                                    unselectedIconColor = colors.muted,
                                    unselectedTextColor = colors.muted,
                                ),
                                modifier = Modifier.testTag("rail_${dest.testTag}"),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .testTag("rail_settings_button"),
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = colors.muted)
                        }
                    }
                }

                if (isExpanded && drawerSidebarContent != null) {
                    Surface(
                        color = colors.surfaceSolid.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier
                            .width(276.dp)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp),
                        ) {
                            drawerSidebarContent {}
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = colors.text,
                    contentWindowInsets = WindowInsets.navigationBars,
                    topBar = {
                        TopAppBar(
                            windowInsets = WindowInsets.statusBars,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.bg.copy(alpha = 0.82f),
                                titleContentColor = colors.text,
                                navigationIconContentColor = colors.text,
                                actionIconContentColor = colors.textSoft,
                            ),
                            navigationIcon = {
                                if (onBack != null) {
                                    IconButton(
                                        onClick = onBack,
                                        modifier = Modifier.testTag("topbar_back_button"),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("topbar_menu_button"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Menu,
                                            contentDescription = "Menu",
                                        )
                                    }
                                }
                            },
                            title = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            actions = {
                                topBarActions()
                                IconButton(
                                    onClick = { showPalette = true },
                                    modifier = Modifier.testTag("topbar_palette_button"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Search,
                                        contentDescription = "Command palette",
                                    )
                                }
                                IconButton(
                                    onClick = { showNotifications = true },
                                    modifier = Modifier.testTag("topbar_notifications_button"),
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge(containerColor = colors.accent, contentColor = Color.White) {
                                                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Notifications,
                                            contentDescription = "Notifications",
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showSettings = true },
                                    modifier = Modifier.testTag("topbar_settings_button"),
                                ) {
                                    val initial = (profile?.displayName?.firstOrNull() ?: 'O').uppercaseChar().toString()
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentSoft),
                                    ) {
                                        Text(
                                            text = initial,
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            },
                        )
                    },
                    bottomBar = {
                        if (isCompact) {
                            NavigationBar(
                                containerColor = colors.surfaceSolid.copy(alpha = 0.96f),
                                contentColor = colors.text,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                ShellDestination.entries.forEach { dest ->
                                    NavigationBarItem(
                                        selected = currentDestination == dest,
                                        onClick = { onNavigate(dest.routeObj) },
                                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.accent,
                                            selectedTextColor = colors.accent,
                                            indicatorColor = colors.accentSoft,
                                            unselectedIconColor = colors.muted,
                                            unselectedTextColor = colors.muted,
                                        ),
                                        modifier = Modifier.testTag("bottom_${dest.testTag}"),
                                    )
                                }
                            }
                        }
                    },
                    content = content,
                )
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            profile = profile,
            settings = settings,
            onDismiss = { showSettings = false },
            onSaveDisplayName = onSaveDisplayName,
            onSelectTheme = onSelectTheme,
            onSelectMotion = onSelectMotion,
            onNavigate = { route ->
                showSettings = false
                onNavigate(route)
            },
            onSignOut = {
                showSettings = false
                onSignOut()
            },
        )
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            onDismiss = { showNotifications = false },
            onOpenNotification = { item ->
                onMarkNotificationRead(item.id)
                showNotifications = false
                if (item.destination == "tasks" || item.taskId != null) {
                    onNavigate(TasksRoute)
                }
            },
            onMarkAllRead = onMarkAllNotificationsRead,
            onClearAll = onClearNotifications,
        )
    }

    if (showPalette) {
        CommandPaletteDialog(
            currentMotion = motionPref,
            onDismiss = { showPalette = false },
            onNavigate = { route ->
                showPalette = false
                onNavigate(route)
            },
            onOpenSettings = {
                showPalette = false
                showSettings = true
            },
            onCycleMotion = {
                val order = MotionPreference.entries
                val next = order[(order.indexOf(motionPref) + 1) % order.size]
                onSelectMotion(next)
            },
        )
    }
}

@Composable
private fun DrawerActionItem(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = LocalOmniColors.current
    NavigationDrawerItem(
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label) },
        selected = false,
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(
            unselectedIconColor = colors.muted,
            unselectedTextColor = colors.textSoft,
        ),
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .testTag(tag),
    )
}

@Composable
private fun SettingsDialog(
    profile: ProfileEntity?,
    settings: UserSettingsEntity?,
    onDismiss: () -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectMotion: (MotionPreference) -> Unit,
    onNavigate: (Any) -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalOmniColors.current
    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    val currentTheme = ThemePreference.fromWire(settings?.theme)
    val currentMotion = MotionPreference.fromWire(settings?.motionPreference)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceSolid,
            border = BorderStroke(1.dp, colors.lineStrong),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        EyebrowText("Account & preferences")
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.muted)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Profile", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text(
                        text = profile?.email ?: "owner@omnivault.local",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    OmniTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = "Display name",
                        placeholder = "Your name",
                        modifier = Modifier.testTag("settings_name_input"),
                    )
                    Button(
                        onClick = { onSaveDisplayName(nameInput) },
                        enabled = nameInput.trim().isNotEmpty(),
                        colors = primaryButtonColors(),
                        modifier = Modifier.testTag("settings_save_name_button"),
                    ) {
                        Text("Save name")
                    }
                }

                HorizontalDivider(color = colors.line)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = currentTheme == pref,
                                onClick = { onSelectTheme(pref) },
                                label = { Text(pref.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.testTag("settings_theme_${pref.wireId}"),
                            )
                        }
                    }

                    Text("Motion", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MotionPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = currentMotion == pref,
                                onClick = { onSelectMotion(pref) },
                                label = { Text(pref.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentSoft,
                                    selectedLabelColor = colors.accent,
                                ),
                                modifier = Modifier.testTag("settings_motion_${pref.wireId}"),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.line)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Workspace sections", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(ModelKeysRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_nav_models"),
                        ) { Text("Model keys") }
                        OutlinedButton(
                            onClick = { onNavigate(MemoryRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_nav_memory"),
                        ) { Text("Memory") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(ConnectorsRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_nav_connectors"),
                        ) { Text("Connectors") }
                        OutlinedButton(
                            onClick = { onNavigate(ProjectsRoute) },
                            colors = secondaryButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_nav_projects"),
                        ) { Text("Projects") }
                    }
                }

                HorizontalDivider(color = colors.line)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "OmniVault v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("settings_sign_out_button"),
                    ) {
                        Text("Sign out", color = colors.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsDialog(
    notifications: List<NotificationEntity>,
    onDismiss: () -> Unit,
    onOpenNotification: (NotificationEntity) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = LocalOmniColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceSolid,
            border = BorderStroke(1.dp, colors.lineStrong),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .heightIn(max = 560.dp),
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
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (notifications.isNotEmpty()) {
                            TextButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.testTag("notifications_mark_all_read"),
                            ) { Text("Mark read") }
                            TextButton(
                                onClick = onClearAll,
                                modifier = Modifier.testTag("notifications_clear_all"),
                            ) { Text("Clear", color = colors.danger) }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("notifications_close_button"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.muted)
                        }
                    }
                }

                if (notifications.isEmpty()) {
                    Text(
                        text = "No notifications yet. Task approvals, completions, and errors appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 400.dp),
                    ) {
                        items(notifications, key = { it.id }) { item ->
                            val unread = item.readAt == null
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (unread) colors.accentSoft else colors.surface2,
                                border = BorderStroke(1.dp, if (unread) colors.accentLine else colors.line),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenNotification(item) }
                                    .testTag("notification_item_${item.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                                        color = colors.text,
                                    )
                                    item.body?.takeIf { it.isNotBlank() }?.let { body ->
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PaletteCommand(
    val id: String,
    val label: String,
    val hint: String,
    val keywords: String,
    val run: () -> Unit,
)

@Composable
private fun CommandPaletteDialog(
    currentMotion: MotionPreference,
    onDismiss: () -> Unit,
    onNavigate: (Any) -> Unit,
    onOpenSettings: () -> Unit,
    onCycleMotion: () -> Unit,
) {
    val colors = LocalOmniColors.current
    var query by remember { mutableStateOf("") }

    val commands = remember(currentMotion) {
        listOf(
            PaletteCommand("home", "Go to Home", "Overview", "home overview dashboard") { onNavigate(HomeRoute) },
            PaletteCommand("chat", "Open AI Workspace", "Chat", "chat workspace ask") { onNavigate(WorkspaceRoute) },
            PaletteCommand("tasks", "Go to Tasks", "Agent runs & approvals", "tasks agent run") { onNavigate(TasksRoute) },
            PaletteCommand("models", "Model keys", "Claude, ChatGPT, Gemini", "model key openai claude gemini") { onNavigate(ModelKeysRoute) },
            PaletteCommand("memory", "Memory & agent storage", "Files, Drive, Dropbox & facts", "memory storage agent files drive dropbox") { onNavigate(MemoryRoute) },
            PaletteCommand("connectors", "Connectors", "Kaggle GPU & adapters", "connectors kaggle gpu") { onNavigate(ConnectorsRoute) },
            PaletteCommand("projects", "Projects", "Reusable instructions", "projects instructions") { onNavigate(ProjectsRoute) },
            PaletteCommand("skills", "Skills", "Agent instruction packs", "skills research writer planner") { onNavigate(SkillsRoute) },
            PaletteCommand("settings", "Settings", "Profile, theme, motion", "settings profile theme") { onOpenSettings() },
            PaletteCommand(
                "motion",
                "Change motion",
                "Now: ${currentMotion.label}",
                "motion animation reduce accessibility",
            ) {
                onCycleMotion()
                onDismiss()
            },
        )
    }

    val filtered = remember(query, commands) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) commands
        else commands.filter { "${it.label} ${it.hint} ${it.keywords}".lowercase().contains(needle) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceSolid,
            border = BorderStroke(1.dp, colors.lineStrong),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OmniTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Jump to a screen…",
                    modifier = Modifier.testTag("palette_search_input"),
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = "No screen matches \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        modifier = Modifier.padding(12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(filtered, key = { it.id }) { cmd ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { cmd.run() }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("palette_item_${cmd.id}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = cmd.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.text,
                                )
                                Text(
                                    text = cmd.hint,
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
}
