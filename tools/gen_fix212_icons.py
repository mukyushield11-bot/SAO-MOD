#!/usr/bin/env python3
"""fix212: skill / sword-skill circle icons.

Defines the 15x15 monochrome glyphs appended to SaoMenuScreen
GLYPHS (indices 13+), renders preview_fix212_skill_icons.png
from the same bitmaps, and prints the Java array entries.
Re-running is idempotent (same bitmaps, same preview).
"""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
S = 15


def canvas():
    img = Image.new("L", (S, S), 0)
    return img, ImageDraw.Draw(img)


def sword_diag(d, x0=3, y0=11, x1=11, y1=3, w=3):
    d.line([x0, y0, x1, y1], fill=255, width=w)
    d.polygon([(x1, y1), (x1 - 3, y1), (x1, y1 + 3)], fill=255)
    # guard + grip + pommel at lower-left
    d.line([x0 - 1, y0 - 3, x0 + 3, y0 + 1], fill=255, width=2)
    d.line([x0 - 1, y0 + 1, x0 - 2, y0 + 2], fill=255, width=2)


def i_crossed(d):
    d.line([3, 12, 11, 3], fill=255, width=2)
    d.line([12, 12, 4, 3], fill=255, width=2)
    d.polygon([(11, 2), (8, 2), (11, 5)], fill=255)
    d.polygon([(4, 2), (7, 2), (4, 5)], fill=255)
    d.line([2, 10, 5, 13], fill=255, width=2)
    d.line([13, 10, 10, 13], fill=255, width=2)


def i_sword(d):
    d.polygon([(7, 0), (5, 3), (5, 9), (9, 9), (9, 3)], fill=255)
    d.line([3, 10, 11, 10], fill=255, width=2)
    d.line([7, 11, 7, 13], fill=255, width=2)
    d.ellipse([6, 13, 8, 14], fill=255)


def i_book(d):
    d.polygon([(7, 4), (2, 3), (2, 12), (7, 13), (12, 12),
               (12, 3)], outline=255, width=2)
    d.line([7, 4, 7, 13], fill=255, width=2)


def i_rapier(d):
    d.line([7, 1, 7, 9], fill=255, width=2)
    d.polygon([(7, 0), (6, 3), (8, 3)], fill=255)
    d.ellipse([4, 8, 10, 12], outline=255, width=2)
    d.line([7, 12, 7, 14], fill=255, width=2)


def i_greatsword(d):
    d.polygon([(7, 0), (4, 3), (4, 9), (10, 9), (10, 3)], fill=255)
    d.line([1, 10, 13, 10], fill=255, width=2)
    d.line([7, 11, 7, 13], fill=255, width=3)
    d.ellipse([5, 13, 9, 14], fill=255)


def i_dagger(d):
    d.line([5, 9, 11, 3], fill=255, width=3)
    d.polygon([(11, 2), (8, 2), (11, 5)], fill=255)
    d.line([3, 8, 7, 12], fill=255, width=2)
    d.line([4, 11, 2, 13], fill=255, width=2)


def i_scimitar(d):
    d.arc([0, 0, 15, 15], start=300, end=170, fill=255, width=4)
    d.polygon([(12, 2), (9, 4), (13, 6)], fill=255)
    d.line([4, 11, 2, 13], fill=255, width=2)
    d.line([3, 9, 6, 12], fill=255, width=2)


def i_katana(d):
    d.line([5, 10, 12, 2], fill=255, width=2)
    d.polygon([(13, 1), (10, 1), (13, 4)], fill=255)
    d.ellipse([3, 8, 7, 12], outline=255, width=2)
    d.line([4, 11, 1, 14], fill=255, width=3)


def i_fist(d):
    d.rounded_rectangle([3, 3, 11, 11], radius=2, fill=255)
    for x in (5, 7, 9):
        d.line([x, 3, x, 7], fill=0, width=1)
    d.rectangle([5, 11, 9, 14], fill=255)


def star(d, cx, cy, r=4):
    d.polygon([(cx, cy - r), (cx + 2, cy - 2), (cx + r, cy),
               (cx + 2, cy + 2), (cx, cy + r), (cx - 2, cy + 2),
               (cx - r, cy), (cx - 2, cy - 2)], fill=255)


