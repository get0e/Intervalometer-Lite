#!/bin/sh
set -eu
: "${ANDROID_HOME:?Set ANDROID_HOME}"
keydir="${SIGNING_DIR:-work/private}"
tools="$ANDROID_HOME/build-tools/35.0.0"
file="Intervalometer-Lite-beta3.apk"
[ -r "$keydir/release.p12" ] && [ -r "$keydir/password" ] || { echo "Missing signing credentials" >&2; exit 1; }
./gradlew assembleRelease testReleaseUnitTest
mkdir -p outputs
"$tools/apksigner" sign --ks "$keydir/release.p12" --ks-key-alias openinterval --ks-pass "file:$keydir/password" --v4-signing-enabled false --out "outputs/$file" app/build/outputs/apk/release/app-release-unsigned.apk
cd outputs
"$tools/apksigner" verify --verbose --print-certs "$file"
"$tools/zipalign" -c -P 16 4 "$file"
shasum -a 256 "$file" > SHA256SUMS.txt
