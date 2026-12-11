package es.igarciadelamo.nfctest

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import java.util.Base64
import java.util.UUID

/**
 * Debug-only "trampoline" used to emulate a cold NFC dispatch.
 *
 * The adb shell starts this translucent Activity, which builds the Tag from the
 * JSON extra and starts the destination Activity with the NFC Intent already in
 * place. Starting from a visible Activity bypasses the Android 10+ background
 * activity launch restriction.
 *
 * Every run writes exactly one line to logcat:
 * `cold id=<id> result=<code> data="<message>"`.
 */
public class NfcTestLaunchActivity : Activity() {

    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_ID) ?: UUID.randomUUID().toString()
        val outcome = handle()
        log(id, outcome)
        finishWithoutAnimation()
    }

    private fun handle(): DeliveryResult {
        if (!NfcTestRuntime.install(this)) {
            return DeliveryResult(DeliveryResult.CODE_UNEXPECTED, NfcTestRuntime.DEBUG_ONLY_MESSAGE)
        }

        val json = when {
            intent.hasExtra(EXTRA_TAG) -> intent.getStringExtra(EXTRA_TAG)
            intent.hasExtra(EXTRA_TAG_B64) -> decodeBase64(intent.getStringExtra(EXTRA_TAG_B64))
            else -> null
        } ?: return DeliveryResult(DeliveryResult.CODE_INVALID_TAG, "missing tag extra (tag or tag_b64)")

        val behavior: TagBehavior
        val spec = try {
            behavior = intent.tagBehavior()
            TagSpecParser.parse(json)
        } catch (e: TagSpecException) {
            return DeliveryResult(DeliveryResult.CODE_INVALID_TAG, e.message.orEmpty(), e)
        }

        val tag = try {
            spec.toTag(behavior)
        } catch (e: Exception) {
            return TagDispatcher.unexpectedFailure("tag creation failed", e)
        }

        if (intent.getBooleanExtra(EXTRA_NO_DESTINATION, false)) {
            return DeliveryResult(DeliveryResult.CODE_NO_DESTINATION, "no destination (debug flag)")
        }

        val resolution = NfcIntentResolver(this).resolve(spec, tag)
            ?: return DeliveryResult(DeliveryResult.CODE_NO_DESTINATION, "no matching intent-filter")

        val destination = resolution.intent.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            startActivity(destination)
            DeliveryResult(
                DeliveryResult.CODE_DELIVERED,
                "dispatched via cold implicit ${resolution.action.substringAfterLast('.')}",
            )
        } catch (e: Exception) {
            TagDispatcher.unexpectedFailure("cold startActivity failed", e)
        }
    }

    private fun log(id: String, outcome: DeliveryResult) {
        val line = "cold id=$id result=${outcome.code} data=\"${outcome.message}\""
        when (outcome.code) {
            DeliveryResult.CODE_DELIVERED -> Log.i(NfcTestRuntime.LOG_TAG, line)
            DeliveryResult.CODE_UNEXPECTED -> Log.e(NfcTestRuntime.LOG_TAG, line, outcome.cause)
            else -> Log.w(NfcTestRuntime.LOG_TAG, line)
        }
    }

    private fun finishWithoutAnimation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        finish()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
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
        public const val EXTRA_TAG: String = "tag"
        public const val EXTRA_TAG_B64: String = "tag_b64"
        public const val EXTRA_ID: String = "id"
        public const val EXTRA_NO_DESTINATION: String = "no_destination"

        /** Optional per-tag operations, using the same values as the TAP receiver. */
        public const val EXTRA_TAG_BEHAVIOR: String = "tag_behavior"
    }
}