def i_oss(d):
    star(d, 7, 7, 7)


def i_sparkles(d):
    star(d, 5, 5, 4)
    star(d, 11, 10, 3)
    d.point([(12, 3), (3, 12)], fill=255)


def i_slash(d):
    d.line([11, 2, 4, 12], fill=255, width=3)
    d.arc([2, 2, 14, 14], start=300, end=150, fill=255, width=2)


def i_thrust(d):
    d.line([1, 7, 10, 7], fill=255, width=3)
    d.polygon([(14, 7), (9, 3), (9, 11)], fill=255)
    d.line([1, 4, 4, 4], fill=255, width=2)
    d.line([1, 10, 4, 10], fill=255, width=2)


def i_multi(d):
    for off in (-4, 0, 4):
        d.line([3 + off, 12, 9 + off, 3], fill=255, width=3)


def i_dash(d):
    for y in (4, 7, 10):
        d.line([1, y, 6, y], fill=255, width=2)
    d.polygon([(14, 7), (8, 2), (8, 12)], fill=255)


def i_aoe(d):
    d.ellipse([4, 4, 10, 10], outline=255, width=2)
    for a in range(0, 360, 45):
        import math
        x0 = 7 + 4 * math.cos(math.radians(a))
        y0 = 7 + 4 * math.sin(math.radians(a))
        x1 = 7 + 7 * math.cos(math.radians(a))
        y1 = 7 + 7 * math.sin(math.radians(a))
        d.line([x0, y0, x1, y1], fill=255, width=2)


def shield_shape(d, fill=True):
    pts = [(7, 1), (12, 3), (12, 8), (7, 14), (2, 8), (2, 3)]
    if fill:
        d.polygon(pts, fill=255)
    else:
        d.polygon(pts, outline=255, width=2)


def i_shield(d):
    shield_shape(d)
    d.line([7, 3, 7, 11], fill=0, width=2)


def i_taunt(d):
    d.polygon([(2, 6), (9, 2), (9, 12), (2, 9)], fill=255)
    d.rectangle([2, 6, 4, 10], fill=255)
    d.arc([8, 2, 14, 12], start=300, end=60, fill=255, width=2)
    d.arc([10, 4, 15, 10], start=300, end=60, fill=255, width=2)


def i_bow(d):
    d.arc([-3, -1, 13, 16], start=300, end=60, fill=255, width=3)
    d.line([5, 1, 5, 13], fill=255, width=1)
    d.line([2, 7, 11, 7], fill=255, width=2)
    d.polygon([(14, 7), (10, 5), (10, 9)], fill=255)


def i_disarm(d):
    sword_diag(d)
    d.line([2, 2, 12, 12], fill=255, width=2)
    d.line([12, 2, 2, 12], fill=255, width=2)


def i_stun(d):
    star(d, 4, 4, 3)
    star(d, 11, 4, 3)
    star(d, 7, 10, 4)


def i_pot(d):
    d.rectangle([2, 6, 12, 12], fill=255)
    d.rectangle([1, 4, 13, 6], fill=255)
    d.arc([4, 1, 10, 6], start=180, end=360, fill=255, width=2)
    d.line([4, 9, 10, 9], fill=0, width=2)


def i_sprout(d):
    d.line([7, 14, 7, 8], fill=255, width=2)
    d.ellipse([1, 3, 7, 8], outline=255, width=2)
    d.ellipse([7, 2, 13, 7], outline=255, width=2)
    d.line([3, 14, 11, 14], fill=255, width=2)


def i_hammer(d):
    d.rectangle([6, 1, 13, 5], fill=255)
    d.line([8, 5, 3, 13], fill=255, width=3)


def i_eye(d):
    d.ellipse([1, 4, 13, 11], outline=255, width=2)
    d.ellipse([5, 5, 9, 10], fill=255)


def heart(d):
    d.ellipse([2, 3, 7, 8], fill=255)
    d.ellipse([7, 3, 12, 8], fill=255)
    d.polygon([(2, 6), (12, 6), (7, 13)], fill=255)


