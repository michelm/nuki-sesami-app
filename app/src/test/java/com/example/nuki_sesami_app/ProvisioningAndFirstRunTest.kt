package com.example.nuki_sesami_app

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_DEVICE
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_DEVICE_ID
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.base.isAppConfigured
import com.example.nuki_sesami_app.base.parseProvisioningInput
import com.example.nuki_sesami_app.connections.TransportMode
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.LogicalView
import com.example.nuki_sesami_app.ui.views.SettingsView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProvisioningAndFirstRunTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun defaultConstantsContainNoPersonalValues() {
        assertEquals("", NUKI_SESAMI_DEFAULT_DEVICE_ID)
        assertEquals("", NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME)
        assertEquals("", NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS)
        assertEquals("", NUKI_SESAMI_DEFAULT_BLUETOOTH_DEVICE)
    }

    @Test
    fun parsesDeepLinkAndJsonProvisioningPayloadsAndValidatesFields() {
        val uri = "nuki-sesami://configure?device=AABB1122&transport=auto&host=door.local" +
            "&port=8883&user=android&tls=1&bt_addr=aa%3Abb%3Acc%3Add%3Aee%3Aff&bt_name=pi-door&bt_ch=7"
        val fromUri = parseProvisioningInput(uri)
        assertNotNull(fromUri)
        assertEquals("AABB1122", fromUri!!.deviceId)
        assertEquals(TransportMode.Auto, fromUri.transportMode)
        assertEquals("door.local", fromUri.mqttHost)
        assertEquals(8883, fromUri.mqttPort)
        assertEquals("android", fromUri.mqttUsername)
        assertEquals(true, fromUri.mqttUseTls)
        assertEquals("AA:BB:CC:DD:EE:FF", fromUri.bluetoothAddress)
        assertEquals("pi-door", fromUri.bluetoothName)
        assertEquals(7, fromUri.bluetoothChannel)

        val json = """
            {
              "version": 1,
              "device": "11223344",
              "transport": "mqtt",
              "mqtt": {"host": "192.168.1.10", "port": 1883, "username": "phone", "tls": false},
              "bluetooth": {"address": "11:22:33:44:55:66", "name": "entry-pi", "channel": 5}
            }
        """.trimIndent()
        val fromJson = parseProvisioningInput(json)
        assertNotNull(fromJson)
        assertEquals("11223344", fromJson!!.deviceId)
        assertEquals(TransportMode.Mqtt, fromJson.transportMode)
        assertEquals("192.168.1.10", fromJson.mqttHost)
        assertEquals(1883, fromJson.mqttPort)
        assertEquals("phone", fromJson.mqttUsername)
        assertEquals(false, fromJson.mqttUseTls)
        assertEquals("11:22:33:44:55:66", fromJson.bluetoothAddress)
        assertEquals("entry-pi", fromJson.bluetoothName)
        assertEquals(5, fromJson.bluetoothChannel)

        assertNull(parseProvisioningInput(""))
        assertNull(parseProvisioningInput("https://example.com/configure?device=AABB1122"))
        assertNull(parseProvisioningInput("{not json}"))
        assertNull(parseProvisioningInput("nuki-sesami://configure?device=INVALID!"))
    }

    @Test
    fun freshInstallIsUnconfiguredAndShowsSetupRequiredCardOnHome() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(app)
        assertFalse(isAppConfigured(prefs))

        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            uiDispatcher = { it() }
        )
        client.configure(prefs)
        client.activate()
        assertFalse(client.configured.value)
        assertFalse(client.activated.value)

        var openedSettings = false
        composeRule.setContent {
            NukiSesamiAppTheme {
                LogicalView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = prefs,
                    onOpenSettings = { openedSettings = true }
                )
            }
        }

        composeRule.onNodeWithText("Setup required").assertIsDisplayed()
        composeRule.onNodeWithText("Open Settings").performClick()
        assertTrue(openedSettings)
    }

    @Test
    fun settingsViewScanQrAndPasteConfigImportPreferencesAndRefreshUi() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(app)
        val client = NukiSesamiClient(
            context = app,
            bluetoothAdapter = null,
            coroutineScope = null,
            uiDispatcher = { it() },
            connectionFactory = { FakeConnection() }
        )
        val feedback = mutableListOf<String>()
        val scannedUri = "nuki-sesami://configure?device=CAFEBABE&host=mqtt.home&port=8883&tls=1&transport=mqtt"

        composeRule.setContent {
            NukiSesamiAppTheme {
                SettingsView(
                    sesami = client,
                    modifier = Modifier,
                    preferences = prefs,
                    onFeedback = { feedback.add(it) },
                    onLaunchQrScanner = { onScanned, _ -> onScanned(scannedUri) }
                )
            }
        }

        composeRule.onNodeWithText("Scan QR").performClick()
        composeRule.waitForIdle()
        assertEquals("CAFEBABE", prefs.load(R.string.preferences_key_nuki_device_id, ""))
        assertEquals("mqtt.home", prefs.load(R.string.preferences_key_mqtt_hostname, ""))
        assertEquals(8883, prefs.load(R.string.preferences_key_mqtt_port, 0))
        assertTrue(prefs.load(R.string.preferences_key_mqtt_use_tls, false))
        assertTrue(isAppConfigured(prefs))
        composeRule.onNodeWithText("CAFEBABE").performScrollTo().assertIsDisplayed()
        assertTrue(feedback.last().contains("imported", ignoreCase = true))

        // Paste config JSON overrides values cleanly
        composeRule.onNodeWithText("Paste config").performScrollTo().performClick()
        composeRule.onNodeWithText("Import configuration").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Paste nuki-sesami://configure link or JSON from nuki-sesami-admin export-config"
        ).performTextInput("""{"device":"1234ABCD","mqtt":{"host":"10.0.0.2","port":1883,"tls":false}}""")
        composeRule.onNodeWithText("Import").performClick()
        composeRule.waitForIdle()

        assertEquals("1234ABCD", prefs.load(R.string.preferences_key_nuki_device_id, ""))
        assertEquals("10.0.0.2", prefs.load(R.string.preferences_key_mqtt_hostname, ""))
        assertFalse(prefs.load(R.string.preferences_key_mqtt_use_tls, true))
    }

    @Test
    fun deepLinkIntentConfiguresAppAndOpensSettings() {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("nuki-sesami://configure?device=DEADBEEF&host=192.168.1.99&port=1883&transport=mqtt")
        )
        val controller = Robolectric.buildActivity(MainActivityLifecycleTest.TestMainActivity::class.java, intent)
            .setup()
        ShadowLooper.idleMainLooper()

        val prefs = UserPreferences(controller.get())
        assertEquals("DEADBEEF", prefs.load(R.string.preferences_key_nuki_device_id, ""))
        assertEquals("192.168.1.99", prefs.load(R.string.preferences_key_mqtt_hostname, ""))
        assertTrue(controller.get().sesami.configured.value)

        controller.pause().stop().destroy()
        ShadowLooper.idleMainLooper()
    }
}
