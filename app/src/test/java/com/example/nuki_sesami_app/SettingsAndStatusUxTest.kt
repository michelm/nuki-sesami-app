package com.example.nuki_sesami_app

import android.Manifest
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.ConnectionType
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.ui.misc.requiredAppPermissions
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.DetailedStatusView
import com.example.nuki_sesami_app.ui.views.MainScreen
import com.example.nuki_sesami_app.ui.views.SettingsView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsAndStatusUxTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun togglingHoldDoesNotTriggerSpuriousReconnectAfterVisitingSettings() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }

        var connectionCreations = 0
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = {
                connectionCreations += 1
                FakeConnection().apply {
                    onStart = {
                        setConnected(true)
                        emit("sesami/3807B7EC/state", DoorState.Closed.value.toString())
                    }
                }
            }
        )
        client.configure(prefs)

        composeRule.setContent {
            NukiSesamiAppTheme {
                MainScreen(preferences = prefs, sesami = client, modifier = Modifier)
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, connectionCreations)

        // Toggle Hold on LogicalView, visit Settings without changing settings, then return Home
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        assertEquals(1, connectionCreations)

        // Now modify an actual setting in Settings and return Home -> should reconnect
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("MQTT Hostname").performTextReplacement("10.0.0.5")
        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        assertEquals(2, connectionCreations)
    }

    @Test
    fun settingsViewAndDetailedStatusViewProvideScrollableContainers() {
        val app = RuntimeEnvironment.getApplication()
        val fake = FakeConnection()
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = { fake }
        )
        client.activate()
        fake.setError("Long error line 1\nLong error line 2\nLong error line 3")

        composeRule.setContent {
            NukiSesamiAppTheme {
                DetailedStatusView(sesami = client, modifier = Modifier)
            }
        }
        composeRule.onNode(hasScrollAction()).assertExists()
    }

    @Test
    fun settingsViewValidatesHostnameAndOpensBluetoothDialogRepeatedly() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = { FakeConnection() }
        )

        composeRule.setContent {
            NukiSesamiAppTheme {
                SettingsView(sesami = client, modifier = Modifier, preferences = prefs)
            }
        }

        composeRule.onNode(hasScrollAction()).assertExists()

        // Invalid hostname must not overwrite saved preference
        composeRule.onNodeWithText("MQTT Hostname").performTextReplacement("invalid host")
        assertEquals(
            "192.168.1.50",
            prefs.load(R.string.preferences_key_mqtt_hostname, "")
        )

        // Valid hostname persists trimmed value
        composeRule.onNodeWithText("MQTT Hostname").performTextReplacement("broker.local")
        assertEquals(
            "broker.local",
            prefs.load(R.string.preferences_key_mqtt_hostname, "")
        )

        // Toggle MQTT TLS switch on/off: switches default port 1883 <-> 8883 without overriding custom ports
        composeRule.onNodeWithText("Use TLS (ssl://)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Use TLS (ssl://)").performScrollTo().performClick()
        assertTrue(prefs.load(R.string.preferences_key_mqtt_use_tls, false))
        assertEquals(8883, prefs.load(R.string.preferences_key_mqtt_port, 1883))

        composeRule.onNodeWithContentDescription("Use TLS (ssl://)").performScrollTo().performClick()
        assertFalse(prefs.load(R.string.preferences_key_mqtt_use_tls, true))
        assertEquals(1883, prefs.load(R.string.preferences_key_mqtt_port, 8883))

        // Custom port must be preserved when enabling TLS
        composeRule.onNodeWithText("MQTT Port").performScrollTo().performTextReplacement("11883")
        composeRule.onNodeWithContentDescription("Use TLS (ssl://)").performScrollTo().performClick()
        assertTrue(prefs.load(R.string.preferences_key_mqtt_use_tls, false))
        assertEquals(11883, prefs.load(R.string.preferences_key_mqtt_port, 1883))

        // Toggle optional biometric confirmation switch
        composeRule.onNodeWithContentDescription("Require authentication").performScrollTo().performClick()
        assertTrue(prefs.load(R.string.preferences_key_require_biometric, false))

        // Switch to Auto mode -> both MQTT and Bluetooth sections are shown
        composeRule.onNodeWithText("Auto").performScrollTo().performClick()
        composeRule.onNodeWithText("MQTT Hostname").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bluetooth Device").performScrollTo().assertIsDisplayed()

        // Switch to Bluetooth mode via segmented button and tap Bluetooth Device field twice
        composeRule.onNodeWithText("Bluetooth").performScrollTo().performClick()
        composeRule.onNodeWithText("Bluetooth Device").performScrollTo().performClick()
        composeRule.onNodeWithText("Select Device").assertIsDisplayed()
        composeRule.onNodeWithText("cancel").performClick()

        composeRule.onNodeWithText("Bluetooth Device").performScrollTo().performClick()
        composeRule.onNodeWithText("Select Device").assertIsDisplayed()
        composeRule.onNodeWithText("cancel").performClick()
    }

    @Test
    fun backButtonReturnsToHomeAndAppliesSettingsChanges() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }

        var connectionCreations = 0
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = {
                connectionCreations += 1
                FakeConnection().apply {
                    onStart = { setConnected(true) }
                }
            }
        )
        client.configure(prefs)

        var fallbackBackCount = 0
        val backDispatcher = OnBackPressedDispatcher { fallbackBackCount += 1 }
        val owner = object : OnBackPressedDispatcherOwner, LifecycleOwner {
            private val registry = LifecycleRegistry(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle = registry
            override val onBackPressedDispatcher: OnBackPressedDispatcher = backDispatcher
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner) {
                NukiSesamiAppTheme {
                    MainScreen(preferences = prefs, sesami = client, modifier = Modifier)
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, connectionCreations)

        // Back from Status returns to Home without invoking fallback exit
        composeRule.onNodeWithContentDescription("Status").performClick()
        composeRule.onNodeWithText("DOOR & LOCK").assertIsDisplayed()
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hold door open").assertIsDisplayed()
        assertEquals(0, fallbackBackCount)

        // Back from Settings after changing host returns to Home and triggers reconnect
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("MQTT Hostname").performTextReplacement("10.0.0.9")
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hold door open").assertIsDisplayed()
        assertEquals(2, connectionCreations)
        assertEquals(0, fallbackBackCount)

        // Back while already on Home delegates to system fallback
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, fallbackBackCount)
    }

    @Test
    fun refreshWhileOnSettingsAppliesPendingSettingsChanges() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }

        val createdTypes = mutableListOf<ConnectionType>()
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = { type ->
                createdTypes.add(type)
                FakeConnection().apply {
                    onStart = { setConnected(false) }
                }
            }
        )
        client.configure(prefs)

        composeRule.setContent {
            NukiSesamiAppTheme {
                MainScreen(preferences = prefs, sesami = client, modifier = Modifier)
            }
        }

        composeRule.waitForIdle()
        assertEquals(listOf(ConnectionType.MQTT), createdTypes)

        // Switch connection type to Bluetooth on Settings and press Refresh without leaving Settings
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Bluetooth").performClick()
        composeRule.onNodeWithContentDescription("Refresh").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(ConnectionType.MQTT, ConnectionType.Bluetooth), createdTypes)

        // Leaving Settings afterward must not trigger a redundant reconnect
        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        assertEquals(2, createdTypes.size)
    }

    @Test
    fun mainScreenPreservesViewDialogAndPendingSettingsAcrossStateRestoration() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }

        var connectionCreations = 0
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = {
                connectionCreations += 1
                FakeConnection().apply {
                    onStart = { setConnected(true) }
                }
            }
        )
        client.configure(prefs)

        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            NukiSesamiAppTheme {
                MainScreen(preferences = prefs, sesami = client, modifier = Modifier)
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, connectionCreations)

        // Navigate to Status, open About dialog, and simulate rotation / state restoration
        composeRule.onNodeWithContentDescription("Status").performClick()
        composeRule.onNodeWithContentDescription("About").performClick()
        composeRule.onNodeWithText("Close").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Close").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("DOOR & LOCK").assertIsDisplayed()

        // Navigate to Settings, edit hostname, simulate restoration, then leave Settings -> reconnects
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("MQTT Hostname").performTextReplacement("10.0.0.77")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MQTT Hostname").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        assertEquals(2, connectionCreations)
    }

    @Test
    fun homeDisconnectBannerNavigatesToStatusAndRetriesConnection() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())
        val prefs = UserPreferences(app).apply {
            save(R.string.preferences_key_prefer_bluetooth, false)
            save(R.string.preferences_key_mqtt_hostname, "192.168.1.50")
        }

        var connectionCreations = 0
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = {
                connectionCreations += 1
                FakeConnection().apply {
                    onStart = {
                        setConnected(false)
                        setError("Broker unreachable")
                    }
                }
            }
        )
        client.configure(prefs)

        composeRule.setContent {
            NukiSesamiAppTheme {
                MainScreen(preferences = prefs, sesami = client, modifier = Modifier)
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, connectionCreations)
        composeRule.onNodeWithText("Connection lost").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        composeRule.waitForIdle()
        assertEquals(2, connectionCreations)

        // Tapping disconnect banner navigates directly to Status error card
        composeRule.onNodeWithText("Connection lost").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DOOR & LOCK").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").performScrollTo().assertIsDisplayed()
    }
}
