#!/usr/bin/env python3
"""Preview: compact GGO UI + per-world HP/MP + UW-only S gesture.

Preview only for the visual layer (standing preview-first rule).
Logic already implemented in fix504 is asserted against src/:
HP always on, Stacia indicator/S gesture UW-only, MP bar follows
the magic world gate. GGO/ALO/UW dimensions do not exist yet.
"""
import hashlib
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
hp = (ROOT / "src/main/java/com/example/saomod/client/HpHud.java").read_text(encoding="utf-8")
target = (ROOT / "src/main/java/com/example/saomod/client/TargetInfoHud.java").read_text(encoding="utf-8")
world = (ROOT / "src/main/java/com/example/saomod/world/WorldKind.java").read_text(encoding="utf-8")
client = (ROOT / "src/main/java/com/example/saomod/magic/AloMagicClient.java").read_text(encoding="utf-8")
dims = sorted(p.name for p in (ROOT / "src/main/resources/data/saomod/dimension").glob("*.json"))
assert dims == ["aincrad.json"], dims
assert "always ON" in hp and "toggle()" not in hp
assert "staciaVisible" in target and "UNDERWORLD" in world
assert "magicAllowedHere" in client

W, H = 1920, 1380
BG = (10, 13, 19); INK = (240, 244, 250); MUT = (165, 176, 194)
BLUE = (64, 156, 255); TEAL = (72, 224, 208); RED = (232, 64, 64)
GOLD = (246, 199, 94); PURPLE = (225, 79, 216); CYAN = (90, 210, 255)
PANEL = (14, 18, 26, 224); LINE = (120, 140, 170, 100)
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img, "RGBA")

def F(size, bold=False):
    return ImageFont.truetype(FB if bold else FR, size)

def txt(x, y, s, size=24, col=INK, bold=False, anchor="la"):
    d.text((x, y), s, font=F(size, bold), fill=col, anchor=anchor)

def panel(x, y, w, h, fill=PANEL, outline=LINE):
    d.rectangle([x + 5, y + 6, x + w + 5, y + h + 6], fill=(0, 0, 0, 90))
    d.rectangle([x, y, x + w, y + h], fill=fill, outline=outline, width=1)

txt(56, 36, "GGO UI コンパクト版 ＋ 世界別HP/MP ＋ UWだけS演出", 46, INK, True)
txt(56, 98, "見た目はプレビュー（承認後に実装）。HP常時ON・ステイシアUW限定・MP表示ゲートの判定ロジックはfix504で実装済み", 25, MUT)

# ---------- compact GGO scene ----------
sx, sy, sw, sh = 50, 150, 1820, 620
for i in range(sh):
    t = i / sh
    c = tuple(round(a + (b - a) * t) for a, b in zip((46, 56, 72), (16, 18, 24)))
    d.line([(sx, sy + i), (sx + sw, sy + i)], fill=c)
d.rectangle([sx, sy + sh - 130, sx + sw, sy + sh], fill=(32, 30, 28))
d.rounded_rectangle([sx, sy, sx + sw, sy + sh], 12, outline=(255, 255, 255, 60), width=2)
txt(sx + 24, sy + 18, "GGO（コンパクト：前回比およそ7割の占有面積）", 24, INK, True)

# corner micro-HUD, smaller than previous preview
for i, (name, frac) in enumerate([("HASHIMOTO", .82), ("SINON", .64)]):
    y = sy + 58 + i * 30
    d.ellipse([sx + 24, y, sx + 42, y + 18], outline=INK, width=2)
    txt(sx + 50, y - 2, name, 15, INK, True)
    d.rectangle([sx + 50, y + 19, sx + 150, y + 23], fill=(255, 255, 255, 60))
    d.rectangle([sx + 50, y + 19, sx + 50 + 100 * frac, y + 23], fill=BLUE)
