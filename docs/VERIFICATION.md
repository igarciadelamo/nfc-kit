# Verification

This file is the current device/JVM verification matrix. Update it after a
managed-device or device-workflow run, and never claim an API level that was not
actually executed. Older engineering notes are preserved in git history.

## Environment

| Where | Environment |
| --- | --- |
| Local GMD | macOS 27.2.1 arm64, JDK 21.0.13 (Temurin), Gradle 9.9.3, AGP 9.5.3, `compileSdk` 37, GMD `Pixel 6` with AOSP images, `maxConcurrentDevices=1` |
| CI | `ubuntu-latest`, JDK 17, Gradle wrapper and Android SDK |
| Device workflow | GitHub-hosted emulator, API 34, `connectedDebugAndroidTest` |

The JVM suite runs on CI with JDK 17. Local managed-device runs use JDK 21 here;
the libraries target Java 17 and `minSdk 26`.

## Matrix

| Target | Command | Last successful run | Result |
| --- | --- | --- | --- |
| JVM | `./gradlew testDebugUnitTest` | 2026-12-11, #79 source | `:nfc-test` 92, `:nfc-reader` 2; 0 failures |
| API 26 | `api26DebugAndroidTest` per module | 2026-12-11, #79 source | All four modules passed; 104 tests, 0 skips |
| API 30 | `api30DebugAndroidTest` per module | 2026-12-11, #79 source | All four modules passed; 104 tests, 14 REFLECTION skips |
| API 34 | `api34DebugAndroidTest` per module | 2026-12-11, #79 source | All four modules passed; 104 tests, 14 REFLECTION skips |
| API 35 | `api35DebugAndroidTest` per module | 2026-12-11, #79 source | All four modules passed; 104 tests, 14 REFLECTION skips |
| API 36 | `api36DebugAndroidTest` per module | 2026-12-11, #79 source | All four modules passed; 104 tests, 14 REFLECTION skips |
| API 37 | `api37DebugAndroidTest` per module | 2026-12-11, #84 source | All four modules passed; 104 tests, 14 REFLECTION skips |
| CI device workflow | API 34 connected suites | 2026-12-07, [run 47855098012](https://github.com/igarciadelamo/nfc-kit/actions/runs/47855098012) | All four modules passed in 8m 18s |

Each current device row covers `nfc-test`, `sample`, `sample-e2e` and `nfc-reader`,
not just a filtered NDEF-read suite. Counts include skipped tests. See
[the #79 record](#opt-in-ndef-read-implementation-79) for per-module counts and
commands. These are the `0.5.1` source results recorded before tagging. The `0.4.0` reference run (`02e7fed`) is preserved below.

In the `0.4.0` API 35 run, `ParcelLayoutDiagnosticTest` reported **420 bytes** and a
byte-for-byte match between the hand-written layout and the platform
`Tag.writeToParcel` round-trip. The 14 skipped `:nfc-test` cases are the explicit
`REFLECTION` strategy; the default hidden API policy blocks
`Tag.createMockTag` on that image. PARCEL and AUTO passed. The same API 35
emulator ran the reader, sample and cold-start suites without failures.

The Block D API 35 run added coverage for:

- `RealNfcReader` mapping `SecurityException` and `IllegalStateException` to
  `EnableResult.ERROR`.
- The sample's programmable `NfcKit.tap` path and the `NO_ADAPTER` /
  `NFC_DISABLED` unavailable UI.
- The shell `ENABLE_RESULT` override, including invalid values.

## Commands

```bash
# JVM suites (all modules)
./gradlew testDebugUnitTest

# Full library matrix (API 30, 34, 35, 36 and 37)
./gradlew :nfc-test:allDevicesGroupAndroidTest

# Compatibility floor
./gradlew :nfc-test:compatGroupAndroidTest

# Focused API 35 check, including the sample and cold start
./gradlew :nfc-reader:api35DebugAndroidTest \
  :nfc-test:api35DebugAndroidTest \
  :sample:api35DebugAndroidTest \
  :sample-e2e:api35DebugAndroidTest

# Everything CI checks (no device tests)
./gradlew spotlessCheck testDebugUnitTest apiCheck assembleDebug assembleRelease \
  lint :sample:verifyReleaseHasNoNfcTest

# API reference and release/tooling checks
./gradlew dokkaGenerate
shellcheck scripts/*.sh
actionlint .github/workflows/*.yml
```

`maxConcurrentDevices=1` keeps one emulator running at a time. The `REFLECTION`
strategy needs `hidden_api_policy=1` while the emulator boots; without it those
cases are skipped rather than failed.

## CI checks

`.github/workflows/ci.yml` runs formatting, `shellcheck`, unit tests,
**`apiCheck`**, debug and release builds, lint and the sample release guard. It
does not run device tests.

The **Release** workflow runs on `v*` tags. It executed successfully for
`v0.4.0` ([run 47859468124](https://github.com/igarciadelamo/nfc-kit/actions/runs/47859468124)).
The **API docs** workflow is manual and deploys the Dokka HTML to GitHub Pages
(run 47872022212, <https://igarciadelamo.github.io/nfc-kit/>); Pages uses
"GitHub Actions" as the source.

## CI device workflow

`.github/workflows/device-tests.yml` runs the connected instrumentation suites
on API 34. It is triggered manually (`workflow_dispatch`) and every Monday at
06:00 UTC; it is intentionally **not** a required check for pull requests. The
workflow runs:

- `:nfc-reader:connectedDebugAndroidTest`
- `:nfc-test:connectedDebugAndroidTest`
- `:sample:connectedDebugAndroidTest`
- `:sample-e2e:connectedDebugAndroidTest`

The workflow passed for the `0.4.0` release on **2026-12-07** (API 34,
[run 47855098012](https://github.com/igarciadelamo/nfc-kit/actions/runs/47855098012),
8m 18s); the first successful run was on 2026-12-06. The local GMD matrix above
remains the authoritative full-API verification.

## Release 0.5.1

Adds API 37 to the simulated NDEF-read allowlist and managed-device matrix. No
protocol, public API or default-behavior change.

| Check | Result |
| --- | --- |
| Tag | `v0.5.1`, annotated, at `3197af2` on `main` |
| GitHub Release | <https://github.com/igarciadelamo/nfc-kit/releases/tag/v0.5.1> |
| Release workflow | [run 48862778034](https://github.com/igarciadelamo/nfc-kit/actions/runs/48862778034), success in 2m 48s after one rerun |
| Assets | `nfc-reader-release.aar` (8,874 B), `nfc-test-release.aar` (96,157 B), `sample-debug.apk` (956,140 B), `SHA256SUMS` (259 B) |
| Checksums | `shasum -a 256 -c SHA256SUMS`: all OK |
| JitPack `nfc-reader` | POM HTTP 200 |
| JitPack `nfc-test` | POM HTTP 200 |
| JitPack build | `status: ok`, JDK 21, commit `3197af2`, modules `nfc-reader` and `nfc-test` |
| GitHub Pages | <https://igarciadelamo.github.io/nfc-kit/>, HTTP 200; API docs [run 48863998277](https://github.com/igarciadelamo/nfc-kit/actions/runs/48863998277) |

The first Release run failed before building the assets because Maven Central
returned `429 Too Many Requests` for Robolectric's native runtime. The rerun
succeeded; no source or configuration change was needed.

JitPack POMs:

- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-reader/0.5.1/nfc-reader-0.5.1.pom>
- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-test/0.5.1/nfc-test-0.5.1.pom>

## Release 0.5.0

First release with optional, in-memory NDEF reads. Default injection remains
discovery-only; existing APIs, tag JSON and `nfc-reader` are unchanged.

| Check | Result |
| --- | --- |
| Tag | `v0.5.0`, annotated, at `78dfe57` on `main` |
| GitHub Release | <https://github.com/igarciadelamo/nfc-kit/releases/tag/v0.5.0> |
| Release workflow | [run 48807774039](https://github.com/igarciadelamo/nfc-kit/actions/runs/48807774039), success in 1m 45s |
| Assets | `nfc-reader-release.aar` (8,874 B), `nfc-test-release.aar` (96,155 B), `sample-debug.apk` (956,124 B), `SHA256SUMS` (259 B) |
| Checksums | `shasum -a 256 -c SHA256SUMS`: all OK |
| JitPack `nfc-reader` | POM HTTP 200 |
| JitPack `nfc-test` | POM HTTP 200 |
| JitPack build | `status: ok`, JDK 21, commit `78dfe57`, modules `nfc-reader` and `nfc-test` |
| GitHub Pages | <https://igarciadelamo.github.io/nfc-kit/>, HTTP 200; API docs [run 48808399213](https://github.com/igarciadelamo/nfc-kit/actions/runs/48808399213) |

The first API docs attempt failed before building because Maven Central returned
`429 Too Many Requests` while resolving Dokka 2.3.0 plugins. The rerun succeeded;
no source or configuration change was needed.

JitPack POMs:

- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-reader/0.5.0/nfc-reader-0.5.0.pom>
- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-test/0.5.0/nfc-test-0.5.0.pom>

## Release 0.4.0

| Check | Result |
| --- | --- |
| Tag | `v0.4.0`, annotated, at `9411846` on `main` |
| GitHub Release | <https://github.com/igarciadelamo/nfc-kit/releases/tag/v0.4.0> |
| Release workflow | [run 47859468124](https://github.com/igarciadelamo/nfc-kit/actions/runs/47859468124), success in 1m 17s |
| Assets | `nfc-reader-release.aar` (8,874 B), `nfc-test-release.aar` (85,121 B), `sample-debug.apk` (950,640 B), `SHA256SUMS` (259 B) |
| Checksums | `shasum -a 256 -c SHA256SUMS`: all OK |
| JitPack `nfc-reader` | POM HTTP 200 |
| JitPack `nfc-test` | POM HTTP 200 |
| JitPack build | `status: ok`, JDK 21, commit `9411846` |
| GitHub Pages | <https://igarciadelamo.github.io/nfc-kit/>, HTTP 200; API docs [run 47872022212](https://github.com/igarciadelamo/nfc-kit/actions/runs/47872022212) |

JitPack POMs:

- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-reader/0.4.0/nfc-reader-0.4.0.pom>
- <https://jitpack.io/com/github/igarciadelamo/nfc-kit/nfc-test/0.4.0/nfc-test-0.4.0.pom>

## Known gaps

- Explicit `REFLECTION` is skipped on API 30, 34, 35, 36 and 37 under normal hidden
  API policy; the new read-mode contract tests are not skipped.
- Physical devices and OEM NFC stacks are not covered; GMD images have no NFC
  adapter, so reader-mode tests expect `NO_ADAPTER`.
- Multi-process apps and `singleTask` destinations are not covered.
- `NfcKit.tap` runs in the app's `androidTest` process; a `com.android.test`
  module must still use adb by design. Both routes were run on all five local APIs.
- The device workflow still runs only API 34; the five-API matrix is local.
- Each API uses one AOSP GMD image; this does not prove OEM hidden-API or real
  reader-mode behavior. API 37 was also run on a 16 KB Play Store emulator.
- The `v0.4.0`, `v0.5.0` and `v0.5.1` Release workflows ran successfully and
  their assets were checksum-verified. The API docs workflow deployed successfully
  to GitHub Pages for both releases.

## NDEF-read feasibility experiment (#78)

Historical record from PR #80; its reproduction commands require that source
revision. #79 replaces the prototype with the actual library service and
`NdefReadTagTest`. See [current implementation commands below](#opt-in-ndef-read-implementation-79).

**2026-12-11, test-source prototype for [#78](https://github.com/igarciadelamo/nfc-kit/issues/78),
not released support.** The experiment lives entirely in `:nfc-test/src/androidTest`;
the public API and default discovery-only factory are unchanged. This record is
separate from the released-library matrix above.

| AOSP GMD API | Experiment tests | Hidden API settings |
| --- | --- | --- |
| 26 | 11 passed, 0 failed, 0 skipped | All three policy settings unset (`null`). |
| 35 | 11 passed, 0 failed, 0 skipped | All three policy settings unset (`null`). |
| 36 | 11 passed, 0 failed, 0 skipped | All three policy settings unset (`null`); isolated Android home. |

API 26 initially exposed a missing Binder descriptor; using public
`attachInterface(null, descriptor)` fixed it. The first API 36 run was rejected
by the test's environment check because the existing AVD snapshot had
`hidden_api_policy=1`. It was repeated successfully with a fresh Android home;
the existing AVD and its policy were not changed. The tests require normal
hidden-API enforcement and log all three policy values rather than relaxing
them or silently skipping the experiment.

Targeted API 26/35 checks:

```bash
./gradlew :nfc-test:api26DebugAndroidTest :nfc-test:api35DebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=es.igarciadelamo.nfctest.BinderNdefTagTest
```

API 36 was run with `ANDROID_USER_HOME` set to a new temporary directory and
`ANDROID_AVD_HOME` to its `avd` child. To reproduce, replace `<fresh-directory>`
with a new directory, not an existing Android home:

```bash
ANDROID_USER_HOME="<fresh-directory>" ANDROID_AVD_HOME="<fresh-directory>/avd" \
  ./gradlew --no-daemon :nfc-test:api36DebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=es.igarciadelamo.nfctest.BinderNdefTagTest
```

The full `:nfc-test:api35DebugAndroidTest` suite also completed: 57 tests,
0 failures, 14 existing REFLECTION skips; all 11 experiment tests ran. Formatting,
JVM test checks, both library API checks, `:nfc-test:lintDebug` and the sample
release guard passed with:

```bash
./gradlew spotlessCheck testDebugUnitTest apiCheck :nfc-test:lintDebug \
  :sample:verifyReleaseHasNoNfcTest :nfc-test:api35DebugAndroidTest
```

**Conclusion:** the hypothesis is viable on these three AOSP images without a
reflected constructor. This evidence supports the
[limited `0.x` read scope decision](ROADMAP.md#simulated-ndef-reads);
[#79](https://github.com/igarciadelamo/nfc-kit/issues/79) tracks implementation.
The experiment did not ship read support. At that point API 30/34 runtime
checks, real/OEM devices, error simulation, concurrent copies, complete reader
delivery and Txoka integration were unverified. Its callback test invoked
`TagCallback` on a worker directly, not the registered delivery path. The #79
record below supersedes those source-validation gaps where explicitly tested;
Txoka and real hardware remain unverified.

See [the Binder protocol notes](PARCEL_LAYOUTS.md#binder-backed-ndef-read-experiment)
for operations and version assumptions. The JSON, published AARs and supported
tag technologies are not expanded by this experiment.

## Opt-in NDEF-read implementation (#79)

The `0.5.0` implementation is exercised by `NdefReadTagTest` (actual factory,
service, connection/error and concurrent-copy contracts) and the sample's
`NdefReadInjectionTest` (registered `NfcReaders` callback, programmatic and adb
delivery, consumed NDEF bytes and return to default behavior). The sample's
ordinary callback remains discovery-based; the integration tests register an
app-style connect/read/close callback through the public facade. Txoka itself
has not been migrated or verified.

Full regression suites include default reader/foreground/implicit delivery and
cold start. The cold-start suite also checks opt-in metadata delivery and an
invalid behavior, not a connect-based cold-start consumer. Binder-preserving
Parcel copies and reads are checked separately by the contract suite.

**2026-12-11:** all 20 module/API suites completed successfully in **12m 39s**,
using a fresh Android home and normal hidden-API settings. XML reports and
contract-test logs were checked for every API; all three policy settings were
unset (`null`) on all five images.

| AOSP API | `nfc-test` | `sample` | `sample-e2e` | `nfc-reader` |
| --- | --- | --- | --- | --- |
| 26 | 62 passed | 28 passed | 10 passed | 4 passed |
| 30 | 48 passed, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |
| 34 | 48 passed, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |
| 35 | 48 passed, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |
| 36 | 48 passed, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |

Total: **464 passed, 56 existing REFLECTION skips, 0 failures/errors**. All 16
NDEF-read contract tests and all 7 reader injection/consumption tests ran and
passed on every API, without skips. The complete suites were run, not just
those new classes.

Run the matrix on normal-policy images. To avoid previously relaxed snapshots,
use a new `ANDROID_USER_HOME`, set `ANDROID_AVD_HOME` to its `avd` child, and run
with `--no-daemon`. For each API in `26 30 34 35 36`, the commands are:

```bash
./gradlew --no-daemon :nfc-test:api${API}DebugAndroidTest \
  :sample:api${API}DebugAndroidTest :sample-e2e:api${API}DebugAndroidTest \
  :nfc-reader:api${API}DebugAndroidTest
```

All tasks may be supplied to one Gradle invocation; the project limits devices
to one at a time. For focused checks, use separate invocations per module:

```bash
./gradlew :nfc-test:api35DebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=es.igarciadelamo.nfctest.NdefReadTagTest
./gradlew :sample:api35DebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=es.igarciadelamo.nfctest.sample.NdefReadInjectionTest
```

Do not pass both classes to both modules: each test APK contains only its own
tests. Contract tests log all three hidden-API policies and reject relaxed
settings; no reflection or hidden-API overrides are used. OEM/physical devices,
RF/HCE interoperability and secondary-process use remain unverified/unsupported.
This implementation ships in `0.5.0`; it is not in `0.4.0` or older artifacts.

Local checks on 2026-12-11 also passed:

```bash
./gradlew spotlessCheck testDebugUnitTest apiCheck assembleDebug assembleRelease \
  assembleDebugAndroidTest lint :sample:verifyReleaseHasNoNfcTest
shellcheck scripts/*.sh
```

JVM reports contain 92 `nfc-test` and 2 `nfc-reader` tests, with no failures or
skips. The API dump is additive only in `nfc-test`; every previous declaration
is retained and the `nfc-reader` dump is unchanged. A host-side smoke test with
a fake adb passed five checks: default/opt-in option forwarding for both
broadcast and cold start, and `--help` advertising `--ndef-read`. Real adb
delivery/consumption is covered by `NdefReadInjectionTest`, not that host fake.

## API 37 support (#84)

API 37 uses the same `INfcTag.aidl` declaration order and `Tag` Parcel layout as
API 36; `ParcelLayoutDiagnosticTest` reported 428 bytes, byte-for-byte identical.
`NdefReadService.requireSupportedSdk` now allows API 37 and the `allDevices`
managed-device group includes it.

**2026-12-11:** all four API 37 module suites passed on the AOSP 4 KB GMD image
and on a Play Store 16 KB emulator, with normal hidden-API policy.

| Environment | `nfc-test` | `sample` | `sample-e2e` | `nfc-reader` |
| --- | --- | --- | --- | --- |
| GMD AOSP API 37 (4 KB) | 62 tests, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |
| Play Store API 37 (16 KB), connected | 62 tests, 14 REFLECTION skips | 28 passed | 10 passed | 4 passed |

All 16 `NdefReadTagTest` and 7 `NdefReadInjectionTest` cases ran unskipped on both.
All three hidden-API settings were unset (`null`). Total on each environment:
**104 passed, 14 existing REFLECTION skips, 0 failures/errors.**

Commands:

```bash
./gradlew :nfc-test:api37DebugAndroidTest :sample:api37DebugAndroidTest \
  :sample-e2e:api37DebugAndroidTest :nfc-reader:api37DebugAndroidTest
```

For the 16 KB check, run the same four modules with `connectedDebugAndroidTest`
against the API 37 emulator. OEM/physical devices and real NFC radio behavior
remain unverified.

## Previous runs

| Date | Scope | Result |
| --- | --- | --- |
| 2026-12-11 | API 37, AOSP GMD 4 KB and Play Store 16 KB | All four modules; 104 tests, 14 skipped, 0 failures on each |
| 2026-11-25 | API 26 compatibility baseline | `:nfc-test` 46/46 passed |
| 2026-11-20 | API 30/34/36 pre-D baseline | `:nfc-test` 45/45 passed on each |
| 2026-12-07 | 0.4.0 release, API 35 | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8 |
| 2026-12-06 | 0.3.0 launch, API 35 | `:nfc-reader` 2, `:nfc-test` 46 (14 skipped), `:sample` 13, `:sample-e2e` 8 |
| 2026-12-07 | Post-launch C2, API 35 | `:nfc-test` 46 (14 skipped), `:sample` 14, `:sample-e2e` 8 |
| 2026-12-07 | Block D, API 35 | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8 |

Current technical references:

- [Parcel layouts](PARCEL_LAYOUTS.md)
- [Architecture](ARCHITECTURE.md)
- [Troubleshooting](TROUBLESHOOTING.md)
