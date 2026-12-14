#!/usr/bin/env python3
"""fix344 preview + wiring asserts (textures 64px, held models, mate growth)."""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
LANG = json.loads((ROOT / "src/main/resources/assets/saomod/lang/ja_jp.json")
                  .read_text(encoding="utf-8"))
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

GROUPS = [
    ("片手剣9（held 64px）",
     "small_sword short_sword bronze_sword steel_blade anneal_blade "
     "elven_stout_sword sword_of_eventide sword_of_volupta "
     "queens_knightsword".split(), "_held"),
    ("細剣13（held 64px）",
     "plain_rapier iron_rapier steel_rapier guards_rapier wind_fleuret "
     "taran_village_rapier chivalric_rapier wintry_stroke wooden_rapier "
     "stone_rapier vanilla_iron_rapier diamond_rapier "
     "netherite_rapier".split(), "_held"),
    ("短剣8＋斧・鎌",
     "table_knife nam_dagger dirk_of_agony ebon_dagger mate_chopper "
     "sword_breaker kitchen_knife incisive_kitchen_knife harsh_hatchet "
     "iron_scythe".split(), None),
    ("周り（参考・既存64px）",
     "smart_lance guard_lance cross_spear smith_hammer bronze_hammer "
     "iron_hammer throwing_dagger boomerang chakram pebble".split(), ""),
]


def suffix(i, suf):
    if suf is not None:
        return suf
    return "" if i in ("harsh_hatchet", "iron_scythe") else "_held"


def main():
    total = 0
    for _, ids, suf in GROUPS[:3]:
        for i in ids:
            s = suffix(i, suf)
            tex = Image.open(TEX / f"{i}{s}.png").convert("RGBA")
            assert tex.size == (64, 64), (i, tex.size)
            a = np.array(tex)[:, :, 3]
            assert set(np.unique(a)) <= {0, 255}, i
            assert (a > 0).sum() > 200, i
            if s == "_held":
                m = json.loads((MODEL / f"{i}_held.json").read_text())
                assert m["textures"]["all"] == f"saomod:item/{i}_held", i
                assert len(m["elements"]) >= 20, (i, len(m["elements"]))
                for e in m["elements"]:
                    assert all(0 <= e["from"][k] < e["to"][k] <= 16
                               for k in range(3)), i
            total += 1
    assert total == 32, total
    for g in range(1, 8):  # mate chopper growth models share new elements
        m = json.loads((MODEL / f"mate_chopper_held_g{g}.json").read_text())
        base = json.loads((MODEL / "mate_chopper_held.json").read_text())
        assert m["elements"] == base["elements"], g
        assert m["display"]["thirdperson_righthand"]["scale"][0] > 1.327
    gen = (ROOT / "tools/gen_fix344_textures.py").read_text()
    for token in ("rapier_cup", "cleaver", "draw_scythe", "draw_hatchet",
                  "elements_for", "grip_px"):
        assert token in gen, token

    cols, cw, ch = 6, 240, 278
    rows = sum((len(ids) + cols - 1) // cols for _, ids, _ in GROUPS)
    W, H = cols * cw + 32, 64 + len(GROUPS) * 44 + rows * ch + 16
    im = Image.new("RGB", (W, H), (32, 36, 44))
    d = ImageDraw.Draw(im)
    d.text((16, 14), "fix344 テクスチャ合わせ 64px調"
           "（1枚目held＋アイアン・サイズ/ハチェット）",
           font=ImageFont.truetype(FONTB, 30), fill=(255, 255, 255))
    y = 64
    for title, ids, suf in GROUPS:
        d.rectangle([16, y + 6, W - 16, y + 40], fill=(52, 58, 70))
        d.text((28, y + 10), title, font=ImageFont.truetype(FONTB, 24),
               fill=(255, 209, 102))
        y += 44
        for idx, i in enumerate(ids):
            cx, cy = 16 + (idx % cols) * cw, y + (idx // cols) * ch
            d.rectangle([cx + 4, cy + 4, cx + cw - 4, cy + ch - 4],
                        fill=(58, 64, 76), outline=(84, 92, 108))
            s = suffix(i, suf)
            src = Image.open(TEX / f"{i}{s}.png").convert("RGBA")
            th = src.resize((208, 208), Image.NEAREST)
            im.paste(th, (cx + 16, cy + 8), th)
            nm = LANG.get(f"item.saomod.{i}", i)
            f = ImageFont.truetype(FONTB, 21)
            while d.textlength(nm, font=f) > cw - 16 and f.size > 13:
                f = ImageFont.truetype(FONTB, f.size - 1)
            d.text((cx + cw // 2, cy + 220), nm, anchor="ma", font=f,
                   fill=(255, 255, 255))
            d.text((cx + cw // 2, cy + 248), f"{i}{s} {src.width}px",
                   anchor="ma", font=ImageFont.truetype(FONT, 14),
                   fill=(170, 178, 190))
        y += ((len(ids) + cols - 1) // cols) * ch
    out = ROOT / "preview_fix344_textures.png"
    im.save(out)
    print(out.name, im.size,
          hashlib.md5(out.read_bytes()).hexdigest()[:12])


if __name__ == "__main__":
    main()
