package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.base.ObservableState
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.ui.views.isValidNukiDeviceIDArg
import com.example.nuki_sesami_app.ui.views.parseBluetoothChannelArg
import com.example.nuki_sesami_app.ui.views.parseMqttPortArg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ObservableStateAndPreferencesTest {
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
    fun settingsValidatorsAcceptValidAndRejectInvalidInputs() {
        assertTrue(isValidNukiDeviceIDArg("3807B7EC"))
        assertTrue(isValidNukiDeviceIDArg("deadbeef"))
        assertFalse(isValidNukiDeviceIDArg("ZZZZ"))
        assertFalse(isValidNukiDeviceIDArg(""))

        assertEquals(1883, parseMqttPortArg(1883))
        assertEquals(1, parseMqttPortArg(1))
        assertEquals(65535, parseMqttPortArg(65535))
        assertNull(parseMqttPortArg(null))
        assertNull(parseMqttPortArg(0))
        assertNull(parseMqttPortArg(65536))

        assertEquals(4, parseBluetoothChannelArg(4))
        assertEquals(1, parseBluetoothChannelArg(1))
        assertEquals(9, parseBluetoothChannelArg(9))
        assertNull(parseBluetoothChannelArg(null))
        assertNull(parseBluetoothChannelArg(0))
        assertNull(parseBluetoothChannelArg(10))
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
    fun userPreferencesWithoutContextReturnsDefaults() {
        val prefs = UserPreferences(null)
        assertEquals("fallback", prefs.load(R.string.preferences_key_mqtt_hostname, "fallback"))
        assertEquals(1883, prefs.load(R.string.preferences_key_mqtt_port, 1883))
        assertTrue(prefs.load(R.string.preferences_key_switch_openhold, true))
    }
}
