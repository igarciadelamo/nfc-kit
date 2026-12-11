# Changelog

All notable changes to this project are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to a `0.x` versioning policy:

- **Minor** releases (`0.2.0`, `0.3.0`) may add features and change the public
  API. Read the changelog before upgrading.
- **Patch** releases (`0.2.1`, `0.2.2`) contain backwards-compatible fixes and
  documentation updates.
- The public API is expected to stabilise at `1.0.0`.

## [0.5.1] - 2026-12-11

### Added

- Simulated NDEF reads now support API 37 (Android 17), extending the opt-in
  `TagBehavior.NDEF_READ` and adb `tag_behavior=ndef_read` allowlist from API 26,
  30, 34, 35 and 36. The internal protocol and Parcel layout are unchanged.
- The managed-device matrix includes API 37.

### Documentation

- API 37 was verified in AOSP source and with the contract and full module suites
  on an AOSP 4 KB GMD image and a 16 KB Play Store emulator.

## [0.5.0] - 2026-12-11

### Added

- Explicit, per-tag `TagBehavior.NDEF_READ` in `nfc-test` supports simulated
  in-memory NDEF connect/read/close. Use the new `NfcKit.tap` overloads,
  `spec.toTag(behavior)` or `TagFactory.create(..., behavior = ...)`; existing
  overloads remain discovery-only and binary compatible.
- adb TAP and cold-start requests accept `tag_behavior=ndef_read`; the helper
  script exposes it as `--ndef-read`. Unknown values are invalid requests (`2`);
  unsupported Android versions fail tag creation (`5`) without fallback.
- Readable tags support only API 26, 30, 34, 35 and 36 via a guarded local Binder
  protocol, with no reflection or hidden-API policy changes. Immutable messages
  are shared by Parcel copies; connection state is independent per Tag copy.

### Limitations

- No writes, transceive, formatting, HCE, tag-loss/read-error simulation or new
  technologies. The original `readOnly`/`isWritable` metadata is unchanged and
  does not imply write support. Only same-process reads are supported; OEM and
  physical-device behavior remains unverified.

## [0.4.0] - 2026-12-07

### Breaking

- `EnableResult.ERROR` is a new enum constant. It is binary-compatible, but
  Kotlin `when` expressions that exhaust the enum need an `ERROR` branch or an
  `else`.
- `NfcTestRuntime`, `TagDispatcher`, `NfcIntentResolver`, `InjectableNfcReader`
  and `ResumedActivityTracker` are now `internal`. Use `NfcKit` and the public
  delivery types instead. The `TagDispatcher.CODE_*` constants moved to
  `DeliveryResult`.
- `TagFactory`, `TagStrategy`, `TagSpec`, `TagSpecParser`, the
  `toTag`/`toNdefMessage` extensions and `NfcKit` remain public test API.
  `TagStrategy.REFLECTION` is best-effort and may be blocked by the hidden API
  policy; prefer `PARCEL` or `AUTO`.

### Added

- `NfcKit.tap(spec|json, mode)` lets `androidTest` code inject a tag in the app
  process without adb and returns a `DeliveryResult`.
- `NfcKit.overrideNextEnableResult(...)` and the
  `es.igarciadelamo.nfctest.ENABLE_RESULT` broadcast force the next
  `NfcReader.enable()` result (`enabled`, `nfc_disabled`, `no_adapter` or
  `passthrough`) so apps can test their NFC-unavailable UI.
- `EnableResult.ERROR` reports a `SecurityException` or `IllegalStateException`
  from the platform reader instead of letting it escape `RealNfcReader.enable()`.
- `ACTION_TECH_DISCOVERED` resolution now evaluates the activity's
  `meta-data` tech-list XML: a tag matches when it contains every technology in
  at least one `<tech-list>`.
- Dokka generates the HTML API reference, and both libraries publish sources and
  Dokka Javadoc jars.
- A tag-triggered release workflow validates `vX.Y.Z` against `gradle.properties`
  and `main`, runs the checks, attaches both AARs, the sample debug APK and
  `SHA256SUMS`, and creates the GitHub Release from the changelog.
- `scripts/nfc-doctor.sh`, `scripts/tag-schema.json`, more JSON examples and
  `--help` for `scripts/nfc-tap.sh`.

### Changed

- `:nfc-test` now honours the reader-mode technology flags registered with
  `enable()`. A fake NFC-A tag is only delivered to a callback whose flags
  accept NFC-A; a filtered `mode=reader` request returns result code `4`, and
  `auto` falls back to an intent.
- Intent resolution uses `MATCH_DEFAULT_ONLY`, so activities without
  `CATEGORY_DEFAULT` are ignored.
- `foreground` preserves the action selected by the payload: `NDEF_DISCOVERED`
  for URI/MIME and `TAG_DISCOVERED` for text-only tags.
- `auto` prefers `implicit` when a manifest filter matches before falling back to
  the foreground activity.
- Tag specs reject unknown keys and a non-boolean `readOnly` with result code
  `2` and a message naming the offending key.
- An unknown `mode` is reported as an invalid request (result code `2`) instead
  of an unexpected error (`5`).
