package es.igarciadelamo.nfctest.sample

import android.nfc.NdefMessage
import android.nfc.tech.Ndef
import android.os.ParcelFileDescriptor
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReaders
import es.igarciadelamo.nfcreader.TagCallback
import es.igarciadelamo.nfctest.DeliveryMode
import es.igarciadelamo.nfctest.DeliveryResult
import es.igarciadelamo.nfctest.NfcKit
import es.igarciadelamo.nfctest.TagBehavior
import es.igarciadelamo.nfctest.TagSpecParser
import es.igarciadelamo.nfctest.toNdefMessage
import java.util.Base64
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real runtime/provider/registration/dispatch, with an app-style I/O callback. */
@RunWith(AndroidJUnit4::class)
class NdefReadInjectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val scenarios = ScenarioTracker()
    private val received = LinkedBlockingQueue<ReadOutcome>()
    private lateinit var scenario: ActivityScenario<ReaderActivity>

    @Before
    fun registerConnectBasedCallbackThroughTheFacade() {
        assertTrue(NfcKit.isInstalled())
        scenario = scenarios.launch(ReaderActivity::class.java)
        scenario.onActivity { activity ->
            val callback = TagCallback { tag ->
                var payload: NdefMessage? = null
                var failure: Throwable? = null
                val ndef = requireNotNull(Ndef.get(tag))
                try {
                    ndef.use {
                        it.connect()
                        payload = it.ndefMessage
                    }
                } catch (e: Exception) {
                    failure = e
                }
                received.put(ReadOutcome(payload, failure, !ndef.isConnected, Thread.currentThread().name))
            }
            assertEquals(EnableResult.ENABLED, NfcReaders.get().enable(activity, callback))
        }
    }

    @After
    fun closeActivities() {
        scenarios.closeAll()
        ReceivedTags.clear()
    }

    @Test
    fun programmaticJsonTapIsReadByTheRegisteredCallback() {
        val result = NfcKit.tap(JSON, DeliveryMode.READER, TagBehavior.NDEF_READ)
        assertEquals(result.message, DeliveryResult.CODE_DELIVERED, result.code)
        assertReadPayload()
    }

    @Test
    fun programmaticSpecTapCanUseAutoDelivery() {
        val result = NfcKit.tap(TagSpecParser.parse(JSON), behavior = TagBehavior.NDEF_READ)
        assertEquals(result.message, DeliveryResult.CODE_DELIVERED, result.code)
        assertReadPayload()
    }

    @Test
    fun adbTapIsReadByTheRegisteredCallback() {
        assertEquals(DeliveryResult.CODE_DELIVERED, broadcast("ndef_read"))
        assertReadPayload()
    }

    @Test
    fun programmaticOptInDoesNotChangeTheNextDefaultTap() {
        assertEquals(DeliveryResult.CODE_DELIVERED, NfcKit.tap(JSON, behavior = TagBehavior.NDEF_READ).code)
        assertReadPayload()
        assertEquals(DeliveryResult.CODE_DELIVERED, NfcKit.tap(JSON, DeliveryMode.READER).code)
        val outcome = awaitOutcome()
        assertNotNull("Default tags must still reject connect()", outcome.failure)
        assertNull(outcome.message)
    }

    @Test
    fun adbOptInDoesNotChangeTheNextDefaultTap() {
        assertEquals(DeliveryResult.CODE_DELIVERED, broadcast("ndef_read"))
        assertReadPayload()
        assertEquals(DeliveryResult.CODE_DELIVERED, broadcast())
        assertNotNull("Missing option must remain discovery-only", awaitOutcome().failure)
    }

    @Test
    fun pauseStillDisablesTheReader() {
        scenario.moveToState(Lifecycle.State.CREATED)
        try {
            val result = NfcKit.tap(JSON, DeliveryMode.READER, TagBehavior.NDEF_READ)
            assertEquals(result.message, DeliveryResult.CODE_NO_READER, result.code)
            assertTrue(received.isEmpty())
        } finally {
            scenario.moveToState(Lifecycle.State.RESUMED)
        }
    }

    @Test
    fun adbRejectsUnknownTagBehaviorBeforeDelivery() {
        assertEquals(DeliveryResult.CODE_INVALID_TAG, broadcast("read_write"))
        assertTrue(received.isEmpty())
    }

    private fun assertReadPayload() {
        val outcome = awaitOutcome()
        assertNull("Reader I/O failed: ${outcome.failure}", outcome.failure)
        assertNotNull("No message reached app processing", outcome.message)
        assertArrayEquals(TagSpecParser.parse(JSON).toNdefMessage().toByteArray(), outcome.message!!.toByteArray())
        assertNotEquals("main", outcome.thread)
        assertTrue("App callback did not close the technology", outcome.closed)
    }

    private fun awaitOutcome(): ReadOutcome = requireNotNull(received.poll(5, TimeUnit.SECONDS)) {
        "Registered connect-based callback did not consume the tag"
    }

    private fun broadcast(behavior: String? = null): Int {
        val encoded = Base64.getEncoder().encodeToString(JSON.toByteArray(Charsets.UTF_8))
        val option = behavior?.let { " --es tag_behavior $it" }.orEmpty()
        val command = "am broadcast -a es.igarciadelamo.nfctest.TAP " +
            "-p ${instrumentation.targetContext.packageName} -f 32 --es mode reader --es tag_b64 $encoded$option"
        val output = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command),
        )
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return requireNotNull(Regex("result=(-?\\d+)").find(output)) { output }.groupValues[1].toInt()
    }

    private data class ReadOutcome(
        val message: NdefMessage?,
        val failure: Throwable?,
        val closed: Boolean,
        val thread: String,
    )

    private companion object {
        const val JSON =
            """{"uid":"01020304","records":[{"type":"uri","value":"https://example.com"},{"type":"text","value":"read through Binder"}]}"""
    }
}
