#!/usr/bin/env python3
"""fix482: debug immortal armor set (recommended plan, all approved).

User request: debug equipment with infinite defense + regeneration /
saturation so the player cannot die, to observe boss attack
patterns; texture can be makeshift. Preview
preview_debug_armor.png, user approved every recommended option:
full 4-piece set only, void / /kill still kill, status effects
still apply.

This script generates the makeshift assets deterministically:
- icons 64x64 x4 (magenta/cyan checker pieces, infinity on chest)
- worn layers 128x64 x2 (material debug_immortal; checker, helmet
  face opening left transparent so the face shows, white infinity
  on the chest front)
- item models x4 (item/generated)
- preview_fix482_debug_armor.png (worn mock from the layer
  textures + icons + spec)

Java (ModArmorItems registration, DebugImmortalArmorItem tooltip,
equipment.DebugImmortalArmor set effect) and lang entries are
hand-written; this script asserts the wiring ids exist there.
Textures are binary, so they ship as a user-upload ZIP; the
models / script / Java / lang are pushed as text. Until the ZIP
is uploaded the pieces show missing textures.
Idempotent: same md5 on re-run.
"""
import hashlib
import json
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"
ITEM_TEX = ASSETS / "textures/item"
ARMOR_TEX = ASSETS / "textures/models/armor"
MODELS = ASSETS / "models/item"
OUT = ROOT / "preview_fix482_debug_armor.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"

MAGENTA = (232, 48, 208, 255)
MAGENTA_D = (150, 28, 138, 255)
CYAN = (64, 224, 208, 255)
CYAN_D = (24, 140, 150, 255)
DARK = (26, 28, 38, 255)
WHITE = (255, 255, 255, 255)
CLEAR = (0, 0, 0, 0)

PIECES = ["debug_immortal_helmet", "debug_immortal_chestplate",
          "debug_immortal_leggings", "debug_immortal_boots"]


def checker(img, box, cell):
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = box
    row = 0
    y = y0
    while y < y1:
        col = 0
        x = x0
        while x < x1:
            c = MAGENTA if (row + col) % 2 == 0 else CYAN
            d.rectangle([x, y, min(x + cell, x1) - 1,
                         min(y + cell, y1) - 1], fill=c)
            x += cell
            col += 1
        y += cell
        row += 1


def infinity(d, cx, cy, r, color=WHITE, width=3):
    d.ellipse([cx - r * 1.7, cy - r, cx + r * 0.25, cy + r],
              outline=color, width=width)
    d.ellipse([cx - r * 0.25, cy - r, cx + r * 1.7, cy + r],
              outline=color, width=width)


def icon(kind):
    """64x64 piece icon, same shapes as the approved preview."""
    img = Image.new("RGBA", (64, 64), CLEAR)
    d = ImageDraw.Draw(img)
    u = 4  # 16-unit grid like vanilla icons
    def R(x0, y0, x1, y1, c):
        d.rectangle([x0 * u, y0 * u, x1 * u - 1, y1 * u - 1],
                    fill=c, outline=DARK, width=2)
    if kind == "helmet":
        checker(img, [3 * u, 3 * u, 13 * u, 9 * u], 8)
        d.rectangle([3 * u, 3 * u, 13 * u - 1, 9 * u - 1],
                    outline=DARK, width=3)
        R(3, 9, 5, 14, MAGENTA)
        R(11, 9, 13, 14, MAGENTA)
    elif kind == "chest":
        R(1, 3, 4, 9, CYAN)
        R(12, 3, 15, 9, CYAN)
        checker(img, [4 * u, 3 * u, 12 * u, 14 * u], 8)
        d.rectangle([4 * u, 3 * u, 12 * u - 1, 14 * u - 1],
                    outline=DARK, width=3)
        d.rectangle([4 * u, 12 * u, 12 * u - 1, 14 * u - 1], fill=DARK)
        infinity(d, 32, 30, 7, width=4)
    elif kind == "leggings":
        checker(img, [4 * u, 2 * u, 12 * u, 6 * u], 8)
        d.rectangle([4 * u, 2 * u, 12 * u - 1, 6 * u - 1],
                    outline=DARK, width=3)
        R(4, 6, 7, 14, MAGENTA)
        R(9, 6, 12, 14, CYAN_D)
    else:  # boots
        for x0, c in ((2, MAGENTA), (9, CYAN_D)):
            R(x0, 4, x0 + 4, 11, c)
            R(x0 - 1, 11, x0 + 5, 14, DARK)
    return img


