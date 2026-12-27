package com.example.nuki_sesami_app.tile

import android.bluetooth.BluetoothManager
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.example.nuki_sesami_app.NukiSesamiClient
import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_DEVICE_ID
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.TransportMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

open class OpenDoorTileService : TileService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null

    internal open fun createClient(scope: CoroutineScope): NukiSesamiClient {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return NukiSesamiClient(
            context = applicationContext,
            bluetoothAdapter = btManager?.adapter,
            coroutineScope = scope
        )
    }

    internal open fun loadPreferences(): UserPreferences = UserPreferences(applicationContext)

    override fun onStartListening() {
        super.onStartListening()
        refreshIdleTile()
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun {
            triggerOpenDoor()
        }
    }

    internal fun cancelActiveWork() {
        activeJob?.cancel()
        serviceScope.cancel()
    }

    override fun onDestroy() {
        cancelActiveWork()
        super.onDestroy()
    }

    internal fun refreshIdleTile() {
        val tile = qsTile ?: return
        val prefs = loadPreferences()
        val deviceId = prefs.load(R.string.preferences_key_nuki_device_id, NUKI_SESAMI_DEFAULT_DEVICE_ID)
        tile.label = getString(R.string.tile_open_door_label)
        if (deviceId.isBlank()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = getString(R.string.tile_open_door_unconfigured)
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.subtitle = when (TransportMode.load(prefs)) {
                TransportMode.Auto -> getString(R.string.connection_type_auto)
                TransportMode.Mqtt -> getString(R.string.connection_type_mqtt)
                TransportMode.Bluetooth -> getString(R.string.connection_type_bluetooth)
            }
        }
        tile.updateTile()
    }

    internal fun triggerOpenDoor(
        connectTimeoutMs: Long = CONNECT_TIMEOUT_MS,
        flushDelayMs: Long = FLUSH_DELAY_MS,
        feedbackDelayMs: Long = FEEDBACK_DELAY_MS
    ) {
        if (activeJob?.isActive == true) {
            return
        }

        val prefs = loadPreferences()
        val deviceId = prefs.load(R.string.preferences_key_nuki_device_id, NUKI_SESAMI_DEFAULT_DEVICE_ID)
        if (deviceId.isBlank()) {
            refreshIdleTile()
            return
        }

        updateTileState(Tile.STATE_ACTIVE, getString(R.string.tile_open_door_opening))
        activeJob = serviceScope.launch {
            val client = createClient(serviceScope)
            client.configure(prefs)
            val ready = CompletableDeferred<Boolean>()
            val unsub = client.connected.subscribe { isConnected ->
                if (isConnected && !ready.isCompleted) {
                    ready.complete(true)
                }
            }

            try {
                client.activate()
                if (client.connected.value && !ready.isCompleted) {
                    ready.complete(true)
                }
                val didConnect = withTimeoutOrNull(connectTimeoutMs) { ready.await() } == true
                if (didConnect && client.controllerOnline.value != false) {
                    client.openDoor(hold = false)
                    delay(flushDelayMs)
                    updateTileState(Tile.STATE_ACTIVE, getString(R.string.tile_open_door_opened))
                } else {
                    Log.w("tile", "OpenDoorTileService failed to connect within ${connectTimeoutMs}ms")
                    updateTileState(Tile.STATE_INACTIVE, getString(R.string.tile_open_door_failed))
                }
            } finally {
                unsub()
                client.deactivate()
            }

            if (feedbackDelayMs > 0L) {
                delay(feedbackDelayMs)
            }
            refreshIdleTile()
        }
    }

    private fun updateTileState(state: Int, subtitle: String) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_open_door_label)
        tile.state = state
        tile.subtitle = subtitle
        tile.updateTile()
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 8_000L
        const val FLUSH_DELAY_MS = 500L
        const val FEEDBACK_DELAY_MS = 1_500L
    }
}
