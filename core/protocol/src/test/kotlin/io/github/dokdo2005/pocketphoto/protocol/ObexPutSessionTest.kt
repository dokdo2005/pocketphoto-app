package io.github.dokdo2005.pocketphoto.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class ObexPutSessionTest {
    @Test fun singlePacketPutEncodesObjectHeadersAndExactBytes() {
        val bytes = "small jpeg payload".toByteArray()
        val connection = FakeConnection(connectReply(512) + response(ObexProtocol.SUCCESS) + response(ObexProtocol.SUCCESS))
        val result = ObexPutSession(localMaxPacketSize = 512).send(connection, ByteArrayInputStream(bytes), bytes.size.toLong(), "photo.jpg", "image/jpeg")
        val packets = parsePackets(connection.written.toByteArray())
        assertEquals(listOf(ObexProtocol.CONNECT, ObexProtocol.PUT_FINAL, ObexProtocol.DISCONNECT), packets.map { it.first })
        assertEquals(ObexProtocol.SUCCESS, result.finalResponseCode)
        assertEquals(bytes.size.toLong(), result.bytesSent)
        assertEquals(bytes.toList(), extractBody(packets[1].second).toList())
        val headers = ObexPacketCodec.parseHeaders(packets[1].second)
        assertTrue(headers.any { it.id == ObexProtocol.HEADER_NAME })
        assertTrue(headers.any { it.id == ObexProtocol.HEADER_TYPE })
        assertTrue(headers.any { it.id == ObexProtocol.HEADER_LENGTH })
        assertTrue(connection.closed)
    }

    @Test fun multiPacketPutWaitsForContinueAndDoesNotExceedNegotiatedLimit() {
        val bytes = ByteArray(500) { (it * 31).toByte() }
        val replies = connectReply(255) + response(ObexProtocol.CONTINUE) + response(ObexProtocol.CONTINUE) + response(ObexProtocol.SUCCESS) + response(ObexProtocol.SUCCESS)
        val connection = FakeConnection(replies)
        val progress = mutableListOf<Long>()
        val result = ObexPutSession(localMaxPacketSize = 255).send(connection, ByteArrayInputStream(bytes), bytes.size.toLong(), "照片.jpg", "image/jpeg", onProgress = { sent, _ -> progress += sent })
        val packets = parsePackets(connection.written.toByteArray())
        val putPackets = packets.filter { it.first == ObexProtocol.PUT || it.first == ObexProtocol.PUT_FINAL }
        assertTrue(putPackets.size > 1)
        assertTrue(putPackets.all { it.second.size <= 255 })
        val recovered = putPackets.flatMap { extractBody(it.second).toList() }
        assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).toList(), MessageDigest.getInstance("SHA-256").digest(recovered.toByteArray()).toList())
        assertEquals(bytes.size.toLong(), result.bytesSent)
        assertEquals(bytes.size.toLong(), progress.last())
        assertEquals(ObexProtocol.PUT_FINAL, putPackets.last().first)
    }

    @Test fun rejectsWrongDeclaredLengthBeforeFinalPacketAndCloses() {
        val connection = FakeConnection(connectReply(255) + response(ObexProtocol.CONTINUE) + response(ObexProtocol.SUCCESS))
        try {
            ObexPutSession().send(connection, ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2, "x.jpg", "image/jpeg")
            fail("expected length mismatch")
        } catch (expected: ProtocolException) {
            assertTrue(expected.message!!.contains("more bytes"))
        }
        assertTrue(connection.closed)
        assertFalse(parsePackets(connection.written.toByteArray()).any { it.first == ObexProtocol.PUT_FINAL })
    }

    @Test fun lostResponseAfterPutIsOutcomeUnknownAndNeverRetransmitted() {
        val connection = FakeConnection(connectReply(255))
        try {
            ObexPutSession().send(connection, ByteArrayInputStream(byteArrayOf(1, 2, 3)), 3, "x.jpg", "image/jpeg")
            fail("expected unknown outcome")
        } catch (expected: ObexPutSession.TransferOutcomeUnknownException) {
            assertTrue(expected.message!!.contains("unknown"))
        }
        assertEquals(1, parsePackets(connection.written.toByteArray()).count { it.first == ObexProtocol.PUT_FINAL })
        assertTrue(connection.closed)
    }

    @Test fun zeroLengthObjectStillUsesFinalPut() {
        val connection = FakeConnection(connectReply(255) + response(ObexProtocol.SUCCESS) + response(ObexProtocol.SUCCESS))
        val result = ObexPutSession().send(connection, ByteArrayInputStream(byteArrayOf()), 0, "empty", "application/octet-stream")
        val packets = parsePackets(connection.written.toByteArray())
        assertEquals(ObexProtocol.PUT_FINAL, packets[1].first)
        assertEquals(0, extractBody(packets[1].second).size)
        assertEquals(0L, result.bytesSent)
    }

    private class FakeConnection(replies: ByteArray) : ByteConnection {
        val written = ByteArrayOutputStream()
        var closed = false
        override val isConnected = true
        override val input: InputStream = ByteArrayInputStream(replies)
        override val output: OutputStream = written
        override fun close() { closed = true }
    }

    private fun connectReply(max: Int): ByteArray = byteArrayOf(0xA0.toByte(), 0, 7, 0x10, 0, (max ushr 8).toByte(), max.toByte())
    private fun response(code: Int) = byteArrayOf(code.toByte(), 0, 3)

    private fun parsePackets(bytes: ByteArray): List<Pair<Int, ByteArray>> {
        val packets = mutableListOf<Pair<Int, ByteArray>>()
        var offset = 0
        while (offset < bytes.size) {
            val length = ((bytes[offset + 1].toInt() and 255) shl 8) or (bytes[offset + 2].toInt() and 255)
            packets += (bytes[offset].toInt() and 255) to bytes.copyOfRange(offset, offset + length)
            offset += length
        }
        return packets
    }

    private fun extractBody(packet: ByteArray): ByteArray = ObexPacketCodec.parseHeaders(packet).filterIsInstance<ObexProtocol.Header.Bytes>()
        .filter { it.id == ObexProtocol.BODY || it.id == ObexProtocol.END_OF_BODY }
        .flatMap { it.value.toList() }.toByteArray()
}