def layer(with_face_opening, with_infinity):
    """128x64 worn layer (2x the 64x32 armor layout)."""
    img = Image.new("RGBA", (128, 64), CLEAR)
    checker(img, [0, 0, 128, 64], 8)
    d = ImageDraw.Draw(img)
    if with_face_opening:
        # Head front is x8-16,y8-16 in the 64x32 layout (x2 here);
        # clear it below the top band so the face shows, matching
        # the approved preview.
        d.rectangle([16, 22, 31, 31], fill=CLEAR)
    if with_infinity:
        # Torso front is x20-28,y20-32 in the 64x32 layout (x2).
        infinity(d, 48, 50, 3.5, width=2)
    return img


def font(size, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, size)


def preview(icons, layer1):
    W, H = 1600, 980
    BG = (18, 23, 33)
    PANEL = (30, 39, 53)
    LINE = (70, 88, 110)
    TEXT = (232, 238, 245)
    MUTED = (160, 175, 192)
    CY = (64, 224, 208)
    ORANGE = (255, 170, 60)
    SKIN = (246, 205, 178)
    img = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(img)
    d.text((50, 36), "fix482 《デバッグ》イモータル装備（実装）",
           font=font(52, True), fill=TEXT)
    d.text((50, 106), "おすすめ案全確定：4部位全部で発動／奈落・/killは死ぬ／状態異常は受ける",
           font=font(32), fill=MUTED)

    # Worn mock sampled from the actual layer texture.
    d.rounded_rectangle([50, 170, 560, 920], 18, fill=PANEL,
                        outline=LINE, width=2)
    d.text((84, 196), "着用イメージ", font=font(32, True), fill=CY)
    scale = 9
    # Front faces of layer1 at uniform texel scale: head front
    # (16,16)-(32,32) over skin, torso front (40,40)-(56,64),
    # arm front (88,40)-(96,64); leg fronts are the same checker.
    head = layer1.crop((16, 16, 32, 32)).resize(
        (16 * scale, 16 * scale), Image.NEAREST)
    d.rectangle([230, 250, 230 + head.width, 250 + head.height],
                fill=SKIN)
    img.paste(head, (230, 250), head)
    torso = layer1.crop((40, 40, 56, 64)).resize(
        (16 * scale, 24 * scale), Image.NEAREST)
    img.paste(torso, (230, 250 + head.height), torso)
    arm = layer1.crop((88, 40, 96, 64)).resize(
        (8 * scale, 24 * scale), Image.NEAREST)
    img.paste(arm, (230 - arm.width, 250 + head.height), arm)
    img.paste(arm, (230 + torso.width, 250 + head.height), arm)
    leg_y = 250 + head.height + torso.height
    for dx in (0, 8 * scale):
        checker(img, [230 + dx, leg_y, 230 + dx + 8 * scale,
                      leg_y + 24 * scale], 24)
    d.text((305, 880), "顔は開口部から見える／胸に∞",
           font=font(28), fill=MUTED, anchor="mm")

    d.rounded_rectangle([600, 170, 1550, 920], 18, fill=PANEL,
                        outline=LINE, width=2)
    d.text((640, 196), "仕様（実装済み）", font=font(36, True), fill=CY)
    lines = [
        "入手：クリエイティブ「アイテム」タブのみ、耐久無限",
        "発動：4部位全部。1個外すと即解除",
        "防御：最終ダメージ0（ボス・落下・炎・溶岩・爆発・",
        "　　　毒・ウィザー継続も全部0）",
        "被弾リアクション・吹き飛ばし・音・状態異常は通常通り",
        "奈落・/killだけは死ぬ（脱出用）",
        "再生能力V常時＋満腹度・隠し満腹度を満タン維持",
        "判定はサーバー側。プロトコル変更なし",
    ]
    y = 258
    for line in lines:
        d.text((640, y), line, font=font(32), fill=TEXT)
        y += 50
    names = ["ヘルム", "チェスト", "レギンス", "ブーツ"]
    for i, (piece, name) in enumerate(zip(PIECES, names)):
        cx = 720 + i * 220
        d.rounded_rectangle([cx - 80, 700, cx + 80, 860], 12,
                            fill=(24, 32, 44), outline=LINE, width=3)
        big = icons[piece].resize((128, 128), Image.NEAREST)
        img.paste(big, (cx - 64, 716), big)
        d.text((cx, 884), name, font=font(28), fill=TEXT, anchor="mm")
    d.text((640, 640), "テクスチャは適当（マゼンタ×シアン）",
           font=font(30), fill=ORANGE)
    img.save(OUT)
    return OUT


