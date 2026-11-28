#!/usr/bin/env python3
"""
Samples dark-mode Alarmy reference screenshots (design/reference/) across UI regions,
clusters dominant RGB colors, computes WCAG 2.1 relative luminance and contrast ratios,
and measures structural layout metrics (card bounds, row heights, icon zones, radii).
"""

from __future__ import annotations

import glob
import math
import os
from collections import Counter
from typing import Dict, List, Tuple

from PIL import Image


def rel_luminance(rgb: Tuple[int, int, int]) -> float:
    def channel(c: int) -> float:
        v = c / 255.0
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4

    r, g, b = rgb
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def contrast_ratio(c1: Tuple[int, int, int], c2: Tuple[int, int, int]) -> float:
    l1 = rel_luminance(c1)
    l2 = rel_luminance(c2)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


def to_hex(rgb: Tuple[int, int, int]) -> str:
    return "#{:02X}{:02X}{:02X}".format(*rgb)


def quantize_color(rgb: Tuple[int, int, int], step: int = 4) -> Tuple[int, int, int]:
    return tuple((c // step) * step for c in rgb)


def sample_region(img: Image.Image, box: Tuple[float, float, float, float]) -> Counter:
    w, h = img.size
    x0, y0, x1, y1 = int(box[0] * w), int(box[1] * h), int(box[2] * w), int(box[3] * h)
    crop = img.crop((x0, y0, x1, y1)).convert("RGB")
    counts: Counter = Counter()
    for px in crop.getdata():
        counts[quantize_color(px, 2)] += 1
    return counts


def cluster_dominant(counts: Counter, top_n: int = 6, min_dist: float = 18.0) -> List[Tuple[Tuple[int, int, int], int]]:
    selected: List[Tuple[Tuple[int, int, int], int]] = []
    for color, n in counts.most_common():
        if all(math.dist(color, existing) >= min_dist for existing, _ in selected):
            selected.append((color, n))
            if len(selected) >= top_n:
                break
    return selected


def detect_horizontal_bands(img: Image.Image, x_frac: float = 0.5) -> List[Tuple[int, int, str]]:
    w, h = img.size
    x = int(w * x_frac)
    bands: List[Tuple[int, int, str]] = []
    prev_hex = None
    start_y = 0
    for y in range(int(h * 0.05), int(h * 0.88)):
        px = quantize_color(img.getpixel((x, y))[:3], 4)
        hx = to_hex(px)
        if hx != prev_hex:
            if prev_hex is not None and (y - start_y) >= 8:
                bands.append((start_y, y - 1, prev_hex))
            prev_hex = hx
            start_y = y
    if prev_hex is not None:
        bands.append((start_y, int(h * 0.88), prev_hex))
    return bands


def analyze(ref_dir: str) -> None:
    files = sorted(glob.glob(os.path.join(ref_dir, "alarmy_*.png")))
    if not files:
        print(f"No alarmy_*.png files found in {ref_dir}")
        return

    regions: Dict[str, Tuple[float, float, float, float]] = {
        "canvas_bg": (0.02, 0.12, 0.04, 0.82),
        "cards_and_rows": (0.06, 0.16, 0.94, 0.82),
        "bottom_nav": (0.05, 0.84, 0.95, 0.92),
        "accent_and_toggles": (0.72, 0.25, 0.95, 0.85),
    }

    overall: Dict[str, Counter] = {k: Counter() for k in regions}
    for path in files:
        img = Image.open(path)
        for name, box in regions.items():
            overall[name].update(sample_region(img, box))

    bg_top = cluster_dominant(overall["canvas_bg"], top_n=4)
    bg_color = bg_top[0][0] if bg_top else (13, 13, 16)
    print(f"=== SAMPLED PALETTE FROM {len(files)} ALARMY SCREENSHOTS ===")
    print(f"Primary Canvas Reference: {to_hex(bg_color)}\n")

    for name, counts in overall.items():
        print(f"[{name}]")
        for color, cnt in cluster_dominant(counts, top_n=6, min_dist=16.0):
            cr = contrast_ratio(color, bg_color)
            print(f"  {to_hex(color)}  rgb={color}  count={cnt:7d}  CR_vs_bg={cr:5.2f}:1")
        print()

    settings_path = os.path.join(ref_dir, "alarmy_settings.png")
    if os.path.exists(settings_path):
        s_img = Image.open(settings_path).convert("RGB")
        w, h = s_img.size
        dp_scale = w / 360.0  # 1080px / 3.0 density = 360dp width
        print(f"=== ALARMY SETTINGS STRUCTURAL METRICS ({w}x{h}, ~{dp_scale:.1f}x density) ===")
        for y0, y1, hx in detect_horizontal_bands(s_img, 0.5):
            height_px = y1 - y0 + 1
            height_dp = height_px / dp_scale
            if height_px >= 12:
                print(f"  y=[{y0:4d}..{y1:4d}]  h={height_px:4d}px (~{height_dp:5.1f}dp)  fill={hx}")


if __name__ == "__main__":
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    analyze(os.path.join(root, "design", "reference"))
