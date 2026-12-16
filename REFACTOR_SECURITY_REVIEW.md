# Refactor and security review — 2026-12-16

Base: `develop` at `d2cfb48650b243ce4db9e38f15a1b41df646b1ba`. Work is isolated on `refactor/security-hardening`; no merge into `develop` or `main`. Application version remains 0.3.0. No new feature, runtime dependency, backend, telemetry, advertising, palette or screen layout was introduced. Accessibility semantics and grammatical plural forms were corrected without a visual redesign.

## Findings and changes

Severity below describes the application-specific impact and prerequisites, not an upstream CVSS score.

| Finding | Severity | Targeted correction and evidence |
| --- | --- | --- |
| Watchlist reads were unbounded; private-file corruption or an excessively accumulated list could exhaust memory. Network/history/settings had byte limits but no shared nesting/token/strict-encoding guard. | Medium, availability | Shared bounded JSON reader: 4 MiB decoded bytes, depth 32, string token length 65,536, strict UTF-8. Watchlist writes also enforce 4 MiB before opening the atomic write. Regressions cover boundary sizes, nesting, malformed encoding, quoted delimiters and gzip expansion. Corrupt files remain preserved. |
| Technical text fields and persisted relay metadata were less thoroughly validated than network numeric fields. A malformed source could drive excessive text layout or inconsistent snapshots. | Medium, conditional on malformed source/local data | One `Relay.validate()` path checks identities, nicknames, nonnegative metrics, timestamps, version/flag/address lengths and collection sizes. Used by merging/storage and notification checkpoints. No raw fields or exception details are shown in user errors. |
| Cancelling a coroutine did not cancel its blocking OkHttp call; slow headers/body could retain resources and the history/coordinator mutex until timeout. | Medium, availability/energy | Suspending gateway with cancellable OkHttp callbacks, response ownership/closure in the callback and parsing off the UI thread. Cancellation calls `Call.cancel()`. Tests cancel both headers and body reads and verify dispatcher release; coordinator cancellation releases its lock without committing or notifying. |
| Older history responses did not advance the successful revalidation time, permitting redundant fetches whenever the cache was already expired. Identical watchlists were rewritten. | Low | Preserve the newer source and its provenance, persist the latest successful revalidation time, skip identical watchlist writes. Regression fixtures verify three endpoint calls across six consecutive loads and zero writes for twenty identical imports. |
| Summary calculation constructed timestamped points and an extra list of known values; overview recompositions calculated the same summary twice. | Low, performance | Aggregate directly over raw values, preserving missing bins, overflow handling and all formulas. Remember overview summaries, watchlist sorting and locale formatters. See measured results below. |
| Duplicate repository forwarding methods and redundant ViewModel node publication complicated responsibility for state. | Low, maintainability | Remove unused search/family forwarding and the secondary node-publication path; the coordinator's flow owns watchlist updates. Remove redundant imports and duplicated byte-reading loops. |
| Settings exposed separate unlabeled radio targets; switch labels and actions were separate accessibility nodes. English/Italian chart intervals lacked a singular form. | Low, accessibility/i18n | Associate row labels, selection/toggle state and actions; retain 48 dp control dimensions. Add plural resources including Italian `many`. Extend the resource guard to plural placeholders, duplicate keys and resource types. Instrumentation verifies labeled, focusable, checkable actions and state changes. |
| WorkManager contributed a foreground service and permission unused by this app. | Low, unnecessary surface | Remove only `SystemForegroundService` and `FOREGROUND_SERVICE` via manifest merger rules. Periodic scheduling, boot handling and constraints remain intact. A device test checks the actual merged manifest and guarded exported components. |
| Dependencies were version-pinned but lacked Gradle artifact verification. | Medium, supply-chain exposure | Pin SHA-256 for 477 resolved Maven components / 853 artifact and metadata files. Fresh official HTTPS downloads of all 75 runtime archives match local hashes. An isolated negative test with a modified AGP checksum fails before configuration completes. |

The JSON guard is deliberately not another JSON parser: Kotlinx Serialization still validates syntax and types. Bounds reject oversized/malformed data instead of resetting saved preferences or silently accepting partial snapshots. Metadata caps are 128 characters for version/address text, 64 flags of at most 64 characters, 16 addresses and 10,000 family fingerprints. These are defensive client limits, not claims about Onionoo protocol maxima.

## OWASP-oriented coverage

