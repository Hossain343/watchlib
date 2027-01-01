#!/usr/bin/env python3
"""Renders the «رسپی» (Raspi) logo into the Android mipmap folders.

The mark: a dark Super-AMOLED friendly disc holding a glassy open book whose
segmented lines echo a Q&A study sheet, with one mint and one amber line
"highlighted" like search matches. A liquid-glass lens at the top of the book
holds a hand-drawn Persian «ر» (no external text shaping needed).

Run:  python3 tools/make_logo.py
"""
from __future__ import annotations

import math
import os

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

DENSITIES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
MASTER = 1024

CREAM = (255, 246, 231, 255)
CREAM_DIM = (255, 246, 231, 120)
CREAM_FAINT = (255, 246, 231, 66)
MINT = (146, 236, 209, 255)
MINT_SOFT = (146, 236, 209, 150)
AMBER = (255, 199, 133, 255)
DARK = (9, 11, 14, 255)


def preview_disc(size: int) -> Image.Image:
    """A black disc that only exists for the docs/preview rendering."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse((0, 0, size - 1, size - 1), fill=DARK)
    return img


def render_artwork(s: int = MASTER) -> Image.Image:
    """Foreground artwork only (transparent background)."""
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))

    # --- ambient glow behind the book ---------------------------------------
    glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((s * 0.10, s * 0.16, s * 0.90, s * 0.86), fill=(70, 205, 180, 40))
    glow = glow.filter(ImageFilter.GaussianBlur(s * 0.10))
    img = Image.alpha_composite(img, glow)

    # --- the book: two overlapping glass panels ------------------------------
    left = (s * 0.215, s * 0.335, s * 0.475, s * 0.800)
    right = (s * 0.525, s * 0.335, s * 0.785, s * 0.800)
    radius = s * 0.042
    for panel, sheen in ((left, 1.0), (right, 0.8)):
        layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        ld = ImageDraw.Draw(layer)
        ld.rounded_rectangle(panel, radius=radius,
                             fill=(255, 255, 255, int(22 * sheen)),
                             outline=(255, 255, 255, int(120 * sheen)),
                             width=max(2, int(s * 0.007)))
        img = Image.alpha_composite(img, layer)

    d = ImageDraw.Draw(img)

    # spine
    d.line((s * 0.5, s * 0.345, s * 0.5, s * 0.788), fill=(146, 236, 209, 190),
           width=max(3, int(s * 0.008)))

    # Q&A lines with two highlighted "matches" per page
    line_w = max(3, int(s * 0.013))
    y = s * 0.392
    rows = 6
    for i in range(rows):
        full = (i % 3 != 2)
        wl = s * (0.195 if full else 0.135)
        # left page (right-aligned towards the spine like Persian script)
        x0, x1 = s * 0.255, s * 0.255 + wl
        d.line((x0, y, x1, y), fill=CREAM_DIM, width=line_w)
        # right page
        r0, r1 = s * 0.745 - wl, s * 0.745
        d.line((r0, y, r1, y), fill=CREAM_DIM, width=line_w)
        if i in (1, 4):
            d.line((x0 + wl * 0.28, y, x1, y), fill=AMBER, width=int(line_w * 1.35))
        if i in (2, 5):
            d.line((r0, y, r1 - wl * 0.28, y), fill=MINT, width=int(line_w * 1.35))
        y += s * 0.058

    # --- liquid-glass lens ---------------------------------------------------
    lens_r = s * 0.150
    cx, cy = s * 0.5, s * 0.192
    lens_box = (cx - lens_r, cy - lens_r, cx + lens_r, cy + lens_r)

    lens = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ld = ImageDraw.Draw(lens)
    ld.ellipse(lens_box, fill=(46, 214, 190, 70))
    lens = lens.filter(ImageFilter.GaussianBlur(s * 0.008))
    img = Image.alpha_composite(img, lens)

    d = ImageDraw.Draw(img)
    d.ellipse(lens_box, fill=(12, 40, 38, 90),
              outline=(205, 255, 246, 230), width=max(4, int(s * 0.014)))
    # specular highlight on the upper-left of the glass
    spec = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(spec)
    sd.arc((lens_box[0] + s * 0.030, lens_box[1] + s * 0.024,
            lens_box[2] - s * 0.030, lens_box[3] - s * 0.024),
           start=196, end=308, fill=(255, 255, 255, 225),
           width=max(4, int(s * 0.013)))
    img = Image.alpha_composite(img, spec)

    # --- hand-drawn Persian «ر» ---------------------------------------------
    d = ImageDraw.Draw(img)
    stroke = max(6, int(s * 0.030))
    # body: starts right of centre, sweeps down-left, then a shallow bowl
    pts = []
    x_start, y_start = cx + s * 0.045, cy - s * 0.075
    pts.append((x_start, y_start))
    pts.append((cx + s * 0.012, cy - s * 0.020))
    pts.append((cx - s * 0.030, cy + s * 0.022))
    # bowl sweeping to the right
    for t in range(0, 21):
        a = math.radians(200 - t * 5.0)
        pts.append((cx - s * 0.030 + s * 0.075 + math.cos(a) * s * 0.075,
                    cy + s * 0.030 + math.sin(a) * s * 0.045))
    d.line(pts, fill=CREAM, width=stroke, joint="curve")
    for p in (pts[0], pts[-1]):
        d.ellipse((p[0] - stroke / 2, p[1] - stroke / 2,
                   p[0] + stroke / 2, p[1] + stroke / 2), fill=CREAM)

    return img


def composite_disc(art: Image.Image) -> Image.Image:
    s = art.size[0]
    base = preview_disc(s)
    return Image.alpha_composite(base, art)


def write_png(img: Image.Image, path: str, size: int) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out = img.resize((size, size), Image.LANCZOS)
    out.save(path, "PNG", optimize=True)


def main() -> None:
    art = render_artwork(MASTER)
    full = composite_disc(art)

    for folder, px in DENSITIES.items():
        write_png(full, os.path.join(RES, folder, "ic_launcher.png"), px)
        write_png(full, os.path.join(RES, folder, "ic_launcher_round.png"), px)
        write_png(art, os.path.join(RES, folder, "ic_launcher_foreground.png"),
                  int(px * 1.5))

    docs = os.path.join(ROOT, "docs", "logo-512.png")
    write_png(full, docs, 512)
    print("logo written to", RES, "and", docs)


if __name__ == "__main__":
    main()
