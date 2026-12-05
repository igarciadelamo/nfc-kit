# Contributing to NFC Kit

Thanks for taking the time to improve NFC Kit. This project is a small,
debug-only Android library, so the contribution process is deliberately
lightweight: keep changes focused, add tests when behaviour changes, and do not
expand the scope beyond the project's documented limits.

By participating you agree to follow the [Code of Conduct](CODE_OF_CONDUCT.md).
Security issues must be reported privately, as described in
[SECURITY.md](SECURITY.md).

## What the project does

NFC Kit injects fake NFC tags into a **debug build of your own app**. It is not
HCE, it cannot send tags to another app or a release APK, and it does not
implement NDEF reading or writing. Those limits are intentional; see the
[README](README.md#known-limitations) and
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the full picture.

## Repository layout

| Module | Purpose |
| --- | --- |
| `:nfc-reader` | Production reader-mode facade (`NfcReader`, `NfcReaders`). Ships in release builds. |
| `:nfc-test` | Debug-only fake-tag injection: adb receiver, cold-start activity, init provider, tag factory and dispatcher. |
| `:sample` | Demo app showing reader mode and intent delivery. |
| `:sample-e2e` | UiAutomator cold-start test against the sample. |

The public coordinates are `com.github.igarciadelamo.nfc-kit:nfc-reader` and
`...:nfc-test`. Do not rename modules or artifact coordinates without an
accepted decision in the issue tracker.

## Requirements

- JDK 17. CI runs the same version; newer JDKs work locally.
- Android SDK with `compileSdk` 37.
- The Gradle wrapper (`./gradlew`) is the supported build entry point.
- For managed-device tests: an emulator with hardware acceleration (KVM on
  Linux, Hypervisor.framework on macOS) and enough disk for the system images.

The libraries target `minSdk` 26. The AARs declare `minCompileSdk` 30, so
consumer apps may compile with API 30 or newer.

## Build and test

Run the same checks as CI before opening a pull request:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lint \
  :sample:verifyReleaseHasNoNfcTest
./gradlew spotlessCheck
```

Useful module-level commands:

```bash
./gradlew :nfc-test:testDebugUnitTest
./gradlew :nfc-reader:testDebugUnitTest
./gradlew :sample:assembleDebug
```

### Managed-device tests

Managed-device suites are not part of the PR workflow because they need an
emulator. Run them locally when you change delivery, lifecycle or parcel code:

```bash
./gradlew :nfc-test:compatGroupAndroidTest   # API 26, compatibility floor
./gradlew :nfc-test:allDevicesGroupAndroidTest # API 30, 34 and 36
./gradlew :sample:allDevicesGroupAndroidTest
./gradlew :sample-e2e:allDevicesGroupAndroidTest
```

`maxConcurrentDevices=1` in `gradle.properties` keeps one emulator running at a
time. The `REFLECTION` tag strategy needs `hidden_api_policy=1` while the
emulator boots; without it those cases are skipped rather than failed.

Never report a device test as passing unless you actually ran it. Say "not run:
no emulator available" when that is the case.

## Code style

Kotlin and Gradle Kotlin DSL are formatted with Spotless and ktlint:

```bash
./gradlew spotlessApply   # format in place
./gradlew spotlessCheck   # verify, as CI does
```

`.editorconfig` is the source of truth for indentation and line endings.
Android XML is checked by Android lint and must keep four-space indentation.
Do not reformat unrelated files in a behavioural pull request; keep mechanical
formatting in its own commit.

Prefer small, readable changes that follow the existing code. Public
declarations need KDoc, especially when they have threading or lifecycle
contracts. Add a comment when a workaround is intentional (for example the
hidden-API reflection fallback), so the next contributor does not "fix" it.

## Hidden API policy

`:nfc-test` fabricates a `Tag` by writing its parcel layout. The preferred
strategy is the public `Tag.CREATOR`; the `REFLECTION` strategy exists only as a
fallback for API levels where the public path is insufficient. Do not add new
hidden-API calls without:

1. a test that demonstrates why the public API cannot do the job;
2. a guarded fallback that fails closed on unsupported API levels;
3. documentation in `docs/PARCEL_LAYOUTS.md` and the README compatibility
   section.

## Pull requests

- Branch from `main` and use a descriptive name
  (`feat/...`, `fix/...`, `docs/...`, `ci/...`, `chore/...`).
- Use conventional commit subjects (`feat:`, `fix:`, `docs:`, `test:`,
  `build:`, `ci:`, `chore:`). Keep one logical change per commit.
- Link the issue in the pull request body and describe what changed and why.
- Include the verification commands you ran. State clearly which device tests
  were not run.
- Keep the public `:nfc-reader` API backwards compatible. Additive changes are
  fine; breaking changes need an accepted issue and a changelog entry.
- Do not commit build outputs, local SDK paths, secrets, videos or large
  binaries. Use release assets for APKs and recordings.
- Do not add HCE, NDEF I/O, third-party APK targeting or release-build support.

The pull request template lists the expected checks. A maintainer reviews and
merges; issues are closed after the change lands on `main`.

## Release process

Releases are cut from `main` and published from git tags by JitPack:

1. Update `CHANGELOG.md` with the release date and user-visible changes.
2. Set `version` in `gradle.properties` (for example `0.4.0`) and update the
   version shown in the README dependency snippet.
3. Run the full verification above, including the release guard.
4. Commit the release preparation, tag it `vX.Y.Z`, and push the tag.
5. Create the GitHub Release from the changelog entry.
6. Confirm that JitPack serves both POMs for the tag before announcing it.

Do not move or delete an existing tag. Do not publish a release from a branch
other than `main`.

## License

By contributing you agree that your contribution is licensed under the Apache
License 2.0, as described in [LICENSE](LICENSE).
