# My Onion Family

A free, minimal Android application for monitoring public Tor relays and their mutual families through Onionoo. Unofficial; not affiliated with the Tor Project.

## Public beta

[Download 0.3.1-beta.1](https://github.com/aleff-github/my-onion-family/releases/tag/v0.3.1-beta.1) for Android 8.0 or newer. This is a testing release, not yet listed in the official F-Droid catalog. Read the [beta testing guide](docs/BETA_TESTING.md) and [privacy policy](PRIVACY.md) before installing.

The release is built and tested locally and signed with the project's release certificate. `main` contains the complete beta project, including source, tests, documentation and F-Droid metadata. The immutable tag `v0.3.1-beta.1` identifies the exact source used for the published APK. See [publication and signing](docs/PUBLISHING.md) for reproduction instructions and known limitations, and the [publication review](docs/PUBLICATION_REVIEW.md) for the recorded test results.

Use `main` as the project's canonical branch. Future changes can use short-lived branches reviewed into `main`; published versions are identified by tags. The earlier `develop`, `refactor/security-hardening` and `release/fdroid` branches are retained as historical references and are not separate versions to combine. Review reports describe the repository state at the time of each review.

## Build and test locally

Install JDK 17, Android SDK 35 and Android Studio if desired. The bundled Gradle wrapper pins 8.11.1. Set the Android SDK path in local.properties or ANDROID_HOME.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

No GitHub Actions or hosted CI. APK: app/build/outputs/apk/debug/app-debug.apk.

For all variants and the unsigned release APK:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug :app:lintRelease
```

Release output: `app/build/outputs/apk/release/app-release-unsigned.apk`. Distribution requires your own signing key; never commit it. The debug APK is signed with the local Android debug key.

With a local Android device/emulator connected, run `./gradlew :app:connectedDebugAndroidTest`. The device tests cover add/family dialogs, light/dark presentation, relay navigation, chart scrubbing, card swipes and pull-to-refresh using public Android accessibility APIs and temporary test storage; they do not call Onionoo. JVM tests use MockWebServer and Robolectric (API 26 and 35). Dependencies and the Robolectric Android runtimes are downloaded on the first run; test execution stays local.

`lint` also runs `verifyUiResources`: this project deliberately forbids nonempty Kotlin string literals in the small `ui` package and checks translation keys/placeholders. Protocol identifiers and network configuration belong in the data/model packages. Android Lint continues to check XML text and translation correctness. No network service performs these checks.

## Scope

Search by nickname or complete fingerprint, select a public relay, optionally preview and import its mutual family, refresh or remove tracked relays. Families are imported as snapshots. Data is delayed and cached locally. Bridge support is not implemented. Version 0.2.0 adds a compact watchlist overview, relay sections and native interactive historical charts for bandwidth, uptime, consensus weight and selection probabilities. See [statistics, gestures, formulas and caching](docs/STATISTICS.md). Version 0.3.0 adds [settings, optional background updates, notifications and local aliases](docs/SETTINGS.md). Automatic updates and notifications are off by default; all preferences remain local.

Fingerprints are normalized before storage and merging. Failed or incomplete refreshes preserve the entire saved snapshot; a relay absent from a successful complete response becomes unknown. Older responses cannot replace newer saved data. Source data older than 24 hours (or without a timestamp) is visibly marked. Corrupt local storage is preserved and blocks writes; Retry attempts to load it again without resetting it.

`metadata/org.myonionfamily.yml` contains the candidate F-Droid recipe; `fastlane/metadata/android` contains English/Italian descriptions, icons, screenshots and changelogs. The recipe is preparation for a later submission, not evidence of F-Droid acceptance. Automatic F-Droid updates remain disabled during beta testing.

Local results for version 0.3.0: [settings and monitoring review](docs/SETTINGS_REVIEW.md). Earlier version 0.2.0: [historical monitoring review](docs/MONITORING_REVIEW.md).

The dedicated [refactor/security review](REFACTOR_SECURITY_REVIEW.md) documents hardening, measurements, local verification and remaining toolchain advisories. Gradle verifies resolved dependency and metadata SHA-256 checksums against `gradle/verification-metadata.xml`; review new or changed hashes against their upstream source before updating that file. Do not disable verification to bypass a mismatch. The current pins cover the locally resolved Linux build; another platform may require reviewed platform-specific artifacts.

## License

GPL-3.0-only. See LICENSE. Dependencies retain their own licenses; the runtime inventory and bundled notices are in [third_party/README.md](third_party/README.md) and are packaged in APK assets. See docs/PROJECT.md, PRIVACY.md and TRANSLATING.md.

On Windows use `gradlew.bat` instead. Gradle wrapper files are unmodified upstream Apache-2.0 components from https://github.com/gradle/gradle/tree/v8.11.1; the distribution checksum is pinned. Before executing, verify the wrapper JAR against https://gradle.org/release-checksums/ (SHA-256: `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046`).
