# Privacy

No accounts, analytics, ads or developer-operated backend. The app contacts https://onionoo.torproject.org directly using HTTPS. The service and network intermediaries may observe connection metadata; Onionoo can associate a client's IP with requested public relay identifiers. Full fingerprint searches and lookups use SHA-1 of the binary identity as specified by Onionoo. Family requests use a confirmed public relay fingerprint. This is not an anonymity guarantee.

Monitored relays are saved in private no-backup app storage. HTTP responses are cached in private cache storage. Android backup is disabled. Removing a relay removes it from the watchlist, not necessarily the HTTP cache. Clearing app data removes local stored data. No raw bridge support in this MVP.
