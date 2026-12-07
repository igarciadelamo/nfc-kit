package es.igarciadelamo.nfctest

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import androidx.test.core.app.ApplicationProvider
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReader
import es.igarciadelamo.nfcreader.TagCallback
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** JVM coverage for the reader/auto delivery decisions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@Suppress("DEPRECATION")
class TagDispatcherTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "TagDispatcherTest").apply { isDaemon = true }
    }
    private val reader = InjectableNfcReader(FakeRealReader(), executor)
    private val tracker = ResumedActivityTracker()
    private val dispatcher = TagDispatcher(context, tracker, reader)
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val spec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"uri","value":"https://example.com"}]}""",
    )
    private val textSpec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"text","lang":"en","value":"hello"}]}""",
    )

    @After
    fun tearDown() {
        executor.shutdownNow()
    }

    @Test
    fun readerModeReturnsNoReaderWhenFlagsExcludeTheTag() {
        reader.enable(activity, TagCallback { }, flags = NfcAdapter.FLAG_READER_NFC_B)

        val result = dispatcher.dispatch(spec, DeliveryMode.READER)

        assertEquals(DeliveryResult.CODE_NO_READER, result.code)
        assertTrue(result.message.contains("exclude"))
    }

    @Test
    fun autoFallsBackToForegroundWhenFlagsExcludeTheTag() {
        tracker.onActivityResumed(activity)
        reader.enable(activity, TagCallback { }, flags = NfcAdapter.FLAG_READER_NFC_B)

        val result = dispatcher.dispatch(spec, DeliveryMode.AUTO)

        assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
        assertTrue(result.message.contains("foreground"))
    }

    @Test
    fun autoUsesReaderWhenFlagsAcceptTheTag() {
        val latch = CountDownLatch(1)
        reader.enable(activity, TagCallback { latch.countDown() }, flags = NfcAdapter.FLAG_READER_NFC_A)

        val result = dispatcher.dispatch(spec, DeliveryMode.AUTO)

        assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
        assertTrue(result.message.contains("reader"))
        assertTrue("reader callback did not run", latch.await(2, TimeUnit.SECONDS))
    }

    @Test
    fun foregroundTextOnlyUsesTagDiscovered() {
        tracker.onActivityResumed(activity)

        val result = dispatcher.dispatch(textSpec, DeliveryMode.FOREGROUND)

        assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(NfcAdapter.ACTION_TAG_DISCOVERED, started.action)
        assertNull(started.data)
        assertNull(started.type)
    }

    private class FakeRealReader : NfcReader {
        override fun enable(activity: Activity, callback: TagCallback, flags: Int): EnableResult = EnableResult.ENABLED

        override fun disable(activity: Activity) = Unit
    }
}
