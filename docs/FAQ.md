# FAQ

Short answers to the questions that come up after an announcement. For failures
and result codes, see [TROUBLESHOOTING.md](TROUBLESHOOTING.md). For what is
intentionally not implemented, see [ROADMAP.md](ROADMAP.md).

## Scope and distribution

### What is NFC Kit?

A debug-only toolkit that fabricates an `android.nfc.Tag` inside your own app,
so reader-mode and intent-dispatch code can be exercised without a physical tag.
It is not a general NFC framework.

### Can I inject a tag into another app or a release build?

No. `:nfc-test` is compiled into the app under test as a `debugImplementation`
dependency. It cannot target a third-party APK, another package, or a release
build. The provider also refuses a non-debuggable host.

### Does it implement HCE or phone-to-phone NFC?

No. The tag exists only in the app process. There is no card emulation, no
peer-to-peer mode and no communication with another phone or reader.

### Can I read or write NDEF with the fake tag?

By default (and in published `0.4.0`), only discovery data. The tag carries UID, `techList`,
`Ndef.get(tag).cachedNdefMessage`, `maxSize`, `isWritable` and so on. The fake
tag has no real `INfcTag`, so `Ndef.connect()`, `Ndef.getNdefMessage()`,
`Ndef.writeNdefMessage()` and `transceive()` fail. `readOnly` only changes the
reported metadata; it does not make a write succeed. Read the discovery payload
with `getCachedNdefMessage()`.

