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
HCE, it cannot send tags to another app or a release APK, and published `0.4.0`
does not implement NDEF reading or writing. The source now implements optional
[simulated reads, not yet released](README.md#6-opt-in-to-simulated-ndef-reads-unreleased).
Writes and transceive remain out of scope. See the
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
The NDEF read contract tests require normal hidden-API enforcement
and fails on relaxed images. Run REFLECTION contrasts separately; use a fresh
Android home for the contract/full suite if an existing snapshot has a
relaxed policy. See [verification commands](docs/VERIFICATION.md#opt-in-ndef-read-implementation-79).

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
- Do not add HCE, NDEF writes, `transceive`, third-party APK targeting or
  release-build support. Optional NDEF reads must stay within the
  [roadmap contract](docs/ROADMAP.md#simulated-ndef-reads).

The pull request template lists the expected checks. A maintainer reviews and
merges; issues are closed after the change lands on `main`.

## Release process

Releases are cut from `main` and published from git tags by JitPack. The
`release.yml` workflow does the repetitive part: it validates the tag, runs the
checks, builds the artifacts and creates the GitHub Release.

### Before tagging

- [ ] Move `[Unreleased]` in `CHANGELOG.md` to `## [X.Y.Z] - YYYY-MM-DD`.
- [ ] Set `version=X.Y.Z` in `gradle.properties`.
- [ ] Update the README JitPack snippet and the "latest published version" line.
- [ ] Run the full verification, including `apiCheck`, the release guard and
      `spotlessCheck`; run the relevant device suites.
- [ ] Confirm the README/docs links resolve and the API docs build
      (`./gradlew dokkaGenerate`).
- [ ] Commit the release preparation with `docs: release X.Y.Z` and merge it to
      `main`; wait for CI to pass.

### Tag and publish

```bash
git checkout main
git pull --ff-only
git tag vX.Y.Z
git push origin vX.Y.Z
```

The tag must point at `main`, and `X.Y.Z` must match `gradle.properties`; the
workflow fails otherwise. It then:

1. Runs the release checks (`testDebugUnitTest`, `assembleDebug`,
   `assembleRelease`, lint, release guard, Spotless and `apiCheck`).
2. Builds `nfc-reader-release.aar`, `nfc-test-release.aar` and
   `sample-debug.apk`, and writes `SHA256SUMS`.
3. Creates the GitHub Release from the matching `CHANGELOG.md` section, with a
   JitPack link in the notes.

### After tagging

- [ ] Confirm the Release workflow is green and the four artifacts are attached.
- [ ] Verify both JitPack POMs return HTTP 200 for the tag:

  ```bash
  for module in nfc-reader nfc-test; do
    curl -fsS -o /dev/null -w "$module %{http_code}\n" \
      "https://jitpack.io/com/github/igarciadelamo/nfc-kit/$module/X.Y.Z/$module-X.Y.Z.pom"
  done
  ```

- [ ] Enable GitHub Pages with **GitHub Actions** as the source, then run the
      **API docs** workflow.
- [ ] Do not move or delete an existing tag.

Do not publish a release from a branch other than `main`. The publishing
strategy and the `1.0.0` Maven Central plan are in
[`docs/PUBLISHING.md`](docs/PUBLISHING.md).

## License

By contributing you agree that your contribution is licensed under the Apache
License 2.0, as described in [LICENSE](LICENSE).
