## Summary

<!-- What changed and why. Keep it short; the diff explains the details. -->

## Issues

<!-- Closes #123, or "Refs #123". Issues are closed after merge. -->

## Type of change

- [ ] Bug fix
- [ ] New feature
- [ ] Documentation or tooling
- [ ] Build, CI or release
- [ ] Refactor with no behaviour change

## Verification

<!-- Paste the commands you ran and their result. Do not claim a test you did not run. -->

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lint \
  :sample:verifyReleaseHasNoNfcTest
./gradlew spotlessCheck
```

- [ ] JVM tests pass
- [ ] Debug and release builds pass
- [ ] Android lint passes
- [ ] `:sample:verifyReleaseHasNoNfcTest` passes
- [ ] Formatting check passes

Device tests:

- [ ] Managed-device tests run (list the API levels and modules below)
- [ ] Not run: no emulator available

## API and release checklist

- [ ] The `:nfc-reader` public API is unchanged, or the change is additive and documented
- [ ] `:nfc-test` remains debug-only; no release dependency was introduced
- [ ] README, CHANGELOG or docs are updated when behaviour changes
- [ ] No tag, release or published artifact is modified by this PR
- [ ] No build output, secret or large binary is committed

## Risks and follow-ups

<!-- Known limitations, deferred work or anything a reviewer should watch. -->
