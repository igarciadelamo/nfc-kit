package es.igarciadelamo.nfctest

/**
 * How a fake tag should reach the app under test.
 *
 * These values mirror the `mode` extra accepted by the adb receiver.
 */
public enum class DeliveryMode {
    /** Reader mode if its flags accept the tag, then a matching filter, then foreground. */
    AUTO,

    /** Deliver to the active reader-mode callback. */
    READER,

    /** Start the resumed Activity with the NFC Intent. */
    FOREGROUND,

    /** Start an Activity through the NDEF → TECH → TAG intent cascade. */
    IMPLICIT,
    ;

    internal companion object {
        fun from(raw: String?): DeliveryMode? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

/**
 * Outcome of a tag delivery.
 *
 * The codes match the `result=` value printed by the adb receiver and returned
 * by `am broadcast`.
 */
public data class DeliveryResult(
    /** One of the `CODE_*` constants. */
    public val code: Int,
    /** Human-readable detail for logs and test assertions. */
    public val message: String,
    /** Original failure, when [code] is [CODE_UNEXPECTED]. */
    public val cause: Throwable? = null,
) {
    public companion object {
        /** The tag was delivered or an Activity was launched. */
        public const val CODE_DELIVERED: Int = 1

        /** Malformed tag or request, including an unknown delivery mode. */
        public const val CODE_INVALID_TAG: Int = 2

        /** No Activity could receive the tag. */
        public const val CODE_NO_DESTINATION: Int = 3

        /** No active reader mode, or its flags exclude the tag technology. */
        public const val CODE_NO_READER: Int = 4

        /** Unexpected failure while building or dispatching the tag. */
        public const val CODE_UNEXPECTED: Int = 5
    }
}

/**
 * Result returned by the next [es.igarciadelamo.nfcreader.NfcReader.enable] call.
 *
 * The override applies once and then reverts to [ENABLED]. It exists to test an
 * app's "NFC unavailable" screens on emulators and devices that do have NFC.
 */
public enum class EnableOverride {
    /** Keep the injectable reader active (the default). */
    ENABLED,

    /** Report `NFC_DISABLED` without registering the callback. */
    NFC_DISABLED,

    /** Report `NO_ADAPTER` without registering the callback. */
    NO_ADAPTER,

    /** Return whatever the real platform reader returned. */
    PASSTHROUGH,
    ;

    internal companion object {
        fun from(raw: String?): EnableOverride? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

/**
 * Programmatic entry point for in-process tests.
 *
 * Use this from `androidTest` code that runs in the app process. The debug
 * `NfcTestInitProvider` installs the runtime before `Application.onCreate`, so
 * no setup call is needed. A `com.android.test` module runs in its own process
 * and cannot see this runtime; use the adb receiver there instead.
 *
 * ## Threading
 *
 * [tap] dispatches synchronously on the calling thread. In [DeliveryMode.READER]
 * the callback is then invoked asynchronously on the `NfcTest-binder` thread,
 * after [tap] returns; wait for your own latch or `CountDownLatch`. In
 * [DeliveryMode.FOREGROUND] and [DeliveryMode.IMPLICIT] the Intent is started
 * on the calling thread and the destination receives it on the main thread.
 * Do not call [tap] from the main thread if the destination may block.
 *
 * ## Example
 *
 * ```kotlin
 * val result = NfcKit.tap(
 *     TagSpec(
 *         uid = byteArrayOf(1, 2, 3, 4),
 *         readOnly = false,
 *         records = listOf(TagRecord.Text("en", "hello")),
 *     ),
 *     DeliveryMode.READER,
 * )
 * assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
 * ```
 */
public object NfcKit {

    /**
     * Parses [json] with [TagSpecParser] and delivers it.
     *
     * @throws TagSpecException when [json] is not a valid tag specification.
     * @throws IllegalStateException when the debug runtime is not installed in
     * this process (for example a release build or a separate test process).
     */
    @JvmStatic
    @JvmOverloads
    public fun tap(json: String, mode: DeliveryMode = DeliveryMode.AUTO): DeliveryResult =
        tap(TagSpecParser.parse(json), mode)

    /**
     * Delivers [spec] using [mode].
     *
     * @throws IllegalStateException when the debug runtime is not installed in
     * this process (for example a release build or a separate test process).
     */
    @JvmStatic
    @JvmOverloads
    public fun tap(spec: TagSpec, mode: DeliveryMode = DeliveryMode.AUTO): DeliveryResult =
        runtime().dispatcher.dispatch(spec, mode)

    /**
     * Parses [json] and injects one tag with explicit [behavior].
     *
     * Equivalent to adb `--es tag_behavior ndef_read` for [TagBehavior.NDEF_READ].
     * The JSON schema is unchanged. The option is per tap, never global.
     * Unsupported APIs return [DeliveryResult.CODE_UNEXPECTED] with a clear
     * message; no discovery-only fallback is applied. Delivery success does
     * not imply successful app processing: await and assert the consumed payload.
     *
     * @throws TagSpecException for invalid JSON.
     * @throws IllegalStateException if the debug runtime is not installed.
     */
    @JvmStatic
    public fun tap(json: String, mode: DeliveryMode = DeliveryMode.AUTO, behavior: TagBehavior): DeliveryResult =
        tap(TagSpecParser.parse(json), mode, behavior)

    /**
     * Injects [spec] with explicit, per-tag [behavior]. Existing overloads stay
     * discovery-only. NDEF_READ supports NDEF connect/read/close, not writing or
     * transceive, on the API levels documented by [TagFactory.create]. Copies
     * share immutable data but have independent platform connection state.
     *
     * @throws IllegalStateException if the debug runtime is not installed.
     */
    @JvmStatic
    public fun tap(spec: TagSpec, mode: DeliveryMode = DeliveryMode.AUTO, behavior: TagBehavior): DeliveryResult =
        runtime().dispatcher.dispatch(spec, mode, behavior)

    /**
     * Forces the result of the next `NfcReader.enable` call in this process.
     *
     * The override is consumed by that call and then reverts to
     * [EnableOverride.ENABLED]. Call `overrideNextEnableResult(EnableOverride.ENABLED)`
     * to cancel a pending override.
     */
    @JvmStatic
    public fun overrideNextEnableResult(result: EnableOverride) {
        runtime().reader.overrideNextEnableResult(result)
    }

    /** True when the debug runtime is installed in this process. */
    @JvmStatic
    public fun isInstalled(): Boolean = NfcTestRuntime.isInstalled

    private fun runtime(): NfcTestRuntime {
        check(NfcTestRuntime.isInstalled) {
            "NfcKit is not installed in this process. Depend on :nfc-test with " +
                "debugImplementation and run the test from the app's androidTest source set. " +
                "A com.android.test module runs in a separate process: use the adb receiver there."
        }
        return NfcTestRuntime
    }
}
