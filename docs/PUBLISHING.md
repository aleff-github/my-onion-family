# Publication and release signing

## First public beta

The repository became public on 2026-12-16. Version **0.3.1-beta.1**, version code **4**, was prepared on `release/fdroid` from the reviewed `refactor/security-hardening` branch. Following publication, `main` was advanced to include that complete history and the publication report. It is now the canonical branch for the project; the earlier working branches are historical references.

The immutable tag `v0.3.1-beta.1` remains the exact source of the published APK. Later documentation or metadata edits on `main` do not change that release. Build from the tag when reproducing it. Statements about untouched branches in the original publication report describe the state before this consolidation.

This is a GitHub **prerelease**, not an official F-Droid listing. The [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) checked on 2026-12-16 normally requires six months of public development, with exceptions including demonstrated users, an author already maintaining F-Droid apps, or an event-specific app. This first app has no claimed exception. Collect voluntary real-world testing feedback; do not invent installation statistics. Recheck the policy before submitting.

## Signing identity

Application ID: `org.myonionfamily`. Release signing key: RSA 4096, alias `my-onion-family`, certificate subject `CN=My Onion Family`.

Certificate SHA-256:

```text
0773ec8618ae2c285f9622b35e54929d83218b3bff9d4bacfc4a9c8d52502006
```

The PKCS#12 key and its password file are kept **outside Git**, with private filesystem permissions. Back up both in encrypted offline storage before relying on this identity for future releases. Losing the key prevents ordinary updates signed with this identity. Never upload the key/password as release assets, issue attachments or build logs. The public DER certificate is safe to distribute.

Signing is a separate local step after Gradle completes. No signing secret is placed in Gradle properties, command-line password values, metadata or the APK. The PKCS#12 entry uses the store password. Use OpenJDK 17 for both building and signing. The signing script uses zipalign 35.0.0 for 16 KiB alignment and apksigner 34.0.0 for compatibility with the [F-Droid signature-copy workflow](https://f-droid.org/en/docs/Reproducible_Builds/).

## Build, test and sign locally

Install Android platform 35, build-tools 34.0.0 and 35.0.0, and a local emulator/device. Set `ANDROID_HOME` and `JAVA_HOME`; put `$JAVA_HOME/bin` first on `PATH`.

```sh
git checkout v0.3.1-beta.1
git status --porcelain # must be empty before a distribution build
./gradlew clean
ONIONOO_LIVE_TEST=1 HARDENING_BENCHMARK=1 ./gradlew \
  :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest \
  :app:lintDebug :app:lintRelease :app:connectedDebugAndroidTest
scripts/sign-release.sh \
  app/build/outputs/apk/release/app-release-unsigned.apk \
  my-onion-family-0.3.1-beta.1.apk \
  /private/path/release.p12 /private/path/release-password.txt
```

Build only after the release commit/tag exists, from a clean checkout with no previous build outputs. AGP embeds the source revision in the release APK; building before committing produces a different APK. Keep the VCS information and baseline profiles enabled. The final checksum report is attached separately to the release to avoid a circular dependency between the APK's embedded commit and its own checksum.

The signing script refuses an existing output file, verifies v2/v3 signatures and alignment, then prints the APK checksum and public certificate details. Minimum Android API 26 supports these signature schemes. Do not substitute the debug key. A locally generated debug install must be uninstalled before this release can be installed; uninstalling erases the app's local data.

## F-Droid candidate

- Recipe: `metadata/org.myonionfamily.yml`. Copy it into an up-to-date `fdroiddata` checkout when ready to submit.
- The recipe pins the full release commit and installs OpenJDK 17 from Debian Bookworm on the Debian build image. The default F-Droid runner's Java 21 alone does not satisfy this release's `jvmToolchain(17)` requirement.
- Store listing: `fastlane/metadata/android/en-US` and `it-IT`. No Fastlane installation is needed.
- Icon: faithful rasterization of the existing launcher vector, 512 × 512 pixels. Assets remain GPL-3.0-only.
- Screenshots: unedited local emulator captures of the actual Compose screens using deterministic synthetic test data; they are illustrative, not live relay measurements. English screenshots use the English listing; the Italian screenshot uses the Italian interface.
- Recipe references an immutable version tag and the signed GitHub APK. `AllowedAPKSigningKeys` pins the certificate above. Future submissions must pass signature-copy reproducibility on F-Droid's own infrastructure to retain this signing identity.
- Automatic update checks are intentionally off for the first beta. Enable a stable-tag update policy only after the release process and eligibility have been reviewed.

In a local `fdroiddata` checkout with SDK/JDK/Gradle configured:

```sh
fdroid lint org.myonionfamily
fdroid rewritemeta org.myonionfamily
fdroid lint -f org.myonionfamily
fdroid build --test --scan-binary org.myonionfamily:4
```

Do not use `--skip-scan`, disable checksum verification or hide warnings to obtain a successful build. Local success does not prove acceptance or reproducibility on the official build server.

Use the formatter version used by fdroiddata's pipeline. The 2026-12-17 packaging review used fdroidserver `08c94c9e0062da004b841727164a55301127d07b` with ruamel.yaml 0.18.6. Its canonical YAML wraps the long `Binaries` URL, including a formatter-generated trailing space after the key; preserve the generated format. Submit from a dedicated unprotected branch in the fdroiddata fork, containing only this app's metadata changes.

## Remaining work before an official listing

- Establish public development history or actual users and ask maintainers to assess eligibility.
- Complete physical-device, TalkBack and long-duration background/battery testing; emulator results cannot substitute for these.
- Upgrade the Android/Kotlin/test toolchain as a coordinated, separately tested change. [Known toolchain advisories](BUILD_ADVISORIES.md) remain open. None of the affected coordinates from that review are packaged in the runtime APK, but build-host risks remain. This beta retains the audited toolchain and checksum pins; it does not claim those advisories have been patched.
- Verify reproducibility using the official build environment and review the application ID, metadata, licensing and Onionoo privacy disclosure with F-Droid maintainers.
- Back up the release key and password securely. There is no automatic backup or key recovery service.

See [BETA_TESTING.md](BETA_TESTING.md) for tester instructions and the [publication report attached to the beta](https://github.com/aleff-github/my-onion-family/releases/download/v0.3.1-beta.1/PUBLICATION_REVIEW.md) for local evidence.
