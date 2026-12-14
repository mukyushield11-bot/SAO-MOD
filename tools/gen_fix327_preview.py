#!/usr/bin/env python3
"""fix327 preview: creative tabs gain a GGO tab holding every gun
(68 in ModGunItems incl. 2 light blades + ヘカートⅡ = 69), moved
out of the weapons tab, category order kept. Schematic only.
Asserts Java/lang wiring. Idempotent."""
import json
import pathlib
import re
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()
GUNS = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
JA = json.loads((ROOT / "src/main/resources/assets/saomod/lang/ja_jp.json").read_text())
EN = json.loads((ROOT / "src/main/resources/assets/saomod/lang/en_us.json").read_text())

assert 'TABS.register("sao_ggo"' in TABS
assert 'Component.translatable("itemGroup.saomod.ggo")' in TABS
assert "ModItems.HECATE_II.get()" in TABS
assert "gunsByCategory()" in TABS
assert "GunClass.ANTIMATERIEL.ordinal()" in TABS
# weapons tab no longer lists guns: gunsByCategory appears once (GGO tab)
assert TABS.count("gunsByCategory()") == 1
assert JA["itemGroup.saomod.ggo"] == "SAO MOD GGO"
assert EN["itemGroup.saomod.ggo"] == "SAO MOD GGO"
# tab declaration order: weapons -> ggo -> items -> spawn eggs
order = [TABS.index(n) for n in
         ("WEAPONS_TAB", "GGO_TAB", "ITEMS_TAB", "SPAWN_EGGS_TAB")]
assert order == sorted(order), order

CATS = [
    ("HANDGUN", "ハンドガン HG", (0xE8, 0xA3, 0x3D)),
    ("SMG", "SMG", (0x4D, 0xC3, 0xFF)),
    ("ASSAULT_RIFLE", "アサルトライフル AR", (0x7D, 0xE0, 0x8A)),
    ("BATTLE_RIFLE", "バトルライフル BR", (0xC3, 0x9A, 0xFF)),
    ("SHOTGUN", "ショットガン SG", (0xFF, 0x7A, 0x7A)),
    ("SNIPER", "スナイパー SR", (0xFF, 0xE0, 0x6A)),
    ("ANTIMATERIEL", "対物 AMR", (0xFF, 0x9A, 0x3D)),
    ("LMG", "LMG", (0x6A, 0xE0, 0xD8)),
    ("GRENADE_LAUNCHER", "グレネード GL", (0xB8, 0xFF, 0x6A)),
    ("LIGHTBLADE", "光剣 LB", (0xFF, 0x6A, 0xD8)),
]
found = re.findall(r'gun\("([a-z0-9_]+)",\s*(?:GunItem\.ActionType\.[A-Z_]+,\s*)?'
                   r'GunItem\.GunClass\.([A-Z_]+)', GUNS)
assert len(found) == 68, len(found)
by_cat = {c: [] for c, _, _ in CATS}
for gid, cls in found:
    by_cat[cls].append(gid)
by_cat["ANTIMATERIEL"].append("hecate_ii")  # ModItems side, AMR tail
total = sum(len(v) for v in by_cat.values())
assert total == 69, total
assert [len(by_cat[c]) for c, _, _ in CATS] == [7, 8, 22, 5, 4, 7, 3, 10, 1, 2]

SS = 3
W, H = 1280, 860
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


d.rectangle([0, 0, W * SS, 64 * SS], fill=(0x22, 0x22, 0x22))
text((24, 14), "クリエイティブタブにGGO枠・銃全部（fix327）", F(28), fill="white")
text((W - 430, 22), "武器タブから移動／69種", F(18, False), fill=(0xB8, 0xDC, 0xF2))

# Tab row schematic
tabs = [("SAO MOD 武器", False), ("SAO MOD GGO", True),
        ("SAO MOD アイテム", False), ("SAO MOD スポーンエッグ", False)]
x = 40
for name, sel in tabs:
    w = 250 if "スポーン" in name else 210
    rect([x, 92, x + w, 140], fill=(0x3D, 0x5A, 0x73) if sel else (0x3A, 0x3A, 0x3A),
         outline=(0xFF, 0xD7, 0x5A) if sel else (0x88, 0x88, 0x88), width=3 * SS)
    text((x + w / 2, 116), name, F(19), fill="white", anchor="mm")
    x += w + 18
text((40, 152), "GGOタブの中身（カテゴリ順・9列）: ヘカートⅡは対物の最後、光剣2種も含む",
     F(17, False), fill=(0xD7, 0xE3, 0xEA))

# 9-column grid of 69 slots, coloured by category
flat = [(gid, label, color) for cls, label, color in CATS
        for gid in by_cat[cls]]
gx, gy, cell, gap = 40, 190, 126, 8
for i, (gid, label, color) in enumerate(flat):
    cx = gx + (i % 9) * (cell + gap)
    cy = gy + (i // 9) * 62
    rect([cx, cy, cx + cell, cy + 54], fill=(0x1E, 0x2A, 0x36),
         outline=color, width=2 * SS)
    name = JA.get(f"item.saomod.{gid}", gid)
    if len(name) > 9:
        name = name[:9] + "…"
    text((cx + cell / 2, cy + 20), name, F(14), fill="white", anchor="mm")
    text((cx + cell / 2, cy + 42), label.split()[-1], F(12, False),
         fill=color, anchor="mm")

# Legend / counts
ly = gy + 8 * 62 + 16
x = 40
for cls, label, color in CATS:
    s = f"{label} {len(by_cat[cls])}"
    rect([x, ly, x + 16, ly + 16], fill=color)
    text((x + 22, ly - 2), s, F(15, False), fill="white")
    x += 22 + int(d.textlength(s, font=F(15, False)) / SS) + 26
    if x > W - 220:
        x = 40
        ly += 34
text((40, H - 44),
     "武器タブ=神器/ユニーク/SAOシリーズのみ（銃なし）／弾薬・アタッチメントはアイテムタブのまま",
     F(17, False), fill=(0xB8, 0xDC, 0xF2))

out = ROOT / "preview_fix327_ggo_tab.png"
img.resize((W, H), Image.LANCZOS).save(out)
print(out, "total", total)
