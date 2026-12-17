#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Sign an already built APK. Never run Gradle with signing secrets in its configuration.
set -euo pipefail
if [[ $# != 4 ]]; then
    echo "Usage: $0 unsigned.apk output.apk keystore.p12 password-file" >&2
    exit 2
fi
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
zipalign="$ANDROID_HOME/build-tools/35.0.0/zipalign"
apksigner="$ANDROID_HOME/build-tools/34.0.0/apksigner"
for executable in "$zipalign" "$apksigner"; do
    [[ -x "$executable" ]] || { echo "Install Android build-tools 34.0.0 and 35.0.0" >&2; exit 1; }
done
[[ -f "$1" && -r "$3" && -r "$4" ]] || { echo "Input APK, key or password file missing" >&2; exit 1; }
[[ ! -e "$2" ]] || { echo "Output already exists; refusing to overwrite" >&2; exit 1; }
temporary=$(mktemp -d)
trap 'rm -rf "$temporary"' EXIT
"$zipalign" -P 16 -f 4 "$1" "$temporary/aligned.apk"
"$apksigner" sign --ks "$3" --ks-key-alias my-onion-family \
    --ks-pass "file:$4" \
    --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
    --v4-signing-enabled false --out "$temporary/signed.apk" "$temporary/aligned.apk"
"$apksigner" verify --verbose --print-certs "$temporary/signed.apk"
"$zipalign" -c -P 16 4 "$temporary/signed.apk"
cp --no-clobber "$temporary/signed.apk" "$2"
sha256sum "$2"
