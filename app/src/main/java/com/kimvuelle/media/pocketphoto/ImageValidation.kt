package com.kimvuelle.media.pocketphoto

import java.io.File
import java.io.IOException

internal const val MAX_IMAGE_BYTES = 10L * 1024 * 1024
internal data class JpegInfo(val width: Int, val height: Int, val baseline: Boolean)

/** Pure JVM checks shared by the Android image preparer and boundary tests. */
internal object ImageValidation {
    private val mimeTypes = setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp")

    fun supportsMime(mime: String?): Boolean = mime?.lowercase() in mimeTypes

    fun requireInputSize(size: Long) {
        if (size < 0 || size >= MAX_IMAGE_BYTES) throw IOException("Image must be smaller than 10 MiB")
    }

    fun inspectJpeg(file: File): JpegInfo? = file.inputStream().buffered().use { input ->
        if (input.read() != 0xFF || input.read() != 0xD8) return null
        var frame: JpegInfo? = null
        while (true) {
            if (input.read() != 0xFF) return null
            var prefix = input.read()
            while (prefix == 0xFF) prefix = input.read()
            if (prefix < 0 || prefix == 0xD9) return null
            if (prefix == 0xDA) {
                val hi = input.read(); val lo = input.read()
                if (hi < 0 || lo < 0) return null
                val length = hi * 256 + lo
                if (length < 8 || frame == null) return null
                val scanHeader = ByteArray(length - 2)
                var scanOffset = 0
                while (scanOffset < scanHeader.size) { val n = input.read(scanHeader, scanOffset, scanHeader.size - scanOffset); if (n < 0) return null; scanOffset += n }
                val components = scanHeader.firstOrNull()?.toInt()?.and(255) ?: return null
                if (components < 1 || length != 6 + components * 2) return null
                return frame
            }
            if (prefix in 0xD0..0xD7 || prefix == 0x01) continue
            val hi = input.read(); val lo = input.read()
            if (hi < 0 || lo < 0) return null
            val length = hi * 256 + lo
            if (length < 2) return null
            if (prefix in 0xC0..0xCF && prefix !in setOf(0xC4, 0xC8, 0xCC)) {
                if (length < 8) return null
                val data = ByteArray(length - 2)
                var offset = 0
                while (offset < data.size) { val n = input.read(data, offset, data.size - offset); if (n < 0) return null; offset += n }
                val height = ((data[1].toInt() and 255) shl 8) or (data[2].toInt() and 255)
                val width = ((data[3].toInt() and 255) shl 8) or (data[4].toInt() and 255)
                if (width <= 0 || height <= 0) return null
                frame = JpegInfo(width, height, prefix == 0xC0)
            } else {
                var left = length - 2
                while (left > 0) { val n = input.skip(left.toLong()); if (n <= 0) return null; left -= n.toInt() }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        null
    }

    fun isCompleteJpeg(file: File): Boolean {
        if (inspectJpeg(file) == null || file.length() < 4) return false
        file.inputStream().use { input ->
            var skipped = 0L
            val target = file.length() - 2
            while (skipped < target) { val n = input.skip(target - skipped); if (n <= 0) return false; skipped += n }
            return input.read() == 0xFF && input.read() == 0xD9
        }
    }

    fun exifOrientation(file: File): Int {
        file.inputStream().buffered().use { input ->
            if (input.read() != 0xFF || input.read() != 0xD8) return 1
            while (true) {
                var prefix = input.read()
                while (prefix == 0xFF) prefix = input.read()
                if (prefix < 0 || prefix == 0xDA || prefix == 0xD9) return 1
                val hi = input.read(); val lo = input.read()
                if (hi < 0 || lo < 0) return 1
                val length = hi * 256 + lo
                if (length < 2) return 1
                val segmentLength = length - 2
                if (prefix == 0xE1 && segmentLength <= 65533) {
                    val data = ByteArray(segmentLength)
                    var offset = 0
                    while (offset < data.size) { val n = input.read(data, offset, data.size - offset); if (n < 0) return 1; offset += n }
                    val tiff = 6
                    if (data.size < 14 || data.copyOfRange(0, 6).toString(Charsets.US_ASCII) != "Exif\u0000\u0000") continue
                    val little = data[tiff] == 'I'.code.toByte() && data[tiff + 1] == 'I'.code.toByte()
                    if (!little && !(data[tiff] == 'M'.code.toByte() && data[tiff + 1] == 'M'.code.toByte())) continue
                    fun u16(at: Int): Int {
                        if (at < 0 || at + 2 > data.size) return -1
                        val a = data[at].toInt() and 255; val b = data[at + 1].toInt() and 255
                        return if (little) a or (b shl 8) else (a shl 8) or b
                    }
                    fun u32(at: Int): Long {
                        if (at < 0 || at + 4 > data.size) return -1
                        val bytes = (0..3).map { data[at + it].toLong() and 255 }
                        return if (little) bytes[0] or (bytes[1] shl 8) or (bytes[2] shl 16) or (bytes[3] shl 24)
                        else (bytes[0] shl 24) or (bytes[1] shl 16) or (bytes[2] shl 8) or bytes[3]
                    }
                    if (u16(tiff + 2) != 42) continue
                    val ifd = tiff + u32(tiff + 4).toInt()
                    val count = u16(ifd)
                    if (count !in 0..1024) continue
                    for (index in 0 until count) {
                        val entry = ifd + 2 + index * 12
                        if (u16(entry) == 0x0112 && u16(entry + 2) == 3 && u32(entry + 4) >= 1) {
                            return u16(entry + 8).takeIf { it in 1..8 } ?: 1
                        }
                    }
                    return 1
                } else {
                    var skipped = 0L
                    while (skipped < segmentLength) { val n = input.skip((segmentLength - skipped).toLong()); if (n <= 0) return 1; skipped += n }
                }
            }
        }
    }
}
