package com.example.nuki_sesami_app

import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEMO_ENABLED
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.MainScreen

open class MainActivity : ComponentActivity() {
    private lateinit var preferences: UserPreferences
    internal lateinit var sesami: NukiSesamiClient
        private set

    internal open fun createSesamiClient(bluetoothManager: BluetoothManager?): NukiSesamiClient {
        return NukiSesamiClient(this, bluetoothManager?.adapter, lifecycleScope)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        preferences = UserPreferences(this)

        if (!NUKI_SESAMI_DEMO_ENABLED) {
            preferences.save(R.string.preferences_key_simulation_mode, false)
        }

        sesami = createSesamiClient(bluetoothManager)
        // REMARK uncomment to force simulation, bluetooth or mqtt mode:
        // preferences.save(R.string.preferences_key_simulation_mode, true)
        // preferences.save(R.string.preferences_key_prefer_bluetooth, false)
        sesami.configure(preferences)

        setContent {
            NukiSesamiAppTheme {
                MainScreen(
                    preferences = preferences,
                    sesami = sesami,
                    modifier = Modifier
                )
            }
        }
    }

    override fun onDestroy() {
        if (::sesami.isInitialized) {
            sesami.deactivate()
        }
        super.onDestroy()
    }
}
