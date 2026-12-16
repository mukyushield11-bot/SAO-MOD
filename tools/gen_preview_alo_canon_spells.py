#!/usr/bin/env python3
"""Preview: canon ALO spells from golden-rune combinations (fix504).

Visual layer is preview-first; server logic is implemented with
caps/cooldowns/MP costs. Simplified parts are marked 簡易.
"""
import hashlib
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
spell = (ROOT / "src/main/java/com/example/saomod/magic/AloSpell.java").read_text(encoding="utf-8")
canon = (ROOT / "src/main/java/com/example/saomod/magic/AloCanonSpells.java").read_text(encoding="utf-8")
for s in ["BUTTERFLY_SHIELD", "SEARCHER", "AQUA_BIND", "PEEPING",
          "HOMING_SPEAR", "ICE_ARROWS"]:
    assert s in spell, s
assert "trySpellBlast" in canon and "ever breaks" in canon

W, H = 1920, 1420
BG = (12, 14, 22); INK = (242, 245, 250); MUT = (170, 180, 198)
GOLD = (255, 216, 90); VERM = (255, 104, 88); BLUE = (110, 190, 255)
GREEN = (120, 240, 150); PURPLE = (205, 140, 255); CYAN = (110, 225, 255)
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img, "RGBA")

def F(size, bold=False):
    return ImageFont.truetype(FB if bold else FR, size)

def txt(x, y, s, size=24, col=INK, bold=False, anchor="la"):
    d.text((x, y), s, font=F(size, bold), fill=col, anchor=anchor)

def wrap(x, y, s, size=19, col=MUT, lh=27, maxw=520):
    line = ""
    for ch in s:
        if d.textlength(line + ch, font=F(size)) > maxw and line:
            txt(x, y, line, size, col); y += lh; line = ch
        else:
            line += ch
    if line:
        txt(x, y, line, size, col); y += lh
    return y

txt(56, 36, "ALO原作魔法：金文字の組み合わせで発動", 48, INK, True)
txt(56, 100, "右単発で金文字展開 → 左クリックで朱色固定 → 右クリック詠唱 → ダッシュキャンセル。ブロック破壊・置換・炎上なし", 25, MUT)
txt(56, 140, "威力・範囲・拘束・盾・回復は上限/逓減/クールダウン/MPで制御（数値は仮）。PvPはダメージだけプレイヤー無効、看破・隠蔽・盗み見は成立", 23, GOLD)

cards = [
    ("蝶の盾", "癒＋光＋風", BLUE, "þeír sér lind ásynja, burt eimi og sverð",
     "対象を蝶の層で包む維持盾。被弾ごとに1層解け、術者へ衝撃表示＋MP消費。最大14層・1回最大12軽減・MP切れで解ける。"),
    ("氷結魔法", "癒＋風", CYAN, "敵を凍らせ行動不能（妨害寄り）",
     "前方最大4体を短時間停止。ボスは大幅短縮。ダメージなしで足止め専門。"),
    ("サーチャー", "幻＋光", GREEN, "Ek kalla fimm fiskr, brjóta ljúga galdr",
     "使い魔5体が周囲を回り、隠蔽者に触れると反応して強制解除。種族で姿/色が変化（魚・トカゲ等）。簡易: 実体ではなく粒子点。潰せる。"),
    ("流水縛鎖", "癒＋拡", BLUE, "アクアバインド：足元から水流が絡む",
     "短い力の言葉で高速詠唱。前方最大5体を移動阻害。ボス短縮、無限拘束なし。"),
    ("隠蔽魔法", "風＋幻", GREEN, "Oss sér óvíss grœnn lopt",
     "薄緑の大気で敵から隠れる。モブが標的を失う。攻撃・詠唱・サーチャーで解ける。色は種族差。"),
    ("盗み見", "闇＋幻", PURPLE, "ピーピング：使い魔を付けて視界を盗む",
     "簡易: 付着時に約1秒だけ眼マーク表示、3秒後に実体化し位置/HPを術者へ報告。しゃがみ2秒・サーチャーで解除。カメラ乗っ取りなし。"),
    ("追尾巨槍／魔術矢", "風＋極 ／ 光＋拡・風＋拡", GOLD,
     "Ek verpa einn spjót, smjúga sterkur óvinr",
     "巨槍=単焦点追尾、魔術矢/光弾=最大4発追尾。ソードスキル《魔法破壊》フック＋素振りで迎撃可能。"),
    ("回復魔法", "癒", GREEN, "複数プレイヤーHP回復、詠唱短め",
     "周囲の味方を回復＋再生。1回最大24、クールダウンありで無限回復なし。"),
    ("氷の矢", "癒＋光", CYAN, "Ek skýt fjórir ískaldur ör",
     "4つの氷塊の矢、非追尾の基礎魔法。当たると鈍足。簡易: 即時判定＋氷粒子。"),
]

