package es.igarciadelamo.nfctest

import android.app.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JVM coverage for the resumed-Activity tracking used by foreground delivery. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ResumedActivityTrackerTest {

    private val tracked = mutableListOf<Activity>()
    private val tracker = ResumedActivityTracker { tracked += it }

    @Test
    fun resumedActivityIsTracked() {
        val activity = activity()

        tracker.onActivityResumed(activity)

        assertSame(activity, tracker.resumed)
    }

    @Test
    fun pausedActivityIsCleared() {
        val activity = activity()
        tracker.onActivityResumed(activity)

        tracker.onActivityPaused(activity)

        assertNull(tracker.resumed)
    }

    @Test
    fun pausingAnOlderActivityDoesNotClearTheNewerOne() {
        val first = activity()
        val second = activity()
        tracker.onActivityResumed(first)
        tracker.onActivityResumed(second)

        tracker.onActivityPaused(first)

        assertSame(second, tracker.resumed)
    }

    @Test
    fun destroyedActivityIsClearedAndReported() {
        val activity = activity()
        tracker.onActivityResumed(activity)

        tracker.onActivityDestroyed(activity)

        assertNull(tracker.resumed)
        assertEquals(listOf(activity), tracked)
    }

    @Test
    fun destroyedActivityIsNotReturnedEvenIfItWasResumed() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        tracker.onActivityResumed(activity)

        controller.destroy()

        assertNull(tracker.resumed)
    }

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()
}