def i_heart(d):
    heart(d)


def i_cross(d):
    d.rectangle([6, 2, 8, 12], fill=255)
    d.rectangle([3, 5, 11, 9], fill=255)


def i_apple(d):
    d.ellipse([3, 5, 11, 13], fill=255)
    d.line([7, 5, 8, 2], fill=255, width=2)
    d.ellipse([8, 1, 12, 4], fill=255)


def i_carrot(d):
    d.polygon([(4, 5), (10, 5), (7, 14)], fill=255)
    d.line([7, 5, 4, 1], fill=255, width=2)
    d.line([7, 5, 7, 0], fill=255, width=2)
    d.line([7, 5, 11, 1], fill=255, width=2)


def i_jar(d):
    d.rectangle([4, 4, 10, 13], outline=255, width=2)
    d.rectangle([3, 2, 11, 4], fill=255)
    d.line([4, 9, 10, 9], fill=255, width=2)


def i_bento(d):
    d.rectangle([2, 5, 12, 12], outline=255, width=2)
    d.line([7, 5, 7, 12], fill=255, width=2)
    d.line([2, 8, 12, 8], fill=255, width=1)
    d.arc([4, 1, 10, 6], start=180, end=360, fill=255, width=2)


def i_pickaxe(d):
    d.arc([-2, -2, 17, 12], start=190, end=350, fill=255, width=3)
    d.line([7, 5, 7, 14], fill=255, width=2)


def i_axe(d):
    d.line([5, 13, 9, 3], fill=255, width=2)
    d.polygon([(8, 1), (13, 3), (12, 8), (8, 7)], fill=255)


def i_leaf(d):
    d.ellipse([3, 2, 12, 11], fill=255)
    d.line([4, 12, 11, 3], fill=0, width=2)
    d.line([3, 13, 5, 11], fill=255, width=2)


def i_wrench(d):
    d.arc([7, 1, 14, 8], start=40, end=320, fill=255, width=3)
    d.line([9, 6, 3, 13], fill=255, width=3)


def i_enhance(d):
    d.polygon([(7, 1), (12, 7), (9, 7), (9, 13), (5, 13),
               (5, 7), (2, 7)], fill=255)


def i_feather(d):
    d.ellipse([5, 1, 12, 11], fill=255)
    d.line([5, 13, 10, 3], fill=0, width=2)
    d.line([4, 14, 6, 11], fill=255, width=2)


def i_shirt(d):
    d.polygon([(5, 2), (2, 4), (4, 7), (4, 13), (10, 13),
               (10, 7), (12, 4), (9, 2), (7, 4)], fill=255)


def i_chestplate(d):
    d.polygon([(4, 2), (10, 2), (12, 5), (11, 13), (3, 13),
               (2, 5)], fill=255)
    d.line([3, 7, 11, 7], fill=0, width=2)
    d.line([7, 2, 7, 13], fill=0, width=1)


def i_moon(d):
    d.pieslice([2, 1, 13, 14], start=100, end=260, fill=255)
    d.ellipse([6, 1, 14, 13], fill=0)
    star(d, 11, 4, 2)


def i_torch(d):
    d.polygon([(7, 1), (10, 5), (7, 8), (4, 5)], fill=255)
    d.line([7, 8, 7, 14], fill=255, width=3)


def i_spice(d):
    d.rectangle([5, 5, 9, 13], fill=255)
    d.rectangle([4, 3, 10, 5], fill=255)
    for x, y in [(5, 1), (7, 0), (9, 1)]:
        d.point([(x, y)], fill=255)


def i_skull(d):
    d.ellipse([3, 2, 11, 10], fill=255)
    d.rectangle([5, 9, 9, 13], fill=255)
    d.ellipse([4, 5, 6, 8], fill=0)
    d.ellipse([8, 5, 10, 8], fill=0)


def i_meat(d):
    d.ellipse([2, 2, 10, 10], fill=255)
    d.line([9, 9, 12, 12], fill=255, width=3)
    d.ellipse([11, 11, 14, 14], fill=255)
    d.ellipse([10, 12, 13, 15], fill=255)


