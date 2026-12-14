#!/usr/bin/env python3
"""fix348 preview: お手伝いロボット card-wall weapon shop.

Asserts the wiring (robot opens custom screen, buy packet,
server validation, protocol bump) then draws a schematic of the
card wall from the reference image: pale cards, gun icons, teal
information boxes, coloured markers, segmented stat bars.
"""
import glob
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"


def check():
    ent = (JAVA / "entity/GgoMerchantEntity.java").read_text()
    assert "OpenRobotShopPacket" in ent
    assert "weaponCatalog()" in ent
    assert "buyWeapon" in ent
    assert "クレジットが足りない" in ent
    screen = (JAVA / "client/RobotShopScreen.java").read_text()
    assert "RobotBuyPacket" in screen
    assert "所持クレジット" in screen
    net = (JAVA / "network/ModNetwork.java").read_text()
    assert '"36-robotshop1"' in net
    assert "OpenRobotShopPacket.class" in net
    assert "RobotBuyPacket.class" in net
    handlers = (JAVA / "client/ClientPacketHandlers.java").read_text()
    assert "openRobotShop" in handlers


def jp(size):
    for pat in ["/usr/share/fonts/**/NotoSansCJK*.ttc",
                "/usr/share/fonts/**/NotoSansJP*.otf",
                "/usr/share/fonts/**/ipag*.ttf"]:
        hits = glob.glob(pat, recursive=True)
        if hits:
            return ImageFont.truetype(hits[0], size)
    return ImageFont.load_default()


TEAL = (18, 181, 165)
TEAL_DARK = (11, 124, 114)
INK = (45, 55, 65)
DIM = (107, 118, 128)

GUNS = [
    ("ak47", "AK-47", "AR", 24),
    ("m4a1", "M4A1", "AR", 24),
    ("mp5", "MP5", "SMG", 18),
    ("p90", "P90", "SMG", 18),
    ("glock21", "グロック21", "ハンドガン", 12),
    ("m24", "M24", "SR", 40),
    ("m40a3", "M40A3", "SR", 40),
    ("hecate_ii", "ヘカートⅡ", "AMR", 64),
]


def main():
    check()
    img = Image.new("RGB", (960, 620), (16, 24, 24))
    d = ImageDraw.Draw(img)
    d.rectangle([24, 16, 936, 604], fill=(232, 239, 239))
    d.rectangle([24, 16, 936, 19], fill=TEAL)
    d.text((40, 30), "お手伝いロボット  武器購入", font=jp(24), fill=INK)
    bal = "所持クレジット: 128"
    d.text((920 - d.textlength(bal, font=jp(20)), 32), bal,
           font=jp(20), fill=TEAL_DARK)
    chips = ["全部", "ハンドガン", "SMG", "アサルトライフル",
             "スナイパーライフル", "対物ライフル"]
    x = 40
    for i, chip in enumerate(chips):
        w = d.textlength(chip, font=jp(16)) + 18
        d.rectangle([x, 70, x + w, 96],
                    fill=TEAL if i == 0 else (255, 255, 255))
        d.text((x + 9, 74), chip, font=jp(16),
               fill=(255, 255, 255) if i == 0 else INK)
        x += w + 8

    tex = ROOT / "src/main/resources/assets/saomod/textures/item"
    card_w, card_h, gap = 208, 150, 12
    for i, (tex_id, name, cat, price) in enumerate(GUNS):
        cx = 40 + (i % 4) * (card_w + gap)
        cy = 112 + (i // 4) * (card_h + gap)
        d.rectangle([cx, cy, cx + card_w, cy + card_h],
                    fill=(242, 247, 247))
        d.rectangle([cx, cy, cx + card_w, cy + 4], fill=TEAL)
        if i == 0:  # hover frame
            d.rectangle([cx, cy, cx + card_w, cy + card_h],
                        outline=TEAL, width=4)
        d.text((cx + 10, cy + 10), name, font=jp(18), fill=INK)
        d.rectangle([cx + card_w - 34, cy + 12,
                     cx + card_w - 26, cy + 20], fill=(224, 72, 62))
        d.rectangle([cx + card_w - 22, cy + 12,
                     cx + card_w - 14, cy + 20], fill=TEAL)
        icon = Image.open(tex / f"{tex_id}.png").convert("RGBA")
        icon = icon.resize((88, 88), Image.NEAREST)
        img.paste(icon, (cx + card_w // 2 - 44, cy + 24), icon)
        d = ImageDraw.Draw(img)
        box_w = d.textlength(cat, font=jp(15)) + 18
        d.rectangle([cx + 8, cy + card_h - 52,
                     cx + 8 + box_w, cy + card_h - 24], fill=TEAL)
        d.text((cx + 17, cy + card_h - 47), cat, font=jp(15),
               fill=(255, 255, 255))
        price_s = f"{price} クレジット"
        d.text((cx + card_w - d.textlength(price_s, font=jp(15)) - 10,
                cy + card_h - 47), price_s, font=jp(15),
               fill=TEAL_DARK)
        colors = [(224, 72, 62), (240, 138, 60), (245, 197, 66),
                  (155, 212, 90), TEAL]
        for s in range(10):
            sx = cx + 8 + s * ((card_w - 16) // 10)
            d.rectangle([sx, cy + card_h - 16,
                         sx + (card_w - 16) // 10 - 2,
                         cy + card_h - 8],
                        fill=colors[s // 2] if s < 6
                        else (201, 212, 212))
    d.text((40, 566),
           "クリックで購入 / ホイールでスクロール / ESCで閉じる"
           "　（参考画像の壁一面カード＋ティール情報枠）",
           font=jp(17), fill=DIM)
    out = ROOT / "preview_fix348_robot_shop.png"
    img.save(out)
    print(out)


if __name__ == "__main__":
    main()
