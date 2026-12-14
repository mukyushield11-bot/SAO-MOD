#!/usr/bin/env python3
"""fix346 preview: first-person gun low in the right corner.

Asserts the hip-pose wiring in ClientSetup (right/down/farther
offset blended out by adsBlend, arms following, offhand pistol
mirrored) and draws preview_fix346_gun_firstperson.png: before /
after first-person screens, centre open in the after shot.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
setup = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/client/ClientSetup.java"),
    encoding="utf-8").read()
assert "fix346" in setup
assert "double hip = 1.0 - adsBlend" in setup
assert "double hipX = handgun ? 0.09 : 0.14" in setup
assert "double hipY = handgun ? -0.09 : -0.12" in setup
assert "-0.08 * hip" in setup
assert "offSide * 0.10, -0.10, -0.08" in setup
assert "0.10 * hip" in setup and "0.13 * hip" in setup
# ADS pose and rifle-scope hiding are unchanged.
assert "double inward = handgun ? 0.34 : 0.18" in setup
assert "isRifle(gun) && adsBlend > 0.6F" in setup

W, H = 1180, 600
im = Image.new("RGBA", (W, H), (34, 34, 42, 255))
d = ImageDraw.Draw(im)
d.text((24, 16), "fix346: first-person gun low in the right corner",
       fill=(240, 240, 240))
d.text((24, 38), "hip: right + down + farther (smaller), centre open; "
                 "ADS blends back to the fix99 pose",
       fill=(180, 185, 200))


def screen(x, y, w, h, label):
    # sky / ground / buildings backdrop
    d.rectangle([x, y, x + w, y + h * 0.55], fill=(150, 180, 205))
    d.rectangle([x, y + h * 0.55, x + w, y + h], fill=(150, 125, 95))
    d.rectangle([x + w * 0.08, y + h * 0.30, x + w * 0.34, y + h * 0.62],
                fill=(190, 160, 125))
    d.rectangle([x + w * 0.62, y + h * 0.24, x + w * 0.92, y + h * 0.62],
                fill=(175, 145, 115))
    d.rectangle([x, y, x + w, y + h], outline=(230, 230, 230), width=2)
    d.text((x + 8, y + 6), label, fill=(30, 30, 36))
    # crosshair
    cx, cy = x + w // 2, y + h // 2
    d.line([cx - 12, cy, cx + 12, cy], fill=(255, 255, 255), width=2)
    d.line([cx, cy - 12, cx, cy + 12], fill=(255, 255, 255), width=2)
    return cx, cy


def gun(cx, cy, scale, colour=(235, 238, 245)):
    # simple rifle silhouette pointing up-left from the grip
    pts = [(0, 0), (-150, -70), (-205, -78), (-212, -58), (-160, -38),
           (-120, -30), (-105, 18), (-82, 20), (-78, -18), (-30, -8),
           (-18, 42), (8, 42)]
    pts = [(cx + px * scale, cy + py * scale) for px, py in pts]
    d.polygon(pts, fill=colour, outline=(40, 45, 60))
    d.ellipse([cx - 60 * scale, cy - 30 * scale,
               cx - 25 * scale, cy + 5 * scale], fill=(60, 140, 230))


# before: big gun reaching into the centre
screen(40, 90, 520, 400, "before (hip)")
gun(520, 470, 1.25)
# after: smaller, low right corner, centre clear
screen(620, 90, 520, 400, "after (hip, fix346)")
gun(1105, 495, 0.92)
d.ellipse([880 - 55, 290 - 55, 880 + 55, 290 + 55],
          outline=(80, 230, 180), width=3)
d.text((800, 505), "centre open", fill=(80, 230, 180))
d.text((40, 520), "arms follow the gun; offhand pistol mirrors to the "
                  "lower-left; cocking / reload motions unchanged",
       fill=(180, 185, 200))
d.text((40, 545), "rifle ADS still hides the gun behind the scope; "
                  "handgun ADS still comes toward centre",
       fill=(180, 185, 200))

out = os.path.join(ROOT, "preview_fix346_gun_firstperson.png")
im.save(out)
print(out)
