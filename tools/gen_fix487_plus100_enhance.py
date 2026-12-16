#!/usr/bin/env python3
"""fix487 weapon plus enhancement (+100, C curve).

Verifies the wiring in src/ and regenerates the 強化結晶
texture (64x64) and the implementation preview. Idempotent:
running twice produces identical files.
"""
import hashlib
import json
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


# --- wiring asserts -------------------------------------------------
eq = read("src/main/java/com/example/saomod/equipment/EquipmentData.java")
assert "MAX_ENHANCE = 100" in eq
assert "level < 10 ? 70" in eq and "level < 95 ? 20 : 10" in eq
assert "base + 2 * Math.max(0, smithingRank)" in eq
assert "isShinki(stack)" in eq and "GunClass.LIGHTBLADE" in eq
assert "1.0F + 0.01F * enhanceLevel(stack)" in eq
# expected values: C curve, smithing +2/rank, cap 95, expected attempts
def chance(level, rank):
    base = (70 if level < 10 else 60 if level < 30 else
            50 if level < 50 else 40 if level < 70 else
            30 if level < 85 else 20 if level < 95 else 10)
    return min(95, base + 2 * rank)
assert [chance(l, 0) for l in (0, 10, 30, 50, 70, 85, 95)] == \
    [70, 60, 50, 40, 30, 20, 10]
assert [chance(l, 5) for l in (0, 10, 30, 50, 70, 85, 95)] == \
    [80, 70, 60, 50, 40, 30, 20]
for rank, expected in ((0, 288), (5, 210)):
    total = sum(100.0 / chance(l, rank) for l in range(100))
    assert abs(total - expected) < 1.0, (rank, total)

be = read("src/main/java/com/example/saomod/block/LisbethAnvilBlockEntity.java")
assert "rollEnhance" in be and "LARGE_SMOKE" in be
assert "END_ROD" in be and "enhanceBatch" in be
menu = read("src/main/java/com/example/saomod/menu/LisbethAnvilMenu.java")
assert "EnhanceState" in menu and "clickMenuButton" in menu
events = read("src/main/java/com/example/saomod/ModEvents.java")
assert "damageMultiplier(weapon)" in events
assert "ENHANCE_CRYSTAL" in events
items = read("src/main/java/com/example/saomod/ModItems.java")
assert '"enhance_crystal"' in items
for lang in ("ja_jp", "en_us"):
    data = json.loads(read(
        f"src/main/resources/assets/saomod/lang/{lang}.json"))
    assert "item.saomod.enhance_crystal" in data
model = json.loads(read(
    "src/main/resources/assets/saomod/models/item/enhance_crystal.json"))
assert model["textures"]["layer0"] == "saomod:item/enhance_crystal"

# --- crystal texture (16x16 design, x4 nearest) --------------------
px = {}
OUT = (16, 42, 52, 255); DARK = (14, 116, 144, 255)
MID = (34, 211, 238, 255); LIGHT = (165, 243, 252, 255)
WHITE = (255, 255, 255, 255); GOLD = (251, 191, 36, 255)
rows = [(1, 7, 8), (2, 6, 9), (3, 5, 10), (4, 5, 10), (5, 4, 11),
        (6, 4, 11), (7, 4, 11), (8, 5, 10), (9, 5, 10),
        (10, 6, 9), (11, 6, 9), (12, 7, 8), (13, 7, 8)]
for y, x0, x1 in rows:
    for x in range(x0, x1 + 1):
        c = MID
        if x <= x0 + 1:
            c = LIGHT
        if x >= x1 - 1:
            c = DARK
        if x == x0 or x == x1:
            c = OUT
        px[(x, y)] = c
for y, x0, x1 in rows[:1] + rows[-1:]:
    for x in range(x0, x1 + 1):
        px[(x, y)] = OUT
for y in range(3, 11):
    if (7, y) in px:
        px[(7, y)] = LIGHT
