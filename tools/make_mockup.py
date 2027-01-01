#!/usr/bin/env python3
"""Renders a reference mockup of the reading screen for the docs.

This is *not* the app UI — it is a static illustration of the geometry the code produces,
useful for reviewing proportions (reading band, column width, glass search bar) without a
device. Text is shaped with Pillow's basic layout, so Persian letters are not joined; it is
a proportion diagram, not a screenshot.

Run:  python3 tools/make_mockup.py
"""
from __future__ import annotations

import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "font")

S = 450  # Galaxy Watch 6 Classic face, in px

MINT = (146, 236, 209)
INK = (255, 246, 231)
DIM = (154, 143, 126)
CARD = (8, 9, 11)
WASH = (60, 52, 36)


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(os.path.join(FONT_DIR, name), size)


def wrap(draw, text: str, fnt, max_w: float) -> list[str]:
    """Split into lines that fit max_w (works for the readable Latin stand-in text)."""
    words = text.split()
    lines, cur = [], ""
    for w in words:
        candidate = (cur + " " + w).strip()
        if cur and draw.textlength(candidate, font=fnt) > max_w:
            lines.append(cur)
            cur = w
        else:
            cur = candidate
    if cur:
        lines.append(cur)
    return lines


def main() -> None:
    img = Image.new("RGB", (S, S), (0, 0, 0))
    d = ImageDraw.Draw(img)

    # watch body + bezel
    d.ellipse((0, 0, S - 1, S - 1), fill=(14, 15, 18))
    d.ellipse((4, 4, S - 5, S - 5), fill=CARD, outline=(58, 60, 66), width=3)

    band_top = S * 0.150
    band_bottom = S * 0.845
    column = 321.0
    left = (S - column) / 2
    right = left + column

    f_status = font("vazirmatn_medium.ttf", 13)
    f_head = font("vazirmatn_bold.ttf", 20)
    f_body = font("vazirmatn_medium.ttf", 18)
    f_hint = font("vazirmatn_regular.ttf", 15)

    # ---------------------------------------------------------------- status strip
    clock, battery = "10:42", "86%"
    cw = d.textlength(clock, font=f_status)
    bw = d.textlength(battery, font=f_status)
    total = cw + 14 + bw
    x0 = (S - total) / 2
    d.text((x0, 30), clock, font=f_status, fill=DIM)
    d.line((x0 + cw + 7, 33, x0 + cw + 7, 42), fill=(70, 70, 70), width=1)
    d.text((x0 + cw + 14, 30), battery, font=f_status, fill=DIM)

    # ---------------------------------------------------------------- lesson heading
    heading = "Lesson 3: The Lonely Pioneer"
    d.text((right - d.textlength(heading, font=f_head), band_top - 2), heading,
           font=f_head, fill=MINT)

    # ---------------------------------------------------------------- body paragraphs
    body = [
        "12. What is the main theme of the lesson? Answer: the reforming life and ideas "
        "of Abbas Mirza.",
        "13. Who wrote the lesson? Answer: Majid Vaezi.",
        "14. Who chose Abbas Mirza as crown prince? Answer: Fath-Ali Shah Qajar.",
    ]
    line_h = 25
    y = band_top + 42
    for idx, text in enumerate(body):
        lines = wrap(d, text, f_body, column)
        for li, line in enumerate(lines):
            w = d.textlength(line, font=f_body)
            if idx == 0 and li == len(lines) - 1:
                # the pale marker wash the app paints behind a search hit
                d.rounded_rectangle(
                    (right - w - 4, y, right + 4, y + line_h - 6),
                    radius=7, fill=WASH,
                )
            d.text((right - w, y), line, font=f_body, fill=INK)
            y += line_h
        y += 10

    # ---------------------------------------------------------------- glass search bar
    bar_top = S * 0.860
    bar_h = S * 0.110
    d.rounded_rectangle((left, bar_top, right, bar_top + bar_h), radius=bar_h / 2,
                        fill=(30, 36, 42), outline=(110, 122, 134), width=2)
    d.rounded_rectangle((left + 26, bar_top + 4, right - 26, bar_top + 6), radius=1,
                        fill=(255, 255, 255))
    d.rounded_rectangle((left + 40, bar_top + bar_h - 6, right - 40, bar_top + bar_h - 4),
                        radius=1, fill=(14, 18, 22))

    cx, cy = right - 26, bar_top + bar_h / 2
    d.ellipse((cx - 6, cy - 6, cx + 4, cy + 4), outline=MINT, width=2)
    d.line((cx + 3, cy + 3, cx + 8, cy + 8), fill=MINT, width=2)

    hint = "Search…"
    hw = d.textlength(hint, font=f_hint)
    d.text((right - 42 - hw, cy - 9), hint, font=f_hint, fill=DIM)

    # ---------------------------------------------------------------- progress arc
    d.arc((10, 10, S - 10, S - 10), start=-52, end=-52 + 104 * 0.42,
          fill=MINT, width=3)

    out = os.path.join(ROOT, "docs", "ui-mockup.png")
    img.save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
