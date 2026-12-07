package es.igarciadelamo.nfcreader

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.nfc.Tag
import android.util.Log

/**
 * Receives tags discovered while [NfcReader.enable] is active.
 *
 * The callback runs on a platform reader-mode thread, never on the main thread.
 * [RealNfcReader] uses the binder thread supplied by the NFC service;
 * `:nfc-test` uses its own background thread to mirror that behaviour. Do not
 * touch views from this callback: post to the main thread instead.
 */
public fun interface TagCallback {
    /** Called with a tag discovered by the active reader mode. */
    public fun onTagDiscovered(tag: Tag)
}

/**
 * Outcome of [NfcReader.enable].
 *
 * [ENABLED] means reader mode is active and [TagCallback] may receive tags.
 * [NO_ADAPTER] and [NFC_DISABLED] are normal device states an app should
 * handle. [ERROR] means the platform rejected the request (for example a
 * missing NFC permission or a dead NFC service).
 */
public enum class EnableResult {
    /** Reader mode is active. */
    ENABLED,

    /** The device has no NFC adapter. */
    NO_ADAPTER,

    /** The device has an NFC adapter, but NFC is turned off. */
    NFC_DISABLED,

    /** The platform rejected reader mode with a security or state error. */
    ERROR,
}

/**
 * Minimal NFC reader-mode facade.
 *
 * Production code depends on this interface only; the debug-only `:nfc-test`
 * module swaps [NfcReaders.factory] for an implementation that can also inject
 * fake tags.
 */
public interface NfcReader {
    /**
     * Enables reader mode for [activity] and registers [callback].
     *
     * Call this from `Activity.onResume` and [disable] from `onPause`. The
     * default [flags] accept the four common NFC technologies without the
     * platform sound.
     *
     * Java callers that do not need custom flags can use the
     * [enable] companion bridge, because Kotlin cannot add `@JvmOverloads` to
     * an interface method with a default argument.
     */
    public fun enable(activity: Activity, callback: TagCallback, flags: Int = DEFAULT_FLAGS): EnableResult

    /** Disables reader mode for [activity]. Safe to call when it was never enabled. */
    public fun disable(activity: Activity)

    public companion object {
        /** Reader-mode flags used when the caller does not pass its own. */
        public const val DEFAULT_FLAGS: Int =
            NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V or
                NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        /** Java-friendly two-argument overload using [DEFAULT_FLAGS]. */
        @JvmStatic
        public fun enable(reader: NfcReader, activity: Activity, callback: TagCallback): EnableResult =
            reader.enable(activity, callback)
    }
}

/**
 * Wraps the platform reader mode.
 *
 * The adapter is looked up lazily on every call, so constructing this class is
 * safe on the JVM (used by the default-factory unit test).
 */
public class RealNfcReader : NfcReader {

    /**
     * {@inheritDoc}
     *
     * Returns [EnableResult.ERROR] instead of throwing when the platform raises
     * [SecurityException] (for example the `NFC` permission is missing) or
     * [IllegalStateException] (the NFC service is unavailable).
     */
    public override fun enable(activity: Activity, callback: TagCallback, flags: Int): EnableResult {
        val adapter = try {
            defaultAdapter(activity)
        } catch (e: SecurityException) {
            return platformError(activity, e)
        } catch (e: IllegalStateException) {
            return platformError(activity, e)
        } ?: return EnableResult.NO_ADAPTER

        if (!adapter.isEnabled) return EnableResult.NFC_DISABLED

        return try {
            adapter.enableReaderMode(activity, { tag -> callback.onTagDiscovered(tag) }, flags, null)
            EnableResult.ENABLED
        } catch (e: SecurityException) {
            platformError(activity, e)
        } catch (e: IllegalStateException) {
            platformError(activity, e)
        }
    }

    /** {@inheritDoc} */
    public override fun disable(activity: Activity) {
        defaultAdapter(activity)?.disableReaderMode(activity)
    }

    private fun platformError(activity: Activity, error: Exception): EnableResult {
        Log.w(TAG, "reader mode rejected for ${activity.javaClass.name}: ${error.message}", error)
        return EnableResult.ERROR
    }

    private fun defaultAdapter(activity: Activity): NfcAdapter? =
        activity.getSystemService(NfcManager::class.java)?.defaultAdapter
}

private const val TAG = "NfcReader"

/**
 * Entry point used by production code.
 *
 * In a release build [get] returns [RealNfcReader]. A debug build that depends
 * on `:nfc-test` has its provider replace [factory] before
 * `Application.onCreate`, so [get] returns the injectable reader instead.
 *
 * [get] must not be cached in a field that is initialized before the provider
 * runs (for example a top-level property or a `ContentProvider` of your own
 * with a lower `initOrder`); call it lazily from `onResume` or from app code
 * that runs after startup. See `docs/ARCHITECTURE.md` for the initialization
 * order.
 */
public object NfcReaders {
    /**
     * Creates the reader returned by [get].
     *
     * Replaceable so tests and `:nfc-test` can install a fake. Production code
     * should never assign it; restore the default after a test that does.
     */
    @Volatile
    public var factory: () -> NfcReader = { RealNfcReader() }

    /**
     * Returns the reader for this process.
     *
     * Java callers use `NfcReaders.INSTANCE.get()`. `@JvmStatic` cannot be
     * added here: on a named object it would replace the instance method and
     * break consumers compiled against 0.3.0.
     */
    public fun get(): NfcReader = factory()
}
