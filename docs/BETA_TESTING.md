# Testing the first public beta

Version: **0.3.1-beta.1**, Android 8.0 (API 26) or newer. This release adds publication assets to the audited 0.3.0 implementation; it does not add monitoring features or redesign the UI.

## Install

1. Download `my-onion-family-0.3.1-beta.1.apk` and `SHA256SUMS` from the [GitHub prerelease](https://github.com/aleff-github/my-onion-family/releases/tag/v0.3.1-beta.1).
2. Verify its SHA-256 against the checksum file. Allow your browser/file manager to install this APK when Android asks; revoke that permission afterwards if desired.
3. If you have an earlier debug APK, it has a different signing key. Android cannot install this release over it. There is no import/export feature yet: record any public relay fingerprints you want to keep before uninstalling the debug app, which erases local data.

Later releases signed with this same release key and a higher version code can update the beta without uninstalling. A checksum downloaded from the same release detects download corruption, not compromise of that account. The public signing certificate fingerprint is in [PUBLISHING.md](PUBLISHING.md).

## Try on your own device

- Add a public relay by nickname and by complete fingerprint; adding it twice should not duplicate it. Preview a mutual family before importing it.
- Refresh, open statistics and relay details, copy a fingerprint, navigate tabs and adjacent relays, then remove a relay. Buttons provide alternatives to gestures.
- Inspect chart intervals and missing samples. Gaps are not zero traffic. Onionoo data is delayed; a stale timestamp is not proof that a relay is offline.
- Change theme, language, text size, alias and sorting. Restart the app and check persistence. Check TalkBack and large text on your device.
- Disconnect the network and refresh: existing saved data should remain. Reconnect and retry.
- If you opt into background updates, select a frequency and Wi-Fi policy. Android battery restrictions can delay work. Notifications require permission, are disabled initially and should represent confirmed data changes, not connection failures.

Send feedback through [GitHub Issues](https://github.com/aleff-github/my-onion-family/issues): app version, device/Android version, exact steps, expected/actual result and a screenshot if useful. Do not include private keys, passwords, bridge addresses or unrelated personal notifications. There is no automatic telemetry; feedback is voluntary.

## Privacy and limitations

Onionoo is queried directly over HTTPS, **not through Tor**. The service can see your network address and requested public relay identifiers. This app is not a VPN, does not route traffic and does not support bridges. See [PRIVACY.md](../PRIVACY.md).

The first beta has local emulator/JVM coverage, not comprehensive physical-device, battery, accessibility or long-duration testing. Known build/test dependency advisories are documented in [BUILD_ADVISORIES.md](BUILD_ADVISORIES.md); those components are not shipped in the APK. Please do not interpret a successful test run as a full security certification.
