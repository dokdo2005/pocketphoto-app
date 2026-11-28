package com.kimvuelle.media.pocketphoto.protocol

import java.io.IOException

data class ObexDiagnosticResult(
    val connectResponseCode: Int,
    val disconnectResponseCode: Int,
    val remoteMaxPacketSize: Int,
    val negotiatedMaxPacketSize: Int,
    val connectionId: Long?,
    val validationLevel: ValidationLevel = ValidationLevel.STATIC_VERIFIED,
)

class ObexDiagnosticSession(private val localMaxPacketSize: Int = ObexProtocol.DEFAULT_MAX_PACKET_SIZE) {
    fun connectAndDisconnect(connection: ByteConnection): ObexDiagnosticResult {
        connection.output.write(ObexProtocol.connectRequest(localMaxPacketSize))
        connection.output.flush()
        val connectPacket = ObexProtocol.readPacket(connection.input)
        val response = ObexProtocol.parseConnectResponse(connectPacket)
        if (!response.success) throw ProtocolException("OBEX CONNECT rejected with 0x${response.code.toString(16)}")

        connection.output.write(ObexProtocol.disconnectRequest(response.connectionId))
        connection.output.flush()
        val disconnectPacket = ObexProtocol.readPacket(connection.input)
        if (disconnectPacket.code != ObexProtocol.SUCCESS) {
            throw ProtocolException("OBEX DISCONNECT rejected with 0x${disconnectPacket.code.toString(16)}")
        }
        return ObexDiagnosticResult(
            connectResponseCode = response.code,
            disconnectResponseCode = disconnectPacket.code,
            remoteMaxPacketSize = response.maxPacketSize,
            negotiatedMaxPacketSize = minOf(localMaxPacketSize, response.maxPacketSize),
            connectionId = response.connectionId,
        )
    }
}

fun writeAndFlush(connection: ByteConnection, packet: ByteArray) {
    try {
        connection.output.write(packet)
        connection.output.flush()
    } catch (failure: IOException) {
        throw ProtocolException("OBEX write failed: ${failure.message}")
    }
}
