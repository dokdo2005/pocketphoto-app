package com.kimvuelle.media.pocketphoto

import kotlin.math.max
import kotlin.math.min

enum class PhotoFitMode { FILL_PAPER, FIT_FULL_IMAGE, ORIGINAL_ASPECT, CUSTOM }

/** Non-destructive adjustments, expressed independently of Android Bitmap. */
data class PhotoEditState(
    val rotationQuarterTurns: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val fitMode: PhotoFitMode = PhotoFitMode.FILL_PAPER,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    fun normalized(): PhotoEditState = copy(
        rotationQuarterTurns = ((rotationQuarterTurns % 4) + 4) % 4,
        brightness = brightness.coerceIn(-100f, 100f),
        contrast = contrast.coerceIn(0.5f, 1.8f),
        saturation = saturation.coerceIn(0f, 2f),
        zoom = zoom.coerceIn(1f, 3f),
        panX = panX.coerceIn(-1f, 1f),
        panY = panY.coerceIn(-1f, 1f),
    )

    /** Direct source reuse is safe only for a neutral original-aspect edit. Fill/fit need new pixels. */
    fun isUnedited(): Boolean = normalized() == PhotoEditState(fitMode = PhotoFitMode.ORIGINAL_ASPECT)
}

data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

fun canReuseOriginalJpeg(state: PhotoEditState, isBaselineJpeg: Boolean, exifOrientation: Int): Boolean =
    state.isUnedited() && isBaselineJpeg && exifOrientation == 1

object PhotoEditMath {
    /** Computes a centered crop with bounded pan/zoom while keeping the source coordinate space normalized. */
    fun cropRect(sourceWidth: Int, sourceHeight: Int, state: PhotoEditState, mediaProfile: PrintMediaProfile? = null): CropRect {
        require(sourceWidth > 0 && sourceHeight > 0)
        val edit = state.normalized()
        val rotatedWidth = if (edit.rotationQuarterTurns % 2 == 0) sourceWidth.toFloat() else sourceHeight.toFloat()
        val rotatedHeight = if (edit.rotationQuarterTurns % 2 == 0) sourceHeight.toFloat() else sourceWidth.toFloat()
        val sourceAspect = rotatedWidth / rotatedHeight
        val aspect = when (edit.fitMode) {
            PhotoFitMode.FILL_PAPER, PhotoFitMode.CUSTOM -> mediaProfile?.imageAreaAspect ?: sourceAspect
            PhotoFitMode.FIT_FULL_IMAGE, PhotoFitMode.ORIGINAL_ASPECT -> sourceAspect
        }
        var width = 1f
        var height = 1f
        if (sourceAspect > aspect) width = aspect / sourceAspect else height = sourceAspect / aspect
        width = (width / edit.zoom).coerceAtLeast(0.05f)
        height = (height / edit.zoom).coerceAtLeast(0.05f)
        val maxLeft = 1f - width
        val maxTop = 1f - height
        val left = (maxLeft / 2f + edit.panX * maxLeft / 2f).coerceIn(0f, maxLeft)
        val top = (maxTop / 2f + edit.panY * maxTop / 2f).coerceIn(0f, maxTop)
        return CropRect(left, top, min(1f, left + width), min(1f, top + height))
    }

    fun derivedOutputSize(
        cropWidth: Int,
        cropHeight: Int,
        fitMode: PhotoFitMode,
        maxSide: Int = 4096,
        mediaProfile: PrintMediaProfile? = null,
    ): Pair<Int, Int> {
        require(cropWidth > 0 && cropHeight > 0 && maxSide > 0)
        val aspect = when (fitMode) {
            PhotoFitMode.FILL_PAPER, PhotoFitMode.FIT_FULL_IMAGE, PhotoFitMode.CUSTOM -> mediaProfile?.imageAreaAspect ?: cropWidth.toFloat() / cropHeight
            PhotoFitMode.ORIGINAL_ASPECT -> cropWidth.toFloat() / cropHeight
        }
        val sourceLong = max(cropWidth, cropHeight).coerceAtMost(maxSide)
        return if (aspect < 1f) {
            val h = sourceLong
            (h * aspect).toInt().coerceAtLeast(1) to h
        } else {
            val w = sourceLong
            w to (w / aspect).toInt().coerceAtLeast(1)
        }
    }
}
