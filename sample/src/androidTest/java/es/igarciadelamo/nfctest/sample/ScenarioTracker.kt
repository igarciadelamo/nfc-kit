package es.igarciadelamo.nfctest.sample

import android.app.Activity
import android.content.Intent
import androidx.test.core.app.ActivityScenario

/**
 * Launches [ActivityScenario]s and closes them without failing on Activities
 * that replace their intent in `onNewIntent()`.
 *
 * `IntentActivity` calls `setIntent(intent)`, and `ActivityScenario` only tracks
 * lifecycle events whose intent still matches the launch intent. Restoring the
 * captured intent before finishing makes `close()` observe `ON_DESTROY` instead
 * of waiting for its 45-second timeout. See `docs/TESTING.md`.
 */
internal class ScenarioTracker {

    private val closers = mutableListOf<() -> Unit>()

    fun <A : Activity> launch(activity: Class<A>): ActivityScenario<A> {
        val scenario = ActivityScenario.launch(activity)
        var launchIntent: Intent? = null
        scenario.onActivity { launchIntent = Intent(it.intent) }
        val intent = checkNotNull(launchIntent)

        closers += {
            // ActivityScenario compares each lifecycle event with the launch
            // intent; restore it before finishing. See docs/TESTING.md.
            scenario.onActivity { current ->
                current.setIntent(intent)
                current.finish()
            }
            scenario.close()
        }
        return scenario
    }

    /**
     * Closes the launched scenarios in reverse order.
     *
     * Call this before any other cleanup finishes these Activities: [launch]
     * needs the Activity alive to restore its intent.
     */
    fun closeAll() {
        closers.asReversed().forEach { it() }
        closers.clear()
    }
}
