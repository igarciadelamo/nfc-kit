package es.igarciadelamo.nfctest

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.os.Parcel
import es.igarciadelamo.nfctest.internal.ParcelLayout
import es.igarciadelamo.nfctest.internal.ParcelLayoutApi26To33
import es.igarciadelamo.nfctest.internal.ParcelLayoutApi34Plus
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifies the hand-written Parcel layout against the platform codec. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParcelLayoutRobolectricTest {

    private val uid = byteArrayOf(0x01, 0x02, 0x03, 0x04)
    private val message = NdefMessage(
        NdefRecord.createUri("https://example.com"),
        NdefRecord.createTextRecord("en", "hello"),
    )

    @Test
    fun layoutSelectionFollowsTheApiBoundary() {
        assertSame(ParcelLayoutApi26To33, ParcelLayout.forSdkInt(26))
        assertSame(ParcelLayoutApi26To33, ParcelLayout.forSdkInt(33))
        assertSame(ParcelLayoutApi34Plus, ParcelLayout.forSdkInt(34))
        assertSame(ParcelLayoutApi34Plus, ParcelLayout.forSdkInt(36))
    }

    @Test
    fun unsupportedApiIsRejected() {
        try {
            ParcelLayout.forSdkInt(25)
            fail("API 25 should be rejected")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("Unsupported SDK 25"))
        }
    }

    @Test
    fun api34LayoutSurvivesPlatformRoundTripByteForByte() {
        val techCodes = TagFactory.techCodesFor(message)
        val extras = TagFactory.techExtrasFor(message, readOnly = false)

        val layoutParcel = Parcel.obtain()
        val layoutBytes: ByteArray
        val tag: Tag
        try {
            ParcelLayout.forSdkInt(34).writeToParcel(layoutParcel, uid, techCodes, extras)
            layoutBytes = layoutParcel.marshall()
            layoutParcel.setDataPosition(0)
            tag = Tag.CREATOR.createFromParcel(layoutParcel)
        } finally {
            layoutParcel.recycle()
        }

        assertArrayEquals(uid, tag.id)
        assertTrue(tag.techList.contains(android.nfc.tech.NfcA::class.java.name))
        assertTrue(tag.techList.contains(android.nfc.tech.Ndef::class.java.name))

        val platformParcel = Parcel.obtain()
        val platformBytes: ByteArray
        try {
            tag.writeToParcel(platformParcel, 0)
            platformBytes = platformParcel.marshall()
        } finally {
            platformParcel.recycle()
        }

        assertArrayEquals(
            "Tag.writeToParcel should reproduce the hand-written API 34 layout",
            layoutBytes,
            platformBytes,
        )
    }
}
