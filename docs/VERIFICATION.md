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
| JVM | `./gradlew testDebugUnitTest` | 2026-12-07, `9411846` | `:nfc-test` 86, `:nfc-reader` 2; 0 failures |
| API 26 | `:nfc-test:compatGroupAndroidTest` | 2026-11-25 | 46/46 passed |
| API 30 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| API 34 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| API 35 | `:nfc-reader:api35DebugAndroidTest`, `:nfc-test:api35DebugAndroidTest`, `:sample:api35DebugAndroidTest`, `:sample-e2e:api35DebugAndroidTest` | 2026-12-07, `02e7fed` | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8; 0 failures |
| API 36 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| CI device workflow | API 34 connected suites | 2026-12-07, [run 47855098012](https://github.com/igarciadelamo/nfc-kit/actions/runs/47855098012) | All four modules passed in 8m 18s |

The API 30/34/36 rows are the last recorded runs for those APIs; they predate
the Block D tests. The API 35 row is the current reference and was run on the
0.4.0 release branch (`02e7fed`). The API 35 run used the local GMD device
definition added in Block B.

On API 35, `ParcelLayoutDiagnosticTest` reported **420 bytes** and a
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

# Full library matrix (API 30, 34, 35 and 36)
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

- API 30, 34 and 36 were not rerun after the Block D test additions; the last
  recorded results are the pre-D 45/45 baseline.
- API 35 `REFLECTION` is skipped under the default hidden API policy.
- Physical devices and OEM NFC stacks are not covered; GMD images have no NFC
  adapter, so reader-mode tests expect `NO_ADAPTER`.
- Multi-process apps and `singleTask` destinations are not covered.
- `NfcKit.tap` is verified in the app's `androidTest` process on API 35 only; a
  `com.android.test` module must still use adb by design.
- `:sample-e2e` is run by the device workflow on API 34, not on every API level.
- The API 35 run is a single GMD image; it does not prove OEM hidden-API or
  reader-mode behaviour.
- The `v0.4.0` Release workflow ran successfully and its assets were
  checksum-verified. The API docs workflow also deployed successfully to GitHub
  Pages.

## NDEF-read feasibility experiment (#78)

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
The experiment does not ship read support. API 30/34 runtime checks, real/OEM
devices, tag-loss and I/O-error simulation, concurrent access to copies of one
tag, full reader-lifecycle/adb delivery and Txoka integration remain unverified.
The callback test invokes
`TagCallback` on a worker directly; it is not a Txoka end-to-end test.

See [the Binder protocol notes](PARCEL_LAYOUTS.md#binder-backed-ndef-read-experiment)
for operations and version assumptions. The JSON, published AARs and supported
tag technologies are not expanded by this experiment.

## Previous runs

| Date | Scope | Result |
| --- | --- | --- |
| 2026-12-07 | 0.4.0 release, API 35 | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8 |
| 2026-12-06 | 0.3.0 launch, API 35 | `:nfc-reader` 2, `:nfc-test` 46 (14 skipped), `:sample` 13, `:sample-e2e` 8 |
| 2026-12-07 | Post-launch C2, API 35 | `:nfc-test` 46 (14 skipped), `:sample` 14, `:sample-e2e` 8 |
| 2026-12-07 | Block D, API 35 | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8 |

Current technical references:

- [Parcel layouts](PARCEL_LAYOUTS.md)
- [Architecture](ARCHITECTURE.md)
- [Troubleshooting](TROUBLESHOOTING.md)
