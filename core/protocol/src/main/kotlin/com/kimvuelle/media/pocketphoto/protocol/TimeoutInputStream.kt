package com.kimvuelle.media.pocketphoto.protocol

import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Adds a per-read timeout to blocking streams that do not expose one (including BluetoothSocket).
 * On timeout, the owning transport is closed so the blocked read can actually terminate.
 */
class TimeoutInputStream(
    private val source: InputStream,
    private val closeTransport: () -> Unit,
) : InputStream() {
    @Volatile
    var timeoutMillis: Int = 0
        set(value) {
            require(value >= 0)
            field = value
        }

    override fun read(): Int = withTimeout { source.read() }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        withTimeout { source.read(buffer, offset, length) }

    override fun close() = source.close()

    private inline fun <T> withTimeout(read: () -> T): T {
        val duration = timeoutMillis
        if (duration <= 0) return read()

        val finished = AtomicBoolean(false)
        val timedOut = AtomicBoolean(false)
        val timer = timerExecutor.schedule({
            if (finished.compareAndSet(false, true)) {
                timedOut.set(true)
                runCatching(closeTransport)
            }
        }, duration.toLong(), TimeUnit.MILLISECONDS)
        try {
            val result = read()
            if (!finished.compareAndSet(false, true)) throw timeoutException()
            return result
        } catch (failure: IOException) {
            if (timedOut.get()) throw timeoutException().also { it.initCause(failure) }
            throw failure
        } finally {
            timer.cancel(false)
        }
    }

    private fun timeoutException() = SocketTimeoutException("Bluetooth stream read timed out after ${timeoutMillis}ms")

    private companion object {
        val timerExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "pocketphoto-read-timeout").apply { isDaemon = true }
        }
    }
}
