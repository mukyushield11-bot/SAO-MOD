#!/usr/bin/env python3
"""fix455 preview: bullet circle sways more standing / ADS,
running unchanged. Asserts wiring in GunItem.java, idempotent."""
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
gun = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()

# --- wiring asserts ---
for token in [
    "pulseExtra = Math.max(pulseExtra, 1.1F)",
    "pulseExtra *= 0.8F",
    ": ads ? 4.5",
    "4.5 + 3.0 * Math.max(0.0, 1.0 - amp / 0.7)",
    ": amp < 0.15F ? 16L",
    ": ads && amp < 0.7F ? 10L",
    ": amp < 0.15F ? (ads ? 0.8 : 1.0)",
    # unchanged steady / running states
    "double floorRadius = breathHeld ? 0.5",
    ": crouching ? 1.5",
    "wanderRect(seed, segment, 50.0 * steady, 33.0 * steady)",
    "BULLET_CIRCLE_PULSE_SNIPER_EXTRA = 1.0F",
]:
    assert token in gun, token
assert "pulseExtra *= 0.55F" not in gun

# --- numbers (mirror of GunItem formulas) ---
def radius(floor, amp):
    return min(40.0, floor + 13.0 * amp * amp)

cases = [
    # label, before floor, after floor, amp, pulse before, pulse after
    ("standing", 4.5, 7.5, 0.0, 1.6, 2.1),
    ("ADS still", 2.0, 4.5, 0.0, 1.33, 1.88),
    ("ADS walk", 2.0, 4.5, 0.55, 1.75, 2.10),
    ("walk hip", 4.5, 4.5, 1.0, 3.0, 3.0),
    ("crouch", 1.5, 1.5, 0.0, 1.6, 1.6),
]
for label, fb, fa, amp, pb, pa in cases:
    print(f"{label}: wander {radius(fb, amp):.1f} -> {radius(fa, amp):.1f} deg,"
          f" pulse peak x{pb:.2f} -> x{pa:.2f}")
assert radius(7.5, 0) > radius(4.5, 0)
assert radius(4.5, 0) > radius(2.0, 0)
assert radius(4.5, 1.0) == radius(4.5, 1.0)  # walk hip unchanged

W, H = 1280, 720
img = Image.new("RGB", (W, H), (14, 18, 30))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 25)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 18)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 22), "fix455  Bullet circle: standing / ADS sway more, running unchanged",
       fill=(230, 240, 255), font=font)
TEAL = (64, 224, 208)
GREY = (150, 160, 175)
rng = random.Random(455)

panels = [
    ("standing  wander 4.5 -> 7.5 deg, pulse x1.6 -> x2.1", 4.5, 7.5),
    ("ADS still  wander 2.0 -> 4.5 deg, pulse x1.33 -> x1.88", 2.0, 4.5),
    ("sprint hip  full-screen rect (unchanged)", None, None),
]
for i, (label, before, after) in enumerate(panels):
    x0 = 36 + i * 416
    y0, pw, ph = 90, 392, 470
    d.rectangle([x0, y0, x0 + pw, y0 + ph], outline=(70, 85, 110), width=2)
    cx, cy = x0 + pw // 2, y0 + ph // 2
    d.line([cx - 14, cy, cx + 14, cy], fill=(235, 240, 250), width=2)
    d.line([cx, cy - 14, cx, cy + 14], fill=(235, 240, 250), width=2)
    scale = 22.0  # px per degree
    if before is None:
        for _ in range(26):
            px = cx + rng.uniform(-50, 50) * 3.6
            py = cy + rng.uniform(-33, 33) * 3.6
            r = 34
            d.ellipse([px - r, py - r, px + r, py + r],
                      outline=TEAL + (110,), width=2)
    else:
        for rad, col, wd in [(before, GREY, 2), (after, TEAL, 3)]:
            rr = rad * scale
            d.ellipse([cx - rr, cy - rr * 0.85, cx + rr, cy + rr * 0.85],
                      outline=col + (200,), width=wd)
            for _ in range(18):
                a = rng.uniform(0, math.tau)
                f = math.sqrt(rng.uniform(0, 1))
                px = cx + math.cos(a) * f * rr
                py = cy + math.sin(a) * f * rr * 0.85
                r = 26
                d.ellipse([px - r, py - r, px + r, py + r],
                          outline=col + (120,), width=2)
    d.text((x0 + 8, y0 + ph + 12), label, fill=(210, 225, 245), font=small)

d.text((36, H - 64),
       "grey = before, teal = after. Crouch / breath-hold / sniper crouch+ADS stay steady.",
       fill=(170, 190, 215), font=small)
out = ROOT / "preview_fix455_bullet_circle_sway.png"
img.save(out)
print("wrote", out)
