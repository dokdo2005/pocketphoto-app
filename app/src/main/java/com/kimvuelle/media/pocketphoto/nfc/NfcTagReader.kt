package com.kimvuelle.media.pocketphoto.nfc

import android.nfc.Tag
import android.nfc.tech.Ndef
import com.kimvuelle.media.pocketphoto.protocol.NdefRecordData

class NfcTagReader {
    fun read(tag: Tag): List<NdefRecordData> {
        val ndef = Ndef.get(tag) ?: throw IllegalArgumentException("Tag does not expose NDEF")
        try {
            ndef.connect()
            val message = ndef.cachedNdefMessage
                ?: throw IllegalArgumentException("Tag has no NDEF message")
            return message.records.map { NdefRecordData(it.tnf.toInt(), it.type.copyOf(), it.payload.copyOf()) }
        } finally {
            runCatching { ndef.close() }
        }
    }
}
