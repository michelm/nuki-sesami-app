package com.example.nuki_sesami_app.base

import com.example.nuki_sesami_app.R
import com.example.nuki_sesami_app.connections.TransportMode
import com.example.nuki_sesami_app.ui.views.isValidMqttHostnameArg
import com.example.nuki_sesami_app.ui.views.isValidNukiDeviceIDArg
import com.example.nuki_sesami_app.ui.views.parseBluetoothChannelArg
import com.example.nuki_sesami_app.ui.views.parseMqttPortArg
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLDecoder

private val MAC_ADDR_REGEX = Regex("^[0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5}$")

data class ProvisioningConfig(
    val deviceId: String? = null,
    val mqttHost: String? = null,
    val mqttPort: Int? = null,
    val mqttUsername: String? = null,
    val mqttUseTls: Boolean? = null,
    val bluetoothAddress: String? = null,
    val bluetoothName: String? = null,
    val bluetoothChannel: Int? = null,
    val transportMode: TransportMode? = null
) {
    fun hasAnyField(): Boolean {
        return deviceId != null ||
            mqttHost != null ||
            mqttPort != null ||
            mqttUsername != null ||
            mqttUseTls != null ||
            bluetoothAddress != null ||
            bluetoothName != null ||
            bluetoothChannel != null ||
            transportMode != null
    }
}

private fun parseBoolFlag(raw: String?): Boolean? {
    return when (raw?.trim()?.lowercase()) {
        "1", "true", "yes" -> true
        "0", "false", "no" -> false
        else -> null
    }
}

private fun parseQueryParams(rawQuery: String?): Map<String, String> {
    if (rawQuery.isNullOrBlank()) {
        return emptyMap()
    }
    val params = mutableMapOf<String, String>()
    for (pair in rawQuery.split("&")) {
        if (pair.isEmpty()) continue
        val idx = pair.indexOf('=')
        if (idx <= 0) continue
        val key = URLDecoder.decode(pair.substring(0, idx), Charsets.UTF_8.name())
        val value = URLDecoder.decode(pair.substring(idx + 1), Charsets.UTF_8.name())
        params[key] = value
    }
    return params
}

private fun parseProvisioningUri(raw: String): ProvisioningConfig? {
    val uri = try {
        URI(raw)
    } catch (_: Exception) {
        return null
    }
    if (!"nuki-sesami".equals(uri.scheme, ignoreCase = true) ||
        !"configure".equals(uri.host, ignoreCase = true)
    ) {
        return null
    }

    val params = parseQueryParams(uri.rawQuery)
    val deviceId = params["device"]?.trim()?.takeIf { isValidNukiDeviceIDArg(it) }
    val mqttHost = params["host"]?.trim()?.takeIf { isValidMqttHostnameArg(it) }
    val mqttPort = parseMqttPortArg(params["port"]?.trim()?.toIntOrNull())
    val mqttUsername = params["user"]?.trim()?.takeIf { it.isNotEmpty() }
    val mqttUseTls = parseBoolFlag(params["tls"])
    val btAddr = params["bt_addr"]?.trim()?.uppercase()?.takeIf { MAC_ADDR_REGEX.matches(it) }
    val btName = params["bt_name"]?.trim()?.takeIf { it.isNotEmpty() }
    val btChannel = parseBluetoothChannelArg(params["bt_ch"]?.trim()?.toIntOrNull())
    val transportMode = params["transport"]?.let { TransportMode.fromPrefValue(it) }

    val cfg = ProvisioningConfig(
        deviceId = deviceId,
        mqttHost = mqttHost,
        mqttPort = mqttPort,
        mqttUsername = mqttUsername,
        mqttUseTls = mqttUseTls,
        bluetoothAddress = btAddr,
        bluetoothName = btName,
        bluetoothChannel = btChannel,
        transportMode = transportMode
    )
    return cfg.takeIf { it.hasAnyField() }
}

private fun JsonObject.optString(key: String): String? {
    val elem = get(key) ?: return null
    return if (elem.isJsonPrimitive) elem.asString.trim().takeIf { it.isNotEmpty() } else null
}

private fun JsonObject.optInt(key: String): Int? {
    val elem = get(key) ?: return null
    return if (elem.isJsonPrimitive) {
        try {
            elem.asInt
        } catch (_: Exception) {
            elem.asString.trim().toIntOrNull()
        }
    } else {
        null
    }
}

