package com.example.nuki_sesami_app.ui.views

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nuki_sesami_app.NukiSesamiClient
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.ConnectionType
import com.example.nuki_sesami_app.state.DoorAction
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockState
import com.example.nuki_sesami_app.ui.misc.authenticateForDoorOpen
import com.example.nuki_sesami_app.ui.misc.connectionTypeText
import com.example.nuki_sesami_app.ui.misc.doorActionText
import com.example.nuki_sesami_app.ui.misc.doorStateText
import com.example.nuki_sesami_app.ui.misc.lockStateText
import com.example.nuki_sesami_app.ui.misc.observeAsState
import com.example.nuki_sesami_app.ui.theme.LocalSesamiColors
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogicalStatusRow(
    label: String,
    value: String,
    tooltipRes: Int,
    badgeColor: Color,
    iconTint: Color,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    iconVector: ImageVector? = null,
    iconPainter: Painter? = null
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(stringResource(tooltipRes)) } },
        state = rememberTooltipState(),
        focusable = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(badgeColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconPainter != null) {
                        Icon(
                            painter = iconPainter,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (iconVector != null) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            )
        }
    }
}

@Composable
private fun SetupRequiredBanner(onOpenSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenSettings)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_setup_required_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.home_setup_required_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_setup_open_settings),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DisconnectedBanner(errorMessage: String, onOpenStatus: () -> Unit, onRetry: () -> Unit) {
    val sesamiColors = LocalSesamiColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sesamiColors.statusErrorContainer,
        border = BorderStroke(1.dp, sesamiColors.statusError.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenStatus)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = sesamiColors.statusError,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_disconnected_banner_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = sesamiColors.onStatusErrorContainer
                )
                Text(
                    text = errorMessage.ifBlank {
                        stringResource(R.string.home_disconnected_banner_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = sesamiColors.onStatusErrorContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = sesamiColors.statusError,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.button_retry),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LogicalView(
    sesami: NukiSesamiClient,
    modifier: Modifier = Modifier,
    preferences: UserPreferences,
    onOpenStatus: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onRetry: () -> Unit = {},
    onFeedback: (String) -> Unit = {},
    authenticate: ((() -> Unit), ((String) -> Unit)) -> Unit = { onSuccess, onError ->
        authenticateForDoorOpen(sesami.context, onSuccess, onError)
    }
) {
    val action by sesami.doorAction.observeAsState()
    val door by sesami.doorState.observeAsState()
    val lock by sesami.lockState.observeAsState()
    val connected by sesami.connected.observeAsState()
    val configured by sesami.configured.observeAsState()
    val controllerOnline by sesami.controllerOnline.observeAsState()
    val lockConnected by sesami.lockConnected.observeAsState()
    val batteryCharge by sesami.batteryCharge.observeAsState()
    val batteryCritical by sesami.batteryCritical.observeAsState()
    val batteryCharging by sesami.batteryCharging.observeAsState()
    val connectionType by sesami.connectionType.observeAsState()
    val connectionError by sesami.connectionError.observeAsState()
    val sesamiColors = LocalSesamiColors.current
    val haptic = LocalHapticFeedback.current
    val openingMessage = stringResource(R.string.home_snackbar_opening)
    val openingHoldMessage = stringResource(R.string.home_snackbar_opening_hold)
    val closingMessage = stringResource(R.string.home_snackbar_closing)
    val batteryChargingSuffix = stringResource(R.string.battery_charging_suffix)
    val batteryLowSuffix = stringResource(R.string.battery_low_suffix)

    var hold by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_switch_openhold,
                false
            )
        )
    }

    val effectiveOnline = connected && controllerOnline != false
    val buttonEnabled = effectiveOnline && action != DoorAction.None
    val isTransitioning = effectiveOnline && door == DoorState.Opened

    val targetContainerColor = when {
        !buttonEnabled -> sesamiColors.cardBorder
        action == DoorAction.Close -> sesamiColors.actionClose
        else -> sesamiColors.actionOpen
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        label = "heroButtonContainer"
    )
    val contentColor = when {
        !buttonEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        action == DoorAction.Close -> sesamiColors.onActionClose
        else -> sesamiColors.onActionOpen
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!connected && !configured && connectionError.isBlank()) {
            SetupRequiredBanner(onOpenSettings = onOpenSettings)
        } else if (!connected) {
            DisconnectedBanner(
                errorMessage = connectionError,
                onOpenStatus = onOpenStatus,
                onRetry = onRetry
            )
        } else if (controllerOnline == false || lockConnected == false) {
            val isControllerDown = controllerOnline == false
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isControllerDown) sesamiColors.statusErrorContainer else sesamiColors.statusWarnContainer,
                border = BorderStroke(
                    1.dp,
                    (if (isControllerDown) sesamiColors.statusError else sesamiColors.statusWarn).copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenStatus)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (isControllerDown) sesamiColors.statusError else sesamiColors.statusWarn,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (isControllerDown) {
                                    R.string.connection_status_controller_offline
                                } else {
                                    R.string.connection_status_lock_offline
                                }
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isControllerDown) {
                                sesamiColors.onStatusErrorContainer
                            } else {
                                sesamiColors.onStatusWarnContainer
                            }
                        )
                        Text(
                            text = stringResource(
                                if (isControllerDown) {
                                    R.string.home_controller_offline_subtitle
                                } else {
                                    R.string.home_lock_offline_subtitle
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = (
                                if (isControllerDown) {
                                    sesamiColors.onStatusErrorContainer
                                } else {
                                    sesamiColors.onStatusWarnContainer
                                }
                                ).copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Tactile circular hero action button with outer halo / transition ring
        Box(
            modifier = Modifier.size(228.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(228.dp)
                    .background(
                        color = containerColor.copy(alpha = if (buttonEnabled) 0.16f else 0.45f),
                        shape = CircleShape
                    )
            )

            if (isTransitioning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(220.dp),
                    strokeWidth = 4.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
            }

            Button(
                modifier = Modifier.size(196.dp),
                shape = CircleShape,
                enabled = buttonEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                    disabledContainerColor = sesamiColors.cardBorder,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = if (buttonEnabled) 8.dp else 0.dp,
                    pressedElevation = 2.dp,
                    disabledElevation = 0.dp
                ),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    when (action) {
                        DoorAction.None -> { /* no action */ }
                        DoorAction.Close -> {
                            sesami.closeDoor()
                            onFeedback(closingMessage)
                        }

                        DoorAction.Open -> {
                            val requireAuth = preferences.load(
                                R.string.preferences_key_require_biometric,
                                false
                            )
                            val executeOpen = {
                                sesami.openDoor(hold = hold)
                                onFeedback(if (hold) openingHoldMessage else openingMessage)
                            }
                            if (requireAuth) {
                                authenticate(executeOpen, onFeedback)
                            } else {
                                executeOpen()
                            }
                        }
                    }
                }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (buttonEnabled && action == DoorAction.Open) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock_open),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = doorActionText(action),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Hold door open pill card
        val holdEnabled = effectiveOnline && action == DoorAction.Open
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sesamiColors.cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Switch(
                    enabled = holdEnabled,
                    checked = hold,
                    onCheckedChange = {
                        hold = it
                        preferences.save(R.string.preferences_key_switch_openhold, it)
                    }
                )
                Text(
                    text = stringResource(R.string.door_mode_switch_text),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (holdEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        // Live status summary card
        val isDoorOpen = door == DoorState.Opened || door == DoorState.OpenHold
        val isLockOpen = lock in setOf(
            LockState.Unlocked,
            LockState.Unlocked2,
            LockState.Unlatched,
            LockState.Unlocking,
            LockState.Unlatching
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sesamiColors.cardBorder)
        ) {
            Column {
                LogicalStatusRow(
                    label = stringResource(R.string.home_label_door),
                    value = doorStateText(door),
                    tooltipRes = R.string.tooltip_electric_door_state,
                    badgeColor = when {
                        !connected -> MaterialTheme.colorScheme.surfaceVariant
                        door == DoorState.OpenHold -> sesamiColors.statusWarnContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    iconTint = when {
                        !connected -> MaterialTheme.colorScheme.onSurfaceVariant
                        door == DoorState.OpenHold -> sesamiColors.statusWarn
                        else -> MaterialTheme.colorScheme.primary
                    },
                    valueColor = when {
                        !connected -> MaterialTheme.colorScheme.onSurfaceVariant
                        door == DoorState.OpenHold -> sesamiColors.statusWarn
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    iconPainter = painterResource(
                        if (isDoorOpen) R.drawable.ic_door_open else R.drawable.ic_door_closed
                    )
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = sesamiColors.cardBorder
                )

                LogicalStatusRow(
                    label = stringResource(R.string.home_label_lock),
                    value = lockStateText(lock),
                    tooltipRes = R.string.tooltip_smart_lock_state,
                    badgeColor = when {
                        !connected -> MaterialTheme.colorScheme.surfaceVariant
                        isLockOpen -> sesamiColors.statusWarnContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    iconTint = when {
                        !connected -> MaterialTheme.colorScheme.onSurfaceVariant
                        isLockOpen -> sesamiColors.statusWarn
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    valueColor = if (connected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    iconVector = if (!isLockOpen) Icons.Filled.Lock else null,
                    iconPainter = if (isLockOpen) painterResource(R.drawable.ic_lock_open) else null
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = sesamiColors.cardBorder
                )

                LogicalStatusRow(
                    label = stringResource(R.string.home_label_connection),
                    value = connectionTypeText(connectionType),
                    tooltipRes = R.string.tooltip_sesami_connection_state,
                    badgeColor = if (connected) {
                        sesamiColors.statusOkContainer
                    } else {
                        sesamiColors.statusErrorContainer
                    },
                    iconTint = if (connected) {
                        sesamiColors.statusOk
                    } else {
                        sesamiColors.statusError
                    },
                    valueColor = if (connected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        sesamiColors.statusError
                    },
                    iconVector = when {
                        !connected -> Icons.Filled.Warning
                        connectionType == ConnectionType.Simulated -> Icons.Filled.Star
                        else -> null
                    },
                    iconPainter = when {
                        !connected -> null
                        connectionType == ConnectionType.Bluetooth -> painterResource(R.drawable.ic_bluetooth)
                        connectionType == ConnectionType.MQTT -> painterResource(R.drawable.ic_wifi)
                        else -> null
                    }
                )

                val batteryPercent = batteryCharge
                if (batteryPercent != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                        color = sesamiColors.cardBorder
                    )
                    val batteryText = when {
                        batteryCharging -> "$batteryPercent% ($batteryChargingSuffix)"
                        batteryCritical -> "$batteryPercent% ($batteryLowSuffix)"
                        else -> "$batteryPercent%"
                    }
                    LogicalStatusRow(
                        label = stringResource(R.string.home_label_battery),
                        value = batteryText,
                        tooltipRes = R.string.tooltip_lock_battery,
                        badgeColor = when {
                            batteryCritical -> sesamiColors.statusErrorContainer
                            batteryCharging -> sesamiColors.statusOkContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        iconTint = when {
                            batteryCritical -> sesamiColors.statusError
                            batteryCharging -> sesamiColors.statusOk
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        valueColor = when {
                            batteryCritical -> sesamiColors.statusError
                            batteryCharging -> sesamiColors.statusOk
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        iconPainter = painterResource(R.drawable.ic_battery)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LogicalViewPreview() {
    val context = LocalContext.current
    NukiSesamiAppTheme {
        LogicalView(
            sesami = NukiSesamiClient(context, null, null),
            modifier = Modifier,
            preferences = UserPreferences()
        )
    }
}
