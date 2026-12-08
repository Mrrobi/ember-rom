#!/usr/bin/env bash
# Ember image builder: GSI system.img in, Ember system.img out.
#
# Run as root on Linux (it loop-mounts ext4 images):
#   sudo BASE_SYSTEM=/path/gsi-system.img tools/build-image.sh
#
# Inputs (environment):
#   BASE_SYSTEM   raw ext4 system image of the base GSI (LineageOS 23 GSI for now)
#   SYSTEM_SIZE   size of the target system partition in bytes (G8X: 4664066048)
#   BASE_VENDOR   optional: raw ext4 vendor image of the device. When set, a
#                 patched copy is written for the device. It holds the phone
#                 maker's code: it stays on your machine and is never shared.
#   FP_MODULE     optional, with BASE_VENDOR: folder with the G8X fingerprint
#                 HAL and its device overlays (the g8x-fp-hal Magisk module).
#
# Outputs in out/:
#   ember-system.img     the ROM
#   vbmeta-disabled.img  empty vbmeta with verification off
#   vendor-device.img    patched vendor (only with BASE_VENDOR; local only)
#
# Before running: python tools/make-assets.py, tools/build-overlays.sh and
# ./gradlew :launcher:assembleDebug.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IN="$ROOT/out"                      # assets and overlays from the other tools
OUT="${OUT:-$ROOT/out}"             # images; put on a Linux filesystem for loop mounts
mkdir -p "$OUT"
: "${BASE_SYSTEM:?set BASE_SYSTEM to the base GSI system image}"
SYSTEM_SIZE="${SYSTEM_SIZE:-4664066048}"
LAUNCHER_APK="${LAUNCHER_APK:-$ROOT/launcher/build/outputs/apk/debug/launcher-debug.apk}"
FONTS="$ROOT/launcher/src/main/res/font"
VERSION="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["version"])' "$ROOT/design/tokens.json")"

[[ $EUID -eq 0 ]] || { echo "run as root (loop mounts)"; exit 1; }
for f in "$LAUNCHER_APK" "$IN/overlays/EmberFramework.apk" "$IN/assets/bootanimation.zip"; do
    [[ -f "$f" ]] || { echo "missing $f: build the launcher, overlays and assets first"; exit 1; }
done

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

echo "== system: first boot setup and build properties"
put "$ROOT/system/ember.rc" "$S/etc/init/ember.rc" system_file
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

# ---------------------------------------------------------------- vendor
if [[ -n "${BASE_VENDOR:-}" ]]; then
    echo "== vendor: patched copy for the device (stays local)"
    V="$OUT/vendor-device.img"
    cp --sparse=always "$BASE_VENDOR" "$V"
    e2fsck -fy "$V" >/dev/null || [[ $? -le 1 ]]
    mount -o loop,rw "$V" "$MNT"

    # Wi-Fi only: without the telephony features Android drops every SIM,
    # mobile network and calling screen.
    rm -f "$MNT"/etc/permissions/android.hardware.telephony.*.xml

    if [[ -n "${FP_MODULE:-}" ]]; then
        hal=android.hardware.biometrics.fingerprint@2.1-service
        # Write into the existing file so it keeps its SELinux label.
        cat "$FP_MODULE/system/vendor/bin/hw/$hal" > "$MNT/bin/hw/$hal"
        for o in "$FP_MODULE"/system/product/overlay/*.apk; do
            install -D -m 644 "$o" "$MNT/overlay/$(basename "$o")"
            setfattr -n security.selinux -v u:object_r:vendor_overlay_file:s0 "$MNT/overlay/$(basename "$o")"
        done
        grep -q esfp0 "$MNT/etc/selinux/vendor_file_contexts" ||
            echo '/dev/esfp0 u:object_r:fingerprintd_device:s0' >> "$MNT/etc/selinux/vendor_file_contexts"
        grep -q 'ember fingerprint' "$MNT/etc/selinux/vendor_sepolicy.cil" ||
            cat "$ROOT/device/mh2lm/fingerprint.cil" >> "$MNT/etc/selinux/vendor_sepolicy.cil"
    fi
    sync; umount "$MNT"
    e2fsck -fy "$V" >/dev/null || [[ $? -le 1 ]]
    echo "wrote $V"
fi
