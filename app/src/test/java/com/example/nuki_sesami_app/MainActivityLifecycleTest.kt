package com.example.nuki_sesami_app

import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.lifecycleScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLifecycleTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()
    internal class TestMainActivity : MainActivity() {
        val fakeConnection = FakeConnection()
        var clientCreateCount = 0

        override fun createSesamiClient(bluetoothManager: BluetoothManager?): NukiSesamiClient {
            clientCreateCount += 1
            return NukiSesamiClient(
                context = this,
                bluetoothAdapter = bluetoothManager?.adapter,
                coroutineScope = lifecycleScope,
                uiDispatcher = { it() },
                connectionFactory = { fakeConnection }
            )
        }
    }

    internal class NullBluetoothMainActivity : MainActivity() {
        val fakeConnection = FakeConnection()

        override fun getSystemService(name: String): Any? {
            if (name == Context.BLUETOOTH_SERVICE) {
                return null
            }
            return super.getSystemService(name)
        }

        override fun createSesamiClient(bluetoothManager: BluetoothManager?): NukiSesamiClient {
            return NukiSesamiClient(
                context = this,
                bluetoothAdapter = bluetoothManager?.adapter,
                coroutineScope = lifecycleScope,
                uiDispatcher = { it() },
                connectionFactory = { fakeConnection }
            )
        }
    }

    @Test
    fun onCreateInitializesClientOnceAndOnDestroyDeactivatesConnection() {
        val controller = Robolectric.buildActivity(TestMainActivity::class.java).setup()
        val activity = controller.get()
        val initialClient = activity.sesami

        assertEquals(1, activity.clientCreateCount)
        initialClient.activate()
        assertTrue(initialClient.activated.value)
        assertSame(initialClient, activity.sesami)

        controller.pause().stop().destroy()
        ShadowLooper.idleMainLooper()

        assertFalse(initialClient.activated.value)
        assertEquals(1, activity.fakeConnection.closedCount)
        assertEquals(0, activity.fakeConnection.observerCount())
    }

    @Test
    fun onCreateHandlesNullBluetoothServiceSafely() {
        val controller = Robolectric.buildActivity(NullBluetoothMainActivity::class.java).setup()
        val activity = controller.get()

        assertNull(activity.sesami.bluetoothAdapter)
        activity.sesami.activate()
        assertTrue(activity.sesami.activated.value)

        controller.pause().stop().destroy()
        ShadowLooper.idleMainLooper()

        assertFalse(activity.sesami.activated.value)
        assertEquals(1, activity.fakeConnection.closedCount)
    }
}
