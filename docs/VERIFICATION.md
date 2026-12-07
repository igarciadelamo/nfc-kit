# Verification

This file is the current device/JVM verification matrix. Update it after a
managed-device or device-workflow run, and never claim an API level that was not
actually executed. Historical engineering notes live in
[`docs/internals/`](internals/).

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
| JVM | `./gradlew testDebugUnitTest` | 2026-12-07, `4f0b84c` | `:nfc-test` 83, `:nfc-reader` 2; 0 failures |
| API 26 | `:nfc-test:compatGroupAndroidTest` | 2026-11-25 | 46/46 passed |
| API 30 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| API 34 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| API 35 | `:nfc-reader:api35DebugAndroidTest`, `:nfc-test:api35DebugAndroidTest`, `:sample:api35DebugAndroidTest`, `:sample-e2e:api35DebugAndroidTest` | 2026-12-07, `4f0b84c` | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8; 0 failures |
| API 36 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (pre-D baseline) |
| CI device workflow | API 34 connected suites | 2026-12-06, [run 47585280780](https://github.com/igarciadelamo/nfc-kit/actions/runs/47585280780) | All four modules passed in 6m 29s |

The API 30/34/36 rows are the last recorded runs for those APIs; they predate
the Block D tests. The API 35 row was run on the Block D branch before merge and
is the current reference. The API 35 run used the local GMD device definition
added in Block B.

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

The **Release** workflow runs on `v*` tags and is validated by `actionlint` plus
local dry-runs of its scripts; it has not been executed in this repository until
the next tag. The **API docs** workflow is manual and needs GitHub Pages enabled
with "GitHub Actions" as the source.

## CI device workflow

`.github/workflows/device-tests.yml` runs the connected instrumentation suites
on API 34. It is triggered manually (`workflow_dispatch`) and every Monday at
06:00 UTC; it is intentionally **not** a required check for pull requests. The
workflow runs:

- `:nfc-reader:connectedDebugAndroidTest`
- `:nfc-test:connectedDebugAndroidTest`
- `:sample:connectedDebugAndroidTest`
- `:sample-e2e:connectedDebugAndroidTest`

The first successful run of this workflow was on **2026-12-06**, API 34, 6m 29s,
all four modules connected and passed. The local GMD matrix above remains the
authoritative full-API verification.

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
- The tag-triggered Release workflow and the Pages deployment are not executed
  in this table; they are exercised for the first time on the `0.4.0` tag.

## Previous runs

| Date | Scope | Result |
| --- | --- | --- |
| 2026-12-06 | 0.3.0 launch, API 35 | `:nfc-reader` 2, `:nfc-test` 46 (14 skipped), `:sample` 13, `:sample-e2e` 8 |
| 2026-12-07 | Post-launch C2, API 35 | `:nfc-test` 46 (14 skipped), `:sample` 14, `:sample-e2e` 8 |
| 2026-12-07 | Block D, API 35 | `:nfc-reader` 4, `:nfc-test` 46 (14 skipped), `:sample` 21, `:sample-e2e` 8 |

Historical engineering notes:

- [Spike results](internals/SPIKE_RESULTS.md)
- [Step 2 results](internals/STEP2_RESULTS.md)
- [Cold-start results](internals/COLD_START_RESULTS.md)
- [Parcel layouts](PARCEL_LAYOUTS.md) (current reference)
