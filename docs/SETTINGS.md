# Settings and monitoring — version 0.3.0

The home toolbar's gear opens Appearance, Monitoring, Notifications, Personalization and About. Every visible control is implemented. Orbot, node transfer and cache administration have no placeholder controls.

## Preferences

| Setting | Default | Behavior |
| --- | --- | --- |
| Theme | System | System, light or dark; also updates system-bar contrast. |
| Language | System | System, English or Italian; changes immediately and survives restart. Both translations are bundled, including notifications and accessibility descriptions. |
| Refresh on opening | Off | Checks on returning to the foreground, subject to the shared hourly throttle and automatic-network policy. |
| Background updates | Off | One unique periodic WorkManager job. Disabling cancels it; the worker independently checks the persisted preference before doing work. |
| Interval | 6 hours | 1, 3, 6, 12 or 24 hours. Initial background execution is deferred at least one hour. |
| Only unmetered Wi-Fi | On | Automatic updates require an unmetered connection and a Wi-Fi transport check. Metered Wi-Fi, Ethernet and cellular do not pass that check. Manual refresh remains available on any network. |
| Change alerts | All off | Independent offline, online, Tor-version recommendation, flags and weight-decrease choices. Android permission and channel settings are also required. |
| Significant weight decrease | 25% | Choose 10%, 25% or 50%. |
| Relay order | Added order | Added order, name/alias, running status, or descending consensus weight. Unknown weights sort last. |
| Haptic feedback | On | Controls the app's light refresh/navigation gesture feedback. Android separately controls notification-channel behavior. |
| Local aliases | None | Up to 40 characters, stored by canonical fingerprint; an empty alias restores the nickname. Original Onionoo nicknames and fingerprints remain available. |

Aliases, ordering and appearance never modify the relay identity or remote Onionoo data. Removing a relay may retain its local alias for a later re-add, as well as disposable HTTP/history cache. Clearing Android app data removes all local preferences and snapshots.

About shows the app version, original GPLv3 and dependency license texts, privacy information and links to the repository, bug-report form and translation guide. External links open in the user's browser; the app does not submit reports automatically.

## Scheduling and freshness

Only the existing `/details` relay refresh runs automatically. Historical charts continue to load on demand and reuse their cache. No continuous foreground service, exact alarm, proprietary push backend or Google Play services dependency is used.

WorkManager controls actual execution. Doze, battery restrictions, network constraints, force-stop and manufacturer policy can delay or skip work. The chosen frequency is an approximate opportunity, not a delivery guarantee. Enabling background work uses unique periodic work with UPDATE policy; changing preferences does not accumulate jobs. The worker reads settings again at execution time.

Foreground automatic checks and scheduled checks share a persisted last-attempt timestamp and a mutex. Automatic requests occur at most once per hour, including after failed attempts; a backwards wall-clock change permits a new check. An empty watchlist causes no request. Manual refresh can be requested explicitly and also advances the automatic throttle. OkHttp's conditional HTTP cache remains in use. Work failures wait for the next periodic opportunity rather than rapidly retrying Onionoo.

Settings show the last attempt, last successful refresh and failure status. A successful request is not proof of fresh source data: cards and charts retain their source timestamps and stale indicators. These choices respect [Onionoo's caching contract](https://metrics.torproject.org/onionoo.html) and [Android's periodic-work constraints](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).

## Notification rules

All comparisons use confirmed relay snapshots, not connectivity state:

- The first successful monitoring refresh establishes a baseline without alerting.
- Both old and new observations must be at most 24 hours old, and the new source timestamp must be strictly newer. Future timestamps beyond a ten-minute clock-skew tolerance are ignored for alerts.
- Offline requires explicit `true → false`; online requires `false → true`.
- A version warning requires `recommended_version: true → false`.
- Flags must be present in both observations; compare sets, ignoring order. Missing flags remain nullable rather than masquerading as an empty set.
- Weight alerts require both weights, a positive baseline, and `100 × (old − new) / old ≥ threshold`. There is no percentage from a zero or unknown baseline.
- Missing relays, incomplete responses, HTTP errors, malformed data and storage failures do not imply offline status and do not produce change alerts. Old cache cannot overwrite newer relay data.

Only enabled kinds are delivered. The baseline advances on successful refreshes even if alerts or Android notification permission are disabled, so enabling notifications does not replay past incidents. Disabling an alert while a request is running is checked again before posting.

Changes for one relay are combined into one notification, with its local alias/nickname, fingerprint prefix and source timestamp. A stable per-relay notification slot replaces the previous entry and avoids repeated sounds while it remains displayed. Tapping opens that monitored relay. Notifications request private lock-screen visibility; final visibility and delivery are controlled by Android. Permission is requested in response to an alert/permission action, not at app launch. Denial or a blocked channel leaves the preference visible with an explanation and a link to Android settings. See [Android's notification permission contract](https://developer.android.com/develop/ui/compose/notifications/notification-permission).

The checkpoint is saved **before** posting to Android. This gives at-most-once processing of a source snapshot across retries/process restarts. A process death between checkpoint and posting may lose that alert; there is no claim of exactly-once delivery. Subsequent genuine transitions can still notify. Network outages can hide intermediate transitions; the app cannot reconstruct unobserved events.

## Storage and architecture

`OnionApplication.AppServices` owns one HTTP client/cache, one instance of each DataStore and a shared `MonitorCoordinator`. UI and WorkManager use the same serialized coordinator for watchlist changes and refreshes, preventing a background result from resurrecting a removed relay or losing a concurrent add. Watchlist storage remains the validated atomic JSON implementation.

Typed DataStore Core 1.1.7 persists JSON `AppPreferences` and `MonitorLedger` in private no-backup storage, using the existing Kotlinx Serialization dependency. It provides atomic updates and concurrent-write handling without Preferences protobuf, RxJava or a second app database. WorkManager 2.10.1 has its own Room/SQLite scheduling database. The resolved license inventory is in [third_party/README.md](../third_party/README.md).

Settings/checkpoint reads are bounded at 4 MiB. Corrupt preferences are preserved and reported rather than silently reset. Automatic work cannot proceed without readable settings/checkpoint data. Failed preference writes leave the previous displayed persisted value. Relay-list write failures preserve the previous watchlist; failed alert checkpoint writes prevent posting. A relay removal that was already saved remains successful even if auxiliary checkpoint cleanup fails; the checkpoint error is reported separately.

Extension boundaries, without speculative UI or dormant implementations:

- `RelayGateway` separates relay operations from transport; `AppServices` centralizes client creation. Future Orbot routing can extend this boundary with explicit proxy/privacy policy and tests.
- `RelayStorage`, canonical fingerprint merging and the coordinator provide the integration boundary for a future validated import/export format. Such transfers must use the same serialized mutation path.
- `HistoryStorage`, `HistoryRepository` and the separate HTTP cache remain the boundary for future cache administration. Any future clearing operation must coordinate with active reads/writes and leave the watchlist intact.

The current app still contacts Onionoo directly over HTTPS. Nothing in this architecture enables Tor transport, import/export or cache-management controls today.

## Local checks

```sh
./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest \
  :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
```

Tests cover preference persistence and concurrent updates, corruption preservation, notification transitions and suppression, deduplication across restart, coalesced refreshes/removal, WorkManager uniqueness/constraints/cancellation, localized notifications/channel blocking and settings UI persistence. Instrumentation exercises a disabled real worker without any Onionoo request. The existing opt-in live Onionoo test is documented in [STATISTICS.md](STATISTICS.md). All execution is local; no GitHub Actions or hosted CI.
