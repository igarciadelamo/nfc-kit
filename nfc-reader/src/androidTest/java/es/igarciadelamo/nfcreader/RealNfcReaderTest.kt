package es.igarciadelamo.nfcreader

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Bare activity so the tests can call reader mode on a real Activity. */
class TestActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(android.widget.TextView(this).apply { text = "nfc-reader" })
    }
}

/**
 * Fails only when the framework asks for the NFC service, so Activity startup
 * still gets the services it needs.
 */
class SecurityFailingActivity : Activity() {
    override fun getSystemService(name: String): Any? = if (name == Context.NFC_SERVICE) {
        throw SecurityException("NFC permission denied")
    } else {
        super.getSystemService(name)
    }
}

/** Same idea, but the NFC service is dead rather than forbidden. */
class StateFailingActivity : Activity() {
    override fun getSystemService(name: String): Any? = if (name == Context.NFC_SERVICE) {
        throw IllegalStateException("NFC service unavailable")
    } else {
        super.getSystemService(name)
    }
}

@RunWith(AndroidJUnit4::class)
class RealNfcReaderTest {

    @Test
    fun emulatorWithoutNfcReportsNoAdapter() {
        ActivityScenario.launch(TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val result = RealNfcReader().enable(activity, TagCallback { })
                assertEquals(
                    "Emulator images have no NFC adapter; expected NO_ADAPTER",
                    EnableResult.NO_ADAPTER,
                    result,
                )
            }
        }
    }

    @Test
    fun disableWithoutAdapterDoesNotThrow() {
        ActivityScenario.launch(TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                RealNfcReader().disable(activity)
            }
        }
    }

    @Test
    fun securityExceptionReturnsError() {
        ActivityScenario.launch(SecurityFailingActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    EnableResult.ERROR,
                    RealNfcReader().enable(activity, TagCallback { }),
                )
            }
        }
    }

    @Test
    fun illegalStateExceptionReturnsError() {
        ActivityScenario.launch(StateFailingActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    EnableResult.ERROR,
                    RealNfcReader().enable(activity, TagCallback { }),
                )
            }
        }
    }
}
