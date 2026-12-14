#!/usr/bin/env python3
"""fix382 preview: kururin roll travel. Asserts wiring. Idempotent."""
import hashlib
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ROLL = (ROOT / "src/main/java/com/example/saomod/ability/RollManager.java").read_text()
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/RollClient.java").read_text()
GLOW = (ROOT / "src/main/java/com/example/saomod/client/SwordGlowRenderer.java").read_text()
NET = (ROOT / "src/main/java/com/example/saomod/network/ModNetwork.java").read_text()

# Duration unchanged (Arc Strike 1.6.23 flip sync), shorter cooldown,
# longer i-frames, sustained speed profile instead of one dash.
assert "DURATION_TICKS = 14" in ROLL
assert "IFRAME_TICKS = 12" in ROLL
assert "COOLDOWN_TICKS = 20" in ROLL
assert "START_SPEED = 0.66" in ROLL and "END_SPEED = 0.36" in ROLL
assert "DASH_SPEED" not in ROLL and "DASH_SPEED" not in CLIENT
assert "speedAt" in ROLL and "speedAt" in CLIENT
assert "STEER_RAD_PER_TICK = 0.12" in ROLL
# Server: steering updates + per-tick sustain, no hurtMarked fight.
assert "lastSteerTick" in ROLL and "onPlayerTick" in ROLL
assert ROLL.count("player.hurtMarked = true") == 1  # initial only
# Client: WASD steering, dust, impulses along roll direction.
assert "tickRollMovement" in CLIENT
assert "keyUp.isDown()" in CLIENT and "keyLeft.isDown()" in CLIENT
assert "ParticleTypes.CLOUD" in CLIENT
assert "rollDirX * forwardX" in CLIENT
assert "arcstrike" in CLIENT  # Arc visual/camera still deferred to
# Flip visual: near-constant angular velocity + mid-flip lift.
assert "progress * 0.65 + smooth * 0.35" in GLOW
assert "Math.sin(progress * Math.PI) * 0.12" in GLOW
# Protocol unchanged (steering reuses RollPacket).
assert '"37-roll1"' in NET

# Speed profile sanity (mirrors RollManager.speedAt).
def speed_at(elapsed):
    t = max(0.0, min(1.0, elapsed / 14))
    eased = 1.0 - (1.0 - t) ** 2
    return 0.66 + (0.36 - 0.66) * eased

dist = sum(speed_at(i) for i in range(14))
assert 6.5 < dist < 8.0, dist
assert speed_at(0) == 0.66 and abs(speed_at(14) - 0.36) < 1e-9
# Steering cap: 14 ticks * 0.12 rad ~ 96 degrees max curve.
assert abs(math.degrees(14 * 0.12) - 96.2) < 0.5

W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
except Exception:
    jp = jps = ImageFont.load_default()

d.text((36, 28), "fix382 ローリング：くるりん移動", font=jp,
       fill=(255, 255, 255))
d.text((36, 72),
       "速度を持続（0.66→0.36）して回転しながら進む／WASDで曲がれる",
       font=jps, fill=(190, 205, 225))
d.text((36, 100),
       "14tick維持（Arc同期）・無敵12tick・クールダウン20tick・土煙",
       font=jps, fill=(150, 170, 195))

# ground
d.rectangle([36, 430, W - 36, 436], fill=(120, 140, 160))
for x in range(60, W - 60, 46):
    d.line([x, 436, x - 16, 462], fill=(70, 85, 105), width=3)

# Curved travel path (steering) with rotating figure along it.
for i in range(9):
    t = i / 8
    cx = 120 + t * 720
    cy = 368 - math.sin(t * math.pi) * 30 - t * t * 60  # curve up
    smooth = t * t * (3 - 2 * t)
    ang = 2 * math.pi * (t * 0.65 + smooth * 0.35)
    hx = cx + math.sin(ang) * 50
    hy = cy - math.cos(ang) * 50
    fx = cx - math.sin(ang) * 50
    fy = cy + math.cos(ang) * 50
    col = (90, 200, 255) if 0 < i < 8 else (255, 210, 90)
    d.line([fx, fy, hx, hy], fill=col, width=7)
    d.ellipse([hx - 13, hy - 13, hx + 13, hy + 13], fill=col)
    # dust
    for k in range(3):
        dx = cx - 26 - k * 14
        dy = 424 - k * 3
        r = 5 + k * 2
        d.ellipse([dx - r, dy - r, dx + r, dy + r],
                  fill=(95, 105, 120))

# speed profile bars
for i in range(14):
    x = 120 + i * 52
    h = speed_at(i) * 130
    d.rectangle([x, 520 - h, x + 34, 520], fill=(70, 160, 220))
d.text((36, 478), "速度", font=jps, fill=(190, 205, 225))

out = ROOT / "preview_fix382_roll_kururin.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest(),
      f"dist={dist:.2f}")
