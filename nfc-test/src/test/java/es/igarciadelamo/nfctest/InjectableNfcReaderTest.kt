package es.igarciadelamo.nfctest

import android.app.Activity
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReader
import es.igarciadelamo.nfcreader.TagCallback
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
    fun nfcAFlagAcceptsTheFakeTag() {
        val latch = CountDownLatch(1)
        reader.enable(activity, TagCallback { latch.countDown() }, flags = NfcAdapter.FLAG_READER_NFC_A)

        assertTrue(reader.deliver(tag))
        assertTrue("callback did not run", latch.await(2, TimeUnit.SECONDS))
    }

    @Test
    fun combinedFlagsAcceptTheFakeTag() {
        val latch = CountDownLatch(1)
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B
        reader.enable(activity, TagCallback { latch.countDown() }, flags = flags)

        assertTrue(reader.deliver(tag))
        assertTrue("callback did not run", latch.await(2, TimeUnit.SECONDS))
    }

    @Test
    fun flagsWithoutNfcAFilterTheFakeTag() {
        val called = AtomicBoolean(false)
        reader.enable(activity, TagCallback { called.set(true) }, flags = NfcAdapter.FLAG_READER_NFC_B)

        assertFalse(reader.deliver(tag))
        assertFalse(reader.accepts(tag))
        assertEquals(ReaderDelivery.FILTERED, reader.deliverWithOutcome(tag))
        drainExecutor()
        assertFalse("filtered tag reached the callback", called.get())
    }

    @Test
    fun nfcAFlagAcceptsTheFakeTagForAutoDelivery() {
        reader.enable(activity, TagCallback { }, flags = NfcAdapter.FLAG_READER_NFC_A)

        assertTrue(reader.accepts(tag))
    }

    @Test
    fun disableBeforeExecutionDropsTheQueuedTag() {
        val called = AtomicBoolean(false)
        val release = blockExecutor()
        reader.enable(activity, TagCallback { called.set(true) })

        assertTrue(reader.deliver(tag))
        reader.disable(activity)
        release.countDown()
        drainExecutor()

        assertFalse("tag was delivered after disable", called.get())
    }

    @Test
    fun destroyBeforeExecutionDropsTheQueuedTag() {
        val called = AtomicBoolean(false)
        val release = blockExecutor()
        reader.enable(activity, TagCallback { called.set(true) })

        assertTrue(reader.deliver(tag))
        controller.destroy()
        release.countDown()
        drainExecutor()

        assertFalse("tag was delivered after the Activity was destroyed", called.get())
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
    fun forcedNoAdapterDoesNotRegisterOrEnableTheRealReader() {
        reader.overrideNextEnableResult(EnableOverride.NO_ADAPTER)

        val result = reader.enable(activity, TagCallback { })

        assertEquals(EnableResult.NO_ADAPTER, result)
        assertFalse(reader.isActive)
        assertFalse("the real reader must not stay enabled for a forced failure", realReader.enabled)
    }

    @Test
    fun forcedNfcDisabledDoesNotRegister() {
        reader.overrideNextEnableResult(EnableOverride.NFC_DISABLED)

        val result = reader.enable(activity, TagCallback { })

        assertEquals(EnableResult.NFC_DISABLED, result)
        assertFalse(reader.isActive)
    }

    @Test
    fun passthroughReturnsTheRealResult() {
        realReader.result = EnableResult.NFC_DISABLED
        reader.overrideNextEnableResult(EnableOverride.PASSTHROUGH)

        val result = reader.enable(activity, TagCallback { })

        assertEquals(EnableResult.NFC_DISABLED, result)
        assertFalse(reader.isActive)
    }

    @Test
    fun passthroughMapsARealReaderFailureToError() {
        realReader.failure = IllegalStateException("no NFC service")
        reader.overrideNextEnableResult(EnableOverride.PASSTHROUGH)

        val result = reader.enable(activity, TagCallback { })

        assertEquals(EnableResult.ERROR, result)
        assertFalse(reader.isActive)
    }

    @Test
    fun reEnablingTheSameCallbackKeepsTheQueuedTag() {
        val received = AtomicBoolean(false)
        val callback = TagCallback { received.set(true) }
        reader.enable(activity, callback)
        val release = blockExecutor()

        assertTrue(reader.deliver(tag))
        reader.enable(activity, callback)
        release.countDown()
        drainExecutor()

        assertTrue("same callback must still receive the queued tag", received.get())
    }

    @Test
    fun reEnablingWithADifferentCallbackDropsTheQueuedTag() {
        val first = AtomicBoolean(false)
        val second = AtomicBoolean(false)
        reader.enable(activity, TagCallback { first.set(true) })
        val release = blockExecutor()

        assertTrue(reader.deliver(tag))
        reader.enable(activity, TagCallback { second.set(true) })
        release.countDown()
        drainExecutor()

        assertFalse("old callback must not receive the tag", first.get())
        assertFalse("new callback must not receive the old tag", second.get())
    }

    @Test
    fun enableOverrideAppliesOnce() {
        reader.overrideNextEnableResult(EnableOverride.NO_ADAPTER)

        assertEquals(EnableResult.NO_ADAPTER, reader.enable(activity, TagCallback { }))
        assertEquals(EnableResult.ENABLED, reader.enable(activity, TagCallback { }))
        assertTrue(reader.isActive)
    }

    @Test
    fun disableSurvivesARealReaderFailure() {
        reader.enable(activity, TagCallback { })
        realReader.failure = IllegalStateException("no NFC service")

        reader.disable(activity)

        assertFalse(reader.isActive)
    }

    @Test(expected = FakeError::class)
    fun enableDoesNotSwallowErrors() {
        realReader.error = FakeError()

        reader.enable(activity, TagCallback { })
    }

    private fun blockExecutor(): CountDownLatch {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        executor.execute {
            started.countDown()
            release.await(2, TimeUnit.SECONDS)
        }
        assertTrue("executor did not start the blocker", started.await(2, TimeUnit.SECONDS))
        return release
    }

    private fun drainExecutor() {
        val drained = CountDownLatch(1)
        executor.execute { drained.countDown() }
        assertTrue("executor did not drain", drained.await(2, TimeUnit.SECONDS))
    }

    private class FakeRealReader : NfcReader {
        var failure: RuntimeException? = null
        var error: Error? = null
        var enabled = false
        var result: EnableResult = EnableResult.ENABLED
        var lastActivity: Activity? = null
        var lastFlags: Int? = null

        override fun enable(activity: Activity, callback: TagCallback, flags: Int): EnableResult {
            error?.let { throw it }
            failure?.let { throw it }
            enabled = true
            lastActivity = activity
            lastFlags = flags
            return result
        }

        override fun disable(activity: Activity) {
            error?.let { throw it }
            failure?.let { throw it }
            enabled = false
        }
    }

    private class FakeError : Error()

    private companion object {
        const val TEST_BINDER_THREAD = "NfcTest-binder-test"
    }
}
