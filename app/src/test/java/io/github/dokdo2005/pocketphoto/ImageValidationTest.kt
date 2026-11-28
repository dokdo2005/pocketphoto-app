package io.github.dokdo2005.pocketphoto

import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ImageValidationTest {
    @Test fun acceptsStrictlyUnderTenMibAndRejectsBoundaryAndLarger() {
        ImageValidation.requireInputSize(0)
        ImageValidation.requireInputSize(MAX_IMAGE_BYTES - 1)
        assertThrows(IOException::class.java) { ImageValidation.requireInputSize(MAX_IMAGE_BYTES) }
        assertThrows(IOException::class.java) { ImageValidation.requireInputSize(MAX_IMAGE_BYTES + 1) }
        assertThrows(IOException::class.java) { ImageValidation.requireInputSize(-1) }
    }

    @Test fun supportsOnlyExplicitImageMimeTypesCaseInsensitively() {
        listOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp", "IMAGE/JPEG").forEach { assertTrue(ImageValidation.supportsMime(it)) }
        listOf(null, "application/octet-stream", "image/tiff", "text/plain").forEach { assertFalse(ImageValidation.supportsMime(it)) }
    }

    @Test fun recognizesBaselineAndProgressiveFrameMarkersAndRequiresScanEnd() {
        val baseline = tempJpeg(frame = 0xC0)
        val progressive = tempJpeg(frame = 0xC2)
        try {
            assertEquals(JpegInfo(2, 3, true), ImageValidation.inspectJpeg(baseline))
            assertTrue(ImageValidation.isCompleteJpeg(baseline))
            assertEquals(JpegInfo(2, 3, false), ImageValidation.inspectJpeg(progressive))
            assertTrue(ImageValidation.isCompleteJpeg(progressive))
        } finally { baseline.delete(); progressive.delete() }
    }

    @Test fun rejectsTruncatedOrMislabelledJpegBytes() {
        val truncated = tempJpeg(frame = 0xC0).apply { writeBytes(readBytes().dropLast(2).toByteArray()) }
        val wrongFormat = File.createTempFile("not-jpeg", ".jpg").apply { writeBytes("not jpeg".toByteArray()) }
        val missingScan = File.createTempFile("no-scan", ".jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())) }
        try {
            assertNull(ImageValidation.inspectJpeg(wrongFormat))
            assertFalse(ImageValidation.isCompleteJpeg(truncated))
            assertFalse(ImageValidation.isCompleteJpeg(missingScan))
        } finally { truncated.delete(); wrongFormat.delete(); missingScan.delete() }
    }

    @Test fun extractsExifOrientationWithoutChangingDirectPathBytes() {
        val orientation = tempJpeg(frame = 0xC2, exifOrientation = 6)
        try {
            assertEquals(6, ImageValidation.exifOrientation(orientation))
            assertFalse(ImageValidation.inspectJpeg(orientation)!!.baseline)
        } finally { orientation.delete() }
    }

    private fun tempJpeg(frame: Int, exifOrientation: Int? = null): File {
        val file = File.createTempFile("image-validation", ".jpg")
        val framePayload = byteArrayOf(
            8, 0, 3, 0, 2, 1, 1, 0x11, 0,
        )
        val frameSegment = byteArrayOf(0xFF.toByte(), frame.toByte(), 0, (framePayload.size + 2).toByte()) + framePayload
        val exif = exifOrientation?.let { makeExifSegment(it) } ?: byteArrayOf()
        val scanPayload = byteArrayOf(1, 1, 0, 0, 63, 0)
        val scan = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, (scanPayload.size + 2).toByte()) + scanPayload
        file.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + exif + frameSegment + scan + byteArrayOf(0x01, 0xFF.toByte(), 0xD9.toByte()))
        return file
    }

    private fun makeExifSegment(orientation: Int): ByteArray {
        val tiff = byteArrayOf(
            0x49, 0x49, 0x2A, 0, 8, 0, 0, 0, // little endian TIFF header
            1, 0, // one IFD entry
            0x12, 0x01, 3, 0, 1, 0, 0, 0, orientation.toByte(), 0, 0, 0, // Orientation SHORT
            0, 0, 0, 0,
        )
        val payload = "Exif\u0000\u0000".toByteArray(Charsets.US_ASCII) + tiff
        val length = payload.size + 2
        return byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + payload
    }
}
