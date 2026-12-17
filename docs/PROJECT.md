# My Onion Family — software development plan

Free Android application for monitoring Tor relays and families using the public Onionoo API. License: GPL-3.0-only. No accounts, analytics, ads or proprietary backend.

## Validated foundation
- Main screen listing monitored nodes; add node or family, remove node, refresh and view details.
- Search by nickname or fingerprint; confirm ambiguous results. Import effective family as a snapshot, deduplicate by fingerprint. Removal is local only.
- Display running/not running/unknown, flags, consensus weight, version and source timestamp. Preserve cached data on network failure; never infer offline from a failed request.
- Kotlin, Jetpack Compose, Material 3, ViewModel, repository, OkHttp, Kotlinx Serialization and atomic JSON storage. Use HTTPS, HTTP caching and bounded requests. Initial MVP supports public relays only; hash full fingerprints before lookup, and send public fingerprints for family requests only after a relay is identified. Bridge support requires dedicated privacy tests.
- All user-facing text, errors, accessibility labels and plurals in Android resources. English default, Italian translation; locale-aware formatting. No hardcoded UI strings.

## Layout
`app/src/main/java/org/myonionfamily/{ui,data/remote,data/local,model}`; `app/src/main/res/{values,values-it}`; unit and instrumentation tests; Gradle version catalog; local tests; F-Droid metadata.

## Free software requirements
Full GPLv3 license, SPDX headers, compatible dependencies, pinned versions, contribution and translation guides, privacy and security documentation. No proprietary SDKs. Reproducible builds where feasible.

## Acceptance criteria
- Add and remove nodes; persistence across restarts; family import without duplicates.
- Handle empty results, malformed responses, HTTP errors and stale data.
- Android lint rejects hardcoded UI text; English and Italian resources complete.
- Unit tests for parsing, identity and family import; build and lint locally. No GitHub Actions or other hosted CI.

## Roadmap
1. Bootstrap Android project and localization.
2. Implement Onionoo client, local storage and minimal UI.
3. Test, document and package MVP.
4. Historical monitoring in 0.2.0: summary, compact identifiable cards, accessible gestures, relay tabs, native Canvas charts, bounded persistent history cache and explicit data quality. See [STATISTICS.md](STATISTICS.md) for formulas and contract.
5. Version 0.3.0 adds persisted settings, Android-managed background monitoring, confirmed-change notifications and local aliases. See [SETTINGS.md](SETTINGS.md).
6. Orbot, node import/export and cache administration remain future work behind the documented transport/storage boundaries.

API reference: https://metrics.torproject.org/onionoo.html

## Historical monitoring acceptance criteria
- Preserve the validated search, family preview/import, deduplication and persistence behavior.
- Support Overview/Statistics/Information, independent relay-header navigation, card actions and pull-to-refresh with accessible buttons.
- Decode bandwidth/weights/uptime histories for available month, six-month, year and five-year ranges; preserve nulls, never fabricate missing observations.
- Document aggregate formulas and distinguish unavailable, old, observed and estimated values.
- Complete English/Italian resources and light/dark themes, without additional runtime dependencies.
- Build, lint, test gestures and real Onionoo integration locally; publish reviewed changes to main and identify releases with immutable tags.

## Settings and monitoring acceptance criteria (0.3.0)
- Home toolbar gear; Appearance, Monitoring, Notifications, Personalization and About categories.
- Persist theme, language, automatic-refresh policy, interval, unmetered Wi-Fi choice, alert kinds/threshold, aliases, order and haptics locally with typed DataStore.
- Use one unique WorkManager job, a shared hourly automatic throttle and a serialized foreground/background mutation path.
- Compare fresh, strictly newer confirmed observations; persist checkpoints before posting; never infer offline from connection failures or absent data.
- Expose actual app/license/privacy/contribution information, keep EN/IT resources complete, and show no unfinished feature controls.
- Recheck dependency licenses, run all verification locally and publish reviewed changes to main.
