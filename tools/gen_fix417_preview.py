#!/usr/bin/env python3
"""fix417 preview: integrate user-supplied SAO-Guild-32.zip armor.

8 sets x 4 pieces, supplied textures byte-identical (only file names
mapped onto existing ids for fuurinkazan / holy_dragon /
laughing_coffin). Moon Weaver is existence only (placeholder).
"""
import hashlib
import json
import pathlib
import zipfile

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"
SUPPLIED = ROOT.parent / "user/files/SAO-Guild-32.zip"

# supplied set id -> (in-game set id, Japanese label, note)
SETS = [
    ("furinkazan", "fuurinkazan", "風林火山", "既存IDへ差し替え"),
    ("divine_dragon_alliance", "holy_dragon", "聖竜連合", "既存IDへ差し替え"),
    ("laughing_coffin", "laughing_coffin", "笑う棺桶", "既存IDへ差し替え"),
    ("dawn_guard", "dawn_guard", "暁守護隊", "新規"),
    ("ember_forge", "ember_forge", "熾火鍛造隊", "新規"),
    ("frost_crystal", "frost_crystal", "霜結晶隊", "新規"),
    ("moon_weaver", "moon_weaver", "月影の術師", "存在のみ・中身なし"),
    ("verdant_ranger", "verdant_ranger", "翠緑狩猟隊", "新規"),
]
PARTS = ["helmet", "chestplate", "leggings", "boots"]

# --- wiring asserts -------------------------------------------------
z = zipfile.ZipFile(SUPPLIED)
assert len(z.namelist()) == 48, z.namelist()
for sup, dst, _ja, _note in SETS:
    for part in PARTS:
        data = z.read(f"assets/saomod/textures/item/{sup}_{part}.png")
        p = RES / f"textures/item/{dst}_{part}.png"
        assert p.exists(), p
        assert hashlib.md5(p.read_bytes()).hexdigest() == hashlib.md5(data).hexdigest(), p
        assert Image.open(p).size == (64, 64), p
        model = RES / f"models/item/{dst}_{part}.json"
        assert json.loads(model.read_text())["textures"]["layer0"] == f"saomod:item/{dst}_{part}", model
    for layer in (1, 2):
        data = z.read(f"assets/saomod/textures/models/armor/{sup}_layer_{layer}.png")
        p = RES / f"textures/models/armor/{dst}_layer_{layer}.png"
        assert hashlib.md5(p.read_bytes()).hexdigest() == hashlib.md5(data).hexdigest(), p
        assert Image.open(p).size == (128, 64), p

java = (ROOT / "src/main/java/com/example/saomod/ModArmorItems.java").read_text()
for _sup, dst, _ja, _note in SETS:
    for part in PARTS:
        assert f'"{dst}_{part}"' in java, (dst, part)
assert "existence only" in java
assert "pieces, for the creative tab" in java
for lang in ("ja_jp", "en_us"):
    entries = json.loads((RES / f"lang/{lang}.json").read_text())
    for _sup, dst, _ja, _note in SETS:
        for part in PARTS:
            assert f"item.saomod.{dst}_{part}" in entries, (lang, dst, part)

# --- preview image --------------------------------------------------
SS = 2
W, H = 1280, 1080
img = Image.new("RGB", (W * SS, H * SS), (0x1E, 0x26, 0x33))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


d.text((48 * SS, 30 * SS), "fix417 ギルド装備32点（供給ZIP統合）", font=F(34), fill=(240, 214, 150))
d.text((48 * SS, 78 * SS),
       "SAO-Guild-32.zip 8セット×4部位／供給テクスチャ改変なし（md5一致）／風林火山・聖竜連合・笑う棺桶は既存IDへ差し替え、新規5セット20点追加",
       font=F(16, False), fill=(170, 190, 210))
labels = ["兜", "胴鎧", "脚鎧", "具足"]
for row, (_sup, dst, ja, note) in enumerate(SETS):
    y = 128 + row * 116
    d.text((48 * SS, (y + 24) * SS), ja, font=F(23), fill=(235, 240, 248))
    d.text((48 * SS, (y + 56) * SS), dst, font=F(13, False), fill=(140, 160, 180))
    d.text((48 * SS, (y + 78) * SS), note, font=F(13, False), fill=(240, 214, 150))
    for col, part in enumerate(PARTS):
        x = 250 + col * 150
        d.rounded_rectangle([x * SS, y * SS, (x + 132) * SS, (y + 104) * SS],
                            radius=12 * SS, fill=(0x2B, 0x36, 0x42), outline=(110, 135, 160), width=2 * SS)
        icon = Image.open(RES / f"textures/item/{dst}_{part}.png").convert("RGBA")
        icon = icon.resize((88 * SS, 88 * SS), Image.NEAREST)
        img.paste(icon, ((x + 22) * SS, (y + 2) * SS), icon)
        d.text(((x + 52) * SS, (y + 88) * SS), labels[col], font=F(14), fill=(200, 215, 230), anchor="ma")
    x = 250 + 4 * 150
    d.rounded_rectangle([x * SS, y * SS, (x + 132) * SS, (y + 104) * SS],
                        radius=12 * SS, fill=(0x2B, 0x36, 0x42), outline=(110, 135, 160), width=2 * SS)
    layer = Image.open(RES / f"textures/models/armor/{dst}_layer_1.png").convert("RGBA")
    torso = layer.crop((40, 40, 80, 64)).resize((80 * SS, 48 * SS), Image.NEAREST)
    img.paste(torso, ((x + 26) * SS, (y + 14) * SS), torso)
    d.text(((x + 52) * SS, (y + 88) * SS), "着用(胴)", font=F(14), fill=(200, 215, 230), anchor="ma")

d.text((48 * SS, (H - 36) * SS),
       "月影の術師は存在のみ（仮ステータス・特殊効果なし・入手経路なし）／数値は仮／プロトコル変更なし／テクスチャ48枚ZIPアップロード必要",
       font=F(15, False), fill=(170, 190, 210))
out = ROOT / "preview_fix417_guild_armor32.png"
img.resize((W, H), Image.LANCZOS).save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
