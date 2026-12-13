# fix250 preview: bullet circle same (larger) size for every gun.
# Reads the unified base spread from GunItem.java and asserts the
# per-gun spread / per-scope ADS factor are gone, then draws the
# circle at true angular scale (FOV 70) against the old per-gun sizes.
from PIL import Image, ImageDraw, ImageFont
import math, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
m = re.search(r"BULLET_CIRCLE_BASE_SPREAD_DEG = ([\d.]+)F", src)
assert m, "unified base spread constant missing"
BASE = float(m.group(1))
assert "return BULLET_CIRCLE_BASE_SPREAD_DEG * aimFactor" in src
assert "case HIGH -> 0.18F" not in src, "per-scope ADS factor still present"
OLD = [("スナイパー", 0.4), ("ハンドガン", 2.5), ("アサルトライフル", 3.0),
       ("SMG", 4.0), ("LMG", 5.0), ("ショットガン", 6.0)]
assert BASE > max(v for _, v in OLD), "new circle must be larger than old max"

W, H = 1280, 830
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
TEAL = (0x2E, 0xE6, 0xC8)

d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "バレットサークル全銃同じ大きさ（fix250）", font=font, fill="white")
d.text((W - 430, 20), "基準7.0°・ADS倍率も全銃共通", font=small, fill=(0xB8, 0xDC, 0xF2))

# Left: in-game mock at true angular scale for a 430px-high view, FOV 70.
vx, vy, vw, vh = 24, 96, 760, 430
d.rectangle([vx, vy, vx + vw, vy + vh], fill=(0x87, 0xB5, 0xD9))
d.rectangle([vx, vy + vh * 0.62, vx + vw, vy + vh], fill=(0x6E, 0x9E, 0x52))
d.rectangle([vx, vy, vx + vw, vy + vh], outline=(0x22, 0x22, 0x22), width=3)
focal = (vh / 2.0) / math.tan(math.radians(35.0))
px_per_deg = focal / 57.2958
cx, cy = vx + vw // 2, vy + vh // 2
# old per-gun circles, concentric, faint
for name, deg in OLD:
    r = max(3, deg * px_per_deg)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(255, 255, 255, 120), width=1)
# new circle as game dots
r_new = BASE * px_per_deg
dots = max(48, min(192, int(r_new) * 2))
for i in range(dots):
    a = math.pi * 2 * i / dots
    x, y = cx + math.cos(a) * r_new, cy + math.sin(a) * r_new
    d.rectangle([x, y, x + 2, y + 2], fill=TEAL + (255,))
d.line([cx - 8, cy, cx + 8, cy], fill="white", width=2)
d.line([cx, cy - 8, cx, cy + 8], fill="white", width=2)
d.text((vx + 12, vy + 10), "静止・腰だめ（白い円＝今までの銃ごとの大きさ）",
       font=small, fill=(0x14, 0x2A, 0x3A))
d.text((vx + 12, vy + vh - 32), "ティール＝fix250：どの銃でもこの大きさ",
       font=small, fill=(0x0B, 0x3D, 0x33))

# Right: old sizes vs new, same scale.
rx = 820
d.text((rx, 96), "今まで（銃ごとにバラバラ）", font=small, fill=(0x22, 0x33, 0x44))
y = 140
for name, deg in OLD:
    r = max(3, deg * px_per_deg)
    ccx, ccy = rx + 46, y + 20
    d.ellipse([ccx - r, ccy - r, ccx + r, ccy + r], outline=(0x33, 0x44, 0x55), width=2)
    d.text((rx + 100, y + 8), f"{name} {deg:.1f}°", font=small, fill=(0x22, 0x33, 0x44))
    y += 52
y += 6
d.text((rx, y), "fix250（全銃共通・大きく）", font=small, fill=(0x22, 0x33, 0x44))
y += 44
ccx, ccy = rx + 46, y + 20
for i in range(dots):
    a = math.pi * 2 * i / dots
    x, yy = ccx + math.cos(a) * r_new, ccy + math.sin(a) * r_new
    d.rectangle([x, yy, x + 2, yy + 2], fill=TEAL + (255,))
d.text((rx + 100, y + 8), f"全銃 {BASE:.1f}°", font=small, fill=(0x22, 0x33, 0x44))

# Bottom: state table (same for every gun).
ty = 592
d.rectangle([24, ty, W - 24, ty + 206], fill=(255, 255, 255, 210))
d.text((44, ty + 14), "状態による変化は従来通り（全銃同じ）", font=small, fill=(0x22, 0x33, 0x44))
rows = [("静止・腰だめ", BASE), ("しゃがみ", BASE * 0.55),
        ("ADS開始", BASE * 0.35), ("ADS収束", BASE * 0.35 * 0.12),
        ("歩行中", BASE * 2.5)]
x = 44
for label, deg in rows:
    r = min(58, max(3, deg * px_per_deg))
    ccx, ccy = x + 62, ty + 122
    nd = max(24, min(192, int(r) * 2))
    for i in range(nd):
        a = math.pi * 2 * i / nd
        xx, yy = ccx + math.cos(a) * r, ccy + math.sin(a) * r
        d.rectangle([xx, yy, xx + 2, yy + 2], fill=TEAL + (255,))
    d.text((x, ty + 44), f"{label} {deg:.2f}°", font=tiny, fill=(0x22, 0x33, 0x44))
    x += 248
d.text((44, ty + 206 - 28), "実際の着弾もこの円の中に散る（表示だけ大きくしたのではない）",
       font=tiny, fill=(0x55, 0x66, 0x77))

out = ROOT / "preview_fix250_bullet_circle.png"
img.save(out)
print(out, "base", BASE, "radius_px", round(r_new, 1))
