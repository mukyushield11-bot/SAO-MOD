#!/usr/bin/env python3
"""fix358 preview: sprint + sneak roll. Asserts wiring. Idempotent."""
import hashlib
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ROLL = (ROOT / "src/main/java/com/example/saomod/ability/RollManager.java").read_text()
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/RollClient.java").read_text()
NET = (ROOT / "src/main/java/com/example/saomod/network/ModNetwork.java").read_text()

assert "DURATION_TICKS = 14" in ROLL
assert "IFRAME_TICKS = 10" in ROLL
assert "COOLDOWN_TICKS = 24" in ROLL
assert "LivingAttackEvent" in ROLL and "setCanceled(true)" in ROLL
assert "StarburstSpinPacket" in ROLL
assert "TRACKING_ENTITY.with" in ROLL
assert "keyShift.isDown()" in CLIENT and "prevSprinting" in CLIENT
assert "RollPacket" in CLIENT and "arcstrike" in CLIENT
assert "MovementInputUpdateEvent" in CLIENT
assert '"37-roll1"' in NET and "RollPacket.class" in NET
assert NET.count("registerMessage") >= 28

W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
except Exception:
    font = small = jp = jps = ImageFont.load_default()

d.text((36, 28), "fix358 ローリング", font=jp, fill=(255, 255, 255))
d.text((36, 72), "走ってる時にしゃがみ（Shift）で前方へ前転ダッシュ",
       font=jps, fill=(190, 205, 225))

# ground
d.rectangle([36, 430, W - 36, 436], fill=(120, 140, 160))
for x in range(60, W - 60, 46):
    d.line([x, 436, x - 16, 462], fill=(70, 85, 105), width=3)

# roll sequence: stick figure rotating forward, moving right
for i in range(7):
    t = i / 6
    cx = 130 + t * 700
    cy = 360 - math.sin(t * math.pi) * 46
    ang = 2 * math.pi * (t * t * (3 - 2 * t))  # eased forward flip
    # body axis (head dir) rotates forward (clockwise, moving right)
    hx = cx + math.sin(ang) * 52
    hy = cy - math.cos(ang) * 52
    fx = cx - math.sin(ang) * 52
    fy = cy + math.cos(ang) * 52
    col = (90, 200, 255) if 0 < i < 6 else (255, 210, 90)
    d.line([fx, fy, hx, hy], fill=col, width=9)
    d.ellipse([hx - 15, hy - 15, hx + 15, hy + 15],
              outline=col, width=6)
    # tucked limbs
    mx, my = (hx + fx) / 2, (hy + fy) / 2
    d.line([mx, my, mx + 30 * math.cos(ang), my + 30 * math.sin(ang)],
           fill=col, width=6)
    d.text((cx - 12, 468), f"{int(t * 14)}t", font=small,
           fill=(170, 185, 205))

# i-frame arc
d.arc([250, 215, 760, 470], start=180, end=360,
      fill=(90, 255, 170), width=4)
d.text((392, 196), "攻撃無敵 10tick", font=jps, fill=(90, 255, 170))

d.text((36, 492),
       "14tickで1回転 / ダッシュ0.85 / クールダウン24tick / "
       "Arc Strike併用時は二重回転なし / プロトコル 37-roll1",
       font=jps, fill=(190, 205, 225))

out = ROOT / "preview_fix358_roll.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