hx, hy = sx + sw - 218, sy + 54
d.rectangle([hx, hy, hx + 190, hy + 62], fill=(178, 30, 38, 235))
txt(hx + 12, hy + 7, "♥ 132", 24, INK, True); txt(hx + 104, hy + 15, "bpm", 15, INK)
pts = [(hx + 12 + i * 4, hy + 52 - (18 if i % 10 == 4 else 3)) for i in range(42)]
d.line(pts, fill=(255, 220, 220), width=2)
txt(sx + 24, sy + sh - 58, "◎ 3.1m   21℃", 17, MUT)
txt(sx + sw - 330, sy + sh - 62, "HP", 15, MUT, True)
d.rectangle([sx + sw - 292, sy + sh - 58, sx + sw - 150, sy + sh - 48], fill=(255, 255, 255, 55))
d.rectangle([sx + sw - 292, sy + sh - 58, sx + sw - 292 + 116, sy + sh - 48], fill=BLUE)
txt(sx + sw - 176, sy + sh - 66, "30 / 120  AUTO", 19, INK, True)

# character card (compact) + white silhouette
cx, cy = sx + 300, sy + 120
panel(cx, cy, 330, 380)
d.rectangle([cx, cy, cx + 330, cy + 38], fill=(38, 112, 190, 235))
txt(cx + 14, cy + 7, "Kirito   Lv. 42", 19, INK, True)
# simple white silhouette
d.ellipse([cx + 52, cy + 62, cx + 92, cy + 102], fill=(245, 248, 255))
d.polygon([(cx + 48, cy + 106), (cx + 96, cy + 106), (cx + 102, cy + 196),
           (cx + 42, cy + 196)], fill=(245, 248, 255))  # torso/coat
d.polygon([(cx + 48, cy + 110), (cx + 34, cy + 196), (cx + 48, cy + 202),
           (cx + 58, cy + 130)], fill=(245, 248, 255))  # left arm
d.polygon([(cx + 96, cy + 110), (cx + 112, cy + 196), (cx + 98, cy + 202),
           (cx + 88, cy + 130)], fill=(245, 248, 255))  # right arm
d.rectangle([cx + 50, cy + 196, cx + 68, cy + 302], fill=(245, 248, 255))
d.rectangle([cx + 78, cy + 196, cx + 96, cy + 302], fill=(245, 248, 255))
for i, (k, v) in enumerate([("STR", "128"), ("AGI", "164"), ("VIT", "96"), ("LUK", "71")]):
    y = cy + 66 + i * 42
    txt(cx + 150, y, k, 16, MUT, True); txt(cx + 300, y, v, 18, INK, True, "ra")
    d.rectangle([cx + 150, y + 24, cx + 300, y + 28], fill=(255, 255, 255, 45))
    d.rectangle([cx + 150, y + 24, cx + 150 + (70 + i * 18), y + 28], fill=BLUE)
txt(cx + 150, cy + 248, "CREDIT", 15, MUT, True)
txt(cx + 300, cy + 244, "128,400", 21, GOLD, True, "ra")
txt(cx + 16, cy + 338, "自分のスキンを白化（案）", 15, MUT)

# square rail + cascade (compact)
rx, ry = cx + 356, cy
for i, label in enumerate(["◆", "✦", "▣", "◎", "⚙"]):
    y = ry + i * 62
    d.rectangle([rx, y, rx + 52, y + 52], fill=(38, 112, 190, 235) if i == 2 else PANEL, outline=LINE)
    txt(rx + 26, y + 12, label, 24, INK, True, "ma")
mx = rx + 66
panel(mx, ry + 104, 250, 150)
for i, s in enumerate(["Items", "Skills", "Equipment"]):
    y = ry + 112 + i * 46
    if i == 2:
        d.rectangle([mx + 6, y, mx + 244, y + 40], fill=(38, 112, 190, 235))
    txt(mx + 18, y + 8, s, 19, INK, i == 2)
panel(mx + 266, ry + 150, 300, 230)
for i, s in enumerate(["Loadout", "Attachments", "GGOカスタマイズ", "Vehicle", "Squad", "Logout"]):
    y = ry + 160 + i * 36
    if i == 1:
        d.rectangle([mx + 272, y - 3, mx + 560, y + 29], fill=(38, 112, 190, 235))
    txt(mx + 284, y, s, 17, INK, i == 1)
