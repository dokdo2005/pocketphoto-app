package com.kimvuelle.media.pocketphoto.protocol

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeoutInputStreamTest {
    @Test fun timedOutBlockingReadClosesOwningTransport() {
        val source = BlockingInputStream()
        val transportCloseCount = AtomicInteger()
        val input = TimeoutInputStream(source) {
            transportCloseCount.incrementAndGet()
            source.close()
        }.also { it.timeoutMillis = 50 }

        assertThrows(SocketTimeoutException::class.java) { input.read(ByteArray(4)) }
        assertEquals(1, transportCloseCount.get())
    }

    @Test fun successfulReadCancelsTimeoutWithoutClosingTransport() {
        val transportCloseCount = AtomicInteger()
        val input = TimeoutInputStream(ByteArrayInputStream(byteArrayOf(0x2A))) {
            transportCloseCount.incrementAndGet()
        }.also { it.timeoutMillis = 1_000 }

        assertEquals(0x2A, input.read())
        Thread.sleep(75)
        assertEquals(0, transportCloseCount.get())
    }

    private class BlockingInputStream : InputStream() {
        private val started = CountDownLatch(1)
        private val closed = CountDownLatch(1)

        override fun read(): Int = blockUntilClosed()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = blockUntilClosed()

        private fun blockUntilClosed(): Int {
            started.countDown()
            assertTrue("read must start", started.await(1, TimeUnit.SECONDS))
            if (!closed.await(2, TimeUnit.SECONDS)) throw IOException("test read unexpectedly remained open")
            throw IOException("test stream closed")
        }

        override fun close() { closed.countDown() }
    }
}
