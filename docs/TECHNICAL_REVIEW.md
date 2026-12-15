# Local technical review — 2026-12-15

Reviewed `develop` against `docs/PROJECT.md`, starting at `6c2a4e1`. Implementation and test changes are in `a75a8f3`. All builds, static checks and tests ran locally; no GitHub Actions or other hosted CI was used.

## Findings and changes

- **Identity and duplicates:** merging and loading previously trusted exact fingerprint spelling. Normalize and validate identities at storage/merge boundaries, deduplicate legacy data, and retain the newest timestamp when a family or relay is imported again.
- **Onionoo integrity:** reject malformed identities/timestamps, unsupported protocol versions, skipped/truncated lookup results and unrelated lookup identities. Previously a partial refresh could clear valid metrics. Preserve the entire saved snapshot on any failed batch, and prevent older cached responses from replacing newer data. A relay absent from a successful complete response remains explicitly unknown, never inferred offline from an error.
- **Families and privacy:** retain public-relay-only requests, binary SHA-1 fingerprint lookups, confirmed-relay family previews and snapshot imports. Validate the family seed and completeness. Remove the unused `effective_family` payload/model field; the `family` endpoint already selects the mutual family. Keep HTTPS, redirect rejection, HTTP conditional caching, a 30-second call deadline and a 4 MiB decoded response limit.
- **Persistence and errors:** introduce a small repository that publishes changes only after storage succeeds. Validate loaded JSON, preserve corrupt files, block writes after failed initialization and allow retry. Distinguish storage-write failures from network failures. Close the HTTP cache and cancel calls when the ViewModel is cleared.
- **UI and localization:** keep all UI labels in resources, translate the Italian consensus-weight label, use the Android configuration locale for numbers/dates, and mark source data older than 24 hours. Add a strict UI-package literal guard and English/Italian key/placeholder validation to lint/check. No hardcoded user-facing labels were found in the reviewed UI; protocol flags and relay identities remain data.
- **Packaging and privacy:** add the missing application icon, explicit backup/device-transfer exclusions, complete license assets and initial F-Droid metadata. Ignore Kotlin build caches. No new runtime dependency or proprietary SDK was added.
- **Licenses and dependency hygiene:** inspect the 61 resolved runtime artifacts and their Maven POMs, including Guava's parent POM and notices embedded in archives. Runtime libraries declare Apache-2.0; OkHttp also contains MPL-2.0 Public Suffix List data. Preserve its notice and provide both license texts and source references. JUnit's EPL-1.0 and other test-tool licenses are kept outside the production APK. See [the complete inventory](../third_party/README.md).

## Verification results

Environment: JDK 17, Gradle 8.11.1 (wrapper JAR and distribution checksums verified), Android SDK/build tools 35.0.0, Kotlin 2.1.20, AGP 8.9.2.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease \
  :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
```

| Check | Result |
| --- | --- |
| Debug and release compilation | PASS; both APKs generated |
| JVM tests | 35 passed, 0 failures/errors; MockWebServer plus AtomicFile tests on Robolectric API 26 and 35 |
| Device tests | 2 passed on local x86_64 Android 17 / API 37 emulator: accessible add/search/error/cancel flow and persistent storage round-trip |
| Android Lint debug | 0 errors, 22 warnings |
| Android Lint release | 0 errors, 15 warnings |
| UI resource guard | PASS; deliberate hardcoded-text and missing-translation probes correctly failed, then were removed |
| APK inspection | Debug v2 signature verified; release unsigned as intended; release non-debuggable; cleartext and backups disabled; license assets and original OkHttp notice present |
| Native compatibility | APK zip alignment passes 16 KiB check; arm64-v8a and x86_64 ELF LOAD segments are aligned to 0x4000 |
| Dependency advisory lookup | Local script queried OSV for the 61 exact runtime versions: no known advisories returned on the review date |
| Source hygiene | `git diff --check` passes; no hosted CI, credentials or generated APKs committed |

Tests cover hashing, invalid input, bounded nickname searches, optional/unknown fields, canonical identity, family imports, empty responses, invalid JSON/protocol/timestamps, HTTP failures/redirects, response size limits, truncated/skipped responses, conditional HTTP 304 caching, 50-relay batching, stale snapshots, failed loads/saves, corrupt JSON, interrupted atomic writes, legacy backup recovery and duplicate persistence across restarts. Tests were repeated after substantive changes.

The initial emulator attempt exposed an Espresso dependency incompatibility with Android 17's removed hidden InputManager API. The final smoke tests use public Android accessibility APIs and require no Espresso/Compose-test dependency.

Local outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk`
- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `app/build/reports/lint-results-debug.html` and `lint-results-release.html`

## Remaining limits

Lint warnings concern newer dependency/plugin versions and target API 35; no warnings are suppressed. Broad toolchain upgrades were not needed to fix the MVP and remain a separate compatibility exercise. Release signing, an immutable release tag/F-Droid build recipe, and wider physical-device/UI testing are still required before distribution. The current emulator uses 4 KiB pages: 16 KiB compatibility was checked statically, not on a 16 KiB device. Reproducible byte-for-byte release builds have not been established.

Onionoo integration was checked locally against protocol fixtures and the official contract, without live service requests from tests. The advisory lookup covers runtime versions, not every build/test tool or unknown vulnerability. License compatibility relies on published licenses and retained notices; distributors still need to provide corresponding source for their exact release. Direct HTTPS requests reveal connection metadata to Onionoo and are not an anonymity guarantee.

References: [Onionoo protocol](https://metrics.torproject.org/onionoo.html), [AGP 8.9 compatibility](https://developer.android.com/build/releases/agp-8-9-0-release-notes), [Apache/GPLv3 compatibility](https://apache.org/licenses/GPL-compatibility.html), [MPL/GPL larger works](https://www.mozilla.org/en-US/MPL/2.0/FAQ/#q14).
