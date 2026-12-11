package es.igarciadelamo.nfctest

import android.content.Intent

/** Operations supported by one injected tag, independent of its delivery mode. */
public enum class TagBehavior {
    /** Discovery metadata only (the default); no connection or tag I/O. */
    DISCOVERY_ONLY,

    /**
     * In-memory NDEF connect/read/close on verified Android versions.
     *
     * No writes, transceive or radio activity. Parcel copies share a fixed
     * message but have independent platform connection state. See [NfcKit.tap].
     */
    NDEF_READ,
    ;

    internal companion object {
        fun from(raw: String?): TagBehavior? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

internal fun Intent.tagBehavior(): TagBehavior {
    if (!hasExtra(NfcTestReceiver.EXTRA_TAG_BEHAVIOR)) return TagBehavior.DISCOVERY_ONLY
    val raw = getStringExtra(NfcTestReceiver.EXTRA_TAG_BEHAVIOR)
    return TagBehavior.from(raw) ?: throw TagSpecException(
        "invalid tag_behavior \"$raw\" (expected discovery_only or ndef_read)",
    )
}
