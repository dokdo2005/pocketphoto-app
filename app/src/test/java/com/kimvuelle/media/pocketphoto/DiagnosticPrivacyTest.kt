package com.kimvuelle.media.pocketphoto

import com.kimvuelle.media.pocketphoto.protocol.DiagnosticPrivacy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticPrivacyTest {
    @Test fun exportedDiagnosticTextRedactionRemovesMacAddressPatterns() {
        val candidateExportText = listOf(
            "printer 01:23:45:67:89:AB",
            "event=connect failed for 01:23:45:67:89:AB",
            "response=**:**:**:**:**:**",
        ).joinToString("\n")
        val redacted = DiagnosticPrivacy.redactMacAddresses(candidateExportText)
        assertFalse(Regex("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}").containsMatchIn(redacted))
        assertTrue(redacted.contains("**:**:**:**:**:**"))
    }
}
