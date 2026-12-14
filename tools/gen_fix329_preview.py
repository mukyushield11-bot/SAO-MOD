#!/usr/bin/env python3
"""fix329 preview: dual pistols (alternating special motion) and
lightblade + offhand pistol X combo. Schematic only.
Asserts Java wiring. Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
GUN = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
HANDS = (ROOT / "src/main/java/com/example/saomod/ability/GunHands.java").read_text()
ABILITY = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()

# offhand: pistols only (sniper / assault rifle etc. bounced back)
assert "offhandGunAllowed" in GUN
assert "GunClass.HANDGUN" in GUN and "GunClass.LIGHTBLADE" in GUN
assert "relocateOffhandGun" in HANDS
assert "オフハンドに持てる銃はピストルのみ" in HANDS
# dual pistols: alternating, loaded rounds, damage +1, hold/mash lease
assert "isDualPistols" in GUN
assert "DUAL_PISTOL_INTERVAL_TICKS = 3" in GUN
assert "DUAL_PISTOL_DAMAGE_BONUS = 1.0F" in GUN
assert "DUAL_PISTOL_INPUT_LEASE_TICKS = 7" in GUN
assert "magazineOf(main) + magazineOf(off)" in GUN
assert "gunDamage(stack) + damageBonus" in GUN
assert "state.nextMain" in GUN
# mash clicks send input too; recoil cadence follows the motion
assert "isDualPistols(mc.player)" in CLIENT
assert "DUAL_PISTOL_INTERVAL_TICKS" in CLIENT
# X combo only for lightblade + offhand pistol, full sequence
assert "isLightbladePistol(player)" in ABILITY
assert "startLightbladePistolCombo" in ABILITY
assert "ソニックリープ" in ABILITY and "ヴォーパル・ストライク" in ABILITY
assert "firePistolShot(player," in ABILITY
assert "StarburstSpinPacket(" in ABILITY
assert "elapsed >= 28" in ABILITY
# dual reload queues the second pistol
assert "secondStack" in GUN and "もう片方リロード中" in GUN

SS = 3
W, H = 1280, 760
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    x_lo, x_hi = sorted((box[0], box[2]))
    y_lo, y_hi = sorted((box[1], box[3]))
    d.rectangle([x_lo * SS, y_lo * SS, x_hi * SS, y_hi * SS], **k)


def line(xy, **k):
    d.line([(x * SS, y * SS) for x, y in xy], **k)


def pistol(x, y, flip=False, color=(0x2A, 0x2A, 0x2A)):
    """Simple pistol silhouette pointing right (or left if flip)."""
    s = -1 if flip else 1
    rect([x, y, x + s * 86, y + 20], fill=color)              # slide
    rect([x + s * 62, y + 20, x + s * 86, y + 30], fill=color)
    line([(x + s * 18, y + 20), (x + s * 6, y + 66)], fill=color, width=16 * SS)
    rect([x + s * 80, y - 8, x + s * 88, y], fill=color)      # sight


def figure(cx, top, scale=1.0):
    hx, hy = cx, top
    rect([hx - 26, hy, hx + 26, hy + 52], fill=(0xE8, 0xC8, 0xA0))
    rect([hx - 34, hy + 52, hx + 34, hy + 150], fill=(0x3A, 0x5A, 0x8C))
    rect([hx - 32, hy + 150, hx - 4, hy + 240], fill=(0x2E, 0x3A, 0x5E))
    rect([hx + 4, hy + 150, hx + 32, hy + 240], fill=(0x2E, 0x3A, 0x5E))


rect([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
text((24, 14), "二丁拳銃＋光剣ピストルX（fix329）", F(28), fill="white")
text((W - 520, 22), "オフハンドの銃はピストルのみ／SR・AR二本持ち不可",
     F(18, False), fill=(0xB8, 0xDC, 0xF2))

# --- left panel: dual pistols alternating ---
x0, y0, pw, ph = 32, 96, 592, 470
rect([x0, y0, x0 + pw, y0 + ph], fill=(0x87, 0xB5, 0xD6))
rect([x0, y0 + ph - 110, x0 + pw, y0 + ph], fill=(0x5E, 0x8C, 0x4A))
rect([x0, y0, x0 + pw, y0 + ph], outline=(0x11, 0x11, 0x11), width=3 * SS)
figure(x0 + 190, y0 + 90)
pistol(x0 + 215, y0 + 150)                 # main hand
pistol(x0 + 165, y0 + 190, flip=True)      # offhand
# alternating shot tracers + numbers
for i in range(6):
    main_side = i % 2 == 0
    sx = x0 + 310 if main_side else x0 + 70
    sy = y0 + 158 if main_side else y0 + 198
    tx = x0 + 540 if main_side else x0 + 30
    ty = sy - 18 - i * 14
    line([(sx, sy), (tx, ty)], fill=(0xFF, 0xD2, 0x4D), width=3 * SS)
    text((tx - 8 if main_side else tx - 4, ty - 30), str(i + 1),
         F(20), fill=(0xFF, 0xD2, 0x4D))
text((x0 + 18, y0 + ph + 16), "二丁拳銃：左長押し／連打で交互連射",
     F(24), fill=(0x7D, 0xE0, 0x8A))
text((x0 + 18, y0 + ph + 52),
     "片手1発ずつ・装填数分・威力+1（止めると残弾保持）",
     F(19, False), fill=(0xE8, 0xF4, 0xFA))

# --- right panel: lightblade + pistol X sequence ---
x1 = x0 + pw + 24
rect([x1, y0, x1 + pw, y0 + ph], fill=(0x3A, 0x44, 0x66))
rect([x1, y0 + ph - 110, x1 + pw, y0 + ph], fill=(0x2E, 0x3A, 0x2E))
rect([x1, y0, x1 + pw, y0 + ph], outline=(0x11, 0x11, 0x11), width=3 * SS)
steps = ["ソニック\nリープ", "ピストル\n3発", "頭から回転\n突っ込む",
         "ヴォーパル\nストライク"]
for i, label in enumerate(steps):
    cx = x1 + 78 + i * 148
    cy = y0 + 190
    # motion arc
    for k in range(25):
        a = math.pi * (0.15 + 0.7 * k / 24)
        px, py = cx + math.cos(a) * 52, cy - math.sin(a) * 62
        rect([px, py, px + 4, py + 4], fill=(0x7D, 0xE0, 0xFF))
    if i == 1:
        pistol(cx - 40, cy - 10)
        for j in range(3):
            line([(cx + 52, cy), (cx + 86, cy - 18 + j * 16)],
                 fill=(0xFF, 0xD2, 0x4D), width=3 * SS)
    elif i == 2:
        # somersault circle arrow
        for k in range(40):
            a = math.pi * 2 * k / 40
            px, py = cx + math.cos(a) * 34, cy + math.sin(a) * 34
            rect([px, py, px + 5, py + 5], fill=(0xFF, 0x9A, 0x3D))
        rect([cx - 14, cy - 30, cx + 14, cy - 2], fill=(0xE8, 0xC8, 0xA0))
        rect([cx - 18, cy - 2, cx + 18, cy + 52], fill=(0x3A, 0x5A, 0x8C))
    else:
        # light blade
        line([(cx - 30, cy + 34), (cx + 44, cy - 44)],
             fill=(0xB8, 0xF2, 0xFF), width=9 * SS)
        line([(cx - 30, cy + 34), (cx + 44, cy - 44)],
             fill="white", width=4 * SS)
    for j, ln in enumerate(label.split("\n")):
        text((cx - 52, cy + 86 + j * 26), ln, F(19), fill="white")
    if i < 3:
        text((cx + 62, cy - 14), "▶", F(26), fill=(0xFF, 0xD2, 0x4D))
text((x1 + 18, y0 + ph + 16), "光剣＋オフハンドピストル：Xで特殊モーション",
     F(24), fill=(0x7D, 0xE0, 0x8A))
text((x1 + 18, y0 + ph + 52),
     "この組み合わせのときだけX（ピストル3発装填が必要）",
     F(19, False), fill=(0xE8, 0xF4, 0xFA))

text((32, H - 44),
     "Rリロードは二丁とも順番に装填／プロトコル変更なし・ZIP不要",
     F(19, False), fill=(0xB8, 0xDC, 0xF2))

out = ROOT / "preview_fix329_dual_pistols.png"
img = img.resize((W, H), Image.LANCZOS)
img.save(out)
print(out)