def i_fish(d):
    d.ellipse([2, 4, 11, 11], fill=255)
    d.polygon([(10, 7), (14, 3), (14, 12)], fill=255)
    d.ellipse([4, 6, 6, 8], fill=0)


def i_cake(d):
    d.rectangle([2, 8, 12, 13], fill=255)
    d.rectangle([3, 5, 11, 8], fill=255)
    d.ellipse([6, 2, 8, 5], fill=255)
    d.line([2, 10, 12, 10], fill=0, width=1)


def i_gem(d):
    d.polygon([(4, 2), (10, 2), (13, 6), (7, 13), (1, 6)],
              fill=255)
    d.line([1, 6, 13, 6], fill=0, width=1)
    d.line([7, 6, 7, 12], fill=0, width=1)


def i_ring(d):
    d.ellipse([3, 6, 11, 14], outline=255, width=3)
    d.polygon([(7, 0), (10, 3), (7, 6), (4, 3)], fill=255)


def i_wheat(d):
    d.line([7, 14, 7, 6], fill=255, width=2)
    for y in (2, 5, 8):
        d.ellipse([2, y, 6, y + 3], fill=255)
        d.ellipse([8, y, 12, y + 3], fill=255)


def i_fishing(d):
    d.line([3, 13, 12, 2], fill=255, width=2)
    d.line([12, 2, 12, 8], fill=255, width=1)
    d.arc([9, 7, 13, 12], start=0, end=180, fill=255, width=2)


def i_paw(d):
    d.ellipse([4, 7, 10, 13], fill=255)
    for x, y in [(2, 5), (5, 3), (8, 3), (11, 5)]:
        d.ellipse([x, y, x + 3, y + 4], fill=255)


def i_needle(d):
    d.line([3, 12, 11, 3], fill=255, width=2)
    d.ellipse([9, 1, 13, 5], outline=255, width=2)
    d.arc([1, 7, 9, 14], start=90, end=300, fill=255, width=1)


def i_flask(d):
    d.rectangle([6, 1, 8, 5], fill=255)
    d.polygon([(6, 5), (8, 5), (12, 13), (2, 13)], fill=255)
    d.line([4, 10, 10, 10], fill=0, width=2)


def i_enchant_book(d):
    i_book(d)
    star(d, 7, 7, 3)


def i_flame(d):
    d.polygon([(7, 0), (11, 6), (10, 11), (7, 14), (4, 11),
               (3, 6)], fill=255)
    d.polygon([(7, 7), (9, 10), (7, 13), (5, 10)], fill=0)


def i_stone(d):
    d.rectangle([2, 4, 12, 13], outline=255, width=2)
    d.line([2, 8, 12, 8], fill=255, width=1)
    d.line([7, 4, 7, 8], fill=255, width=1)
    d.line([4, 8, 4, 13], fill=255, width=1)
    d.line([10, 8, 10, 13], fill=255, width=1)


def i_plank(d):
    d.rectangle([2, 3, 12, 12], outline=255, width=2)
    d.line([2, 6, 12, 6], fill=255, width=1)
    d.line([2, 9, 12, 9], fill=255, width=1)


def i_sword_shield(d):
    shield_shape(d)
    d.line([7, 3, 7, 11], fill=0, width=2)
    sword_diag(d, 5, 12, 12, 4, w=2)


