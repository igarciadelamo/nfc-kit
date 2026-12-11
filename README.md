<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logo-wordmark-dark.svg?v=2">
    <img src="docs/assets/logo-wordmark.svg?v=2" width="70%" alt="NFC Kit — fake NFC tags for Android emulators">
  </picture>
</p>

<p align="center">
  <sub>Inject tags from <code>adb</code> and exercise the same app code paths for reader mode, foreground dispatch and cold start — without a physical tag or an NFC radio.</sub>
</p>

<p align="center">
  <a href="https://jitpack.io/#igarciadelamo/nfc-kit"><img src="https://jitpack.io/v/igarciadelamo/nfc-kit.svg" alt="JitPack"></a>
  <a href="https://github.com/igarciadelamo/nfc-kit/actions/workflows/ci.yml"><img src="https://github.com/igarciadelamo/nfc-kit/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-blue.svg?style=flat-square" alt="License: Apache 2.0"></a>
  <img src="https://img.shields.io/badge/minSdk-26-3DDC84.svg?style=flat-square&logo=android&logoColor=white" alt="minSdk 26">
</p>

---

> **Status:** pre-1.0 (`0.x`). The public API may change in minor releases; see
> [CHANGELOG.md](CHANGELOG.md) for the release history and stability policy.

> **What it doesn't do**
>
> - No HCE card emulation and no phone-to-phone NFC.
> - No injection into third-party APKs or release builds.
> - No NDEF I/O in current releases: `connect()`, `getNdefMessage()` and
>   `writeNdefMessage()` fail;
>   use `getCachedNdefMessage()` for discovery data.
> - NFC-A / Type 2 tags only.

