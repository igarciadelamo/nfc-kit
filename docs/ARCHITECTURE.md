# Architecture

## Modules

```
nfc-kit/
├── nfc-reader: Android library, es.igarciadelamo.nfcreader
│   NfcReader, RealNfcReader, NfcReaders, TagCallback
│   → implementation() in the app · shipped in RELEASE
│
├── nfc-test: Android library, es.igarciadelamo.nfctest · DEBUG ONLY
│   NfcKit (programmatic API) · TagFactory · TagSpec/Parser
│   NfcTestReceiver · NfcTestInitProvider · NfcTestLaunchActivity
│   internal: ResumedActivityTracker · InjectableNfcReader
│             TagDispatcher · NfcIntentResolver · NdefReadService
│   → debugImplementation() in the app
│
├── sample: demo app, es.igarciadelamo.nfctest.sample
│   ReaderActivity · IntentActivity · ReceivedTags
│   (does not reference es.igarciadelamo.nfctest; only es.igarciadelamo.nfcreader)
│
└── sample-e2e: com.android.test, es.igarciadelamo.nfctest.sample.e2e
    ColdStartTest (UiAutomator, separate process)
    targetPackage = "es.igarciadelamo.nfctest.sample"
```

Dependencies: `:sample → :nfc-reader` (implementation) and
`:sample → :nfc-test` (debugImplementation); `:nfc-test → :nfc-reader`
(`api`). `:sample-e2e` does not depend on `:nfc-test`; it targets `:sample` and
uses UiAutomator.

## Artifact names

