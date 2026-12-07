# Security policy

## Supported versions

NFC Kit is pre-1.0. Security fixes are applied to the latest published minor
release on `main`; older tags are not maintained.

## Threat model

NFC Kit is a **debug-only testing tool**. Its security model assumes that debug
builds are not distributed to end users and that the adb shell is trusted.

- `:nfc-test` is meant to be added with `debugImplementation`. The init provider
  refuses to install the injectable reader when the host app is not debuggable
  (`ApplicationInfo.FLAG_DEBUGGABLE`), and `:sample:verifyReleaseHasNoNfcTest`
  fails the build if the module leaks into a release APK.
- The adb entry points (`NfcTestReceiver` and `NfcTestLaunchActivity`) are
  exported only because `adb shell am` must reach them. Both are protected by
  `android.permission.DUMP`, which normal apps do not hold.
- `NfcTestInitProvider` is not exported and only runs inside the host process.
- The libraries do not open network connections, collect analytics, read
  contacts, or store tag data. A fake tag exists only in the host app's memory
  and in the intents it dispatches to itself.
- NFC Kit does not emulate a card, does not talk to other devices, and cannot
  inject tags into a third-party app or a release build.

A release build that accidentally includes `:nfc-test` is a configuration
error. Remove the dependency and rotate anything that was exposed; the runtime
guard is a safety net, not a licence to ship the module.

## Reporting a vulnerability

Please do not open a public issue for a security problem. Use GitHub's private
vulnerability reporting:

<https://github.com/igarciadelamo/nfc-kit/security/advisories/new>

If you cannot use GitHub's private reporting, open a minimal public issue that
asks for a private channel. Do not include vulnerability details, reproduction
steps or a proof of concept in the public issue; the maintainer will arrange a
private follow-up through GitHub.

You will receive an acknowledgement as soon as possible, normally within seven
days. Please allow time for a fix and a release before disclosing the issue
publicly. There is no bug bounty programme.
