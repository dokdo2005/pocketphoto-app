package io.github.dokdo2005.pocketphoto.protocol

import java.io.EOFException
import java.io.InputStream
import java.nio.charset.StandardCharsets

object ObexProtocol {
    const val CONNECT: Int = 0x80
    const val DISCONNECT: Int = 0x81
    const val SUCCESS: Int = 0xA0
    const val HEADER_CONNECTION_ID: Int = 0xCB
    const val PUT: Int = 0x02
    const val PUT_FINAL: Int = 0x82
    const val CONTINUE: Int = 0x90
    const val BODY: Int = 0x48
    const val END_OF_BODY: Int = 0x49
    const val HEADER_NAME: Int = 0x01
    const val HEADER_TYPE: Int = 0x42
    const val HEADER_LENGTH: Int = 0xC3
    const val DEFAULT_MAX_PACKET_SIZE: Int = 0x1000
    const val ABSOLUTE_PACKET_LIMIT: Int = 0xFFFF

    data class Packet(val code: Int, val bytes: ByteArray) {
        fun headers(offset: Int = 3): List<Header> = ObexPacketCodec.parseHeaders(bytes, offset)
    }

    sealed interface Header {
        val id: Int
        data class Bytes(override val id: Int, val value: ByteArray) : Header
        data class Quantity8(override val id: Int, val value: Int) : Header
        data class Quantity32(override val id: Int, val value: Long) : Header
    }

    data class ConnectResponse(val code: Int, val version: Int, val flags: Int, val maxPacketSize: Int, val connectionId: Long?) {
        val success: Boolean get() = code == SUCCESS
    }

    fun connectRequest(maxPacketSize: Int = DEFAULT_MAX_PACKET_SIZE): ByteArray {
        require(maxPacketSize in 255..ABSOLUTE_PACKET_LIMIT)
        return byteArrayOf(CONNECT.toByte(), 0, 7, 0x10, 0, (maxPacketSize ushr 8).toByte(), maxPacketSize.toByte())
    }

    fun disconnectRequest(connectionId: Long? = null): ByteArray {
        val header = connectionId?.let { connectionIdHeader(it) } ?: byteArrayOf()
        val length = 3 + header.size
        return byteArrayOf(DISCONNECT.toByte(), (length ushr 8).toByte(), length.toByte()) + header
    }

    fun connectionIdHeader(connectionId: Long): ByteArray {
        require(connectionId in 0..0xFFFF_FFFFL)
        return byteArrayOf(HEADER_CONNECTION_ID.toByte()) + intToBytes(connectionId)
    }

    fun nameHeader(name: String): ByteArray {
        require(name.isNotEmpty() && '\u0000' !in name) { "OBEX object name must be non-empty and contain no NUL" }
        val text = name.toByteArray(StandardCharsets.UTF_16BE) + byteArrayOf(0, 0)
        return byteSequenceHeader(HEADER_NAME, text)
    }

    fun typeHeader(mimeType: String): ByteArray {
        require(mimeType.isNotBlank() && mimeType.all { it.code in 0x20..0x7E } && '\u0000' !in mimeType) { "OBEX type must be printable ASCII" }
        return byteSequenceHeader(HEADER_TYPE, mimeType.toByteArray(StandardCharsets.US_ASCII) + byteArrayOf(0))
    }

    fun lengthHeader(length: Long): ByteArray {
        require(length in 0..0xFFFF_FFFFL)
        return byteArrayOf(HEADER_LENGTH.toByte()) + intToBytes(length)
    }

    fun putPacket(final: Boolean, headers: ByteArray): ByteArray = packet(if (final) PUT_FINAL else PUT, headers)

    fun bodyHeader(data: ByteArray, endOfBody: Boolean): ByteArray = byteSequenceHeader(
        if (endOfBody) END_OF_BODY else BODY,
        data,
    )

    fun packet(code: Int, payload: ByteArray): ByteArray {
        require(code in 0..0xFF)
        val length = payload.size + 3
        require(length <= ABSOLUTE_PACKET_LIMIT)
        return byteArrayOf(code.toByte(), (length ushr 8).toByte(), length.toByte()) + payload
    }

    private fun byteSequenceHeader(id: Int, value: ByteArray): ByteArray {
        val length = value.size + 3
        require(length <= ABSOLUTE_PACKET_LIMIT)
        return byteArrayOf(id.toByte(), (length ushr 8).toByte(), length.toByte()) + value
    }

    fun readPacket(input: InputStream, maxPacketBytes: Int = ABSOLUTE_PACKET_LIMIT): Packet {
        require(maxPacketBytes in 3..ABSOLUTE_PACKET_LIMIT)
        val prefix = input.readFully(3)
        val length = ((prefix[1].toInt() and 0xFF) shl 8) or (prefix[2].toInt() and 0xFF)
        if (length < 3) throw ProtocolException("OBEX packet length is below 3")
        if (length > maxPacketBytes) throw ProtocolException("OBEX packet exceeds configured limit")
        return Packet(prefix[0].toInt() and 0xFF, prefix + input.readFully(length - 3))
    }

