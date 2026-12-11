package es.igarciadelamo.nfctest

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JVM coverage for the adb receiver's request validation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NfcTestReceiverTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun makeTheHostDebuggable() {
        application.applicationInfo.flags =
            application.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
    }

    @Test
    fun unknownModeIsAnInvalidRequest() {
        val receiver = NfcTestReceiver()

        val result = receiver.handle(application, intent(mode = "nope"))

        assertEquals(DeliveryResult.CODE_INVALID_TAG, result.code)
        assertTrue(result.message.contains("invalid request"))
        assertTrue(result.message.contains("unknown mode"))
    }

    @Test
    fun missingTagIsInvalid() {
        val receiver = NfcTestReceiver()

        val result = receiver.handle(application, intent(mode = "auto"))

        assertEquals(DeliveryResult.CODE_INVALID_TAG, result.code)
        assertTrue(result.message.contains("missing tag extra"))
    }

    @Test
    fun malformedJsonIsInvalid() {
        val receiver = NfcTestReceiver()

        val result = receiver.handle(application, intent(mode = "auto", tag = "{ not json"))

        assertEquals(DeliveryResult.CODE_INVALID_TAG, result.code)
        assertTrue(result.message.contains("invalid JSON"))
    }

    @Test
    fun unknownSpecKeyIsInvalid() {
        val receiver = NfcTestReceiver()
        val tag = """{"uid":"01020304","readonly":true,"records":[{"type":"text","value":"x"}]}"""

        val result = receiver.handle(application, intent(mode = "auto", tag = tag))

        assertEquals(DeliveryResult.CODE_INVALID_TAG, result.code)
        assertTrue(result.message.contains("unknown key \"readonly\""))
    }

    @Test
    fun enableOverrideActionIsAccepted() {
        val receiver = NfcTestReceiver()

        val result = receiver.handle(application, enableIntent("no_adapter"))

        assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
        assertTrue(result.message.contains("NO_ADAPTER"))
    }

    @Test
    fun unknownEnableOverrideIsInvalid() {
        val receiver = NfcTestReceiver()

        val result = receiver.handle(application, enableIntent("sometimes"))

        assertEquals(DeliveryResult.CODE_INVALID_TAG, result.code)
        assertTrue(result.message.contains("invalid result"))
        assertTrue(result.message.contains("sometimes"))
    }

    @Test
    fun unknownTagBehaviorIsAnInvalidRequest() {
        for (value in listOf("read_write", "", "true")) {
            val request = intent("reader", tagJson).putExtra(NfcTestReceiver.EXTRA_TAG_BEHAVIOR, value)
            val result = NfcTestReceiver().handle(application, request)
            assertEquals(result.message, DeliveryResult.CODE_INVALID_TAG, result.code)
            assertTrue(result.message.contains("tag_behavior"))
        }
    }

    @Test
    fun wrongTypeOrNullTagBehaviorDoesNotRevertToDiscoveryOnly() {
        for (request in listOf(
            intent("reader", tagJson).putExtra(NfcTestReceiver.EXTRA_TAG_BEHAVIOR, 1),
            intent("reader", tagJson).putExtra(NfcTestReceiver.EXTRA_TAG_BEHAVIOR, null as String?),
        )) {
            val result = NfcTestReceiver().handle(application, request)
            assertEquals(result.message, DeliveryResult.CODE_INVALID_TAG, result.code)
            assertTrue(result.message.contains("tag_behavior"))
        }
    }

    private val tagJson = """{"uid":"01020304","records":[{"type":"text","value":"hello"}]}"""

    private fun intent(mode: String, tag: String? = null): Intent = Intent(NfcTestReceiver.ACTION_TAP).apply {
        putExtra(NfcTestReceiver.EXTRA_MODE, mode)
        if (tag != null) putExtra(NfcTestReceiver.EXTRA_TAG, tag)
    }

    private fun enableIntent(result: String): Intent = Intent(NfcTestReceiver.ACTION_ENABLE_RESULT).apply {
        putExtra(NfcTestReceiver.EXTRA_RESULT, result)
    }
}
