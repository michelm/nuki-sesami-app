package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.jsonrpc.DoorRequestMessage
import com.example.nuki_sesami_app.jsonrpc.DoorRequestParams
import com.example.nuki_sesami_app.jsonrpc.StatusMessage
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.state.DoorSensorState
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockAction
import com.example.nuki_sesami_app.state.LockState
import com.example.nuki_sesami_app.state.LockTrigger
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Verifies that nuki-sesami-app enum integer values and Bluetooth JSON-RPC 2.0 payloads
 * remain strictly compatible with nuki-sesami's canonical protocol_contract.json.
 */
class ProtocolContractTest {
    private val gson = Gson()

    private fun loadContract(): JsonObject {
        val stream = requireNotNull(
            javaClass.classLoader?.getResourceAsStream("protocol_contract.json")
        ) { "protocol_contract.json test resource missing" }
        return stream.bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
    }

    @Test
    fun enumsMatchCanonicalProtocolContract() {
        val enums = loadContract().getAsJsonObject("enums")

        val doorState = enums.getAsJsonObject("door_state")
        assertEquals(doorState["closed"].asInt, DoorState.Closed.value)
        assertEquals(doorState["opened"].asInt, DoorState.Opened.value)
        assertEquals(doorState["openhold"].asInt, DoorState.OpenHold.value)

        val doorMode = enums.getAsJsonObject("door_mode")
        assertEquals(doorMode["openclose"].asInt, DoorMode.OpenClose.value)
        assertEquals(doorMode["openhold"].asInt, DoorMode.OpenHold.value)

        val reqState = enums.getAsJsonObject("door_request_state")
        assertEquals(reqState["none"].asInt, DoorRequestState.None.value)
        assertEquals(reqState["close"].asInt, DoorRequestState.Close.value)
        assertEquals(reqState["open"].asInt, DoorRequestState.Open.value)
        assertEquals(reqState["openhold"].asInt, DoorRequestState.OpenHold.value)

        val lockState = enums.getAsJsonObject("nuki_lock_state")
        assertEquals(lockState["uncalibrated"].asInt, LockState.Uncalibrated.value)
        assertEquals(lockState["locked"].asInt, LockState.Locked.value)
        assertEquals(lockState["unlocking"].asInt, LockState.Unlocking.value)
        assertEquals(lockState["unlocked"].asInt, LockState.Unlocked.value)
        assertEquals(lockState["locking"].asInt, LockState.Locking.value)
        assertEquals(lockState["unlatched"].asInt, LockState.Unlatched.value)
        assertEquals(lockState["unlocked2"].asInt, LockState.Unlocked2.value)
        assertEquals(lockState["unlatching"].asInt, LockState.Unlatching.value)
        assertEquals(lockState["boot_run"].asInt, LockState.BootRun.value)
        assertEquals(lockState["motor_blocked"].asInt, LockState.MotorBlocked.value)
        assertEquals(lockState["undefined"].asInt, LockState.Undefined.value)

        val doorSensor = enums.getAsJsonObject("nuki_doorsensor_state")
        assertEquals(doorSensor["deactivated"].asInt, DoorSensorState.Deactivated.value)
        assertEquals(doorSensor["door_closed"].asInt, DoorSensorState.DoorClosed.value)
        assertEquals(doorSensor["door_opened"].asInt, DoorSensorState.DoorOpened.value)
        assertEquals(doorSensor["door_state_unknown"].asInt, DoorSensorState.DoorStateUnknown.value)
        assertEquals(doorSensor["calibrating"].asInt, DoorSensorState.Calibrating.value)
        assertEquals(doorSensor["uncalibrated"].asInt, DoorSensorState.Uncalibrated.value)
        assertEquals(doorSensor["tampered"].asInt, DoorSensorState.Tampered.value)
        assertEquals(doorSensor["unknown"].asInt, DoorSensorState.Unknown.value)

        val lockAction = enums.getAsJsonObject("nuki_lock_action")
        assertEquals(lockAction["unlock"].asInt, LockAction.Unlock.value)
        assertEquals(lockAction["lock"].asInt, LockAction.Lock.value)
        assertEquals(lockAction["unlatch"].asInt, LockAction.Unlatch.value)
        assertEquals(lockAction["lock_and_go1"].asInt, LockAction.LockAndGo1.value)
        assertEquals(lockAction["lock_and_go2"].asInt, LockAction.LockAndGo2.value)
        assertEquals(lockAction["full_lock"].asInt, LockAction.FullLock.value)
        assertEquals(lockAction["fob"].asInt, LockAction.Fob.value)
        assertEquals(lockAction["button"].asInt, LockAction.Button.value)

        val lockTrigger = enums.getAsJsonObject("nuki_lock_trigger")
        assertEquals(lockTrigger["system_bluetooth"].asInt, LockTrigger.SystemBluetooth.value)
        assertEquals(lockTrigger["reserved"].asInt, LockTrigger.Reserved.value)
        assertEquals(lockTrigger["button"].asInt, LockTrigger.Button.value)
        assertEquals(lockTrigger["automatic"].asInt, LockTrigger.Automatic.value)
        assertEquals(lockTrigger["autolock"].asInt, LockTrigger.AutoLock.value)
        assertEquals(lockTrigger["homekit"].asInt, LockTrigger.HomeKit.value)
        assertEquals(lockTrigger["mqtt"].asInt, LockTrigger.MQTT.value)
    }

    @Test
    fun bluetoothJsonRpcPayloadsMatchContract() {
        val contract = loadContract()
        assertEquals("1.1.0", contract["contract_version"].asString)
        val topics = contract.getAsJsonObject("mqtt_topics")
        assertEquals("sesami/{devid}/online", topics["sesami_online"].asString)
        assertEquals("nuki/{devid}/connected", topics["nuki_connected"].asString)
        assertEquals("nuki/{devid}/batteryChargeState", topics["nuki_battery_charge"].asString)
        assertEquals("nuki/{devid}/batteryCritical", topics["nuki_battery_critical"].asString)
        assertEquals("nuki/{devid}/batteryCharging", topics["nuki_battery_charging"].asString)

        val bt = contract.getAsJsonObject("bluetooth_jsonrpc")

        val statusJson = bt.getAsJsonObject("status_notification").toString()
        val parsed = gson.fromJson(statusJson, StatusMessage::class.java)
        assertNotNull(parsed)
        assertEquals("2.0", parsed.jsonrpc)
        assertEquals("status", parsed.method)
        assertEquals(LockState.Locked, LockState.from(parsed.params.nuki.lock))
        assertEquals(DoorSensorState.DoorClosed, DoorSensorState.from(parsed.params.nuki.doorsensor))
        assertEquals(true, parsed.params.nuki.connected)
        assertEquals(85, parsed.params.nuki.battery)
        assertEquals(false, parsed.params.nuki.batteryCritical)
        assertEquals(false, parsed.params.nuki.batteryCharging)
        assertEquals(true, parsed.params.online)
        assertEquals(DoorState.Closed, DoorState.from(parsed.params.door.state))
        assertEquals(DoorMode.OpenClose, DoorMode.from(parsed.params.door.mode))

        val expectedReq = bt.getAsJsonObject("set_request")
        val actualReq = JsonParser.parseString(
            gson.toJson(DoorRequestMessage(params = DoorRequestParams(state = DoorRequestState.Open.value)))
        ).asJsonObject
        assertEquals(expectedReq, actualReq)
    }
}
