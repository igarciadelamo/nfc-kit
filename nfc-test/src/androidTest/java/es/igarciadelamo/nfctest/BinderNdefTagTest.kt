package es.igarciadelamo.nfctest

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.provider.Settings
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.igarciadelamo.nfcreader.TagCallback
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runtime evidence for #78 only; these tags never enter the shipped library. */
@RunWith(AndroidJUnit4::class)
class BinderNdefTagTest {
    @Before
    fun requireNormalHiddenApiPolicy() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        for (key in listOf("hidden_api_policy", "hidden_api_policy_pre_p_apps", "hidden_api_policy_p_apps")) {
            val policy = Settings.Global.getString(resolver, key)
            assertTrue("$key=$policy relaxes hidden API enforcement", policy in listOf(null, "-1", "2"))
            Log.i("BinderNdefSpike", "API ${Build.VERSION.SDK_INT}: $key=$policy")
        }
    }

    @Test
    fun connectReadCloseUsesBinderInsteadOfDiscoveryCache() {
        val cached = message("discovered")
        val live = message("read through Binder")
        val fixture = BinderNdefTag(cached, live)
        val ndef = requireNotNull(Ndef.get(fixture.tag))

        assertArrayEquals(cached.toByteArray(), ndef.cachedNdefMessage!!.toByteArray())
        assertFalse(ndef.isConnected)
        try {
            ndef.connect()
            assertTrue(ndef.isConnected)
            assertArrayEquals(live.toByteArray(), ndef.ndefMessage!!.toByteArray())
        } finally {
            ndef.close()
        }
        assertFalse(ndef.isConnected)
        assertTrue(
            fixture.service.calls.containsAll(
                listOf("connect", "isPresent", "isNdef", "ndefRead", "resetTimeouts", "reconnect"),
            ),
        )
        if (Build.VERSION.SDK_INT >= 34) assertTrue("Cookie was not checked", "isTagUpToDate" in fixture.service.calls)
    }

    @Test
    fun readerCallbackCanOfferTheReadPayloadFromAWorkerThread() {
        val payload = message("BEGIN:VCARD\nVERSION:3.0\nFN:Reader experiment\nEND:VCARD")
        val fixture = BinderNdefTag(payload)
        val worker = Executors.newSingleThreadExecutor()
        try {
            val offered = worker.submit<ByteArray?> {
                var received: ByteArray? = null
                val callback = TagCallback { tag ->
                    val ndef = requireNotNull(Ndef.get(tag))
                    try {
                        ndef.connect()
                        received = ndef.ndefMessage?.toByteArray()
                    } finally {
                        ndef.close()
                    }
                    assertFalse(ndef.isConnected)
                }
                callback.onTagDiscovered(fixture.tag)
                received
            }.get(5, TimeUnit.SECONDS)

            assertArrayEquals(payload.toByteArray(), offered)
        } finally {
            worker.shutdownNow()
        }
    }

    @Test
    fun readingBeforeConnectFails() {
        val fixture = BinderNdefTag(message("hello"))
        val ndef = requireNotNull(Ndef.get(fixture.tag))

        assertThrows(IllegalStateException::class.java) { ndef.ndefMessage }
        assertFalse("Read reached Binder without a connection", "ndefRead" in fixture.service.calls)
    }

    @Test
    fun readingAfterCloseFails() {
        val fixture = BinderNdefTag(message("hello"))
        val ndef = requireNotNull(Ndef.get(fixture.tag))
        ndef.connect()
        ndef.close()

        assertFalse(ndef.isConnected)
        assertThrows(IllegalStateException::class.java) { ndef.ndefMessage }
        assertFalse("Read reached Binder after close", "ndefRead" in fixture.service.calls)
    }

    @Test
    fun closeWithoutConnectAndRepeatedCloseAreSafe() {
        val ndef = requireNotNull(Ndef.get(BinderNdefTag(message("hello")).tag))

        ndef.close()
        ndef.close()

        assertFalse(ndef.isConnected)
    }

    @Test
    fun connectionCanBeOpenedAgainAfterClose() {
        val payload = message("hello")
        val ndef = requireNotNull(Ndef.get(BinderNdefTag(payload).tag))

        repeat(2) {
            try {
                ndef.connect()
                assertTrue(ndef.isConnected)
                assertArrayEquals(payload.toByteArray(), ndef.ndefMessage!!.toByteArray())
            } finally {
                ndef.close()
            }
            assertFalse(ndef.isConnected)
        }
    }

    @Test
    fun writesFailWithoutChangingTheReadPayload() {
        val original = message("original")
        val fixture = BinderNdefTag(original)
        val ndef = requireNotNull(Ndef.get(fixture.tag))

        assertTrue("Metadata must not be mistaken for write support", ndef.isWritable)
        try {
            ndef.connect()
            assertThrows(IOException::class.java) { ndef.writeNdefMessage(message("replacement")) }
            assertArrayEquals(original.toByteArray(), ndef.ndefMessage!!.toByteArray())
        } finally {
            ndef.close()
        }
        assertTrue("Write did not reach Binder", "ndefWrite" in fixture.service.calls)
    }

    @Test
    fun nfcAConnectionIsNotAccidentallySupported() {
        val tag = BinderNdefTag(message("hello")).tag
        val nfcA = requireNotNull(NfcA.get(tag))

        assertThrows(UnsupportedOperationException::class.java) { nfcA.connect() }
        assertFalse(nfcA.isConnected)

        val ndef = requireNotNull(Ndef.get(tag))
        try {
            ndef.connect()
            assertTrue(ndef.isConnected)
        } finally {
            ndef.close()
        }
    }

    @Test
    fun tagsKeepIndependentPayloadsAndConnections() {
        val firstPayload = message("first")
        val secondPayload = message("second")
        val first = requireNotNull(Ndef.get(BinderNdefTag(firstPayload).tag))
        val second = requireNotNull(Ndef.get(BinderNdefTag(secondPayload).tag))

        try {
            first.connect()
            second.connect()
            assertArrayEquals(firstPayload.toByteArray(), first.ndefMessage!!.toByteArray())
            assertArrayEquals(secondPayload.toByteArray(), second.ndefMessage!!.toByteArray())
            first.close()
            assertFalse(first.isConnected)
            assertTrue(second.isConnected)
            assertArrayEquals(secondPayload.toByteArray(), second.ndefMessage!!.toByteArray())
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun binderSurvivesTagParcelRoundTrip() {
        val payload = message("round trip")
        val fixture = BinderNdefTag(payload)
        val parcel = Parcel.obtain()
        val restored = try {
            fixture.tag.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            Tag.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
        val ndef = requireNotNull(Ndef.get(restored))

        try {
            ndef.connect()
            assertArrayEquals(payload.toByteArray(), ndef.ndefMessage!!.toByteArray())
        } finally {
            ndef.close()
        }
        assertTrue("Restored tag did not use the original Binder", "ndefRead" in fixture.service.calls)
    }

    @Test
    fun unimplementedTransceiveTransactionFailsExplicitly() {
        val fixture = BinderNdefTag(message("hello"))
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken("android.nfc.INfcTag")
            // INfcTag.transceive is the sixth AIDL operation.
            assertTrue(fixture.service.transact(IBinder.FIRST_CALL_TRANSACTION + 5, data, reply, 0))
            assertThrows(UnsupportedOperationException::class.java) { reply.readException() }
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun message(value: String): NdefMessage =
        NdefMessage(NdefRecord.createMime("text/vcard", value.toByteArray(Charsets.UTF_8)))
}