References: [OWASP MASVS](https://mas.owasp.org/MASVS/), [MASTG tests](https://mas.owasp.org/MASTG/tests/) and [MASTG Android storage guidance](https://mas.owasp.org/MASTG/0x05d-Testing-Data-Storage/). This is a scoped code/configuration review with local dynamic tests, **not MASVS certification or a complete penetration test**.

| MASVS area | Checks and observations |
| --- | --- |
| STORAGE / PRIVACY | Private no-backup watchlist, DataStore and history files; atomic writes; corruption preservation; explicit backup/device-transfer exclusions; no production response/search logging, analytics or crash-upload SDK. HTTP/history caches are bounded. Notifications remain private on the lock screen; Android/user settings control actual visibility. Clipboard writes require a user action. |
| NETWORK | Production endpoint remains direct HTTPS to Onionoo with platform certificate/hostname validation, no permissive trust manager, cleartext disabled, redirects disabled, 30-second call timeout and bounded decompressed bodies. Automatic connection retries are now disabled; user requests and subsequent periodic work remain available. Existing conditional HTTP caching/304 handling is tested. |
| PLATFORM | Launcher is the only exported app activity. Startup provider is unexported. Exported JobService requires `BIND_JOB_SERVICE`; diagnostic/profile receivers require `DUMP`. Notification intents are explicit, immutable and relay-specific; fingerprint selection must refer to a monitored relay. Runtime permission revocation and blocked channels suppress posting. No WebView, external storage or arbitrary URI processing. |
| CODE | Shared input validation, strict bounded parsing, cancellable networking, serialized mutations, failure preservation, throttling and regression tests. No application Java object deserialization or dynamic code loading found. Lint warnings are retained. |
| CRYPTO / AUTH | No accounts, credentials or application encryption protocol. SHA-1 is used only for Onionoo's required relay-lookup identity encoding, not as a password hash or integrity guarantee. TLS relies on Android. No additional authentication layer was invented. |
| RESILIENCE | Debug signing and package configuration inspected; no root detection, anti-debugging or obfuscation feature was introduced. Such measures are not evidence of security and would not protect a compromised device's private data here. |

WorkManager remains opt-in, unique periodic work with a minimum one-hour interval, network constraints, an execution-time Wi-Fi check and a persisted shared hourly throttle. There is no foreground service or rapid retry loop. Existing fresh-observation notification rules, first-refresh baseline and save-before-post deduplication are preserved. No battery-life improvement is claimed from these structural checks.

## Measurements

Same local Linux/JDK 17 environment and unchanged dependencies. APK baseline files were retained before changes. The isolated `SummaryBenchmarkTest` uses 300 warmups and seven batches of 100 operations, reporting the median per operation. Inputs contain 1,000 or 10,000 bins, every seventh bin missing, factor 2.5. Allocations use HotSpot thread-allocation counters; results are **JVM microbenchmarks**, not Android frame time, peak heap or energy measurements.

| Metric | Before | After |
| --- | ---: | ---: |
| Summary, 1,000 bins: median time | 119,100 ns | 32,052 ns |
| Summary, 1,000 bins: allocated bytes/op | 90,040 | 1,696 |
| Summary, 10,000 bins: median time | 286,843 ns | 60,429 ns |
| Summary, 10,000 bins: allocated bytes/op | 840,610 | 1,504 |
| Debug APK | 11,616,744 bytes | 11,616,748 bytes |
| Unsigned release APK | 8,169,549 bytes | 8,169,989 bytes |
| Runtime Maven artifacts | 75 | 75 |
| Foreground-service permission / component | Present / present | Removed / removed |
| JSON watchlist read limit | Unbounded | 4 MiB |

The 10,000-bin isolated probe is about 4.75 times faster and allocates about 99.8% fewer bytes. Warmup, CPU load and test order affect timings/JIT behavior; running the probe amid the full suite produced different timings. Do not extrapolate these figures to whole-app speed. The async HTTP regression observed dispatcher release in 38 ms/1 ms for cancelled headers/body in one run (other runs varied); the old path could wait for the remaining configured call timeout, but an equivalent before-time measurement was not performed. Request/write counts above are regression-fixture observations after the change, not a long-term traffic or battery study.

## Verification results

All execution was local, using JDK 17, Gradle 8.11.1, AGP 8.9.2, Kotlin 2.1.20, SDK 35 and an Android 17/API 37 x86_64 emulator. Robolectric tests also cover API 26 and 35.

| Check | Result |
| --- | --- |
| Full JVM suite with both opt-ins enabled | 85 passed, no failures/skips; includes the live-service check and one benchmark probe |
| Android instrumentation | 11 passed, no failures/skips; manifest, worker, persistence, gestures, settings, chart interactions and accessibility-state checks |
| Debug and release builds | PASS, version 0.3.0 / code 3 |
| Android Lint | 0 errors; 28 debug / 19 release warnings, all existing target API or newer dependency/plugin version notices |
| UI resource guard | PASS for EN/IT names, types, plural forms and placeholders; no nonempty UI literals |
| Checksum negative test | PASS: intentionally wrong AGP SHA-256 rejected in an isolated temporary project |
| Translation negative test | PASS: intentionally mismatched Italian `many` placeholder rejected in an isolated temporary project |
| APK checks | Debug v2 signature valid; debug/release 16 KiB zip alignment valid; bundled license inventory equals source |

Tests were rerun after significant changes. Intermediate failures included adapting Java assertion callbacks to suspend calls, nullable PackageManager arrays in the new test, platform-specific accessibility-node representation, and the Italian plural category caught by Lint. These were corrected; checks were not deleted or warnings suppressed. Existing gestures, source timestamps, missing-data behavior, themes and large-text navigation remain covered.

The production Kotlin client successfully fetched real Onionoo `/details`, `/bandwidth`, `/weights` and `/uptime`; the verified historical source publication was `2026-12-16 10:00:00`, with 4 bandwidth, 10 weight/probability and 2 uptime series. Unknown fields, malformed/truncated responses, missing relays and old-response preservation are also tested locally with MockWebServer.

The eight sampled foreground/background palette pairs have contrast ratios of 5.22–16.35:1 in light mode and 7.69–14.16:1 in dark mode. This is a mathematical check of declared colors, not exhaustive rendered-pixel coverage. Gesture alternatives, large text and labels/states are exercised through Android's accessibility APIs. TalkBack itself was not installed on this emulator; a complete spoken-focus walkthrough remains unverified.

Reproduce the full suite:

```sh
ONIONOO_LIVE_TEST=1 HARDENING_BENCHMARK=1 ./gradlew \
  :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest \
  :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
```

Run the isolated performance probe with `HARDENING_BENCHMARK=1 ./gradlew :app:testDebugUnitTest --tests org.myonionfamily.SummaryBenchmarkTest`. Normal test runs intentionally skip the live-service and benchmark opt-ins. Reports are under `app/build/reports/`; raw local evidence for this review was retained in `/tmp/my-onion-hardening/` (not durable repository content).

## Dependencies, licenses and residual risks

- The runtime inventory and licenses remain unchanged: Apache-2.0 Maven components and the embedded MPL-2.0 Public Suffix List, with existing GPL-3.0-only application licensing/notices preserved. See [third-party inventory](third_party/README.md). WorkManager/DataStore and their transitive libraries remain necessary for existing features; no chart, analytics or proprietary library was added.
- OSV returned no known advisory for the 75 runtime coordinates. The wider resolved build/test/metadata set matched **54 advisory IDs across 19 coordinates**, of which 16 coordinates/53 IDs occur in the explicitly inspected selected build-plugin or JVM-test classpaths. Full scoped evidence and upstream severity labels are in [BUILD_ADVISORIES.md](docs/BUILD_ADVISORIES.md). This is not a clean-toolchain result.
- Kotlin Gradle Plugin has a known unsafe build-cache-deserialization advisory; Netty, Protobuf, JDOM, Guava, Commons Compress, jose4j and Bouncy Castle also have tool/test-scope findings. A coordinated toolchain upgrade remains outstanding. Avoid untrusted projects, shared writable caches and unaudited build inputs. Forced transitive overrides were not substituted for compatibility testing. See the advisory document for exact versions and prerequisites.
- OSS Trust returned HTTP 404 and supplied no repository evidence. Published Maven POMs, fresh runtime archive downloads and direct OSV queries were used instead. No vulnerability absence or legal certification is claimed.
- Checksum bootstrap trusts the reviewed baseline, not a publisher signature. Plugin/test artifacts were not all independently re-downloaded. Windows/macOS-specific artifacts and Robolectric downloads outside Gradle may need separate verification. Missing/new hashes should fail closed until reviewed; do not disable verification or blindly accept replacement hashes. Follow [Gradle's dependency-verification guidance](https://docs.gradle.org/current/userguide/dependency_verification.html).
- Physical-device behavior, prolonged Doze/OEM scheduling, battery drain, 16 KiB runtime execution, exhaustive TalkBack, TLS interception/fuzzing and build-tool exploit reachability were not tested. Static alignment is not a runtime-device certification. Debug APK is for testing; release APK remains unsigned.
- Onionoo is delayed and can omit observations. Direct HTTPS is not Tor transport; requests can reveal monitored relay interest to the service. Private app storage is not separately encrypted against an unlocked/compromised device. At-most-once alert checkpointing can lose a notification if the process dies after saving but before posting. Android may defer background work or block notifications.

## Final artifacts

Debug APK: `app/build/outputs/apk/debug/app-debug.apk` — SHA-256:

```text
cece4b5c142afb58b50f188b795339ed56c18a05380ed3c28b47af75c65f2369
```

Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` — SHA-256:

```text
95663418abdd1da592266fadcbe91bc85666611adcdbeb42562b3c1d2771a5d8
```

APK/build outputs are not committed. Changes are delivered on the dedicated review branch only; merging requires a separate review decision.
