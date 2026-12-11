# Roadmap

This is a scope document, not a promise of dates. It exists so recurring
questions have one answer.

## Status

- `0.3.0`, `0.4.0`, `0.5.0` and `0.5.1` are published on GitHub and JitPack and
  are treated as immutable: do not move or delete a published tag.
- The public API is expected to stabilise at `1.0.0`. Until then, `0.x` minor
  releases may add features and change the debug-only `:nfc-test` surface.

## Released (0.5.1)

1. ~~Add API 37 to the simulated NDEF-read allowlist and managed-device matrix
   through [#84](https://github.com/igarciadelamo/nfc-kit/issues/84).~~

Published on 2026-12-11. No protocol or default-behavior change; see the
[API 37 verification](VERIFICATION.md#api-37-support-84).

### 0.5.0

Published on 2026-12-11. Added optional in-memory NDEF reads through
[#79](https://github.com/igarciadelamo/nfc-kit/issues/79); discovery-only
injection remains the default. See [the decision below](#simulated-ndef-reads).

### 0.4.0

Published on 2026-12-07 with the launch documentation, legal/scope decisions,
release workflow and launch assets. See the [changelog](../CHANGELOG.md).

## After 0.5.1

The next consumer step is adopting `NfcReaders` and the NDEF-read opt-in in
Txoka, together with adapter-availability guards. That integration is tracked
outside this library and is not required for the `0.5.1` release.

Other candidates, not commitments:

- Run the suite on a physical device with a real NFC stack and document OEM
  differences.
- Design multi-process support only if there is real demand. It needs a runtime
  per process plus a way to track resumed Activities across processes; it is not
  a small patch.
- Add a `tech`/`type` field for discovery-only fake tags if a concrete use case
  appears. This is deliberately deferred; see below.
- Move publishing to Maven Central at `1.0.0` if the project needs it. JitPack
  stays the supported path for `0.x`; the artifact set and migration are
  documented in [PUBLISHING.md](PUBLISHING.md).

## Tag technologies beyond NFC-A Type 2

**Decision for 0.4.0: out of scope. The fake tag exposes `NfcA` + `Ndef` only
(NFC-A / Type 2).**

What was evaluated:

- The Parcel path can encode an arbitrary `int[] techList` and `Bundle[]`
  tech-extras, and `Tag.CREATOR` accepts them. The layout is already documented
  in [PARCEL_LAYOUTS.md](PARCEL_LAYOUTS.md).
- `MifareUltralight` and the NfcB/F/V technologies can expose discovery metadata
  if the matching tech code and extras are supplied. `IsoDep` can be listed too.
- The published factory supplies no `INfcTag`. `connect()`, `transceive()` and
  NDEF read/write still fail, so an app that talks to the tag fails after
  discovery. Fabricating more technologies without an operations contract would
  be misleading. The later NDEF-read decision below does not add technologies
  or general-purpose communication.
- Each technology needs its own extras and self-check; a wrong Bundle can make
  `Ndef.get(tag)` or a technology property throw instead of reporting a clear
  result.

The current factory self-checks UID, NfcA SAK/ATQA, Ndef presence, cached
message, max size, writability and type. Expanding it safely means per-tech
self-checks and an explicit "discovery only, no transceive" contract. That is a
feature with a real design cost, not a JSON field. Revisit only when a concrete
app needs to branch on `techList` and accepts discovery-only behaviour.

## Simulated NDEF reads

**Decision for `0.x` (2026-12-11, [#76](https://github.com/igarciadelamo/nfc-kit/issues/76)):
pursue optional, in-memory NDEF reads. Implemented in `0.5.0`; API 37 added in `0.5.1`.**

The [#78 experiment](https://github.com/igarciadelamo/nfc-kit/issues/78) exercised
platform `Ndef.connect()` → `getNdefMessage()` → `close()` on AOSP API 26, 35
and 36 without reflection or relaxed hidden-API enforcement. A local Binder can
be attached through `Tag.CREATOR`; a reflected constructor is not required.
This is evidence for a small read contract, not for emulating an NFC stack. See
[verification](VERIFICATION.md#ndef-read-feasibility-experiment-78) and
[protocol notes](PARCEL_LAYOUTS.md#binder-backed-ndef-read-experiment).

The implementation contract is:

- Explicit opt-in in debug-only `:nfc-test`. Keep discovery-only injection as
  the default and preserve the production `:nfc-reader` API.
- Support `Ndef.connect()`, connection state, reads of the configured fixed
  message and safe `close()`. Keep platform connection preconditions.
- Reject writes and unsupported operations explicitly. No `transceive`,
  formatting, making tags read-only, HCE, new technologies or RF exchange.
- Do not expand process support or initially simulate tag loss/configurable
  read errors. Metadata such as `isWritable` is not a promise of write support.
- Guard the internal Binder protocol, fail clearly on unsupported versions and
  validate API 26, 30, 34, 35, 36 and 37 with normal hidden-API settings before
  publishing support. Document unverified OEM/physical-device behaviour.

[#79](https://github.com/igarciadelamo/nfc-kit/issues/79) implements
`TagBehavior.NDEF_READ`, the per-request adb `tag_behavior` option and
`--ndef-read` in the script. Original overloads and the JSON schema are preserved;
the production `nfc-reader` API is unchanged. It shipped in `0.5.0`, with API 37
added in `0.5.1`. The protocol self-checks connect/read/close and
does not fall back to discovery or reflection when reads were requested.

Each tag owns immutable message storage. Parcel copies share its Binder but
start disconnected and own their platform connection state. Separate copies
can read concurrently in the same process; do not share a single `Tag` across
threads. Closing one copy does not invalidate another. Cross-process service
calls are rejected. See [protocol notes](PARCEL_LAYOUTS.md#simulated-ndef-read-protocol).

On `0.4.0` and older, use the [app-owned read interface](FAQ.md#why-does-my-reader-callback-receive-a-tag-but-not-its-message)
to test a connect-based app's processing code. Reader injection still requires
`NfcReaders`; adopting it and adapting adapter-availability guards in Txoka is a
separate consumer integration step. The read interface leaves real tag I/O
untested, so it is not equivalent to the optional NDEF-read implementation.

This narrows the previous blanket exclusion of NDEF I/O. The
[#48 technology decision](https://github.com/igarciadelamo/nfc-kit/issues/48)
remains unchanged: fabricated tags expose `NfcA` + `Ndef` only.

## Artifact names

**Decision for 0.4.0: keep `nfc-reader` and `nfc-test`.**

Renaming to `nfc-kit-reader`/`nfc-kit-test` would improve discoverability but
change JitPack coordinates, POM artifact IDs, README examples and every
consumer's dependency line. That is a breaking change with no functional gain
before `1.0.0`. The project keeps the current names and explains the mapping in
the [README names note](../README.md#why-nfc-kit) and
[ARCHITECTURE.md](ARCHITECTURE.md#artifact-names). Revisit the decision only at
`1.0.0`, together with any move to Maven Central.

## Explicitly out of scope

These are not planned for `0.x`:

- **HCE and card emulation.** NFC Kit is a test injector, not an NFC service.
- **Phone-to-phone NFC / peer-to-peer.** There is no second device in the loop.
- **NDEF writing, formatting, making tags read-only and `transceive()`.** Only
  the [limited NDEF-read contract](#simulated-ndef-reads) is planned; it does not
  provide general NFC I/O, tag-loss or configurable read-error simulation.
- **Third-party APKs and release builds.** The module must be compiled into the
  app under test as `debugImplementation`.
- **Root-only paths.** The adb shell and `DUMP` permission are sufficient.
- **iOS.** This is an Android/Kotlin project.

## Related decisions

- [ARCHITECTURE.md — artifact names](ARCHITECTURE.md#artifact-names)
- [FAQ](FAQ.md)
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
- [VERIFICATION.md](VERIFICATION.md)
