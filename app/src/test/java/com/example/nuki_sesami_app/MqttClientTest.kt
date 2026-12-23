package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.connections.MqttClient
import java.net.ServerSocket
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
            mqttHostname = "",
            mqttPort = 1883,
            uiDispatcher = { it() }
        )

        sesami.activate()

        assertFalse(sesami.connected.value)
        assertTrue(sesami.connectionError.value.isNotBlank())

        sesami.openDoor(hold = false)
        sesami.deactivate()
    }
}
