package com.example.nuki_sesami_app.jsonrpc

import com.google.gson.annotations.SerializedName

data class NukiStatus(
    var lock: Int,
    var doorsensor: Int,
    var connected: Boolean? = null,
    var battery: Int? = null,
    @SerializedName("battery_critical")
    var batteryCritical: Boolean? = null,
    @SerializedName("battery_charging")
    var batteryCharging: Boolean? = null
)
