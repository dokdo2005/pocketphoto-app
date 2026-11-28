package com.kimvuelle.media.pocketphoto.protocol

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class NdefRecordData(val tnf: Int, val type: ByteArray, val payload: ByteArray)
data class PocketPhotoNfcIdentity(val bluetoothAddress: String)

enum class NfcPrinterAction { PAIR_REQUIRED, SELECT_FOR_REGISTRATION, CONNECT_VERIFIED, ALREADY_CONNECTED }

object NfcPrinterConnectionCoordinator {
    fun decide(
        address: String,
        pairedAddresses: Set<String>,
        verifiedAddresses: Set<String>,
        selectedAddress: String?,
        bothSocketsConnected: Boolean,
    ): NfcPrinterAction {
        val id = address.uppercase(java.util.Locale.ROOT)
        if (pairedAddresses.none { it.equals(id, true) }) return NfcPrinterAction.PAIR_REQUIRED
        if (verifiedAddresses.none { it.equals(id, true) }) return NfcPrinterAction.SELECT_FOR_REGISTRATION
        if (id.equals(selectedAddress, true) && bothSocketsConnected) return NfcPrinterAction.ALREADY_CONNECTED
        return NfcPrinterAction.CONNECT_VERIFIED
    }
}

object PocketPhotoNfcParser {
    const val POCKET_PHOTO_URI = "https://play.google.com/store/apps/details?id=com.lge.media.lgpocketphoto"
    private val uriPrefixes = listOf(
        "", "http://www.", "https://www.", "http://", "https://", "tel:", "mailto:", "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://", "sftp://", "smb://", "nfs://", "ftp://", "dav://", "news:", "telnet://", "imap:", "rtsp://", "urn:", "pop:", "sip:", "sips:", "tftp:", "btspp://", "btl2cap://", "btgoep://", "tcpobex://", "irdaobex://", "file://", "urn:epc:id:", "urn:epc:tag:", "urn:epc:pat:", "urn:epc:raw:", "urn:epc:", "urn:nfc:"
    )

    fun parse(records: List<NdefRecordData>): Result<PocketPhotoNfcIdentity> = runCatching {
        require(records.isNotEmpty()) { "Empty NDEF message" }
        val uris = records.mapNotNull(::uriOf)
        require(POCKET_PHOTO_URI in uris) { "Pocket Photo app URI not found" }
        val addresses = records.mapNotNull(::textOf).mapNotNull { value ->
            value.takeIf { it.matches(Regex("(?i)^[0-9a-f]{2}(?::[0-9a-f]{2}){5}$")) }
                ?.uppercase(java.util.Locale.ROOT)
        }.distinct()
        require(addresses.isNotEmpty()) { "Bluetooth address text record not found" }
        require(addresses.size == 1) { "Conflicting Bluetooth address records" }
        PocketPhotoNfcIdentity(addresses.single())
    }

    private fun uriOf(record: NdefRecordData): String? {
        if (record.tnf != 1 || !record.type.contentEquals(byteArrayOf(0x55))) return null
        require(record.payload.isNotEmpty()) { "Truncated URI record" }
        val prefix = uriPrefixes.getOrNull(record.payload[0].toInt() and 0xff)
            ?: throw IllegalArgumentException("Unknown URI prefix code")
        val suffix = decode(record.payload.copyOfRange(1, record.payload.size), StandardCharsets.UTF_8)
        return prefix + suffix
    }

    private fun textOf(record: NdefRecordData): String? {
        if (record.tnf != 1 || !record.type.contentEquals(byteArrayOf(0x54))) return null
        val payload = record.payload
        require(payload.isNotEmpty()) { "Truncated Text record" }
        val status = payload[0].toInt() and 0xff
        require(status and 0x40 == 0) { "Reserved Text status bit is set" }
        val languageLength = status and 0x3f
        require(languageLength > 0 && payload.size > 1 + languageLength) { "Truncated Text language or content" }
        val language = decode(payload.copyOfRange(1, 1 + languageLength), StandardCharsets.US_ASCII)
        require(language.matches(Regex("(?i)^[a-z]{2,8}(-[a-z0-9]{1,8})*$"))) { "Invalid Text language code" }
        val charset = if (status and 0x80 == 0) StandardCharsets.UTF_8 else StandardCharsets.UTF_16
        return decode(payload.copyOfRange(1 + languageLength, payload.size), charset)
    }

    private fun decode(bytes: ByteArray, charset: java.nio.charset.Charset): String =
        charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
}
