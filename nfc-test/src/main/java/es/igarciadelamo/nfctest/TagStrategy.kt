package es.igarciadelamo.nfctest

/**
 * Strategy used by [TagFactory] to build a fake [android.nfc.Tag].
 *
 * - [PARCEL]: hand-written Parcel decoded with the public `Tag.CREATOR`. This
 *   is the supported and self-checked path.
 * - [REFLECTION]: hidden `Tag.createMockTag` static factory. Best-effort only;
 *   the hidden API policy or an OEM build can block it.
 * - [AUTO]: try [PARCEL], self-check, then fall back to [REFLECTION]. This is
 *   the preferred strategy for tests.
 */
public enum class TagStrategy { PARCEL, REFLECTION, AUTO }
