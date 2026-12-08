#!/usr/bin/env bash
# Build Ember's static resource overlays into out/overlays/*.apk.
#
# Needs the Android SDK (build-tools 36, platform 36) and a JDK for apksigner.
# Runs in Git Bash on Windows or any Linux shell. Draw the assets first:
#   python tools/make-assets.py && tools/build-overlays.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-${LOCALAPPDATA:-}/Android/Sdk}"
SDK="${SDK//\\//}"
BT="$SDK/build-tools/36.0.0"
JAR="$SDK/platforms/android-36/android.jar"
EXE=""; [[ -f "$BT/aapt2.exe" ]] && EXE=".exe"
SIGNER="$BT/apksigner"; [[ -f "$SIGNER.bat" ]] && SIGNER="$SIGNER.bat"
KEY="${EMBER_KEYSTORE:-$HOME/.android/debug.keystore}"
OUT="$ROOT/out/overlays"
WORK="$ROOT/out/overlay-work"

rm -rf "$WORK"; mkdir -p "$OUT" "$WORK"

build() {
    local name="$1" res="$WORK/$1/res"
    mkdir -p "$WORK/$name"
    cp -r "$ROOT/overlays/$name/res" "$WORK/$name/"
    # Generated resources that live in out/assets.
    if [[ "$name" == EmberFramework ]]; then
        # Every density: the GSI ships an xxhdpi default that beats nodpi.
        for d in nodpi xxhdpi xxxhdpi; do
            mkdir -p "$res/drawable-$d"
            cp "$ROOT/out/assets/wallpaper.png" "$res/drawable-$d/default_wallpaper.png"
        done
        python "$ROOT/tools/palette.py" "$res/values/colors.xml" 2>/dev/null ||
            python3 "$ROOT/tools/palette.py" "$res/values/colors.xml"
    fi
    "$BT/aapt2$EXE" compile --dir "$res" -o "$WORK/$name/res.zip"
    "$BT/aapt2$EXE" link -o "$WORK/$name/unsigned.apk" -I "$JAR" \
        --manifest "$ROOT/overlays/$name/AndroidManifest.xml" \
        --min-sdk-version 31 --target-sdk-version 36 "$WORK/$name/res.zip"
    "$SIGNER" sign --ks "$KEY" --ks-pass pass:android --key-pass pass:android \
        --out "$OUT/$name.apk" "$WORK/$name/unsigned.apk"
    echo "built $OUT/$name.apk"
}

for dir in "$ROOT"/overlays/*/; do
    build "$(basename "$dir")"
done
