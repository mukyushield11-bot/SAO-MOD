#!/usr/bin/env python3
"""fix493: bullet holes wiring asserts + preview image.

Asserts the implemented wiring (server manager cap/life/fade,
full-face only, material styles, FIFO eviction, persistence,
packet appended last + protocol bump, GunItem pellet hooks,
client generated atlas + fade render) and renders
preview_fix493_bullet_holes.png. Idempotent.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"


def read(p):
    return (ROOT / p).read_text()


manager = read("src/main/java/com/example/saomod/fx/BulletHoles.java")
for needle in ("CAP = 512", "LIFE_TICKS = 5L * 60L * 20L",
               "FADE_TICKS = 60L * 20L", "isFaceFull",
               "STYLE_STONE", "STYLE_WOOD", "STYLE_METAL",
               "STYLE_GLASS", "STYLE_SOFT", "STYLE_SCORCH",
               "pollFirst", "SavedData", "isLoaded",
               "PlayerChangedDimensionEvent", "PistonEvent",
               "ExplosionEvent", "MODE_SYNC"):
    assert needle in manager, needle
# FIFO: eviction only while over cap, oldest first.
assert "while (data.holes.size() > CAP)" in manager

network = read("src/main/java/com/example/saomod/network/ModNetwork.java")
assert '"45-bullethole1"' in network
assert network.count("BulletHolePacket") >= 3
# Appended after the fix492 packets (older ids fixed).
assert network.index("ShopActionPacket.class") < \
    network.index("BulletHolePacket.class")

gun = read("src/main/java/com/example/saomod/item/GunItem.java")
for needle in ("BulletHoles.addShot", "bulletHoleRadius",
               "GRENADE_LAUNCHER -> 0.42F", "SHOTGUN -> 0.10F",
               "ANTIMATERIEL -> 0.30F"):
    assert needle in gun, needle
# Entity hit in front -> no hole behind it.
assert "best == null" in gun

renderer = read(
    "src/main/java/com/example/saomod/client/BulletHoleRenderer.java")
for needle in ("DynamicTexture", "NativeImage",
               "AFTER_TRANSLUCENT_BLOCKS", "getLightColor",
               "FADE_TICKS", "RENDER_DIST_SQ = 64.0 * 64.0"):
    assert needle in renderer, needle

# ------------------------------------------------------------ preview
W, H = 1920, 1440
BG = (10, 14, 22); PANEL = (17, 24, 38); LINE = (0, 200, 190)
TEAL = (64, 224, 208); WHITE = (235, 242, 248)
GRAY = (160, 175, 190); AMBER = (255, 190, 80)
img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img, "RGBA")
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"


def f(sz, bold=False):
    return ImageFont.truetype(FB if bold else FR, sz)


def panel(x, y, w, h, title):
    d.rounded_rectangle([x, y, x + w, y + h], 14, fill=PANEL,
                        outline=LINE, width=2)
    d.rectangle([x, y, x + w, y + 46], fill=(0, 60, 66))
    d.text((x + 18, y + 8), title, font=f(28, True), fill=TEAL)


def lines(x, y, items, sz=24, gap=42):
    for i, t in enumerate(items):
        c = AMBER if t.startswith("★") else WHITE
        d.text((x, y + i * gap), t, font=f(sz), fill=c)


def hole(cx, cy, r, seed, style, alpha=255):
    rnd = random.Random(seed)
    if style == "scorch":
        for rad in range(int(r * 2.6), 4, -4):
            a = int(alpha * (1 - rad / (r * 3.0)))
            d.ellipse([cx - rad, cy - rad, cx + rad, cy + rad],
                      fill=(16, 12, 10, max(0, a)))
    elif style in ("stone", "soft"):
        chip = (178, 182, 188) if style == "stone" else (104, 88, 66)
        d.ellipse([cx - r * 1.7, cy - r * 1.7,
                   cx + r * 1.7, cy + r * 1.7],
                  fill=chip + (int(alpha * 0.55),))
    crack = {"stone": (28, 28, 34), "wood": (70, 44, 22),
             "metal": (205, 212, 220), "glass": (238, 246, 250),
             "soft": (66, 52, 36), "scorch": (8, 6, 5)}[style]
    for _ in range(9 if style != "metal" else 6):
        a = rnd.uniform(0, 2 * math.pi)
        length = r * rnd.uniform(1.8, 3.0)
        x, y = cx, cy
        for s in range(3):
            nx = x + math.cos(a) * length / 3
            ny = y + math.sin(a) * length / 3
            d.line([x, y, nx, ny], fill=crack + (alpha,),
                   width=max(2, int(r * 0.14)))
            x, y = nx, ny
            a += rnd.uniform(-0.35, 0.35)
    if style == "glass":
        for rad in (r * 1.2, r * 1.9):
            d.arc([cx - rad, cy - rad, cx + rad, cy + rad],
                  rnd.randint(0, 180), rnd.randint(200, 340),
                  fill=(230, 240, 246, alpha), width=3)
        d.ellipse([cx - r * 0.4, cy - r * 0.4,
                   cx + r * 0.4, cy + r * 0.4],
                  fill=(240, 248, 252, alpha))
    elif style == "metal":
        d.ellipse([cx - r * 0.55, cy - r * 0.55,
                   cx + r * 0.55, cy + r * 0.55],
                  fill=(38, 40, 46, alpha))
        d.arc([cx - r, cy - r, cx + r, cy + r], 120, 300,
              fill=(214, 220, 228, alpha), width=5)
    else:
        d.ellipse([cx - r * 0.62, cy - r * 0.62,
                   cx + r * 0.62, cy + r * 0.62],
                  fill=(52, 52, 58, alpha))
        d.ellipse([cx - r * 0.4, cy - r * 0.4,
                   cx + r * 0.4, cy + r * 0.4],
                  fill=(6, 6, 8, alpha))


d.text((40, 24), "fix493 弾痕（実装済み）", font=f(50, True), fill=WHITE)
d.text((40, 88), "上限512個／次元・5分で消える（最後の1分フェード）・"
       "ブロックは壊れない", font=f(27), fill=AMBER)

panel(40, 132, 1840, 470, "素材で見た目が変わる（コード生成テクスチャ・ZIP不要）")
walls = [("石・コンクリ", (118, 122, 130), "stone"),
         ("木", (150, 112, 70), "wood"),
         ("金属", (104, 110, 120), "metal"),
         ("ガラス", (170, 205, 215), "glass"),
         ("土・砂", (140, 112, 80), "soft"),
         ("GL焦げ跡", (118, 122, 130), "scorch")]
for i, (label, wall, style) in enumerate(walls):
    x = 70 + i * 305
    d.rectangle([x, 205, x + 275, 470], fill=wall,
                outline=(50, 54, 62), width=3)
    for row in range(1, 4):
        d.line([x, 205 + row * 66, x + 275, 205 + row * 66],
               fill=tuple(max(0, c - 42) for c in wall), width=3)
    rnd = random.Random(40 + i)
    for j in range(7):
        hole(x + rnd.randint(45, 230), 205 + rnd.randint(40, 225),
             26 if style == "scorch" else rnd.randint(9, 14),
             900 + i * 20 + j, style)
    d.text((x + 137, 492), label, font=f(25, True), fill=WHITE,
           anchor="ma")

panel(40, 632, 1160, 760, "仕様（承認済み案どおり）")
lines(70, 696, [
    "★ 上限512個／次元、超えたら古い順に1個ずつ消える",
    "★ 5分で消滅：4分くっきり → 最後の1分で薄れる",
    "・ブロックは壊れない（耐久・ドロップ・地形変化なし）",
    "・サーバー共有：全員同じ弾痕、途中参加・次元移動で同期",
    "・再起動後も残る（期限は絶対tick、延長も消去もなし）",
    "・ブロック破壊／置換／ピストン／爆発で即消える",
    "・SGはペレットごと最大6個、GLは焦げ跡1個大",
    "・敵命中・光剣・近接・NPC射撃では付かない",
    "・全面のある面だけ（半ブロック・フェンス等は浮き防止）",
    "・口径で大きさ変化：HG/SMG小・AR/BR/LMG中・SR/対物大",
    "・暗い場所では暗く見える（面の前の明るさで描画）",
    "・64mより遠方は描画しない、全弾痕まとめて1描画",
    "・プロトコル 45-bullethole1、全員同じjar必須",
    "・数値（大きさ等）は仮、実機で調整可",
], 24, 44)

panel(1240, 632, 640, 760, "消え方")
stages = [("撃った直後〜4分", 255), ("4分30秒", 170),
          ("4分50秒", 80), ("5分で消滅", 0)]
for i, (label, alpha) in enumerate(stages):
    y = 700 + i * 150
    d.rectangle([1280, y, 1560, y + 110], fill=(118, 122, 130),
                outline=(50, 54, 62), width=3)
    rnd = random.Random(7)
    for j in range(6):
        hole(1280 + rnd.randint(40, 240), y + rnd.randint(25, 85),
             rnd.randint(8, 12), 300 + j, "stone", alpha)
    d.text((1590, y + 38), label, font=f(25, True), fill=WHITE)
lines(1280, 1310, ["上限超過でも古い順に消える"], 23, 36)

out = ROOT / "preview_fix493_bullet_holes.png"
img.save(out)
print(out)
