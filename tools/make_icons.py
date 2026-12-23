#!/usr/bin/env python3
"""
Erzeugt alle Symboldateien aus einer einzigen Geometriequelle (dieselbe wie in der Android-App):
packaging/icon/icon.svg, icon-*.png, icon.ico, src/main/resources/icon/, docs/icon.png, packaging/windows/sidebar.bmp

    python3 tools/make_icons.py          benötigt: pip install pillow cairosvg
"""
import io
import os

import cairosvg
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")

# Zwei Seiten und ein Abzeichen mit Pfeil; Entwurfsraum 108 × 108 wie bei Android, das Motiv reicht von 24 bis 84
MOTIF = """
<path fill="#80DEEA" d="M48,24h22l10,10v34h-32z"/><path fill="#26A6B8" d="M70,24v10h10z"/>
<path fill="#FFFFFF" d="M28,40h26l12,12v32h-38z"/><path fill="#CFD8DC" d="M54,40v12h12z"/>
<path fill="#90A4AE" d="M34,60h26v3h-26zM34,67h26v3h-26zM34,74h16v3h-16z"/>
<circle cx="72" cy="60" r="12" fill="#FFA000"/>
<path fill="#FFFFFF" d="M67,65l7,-7h-4v-2.5h8.5v8.5h-2.5v-4l-7,7z"/>"""
GRADIENT = ('<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1A237E"/>'
            '<stop offset="1" stop-color="#00838F"/></linearGradient>')


def icon_svg():
    s = 512 / 72
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs>{GRADIENT}</defs>'
            f'<rect width="512" height="512" rx="115" fill="url(#bg)"/>'
            f'<g transform="translate(256 256) scale({s:.4f}) translate(-56 -54)">{MOTIF}</g></svg>\n')


def png(svg, w, h):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode(), output_width=w, output_height=h))).convert("RGBA")


def main():
    pack, res = os.path.join(ROOT, "packaging", "icon"), os.path.join(ROOT, "src", "main", "resources", "icon")
    svg = icon_svg()
    with open(os.path.join(pack, "icon.svg"), "w", encoding="utf-8", newline="\n") as f:
        f.write(svg)
    images = {n: png(svg, n, n) for n in (16, 24, 32, 48, 64, 128, 256, 512)}
    for n, img in images.items():
        img.save(os.path.join(pack, f"icon-{n}.png"))
        if n in (16, 32, 48, 64, 128, 256):
            img.save(os.path.join(res, f"icon-{n}.png"))
    png(svg, 384, 384).save(os.path.join(ROOT, "docs", "icon.png"))
    sizes = [16, 24, 32, 48, 64, 128, 256]
    images[256].save(os.path.join(pack, "icon.ico"), sizes=[(n, n) for n in sizes], append_images=[images[n] for n in sizes[:-1]])
    # Seitenbild des Windows-Setups (doppelte Auflösung)
    side = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 164 314"><defs>{GRADIENT}</defs><rect width="164" height="314" fill="url(#bg)"/>'
            f'<g transform="translate(82 120) scale(2) translate(-56 -54)">{MOTIF}</g></svg>')
    png(side, 328, 628).convert("RGB").save(os.path.join(ROOT, "packaging", "windows", "sidebar.bmp"))


if __name__ == "__main__":
    main()