- Reader delivery re-checks the target Activity/callback and its state on the
  binder thread before invoking the callback, so a same-target re-`enable()`
  still receives a queued tag while `disable()` or Activity destruction drops it.
- `InjectableNfcReader` reports a real-reader failure as `ERROR` when logging
  or passing through; the default debug result remains `ENABLED` so injection
  keeps working.
- `NfcReaders` and `TagCallback` document the threading and initialization
  contracts. Java callers get a two-argument `NfcReader.enable` bridge.
- `:nfc-test` now exposes only the components, `TagFactory`/`TagSpec`/parser
  and `NfcKit`; the runtime, dispatcher, resolver, tracker and injectable
  reader are internal.
- **API stability:** both libraries use Kotlin `explicitApi()` and commit
  binary-compatibility API dumps under `api/`; `apiCheck` runs in CI.
- The init provider logs the process it installed in and warns when the manifest
  declares Activities in another process; the default-process limitation and
  initialization order are documented.
- POM metadata now includes `organization` and `issueManagement`; the
  `0.x` JitPack strategy is documented.
- CI runs `shellcheck` on `scripts/*.sh`; the sample has a launcher icon and the
  release build shows a clear NFC-unavailable message.

### Documentation

- Added `docs/FAQ.md`, `docs/TROUBLESHOOTING.md` and `docs/ROADMAP.md`, and
  consolidated the current matrix in `docs/VERIFICATION.md`.
- Removed the historical spike, step-2 and cold-start notes from the public docs;
  the current matrix is in `docs/VERIFICATION.md` and the Parcel evidence is in
  `docs/PARCEL_LAYOUTS.md`. The old notes remain in git history.
- Recorded the artifact-name and tag-technology decisions, added AOSP
  attribution and trademark notes to `NOTICE`, and documented commercial use
  under Apache 2.0.
- Added `docs/PUBLISHING.md`, the release checklist in `CONTRIBUTING.md` and the
  API-reference link in the README.
- Added the logo/wordmark, social preview, sample screenshots, demo poster and
  storyboard, plus the GitHub/LinkedIn launch checklist. The README now has the
  logo, screenshots and author/contact section.

## [0.3.0] - 2026-12-06

### Added

- `:nfc-reader` now ships an AAR manifest with the `NFC` permission and
  `uses-feature android.hardware.nfc required="false"`, so consumers no longer
  declare the permission themselves and apps stay installable on devices
  without NFC hardware.
- `:nfc-test` refuses to install its injectable reader when the host app is not
  debuggable (`FLAG_DEBUGGABLE`), protecting production apps from an accidental
  `implementation` dependency.
- A consumer-facing release guard that checks the release runtime classpath for
  `nfc-test`.
- Android lint is part of CI, with documented debug-only suppressions.

### Changed

- `minSdk` is now 26 (previously 30), and API 26 is covered by a managed-device
  compatibility suite.
- The API 26–33 `Tag` parcel layout is reused instead of keeping separate
  branches for older API levels.
- CI uses the runner's preinstalled Android SDK and retries transient Maven
  Central failures.

### Fixed

- Documentation now clarifies background delivery, the `-f 32` broadcast flag,
  consumer intent filters, foreground/auto semantics and cold-start limits.

## [0.2.2] - 2026-11-25

### Added

- GitHub Actions build workflow.
- Documentation for delivery paths, the `-f 32` flag and cold-start
  limitations.

### Changed

- Lowered the AAR `minCompileSdk` so consumers can compile with `compileSdk` 30.

## [0.2.1] - 2026-11-24

### Changed

- Pointed the POM SCM URLs at the `nfc-kit` repository.
- Bumped the version to `0.2.1`.

## [0.2.0] - 2026-11-24

### Added

- Demo GIF and redesigned README with badges, quick start and tables.
- Colourful tag modal in the sample app.

### Changed

- Renamed the `nfc-test-api` module to `nfc-reader`.

### Fixed

- Clarified that `:nfc-test` is compiled into the app under test.

## [0.1.0] - 2026-11-23

### Added

- Initial public release of NFC Kit.
- `NfcReader`, `RealNfcReader` and the `NfcReaders` factory.
- Debug-only `:nfc-test` module with an adb receiver, init provider, tag
  dispatcher and JSON tag specification.
- Tag factory with `PARCEL`, `REFLECTION` and `AUTO` strategies.
- Reader-mode, foreground-dispatch, implicit and cold-start delivery.
- Sample app, UiAutomator cold-start test and `scripts/nfc-tap.sh`.
- JitPack publishing for `nfc-reader` and `nfc-test`.

[0.5.1]: https://github.com/igarciadelamo/nfc-kit/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/igarciadelamo/nfc-kit/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/igarciadelamo/nfc-kit/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/igarciadelamo/nfc-kit/compare/v0.2.2...v0.3.0
[0.2.2]: https://github.com/igarciadelamo/nfc-kit/compare/v0.2.1...v0.2.2
[0.2.1]: https://github.com/igarciadelamo/nfc-kit/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/igarciadelamo/nfc-kit/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/igarciadelamo/nfc-kit/commits/v0.1.0
