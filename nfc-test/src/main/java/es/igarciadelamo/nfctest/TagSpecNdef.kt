package es.igarciadelamo.nfctest

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import java.util.Base64

/** Builds the real NDEF payload for a [TagSpec]. */
public fun TagSpec.toNdefMessage(): NdefMessage = NdefMessage(records.map { it.toNdefRecord() }.toTypedArray())

private fun TagRecord.toNdefRecord(): NdefRecord = when (this) {
    is TagRecord.Uri -> NdefRecord.createUri(value)
    is TagRecord.Text -> NdefRecord.createTextRecord(lang, text)
    is TagRecord.Mime -> NdefRecord.createMime(mime, decode(valueBase64))
    is TagRecord.External -> NdefRecord.createExternal(domain, typeName, decode(valueBase64))
}

private fun decode(valueBase64: String): ByteArray = Base64.getDecoder().decode(valueBase64)

/**
 * Fabricates a discovery-only tag, using the cheapest [TagStrategy] that
 * self-checks. The tag has no real `INfcTag`, so NDEF I/O and `connect()` fail;
 * use `Ndef.get(tag).cachedNdefMessage` for the payload.
 *
 * @throws IllegalArgumentException if the UID length or an NDEF record is invalid.
 * @throws IllegalStateException if no strategy can produce a valid tag on this device.
 */
public fun TagSpec.toTag(): Tag = TagFactory.create(
    uid = uid,
    ndef = toNdefMessage(),
    readOnly = readOnly,
    strategy = TagStrategy.AUTO,
)

/**
 * Fabricates a tag with explicit operations. [TagBehavior.NDEF_READ] enables
 * in-memory NDEF connect/read/close on supported APIs, never real tag I/O.
 *
 * @throws UnsupportedOperationException when NDEF_READ is requested on an unsupported API.
 */
public fun TagSpec.toTag(behavior: TagBehavior): Tag = TagFactory.create(
    uid = uid,
    ndef = toNdefMessage(),
    readOnly = readOnly,
    behavior = behavior,
)
