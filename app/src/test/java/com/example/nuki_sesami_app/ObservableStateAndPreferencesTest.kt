package com.example.nuki_sesami_app

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.nuki_sesami_app.base.ObservableState
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.ui.misc.observeAsState
import com.example.nuki_sesami_app.ui.views.isValidMqttHostnameArg
import com.example.nuki_sesami_app.ui.views.isValidNukiDeviceIDArg
import com.example.nuki_sesami_app.ui.views.parseBluetoothChannelArg
import com.example.nuki_sesami_app.ui.views.parseMqttPortArg
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ObservableStateAndPreferencesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun observableStateNotifiesOnlyOnDistinctChanges() {
        val state = ObservableState("initial")
        val seen = mutableListOf<String>()
        state.subscribe { seen.add(it) }

        state.value = "initial"
        state.value = "next"
        state.value = "next"
        state.value = "final"

        assertEquals(listOf("next", "final"), seen)
    }

    @Test
    fun observableStateUnsubscribeStopsNotificationsAndRemovesObserver() {
        val state = ObservableState("initial")
        val seen = mutableListOf<String>()
        val unsubscribe = state.subscribe { seen.add(it) }

        assertEquals(1, state.observerCount())
        state.value = "first"
        unsubscribe()
        assertEquals(0, state.observerCount())
        state.value = "second"

        assertEquals(listOf("first"), seen)
    }

    @Test
    fun observableStateHandlesConcurrentUpdatesAndSubscriptionsSafely() {
        val state = ObservableState(0)
        val pool = Executors.newFixedThreadPool(4)
        val failure = AtomicReference<Throwable?>(null)
        val done = CountDownLatch(4)

        try {
            repeat(2) { worker ->
                pool.submit {
                    try {
                        for (i in 1..200) {
                            state.value = worker * 1000 + i
                        }
                    } catch (t: Throwable) {
                        failure.compareAndSet(null, t)
                    } finally {
                        done.countDown()
                    }
                }
            }
            repeat(2) {
                pool.submit {
                    try {
                        repeat(200) {
                            val dispose = state.subscribe { _ -> }
                            dispose()
                        }
                    } catch (t: Throwable) {
                        failure.compareAndSet(null, t)
                    } finally {
                        done.countDown()
                    }
                }
            }

            assertTrue("Timed out waiting for concurrent workers", done.await(10, TimeUnit.SECONDS))
            assertNull("Unexpected concurrent exception: ${failure.get()}", failure.get())
            assertEquals(0, state.observerCount())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun observeAsStateDoesNotLeakOnRecompositionAndUnsubscribesOnDispose() {
        val observable = ObservableState("initial")
        var recompositionTrigger by mutableIntStateOf(0)
        var show by mutableStateOf(true)

        composeRule.setContent {
            if (show) {
                val observed by observable.observeAsState()
                Text("$observed-$recompositionTrigger")
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, observable.observerCount())
        composeRule.onNodeWithText("initial-0").assertIsDisplayed()

        repeat(5) { step ->
            recompositionTrigger = step + 1
            composeRule.waitForIdle()
            assertEquals(1, observable.observerCount())
        }

        observable.value = "updated"
        composeRule.waitForIdle()
        assertEquals(1, observable.observerCount())
        composeRule.onNodeWithText("updated-5").assertIsDisplayed()

        show = false
        composeRule.waitForIdle()
        assertEquals(0, observable.observerCount())
    }

    @Test
    fun settingsValidatorsAcceptValidAndRejectInvalidInputs() {
        assertTrue(isValidNukiDeviceIDArg("3807B7EC"))
        assertTrue(isValidNukiDeviceIDArg("deadbeef"))
        assertTrue(isValidNukiDeviceIDArg("1A"))
        assertFalse(isValidNukiDeviceIDArg("-1"))
        assertFalse(isValidNukiDeviceIDArg("+1"))
        assertFalse(isValidNukiDeviceIDArg("123456789"))
        assertFalse(isValidNukiDeviceIDArg("3807 B7EC"))
        assertFalse(isValidNukiDeviceIDArg("ZZZZ"))
        assertFalse(isValidNukiDeviceIDArg(""))

        assertTrue(isValidMqttHostnameArg("192.168.1.10"))
        assertTrue(isValidMqttHostnameArg("mqtt.local"))
        assertTrue(isValidMqttHostnameArg("broker-01.example.com"))
        assertTrue(isValidMqttHostnameArg("[::1]"))
        assertFalse(isValidMqttHostnameArg(""))
        assertFalse(isValidMqttHostnameArg("   "))
        assertFalse(isValidMqttHostnameArg("bad host"))
        assertFalse(isValidMqttHostnameArg("host:1883"))
        assertFalse(isValidMqttHostnameArg("http://host"))

        assertEquals(1883, parseMqttPortArg(1883))
        assertEquals(1, parseMqttPortArg(1))
        assertEquals(65535, parseMqttPortArg(65535))
        assertNull(parseMqttPortArg(null))
        assertNull(parseMqttPortArg(0))
        assertNull(parseMqttPortArg(65536))

        assertEquals(4, parseBluetoothChannelArg(4))
        assertEquals(1, parseBluetoothChannelArg(1))
        assertEquals(30, parseBluetoothChannelArg(30))
        assertNull(parseBluetoothChannelArg(null))
        assertNull(parseBluetoothChannelArg(0))
        assertNull(parseBluetoothChannelArg(31))
    }

    @Test
    fun userPreferencesPersistsValuesAndNotifiesSubscribers() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context)
        val changes = mutableListOf<Pair<String, Any>>()
        prefs.subscribe { key, value -> changes.add(key to value) }

        prefs.save(R.string.preferences_key_nuki_device_id, "AABBCCDD")
        prefs.save(R.string.preferences_key_mqtt_port, 8883)
        prefs.save(R.string.preferences_key_prefer_bluetooth, true)

        assertEquals("AABBCCDD", prefs.load(R.string.preferences_key_nuki_device_id, "DEFAULT"))
        assertEquals(8883, prefs.load(R.string.preferences_key_mqtt_port, 1883))
        assertTrue(prefs.load(R.string.preferences_key_prefer_bluetooth, false))
        assertEquals(3, changes.size)
    }

    @Test
    fun userPreferencesUnsubscribeStopsNotificationsAndRemovesObserver() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = UserPreferences(context)
        val changes = mutableListOf<Pair<String, Any>>()
        val unsubscribe = prefs.subscribe { key, value -> changes.add(key to value) }

        assertEquals(1, prefs.observerCount())
        prefs.save(R.string.preferences_key_mqtt_port, 1883)
        unsubscribe()
        assertEquals(0, prefs.observerCount())
        prefs.save(R.string.preferences_key_mqtt_port, 8883)

        assertEquals(1, changes.size)
    }

    @Test
    fun userPreferencesWithoutContextReturnsDefaults() {
        val prefs = UserPreferences(null)
        assertEquals("fallback", prefs.load(R.string.preferences_key_mqtt_hostname, "fallback"))
        assertEquals(1883, prefs.load(R.string.preferences_key_mqtt_port, 1883))
        assertTrue(prefs.load(R.string.preferences_key_switch_openhold, true))
    }
}
