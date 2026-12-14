#!/usr/bin/env python3
"""fix435プレビュー生成＋配線assert＋アイテムテクスチャ生成。冪等。
47層思い出の丘＋プネウマの花＋○○の心＋全カテゴリテイム:
- 47層ランドマーク区画に円形花園(レンガ十字/環状路・噴水4・桜・
  クォーツ回廊・入口アーチ4)、真ん中に石碑、圏内、既存47層へ1回後付け
- 石碑に触れる/右クリックでプネウマの花、ゲーム内1日1個/人
- 使い魔死亡で○○の心(名前付きならその名前)、フローラ使用後
  1分以内に心使用で蘇生(持ち主のみ・使い魔1体まで)
- 獣系以外も全カテゴリテイム可、ボス/正史/NPC不可、テイム用
  アイテムはカテゴリ別にSAO MOBドロップ(昆虫ドロップ追加)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()
mgr = (ROOT / "src/main/java/com/example/saomod/ability"
       / "TameSwitchManager.java").read_text()
kit = (ROOT / "src/main/java/com/example/saomod/mobkit"
       / "KitMobs.java").read_text()
items = (ROOT / "src/main/java/com/example/saomod"
         / "ModItems.java").read_text()

# memory hill build + retrofit + safe zone
for token in ["buildMemoryHill", "ensureMemoryHill",
              "memoryHillCenter", "Blocks.CHERRY_LEAVES",
              "Blocks.PINK_TULIP", "Blocks.SEA_LANTERN",
              "思い出の丘 garden is 圏内",
              "floor == 47 ? 28 : 15"]:
    assert token in ain, token
assert "memory_hill" in data and "hasMemoryHill" in data
assert ain.count("ensureMemoryHill(") >= 4  # fresh/retrofit/tick/def
# stele claim: touch + right-click, 1 per in-game day
for token in ["claimPneumaFlower", "checkMemoryHillTouch",
              "onMemoryHillInteract", "TAG_PNEUMA_DAY",
              "getDayTime() / 24000L", "プネウマの花は1日1個まで"]:
    assert token in ain, token
# items registered
assert '"pneuma_flower"' in items and '"familiar_heart"' in items
# revival: heart on death, flora window 1 minute, owner only
for token in ["FAMILIAR_HEART", "saveWithoutId",
              "REVIVAL_WINDOW_TICKS = 1200",
              "openRevivalWindow", "reviveFromHeart",
              "loadEntityRecursive", "の心は持ち主しか使えない",
              "先にプネウマの花を使って"]:
    assert token in mgr, token
# all categories tameable, bosses/canon/NPC out
for cat in ["獣・哺乳類", "鳥・飛行生物", "爬虫類・両生類",
            "水棲生物", "植物・菌類", "アンデッド",
            "ゴーレム・機械", "ドラゴン", "悪魔・魔獣",
            "神獣・天使", "精霊", "擬態・異形", "亜人・戦士",
            "スライム", "昆虫・節足動物"]:
    assert f'"{cat}"' in mgr, cat
    assert f'case "{cat}"' in kit or cat in (
        "昆虫・節足動物",), cat
for token in ["SaoCharacterEntity", "SaoNpcEntity",
              "ArmedGroupEntity", "kit.isFloorBoss()",
              "field.isKobold() ? 0.18", "baitFor", "baitHint",
              "テイムには "]:
    assert token in mgr, token
# insect bait actually drops
assert 'case "昆虫・節足動物"' in kit and "Items.SPIDER_EYE" in kit

# ---- item textures (64x64, supersampled x4) ----
def canvas():
    return Image.new("RGBA", (256, 256), (0, 0, 0, 0))

# プネウマの花: pink many-petal flower, white heart centre
img = canvas(); d = ImageDraw.Draw(img)
d.line((128, 150, 128, 238), fill=(52, 130, 62, 255), width=14)
d.ellipse((72, 196, 128, 232), fill=(74, 168, 84, 255))
d.ellipse((128, 182, 186, 218), fill=(60, 148, 72, 255))
for i in range(12):
    a = i * math.pi / 6
    cx, cy = 128 + math.cos(a) * 52, 104 + math.sin(a) * 52
    d.ellipse((cx - 34, cy - 26, cx + 34, cy + 26),
              fill=(246, 150, 196, 255))
for i in range(8):
    a = i * math.pi / 4 + 0.4
    cx, cy = 128 + math.cos(a) * 30, 104 + math.sin(a) * 30
    d.ellipse((cx - 24, cy - 19, cx + 24, cy + 19),
              fill=(252, 196, 222, 255))
d.ellipse((102, 78, 154, 130), fill=(255, 246, 214, 255))
d.ellipse((116, 92, 140, 116), fill=(255, 214, 120, 255))
img.resize((64, 64), Image.LANCZOS).save(
    ROOT / "src/main/resources/assets/saomod/textures/item"
    / "pneuma_flower.png")

# ○○の心: glowing pink heart crystal
img = canvas(); d = ImageDraw.Draw(img)
for r, alpha in [(104, 36), (88, 52), (74, 70)]:
    d.ellipse((128 - r, 118 - r, 128 + r, 118 + r),
              fill=(255, 150, 200, alpha))
heart = []
for i in range(80):
    t = i / 80 * 2 * math.pi
    x = 16 * math.sin(t) ** 3
    y = (13 * math.cos(t) - 5 * math.cos(2 * t)
         - 2 * math.cos(3 * t) - math.cos(4 * t))
    heart.append((128 + x * 5.6, 122 - y * 5.6))
d.polygon(heart, fill=(238, 84, 140, 255))
inner = [(128 + (x - 128) * 0.72, 118 + (y - 118) * 0.72)
         for x, y in heart]
d.polygon(inner, fill=(252, 140, 184, 255))
d.ellipse((78, 62, 112, 96), fill=(255, 226, 240, 235))
img.resize((64, 64), Image.LANCZOS).save(
    ROOT / "src/main/resources/assets/saomod/textures/item"
    / "familiar_heart.png")

# ---- preview sheet ----
W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
dr.text((48, 32), "fix435 47層・思い出の丘＋使い魔蘇生＋全カテゴリテイム",
        font=font, fill=(240, 200, 120))

# left: top-down garden diagram
dr.rounded_rectangle((48, 100, 560, 700), 18, fill=(38, 42, 56))
dr.text((76, 118), "思い出の丘（47層・圏内）", font=mid,
        fill=(250, 180, 210))
cx, cy, R = 304, 410, 205
dr.ellipse((cx - R, cy - R, cx + R, cy + R), fill=(86, 150, 84))
dr.ellipse((cx - R, cy - R, cx + R, cy + R),
           outline=(235, 230, 220), width=10)
for i in range(160):
    a = i * 2.39996
    r = 52 + (i * 37) % 138
    x, y = cx + math.cos(a) * r, cy + math.sin(a) * r
    col = [(246, 150, 196), (240, 90, 90), (250, 220, 110),
           (150, 170, 250), (250, 250, 250)][i % 5]
    dr.ellipse((x - 7, y - 7, x + 7, y + 7), fill=col)
dr.rectangle((cx - 14, cy - R, cx + 14, cy + R), fill=(176, 96, 78))
dr.rectangle((cx - R, cy - 14, cx + R, cy + 14), fill=(176, 96, 78))
dr.ellipse((cx - 128, cy - 128, cx + 128, cy + 128),
           outline=(176, 96, 78), width=22)
for sx in (-1, 1):
    for sz in (-1, 1):
        fx, fy = cx + sx * 86, cy + sz * 86
        dr.ellipse((fx - 30, fy - 30, fx + 30, fy + 30),
                   fill=(140, 200, 235), outline=(240, 240, 240),
                   width=5)
dr.ellipse((cx - 42, cy - 42, cx + 42, cy + 42),
           fill=(240, 238, 232))
dr.rectangle((cx - 12, cy - 34, cx + 12, cy + 20),
             fill=(210, 205, 200), outline=(150, 140, 160), width=3)
dr.text((cx - 28, cy + 50), "石碑", font=small, fill=(40, 40, 50))
dr.text((76, 640), "触れる/右クリック→プネウマの花 1日1個",
        font=small, fill=(225, 228, 238))

# right: revival + tame rules
dr.rounded_rectangle((590, 100, 1232, 700), 18, fill=(38, 42, 56))
flora = Image.open(ROOT / "src/main/resources/assets/saomod"
                   / "textures/item/pneuma_flower.png").resize(
                       (110, 110), Image.NEAREST)
heart_i = Image.open(ROOT / "src/main/resources/assets/saomod"
                     / "textures/item/familiar_heart.png").resize(
                         (110, 110), Image.NEAREST)
sheet.paste(flora, (630, 125), flora)
sheet.paste(heart_i, (790, 125), heart_i)
dr.text((622, 242), "プネウマの花", font=small,
        fill=(250, 180, 210))
dr.text((800, 242), "○○の心", font=small, fill=(250, 180, 210))
lines = [
    "使い魔が死ぬと○○の心を入手（名前付きはその名前）",
    "フローラ右クリック→1分以内に心右クリックで蘇生",
    "獣系以外も全カテゴリテイム可（亜人/アンデッド/",
    "　悪魔/ゴーレム/植物/精霊/擬態も）",
    "ボス・正史キャラ・NPCは不可",
    "テイム用アイテムはカテゴリ別、SAO MOBドロップ",
    "　例: 亜人=鉄塊/矢、アンデッド=腐肉/骨、",
    "　ゴーレム=鉄塊/レッドストーン、精霊=蛍石/紫水晶、",
    "　悪魔=ブレイズP、ドラゴン=ファントム膜、",
    "　植物=種/サトウキビ、昆虫=糸/蜘蛛の目",
    "違うアイテムだと必要アイテムを案内",
]
y = 300
for line in lines:
    dr.text((622, y), "・" + line if not line.startswith("　")
            else line, font=small, fill=(225, 228, 238))
    y += 36

out = ROOT / "preview_fix435_memory_hill.png"
sheet.save(out)
print(out)
