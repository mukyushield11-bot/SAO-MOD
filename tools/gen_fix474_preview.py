#!/usr/bin/env python3
"""fix474: gun sliding / fixed crouch / prone / dual-pistol
big jump + blink (gauge plan A: mint bar, no ticks, no colour
change). Asserts the wiring in source, draws a mock preview.
Idempotent (same md5 on re-run)."""
import pathlib

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
MM = (ROOT / "src/main/java/com/example/saomod/ability"
      / "MovementManager.java").read_text()
RC = (ROOT / "src/main/java/com/example/saomod/client"
      / "RollClient.java").read_text()
MN = (ROOT / "src/main/java/com/example/saomod/network"
      / "ModNetwork.java").read_text()
GI = (ROOT / "src/main/java/com/example/saomod/item"
      / "GunItem.java").read_text()
RM = (ROOT / "src/main/java/com/example/saomod/ability"
      / "RollManager.java").read_text()

# constants / spec
for needle in [
    "SLIDE_DURATION_TICKS = 20",
    "BLINK_GRACE_TICKS = 30",          # 1.5 s
    "BLINK_DISTANCE = 6.0",
    "Pose.SWIMMING",                   # prone / slide low pose
    "Pose.CROUCHING",                  # fixed crouch
    "setForcedPose",
    "isDualPistols(player)",
    "gunHeld(player)",
]:
    assert needle in MM, needle
# gauge: mint, no ticks / colour change (single fill colour)
assert "0xFF7FFFD4" in RC
assert "BLINK_GRACE_TICKS" in RC
# fresh-press blink (held W from sprint does not trigger)
assert "prevUp" in RC and "fresh" in RC
# slide exit dash vs stop, prone shift stands, space stands
assert "dashLatch" in RC
assert "STANCE_STAND" in RC
# protocol bump + packets appended
assert '"39-slide-prone-blink1"' in MN
assert "MovementPacket" in MN and "MovementVisualPacket" in MN
# prone steadies the gun like crouch
assert "crouchSteady(player)" in GI and "proneSteady" in GI
# shared cooldown with roll
assert "MovementManager.onCooldown" in RM
assert "MovementManager.markCooldown" in RM

W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 26, 34))
d = ImageDraw.Draw(img)
MINT = (127, 255, 212)
WHITE = (235, 238, 245)
GREY = (150, 155, 170)
GROUND = (70, 76, 92)

d.text((24, 16), "fix474 gun sliding / crouch / prone / "
       "dual jump + blink", fill=WHITE)
d.text((24, 38), "sprint+Shift: gun=slide  dual pistols=big jump"
       "  light blade/other=roll", fill=GREY)

# panel 1: slide
x0, y0 = 24, 80
d.rectangle([x0, y0, x0 + 290, y0 + 180], outline=GREY)
d.line([x0 + 10, y0 + 150, x0 + 280, y0 + 150], fill=GROUND, width=3)
# reclined body, feet forward, gun ready
d.line([x0 + 90, y0 + 145, x0 + 150, y0 + 95], fill=WHITE, width=7)
d.ellipse([x0 + 142, y0 + 78, x0 + 166, y0 + 102], fill=WHITE)
d.line([x0 + 90, y0 + 145, x0 + 190, y0 + 140], fill=WHITE, width=6)
d.line([x0 + 150, y0 + 100, x0 + 225, y0 + 92], fill=MINT, width=5)
for i in range(5):
    d.ellipse([x0 + 40 + i * 14, y0 + 138 - i * 3,
               x0 + 52 + i * 14, y0 + 148 - i * 3], fill=GREY)
d.text((x0 + 12, y0 + 158), "SLIDE 20t ~9.7m, shoot ok, no i-frame",
       fill=WHITE)
d.text((x0 + 12, y0 + 8), "Shift held=dash / released=stop",
       fill=GREY)

