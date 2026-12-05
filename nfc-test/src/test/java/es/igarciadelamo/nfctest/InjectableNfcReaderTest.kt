package es.igarciadelamo.nfctest

import android.app.Activity
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReader
import es.igarciadelamo.nfcreader.TagCallback
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JVM coverage for the debug reader decorator used by injected tags. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InjectableNfcReaderTest {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, TEST_BINDER_THREAD).apply { isDaemon = true }
    }
    private val realReader = FakeRealReader()
    private val reader = InjectableNfcReader(realReader, executor)
    private val controller = Robolectric.buildActivity(Activity::class.java).setup()
    private val activity = controller.get()
    private val tag = TagFactory.create(
        byteArrayOf(0x01, 0x02, 0x03, 0x04),
        NdefMessage(NdefRecord.createUri("https://example.com")),
        strategy = TagStrategy.PARCEL,
    )

    @After
    fun tearDown() {
        executor.shutdownNow()
    }

    @Test
    fun enableAlwaysReturnsEnabledAndForwardsFlags() {
        val result = reader.enable(activity, TagCallback { }, flags = 0x1234)

        assertEquals(EnableResult.ENABLED, result)
        assertTrue(reader.isActive)
        assertSame(activity, realReader.lastActivity)
        assertEquals(0x1234, realReader.lastFlags)
    }

    @Test
    fun deliverRunsTheCallbackOnTheBinderThread() {
        val latch = CountDownLatch(1)
        var callbackThread = ""
        var deliveredTag: Tag? = null
        reader.enable(
            activity,
            TagCallback { received ->
                callbackThread = Thread.currentThread().name
                deliveredTag = received
                latch.countDown()
            },
        )

        assertTrue(reader.deliver(tag))
        assertTrue("callback did not run", latch.await(2, TimeUnit.SECONDS))
        assertEquals(TEST_BINDER_THREAD, callbackThread)
        assertSame(tag, deliveredTag)
        assertFalse(
            "callback must not run on the test thread",
            callbackThread == Thread.currentThread().name,
        )
    }

    @Test
    fun disableClearsTheRegistration() {
        reader.enable(activity, TagCallback { })
        reader.disable(activity)

        assertFalse(reader.isActive)
        assertFalse(reader.deliver(tag))
        assertFalse(realReader.enabled)
    }

    @Test
    fun destroyingTheActivityClearsTheRegistration() {
        reader.enable(activity, TagCallback { })
        controller.destroy()

        assertFalse(reader.isActive)
        assertFalse(reader.deliver(tag))
    }

    @Test
    fun onActivityDestroyedClearsOnlyTheMatchingActivity() {
        reader.enable(activity, TagCallback { })
        reader.onActivityDestroyed(Activity())

        assertTrue("a different Activity must not clear the registration", reader.isActive)

        reader.onActivityDestroyed(activity)
        assertFalse(reader.isActive)
    }

    @Test
    fun deliverWithoutRegistrationReturnsFalse() {
        assertFalse(reader.deliver(tag))
    }

    @Test
    fun enableSurvivesARealReaderFailure() {
        realReader.failure = IllegalStateException("no NFC service")

        val result = reader.enable(activity, TagCallback { })

        assertEquals(EnableResult.ENABLED, result)
        assertTrue(reader.isActive)
    }

    @Test
    fun disableSurvivesARealReaderFailure() {
        reader.enable(activity, TagCallback { })
        realReader.failure = IllegalStateException("no NFC service")

        reader.disable(activity)

        assertFalse(reader.isActive)
    }

    private class FakeRealReader : NfcReader {
        var failure: RuntimeException? = null
        var enabled = false
        var lastActivity: Activity? = null
        var lastFlags: Int? = null

        override fun enable(activity: Activity, callback: TagCallback, flags: Int): EnableResult {
            failure?.let { throw it }
            enabled = true
            lastActivity = activity
            lastFlags = flags
            return EnableResult.ENABLED
        }

        override fun disable(activity: Activity) {
            failure?.let { throw it }
            enabled = false
        }
    }

    private companion object {
        const val TEST_BINDER_THREAD = "NfcTest-binder-test"
    }
}
