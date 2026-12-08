"""Write the Ember system palette as framework colour resources.

  python tools/palette.py OUT/colors.xml

Android's colour system (Material You) is a set of tonal ramps
(system_accent1_0 ... system_neutral2_1000) plus named roles such as
system_primary_dark or system_surface_container_light. Normally SystemUI
computes them from the wallpaper. Ember turns that off (flag_monet in the
SystemUI overlay) and fixes every one of them to the palette in
design/tokens.json, so all apps that use system colours get Ember's.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
T = json.loads((ROOT / "design" / "tokens.json").read_text())["color"]
D, L = T["dark"], T["light"]

TONES = [0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000]
RAMPS = {
    # Ember orange, centred on the accent at tone 400.
    "ember": ["#FFFFFF", "#FFF6F2", "#FFEDE6", "#FFD9CB", "#FFB59E", "#FF9170", D["accent"],
              "#E8552A", L["accent"], "#9A3412", "#6E2510", "#3F1407", "#000000"],
    # Warm greys from Paper to Ink. The dark end sits one step lower than
    # Material's (800 = surface, 900 = ground) so dark screens read as ink.
    "ink": ["#FFFFFF", "#F8F7F2", L["ground"], D["text"], "#D6D2C6", D["textSoft"], D["textQuiet"],
            "#75736C", "#4A4944", D["surfaceRaised"], D["surface"], D["ground"], "#000000"],
    "error": ["#FFFFFF", "#FFFBFF", "#FFEDEA", "#FFDAD6", "#FFB4AB", "#FF897D", "#FF5449",
              "#DE3730", "#BA1A1A", "#93000A", "#690005", "#410002", "#000000"],
}
RAMP_OF = {"accent1": "ember", "accent2": "ink", "accent3": "ember",
           "neutral1": "ink", "neutral2": "ink", "error": "error"}
E = dict(zip(TONES, RAMPS["ember"]))
N = dict(zip(TONES, RAMPS["ink"]))
R = dict(zip(TONES, RAMPS["error"]))

DARK = {
    # Pages sit on ink (container), their cards one step up (bright, which
    # Settings uses for every preference group).
    "background": D["ground"], "surface": D["ground"], "surface_dim": D["ground"],
    "surface_bright": D["surface"], "surface_container_lowest": "#000000",
    "surface_container_low": "#080807", "surface_container": D["ground"],
    "surface_container_high": "#222220", "surface_container_highest": D["surfaceRaised"],
    "surface_variant": D["line"], "surface_tint": D["accent"], "under_surface": "#000000",
    "on_background": D["text"], "on_surface": D["text"], "on_surface_variant": D["textSoft"],
    "outline": L["textQuiet"], "outline_variant": D["line"],
    "primary": D["accent"], "on_primary": D["onAccent"], "primary_container": D["accent"],
    "on_primary_container": D["onAccent"], "primary_dim": E[500], "inverse_primary": L["accent"],
    "secondary": D["textSoft"], "on_secondary": D["ground"], "secondary_container": D["surfaceRaised"],
    "on_secondary_container": D["text"], "secondary_dim": D["textQuiet"],
    "tertiary": E[300], "on_tertiary": D["ground"], "tertiary_container": E[900],
    "on_tertiary_container": E[200], "tertiary_dim": D["accent"],
    "error": R[200], "on_error": R[800], "error_container": R[700], "on_error_container": R[100],
    "error_dim": R[300], "semantic_red_container_high": R[700],
    "inverse_surface": D["text"], "inverse_on_surface": D["surface"],
    "shade_active": D["accent"], "on_shade_active": D["onAccent"], "on_shade_active_variant": E[900],
    "shade_inactive": D["surface"], "on_shade_inactive": D["text"],
    "on_shade_inactive_variant": D["textSoft"], "shade_disabled": "#131312",
    "scrim": "#000000", "shadow": "#000000",
    "control_activated": D["accent"], "control_normal": D["textSoft"], "control_highlight": "#33EDEBE3",
    "clock_hour": D["text"], "clock_minute": D["accent"], "clock_second": E[300],
    "overview_background": D["ground"],
    "theme_app": D["surface"], "on_theme_app": D["text"], "theme_app_ring": D["accent"],
    "theme_notif": D["accent"], "weather_temp": D["accent"], "widget_background": D["surface"],
    "text_primary_inverse": D["ground"], "text_secondary_and_tertiary_inverse": L["textQuiet"],
    "text_primary_inverse_disable_only": D["ground"],
    "text_secondary_and_tertiary_inverse_disabled": D["textQuiet"], "text_hint_inverse": D["textQuiet"],
}
LIGHT = {
    "background": L["ground"], "surface": L["ground"], "surface_dim": "#D6D2C6",
    "surface_bright": "#F8F7F2", "surface_container_lowest": "#FFFFFF",
    "surface_container_low": D["text"], "surface_container": L["surface"],
    "surface_container_high": L["surfaceRaised"], "surface_container_highest": L["line"],
    "surface_variant": L["surface"], "surface_tint": L["accent"], "under_surface": "#000000",
    "on_background": L["text"], "on_surface": L["text"], "on_surface_variant": L["textSoft"],
    "outline": D["textQuiet"], "outline_variant": L["line"],
    "primary": L["accent"], "on_primary": L["onAccent"], "primary_container": E[100],
    "on_primary_container": E[900], "primary_dim": E[700], "inverse_primary": E[300],
    "secondary": L["textQuiet"], "on_secondary": "#FFFFFF", "secondary_container": L["surface"],
    "on_secondary_container": L["text"], "secondary_dim": D["lineStrong"],
    "tertiary": E[700], "on_tertiary": "#FFFFFF", "tertiary_container": E[100],
    "on_tertiary_container": E[900], "tertiary_dim": E[800],
    "error": R[600], "on_error": "#FFFFFF", "error_container": R[100], "on_error_container": R[900],
    "error_dim": R[700], "semantic_red_container_high": R[100],
    "inverse_surface": D["surface"], "inverse_on_surface": D["text"],
    "shade_active": L["accent"], "on_shade_active": "#FFFFFF", "on_shade_active_variant": E[100],
    "shade_inactive": L["surface"], "on_shade_inactive": L["text"],
    "on_shade_inactive_variant": L["textSoft"], "shade_disabled": D["text"],
    "scrim": "#000000", "shadow": "#000000",
    "control_activated": L["accent"], "control_normal": L["textQuiet"], "control_highlight": "#1F0D0D0C",
    "clock_hour": L["text"], "clock_minute": L["accent"], "clock_second": E[700],
    "overview_background": L["ground"],
    "theme_app": L["surface"], "on_theme_app": L["text"], "theme_app_ring": L["accent"],
    "theme_notif": L["accent"], "weather_temp": L["accent"], "widget_background": L["surface"],
    "text_primary_inverse": D["text"], "text_secondary_and_tertiary_inverse": D["textSoft"],
    "text_primary_inverse_disable_only": D["text"],
    "text_secondary_and_tertiary_inverse_disabled": D["textQuiet"], "text_hint_inverse": D["textQuiet"],
}
SHARED = {
    "palette_key_color_primary": D["accent"], "palette_key_color_secondary": D["textQuiet"],
    "palette_key_color_tertiary": D["accent"], "palette_key_color_neutral": D["textQuiet"],
    "palette_key_color_neutral_variant": D["textQuiet"], "palette_key_color_error": R[400],
    "brand_a": D["accent"], "brand_b": E[300], "brand_c": L["accent"], "brand_d": E[200],
}
FIXED = {
    "primary_fixed": E[100], "primary_fixed_dim": E[200], "on_primary_fixed": E[900],
    "on_primary_fixed_variant": E[700], "secondary_fixed": L["surface"],
    "secondary_fixed_dim": D["textSoft"], "on_secondary_fixed": D["ground"],
    "on_secondary_fixed_variant": D["lineStrong"], "tertiary_fixed": E[100],
    "tertiary_fixed_dim": E[200], "on_tertiary_fixed": E[900], "on_tertiary_fixed_variant": E[700],
    "on_surface_disabled": D["textQuiet"], "outline_disabled": D["lineStrong"],
    "surface_disabled": D["surface"], "notification_accent_color": D["accent"],
}


def main(out):
    lines = []
    for ramp, source in RAMP_OF.items():
        for tone, value in zip(TONES, RAMPS[source]):
            lines.append((f"system_{ramp}_{tone}", value))
            lines += [(f"system_{ramp}_{tone}_dark", value), (f"system_{ramp}_{tone}_light", value)]
    for name, value in {**DARK, **SHARED}.items():
        lines.append((f"system_{name}_dark", value))
    for name, value in {**LIGHT, **SHARED}.items():
        lines.append((f"system_{name}_light", value))
    for name, value in FIXED.items():
        lines.append((f"system_{name}", value))
    body = "\n".join(f'    <color name="{n}">{v}</color>' for n, v in lines)
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    Path(out).write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by tools/palette.py -->\n<resources>\n{body}\n</resources>\n')
    print(f"wrote {len(lines)} colours to {out}")


if __name__ == "__main__":
    main(sys.argv[1])
