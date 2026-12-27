package com.example.nuki_sesami_app.connections

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.ActivityCompat
import com.example.nuki_sesami_app.errors.BluetoothServiceError
import com.example.nuki_sesami_app.jsonrpc.DoorRequestMessage
import com.example.nuki_sesami_app.jsonrpc.DoorRequestParams
import com.example.nuki_sesami_app.jsonrpc.DoorStatus
import com.example.nuki_sesami_app.jsonrpc.NukiStatus
import com.example.nuki_sesami_app.jsonrpc.RelayStatus
import com.example.nuki_sesami_app.jsonrpc.StatusMessage
import com.example.nuki_sesami_app.jsonrpc.StatusParams
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal interface BluetoothTransport {
    val isConnected: Boolean
    val inputStream: InputStream
    val outputStream: OutputStream

    fun connect()

    fun close()
}

internal class BluetoothSocketTransport(
    private val context: Context,
    private val socket: BluetoothSocket
) : BluetoothTransport {
    override val isConnected: Boolean
        get() = socket.isConnected

    override val inputStream: InputStream
        get() = socket.inputStream

    override val outputStream: OutputStream
        get() = socket.outputStream

    override fun connect() {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("got no connect permission")
        }
        socket.connect()
    }

    override fun close() {
        socket.close()
    }
}

