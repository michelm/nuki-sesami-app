package com.example.nuki_sesami_app.ui.views

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.ui.misc.SelectedBluetoothDevice

@Composable
fun BluetoothDeviceDialog(
    bluetoothAdapter: BluetoothAdapter?,
    onDismiss: () -> Unit,
    onDeviceSelected: (SelectedBluetoothDevice) -> Unit
) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        permissionGranted = permissions[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
    }

    val devices: List<SelectedBluetoothDevice>? = if (
        permissionGranted &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    ) {
        try {
            bluetoothAdapter?.bondedDevices?.map { device ->
                SelectedBluetoothDevice(
                    name = device.name ?: device.address,
                    address = device.address
                )
            } ?: emptyList()
        } catch (_: SecurityException) {
            null
        }
    } else {
        null
    }

    if (devices == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.settings_select_bluetooth_device)) },
            text = { Text(stringResource(R.string.settings_bluetooth_warn_no_permission)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_CONNECT,
                                Manifest.permission.BLUETOOTH_SCAN
                            )
                        )
                    }
                ) {
                    Text(stringResource(R.string.settings_bluetooth_grant_permission))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_select_bluetooth_device)) },
        text = {
            Column {
                HorizontalDivider()

                if (devices.isNotEmpty()) {
                    devices.forEach { device ->
                        Text(
                            text = device.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDeviceSelected(device)
                                }
                                .padding(8.dp)
                        )
                    }
                } else {
                    Text(stringResource(R.string.settings_bluetooth_warn_no_devices))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun BluetoothDeviceDialogPreview() {
    BluetoothDeviceDialog(
        bluetoothAdapter = null,
        onDismiss = {},
        onDeviceSelected = {}
    )
}
