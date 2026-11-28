package com.kimvuelle.media.pocketphoto.protocol

import java.io.EOFException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class SppDiagnosticResult(val rawResponse: ByteArray, val deviceInfo: SppDeviceInfo)
data class SequentialConnectionResult(val oppConnected: Boolean, val sppConnected: Boolean, val sppFailure: String? = null)

class IncompleteSppResponseException(message: String, val rawResponse: ByteArray) : ProtocolException(message)

class DiagnosticRunner(private val transport: RfcommTransport) {
    suspend fun connectionCheck(peerId: String, serviceUuid: String, timeoutMs: Long = 12_000): Boolean {
        val connection = transport.open(peerId, serviceUuid, timeoutMs)
        return onIo(connection) { connection.isConnected }
    }

    suspend fun obexConnectDisconnect(peerId: String, serviceUuid: String, timeoutMs: Long = 12_000): ObexDiagnosticResult {
        val connection = transport.open(peerId, serviceUuid, timeoutMs)
        return onIo(connection, operationTimeoutMs = 3_000) {
            connection.setReadTimeoutMillis(1_500)
            ObexDiagnosticSession().connectAndDisconnect(connection)
        }
    }

    suspend fun oppThenSppConnectionCheck(peerId: String, oppUuid: String, sppUuid: String, timeoutMs: Long = 12_000): SequentialConnectionResult {
        val opp = transport.open(peerId, oppUuid, timeoutMs)
        val spp = try {
            transport.open(peerId, sppUuid, timeoutMs)
        } catch (cancelled: CancellationException) {
            runCatching { opp.close() }
            throw cancelled
        } catch (failure: Exception) {
            return onIo(opp) { SequentialConnectionResult(opp.isConnected, false, failure.message ?: failure.javaClass.simpleName) }
        }
        return onIo(listOf(opp, spp)) { SequentialConnectionResult(opp.isConnected, spp.isConnected) }
    }

    suspend fun readDeviceInfo(peerId: String, serviceUuid: String, timeoutMs: Long = 12_000): SppDiagnosticResult {
        val connection = transport.open(peerId, serviceUuid, timeoutMs)
        return onIo(connection) {
            connection.setReadTimeoutMillis(1_000)
            connection.output.write(SppDeviceInfoProtocol.deviceInfoRequest())
            connection.output.flush()
            val response = ByteArray(SppDeviceInfoProtocol.REQUEST_BUFFER_SIZE)
            var offset = 0
            val deadline = System.nanoTime() + 4_000_000_000L
            try {
                while (offset < response.size) {
                    if (System.nanoTime() >= deadline) throw SocketTimeoutException("SPP read deadline reached")
                    val count = connection.input.read(response, offset, response.size - offset)
                    if (count < 0) throw EOFException("SPP stream ended")
                    if (count > 0) offset += count
                }
            } catch (failure: Exception) {
                throw IncompleteSppResponseException("Incomplete SPP response: $offset/${response.size} bytes", response.copyOf(offset)).also { it.initCause(failure) }
            }
            val complete = response.copyOf(offset)
            SppDiagnosticResult(complete, SppDeviceInfoProtocol.parseDeviceInfo(complete))
        }
    }

    private suspend fun <T> onIo(
        connection: ByteConnection,
        operationTimeoutMs: Long? = null,
        operation: () -> T,
    ): T = onIo(listOf(connection), operationTimeoutMs, operation)

    private suspend fun <T> onIo(
        connections: List<ByteConnection>,
        operationTimeoutMs: Long? = null,
        operation: () -> T,
    ): T = suspendCancellableCoroutine { continuation ->
        val completed = AtomicBoolean(false)
        val timeout = operationTimeoutMs?.let { timeoutMs ->
            timeoutExecutor.schedule({
                if (completed.compareAndSet(false, true)) {
                    connections.forEach { runCatching { it.close() } }
                    if (continuation.isActive) continuation.resumeWithException(SocketTimeoutException("OBEX diagnostic deadline reached"))
                }
            }, timeoutMs, TimeUnit.MILLISECONDS)
        }
        continuation.invokeOnCancellation {
            timeout?.cancel(false)
            if (completed.compareAndSet(false, true)) connections.forEach { runCatching { it.close() } }
        }
        ioExecutor.execute {
            try {
                val value = operation()
                connections.forEach { runCatching { it.close() } }
                timeout?.cancel(false)
                if (completed.compareAndSet(false, true) && continuation.isActive) continuation.resumeWith(Result.success(value))
            } catch (failure: Throwable) {
                connections.forEach { runCatching { it.close() } }
                timeout?.cancel(false)
                if (completed.compareAndSet(false, true) && continuation.isActive) continuation.resumeWithException(failure)
            }
        }
    }

    companion object {
        private val ioExecutor = Executors.newCachedThreadPool { runnable -> Thread(runnable, "pocketphoto-protocol-io").apply { isDaemon = true } }
        private val timeoutExecutor = Executors.newSingleThreadScheduledExecutor { runnable -> Thread(runnable, "pocketphoto-protocol-timeout").apply { isDaemon = true } }
    }
}