# quest reward rows, compact
qx, qy = mx + 266, ry + 398
panel(qx, qy, 300, 86)
txt(qx + 14, qy + 8, "QUEST REWARD", 13, MUT, True)
d.rectangle([qx + 10, qy + 30, qx + 290, qy + 52], fill=(238, 242, 248))
txt(qx + 18, qy + 33, "Credit +2,500", 14, (30, 36, 48), True)
d.rectangle([qx + 10, qy + 56, qx + 290, qy + 78], fill=(64, 140, 230))
txt(qx + 18, qy + 59, "GGOカスタマイズ解禁", 14, INK, True)
txt(sx + sw - 430, sy + 150, "バレットサークルはティール維持", 17, TEAL)
d.ellipse([sx + sw - 330, sy + 190, sx + sw - 190, sy + 330], outline=TEAL, width=3)
d.ellipse([sx + sw - 266, sy + 254, sx + sw - 254, sy + 266], fill=TEAL)

# ---------- per-world HP/MP strips ----------
txt(56, 812, "世界別HPバー（常時ON・移動で切替）／ MPバー（魔法が使える世界・状態だけ）", 30, INK, True)
rows = [
    ("アインクラッド 1〜75層", "SAOメイン 白＋橙", "MPなし（魔法不可）", (255, 255, 255), (232, 163, 61), False),
    ("アインクラッド 76層〜 / ALO", "SAOメイン 白＋橙", "MPあり（金文字魔法可）", (255, 255, 255), (232, 163, 61), True),
    ("GGO", "黒半透明＋青・四角", "MPなし（魔法不可）", (22, 28, 40), BLUE, False),
    ("アンダーワールド", "ステイシア 紫", "MPなし（最終段階で解禁）", (42, 17, 69), PURPLE, False),
]
for i, (world_name, skin, mp_label, bgc, accent, has_mp) in enumerate(rows):
    x = 56 + (i % 2) * 930; y = 866 + (i // 2) * 150
    panel(x, y, 880, 128, fill=(20, 24, 34, 235))
    txt(x + 20, y + 14, world_name, 21, INK, True)
    txt(x + 860, y + 16, skin, 16, MUT, False, "ra")
    # HP bar in world skin
    d.rectangle([x + 20, y + 52, x + 520, y + 82], fill=bgc, outline=accent, width=2)
    d.rectangle([x + 26, y + 62, x + 26 + 360, y + 74], fill=(126, 211, 33) if i < 2 else accent)
    txt(x + 36, y + 54, "HASHIMOTO", 14, (90, 90, 90) if i < 2 else INK, True)
    txt(x + 510, y + 56, "16/20  LV.42", 15, MUT, False, "ra")
    if has_mp:
        d.rectangle([x + 20, y + 94, x + 300, y + 108], fill=(29, 39, 54), outline=(120, 140, 170))
        d.rectangle([x + 21, y + 95, x + 21 + 190, y + 107], fill=(76, 200, 255))
        txt(x + 312, y + 90, "MP 68/100", 16, GOLD, True)
    txt(x + 860, y + 92, mp_label, 16, GOLD if has_mp else MUT, has_mp, "ra")

# ---------- UW S gesture ----------
y0 = 1188
txt(56, y0, "ステイシアのSマーク：UWのみ、Eキーでインベントリ（ステイシアの窓）を開く時の演出", 28, INK, True)
steps = ["Eキー", "空中にSを描く（0.8秒）", "ステイシアの窓が開く"]
for i, s in enumerate(steps):
    x = 120 + i * 430
    panel(x, y0 + 52, 360, 92, fill=(30, 16, 52, 235), outline=(225, 79, 216, 160))
    if i == 1:
        # glowing S stroke
        pts = []
        for k in range(61):
            t = k / 60
            px = x + 72 + 30 * math.cos(t * math.pi * 3)
            py = y0 + 66 + t * 62
            pts.append((px, py))
        d.line(pts, fill=CYAN, width=5)
        txt(x + 150, y0 + 82, s, 19, INK, True)
    else:
        txt(x + 180, y0 + 84, s, 21, INK, True, "ma")
    if i < 2:
        txt(x + 386, y0 + 80, "→", 34, CYAN, True, "ma")
txt(1460, y0 + 62, "UW以外：S演出なし", 20, MUT, True)
txt(1460, y0 + 96, "インジケーターも出ない", 18, MUT)
txt(56, H - 34, "未決：GGO心拍・左下距離/気温・白シルエット方式。ALO/GGO/UW次元は未実装のため、判定は将来の次元IDに接続済み。", 19, MUT)

out = ROOT / "preview_ggo_compact_world_ui.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
