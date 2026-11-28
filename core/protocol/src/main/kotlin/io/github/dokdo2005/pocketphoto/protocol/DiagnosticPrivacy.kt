package io.github.dokdo2005.pocketphoto.protocol

/** Small, platform-independent redaction helpers used by diagnostic logs and exports. */
object DiagnosticPrivacy {
    private val macAddress = Regex("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}")

    fun redactMacAddresses(text: String): String = macAddress.replace(text, "**:**:**:**:**:**")

    fun maskSppMac(response: ByteArray): ByteArray = response.copyOf().also { copy ->
        if (copy.size >= 20) for (index in 14..19) copy[index] = 0
    }
}
