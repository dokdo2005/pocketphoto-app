package com.kimvuelle.media.pocketphoto

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreparedImageProfileTest {
    @Test fun imageMustBeBoundToTheSelectedPrinterAndMediaProfiles() {
        val pd221 = PrinterProfileRegistry.PD221
        val pc389 = PrinterProfileRegistry.PC389
        val prepared = PreparedImage(
            file = File("/cache/photo.jpg"), displayName = "photo.jpg", width = 1000, height = 1520,
            route = ImageRoute.CONVERTED_TO_JPEG, printerProfileId = pd221.id, mediaProfileId = pd221.printMedia!!.id,
        )
        assertTrue(prepared.matchesMediaProfile(pd221))
        assertFalse(prepared.matchesMediaProfile(pc389))
        assertFalse(prepared.matchesMediaProfile(null))
        assertFalse(prepared.copy(mediaProfileId = "other-media").matchesMediaProfile(pd221))
        assertFalse(prepared.copy(printerProfileId = null).matchesMediaProfile(pd221))
    }
}
