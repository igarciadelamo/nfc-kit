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
import es.igarciadelamo.nfctest.internal.NdefReadService
import es.igarciadelamo.nfctest.internal.ParcelLayout
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the actual library implementation, not a test-only Binder double. */
@RunWith(AndroidJUnit4::class)
class NdefReadTagTest {
    @Before
    fun requireNormalHiddenApiPolicy() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        for (key in listOf("hidden_api_policy", "hidden_api_policy_pre_p_apps", "hidden_api_policy_p_apps")) {
            val policy = Settings.Global.getString(resolver, key)
            assertTrue("$key=$policy relaxes hidden API enforcement", policy in listOf(null, "-1", "2"))
            Log.i("NdefReadContract", "API ${Build.VERSION.SDK_INT}: $key=$policy")
        }
    }

    @Test
    fun defaultAndExplicitDiscoveryTagsStillCannotConnect() {
        for (tag in listOf(
            TagFactory.create(UID, message("hello")),
            TagFactory.create(UID, message("hello"), behavior = TagBehavior.DISCOVERY_ONLY),
        )) {
            val ndef = requireNotNull(Ndef.get(tag))
            assertThrows(Exception::class.java) { ndef.connect() }
            assertFalse(ndef.isConnected)
            assertArrayEquals(message("hello").toByteArray(), ndef.cachedNdefMessage!!.toByteArray())
        }
    }

    @Test
    fun publicFactoryConnectsReadsAndCloses() {
        val payload = message("read through Binder")
        val ndef = ndef(payload)
        assertFalse("Factory self-check must leave the tag disconnected", ndef.isConnected)
        try {
            ndef.connect()
            assertTrue(ndef.isConnected)
            assertArrayEquals(payload.toByteArray(), ndef.ndefMessage!!.toByteArray())
        } finally {
            ndef.close()
        }
        assertFalse(ndef.isConnected)
    }

    @Test
    fun liveReadUsesTheLibraryServiceRatherThanTheDiscoveryCache() {
        val cached = message("cached snapshot")
        val live = message("actual Binder response")
        val parcel = Parcel.obtain()
        val tag = try {
            // Deliberately different cache/read data proves the framework takes
            // the I/O path. All other contract tests use the public factory.
            ParcelLayout.forSdkInt().writeToParcel(
                parcel,
                UID,
                TagFactory.techCodesFor(cached),
                TagFactory.techExtrasFor(cached, false),
                NdefReadService(live),
            )
            parcel.setDataPosition(0)
            Tag.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
        val ndef = requireNotNull(Ndef.get(tag))
        assertArrayEquals(cached.toByteArray(), ndef.cachedNdefMessage!!.toByteArray())
        ndef.use {
            it.connect()
            assertArrayEquals(live.toByteArray(), it.ndefMessage!!.toByteArray())
        }
    }

    @Test
    fun readingBeforeConnectFails() {
        assertThrows(IllegalStateException::class.java) { ndef().ndefMessage }
    }

    @Test
    fun readingAfterCloseFails() {
        val ndef = ndef()
        ndef.connect()
        ndef.close()
        assertFalse(ndef.isConnected)
        assertThrows(IllegalStateException::class.java) { ndef.ndefMessage }
    }

    @Test
    fun closeWithoutConnectAndRepeatedCloseAreSafe() {
        val ndef = ndef()
        ndef.close()
        ndef.close()
        assertFalse(ndef.isConnected)
    }

    @Test
    fun connectionCanBeOpenedAgainAfterClose() {
        val payload = message("hello")
        val ndef = ndef(payload)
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
    fun writesFailRegardlessOfWritabilityMetadata() {
        val original = message("original")
        for (readOnly in listOf(false, true)) {
            val ndef = requireNotNull(Ndef.get(tag(original, readOnly)))
            assertEquals(!readOnly, ndef.isWritable)
            ndef.use {
                it.connect()
                assertThrows(IOException::class.java) { it.writeNdefMessage(message("replacement")) }
                assertArrayEquals(original.toByteArray(), it.ndefMessage!!.toByteArray())
            }
        }
    }

    @Test
    fun unsupportedNdefOperationsFailExplicitly() {
        ndef().use {
            assertThrows(UnsupportedOperationException::class.java) { it.canMakeReadOnly() }
            it.connect()
            assertThrows(UnsupportedOperationException::class.java) { it.makeReadOnly() }
        }
    }

    @Test
    fun nfcAConnectionIsNotAccidentallySupported() {
        val tag = tag()
        val nfcA = requireNotNull(NfcA.get(tag))
        assertThrows(UnsupportedOperationException::class.java) { nfcA.connect() }
        assertFalse(nfcA.isConnected)
        requireNotNull(Ndef.get(tag)).use {
            it.connect()
            assertTrue(it.isConnected)
        }
    }

    @Test
    fun tagsKeepIndependentPayloadsAndConnections() {
        val first = ndef(message("first"))
        val second = ndef(message("second"))
        try {
            first.connect()
            second.connect()
            assertArrayEquals(message("first").toByteArray(), first.ndefMessage!!.toByteArray())
            first.close()
            assertFalse(first.isConnected)
            assertTrue(second.isConnected)
            assertArrayEquals(message("second").toByteArray(), second.ndefMessage!!.toByteArray())
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun parcelCopyStartsDisconnectedAndClosingItDoesNotDisconnectTheOriginal() {
        val originalTag = tag()
        val original = requireNotNull(Ndef.get(originalTag))
        original.use {
            it.connect()
            val copy = requireNotNull(Ndef.get(parcelCopy(originalTag)))
            assertFalse(copy.isConnected)
            assertThrows(IllegalStateException::class.java) { copy.ndefMessage }
            copy.use { cloned ->
                cloned.connect()
                assertArrayEquals(it.ndefMessage!!.toByteArray(), cloned.ndefMessage!!.toByteArray())
            }
            assertTrue("A copy must not own another copy's connection", it.isConnected)
            assertArrayEquals(message("hello").toByteArray(), it.ndefMessage!!.toByteArray())
        }
    }

    @Test
    fun copiesCanReadConcurrentlyWithoutSharingConnectionState() {
        val original = tag()
        val copies = listOf(original, parcelCopy(original))
        val start = CountDownLatch(1)
        val worker = Executors.newFixedThreadPool(2)
        try {
            val results = copies.map { copy ->
                worker.submit<ByteArray> {
                    requireNotNull(Ndef.get(copy)).use {
                        it.connect()
                        assertTrue(start.await(5, TimeUnit.SECONDS))
                        repeat(20) { _ ->
                            assertArrayEquals(message("hello").toByteArray(), it.ndefMessage!!.toByteArray())
                        }
                        it.ndefMessage!!.toByteArray()
                    }
                }
            }
            start.countDown()
            for (result in results) assertArrayEquals(message("hello").toByteArray(), result.get(5, TimeUnit.SECONDS))
        } finally {
            worker.shutdownNow()
        }
    }

    @Test
    fun reflectionCannotSilentlyDowngradeReadableTags() {
        assertThrows(UnsupportedOperationException::class.java) {
            TagFactory.create(
                UID,
                message("hello"),
                strategy = TagStrategy.REFLECTION,
                behavior = TagBehavior.NDEF_READ,
            )
        }
    }

    @Test
    fun unimplementedTransceiveTransactionFailsExplicitly() {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken("android.nfc.INfcTag")
            data.writeInt(NdefReadService.SERVICE_HANDLE)
            data.writeByteArray(byteArrayOf(0x30, 0x00))
            data.writeInt(0)
            assertTrue(NdefReadService(message("hello")).transact(IBinder.FIRST_CALL_TRANSACTION + 5, data, reply, 0))
            assertThrows(UnsupportedOperationException::class.java) { reply.readException() }
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    @Test
    fun uidAndNdefMetadataArePreserved() {
        for (size in listOf(4, 7, 10)) {
            val uid = ByteArray(size) { it.toByte() }
            val tag = TagFactory.create(uid, message("hello"), readOnly = true, behavior = TagBehavior.NDEF_READ)
            assertArrayEquals(uid, tag.id)
            val ndef = requireNotNull(Ndef.get(tag))
            assertEquals(Ndef.NFC_FORUM_TYPE_2, ndef.type)
            assertFalse(ndef.isWritable)
            assertTrue(ndef.maxSize >= message("hello").toByteArray().size)
        }
    }

    private fun tag(payload: NdefMessage = message("hello"), readOnly: Boolean = false): Tag =
        TagFactory.create(UID, payload, readOnly = readOnly, behavior = TagBehavior.NDEF_READ)

    private fun ndef(payload: NdefMessage = message("hello")): Ndef = requireNotNull(Ndef.get(tag(payload)))

    private fun parcelCopy(tag: Tag): Tag {
        val parcel = Parcel.obtain()
        return try {
            tag.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            Tag.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }

    private fun message(value: String): NdefMessage =
        NdefMessage(NdefRecord.createMime("text/vcard", value.toByteArray(Charsets.UTF_8)))

    private companion object {
        val UID = byteArrayOf(0x01, 0x02, 0x03, 0x04)
    }
}
