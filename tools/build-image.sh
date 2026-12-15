#!/usr/bin/env bash
# Ember image builder: GSI system.img in, Ember system.img out.
#
# Run as root on Linux (it loop-mounts ext4 images):
#   sudo BASE_SYSTEM=/path/gsi-system.img tools/build-image.sh
#
# Inputs (environment):
#   BASE_SYSTEM   raw ext4 system image of the base GSI: MisterZtr's
#                 LineageOS 23.2 VANILLA EXT4 GSI (no Google apps)
#   SYSTEM_SIZE   size of the target system partition in bytes (G8X: 4664066048)
#   DEVICE        device folder under device/ (default mh2lm, the LG G8X)
#   RELEASE       set to 1 to also write compressed release files
#
# Outputs in out/:
#   ember-system.img     the ROM
#   vbmeta-disabled.img  empty vbmeta with verification off
#   release/             with RELEASE=1: .img.xz files and SHA256SUMS
#
# Everything Ember needs lives in the system image; the phone's own vendor
# partition is used as it is and never changed or shipped.
#
# Before running: python tools/make-assets.py, tools/build-overlays.sh,
# tools/fetch-apps.sh and ./gradlew :launcher:assembleRelease (or Debug).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IN="$ROOT/out"                      # assets and overlays from the other tools
OUT="${OUT:-$ROOT/out}"             # images; put on a Linux filesystem for loop mounts
mkdir -p "$OUT"
: "${BASE_SYSTEM:?set BASE_SYSTEM to the base GSI system image}"
SYSTEM_SIZE="${SYSTEM_SIZE:-4664066048}"
LAUNCHER_APK="${LAUNCHER_APK:-$ROOT/launcher/build/outputs/apk/debug/launcher-debug.apk}"
FONTS="$ROOT/launcher/src/main/res/font"
DEVICE="${DEVICE:-mh2lm}"
DEV="$ROOT/device/$DEVICE"
VERSION="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["version"])' "$ROOT/design/tokens.json")"

[[ $EUID -eq 0 ]] || { echo "run as root (loop mounts)"; exit 1; }
for f in "$LAUNCHER_APK" "$IN/overlays/EmberFramework.apk" "$IN/assets/bootanimation.zip" \
         "$IN/apps/FDroid.apk" "$IN/apps/AuroraStore.apk" "$DEV/fingerprint.cil"; do
    [[ -f "$f" ]] || { echo "missing $f: build the launcher, overlays, assets and apps first"; exit 1; }
done
# A launcher built before the profile support would hide those apps: refuse it.
python3 - "$LAUNCHER_APK" <<'PY' || { echo "$LAUNCHER_APK is out of date: rebuild the launcher"; exit 1; }
import sys, zipfile
m = zipfile.ZipFile(sys.argv[1]).read("AndroidManifest.xml")
p = "android.permission.ACCESS_HIDDEN_PROFILES"
sys.exit(0 if p.encode("utf-16-le") in m or p.encode() in m else 1)
PY

MNT="$(mktemp -d)"
cleanup() { mountpoint -q "$MNT" && umount "$MNT"; rmdir "$MNT"; }
trap cleanup EXIT

# Copy a file in and give it an SELinux label (the image keeps labels in xattrs).
put() { # put SRC DEST LABEL [MODE]
    install -D -m "${4:-644}" -o root -g root "$1" "$2"
    setfattr -n security.selinux -v "u:object_r:$3:s0" "$2"
    local d; d="$(dirname "$2")"
    while [[ "$d" != "$MNT" && "$d" != / ]]; do
        getfattr -n security.selinux "$d" >/dev/null 2>&1 || setfattr -n security.selinux -v "u:object_r:$3:s0" "$d"
        d="$(dirname "$d")"
    done
}

# ---------------------------------------------------------------- system
echo "== system: copy and grow to $SYSTEM_SIZE bytes"
IMG="$OUT/ember-system.img"
cp --sparse=always "$BASE_SYSTEM" "$IMG"
truncate -s "$SYSTEM_SIZE" "$IMG"
e2fsck -fy "$IMG" >/dev/null || [[ $? -le 1 ]]
resize2fs "$IMG" >/dev/null
mount -o loop,rw "$IMG" "$MNT"
S="$MNT/system"

echo "== system: remove what Ember does not ship"
# Lineage apps, Google extras, phone and SMS (no SIM), screensavers.
REMOVE=(
    product/app/ApertureLensLauncher product/app/Backgrounds product/app/Camelot
    product/app/Etar product/app/Gallery2 product/app/Jelly product/app/MarkupGoogle_v2
    product/app/PhotoTable product/app/PrebuiltExchange3Google product/app/Recorder
    product/app/ThemesStub product/app/Twelve product/app/messaging
    product/priv-app/AndroidAutoStub product/priv-app/Dialer product/priv-app/Velvet
    product/priv-app/Wellbeing product/priv-app/ImsServiceEntitlement
    app/BasicDreams app/EasterEgg app/SimAppDialog app/Stk
    priv-app/MtkInCallService
    system_ext/app/Profiles
    system_ext/priv-app/AudioFX system_ext/priv-app/LineageSetupWizard
    system_ext/priv-app/QuickAccessWallet system_ext/priv-app/GoogleFeedback
    product/overlay/LineageBlackTheme
)
for p in "${REMOVE[@]}"; do rm -rf "${S:?}/$p"; done
# Wi-Fi only: the GSI declares telephony features of its own (the vendor
# copies go further down). Without them Android drops every SIM, mobile
# network and calling screen.
rm -f "$S"/etc/permissions/android.hardware.telephony.*.xml

