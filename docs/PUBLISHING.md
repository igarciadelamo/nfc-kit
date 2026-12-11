# Publishing

## Decision for 0.x: JitPack

The libraries stay on JitPack for the `0.x` series. A tag produces a JitPack
build, and the release workflow creates the GitHub Release with the AARs, the
sample APK and checksums. This keeps releases simple while the public API can
still change between minor versions.

The coordinates are:

```kotlin
implementation("com.github.igarciadelamo.nfc-kit:nfc-reader:<version>")
debugImplementation("com.github.igarciadelamo.nfc-kit:nfc-test:<version>")
```

A move to Maven Central is a `1.0.0` task, not a `0.x` task. It would need a
stable group ID, signing secrets and Sonatype publishing. Those secrets are
intentionally not present in this repository. See
[ROADMAP.md](ROADMAP.md#after-050).

## What a publication contains

Both library modules publish:

- the release AAR;
- a sources jar (`withSourcesJar()`);
- a Dokka Javadoc jar (`javadocJar`, classifier `javadoc`);
- Gradle module metadata;
- a POM with name, description, URL, license, developers, organization,
  `issueManagement` and SCM.

The HTML API reference is generated with Dokka and deployed to GitHub Pages by
the `API docs` workflow. The same source is available in IDE-friendly form from
the published sources jar.

## Release flow

1. Prepare `CHANGELOG.md`, `gradle.properties` and the README version.
2. Run the release checks locally.
3. Commit the preparation and push the `vX.Y.Z` tag.
4. The `release.yml` workflow validates that the tag matches `version`, runs
   the checks, builds the AARs and the sample debug APK, writes `SHA256SUMS`,
   and creates the GitHub Release from the changelog section.
5. JitPack builds the tag. Verify both POMs return HTTP 200 before announcing.
6. Optionally run the `API docs` workflow after enabling Pages.

The detailed checklist lives in [CONTRIBUTING.md](../CONTRIBUTING.md#release-process).

## Why not Maven Central now

- Central requires a permanent group ID and signing keys. JitPack derives
  coordinates from the repository, which is enough for `0.x`.
- The public API is still allowed to change between minor releases; a breaking
  coordinate migration is cheaper before `1.0` than after consumers depend on
  Central coordinates.
- The release workflow and artifact set are the same under either repository;
  moving later does not change the library code.

Central is still the plan for `1.0.0`: add signing, publish `javadoc` and
`sources`, and keep the POM metadata that is already in place.