for i, (name, combo, col, chant, desc) in enumerate(cards):
    x = 56 + (i % 3) * 612; y = 196 + (i // 3) * 356
    d.rounded_rectangle([x, y, x + 580, y + 330], 14,
                        fill=(22, 27, 40, 255), outline=col + (170,), width=2)
    # rune chips
    txt(x + 24, y + 20, name, 30, INK, True)
    chip = combo
    tw = d.textlength(chip, font=F(19, True)) + 28
    d.rounded_rectangle([x + 580 - tw - 20, y + 20, x + 560, y + 58], 10,
                        fill=(70, 22, 18, 255), outline=VERM, width=2)
    txt(x + 580 - tw / 2 - 20, y + 28, chip, 19, (255, 205, 190), True, "ma")
    # simple motif per card
    cx, cy = x + 290, y + 138
    if i == 0:
        for r in (86, 66, 46):
            d.ellipse([cx - r, cy - r * 0.72, cx + r, cy + r * 0.72], outline=col, width=3)
        for k in range(14):
            a = k / 14 * math.pi * 2
            px, py = cx + math.cos(a) * 76, cy + math.sin(a) * 54
            d.ellipse([px - 9, py - 6, px + 9, py + 6], fill=col + (210,))
    elif i == 1:
        d.polygon([(cx - 70, cy + 62), (cx - 30, cy - 66), (cx + 8, cy + 20),
                   (cx + 42, cy - 82), (cx + 76, cy + 62)], fill=col + (190,))
    elif i == 2:
        for k in range(5):
            a = k / 5 * math.pi * 2
            px, py = cx + math.cos(a) * 82, cy + math.sin(a) * 48
            d.ellipse([px - 20, py - 11, px + 20, py + 11], fill=col + (220,))
            d.polygon([(px + 18, py), (px + 36, py - 12), (px + 36, py + 12)], fill=col + (220,))
    elif i == 3:
        for k in range(5):
            pts = [(cx - 80 + j * 16, cy + 58 - j * 12 + math.sin(j + k) * 9 + k * 4)
                   for j in range(11)]
            d.line(pts, fill=col, width=4)
    elif i == 4:
        for r in (92, 70, 48):
            d.ellipse([cx - r, cy - r * 0.66, cx + r, cy + r * 0.66],
                      outline=col + (150,), width=5)
    elif i == 5:
        d.ellipse([cx - 92, cy - 46, cx + 92, cy + 46], outline=col, width=4)
        d.ellipse([cx - 30, cy - 30, cx + 30, cy + 30], fill=col)
        d.ellipse([cx - 11, cy - 11, cx + 11, cy + 11], fill=(18, 10, 28))
    elif i == 6:
        d.polygon([(cx - 110, cy + 34), (cx + 92, cy - 42), (cx + 118, cy - 18),
                   (cx - 70, cy + 52)], fill=col)
        for k in range(3):
            yy = cy + 30 + k * 24
            d.line([(cx - 100, yy + 22), (cx + 70, yy - 18)], fill=col, width=4)
    elif i == 7:
        d.rectangle([cx - 16, cy - 62, cx + 16, cy + 62], fill=col)
        d.rectangle([cx - 62, cy - 16, cx + 62, cy + 16], fill=col)
    else:
        for k in range(4):
            ox = (k - 1.5) * 44
            d.polygon([(cx + ox - 15, cy + 58), (cx + ox, cy - 70),
                       (cx + ox + 15, cy + 58)], fill=col + (215,))
    txt(x + 24, y + 216, chant, 17, GOLD)
    wrap(x + 24, y + 246, desc, 18, MUT, 25, 532)

txt(56, H - 44, "羽飛行も同じMPを消費（上昇多め・下降少なめ・羽レベルで軽減、仮数値）。MP切れは緩やかに降りて即死なし。GGO不可／アインクラッド76層以降／UW最終まで不可。", 21, MUT)

out = ROOT / "preview_alo_canon_spells.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
