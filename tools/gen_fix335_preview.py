#!/usr/bin/env python3
"""fix335 preview: Aincrad small item props (field + labyrinth).
Schematic only. Asserts Java wiring. Idempotent."""
import hashlib
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
AIN = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
DATA = (ROOT / "src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()

assert AIN.count("ensureSmallProps(level, floor, data)") == 2
assert "buildSmallProps(level, floor, cx, cz, s)" in AIN
assert "data.markDecor335(floor)" in AIN
assert "hasDecor335" in DATA and "markDecor335" in DATA
assert '"decor335"' in DATA
for name in ("植木 planter", "珊瑚花壇 coral bed", "灯篭 hopper lantern",
             "焚き火光源 campfire", "吊り下げ hanging plant light",
             "店の提灯 shop lantern", "樽と鉢 barrel + potted",
             "読書 reading nook", "水盤 water cauldron", "ベンチ bench",
             "市場 market crate", "スイートベリー sweet-berry"):
    assert name in AIN, name
assert "floor == 100 ? 18 : floor <= 20 ? 48 : 36" in AIN
assert "propTrapdoorRing" in AIN and "LeavesBlock.PERSISTENT" in AIN
assert "LanternBlock.HANGING" in AIN and "CandleBlock.LIT" in AIN
assert "buildDungeonProps" in AIN and "inDungeonRoom(layout, i, j)" in AIN
assert "quadrantOf(dx, dz) == dungeonQuadrant(floor)" in AIN.split("private static int buildFieldProps")[1]

SS = 2
W, H = 1500, 900
img = Image.new("RGB", (W * SS, H * SS), (0x14, 0x1C, 0x26))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([c * SS for c in box], **k)


def cube(cx, cy, s, top, left, right):
    d.polygon([(cx * SS, (cy - s) * SS), ((cx + s) * SS, (cy - s // 2) * SS),
               (cx * SS, cy * SS), ((cx - s) * SS, (cy - s // 2) * SS)], fill=top)
    d.polygon([((cx - s) * SS, (cy - s // 2) * SS), (cx * SS, cy * SS),
               (cx * SS, (cy + s) * SS), ((cx - s) * SS, (cy + s // 2) * SS)], fill=left)
    d.polygon([(cx * SS, cy * SS), ((cx + s) * SS, (cy - s // 2) * SS),
               ((cx + s) * SS, (cy + s // 2) * SS), (cx * SS, (cy + s) * SS)], fill=right)


text((40, 30), "fix335 アインクラッド 細かいアイテム装飾", F(34), fill=(240, 244, 248))
text((40, 78), "フィールド小物 12種（1〜20層48個 / 21〜99層36個 / 100層18個）＋迷宮の隅小物・吊りランタン", F(20, False), fill=(170, 190, 205))

props = [
    ("植木", "コンポスター+葉\nトラップドア枠", (90, 170, 80)),
    ("珊瑚花壇", "根+ツツジ\nトラップドア枠", (230, 130, 170)),
    ("灯篭", "ホッパー+エンドロッド\n+ランタン", (250, 200, 90)),
    ("焚き火光源", "焚き火+丸太椅子", (240, 130, 60)),
    ("吊り下げ", "葉+鎖+吊りランタン", (120, 220, 160)),
    ("店の提灯", "フェンス+ランタン\n+テーマ色旗", (230, 90, 80)),
    ("樽と鉢", "樽+鉢植え+ろうそく", (200, 160, 110)),
    ("読書", "本棚+ろうそく+書見台", (150, 110, 200)),
    ("水盤", "水入り大釜+アメジスト", (110, 170, 240)),
    ("ベンチ", "階段2+ランタン", (170, 130, 90)),
    ("市場", "樽+かぼちゃ等\n+カーペット", (240, 170, 70)),
    ("ベリー植木", "コンポスター\n+スイートベリー", (220, 80, 110)),
]
for idx, (name, desc, col) in enumerate(props):
    col_i, row_i = idx % 6, idx // 6
    x0, y0 = 40 + col_i * 238, 140 + row_i * 300
    rect((x0, y0, x0 + 218, y0 + 270), fill=(28, 38, 50), outline=(70, 90, 110), width=2 * SS)
    rect((x0 + 14, y0 + 190, x0 + 204, y0 + 206), fill=(70, 120, 60))
    cube(x0 + 109, y0 + 150, 42, col, tuple(c * 2 // 3 for c in col), tuple(c * 4 // 5 for c in col))
    cube(x0 + 109, y0 + 96, 30, tuple(min(255, c + 40) for c in col), col, tuple(c * 3 // 4 for c in col))
    text((x0 + 109, y0 + 218), name, F(24), fill=(240, 244, 248), anchor="ma")
    text((x0 + 109, y0 + 248), desc.replace("\n", " "), F(13, False), fill=(160, 180, 195), anchor="ma")

text((40, 800), "迷宮: 隅に樽+ろうそく / 鉢植え / 魂ランタン / 本棚 / アメジスト / 植木 ＋ 鎖の吊りランタン（通路は塞がない）", F(20), fill=(200, 215, 230))
text((40, 838), "生成済み階層にも一度だけ後付け（decor335）・空気と自然地面の上だけ・プレイヤー建築は上書きしない", F(18, False), fill=(150, 170, 185))

out = ROOT / "preview_fix335_small_props.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
