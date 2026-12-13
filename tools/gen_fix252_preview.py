# fix252 preview: bullet circle pulses (expands/shrinks repeatedly),
# large swing while moving/running; sniper crouch+ADS only original..x2.
# Reads pulse constants from GunItem.java and asserts the wiring.
from PIL import Image, ImageDraw, ImageFont
import math, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()

def const(name):
    m = re.search(name + r" = ([\d.]+)F", src)
    assert m, name + " missing"
    return float(m.group(1))

BASE = const("BULLET_CIRCLE_BASE_SPREAD_DEG")
PERIOD = const("BULLET_CIRCLE_PULSE_PERIOD_TICKS")
BEXTRA = const("BULLET_CIRCLE_PULSE_BASE_EXTRA")
MEXTRA = const("BULLET_CIRCLE_PULSE_MOVE_EXTRA")
MAXEXTRA = const("BULLET_CIRCLE_PULSE_MAX_EXTRA")
SNIPER = const("BULLET_CIRCLE_PULSE_SNIPER_EXTRA")
assert "factor * pulse" in src, "pulse not applied to spread"
assert "sniperCrouchAds" in src and PERIOD == 20.0
assert SNIPER == 1.0, "sniper crouch ADS must stay original..x2"

def extra(move):
    return min(MAXEXTRA, BEXTRA + move * MEXTRA)

# (label, movementAmp, base spread deg before pulse, pulse extra, note)
# base spreads approx from fix250 state table (still 7 / walk 17.5 /
# sprint 29.4); sniper crouch+ADS converged base ~0.2 deg.
ROWS = [
    ("静止", BASE * 1.0, extra(0.0)),
    ("歩行", BASE * 2.5, extra(1.0)),
    ("走行", BASE * 4.2, extra(1.72)),
    ("スナイパー\nしゃがみADS", 0.2, SNIPER),
]
for name, base, ex in ROWS:
    print(name.replace("\n", ""), f"{base:.1f}° -> {base*(1+ex):.1f}° (x{1+ex:.1f})")
assert extra(1.72) > SNIPER, "others must pulse larger than sniper cap"

W, H = 1280, 990
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
TEAL = (0x2E, 0xE6, 0xC8)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "バレットサークル拡大縮小を繰り返す（fix252）", font=font, fill="white")
d.text((W - 520, 20), "1秒周期・他は大きく脈動", font=small, fill=(0xB8, 0xDC, 0xF2))

phases = [("最小（元）", -math.pi / 2), ("拡大中", 0.0),
          ("最大", math.pi / 2), ("縮小中", math.pi)]
y = 84
for name, base, ex in ROWS:
    # scale so max circle radius = 78px in every row (ratio exact)
    scale = 78.0 / min(40.0, base * (1 + ex))
    d.multiline_text((24, y + 52), name, font=small, fill=(0x14, 0x2A, 0x3A))
    d.text((24, y + 112), f"元～{1+ex:.1f}倍", font=tiny, fill=(0x14, 0x2A, 0x3A))
    for i, (label, ph) in enumerate(phases):
        cx, cy = 320 + i * 245, y + 86
        wave = 0.5 + 0.5 * math.sin(ph)
        deg = min(40.0, base * (1 + ex * wave))
        r = deg * scale
        for gg in (1.0, 1 + ex):
            gr = min(40.0, base * gg) * scale
            d.ellipse([cx - gr, cy - gr, cx + gr, cy + gr],
                      outline=(255, 255, 255, 110), width=1)
        dots = max(48, min(192, int(r) * 2))
        for k in range(dots):
            ang = math.pi * 2 * k / dots
            x, yy = cx + math.cos(ang) * r, cy + math.sin(ang) * r
            d.rectangle([x, yy, x + 2, yy + 2], fill=TEAL + (255,))
        d.line([cx - 7, cy, cx + 7, cy], fill="white", width=2)
        d.line([cx, cy - 7, cx, cy + 7], fill="white", width=2)
        d.text((cx - 42, cy + 84), f"{label} {deg:.1f}°", font=tiny,
               fill=(0x14, 0x2A, 0x3A))
    y += 196

d.rectangle([24, y + 4, W - 24, H - 20], fill=(255, 255, 255, 215))
lines = [
    "1秒周期で元の大きさ→拡大→縮小を繰り返す（静止 元～1.6倍／歩行 元～3.0倍／走行 元～3.6倍（合計40°で頭打ち））",
    "スナイパー（対物含む）しゃがみADSだけ 元～2.0倍に収まる。土台の円も収束済みで命中率が一番高い",
    "最小の瞬間に撃つと元の大きさ。表示だけでなく着弾もその瞬間の円の中に散る（白い円＝最小・最大ガイド）",
]
for i, s in enumerate(lines):
    d.text((44, y + 18 + i * 28), s, font=small, fill=(0x22, 0x33, 0x44))

out = ROOT / "preview_fix252_bullet_circle_pulse.png"
img.save(out)
print(out)
