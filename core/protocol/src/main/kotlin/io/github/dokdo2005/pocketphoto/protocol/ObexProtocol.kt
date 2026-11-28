package io.github.dokdo2005.pocketphoto.protocol

import java.io.EOFException
import java.io.InputStream

object ObexProtocol {
    const val CONNECT: Int = 0x80
    const val DISCONNECT: Int = 0x81
    const val SUCCESS: Int = 0xA0
    const val HEADER_CONNECTION_ID: Int = 0xCB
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