# index -> (name, draw fn); indices continue SaoMenuScreen GLYPHS
ICONS = [
    ("crossed_swords", i_crossed),      # 13 Skills
    ("sword", i_sword),                  # 14 sword skill/one-hand
    ("book", i_book),                    # 15 normal skill
    ("rapier", i_rapier),                # 16
    ("greatsword", i_greatsword),        # 17
    ("dagger", i_dagger),                # 18
    ("scimitar", i_scimitar),            # 19 curved
    ("katana", i_katana),                # 20
    ("fist", i_fist),                    # 21 martial
    ("oss", i_oss),                      # 22
    ("sparkles", i_sparkles),            # 23 other
    ("slash", i_slash),                  # 24 SLASH
    ("thrust", i_thrust),                # 25 THRUST
    ("multi", i_multi),                  # 26 MULTI
    ("dash", i_dash),                    # 27 DASH
    ("aoe", i_aoe),                      # 28 AOE
    ("shield", i_shield),                # 29 DEFENSE
    ("taunt", i_taunt),                  # 30 TAUNT
    ("bow", i_bow),                      # 31 RANGED
    ("disarm", i_disarm),                # 32 DISARM
    ("stun", i_stun),                    # 33 STUN_AOE
    ("pot", i_pot),                      # 34 cooking group/cooking
    ("sprout", i_sprout),                # 35 gathering group/gathering
    ("hammer", i_hammer),                # 36 crafting group/smithing
    ("eye", i_eye),                      # 37 searching
    ("heart", i_heart),                  # 38 battle healing
    ("apple", i_apple),                  # 39 nutrition
    ("jar", i_jar),                      # 40 preservation
    ("bento", i_bento),                  # 41 portable food
    ("pickaxe", i_pickaxe),              # 42 mining
    ("axe", i_axe),                      # 43 lumber
    ("leaf", i_leaf),                    # 44 herbalism
    ("wrench", i_wrench),                # 45 repair
    ("enhance", i_enhance),              # 46 enhance
    ("feather", i_feather),              # 47 acrobatics
    ("shirt", i_shirt),                  # 48 light armor
    ("chestplate", i_chestplate),        # 49 heavy armor
    ("moon", i_moon),                    # 50 hiding
    ("torch", i_torch),                  # 51 cave exploration
    ("spice", i_spice),                  # 52 seasoning
    ("skull", i_skull),                  # 53 poison tasting
    ("meat", i_meat),                    # 54 meat cooking
    ("fish", i_fish),                    # 55 fish cooking
    ("cake", i_cake),                    # 56 sweets
    ("gem", i_gem),                      # 57 gem mining
    ("ring", i_ring),                    # 58 jewelry
    ("wheat", i_wheat),                  # 59 farming
    ("fishing", i_fishing),              # 60 fishing
    ("paw", i_paw),                      # 61 hunting
    ("needle", i_needle),                # 62 sewing
    ("flask", i_flask),                  # 63 alchemy
    ("enchant_book", i_enchant_book),    # 64 enchanting
    ("flame", i_flame),                  # 65 smelting
    ("cross", i_cross),                  # 66 first aid
    ("carrot", i_carrot),                # 67 ingredient
    ("stone", i_stone),                  # 68 quarrying
    ("plank", i_plank),                  # 69 carpentry
    ("sword_shield", i_sword_shield),    # 70 weapon defense
]


def bitmaps():
    out = []
    for name, fn in ICONS:
        img, d = canvas()
        fn(d)
        px = img.load()
        rows = ["".join("#" if px[x, y] > 100 else "."
                        for x in range(S)) for y in range(S)]
        out.append((name, rows))
    return out


def java_entries():
    lines = []
    for i, (name, rows) in enumerate(bitmaps()):
        lines.append(f"        {{  // {13 + i} {name}")
        for r in rows:
            lines.append(f'            "{r}",')
        lines.append("        },")
    return "\n".join(lines)


def font(size):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()


