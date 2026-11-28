package io.github.dokdo2005.pocketphoto

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class PrinterProfilesTest {
    private val opp = PrinterProfileRegistry.PD221.capabilities.oppUuid!!
    private val spp = PrinterProfileRegistry.PD221.capabilities.sppUuid!!
    private val response = "5555010003005500000300590008000000000000010302000000000000000000".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun genericDeviceDoesNotBecomePrinterWithGenericServices() {
        val result = PrinterIdentificationResult.fromEvidence("Headphones", setOf(opp, spp), false, null)
        assertEquals(CompatibilityState.SERVICE_MATCHED, result.compatibility)
        assertEquals(PrinterProfileRegistry.UNKNOWN.id, result.profileId)
        assertEquals(PrintValidation.NOT_TESTED, result.printValidation)
    }

    @Test fun singleExpectedServiceIsServiceMatchButNotVerified() {
        assertEquals(CompatibilityState.SERVICE_MATCHED, PrinterIdentificationResult.fromEvidence("Speaker", setOf(opp), false, null).compatibility)
        assertEquals(CompatibilityState.SERVICE_MATCHED, PrinterIdentificationResult.fromEvidence("Speaker", setOf(spp), false, null).compatibility)
    }

    @Test fun unknownNamedDeviceNeedsValidProtocolEvidence() {
        val result = PrinterIdentificationResult.fromEvidence(null, setOf(opp, spp), true, response)
        assertEquals(CompatibilityState.PROTOCOL_VERIFIED, result.compatibility)
        assertEquals(PrinterProfileRegistry.UNKNOWN.id, result.profileId)
        assertEquals(ModelIdentity.UNKNOWN, result.modelIdentity)
    }

    @Test fun userConfirmationIsRequiredToAssignExactModelProfile() {
        val result = PrinterIdentificationResult.fromEvidence(null, setOf(opp, spp), true, response, userConfirmedModel = "PD221")
        assertEquals(ModelIdentity.USER_CONFIRMED, result.modelIdentity)
        assertEquals(PrinterProfileRegistry.PD221.id, result.profileId)
    }

    @Test fun nameAloneIsOnlyCandidateAndInvalidReplyCannotVerify() {
        assertEquals(CompatibilityState.CANDIDATE, PrinterIdentificationResult.fromEvidence("PD221", emptySet(), false, null).compatibility)
        assertEquals(CompatibilityState.SERVICE_MATCHED, PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), true, null).compatibility)
    }

    @Test fun unrelatedServiceDoesNotMatch() {
        val result = PrinterIdentificationResult.fromEvidence("unknown", setOf(UUID.randomUUID()), false, null)
        assertEquals(CompatibilityState.UNKNOWN, result.compatibility)
    }

    @Test fun selectionPrefersLastVerifiedThenSingleOnly() {
        assertEquals("b", selectVerifiedPrinter(listOf("a", "b"), "b"))
        assertNull(selectVerifiedPrinter(listOf("a", "b"), null))
        assertEquals("a", selectVerifiedPrinter(listOf("a"), null))
        assertNull(selectVerifiedPrinter(emptyList(), null))
    }

    @Test fun discoveryNeverClassifiesPrintingWithoutExplicitPrintEvidence() {
        val result = PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), true, response)
        assertEquals(PrintValidation.NOT_TESTED, result.printValidation)
    }
}
