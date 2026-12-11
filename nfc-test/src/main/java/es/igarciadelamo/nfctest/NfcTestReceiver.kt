package es.igarciadelamo.nfctest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.Base64

/**
 * Entry point used by the adb scripts.
 *
 * Two actions are accepted:
 * - [ACTION_TAP] injects a tag (`tag`/`tag_b64` + `mode`).
 * - [ACTION_ENABLE_RESULT] forces the next `NfcReader.enable` result
 *   (`result=enabled|nfc_disabled|no_adapter|passthrough`).
 *
 * Debug-only component, protected by android.permission.DUMP in the manifest.
 */
public class NfcTestReceiver : BroadcastReceiver() {

    public override fun onReceive(context: Context, intent: Intent) {
        val result = handle(context, intent)
        setResult(result.code, result.message, null)

        val line = if (intent.action == ACTION_ENABLE_RESULT) {
            "enable_result requested=${intent.getStringExtra(EXTRA_RESULT) ?: "enabled"} " +
                "-> result=${result.code} data=\"${result.message}\""
        } else {
            "request mode=${intent.getStringExtra(EXTRA_MODE) ?: "auto"} " +
                "-> result=${result.code} data=\"${result.message}\""
        }
        when {
            result.code == DeliveryResult.CODE_DELIVERED -> Log.i(NfcTestRuntime.LOG_TAG, line)

            result.code == DeliveryResult.CODE_UNEXPECTED ->
                Log.e(NfcTestRuntime.LOG_TAG, line, result.cause)

            else -> Log.w(NfcTestRuntime.LOG_TAG, line)
        }
    }

    internal fun handle(context: Context, intent: Intent): DeliveryResult {
        if (!NfcTestRuntime.install(context)) {
            return DeliveryResult(DeliveryResult.CODE_UNEXPECTED, NfcTestRuntime.DEBUG_ONLY_MESSAGE)
        }

        return if (intent.action == ACTION_ENABLE_RESULT) {
            handleEnableOverride(intent)
        } else {
            handleTap(intent)
        }
    }

    private fun handleEnableOverride(intent: Intent): DeliveryResult {
        val raw = intent.getStringExtra(EXTRA_RESULT)
        val result = EnableOverride.from(raw)
            ?: return DeliveryResult(
                DeliveryResult.CODE_INVALID_TAG,
                "invalid result \"$raw\" (expected enabled, nfc_disabled, no_adapter or passthrough)",
            )
        NfcTestRuntime.reader.overrideNextEnableResult(result)
        return DeliveryResult(DeliveryResult.CODE_DELIVERED, "next enable() will report ${result.name}")
    }

    private fun handleTap(intent: Intent): DeliveryResult {
        val mode = DeliveryMode.from(intent.getStringExtra(EXTRA_MODE))
            ?: return DeliveryResult(
                DeliveryResult.CODE_INVALID_TAG,
                "invalid request: unknown mode \"${intent.getStringExtra(EXTRA_MODE)}\" " +
                    "(expected auto, reader, foreground or implicit)",
            )

        val json = when {
            intent.hasExtra(EXTRA_TAG) -> intent.getStringExtra(EXTRA_TAG)
            intent.hasExtra(EXTRA_TAG_B64) -> decodeBase64(intent.getStringExtra(EXTRA_TAG_B64))
            else -> null
        } ?: return DeliveryResult(
            DeliveryResult.CODE_INVALID_TAG,
            "missing tag extra (tag or tag_b64)",
        )

        val behavior: TagBehavior
        val spec = try {
            behavior = intent.tagBehavior()
            TagSpecParser.parse(json)
        } catch (e: TagSpecException) {
            return DeliveryResult(DeliveryResult.CODE_INVALID_TAG, e.message.orEmpty(), e)
        }

        return try {
            NfcTestRuntime.dispatcher.dispatch(spec, mode, behavior)
        } catch (e: Exception) {
            TagDispatcher.unexpectedFailure("dispatch failed", e)
        }
    }

    private fun decodeBase64(raw: String?): String? {
        if (raw == null) return null
        return try {
            String(Base64.getDecoder().decode(raw), Charsets.UTF_8)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    public companion object {
        /** Injects a tag: `tag`/`tag_b64` plus optional `mode`. */
        public const val ACTION_TAP: String = "es.igarciadelamo.nfctest.TAP"

        /** Overrides the next `NfcReader.enable` result: `result`. */
        public const val ACTION_ENABLE_RESULT: String = "es.igarciadelamo.nfctest.ENABLE_RESULT"

        public const val EXTRA_TAG: String = "tag"
        public const val EXTRA_TAG_B64: String = "tag_b64"
        public const val EXTRA_MODE: String = "mode"

        /** Optional per-tag operations: `discovery_only` (default) or `ndef_read`. */
        public const val EXTRA_TAG_BEHAVIOR: String = "tag_behavior"

        /** One of `enabled`, `nfc_disabled`, `no_adapter` or `passthrough`. */
        public const val EXTRA_RESULT: String = "result"
    }
}