The unreleased source supports [opt-in simulated NDEF reads](../README.md#6-opt-in-to-simulated-ndef-reads-unreleased)
through `TagBehavior.NDEF_READ`, adb `tag_behavior=ndef_read` or the script's
`--ndef-read`. These use a local Binder for in-memory connect/read/close on
API 26, 30, 34, 35 and 36, not real NFC I/O. They do not enable writing or
transceive and are not in published `0.4.0`. The option applies to one tag only.
For apps on older artifacts, use the
[app-owned read interface below](#why-does-my-reader-callback-receive-a-tag-but-not-its-message).

### Do I need root?

No. A debuggable app, `adb` and the `android.permission.DUMP` permission that
the adb shell already holds are enough. The debug receiver and cold-start
trampoline are protected by `DUMP` precisely so a normal app cannot trigger
them.

### Does it work on physical devices and emulators?

Yes, in a debug build. Emulators usually have no NFC adapter, which is why the
injectable reader reports `ENABLED` by default. On a physical device you can use
`passthrough` to see what the real platform reader returns. The repository's
device matrix currently uses AOSP emulators; physical devices and OEM stacks are
not covered by CI.

### Why `minSdk 26` and `minCompileSdk 30`?

The fabricated `Tag` Parcel layout differs between API 26-33 and API 34+, and
API 26 is the oldest layout the project verifies. The libraries declare
`minCompileSdk` 30 so consumers can compile below this project's `compileSdk`
37; that is independent of the runtime `minSdk 26`.

### Is it safe to ship?

No. Never use `implementation` or `releaseImplementation` for `:nfc-test`. It is
debug-only by design, and the sample release guard fails if it leaks into a
release APK. See [SECURITY.md](../SECURITY.md) for the threat model.

### Does it collect data or need network access?

No. There is no network code, analytics or data collection.

### Is it affiliated with Google?

No. Android is a trademark of Google LLC. See [NOTICE](../NOTICE).

## Reader mode and debug behaviour

### Why is there a reader facade?

Because production code must be identical in debug and release. `NfcReaders.get()`
returns `RealNfcReader` in release and an injectable decorator in debug. Without
the facade there would be no safe place to swap the implementation. Foreground
and implicit delivery reuse the app's existing NFC intent filters instead.

### Do I have to change production code?

Only reader-mode code needs the facade: call `NfcReaders.get().enable(...)` from
`onResume` and `disable(...)` from `onPause`. Foreground and implicit delivery
reuse the NFC handling and intent filters the app already has. See the
[README quickstart](../README.md#2-read-tags-through-the-facade).

### Why does my reader callback receive a tag but not its message?

Default injected tags (including all tags from published `0.4.0`) are
discovery-only. A callback that calls
`Ndef.get(tag).connect()` fails before a subsequent `getNdefMessage()` can read
anything. If the app catches the exception, the symptom can be a successful tap
with no UI update. Delivery result `1` confirms delivery/launch, not successful
reading or processing by the app.

With the updated source, opt in to
[simulated NDEF reads](../README.md#6-opt-in-to-simulated-ndef-reads-unreleased)
to exercise the existing connect/read/close callback without changing it.
If you use published `0.4.0` or want to replace Android I/O instead, keep it
behind an app-owned interface. For example, these types belong to the app,
not NFC Kit:

```kotlin
import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.tech.Ndef

fun interface NdefSource {
    fun read(tag: Tag): NdefMessage?
}

class PlatformNdefSource : NdefSource {
    override fun read(tag: Tag): NdefMessage? = Ndef.get(tag)?.use { ndef ->
        ndef.connect()
        ndef.ndefMessage
    }
}

// Put this implementation in the app's test sources/test-specific wiring.
class CachedTestNdefSource : NdefSource {
    override fun read(tag: Tag): NdefMessage? = Ndef.get(tag)?.cachedNdefMessage
}
```

Have the reader callback call the injected `source.read(tag)` and pass its
result into the app's existing processing function. Use `PlatformNdefSource`
normally, handling I/O errors as before; inject `CachedTestNdefSource` only in
tests that consume fabricated tags. Reader callbacks run off the main thread,
where the platform I/O belongs. Assert the processed message/UI, not just the
injection result.

This tests callback wiring and downstream processing, **not** the platform
connect/read/close implementation or real NFC interoperability. Cached data is
the discovery snapshot, not a fresh read. Do not fall back to the cache after a
real connection error, or silently replace the reader for every debug build;
either would hide failures on real tags.

Reader injection still needs `NfcReaders.get().enable(...)`/`disable(...)`.
Calling `NfcAdapter.enableReaderMode()` directly bypasses injection. Also avoid
returning before the facade is enabled solely because the real adapter is
missing or off: use its `EnableResult`, while guarding unrelated hardware/HCE
calls separately. App-side integration, including Txoka's, is distinct from
the library's optional simulated read support.

### Why does `enable()` return `ENABLED` by default in debug?

So an emulator without NFC hardware, or a device with NFC turned off, can still
exercise the rest of the app with injected tags. The decorator logs the real
platform result but returns `ENABLED`. Use the
[`ENABLE_RESULT` override](../README.md#4-force-an-nfc-unavailable-state) to test
the `NO_ADAPTER`, `NFC_DISABLED` or `ERROR` paths instead.

### Why does the reader still need `enable()` if the tag is fake?

Reader mode is part of the app's real lifecycle and flags. The injectable reader
only delivers when the app has an active registration that accepts the tag
technology, so tests exercise the same `onResume`/`onPause` and flag logic as
production.

### Can I test `NFC_DISABLED` and `NO_ADAPTER` UI?

Yes. Set the one-shot override with the adb broadcast or
`NfcKit.overrideNextEnableResult(...)`, then recreate the Activity or move it
through `onPause`/`onResume` so it calls `enable()` again. See
[Force an NFC-unavailable state](../README.md#4-force-an-nfc-unavailable-state).

### Does it work in a multi-process app?

Only in the app's default process. The init provider, receiver and activity
tracker live there. An Activity declared with `android:process` is not tracked,
and its reader mode uses the real platform reader. The provider logs a warning
when it detects such Activities. Multi-process support is not implemented; see
[ROADMAP.md](ROADMAP.md).

## Tests and automation

### Can I use it from Espresso, Compose or UiAutomator tests?

Yes, if the test code runs in the app process. Use `NfcKit.tap(spec, mode)` from
an `androidTest` source set; no adb call is needed. A `com.android.test` module
runs in its own process and cannot see the app's runtime, so it must use adb or
cold start. See [Tap from test code](../README.md#5-tap-from-test-code).

### Why does `ActivityScenario.close()` time out after a foreground tap?

Because the Activity calls `setIntent()` in `onNewIntent()`. `ActivityScenario`
matches lifecycle events against the launch intent, so it ignores every later
event and never sees `ON_DESTROY`; the tag is still delivered. Restore the launch
intent before closing. See
[ActivityScenario teardown after `setIntent()`](TESTING.md#activityscenario-teardown-after-setintent).

### Why do foreground and implicit delivery need a resumed Activity?

Android 10+ blocks background activity starts. The dispatcher deliberately
returns result `3` instead of silently starting nothing. Use `--cold` for a
closed or background app.

### Why does `mode=reader` return result `4`?

There is no active reader registration, or its flags do not accept the fake
tag's technology. Common causes: the Activity is not resumed, `enable()` was
never called, the flags only include NFC-B/F/V while the fake tag is NFC-A, or a
forced `NO_ADAPTER`/`NFC_DISABLED` override is still pending. See
[TROUBLESHOOTING.md](TROUBLESHOOTING.md#result-4).

### Why do `scripts/nfc-tap.sh` and `am broadcast` disagree?

The script maps result codes to distinct shell exit codes and can print JSON.
Read its output or use `--json`; the broadcast's textual `result=` is the same
delivery code. See the [result table](../README.md#3-send-a-tag).

### Can I inject tags without adb in a `com.android.test` module?

Not with the in-process API. That module runs in its own process; use the
receiver/cold-start flow from adb, or move the test into the app's `androidTest`
source set.

### Can I target a specific tag technology?

No. Every fake tag exposes `NfcA` + `Ndef` (NFC-A / Type 2). MifareUltralight,
IsoDep, NfcB/F/V and other tech lists are not fabricated. See the
[roadmap decision](ROADMAP.md#tag-technologies-beyond-nfc-a-type-2).
