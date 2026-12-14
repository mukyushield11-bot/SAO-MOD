#!/usr/bin/env python3
"""fix359 preview: camp layout (top-down schematic), member skins
(front), drops. Asserts the wiring first. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path("src/main/java/com/example/saomod")
TEX = pathlib.Path("src/main/resources/assets/saomod/textures")


def read(p):
    return (ROOT / p).read_text(encoding="utf-8")


def check():
    ent = read("entity/ArmedGroupEntity.java")
    camp = read("ggo/ArmedGroupCamp.java")
    ticket = read("item/GunSkinTicketItem.java")
    assert "skinChance" in ent and "0.30" in ent and "0.60" in ent
    assert "GunSkinTicketItem.create" in ent
    assert "ModItems.CREDIT" in ent
    assert "setAlertOthers" in ent
    assert "CHANCE = 0.02" in camp and "plotClear" in camp
    assert "QUARTZ_STAIRS" in camp and "OAK_STAIRS" in camp
    assert "CAMPFIRE" in camp and "lootChest" in camp
    assert "GunSkin.apply" in ticket
    assert "ARMED_GROUP_MEMBER" in read("ModEntities.java")
    assert "GUN_SKIN_TICKET" in read("ModItems.java")
    assert "ArmedGroupRenderer" in read("client/ClientSetup.java")
    for name in ["armed_rifleman", "armed_shotgunner", "armed_leader"]:
        im = Image.open(TEX / f"entity/{name}.png")
        assert im.size == (64, 64), name
    assert Image.open(TEX / "item/gun_skin_ticket.png").size == (64, 64)


def font(size):
    for p in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()


def jp_font(size):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()


def skin_front(name):
    """Compose a front view from the 64x64 player skin."""
    im = Image.open(TEX / f"entity/{name}.png").convert("RGBA")
    out = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    out.paste(im.crop((8, 8, 16, 16)), (4, 0))          # head
    out.paste(im.crop((40, 8, 48, 16)), (4, 0), im.crop((40, 8, 48, 16)))
    out.paste(im.crop((20, 20, 28, 32)), (4, 8))        # torso
    out.paste(im.crop((44, 20, 48, 32)), (0, 8))        # right arm
    out.paste(im.crop((36, 52, 40, 64)), (12, 8))       # left arm
    out.paste(im.crop((4, 20, 8, 32)), (4, 20))         # right leg
    out.paste(im.crop((20, 52, 24, 64)), (8, 20))       # left leg
    return out.resize((16 * 7, 32 * 7), Image.NEAREST)


def main():
    check()
    W, H = 1100, 640
    img = Image.new("RGB", (W, H), (26, 32, 28))
    d = ImageDraw.Draw(img)
    title = jp_font(34)
    body = jp_font(21)
    small = jp_font(18)
    d.text((30, 22), "fix359 武装集団のキャンプ", font=title,
           fill=(240, 240, 230))
    d.text((30, 68), "オーバーワールドのフィールドに出現（48〜80ブロック先・座標通知あり）",
           font=body, fill=(190, 205, 190))

    # --- camp top-down schematic (left) ---
    ox, oy, cell = 50, 130, 34
    # ground
    d.rectangle([ox - 8, oy - 8, ox + 11 * cell + 8,
                 oy + 9 * cell + 8], fill=(74, 102, 58))
    def cell_rect(lx, lz, color, label=None):
        x = ox + (lx + 5) * cell
        y = oy + (lz + 4) * cell
        d.rectangle([x + 1, y + 1, x + cell - 2, y + cell - 2],
                    fill=color)
        if label:
            d.text((x + 4, y + 6), label, font=small,
                   fill=(20, 20, 20))
    # tents
    for lz in range(-4, -1):
        for i, lx in enumerate(range(-5, 0)):
            shade = [200, 225, 245, 225, 200][i]
            cell_rect(lx, lz, (shade, shade, shade - 10))
        for i, lx in enumerate(range(1, 6)):
            shade = [140, 175, 205, 175, 140][i]
            cell_rect(lx, lz, (shade, int(shade * 0.75),
                                int(shade * 0.45)))
    d.text((ox + 6, oy + 34), "白テント", font=small, fill=(60, 60, 60))
    d.text((ox + 6 * cell + 6, oy + 34), "木テント", font=small,
           fill=(60, 40, 20))
    cell_rect(0, -4, (190, 40, 36), "旗")
    cell_rect(0, 1, (240, 130, 40), "火")
    cell_rect(-2, 1, (110, 80, 50))
    cell_rect(2, 1, (110, 80, 50))
    cell_rect(1, 3, (70, 90, 120), "釜")
    cell_rect(3, 0, (150, 110, 60), "箱")
    cell_rect(4, 0, (130, 95, 55), "樽")
    cell_rect(5, 1, (130, 95, 55), "樽")
    cell_rect(-4, 0, (160, 125, 80), "作")
    cell_rect(-3, 2, (170, 135, 90))
    cell_rect(-2, 2, (170, 135, 90))
    cell_rect(-5, 3, (215, 190, 90), "藁")
    cell_rect(-5, 4, (250, 200, 90), "灯")
    cell_rect(5, 4, (250, 200, 90), "灯")
    # members
    for lx, lz, c in [(0, 0, (220, 50, 45)), (-3, 0, (90, 160, 80)),
                      (3, 2, (90, 160, 80)), (1, 4, (90, 120, 200))]:
        x = ox + (lx + 5) * cell + cell // 2
        y = oy + (lz + 4) * cell + cell // 2
        d.ellipse([x - 11, y - 11, x + 11, y + 11], fill=c,
                  outline=(255, 255, 255), width=2)
    lx = ox
    for c, label in [((220, 50, 45), "リーダー"),
                     ((90, 160, 80), "ライフルマン"),
                     ((90, 120, 200), "ショットガンナー")]:
        d.ellipse([lx, oy + 9 * cell + 24, lx + 14,
                   oy + 9 * cell + 38], fill=c)
        d.text((lx + 18, oy + 9 * cell + 22), label, font=small,
               fill=(220, 225, 215))
        lx += 18 + int(d.textlength(label, font=small)) + 14
    d.text((ox, oy + 9 * cell + 52), "（4〜5体・敵対）", font=small,
           fill=(220, 225, 215))

    # --- member skins (right) ---
    names = [("armed_rifleman", "ライフルマン"),
             ("armed_shotgunner", "ショットガンナー"),
             ("armed_leader", "リーダー")]
    x = 500
    for name, label in names:
        front = skin_front(name)
        img.paste(front, (x, 130), front)
        tw = d.textlength(label, font=small)
        d.text((x + 56 - tw / 2, 362), label, font=small,
               fill=(230, 230, 220))
        x += 150

    # --- drops ---
    ticket = Image.open(TEX / "item/gun_skin_ticket.png").convert("RGBA")
    ticket = ticket.resize((96, 96), Image.NEAREST)
    img.paste(ticket, (500, 420), ticket)
    lines = [
        "ドロップ：クレジット確定",
        "（員25〜60／リーダー120〜220）",
        "銃スキンチケット中確率（員30%／リーダー60%）",
        "オフハンドに銃＋右クリックでスキン適用",
        "銃で撃ってくる（距離・疾走で命中率低下）",
        "1体を殴ると全員敵対／宝箱にもクレジット",
    ]
    y = 420
    for line in lines:
        d.text((615, y), line, font=body, fill=(225, 230, 220))
        y += 32
    img.save("preview_fix359_armed_camp.png")
    print("preview_fix359_armed_camp.png")


if __name__ == "__main__":
    main()
