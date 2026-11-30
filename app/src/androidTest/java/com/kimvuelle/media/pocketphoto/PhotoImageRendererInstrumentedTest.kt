package com.kimvuelle.media.pocketphoto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoImageRendererInstrumentedTest {
    private val files = mutableListOf<File>()

    @After fun cleanUp() { files.forEach(File::delete) }

    @Test fun fillAndFullFitProducePaperRatioJpegsAndFullFitAddsWhiteMargin() {
        val source = solidJpeg(200, 100)
        val fill = output()
        val fillSize = PhotoImageRenderer.render(source, fill, PhotoEditState(fitMode = PhotoFitMode.FILL_PAPER), PrintMediaProfiles.PD221_ZINK)
        assertRatio(fillSize.first, fillSize.second)

        val fit = output()
        val fitSize = PhotoImageRenderer.render(source, fit, PhotoEditState(fitMode = PhotoFitMode.FIT_FULL_IMAGE), PrintMediaProfiles.PD221_ZINK)
        assertRatio(fitSize.first, fitSize.second)
        val rendered = BitmapFactory.decodeFile(fit.absolutePath)!!
        try {
            assertEquals(0xFFFFFFFF.toInt(), rendered.getPixel(rendered.width / 2, 1))
            assertTrue(rendered.getPixel(rendered.width / 2, rendered.height / 2) != 0xFFFFFFFF.toInt())
        } finally { rendered.recycle() }
    }

    @Test fun exifOrientationAndRotationAreAppliedBeforePaperCrop() {
        val plain = solidJpeg(200, 100)
        val source = File.createTempFile("photo-exif-", ".jpg", ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir).also(files::add)
        source.writeBytes(withExifOrientation(plain.readBytes(), 6))
        val exifOutput = output()
        val oriented = PhotoImageRenderer.render(source, exifOutput, PhotoEditState(fitMode = PhotoFitMode.ORIGINAL_ASPECT))
        assertEquals(100, oriented.first)
        assertEquals(200, oriented.second)

        val turned = output()
        val rotated = PhotoImageRenderer.render(source, turned, PhotoEditState(rotationQuarterTurns = 1, flipHorizontal = true, zoom = 1.5f, panX = 0.5f), PrintMediaProfiles.PD221_ZINK)
        assertRatio(rotated.first, rotated.second)
    }

    @Test fun pc389RenderUsesTheProfileImageAreaAspect() {
        val source = solidJpeg(200, 100)
        val target = output()
        val media = PrintMediaProfiles.PC389_DYE_SUBLIMATION
        val size = PhotoImageRenderer.render(source, target, PhotoEditState(fitMode = PhotoFitMode.FILL_PAPER), media)
        assertEquals(media.imageAreaAspect, size.first.toFloat() / size.second, 0.01f)
        assertTrue(kotlin.math.abs(size.first.toFloat() / size.second - media.paperAspect) < 0.002f)
    }

    private fun solidJpeg(width: Int, height: Int): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFFFF3355.toInt())
        val file = output()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it) }
        bitmap.recycle()
        return file
    }

    private fun output() = File.createTempFile("photo-render-", ".jpg", ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir).also(files::add)

    private fun assertRatio(width: Int, height: Int) {
        assertEquals(PrintMediaProfiles.PD221_ZINK.imageAreaAspect, width.toFloat() / height, 0.01f)
    }

    private fun withExifOrientation(jpeg: ByteArray, orientation: Int): ByteArray {
        val tiff = byteArrayOf(
            0x45, 0x78, 0x69, 0x66, 0, 0, 0x49, 0x49, 0x2A, 0, 8, 0, 0, 0,
            1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0, orientation.toByte(), 0, 0, 0, 0, 0, 0, 0,
        )
        val length = tiff.size + 2
        val segment = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + tiff
        return jpeg.copyOfRange(0, 2) + segment + jpeg.copyOfRange(2, jpeg.size)
    }
}
