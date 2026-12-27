package com.example.nuki_sesami_app.ui.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nuki_sesami_app.NukiSesamiClient
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_CHANNEL
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_DEVICE
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_DEVICE_ID
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_PASSWORD
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_PORT
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_TLS_PORT
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_USERNAME
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_USE_TLS
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEMO_ENABLED
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MAX_BLUETOOTH_CHANNEL
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MAX_MQTT_PORT
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MIN_BLUETOOTH_CHANNEL
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MIN_MQTT_PORT
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.base.applyProvisioningConfig
import com.example.nuki_sesami_app.base.parseProvisioningInput
import com.example.nuki_sesami_app.connections.TransportMode
import com.example.nuki_sesami_app.ui.misc.launchQrCodeScanner
import com.example.nuki_sesami_app.ui.theme.LocalSesamiColors
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import java.net.URI
import java.net.URISyntaxException

private val NUKI_DEVICE_ID_REGEX = Regex("^[0-9A-Fa-f]{1,8}$")

fun isValidNukiDeviceIDArg(arg: String): Boolean {
    return NUKI_DEVICE_ID_REGEX.matches(arg)
}

fun isValidMqttHostnameArg(arg: String): Boolean {
    val trimmed = arg.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) {
        return false
    }
    return try {
        val uri = URI("tcp://$trimmed:$NUKI_SESAMI_DEFAULT_MQTT_PORT")
        !uri.host.isNullOrBlank() && uri.port == NUKI_SESAMI_DEFAULT_MQTT_PORT
    } catch (_: URISyntaxException) {
        false
    }
}

fun parseMqttPortArg(arg: Int?): Int? {
    if (arg == null || arg < NUKI_SESAMI_MIN_MQTT_PORT || arg > NUKI_SESAMI_MAX_MQTT_PORT) {
        return null
    }

    return arg
}

fun parseBluetoothChannelArg(arg: Int?): Int? {
    if (arg == null || arg < NUKI_SESAMI_MIN_BLUETOOTH_CHANNEL || arg > NUKI_SESAMI_MAX_BLUETOOTH_CHANNEL) {
        return null
    }

    return arg
}

