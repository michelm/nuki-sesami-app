package com.example.nuki_sesami_app

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_BLUETOOTH_CHANNEL
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_DEVICE_ID
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_PASSWORD
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_PORT
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_USERNAME
import com.example.nuki_sesami_app.base.NUKI_SESAMI_DEFAULT_MQTT_USE_TLS
import com.example.nuki_sesami_app.base.ObservableState
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.connections.BluetoothService
import com.example.nuki_sesami_app.connections.ConnectionType
import com.example.nuki_sesami_app.connections.DummyConnection
import com.example.nuki_sesami_app.connections.MqttClient
import com.example.nuki_sesami_app.connections.NukiSesamiConnection
import com.example.nuki_sesami_app.connections.TransportMode
import com.example.nuki_sesami_app.errors.BluetoothServiceError
import com.example.nuki_sesami_app.state.DoorAction
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.state.DoorSensorState
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun defaultIsOnLanNetwork(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    } catch (_: Exception) {
        true
    }
}

open class NukiSesamiClient(
    val context: Context,
    val bluetoothAdapter: BluetoothAdapter?,
    private val coroutineScope: CoroutineScope?,
    private var nukiDeviceID: String = NUKI_SESAMI_DEFAULT_DEVICE_ID,
    private var mqttHostname: String = NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME,
    private var mqttPort: Int = NUKI_SESAMI_DEFAULT_MQTT_PORT,
    private var mqttUsername: String = NUKI_SESAMI_DEFAULT_MQTT_USERNAME,
    private var mqttPassword: String = NUKI_SESAMI_DEFAULT_MQTT_PASSWORD,
    private var mqttUseTls: Boolean = NUKI_SESAMI_DEFAULT_MQTT_USE_TLS,
    private var bluetoothAddress: String = NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS,
    private var bluetoothChannel: Int = NUKI_SESAMI_DEFAULT_BLUETOOTH_CHANNEL,
    private val uiDispatcher: (() -> Unit) -> Unit = { block ->
        if (context is Activity) {
            context.runOnUiThread(block)
        } else {
            block()
        }
    },
    private val connectionFactory: ((ConnectionType) -> NukiSesamiConnection?)? = null,
    private val isOnLanNetwork: () -> Boolean = { defaultIsOnLanNetwork(context) },
    private val autoFallbackTimeoutMs: Long = AUTO_FALLBACK_TIMEOUT_MS
) {
    var doorState = ObservableState(DoorState.Unknown)
        protected set

    var doorMode = ObservableState(DoorMode.Unknown)
        protected set

    var doorAction = ObservableState(DoorAction.None)
        protected set

    var doorSensor = ObservableState(DoorSensorState.Unknown)
        protected set

    var lockState = ObservableState(LockState.Undefined)
        protected set

    var version = ObservableState("0.0.0")
        protected set

    var activated = ObservableState(false)
        protected set

    var configured = ObservableState(false)
        protected set

    var simulated = ObservableState(false)
        protected set

    var transportMode = ObservableState(TransportMode.Mqtt)
        protected set

    var connectionType = ObservableState(ConnectionType.MQTT)
        protected set

    var connectionError = ObservableState("")
        protected set

    var connected = ObservableState(false)
        protected set

    var controllerOnline = ObservableState<Boolean?>(null)
        protected set

    var lockConnected = ObservableState<Boolean?>(null)
        protected set

    var batteryCharge = ObservableState<Int?>(null)
        protected set

    var batteryCritical = ObservableState(false)
        protected set

    var batteryCharging = ObservableState(false)
        protected set

    var relayOpenClose = ObservableState(false)
        protected set

    var relayOpenHold = ObservableState(false)
        protected set

    var relayOpenDoor = ObservableState(false)
        protected set

    private var connection: NukiSesamiConnection? = null
    private val connectionSubscriptions = mutableListOf<() -> Unit>()
    private var autoFallbackJob: Job? = null

    companion object {
        const val AUTO_FALLBACK_TIMEOUT_MS = 5_000L
    }

    init {
        configured.value = computeConfigured()
    }

    private fun computeConfigured(): Boolean {
        if (simulated.value) {
            return true
        }
        if (nukiDeviceID.isBlank()) {
            return false
        }
        return when (transportMode.value) {
            TransportMode.Mqtt -> mqttHostname.isNotBlank()
            TransportMode.Bluetooth -> bluetoothAddress.isNotBlank()
            TransportMode.Auto -> mqttHostname.isNotBlank() || bluetoothAddress.isNotBlank()
        }
    }

    private fun getMqttClient(): MqttClient {
        return MqttClient(
            mqttHostname,
            mqttPort,
            mqttUsername,
            mqttPassword,
            nukiDeviceID,
            autoStart = false,
            useTls = mqttUseTls
        )
    }

    private fun getBluetoothService(): BluetoothService? {
        try {
            return BluetoothService(
                context = context,
                adapter = bluetoothAdapter,
                coroutineScope = coroutineScope,
                nukiDeviceID = nukiDeviceID,
                address = bluetoothAddress,
                channel = bluetoothChannel,
                autoStart = false
            )
        } catch (e: BluetoothServiceError) {
            Log.e("bluetooth", "activate failed", e)
            connected.value = false
            connectionError.value = e.toString()
            return null
        }
    }

    private fun resetTelemetryState() {
        doorState.value = DoorState.Unknown
        doorMode.value = DoorMode.Unknown
        doorAction.value = DoorAction.None
        doorSensor.value = DoorSensorState.Unknown
        lockState.value = LockState.Undefined
        version.value = "0.0.0"
        controllerOnline.value = null
        lockConnected.value = null
        batteryCharge.value = null
        batteryCritical.value = false
        batteryCharging.value = false
        relayOpenClose.value = false
        relayOpenHold.value = false
        relayOpenDoor.value = false
    }

    private fun parseBoolPayload(message: String): Boolean? {
        return when (message.trim().lowercase()) {
            "1", "true", "yes" -> true
            "0", "false", "no" -> false
            else -> null
        }
    }

    private fun connectorSubscribe(connection: NukiSesamiConnection) {
        connectionSubscriptions.add(
            connection.connected.subscribe { value ->
                uiDispatcher {
                    connected.value = value
                    if (value) {
                        autoFallbackJob?.cancel()
                        autoFallbackJob = null
                    } else {
                        resetTelemetryState()
                    }
                }
            }
        )

        connectionSubscriptions.add(
            connection.error.subscribe { value ->
                uiDispatcher {
                    connectionError.value = value
                }
            }
        )

        connectionSubscriptions.add(
            connection.subscribe { topic, message ->
                uiDispatcher {
                    when (topic) {
                        "sesami/$nukiDeviceID/version" -> version.value = message
                        "sesami/$nukiDeviceID/state" -> {
                            doorState.value = DoorState.from(message)
                            doorAction.value = when (doorState.value) {
                                DoorState.Closed -> DoorAction.Open
                                DoorState.OpenHold -> DoorAction.Close
                                DoorState.Opened -> DoorAction.None
                                DoorState.Unknown -> DoorAction.None
                            }
                        }

                        "sesami/$nukiDeviceID/mode" -> doorMode.value = DoorMode.from(message)
                        "sesami/$nukiDeviceID/online" -> {
                            parseBoolPayload(message)?.let { controllerOnline.value = it }
                        }

                        "sesami/$nukiDeviceID/relay/openclose" -> {
                            parseBoolPayload(message)?.let { relayOpenClose.value = it }
                        }

                        "sesami/$nukiDeviceID/relay/openhold" -> {
                            parseBoolPayload(message)?.let { relayOpenHold.value = it }
                        }

                        "sesami/$nukiDeviceID/relay/opendoor" -> {
                            parseBoolPayload(message)?.let { relayOpenDoor.value = it }
                        }

                        "nuki/$nukiDeviceID/doorsensorState" -> {
                            doorSensor.value = DoorSensorState.from(message)
                        }

                        "nuki/$nukiDeviceID/state" -> lockState.value = LockState.from(message)
                        "nuki/$nukiDeviceID/connected" -> {
                            parseBoolPayload(message)?.let { lockConnected.value = it }
                        }

                        "nuki/$nukiDeviceID/batteryChargeState" -> {
                            message.trim().toIntOrNull()?.takeIf { it in 0..100 }?.let {
                                batteryCharge.value = it
                            }
                        }

                        "nuki/$nukiDeviceID/batteryCritical" -> {
                            parseBoolPayload(message)?.let { batteryCritical.value = it }
                        }

                        "nuki/$nukiDeviceID/batteryCharging" -> {
                            parseBoolPayload(message)?.let { batteryCharging.value = it }
                        }
                    }
                }
            }
        )

        uiDispatcher {
            connected.value = connection.connected.value
            connectionError.value = connection.error.value
        }
    }

    private fun createConnection(type: ConnectionType): NukiSesamiConnection? {
        return if (connectionFactory != null) {
            connectionFactory.invoke(type)
        } else {
            when (type) {
                ConnectionType.MQTT -> getMqttClient()
                ConnectionType.Bluetooth -> getBluetoothService()
                ConnectionType.Simulated -> DummyConnection(coroutineScope, nukiDeviceID, autoStart = false)
            }
        }
    }

    private fun switchAutoToBluetoothIfDisconnected() {
        if (!activated.value ||
            connected.value ||
            simulated.value ||
            transportMode.value != TransportMode.Auto ||
            connectionType.value != ConnectionType.MQTT
        ) {
            return
        }

        Log.i(
            "sesami",
            "Auto transport: MQTT not connected after ${autoFallbackTimeoutMs}ms; falling back to Bluetooth"
        )
        connectionSubscriptions.forEach { it() }
        connectionSubscriptions.clear()
        connection?.close()
        connection = null
        resetTelemetryState()
        connectionType.value = ConnectionType.Bluetooth

        val btConnection = createConnection(ConnectionType.Bluetooth)
        if (btConnection == null) {
            activated.value = false
            return
        }
        connection = btConnection
        connectorSubscribe(btConnection)
        btConnection.start()
    }

    open fun activate() {
        if (activated.value) {
            return
        }

        deactivate()
        configured.value = computeConfigured()
        if (connectionFactory == null && !configured.value) {
            return
        }
        if (!simulated.value && transportMode.value == TransportMode.Auto) {
            connectionType.value = if (isOnLanNetwork()) ConnectionType.MQTT else ConnectionType.Bluetooth
        }

        val newConnection = createConnection(connectionType.value)
        if (newConnection == null) {
            activated.value = false
            return
        }

        connection = newConnection
        connectorSubscribe(newConnection)
        activated.value = true
        newConnection.start()

        if (!simulated.value &&
            transportMode.value == TransportMode.Auto &&
            connectionType.value == ConnectionType.MQTT &&
            !connected.value &&
            coroutineScope != null
        ) {
            autoFallbackJob = coroutineScope.launch {
                delay(autoFallbackTimeoutMs)
                uiDispatcher {
                    switchAutoToBluetoothIfDisconnected()
                }
            }
        }
    }

    open fun deactivate() {
        autoFallbackJob?.cancel()
        autoFallbackJob = null
        connectionSubscriptions.forEach { it() }
        connectionSubscriptions.clear()
        connection?.close()
        connection = null
        resetTelemetryState()
        connected.value = false
        connectionError.value = ""
        activated.value = false
    }

    fun configure(preferences: UserPreferences) {
        nukiDeviceID = preferences.load(
            R.string.preferences_key_nuki_device_id, NUKI_SESAMI_DEFAULT_DEVICE_ID
        )
        mqttHostname = preferences.load(
            R.string.preferences_key_mqtt_hostname, NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME
        )
        mqttPort = preferences.load(
            R.string.preferences_key_mqtt_port, NUKI_SESAMI_DEFAULT_MQTT_PORT
        )
        mqttUsername = preferences.load(
            R.string.preferences_key_mqtt_username, NUKI_SESAMI_DEFAULT_MQTT_USERNAME
        )
        mqttPassword = preferences.load(
            R.string.preferences_key_mqtt_password, NUKI_SESAMI_DEFAULT_MQTT_PASSWORD
        )
        mqttUseTls = preferences.load(
            R.string.preferences_key_mqtt_use_tls, NUKI_SESAMI_DEFAULT_MQTT_USE_TLS
        )
        bluetoothAddress = preferences.load(
            R.string.preferences_key_bluetooth_address, NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS
        )
        bluetoothChannel = preferences.load(
            R.string.preferences_key_bluetooth_channel, NUKI_SESAMI_DEFAULT_BLUETOOTH_CHANNEL
        )

        simulated.value = preferences.load(R.string.preferences_key_simulation_mode, false)
        val mode = TransportMode.load(preferences)
        transportMode.value = mode

        connectionType.value = when {
            simulated.value -> ConnectionType.Simulated
            mode == TransportMode.Bluetooth -> ConnectionType.Bluetooth
            mode == TransportMode.Mqtt -> ConnectionType.MQTT
            else -> if (isOnLanNetwork()) ConnectionType.MQTT else ConnectionType.Bluetooth
        }
        configured.value = computeConfigured()
    }

    open fun openDoor(hold: Boolean) {
        if (!activated.value) {
            return
        }

        val request = if (hold) DoorRequestState.OpenHold else DoorRequestState.Open
        connection?.publish("sesami/$nukiDeviceID/request/state", request.value.toString())
    }

    open fun closeDoor() {
        if (!activated.value) {
            return
        }

        val request = DoorRequestState.Close
        connection?.publish("sesami/$nukiDeviceID/request/state", request.value.toString())
    }
}
