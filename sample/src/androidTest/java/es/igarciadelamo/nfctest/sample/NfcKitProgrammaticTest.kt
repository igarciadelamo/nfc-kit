package es.igarciadelamo.nfctest.sample

import android.nfc.NfcAdapter
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import es.igarciadelamo.nfctest.DeliveryMode
import es.igarciadelamo.nfctest.DeliveryResult
import es.igarciadelamo.nfctest.EnableOverride
import es.igarciadelamo.nfctest.NfcKit
import es.igarciadelamo.nfctest.TagSpecException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * In-process injection: these tests call [NfcKit.tap] directly, without adb.
 *
 * This works because `androidTest` code runs in the sample app process, where
 * `NfcTestInitProvider` installed the runtime before `Application.onCreate`.
 *
 * `IntentActivity` calls `setIntent()` in `onNewIntent()`; [ScenarioTracker]
 * restores the launch intent before closing. See `docs/TESTING.md`.
 */
@RunWith(AndroidJUnit4::class)
class NfcKitProgrammaticTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val scenarios = ScenarioTracker()

    @Before
    fun prepare() {
        assertTrue("NfcKit runtime is not installed", NfcKit.isInstalled())
        finishAllActivities()
        ReceivedTags.clear()
    }

    @After
    fun closeActivities() {
        // Close first: the tracker needs each Activity alive to restore its
        // launch intent before ActivityScenario sees teardown events.
        scenarios.closeAll()
        finishAllActivities()
        ReceivedTags.clear()
    }

    @Test
    fun readerTapDeliversWithoutAdb() {
        launch(ReaderActivity::class.java)

        val result = NfcKit.tap(URI_TEXT, DeliveryMode.READER)

        assertEquals(result.message, DeliveryResult.CODE_DELIVERED, result.code)
        val delivery = await { it.source == "reader" }
        assertNotEquals("The callback must not run on the main thread", "main", delivery.thread)
        assertEquals("01020304", delivery.uid)
        assertEquals(listOf("uri: https://example.com", "text: hello"), delivery.records)
    }

    @Test
    fun foregroundTapStartsTheResumedActivity() {
        launch(IntentActivity::class.java)

        val result = NfcKit.tap(URI_TEXT, DeliveryMode.FOREGROUND)

        assertEquals(result.message, DeliveryResult.CODE_DELIVERED, result.code)
        val delivery = await { it.source == "intent" }
        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, delivery.action)
        assertEquals("https://example.com", delivery.data)
        assertEquals("01020304", delivery.uid)
    }

    @Test
    fun forcedNoAdapterShowsUnavailableUi() {
        val scenario = launch(ReaderActivity::class.java)
        NfcKit.overrideNextEnableResult(EnableOverride.NO_ADAPTER)

        scenario.recreate()

        assertEquals("No NFC adapter", stateText(scenario))
    }

    @Test
    fun forcedNfcDisabledShowsUnavailableUi() {
        val scenario = launch(ReaderActivity::class.java)
        NfcKit.overrideNextEnableResult(EnableOverride.NFC_DISABLED)

        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)

        assertEquals("NFC is turned off", stateText(scenario))
    }

    @Test
    fun invalidJsonThrowsTagSpecException() {
        val failure = runCatching { NfcKit.tap("{not json", DeliveryMode.AUTO) }.exceptionOrNull()

        assertTrue("Expected TagSpecException, got $failure", failure is TagSpecException)
    }

    private fun stateText(scenario: ActivityScenario<ReaderActivity>): String {
        var text = ""
        scenario.onActivity { activity ->
            text = activity.findViewById<TextView>(R.id.state).text.toString()
        }
        return text
    }

    private fun <A : android.app.Activity> launch(activity: Class<A>): ActivityScenario<A> = scenarios.launch(activity)

    private fun finishAllActivities() {
        instrumentation.runOnMainSync {
            val registry = ActivityLifecycleMonitorRegistry.getInstance()
            val stages = listOf(Stage.RESUMED, Stage.STARTED, Stage.PAUSED)
            stages.flatMap { registry.getActivitiesInStage(it) }
                .distinct()
                .forEach { it.finish() }
        }
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && resumedCount() > 0) {
            Thread.sleep(POLL_MS)
        }
    }

    private fun resumedCount(): Int {
        var count = 0
        instrumentation.runOnMainSync {
            count = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).size
        }
        return count
    }

    private fun await(predicate: (ReceivedTags.Delivery) -> Boolean): ReceivedTags.Delivery {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            ReceivedTags.all.firstOrNull(predicate)?.let { return it }
            Thread.sleep(POLL_MS)
        }
        fail("No delivery matched; got ${ReceivedTags.all}")
        error("unreachable")
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val POLL_MS = 50L

        const val URI_TEXT =
            """{"uid":"01020304","readOnly":false,"records":[{"type":"uri","value":"https://example.com"},{"type":"text","lang":"en","value":"hello"}]}"""
    }
}
