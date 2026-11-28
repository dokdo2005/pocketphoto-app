package io.github.dokdo2005.pocketphoto.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticRunnerTest {
    @Test fun fakeTransportConnectionCheckClosesSocket() = runBlocking {
        val fake = FakeTransport()
        assertTrue(DiagnosticRunner(fake).connectionCheck("fake", "opp"))
        assertEquals(1, fake.connections.single().closeCount)
    }

    @Test fun fakeTransportRunsOnlyObexConnectAndDisconnect() = runBlocking {
        val fake = FakeTransport(
            ByteArrayInputStream(
                byteArrayOf(0xA0.toByte(), 0, 7, 0x10, 0, 0x10, 0) +
                    byteArrayOf(0xA0.toByte(), 0, 3),
            ),
        )
        val result = DiagnosticRunner(fake).obexConnectDisconnect("fake", "opp")
        assertEquals(4096, result.negotiatedMaxPacketSize)
        assertEquals(10, fake.connections.single().outputBytes.size)
        assertEquals(1, fake.connections.single().closeCount)
    }

    @Test fun sppDeviceInfoSendsExactlyOneQueryAndParsesOneBoundedResponse() = runBlocking {
        val response = ByteArray(32).also {
            it[0] = 0x55; it[1] = 0x55; it[2] = 1; it[4] = 3
            it[7] = 8; it[11] = 67; it[20] = 1; it[21] = 4; it[22] = 9
        }
        val fake = FakeTransport(ByteArrayInputStream(response))
        val parsed = DiagnosticRunner(fake).readDeviceInfo("fake", "spp")
        assertArrayEquals(SppDeviceInfoProtocol.deviceInfoRequest(), fake.connections.single().outputBytes)
        assertEquals(1, fake.openCount)
        assertEquals(67, parsed.deviceInfo.batteryRaw)
        assertEquals("1.4.9", parsed.deviceInfo.firmwareVersion)
        assertEquals(1, fake.connections.single().closeCount)
    }

    @Test fun partialSppFrameIsNotParsedAndRawPartialIsReturnedInError() = runBlocking {
        val partial = ByteArray(12).also { it[0] = 0x55; it[1] = 0x55; it[2] = 1 }
        val fake = FakeTransport(EOFInputStream(partial))
        val thrown = runCatching { DiagnosticRunner(fake).readDeviceInfo("fake", "spp") }.exceptionOrNull()
        assertTrue(thrown is IncompleteSppResponseException)
        assertArrayEquals(partial, (thrown as IncompleteSppResponseException).rawResponse)
        assertEquals(1, fake.openCount)
    }

    @Test fun oppThenSppFailureKeepsOppResultAndClosesIt() = runBlocking {
        val fake = FakeTransport(failOnOpenNumber = 2)
        val result = DiagnosticRunner(fake).oppThenSppConnectionCheck("fake", "opp", "spp")
        assertTrue(result.oppConnected)
        assertFalse(result.sppConnected)
        assertTrue(result.sppFailure.orEmpty().contains("fake failure"))
        assertEquals(1, fake.connections.single().closeCount)
    }

    @Test fun cancellationDuringSecondConnectClosesTheFirstSocketAndPropagates() = runBlocking {
        val fake = FakeTransport(cancelOnOpenNumber = 2)
        val failure = runCatching {
            DiagnosticRunner(fake).oppThenSppConnectionCheck("fake", "opp", "spp")
        }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals(1, fake.connections.single().closeCount)
    }

    @Test fun cancellingBlockedReadClosesSocket() = runBlocking {
        val connection = BlockingConnection()
        val transport = object : RfcommTransport {
            override suspend fun open(peerId: String, serviceUuid: String, connectTimeoutMs: Long) = connection
        }
        val job = launch(Dispatchers.Default) { runCatching { DiagnosticRunner(transport).readDeviceInfo("fake", "spp") } }
        assertTrue(connection.readStarted.await(1, TimeUnit.SECONDS))
        job.cancelAndJoin()
        assertTrue(connection.closed.await(1, TimeUnit.SECONDS))
    }

    @Test fun obexOverallReadDeadlineClosesSocket() = runBlocking {
        val connection = BlockingConnection()
        val transport = object : RfcommTransport {
            override suspend fun open(peerId: String, serviceUuid: String, connectTimeoutMs: Long) = connection
        }
        val failure = runCatching {
            DiagnosticRunner(transport).obexConnectDisconnect("fake", "opp")
        }.exceptionOrNull()
        assertTrue(failure is SocketTimeoutException)
        assertTrue(connection.closed.await(1, TimeUnit.SECONDS))
    }

    private class FakeTransport(
        private val input: InputStream = ByteArrayInputStream(ByteArray(0)),
        private val failOnOpenNumber: Int? = null,
        private val cancelOnOpenNumber: Int? = null,
    ) : RfcommTransport {
        val connections = mutableListOf<FakeConnection>()
        var openCount = 0
            private set
        override suspend fun open(peerId: String, serviceUuid: String, connectTimeoutMs: Long): ByteConnection {
            openCount++
            if (openCount == cancelOnOpenNumber) throw CancellationException("fake connect cancelled")
            if (openCount == failOnOpenNumber) error("fake failure on $serviceUuid")
            return FakeConnection(input).also { connections += it }
        }
    }

    private class FakeConnection(inputStream: InputStream) : ByteConnection {
        private val sink = ByteArrayOutputStream()
        override val input: InputStream = inputStream
        override val output: OutputStream = sink
        val outputBytes get() = sink.toByteArray()
        var closeCount = 0
            private set
        override val isConnected: Boolean get() = closeCount == 0
        override fun close() { closeCount++ }
    }

    private class EOFInputStream(bytes: ByteArray) : InputStream() {
        private val delegate = ByteArrayInputStream(bytes)
        private var ended = false
        override fun read(): Int = delegate.read()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (ended) throw EOFException()
            val count = delegate.read(buffer, offset, length)
            if (delegate.available() == 0) ended = true
            return count
        }
    }

    private class BlockingConnection : ByteConnection {
        val readStarted = CountDownLatch(1)
        val closed = CountDownLatch(1)
        override val isConnected: Boolean get() = closed.count > 0
        override val input: InputStream = object : InputStream() {
            override fun read(): Int = awaitClose()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = awaitClose()
            private fun awaitClose(): Int {
                readStarted.countDown()
                closed.await()
                throw IOException("fake socket closed")
            }
        }
        override val output: OutputStream = ByteArrayOutputStream()
        override fun close() { closed.countDown() }
    }
}
