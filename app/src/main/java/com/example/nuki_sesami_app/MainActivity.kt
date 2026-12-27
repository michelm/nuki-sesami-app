package com.example.nuki_sesami_app

import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEMO_ENABLED
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.MainScreen
import com.example.nuki_sesami_app.ui.views.ViewSelected

open class MainActivity : FragmentActivity() {
    private lateinit var preferences: UserPreferences
    internal lateinit var sesami: NukiSesamiClient
        private set
    private var shouldReactivateOnStart = false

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
        sesami.configure(preferences)

        val initialView = if (intent?.action == ACTION_OPEN_STATUS) {
            ViewSelected.DetailedStatusView
        } else {
            ViewSelected.LogicalView
        }

        setContent {
            NukiSesamiAppTheme {
                MainScreen(
                    preferences = preferences,
                    sesami = sesami,
                    modifier = Modifier,
                    initialView = initialView
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::sesami.isInitialized && shouldReactivateOnStart) {
            shouldReactivateOnStart = false
            sesami.activate()
        }
    }

    override fun onStop() {
        if (::sesami.isInitialized && sesami.activated.value) {
            shouldReactivateOnStart = true
            sesami.deactivate()
        }
        super.onStop()
    }

    override fun onDestroy() {
        shouldReactivateOnStart = false
        if (::sesami.isInitialized) {
            sesami.deactivate()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_OPEN_HOME = "com.example.nuki_sesami_app.ACTION_OPEN_HOME"
        const val ACTION_OPEN_STATUS = "com.example.nuki_sesami_app.ACTION_OPEN_STATUS"
    }
}
