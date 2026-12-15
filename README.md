# My Onion Family

A free, minimal Android application for monitoring public Tor relays and their mutual families through Onionoo. Unofficial; not affiliated with the Tor Project.

## Build and test locally

Install JDK 17, Android SDK 35 and Gradle 8.11.1 (or use Android Studio with that Gradle version). Set the Android SDK path in local.properties or ANDROID_HOME.

```sh
gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

No GitHub Actions or hosted CI. APK: app/build/outputs/apk/debug/app-debug.apk.

## Scope

Search by nickname or complete fingerprint, select a public relay, optionally preview and import its mutual family, refresh or remove tracked relays. Families are imported as snapshots. Data is delayed and cached locally. Bridge support and advanced history are not implemented yet.

## License

GPL-3.0-only. See LICENSE. Dependencies retain their own licenses. See docs/PROJECT.md, PRIVACY.md and TRANSLATING.md.
