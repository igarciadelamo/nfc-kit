# Parcel layout of `android.nfc.Tag`

Source review: **2026-11-20**. Empirical verification: **2026-12-06** (API 35).
Everything below was read directly from the AOSP source for the relevant branch;
the empirical comparison is summarized under
[Empirical comparison](#empirical-comparison).

## Summary

`Tag.writeToParcel` does not use the same layout on every version. Two families
matter for NFC Kit:

| Family | APIs | `long cookie` | `Tag.createMockTag` |
| --- | --- | --- | --- |
| A | 26 through 33 | No | `(byte[] id, int[] techList, Bundle[] extras)` |
| B | 34, 35, 36 | Yes | `(byte[] id, int[] techList, Bundle[] extras, long cookie)` |

`Tag.java` was reviewed in `frameworks/base` for API 26, 30 and 34, and in the
Mainline module `packages/modules/Nfc` for API 36. Android 8.0 through Android 13
share the same layout. Android 15 (API 35) was verified empirically on a GMD
AOSP emulator; its source branch was not separately reviewed because `Tag.java`
moved between AOSP repositories.

## Fields, in order

| # | AOSP write | Parcel bytes |
| --- | --- | --- |
| 1 | `writeBytesWithNull(dest, id)` | `int len` + `writeByteArray(id)` (which writes `int len` + bytes again) |
| 2 | `dest.writeInt(mTechList.length)` | `int` with the length |
| 3 | `dest.writeIntArray(mTechList)` | `int len` + `len * int` |
| 4 | `dest.writeTypedArray(mTechExtras, 0)` | `int count` + one `Bundle` per technology |
| 5 | `dest.writeInt(mServiceHandle)` | `int` (0 for a mock tag) |
| 6 | `dest.writeLong(mCookie)` | **API 34+ only** |
| 7 | `dest.writeInt(isMock)` | `int`; `1` = mock, no binder follows |
| 8 | `dest.writeStrongBinder(...)` | only when `isMock == 0` |

Two details are not obvious:

- The id is written with its own `int` length and `writeByteArray` writes the
  length again. The length therefore appears **twice**.
- The tech list also has an extra length before `writeIntArray`.
- `mTechList` contains `TagTechnology` codes (`NFC_A = 1`, `NDEF = 6`), not
  strings. `Tag` builds `mTechStringList` internally in the constructor.

## API 26 through 33 (Android 8.0 through 13)

Sources:
<https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android8.0.0_r1/core/java/android/nfc/Tag.java>
and
<https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android11-release/core/java/android/nfc/Tag.java>

```java
public void writeToParcel(Parcel dest, int flags) {
    int isMock = (mTagService == null) ? 1 : 0;
    writeBytesWithNull(dest, mId);
    dest.writeInt(mTechList.length);
    dest.writeIntArray(mTechList);
    dest.writeTypedArray(mTechExtras, 0);
    dest.writeInt(mServiceHandle);
    dest.writeInt(isMock);
    if (isMock == 0) dest.writeStrongBinder(mTagService.asBinder());
}

public static Tag createMockTag(byte[] id, int[] techList, Bundle[] techListExtras) {
    return new Tag(id, techList, techListExtras, 0, null);
}
```

Status: **VERIFIED in source**; the layout is identical in both branches.
Empirical comparison: see [Empirical comparison](#empirical-comparison).

## API 34 (Android 14)

Source:
<https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android14-release/core/java/android/nfc/Tag.java>

```java
public void writeToParcel(Parcel dest, int flags) {
    int isMock = (mTagService == null) ? 1 : 0;
    writeBytesWithNull(dest, mId);
    dest.writeInt(mTechList.length);
    dest.writeIntArray(mTechList);
    dest.writeTypedArray(mTechExtras, 0);
    dest.writeInt(mServiceHandle);
    dest.writeLong(mCookie);
    dest.writeInt(isMock);
    if (isMock == 0) dest.writeStrongBinder(mTagService.asBinder());
}

public static Tag createMockTag(byte[] id, int[] techList, Bundle[] techListExtras,
        long cookie) {
    return new Tag(id, techList, techListExtras, 0, cookie, null);
}
```

Status: **VERIFIED in source**. This is the first family with a serialized
`cookie`. Android 13 (API 33) already has the `mCookie` field but does **not**
write it to the Parcel.

## API 35 (Android 15)

`ParcelLayoutDiagnosticTest` on a GMD AOSP API 35 emulator (2026-12-06) decoded
the hand-written layout with `Tag.CREATOR` and re-serialized it with
`Tag.writeToParcel`: **420 bytes, byte-for-byte identical**. The serialized
layout is the same as API 34. `Tag.createMockTag` was blocked by the hidden API
policy, so the REFLECTION contrast was skipped on this run.

Status: **VERIFIED empirically**.

## API 36 (Android 16)

Source:
<https://android.googlesource.com/platform/packages/modules/Nfc/+/refs/heads/android16-release/framework/java/android/nfc/Tag.java>

Same `writeToParcel` and same `createMockTag` signature as API 34. The file is
identical between `android14-release` and `android16-release` at review time.

Status: **VERIFIED in source**.

## `Ndef` and `NfcA` extras

Compared with `Ndef.java` and `NfcA.java` from the same branches:

| Tech | Key | Real type in the `Bundle` |
| --- | --- | --- |
| Ndef | `ndefmsg` | `NdefMessage` (Parcelable), **not** `byte[]` |
| Ndef | `ndefmaxlength` | `int` |
| Ndef | `ndefcardstate` | `int` (1 = read-only, 2 = read-write) |
| Ndef | `ndeftype` | `int` (2 = Type 2) |
| NfcA | `sak` | `short` |
| NfcA | `atqa` | `byte[]` |

In API 26 through 33 the `Ndef` constructor calls
`extras.getParcelable(EXTRA_NDEF_MSG)`; in API 34+ it uses the typed variant. In
both cases the value must be an `NdefMessage`.

## Empirical comparison

`ParcelLayoutDiagnosticTest` compares `Parcel.marshall()` of the hand-written
layout with a Tag created by `Tag.createMockTag` and with the output of
`Tag.writeToParcel` after decoding the layout with `Tag.CREATOR`:

| API | Size | PARCEL vs platform | `createMockTag` signature |
| --- | --- | --- | --- |
| 26 | 408 B | byte-for-byte identical | `(byte[], int[], Bundle[])` |
| 30 | 408 B | byte-for-byte identical | `(byte[], int[], Bundle[])` |
| 34 | 420 B | byte-for-byte identical | `(byte[], int[], Bundle[], long)` |
| 35 | 420 B | byte-for-byte identical | not observed (hidden API blocked) |
| 36 | 428 B | byte-for-byte identical | `(byte[], int[], Bundle[], long)` |

Run on GMD AOSP emulators (Pixel 6): API 26 on 2026-11-25, API 30/34/36 on
2026-11-20, API 35 on 2026-12-06. The hand-written layout and the platform
round-trip matched byte-for-byte on every API. REFLECTION is unavailable under
the default hidden API policy on API 35, so those cases are skipped; PARCEL and
AUTO pass. The current full matrix is in [VERIFICATION.md](VERIFICATION.md).
