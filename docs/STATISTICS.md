# Relay monitoring and history

Version 0.2.0 extends the existing public-relay watchlist without changing family import semantics. All requests and checks run on the client; there is no application backend, telemetry, account or advertising service.

## Navigation

The home summary counts running, stopped and unknown relays and sums available consensus weights and advertised bandwidth capacities. Missing contributors are excluded, never invented as zero; the summary explicitly states that cached source times can differ. These totals describe the monitored snapshot, not the whole Tor network or current traffic.

Cards show nickname, a fingerprint prefix, status, consensus weight and update time. Prefixes lengthen as necessary to distinguish equal nicknames. Technical data remains expandable. The statistics button opens the relay's Statistics section. Swipe a card right for statistics or left to request removal; removal still requires the existing confirmation dialog. Pull down to refresh the watchlist. Buttons remain available for every gesture action.

Relay sections are Overview, Statistics and Information. Tap the tabs or swipe ordinary page content to switch section. Swipe **only the relay-position header** to move to the previous/next monitored relay; arrow buttons provide the same action and stop at list boundaries. The selected section stays the same when changing relay. Chart drags inspect samples and do not navigate. Each chart also has a labeled accessibility slider and previous/next sample buttons. Back returns to the watchlist. Refresh on this screen updates both details and historical endpoints.

Overview shows source-time status/weight, current-session uptime, observed monthly uptime, bandwidth capacities and Tor version. Information contains a copyable fingerprint, addresses, flags, version recommendation, weight measurement status and the effective family. Copying is explicit and uses the Android clipboard. Family information does not automatically add or remove monitored nodes.

## Onionoo contract and decoding

Reference: [official Onionoo protocol](https://metrics.torproject.org/onionoo.html).

History is fetched from `/bandwidth`, `/weights` and `/uptime`, with `type=relay` and a `lookup` containing SHA-1 of the binary 20-byte public fingerprint. `/details` supplies the snapshot and optional restart, capacity, measurement and family fields. No history `fields` filter is applied. Protocol 8.x, identity, source timestamp, truncation/skipping and a 4 MiB decoded-response bound are checked before accepting data.

Supported selectable periods are `1_month`, `6_months`, `1_year` and `5_years`. Onionoo need not supply every period for every relay. An absent series or endpoint is shown as missing, rather than synthesized from a different period. Other valid periods returned by the service remain in the cache.

For sample index `i`:

- Timestamp `t_i = first + i × interval` (UTC); `first` and `last` are **interval midpoints**, not edges.
- Decoded value `x_i = values[i] × factor` if present; JSON `null` remains missing.
- `last = first + (count(values) − 1) × interval`. Optional `count` must equal the array size.
- Interval must be positive, factor finite and nonnegative (including zero), raw samples integers 0–999, and decoded values finite. Fractions must be in [0, 1], allowing only a 0.000001 serialization-rounding tolerance. Series sizes and intervals are bounded defensively.

Bandwidth samples are relay-reported average bytes/second. Uptime is a fraction of consensus observations; it is not a continuous reachability probe. Consensus weights are authority-derived data. Guard/middle/exit selection probabilities and weight fractions are identified as estimates derived from consensus data, not predictions of this application's circuits. Advertised bandwidth is capacity; Onionoo's observed bandwidth is an estimated capacity, not current usage.

Canvas charts plot only supplied bins. Adjacent known points are joined for readability; no line crosses a missing sample and no missing bin is replaced with zero. Selecting an empty bin shows “Missing observation”. The unit, time range, selected timestamp/value and observed sample count are available as localized text/accessibility descriptions.

## Local formulas

Let `K` be the set of observed indices, `n` the total number of bins and `Δt` the series interval in seconds:

| Statistic | Formula and interpretation |
| --- | --- |
| Mean | `sum(x_i, i∈K) / |K|`; all bins in one series have equal duration. Unknown when `K` is empty. |
| Peak | `max(x_i, i∈K)`; maximum supplied interval average, not instantaneous peak. |
| Change | `100 × (last observed − first observed) / first observed`. Unknown with fewer than two observations or a zero baseline. It may span missing bins and does not estimate those bins. |
| Coverage | `|K| / n`, displayed as percent. Zero coverage is distinct from a measured zero value. |
| Estimated traffic | `sum(x_i × Δt, i∈K)` bytes for bandwidth series only. Integrates observed bins; no extrapolation over gaps or to the nominal period boundaries. Unknown when all samples are missing. |
| Monthly uptime | Mean of observed `uptime[1_month]` bins, with coverage shown. No availability assumption for missing bins. |
| Session uptime | `relays_published − last_restarted`, only for a running relay with valid, ordered timestamps. Anchored to the source timestamp rather than advancing with the local clock. |
| Watchlist totals | Sum available per-relay consensus weights / advertised capacities. Unknown if no contributors. Cached values from different timestamps may contribute. |

Nonfinite arithmetic results are not displayed as numeric statistics. Locale-aware formatting supplies separators, percent signs, byte units and local display times; parsing always uses UTC.

## Freshness, errors and cache

The watchlist and historical cache are separate. History is saved using atomic private no-backup JSON files per fingerprint and endpoint. Each decoded file is at most 4 MiB; historical JSON storage is pruned oldest-first to 32 MiB. The existing independent OkHttp cache remains bounded at 8 MiB. Removing a relay removes the watchlist entry; its disposable history/HTTP cache may remain until pruning or app-data removal.

Opening a relay reads its cache first. Each endpoint is refreshed only when its fetched snapshot is at least one hour old (or has a future local fetch timestamp), with loads serialized and freshness rechecked under a mutex. Endpoint failures have a 60-second retry backoff. Explicit Refresh bypasses both TTL and backoff and asks HTTP to revalidate. Changing chart metric or period makes no network request. Cache survives process restarts; it contains the server-provided ranges, not an unbounded independent archive.

Failed endpoints preserve their cached snapshots, while successful endpoints can update independently. Older published snapshots cannot overwrite newer ones. Cache read/write failure is visible and does not erase the monitored list or hide fresh in-memory data. Each screen distinguishes unavailable series, failed refreshes, cached/old observations and estimates. Source publication or the end of the last observed bin older than 24 hours marks the series outdated; using the bin end avoids falsely aging a long aggregation interval at its midpoint. Bandwidth data can legitimately lag other endpoints.

## Local validation

```sh
./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest \
  :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
```

Deterministic tests cover null/zero handling, factor/interval/timestamps, invalid graphs, summary formulas, identity prefixes, persistence on API 26/35, cache TTL/coalescing/backoff/partial failure, protocol rejection and gestures/accessibility on a local emulator. UI tests use fixtures and do not modify the real watchlist or call Onionoo.

The explicitly opt-in integration test contacts the real service from the local JVM:

```sh
ONIONOO_LIVE_TEST=1 ./gradlew :app:testDebugUnitTest --rerun-tasks \
  --tests org.myonionfamily.HistoryApiTest.liveOnionooDetailsAndAllHistoryEndpoints
```

It uses a public test relay that may eventually disappear; choose another confirmed public relay if necessary. Normal test runs skip this live check. No GitHub Actions or hosted test runner is used.