@Composable
private fun SettingsSectionCard(title: String, content: @Composable () -> Unit) {
    val sesamiColors = LocalSesamiColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, sesamiColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
fun SettingsViewSelectSimulation(preferences: UserPreferences) {
    var simulation by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_simulation_mode,
                false
            )
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            stringResource(R.string.connection_type_demo),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = simulation,
            onCheckedChange = {
                simulation = it
                preferences.save(R.string.preferences_key_simulation_mode, it)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsViewSelectConnectionType(
    selectedMode: TransportMode,
    preferences: UserPreferences,
    onSelectMode: (TransportMode) -> Unit
) {
    val options = listOf(
        Triple(TransportMode.Auto, R.string.connection_type_auto, null),
        Triple(TransportMode.Mqtt, R.string.connection_type_mqtt, R.drawable.ic_wifi),
        Triple(TransportMode.Bluetooth, R.string.connection_type_bluetooth, R.drawable.ic_bluetooth)
    )

    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth()
    ) {
        options.forEachIndexed { index, (mode, labelRes, iconRes) ->
            val selected = selectedMode == mode
            SegmentedButton(
                selected = selected,
                onClick = {
                    if (!selected) {
                        TransportMode.save(preferences, mode)
                        onSelectMode(mode)
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        SegmentedButtonDefaults.Icon(active = selected)
                    }
                }
            ) {
                Text(
                    text = stringResource(labelRes),
                    maxLines = 1,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun SettingsViewNukiDeviceID(preferences: UserPreferences) {
    var nukiDeviceID by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_nuki_device_id,
                NUKI_SESAMI_DEFAULT_DEVICE_ID
            )
        )
    }
    var validNukiDeviceID by remember { mutableStateOf(isValidNukiDeviceIDArg(nukiDeviceID)) }

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = nukiDeviceID,
        onValueChange = {
            nukiDeviceID = it
            validNukiDeviceID = isValidNukiDeviceIDArg(it)
            if (validNukiDeviceID) {
                preferences.save(
                    R.string.preferences_key_nuki_device_id,
                    nukiDeviceID
                )
            }
        },
        label = { Text(stringResource(R.string.settings_label_nuki_device_id)) },
        placeholder = { Text(stringResource(R.string.settings_placeholder_device_id)) },
        supportingText = { Text(stringResource(R.string.settings_helper_device_id)) },
        singleLine = true,
        isError = nukiDeviceID.isNotEmpty() && !validNukiDeviceID,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )
}

@Composable
fun SettingsViewMqtt(preferences: UserPreferences) {
    var host by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_mqtt_hostname,
                NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME
            )
        )
    }
    var port by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_mqtt_port,
                NUKI_SESAMI_DEFAULT_MQTT_PORT
            ).toString()
        )
    }
    var user by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_mqtt_username,
                NUKI_SESAMI_DEFAULT_MQTT_USERNAME
            )
        )
    }
    var password by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_mqtt_password,
                NUKI_SESAMI_DEFAULT_MQTT_PASSWORD
            )
        )
    }
    var useTls by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_mqtt_use_tls,
                NUKI_SESAMI_DEFAULT_MQTT_USE_TLS
            )
        )
    }
    var validHost by remember { mutableStateOf(isValidMqttHostnameArg(host)) }
    var validPort by remember { mutableStateOf(parseMqttPortArg(port.toIntOrNull()) != null) }
    var passwordVisible by remember { mutableStateOf(false) }

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = host,
        onValueChange = {
            host = it
            validHost = isValidMqttHostnameArg(it)
            if (validHost) {
                preferences.save(R.string.preferences_key_mqtt_hostname, it.trim())
            }
        },
        label = { Text(stringResource(R.string.settings_label_mqtt_hostname)) },
        placeholder = { Text(stringResource(R.string.settings_placeholder_mqtt_hostname)) },
        supportingText = { Text(stringResource(R.string.settings_helper_mqtt_hostname)) },
        singleLine = true,
        isError = host.isNotEmpty() && !validHost,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = port,
        onValueChange = {
            val num = parseMqttPortArg(it.toIntOrNull())
            if (num != null) {
                preferences.save(R.string.preferences_key_mqtt_port, num)
            }
            port = it
            validPort = (num != null)
        },
        label = { Text(stringResource(R.string.settings_label_mqtt_port)) },
        supportingText = { Text(stringResource(R.string.settings_helper_mqtt_port)) },
        singleLine = true,
        isError = !validPort,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next
        )
    )

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = user,
        onValueChange = {
            user = it
            preferences.save(R.string.preferences_key_mqtt_username, user)
        },
        label = { Text(stringResource(R.string.settings_label_mqtt_username)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = password,
        onValueChange = {
            password = it
            preferences.save(R.string.preferences_key_mqtt_password, password)
        },
        label = { Text(stringResource(R.string.settings_label_mqtt_password)) },
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            val iconRes = if (passwordVisible) {
                R.drawable.ic_visibility_off
            } else {
                R.drawable.ic_visibility
            }

            val description = stringResource(
                if (passwordVisible) R.string.settings_password_hide else R.string.settings_password_show
            )

            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(painter = painterResource(iconRes), contentDescription = description)
            }
        }
    )

    val tlsSwitchLabel = stringResource(R.string.settings_label_mqtt_use_tls)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = tlsSwitchLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_helper_mqtt_tls),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            modifier = Modifier.semantics { contentDescription = tlsSwitchLabel },
            checked = useTls,
            onCheckedChange = { enabled ->
                useTls = enabled
                preferences.save(R.string.preferences_key_mqtt_use_tls, enabled)
                if (enabled && port == NUKI_SESAMI_DEFAULT_MQTT_PORT.toString()) {
                    port = NUKI_SESAMI_DEFAULT_MQTT_TLS_PORT.toString()
                    validPort = true
                    preferences.save(R.string.preferences_key_mqtt_port, NUKI_SESAMI_DEFAULT_MQTT_TLS_PORT)
                } else if (!enabled && port == NUKI_SESAMI_DEFAULT_MQTT_TLS_PORT.toString()) {
                    port = NUKI_SESAMI_DEFAULT_MQTT_PORT.toString()
                    validPort = true
                    preferences.save(R.string.preferences_key_mqtt_port, NUKI_SESAMI_DEFAULT_MQTT_PORT)
                }
            }
        )
    }
}

@Composable
fun SettingsViewBluetooth(preferences: UserPreferences, showDeviceDialog: () -> Unit) {
    var device by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_bluetooth_device,
                NUKI_SESAMI_DEFAULT_BLUETOOTH_DEVICE
            )
        )
    }
    var channel by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_bluetooth_channel,
                NUKI_SESAMI_DEFAULT_BLUETOOTH_CHANNEL
            ).toString()
        )
    }
    var validChannel by remember { mutableStateOf(parseBluetoothChannelArg(channel.toIntOrNull()) != null) }
    val prefKeyBluetoothDevice = stringResource(R.string.preferences_key_bluetooth_device)
    val deviceInteractionSource = remember { MutableInteractionSource() }

    DisposableEffect(preferences, prefKeyBluetoothDevice) {
        val unsubscribe = preferences.subscribe { key, value ->
            if (key == prefKeyBluetoothDevice) {
                device = value.toString()
            }
        }
        onDispose {
            unsubscribe()
        }
    }

    LaunchedEffect(deviceInteractionSource) {
        deviceInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                showDeviceDialog()
            }
        }
    }

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = device,
        onValueChange = {},
        interactionSource = deviceInteractionSource,
        label = { Text(stringResource(R.string.settings_label_bluetooth_device)) },
        placeholder = { Text(stringResource(R.string.settings_placeholder_bluetooth_device)) },
        supportingText = { Text(stringResource(R.string.settings_helper_bluetooth_device)) },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_bluetooth),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(),
        readOnly = true
    )

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = channel,
        onValueChange = {
            val num = parseBluetoothChannelArg(it.toIntOrNull())
            if (num != null) {
                preferences.save(
                    R.string.preferences_key_bluetooth_channel,
                    num
                )
            }
            channel = it
            validChannel = (num != null)
        },
        label = { Text(stringResource(R.string.settings_label_bluetooth_channel)) },
        supportingText = { Text(stringResource(R.string.settings_helper_bluetooth_channel)) },
        singleLine = true,
        isError = !validChannel,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