    fun parseConnectResponse(packet: Packet): ConnectResponse {
        if (packet.bytes.size < 7) throw ProtocolException("Truncated OBEX CONNECT response")
        val bytes = packet.bytes
        val max = ((bytes[5].toInt() and 0xFF) shl 8) or (bytes[6].toInt() and 0xFF)
        if (max < 255) throw ProtocolException("Invalid OBEX maximum packet size")
        val connectionId = packet.headers(offset = 7).filterIsInstance<Header.Quantity32>()
            .firstOrNull { it.id == HEADER_CONNECTION_ID }?.value
        return ConnectResponse(packet.code, bytes[3].toInt() and 0xFF, bytes[4].toInt() and 0xFF, max, connectionId)
    }

    fun parseResponse(packet: Packet): Int = packet.code

    private fun intToBytes(value: Long): ByteArray = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte(),
    )
}

/** Blocking OBEX Object Push sender. Call from an I/O dispatcher/executor, never the UI thread. */
class ObexPutSession(
    private val localMaxPacketSize: Int = ObexProtocol.DEFAULT_MAX_PACKET_SIZE,
    private val packetLimit: Int = ObexProtocol.ABSOLUTE_PACKET_LIMIT,
) {
    data class TransferResult(
        val connectResponseCode: Int,
        val finalResponseCode: Int,
        val remoteMaxPacketSize: Int,
        val negotiatedMaxPacketSize: Int,
        val connectionId: Long?,
        val bytesSent: Long,
        val accepted: Boolean,
    )

    class TransferRejectedException(val responseCode: Int, message: String) : ProtocolException(message)
    class TransferOutcomeUnknownException(message: String, cause: Throwable) : ProtocolException(message) {
        init { initCause(cause) }
    }

    fun send(
        connection: ByteConnection,
        input: InputStream,
        length: Long,
        name: String,
        mimeType: String,
        cancelled: () -> Boolean = { Thread.currentThread().isInterrupted },
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        onObexConnected: (ObexProtocol.ConnectResponse) -> Unit = {},
        onPutStarted: () -> Unit = {},
        onDisconnectCompleted: () -> Unit = {},
    ): TransferResult {
        require(length in 0..0xFFFF_FFFFL) { "OBEX Length must fit an unsigned 32-bit field" }
        require(localMaxPacketSize in 255..ObexProtocol.ABSOLUTE_PACKET_LIMIT)
        require(packetLimit in 255..ObexProtocol.ABSOLUTE_PACKET_LIMIT)
        val fixedHeaders = ObexProtocol.nameHeader(name) + ObexProtocol.typeHeader(mimeType) + ObexProtocol.lengthHeader(length)
        val connect = try {
            exchange(connection, ObexProtocol.connectRequest(localMaxPacketSize), packetLimit)
        } catch (failure: Throwable) {
            runCatching { connection.close() }
            throw failure
        }
        val connectResponse = try {
            ObexProtocol.parseConnectResponse(connect)
        } catch (failure: Throwable) {
            runCatching { connection.close() }
            throw failure
        }
        if (!connectResponse.success) {
            runCatching { connection.close() }
            throw ProtocolException("OBEX CONNECT rejected with 0x${connect.code.toString(16)}")
        }
        runCatching { onObexConnected(connectResponse) }
        val maxPacket = minOf(localMaxPacketSize, connectResponse.maxPacketSize, packetLimit)
        val connectionHeader = connectResponse.connectionId?.let(ObexProtocol::connectionIdHeader) ?: byteArrayOf()
        val firstCapacity = maxPacket - 3 - fixedHeaders.size - connectionHeader.size - 3
        val nextCapacity = maxPacket - 3 - connectionHeader.size - 3
        if (firstCapacity < 0 || nextCapacity < 0) throw ProtocolException("Negotiated OBEX packet limit cannot fit required headers")
        if (length > 0 && firstCapacity == 0) throw ProtocolException("Negotiated OBEX packet leaves no room for image bytes")

        var sent = 0L
        var first = true
        var pending = -1
        try {
            while (true) {
                if (cancelled()) throw java.util.concurrent.CancellationException("OBEX transfer cancelled")
                val capacity = if (first) firstCapacity else nextCapacity
                val remaining = length - sent
                val wanted = minOf(capacity.toLong(), remaining).toInt()
                val body = ByteArray(wanted)
                var count = 0
                if (pending >= 0 && wanted > 0) {
                    body[count++] = pending.toByte()
                    pending = -1
                }
                while (count < wanted) {
                    if (cancelled()) throw java.util.concurrent.CancellationException("OBEX transfer cancelled")
                    val read = input.read(body, count, wanted - count)
                    if (read < 0) throw EOFException("Image stream ended at $sent bytes; expected $length")
                    if (read == 0) continue
                    count += read
                }
                if (sent + count == length) {
                    if (input.read() >= 0) throw ProtocolException("Image stream contains more bytes than declared Length")
                    val payload = (if (first) fixedHeaders else byteArrayOf()) + connectionHeader + ObexProtocol.bodyHeader(body, endOfBody = true)
                    onPutStarted()
                    val response = sendAndRead(connection, ObexProtocol.putPacket(final = true, payload), maxPacket, dataPacket = true)
                    if (response.code != ObexProtocol.SUCCESS) throw TransferRejectedException(response.code, "OBEX PUT rejected with 0x${response.code.toString(16)}")
                    sent += count
                    onProgress(sent, length)
                    return TransferResult(connect.code, response.code, connectResponse.maxPacketSize, maxPacket, connectResponse.connectionId, sent, accepted = true)
                }
                if (count == 0 && length != 0L) throw EOFException("Image stream ended before declared Length")
                val payload = (if (first) fixedHeaders else byteArrayOf()) + connectionHeader + ObexProtocol.bodyHeader(body.copyOf(count), endOfBody = false)
                if (first) onPutStarted()
                val response = sendAndRead(connection, ObexProtocol.putPacket(final = false, payload), maxPacket, dataPacket = true)
                if (response.code != ObexProtocol.CONTINUE) {
                    throw TransferRejectedException(response.code, "OBEX PUT chunk rejected with 0x${response.code.toString(16)}")
                }
                sent += count
                onProgress(sent, length)
                first = false
                if (capacity == 0) throw ProtocolException("Negotiated OBEX packet leaves no room for image bytes")
            }
        } catch (cancelledFailure: java.util.concurrent.CancellationException) {
            if (sent > 0) throw TransferOutcomeUnknownException("Transfer cancelled after data may have reached the printer; automatic retry is forbidden", cancelledFailure)
            throw cancelledFailure
        } catch (rejected: TransferRejectedException) {
            throw rejected
        } catch (failure: Throwable) {
            if (sent > 0) throw TransferOutcomeUnknownException("Transfer result is unknown after data may have reached the printer; automatic retry is forbidden", failure)
            throw failure
        } finally {
            runCatching {
                val disconnect = ObexProtocol.disconnectRequest(connectResponse.connectionId)
                connection.output.write(disconnect)
                connection.output.flush()
                ObexProtocol.readPacket(connection.input, maxPacket)
                onDisconnectCompleted()
            }
            runCatching { connection.close() }
        }
    }

    private fun exchange(connection: ByteConnection, request: ByteArray, limit: Int): ObexProtocol.Packet {
        connection.output.write(request)
        connection.output.flush()
        return ObexProtocol.readPacket(connection.input, limit)
    }

    private fun sendAndRead(connection: ByteConnection, request: ByteArray, limit: Int, dataPacket: Boolean): ObexProtocol.Packet {
        try {
            connection.output.write(request)
            connection.output.flush()
            return ObexProtocol.readPacket(connection.input, limit)
        } catch (failure: Throwable) {
            if (dataPacket) throw TransferOutcomeUnknownException("OBEX transfer outcome is unknown: response missing after image data may have been accepted", failure)
            throw failure
        }
    }
}


