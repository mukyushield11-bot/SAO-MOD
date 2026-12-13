#!/usr/bin/env python3
"""fix280 preview: SAO NPC 11人 front view from supplied skins.

Asserts the shipped textures are byte-identical to SAO-NPC-11.zip
(no repaint/recolour/resize) and that registration wiring exists.
Idempotent: same inputs -> same PNG.
"""
import hashlib
import io
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/entity"
SUPPLIED = Path.home() / "workspace/user/files/SAO-NPC-11.zip"

NPCS = [
    ("kirito_sao", "キリト(SAO)", "Aincrad 22F 友好"),
    ("asuna_sao", "アスナ(SAO)", "Aincrad 22F 友好"),
    ("klein", "クライン", "Aincrad 1F 友好"),
    ("agil", "エギル", "Aincrad 50F 友好"),
    ("lisbeth", "リズベット", "Aincrad 48F 友好"),
    ("silica", "シリカ", "Aincrad 35F 友好"),
    ("yui_sao", "ユイ(SAO)", "Aincrad 22F 友好"),
    ("argo", "アルゴ", "Aincrad 1F 友好"),
    ("sinon_alo", "シノン(ALO)", "妖精の村 友好"),
    ("leafa_alo", "リーファ(ALO)", "妖精の村 友好"),
    ("death_gun", "デスガン", "砂漠=敵対 / 総督府=中立"),
]


def check() -> None:
    with zipfile.ZipFile(SUPPLIED) as z:
        names = [n for n in z.namelist() if n.endswith(".png")]
        assert len(names) == 11, names
        for name in names:
            supplied = z.read(name)
            shipped = (TEX / Path(name).name).read_bytes()
            assert hashlib.md5(supplied).hexdigest() == \
                hashlib.md5(shipped).hexdigest(), name
    entity = (ROOT / "src/main/java/com/example/saomod/entity"
              / "SaoNpcEntity.java").read_text()
    placement = (ROOT / "src/main/java/com/example/saomod/npc"
                 / "SaoNpcPlacement.java").read_text()
    entities = (ROOT / "src/main/java/com/example/saomod"
                / "ModEntities.java").read_text()
    for token in ("Behavior.FRIENDLY", "Behavior.NEUTRAL",
                  "Behavior.HOSTILE", "checkDeathGunSpawn"):
        assert token in entity, token
    for token in ("placeAincradNpcs", "fairy_village",
                  "DEATH_GUN_GLOCKEN"):
        assert token in placement, token
    assert "registerNpcs" in entities
    modifier = (ROOT / "src/main/resources/data/saomod/forge"
                / "biome_modifier/death_gun_spawn.json").read_text()
    assert "minecraft:desert" in modifier


def front(skin: Image.Image) -> Image.Image:
    """Compose the front faces of a 64x64 player skin."""
    out = Image.new("RGBA", (16, 32), (0, 0, 0, 0))

    def paste(box, x, y):
        out.alpha_composite(skin.crop(box), (x, y))

    paste((44, 20, 48, 32), 0, 8)    # right arm
    paste((36, 52, 40, 64), 12, 8)   # left arm
    paste((4, 20, 8, 32), 4, 20)     # right leg
    paste((20, 52, 24, 64), 8, 20)   # left leg
    paste((20, 20, 28, 32), 4, 8)    # torso
    paste((20, 36, 28, 48), 4, 8)    # jacket overlay
    paste((8, 8, 16, 16), 4, 0)      # head
    paste((40, 8, 48, 16), 4, 0)     # hat overlay
    return out


def main() -> None:
    check()
    font_path = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
    try:
        font = ImageFont.truetype(font_path, 15)
        title_font = ImageFont.truetype(font_path, 22)
    except OSError:
        font = ImageFont.load_default()
        title_font = font
    cols, cell_w, cell_h, scale = 6, 150, 230, 5
    rows = (len(NPCS) + cols - 1) // cols
    img = Image.new("RGB", (cols * cell_w, 50 + rows * cell_h),
                    (24, 28, 38))
    draw = ImageDraw.Draw(img)
    draw.text((16, 12), "fix280 SAO NPC 11人 (供給スキンそのまま)",
              font=title_font, fill=(255, 255, 255))
    for i, (tex, name, where) in enumerate(NPCS):
        skin = Image.open(TEX / f"{tex}.png").convert("RGBA")
        assert skin.size == (64, 64), tex
        body = front(skin).resize((16 * scale, 32 * scale),
                                  Image.NEAREST)
        x = (i % cols) * cell_w + (cell_w - 16 * scale) // 2
        y = 50 + (i // cols) * cell_h + 6
        img.paste(body, (x, y), body)
        draw.text(((i % cols) * cell_w + 10, y + 32 * scale + 6),
                  name, font=font, fill=(255, 220, 150))
        draw.text(((i % cols) * cell_w + 10, y + 32 * scale + 28),
                  where, font=font, fill=(190, 205, 225))
    out = ROOT / "preview_fix280_sao_npc.png"
    buf = io.BytesIO()
    img.save(buf, "PNG")
    out.write_bytes(buf.getvalue())
    print(out, hashlib.md5(buf.getvalue()).hexdigest())


if __name__ == "__main__":
    main()
