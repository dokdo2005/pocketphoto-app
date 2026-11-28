package io.github.dokdo2005.pocketphoto.protocol

enum class ValidationLevel { STATIC_VERIFIED, CAPTURE_VERIFIED, HARDWARE_VERIFIED, UNKNOWN }

data class SppDeviceInfo(
    val statusCode: Int,
    val statusLabel: String,
    val printCount: Int,
    val printMode: Int,
    val batteryRaw: Int,
    val firmwareVersion: String,
    val tmdVersion: String,
    val micomVersion: String,
    val sppMaxPayload: Int,
    val maskedMac: String = "**:**:**:**:**:**",
    val validationLevel: ValidationLevel = ValidationLevel.STATIC_VERIFIED,
)

object SppDeviceInfoProtocol {
    const val DEVICE_INFO_REQUEST_HEX = "55550000010055"
    const val REQUEST_BUFFER_SIZE = 32
    const val MIN_RESPONSE_SIZE = 31
    const val MAX_RESPONSE_SIZE = 32
    private val request = byteArrayOf(0x55, 0x55, 0, 0, 1, 0, 0x55)

    fun deviceInfoRequest(): ByteArray = request.copyOf()

    /**
     * Offsets are copied from the APK parser. A fixed 32-byte buffer is inferred from the APK's
     * SPP read path; actual PD221 framing has not been captured. Only a complete 31..32 byte
     * response with the known response prefix/type is accepted.
     */
    fun parseDeviceInfo(bytes: ByteArray): SppDeviceInfo {
        if (bytes.size !in MIN_RESPONSE_SIZE..MAX_RESPONSE_SIZE) {
            throw ProtocolException("Incomplete or oversized SPP device-info response (${bytes.size} bytes)")
        }
        if ((bytes[0].toInt() and 0xFF) != 0x55 || (bytes[1].toInt() and 0xFF) != 0x55 ||
            (bytes[2].toInt() and 0xFF) != 1 || (bytes[4].toInt() and 0xFF) != 3
        ) {
            throw ProtocolException("SPP response is not a recognized device-info frame")
        }
        val status = bytes[7].u8()
        val printCount = bytes.beUInt(8, 2)
        val battery = bytes[11].u8()
        val firmware = (20..22).joinToString(".") { bytes[it].u8().toString() }
        val tmd = (23..25).joinToString(".") { bytes[it].u8().toString() }
        val micom = (26..28).joinToString(".") { bytes[it].u8().toString(16).uppercase().padStart(2, '0') }
        val payload = bytes.beUInt(29, 2)
        return SppDeviceInfo(
            statusCode = status,
            statusLabel = statusDescription(status),
            printCount = printCount,
            printMode = bytes[10].u8(),
            batteryRaw = battery,
            firmwareVersion = firmware,
            tmdVersion = tmd,
            micomVersion = micom,
            sppMaxPayload = payload,
        )
    }

    fun maskMac(response: ByteArray): ByteArray {
        val copy = response.copyOf()
        if (copy.size >= 20) for (index in 14..19) copy[index] = 0
        return copy
    }

    fun statusDescription(code: Int): String = when (code) {
        0 -> "No error reported (APK mapping)"
        1 -> "Busy"
        2, 15 -> "Paper jam"
        3 -> "Empty / no paper (APK mapping; PD221 unverified)"
        4 -> "Wrong paper"
        5 -> "Data error"
        6 -> "Cover open"
        7 -> "System error"
        8 -> "Low battery"
        9 -> "Battery fault"
        10, 22 -> "High temperature / cooling"
        11 -> "Low temperature"
        12 -> "Status not described by APK"
        13 -> "File size limit"
        14 -> "Remove paper"
        16 -> "Camera cover closed"
        else -> "Unknown status ($code)"
    }
}

private fun Byte.u8(): Int = toInt() and 0xFF
private fun ByteArray.beUInt(offset: Int, length: Int): Int =
    (0 until length).fold(0) { acc, index -> (acc shl 8) or this[offset + index].u8() }
