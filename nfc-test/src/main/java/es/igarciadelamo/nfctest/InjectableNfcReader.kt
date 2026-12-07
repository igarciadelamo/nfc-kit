package es.igarciadelamo.nfctest

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.util.Log
import es.igarciadelamo.nfcreader.EnableResult
import es.igarciadelamo.nfcreader.NfcReader
import es.igarciadelamo.nfcreader.RealNfcReader
import es.igarciadelamo.nfcreader.TagCallback
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/** Outcome of an injected reader delivery. */
internal enum class ReaderDelivery {
    DELIVERED,
    NO_READER,
    FILTERED,
}

/**
 * Decorator around [RealNfcReader].
 *
 * By default it reports [EnableResult.ENABLED] so a debug build keeps working
 * on devices without an NFC adapter, logs what the real reader actually said,
 * and remembers the callback and flags so [deliver] can inject fake tags. Tests
 * can force the next result with [overrideNextEnableResult].
 *
 * Injected callbacks run on a dedicated background thread, mirroring the binder
 * thread the platform uses for reader-mode callbacks.
 */
internal class InjectableNfcReader(
    private val real: NfcReader = RealNfcReader(),
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, BINDER_THREAD)
    },
) : NfcReader {

    private data class Registration(val activity: Activity, val callback: TagCallback, val flags: Int) {
        fun accepts(tag: Tag): Boolean {
            val techFlags = tag.techList.mapNotNull(::techFlagFor).fold(0) { acc, flag -> acc or flag }
            return techFlags != 0 && (flags and techFlags) != 0
        }
    }

    @Volatile
    private var registration: Registration? = null

    private val nextEnableOverride = AtomicReference(EnableOverride.ENABLED)

    /** True while an Activity has registered a callback and is still alive. */
    val isActive: Boolean
        get() = registration?.let { !it.activity.isDestroyed } ?: false

    /** True when the active registration accepts the tag's technology. */
    internal fun accepts(tag: Tag): Boolean {
        val current = registration ?: return false
        return !current.activity.isDestroyed && current.accepts(tag)
    }

    /** Applies [result] to the next [enable] call, then reverts to [EnableOverride.ENABLED]. */
    internal fun overrideNextEnableResult(result: EnableOverride) {
        nextEnableOverride.set(result)
    }

    override fun enable(activity: Activity, callback: TagCallback, flags: Int): EnableResult {
        val override = nextEnableOverride.getAndSet(EnableOverride.ENABLED)
        val realResult = if (override == EnableOverride.ENABLED || override == EnableOverride.PASSTHROUGH) {
            try {
                real.enable(activity, callback, flags)
            } catch (e: Exception) {
                Log.w(TAG, "real reader enable failed: ${e.javaClass.name}: ${e.message}", e)
                EnableResult.ERROR
            }
        } else {
            // A previous enable may have left real reader mode active; a forced
            // failure must not let platform tags reach the stale callback.
            try {
                real.disable(activity)
            } catch (e: Exception) {
                Log.w(TAG, "real reader disable failed during override: ${e.message}", e)
            }
            null
        }

        val result = when (override) {
            EnableOverride.ENABLED -> EnableResult.ENABLED
            EnableOverride.NFC_DISABLED -> EnableResult.NFC_DISABLED
            EnableOverride.NO_ADAPTER -> EnableResult.NO_ADAPTER
            EnableOverride.PASSTHROUGH -> realResult ?: EnableResult.NO_ADAPTER
        }

        // A forced failure simulates an enable() that did not take effect, so
        // reader-mode delivery must not succeed while the override is active.
        registration = if (result == EnableResult.ENABLED) {
            Registration(activity, callback, flags)
        } else {
            null
        }
        Log.i(TAG, "reader enable: real=$realResult override=$override result=$result flags=$flags")
        return result
    }

    override fun disable(activity: Activity) {
        val cleared = registration?.takeIf { it.activity === activity }
        if (cleared != null) registration = null
        try {
            real.disable(activity)
        } catch (e: Exception) {
            Log.w(TAG, "real reader disable failed: ${e.javaClass.name}: ${e.message}", e)
        }
        Log.i(TAG, "reader disabled (was registered=${cleared != null})")
    }

    /** Fires the registered callback on the binder-like thread. */
    fun deliver(tag: Tag): Boolean = deliverWithOutcome(tag) == ReaderDelivery.DELIVERED

    internal fun deliverWithOutcome(tag: Tag): ReaderDelivery {
        val current = registration ?: return ReaderDelivery.NO_READER
        if (current.activity.isDestroyed) {
            registration = null
            return ReaderDelivery.NO_READER
        }
        if (!current.accepts(tag)) {
            Log.i(TAG, "reader flags=${current.flags} do not accept techList=${tag.techList.joinToString()}")
            return ReaderDelivery.FILTERED
        }

        executor.execute {
            // A re-enable for the same Activity and callback (common in
            // onResume) must not discard a tag that was already accepted.
            val active = registration
            if (active == null ||
                active.activity !== current.activity ||
                active.callback !== current.callback ||
                active.activity.isDestroyed
            ) {
                Log.i(TAG, "dropping tag: reader target changed before delivery")
                return@execute
            }
            current.callback.onTagDiscovered(tag)
        }
        return ReaderDelivery.DELIVERED
    }

    fun onActivityDestroyed(activity: Activity) {
        registration?.takeIf { it.activity === activity }?.let { registration = null }
    }

    private companion object {
        const val TAG = NfcTestRuntime.LOG_TAG
        const val BINDER_THREAD = "NfcTest-binder"
    }
}

private fun techFlagFor(tech: String): Int? = when (tech) {
    NfcA::class.java.name -> NfcAdapter.FLAG_READER_NFC_A
    NfcB::class.java.name -> NfcAdapter.FLAG_READER_NFC_B
    NfcF::class.java.name -> NfcAdapter.FLAG_READER_NFC_F
    NfcV::class.java.name -> NfcAdapter.FLAG_READER_NFC_V
    else -> null
}
