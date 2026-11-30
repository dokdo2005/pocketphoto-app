package com.kimvuelle.media.pocketphoto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/** Renders one immutable source plus edit parameters into a fresh, bounded baseline JPEG. */
object PhotoImageRenderer {
    fun render(source: File, output: File, state: PhotoEditState, mediaProfile: PrintMediaProfile? = null): Pair<Int, Int> {
        val edit = state.normalized()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Image could not be decoded")
        var sample = 1
        while (bounds.outWidth / sample > 4096 || bounds.outHeight / sample > 4096 ||
            bounds.outWidth.toLong() / sample * (bounds.outHeight.toLong() / sample) > 16_000_000L
        ) sample *= 2
        var decoded = BitmapFactory.decodeFile(source.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IOException("Image could not be decoded")
        var oriented: Bitmap? = null
        var result: Bitmap? = null
        try {
            val matrix = Matrix().apply {
                when (ImageValidation.exifOrientation(source)) {
                    2 -> postScale(-1f, 1f)
                    3 -> postRotate(180f)
                    4 -> postScale(1f, -1f)
                    5 -> { postRotate(90f); postScale(-1f, 1f) }
                    6 -> postRotate(90f)
                    7 -> { postRotate(270f); postScale(-1f, 1f) }
                    8 -> postRotate(270f)
                }
                when (edit.rotationQuarterTurns) {
                    1 -> postRotate(90f)
                    2 -> postRotate(180f)
                    3 -> postRotate(270f)
                }
                if (edit.flipHorizontal) postScale(-1f, 1f)
                if (edit.flipVertical) postScale(1f, -1f)
            }
            oriented = if (matrix.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (oriented !== decoded) decoded.recycle()
            val crop = PhotoEditMath.cropRect(oriented.width, oriented.height, edit, mediaProfile)
            val left = (crop.left * oriented.width).roundToInt().coerceIn(0, oriented.width - 1)
            val top = (crop.top * oriented.height).roundToInt().coerceIn(0, oriented.height - 1)
            val right = (crop.right * oriented.width).roundToInt().coerceIn(left + 1, oriented.width)
            val bottom = (crop.bottom * oriented.height).roundToInt().coerceIn(top + 1, oriented.height)
            val sourceRect = android.graphics.Rect(left, top, right, bottom)
            val cropWidth = right - left
            val cropHeight = bottom - top
            val (width, height) = PhotoEditMath.derivedOutputSize(cropWidth, cropHeight, edit.fitMode, maxSide = 2800, mediaProfile = mediaProfile)
            if (width.toLong() * height > 16_000_000L) throw IOException("Edited image exceeds the safe pixel limit")
            result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val color = ColorMatrix().apply {
                setSaturation(edit.saturation)
                val contrast = edit.contrast
                val brightness = edit.brightness
                val adjust = ColorMatrix(floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f,
                ))
                postConcat(adjust)
            }
            paint.colorFilter = ColorMatrixColorFilter(color)
            val scale = minOf(width.toFloat() / cropWidth, height.toFloat() / cropHeight)
            val drawWidth = cropWidth * scale
            val drawHeight = cropHeight * scale
            val x = (width - drawWidth) / 2f
            val y = (height - drawHeight) / 2f
            canvas.drawBitmap(oriented, sourceRect, android.graphics.RectF(x, y, x + drawWidth, y + drawHeight), paint)
            FileOutputStream(output).use { stream ->
                if (!result.compress(Bitmap.CompressFormat.JPEG, 95, stream)) throw IOException("JPEG encoding failed")
                stream.fd.sync()
            }
            ImageValidation.requireInputSize(output.length())
            val info = ImageValidation.inspectJpeg(output) ?: throw IOException("Edited output is not a valid JPEG")
            if (!info.baseline || !ImageValidation.isCompleteJpeg(output)) throw IOException("Edited output is not a complete baseline JPEG")
            return info.width to info.height
        } finally {
            if (result?.isRecycled == false) result.recycle()
            if (oriented?.isRecycled == false) oriented.recycle()
            if (decoded.isRecycled.not()) decoded.recycle()
        }
    }
}
