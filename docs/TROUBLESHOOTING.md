# Troubleshooting

Start with the result code: every adb request returns one through
`am broadcast` and logs the same line under the `NfcTest` tag. The
[README result table](../README.md#3-send-a-tag) explains the numbers; this page
explains the causes and fixes.

## First checks

Run the doctor first; it prints the device, package, debug flag, nfc-test
components, DUMP permission, hidden API policy and the last `NfcTest` lines:

```bash
scripts/nfc-doctor.sh <package>
```

Then:

1. Build a **debug** variant. `:nfc-test` must be a `debugImplementation`
   dependency, never `implementation`.
2. Confirm the runtime installed in the app process:

   ```bash
   adb logcat -d -s NfcTest | grep "debug runtime installed"
   ```

   You should see `nfc-test debug runtime installed in process=<name>
   package=<pkg>`. A missing line means the provider did not run or the host is
   not debuggable.
3. Confirm the same package name is used everywhere:

   ```bash
   adb shell pm list packages | grep <pkg>
   ```

4. Run the request directly and read `result=` and `data="..."`:

   ```bash
   adb shell am broadcast -a es.igarciadelamo.nfctest.TAP -p <pkg> -f 32 \
     --es tag_b64 <base64-json> --es mode auto
   ```

## Result codes

| Result | Meaning | Usual cause |
| --- | --- | --- |
| `1` | Delivered or launched | The tag reached the reader callback or an Activity was started. |
| `2` | Invalid tag or request | Malformed JSON, missing extra, unknown key, unknown mode/tag behavior or unknown enable result. |
| `3` | No destination | No resumed Activity, no matching intent filter, or background launch blocked. |
| `4` | No reader | No active reader registration, or its flags exclude the fake tag. |
| `5` | Unexpected error | Tag creation failed, `startActivity` failed, dispatch threw, or the host is not debuggable. |

### Result 1

The request succeeded, but the UI may still look unchanged:

- Reader callbacks run on the `NfcTest-binder` thread, **after** `tap` or the
  broadcast returns. Wait for your own latch or observe `ReceivedTags`.
- Update views on the main thread with `runOnUiThread`.
- For foreground delivery, handle `onNewIntent`; the dispatcher starts the
  resumed Activity explicitly with `FLAG_ACTIVITY_SINGLE_TOP`. `singleTask` and
  other launch modes are not verified.
- Check that the Activity under test is the one you think is resumed; another
  Activity may be on top.
- A default tag cannot connect/read. For a connect-based callback, use the
  [NDEF-read opt-in](../README.md#6-opt-in-to-simulated-ndef-reads) (`0.5.0`, API 37 since `0.5.1`),
  or the [app-owned read interface](FAQ.md#why-does-my-reader-callback-receive-a-tag-but-not-its-message)
  on older artifacts. Result `1` is not proof of a successful read.

### Result 2

The request never reached the dispatcher. Check the JSON against the
[tag format](../README.md#tag-format):

```bash
adb shell am broadcast -a es.igarciadelamo.nfctest.TAP -p <pkg> -f 32 \
  --es tag '<json>' --es mode auto
```

- `uid` must be 4, 7 or 10 bytes: 8, 14 or 20 hexadecimal characters.
- `records` must be a non-empty array; unknown root/record keys are rejected.
- `readOnly` must be a JSON boolean, not `"true"`.
- `valueBase64` must be valid base64 and the message must stay under 16 KiB.
- `mode` must be `auto`, `reader`, `foreground` or `implicit`.
- Optional `tag_behavior` must be a string: `discovery_only` or `ndef_read`.
  It is a request extra, not a JSON field. Null, wrong-type and unknown values
  are rejected instead of reverting to discovery-only behavior.
- The enable-result override accepts only `enabled`, `nfc_disabled`,
  `no_adapter` or `passthrough`.

Unquoted `--es tag '{...}'` is often mangled by the shell. Prefer `tag_b64` or a
file with `scripts/nfc-tap.sh`. The schema at
[`scripts/tag-schema.json`](../scripts/tag-schema.json) catches most shape
errors before sending; `scripts/examples/` has working examples.

### Result 3

No destination was available:

- `foreground` and `implicit` need a **resumed** Activity. Android 10+ blocks
  background activity starts, so the dispatcher returns `3` instead of silently
  doing nothing.
- For a closed or background app, use `scripts/nfc-tap.sh --cold` (the
  trampoline is itself an Activity started by the shell).
- For `implicit`, a matching Activity must be installed with an intent filter
  for the NDEF/TECH/TAG action. `CATEGORY_DEFAULT` is required because
  resolution uses `MATCH_DEFAULT_ONLY`; `exported="false"` also prevents the
  platform from dispatching to it.
- Check the URI and MIME data in the filter. A tag with
  `https://example.com` needs a filter for the `https` scheme (and optionally
  the host); a MIME record needs the matching MIME type.
- The debug-only `no_destination` extra always produces result `3`; remove it
  from the `am start` command.

### Result 4

No reader-mode callback accepted the tag:

- Call `enable()` from `onResume`; if the Activity is paused or destroyed, the
  registration is cleared.
- Confirm reader mode returned `ENABLED`. A forced `NO_ADAPTER`/`NFC_DISABLED`
  override, or a real `passthrough` result of `NO_ADAPTER`/`NFC_DISABLED`,
  means no registration exists.
- Reader flags must include NFC-A, because the fake tag contains `NfcA`:
  `FLAG_READER_NFC_A` is in `NfcReader.DEFAULT_FLAGS`. A callback registered
  only for NFC-B/F/V correctly returns `4`.
- `auto` treats result `4` as a reason to try an intent; an explicit
  `mode=reader` reports it.
- If the Activity is in a secondary process, its reader mode uses the real
  platform reader and is not tracked by the debug runtime.

### Result 5

Something unexpected failed. The `data="..."` field and the logcat stack trace
usually name it:

- **Not debuggable:** the message contains
  `nfc-test is debug-only: the host app is not debuggable`. Use a debug build
  and `debugImplementation`.
- **Tag creation failed:** the fake tag could not pass its self-check. Check the
  UID and record sizes, and inspect `NfcTestDiag` logs. On API 35 the default
  hidden API policy blocks the REFLECTION strategy; PARCEL and AUTO still work.
- **`startActivity` failed:** the destination may be missing, not exported, or
  blocked by a background restriction. Check the resolved intent in logcat.
- **Dispatch threw:** the `cause` in `DeliveryResult` is the original exception.
- **Unsupported NDEF-read API:** opt-in reads support API 26, 30, 34, 35, 36 and 37
  only. Other APIs fail with an explicit message; use discovery-only tags or a
  verified API. Do not relax hidden-API settings: that does not extend support.
  An internal-protocol self-check failure also stops delivery, with no fallback.

`NfcReader.enable()` has its own result, not a delivery result:
`ENABLED`, `NO_ADAPTER`, `NFC_DISABLED` or `ERROR`. `ERROR` means the platform
raised `SecurityException` or `IllegalStateException`, usually a missing NFC
permission or a dead NFC service.

## The broadcast is not received

- Use `-f 32`: it sets `FLAG_INCLUDE_STOPPED_PACKAGES`, so a freshly installed
  app in the stopped state still receives the broadcast.
- Pass `-p <pkg>` so the implicit action cannot be delivered to another app.
- The receiver and the cold-start trampoline require
  `android.permission.DUMP`. The adb shell identity has it; a normal app or
  `run-as` does not. This is intentional.
- Use the exact action `es.igarciadelamo.nfctest.TAP`. The enable override uses
  `es.igarciadelamo.nfctest.ENABLE_RESULT`.
- Check that neither component was removed from the manifest by a manifest
  merger or a release build.
- If `am broadcast` prints `result=0` with no `NfcTest` line, the receiver did
  not run; check the package name, the action and the stopped state.

## Background restrictions and `--cold`

`foreground` and `implicit` require a visible Activity because Android 10+
blocks background activity starts. `reader` also needs the Activity's `onResume`
to have run. Options:

- Bring the app to the foreground before sending the request.
- Use `scripts/nfc-tap.sh --cold <pkg> <json>` to start the translucent
  trampoline from the shell and forward the resolved intent.
- Start the destination with adb and let it call `enable()` again.

`--cold` waits for the `cold id=<id> result=<code>` logcat line. Increase
`--timeout` (or `NFC_TAP_TIMEOUT`) on slow emulators. The script reports `pid
before=... after=...`; `--keep-process` skips `force-stop`.

## Intent filters and `CATEGORY_DEFAULT`

The resolver queries with `MATCH_DEFAULT_ONLY`. An Activity without
`CATEGORY_DEFAULT` is ignored even if the action and data match. A minimal
filter:

```xml
<intent-filter>
    <action android:name="android.nfc.action.NDEF_DISCOVERED" />
    <category android:name="android.intent.category.DEFAULT" />
    <data android:scheme="https" />
</intent-filter>
```

Use `android:exported="true"` on the destination. For `TECH_DISCOVERED`, add the
`meta-data` tech list (`<tech-list>` entries). Malformed or missing metadata is
skipped, and resolution falls through to `TAG_DISCOVERED`.

## TECH_DISCOVERED filters

A tag matches a `<tech-list>` only when it contains **every** technology in that
list. Empty lists do not match. If your filter requires `Ndef`, the fake tag has
it; if it requires `IsoDep`, `MifareUltralight`, `NfcB`, `NfcF` or `NfcV`, it
does not. See
[tag technologies beyond NFC-A Type 2](ROADMAP.md#tag-technologies-beyond-nfc-a-type-2).

## Hidden API policy and REFLECTION

`TagFactory` has three strategies:

- `PARCEL` (default and AUTO fallback): writes the platform's Parcel layout and
  reads it with public `Tag.CREATOR`. No hidden API.
- `REFLECTION`: calls the hidden `Tag.createMockTag`. The default hidden API
  policy can filter it, especially on API 35.
- `AUTO`: tries PARCEL, self-checks, then REFLECTION.

That fallback applies to discovery-only tags. With `TagBehavior.NDEF_READ`,
`AUTO` uses only the service-backed Parcel path and validates connect/read/close;
`REFLECTION` is explicitly unsupported. No policy changes are needed for reads.

If a test uses `REFLECTION` explicitly and the method is filtered, it throws
`IllegalStateException` with a hint. On a disposable test emulator:

```bash
adb shell settings put global hidden_api_policy 1
```

The repo's 14 skipped `:nfc-test` cases are exactly the explicit REFLECTION
cases under the default policy. Do not make production code depend on hidden
APIs.

## OEM and physical-device differences

The repository's device matrix uses AOSP emulators. OEM devices may:

- disable reader mode or return `ERROR` when the NFC service is restricted;
- restrict background activity starts more aggressively;
- hide `Tag.createMockTag` with a different policy;
- require NFC to be enabled for the app process to start.

Check `enable()`'s result, `adb shell dumpsys nfc`, and the `NfcTest` log. Use
`passthrough` to distinguish the injected result from the real one. Report OEM
results with the device model and API level.

## Multi-process apps

The init provider, receiver and tracker run in the default process. If an
Activity runs in another process:

- the startup log warns about it (if the manifest declares such Activities);
- that Activity is not tracked for foreground/implicit delivery;
- its `enable()` call uses `RealNfcReader`, not the injectable one.

There is no multi-process support in 0.5.1. See
[ARCHITECTURE.md](ARCHITECTURE.md#startup-and-process-support) and
[ROADMAP.md](ROADMAP.md).

## Collect logs

```bash
# Runtime, dispatch and delivery lines
adb logcat -d -s NfcTest

# TagFactory diagnostics (including hidden API signatures)
adb logcat -d -s NfcTestDiag

# NFC service state
adb shell dumpsys nfc | head -60

# One machine-readable result from the helper script
scripts/nfc-tap.sh --json --timeout 30 <pkg> scripts/examples/uri-text.json
```

Attach the `NfcTest` lines, the exact command, the result code, the API level and
whether the app is a debug build when reporting an issue. The issue template asks
for the same details.

## ActivityScenario teardown

If `ActivityScenario.close()` throws:

```
Activity never becomes requested state "[DESTROYED]" (last lifecycle transition = "PAUSED")
```

and logcat shows `Activity lifecycle changed event received but ignored because
the intent does not match` under the `ActivityScenario` tag, the Activity called
`setIntent()` in `onNewIntent()`. Delivery succeeded; this is an `androidx.test`
limitation. Restore the launch intent before closing. See
[TESTING.md](TESTING.md#activityscenario-teardown-after-setintent).

## Programmatic API

`NfcKit.tap(...)` throws `IllegalStateException` when the runtime is not
installed in the current process. That is expected in a release build and in a
`com.android.test` module, which runs in its own process. Use adb there, or move
the test to the app's `androidTest` source set. Invalid JSON throws
`TagSpecException`. Reader callbacks are asynchronous; wait for a latch before
asserting.
