package com.kimvuelle.media.pocketphoto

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

    @Test fun partialExpectedServicesAreOnlyCandidates() {
        assertEquals(CompatibilityState.CANDIDATE, PrinterIdentificationResult.fromEvidence("Speaker", setOf(opp), false, null).compatibility)
        assertEquals(CompatibilityState.CANDIDATE, PrinterIdentificationResult.fromEvidence("Speaker", setOf(spp), false, null).compatibility)
    }

    @Test fun bothRequiredServicesMatchWithoutVerifyingProtocol() {
        assertEquals(CompatibilityState.SERVICE_MATCHED, PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), false, null).compatibility)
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

    @Test fun automaticSelectionNeverFallsBackToFirstGenericBluetoothDevice() {
        assertNull(choosePrinterId(emptyList(), emptyList(), null, null))
        assertEquals("pd221", choosePrinterId(emptyList(), listOf("pd221"), null, null))
        assertNull(choosePrinterId(listOf("p1", "p2"), emptyList(), null, null))
        assertEquals("p2", choosePrinterId(listOf("p1", "p2"), emptyList(), "p2", null))
    }

    @Test fun registeredEvidenceRestoresProtocolStateWithoutPromotingPrintValidation() {
        val record = PrinterRegistration("local-id", "unknown", null, null, "unknown", setOf(opp.toString(), spp.toString()),
            CompatibilityState.PROTOCOL_VERIFIED, response.joinToString("") { "%02x".format(it) }, 123L, "0.2.0-alpha.2", "1",
            PrintValidation.NOT_TESTED, 456L, true)
        assertEquals(CompatibilityState.PROTOCOL_VERIFIED, record.restoredIdentification().compatibility)
        assertEquals(ModelIdentity.UNKNOWN, record.restoredIdentification().modelIdentity)
        assertEquals(PrintValidation.NOT_TESTED, record.restoredIdentification().printValidation)
    }

    @Test fun corruptOrIncompletePersistedEvidenceCannotRestoreVerifiedState() {
        val record = PrinterRegistration("local-id", "unknown", null, null, "unknown", setOf(opp.toString()),
            CompatibilityState.PROTOCOL_VERIFIED, "0102", 123L, "0.2.0-alpha.2", "1",
            PrintValidation.NOT_TESTED, null, true)
        assertNotEquals(CompatibilityState.PROTOCOL_VERIFIED, record.restoredIdentification().compatibility)
    }

    @Test fun oldProtocolVersionRequiresRevalidation() {
        val record = PrinterRegistration("local-id", "unknown", null, null, "unknown", setOf(opp.toString(), spp.toString()),
            CompatibilityState.PROTOCOL_VERIFIED, response.joinToString("") { "%02x".format(it) }, 123L, "old-app", "0",
            PrintValidation.NOT_TESTED, 456L, true)
        assertEquals(CompatibilityState.SERVICE_MATCHED, record.restoredIdentification().compatibility)
    }

    @Test fun refreshAndSdpWeakEvidenceCannotDowngradeSameVerifiedPrinter() {
        val verified = PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), true, response)
        val refreshResult = PrinterIdentificationResult.fromEvidence("unknown", emptySet(), false, null)
        assertEquals(CompatibilityState.PROTOCOL_VERIFIED,
            mergeVerificationState("printer-a", "printer-a", verified, refreshResult)?.compatibility)
        assertEquals(CompatibilityState.UNKNOWN,
            mergeVerificationState("printer-a", "printer-b", verified, refreshResult)?.compatibility)
    }

    @Test fun observedMismatchCanInvalidatePreviousVerification() {
        val verified = PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), true, response)
        val mismatch = verified.copy(compatibility = CompatibilityState.INCOMPATIBLE)
        assertEquals(CompatibilityState.INCOMPATIBLE,
            mergeVerificationState("printer-a", "printer-a", verified, mismatch)?.compatibility)
    }

    @Test fun lifecycleRefreshIgnoresDuplicatePermissionEventsButRunsOnResumeOrGrant() {
        assertFalse(shouldReconcilePrinterLifecycle(true, true, true))
        assertTrue(shouldReconcilePrinterLifecycle(false, true, true))
        assertTrue(shouldReconcilePrinterLifecycle(true, false, true))
    }

    @Test fun autoConnectRequiresSavedVerificationPermissionForegroundAndNoExistingSocket() {
        assertTrue(shouldAutoConnectRegisteredPrinter(CompatibilityState.PROTOCOL_VERIFIED, true, true, false))
        assertFalse(shouldAutoConnectRegisteredPrinter(CompatibilityState.SERVICE_MATCHED, true, true, false))
        assertFalse(shouldAutoConnectRegisteredPrinter(CompatibilityState.PROTOCOL_VERIFIED, false, true, false))
        assertFalse(shouldAutoConnectRegisteredPrinter(CompatibilityState.PROTOCOL_VERIFIED, true, false, false))
        assertFalse(shouldAutoConnectRegisteredPrinter(CompatibilityState.PROTOCOL_VERIFIED, true, true, true))
    }

    @Test fun discoveryNeverClassifiesPrintingWithoutExplicitPrintEvidence() {
        val result = PrinterIdentificationResult.fromEvidence("unknown", setOf(opp, spp), true, response)
        assertEquals(PrintValidation.NOT_TESTED, result.printValidation)
    }

    @Test fun pd221ProfileSeparatesVerifiedReadSupportFromUnknownMutationAndPrintCapabilities() {
        val capabilities = PrinterProfileRegistry.PD221.capabilities
        assertEquals(CapabilitySupport.SUPPORTED, capabilities.deviceInfoRead)
        assertEquals(CapabilitySupport.UNVERIFIED, capabilities.settingsRead)
        assertEquals(CapabilitySupport.UNVERIFIED, capabilities.settingsChange)
        assertEquals(CapabilitySupport.UNVERIFIED, capabilities.firmwareUpdate)
        assertEquals(PrintValidation.NOT_TESTED, capabilities.printValidation)
        assertTrue(capabilities.batteryPresentation.contains("unit unverified"))
    }

    @Test fun acceptedImageTransferRemainsDistinctFromPhysicalPrintVerification() {
        val result = PrinterIdentificationResult.fromEvidence(
            "unknown", setOf(opp, spp), true, response, userConfirmedModel = "PD221",
            printValidation = PrintValidation.TRANSFER_VERIFIED,
        )
        assertEquals(PrintValidation.TRANSFER_VERIFIED, result.printValidation)
        assertNotEquals(PrintValidation.PRINT_VERIFIED, result.printValidation)
    }

    @Test fun pc389ModelsResolveOnlyToGeometryProfileWithoutAssumingTransportOrPrintSupport() {
        listOf("PC389P", "PC389S", "PC389SL").forEach {
            assertEquals(PrinterProfileRegistry.PC389, PrinterProfileRegistry.profileForModel(it))
        }
        assertEquals(null, PrinterProfileRegistry.profileForModel(null))
        assertEquals(null, PrinterProfileRegistry.profileForModel("unknown"))
        val profile = PrinterProfileRegistry.PC389
        assertEquals(PrintMediaProfiles.PC389_DYE_SUBLIMATION, profile.printMedia)
        assertEquals(CapabilitySupport.UNVERIFIED, profile.imageTransfer)
        assertNull(profile.capabilities.oppUuid)
        assertNull(profile.capabilities.sppUuid)
        assertEquals(CapabilitySupport.UNVERIFIED, profile.capabilities.supportsObexConnect)
        assertEquals(PrintValidation.NOT_TESTED, profile.capabilities.printValidation)
        assertTrue(PrinterProfileRegistry.candidates("PC389P", emptySet()).contains(profile))
    }

    @Test fun registrationUsesConfirmedModelAndMatchingProfileBeforeApplyingMediaGeometry() {
        val record = PrinterRegistration("local", "PC389P", null, "PC389P", PrinterProfileRegistry.PC389.id, emptySet(),
            CompatibilityState.UNKNOWN, null, null, "0.5", "1", PrintValidation.NOT_TESTED, null, false)
        assertEquals(PrinterProfileRegistry.PC389, PrinterProfileRegistry.profileForRegistration(record))
        assertNull(PrinterProfileRegistry.profileForRegistration(record.copy(confirmedModel = null)))
        assertNull(PrinterProfileRegistry.profileForRegistration(record.copy(profileId = PrinterProfileRegistry.PD221.id)))
    }

    @Test fun confirmingDifferentModelInvalidatesThePreviousProtocolEvidence() {
        val verifiedPd221 = PrinterRegistration("local", "printer", null, "PD221", PrinterProfileRegistry.PD221.id,
            setOf(opp.toString(), spp.toString()), CompatibilityState.PROTOCOL_VERIFIED,
            response.joinToString("") { "%02x".format(it) }, 100L, "0.5", "1", PrintValidation.TRANSFER_VERIFIED, 200L, true)
        val pc389 = verifiedPd221.withConfirmedModel("PC389S")
        assertEquals(PrinterProfileRegistry.PC389.id, pc389.profileId)
        assertEquals(CompatibilityState.UNKNOWN, pc389.compatibility)
        assertNull(pc389.evidenceHex)
        assertNull(pc389.validatedAt)
        assertEquals(PrintValidation.NOT_TESTED, pc389.printValidation)
        assertEquals(CompatibilityState.PROTOCOL_VERIFIED, verifiedPd221.withConfirmedModel("PD221").compatibility)
    }
}
