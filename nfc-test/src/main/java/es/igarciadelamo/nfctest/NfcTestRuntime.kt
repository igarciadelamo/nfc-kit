package es.igarciadelamo.nfctest

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import es.igarciadelamo.nfcreader.NfcReaders

/**
 * Process-wide debug runtime, installed by [NfcTestInitProvider] before any
 * component of the host app uses NfcReaders.
 *
 * Installation fails closed: a release (non-debuggable) host never swaps
 * [NfcReaders.factory], so a mistaken `implementation` dependency cannot stop
 * a production app from detecting real tags.
 */
object NfcTestRuntime {

    const val LOG_TAG = "NfcTest"

    const val DEBUG_ONLY_MESSAGE: String =
        "nfc-test is debug-only: the host app is not debuggable. " +
            "Depend on :nfc-test with debugImplementation, never implementation."

    @Volatile
    private var installed = false

    @Volatile
    private var rejectionLogged = false

    @Volatile
    lateinit var tracker: ResumedActivityTracker
        private set

    @Volatile
    lateinit var reader: InjectableNfcReader
        private set

    @Volatile
    lateinit var dispatcher: TagDispatcher
        private set

    /**
     * Installs the runtime and replaces [NfcReaders.factory].
     *
     * @return true when the runtime is installed (now or previously). Returns
     * false when the host is not debuggable, without touching any state.
     */
    @Synchronized
    fun install(context: Context): Boolean {
        if (installed) return true

        val application = context.applicationContext as? Application
        if (application == null) {
            logRejection(DEBUG_ONLY_MESSAGE)
            return false
        }
        if (!isDebuggable(application.applicationInfo.flags)) {
            logRejection(DEBUG_ONLY_MESSAGE)
            return false
        }

        val injectable = InjectableNfcReader()
        reader = injectable
        tracker = ResumedActivityTracker(onDestroyed = injectable::onActivityDestroyed)
        dispatcher = TagDispatcher(application, tracker, injectable)
        application.registerActivityLifecycleCallbacks(tracker)
        NfcReaders.factory = { injectable }
        installed = true
        Log.i(LOG_TAG, "nfc-test debug runtime installed")
        return true
    }

    /** True when the host application was built as debuggable. */
    internal fun isDebuggable(flags: Int): Boolean =
        (flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun logRejection(message: String) {
        if (!rejectionLogged) {
            rejectionLogged = true
            Log.e(LOG_TAG, message)
        }
    }
}
