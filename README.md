# My Onion Family

A free, minimal Android application for monitoring public Tor relays and their mutual families through Onionoo. Unofficial; not affiliated with the Tor Project.

## Build and test locally

Install JDK 17, Android SDK 35 and Android Studio if desired. The bundled Gradle wrapper pins 8.11.1. Set the Android SDK path in local.properties or ANDROID_HOME.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

No GitHub Actions or hosted CI. APK: app/build/outputs/apk/debug/app-debug.apk.

## Scope

Search by nickname or complete fingerprint, select a public relay, optionally preview and import its mutual family, refresh or remove tracked relays. Families are imported as snapshots. Data is delayed and cached locally. Bridge support and advanced history are not implemented yet.

## License

GPL-3.0-only. See LICENSE. Dependencies retain their own licenses. See docs/PROJECT.md, PRIVACY.md and TRANSLATING.md.

On Windows use `gradlew.bat` instead. Gradle wrapper files are unmodified upstream Apache-2.0 components from https://github.com/gradle/gradle/tree/v8.11.1; the distribution checksum is pinned. Before executing, verify the wrapper JAR against https://gradle.org/release-checksums/ (SHA-256: `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046`).
