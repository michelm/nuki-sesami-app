package com.example.nuki_sesami_app

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorSensorState
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockState
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.AboutDialog
import com.example.nuki_sesami_app.ui.views.DetailedStatusView
import com.example.nuki_sesami_app.ui.views.LogicalView
import com.example.nuki_sesami_app.ui.views.SettingsView
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Headless Compose UI tests + Roborazzi PNG snapshot previews.
 *
 * Run `./gradlew recordRoborazziDebug` (or `just preview-android`) on laptop or workstation
 * to render PNG previews under `app/src/test/snapshots/images/` for visual inspection in VS Code.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ComposeScreenSnapshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val deviceId = "3807B7EC"

    private fun buildClient(configure: (FakeConnection) -> Unit): NukiSesamiClient {
        val context = RuntimeEnvironment.getApplication()
        val fake = FakeConnection()
        val client = NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() },
            connectionFactory = { fake }
        )
        client.activate()
        configure(fake)
        return client
    }

    @Test
    fun logicalViewDisconnected() {
        val client = buildClient { fake ->
            fake.setConnected(false)
            fake.setError("Connection refused")
        }

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(sesami = client, modifier = Modifier, preferences = UserPreferences())
            }
        }

        composeRule.onNodeWithText("---").assertIsNotEnabled()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun logicalViewConnectedClosed() {
        val client = buildClient { fake ->
            fake.setConnected(true)
            fake.emit("sesami/$deviceId/version", "3.0.1")
            fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
            fake.emit("sesami/$deviceId/mode", DoorMode.OpenClose.value.toString())
            fake.emit("nuki/$deviceId/state", LockState.Locked.value.toString())
            fake.emit("nuki/$deviceId/doorsensorState", DoorSensorState.DoorClosed.value.toString())
        }

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(sesami = client, modifier = Modifier, preferences = UserPreferences())
            }
        }

        composeRule.onNodeWithText("open").assertIsEnabled()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun logicalViewConnectedClosedDarkMode() {
        val client = buildClient { fake ->
            fake.setConnected(true)
            fake.emit("sesami/$deviceId/version", "3.0.2")
            fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
            fake.emit("sesami/$deviceId/mode", DoorMode.OpenClose.value.toString())
            fake.emit("nuki/$deviceId/state", LockState.Locked.value.toString())
            fake.emit("nuki/$deviceId/doorsensorState", DoorSensorState.DoorClosed.value.toString())
        }

        composeRule.setContent {
            NukiSesamiAppTheme(darkTheme = true, dynamicColor = false) {
                LogicalView(sesami = client, modifier = Modifier, preferences = UserPreferences())
            }
        }

        composeRule.onNodeWithText("open").assertIsEnabled()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun logicalViewConnectedOpenHold() {
        val client = buildClient { fake ->
            fake.setConnected(true)
            fake.emit("sesami/$deviceId/version", "3.0.1")
            fake.emit("sesami/$deviceId/state", DoorState.OpenHold.value.toString())
            fake.emit("sesami/$deviceId/mode", DoorMode.OpenHold.value.toString())
            fake.emit("nuki/$deviceId/state", LockState.Unlocked.value.toString())
            fake.emit("nuki/$deviceId/doorsensorState", DoorSensorState.DoorOpened.value.toString())
        }

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(sesami = client, modifier = Modifier, preferences = UserPreferences())
            }
        }

        composeRule.onNodeWithText("close").assertIsEnabled()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun detailedStatusViewWithError() {
        val client = buildClient { fake ->
            fake.setConnected(false)
            fake.setError("MqttException: Timed out waiting for a response from the server")
            fake.emit("sesami/$deviceId/version", "3.0.1")
        }

        composeRule.setContent {
            NukiSesamiAppTheme {
                DetailedStatusView(sesami = client, modifier = Modifier)
            }
        }

        composeRule.onNodeWithText("3.0.1").assertExists()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun settingsViewMqttMode() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context).apply {
            save(R.string.preferences_key_nuki_device_id, deviceId)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
            save(R.string.preferences_key_prefer_bluetooth, false)
        }
        val client = buildClient { it.setConnected(true) }

        composeRule.setContent {
            NukiSesamiAppTheme {
                SettingsView(sesami = client, modifier = Modifier, preferences = prefs)
            }
        }

        composeRule.onNodeWithText("MQTT Hostname").assertExists()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun settingsViewBluetoothMode() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context).apply {
            save(R.string.preferences_key_nuki_device_id, deviceId)
            save(R.string.preferences_key_bluetooth_device, "raspi-door")
            save(R.string.preferences_key_bluetooth_address, "AA:BB:CC:DD:EE:FF")
            save(R.string.preferences_key_prefer_bluetooth, true)
        }
        val client = buildClient { it.setConnected(true) }

        composeRule.setContent {
            NukiSesamiAppTheme {
                SettingsView(sesami = client, modifier = Modifier, preferences = prefs)
            }
        }

        composeRule.onNodeWithText("Bluetooth Device").assertExists()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun aboutDialogPreviewSnapshot() {
        composeRule.setContent {
            NukiSesamiAppTheme {
                AboutDialog(onDismissRequest = {})
            }
        }

        composeRule.onNodeWithText("Nuki Sesami").assertExists()
        composeRule.onRoot().captureRoboImage()
    }
}