# panel 2: stance toggle
x0 = 338
d.rectangle([x0, y0, x0 + 290, y0 + 180], outline=GREY)
d.line([x0 + 10, y0 + 150, x0 + 280, y0 + 150], fill=GROUND, width=3)
# crouch figure
d.line([x0 + 60, y0 + 150, x0 + 60, y0 + 112], fill=WHITE, width=6)
d.line([x0 + 60, y0 + 112, x0 + 88, y0 + 92], fill=WHITE, width=7)
d.ellipse([x0 + 82, y0 + 72, x0 + 104, y0 + 94], fill=WHITE)
d.text((x0 + 38, y0 + 158), "fixed crouch", fill=WHITE)
d.text((x0 + 118, y0 + 105), "Shift ->", fill=MINT)
# prone figure
d.line([x0 + 165, y0 + 142, x0 + 245, y0 + 138], fill=WHITE, width=7)
d.ellipse([x0 + 242, y0 + 124, x0 + 264, y0 + 146], fill=WHITE)
d.line([x0 + 245, y0 + 136, x0 + 282, y0 + 132], fill=MINT, width=4)
d.text((x0 + 185, y0 + 158), "prone (steady gun)", fill=WHITE)
d.text((x0 + 12, y0 + 8), "stand Shift->crouch Shift->prone "
       "Shift/Space->stand", fill=GREY)

# panel 3: dual jump + gauge
x0 = 652
d.rectangle([x0, y0, x0 + 284, y0 + 180], outline=GREY)
d.line([x0 + 10, y0 + 150, x0 + 274, y0 + 150], fill=GROUND, width=3)
# airborne figure, pistols both hands
d.line([x0 + 80, y0 + 105, x0 + 80, y0 + 62], fill=WHITE, width=7)
d.ellipse([x0 + 69, y0 + 40, x0 + 91, y0 + 62], fill=WHITE)
d.line([x0 + 80, y0 + 105, x0 + 62, y0 + 132], fill=WHITE, width=6)
d.line([x0 + 80, y0 + 105, x0 + 100, y0 + 130], fill=WHITE, width=6)
d.line([x0 + 80, y0 + 70, x0 + 48, y0 + 58], fill=MINT, width=5)
d.line([x0 + 80, y0 + 70, x0 + 114, y0 + 58], fill=MINT, width=5)
# blink trail to the right
for i in range(7):
    tx = x0 + 130 + i * 20
    d.ellipse([tx, y0 + 66, tx + 6, y0 + 72], fill=MINT)
d.line([x0 + 262, y0 + 105, x0 + 262, y0 + 62], fill=(90, 95, 110),
       width=7)
d.text((x0 + 12, y0 + 158), "big jump, 1.5s grace, fresh WASD=blink 6m",
       fill=WHITE)
d.text((x0 + 12, y0 + 8), "no press = fall in place", fill=GREY)

# gauge mock (plan A): mint bar under crosshair, shrink from right
gx, gy, gw = W // 2 - 126, 330, 252
d.text((gx, gy - 26), "blink gauge A (no ticks, no colour change):",
       fill=GREY)
for row, frac in enumerate([1.0, 0.66, 0.33]):
    y = gy + row * 26
    d.rectangle([gx - 2, y - 2, gx + gw + 2, y + 10],
                fill=(10, 10, 14))
    d.rectangle([gx, y, gx + gw, y + 8], fill=(28, 60, 50))
    d.rectangle([gx, y, gx + int(gw * frac), y + 8], fill=MINT)
    d.text((gx + gw + 14, y - 2), f"{frac * 1.5:.2f}s", fill=GREY)
# crosshair above gauge
cx, cy = W // 2, gy - 52
d.line([cx - 10, cy, cx + 10, cy], fill=WHITE, width=2)
d.line([cx, cy - 10, cx, cy + 10], fill=WHITE, width=2)

d.text((24, H - 44), "protocol 39-slide-prone-blink1 (same jar "
       "for all players), no ZIP", fill=GREY)
d.text((24, H - 24), "Arc Strike: slide/prone/jump body animation "
       "is Arc side; SAO = movement+pose+gauge, tilt fallback "
       "only without Arc", fill=GREY)

out = ROOT / "preview_fix474_slide_prone_blink.png"
img.save(out)
print(out)