for x, y in [(7, 5), (8, 5), (7, 6), (8, 6), (7, 7), (8, 7),
             (7, 8), (8, 8), (5, 6), (6, 6), (5, 7), (6, 7),
             (9, 6), (10, 6), (9, 7), (10, 7)]:
    if (x, y) in px:
        px[(x, y)] = WHITE
for x, y in [(7, 6), (8, 6), (7, 7), (8, 7)]:
    px[(x, y)] = GOLD
for x, y in [(2, 3), (13, 5), (3, 11), (12, 12)]:
    px[(x, y)] = LIGHT
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for (x, y), c in px.items():
    im.putpixel((x, y), c)
im = im.resize((64, 64), Image.NEAREST)
tex_path = RES / "textures/item/enhance_crystal.png"
im.save(tex_path)
assert Image.open(tex_path).size == (64, 64)

# --- preview ---------------------------------------------------------
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
def font(size, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, size)
W, H = 1920, 1080
im = Image.new("RGB", (W, H), (18, 24, 32))
d = ImageDraw.Draw(im)
TEXT = (232, 244, 242); DIM = (160, 190, 195); ACC = (46, 230, 200)
WARN = (255, 196, 107); RED = (255, 110, 110)
d.text((80, 60), "fix487 武器プラス値 +100 実装",
       font=font(64, True), fill=TEXT)
d.text((80, 145), "C案（きつめ）＋成功/失敗エフェクト",
       font=font(36), fill=ACC)
crystal = Image.open(tex_path).resize((320, 320), Image.NEAREST)
for yy in range(8):
    for xx in range(8):
        c = (60, 70, 80) if (xx + yy) % 2 else (40, 48, 58)
        d.rectangle([1500 + xx * 40, 60 + yy * 40,
                     1500 + xx * 40 + 39, 60 + yy * 40 + 39], fill=c)
im.paste(crystal, (1500, 60), crystal)
d.text((1660, 400), "強化結晶（新アイテム）",
       font=font(30, True), fill=TEXT, anchor="mm")
lines = [
    ("対象", "ユニーク／SAO／素材武器／戻る投擲／光剣", TEXT),
    ("対象外", "神器14種（弓2種含む）・銃・防具・盾・消費投擲（旧+値は無効）", RED),
    ("効果", "攻撃力 +1%/段（+100で2.0倍）。名前「エリュシデータ +37」", TEXT),
    ("色", " +30水色／+60紫／+85金／+100虹", DIM),
    ("場所", "リズベットの鍛冶台：武器＋強化結晶、ハンマー3打 or UIボタン×1/×10", TEXT),
    ("消費", "1回につき結晶1個。失敗でも消える、+値は下がらない、天井なし", WARN),
    ("成功率C", "70/60/50/40/30/20/10%（帯ごと）＋鍛冶+2%/ランク常時・上限95%", TEXT),
    ("期待値", " +100まで 鍛冶なし約288回／鍛冶5約210回（結晶同数）", DIM),
    ("成功", "武器が光る（光の粒＋エンチャント文字＋音）", ACC),
    ("失敗", "黒い煙＋鈍い音、結晶だけ消える", RED),
    ("入手（仮）", "SAOモブ10%／ボス級3〜5個確定／ダンジョン宝箱1〜3個", DIM),
]
y = 230
for k, v, c in lines:
    d.text((80, y), k, font=font(32, True), fill=ACC)
    d.text((330, y), v, font=font(32), fill=c)
    y += 62
d.text((80, 980),
       "テクスチャ1枚はZIPアップロード待ち（fix486分と同梱版あり）。"
       "緑ビルド・実機未確認。",
       font=font(30), fill=WARN)
preview = ROOT / "preview_fix487_plus100_enhance.png"
im.save(preview)
print("texture md5", hashlib.md5(tex_path.read_bytes()).hexdigest())
print("preview md5", hashlib.md5(preview.read_bytes()).hexdigest())
print("ok")
