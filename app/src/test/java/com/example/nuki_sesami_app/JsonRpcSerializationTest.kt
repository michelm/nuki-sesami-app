package com.example.nuki_sesami_app

import com.example.nuki_sesami_app.jsonrpc.DoorRequestMessage
import com.example.nuki_sesami_app.jsonrpc.DoorRequestParams
import com.example.nuki_sesami_app.jsonrpc.StatusMessage
import com.example.nuki_sesami_app.state.DoorRequestState
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonRpcSerializationTest {
    private val gson = Gson()

    @Test
    fun serializesDoorRequestMessageAsExpectedJsonRpc() {
        val request = DoorRequestMessage(
            params = DoorRequestParams(state = DoorRequestState.OpenHold.value)
        )
        val json = gson.toJson(request)
        val root = JsonParser.parseString(json).asJsonObject

        assertEquals("2.0", root.get("jsonrpc").asString)
        assertEquals("set", root.get("method").asString)
        assertEquals(3, root.getAsJsonObject("params").get("door_request_state").asInt)
    }

    @Test
    fun deserializesStatusNotificationFromNukiSesamiBluez() {
        val payload =
            """
            {
              "jsonrpc": "2.0",
              "method": "status",
              "params": {
                "nuki": {"lock": 1, "doorsensor": 2},
                "door": {"state": 0, "mode": 0},
                "relay": {"openclose": true, "openhold": false, "opendoor": false},
                "version": "3.0.1"
              }
            }
            """.trimIndent()

        val msg = gson.fromJson(payload, StatusMessage::class.java)
        assertEquals("2.0", msg.jsonrpc)
        assertEquals("status", msg.method)
        assertEquals(1, msg.params.nuki.lock)
        assertEquals(2, msg.params.nuki.doorsensor)
        assertEquals(0, msg.params.door.state)
        assertEquals(0, msg.params.door.mode)
        assertTrue(msg.params.relay.openclose)
        assertFalse(msg.params.relay.openhold)
        assertFalse(msg.params.relay.opendoor)
        assertEquals("3.0.1", msg.params.version)
    }

    @Test
    fun rejectsMalformedJsonRpcFrame() {
        assertThrows(JsonSyntaxException::class.java) {
            gson.fromJson("{not-valid-json", StatusMessage::class.java)
        }
    }
}
