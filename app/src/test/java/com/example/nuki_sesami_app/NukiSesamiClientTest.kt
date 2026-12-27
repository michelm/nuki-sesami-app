package com.example.nuki_sesami_app

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.ConnectionType
import com.example.nuki_sesami_app.connections.NukiSesamiConnection
import com.example.nuki_sesami_app.connections.TransportMode
import com.example.nuki_sesami_app.state.DoorAction
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorSensorState
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockState
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.DetailedStatusView
import com.example.nuki_sesami_app.ui.views.LogicalView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

internal class FakeConnection : NukiSesamiConnection() {
    val published = mutableListOf<Pair<String, String>>()
    var startedCount = 0
    var closedCount = 0
    var onStart: (() -> Unit)? = null

    fun setConnected(value: Boolean) {
        connected.value = value
    }

    fun setError(message: String) {
        error.value = message
    }

    fun emit(topic: String, payload: String) {
        notify(topic, payload)
    }

    override fun start() {
        startedCount += 1
        onStart?.invoke()
    }

    override fun close() {
        closedCount += 1
    }

    override fun publish(topic: String, value: String) {
        published.add(topic to value)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NukiSesamiClientTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val deviceId = "3807B7EC"

    private fun createClient(fake: FakeConnection): NukiSesamiClient {
        val context = RuntimeEnvironment.getApplication()
        return NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() },
            connectionFactory = { fake }
        )
    }

    @Test
    fun updatesObservablesAndDoorActionFromIncomingMessages() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()

        fake.setConnected(true)
        fake.emit("sesami/$deviceId/version", "3.0.1")
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
        fake.emit("sesami/$deviceId/mode", DoorMode.OpenClose.value.toString())
        fake.emit("nuki/$deviceId/state", LockState.Locked.value.toString())
        fake.emit("nuki/$deviceId/doorsensorState", DoorSensorState.DoorClosed.value.toString())

        assertTrue(client.activated.value)
        assertTrue(client.connected.value)
        assertEquals("3.0.1", client.version.value)
        assertEquals(DoorState.Closed, client.doorState.value)
        assertEquals(DoorAction.Open, client.doorAction.value)
        assertEquals(DoorMode.OpenClose, client.doorMode.value)
        assertEquals(LockState.Locked, client.lockState.value)
        assertEquals(DoorSensorState.DoorClosed, client.doorSensor.value)

        fake.emit("sesami/$deviceId/state", DoorState.Opened.value.toString())
        assertEquals(DoorAction.None, client.doorAction.value)

        fake.emit("sesami/$deviceId/state", DoorState.OpenHold.value.toString())
        assertEquals(DoorAction.Close, client.doorAction.value)

        fake.emit("sesami/$deviceId/state", "not-a-number")
        assertEquals(DoorState.Unknown, client.doorState.value)
        assertEquals(DoorAction.None, client.doorAction.value)
    }

    @Test
    fun publishesExpectedDoorRequestsWhenActivated() {
        val fake = FakeConnection()
        val client = createClient(fake)

        // Ignored before activation
        client.openDoor(hold = false)
        client.closeDoor()
        assertTrue(fake.published.isEmpty())

        client.activate()
        client.openDoor(hold = false)
        client.openDoor(hold = true)
        client.closeDoor()

        assertEquals(
            listOf(
                "sesami/$deviceId/request/state" to "2",
                "sesami/$deviceId/request/state" to "3",
                "sesami/$deviceId/request/state" to "1"
            ),
            fake.published
        )
    }

    @Test
    fun deactivateClosesConnectionAndResetsAllState() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.setError("transient")
        fake.emit("sesami/$deviceId/version", "3.0.1")
        fake.emit("sesami/$deviceId/state", "0")

        client.deactivate()

        assertEquals(1, fake.closedCount)
        assertEquals(0, fake.observerCount())
        assertEquals(0, fake.connected.observerCount())
        assertEquals(0, fake.error.observerCount())
        assertFalse(client.activated.value)
        assertFalse(client.connected.value)
        assertEquals("", client.connectionError.value)
        assertEquals("0.0.0", client.version.value)
        assertEquals(DoorState.Unknown, client.doorState.value)
        assertEquals(DoorMode.Unknown, client.doorMode.value)
        assertEquals(DoorAction.None, client.doorAction.value)
        assertEquals(DoorSensorState.Unknown, client.doorSensor.value)
        assertEquals(LockState.Undefined, client.lockState.value)

        // Late callbacks from closed connection must not mutate client state
        fake.setConnected(true)
        fake.setError("late error")
        fake.emit("sesami/$deviceId/version", "9.9.9")
        assertFalse(client.connected.value)
        assertEquals("", client.connectionError.value)
        assertEquals("0.0.0", client.version.value)
    }

    @Test
    fun configureSelectsConnectionTypeFromPreferences() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context)
        val client = createClient(FakeConnection())

        prefs.save(R.string.preferences_key_simulation_mode, false)
        prefs.save(R.string.preferences_key_prefer_bluetooth, false)
        client.configure(prefs)
        assertEquals(ConnectionType.MQTT, client.connectionType.value)

        prefs.save(R.string.preferences_key_prefer_bluetooth, true)
        client.configure(prefs)
        assertEquals(ConnectionType.Bluetooth, client.connectionType.value)

        prefs.save(R.string.preferences_key_simulation_mode, true)
        client.configure(prefs)
        assertEquals(ConnectionType.Simulated, client.connectionType.value)
    }

    @Test
    fun activateSubscribesBeforeStartingConnection() {
        val fake = FakeConnection()
        fake.onStart = {
            fake.setConnected(true)
            fake.emit("sesami/$deviceId/version", "3.1.0")
            fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
        }
        val client = createClient(fake)

        client.activate()

        assertEquals(1, fake.startedCount)
        assertTrue(client.activated.value)
        assertTrue(client.connected.value)
        assertEquals("3.1.0", client.version.value)
        assertEquals(DoorState.Closed, client.doorState.value)
        assertEquals(DoorAction.Open, client.doorAction.value)
    }

    @Test
    fun activateRemainsInactiveWhenConnectionCreationFailsAndAllowsRetry() {
        val context = RuntimeEnvironment.getApplication()
        val fake = FakeConnection()
        var attempts = 0
        val client = NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() },
            connectionFactory = {
                attempts += 1
                if (attempts == 1) null else fake
            }
        )

        client.activate()
        assertFalse(client.activated.value)
        assertEquals(0, fake.startedCount)

        client.activate()
        assertTrue(client.activated.value)
        assertEquals(1, fake.startedCount)
    }

    @Test
    fun activateWithBluetoothFailurePreservesErrorAndRemainsInactive() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context).apply {
            save(R.string.preferences_key_nuki_device_id, deviceId)
            save(R.string.preferences_key_bluetooth_address, "AA:BB:CC:DD:EE:FF")
            save(R.string.preferences_key_simulation_mode, false)
            save(R.string.preferences_key_prefer_bluetooth, true)
        }
        val client = NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() }
        )
        client.configure(prefs)

        client.activate()

        assertFalse(client.activated.value)
        assertFalse(client.connected.value)
        assertTrue(client.connectionError.value.isNotBlank())
    }

    @Test
    fun midSessionDisconnectResetsTelemetryStateAndPreservesError() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()

        fake.setConnected(true)
        fake.emit("sesami/$deviceId/version", "3.1.0")
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
        fake.emit("sesami/$deviceId/mode", DoorMode.OpenClose.value.toString())
        fake.emit("nuki/$deviceId/state", LockState.Locked.value.toString())
        fake.emit("nuki/$deviceId/doorsensorState", DoorSensorState.DoorClosed.value.toString())

        assertEquals(DoorAction.Open, client.doorAction.value)

        fake.setConnected(false)
        fake.setError("connection lost")

        assertFalse(client.connected.value)
        assertEquals("connection lost", client.connectionError.value)
        assertEquals(DoorState.Unknown, client.doorState.value)
        assertEquals(DoorMode.Unknown, client.doorMode.value)
        assertEquals(DoorAction.None, client.doorAction.value)
        assertEquals(DoorSensorState.Unknown, client.doorSensor.value)
        assertEquals(LockState.Undefined, client.lockState.value)
        assertEquals("0.0.0", client.version.value)
    }

    @Test
    fun logicalViewDisablesControlsAfterMidSessionDisconnect() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = UserPreferences()
                )
            }
        }

        composeRule.onNodeWithText("open").assertIsEnabled()
        composeRule.onNode(isToggleable()).assertIsEnabled()

        fake.setConnected(false)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("---").assertIsNotEnabled()
        composeRule.onNode(isToggleable()).assertIsNotEnabled()
    }

    @Test
    fun logicalViewDefaultsHoldSwitchToFalseOnFreshInstall() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = UserPreferences()
                )
            }
        }

        composeRule.onNode(isToggleable()).assertIsOff()
        composeRule.onNodeWithText("open").performClick()
        assertEquals(listOf("sesami/$deviceId/request/state" to "2"), fake.published)

        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNode(isToggleable()).assertIsOn()
        composeRule.onNodeWithText("open").performClick()
        assertEquals(
            listOf(
                "sesami/$deviceId/request/state" to "2",
                "sesami/$deviceId/request/state" to "3"
            ),
            fake.published
        )
    }

    @Test
    fun tracksControllerOnlineLockLinkBatteryAndRelaysAndDisablesWhenControllerOffline() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())
        fake.emit("sesami/$deviceId/online", "1")
        fake.emit("sesami/$deviceId/relay/openclose", "1")
        fake.emit("sesami/$deviceId/relay/openhold", "0")
        fake.emit("sesami/$deviceId/relay/opendoor", "0")
        fake.emit("nuki/$deviceId/connected", "true")
        fake.emit("nuki/$deviceId/batteryChargeState", "85")
        fake.emit("nuki/$deviceId/batteryCritical", "false")
        fake.emit("nuki/$deviceId/batteryCharging", "true")

        assertEquals(true, client.controllerOnline.value)
        assertEquals(true, client.lockConnected.value)
        assertEquals(85, client.batteryCharge.value)
        assertFalse(client.batteryCritical.value)
        assertTrue(client.batteryCharging.value)
        assertTrue(client.relayOpenClose.value)
        assertFalse(client.relayOpenHold.value)
        assertFalse(client.relayOpenDoor.value)

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = UserPreferences()
                )
            }
        }

        composeRule.onNodeWithText("open").assertIsEnabled()
        composeRule.onNodeWithText("85% (charging)").performScrollTo().assertIsDisplayed()

        // Controller goes offline via LWT -> button & hold switch disable and banner shows
        fake.emit("sesami/$deviceId/online", "0")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Controller offline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("open").assertIsNotEnabled()
        composeRule.onNode(isToggleable()).assertIsNotEnabled()

        // Broker disconnect resets all telemetry cleanly
        fake.setConnected(false)
        assertNull(client.controllerOnline.value)
        assertNull(client.lockConnected.value)
        assertNull(client.batteryCharge.value)
        assertFalse(client.relayOpenClose.value)
    }

    @Test
    fun detailedStatusViewDisplaysRelaysBatteryAndOnlineRows() {
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.emit("sesami/$deviceId/online", "1")
        fake.emit("sesami/$deviceId/relay/openclose", "1")
        fake.emit("nuki/$deviceId/connected", "true")
        fake.emit("nuki/$deviceId/batteryChargeState", "18")
        fake.emit("nuki/$deviceId/batteryCritical", "true")

        composeRule.setContent {
            NukiSesamiAppTheme {
                DetailedStatusView(sesami = client, modifier = Modifier)
            }
        }

        composeRule.onNodeWithText("openclose").assertIsDisplayed()
        composeRule.onNodeWithText("openhold").assertIsDisplayed()
        composeRule.onNodeWithText("opendoor").assertIsDisplayed()
        composeRule.onNodeWithText("18% (low)").performScrollTo().assertIsDisplayed()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun autoTransportPrefersMqttOnLanAndFallsBackToBluetoothOnTimeout() = runTest {
        val app = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(app).apply {
            TransportMode.save(this, TransportMode.Auto)
        }
        val createdTypes = mutableListOf<ConnectionType>()
        val mqttFake = FakeConnection()
        val btFake = FakeConnection().apply { onStart = { setConnected(true) } }

        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = this,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() },
            connectionFactory = { type ->
                createdTypes.add(type)
                if (type == ConnectionType.MQTT) mqttFake else btFake
            },
            isOnLanNetwork = { true },
            autoFallbackTimeoutMs = 1_000L
        )

        client.configure(prefs)
        client.activate()
        runCurrent()

        assertEquals(listOf(ConnectionType.MQTT), createdTypes)
        assertEquals(ConnectionType.MQTT, client.connectionType.value)

        // MQTT stays disconnected past timeout -> automatically falls back to Bluetooth
        advanceTimeBy(1_100L)
        runCurrent()

        assertEquals(listOf(ConnectionType.MQTT, ConnectionType.Bluetooth), createdTypes)
        assertEquals(ConnectionType.Bluetooth, client.connectionType.value)
        assertTrue(client.connected.value)
        assertEquals(1, mqttFake.closedCount)

        client.deactivate()
    }

    @Test
    fun autoTransportUsesBluetoothImmediatelyWhenOffLan() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(app).apply {
            TransportMode.save(this, TransportMode.Auto)
        }
        val createdTypes = mutableListOf<ConnectionType>()

        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = deviceId,
            uiDispatcher = { it() },
            connectionFactory = { type ->
                createdTypes.add(type)
                FakeConnection().apply { onStart = { setConnected(true) } }
            },
            isOnLanNetwork = { false }
        )

        client.configure(prefs)
        client.activate()

        assertEquals(listOf(ConnectionType.Bluetooth), createdTypes)
        assertEquals(ConnectionType.Bluetooth, client.connectionType.value)
        client.deactivate()
    }

    @Test
    fun biometricConfirmationGatesOpenDoorActionWhenEnabled() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_switch_openhold, false)
            save(R.string.preferences_key_require_biometric, true)
        }
        val fake = FakeConnection()
        val client = createClient(fake)
        client.activate()
        fake.setConnected(true)
        fake.emit("sesami/$deviceId/state", DoorState.Closed.value.toString())

        var shouldAuthenticate = false
        val feedbackMessages = mutableListOf<String>()

        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = prefs,
                    onFeedback = { feedbackMessages.add(it) },
                    authenticate = { onSuccess, onError ->
                        if (shouldAuthenticate) {
                            onSuccess()
                        } else {
                            onError("Auth rejected")
                        }
                    }
                )
            }
        }

        // Rejected auth blocks openDoor and surfaces error feedback
        composeRule.onNodeWithText("open").performClick()
        assertTrue(fake.published.isEmpty())
        assertEquals(listOf("Auth rejected"), feedbackMessages)

        // Approved auth executes openDoor
        shouldAuthenticate = true
        composeRule.onNodeWithText("open").performClick()
        assertEquals(listOf("sesami/$deviceId/request/state" to "2"), fake.published)
    }
}
