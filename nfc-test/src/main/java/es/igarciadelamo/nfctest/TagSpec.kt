package es.igarciadelamo.nfctest

/**
 * Declarative description of a fake tag, independent of Android so it can be
 * parsed and validated in plain JVM unit tests.
 *
 * Use [TagSpecParser.parse] for the JSON form accepted by the adb receiver, or
 * construct it directly for [NfcKit.tap].
 */
public data class TagSpec(
    /** 4, 7 or 10-byte tag identifier. */
    public val uid: ByteArray,
    /** Whether the NDEF technology reports the tag as read-only. */
    public val readOnly: Boolean,
    /** NDEF records carried by the tag; must contain at least one. */
    public val records: List<TagRecord>,
) {
    public override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TagSpec) return false
        return readOnly == other.readOnly &&
            uid.contentEquals(other.uid) &&
            records == other.records
    }

    public override fun hashCode(): Int {
        var result = uid.contentHashCode()
        result = 31 * result + readOnly.hashCode()
        result = 31 * result + records.hashCode()
        return result
    }
}

/** One NDEF record of a [TagSpec]. Payloads stay base64-encoded until build time. */
public sealed interface TagRecord {
    /** An NDEF URI record (`https://example.com`). */
    public data class Uri(public val value: String) : TagRecord

    /** An NDEF text record. [lang] is the IANA language code, normally `en`. */
    public data class Text(public val lang: String, public val text: String) : TagRecord

    /** A MIME record; [valueBase64] is the base64-encoded payload. */
    public data class Mime(public val mime: String, public val valueBase64: String) : TagRecord

    /** An external-type record; [valueBase64] is the base64-encoded payload. */
    public data class External(
        public val domain: String,
        public val typeName: String,
        public val valueBase64: String,
    ) : TagRecord
}

/** Validation failure of a [TagSpec]; the receiver reports it as result code 2. */
public class TagSpecException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
