package com.kimvuelle.media.pocketphoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoEditMathTest {
    @Test fun paperFillCropsWideSourceToPaperRatio() {
        val crop = PhotoEditMath.cropRect(2000, 1000, PhotoEditState())
        assertEquals(PhotoEditMath.PD221_PAPER_ASPECT, crop.width * 2000f / (crop.height * 1000f), 0.0001f)
        assertTrue(crop.left > 0f)
        assertEquals(0f, crop.top, 0.0001f)
    }

    @Test fun fullImageKeepsEntireNormalizedSource() {
        val crop = PhotoEditMath.cropRect(1600, 900, PhotoEditState(fitMode = PhotoFitMode.FIT_FULL_IMAGE))
        assertEquals(0f, crop.left, 0.0001f)
        assertEquals(0f, crop.top, 0.0001f)
        assertEquals(1f, crop.right, 0.0001f)
        assertEquals(1f, crop.bottom, 0.0001f)
    }

    @Test fun rotationChangesPaperCropAxisAndStateIsBounded() {
        val crop = PhotoEditMath.cropRect(1600, 900, PhotoEditState(rotationQuarterTurns = 1))
        assertEquals(PhotoEditMath.PD221_PAPER_ASPECT, crop.width * 900f / (crop.height * 1600f), 0.0001f)
        val normalized = PhotoEditState(rotationQuarterTurns = -1, zoom = 9f, panX = -5f, brightness = 200f).normalized()
        assertEquals(3, normalized.rotationQuarterTurns)
        assertEquals(3f, normalized.zoom)
        assertEquals(-1f, normalized.panX)
        assertEquals(100f, normalized.brightness)
    }

    @Test fun outputSizeUsesSourceScaleAndRequestedPaperRatio() {
        val size = PhotoEditMath.derivedOutputSize(1000, 2000, PhotoFitMode.FILL_PAPER)
        assertEquals(PhotoEditMath.PD221_PAPER_ASPECT, size.first.toFloat() / size.second, 0.001f)
        assertTrue(size.second <= 2000)
        val fullFit = PhotoEditMath.derivedOutputSize(2000, 1000, PhotoFitMode.FIT_FULL_IMAGE)
        assertEquals(PhotoEditMath.PD221_PAPER_ASPECT, fullFit.first.toFloat() / fullFit.second, 0.001f)
    }

    @Test fun resetReturnsDefaultEditParameters() {
        assertTrue(PhotoEditState(rotationQuarterTurns = 4, zoom = 1f, fitMode = PhotoFitMode.ORIGINAL_ASPECT).isUnedited())
        assertTrue(!PhotoEditState(brightness = 1f).isUnedited())
        assertTrue(!PhotoEditState().isUnedited())
    }

    @Test fun directJpegReuseRequiresOriginalRatioWithoutExifTransform() {
        val original = PhotoEditState(fitMode = PhotoFitMode.ORIGINAL_ASPECT)
        assertTrue(canReuseOriginalJpeg(original, isBaselineJpeg = true, exifOrientation = 1))
        assertTrue(!canReuseOriginalJpeg(PhotoEditState(), isBaselineJpeg = true, exifOrientation = 1))
        assertTrue(!canReuseOriginalJpeg(original, isBaselineJpeg = false, exifOrientation = 1))
        assertTrue(!canReuseOriginalJpeg(original, isBaselineJpeg = true, exifOrientation = 6))
    }
}
