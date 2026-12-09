#!/usr/bin/env sh
# Flash Ember onto slot a of an LG G8X (mh2lm). The phone must be in fastboot
# mode with an unlocked bootloader. Unpack the .img.xz files first (xz -d).
# Your firmware (bootloader, modem) is not touched. Slot b is not touched.
set -e
V=0.1
cd "$(dirname "$0")"
for f in boot dtbo dsp vendor system; do
    [ -f "ember-$V-mh2lm-$f.img" ] || { echo "missing ember-$V-mh2lm-$f.img (unpack the .xz files first)"; exit 1; }
done
fastboot devices | grep -q fastboot || { echo "phone not in fastboot mode"; exit 1; }
fastboot set_active a
fastboot flash boot_a   "ember-$V-mh2lm-boot.img"
fastboot flash dtbo_a   "ember-$V-mh2lm-dtbo.img"
fastboot flash dsp_a    "ember-$V-mh2lm-dsp.img"
fastboot flash vendor_a "ember-$V-mh2lm-vendor.img"
fastboot flash system_a "ember-$V-mh2lm-system.img"
fastboot flash vbmeta_a vbmeta-disabled.img
if [ "$1" = --wipe ]; then fastboot -w; fi
echo "Done. Coming from another ROM? Run with --wipe (erases all data) before the first boot."
echo "Then: fastboot reboot"
