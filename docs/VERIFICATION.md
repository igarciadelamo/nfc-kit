# Verification

This file records the device-test matrix and the last successful runs. Update it
after a managed-device or device-workflow run, and never claim an API level that
was not actually executed.

## Environment

| Where | Environment |
| --- | --- |
| Local GMD | macOS arm64, JDK 21.0.13, Gradle 9.9.2, AGP 9.5.1, `compileSdk` 37 |
| CI | `ubuntu-latest`, JDK 17, Android emulator API 34 |
| Devices | GMD `Pixel 6` with AOSP images; CI uses the `default` AOSP image |

The JVM suite runs on CI with JDK 17. Local managed-device runs use the JDK
installed on the machine; the library targets Java 17.

## Matrix

| API | Command | Last successful run | Result |
| --- | --- | --- | --- |
| 26 | `:nfc-test:compatGroupAndroidTest` | 2026-11-25 | 46/46 passed |
| 30 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (0.3.0 baseline) |
| 34 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (0.3.0 baseline) |
| 35 | `:nfc-test:api35DebugAndroidTest` and the equivalent per-module tasks | 2026-12-06 | `:nfc-test` 46 (14 skipped), `:nfc-reader` 2, `:sample` 13, `:sample-e2e` 8; 0 failures |
| 36 | `:nfc-test:allDevicesGroupAndroidTest` | 2026-11-20 | 45/45 passed (0.3.0 baseline) |

The API 30/34/36 runs predate the API 26 follow-up test that brought the
`:nfc-test` suite to 46 tests; they are the last recorded runs for those APIs.
The API 35 run used commit `7916a1e` plus the API 35 device definition added in
this block.

On API 35, `ParcelLayoutDiagnosticTest` reported **420 bytes** and a
byte-for-byte match between the hand-written layout and the platform
`Tag.writeToParcel` round-trip. The 14 skipped `:nfc-test` cases are the explicit
`REFLECTION` strategy; the default hidden API policy blocks
`Tag.createMockTag` on that image. PARCEL and AUTO passed. The same API 35
emulator ran the reader, sample and cold-start suites without failures.

Post-launch C2 re-ran the intent suites on API 35 on **2026-12-07**:
`:nfc-test` 46 (14 skipped), `:sample` 14 and `:sample-e2e` 8 tests, all without
failures. The sample suite now includes the `auto` text-only fallback case.

## Commands

```bash
# Full library matrix (API 30, 34, 35 and 36)
./gradlew :nfc-test:allDevicesGroupAndroidTest

# Compatibility floor
./gradlew :nfc-test:compatGroupAndroidTest

# Focused API 35 check
./gradlew :nfc-test:api35DebugAndroidTest

# Sample and cold-start end-to-end suites
./gradlew :sample:allDevicesGroupAndroidTest
./gradlew :sample-e2e:allDevicesGroupAndroidTest
```

`maxConcurrentDevices=1` keeps one emulator running at a time. The `REFLECTION`
strategy needs `hidden_api_policy=1` while the emulator boots; without it those
cases are skipped rather than failed.

## CI device workflow

`.github/workflows/device-tests.yml` runs the connected instrumentation suites
on API 34. It is triggered manually (`workflow_dispatch`) and every Monday at
06:00 UTC; it is intentionally **not** a required check for pull requests.
The workflow runs:

- `:nfc-reader:connectedDebugAndroidTest`
- `:nfc-test:connectedDebugAndroidTest`
- `:sample:connectedDebugAndroidTest`
- `:sample-e2e:connectedDebugAndroidTest`

The first successful run of this workflow was on **2026-12-06**:
[run 47585280780](https://github.com/igarciadelamo/nfc-kit/actions/runs/47585280780),
API 34, 6m 29s, all four modules connected and passed. The workflow was
validated from the block B branch before merge; its final triggers are manual
and weekly only. The local GMD matrix above remains the authoritative full-API
verification.

## Known gaps

- API 30/34/36 were not rerun after API 35 was added to the device set.
- API 35 `REFLECTION` is skipped under the default hidden API policy.
- Physical devices and OEM NFC stacks are not covered; GMD images have no NFC
  adapter, so reader-mode tests expect `NO_ADAPTER`.
- Multi-process apps and `singleTask` destinations are not covered.
- `:sample-e2e` is run by the device workflow on API 34, not on every API level.
