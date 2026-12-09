#!/usr/bin/env bash
# Fetch the app stores Ember preinstalls, from the F-Droid repository.
#
#   tools/fetch-apps.sh        -> out/apps/*.apk
#
# Versions are pinned below and each APK is checked against tools/apps.lock.
# A version not yet in the lock file is recorded on first download; commit
# the lock file so every later build gets the same bytes.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/out/apps"
LOCK="$ROOT/tools/apps.lock"
mkdir -p "$OUT"
touch "$LOCK"

# name             package            versionCode
APPS=(
    "FDroid        org.fdroid.fdroid  2000053"
    "AuroraStore   com.aurora.store   76"
)

for line in "${APPS[@]}"; do
    read -r name pkg code <<<"$line"
    file="${pkg}_${code}.apk"
    dest="$OUT/$name.apk"
    if [[ ! -f "$OUT/$file" ]]; then
        echo "== $name: downloading $file"
        curl -fL --retry 3 -o "$OUT/$file.part" "https://f-droid.org/repo/$file"
        mv "$OUT/$file.part" "$OUT/$file"
    fi
    sum="$(sha256sum "$OUT/$file" | cut -d' ' -f1)"
    pinned="$(awk -v f="$file" '$2 == f { print $1 }' "$LOCK")"
    if [[ -z "$pinned" ]]; then
        echo "$sum  $file" >> "$LOCK"
        echo "   recorded $sum in tools/apps.lock"
    elif [[ "$pinned" != "$sum" ]]; then
        echo "checksum mismatch for $file: expected $pinned, got $sum" >&2
        exit 1
    fi
    cp "$OUT/$file" "$dest"
    echo "   $name ok"
done
