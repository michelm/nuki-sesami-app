package com.example.nuki_sesami_app

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEMO_ENABLED
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.base.applyProvisioningConfig
import com.example.nuki_sesami_app.base.parseProvisioningInput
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

    private fun handleProvisioningIntent(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        if (!"nuki-sesami".equals(data.scheme, ignoreCase = true)) {
            return false
        }
        val parsed = parseProvisioningInput(data.toString()) ?: return false
        applyProvisioningConfig(parsed, preferences)
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        preferences = UserPreferences(this)

        if (!NUKI_SESAMI_DEMO_ENABLED) {
            preferences.save(R.string.preferences_key_simulation_mode, false)
        }

        val importedFromDeepLink = handleProvisioningIntent(intent)

        sesami = createSesamiClient(bluetoothManager)
        sesami.configure(preferences)

        val initialView = when {
            importedFromDeepLink -> ViewSelected.SettingsView
            intent?.action == ACTION_OPEN_STATUS -> ViewSelected.DetailedStatusView
            else -> ViewSelected.LogicalView
        }
        val initialFeedback = if (importedFromDeepLink) {
            getString(R.string.settings_import_success)
        } else {
            null
        }

        setContent {
            NukiSesamiAppTheme {
                MainScreen(
                    preferences = preferences,
                    sesami = sesami,
                    modifier = Modifier,
                    initialView = initialView,
                    initialFeedback = initialFeedback
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::preferences.isInitialized && handleProvisioningIntent(intent) && ::sesami.isInitialized) {
            sesami.configure(preferences)
            sesami.deactivate()
            sesami.activate()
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
