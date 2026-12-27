package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.tile.OpenDoorTileService
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenDoorTileServiceTest {
    internal class TestTileService : OpenDoorTileService() {
        val fakeConnection = FakeConnection().apply {
            onStart = { setConnected(true) }
        }
        lateinit var lastClient: NukiSesamiClient

        override fun createClient(scope: CoroutineScope): NukiSesamiClient {
            return NukiSesamiClient(
                context = applicationContext,
                bluetoothAdapter = null,
                coroutineScope = scope,
                nukiDeviceID = "3807B7EC",
                uiDispatcher = { it() },
                connectionFactory = { fakeConnection }
            ).also { lastClient = it }
        }

        override fun loadPreferences(): UserPreferences {
            return UserPreferences(applicationContext).apply {
                save(R.string.preferences_key_nuki_device_id, "3807B7EC")
            }
        }
    }

    @Test
    fun triggerOpenDoorConnectsPublishesOpenAndDeactivates() {
        val controller = Robolectric.buildService(TestTileService::class.java).create()
        val service = controller.get()

        service.triggerOpenDoor(
            connectTimeoutMs = 1_000L,
            flushDelayMs = 0L,
            feedbackDelayMs = 0L
        )
        ShadowLooper.idleMainLooper()

        assertEquals(
            listOf("sesami/3807B7EC/request/state" to DoorRequestState.Open.value.toString()),
            service.fakeConnection.published
        )
        assertFalse(service.lastClient.activated.value)
        assertEquals(1, service.fakeConnection.closedCount)

        service.cancelActiveWork()
    }
}