private fun JsonObject.optBoolean(key: String): Boolean? {
    val elem = get(key) ?: return null
    if (!elem.isJsonPrimitive) return null
    val prim = elem.asJsonPrimitive
    return if (prim.isBoolean) prim.asBoolean else parseBoolFlag(prim.asString)
}

private fun parseProvisioningJson(raw: String): ProvisioningConfig? {
    val root = try {
        val parsed = JsonParser.parseString(raw)
        if (parsed.isJsonObject) parsed.asJsonObject else return null
    } catch (_: Exception) {
        return null
    }

    val mqtt = root.get("mqtt")?.takeIf { it.isJsonObject }?.asJsonObject
    val bt = root.get("bluetooth")?.takeIf { it.isJsonObject }?.asJsonObject

    val deviceId = root.optString("device")?.takeIf { isValidNukiDeviceIDArg(it) }
    val transportMode = root.optString("transport")?.let { TransportMode.fromPrefValue(it) }
    val mqttHost = mqtt?.optString("host")?.takeIf { isValidMqttHostnameArg(it) }
    val mqttPort = parseMqttPortArg(mqtt?.optInt("port"))
    val mqttUsername = mqtt?.optString("username")
    val mqttUseTls = mqtt?.optBoolean("tls")
    val btAddr = bt?.optString("address")?.uppercase()?.takeIf { MAC_ADDR_REGEX.matches(it) }
    val btName = bt?.optString("name")
    val btChannel = parseBluetoothChannelArg(bt?.optInt("channel"))

    val cfg = ProvisioningConfig(
        deviceId = deviceId,
        mqttHost = mqttHost,
        mqttPort = mqttPort,
        mqttUsername = mqttUsername,
        mqttUseTls = mqttUseTls,
        bluetoothAddress = btAddr,
        bluetoothName = btName,
        bluetoothChannel = btChannel,
        transportMode = transportMode
    )
    return cfg.takeIf { it.hasAnyField() }
}

/**
 * Parses either a `nuki-sesami://configure?...` deep link or a JSON payload produced by
 * `nuki-sesami-admin export-config`. Passwords are never imported from provisioning payloads.
 */
fun parseProvisioningInput(raw: String): ProvisioningConfig? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
        return null
    }
    return if (trimmed.startsWith("{")) {
        parseProvisioningJson(trimmed)
    } else {
        parseProvisioningUri(trimmed)
    }
}

fun applyProvisioningConfig(config: ProvisioningConfig, preferences: UserPreferences) {
    config.deviceId?.let { preferences.save(R.string.preferences_key_nuki_device_id, it) }
    config.mqttHost?.let { preferences.save(R.string.preferences_key_mqtt_hostname, it) }
    config.mqttPort?.let { preferences.save(R.string.preferences_key_mqtt_port, it) }
    config.mqttUsername?.let { preferences.save(R.string.preferences_key_mqtt_username, it) }
    config.mqttUseTls?.let { preferences.save(R.string.preferences_key_mqtt_use_tls, it) }
    config.bluetoothAddress?.let {
        preferences.save(R.string.preferences_key_bluetooth_address, it)
        if (config.bluetoothName == null) {
            preferences.save(R.string.preferences_key_bluetooth_device, it)
        }
    }
    config.bluetoothName?.let { preferences.save(R.string.preferences_key_bluetooth_device, it) }
    config.bluetoothChannel?.let { preferences.save(R.string.preferences_key_bluetooth_channel, it) }
    config.transportMode?.let { TransportMode.save(preferences, it) }
}

fun isAppConfigured(preferences: UserPreferences): Boolean {
    if (preferences.load(R.string.preferences_key_simulation_mode, false)) {
        return true
    }
    val deviceId = preferences.load(R.string.preferences_key_nuki_device_id, NUKI_SESAMI_DEFAULT_DEVICE_ID)
    if (deviceId.isBlank()) {
        return false
    }
    val mqttHost = preferences.load(R.string.preferences_key_mqtt_hostname, NUKI_SESAMI_DEFAULT_MQTT_HOSTNAME)
    val btAddress = preferences.load(R.string.preferences_key_bluetooth_address, NUKI_SESAMI_DEFAULT_BLUETOOTH_ADDRESS)
    return when (TransportMode.load(preferences)) {
        TransportMode.Mqtt -> mqttHost.isNotBlank()
        TransportMode.Bluetooth -> btAddress.isNotBlank()
        TransportMode.Auto -> mqttHost.isNotBlank() || btAddress.isNotBlank()
    }
}
