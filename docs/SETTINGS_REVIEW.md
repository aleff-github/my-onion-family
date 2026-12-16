# Version 0.3.0 review — 2026-12-16

Based on develop `a240e5e`. All builds and tests ran locally; no GitHub Actions or hosted CI. Existing relay/family operations, historical charts and accessible gesture alternatives remain covered by regression tests.

## Changes and findings

- Added the home settings gear and five translated Material 3 sections: appearance, monitoring, notifications, personalization and information. Theme, English/Italian/system language, aliases, ordering and haptics persist locally in typed JSON DataStore. License texts and privacy information are available offline.
- Added opt-in WorkManager monitoring with configurable intervals, unmetered Wi-Fi policy and a shared persisted hourly throttle. A single coordinator serializes UI/worker watchlist writes. Automatic updates and notifications default to off.
- Notifications compare newer, fresh, explicit observations and checkpoint before posting. Network/storage failures, missing fields, first observations and repeated source timestamps cannot generate change alerts. Missing flags now remain unknown instead of becoming an empty set. Source times appear in notification details.
- Tests exposed and fixed a mixed Int/Long comparator crash when sorting unknown weights, and a missing activity-result registry after changing the language context. EN/IT resource and placeholder checks pass. Both translations remain packaged without Play Core.
- Added transport/storage extension boundaries for future Orbot, import/export and cache management, without nonfunctional controls. Updated privacy, specifications and [settings behavior](SETTINGS.md).
- Added WorkManager 2.10.1 and DataStore Core 1.1.7. The [runtime inventory](../third_party/README.md) covers 75 unique Maven artifacts and bundled notices. Published runtime POMs declare Apache-2.0; OkHttp's embedded Public Suffix List retains MPL-2.0. No proprietary SDK, telemetry or advertising was added. The local OSV query returned no known advisories for the exact versions on 2026-12-15; this is not a security guarantee. OSS Trust returned HTTP 404, so direct Maven/OSV evidence was used.

## Verification

Environment: JDK 17, Gradle 8.11.1, AGP 8.9.2, Kotlin 2.1.20, SDK 35; local Android 17/API 37 x86_64 emulator. Robolectric checks also cover API 26 and 35.

| Check | Result |
| --- | --- |
| Debug and unsigned release builds | PASS, version 0.3.0 / code 3 |
| JVM tests, live Onionoo enabled | 74 passed; no failures or skips |
| Android instrumentation | 10 passed; settings persistence, aliases, privacy/license navigation, disabled worker, existing relay gestures/charts and storage checks |
| Additional visual settings run | 2 passed; light English and dark Italian screenshots inspected |
| Android Lint | 0 errors; 28 debug / 19 release warnings, all target API or newer dependency/plugin versions |
| UI resource guard | PASS; matching EN/IT keys and placeholders |
| APK inspection | Debug v2 signature and 16 KiB zip alignment pass; backup/cleartext disabled; five license assets bundled, inventory matches source |
| Native libraries | ARM64/x86_64 ELF LOAD alignment at least 16 KiB, including DataStore's shared counter |

Tests were repeated after significant fixes. Final command:

```sh
ONIONOO_LIVE_TEST=1 ./gradlew :app:assembleDebug :app:assembleRelease \
  :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
```

The production client successfully fetched real relay details plus bandwidth (4 series), weights (10) and uptime (2); historical source publication was `2026-12-16 05:00:00`. Build/lint were repeated after the final license inventory edit.

Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (11,616,744 bytes). SHA-256:

```text
89c2ee5646ccdb1348158368fa8a574102f997cbe18fb9597126fbbc07285703
```

Unsigned release: `app/build/outputs/apk/release/app-release-unsigned.apk`. Local test/lint reports are under `app/build/reports/`; settings screenshots are under `app/build/outputs/ui-review-030/`. Build outputs are not committed.

## Remaining limits

Android may delay periodic work; Onionoo is delayed and incomplete, so this is not real-time alerting. Saving before posting suppresses replay after a crash but can lose an alert if the process dies between those steps. Notification delivery also depends on Android permission/channel settings. Real prolonged Doze/OEM behavior, physical devices, 16 KiB runtime execution and exhaustive TalkBack testing have not been verified.

Target SDK/toolchain upgrades and release signing/store submission remain distribution work; lint warnings are retained. The app still connects directly to Onionoo over HTTPS. Orbot, import/export and cache controls remain future features.
