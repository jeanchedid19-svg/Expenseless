package com.expenseless.app.data

import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

enum class NfcAvailability {
    AVAILABLE_ENABLED,
    AVAILABLE_DISABLED,
    UNSUPPORTED
}

/**
 * Platform NFC NDEF URI writer/availability helper (zero new Gradle deps).
 * Degrades gracefully on devices without NFC hardware.
 */
object NfcTagHelper {

    fun checkAvailability(context: Context): NfcAvailability {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
            ?: return NfcAvailability.UNSUPPORTED
        return if (adapter.isEnabled) {
            NfcAvailability.AVAILABLE_ENABLED
        } else {
            NfcAvailability.AVAILABLE_DISABLED
        }
    }

    fun writeUriTag(tag: Tag, uri: String): Result<Unit> = runCatching {
        require(uri.isNotBlank()) { "URI cannot be blank." }
        val record = NdefRecord.createUri(uri)
        val message = NdefMessage(arrayOf(record))
        val byteLen = message.toByteArray().size

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                require(ndef.isWritable) { "This NFC tag is read-only." }
                require(ndef.maxSize >= byteLen) {
                    "Tag capacity (${ndef.maxSize} B) is smaller than URI payload ($byteLen B)."
                }
                ndef.writeNdefMessage(message)
            } finally {
                runCatching { ndef.close() }
            }
            return@runCatching
        }

        val formatable = NdefFormatable.get(tag)
            ?: throw IllegalStateException("Tag does not support NDEF format.")
        formatable.connect()
        try {
            formatable.format(message)
        } finally {
            runCatching { formatable.close() }
        }
    }
}
