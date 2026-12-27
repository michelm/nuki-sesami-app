package com.example.nuki_sesami_app

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.nuki_sesami_app.connections.BluetoothService
import com.example.nuki_sesami_app.connections.BluetoothTransport
import com.example.nuki_sesami_app.errors.BluetoothServiceError
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BluetoothServiceIoTest {
    private class FakeBluetoothTransport(
        private val onConnect: () -> Unit = {},
        private val throwOnClose: Boolean = false
    ) : BluetoothTransport {
        val remoteWriter = PipedOutputStream()
        private val pipeIn = PipedInputStream(remoteWriter)
        val written = ByteArrayOutputStream()
        val writeLatch = CountDownLatch(1)
        val closeLatch = CountDownLatch(1)
        val lastWriteThread = AtomicReference<String?>(null)
        val closeCount = AtomicInteger(0)

        @Volatile
        private var connectedFlag = false

        override val isConnected: Boolean
            get() = connectedFlag

        override val inputStream: InputStream
            get() = pipeIn

        override val outputStream: OutputStream = object : OutputStream() {
            override fun write(b: Int) {
                lastWriteThread.set(Thread.currentThread().name)
                written.write(b)
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                lastWriteThread.set(Thread.currentThread().name)
                written.write(b, off, len)
                writeLatch.countDown()
            }
        }

        override fun connect() {
            onConnect()
            connectedFlag = true
        }

        override fun close() {
            connectedFlag = false
            closeCount.incrementAndGet()
            closeLatch.countDown()
            try {
                pipeIn.close()
            } catch (_: IOException) {
            }
            if (throwOnClose) {
                throw IOException("close failed")
            }
        }
    }

    private fun statusFrame(version: String, doorState: Int): String {
        return """{"jsonrpc":"2.0","method":"status","params":{"nuki":{"lock":1,"doorsensor":2},""" +
            """"door":{"state":$doorState,"mode":0},"relay":{"openclose":true,"openhold":false,""" +
            """"opendoor":false},"version":"$version"}}""" + "\n"
    }

    @Test
    fun streamsMultipleUtf8StatusFramesAndDetectsRemoteEof() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val transport = FakeBluetoothTransport()
        val connectedLatch = CountDownLatch(1)
        val secondFrameLatch = CountDownLatch(1)
        val disconnectedLatch = CountDownLatch(1)
        val received = mutableMapOf<String, String>()

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            transportFactory = { transport }
        )

        try {
            service.connected.subscribe { isConnected ->
                if (isConnected) {
                    connectedLatch.countDown()
                } else if (connectedLatch.count == 0L) {
                    disconnectedLatch.countDown()
                }
            }
            service.subscribe { topic, msg ->
                synchronized(received) {
                    received[topic] = msg
                    if (received["sesami/3807B7EC/version"] == "3.1.0-β" &&
                        topic == "sesami/3807B7EC/relay/openclose"
                    ) {
                        secondFrameLatch.countDown()
                    }
                }
            }

            service.start()
            assertTrue("Timed out waiting for connect", connectedLatch.await(5, TimeUnit.SECONDS))

            val payload = statusFrame("3.0.1", 0) + statusFrame("3.1.0-β", 2)
            transport.remoteWriter.write(payload.toByteArray(Charsets.UTF_8))
            transport.remoteWriter.flush()

            assertTrue("Timed out waiting for UTF-8 status frame", secondFrameLatch.await(5, TimeUnit.SECONDS))
            synchronized(received) {
                assertEquals("3.1.0-β", received["sesami/3807B7EC/version"])
                assertEquals("2", received["sesami/3807B7EC/state"])
                assertEquals("1", received["sesami/3807B7EC/relay/openclose"])
            }

            // Simulate remote peer closing RFCOMM socket (EOF)
            transport.remoteWriter.close()
            assertTrue("Timed out detecting remote EOF", disconnectedLatch.await(5, TimeUnit.SECONDS))
            assertFalse(service.connected.value)
            assertTrue(service.error.value.contains("remote"))
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun ignoresMalformedNullPartialAndNonStatusFramesWithoutCrashingReader() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val transport = FakeBluetoothTransport()
        val connectedLatch = CountDownLatch(1)
        val validFrameLatch = CountDownLatch(1)
        val latestVersion = AtomicReference("")

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            transportFactory = { transport }
        )

        try {
            service.connected.subscribe { if (it) connectedLatch.countDown() }
            service.subscribe { topic, msg ->
                if (topic == "sesami/3807B7EC/version") {
                    latestVersion.set(msg)
                    validFrameLatch.countDown()
                }
            }

            service.start()
            assertTrue(connectedLatch.await(5, TimeUnit.SECONDS))

            val badThenGood = listOf(
                "{not-valid-json",
                "null",
                "{}",
                """{"jsonrpc":"2.0","method":"unknown"}""",
                """{"jsonrpc":"2.0","method":"status","params":{}}""",
                """{"jsonrpc":"2.0","method":"status","params":{"door":{"state":0,"mode":0}}}"""
            ).joinToString("\n", postfix = "\n") + statusFrame("3.2.0", 0)

            transport.remoteWriter.write(badThenGood.toByteArray(Charsets.UTF_8))
            transport.remoteWriter.flush()

            assertTrue("Reader stopped after malformed frames", validFrameLatch.await(5, TimeUnit.SECONDS))
            assertEquals("3.2.0", latestVersion.get())
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun publishWritesJsonRpcOffCallerThreadAndIgnoresInvalidInputs() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val transport = FakeBluetoothTransport()
        val connectedLatch = CountDownLatch(1)

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            transportFactory = { transport }
        )

        try {
            service.connected.subscribe { if (it) connectedLatch.countDown() }
            service.start()
            assertTrue(connectedLatch.await(5, TimeUnit.SECONDS))

            val callerThread = Thread.currentThread().name
            service.publish("sesami/3807B7EC/other", "2")
            service.publish("sesami/3807B7EC/request/state", "not-a-number")
            service.publish("sesami/3807B7EC/request/state", "3")

            assertTrue("Timed out waiting for async write", transport.writeLatch.await(5, TimeUnit.SECONDS))
            assertNotEquals(callerThread, transport.lastWriteThread.get())

            val writtenText = transport.written.toString(Charsets.UTF_8)
            assertTrue(writtenText.endsWith("\n"))
            val parsed = JsonParser.parseString(writtenText.trim()).asJsonObject
            assertEquals("2.0", parsed["jsonrpc"].asString)
            assertEquals("set", parsed["method"].asString)
            assertEquals(3, parsed.getAsJsonObject("params")["door_request_state"].asInt)
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun emptyDeviceNameDoesNotFalselyMatchBondedDevice() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        val adapter = (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val device = adapter.getRemoteDevice("AA:BB:CC:DD:EE:FF")
        Shadows.shadowOf(device).setName("")
        Shadows.shadowOf(adapter).setBondedDevices(setOf(device))

        val error = assertThrows(BluetoothServiceError::class.java) {
            BluetoothService(
                context = app,
                adapter = adapter,
                coroutineScope = null,
                nukiDeviceID = "3807B7EC",
                address = "11:22:33:44:55:66",
                name = ""
            )
        }

        assertTrue(error.message.orEmpty().contains("not found"))
    }

    @Test
    fun closeSwallowsTransportIoExceptionAndConnectTimeoutSetsError() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val releaseConnect = CountDownLatch(1)
        val timeoutErrorLatch = CountDownLatch(1)

        val transport = FakeBluetoothTransport(
            onConnect = {
                releaseConnect.await(5, TimeUnit.SECONDS)
                throw IOException("socket closed on timeout")
            },
            throwOnClose = true
        )

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            connectTimeoutMs = 50L,
            transportFactory = { transport }
        )

        try {
            service.error.subscribe { err ->
                if (err.contains("Connect timeout")) {
                    releaseConnect.countDown()
                    timeoutErrorLatch.countDown()
                }
            }

            service.start()
            assertTrue("Timed out waiting for transport close", transport.closeLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Timed out waiting for connect timeout", timeoutErrorLatch.await(5, TimeUnit.SECONDS))
            assertTrue(transport.closeCount.get() >= 1)

            // close() must not throw even when transport.close() throws IOException
            service.close()
            assertFalse(service.connected.value)
            assertEquals("", service.error.value)
        } finally {
            releaseConnect.countDown()
            scope.cancel()
        }
    }

    @Test
    fun disconnectsWhenNoStatusReceivedWithinTimeout() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val transport = FakeBluetoothTransport()
        val connectedLatch = CountDownLatch(1)
        val disconnectedLatch = CountDownLatch(1)

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            statusTimeoutMs = 150L,
            transportFactory = { transport }
        )

        try {
            service.connected.subscribe { isConnected ->
                if (isConnected) {
                    connectedLatch.countDown()
                } else if (connectedLatch.count == 0L) {
                    disconnectedLatch.countDown()
                }
            }

            service.start()
            assertTrue("Timed out waiting for connect", connectedLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Timed out waiting for status timeout disconnect", disconnectedLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Timed out waiting for transport close", transport.closeLatch.await(5, TimeUnit.SECONDS))
            assertFalse(service.connected.value)
            assertTrue(service.error.value.contains("status timeout", ignoreCase = true))
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun staysConnectedWhilePeriodicStatusFramesArriveThenDisconnectsWhenStale() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val transport = FakeBluetoothTransport()
        val connectedLatch = CountDownLatch(1)
        val disconnectedLatch = CountDownLatch(1)

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            statusTimeoutMs = 250L,
            transportFactory = { transport }
        )

        try {
            service.connected.subscribe { isConnected ->
                if (isConnected) {
                    connectedLatch.countDown()
                } else if (connectedLatch.count == 0L) {
                    disconnectedLatch.countDown()
                }
            }

            service.start()
            assertTrue("Timed out waiting for connect", connectedLatch.await(5, TimeUnit.SECONDS))

            // Keep sending valid status frames faster than statusTimeoutMs for >350ms total
            repeat(5) {
                Thread.sleep(80L)
                transport.remoteWriter.write(statusFrame("3.2.0", 0).toByteArray(Charsets.UTF_8))
                transport.remoteWriter.flush()
            }

            assertTrue("Connection dropped despite periodic status frames", service.connected.value)
            assertEquals("", service.error.value)

            // Stop sending status frames and verify stale timeout triggers disconnect
            assertTrue("Timed out waiting for stale disconnect", disconnectedLatch.await(5, TimeUnit.SECONDS))
            assertFalse(service.connected.value)
            assertTrue(service.error.value.contains("status timeout", ignoreCase = true))
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun autoReconnectsWithBackoffAfterTransientConnectFailure() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val attempts = AtomicInteger(0)
        val connectedLatch = CountDownLatch(1)
        val versionLatch = CountDownLatch(1)
        val latestVersion = AtomicReference("")
        lateinit var secondTransport: FakeBluetoothTransport

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            autoReconnect = true,
            reconnectBaseDelayMs = 20L,
            reconnectMaxDelayMs = 80L,
            transportFactory = {
                val n = attempts.incrementAndGet()
                if (n == 1) {
                    FakeBluetoothTransport(onConnect = { throw IOException("transient link error") })
                } else {
                    FakeBluetoothTransport().also { secondTransport = it }
                }
            }
        )

        try {
            service.connected.subscribe { if (it) connectedLatch.countDown() }
            service.subscribe { topic, msg ->
                if (topic == "sesami/3807B7EC/version") {
                    latestVersion.set(msg)
                    versionLatch.countDown()
                }
            }

            service.start()
            assertTrue("Timed out waiting for reconnect on attempt 2", connectedLatch.await(5, TimeUnit.SECONDS))
            assertEquals(2, attempts.get())
            assertEquals("", service.error.value)

            secondTransport.remoteWriter.write(statusFrame("3.1.0", 0).toByteArray(Charsets.UTF_8))
            secondTransport.remoteWriter.flush()

            assertTrue("Timed out waiting for status frame after reconnect", versionLatch.await(5, TimeUnit.SECONDS))
            assertEquals("3.1.0", latestVersion.get())
        } finally {
            service.close()
            scope.cancel()
        }
    }

    @Test
    fun doesNotAutoReconnectOnSecurityException() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val attempts = AtomicInteger(0)
        val errorLatch = CountDownLatch(1)

        val service = BluetoothService(
            context = RuntimeEnvironment.getApplication(),
            adapter = null,
            coroutineScope = scope,
            nukiDeviceID = "3807B7EC",
            autoStart = false,
            ioDispatcher = Dispatchers.IO,
            autoReconnect = true,
            reconnectBaseDelayMs = 15L,
            reconnectMaxDelayMs = 60L,
            transportFactory = {
                attempts.incrementAndGet()
                FakeBluetoothTransport(onConnect = { throw SecurityException("missing BLUETOOTH_CONNECT") })
            }
        )

        try {
            service.error.subscribe { if (it.contains("BLUETOOTH_CONNECT")) errorLatch.countDown() }
            service.start()
            assertTrue(errorLatch.await(5, TimeUnit.SECONDS))
            Thread.sleep(60L)
            assertEquals(1, attempts.get())
        } finally {
            service.close()
            scope.cancel()
        }
    }
}
