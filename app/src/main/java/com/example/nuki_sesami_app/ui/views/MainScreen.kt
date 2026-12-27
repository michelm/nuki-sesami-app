package com.example.nuki_sesami_app.ui.views

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nuki_sesami_app.NukiSesamiClient
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.ConnectionType
import com.example.nuki_sesami_app.ui.misc.RequestAppPermissions
import com.example.nuki_sesami_app.ui.misc.connectionTypeText
import com.example.nuki_sesami_app.ui.misc.observeAsState
import com.example.nuki_sesami_app.ui.theme.LocalSesamiColors
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import kotlinx.coroutines.launch

@Composable
fun TopAppBarTitle(appBarTitleRID: Int) {
    Text(
        text = stringResource(appBarTitleRID),
        maxLines = 1,
        fontWeight = FontWeight.Bold,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun TopAppBarActionIconButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    enabled: Boolean = true
) {
    IconButton(
        onClick = onClick,
        enabled = enabled
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription
        )
    }
}

@Composable
fun ConnectionStatusPill(
    connected: Boolean,
    connectionType: ConnectionType,
    controllerOnline: Boolean? = null,
    lockConnected: Boolean? = null,
    onClick: () -> Unit
) {
    val sesamiColors = LocalSesamiColors.current
    val isControllerOffline = connected && controllerOnline == false
    val isLockOffline = connected && controllerOnline != false && lockConnected == false
    val containerColor = when {
        !connected || isControllerOffline -> sesamiColors.statusErrorContainer
        isLockOffline -> sesamiColors.statusWarnContainer
        else -> sesamiColors.statusOkContainer
    }
    val dotColor = when {
        !connected || isControllerOffline -> sesamiColors.statusError
        isLockOffline -> sesamiColors.statusWarn
        else -> sesamiColors.statusOk
    }
    val textColor = when {
        !connected || isControllerOffline -> sesamiColors.onStatusErrorContainer
        isLockOffline -> sesamiColors.onStatusWarnContainer
        else -> sesamiColors.onStatusOkContainer
    }
    val label = when {
        !connected -> stringResource(R.string.connection_status_offline)
        isControllerOffline -> stringResource(R.string.connection_status_controller_offline)
        isLockOffline -> stringResource(R.string.connection_status_lock_offline)
        else -> connectionTypeText(connectionType)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = Modifier
            .padding(end = 4.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    preferences: UserPreferences,
    sesami: NukiSesamiClient,
    modifier: Modifier = Modifier,
    initialView: ViewSelected = ViewSelected.LogicalView,
    initialFeedback: String? = null
) {
    var viewSelected by rememberSaveable { mutableStateOf(initialView) }
    var settingsChanged by rememberSaveable { mutableStateOf(false) }
    var openAboutDialog by rememberSaveable { mutableStateOf(false) }
    var initialFeedbackShown by rememberSaveable { mutableStateOf(false) }
    val sesamiConnected by sesami.connected.observeAsState()
    val connectionType by sesami.connectionType.observeAsState()
    val controllerOnline by sesami.controllerOnline.observeAsState()
    val lockConnected by sesami.lockConnected.observeAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val settingsAppliedMessage = stringResource(R.string.snackbar_settings_applied)

    val appBarTitleRID = when (viewSelected) {
        ViewSelected.LogicalView -> R.string.app_bar_title_home
        ViewSelected.DetailedStatusView -> R.string.app_bar_title_detailed_status
        ViewSelected.SettingsView -> R.string.app_bar_title_settings
    }

    val showFeedback: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(initialFeedback) {
        if (!initialFeedback.isNullOrBlank() && !initialFeedbackShown) {
            initialFeedbackShown = true
            snackbarHostState.showSnackbar(message = initialFeedback, duration = SnackbarDuration.Short)
        }
    }

    RequestAppPermissions {
        sesami.activate()
    }

    val applySettingsAndReconnect = {
        sesami.configure(preferences)
        settingsChanged = false
        sesami.deactivate()
        sesami.activate()
        showFeedback(settingsAppliedMessage)
    }

    val reconnect = {
        if (viewSelected == ViewSelected.SettingsView && settingsChanged) {
            applySettingsAndReconnect()
        } else {
            sesami.deactivate()
            sesami.activate()
        }
    }

    val changeView = fun (next: ViewSelected) {
        val current = viewSelected

        if (next == current) {
            return
        }

        if (current == ViewSelected.SettingsView && settingsChanged) {
            applySettingsAndReconnect()
        }

        viewSelected = next
        settingsChanged = false
    }

    BackHandler(enabled = viewSelected != ViewSelected.LogicalView) {
        changeView(ViewSelected.LogicalView)
    }

    val openHoldPreferenceKey = stringResource(R.string.preferences_key_switch_openhold)
    val requireBiometricPreferenceKey = stringResource(R.string.preferences_key_require_biometric)

    DisposableEffect(preferences, openHoldPreferenceKey, requireBiometricPreferenceKey) {
        val unsubscribe = preferences.subscribe { key, _ ->
            if (key != openHoldPreferenceKey && key != requireBiometricPreferenceKey) {
                // Remember settings have changed; use updated settings when leaving view
                settingsChanged = true
            }
        }
        onDispose {
            unsubscribe()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = { TopAppBarTitle(appBarTitleRID) },
                actions = {
                    ConnectionStatusPill(
                        connected = sesamiConnected,
                        connectionType = connectionType,
                        controllerOnline = controllerOnline,
                        lockConnected = lockConnected,
                        onClick = { changeView(ViewSelected.DetailedStatusView) }
                    )

                    if (!sesamiConnected) {
                        TopAppBarActionIconButton(
                            onClick = reconnect,
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.menu_item_refresh)
                        )
                    }

                    TopAppBarActionIconButton(
                        onClick = { openAboutDialog = true },
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.menu_item_about)
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                val homeLabel = stringResource(R.string.menu_item_logical_view)
                val statusLabel = stringResource(R.string.menu_item_detailed_status)
                val settingsLabel = stringResource(R.string.menu_item_settings)

                NavigationBarItem(
                    modifier = Modifier.semantics { contentDescription = homeLabel },
                    selected = viewSelected == ViewSelected.LogicalView,
                    onClick = { changeView(ViewSelected.LogicalView) },
                    icon = {
                        Icon(
                            imageVector = if (viewSelected == ViewSelected.LogicalView) {
                                Icons.Filled.Home
                            } else {
                                Icons.Outlined.Home
                            },
                            contentDescription = null
                        )
                    },
                    label = { Text(homeLabel) }
                )

                NavigationBarItem(
                    modifier = Modifier.semantics { contentDescription = statusLabel },
                    selected = viewSelected == ViewSelected.DetailedStatusView,
                    onClick = { changeView(ViewSelected.DetailedStatusView) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_status_monitor),
                            contentDescription = null
                        )
                    },
                    label = { Text(statusLabel) }
                )

                NavigationBarItem(
                    modifier = Modifier.semantics { contentDescription = settingsLabel },
                    selected = viewSelected == ViewSelected.SettingsView,
                    onClick = { changeView(ViewSelected.SettingsView) },
                    icon = {
                        Icon(
                            imageVector = if (viewSelected == ViewSelected.SettingsView) {
                                Icons.Filled.Settings
                            } else {
                                Icons.Outlined.Settings
                            },
                            contentDescription = null
                        )
                    },
                    label = { Text(settingsLabel) }
                )
            }
        },
        content = { innerPadding ->
            Box {
                MainContent(
                    preferences = preferences,
                    sesami = sesami,
                    viewSelected = viewSelected,
                    onOpenStatus = { changeView(ViewSelected.DetailedStatusView) },
                    onOpenSettings = { changeView(ViewSelected.SettingsView) },
                    onRetry = reconnect,
                    onFeedback = showFeedback,
                    modifier = modifier.padding(innerPadding)
                )

                if (openAboutDialog) {
                    AboutDialog(
                        onDismissRequest = { openAboutDialog = false }
                    )
                }
            }
        }
    )
}

@Composable
fun MainContent(
    preferences: UserPreferences,
    sesami: NukiSesamiClient,
    viewSelected: ViewSelected,
    modifier: Modifier = Modifier,
    onOpenStatus: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onRetry: () -> Unit = {},
    onFeedback: (String) -> Unit = {}
) {
    when (viewSelected) {
        ViewSelected.LogicalView -> LogicalView(
            sesami = sesami,
            modifier = modifier,
            preferences = preferences,
            onOpenStatus = onOpenStatus,
            onOpenSettings = onOpenSettings,
            onRetry = onRetry,
            onFeedback = onFeedback
        )

        ViewSelected.DetailedStatusView -> DetailedStatusView(
            sesami = sesami,
            modifier = modifier,
            onRetry = onRetry,
            onFeedback = onFeedback
        )

        ViewSelected.SettingsView -> SettingsView(
            sesami = sesami,
            modifier = modifier,
            preferences = preferences,
            onFeedback = onFeedback
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    val context = LocalContext.current
    NukiSesamiAppTheme {
        MainScreen(
            preferences = UserPreferences(),
            sesami = NukiSesamiClient(context, null, null),
            modifier = Modifier
        )
    }
}
