# Privacy

No accounts, analytics, ads or developer-operated backend. The app contacts https://onionoo.torproject.org directly using HTTPS. The service and network intermediaries may observe connection metadata; Onionoo can associate a client's IP with requested public relay identifiers. Full fingerprint searches and lookups use SHA-1 of the binary identity as specified by Onionoo. Family requests use a confirmed public relay fingerprint. This is not an anonymity guarantee.

Monitored relays are saved in private no-backup app storage. HTTP responses are cached in private cache storage. Android backup is disabled. Removing a relay removes it from the watchlist, not necessarily the HTTP cache. Clearing app data removes local stored data. No raw bridge support in this MVP.

Android 12+ data extraction rules explicitly exclude cloud backup and device transfer domains. The app does not log searches or response bodies, follow HTTP redirects, or make background requests. Requests have a 30-second call timeout and a 4 MiB decoded response limit. Local cache and monitored relay data are not encrypted separately from the device's app storage; a compromised or unlocked device may expose them.
