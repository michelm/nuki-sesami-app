package com.example.nuki_sesami_app

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.nuki_sesami_app.connections.BluetoothService
import com.example.nuki_sesami_app.errors.BluetoothServiceError
import com.example.nuki_sesami_app.ui.misc.SelectedBluetoothDevice
import com.example.nuki_sesami_app.ui.misc.requiredAppPermissions
import com.example.nuki_sesami_app.ui.views.BluetoothDeviceDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34])
class BluetoothPermissionsAndDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun requiredAppPermissionsIncludesAndroid12BluetoothPermissions() {
        val permissions = requiredAppPermissions().toSet()

        assertTrue(permissions.contains(Manifest.permission.INTERNET))
        assertTrue(permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertTrue(permissions.contains(Manifest.permission.BLUETOOTH_SCAN))
        assertTrue(permissions.contains(Manifest.permission.BLUETOOTH_CONNECT))
        assertFalse(permissions.contains(Manifest.permission.BLUETOOTH))
    }

    @Test
    fun bluetoothDeviceDialogShowsPermissionPromptWhenPermissionDenied() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        var dismissCount = 0

        composeRule.setContent {
            BluetoothDeviceDialog(
                bluetoothAdapter = adapter,
                onDismiss = { dismissCount += 1 },
                onDeviceSelected = {}
            )
        }

        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Select Device").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Nearby devices (Bluetooth) permission is required to list paired devices."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Grant").assertIsDisplayed()
        composeRule.onNodeWithText("cancel").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun bluetoothDeviceDialogShowsNoDevicesWarningWhenPermissionGranted() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        var dismissed = false

        composeRule.setContent {
            BluetoothDeviceDialog(
                bluetoothAdapter = null,
                onDismiss = { dismissed = true },
                onDeviceSelected = {}
            )
        }

        composeRule.onNodeWithText("Select Device").assertIsDisplayed()
        composeRule.onNodeWithText("No paired devices available").assertIsDisplayed()
        composeRule.onNodeWithText("cancel").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun bluetoothDeviceDialogListsPairedDevicesAndSelectsOnClick() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val device = adapter.getRemoteDevice("B8:27:EB:B9:2A:F0")
        Shadows.shadowOf(device).setName("raspi-door")
        Shadows.shadowOf(adapter).setBondedDevices(setOf(device))

        var selected: SelectedBluetoothDevice? = null

        composeRule.setContent {
            BluetoothDeviceDialog(
                bluetoothAdapter = adapter,
                onDismiss = {},
                onDeviceSelected = { selected = it }
            )
        }

        composeRule.onNodeWithText("raspi-door").assertIsDisplayed().performClick()
        assertEquals(SelectedBluetoothDevice("raspi-door", "B8:27:EB:B9:2A:F0"), selected)
    }

    @Test
    fun bluetoothServiceThrowsBluetoothServiceErrorWhenConnectPermissionDenied() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

        val error = assertThrows(BluetoothServiceError::class.java) {
            BluetoothService(
                context = app,
                adapter = adapter,
                coroutineScope = null,
                nukiDeviceID = "3807B7EC",
                address = "B8:27:EB:B9:2A:F0"
            )
        }

        assertTrue(error.message.orEmpty().contains("connect permission"))
    }

    @Test
    fun bluetoothServiceSkipsCancelDiscoveryWhenScanPermissionDenied() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_SCAN)
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        Shadows.shadowOf(adapter).setBondedDevices(emptySet())

        val error = assertThrows(BluetoothServiceError::class.java) {
            BluetoothService(
                context = app,
                adapter = adapter,
                coroutineScope = null,
                nukiDeviceID = "3807B7EC",
                address = "B8:27:EB:B9:2A:F0"
            )
        }

        assertTrue(error.message.orEmpty().contains("not found"))
    }
}
