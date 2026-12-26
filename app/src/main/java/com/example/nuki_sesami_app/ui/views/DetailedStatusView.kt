package com.example.nuki_sesami_app.ui.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nuki_sesami_app.NukiSesamiClient
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEMO_ENABLED
import com.example.nuki_sesami_app.ui.misc.connectionTypeText
import com.example.nuki_sesami_app.ui.misc.doorActionText
import com.example.nuki_sesami_app.ui.misc.doorModeText
import com.example.nuki_sesami_app.ui.misc.doorSensorText
import com.example.nuki_sesami_app.ui.misc.doorStateText
import com.example.nuki_sesami_app.ui.misc.lockStateText
import com.example.nuki_sesami_app.ui.misc.observeAsState
import com.example.nuki_sesami_app.ui.theme.LocalSesamiColors
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme

@Composable
private fun StatusSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun StatusStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val sesamiColors = LocalSesamiColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = sesamiColors.tileBackground,
        border = BorderStroke(1.dp, sesamiColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
private fun StatusKeyValueRow(caption: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun RelayStatusPill(label: String, active: Boolean) {
    val sesamiColors = LocalSesamiColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = sesamiColors.tileBackground,
        border = BorderStroke(1.dp, if (active) sesamiColors.statusOk else sesamiColors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (active) sesamiColors.statusOk else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
fun DetailedStatusView(
    sesami: NukiSesamiClient,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onFeedback: (String) -> Unit = {}
) {
    val action by sesami.doorAction.observeAsState()
    val door by sesami.doorState.observeAsState()
    val mode by sesami.doorMode.observeAsState()
    val sensor by sesami.doorSensor.observeAsState()
    val lock by sesami.lockState.observeAsState()
    val serverVersion by sesami.version.observeAsState()
    val connected by sesami.connected.observeAsState()
    val controllerOnline by sesami.controllerOnline.observeAsState()
    val lockConnected by sesami.lockConnected.observeAsState()
    val batteryCharge by sesami.batteryCharge.observeAsState()
    val batteryCritical by sesami.batteryCritical.observeAsState()
    val batteryCharging by sesami.batteryCharging.observeAsState()
    val relayOpenClose by sesami.relayOpenClose.observeAsState()
    val relayOpenHold by sesami.relayOpenHold.observeAsState()
    val relayOpenDoor by sesami.relayOpenDoor.observeAsState()
    val simulated by sesami.simulated.observeAsState()
    val activated by sesami.activated.observeAsState()
    val connectionType by sesami.connectionType.observeAsState()
    val connectionError by sesami.connectionError.observeAsState()

    val sesamiColors = LocalSesamiColors.current
    val clipboardManager = LocalClipboardManager.current
    val copiedMessage = stringResource(R.string.snackbar_error_copied)
    val yesLabel = stringResource(R.string.status_value_yes)
    val noLabel = stringResource(R.string.status_value_no)
    val onlineLabel = stringResource(R.string.status_value_online)
    val offlineLabel = stringResource(R.string.status_value_offline)
    val batteryChargingSuffix = stringResource(R.string.battery_charging_suffix)
    val batteryLowSuffix = stringResource(R.string.battery_low_suffix)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        // Card 1: Door & Lock 2x2 grid
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sesamiColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                StatusSectionTitle(stringResource(R.string.status_section_door_and_lock))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusStatTile(
                        label = stringResource(R.string.detailed_status_view_door_state),
                        value = doorStateText(door),
                        modifier = Modifier.weight(1f)
                    )
                    StatusStatTile(
                        label = stringResource(R.string.detailed_status_view_door_mode),
                        value = doorModeText(mode),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusStatTile(
                        label = stringResource(R.string.detailed_status_view_lock_state),
                        value = lockStateText(lock),
                        modifier = Modifier.weight(1f)
                    )
                    StatusStatTile(
                        label = stringResource(R.string.detailed_status_view_door_sensor),
                        value = doorSensorText(sensor),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RelayStatusPill(
                        label = stringResource(R.string.status_relay_openclose),
                        active = relayOpenClose
                    )
                    RelayStatusPill(
                        label = stringResource(R.string.status_relay_openhold),
                        active = relayOpenHold
                    )
                    RelayStatusPill(
                        label = stringResource(R.string.status_relay_opendoor),
                        active = relayOpenDoor
                    )
                }
            }
        }

        // Card 2: Connection & Service
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sesamiColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                StatusSectionTitle(stringResource(R.string.status_section_connection))

                StatusKeyValueRow(
                    caption = stringResource(R.string.detailed_status_view_door_action),
                    value = doorActionText(action)
                )
                HorizontalDivider(color = sesamiColors.cardBorder)

                StatusKeyValueRow(
                    caption = stringResource(R.string.detailed_status_view_connection_type),
                    value = connectionTypeText(connectionType)
                )
                HorizontalDivider(color = sesamiColors.cardBorder)

                StatusKeyValueRow(
                    caption = stringResource(R.string.detailed_status_view_connected),
                    value = if (connected) yesLabel else noLabel,
                    valueColor = if (connected) sesamiColors.statusOk else sesamiColors.statusError
                )
                HorizontalDivider(color = sesamiColors.cardBorder)

                controllerOnline?.let { isOnline ->
                    StatusKeyValueRow(
                        caption = stringResource(R.string.status_label_controller_online),
                        value = if (isOnline) onlineLabel else offlineLabel,
                        valueColor = if (isOnline) sesamiColors.statusOk else sesamiColors.statusError
                    )
                    HorizontalDivider(color = sesamiColors.cardBorder)
                }

                lockConnected?.let { isLockOnline ->
                    StatusKeyValueRow(
                        caption = stringResource(R.string.status_label_lock_link),
                        value = if (isLockOnline) onlineLabel else offlineLabel,
                        valueColor = if (isLockOnline) sesamiColors.statusOk else sesamiColors.statusWarn
                    )
                    HorizontalDivider(color = sesamiColors.cardBorder)
                }

                batteryCharge?.let { charge ->
                    val batteryText = when {
                        batteryCharging -> "$charge% ($batteryChargingSuffix)"
                        batteryCritical -> "$charge% ($batteryLowSuffix)"
                        else -> "$charge%"
                    }
                    StatusKeyValueRow(
                        caption = stringResource(R.string.status_label_lock_battery),
                        value = batteryText,
                        valueColor = when {
                            batteryCritical -> sesamiColors.statusError
                            batteryCharging -> sesamiColors.statusOk
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    HorizontalDivider(color = sesamiColors.cardBorder)
                }

                StatusKeyValueRow(
                    caption = stringResource(R.string.detailed_status_view_activated),
                    value = if (activated) yesLabel else noLabel
                )
                HorizontalDivider(color = sesamiColors.cardBorder)

                StatusKeyValueRow(
                    caption = stringResource(R.string.detailed_status_view_server_version),
                    value = serverVersion
                )

                if (NUKI_SESAMI_DEMO_ENABLED) {
                    HorizontalDivider(color = sesamiColors.cardBorder)
                    StatusKeyValueRow(
                        caption = stringResource(R.string.detailed_status_view_simulated),
                        value = if (simulated) yesLabel else noLabel
                    )
                }
            }
        }

        // Card 3: Connection Error (with Copy and Retry actions)
        if (connectionError.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = sesamiColors.statusErrorContainer,
                border = BorderStroke(1.dp, sesamiColors.statusError.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = sesamiColors.statusError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.detailed_status_view_connection_error),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = sesamiColors.onStatusErrorContainer
                        )
                    }

                    Text(
                        text = connectionError,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = sesamiColors.onStatusErrorContainer
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(connectionError))
                                onFeedback(copiedMessage)
                            },
                            border = BorderStroke(1.dp, sesamiColors.statusError.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_content_copy),
                                contentDescription = null,
                                tint = sesamiColors.onStatusErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.button_copy),
                                color = sesamiColors.onStatusErrorContainer
                            )
                        }

                        if (!connected) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = sesamiColors.statusError,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.button_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DetailedStatusViewPreview() {
    val context = LocalContext.current
    NukiSesamiAppTheme {
        DetailedStatusView(
            modifier = Modifier,
            sesami = NukiSesamiClient(context, null, null)
        )
    }
}
