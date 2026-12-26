package com.example.nuki_sesami_app.connections

import android.util.Log
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MAX_MQTT_PORT
import com.example.nuki_sesami_app.base.NUKI_SESAMI_MIN_MQTT_PORT
import java.net.URI
import java.net.URISyntaxException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocketFactory
import org.eclipse.paho.mqttv5.client.IMqttToken
import org.eclipse.paho.mqttv5.client.MqttActionListener
import org.eclipse.paho.mqttv5.client.MqttAsyncClient
import org.eclipse.paho.mqttv5.client.MqttCallback
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions
import org.eclipse.paho.mqttv5.client.MqttDisconnectResponse
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence
import org.eclipse.paho.mqttv5.common.MqttException
import org.eclipse.paho.mqttv5.common.MqttMessage
import org.eclipse.paho.mqttv5.common.packet.MqttProperties

class MqttClient(
    private val hostname: String,
    private val port: Int,
    private val username: String,
    private val passwd: String,
    private val nukiDeviceID: String,
    autoStart: Boolean = true,
    private val useTls: Boolean = false
) : NukiSesamiConnection() {
    internal val clientID: String = "nuki-sesami-app-${UUID.randomUUID().toString().replace("-", "").take(8)}"

    @Volatile
    private var closed = false
    private val started = AtomicBoolean(false)

    /** Contains the actual PAHO client handle */
    private var client: MqttAsyncClient? = null

    init {
        if (autoStart) {
            start()
        }
    }

    override fun start() {
        if (closed || !started.compareAndSet(false, true)) {
            return
        }

        val serverURI = buildServerURI(hostname, port)
        if (serverURI == null) {
            val msg = "invalid MQTT broker URI: host='$hostname', port=$port"
            Log.w("mqtt", msg)
            connected.value = false
            error.value = msg
            return
        }

        val createdClient = try {
            MqttAsyncClient(
                serverURI,
                clientID,
                MemoryPersistence()
            )
        } catch (e: IllegalArgumentException) {
            Log.w("mqtt", "failed to initialize client for $serverURI: $e")
            connected.value = false
            error.value = "init failed: $e"
            null
        } catch (e: MqttException) {
            Log.w("mqtt", "failed to initialize client for $serverURI: $e")
            connected.value = false
            error.value = "init failed: $e"
            null
        }

        client = createdClient
        if (createdClient != null) {
            connectClient(createdClient)
        }
    }

    internal fun buildConnectionOptions(): MqttConnectionOptions {
        return MqttConnectionOptions().apply {
            keepAliveInterval = 60
            isAutomaticReconnect = true
            userName = username
            password = passwd.toByteArray()
            if (useTls) {
                socketFactory = SSLSocketFactory.getDefault()
            }
        }
    }

    internal fun subscriptionTopics(): List<String> {
        return listOf(
            "nuki/$nukiDeviceID/state",
            "nuki/$nukiDeviceID/doorsensorState",
            "nuki/$nukiDeviceID/connected",
            "nuki/$nukiDeviceID/batteryChargeState",
            "nuki/$nukiDeviceID/batteryCritical",
            "nuki/$nukiDeviceID/batteryCharging",
            "sesami/$nukiDeviceID/online",
            "sesami/$nukiDeviceID/state",
            "sesami/$nukiDeviceID/mode",
            "sesami/$nukiDeviceID/relay/openclose",
            "sesami/$nukiDeviceID/relay/openhold",
            "sesami/$nukiDeviceID/relay/opendoor",
            "sesami/$nukiDeviceID/version"
        )
    }

    internal fun buildServerURI(host: String = hostname, brokerPort: Int = port): String? {
        val trimmedHost = host.trim()
        if (trimmedHost.isEmpty() || brokerPort !in NUKI_SESAMI_MIN_MQTT_PORT..NUKI_SESAMI_MAX_MQTT_PORT) {
            return null
        }

        val scheme = if (useTls) "ssl" else "tcp"
        val candidate = "$scheme://$trimmedHost:$brokerPort"
        return try {
            val uri = URI(candidate)
            if (uri.host.isNullOrBlank() || uri.port != brokerPort) null else candidate
        } catch (_: URISyntaxException) {
            null
        }
    }

    private fun subscribeTopics(activeClient: MqttAsyncClient) {
        if (closed) {
            return
        }

        try {
            subscriptionTopics().forEach { topic ->
                activeClient.subscribe(topic, 0)
            }
        } catch (e: MqttException) {
            Log.w("mqtt", "subscribe failed: $e")
            connected.value = false
            error.value = "subscribe failed: $e"
        }
    }

    private fun connectClient(activeClient: MqttAsyncClient) {
        activeClient.setCallback(object : MqttCallback {
            override fun disconnected(disconnectResponse: MqttDisconnectResponse?) {
                Log.w("mqtt", "disconnected: $disconnectResponse")
                if (!closed) {
                    connected.value = false
                    error.value = "disconnected: $disconnectResponse"
                }
            }

            override fun mqttErrorOccurred(exception: MqttException?) {
                Log.w("mqtt", "mqttErrorOccurred: $exception")
            }

            @Throws(Exception::class)
            override fun messageArrived(topic: String?, message: MqttMessage?) {
                if (!closed && topic != null && message != null) {
                    val msg = message.payload.decodeToString()
                    Log.d("mqtt", "message($topic): $msg")
                    notify(topic, msg)
                }
            }

            override fun deliveryComplete(token: IMqttToken?) {
                Log.d("mqtt", "deliveryComplete: $token")
            }

            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                Log.i("mqtt", "connectComplete(reconnect=$reconnect, serverURI=$serverURI)")
                if (!closed) {
                    connected.value = true
                    error.value = ""
                    subscribeTopics(activeClient)
                }
            }

            override fun authPacketArrived(reasonCode: Int, properties: MqttProperties?) {
                Log.i("mqtt", "authPacketArrived(reasonCode=$reasonCode, properties=$properties)")
            }
        })

        val options = buildConnectionOptions()
        Log.i(
            "mqtt",
            "connect(clientId=${activeClient.clientId}, serverURI=${activeClient.serverURI}, " +
                "tls=$useTls, keepAlive=${options.keepAliveInterval}, " +
                "autoReconnect=${options.isAutomaticReconnect})"
        )

        try {
            activeClient.connect(
                options,
                null,
                object : MqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken) {
                        Log.i("mqtt", "connected(${activeClient.serverURI})")
                    }

                    override fun onFailure(asyncActionToken: IMqttToken, exception: Throwable) {
                        Log.w("mqtt", "connect failed: $exception")
                        if (!closed) {
                            connected.value = false
                            error.value = "onFailure: $exception"
                        }
                    }
                }
            )
        } catch (e: MqttException) {
            Log.w("mqtt", "connect failed: $e")
            connected.value = false
            error.value = "connect failed: $e"
        }
    }

    override fun close() {
        Log.d("mqtt", "close(host=$hostname, port=$port, tls=$useTls)")
        closed = true
        connected.value = false
        val activeClient = client
        client = null
        if (activeClient == null) {
            return
        }

        try {
            if (activeClient.isConnected) {
                activeClient.disconnect()
            }
        } catch (e: MqttException) {
            Log.w("mqtt", "disconnect failed: $e")
        }

        try {
            activeClient.close()
        } catch (e: MqttException) {
            Log.w("mqtt", "close failed, forcing close: $e")
            try {
                activeClient.close(true)
            } catch (forced: MqttException) {
                Log.w("mqtt", "forced close failed: $forced")
            }
        }
    }

    /** Publishes a message on a topic */
    override fun publish(topic: String, value: String) {
        val activeClient = client
        if (closed || activeClient == null || !activeClient.isConnected) {
            Log.w("mqtt", "publish($topic) skipped: client is not connected")
            return
        }

        val message = MqttMessage()
        message.payload = value.toByteArray()
        message.qos = 0
        try {
            activeClient.publish(topic, message)
        } catch (e: MqttException) {
            Log.w("mqtt", "publish($topic) failed: $e")
            connected.value = false
            error.value = "publish($topic) failed: $e"
        }
    }
}
