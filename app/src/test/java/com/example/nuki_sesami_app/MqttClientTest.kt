package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.connections.MqttClient
import java.net.ServerSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MqttClientTest {
    @Test
    fun blankHostnameSetsErrorAndHandlesPublishAndCloseSafely() {
        val client = MqttClient(
            hostname = "   ",
            port = 1883,
            username = "android",
            passwd = "",
            nukiDeviceID = "3807B7EC"
        )

        assertFalse(client.connected.value)
        assertTrue(client.error.value.isNotBlank())

        client.publish("sesami/3807B7EC/request/state", "2")
        client.close()
        client.close()
        assertFalse(client.connected.value)
    }

    @Test
    fun malformedHostnameSetsErrorWithoutThrowing() {
        val client = MqttClient(
            hostname = "invalid host name",
            port = 1883,
            username = "android",
            passwd = "",
            nukiDeviceID = "3807B7EC"
        )

        assertFalse(client.connected.value)
        assertTrue(client.error.value.isNotBlank())
        client.close()
    }

    @Test
    fun invalidPortSetsErrorWithoutThrowing() {
        val zeroPort = MqttClient("127.0.0.1", 0, "android", "", "3807B7EC")
        assertFalse(zeroPort.connected.value)
        assertTrue(zeroPort.error.value.isNotBlank())
        zeroPort.close()

        val highPort = MqttClient("127.0.0.1", 70000, "android", "", "3807B7EC")
        assertFalse(highPort.connected.value)
        assertTrue(highPort.error.value.isNotBlank())
        highPort.close()
    }

    @Test
    fun publishAndCloseWhileConnectingOrDisconnectedDoNotThrow() {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val client = MqttClient(
            hostname = "127.0.0.1",
            port = unusedPort,
            username = "android",
            passwd = "",
            nukiDeviceID = "3807B7EC"
        )

        client.publish("sesami/3807B7EC/request/state", "2")
        client.close()
        client.close()
        assertFalse(client.connected.value)
    }

    @Test
    fun nukiSesamiClientSurfacesSynchronousMqttInitError() {
        val context = RuntimeEnvironment.getApplication()
        val sesami = NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            mqttHostname = "127.0.0.1",
            mqttPort = 0,
            uiDispatcher = { it() }
        )

        sesami.activate()

        assertFalse(sesami.connected.value)
        assertTrue(sesami.connectionError.value.isNotBlank())

        sesami.openDoor(hold = false)
        sesami.deactivate()
    }

    @Test
    fun connectionOptionsEnableAutomaticReconnectAndExpectedTopics() {
        val client = MqttClient(
            hostname = "127.0.0.1",
            port = 1883,
            username = "android",
            passwd = "secret",
            nukiDeviceID = "3807B7EC",
            autoStart = false
        )

        val options = client.buildConnectionOptions()
        assertTrue(options.isAutomaticReconnect)
        assertEquals(60, options.keepAliveInterval)
        assertEquals("android", options.userName)
        assertEquals("secret", options.password.decodeToString())

        assertEquals(
            listOf(
                "nuki/3807B7EC/state",
                "nuki/3807B7EC/doorsensorState",
                "nuki/3807B7EC/connected",
                "nuki/3807B7EC/batteryChargeState",
                "nuki/3807B7EC/batteryCritical",
                "nuki/3807B7EC/batteryCharging",
                "sesami/3807B7EC/online",
                "sesami/3807B7EC/state",
                "sesami/3807B7EC/mode",
                "sesami/3807B7EC/relay/openclose",
                "sesami/3807B7EC/relay/openhold",
                "sesami/3807B7EC/relay/opendoor",
                "sesami/3807B7EC/version"
            ),
            client.subscriptionTopics()
        )
        client.close()
    }

    @Test
    fun deferredAutoStartOnlyStartsWhenStartCalledAndIsIdempotent() {
        val client = MqttClient(
            hostname = "",
            port = 1883,
            username = "android",
            passwd = "",
            nukiDeviceID = "3807B7EC",
            autoStart = false
        )

        assertEquals("", client.error.value)
        client.start()
        assertTrue(client.error.value.isNotBlank())
        client.start()
        client.close()
    }

    @Test
    fun clientIdIsUniquePerInstanceWithExpectedPrefix() {
        val first = MqttClient("127.0.0.1", 1883, "android", "", "3807B7EC", autoStart = false)
        val second = MqttClient("127.0.0.1", 1883, "android", "", "3807B7EC", autoStart = false)

        val pattern = Regex("^nuki-sesami-app-[0-9a-f]{8}$")
        assertTrue("Unexpected clientID format: ${first.clientID}", pattern.matches(first.clientID))
        assertTrue("Unexpected clientID format: ${second.clientID}", pattern.matches(second.clientID))
        assertNotEquals(first.clientID, second.clientID)

        first.close()
        second.close()
    }

    @Test
    fun tlsOptionSelectsSslSchemeAndSocketFactoryWhileDefaultRemainsTcp() {
        val plainClient = MqttClient("127.0.0.1", 1883, "android", "", "3807B7EC", autoStart = false)
        assertEquals("tcp://127.0.0.1:1883", plainClient.buildServerURI())
        assertNull(plainClient.buildConnectionOptions().socketFactory)
        plainClient.close()

        val tlsClient = MqttClient(
            hostname = "broker.example.com",
            port = 8883,
            username = "android",
            passwd = "",
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            useTls = true
        )
        val tlsOptions = tlsClient.buildConnectionOptions()
        assertEquals("ssl://broker.example.com:8883", tlsClient.buildServerURI())
        assertNotNull(tlsOptions.socketFactory)
        assertTrue(tlsOptions.isHttpsHostnameVerificationEnabled)
        tlsClient.close()
    }

    @Test
    fun networkSecurityConfigTrustsSystemAndUserCasWithoutCleartextHttp() {
        val context = RuntimeEnvironment.getApplication()
        val parser = context.resources.getXml(R.xml.network_security_config)
        val certificateSources = mutableSetOf<String>()
        var cleartextPermitted: Boolean? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "base-config" -> {
                        cleartextPermitted = parser.getAttributeBooleanValue(null, "cleartextTrafficPermitted", true)
                    }
                    "certificates" -> {
                        parser.getAttributeValue(null, "src")?.let { certificateSources.add(it) }
                    }
                }
            }
            eventType = parser.next()
        }

        assertEquals(false, cleartextPermitted)
        assertEquals(setOf("system", "user"), certificateSources)
    }
}
