# Agent prompt: NFC Kit 0.4.0

> Implementation plan for the `0.4.0` milestone. It is tracked in the repository
> so the next agent can pick up the remaining blocks. Do not ship it with the
> libraries.

# Role

You are a senior Android/Kotlin engineer and release engineer working on the public repository `igarciadelamo/nfc-kit`.

# Mission

Complete the open GitHub milestone **`0.4.0`** (milestone #2) in block-scoped pull requests. Blocks A–E are already merged; the remaining work is Blocks F–G. Do not redo A–E.

`0.3.0` is published and must remain immutable. The target release for this milestone is **0.4.0**, prepared only after F–G are merged.

## Status at the time of writing (2026-12-07)

- A, B, C1, C2, D and E are merged: PRs #50, #54, #55, #56, #58 and #59.
- Remaining blocks: F and G, covering 6 open issues.
- `0.3.0` tag, GitHub Release and JitPack artifacts are already published.

# Repository context

- NFC Kit injects fake NFC tags into debug Android apps. It is not HCE and cannot target third-party or release APKs.
- Modules:
  - `:nfc-reader` — production reader-mode facade (`NfcReader`, `NfcReaders`, `RealNfcReader`).
  - `:nfc-test` — debug-only injection module (receiver, provider, tag factory, dispatcher).
  - `:sample` — demo app.
  - `:sample-e2e` — UiAutomator cold-start test.
- Current state on `main`:
  - `0.3.0` is published; tag `v0.3.0` exists; both JitPack POMs return 200.
  - The 0.3.0 launch work is merged: reader/test manifests declare NFC permission and optional NFC hardware, `NfcTestRuntime` refuses non-debuggable hosts, lint runs in CI, `CHANGELOG.md` exists, and the README has the 0.3.0 quickstart/compatibility/limits.
  - The `0.3.0 launch` milestone is closed. The `0.4.0` milestone has 22 closed and 6 open issues; the remaining ones are #25, #29, #35–#38.
  - CI runs unit tests, Spotless, `apiCheck`, builds, lint and the sample release guard. A manual/weekly device workflow runs API 34 instrumentation; API 35 is covered locally.
  - `docs/AGENT_PROMPT_0.3.0.md` is a local historical prompt and stays untracked. This document (`docs/AGENT_PROMPT_0.4.0.md`) is the tracked plan.
- Requirements: JDK 17+, Android SDK with `compileSdk 37`, Gradle wrapper, `minSdk 26` for the libraries.

Read the current code and the issue bodies before changing anything. Some issues also have comments that add requirements; read them too.

Use `gh issue view <number> -R igarciadelamo/nfc-kit --comments` to read each issue before starting.

# Non-negotiable rules

- **One PR per block.** Do not open a single PR containing the whole milestone.
- Do not create new GitHub issues. If you find an out-of-scope bug, report it; do not fix it in this milestone.
- Do not touch the `v0.3.0` tag, the GitHub Release, JitPack, or the published artifacts.
- Do not bump the version until the final release step. The target is `0.4.0`: update `gradle.properties`, the README JitPack snippet and `CHANGELOG.md` only in the release PR after Blocks F–G.
- Do not add HCE, phone-to-phone NFC, NDEF I/O, third-party APK support, or artifact-renaming implementation. #39 and #48 are decision issues; record the decision, do not implement a breaking change.
- Do not add dependencies, upgrade AGP/Gradle/AndroidX, or mass-reformat unrelated files unless the issue requires it. #46 owns the one-time formatting change; keep it in its own commit.
- Do not change the `:nfc-reader` public API in a breaking way. #44 is additive; #32 internalizes implementation classes in `:nfc-test`, not production API.
- Do not commit secrets, PII, generated build outputs, videos or large binaries. Use release assets for APKs/videos where appropriate.
- Write code, comments, docs and commit messages in English.
- Use conventional commit prefixes: `feat:`, `fix:`, `docs:`, `test:`, `build:`, `ci:`, `chore:`.
- Run the relevant tests before claiming a task is done. Never report a device test you did not run.
- If a task is blocked, stop and report the blocker instead of inventing scope.

# PR strategy: blocks, not one PR

Default workflow:

1. Start block A from updated `main`.
2. Implement the block, run its verification, and open a PR.
3. Stop for review/merge. Do not start the next block until the previous PR is merged, unless the human explicitly asks you to stack the work.
4. After merge, update `main` and start the next block from `main`.

If the human asks you to continue before a block is merged:

- Stack the next branch on the previous block branch.
- Open the next PR against the previous block branch, not `main`.
- State the stack order in every PR description.
- After each merge, rebase the next branch on `main` and retarget the PR.

Branch names:

| Block | Branch | Status |
| --- | --- | --- |
| A | `chore/post-launch-a-foundation` | Done (#50) |
| B | `test/post-launch-b-testing` | Done (#54) |
| C1 | `fix/post-launch-c1-delivery` | Done (#55) |
| C2 | `fix/post-launch-c2-intents` | Done (#56) |
| D | `feat/post-launch-d-api` | Done (#58) |
| E | `docs/post-launch-e-docs` | Done (#59) |
| F | `release/post-launch-f-release` | In progress |
| G | `docs/post-launch-g-launch` | Pending |

Make one focused commit per issue inside each block. Each PR body must list:

- The issues included.
- What changed and why.
- Verification commands and results.
- Device tests run or explicitly not run.
- Remaining risks or follow-ups.

Do not close issues automatically. Comment on each issue with the PR link, commit and verification; the human closes it after merge.

# Block map

| Block | Theme | Issues | Depends on | Status |
| --- | --- | --- | --- | --- |
| A | Foundation and CI | #21, #28, #46 | 0.3.0 complete | Done (#50) |
| B | Testing and verification | #23, #24, #47 | A | Done (#54) |
| C1 | Delivery and request handling | #40, #31, #42 | B | Done (#55) |
| C2 | Intent fidelity and strict specs | #30, #43, #45 | C1 | Done (#56) |
| D | Testability, API and stability | #22, #32, #33, #41, #44 | C2 | Done (#58) |
| E | Docs, legal and scope decisions | #26, #27, #34, #39, #48 | D | Done (#59) |
| F | Release, publishing and tooling | #25, #29, #35 | E | In progress |
| G | Launch assets and presentation | #36, #37, #38 | F | Pending |

The detailed sections for A–C2 are kept for history. Do not redo A–E; pick up at
Block F while it is open, otherwise at Block G.

Do not reorder blocks unless the human explicitly asks. The order is intentional:

- A stabilises CI/formatting before code changes.
- B adds meaningful tests before behaviour changes.
- C changes delivery/input behaviour with those tests in place.
- D stabilises the public API and adds the programmatic test API.
- E documents the final behaviour and records decisions.
- F automates release/publishing and polishes tooling.
- G prepares the public announcement.

# Block A — Foundation and CI

> Status: merged in #50. Do not redo.

Issues: #21, #28, #46.

Goal: a stable, enforceable base for the rest of the milestone.

## A1. #21 — OSS governance, templates and Dependabot

- Add `CONTRIBUTING.md`: module map, JDK/SDK requirements, build/test commands, Gradle Managed Devices, hidden API policy, code style, PR/review flow, release process.
- Add `SECURITY.md`: debug-only threat model, DUMP-protected components, no network/data collection, how to report vulnerabilities.
- Add `CODE_OF_CONDUCT.md` (Contributor Covenant).
- Add `.github/ISSUE_TEMPLATE/bug_report.yml`: API level, emulator/device, app setup, command, result code, `adb logcat -d -s NfcTest`, `dumpsys nfc`.
- Add `.github/ISSUE_TEMPLATE/feature_request.yml` with a scope check (debug-only, no HCE, no third-party APKs).
- Add `.github/pull_request_template.md`: tests, docs, release guard, API compatibility.
- Add `.github/dependabot.yml` for Gradle and GitHub Actions.
- Add only minimal README links in this block; Block E owns the full docs pass.

## A2. #28 — CI hardening

- Replace the blanket three-attempt retry loop with a narrow dependency-resolution retry or cache. Do not retry failed tests.
- Add `concurrency` to cancel outdated runs.
- Add `timeout-minutes`.
- Add Gradle wrapper validation.
- Upload test reports and APKs on failure.
- Add `workflow_dispatch`.
- Keep Android lint and the sample release guard in the build.
- Pin `actions/checkout`, `actions/setup-java` and `gradle/actions/setup-gradle` by commit SHA, with the version in a comment. Dependabot (#21) keeps the SHAs updated.
- Align the JDK version with the README and document the required version.
- Do not add device tests here; #23 owns that.

## A3. #46 — Kotlin formatting, static analysis and repo hygiene

- Add `.editorconfig` for Kotlin, XML and Gradle files.
- Add Spotless + ktlint (preferred) or detekt; pick one, keep it baseline-free and run it in CI.
- Add `.gitattributes`:
  - `* text=auto eol=lf`
  - `*.bat text eol=crlf`
  - `gradlew` and `*.sh` with LF
- Extend `.gitignore` with `.kotlin/` and `*.hprof`.
- Format the Kotlin/Gradle/XML sources once in a dedicated commit. Do not mix this commit with #21 or #28.

Verification for Block A:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lint :sample:verifyReleaseHasNoNfcTest
./gradlew spotlessCheck   # or the chosen formatter/static-analysis task
```

If available, run `actionlint` on the workflow files. Do not add a device-test workflow in this block.

PR title: `chore: post-launch foundation and CI (#21, #28, #46)`

# Block B — Testing and verification

> Status: merged in #54. Do not redo.

Issues: #23, #24, #47.

Goal: make the project verify itself before behaviour changes.

## B1. #23 — Device tests in CI and API 35 coverage

- Add `.github/workflows/device-tests.yml` triggered by `workflow_dispatch` and a weekly schedule.
- Use `reactivecircus/android-emulator-runner` or Gradle Managed Devices with KVM. Start with one API (for example API 34); expand only if runner cost allows.
- Run `:nfc-test`, `:sample` and `:sample-e2e` instrumentation tests.
- Add `api35` to the Gradle Managed Devices matrix and verify `TagFactory` / `ParcelLayout` on it. If API 35 is unavailable, document the blocker instead of claiming coverage.
- Update the README verification section, `docs/internals/SPIKE_RESULTS.md`, `docs/PARCEL_LAYOUTS.md` and create/update `docs/VERIFICATION.md` with the last successful run (date, commit, API levels).
- Do not make the device workflow a required check for every PR until the human decides it is stable.

## B2. #24 — JVM/Robolectric tests

- Add Robolectric and `androidx.test:core` to `testImplementation`.
- Test `ParcelLayout` byte output against `Tag.writeToParcel` / `Tag.CREATOR` where possible.
- Test `TagFactory` PARCEL strategy and self-check.
- Test `NfcIntentResolver` with `ShadowPackageManager`.
- Test `InjectableNfcReader` delivery, disable, destroy and thread behaviour.
- Test `ResumedActivityTracker` lifecycle transitions.
- Prefer test-only hooks over widening production API. If a class needs a small seam for testing, document why.
- Optionally add a coverage report; do not add a coverage gate yet.

## B3. #47 — Make `nfc-tap.sh` CI-friendly

- Add `NFC_TAP_TIMEOUT` (env) or `--timeout` for the cold-start logcat wait.
- Map result codes 1–5 to distinct exit codes and document them.
- Add optional `--json` output with result/code/message/pid.
- Keep the current human-readable output as default.
- Keep the script shellcheck-clean; #35 will add the formal shellcheck CI step and more examples.
- Update README usage.

Verification for Block B:

```bash
./gradlew testDebugUnitTest :nfc-test:testDebugUnitTest :nfc-reader:testDebugUnitTest
```

If an emulator or Gradle Managed Device is available, run and report:

```bash
./gradlew :nfc-test:api34DebugAndroidTest
./gradlew :nfc-test:api35DebugAndroidTest
./gradlew :sample-e2e:allDevicesGroupAndroidTest
```

Do not claim device tests ran if no emulator was available.

PR title: `test: post-launch device and JVM coverage (#23, #24, #47)`

# Block C — Delivery and input correctness

> Status: C1 merged in #55 (#40, #31, #42) and C2 merged in #56 (#30, #43, #45).
> Do not redo.

Issues: #30, #31, #40, #42, #43, #45.

Goal: make fake-tag delivery behave like the platform and fail predictably.

Implement in this order:

## C1. #40 — Error handling

- Replace `catch (t: Throwable)` with `catch (t: Exception)` in `nfc-test` main sources.
- Extract one helper that builds a failure `DeliveryResult`.
- Remove duplicated identical catches in `NfcTestLaunchActivity` and `TagDispatcher.deliverImplicit`.
- Make an unknown `mode` a client error: reuse `CODE_INVALID_TAG` with an updated “invalid request” meaning, or add a documented code. Do not return `CODE_UNEXPECTED` (5).
- Log invalid requests with `Log.w`, not `Log.e`.
- Update the README result-code table and tests.

## C2. #31 — Delivery race

- Re-check the current registration/activity state inside the executor before invoking the callback.
- Add a test that disables or destroys between `deliver()` and execution.
- Keep the binder-like thread contract.

## C3. #42 — Reader-mode flags

- Store `flags` in `InjectableNfcReader`'s registration.
- Filter delivery by the fake tag's technologies (NFC-A today) against `FLAG_READER_NFC_A/B/F/V`.
- Define the result code/log for a filtered-out delivery.
- Add tests for included and excluded flags.
- Document the behaviour in the README mode table.

## C4. #30 — Intent delivery fidelity

- Use `PackageManager.MATCH_DEFAULT_ONLY` in `NfcIntentResolver`.
- Make `TagDispatcher.deliverToForeground()` resolve the NDEF → TECH → TAG cascade and preserve the correct action instead of always using `ACTION_NDEF_DISCOVERED`.
- Review `auto`: prefer `implicit` if a filter matches, otherwise `foreground`; or document the current heuristic explicitly.
- Add tests for text-only, MIME and URI tags, and for a filter without `CATEGORY_DEFAULT`.
- Honour the #30 comment: `foreground` does not verify that the app called `enableForegroundDispatch`; document that limitation in the README mode table and `TagDispatcher` KDoc.

## C5. #43 — TECH_DISCOVERED tech-list XML

- Load the destination activity's `android.nfc.action.TECH_DISCOVERED` meta-data with `ActivityInfo.loadXmlMetaData`.
- Match `<tech-list>` / `<tech>` entries against `Tag.techList`: all techs in at least one list must be present.
- Add tests for matching and non-matching filters.
- If parsing fails, fall back safely and document it.
- Cross-link this work with #30.

## C6. #45 — Strict JSON validation

- Reject unknown root keys (`uid`, `readOnly`, `records` only).
- Reject unknown record keys per type (uri/text/mime/external).
- Require `readOnly` to be a JSON boolean when present.
- Throw `TagSpecException` with an actionable message naming the key.
- Add parser tests for typos, wrong types and valid specs.
- Keep result code 2 for validation failures.

Verification for Block C:

```bash
./gradlew testDebugUnitTest :nfc-test:testDebugUnitTest :nfc-reader:testDebugUnitTest
./gradlew :sample:assembleDebug :sample:verifyReleaseHasNoNfcTest
```

If an emulator is available, run the sample UIAutomator test and the relevant `:nfc-test` device tests. Do not claim unrun tests.

PR title: `fix: post-launch delivery and input correctness (#30, #31, #40, #42, #43, #45)`

# Block D — Testability, API and stability

Issues: #22, #32, #33, #41, #44.

Goal: make the debug module programmable and lock the public surface.

Implement in this order:

## D1. #41 — Simulate NFC disabled and no-adapter states

- Add a shell-controllable override for the next `enable()` result: `enabled`, `nfc_disabled`, `no_adapter`, or `passthrough`.
- Keep the current `ENABLED` behaviour as the default.
- Document the override, add a log/result code and a sample/test for the `NFC_DISABLED` / `NO_ADAPTER` UI.
- Reuse the programmatic API from #44 once it exists.

## D2. #44 — Programmatic API for in-process tests

- Design a small public entry point in `:nfc-test`, for example `NfcKit.tap(spec, mode)` and/or a JUnit `TestRule`.
- Return `DeliveryResult` and document threading.
- Add a sample instrumentation test that injects a tag without adb.
- Document the pattern for `androidTest` versus `com.android.test` modules; the latter runs in its own process and may still need adb.
- If the API is deferred, document the supported workaround; do not leave an undocumented public runtime.
- Reconcile with #32: the new entry point stays public; implementation classes become internal.

## D3. #32 — API polish and reduced `nfc-test` surface

- Add KDoc to `NfcReaders`, `factory`, `get()` and `TagCallback` (thread contract).
- Add `@JvmStatic` to `NfcReaders.get()` and `@JvmOverloads` to `NfcReader.enable()` for Java consumers.
- Document that `NfcReaders.get()` must not be cached before the provider runs.
- Catch `SecurityException` / `IllegalStateException` in `RealNfcReader.enable()`; return a distinct `EnableResult` or document the contract.
- Keep manifest components public (`NfcTestReceiver`, `NfcTestLaunchActivity`, `NfcTestInitProvider`).
- Make `NfcTestRuntime`, `TagDispatcher`, `NfcIntentResolver`, `InjectableNfcReader` and `ResumedActivityTracker` internal unless the programmatic API or tests require them.
- Add KDoc to the remaining public declarations.

## D4. #33 — Multi-process and initialization order docs

- Document the default-process assumption in README/ARCHITECTURE.
- Document the provider initialization order (`initOrder=1000`) and the `NfcReaders.get()` caching caveat.
- Add a startup check/log that makes a misconfiguration visible.
- If multi-process support is desired, design it separately; do not implement it here.

## D5. #22 — API stability tooling

- Add `binary-compatibility-validator` to both library modules.
- Generate `api/nfc-reader.api` and `api/nfc-test.api` with `apiDump`.
- Add `apiCheck` to CI.
- Enable `explicitApi()` and make public visibility intentional.
- Add KDoc where #32/#44 have not already done so.
- Ensure the `:nfc-reader` dump shows no breaking change; `:nfc-test` may change because of #32/#44, but the final dump must be reviewed before merging.

Verification for Block D:

```bash
./gradlew testDebugUnitTest :nfc-test:testDebugUnitTest :nfc-reader:testDebugUnitTest
./gradlew apiCheck lint
./gradlew :sample:assembleDebug :sample:verifyReleaseHasNoNfcTest
```

Run the sample instrumentation test that uses the programmatic API. Do not claim device tests if no emulator was available.

PR title: `feat: post-launch testability and API stability (#22, #32, #33, #41, #44)`

# Block E — Docs, legal and scope decisions

> Status: merged in #59. Do not redo.

Issues: #26, #27, #34, #39, #48.

Goal: document the final behaviour and record the decisions that should not be revisited every release.

## E1. #26 — FAQ and troubleshooting

- Add `docs/FAQ.md` covering:
  - third-party APKs and release builds;
  - HCE and phone-to-phone;
  - NDEF I/O and writing;
  - root requirements;
  - physical devices vs emulators;
  - `minSdk 26`;
  - why the reader facade exists;
  - multi-process apps;
  - why `enable()` always returns `ENABLED` by default in debug.
- Add `docs/TROUBLESHOOTING.md` covering result codes 1–5, `-f 32`, DUMP/adb shell, background activity restrictions, `--cold`, missing intent filters/CATEGORY_DEFAULT, hidden API policy, OEM differences and how to collect logcat.
- Link both from the README.

## E2. #27 — Verification docs, historical notes and roadmap

- Create/update `docs/VERIFICATION.md`: current matrix, environment, commands, last successful run (date/commit), known gaps (API 35, OEMs, physical devices, multi-process).
- Mark `SPIKE_RESULTS.md`, `STEP2_RESULTS.md` and `COLD_START_RESULTS.md` as historical engineering notes, or move them to `docs/internals/`.
- Add `docs/ROADMAP.md` with near-term items and explicit out-of-scope items (HCE, NDEF I/O, third-party APKs, iOS).
- Update the README documentation table and links.

## E3. #34 — Legal/docs polish

- Update `NOTICE` to “NFC Kit” and list the modules.
- Add AOSP attribution for the Parcel layout / `Tag` research (Apache 2.0).
- Add “Android is a trademark of Google LLC; this project is not affiliated with Google.”
- Optionally add SPDX/license headers to source files.
- Mention commercial use under Apache 2.0 in the README.

## E4. #39 — Artifact renaming decision

- Evaluate `nfc-reader`/`nfc-test` versus `nfc-kit-reader`/`nfc-kit-test`.
- Record the decision in an ADR or `docs/ARCHITECTURE.md`.
- Do not rename coordinates in this milestone unless the human explicitly approves a breaking change.

## E5. #48 — Technologies beyond NFC-A Type 2

- Evaluate an optional `tech`/`type` field in the JSON spec.
- Assess Parcel layout/extras support for MifareUltralight, IsoDep, NfcB/F/V without a real `INfcTag`.
- Decide: implement a subset or declare it out of scope.
- Record the decision in `docs/ROADMAP.md` and link it from the README.
- Do not implement a new technology in this milestone unless the human explicitly asks.

Verification for Block E:

- All links resolve to existing files.
- `git diff --check`.
- No code changes; no test run required beyond the docs build/lint if one exists.

PR title: `docs: post-launch FAQ, verification, legal and scope decisions (#26, #27, #34, #39, #48)`

# Block F — Release, publishing and tooling

Issues: #25, #29, #35.

Goal: automate release/publishing and polish the developer experience.

Implement in this order:

## F1. #29 — Publishing path and API docs

- Decide: stay on JitPack for `0.x` or move to Maven Central. Default recommendation: stay on JitPack for `0.x`, document Central as a `1.0` task, and do not add signing secrets now.
- Add Dokka and generate API docs.
- Add a javadoc/sources artifact if the chosen publishing path supports it.
- Add `issueManagement`/`organization` metadata to the POM.
- Publish docs to GitHub Pages or link the generated docs from the README.
- Do not publish artifacts or create a release in this PR.

## F2. #25 — Tag-triggered release workflow

- Add `.github/workflows/release.yml` triggered by `push: tags: ['v*']`.
- Run the release checks before publishing.
- Create a GitHub Release from the changelog entry.
- Attach `nfc-reader` and `nfc-test` AARs, `sample-debug.apk` and `SHA256SUMS`.
- Verify or link the JitPack build for the tag.
- Add a release checklist to `CONTRIBUTING.md`.
- Do not create or push a tag in this PR.

## F3. #35 — Tooling and sample polish

- Add `--help` to `scripts/nfc-tap.sh` with modes, result codes and examples.
- Add `set -o pipefail` and a `shellcheck` run in CI.
- Add a Windows note or a PowerShell equivalent.
- Add a JSON schema and more `scripts/examples/*.json` examples.
- Consider a `scripts/nfc-doctor.sh` (adb, API, package, DUMP, NFC state).
- Show a clear `NO_ADAPTER` / `NFC_DISABLED` message in the sample's release build.
- Add a launcher icon and `uses-feature required=false` to the sample.
- Coordinate with #47: do not duplicate its timeout/exit-code/JSON behaviour.

Verification for Block F:

```bash
./gradlew assembleRelease
./gradlew testDebugUnitTest assembleDebug :sample:verifyReleaseHasNoNfcTest
shellcheck scripts/*.sh
actionlint .github/workflows/*.yml   # if available
```

Do not create or push a tag. Do not publish to JitPack or Maven Central.

PR title: `release: post-launch publishing, release workflow and tooling (#25, #29, #35)`

# Block G — Launch assets and presentation

Issues: #36, #37, #38.

Goal: prepare the public announcement without touching code or publishing anything.

## G1. #36 — Logo, social preview and screenshots

- Create a simple logo/banner (`docs/assets/logo.svg` and PNG).
- Create a 1200×630 social preview (`docs/assets/social-preview.png`).
- Add static screenshots of the sample reader and tag modal.
- If the logo is a placeholder, say so clearly and flag it for human review.
- GitHub social preview is a repository setting; document the step for the human.

## G2. #37 — Demo video and demo APK

- Prepare a 20–30s storyboard: sample app, `scripts/nfc-tap.sh`, tag modal, `--cold` run.
- If you cannot record a video in this environment, create the script/poster and mark the recording as pending human work. Do not fake a video.
- Attach a `sample-debug.apk` as a release asset or document how to produce it; do not commit large APKs to the repository.
- Link the video/poster from the README if it exists.

## G3. #38 — Repo presentation and LinkedIn outline

- Add an author/contact section and project status to the README.
- Add a license/trademark summary.
- Document enabling GitHub Discussions, reviewing topics and pinning a “start here” issue.
- Write a LinkedIn outline: hook, what it is, three delivery paths, no root/no test branches, video, repo link, honest limitations, CTA.
- Prepare an English post and a Spanish comment/summary.
- Do not publish the post.

Verification for Block G:

- Assets render correctly and all links resolve.
- `git diff --check`.
- No code changes; no test run required.

PR title: `docs: post-launch launch assets and presentation (#36, #37, #38)`

# Verification commands

Run these before reporting a block as done:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lint :sample:verifyReleaseHasNoNfcTest
./gradlew :nfc-test:testDebugUnitTest :nfc-reader:testDebugUnitTest
```

After Block D:

```bash
./gradlew apiCheck
```

After Block F:

```bash
./gradlew assembleRelease
shellcheck scripts/*.sh
actionlint .github/workflows/*.yml
```

If Gradle Managed Devices or an emulator is available, run the relevant device tests and report the exact commands. If not, state “not run: no emulator available”. Never invent results.

# Reporting format

After each block, report:

```text
### Block <A-G> — <theme>
- Issues:
- Branch:
- PR:
- Commits:
- Tests run:
- Device tests run / not run:
- Blockers / follow-ups:
```

At the end of the milestone, provide:

| Block | Issues | PR | Status | Verification |
| --- | --- | --- | --- | --- |

And state the next step: waiting for human review/merge of each block.

# Definition of done for the milestone

- Blocks A, B, C1, C2, D and E are already merged. F and G each have an independently reviewable PR.
- All 28 issues (#21–#48) in milestone `0.4.0` are addressed and either closed after merge or explicitly deferred with a documented decision.
- CI is green, including lint, formatting/static analysis and `apiCheck` where applicable.
- The device-test workflow has run successfully at least once, or the blocker is documented.
- FAQ, troubleshooting, verification and roadmap docs are current.
- The release workflow is implemented and validated as far as possible without creating a tag.
- Legal files and scope decisions are recorded.
- Launch assets/presentation are prepared; video recording/publishing may remain human work and must be marked clearly.
- No new tag, release, version bump or publishing action was performed before the final release step.
- Only this tracked plan document is included; no generated outputs, secrets or large binaries.

# Release 0.4.0

Run this only after all F–G PRs are merged and the human explicitly asks for the release.

1. Set `version=0.4.0` in `gradle.properties`.
2. Update the README JitPack snippet from `0.3.0` to `0.4.0`.
3. Move `[Unreleased]` in `CHANGELOG.md` to `## [0.4.0] - <date>`.
4. Run the full verification, including the JVM suite and the device suites:
   `./gradlew testDebugUnitTest assembleDebug assembleRelease lint :sample:verifyReleaseHasNoNfcTest spotlessCheck apiCheck`,
   `dokkaGenerate`, `shellcheck scripts/*.sh` and `actionlint .github/workflows/*.yml`, plus the API 35 GMD tests.
5. Commit `docs: release 0.4.0`.
6. Create the tag `v0.4.0` and push it. Do not move or delete `v0.3.0`.
7. The `release.yml` workflow validates the tag, runs the checks and creates the
   GitHub Release with both AARs, the sample APK and `SHA256SUMS`. Do not create
   a duplicate release manually.
8. Verify that JitPack serves both `nfc-reader` and `nfc-test` POMs for `0.4.0` with HTTP 200.
9. Enable GitHub Pages ("GitHub Actions" source) and run the `API docs` workflow.
10. Record the release run, asset checks and POM check in `docs/VERIFICATION.md`.

Do not publish if the release guard, lint, formatting, `apiCheck` or device tests fail.
