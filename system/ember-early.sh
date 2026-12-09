#!/system/bin/sh
# Runs on post-fs, before the vendor HALs start. Puts Ember's device parts in
# place from the system image, so the phone's vendor partition stays stock.

device="$(getprop ro.product.vendor.device)"
log -t ember "early setup on $device"

if [ "$device" = mh2lm ]; then
    # Ember's own fingerprint HAL over the vendor one. The vendor service
    # (vendor.fps-hal-2-1) keeps its definition and starts this binary.
    hal=android.hardware.biometrics.fingerprint@2.1-service
    src=/system/etc/ember/mh2lm/$hal
    dst=/vendor/bin/hw/$hal
    if [ -f "$src" ] && [ -f "$dst" ]; then
        mount -o bind "$src" "$dst" && log -t ember "fingerprint HAL in place"
    fi
    # The sensor node: file_contexts labels it, this covers an early node.
    [ -e /dev/esfp0 ] && chcon u:object_r:fingerprintd_device:s0 /dev/esfp0
fi
