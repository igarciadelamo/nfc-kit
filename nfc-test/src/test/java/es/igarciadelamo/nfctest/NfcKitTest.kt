package es.igarciadelamo.nfctest

import android.app.Activity
import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReaders
import es.igarciadelamo.nfcreader.TagCallback
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JVM coverage for the public programmatic entry point. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NfcKitTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun installRuntime() {
        application.applicationInfo.flags =
            application.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
        assertTrue(NfcTestRuntime.install(application))
        assertTrue(NfcKit.isInstalled())
    }

    @Test
    fun tapParsesJsonAndDeliversThroughReaderMode() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val latch = CountDownLatch(1)
        var delivered = false
        NfcReaders.get().enable(
            activity,
            TagCallback {
                delivered = true
                latch.countDown()
            },
        )

        val result = NfcKit.tap(JSON, DeliveryMode.READER)

        assertEquals(result.message, DeliveryResult.CODE_DELIVERED, result.code)
        assertTrue("callback did not run", latch.await(2, TimeUnit.SECONDS))
        assertTrue(delivered)
    }

    @Test
    fun tapThrowsForInvalidJson() {
        val failure = runCatching { NfcKit.tap("{not json", DeliveryMode.AUTO) }.exceptionOrNull()

        assertTrue("Expected TagSpecException, got $failure", failure is TagSpecException)
    }

    @Test
    fun overrideAppliesToTheNextEnable() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        NfcKit.overrideNextEnableResult(EnableOverride.NO_ADAPTER)

        assertEquals(EnableResult.NO_ADAPTER, NfcReaders.get().enable(activity, TagCallback { }))
        assertEquals(EnableResult.ENABLED, NfcReaders.get().enable(activity, TagCallback { }))
    }

    @Test
    @Config(sdk = [33])
    fun unsupportedReadApiReturnsFailureWithoutDiscoveryFallback() {
        val result = NfcKit.tap(JSON, DeliveryMode.READER, TagBehavior.NDEF_READ)
        assertEquals(DeliveryResult.CODE_UNEXPECTED, result.code)
        assertTrue(result.message.contains("API 33"))
        assertTrue(result.message.contains("no fallback"))
    }

    private companion object {
        const val JSON =
            """{"uid":"01020304","readOnly":false,"records":[{"type":"uri","value":"https://example.com"}]}"""
    }
}
