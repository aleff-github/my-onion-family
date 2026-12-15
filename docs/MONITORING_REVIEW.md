# Monitoring evolution review — 2026-12-15

Scope: version 0.2.0 (version code 2), based on develop `6ce282d`. The validated watchlist, search, family preview/import, deduplication and atomic persistence remain in place. No main merge or hosted CI.

## Findings and changes

- The previous version had no historical monitoring or dedicated relay screen. Added validated Onionoo bandwidth/weights/uptime integration, optional detail metadata, a bounded persistent cache and localized native Canvas charts. No runtime dependency was added or upgraded; the existing GPLv3-compatible license inventory remains applicable.
- Added watchlist totals, compact cards with disambiguating fingerprint prefixes, statistics buttons, swipe actions, pull-to-refresh, light haptics, relay tabs and separate header navigation. Every gesture retains a button/slider alternative. Long tab labels scroll instead of breaking mid-word. Existing add/family dialogs and confirmation-before-removal behavior are preserved.
- Addressed history edge cases: zero factor is valid; null bins stay missing; timestamp/count/factor/identity errors are rejected; traffic is estimated only over observed intervals; numeric overflow is unavailable; stale and partial responses preserve usable cached data. Empty effective families are distinguished from unavailable family metadata.
- All added interface, chart and accessibility text has English/Italian resources. Private caches, HTTPS, disabled backup/cleartext, no analytics/ads and explicit clipboard use are retained. Formulas, data provenance, cache behavior and privacy implications are documented in [STATISTICS.md](STATISTICS.md) and [PRIVACY.md](../PRIVACY.md).

## Local verification

Environment: JDK 17, Gradle 8.11.1, AGP 8.9.2, Kotlin 2.1.20, SDK 35; local API 37 x86_64 emulator. Storage tests also run on Robolectric API 26 and 35.

| Check | Result |
| --- | --- |
| Debug and release APK builds | PASS, version 0.2.0 |
| JVM suite with live Onionoo check enabled | 58 passed, no failures or skips |
| Android instrumentation | 7 passed, including card swipes, pull refresh, tab/header separation, chart scrubbing, missing samples, copying, light/dark themes and Italian at 160% font configuration |
| Android Lint | 0 errors; 19 debug / 13 release warnings, exclusively target API and newer dependency/plugin versions |
| UI literal and translation guard | PASS; no hardcoded UI text or missing EN/IT keys/placeholders |
| APK checks | Debug v2 signature and 16 KiB zip alignment pass; version 0.2.0; backup and cleartext disabled; license assets included |
| Runtime dependency changes | None; no chart, telemetry or proprietary library |

Tests were repeated after substantive changes. UI automation was corrected to wait for page animations, scroll to offscreen details and stay outside Android's system-back edge when testing chart drags. Visual screenshots were inspected locally. The opt-in real-service test validated the production Kotlin client, not only fixtures:

```text
LIVE bandwidth: 2026-12-15 17:00:00, 4 series validated
LIVE weights: 2026-12-15 17:00:00, 10 series validated
LIVE uptime: 2026-12-15 17:00:00, 2 series validated
```

Outputs: `app/build/outputs/apk/debug/app-debug.apk`, `app/build/outputs/apk/release/app-release-unsigned.apk`; Gradle test/lint reports under `app/build/reports/`. Debug APK SHA-256:

```text
38617f37245042a1347f3d7578b84c30d466ab3cb94cd9eccbb64a32f135245d
```

## Remaining limits

Onionoo supplies delayed, sometimes incomplete histories; not every relay has every period. Missing ranges are explicitly unavailable. Probabilities, observed capacity and integrated traffic are estimates. The cache stores returned historical windows rather than building an unlimited archive.

Target SDK/toolchain upgrades, release signing/F-Droid submission and broader physical-device testing remain separate distribution work. Existing lint version warnings are not suppressed. Tests use an API 37 emulator with 4 KiB pages; physical/16 KiB runtime validation and exhaustive TalkBack testing have not been performed. Direct HTTPS to Onionoo is not anonymous transport. See the [earlier technical audit](TECHNICAL_REVIEW.md) for the unchanged dependency/license inventory and distribution limitations.
