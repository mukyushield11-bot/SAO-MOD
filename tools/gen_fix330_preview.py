#!/usr/bin/env python3
"""fix330 preview: Aincrad 100 floors, catalog monster placement
and per-monster drops. Schematic only. Asserts Java wiring and
the merged KitMobs registration count. Idempotent."""
import pathlib
import re
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
AIN = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
KIT = (ROOT / "src/main/java/com/example/saomod/mobkit/KitMobs.java").read_text()
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()

# merged registration: 1196 kit entities, 100 floor bosses
adds = re.findall(r'add\("(mk_[^"]+)",[^;]*"([^"]+)",\s*(\d+),', KIT)
assert len(adds) == 1196, len(adds)
bosses = re.findall(r'add\("mk_[^"]+",[^;]*"([^"]+)", "階層ボス", (\d+),', KIT)
assert len(bosses) == 100, len(bosses)
assert {int(f) for _, f in bosses} == set(range(1, 101))
boss_name = {int(f): n for n, f in bosses}
# drops for every kit monster + boss SA core
assert "dropCustomDeathLoot" in KIT and "SA_CORE" in KIT
for cat in ("獣・哺乳類", "鳥・飛行生物", "水棲生物", "爬虫類・両生類",
            "植物・菌類", "アンデッド", "ゴーレム・機械", "ドラゴン",
            "悪魔・魔獣", "神獣・天使", "精霊", "擬態・異形",
            "亜人・戦士", "スライム"):
    assert f'case "{cat}"' in KIT, cat
# catalog placement wiring
assert "catalogPool" in AIN and "KitMobs.forFloor(floor)" in AIN
assert "mobTypesForField" in AIN and "擬態・異形" in AIN
assert "KitMobs.bossForFloor(floor)" in AIN
assert "kit.isFloorBoss()" in AIN and "kit.isFloorBoss()" in BAR
assert "bandPools" not in AIN and "withDemihumans" not in AIN
# quadrant themes / settlements / boss hall on every floor
assert "return floor >= 1 && floor <= 100;" in AIN
assert "if (floor >= 2) {\n            buildFloorSettlements" in AIN
assert "themed boss hall on every floor 2-100" in AIN
# generated-floor safety: retrofit clearing stays floors <=20
assert "only floors 2-20 ever had four quadrant gates" in AIN

SS = 2
W, H = 1600, 1190
img = Image.new("RGB", (W * SS, H * SS), (0x1E, 0x26, 0x30))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


rect([0, 0, W, 78], fill=(0x16, 0x16, 0x16))
text((24, 12), "アインクラッド100層・モンスター配置・ドロップ（fix330）",
     F(30), fill="white")
text((24, 50), "各層＝カタログ12種（3系統×4段階）＋階層ボス1体／区画テーマ・集落・ボスホール全層",
     F(17, False), fill=(0xB8, 0xDC, 0xF2))

BANDS = ["草原・森林", "岩山・牧草地", "巨大樹林", "水路・湖", "古代遺跡",
         "迷宮", "竹林・和風", "湿地・毒沼", "荒野・峡谷", "火山・竜の巣"]
BAND_COLORS = [(0x4E, 0x7A, 0x3A), (0x7A, 0x6A, 0x4E), (0x2E, 0x5E, 0x3E),
               (0x2E, 0x5E, 0x7A), (0x5E, 0x6E, 0x6E), (0x4A, 0x4A, 0x55),
               (0x5E, 0x7A, 0x2E), (0x3E, 0x5E, 0x4E), (0x8A, 0x5E, 0x3A),
               (0x7A, 0x32, 0x26)]
FIXED = {1, 10, 35, 55, 74, 75, 85, 90, 95, 100}

# 10x10 floor grid
gx, gy, cw, ch = 24, 96, 118, 82
for floor in range(1, 101):
    col, row = (floor - 1) % 10, (floor - 1) // 10
    x, y = gx + col * cw, gy + row * ch
    band = (floor - 1) // 10
    rect([x, y, x + cw - 6, y + ch - 6], fill=BAND_COLORS[band],
         outline=(0xFF, 0xD0, 0x50) if floor in FIXED else (0x33, 0x33, 0x33),
         width=2 * SS if floor in FIXED else SS)
    text((x + 6, y + 4), f"第{floor}層", F(15), fill="white")
    name = boss_name[floor]
    if len(name) > 9:
        name = name[:9] + "…"
    text((x + 6, y + 26), name, F(12, False), fill=(0xFF, 0xE8, 0xB0))
    text((x + 6, y + 46), "12種+ボス", F(11, False),
         fill=(0xDD, 0xDD, 0xDD))
for band in range(10):
    y = gy + band * ch
    text((gx + 10 * cw + 2, y + 26), BANDS[band], F(13, False),
         fill=(0xB8, 0xDC, 0xF2))

# right panel: placement + drops
px = gx + 10 * cw + 150
# (grid + band labels already use the width; panel goes below)
py = gy + 10 * ch + 8
lines = [
    ("配置", "フィールド／迷宮／トラップ／スポーナー＝その層のカタログ12種。"
             "通常4：地域2：硬殻等1：ネームド1の重み。区画テーマ相性カテゴリは3倍。"),
    ("例外", "擬態・異形は迷宮系のみ／水棲はフィールドでは水辺のみ／"
             "1層はダイアウルフ+アクアスライム+狼変種、コボルトはボス部屋のみ。"),
    ("ボス", "固定10層（1/10/35/55/74/75/85/90/95/100）は従来ボス、"
             "他90層はその層のカタログボス。討伐で上層門が開く進行は共通。"),
    ("ドロップ", "全キットMOB：クレジット（層・段階で増加）＋カテゴリ素材"
                 "（獣=革/骨、鳥=羽、水棲=魚/プリズマリン、植物=種/きのこ、"
                 "アンデッド=腐肉/骨、ゴーレム=鉄/レッドストーン、竜=膜/ドラゴンブレス、"
                 "悪魔=ブレイズパウダー、神獣=羽/金、精霊=グロウストーン、"
                 "擬態=金/エメラルド、亜人=鉄/矢、スライム=スライムボール）"
                 "＋名前キーワード素材25%（氷/炎/毒/雷/金/晶/骨/血/闇…）。"),
    ("ボスドロップ", "SAコア確定（50層以上は2個の可能性）＋クレジット大量＋ダイヤ、"
                     "60層以上はネザライトの欠片の可能性。既存ボスにもクレジット追加。"),
    ("統合", "全16パックの登録をKitMobs.java 1ファイルに統合（1196体、昆虫104は"
             "fix290登録済みのため除外）。パックZIPのsrc上書きで登録が消えていた問題を解消。"),
]
for title, body in lines:
    text((24, py), title, F(15), fill=(0xFF, 0xD0, 0x50))
    # wrap body at ~105 chars
    chunks = [body[i:i + 105] for i in range(0, len(body), 105)]
    for i, c in enumerate(chunks):
        text((150, py + i * 20), c, F(14, False), fill=(0xE8, 0xE8, 0xE8))
    py += max(1, len(chunks)) * 20 + 6

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix330_aincrad100.png"
img.save(out)
print("preview", out, img.size)
