package io.github.dokdo2005.pocketphoto

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val MAX_INPUT_BYTES = 10L * 1024 * 1024

enum class ImageRoute { ORIGINAL_BASELINE_JPEG, CONVERTED_TO_JPEG }
data class PreparedImage(val file: File, val displayName: String, val width: Int, val height: Int, val route: ImageRoute, val mimeType: String = "image/jpeg")

/** Bounded URI-to-JPEG preparation. Direct baseline JPEGs are copied without decode/re-encode. */
class ImagePreparation(private val resolver: ContentResolver, private val cacheDir: File) {
    fun prepare(uri: Uri): PreparedImage {
        val mime = resolver.getType(uri)?.lowercase()
        if (mime !in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp")) {
            throw IOException("Unsupported or unknown image MIME type")
        }
        val declaredSize = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
        if (declaredSize != null && declaredSize >= MAX_INPUT_BYTES) throw IOException("Image must be smaller than 10 MiB")
        val source = File.createTempFile("pp-source-", ".bin", cacheDir)
        var result: File? = null
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(source).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total >= MAX_INPUT_BYTES) throw IOException("Image must be smaller than 10 MiB")
                        output.write(buffer, 0, n)
                    }
                }
            } ?: throw IOException("Unable to open selected image")
            val jpeg = inspectJpeg(source)
            if (jpeg != null && jpeg.baseline && hasImageEnd(source)) {
                result = File.createTempFile("pocket-photo-", ".jpg", cacheDir)
                source.copyTo(result, overwrite = true)
                return PreparedImage(result, "pocket-photo.jpg", jpeg.width, jpeg.height, ImageRoute.ORIGINAL_BASELINE_JPEG)
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported or damaged image")
            if (bounds.outWidth > 16_384 || bounds.outHeight > 16_384 || bounds.outWidth.toLong() * bounds.outHeight > 100_000_000L) {
                throw IOException("Image dimensions exceed the safe decoder limit")
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
            var bitmap = BitmapFactory.decodeFile(source.absolutePath, options) ?: throw IOException("Image could not be decoded")
            try {
                val orientation = readExifOrientation(source)
                val matrix = orientationMatrix(orientation)
                if (!matrix.isIdentity) {
                    val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    if (oriented !== bitmap) bitmap.recycle()
                    bitmap = oriented
                }
                result = File.createTempFile("pocket-photo-", ".jpg", cacheDir)
                FileOutputStream(result).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)) throw IOException("JPEG conversion failed")
                    out.fd.sync()
                }
            } finally {
                bitmap.recycle()
            }
            if (result.length() >= MAX_INPUT_BYTES) throw IOException("Prepared JPEG must be smaller than 10 MiB")
            val preparedJpeg = inspectJpeg(result) ?: throw IOException("Converter did not produce a valid JPEG")
            if (!preparedJpeg.baseline || !hasImageEnd(result)) throw IOException("Converter output is not a complete baseline JPEG")
            return PreparedImage(result, "pocket-photo.jpg", preparedJpeg.width, preparedJpeg.height, ImageRoute.CONVERTED_TO_JPEG)
        } catch (failure: Throwable) {
            result?.delete()
            throw failure
        } finally {
            source.delete()
        }
    }

    private data class JpegInfo(val width: Int, val height: Int, val baseline: Boolean)

    private fun inspectJpeg(file: File): JpegInfo? {
        file.inputStream().buffered().use { input ->
            if (input.read() != 0xFF || input.read() != 0xD8) return null
            while (true) {
                var markerPrefix = input.read()
                while (markerPrefix == 0xFF) markerPrefix = input.read()
                if (markerPrefix < 0 || markerPrefix == 0xDA || markerPrefix == 0xD9) return null
                if (markerPrefix in 0xD0..0xD7 || markerPrefix == 0x01) continue
                val hi = input.read(); val lo = input.read()
                if (hi < 0 || lo < 0) return null
                val length = hi * 256 + lo
                if (length < 2) return null
                if (markerPrefix in 0xC0..0xCF && markerPrefix !in setOf(0xC4, 0xC8, 0xCC)) {
                    val data = ByteArray(length - 2)
                    var offset = 0
                    while (offset < data.size) { val n = input.read(data, offset, data.size - offset); if (n < 0) return null; offset += n }
                    if (data.size < 5) return null
                    val height = ((data[1].toInt() and 255) shl 8) or (data[2].toInt() and 255)
                    val width = ((data[3].toInt() and 255) shl 8) or (data[4].toInt() and 255)
                    return JpegInfo(width, height, markerPrefix == 0xC0)
                }
                var skipped = 0L
                while (skipped < length - 2) { val n = input.skip((length - 2 - skipped).toLong()); if (n <= 0) return null; skipped += n }
            }
        }
    }

    private fun hasImageEnd(file: File): Boolean {
        if (file.length() < 4) return false
        var sawScan = false
        file.inputStream().buffered().use { input ->
            var previous = -1
            while (true) {
                val value = input.read()
                if (value < 0) break
                if (previous == 0xFF && value == 0xDA) sawScan = true
                previous = value
            }
        }
        file.inputStream().use { input -> input.skip(file.length() - 2); return input.read() == 0xFF && input.read() == 0xD9 && sawScan }
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > 4096 || height / sample > 4096 || width.toLong() / sample * (height.toLong() / sample) > 16_000_000L) sample *= 2
        return sample
    }

    private fun readExifOrientation(file: File): Int {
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

    private fun orientationMatrix(value: Int) = Matrix().apply {
        when (value) {
            6 -> postRotate(90f)
            3 -> postRotate(180f)
            8 -> postRotate(270f)
            2 -> postScale(-1f, 1f)
            4 -> { postScale(1f, -1f) }
            5 -> { postRotate(90f); postScale(-1f, 1f) }
            7 -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }
}