> **0.5.1:** optional [simulated NDEF reads](#6-opt-in-to-simulated-ndef-reads) now cover
> API 26, 30, 34, 35, 36 and 37. Discovery-only injection remains the default.

## Try it in 2 minutes

```bash
git clone https://github.com/igarciadelamo/nfc-kit.git
cd nfc-kit
./gradlew :sample:installDebug
```

Open the **NFC Kit sample** app on the emulator or device, then send a fake tag
from another terminal:

```bash
scripts/nfc-tap.sh es.igarciadelamo.nfctest.sample scripts/examples/uri-text.json
```

The script prints a `result=1` line and the sample app shows the delivered UID
(`01020304`) and the URI and text records. No NFC radio is required.

`nfc-tap.sh` needs `adb` on your `PATH` and a running emulator or device. On
Windows, run it from Git Bash or WSL; native PowerShell and `cmd` are not
supported. Set `ADB=/path/to/adb` if `adb` is not on `PATH`.

To use NFC Kit in your own app, add the JitPack repository (see
[JitPack](#jitpack)) and these dependencies:

```kotlin
implementation("com.github.igarciadelamo.nfc-kit:nfc-reader:0.5.1")
debugImplementation("com.github.igarciadelamo.nfc-kit:nfc-test:0.5.1")
```

## Demo

<p align="center">
  <img src="docs/demo.gif" width="800" alt="scripts/nfc-tap.sh sending a fake tag and the sample app showing it">
</p>

The command above sends `scripts/examples/uri-text.json` to the sample app while
it is open. The tag arrives through reader mode and the app shows the delivered
UID and NDEF records.

The GIF shows that flow end to end.

## Screenshots

![Reader mode waiting for a tag, next to the delivered tag modal](docs/assets/screenshots.png)

[Full-size reader screenshot](docs/assets/screenshot-reader.png) ·
[full-size tag modal](docs/assets/screenshot-modal.png)

## Why nfc-kit?

Android emulators have no NFC radio. Testing tag discovery normally needs
physical tags, a hardware device or a custom build of your app.

In debug builds the `:nfc-test` module fabricates an `android.nfc.Tag` with an
`NdefMessage`, injects it from `adb`, and lets your app receive it through the
lifecycle it already implements. No test-only branches in your app.

> **Names:** *NFC Kit* is the project and the artifact family. `:nfc-reader` is
> the production module and the only one that ships in release; `:nfc-test` is
> the debug-only injection module. The repository root is `nfc-kit`; there is no
> module with that name. The artifact IDs intentionally stay `nfc-reader` and
> `nfc-test` for `0.x`; see
> [the naming decision](docs/ARCHITECTURE.md#artifact-names).

- **Reader mode, foreground dispatch and cold start** — pick the path you want to test.
- **Automatic delivery** — `auto` uses the reader when its flags accept the tag,
  then a matching intent filter, then the foreground activity.
- **Declarative tags** — describe UID and NDEF records in a small JSON file.
- **Debug-only** — the injection module never ships in release builds.
- **Verified locally** — instrumented suites run on the managed devices listed
  in [Verification](#verification), outside CI.

> **Scope:** the `:nfc-test` module is compiled into the app under test as a
> debug-only dependency. It cannot inject tags into a third-party APK or a
> release build. Reader mode is the only production code change: tags must be
> read through `NfcReaders`. Foreground and implicit delivery reuse the intent
> filters and NFC handling the app already has.

## How it works

```
adb broadcast ──► NfcTestReceiver ──► TagDispatcher ──┬─► InjectableNfcReader ──► app callback
                                                      └─► Intent (foreground / implicit)

adb shell am start ──► NfcTestLaunchActivity ──► NfcIntentResolver ──► Intent (cold start)
```

The debug provider installs `InjectableNfcReader` in `NfcReaders.factory` before
`Application.onCreate`, and the receiver runs in the app process so the fabricated
tag is usable there. Release builds have no provider, so `NfcReaders.get()` returns
the real platform reader.

Injection only supports the app's **default process**. The provider, receiver and
activity tracker all live there; an Activity declared with `android:process` never
calls `enable()` through the injectable reader and is not tracked for foreground
delivery. The provider logs the process it runs in and warns when the manifest
declares Activities in another process. Do not cache `NfcReaders.get()` in a
field or top-level property that is initialized before the provider runs: call it
lazily from `onResume` or later app code. See
[Architecture](docs/ARCHITECTURE.md#startup-and-process-support).

## Modules

| Module | Build | Purpose |
| --- | --- | --- |
| `:nfc-reader` | `implementation` | Production `NfcReader` facade, `RealNfcReader` and `NfcReaders`. Platform NFC only. |
| `:nfc-test` | `debugImplementation` | Debug-only receiver, init provider, tag factory and cold-start trampoline. |
| `:sample` | demo | Minimal app showing reader mode and intent delivery. |
| `:sample-e2e` | tests | UiAutomator cold-start test against the sample. |

`:nfc-reader` is the only module that ships in release. It contains no test
code: it is the reader-mode facade plus the `NfcReaders` swap point that
`:nfc-test` replaces in debug builds.

## Requirements

- JDK 17. This is the minimum and the version CI uses; newer JDKs work locally.
- Android SDK with `compileSdk` 37 to build this repository.
- AOSP API 26 system image for the compatibility suite, and AOSP API 30, 34, 35,
  36 and 37 images for the main matrix.

The published `:nfc-reader` AAR merges the `NFC` permission and declares
`android.hardware.nfc` with `required="false"`, so consumers do not declare them
and the app remains installable on devices without NFC hardware. If you consume
the source module directly, the same manifest is merged automatically. The
library never forces NFC hardware filtering.

## Compatibility

| API level | Status | Verified |
| --- | --- | --- |
| 26 | Verified (`minSdk`) | 2026-12-05, `compatGroupAndroidTest` |
| 30 | Verified | 2026-12-05, `allDevicesGroupAndroidTest` |
| 34 | Verified | 2026-12-05, `allDevicesGroupAndroidTest` |
| 35 | Verified | 2026-12-06, `:nfc-test:api35DebugAndroidTest` |
| 36 | Verified | 2026-12-05, `allDevicesGroupAndroidTest` |
| 37 | Verified | 2026-12-11, `:nfc-test:api37DebugAndroidTest` and per-module API 37 suites |

The repository builds with `compileSdk` 37. The AARs declare `minCompileSdk` 30,
so consumer apps can compile with API 30 or newer.

## Getting started

### 1. Add the dependencies

Inside this repository the modules are consumed as projects:

```kotlin
dependencies {
    implementation(project(":nfc-reader"))
    debugImplementation(project(":nfc-test"))
}
```

A consuming app uses the published coordinates instead; see [JitPack](#jitpack).

### 2. Read tags through the facade

Call `enable()` from `onResume` and `disable()` from `onPause`. In debug builds a
`ContentProvider` installs an injectable reader before `Application.onCreate`;
release builds get the real platform reader.

```kotlin
class MyActivity : Activity() {
    private val reader = NfcReaders.get()

    private val callback = TagCallback { tag ->
        // Runs on the reader thread, never on the main thread.
        val uid = tag.id.joinToString("") { "%02X".format(it) }
    }

    override fun onResume() {
        super.onResume()
        when (reader.enable(this, callback)) {
            EnableResult.ENABLED -> Unit
            else -> showNfcUnavailable() // NO_ADAPTER, NFC_DISABLED or ERROR
        }
    }

    override fun onPause() {
        reader.disable(this)
        super.onPause()
    }
}
```

The current injected tag supports discovery metadata, not `connect()`-based
reads by default. If your callback connects to the tag, see the
[reader troubleshooting and app-owned read interface](docs/FAQ.md#why-does-my-reader-callback-receive-a-tag-but-not-its-message).
`0.5.0` added [explicit simulated NDEF reads](#6-opt-in-to-simulated-ndef-reads);
`0.5.1` extends them to API 37.

### 3. Send a tag

```bash
scripts/nfc-tap.sh <package> scripts/examples/uri-text.json
```

Or call the broadcast directly:

```bash
adb shell am broadcast -a es.igarciadelamo.nfctest.TAP -p <pkg> -f 32 \
  --es tag_b64 <b64> --es mode auto
```

`-f 32` sets `FLAG_INCLUDE_STOPPED_PACKAGES`, so a freshly installed app in the
stopped state still receives the broadcast.

> **Windows:** run `scripts/*.sh` from WSL or Git Bash, or use the equivalent
> `adb` commands from
> [Troubleshooting](docs/TROUBLESHOOTING.md#collect-logs). The helper scripts
> require `bash`, `adb` and standard Unix tools.

| Mode | Behaviour | Change in your app |
| --- | --- | --- |
| `auto` *(default)* | Reader if a registration accepts the tag technology, otherwise implicit if a manifest filter matches, otherwise foreground. | Whatever the chosen path needs. |
| `reader` | Delivers to the active reader-mode callback when its flags accept the tag technology. | Read through `NfcReaders.get()` and call `enable()` / `disable()`. |
| `foreground` | Starts the resumed activity with the NFC intent. Does not verify `enableForegroundDispatch`. | Handle the NFC intent in `onNewIntent()`. No new code. |
| `implicit` | Starts an activity through the NDEF/TECH/TAG intent cascade. | Declare the intent filters. No code change. |

Reader-mode flags are honoured: a fake NFC-A tag is only delivered when the
registered flags include `FLAG_READER_NFC_A` (the default flags do). A callback
registered only for NFC-B/F/V does not receive it; with `mode=reader` the request
returns `result=4`, and `auto` falls back to an intent.

`foreground` delivers the NFC intent to the resumed activity; it does not call
or verify `NfcAdapter.enableForegroundDispatch`. A green foreground test proves
the Activity handles the intent, not that dispatch is configured; use `implicit`
or `reader` when the test must prove dispatch configuration. `auto` uses reader
mode when its flags accept the tag, prefers `implicit` when a manifest filter
matches, and falls back to `foreground` when no filter matches but an Activity
is resumed.

`foreground` and `implicit` require a foreground activity; without one they
return `result=3`.

| Result | Meaning |
| --- | --- |
| `1` | Delivered or launched. |
| `2` | Invalid tag or request (malformed JSON, missing extra, unknown mode). |
| `3` | No destination. |
| `4` | No active reader mode, or its flags exclude the tag technology. |
| `5` | Unexpected error. |

See [Troubleshooting](docs/TROUBLESHOOTING.md#result-codes) for the usual causes
and fixes. `scripts/nfc-tap.sh` maps each result to a distinct exit code, so CI
can tell the failure apart without parsing text:

| Exit | Result |
| --- | --- |
| `0` | `1` delivered |
| `10` | `2` invalid tag or request |
| `11` | `3` no destination |
| `12` | `4` no reader or tag filtered |
| `13` | `5` unexpected error |
| `14` | no result or timeout |
| `2` | usage error |

For `implicit` and cold start, the destination activity needs the usual NFC
intent filters. This is all a URL tag needs:

```xml
<activity
    android:name=".TagActivity"
    android:exported="true"
    android:launchMode="singleTop">
    <intent-filter>
        <action android:name="android.nfc.action.NDEF_DISCOVERED" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:scheme="https" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.nfc.action.TAG_DISCOVERED" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

`foreground` does not use these filters: it delivers to the resumed activity, so
handle the intent in `onNewIntent()`. `implicit` and cold start resolve
NDEF → TECH → TAG against them. A `TECH_DISCOVERED` filter also needs a
`meta-data` tech list; the resolver matches a tag when it contains every
technology in at least one `<tech-list>`. Malformed or missing meta-data is
skipped and resolution falls through to `TAG_DISCOVERED`.

### 4. Force an NFC-unavailable state

In a debug build `enable()` reports `ENABLED` by default, even on an emulator
without NFC hardware, so the rest of the app can be exercised. To reach the
`NO_ADAPTER` / `NFC_DISABLED` screens, force the result of the **next**
`enable()` call:

```bash
adb shell am broadcast -a es.igarciadelamo.nfctest.ENABLE_RESULT -p <pkg> -f 32 \
  --es result no_adapter
```

Accepted values are `enabled`, `nfc_disabled`, `no_adapter` and `passthrough`.
The override is consumed by that one call and then reverts to `ENABLED`;
`enabled` cancels a pending override. `passthrough` returns whatever the real
platform reader returned, which is useful on physical devices. Recreate the
Activity or move it through `onPause`/`onResume` so it calls `enable()` again
and picks up the override. The same mechanism is available from test code:

```kotlin
NfcKit.overrideNextEnableResult(EnableOverride.NO_ADAPTER)
```

The next `enable()` returns `NO_ADAPTER` and does not register the callback, so
reader-mode delivery reports result `4` until a following `enable()` succeeds.
The sample `ReaderActivity` shows the matching message.

### 5. Tap from test code

Tests in the app's own `androidTest` source set run in the app process and can
inject a tag without adb:

```kotlin
val result = NfcKit.tap(uriTextJson, DeliveryMode.READER)
assertEquals(DeliveryResult.CODE_DELIVERED, result.code)
```

`NfcKit.tap` parses the same JSON as the receiver and returns a
`DeliveryResult`. For `READER` the callback runs asynchronously on the
`NfcTest-binder` thread after `tap` returns. For `FOREGROUND` and `IMPLICIT` the
Intent is started synchronously on the calling thread and delivered to the
destination on the main thread. Make sure an Activity is resumed before calling
`tap`.

A `com.android.test` module (like `:sample-e2e`) runs in its own process and
cannot see the app's runtime; keep using adb or cold start there. If your test
code compiles against the published artifacts, add `nfc-test` to both
`debugImplementation` (for the app) and `androidTestImplementation` (for the
test code).

If the Activity calls `setIntent()` in `onNewIntent()`, restore the launch
intent before closing the scenario. `ActivityScenario` otherwise ignores the
teardown events and `close()` times out; see
[ActivityScenario teardown after `setIntent()`](docs/TESTING.md#activityscenario-teardown-after-setintent).

### 6. Opt in to simulated NDEF reads

**New in `0.5.0`, API 37 since `0.5.1`.** The app under test must include
`nfc-test` 0.5.1; a newer
script cannot enable reads in an older APK.
The option belongs to each injection request, not to the tag JSON or a global
setting:

```kotlin
val result = NfcKit.tap(spec, DeliveryMode.READER, TagBehavior.NDEF_READ)
// JSON is accepted too, with the same unchanged schema:
val resultFromJson = NfcKit.tap(json, behavior = TagBehavior.NDEF_READ)
```

```bash
scripts/nfc-tap.sh --ndef-read <package> scripts/examples/vcard.json reader

adb shell am broadcast -a es.igarciadelamo.nfctest.TAP -p <package> -f 32 \
  --es tag_b64 <base64-json> --es mode reader --es tag_behavior ndef_read
```

The receiver and cold-start trampoline accept `discovery_only` (default) or
`ndef_read`. `--ndef-read` can be combined with `--cold`. Omitting the option on
the next request returns to discovery-only behavior; it never affects real
platform tags, reader flags or release builds. Unknown/wrong-type values return
result `2`. On unverified APIs, requested NDEF reads return `5` with an explicit
message; no cached-data or reflection fallback is applied.

**Supported APIs: 26, 30, 34, 35, 36 and 37 only.** `NDEF_READ` uses a private Android
Binder protocol, so other API levels are deliberately rejected, even between
these versions. OEM/physical-device stacks remain unverified.

| Operation on an opted-in tag | Behavior |
| --- | --- |
| `Ndef.connect()` / `isConnected` | Connects in memory; reports platform connection state. |
| `getNdefMessage()` | Returns the fixed message configured by the spec, requiring a connection. |
| `close()` | Disconnects; safe before connect or when repeated. Reconnection is supported. |
| Read before connect / after close | Platform `IllegalStateException`. |
| `writeNdefMessage()` while connected | `IOException`; the message never changes. |
| Non-NDEF connection / other service operations | Explicitly unsupported; no transceive, formatting or making tags read-only. |
| Cached message, UID, technologies, `readOnly` | Existing discovery metadata; `isWritable` is not a promise of write support. |

An opted-in tag snapshots its message. Parcel copies share that immutable data
but start disconnected and have independent platform connection state; closing
one copy does not close another. Do not use the same `Tag` object concurrently:
its technology wrappers share Android's connection state. Use separate Parcel
copies for independent concurrent reads, in the same app process only.

Reader code still goes through `NfcReaders` and runs off the main thread. A
successful tap means delivery, not that the callback read or processed the
message: assert the consumed payload/UI. The sample's normal callback still
uses cached data; its injection tests register a connect/read/close callback to
exercise this contract. This is not NFC radio or HCE interoperability testing.

Direct factory users can call `spec.toTag(TagBehavior.NDEF_READ)` or
`TagFactory.create(uid, message, behavior = TagBehavior.NDEF_READ)`.
`TagStrategy.AUTO`/`PARCEL` work; explicit `REFLECTION` with `NDEF_READ` throws
`UnsupportedOperationException`. Direct factory calls also throw on unsupported
APIs instead of returning a delivery result. See the
[protocol and lifetime notes](docs/PARCEL_LAYOUTS.md#simulated-ndef-read-protocol).

## Cold start

`NfcTestLaunchActivity` is a translucent trampoline that builds the tag,
resolves the NDEF → TECH → TAG cascade and forwards the intent. Launching it from
the shell avoids the background-activity restriction, and the destination still
sees the normal NFC extras. It reuses the destination's intent filters and its
`onCreate()` intent handling, so no test-only code is needed.

```bash
scripts/nfc-tap.sh --cold <package> scripts/examples/uri-text.json
```

The script `force-stop`s the app, waits for the `cold id=<id> result=<code>`
logcat line (20 seconds by default), prints `pid before=... after=...`, and
exits non-zero unless the result is `1`. Set `NFC_TAP_TIMEOUT` or pass
`--timeout <seconds>` to tune the wait on slow emulators. It honors
`ANDROID_SERIAL`; pass `--keep-process` to skip the `force-stop` and launch into
the running process instead.

CI can use `--json` to get one object instead of the human-readable output:

```bash
scripts/nfc-tap.sh --cold --json --timeout 30 <package> scripts/examples/uri-text.json
```

The object contains `result` (the delivery code, or `null` on timeout), `code`
(the shell exit code), `message` and `pid`.

The activity is debug-only and guarded by `android.permission.DUMP`. The debug
extra `--ez no_destination true` forces the "no destination" branch for testing.
The trampoline that reads it is rejected in release builds by
`verifyReleaseHasNoNfcTest`.

## Tag format

```json
{
  "uid": "01020304",
  "readOnly": false,
  "records": [
    {"type": "uri", "value": "https://example.com"},
    {"type": "text", "lang": "en", "value": "hello"},
    {"type": "mime", "mime": "text/vcard", "valueBase64": "..."},
    {"type": "external", "domain": "example.com", "typeName": "t", "valueBase64": "..."}
  ]
}
```

| Record | Fields |
| --- | --- |
| `uri` | `value` |
| `text` | `value`, optional `lang` (defaults to `en`) |
| `mime` | `mime`, `valueBase64` |
| `external` | `domain`, `typeName`, `valueBase64` |

`uid` is required and must be 4, 7 or 10 bytes in hex; at least one record is
required, and the message is limited to 16 KiB.

The machine-readable schema is
[`scripts/tag-schema.json`](scripts/tag-schema.json). See
[`scripts/examples/`](scripts/examples) for ready-to-use tags (`uri-text`,
`text-only`, `read-only-text`, `mime`, `external`, `vcard` and a 10-byte UID).

## JitPack

The libraries are published from git tags. Add JitPack and depend on the modules
you need:

```kotlin
repositories {
    maven { url = uri("https://jitpack.io") }
}

dependencies {
    implementation("com.github.igarciadelamo.nfc-kit:nfc-reader:0.5.1")
    debugImplementation("com.github.igarciadelamo.nfc-kit:nfc-test:0.5.1")
}
```

`0.5.1` is the latest published version. The strategy for `0.x` and the
`1.0.0` Maven Central plan are documented in
[docs/PUBLISHING.md](docs/PUBLISHING.md). Pushing a `vX.Y.Z` tag runs the
[Release workflow](.github/workflows/release.yml), which validates the version,
runs the checks, attaches both AARs, the sample debug APK and `SHA256SUMS`, and
creates the GitHub Release from the changelog. See the
[release checklist](CONTRIBUTING.md#release-process).

`:nfc-test` brings `:nfc-reader` transitively in debug builds. Keep the explicit
`:nfc-reader` dependency for release builds, and add the [release
guard](#release-guard) so a mistaken `implementation` dependency fails the
build.

## Release guard

`:nfc-test` must stay on the debug classpath. If it accidentally becomes an
`implementation` dependency, the runtime refuses to install in a non-debuggable
app and logs `nfc-test is debug-only`, but a Gradle check catches the mistake
earlier. Add this to your app module:

```kotlin
// app/build.gradle.kts
val verifyReleaseHasNoNfcTest = tasks.register("verifyReleaseHasNoNfcTest") {
    group = "verification"
    description = "Fails if the debug-only nfc-test module leaks into the release classpath."
    doLast {
        val leaked = configurations.getByName("releaseRuntimeClasspath").files
            .filter { it.name.contains("nfc-test") || it.path.contains("/nfc-test/") }
        check(leaked.isEmpty()) {
            "nfc-test must not be on the release classpath: ${leaked.joinToString()}"
        }
    }
}

tasks.named("check") { dependsOn(verifyReleaseHasNoNfcTest) }
```

This repository's sample runs the same idea against the packaged release APK in
`:sample:verifyReleaseHasNoNfcTest`, which also runs in CI.

## Verification

CI runs the JVM tests, the debug/release builds, Android lint and the release
guard:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lint :sample:verifyReleaseHasNoNfcTest
./gradlew spotlessCheck
```

A separate **Device tests** workflow runs the instrumentation suites on API 34.
It is triggered manually and on a weekly schedule; it is not a required check
for pull requests. The full managed-device matrix still runs locally:

```bash
./gradlew assembleDebugAndroidTest
./gradlew :nfc-test:compatGroupAndroidTest
./gradlew :nfc-test:allDevicesGroupAndroidTest
./gradlew :sample:allDevicesGroupAndroidTest
./gradlew :sample-e2e:allDevicesGroupAndroidTest
```

`compatGroupAndroidTest` runs the library tests on API 26, the `minSdk` floor;
`allDevicesGroupAndroidTest` runs the main matrix on API 30, 34, 35, 36 and 37.
Use `:nfc-test:api35DebugAndroidTest` for the focused API 35 check.

To check the published artifacts locally:

```bash
./gradlew publishToMavenLocal
```

For an external check, build a separate app against the JitPack coordinates with
`compileSdk` 30 or newer, then run reader mode and `scripts/nfc-tap.sh --cold`
against it.

The `REFLECTION` tag strategy needs `hidden_api_policy=1` while the emulator
boots. Without it, the `REFLECTION` cases are skipped instead of failing.

<details>
<summary>Running managed devices one at a time</summary>

`maxConcurrentDevices=1` in `gradle.properties` keeps Gradle Managed Devices from
starting more than one emulator at a time. To run one module and one API per
command, use the per-API task names:

```bash
./gradlew :nfc-test:api26DebugAndroidTest
./gradlew :nfc-test:api30DebugAndroidTest
./gradlew :nfc-test:api34DebugAndroidTest
./gradlew :nfc-test:api35DebugAndroidTest
./gradlew :nfc-test:api36DebugAndroidTest
./gradlew :nfc-test:api37DebugAndroidTest
```

The same pattern applies to `:nfc-reader`, `:sample` and `:sample-e2e`. The
`compatGroupAndroidTest` alias runs API 26; `allDevicesGroupAndroidTest` runs
API 30, 34, 35, 36 and 37.

</details>

## Known limitations

- **No card emulation or peer-to-peer.** The tag is fabricated inside your app.
  There is no HCE and no phone-to-phone NFC.
- **NFC-A Type 2 only.** Every fake tag exposes `NfcA` + `Ndef`. MifareUltralight,
  IsoDep, NfcB, NfcF and NfcV are not fabricated; see the
  [roadmap decision](docs/ROADMAP.md#tag-technologies-beyond-nfc-a-type-2).
- **Discovery-only by default.** The injected `Tag` carries discovery
  metadata (`id`, `techList`, `cachedNdefMessage`) but has no `INfcTag`, so
  `connect()`, `getNdefMessage()` and `writeNdefMessage()` fail. Use
  `getCachedNdefMessage()` for the discovery payload. `0.5.1` adds [opt-in simulated
  reads](#6-opt-in-to-simulated-ndef-reads), not real NFC I/O;
  [connect-based apps can use an app-owned read interface today](docs/FAQ.md#why-does-my-reader-callback-receive-a-tag-but-not-its-message).
- **Malformed tech-list filters are ignored.** If the `meta-data` XML cannot be
  loaded or parsed, the activity is skipped and resolution falls through to
  `TAG_DISCOVERED`.
- **`ActivityScenario` teardown after `setIntent()`.** An Activity that calls
  `setIntent()` in `onNewIntent()` makes `ActivityScenario` ignore later
  lifecycle events, so `close()` times out after 45 seconds. Tag delivery and
  assertions are unaffected; restore the launch intent before closing. See
  [`docs/TESTING.md`](docs/TESTING.md#activityscenario-teardown-after-setintent).
- **Foreground dispatch is not verified.** `foreground` starts the resumed
  activity with the NFC intent; it cannot prove that the app called
  `enableForegroundDispatch`.
- **`singleTask` is not verified.** Foreground dispatch is tested with
  `singleTop`; a `singleTask` destination has not been verified.
- **`getReferrer()` differs.** A cold-start destination sees the app itself as
  referrer, not `null` as with the platform.
- **Foreground and implicit need a resumed activity.** From the background both
  return `result=3`; use `--cold` for closed or background apps.
- **Default process only.** An Activity declared with `android:process` is not
  tracked, and its reader mode uses the real platform reader. The provider logs
  a warning when it detects such Activities. Multi-process support is not
  implemented.
- **Reader mode needs `NfcReaders`.** Reader-mode injection replaces the
  implementation behind `NfcReaders`; calling `NfcAdapter` or constructing
  `RealNfcReader` directly bypasses it.
- **Do not cache `NfcReaders.get()` too early.** The provider replaces the
  factory before `Application.onCreate`, but a top-level property or an
  early-initialized field can capture the real reader before that. Call `get()`
  lazily from `onResume` or later app code.
- **Debug builds only.** The module cannot target a third-party APK or a release
  build. Never ship `:nfc-test` in release.

## API reference

The API reference is generated with Dokka from the two library modules:
[Dokka HTML](https://igarciadelamo.github.io/nfc-kit/).

It is deployed from `main` by the **API docs** workflow. Enable GitHub Pages
with **GitHub Actions** as the source once in repository settings, then run the
workflow. To build it locally:

```bash
./gradlew dokkaGenerate
# build/dokka/html/index.html
```

## Documentation

| Document | Contents |
| --- | --- |
| [`docs/FAQ.md`](docs/FAQ.md) | Scope, reader mode, multi-process and test-API questions. |
| [`docs/TESTING.md`](docs/TESTING.md) | In-app tests and the `ActivityScenario` teardown workaround for `onNewIntent` apps. |
| [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md) | Result codes, background restrictions, filters, hidden API and logs. |
| [`docs/VERIFICATION.md`](docs/VERIFICATION.md) | Current device/JVM matrix, environment and known gaps. |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Near-term work, tag-technology and naming decisions, out-of-scope items. |
| [`docs/PUBLISHING.md`](docs/PUBLISHING.md) | JitPack for `0.x`, artifact contents and the `1.0.0` Maven Central plan. |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Module map, delivery flow, startup and process support. |
| [`docs/PARCEL_LAYOUTS.md`](docs/PARCEL_LAYOUTS.md) | `Tag` parcel layouts per API level. |
| [`CHANGELOG.md`](CHANGELOG.md) | Release history and the `0.x` stability policy. |

See [CONTRIBUTING.md](CONTRIBUTING.md) for the development workflow,
[SECURITY.md](SECURITY.md) for the threat model and vulnerability reporting,
and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) for community expectations.

## Author

NFC Kit is built by [Isidro Garcia del Amo](https://github.com/igarciadelamo).
Use [GitHub Issues](https://github.com/igarciadelamo/nfc-kit/issues) for bugs
and [Discussions](https://github.com/igarciadelamo/nfc-kit/discussions) for
questions and app-specific patterns. Commercial use is allowed under Apache
2.0; the [license and trademark summary](#license) is below.

## License

Apache License 2.0. Commercial use, modification and redistribution are permitted
under its terms; see [LICENSE](LICENSE) and [NOTICE](NOTICE). The project is not
affiliated with Google. Android is a trademark of Google LLC.
