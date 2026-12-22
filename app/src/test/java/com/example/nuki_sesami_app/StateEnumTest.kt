package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.state.DoorAction
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.state.DoorSensorState
import com.example.nuki_sesami_app.state.DoorState
import com.example.nuki_sesami_app.state.LockAction
import com.example.nuki_sesami_app.state.LockState
import com.example.nuki_sesami_app.state.LockTrigger
import org.junit.Assert.assertEquals
import org.junit.Test

class StateEnumTest {
    @Test
    fun doorStateParsesValidAndInvalidValues() {
        assertEquals(DoorState.Closed, DoorState.from(0))
        assertEquals(DoorState.Opened, DoorState.from(1))
        assertEquals(DoorState.OpenHold, DoorState.from(2))
        assertEquals(DoorState.Unknown, DoorState.from(255))
        assertEquals(DoorState.Unknown, DoorState.from(99))
        assertEquals(DoorState.OpenHold, DoorState.from("2"))
        assertEquals(DoorState.Unknown, DoorState.from("invalid"))
        assertEquals(DoorState.Unknown, DoorState.from(""))
    }

    @Test
    fun doorModeParsesValidAndInvalidValues() {
        assertEquals(DoorMode.OpenClose, DoorMode.from(0))
        assertEquals(DoorMode.OpenHold, DoorMode.from(1))
        assertEquals(DoorMode.Unknown, DoorMode.from(255))
        assertEquals(DoorMode.Unknown, DoorMode.from(42))
        assertEquals(DoorMode.OpenHold, DoorMode.from("1"))
        assertEquals(DoorMode.Unknown, DoorMode.from("not-a-mode"))
    }

    @Test
    fun doorRequestStateParsesValidAndInvalidValues() {
        assertEquals(DoorRequestState.None, DoorRequestState.from(0))
        assertEquals(DoorRequestState.Close, DoorRequestState.from(1))
        assertEquals(DoorRequestState.Open, DoorRequestState.from(2))
        assertEquals(DoorRequestState.OpenHold, DoorRequestState.from(3))
        assertEquals(DoorRequestState.None, DoorRequestState.from(99))
        assertEquals(DoorRequestState.Open, DoorRequestState.from("2"))
        assertEquals(DoorRequestState.None, DoorRequestState.from("bad"))
    }

    @Test
    fun doorActionParsesValidAndInvalidValues() {
        assertEquals(DoorAction.None, DoorAction.from(0))
        assertEquals(DoorAction.Open, DoorAction.from(1))
        assertEquals(DoorAction.Close, DoorAction.from(2))
        assertEquals(DoorAction.None, DoorAction.from(42))
        assertEquals(DoorAction.Close, DoorAction.from("2"))
        assertEquals(DoorAction.None, DoorAction.from("bad"))
    }

    @Test
    fun doorSensorStateParsesValidAndInvalidValues() {
        assertEquals(DoorSensorState.Deactivated, DoorSensorState.from(1))
        assertEquals(DoorSensorState.DoorClosed, DoorSensorState.from(2))
        assertEquals(DoorSensorState.DoorOpened, DoorSensorState.from(3))
        assertEquals(DoorSensorState.DoorStateUnknown, DoorSensorState.from(4))
        assertEquals(DoorSensorState.Calibrating, DoorSensorState.from(5))
        assertEquals(DoorSensorState.Uncalibrated, DoorSensorState.from(16))
        assertEquals(DoorSensorState.Tampered, DoorSensorState.from(240))
        assertEquals(DoorSensorState.Unknown, DoorSensorState.from(255))
        assertEquals(DoorSensorState.Unknown, DoorSensorState.from("invalid"))
    }

    @Test
    fun lockStateParsesValidAndInvalidValues() {
        assertEquals(LockState.Uncalibrated, LockState.from(0))
        assertEquals(LockState.Locked, LockState.from(1))
        assertEquals(LockState.Unlocking, LockState.from(2))
        assertEquals(LockState.Unlocked, LockState.from(3))
        assertEquals(LockState.Locking, LockState.from(4))
        assertEquals(LockState.Unlatched, LockState.from(5))
        assertEquals(LockState.Unlocked2, LockState.from(6))
        assertEquals(LockState.Unlatching, LockState.from(7))
        assertEquals(LockState.BootRun, LockState.from(253))
        assertEquals(LockState.MotorBlocked, LockState.from(254))
        assertEquals(LockState.Undefined, LockState.from(255))
        assertEquals(LockState.Undefined, LockState.from("invalid"))
    }

    @Test
    fun lockActionParsesValidAndInvalidValues() {
        assertEquals(LockAction.Unlock, LockAction.from(1))
        assertEquals(LockAction.Lock, LockAction.from(2))
        assertEquals(LockAction.Unlatch, LockAction.from(3))
        assertEquals(LockAction.LockAndGo1, LockAction.from(4))
        assertEquals(LockAction.LockAndGo2, LockAction.from(5))
        assertEquals(LockAction.FullLock, LockAction.from(6))
        assertEquals(LockAction.Fob, LockAction.from(80))
        assertEquals(LockAction.Button, LockAction.from(90))
        assertEquals(LockAction.None, LockAction.from(255))
        assertEquals(LockAction.None, LockAction.from("invalid"))
    }

    @Test
    fun lockTriggerParsesValidAndInvalidValues() {
        assertEquals(LockTrigger.SystemBluetooth, LockTrigger.from(0))
        assertEquals(LockTrigger.Reserved, LockTrigger.from(1))
        assertEquals(LockTrigger.Button, LockTrigger.from(2))
        assertEquals(LockTrigger.Automatic, LockTrigger.from(3))
        assertEquals(LockTrigger.AutoLock, LockTrigger.from(6))
        assertEquals(LockTrigger.HomeKit, LockTrigger.from(171))
        assertEquals(LockTrigger.MQTT, LockTrigger.from(172))
        assertEquals(LockTrigger.Undefined, LockTrigger.from(255))
        assertEquals(LockTrigger.Undefined, LockTrigger.from("invalid"))
    }
}
