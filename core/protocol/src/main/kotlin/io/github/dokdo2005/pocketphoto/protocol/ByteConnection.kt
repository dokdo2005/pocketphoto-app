package io.github.dokdo2005.pocketphoto.protocol

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

/** Blocking byte stream abstraction. Callers must keep it off the main thread. */
interface ByteConnection : Closeable {
    val isConnected: Boolean
    val input: InputStream
    val output: OutputStream
    fun setReadTimeoutMillis(timeoutMs: Int) = Unit
}

interface RfcommTransport {
    suspend fun open(peerId: String, serviceUuid: String, connectTimeoutMs: Long = 12_000): ByteConnection
}
