# Roadmap

This is a scope document, not a promise of dates. It exists so recurring
questions have one answer.

## Status

- `0.3.0` is published on GitHub and JitPack and is immutable.
- `0.4.0` is in progress. Blocks A, B, C1, C2, D and E are merged; F and G are
  the remaining release-tooling and launch blocks.
- The public API is expected to stabilise at `1.0.0`. Until then, `0.x` minor
  releases may add features and change the debug-only `:nfc-test` surface.

## Near term (0.4.0)

1. ~~Documentation, legal and scope decisions (Block E).~~ Done.
2. Add the release workflow, publishing metadata and tooling polish (Block F).
3. Prepare launch assets and presentation (Block G).
4. Re-run the device matrix and publish `0.4.0` with the final release checklist
   in [CONTRIBUTING.md](../CONTRIBUTING.md#release-process).

The release itself is stopped until every block is merged and the full
verification passes. See [VERIFICATION.md](VERIFICATION.md).

## After 0.4.0

These are candidates, not commitments:

- Re-run API 30, 34 and 36 after the new programmatic and override tests, and
  record the results in the verification matrix.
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
- None of them has a real `INfcTag`. `connect()`, `transceive()` and any NDEF
  read/write still fail, so an app that actually talks to the tag will fail
  after discovery. Fabricating a tech list without that limitation would be
  misleading.
- Each technology needs its own extras and self-check; a wrong Bundle can make
  `Ndef.get(tag)` or a technology property throw instead of reporting a clear
  result.

The current factory self-checks UID, NfcA SAK/ATQA, Ndef presence, cached
message, max size, writability and type. Expanding it safely means per-tech
self-checks and an explicit "discovery only, no transceive" contract. That is a
feature with a real design cost, not a JSON field. Revisit only when a concrete
app needs to branch on `techList` and accepts discovery-only behaviour.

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
- **NDEF I/O, writing, `connect()` or `transceive()`.** The fake tag has no
  `INfcTag`; only discovery metadata is available.
- **Third-party APKs and release builds.** The module must be compiled into the
  app under test as `debugImplementation`.
- **Root-only paths.** The adb shell and `DUMP` permission are sufficient.
- **iOS.** This is an Android/Kotlin project.

## Related decisions

- [ARCHITECTURE.md — artifact names](ARCHITECTURE.md#artifact-names)
- [FAQ](FAQ.md)
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
- [VERIFICATION.md](VERIFICATION.md)