def md5(p):
    return hashlib.md5(pathlib.Path(p).read_bytes()).hexdigest()


def main():
    icons = {}
    for piece, kind in zip(PIECES,
                           ["helmet", "chest", "leggings", "boots"]):
        img = icon(kind)
        assert img.size == (64, 64)
        img.save(ITEM_TEX / f"{piece}.png")
        icons[piece] = img
        model = {"parent": "minecraft:item/generated",
                 "textures": {"layer0": f"saomod:item/{piece}"}}
        (MODELS / f"{piece}.json").write_text(
            json.dumps(model, indent=2) + "\n")
    layer1 = layer(with_face_opening=True, with_infinity=True)
    layer2 = layer(with_face_opening=False, with_infinity=False)
    assert layer1.size == (128, 64) and layer2.size == (128, 64)
    # Face opening really is transparent, chest front is not.
    assert layer1.getpixel((24, 28))[3] == 0
    assert layer1.getpixel((48, 44))[3] == 255
    layer1.save(ARMOR_TEX / "debug_immortal_layer_1.png")
    layer2.save(ARMOR_TEX / "debug_immortal_layer_2.png")

    # Wiring asserts: registration, handler, lang, creative tab.
    armor_java = (ROOT / "src/main/java/com/example/saomod/"
                  "ModArmorItems.java").read_text()
    handler = (ROOT / "src/main/java/com/example/saomod/equipment/"
               "DebugImmortalArmor.java").read_text()
    item_java = (ROOT / "src/main/java/com/example/saomod/item/"
                 "DebugImmortalArmorItem.java").read_text()
    tabs = (ROOT / "src/main/java/com/example/saomod/"
            "ModCreativeTabs.java").read_text()
    for piece in PIECES:
        assert f'"{piece}"' in armor_java, piece
        assert piece.upper() in armor_java, piece
        for lang in ("ja_jp", "en_us"):
            data = json.loads((ASSETS / f"lang/{lang}.json")
                              .read_text())
            assert f"item.saomod.{piece}" in data, (lang, piece)
    assert '"debug_immortal"' in armor_java
    assert "DEBUG_IMMORTAL_HELMET" in handler
    assert "BYPASSES_INVULNERABILITY" in handler
    assert "REGENERATION" in handler and "setFoodLevel(20)" in handler
    assert "debug_immortal.tooltip1" in item_java
    # Creative tab lists ModArmorItems.ALL, which includes the set.
    assert "ModArmorItems.ALL" in tabs
    assert "DEBUG_IMMORTAL_BOOTS" in armor_java.split("ALL =")[1]

    out = preview(icons, layer1)
    for p in [ITEM_TEX / f"{x}.png" for x in PIECES] + [
            ARMOR_TEX / "debug_immortal_layer_1.png",
            ARMOR_TEX / "debug_immortal_layer_2.png", out]:
        print(p.relative_to(ROOT), md5(p))


if __name__ == "__main__":
    main()