The published artifact IDs remain **`nfc-reader`** and **`nfc-test`** for the
`0.x` series. Renaming them to `nfc-kit-reader`/`nfc-kit-test` would change
JitPack coordinates and break every existing consumer for no functional gain.
The repository is `nfc-kit`, but there is intentionally no module with that
name; the [README names note](../README.md#why-nfc-kit) explains the mapping.
The decision is recorded in [ROADMAP.md](ROADMAP.md#artifact-names) and should be
revisited only at `1.0.0`, together with any move to Maven Central.

## Flow

```
 adb shell am broadcast -a es.igarciadelamo.nfctest.TAP -f 32 --es tag_b64 ... --es mode ...
        │
        ▼
 NfcTestReceiver            (debug-only, android.permission.DUMP)
        │
        ▼
  TagDispatcher.dispatch(spec, mode, behavior)
        │
        ├── reader: InjectableNfcReader.deliver(tag)
        ├── foreground: startActivity(Intent)
        ├── implicit: startActivity(Intent)
        └── auto: reader if flags accept, else implicit if a filter matches,
                  else foreground if an activity is resumed, else implicit
        │
        ▼
 Result code and data are returned through the broadcast.
```

## Cold-start flow

```
 adb shell am start -n <pkg>/es.igarciadelamo.nfctest.NfcTestLaunchActivity \
     --es tag_b64 <b64> --es id <id>
        │
        ▼
 NfcTestLaunchActivity (debug-only, DUMP, translucent, noHistory)
        │
        ├── TagSpecParser.parse(json)
        ├── TagFactory (PARCEL or REFLECTION)
        ├── NfcIntentResolver.resolve(spec, tag)
        ├── startActivity(Intent + FLAG_ACTIVITY_NEW_TASK)
        └── finish() without animation
        │
        ▼
 Destination activity (onCreate)
        │
        ▼
 logcat: cold id=<id> result=<code> data="..."
```

The trampoline is a real activity, so launching it from the shell does not hit
the Android background-activity restriction. It builds the tag, resolves the
NDEF → TECH → TAG cascade and forwards the intent. The destination sees the
normal NFC extras and `path=onCreate` or `path=onNewIntent`. The script waits
for the `cold id=... result=...` logcat line and uses `am start` without `-W`
because `-W` waits for an activity that may never open when the destination is
missing.

## Why the receiver runs in the app process

`android.nfc.Tag` is `Parcelable`, but its hidden fields are populated by the
platform. A separate helper process cannot create a tag that the app can use
for discovery metadata without sharing the same process. The debug provider
installs the injectable reader before `Application.onCreate`, and the receiver
delivers the tag through the same process. The production reader remains the
real platform reader in release builds.

## Startup and process support

Injection only supports the app's **default process**. The provider, receiver,
activity tracker and injectable reader all live there.

`NfcTestInitProvider` (`initOrder=1000`, `exported=false`) runs in the default
process before any component:

1. Registers `ResumedActivityTracker` (`ActivityLifecycleCallbacks`).
2. Creates `InjectableNfcReader` and installs it in `NfcReaders.factory`.
3. Logs `nfc-test debug runtime installed in process=<name>`.
4. Warns when the manifest declares Activities in another process; those
   Activities are not tracked and their `enable()` calls use the real reader.

`initOrder=1000` makes the provider run early, but it is not a guarantee against
every other provider. Do not initialize `NfcReaders.get()` in a field or a
top-level property that can run before the provider: call it lazily from
`onResume`, or from app code that runs after `Application.onCreate`. A cached
real reader silently bypasses injection.

In release the provider does not exist (the module is absent), so
`NfcReaders.get()` returns `RealNfcReader`.

Multi-process support is not implemented. An app that handles NFC in a
secondary process needs a separate design (for example a per-process runtime
plus a way to track resumed Activities across processes); document it as a new
issue before implementing it.

## Programmatic test API

`NfcKit` is the supported public entry point for in-process tests:

```kotlin
NfcKit.tap(spec, DeliveryMode.READER)
NfcKit.tap(json, DeliveryMode.AUTO)
NfcKit.tap(spec, DeliveryMode.READER, TagBehavior.NDEF_READ) // unreleased opt-in
NfcKit.overrideNextEnableResult(EnableOverride.NO_ADAPTER)
```

It calls the same `TagDispatcher` and `InjectableNfcReader` as the adb receiver,
so delivery semantics stay identical. It throws `IllegalStateException` when the
runtime is not installed in the current process; that happens in release builds
and in `com.android.test` modules, which run in their own process. Use adb or
cold start there.

## Optional simulated NDEF reads

Unreleased `TagBehavior.NDEF_READ` is a per-tag option, independent of delivery
mode. The equivalent TAP/trampoline string extra is `tag_behavior=ndef_read`;
the script forwards it with `--ndef-read`. Existing calls and missing options
remain `DISCOVERY_ONLY`. The JSON and `nfc-reader` API are unchanged.

The factory checks the explicit API allowlist, attaches an internal
`NdefReadService` Binder through the existing Parcel layout, and self-checks
metadata plus connect/read/close before dispatch. Android creates and uses its
own hidden-interface proxy; library code never references the hidden interface
or reflects a constructor. Failed/unsupported read requests never downgrade to
discovery data. Unknown option values are invalid requests (`2`); creation or
version/protocol failures return `5` (direct factory callers receive exceptions).

The service snapshots NDEF bytes per tag. It supplies only the required read
operations and rejects writes/other operations explicitly. Connection state is
owned by Android `Tag` objects, not a shared mutable service session: Parcel
copies start disconnected and may read independently and concurrently. Closing
one copy leaves others connected. Callers must not concurrently share the same
Tag object; wrappers for that object share platform state. The service holds no
global tag registry and rejects requests from another process.

This is memory-backed simulation, not RF or HCE. See the
[public activation/operations contract](../README.md#6-opt-in-to-simulated-ndef-reads-unreleased)
and [wire-protocol notes](PARCEL_LAYOUTS.md#simulated-ndef-read-protocol).

## Delivery and lifecycle

- Only one callback is active: the last activity that called `enable`.
- `disable()` (app `onPause`) clears it; `onActivityDestroyed` also clears it.
- `deliver()` checks `activity.isDestroyed` before enqueueing.
- The injected callback runs on `NfcTest-binder`, never on the main thread.