echo "== system: Ember launcher, overlays, fonts, boot animation"
put "$LAUNCHER_APK" "$S/product/app/EmberLauncher/EmberLauncher.apk" system_file
for o in "$IN"/overlays/*.apk; do
    put "$o" "$S/product/overlay/$(basename "$o")" system_file
done
for dir in "$S/fonts" "$S/product/fonts"; do
    put "$FONTS/inter.ttf" "$dir/EmberInter.ttf" system_file
    put "$FONTS/space_grotesk.ttf" "$dir/EmberSpaceGrotesk.ttf" system_file
done
for b in bootanimation.zip bootanimation-dark.zip; do
    put "$IN/assets/bootanimation.zip" "$S/product/media/$b" system_file
done
python3 "$ROOT/tools/fonts.py" "$S/etc/fonts.xml" "$S/product/etc/fonts_customization.xml"

echo "== system: app stores (F-Droid, Aurora Store)"
for a in FDroid AuroraStore; do
    put "$IN/apps/$a.apk" "$S/product/app/$a/$a.apk" system_file
done
put "$ROOT/system/ember-preinstalled-packages.xml" "$S/product/etc/sysconfig/ember-preinstalled-packages.xml" system_file

echo "== system: Wi-Fi only"
# The vendor partition declares telephony too; this takes it away again.
put "$ROOT/system/ember-wifi-only.xml" "$S/etc/permissions/ember-wifi-only.xml" system_file

echo "== system: device parts for $DEVICE"
# Ember's own fingerprint HAL; ember-early.sh bind-mounts it over the vendor
# one at boot. The label makes init start it in the fingerprint HAL domain.
hal=android.hardware.biometrics.fingerprint@2.1-service
if [[ -f "$DEV/fingerprint/$hal" ]]; then
    put "$DEV/fingerprint/$hal" "$S/etc/ember/$DEVICE/$hal" system_file 755
    setfattr -n security.selinux -v u:object_r:hal_fingerprint_default_exec:s0 "$S/etc/ember/$DEVICE/$hal"
fi
for o in "$DEV"/fingerprint/overlay/*.apk; do
    [[ -f "$o" ]] && put "$o" "$S/product/overlay/$(basename "$o")" system_file
done
POL="$S/system_ext/etc/selinux"
grep -q 'ember fingerprint' "$POL/system_ext_sepolicy.cil" ||
    cat "$DEV/fingerprint.cil" >> "$POL/system_ext_sepolicy.cil"
grep -q esfp0 "$POL/system_ext_file_contexts" ||
    cat "$DEV/file_contexts" >> "$POL/system_ext_file_contexts"

echo "== system: first boot setup and build properties"
put "$ROOT/system/ember.rc" "$S/etc/init/ember.rc" system_file
put "$ROOT/system/ember-early.sh" "$S/bin/ember-early.sh" system_file 755
put "$ROOT/system/ember-setup.sh" "$S/bin/ember-setup.sh" system_file 755
for prop in "$S/build.prop" "$S/system_ext/etc/build.prop" "$S/product/etc/build.prop"; do
    [[ -f "$prop" ]] || continue
    sed -i -E \
        -e "s|^(ro\.build\.display\.id)=.*|\1=Ember $VERSION|" \
        -e "s|^(ro\.lineage\.display\.version)=.*|\1=Ember $VERSION|" \
        -e "s|^(ro\.lineage\.version)=.*|\1=Ember-$VERSION|" \
        "$prop"
done
grep -q '^ro.ember.version=' "$S/build.prop" || echo "ro.ember.version=$VERSION" >> "$S/build.prop"

sync; umount "$MNT"
e2fsck -fy "$IMG" >/dev/null || [[ $? -le 1 ]]
echo "wrote $IMG"

python3 "$ROOT/tools/vbmeta.py" "$OUT/vbmeta-disabled.img"

# ---------------------------------------------------------------- release
if [[ "${RELEASE:-}" == 1 ]]; then
    echo "== release: compressed images and checksums"
    R="$OUT/release"
    mkdir -p "$R"
    xz -T0 -6 -c "$IMG" > "$R/ember-$VERSION-$DEVICE-system.img.xz"
    cp "$OUT/vbmeta-disabled.img" "$R/vbmeta-disabled.img"
    (cd "$R" && sha256sum ./*.img.xz ./*.img > SHA256SUMS)
    ls -la "$R"
fi