def preview():
    bm = bitmaps()
    W, H = 1280, 820
    img = Image.new("RGB", (W, H), (126, 178, 222))
    d = ImageDraw.Draw(img)
    for i in range(0, W, 64):
        d.rectangle([i, 560, i + 63, H],
                    fill=(82, 116, 66) if (i // 64) % 2
                    else (98, 136, 78))
    d.rectangle([0, 500, W, 560], fill=(70, 110, 58))
    F, Fs, Ft = font(19), font(15), font(23)
    ORANGE, PAPER, GREY, DISC = (232, 163, 61), (255, 255, 255), \
        (136, 136, 136), (74, 74, 74)

    def glyph(idx, cx, cy, scale=2, colour=(255, 255, 255)):
        rows = bm[idx - 13][1]
        size = 24
        gi = Image.new("RGBA", (15, 15), (0, 0, 0, 0))
        gp = gi.load()
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c == "#":
                    gp[x, y] = colour + (255,)
        gi = gi.resize((size, size), Image.NEAREST)
        img.paste(gi, (cx - size // 2, cy - size // 2), gi)

    def row(x, y, label, idx, active=False, locked=False, w=300,
            right=None):
        d.rectangle([x + 3, y + 3, x + w + 3, y + 41],
                    fill=(0, 0, 0))
        d.rectangle([x, y, x + w, y + 38],
                    fill=(217, 217, 217) if locked else
                    ORANGE if active else PAPER)
        d.ellipse([x + 7, y + 6, x + 33, y + 32],
                  fill=(154, 154, 154) if locked else DISC)
        glyph(idx, x + 20, y + 19, scale=1)
        ink = (119, 119, 119) if locked else \
            (255, 255, 255) if active else GREY
        d.text((x + 42, y + 8), label, font=F, fill=ink)
        if right:
            d.text((x + w - 10 - d.textlength(right, font=Fs),
                    y + 10), right, font=Fs, fill=ink)

    d.text((24, 18), "fix212 スキル／ソードスキルの○アイコン",
           font=Ft, fill=(255, 255, 255))
    # cascade sample
    row(24, 60, "Skills", 13, active=True, w=220)
    row(258, 60, "ソードスキル", 14, active=True, w=220,
        right="熟練度")
    row(258, 102, "通常スキル", 15, w=220, right="SP 3")
    # sword categories
    cats = [("片手剣", 14), ("細剣", 16), ("両手剣", 17),
            ("短剣", 18), ("曲刀", 19), ("カタナ", 20),
            ("体術", 21), ("二刀流", 13), ("OSS", 22),
            ("その他", 23)]
    for i, (n, g) in enumerate(cats):
        row(24, 160 + i * 42, n, g, active=(i == 0), w=220)
    # sword kinds
    kinds = [("スラント（斬撃）", 24, False),
             ("ヴォーパル（突き）", 25, True),
             ("シャープネイル（連撃）", 26, False),
             ("ソニックリープ（突進）", 27, False),
             ("サイクロン（範囲）", 28, False),
             ("スピニング・シールド（防御）", 29, True),
             ("スレットフル・ロアー（挑発）", 30, False),
             ("エクスプロード・アロー（遠距離）", 31, False),
             ("空輪（武器奪取）", 32, False),
             ("ナミング・インパクト（気絶）", 33, True)]
    for i, (n, g, locked) in enumerate(kinds):
        row(258, 160 + i * 42, n, g, locked=locked, w=340,
            right="🔒" if locked else "習得済")
    # normal groups + sample individual skills
    groups = [("戦闘系", 13), ("料理系", 34), ("採取系", 35),
              ("制作系", 36)]
    for i, (n, g) in enumerate(groups):
        row(612, 60 + i * 42, n, g, active=(i == 0), w=200,
            right="3/10 ›")
    normals = [("武器防御", 70), ("索敵", 37), ("応急手当", 66),
               ("料理", 34), ("食材知識", 67), ("採掘", 42),
               ("木こり", 43), ("鍛冶", 36), ("修理", 45),
               ("強化", 46), ("軽業", 47), ("隠密", 50),
               ("肉料理", 54), ("魚料理", 55), ("甘味", 56),
               ("宝石採掘", 57), ("農業", 59), ("釣り", 60),
               ("狩猟", 61), ("薬草", 44), ("洞窟探索", 51),
               ("裁縫", 62), ("錬金術", 63), ("付呪", 64),
               ("精錬", 65)]
    for i, (n, g) in enumerate(normals):
        col, r = divmod(i, 13)
        row(612 + col * 224, 240 + r * 42, n, g,
            locked=(i % 5 == 4), w=210)
    d.text((24, H - 36),
           "カテゴリ＝武器の形／個別技＝技種／通常スキル＝意味の絵柄。"
           "ロック中も絵柄は見える（灰色＋🔒）",
           font=Fs, fill=(255, 255, 255))
    out = ROOT / "preview_fix212_skill_icons.png"
    img.save(out)
    print(out)


if __name__ == "__main__":
    preview()
    print(java_entries())