open class ProtocolException(message: String) : Exception(message)

object ObexPacketCodec {
    fun parseHeaders(packet: ByteArray, offset: Int = 3): List<ObexProtocol.Header> {
        if (offset !in 0..packet.size) throw ProtocolException("Invalid OBEX header offset")
        val headers = mutableListOf<ObexProtocol.Header>()
        var cursor = offset
        while (cursor < packet.size) {
            val id = packet[cursor].toInt() and 0xFF
            when (id ushr 6) {
                0, 1 -> {
                    if (cursor + 3 > packet.size) throw ProtocolException("Truncated OBEX byte-sequence header")
                    val size = ((packet[cursor + 1].toInt() and 0xFF) shl 8) or (packet[cursor + 2].toInt() and 0xFF)
                    if (size < 3 || cursor + size > packet.size) throw ProtocolException("Invalid OBEX header length")
                    headers += ObexProtocol.Header.Bytes(id, packet.copyOfRange(cursor + 3, cursor + size))
                    cursor += size
                }
                2 -> {
                    if (cursor + 2 > packet.size) throw ProtocolException("Truncated OBEX 8-bit header")
                    headers += ObexProtocol.Header.Quantity8(id, packet[cursor + 1].toInt() and 0xFF)
                    cursor += 2
                }
                3 -> {
                    if (cursor + 5 > packet.size) throw ProtocolException("Truncated OBEX 32-bit header")
                    val value = (0..3).fold(0L) { acc, index -> (acc shl 8) or (packet[cursor + 1 + index].toLong() and 0xFF) }
                    headers += ObexProtocol.Header.Quantity32(id, value)
                    cursor += 5
                }
            }
        }
        return headers
    }
}

private fun InputStream.readFully(size: Int): ByteArray {
    val result = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val count = read(result, offset, size - offset)
        if (count < 0) throw EOFException("Stream ended before a complete OBEX packet was received")
        if (count == 0) continue
        offset += count
    }
    return result
}
