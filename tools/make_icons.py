# Regenerates the glass icon tile PNGs (iconback.png, iconupon.png) used by the icon pack and IconRenderer.
# Usage: python tools/make_icons.py [out_dir]   (default: katana/app/res/drawable-nodpi). Needs Pillow.
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

S, INSET, R, RIM = 192, 4, 48, 4  # size, tile inset, corner radius, rim width (must match IconRenderer.SIZE)
VIOLET, PINK = (172, 150, 255), (240, 55, 150)  # rim ends: #8F86FF and #FF2D8A, slightly lightened
BOX = (INSET, INSET, S - 1 - INSET, S - 1 - INSET)


def mask(width=0):
    m = Image.new("L", (S, S), 0)
    ImageDraw.Draw(m).rounded_rectangle(BOX, R, fill=None if width else 255, outline=255 if width else None, width=width)
    return m


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def gradient(top, bottom, diagonal):
    g = Image.new("RGB", (S, S))
    g.putdata([lerp(top, bottom, ((x + y) / 2 if diagonal else y) / (S - 1)) for y in range(S) for x in range(S)])
    return g


def back():
    img = gradient((38, 39, 48), (13, 14, 20), False).convert("RGBA")
    img.putalpha(mask().point(lambda v: v * 238 // 255))  # dark glass, wallpaper shows through slightly
    return img


def upon():
    rim = gradient(VIOLET, PINK, True).convert("RGBA")
    rim_mask = mask(RIM)
    glow = rim.copy()
    glow.putalpha(rim_mask.filter(ImageFilter.GaussianBlur(3)).point(lambda v: v * 3 // 4))
    gloss = Image.new("L", (S, S), 0)
    ImageDraw.Draw(gloss).ellipse((-S // 3, -S // 2 - 30, S + S // 3, 64), fill=40)
    gloss = ImageChops.multiply(gloss, mask())
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste((40, 40, 40), mask=gloss)  # top gloss: faint grey band
    img = Image.alpha_composite(img, glow)
    rim.putalpha(rim_mask)
    return Image.alpha_composite(img, rim)


if __name__ == "__main__":
    out = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent / "katana/app/res/drawable-nodpi")
    out.mkdir(parents=True, exist_ok=True)
    back().save(out / "iconback.png")
    upon().save(out / "iconupon.png")
    print("wrote", out)