class BluetoothService internal constructor(
    val context: Context,
    val adapter: BluetoothAdapter?,
    val coroutineScope: CoroutineScope?,
    private val nukiDeviceID: String,
    private var address: String = "",
    private var name: String = "",
    val channel: Int = 4,
    autoStart: Boolean = true,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val connectTimeoutMs: Long = MAX_CONNECT_ATTEMPTS * 1000L,
    private val statusTimeoutMs: Long = STATUS_TIMEOUT_MS,
    private val autoReconnect: Boolean = true,
    private val reconnectBaseDelayMs: Long = RECONNECT_BASE_DELAY_MS,
    private val reconnectMaxDelayMs: Long = RECONNECT_MAX_DELAY_MS,
    transportFactory: (() -> BluetoothTransport)? = null
) : NukiSesamiConnection() {
    constructor(
        context: Context,
        adapter: BluetoothAdapter?,
        coroutineScope: CoroutineScope?,
        nukiDeviceID: String,
        address: String = "",
        name: String = "",
        channel: Int = 4,
        autoStart: Boolean = true
    ) : this(
        context = context,
        adapter = adapter,
        coroutineScope = coroutineScope,
        nukiDeviceID = nukiDeviceID,
        address = address,
        name = name,
        channel = channel,
        autoStart = autoStart,
        ioDispatcher = Dispatchers.IO,
        connectTimeoutMs = MAX_CONNECT_ATTEMPTS * 1000L,
        statusTimeoutMs = STATUS_TIMEOUT_MS,
        autoReconnect = true,
        reconnectBaseDelayMs = RECONNECT_BASE_DELAY_MS,
        reconnectMaxDelayMs = RECONNECT_MAX_DELAY_MS,
        transportFactory = null
    )

    private val gson = Gson()
    private val writeLock = Any()
    private val customTransportFactory: (() -> BluetoothTransport)? = transportFactory

    /** Send and receive RFCOMM data on the active transport */
    @Volatile
    private var transport: BluetoothTransport = customTransportFactory?.invoke()
        ?: BluetoothSocketTransport(context, getBluetoothSocket())

    /** will be set to true when connection has been closed */
    @Volatile
    private var closed = false

    private val started = AtomicBoolean(false)

    private val lastStatusTimestampMs = AtomicLong(0L)

    /** routine for connecting and streaming lines from the socket */
    private var sessionJob: Job? = null

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L

    init {
        if (autoStart) {
            start()
        }
    }

    override fun start() {
        if (closed || !started.compareAndSet(false, true)) {
            return
        }

        sessionJob = coroutineScope?.launch(ioDispatcher) {
            var attempt = 0
            var backoffMs = reconnectBaseDelayMs

            while (!closed) {
                attempt += 1
                val activeTransport = if (attempt == 1) {
                    transport
                } else {
                    try {
                        val next = customTransportFactory?.invoke()
                            ?: BluetoothSocketTransport(context, getBluetoothSocket())
                        transport = next
                        next
                    } catch (e: BluetoothServiceError) {
                        if (!closed) {
                            error.value = e.toString()
                            connected.value = false
                            Log.w("bluetooth", "reconnect attempt $attempt failed to open socket", e)
                        }
                        if (!autoReconnect || closed) {
                            break
                        }
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(reconnectMaxDelayMs)
                        continue
                    }
                }

                val timedOut = AtomicBoolean(false)
                val staleTimedOut = AtomicBoolean(false)
                var watchdogJob: Job? = null
                var attemptSucceeded = false
                val timeoutJob = launch {
                    delay(connectTimeoutMs)
                    if (!connected.value && !closed) {
                        timedOut.set(true)
                        closeTransportSafely(activeTransport)
                        error.value = "Connect timeout ${MAX_CONNECT_ATTEMPTS}[s]"
                        Log.d("bluetooth", "connect timeout ${MAX_CONNECT_ATTEMPTS}[s]")
                    }
                }

                try {
                    Log.d("bluetooth", "connect($name, $address, $channel) attempt=$attempt")
                    activeTransport.connect()
                    timeoutJob.cancel()
                    if (closed || timedOut.get()) {
                        break
                    }

                    Log.d("bluetooth", "connected($name, $address, $channel)")
                    attemptSucceeded = true
                    backoffMs = reconnectBaseDelayMs
                    lastStatusTimestampMs.set(nowMs())
                    connected.value = true
                    error.value = ""

                    if (statusTimeoutMs > 0L) {
                        watchdogJob = launch {
                            while (!closed && connected.value) {
                                val remaining = statusTimeoutMs - (nowMs() - lastStatusTimestampMs.get())
                                if (remaining <= 0L) {
                                    staleTimedOut.set(true)
                                    error.value = "Bluetooth status timeout (no status received)"
                                    connected.value = false
                                    Log.w(
                                        "bluetooth",
                                        "status timeout after ${statusTimeoutMs}ms ($name, $address, $channel)"
                                    )
                                    closeTransportSafely(activeTransport)
                                    break
                                }
                                delay(remaining)
                            }
                        }
                    }

                    readLoop(activeTransport.inputStream)

                    if (!closed && !staleTimedOut.get()) {
                        error.value = "Bluetooth connection closed by remote device"
                        connected.value = false
                        Log.d("bluetooth", "remote closed($name, $address, $channel)")
                    }
                } catch (e: IOException) {
                    timeoutJob.cancel()
                    watchdogJob?.cancel()
                    if (!closed && !timedOut.get() && !staleTimedOut.get()) {
                        error.value = e.toString()
                        connected.value = false
                        Log.e("bluetooth", "io failed($name, $address, $channel)", e)
                    }
                } catch (e: SecurityException) {
                    timeoutJob.cancel()
                    watchdogJob?.cancel()
                    if (!closed) {
                        error.value = e.toString()
                        connected.value = false
                        Log.e("bluetooth", "connect($name, $address, $channel) failed", e)
                    }
                    break
                } finally {
                    timeoutJob.cancel()
                    watchdogJob?.cancel()
                    closeTransportSafely(activeTransport)
                }

                if (!autoReconnect || closed) {
                    break
                }
                val sleepMs = if (attemptSucceeded) reconnectBaseDelayMs else backoffMs
                Log.d("bluetooth", "reconnecting in ${sleepMs}ms (next attempt ${attempt + 1})")
                delay(sleepMs)
                if (!attemptSucceeded) {
                    backoffMs = (backoffMs * 2).coerceAtMost(reconnectMaxDelayMs)
                }
            }
        }
    }

    companion object {
        const val MAX_CONNECT_ATTEMPTS = 10
        const val STATUS_TIMEOUT_MS = 15_000L
        const val RECONNECT_BASE_DELAY_MS = 2_000L
        const val RECONNECT_MAX_DELAY_MS = 30_000L
    }

    private fun getBluetoothSocket(): BluetoothSocket {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            throw BluetoothServiceError("got no connect permission")
        }

        if (adapter == null) {
            throw BluetoothServiceError("got no bluetooth adapter")
        }

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            adapter.cancelDiscovery()
        }
        val devices: Set<BluetoothDevice>? = adapter.bondedDevices
        val device: BluetoothDevice = devices?.firstOrNull {
            (address.isNotBlank() && it.address == address) ||
                (name.isNotBlank() && it.name == name)
        } ?: throw BluetoothServiceError("device(name=$name, address=$address) not found")

        name = device.name ?: device.address
        address = device.address

        return try {
            val m: Method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            m.invoke(device, channel) as? BluetoothSocket
                ?: throw BluetoothServiceError("createRfcommSocket returned null for channel $channel")
        } catch (e: BluetoothServiceError) {
            throw e
        } catch (e: Exception) {
            throw BluetoothServiceError("failed to create RFCOMM socket on channel $channel", e)
        }
    }

    /** Read UTF-8 newline-delimited JSON-RPC frames until EOF or close */
    private fun readLoop(input: InputStream) {
        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        while (!closed) {
            val line = reader.readLine() ?: break
            if (line.isNotBlank()) {
                process(line)
            }
        }
    }

    private fun isValidStatusMessage(msg: StatusMessage?): Boolean {
        if (msg == null || msg.method != "status") {
            return false
        }
        val params: Any? = msg.params
        if (params !is StatusParams) {
            return false
        }
        val door: Any? = params.door
        val nuki: Any? = params.nuki
        val relay: Any? = params.relay
        val version: Any? = params.version
        return door is DoorStatus && nuki is NukiStatus && relay is RelayStatus && version is String
    }

    /** Inform subscribers of a received status message */
    private fun processStatusMessage(msg: StatusMessage) {
        notify("sesami/$nukiDeviceID/version", msg.params.version)
        notify("sesami/$nukiDeviceID/state", msg.params.door.state)
        notify("sesami/$nukiDeviceID/mode", msg.params.door.mode)
        notify("nuki/$nukiDeviceID/doorsensorState", msg.params.nuki.doorsensor)
        notify("nuki/$nukiDeviceID/state", msg.params.nuki.lock)
        notify("sesami/$nukiDeviceID/relay/opendoor", if (msg.params.relay.opendoor) 1 else 0)
        notify("sesami/$nukiDeviceID/relay/openhold", if (msg.params.relay.openhold) 1 else 0)
        notify("sesami/$nukiDeviceID/relay/openclose", if (msg.params.relay.openclose) 1 else 0)
        msg.params.online?.let { notify("sesami/$nukiDeviceID/online", if (it) "1" else "0") }
        msg.params.nuki.connected?.let { notify("nuki/$nukiDeviceID/connected", it.toString()) }
        msg.params.nuki.battery?.let { notify("nuki/$nukiDeviceID/batteryChargeState", it.toString()) }
        msg.params.nuki.batteryCritical?.let { notify("nuki/$nukiDeviceID/batteryCritical", it.toString()) }
        msg.params.nuki.batteryCharging?.let { notify("nuki/$nukiDeviceID/batteryCharging", it.toString()) }
    }

    /** Process a single message; at present only status messages are supported */
    private fun process(data: String) {
        Log.d("bluetooth", "processing($data)")
        val s = data.trim()
        if (s.isEmpty()) {
            return
        }

        try {
            val msg: StatusMessage? = gson.fromJson(s, StatusMessage::class.java)
            if (isValidStatusMessage(msg)) {
                lastStatusTimestampMs.set(nowMs())
                processStatusMessage(msg!!)
            } else {
                Log.w("bluetooth", "ignoring unsupported or incomplete message: $s")
            }
        } catch (e: JsonParseException) {
            Log.e("bluetooth", "failed to process status message", e)
        }
    }

    private fun closeTransportSafely(target: BluetoothTransport = transport) {
        try {
            target.close()
        } catch (e: IOException) {
            Log.w("bluetooth", "close transport failed: $e")
        }
    }

    override fun close() {
        closed = true
        sessionJob?.cancel()
        closeTransportSafely()
        connected.value = false
        error.value = ""
        Log.d("bluetooth", "closed")
    }

    override fun publish(topic: String, value: String) {
        if (closed || !connected.value) {
            return
        }

        if (topic != "sesami/$nukiDeviceID/request/state") { // the only topic supported
            return
        }

        val stateValue = value.toIntOrNull()
        if (stateValue == null) {
            Log.w("bluetooth", "publish($topic, $value) skipped: invalid state value")
            return
        }

        val request = DoorRequestMessage(params = DoorRequestParams(state = stateValue))
        val msg = gson.toJson(request) + "\n"

        coroutineScope?.launch(ioDispatcher) {
            try {
                synchronized(writeLock) {
                    if (closed || !connected.value) {
                        return@launch
                    }
                    val out = transport.outputStream
                    out.write(msg.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                Log.d("bluetooth", "published($topic, $value)")
            } catch (e: IOException) {
                Log.e("bluetooth", "publish($topic, $value) failed", e)
                if (!closed) {
                    error.value = "publish($topic, $value) failed: $e"
                    connected.value = false
                }
            }
        }
    }
}
