package com.kimvuelle.media.pocketphoto

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

enum class ImageRoute { ORIGINAL_BASELINE_JPEG, CONVERTED_TO_JPEG }
data class PreparedImage(
    val file: File,
    val displayName: String,
    val width: Int,
    val height: Int,
    val route: ImageRoute,
    val mimeType: String = "image/jpeg",
    val printerProfileId: String? = null,
    val mediaProfileId: String? = null,
)

fun PreparedImage.matchesMediaProfile(profile: PrinterProfile?): Boolean =
    profile?.printMedia != null && printerProfileId == profile.id && mediaProfileId == profile.printMedia.id

/** Bounded URI-to-JPEG preparation. Direct baseline JPEGs are copied without decode/re-encode. */
class ImagePreparation(private val resolver: ContentResolver, private val cacheDir: File) {
    fun createPreview(file: File): Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val matrix = orientationMatrix(ImageValidation.exifOrientation(file))
        if (matrix.isIdentity) return bitmap
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented !== bitmap) bitmap.recycle()
        return oriented
    }

    fun prepare(uri: Uri, cancelled: () -> Boolean = { false }): PreparedImage {
        val mime = resolver.getType(uri)?.lowercase()
        if (!ImageValidation.supportsMime(mime)) {
            throw IOException("Unsupported or unknown image MIME type")
        }
        val declaredSize = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
        if (declaredSize != null) ImageValidation.requireInputSize(declaredSize)
        val source = File.createTempFile("pp-source-", ".bin", cacheDir)
        var result: File? = null
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(source).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        if (cancelled()) throw java.util.concurrent.CancellationException("Image preparation cancelled")
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        ImageValidation.requireInputSize(total)
                        output.write(buffer, 0, n)
                    }
                }
            } ?: throw IOException("Unable to open selected image")
            val jpeg = ImageValidation.inspectJpeg(source)
            if (jpeg != null && jpeg.baseline && ImageValidation.isCompleteJpeg(source) && isSafeDimensions(jpeg.width, jpeg.height)) {
                result = File.createTempFile("pocket-photo-", ".jpg", cacheDir)
                source.copyTo(result, overwrite = true)
                if (cancelled()) throw java.util.concurrent.CancellationException("Image preparation cancelled")
                return PreparedImage(result, "pocket-photo.jpg", jpeg.width, jpeg.height, ImageRoute.ORIGINAL_BASELINE_JPEG)
            }
            if (cancelled()) throw java.util.concurrent.CancellationException("Image preparation cancelled")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported or damaged image")
            if (bounds.outWidth > 16_384 || bounds.outHeight > 16_384 || bounds.outWidth.toLong() * bounds.outHeight > 100_000_000L) {
                throw IOException("Image dimensions exceed the safe decoder limit")
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
            var bitmap = BitmapFactory.decodeFile(source.absolutePath, options) ?: throw IOException("Image could not be decoded")
            try {
                val orientation = ImageValidation.exifOrientation(source)
                val matrix = orientationMatrix(orientation)
                if (!matrix.isIdentity) {
                    val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    if (oriented !== bitmap) bitmap.recycle()
                    bitmap = oriented
                }
                val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                Canvas(flattened).apply { drawColor(Color.WHITE); drawBitmap(bitmap, 0f, 0f, null) }
                bitmap.recycle()
                bitmap = flattened
                result = File.createTempFile("pocket-photo-", ".jpg", cacheDir)
                FileOutputStream(result).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)) throw IOException("JPEG conversion failed")
                    out.fd.sync()
                }
            } finally {
                bitmap.recycle()
            }
            if (cancelled()) throw java.util.concurrent.CancellationException("Image preparation cancelled")
            val preparedFile = result ?: throw IOException("Prepared JPEG file is missing")
            ImageValidation.requireInputSize(preparedFile.length())
            val preparedJpeg = ImageValidation.inspectJpeg(preparedFile) ?: throw IOException("Converter did not produce a valid JPEG")
            if (!preparedJpeg.baseline || !ImageValidation.isCompleteJpeg(preparedFile)) throw IOException("Converter output is not a complete baseline JPEG")
            if (cancelled()) throw java.util.concurrent.CancellationException("Image preparation cancelled")
            return PreparedImage(preparedFile, "pocket-photo.jpg", preparedJpeg.width, preparedJpeg.height, ImageRoute.CONVERTED_TO_JPEG)
        } catch (failure: Throwable) {
            result?.delete()
            throw failure
        } finally {
            source.delete()
        }
    }

    private fun isSafeDimensions(width: Int, height: Int): Boolean = width in 1..16_384 && height in 1..16_384 && width.toLong() * height <= 100_000_000L

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > 4096 || height / sample > 4096 || width.toLong() / sample * (height.toLong() / sample) > 16_000_000L) sample *= 2
        return sample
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
