package com.example.nuki_sesami_app.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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

@Composable
fun DetailedStatusViewEntry(icon: ImageVector, caption: String, state: String, tint: Color? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { /* No action */ },
            enabled = false
        ) {
            if (tint != null) {
                Icon(imageVector = icon, contentDescription = null, tint = tint)
            } else {
                Icon(imageVector = icon, contentDescription = null)
            }
        }
        Text("$caption: ")
        Text(state, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DetailedStatusView(sesami: NukiSesamiClient, modifier: Modifier = Modifier) {
    val action by sesami.doorAction.observeAsState()
    val door by sesami.doorState.observeAsState()
    val mode by sesami.doorMode.observeAsState()
    val sensor by sesami.doorSensor.observeAsState()
    val lock by sesami.lockState.observeAsState()
    val serverVersion by sesami.version.observeAsState()
    val connected by sesami.connected.observeAsState()
    val simulated by sesami.simulated.observeAsState()
    val activated by sesami.activated.observeAsState()
    val connectionType by sesami.connectionType.observeAsState()
    val connectionError by sesami.connectionError.observeAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        DetailedStatusViewEntry(
            Icons.Filled.CheckCircle,
            stringResource(R.string.detailed_status_view_door_action),
            doorActionText(action)
        )

        DetailedStatusViewEntry(
            Icons.Filled.Home,
            stringResource(R.string.detailed_status_view_door_state),
            doorStateText(door)
        )

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_door_mode),
            doorModeText(mode)
        )

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_door_sensor),
            doorSensorText(sensor)
        )

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_lock_state),
            lockStateText(lock)
        )

        if (NUKI_SESAMI_DEMO_ENABLED) {
            DetailedStatusViewEntry(
                Icons.Filled.Star,
                stringResource(R.string.detailed_status_view_simulated),
                simulated.toString(),
                tint = if (simulated) MaterialTheme.colorScheme.primary else null
            )
        }

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_server_version),
            serverVersion
        )

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_activated),
            activated.toString()
        )

        DetailedStatusViewEntry(
            icon = if (connected) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            caption = stringResource(R.string.detailed_status_view_connected),
            state = connected.toString(),
            tint = if (connected) null else MaterialTheme.colorScheme.error
        )

        DetailedStatusViewEntry(
            Icons.Filled.Info,
            stringResource(R.string.detailed_status_view_connection_type),
            connectionTypeText(connectionType)
        )

        HorizontalDivider(
            thickness = 2.dp,
            modifier = Modifier.padding(5.dp)
        )

        if (connectionError.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    modifier = Modifier
                        .padding(start = 5.dp, end = 5.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    value = connectionError.ifEmpty { "<none>" },
                    readOnly = true,
                    onValueChange = {},
                    label = { Text(stringResource(R.string.detailed_status_view_connection_error)) },
                    singleLine = false
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DetailedStatusViewPreview() {
    val context = LocalContext.current
    DetailedStatusView(
        modifier = Modifier,
        sesami = NukiSesamiClient(context, null, null)
    )
}
