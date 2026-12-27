package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.connections.MqttClient
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.state.DoorState
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * End-to-end live MQTTv5 integration test against the containerized
 * Mosquitto + mock-GPIO nuki-sesami + Nuki lock simulator stack.
 *
 * Opt-in via `NUKI_INTEGRATION_MQTT=1` (invoked by `just test-integration`).
 */
class MqttLiveIntegrationTest {
    @Test
    fun connectsAndControlsDoorOverLiveMqttBroker() {
        assumeTrue(
            "Skipping live MQTT integration test (set NUKI_INTEGRATION_MQTT=1 to enable)",
            System.getenv("NUKI_INTEGRATION_MQTT") == "1"
        )

        val host = System.getenv("NUKI_MQTT_HOST") ?: "127.0.0.1"
        val port = (System.getenv("NUKI_MQTT_PORT") ?: "11883").toInt()
        val user = System.getenv("NUKI_MQTT_USER") ?: "android"
        val pass = System.getenv("NUKI_MQTT_PASSWORD") ?: "android-test-pass"
        val devId = System.getenv("NUKI_DEVICE_ID") ?: "3807B7EC"

        val connectedLatch = CountDownLatch(1)
        val versionLatch = CountDownLatch(1)
        val openHoldLatch = CountDownLatch(1)
        val openHoldModeLatch = CountDownLatch(1)
        val closedAgainLatch = CountDownLatch(1)
        val latestVersion = AtomicReference("")
        val latestMode = AtomicReference(DoorMode.Unknown)

        val client = MqttClient(host, port, user, pass, devId)
        try {
            client.connected.subscribe { isConnected ->
                if (isConnected) connectedLatch.countDown()
            }

            client.subscribe { topic, message ->
                when (topic) {
                    "sesami/$devId/version" -> {
                        if (message.isNotBlank()) {
                            latestVersion.set(message)
                            versionLatch.countDown()
                        }
                    }
                    "sesami/$devId/mode" -> {
                        val mode = DoorMode.from(message)
                        latestMode.set(mode)
                        if (mode == DoorMode.OpenHold) {
                            openHoldModeLatch.countDown()
                        }
                    }
                    "sesami/$devId/state" -> {
                        when (DoorState.from(message)) {
                            DoorState.OpenHold -> openHoldLatch.countDown()
                            DoorState.Closed -> {
                                if (openHoldLatch.count == 0L) {
                                    closedAgainLatch.countDown()
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }

            assertTrue("Timed out connecting Paho MQTTv5 client", connectedLatch.await(10, TimeUnit.SECONDS))
            assertTrue("Timed out receiving retained sesami version", versionLatch.await(10, TimeUnit.SECONDS))
            assertTrue("Expected non-empty version", latestVersion.get().isNotBlank())

            client.publish("sesami/$devId/request/state", DoorRequestState.OpenHold.value.toString())
            assertTrue("Timed out waiting for DoorState.OpenHold", openHoldLatch.await(15, TimeUnit.SECONDS))
            assertTrue("Timed out waiting for DoorMode.OpenHold", openHoldModeLatch.await(15, TimeUnit.SECONDS))
            assertEquals(DoorMode.OpenHold, latestMode.get())

            client.publish("sesami/$devId/request/state", DoorRequestState.Close.value.toString())
            assertTrue("Timed out waiting for DoorState.Closed", closedAgainLatch.await(15, TimeUnit.SECONDS))
        } finally {
            client.close()
        }
    }
}
