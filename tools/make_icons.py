# Regenerates the glass icon tile PNGs used by the icon pack and IconRenderer: iconback.png, iconupon.png (gloss plus the default white hairline rim) and icongloss.png (gloss only, IconRenderer draws the other rims).
# Usage: python tools/make_icons.py [out_dir]   (default: katana/app/res/drawable-nodpi). Needs Pillow.
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw

S, INSET, R, RIM = 192, 4, 48, 2  # size, tile inset, corner radius, hairline width (must match IconRenderer)
RIM_ALPHA = 115  # white hairline at 45%, matches IconRenderer.HAIRLINE
BOX = (INSET, INSET, S - 1 - INSET, S - 1 - INSET)


def mask(width=0):
    m = Image.new("L", (S, S), 0)
    ImageDraw.Draw(m).rounded_rectangle(BOX, R, fill=None if width else 255, outline=255 if width else None, width=width)
    return m


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def gradient(top, bottom):
    g = Image.new("RGB", (S, S))
    g.putdata([lerp(top, bottom, y / (S - 1)) for y in range(S) for x in range(S)])
    return g


def back():
    img = gradient((38, 39, 48), (13, 14, 20)).convert("RGBA")
    img.putalpha(mask().point(lambda v: v * 238 // 255))  # dark glass, wallpaper shows through slightly
    return img


def gloss():
    band = Image.new("L", (S, S), 0)
    ImageDraw.Draw(band).ellipse((-S // 3, -S // 2 - 30, S + S // 3, 64), fill=40)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste((40, 40, 40), mask=ImageChops.multiply(band, mask()))  # top gloss: faint grey band
    return img


def upon():
    rim = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    rim.putalpha(mask(RIM).point(lambda v: v * RIM_ALPHA // 255))
    return Image.alpha_composite(gloss(), rim)


if __name__ == "__main__":
    out = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent / "katana/app/res/drawable-nodpi")
    out.mkdir(parents=True, exist_ok=True)
    back().save(out / "iconback.png")
    upon().save(out / "iconupon.png")
    gloss().save(out / "icongloss.png")
    print("wrote", out)
