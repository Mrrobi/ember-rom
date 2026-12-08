"""Draw Ember's wallpaper and boot animation from design/tokens.json.

Writes into out/assets/:
  wallpaper.png      1080x2340 lock and home wallpaper
  bootanimation.zip  ember dot that lights up, then breathes until boot ends

Run with the Windows or Linux Python that has Pillow:
  python tools/make-assets.py
"""
import io
import json
import math
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "out" / "assets"
TOKENS = json.loads((ROOT / "design" / "tokens.json").read_text())
DARK = TOKENS["color"]["dark"]
FONT_DISPLAY = ROOT / "launcher" / "src" / "main" / "res" / "font" / "space_grotesk.ttf"

W, H = 1080, 2340


def rgb(hex_colour):
    h = hex_colour.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


INK = rgb(DARK["ground"])
EMBER = rgb(DARK["accent"])
BONE = rgb(DARK["text"])


def display_font(size, weight):
    font = ImageFont.truetype(str(FONT_DISPLAY), size)
    try:
        font.set_variation_by_axes([weight])
    except OSError:
        pass
    return font


def glow(size, centre, radius, colour, strength):
    """A soft round light: a blurred disc on a transparent layer."""
    layer = Image.new("RGBA", size, colour + (0,))
    d = ImageDraw.Draw(layer)
    x, y = centre
    d.ellipse((x - radius, y - radius, x + radius, y + radius), fill=colour + (int(255 * strength),))
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.6))


def wallpaper():
    img = Image.new("RGBA", (W, H), INK + (255,))
    # One low ember light under the bottom edge: warm, quiet, and it gives
    # the system colour extraction an ember seed if the preset is ever lost.
    img.alpha_composite(glow((W, H), (W * 0.30, H * 1.02), 900, EMBER, 0.22))
    img.alpha_composite(glow((W, H), (W * 0.30, H * 1.04), 420, EMBER, 0.28))
    # Fine grain so the gradient does not band on the OLED panel.
    noise = Image.effect_noise((W, H), 6).convert("L")
    grain = Image.merge("RGBA", (noise, noise, noise, Image.new("L", (W, H), 6)))
    img.alpha_composite(grain)
    return img.convert("RGB")


def boot_frames():
    """Part 0: the dot lights up and the wordmark fades in. Part 1: breathing loop."""
    size = 480
    word = display_font(64, 400)
    cx, cy = size // 2, 190

    def frame(dot_r, halo, word_alpha):
        img = Image.new("RGBA", (size, size), INK + (255,))
        if halo > 0:
            img.alpha_composite(glow((size, size), (cx, cy), dot_r * 3.2, EMBER, 0.35 * halo))
        d = ImageDraw.Draw(img)
        d.ellipse((cx - dot_r, cy - dot_r, cx + dot_r, cy + dot_r), fill=EMBER + (255,))
        if word_alpha > 0:
            layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
            ld = ImageDraw.Draw(layer)
            text = "ember"
            box = ld.textbbox((0, 0), text, font=word)
            tw = box[2] - box[0]
            ld.text(((size - tw) / 2 - box[0], 300), text, font=word, fill=BONE + (int(255 * word_alpha),))
            img.alpha_composite(layer)
        return img.convert("RGB")

    intro = []
    for i in range(24):
        t = i / 23
        ease = 1 - (1 - t) ** 3
        intro.append(frame(4 + 22 * ease, ease, max(0.0, (t - 0.4) / 0.6)))
    loop = []
    for i in range(48):
        s = (1 - math.cos(2 * math.pi * i / 48)) / 2
        loop.append(frame(26 + 3 * s, 0.6 + 0.4 * s, 1.0))
    return size, intro, loop


def bootanimation():
    size, intro, loop = boot_frames()
    buf = io.BytesIO()
    # The boot animation player reads stored (uncompressed) entries only.
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_STORED) as z:
        bg = DARK["ground"]
        z.writestr("desc.txt", f"{size} {size} 30\np 1 0 part0 {bg}\np 0 0 part1 {bg}\n")
        for part, frames in (("part0", intro), ("part1", loop)):
            for n, f in enumerate(frames):
                png = io.BytesIO()
                f.save(png, "PNG", optimize=True)
                z.writestr(f"{part}/{n:03d}.png", png.getvalue())
    return buf.getvalue()


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    wallpaper().save(OUT / "wallpaper.png", "PNG", optimize=True)
    (OUT / "bootanimation.zip").write_bytes(bootanimation())
    size, intro, loop = boot_frames()
    intro[-1].save(OUT / "boot-preview.png")
    print("wrote", *(p.name for p in sorted(OUT.iterdir())))


if __name__ == "__main__":
    main()
