# Public beta publication review

Verified locally on **2026-12-17**. Release: **0.3.1-beta.1**, version code **4**.

Source tag: `v0.3.1-beta.1`, commit `dee9a606a4b2beacafcdd96d1b96b3b5d87cefc4`, on `release/fdroid`. This report is generated after the tagged build and attached to the release; its later documentation commit is not part of the APK. `main` and `develop` are not merged or changed.

## Changes for publication

- Retained the audited application logic, UI, runtime dependencies and checksum pins.
- Updated version name/code; added English/Italian descriptions and changelogs, the existing icon rendered as PNG, and actual emulator screenshots using synthetic test data.
- Replaced preliminary `.fdroid.yml` with `metadata/org.myonionfamily.yml`, including a tagged build recipe, upstream binary URL and pinned release certificate.
- Added a standalone signing script, installation/testing guide and release/reproduction instructions. No secret is passed to Gradle or committed to Git.
- Created a release signing identity separate from the debug key, stored outside Git with restricted permissions. No new runtime dependency, service, telemetry or advertising was introduced.

## Local results

Environment: Linux, OpenJDK 17.0.21.1, Gradle 8.11.1, AGP 8.9.2, Kotlin 2.1.20, compile/target SDK 35. Device tests: local Android 17/API 37 x86_64 emulator, 4 KiB pages. No GitHub Actions or hosted build/test service was used.

| Check | Result |
| --- | --- |
| Clean debug and release compilation | Passed; full Gradle verification finished in 2m 30s |
| JVM tests | 85 passed, 0 failed/errors/skipped |
| Android instrumentation | 11 passed, 0 failed/errors/skipped |
| Additional screenshot capture run | 4 presentation tests passed; screenshots visually inspected |
| Android Lint debug | 0 errors, 28 warnings |
| Android Lint release | 0 errors, 19 warnings |
| UI resource key/placeholder checks | Passed as part of lint |
| Real Onionoo integration | Details plus bandwidth, weights and uptime passed; source timestamp 2026-12-17 05:00:00 UTC; 4/10/2 historical series validated respectively |
| Final signed APK installation/launch | Passed; release package reports version code 4/name 0.3.1-beta.1, no debuggable flag |
| APK signature and alignment | v2/v3 signatures verified; RSA 4096; zipalign 16 KiB check passed |
| F-Droid metadata lint | Passed using fdroidserver 2.4.6 and current fdroiddata category configuration |
| F-Droid source/APK scanning | Passed; no scan bypasses or ignored findings added |
| F-Droid local build and signature-copy comparison | Passed; 1 build succeeded and allowed signer verified |
| Store text/image checks | Text within field limits; icons 512 × 512; screenshots 1080 × 1920; valid PNGs |

Lint warnings concern target SDK age and available dependency/plugin versions. They are retained, not suppressed. Toolchain advisories documented in the [security review](https://github.com/aleff-github/my-onion-family/blob/v0.3.1-beta.1/REFACTOR_SECURITY_REVIEW.md) and [build advisory inventory](https://github.com/aleff-github/my-onion-family/blob/v0.3.1-beta.1/docs/BUILD_ADVISORIES.md) remain open. No affected coordinate from that inventory is packaged in the runtime APK; that does not make the build host immune to vulnerable tooling.

## Reproducibility

An initial comparison correctly failed: the preliminary APK was built before committing the version change and reused incremental outputs. Differences were confined to the embedded VCS revision, one DEX and its baseline profile. A clean build on the same committed source resolved them without removing VCS metadata, disabling profiles, overriding dependencies or bypassing verification.

For the final tag, the ordinary clean Gradle build and the F-Droid clean build in a separate checkout produced byte-for-byte identical unsigned APKs:

```text
7e8cd502a786b53df5471dc653bb25909ec877ccb811b036af0d57934b423e30
```

The F-Droid command was `fdroid build --test --scan-binary --stop org.myonionfamily:4`. The local test used the repository's tagged source through a local Git clone and served the final signed APK over loopback HTTP; only the recipe's source/binary locations were substituted. Build steps, version/tag, dependency verification, scanners and allowed certificate were unchanged. The committed recipe's public URLs were separately checked by metadata lint. fdroidserver's first-run missing-checkout exception was worked around by pre-cloning; no scanner/check was disabled.

F-Droid then copied the release signature onto its rebuilt APK, verified the resulting signature and accepted the pinned certificate. Both builds used the same host, SDK/JDK and verified dependency cache. This is **local reproducibility evidence**, not a verification on F-Droid's official build infrastructure or an admission decision.

## Final artifacts

Release APK: `my-onion-family-0.3.1-beta.1.apk`, **8,180,357 bytes**.

Local workspace copy: `app/build/outputs/apk/release/my-onion-family-0.3.1-beta.1.apk`.

SHA-256:

```text
79616f3ceef4ed98e426f04786811b82d38a241d0eb31c18f79aa0828d52e45e
```

Public signing certificate SHA-256:

```text
0773ec8618ae2c285f9622b35e54929d83218b3bff9d4bacfc4a9c8d52502006
```

The [GitHub prerelease](https://github.com/aleff-github/my-onion-family/releases/tag/v0.3.1-beta.1) contains the APK, `SHA256SUMS`, public DER certificate and this report. Source archives correspond to the tag. The private key and password are not release assets. Back up both securely outside the repository; future ordinary updates depend on the same signing identity.

## Security preflight and limitations

Gitleaks scanned all 16 commits through the release tag with redaction and inline allow directives disabled. It reported one `generic-api-key` match: `AllowedAPKSigningKeys` in the F-Droid recipe. Inspection confirmed this is the public certificate's SHA-256 fingerprint, not a credential. It is intentionally published and matches `apksigner` output. No actual secret was identified by this scan; no finding was silently suppressed. Private signing files have mode 600 inside a mode-700 directory outside Git.

No physical-device, actual 16 KiB runtime, comprehensive TalkBack, long-duration battery/background or independent external security audit was performed. The runtime dependency inventory and license review are unchanged from the audited source; the existing build/test advisories have not been patched in this publication-only change.

The app contacts Onionoo directly over HTTPS, not Tor. Users must understand that Onionoo sees their network address and requested public relay identifiers. There is no bridge support or import/export migration from a debug install. Uninstalling a debug build erases its local data.

The app is **not submitted to or accepted into the official F-Droid catalog**. The [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) checked on 2026-12-16 normally requires six months of public development or a qualifying exception such as demonstrated users. The repository became public on 2026-12-16; no exception is claimed. Next steps are voluntary beta feedback, remaining device/toolchain work and an eligibility/reproducibility review before submission.
