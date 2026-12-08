"""Make Inter the system sans-serif and add Ember's named font families.

  python3 tools/fonts.py SYSTEM/etc/fonts.xml PRODUCT/etc/fonts_customization.xml

fonts.xml: the "sans-serif" family (Roboto) becomes Inter, so every app's
default text is Inter. fonts_customization.xml: adds ember-display (Space
Grotesk) and ember-text (Inter) families, picked by the framework overlay's
config_headlineFontFamily / config_bodyFontFamily. The base GSI's own named
families (google-sans*, and the variable-* type scale that Android 16
SystemUI and Settings use directly) are pointed at the same two fonts.
"""
import re
import sys
from pathlib import Path

INTER = "EmberInter.ttf"
GROTESK = "EmberSpaceGrotesk.ttf"


def font(file, weight, wght, style="normal"):
    return (f'        <font weight="{weight}" style="{style}">{file}\n'
            f'          <axis tag="wght" stylevalue="{wght}" />\n'
            f'        </font>\n')


def sans_serif():
    body = "".join(font(INTER, w, w, s) for s in ("normal", "italic") for w in range(100, 1000, 100))
    return f'    <family name="sans-serif">\n{body}    </family>'


def named(name, file, weights):
    body = "".join(font(file, w, v) for w, v in weights)
    return f'    <family customizationType="new-named-family" name="{name}">\n{body}    </family>\n'


# Families from the base GSI that should use the display face; every other
# google-sans* or variable-* family gets Inter.
DISPLAY = re.compile(r"variable-(display|headline)-")
GROTESK_WGHT = (300, 700)          # Space Grotesk's weight axis range


def retarget(text):
    """Swap Google Sans in every existing named family for Ember's fonts."""
    def family(m):
        name = m.group(1)
        file = GROTESK if DISPLAY.match(name) else INTER

        def one(f):
            weight = int(f.group(2))
            wght = re.search(r'tag="wght" stylevalue="([\d.]+)"', f.group(0))
            wght = float(wght.group(1)) if wght else weight
            if file == GROTESK:
                wght = min(max(wght, GROTESK_WGHT[0]), GROTESK_WGHT[1])
            return (f"{f.group(1)}{file}\n"
                    f'            <axis tag="wght" stylevalue="{wght:g}"/>\n'
                    f"        </font>")
        return re.sub(r'(<font [^>]*weight="(\d+)"[^>]*>)\s*GoogleSans[\w-]*\.ttf.*?</font>',
                      one, m.group(0), flags=re.S)
    return re.sub(r'<family [^>]*name="([\w-]+)"[^>]*>.*?</family>', family, text, flags=re.S)


def main(fonts_xml, custom_xml):
    p = Path(fonts_xml)
    text = p.read_text()
    new, n = re.subn(r'    <family name="sans-serif">.*?</family>', sans_serif(), text, count=1, flags=re.S)
    if n != 1:
        sys.exit("sans-serif family not found in " + fonts_xml)
    p.write_text(new)

    c = Path(custom_xml)
    text = retarget(c.read_text())
    if "ember-display" not in text:
        families = (
            named("ember-display", GROTESK, [(w, w) for w in range(300, 800, 100)])
            + named("ember-display-medium", GROTESK, [(400, 500), (500, 600), (700, 700)])
            + named("ember-text", INTER, [(w, w) for w in range(100, 1000, 100)])
            + named("ember-text-medium", INTER, [(400, 500), (500, 600), (700, 700)])
        )
        text = text.replace("</fonts-modification>", families + "</fonts-modification>")
    if '"google-sans-flex-clock"' not in text:
        # SystemUI's lock screen clock asks for this family by name; the
        # base GSI does not define it, so the clock fell back to sans-serif.
        clock = named("google-sans-flex-clock", GROTESK, [(w, w) for w in range(300, 800, 100)])
        text = text.replace("</fonts-modification>", clock + "</fonts-modification>")
    c.write_text(text)


if __name__ == "__main__":
    main(*sys.argv[1:3])
