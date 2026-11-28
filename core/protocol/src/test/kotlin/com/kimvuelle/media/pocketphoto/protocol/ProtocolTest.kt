package com.kimvuelle.media.pocketphoto.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    @Test fun obexConnectPacketUsesBigEndianLengthAndMaxPacket() {
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0, 7, 0x10, 0, 0x10, 0), ObexProtocol.connectRequest())
    }

    @Test fun obexDisconnectIncludesConnectionId() {
        assertArrayEquals(byteArrayOf(0x81.toByte(), 0, 8, 0xCB.toByte(), 0x12, 0x34, 0x56, 0x78), ObexProtocol.disconnectRequest(0x12345678))
    }

    @Test fun connectResponseNegotiatesPacketAndConnectionId() {
        val bytes = byteArrayOf(0xA0.toByte(), 0, 12, 0x10, 0, 0x08, 0, 0xCB.toByte(), 0, 0, 0, 7)
        val response = ObexProtocol.parseConnectResponse(ObexProtocol.Packet(0xA0, bytes))
        assertEquals(2048, response.maxPacketSize)
        assertEquals(7L, response.connectionId)
    }

    @Test fun packetReaderHandlesFragmentedInput() {
        val source = object : InputStream() {
            private val delegate = ByteArrayInputStream(byteArrayOf(0xA0.toByte(), 0, 3))
            override fun read(): Int = delegate.read()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = delegate.read(buffer, offset, minOf(1, length))
        }
        assertEquals(0xA0, ObexProtocol.readPacket(source).code)
    }

    @Test fun packetReaderRejectsLengthOverLimit() {
        assertThrows(ProtocolException::class.java) {
            ObexProtocol.readPacket(ByteArrayInputStream(byteArrayOf(0xA0.toByte(), 0x20, 0)), maxPacketBytes = 1024)
        }
    }

    @Test fun packetReaderRejectsTruncatedPacket() {
        assertThrows(IOException::class.java) {
            ObexProtocol.readPacket(ByteArrayInputStream(byteArrayOf(0xA0.toByte(), 0, 5, 1)))
        }
    }

    @Test fun obexHeaderParserRejectsTruncatedSequenceAndInvalidLength() {
        assertThrows(ProtocolException::class.java) {
            ObexPacketCodec.parseHeaders(byteArrayOf(0xA0.toByte(), 0, 4, 0x42, 0, 2))
        }
        assertThrows(ProtocolException::class.java) {
            ObexPacketCodec.parseHeaders(byteArrayOf(0xA0.toByte(), 0, 4, 0x42, 0, 8))
        }
    }

    @Test fun sppRequestMatchesApkFixture() {
        assertEquals(SppDeviceInfoProtocol.DEVICE_INFO_REQUEST_HEX, SppDeviceInfoProtocol.deviceInfoRequest().joinToString("") { "%02x".format(it) })
    }

    @Test fun sppParserReturnsRawBatteryAndMasksMac() {
        val frame = ByteArray(32).also {
            it[0] = 0x55; it[1] = 0x55; it[2] = 1; it[4] = 3
            it[7] = 3; it[8] = 0x01; it[9] = 0x02; it[11] = 0xFE.toByte()
            it[14] = 1; it[15] = 2; it[16] = 3; it[17] = 4; it[18] = 5; it[19] = 6
            it[20] = 1; it[21] = 2; it[22] = 3; it[29] = 0x04; it[30] = 0x00
        }
        val info = SppDeviceInfoProtocol.parseDeviceInfo(frame)
        assertEquals(3, info.statusCode)
        assertEquals("1.2.3", info.firmwareVersion)
        assertEquals(254, info.batteryRaw)
        assertEquals(258, info.printCount)
        assertEquals(1024, info.sppMaxPayload)
        assertArrayEquals(frame.copyOf().also { for (i in 14..19) it[i] = 0 }, SppDeviceInfoProtocol.maskMac(frame))
        assertEquals("**:**:**:**:**:**", info.maskedMac)
    }

    @Test fun sppParserRejectsShortAndUnknownFrames() {
        assertThrows(ProtocolException::class.java) { SppDeviceInfoProtocol.parseDeviceInfo(ByteArray(30)) }
        val unknown = ByteArray(32).also { it[0] = 0x55; it[1] = 0x55; it[2] = 1; it[4] = 9 }
        assertThrows(ProtocolException::class.java) { SppDeviceInfoProtocol.parseDeviceInfo(unknown) }
    }

    @Test fun sppParserAcceptsKnownShortVariantAndRejectsOversizedResponse() {
        val known = ByteArray(31).also { it[0] = 0x55; it[1] = 0x55; it[2] = 1; it[4] = 3 }
        val parsed = SppDeviceInfoProtocol.parseDeviceInfo(known)
        assertEquals(0, parsed.statusCode)
        assertEquals("No error reported", SppDeviceInfoProtocol.statusDefinition(parsed.statusCode).userMeaning)
        assertEquals(true, SppDeviceInfoProtocol.statusDefinition(parsed.statusCode).pd221Observed)
        assertEquals("Unknown status (250)", SppDeviceInfoProtocol.statusDefinition(250).userMeaning)
        assertEquals(0, parsed.batteryRaw)
        assertThrows(ProtocolException::class.java) { SppDeviceInfoProtocol.parseDeviceInfo(ByteArray(33)) }
    }

    @Test fun diagnosticPrivacyRedactsMacTextAndSppBytes() {
        assertEquals("printer **:**:**:**:**:** failed", DiagnosticPrivacy.redactMacAddresses("printer 01:23:45:67:89:AB failed"))
        val response = ByteArray(32) { it.toByte() }
        val masked = DiagnosticPrivacy.maskSppMac(response)
        assertArrayEquals(byteArrayOf(14, 15, 16, 17, 18, 19), response.copyOfRange(14, 20))
        assertArrayEquals(ByteArray(6), masked.copyOfRange(14, 20))
    }

    @Test fun pocketPhotoNfcParserRequiresExactUriAndStandardTextRecord() {
        val address = "AA:BB:CC:DD:EE:FF"
        val uri = uriRecord(PocketPhotoNfcParser.POCKET_PHOTO_URI)
        val text = textRecord(address, "en", utf8 = true)
        assertEquals(address, PocketPhotoNfcParser.parse(listOf(uri, text)).getOrThrow().bluetoothAddress)
        assertTrue(PocketPhotoNfcParser.parse(listOf(uri, textRecord(address, "en", utf8 = false))).isSuccess)
        assertTrue(PocketPhotoNfcParser.parse(listOf(uriRecord("https://example.org"), text)).isFailure)
    }

    @Test fun pocketPhotoNfcParserRejectsTruncatedLanguageAndConflictingAddresses() {
        val uri = uriRecord(PocketPhotoNfcParser.POCKET_PHOTO_URI)
        val good = textRecord("AA:BB:CC:DD:EE:FF", "en", utf8 = true)
        assertTrue(PocketPhotoNfcParser.parse(listOf(uri, NdefRecordData(1, byteArrayOf(0x54), byteArrayOf(5, 101)))).isFailure)
        assertTrue(PocketPhotoNfcParser.parse(listOf(uri, good, textRecord("00:11:22:33:44:55", "en", utf8 = true))).isFailure)
        assertTrue(PocketPhotoNfcParser.parse(listOf(uri, textRecord("not a bluetooth address", "en", utf8 = true))).isFailure)
    }

    @Test fun nfcCoordinatorRequiresBondAndVerificationAndAvoidsDuplicateConnection() {
        val address = "AA:BB:CC:DD:EE:FF"
        assertEquals(NfcPrinterAction.PAIR_REQUIRED, NfcPrinterConnectionCoordinator.decide(address, emptySet(), emptySet(), null, false))
        assertEquals(NfcPrinterAction.SELECT_FOR_REGISTRATION, NfcPrinterConnectionCoordinator.decide(address, setOf(address), emptySet(), null, false))
        assertEquals(NfcPrinterAction.CONNECT_VERIFIED, NfcPrinterConnectionCoordinator.decide(address, setOf(address), setOf(address), null, false))
        assertEquals(NfcPrinterAction.ALREADY_CONNECTED, NfcPrinterConnectionCoordinator.decide(address, setOf(address), setOf(address), address, true))
        assertEquals(NfcPrinterAction.CONNECT_VERIFIED, NfcPrinterConnectionCoordinator.decide(address, setOf(address), setOf(address), address, false))
    }

    private fun uriRecord(uri: String): NdefRecordData {
        val prefixes = listOf("", "http://www.", "https://www.", "http://", "https://")
        val prefixIndex = prefixes.indexOfLast { uri.startsWith(it) }
        return NdefRecordData(1, byteArrayOf(0x55), byteArrayOf(prefixIndex.toByte()) + uri.removePrefix(prefixes[prefixIndex]).toByteArray())
    }

    private fun textRecord(text: String, language: String, utf8: Boolean): NdefRecordData {
        val languageBytes = language.toByteArray(Charsets.US_ASCII)
        val charset = if (utf8) Charsets.UTF_8 else Charsets.UTF_16
        val value = text.toByteArray(charset)
        val status = languageBytes.size or if (utf8) 0 else 0x80
        return NdefRecordData(1, byteArrayOf(0x54), byteArrayOf(status.toByte()) + languageBytes + value)
    }

    @Test fun fakeTransportObexSessionDoesConnectAndDisconnectOnly() {
        val connectResponse = byteArrayOf(0xA0.toByte(), 0, 7, 0x10, 0, 0x10, 0)
        val disconnectResponse = byteArrayOf(0xA0.toByte(), 0, 3)
        val fake = FakeConnection(connectResponse + disconnectResponse)
        val result = ObexDiagnosticSession().connectAndDisconnect(fake)
        assertEquals(0xA0, result.connectResponseCode)
        assertEquals(0xA0, result.disconnectResponseCode)
        assertEquals(4096, result.negotiatedMaxPacketSize)
        assertEquals(10, fake.outputBytes.size)
    }

    private class FakeConnection(inputBytes: ByteArray) : ByteConnection {
        override val isConnected: Boolean = true
        override val input: InputStream = ByteArrayInputStream(inputBytes)
        private val sink = ByteArrayOutputStream()
        val outputBytes get() = sink.toByteArray()
        override val output: OutputStream = sink
        override fun close() = Unit
    }
}
