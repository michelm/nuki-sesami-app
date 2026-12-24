package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.connections.DummyConnection
import com.example.nuki_sesami_app.state.DoorMode
import com.example.nuki_sesami_app.state.DoorRequestState
import com.example.nuki_sesami_app.state.DoorState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DummyConnectionTest {
    @Test
    fun simulatesConnectOpenHoldAndCloseLifecycle() = runTest {
        val devId = "3807B7EC"
        val received = mutableMapOf<String, String>()
        val conn = DummyConnection(this, devId)
        conn.subscribe { topic, msg -> received[topic] = msg }

        assertFalse(conn.connected.value)
        advanceTimeBy(3000)
        runCurrent()

        assertTrue(conn.connected.value)
        assertEquals("9.9.9", received["sesami/$devId/version"])
        assertEquals(DoorState.Closed.value.toString(), received["sesami/$devId/state"])

        conn.publish("sesami/$devId/request/state", DoorRequestState.OpenHold.value.toString())
        advanceTimeBy(7000)
        runCurrent()
        assertEquals(DoorState.OpenHold.value.toString(), received["sesami/$devId/state"])
        assertEquals(DoorMode.OpenHold.value.toString(), received["sesami/$devId/mode"])

        conn.publish("sesami/$devId/request/state", DoorRequestState.Close.value.toString())
        advanceTimeBy(4000)
        runCurrent()
        assertEquals(DoorState.Closed.value.toString(), received["sesami/$devId/state"])
        assertEquals(DoorMode.OpenClose.value.toString(), received["sesami/$devId/mode"])

        conn.close()
        assertFalse(conn.connected.value)
        assertEquals("", conn.error.value)
    }
}
