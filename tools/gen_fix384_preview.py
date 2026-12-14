#!/usr/bin/env python3
"""fix384 preview: dual-pistol recoil (muzzle flip up, alternating).

Asserts the wiring in ClientSetup.java, then draws a schematic:
old (cocking pull-back/dip on main gun only, offhand dead still =
punching look) vs new (each pistol flips muzzle-up on its own shot,
alternating hands). Idempotent.
"""
import hashlib
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = (ROOT / "src/main/java/com/example/saomod/client"
       / "ClientSetup.java").read_text(encoding="utf-8")

# --- wiring asserts -------------------------------------------------
for needle in [
    "dualMainKick", "dualOffKick", "dualNextMain", "lastDualShotTick",
    # cocking skipped only for dual pistols, kept otherwise
    "if (dualPistols) {",
    "startCocking(mc, gun, now);",
    # muzzle flip up on both hands
    "16.0F * dualMainKick", "16.0F * dualOffKick",
    # gun jumps up on its own shot
    "0.055 * dualMainKick", "0.055 * dualOffKick",
    # fast settle between alternating shots
    "dualMainKick *= 0.62F", "dualOffKick *= 0.62F",
    # prediction line follows the 3-tick alternating cadence
    "GunItem.DUAL_PISTOL_INTERVAL_TICKS",
]:
    assert needle in SRC, needle
# the dual branch must not start the cocking cycle
dual_branch = SRC.split("if (dualPistols) {", 1)[1].split("} else {", 1)[0]
assert "startCocking" not in dual_branch

# --- schematic ------------------------------------------------------
W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 26, 34))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 15)
except OSError:
    font = small = ImageFont.load_default()

d.text((24, 16), "fix384 dual pistols: recoil flip up (alternating)",
       fill=(240, 240, 240), font=font)


def pistol(cx, cy, angle_deg, color):
    """Simple side-view pistol rotated muzzle-up by angle_deg."""
    import math
    a = math.radians(-angle_deg)
    pts = [(-46, -6), (34, -6), (40, -2), (40, 4), (-8, 4),
           (-12, 30), (-26, 30), (-30, 4), (-46, 4)]
    rot = [(cx + x * math.cos(a) - y * math.sin(a),
            cy + x * math.sin(a) + y * math.cos(a)) for x, y in pts]
    d.polygon(rot, fill=color, outline=(10, 10, 10))
    # muzzle flash direction arrow
    mx, my = rot[1]
    d.line([mx, my, mx + 34 * math.cos(a), my + 34 * math.sin(a)],
           fill=(255, 210, 80), width=3)


# old behaviour
d.text((24, 60), "OLD: cocking pull-back + dip (main only)",
       fill=(255, 150, 130), font=small)
d.text((24, 84), "offhand dead still -> punching look",
       fill=(200, 200, 200), font=small)
for i, (dx, dy, ang) in enumerate([(0, 0, 0), (-26, 14, -14),
                                   (-30, 18, -18), (0, 0, 0)]):
    pistol(150 + dx, 170 + dy, ang, (120, 125, 140))
    d.text((110, 215), "main: back/down/cant", fill=(200, 200, 200),
           font=small)
pistol(360, 170, 0, (90, 95, 110))
d.text((300, 215), "off: static", fill=(200, 200, 200), font=small)
d.line([480, 60, 480, 500], fill=(70, 75, 90), width=2)

# new behaviour: alternating flips over time
d.text((504, 60), "NEW: muzzle flips UP on its own shot",
       fill=(140, 255, 190), font=small)
d.text((504, 84), "alternating L/R every 3 ticks (tan=main, blue=off)",
       fill=(200, 200, 200), font=small)
frames = [(22, 0, "main shot"), (8, 22, "off shot"),
          (22, 8, "main shot"), (8, 22, "off shot")]
for i, (main_ang, off_ang, label) in enumerate(frames):
    x = 580 + (i % 2) * 220
    y = 170 + (i // 2) * 170
    pistol(x - 55, y - (10 if off_ang else 0), off_ang, (150, 170, 200))
    pistol(x + 55, y - (10 if main_ang else 0), main_ang,
           (200, 180, 150))
    d.text((x - 40, y + 48), label, fill=(220, 220, 220), font=small)

d.text((24, 500),
       "no cocking cycle while dual-wielding / prediction line "
       "every shot / camera recoil unchanged",
       fill=(180, 190, 210), font=small)

out = ROOT / "preview_fix384_dual_pistol_recoil.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
