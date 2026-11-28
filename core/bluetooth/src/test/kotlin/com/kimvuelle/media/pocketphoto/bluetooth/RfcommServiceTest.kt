package com.kimvuelle.media.pocketphoto.bluetooth

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class RfcommServiceTest {
    @Test fun onlyTheDocumentedOppAndSppServicesAreEnabled() {
        assertEquals(setOf("OPP", "SPP"), RfcommService.entries.map { it.label }.toSet())
        assertEquals(UUID.fromString("00001105-0000-1000-8000-00805f9b34fb"), RfcommService.OPP.uuid)
        assertEquals(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"), RfcommService.SPP.uuid)
    }
}
