#!/system/bin/sh
# Runs after every boot; each step runs once (tracked by ember_setup), so
# anything the user changes later stays changed.
step="$(settings get secure ember_setup)"
case "$step" in ''|null) step=0 ;; esac
log -t ember "setup at step $step"

if [ "$step" -lt 2 ]; then
    # Ember fixes its palette in the framework overlay; drop wallpaper colours.
    settings delete secure theme_customization_overlay_packages
    for o in neutral accent dynamic; do
        cmd overlay disable --user 0 "com.android.systemui:$o" 2>/dev/null
    done
    settings put secure ui_night_mode 2
    cmd uimode night yes
    cmd role add-role-holder android.app.role.HOME org.ember.launcher 0
    settings put secure ember_setup 2
fi
if [ "$step" -lt 3 ]; then
    # Lock screen clock in Ember orange (#FF6A3D as a signed ARGB int).
    settings put secure lock_screen_custom_clock_face '{"clockId":"DEFAULT","seedColor":-38339}'
    settings put secure ember_setup 3
fi
log -t ember "setup done"
