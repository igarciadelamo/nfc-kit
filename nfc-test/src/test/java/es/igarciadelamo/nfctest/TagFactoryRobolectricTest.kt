package es.igarciadelamo.nfctest

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JVM coverage for the Parcel strategy, without an emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TagFactoryRobolectricTest {

    private val uid = byteArrayOf(0x01, 0x02, 0x03, 0x04)
    private val message = NdefMessage(
        NdefRecord.createUri("https://example.com"),
        NdefRecord.createTextRecord("en", "hello"),
    )

    @Test
    fun parcelStrategyBuildsReadableTag() {
        val tag = TagFactory.create(uid, message, strategy = TagStrategy.PARCEL)

        assertArrayEquals(uid, tag.id)
        assertTrue(tag.techList.contains(NfcA::class.java.name))
        assertTrue(tag.techList.contains(Ndef::class.java.name))

        val ndef = Ndef.get(tag)!!
        assertArrayEquals(message.toByteArray(), ndef.cachedNdefMessage!!.toByteArray())
        assertEquals(Ndef.NFC_FORUM_TYPE_2, ndef.type)
        assertTrue(ndef.isWritable)
        assertTrue(ndef.maxSize >= message.toByteArray().size)

        val nfcA = NfcA.get(tag)!!
        assertEquals(0.toShort(), nfcA.sak)
        assertArrayEquals(byteArrayOf(0x44, 0x00), nfcA.atqa)
    }

    @Test
    fun autoStrategyUsesParcelAndPassesSelfCheck() {
        val tag = TagFactory.create(uid, message, strategy = TagStrategy.AUTO)

        assertArrayEquals(uid, tag.id)
        val cached = Ndef.get(tag)!!.cachedNdefMessage!!
        assertArrayEquals(message.toByteArray(), cached.toByteArray())
    }

    @Test
    fun readOnlyIsReflectedInNdefMetadata() {
        val tag = TagFactory.create(uid, message, readOnly = true, strategy = TagStrategy.PARCEL)

        assertFalse(Ndef.get(tag)!!.isWritable)
    }

    @Test
    fun nfcAOnlyTagHasNoNdef() {
        val tag = TagFactory.createNfcAOnly(uid, strategy = TagStrategy.PARCEL)

        assertTrue(tag.techList.contains(NfcA::class.java.name))
        assertFalse(tag.techList.contains(Ndef::class.java.name))
        assertNull(Ndef.get(tag))
        assertTrue(NfcA.get(tag) != null)
    }

    @Test
    fun invalidUidIsRejected() {
        for (badUid in listOf(byteArrayOf(), byteArrayOf(0x01, 0x02), ByteArray(5), ByteArray(8))) {
            try {
                TagFactory.create(badUid, message, strategy = TagStrategy.PARCEL)
                throw AssertionError("uid of ${badUid.size} bytes should be rejected")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }
}
