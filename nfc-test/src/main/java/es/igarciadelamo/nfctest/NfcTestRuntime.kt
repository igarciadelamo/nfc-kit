package es.igarciadelamo.nfctest

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import es.igarciadelamo.nfcreader.NfcReaders

/**
 * Process-wide debug runtime, installed by [NfcTestInitProvider] before any
 * component of the host app uses NfcReaders.
 *
 * Installation fails closed: a release (non-debuggable) host never swaps
 * [NfcReaders.factory], so a mistaken `implementation` dependency cannot stop
 * a production app from detecting real tags.
 *
 * Only the host app's default process is supported. The provider, receiver and
 * activity tracker all live there; an Activity in another process never calls
 * reader mode through the injectable reader. See `docs/ARCHITECTURE.md`.
 */
internal object NfcTestRuntime {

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

    /** True when [install] succeeded in this process. */
    val isInstalled: Boolean
        get() = installed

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
        Log.i(
            LOG_TAG,
            "nfc-test debug runtime installed in process=${processName(application)}" +
                " package=${application.packageName}",
        )
        warnAboutForeignProcesses(application)
        return true
    }

    /** True when the host application was built as debuggable. */
    internal fun isDebuggable(flags: Int): Boolean = (flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun processName(application: Application): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Application.getProcessName() ?: application.packageName
    } else {
        application.packageName
    }

    /**
     * Makes the default-process limitation visible at startup. Activities in a
     * secondary process are not tracked and never see the injectable reader.
     */
    private fun warnAboutForeignProcesses(application: Application) {
        val activities = try {
            application.packageManager
                .getPackageInfo(application.packageName, PackageManager.GET_ACTIVITIES)
                .activities
        } catch (e: Exception) {
            Log.w(LOG_TAG, "could not inspect activities for multi-process check: ${e.message}")
            return
        }
        val foreign = activities.orEmpty()
            .mapNotNull { it.processName }
            .filter { it != application.packageName }
            .distinct()
        if (foreign.isNotEmpty()) {
            Log.w(
                LOG_TAG,
                "nfc-test only supports the default process. Activities in " +
                    "${foreign.joinToString()} are not tracked; reader mode there uses the " +
                    "real platform reader. See docs/ARCHITECTURE.md.",
            )
        }
    }

    private fun logRejection(message: String) {
        if (!rejectionLogged) {
            rejectionLogged = true
            Log.e(LOG_TAG, message)
        }
    }
}
