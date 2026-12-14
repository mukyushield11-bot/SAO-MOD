#!/usr/bin/env python3
"""fix302 preview: bullet-circle motion slowed (feel/size unchanged).

Simulates the actual formulas: pulse (period 20->40 ticks) and the
centre wander (target periods roughly doubled, jitter halved and
glided over 4 ticks). Asserts the constants in GunItem/ClientSetup.
Idempotent.
"""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
gun = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
client = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
assert "BULLET_CIRCLE_PULSE_PERIOD_TICKS = 40.0F" in gun
assert "long period = fullScreen ? 5L" in gun
assert ": crouching ? 40L" in gun and ": amp < 0.15F ? 24L" in gun
assert ": amp < 0.7F ? 14L" in gun and ": amp < 1.2F ? 10L : 6L" in gun
assert "jitterPoint(seed, jitterSegment, jitterAmp)" in gun
assert "* 0.5;" in gun  # jitter amplitude halved
assert "mc.player.tickCount + partialTick" in client
# sizes / amplitudes untouched
assert "BULLET_CIRCLE_BASE_SPREAD_DEG = 7.0F" in gun
assert "BULLET_CIRCLE_PULSE_MAX_EXTRA = 2.6F" in gun

MASK = (1 << 64) - 1

def splitmix64(x):
    x = (x + 0x9E3779B97F4A7C15) & MASK
    x = ((x ^ (x >> 30)) * 0xBF58476D1CE4E5B9) & MASK
    x = ((x ^ (x >> 27)) * 0x94D049BB133111EB) & MASK
    return x ^ (x >> 31)

def unit(h):
    return ((h >> 11) * 2.0 ** -53)

def wander_rect(seed, seg, half_yaw, half_pitch):
    h1 = splitmix64((seed + seg * 0x9E3779B97F4A7C15) & MASK)
    h2 = splitmix64(h1)
    return ((unit(h1) * 2 - 1) * half_yaw,
            (unit(h2) * 2 - 1) * half_pitch)

def centre(t, period):
    seg = math.floor(t / period)
    frac = (t - seg * period) / period
    smooth = frac * frac * (3 - 2 * frac)
    a = wander_rect(12345, seg, 50.0, 33.0)
    b = wander_rect(12345, seg + 1, 50.0, 33.0)
    return (a[0] + (b[0] - a[0]) * smooth,
            a[1] + (b[1] - a[1]) * smooth)

W, H = 1280, 720
img = Image.new("RGB", (W, H), (24, 30, 38))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 24)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
except OSError:
    jp = jps = ImageFont.load_default()

d.rectangle([0, 0, W, 56], fill=(12, 14, 18))
d.text((18, 13), "fix302  バレットサークルの動きをゆっくりに（大きさ・振れ幅はそのまま）",
       font=jp, fill=(255, 255, 255))
TEAL = (46, 230, 200)
GRAY = (140, 150, 160)

# --- left: pulse radius over 4 seconds, walking (extra 2.0) ---
d.text((30, 76), "拡縮（歩行時・4秒間）  灰=旧1秒周期 / 青緑=新2秒周期",
       font=jps, fill=(230, 240, 245))
gx, gy, gw, gh = 40, 120, 560, 240
d.rectangle([gx, gy, gx + gw, gy + gh], outline=(90, 100, 110))
for period, color in [(20, GRAY), (40, TEAL)]:
    pts = []
    for i in range(gw):
        t = i / gw * 80  # 80 ticks = 4 s
        wave = 0.5 + 0.5 * math.sin(2 * math.pi * t / period)
        r = 1.0 + 2.0 * wave  # x1.0 .. x3.0 walking
        pts.append((gx + i, gy + gh - (r - 0.8) / 2.6 * gh))
    d.line(pts, fill=color, width=3)
for sec in range(5):
    x = gx + sec * gw // 4
    d.line([x, gy + gh, x, gy + gh + 6], fill=GRAY)
    d.text((x - 8, gy + gh + 10), f"{sec}s", font=jps, fill=GRAY)

# --- right: sprint centre path over 2 seconds ---
d.text((660, 76), "疾走時の中心の軌跡（2秒間・画面全体）  灰=旧 / 青緑=新",
       font=jps, fill=(230, 240, 245))
sx, sy, sw, sh = 660, 120, 560, 240
d.rectangle([sx, sy, sx + sw, sy + sh], outline=(90, 100, 110))
d.line([sx + sw // 2, sy, sx + sw // 2, sy + sh], fill=(60, 70, 80))
d.line([sx, sy + sh // 2, sx + sw, sy + sh // 2], fill=(60, 70, 80))
for period, color in [(2, GRAY), (5, TEAL)]:
    pts = []
    for i in range(161):
        t = i / 160 * 40  # 40 ticks = 2 s
        cx, cy = centre(t, period)
        pts.append((sx + sw / 2 + cx / 55 * sw / 2,
                    sy + sh / 2 + cy / 38 * sh / 2))
    d.line(pts, fill=color, width=3)
    ex, ey = pts[-1]
    d.ellipse([ex - 26, ey - 26, ex + 26, ey + 26], outline=color, width=3)
d.text((sx + sw // 2 - 30, sy + sh + 10), "＋ 照準", font=jps, fill=GRAY)

# --- bottom: period table ---
rows = [
    ("拡縮の周期", "1.0秒", "2.0秒"),
    ("中心の移動目標（静止）", "12tickごと", "24tickごと"),
    ("中心の移動目標（歩行）", "7tickごと", "14tickごと"),
    ("中心の移動目標（疾走・画面全体）", "2tickごと", "5tickごと"),
    ("中心の移動目標（しゃがみ）", "24tickごと", "40tickごと"),
    ("細かい震え", "毎tick跳ぶ", "半分の振れ幅で4tickかけて滑らかに"),
    ("描画", "tick刻み（20fps）", "フレーム補間（滑らか）"),
]
ty = 430
d.text((30, ty - 34), "変更点（速さだけ。円の大きさ・広がり方・画面の端まで行く範囲は従来通り）",
       font=jps, fill=(230, 240, 245))
for label, old, new in rows:
    d.text((40, ty), label, font=jps, fill=(220, 230, 235))
    d.text((520, ty), old, font=jps, fill=GRAY)
    d.text((760, ty), "→  " + new, font=jps, fill=TEAL)
    ty += 34

out = ROOT / "preview_fix302_bullet_circle_slow.png"
img.save(out)
print(out)
