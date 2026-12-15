"""Draws the widget-picker preview images from the same dot font the app uses.

Run from the repo root:  python3 tools/render_widget_previews.py
Needs Pillow. Output: app/src/main/res/drawable-nodpi/widget_preview_*.png
The numbers shown are illustrative (a 34.2% example), not anyone's data.
"""
import re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
SRC = (ROOT / "core/src/main/kotlin/app/memento/core/dots/DotFont.kt").read_text()
GLYPHS = {m.group(1): re.findall(r'"([#.]+)"', m.group(2))
          for m in re.finditer(r"put\('(.)', listOf\(([^)]*)\)\)", SRC)}
S = 3  # px per dp
BG, INK, ACCENT = (13, 13, 13), (237, 237, 234), (255, 74, 54)
FAINT = tuple(int(BG[i] + (INK[i] - BG[i]) * 48 / 255) for i in range(3))
MUTED = tuple(int(BG[i] + (INK[i] - BG[i]) * 0.62) for i in range(3))
INTER = str(ROOT / "app/src/main/res/font/inter_400.ttf")
MONO = str(ROOT / "app/src/main/res/font/jetbrains_mono_400.ttf")


def dot_text(d, x, y, text, pitch, color):
    p = pitch * S
    r = p * 0.74 / 2
    for i, ch in enumerate(text):
        g = GLYPHS.get(ch.upper(), GLYPHS[" "])
        for row, line in enumerate(g):
            for col, c in enumerate(line):
                if c == "#":
                    cx, cy = x + col * p + p / 2, y + row * p + p / 2
                    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
        x += (len(g[0]) + 1) * p
    return x


def bar(d, x, y, w, total, frac):
    p = w / total
    r = p * 0.74 / 2
    filled = int(frac * total)
    for i in range(total):
        c = INK if i < filled else ACCENT if i == filled else FAINT
        cx, cy = x + i * p + p / 2, y + p / 2
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c)


def grid(d, x, y, w, h, total=80 * 52, lived=1423, base=52):
    best = None
    for fold in range(1, 5):
        cols = base * fold
        rows = -(-total // cols)
        p = min(w / cols, h / rows)
        if not best or p > best[2]:
            best = (cols, rows, p)
    cols, rows, p = best
    r = p * 0.74 / 2
    for i in range(total):
        cx, cy = x + (i % cols) * p + p / 2, y + (i // cols) * p + p / 2
        c = INK if i < lived else ACCENT if i == lived else FAINT
        rr = p * 0.62 if i == lived else r
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=c)


def header(d, x, y):
    d.ellipse([x, y + 1.6 * S, x + 5 * S, y + 6.6 * S], fill=ACCENT)
    dot_text(d, x + 11 * S, y, "MEMENTO", 1.6, INK)


def canvas(wdp, hdp):
    img = Image.new("RGBA", (wdp * S, hdp * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, wdp * S - 1, hdp * S - 1], radius=24 * S, fill=BG)
    return img, d


def font(path, size):
    return ImageFont.truetype(path, int(size * S))


def small():
    img, d = canvas(160, 160)
    pad = 16 * S
    header(d, pad, pad)
    end = dot_text(d, pad, 160 * S - pad - 52 * S - 7 * 5.2 * S, "34.2", 5.2, INK)
    dot_text(d, end + 1 * S, 160 * S - pad - 52 * S - 7 * 2.3 * S, "%", 2.3, ACCENT)
    bar(d, pad, 160 * S - pad - 30 * S, 128 * S, 20, 0.342)
    d.text((pad, 160 * S - pad - 14 * S), "of 80 years, lived", font=font(INTER, 11), fill=MUTED)
    return img


def medium():
    img, d = canvas(330, 160)
    pad = 16 * S
    header(d, pad, pad)
    d.text((330 * S - pad, pad - 2 * S), "29y 11m", font=font(MONO, 11), fill=MUTED, anchor="ra")
    y = 160 * S - pad - 48 * S - 7 * 6 * S
    end = dot_text(d, pad, y, "34.2", 6, INK)
    dot_text(d, end + 1 * S, y + 7 * 6 * S - 7 * 2.7 * S, "%", 2.7, ACCENT)
    d.text((330 * S - pad, y + 7 * 6 * S - 30 * S), "18,234", font=font(MONO, 15), fill=INK, anchor="ra")
    d.text((330 * S - pad, y + 7 * 6 * S - 11 * S), "days ahead", font=font(INTER, 11), fill=MUTED, anchor="ra")
    bar(d, pad, 160 * S - pad - 30 * S, 298 * S, 40, 0.342)
    d.text((pad, 160 * S - pad - 14 * S), "Today is one of the days you will remember.", font=font(INTER, 12), fill=INK)
    return img


def large():
    img, d = canvas(330, 340)
    pad = 16 * S
    header(d, pad, pad)
    d.text((330 * S - pad, pad - 2 * S), "TUE 15 DEC", font=font(MONO, 11), fill=MUTED, anchor="ra")
    y = pad + 28 * S
    end = dot_text(d, pad, y, "34.2", 7, INK)
    dot_text(d, end + 1 * S, y + 7 * 7 * S - 7 * 3.1 * S, "%", 3.1, ACCENT)
    d.text((330 * S - pad, y), "29y 11m", font=font(MONO, 15), fill=INK, anchor="ra")
    d.text((330 * S - pad, y + 19 * S), "age", font=font(INTER, 11), fill=MUTED, anchor="ra")
    d.text((330 * S - pad, y + 36 * S), "18,234", font=font(MONO, 15), fill=INK, anchor="ra")
    d.text((330 * S - pad, y + 55 * S), "days ahead", font=font(INTER, 11), fill=MUTED, anchor="ra")
    gy = y + 72 * S
    grid(d, pad, gy, 298 * S, 340 * S - gy - pad - 44 * S)
    d.text((pad, 340 * S - pad - 30 * S), "Somewhere in this ordinary week is a moment", font=font(INTER, 13), fill=INK)
    d.text((pad, 340 * S - pad - 13 * S), "worth keeping.", font=font(INTER, 13), fill=INK)
    return img


if __name__ == "__main__":
    out = ROOT / "app/src/main/res/drawable-nodpi"
    out.mkdir(parents=True, exist_ok=True)
    for name, fn in [("small", small), ("medium", medium), ("large", large)]:
        fn().save(out / f"widget_preview_{name}.png", optimize=True)
        print("wrote", name)