fun SettingsViewSecurity(preferences: UserPreferences) {
    var requireBiometric by remember {
        mutableStateOf(
            preferences.load(
                R.string.preferences_key_require_biometric,
                false
            )
        )
    }
    val biometricLabel = stringResource(R.string.settings_label_require_biometric)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = biometricLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_helper_require_biometric),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            modifier = Modifier.semantics { contentDescription = biometricLabel },
            checked = requireBiometric,
            onCheckedChange = { enabled ->
                requireBiometric = enabled
                preferences.save(R.string.preferences_key_require_biometric, enabled)
            }
        )
    }
}

@Composable
private fun PasteConfigDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_import_dialog_title)) },
        text = {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(stringResource(R.string.settings_import_dialog_hint)) },
                minLines = 3,
                maxLines = 6
            )
        },
        confirmButton = {
            Button(
                enabled = input.isNotBlank(),
                onClick = { onImport(input) }
            ) {
                Text(stringResource(R.string.settings_import_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        }
    )
}

@Composable
fun SettingsView(
    sesami: NukiSesamiClient,
    modifier: Modifier = Modifier,
    preferences: UserPreferences,
    onFeedback: (String) -> Unit = {},
    onLaunchQrScanner: ((onScanned: (String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    var transportMode by remember {
        mutableStateOf(TransportMode.load(preferences))
    }
    var importRevision by remember { mutableIntStateOf(0) }
    var showBluetoothDeviceDialog by remember { mutableStateOf(false) }
    var showPasteConfigDialog by remember { mutableStateOf(false) }
    val importSuccessMessage = stringResource(R.string.settings_import_success)
    val importInvalidMessage = stringResource(R.string.settings_import_invalid)

    val handleImport: (String) -> Unit = { raw ->
        val parsed = parseProvisioningInput(raw)
        if (parsed != null) {
            applyProvisioningConfig(parsed, preferences)
            transportMode = TransportMode.load(preferences)
            importRevision += 1
            onFeedback(importSuccessMessage)
        } else {
            onFeedback(importInvalidMessage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (NUKI_SESAMI_DEMO_ENABLED) {
                SettingsViewSelectSimulation(preferences)
            }

            SettingsViewSelectConnectionType(
                selectedMode = transportMode,
                preferences = preferences,
                onSelectMode = { transportMode = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val launcher = onLaunchQrScanner
                            ?: { onScanned, onError -> launchQrCodeScanner(context, onScanned, onError) }
                        launcher(handleImport, onFeedback)
                    }
                ) {
                    Text(stringResource(R.string.settings_button_scan_qr))
                }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { showPasteConfigDialog = true }
                ) {
                    Text(stringResource(R.string.settings_button_paste_config))
                }
            }

            key(importRevision) {
                SettingsSectionCard(title = stringResource(R.string.settings_section_device)) {
                    SettingsViewNukiDeviceID(preferences)
                }

                if (transportMode == TransportMode.Mqtt || transportMode == TransportMode.Auto) {
                    SettingsSectionCard(title = stringResource(R.string.settings_section_mqtt)) {
                        SettingsViewMqtt(preferences)
                    }
                }

                if (transportMode == TransportMode.Bluetooth || transportMode == TransportMode.Auto) {
                    SettingsSectionCard(title = stringResource(R.string.settings_section_bluetooth)) {
                        SettingsViewBluetooth(
                            preferences = preferences,
                            showDeviceDialog = { showBluetoothDeviceDialog = true }
                        )
                    }
                }

                SettingsSectionCard(title = stringResource(R.string.settings_section_security)) {
                    SettingsViewSecurity(preferences)
                }
            }
        }

        if (showBluetoothDeviceDialog) {
            BluetoothDeviceDialog(
                bluetoothAdapter = sesami.bluetoothAdapter,
                onDismiss = { showBluetoothDeviceDialog = false },
                onDeviceSelected = {
                    showBluetoothDeviceDialog = false
                    preferences.save(R.string.preferences_key_bluetooth_address, it.address)
                    preferences.save(R.string.preferences_key_bluetooth_device, it.name)
                }
            )
        }

        if (showPasteConfigDialog) {
            PasteConfigDialog(
                onDismiss = { showPasteConfigDialog = false },
                onImport = { raw ->
                    showPasteConfigDialog = false
                    handleImport(raw)
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsViewPreview() {
    val context = LocalContext.current
    NukiSesamiAppTheme {
        SettingsView(
            sesami = NukiSesamiClient(context, null, null),
            modifier = Modifier,
            preferences = UserPreferences()
        )
    }
}
