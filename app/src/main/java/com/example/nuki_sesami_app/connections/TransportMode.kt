package com.example.nuki_sesami_app.connections

import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.UserPreferences

enum class TransportMode(val prefValue: String) {
    Auto("auto"),
    Mqtt("mqtt"),
    Bluetooth("bluetooth");

    companion object {
        fun fromPrefValue(value: String): TransportMode? {
            return entries.firstOrNull { it.prefValue.equals(value.trim(), ignoreCase = true) }
        }

        /**
         * Loads the selected transport mode with seamless backward compatibility for
         * installations that only have the legacy `prefer_bluetooth` boolean saved.
         */
        fun load(preferences: UserPreferences): TransportMode {
            val saved = preferences.load(R.string.preferences_key_transport_mode, "")
            fromPrefValue(saved)?.let { return it }
            val preferBluetooth = preferences.load(R.string.preferences_key_prefer_bluetooth, false)
            return if (preferBluetooth) Bluetooth else Mqtt
        }

        fun save(preferences: UserPreferences, mode: TransportMode) {
            preferences.save(R.string.preferences_key_transport_mode, mode.prefValue)
            preferences.save(R.string.preferences_key_prefer_bluetooth, mode == Bluetooth)
        }
    }
}
