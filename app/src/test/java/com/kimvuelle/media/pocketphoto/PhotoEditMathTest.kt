package com.kimvuelle.media.pocketphoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoEditMathTest {
    @Test fun paperFillCropsWideSourceToPaperRatio() {
        val crop = PhotoEditMath.cropRect(2000, 1000, PhotoEditState(), PrintMediaProfiles.PD221_ZINK)
        assertEquals(PrintMediaProfiles.PD221_ZINK.imageAreaAspect, crop.width * 2000f / (crop.height * 1000f), 0.0001f)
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
        val crop = PhotoEditMath.cropRect(1600, 900, PhotoEditState(rotationQuarterTurns = 1), PrintMediaProfiles.PD221_ZINK)
        assertEquals(PrintMediaProfiles.PD221_ZINK.imageAreaAspect, crop.width * 900f / (crop.height * 1600f), 0.0001f)
        val normalized = PhotoEditState(rotationQuarterTurns = -1, zoom = 9f, panX = -5f, brightness = 200f).normalized()
        assertEquals(3, normalized.rotationQuarterTurns)
        assertEquals(3f, normalized.zoom)
        assertEquals(-1f, normalized.panX)
        assertEquals(100f, normalized.brightness)
    }

    @Test fun outputSizeUsesSourceScaleAndRequestedPaperRatio() {
        val size = PhotoEditMath.derivedOutputSize(1000, 2000, PhotoFitMode.FILL_PAPER, mediaProfile = PrintMediaProfiles.PD221_ZINK)
        assertEquals(PrintMediaProfiles.PD221_ZINK.imageAreaAspect, size.first.toFloat() / size.second, 0.001f)
        assertTrue(size.second <= 2000)
        val fullFit = PhotoEditMath.derivedOutputSize(2000, 1000, PhotoFitMode.FIT_FULL_IMAGE, mediaProfile = PrintMediaProfiles.PD221_ZINK)
        assertEquals(PrintMediaProfiles.PD221_ZINK.imageAreaAspect, fullFit.first.toFloat() / fullFit.second, 0.001f)
    }

    @Test fun pc389UsesItsImageAreaAndKeepsPhysicalPaperDimensionsSeparate() {
        val media = PrintMediaProfiles.PC389_DYE_SUBLIMATION
        assertEquals(63, media.paperWidthMm)
        assertEquals(94, media.paperHeightMm)
        assertEquals(59, media.imageAreaWidthMm)
        assertEquals(88, media.imageAreaHeightMm)
        assertEquals(PrintTechnology.DYE_SUBLIMATION, media.technology)
        assertEquals(59f / 88f, media.imageAreaAspect, 0.0001f)
        val size = PhotoEditMath.derivedOutputSize(1200, 2000, PhotoFitMode.FILL_PAPER, mediaProfile = media)
        assertEquals(media.imageAreaAspect, size.first.toFloat() / size.second, 0.001f)
    }

    @Test fun unconfirmedPrinterDoesNotInventPaperGeometry() {
        val crop = PhotoEditMath.cropRect(2000, 1000, PhotoEditState())
        assertEquals(1f, crop.width, 0.0001f)
        assertEquals(1f, crop.height, 0.0001f)
        val size = PhotoEditMath.derivedOutputSize(2000, 1000, PhotoFitMode.FILL_PAPER)
        assertEquals(2f, size.first.toFloat() / size.second, 0.001f)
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
