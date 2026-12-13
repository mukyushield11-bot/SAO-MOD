#!/usr/bin/env python3
"""fix130: katana x8 display switch.

- Not held (inventory / ground / frame): sheathed icon -- handle +
  tsuba protruding from a straight saya, diagonal (handle lower-right,
  saya tip upper-left, same orientation as the cross icon's katana).
- Held / hotbar-selected (saomod:selected=1): crossed katana x saya
  icon (fix129 art, regenerated identically into <name>_cross.png).
- Actually in hand in world (saomod:held=1): 1024 held blade model,
  unchanged; its override is listed after selected so it wins there,
  while the HUD forces held=0 so the hotbar slot shows the cross.

Base model overrides become:
  [{selected:1 -> <name>_cross}, {held:1 -> <name>_held}]
(last matching override wins in vanilla ItemOverrides.)
"""
import hashlib
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix119 as g119  # noqa: E402
import gen_fix124 as g124  # noqa: E402
import gen_fix129 as g129  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
SS, W = g124.SS, g124.W
C, mix = g124.C, g124.mix


def sheathed_layer(name, pal, onimaru):
    """Horizontal sheathed katana: handle left, tsuba, straight saya
    to the right (blade fully inside, none showing)."""
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    y = 32.0
    base = C(g124.SAYA[name])
    x_mouth, x_tip, h = 23.5, 61.0, 3.4
    # straight saya body (fix128: constant width, no sori, blunt tip)
    d.polygon([(x_mouth * SS, (y - h) * SS), (x_tip * SS, (y - h + 0.3) * SS),
               (x_tip * SS, (y + h - 0.3) * SS), (x_mouth * SS, (y + h) * SS)],
              fill=base, outline=(8, 8, 12, 255))
    d.line([(x_mouth + 1) * SS, (y - 2.1) * SS, (x_tip - 0.5) * SS, (y - 2.1) * SS],
           fill=mix(base, (255, 255, 255), 0.38), width=SS)
    d.line([(x_mouth + 1) * SS, (y + 2.4) * SS, (x_tip - 0.5) * SS, (y + 2.4) * SS],
           fill=C(pal["accent"]), width=SS // 2)
    # kojiri cap at saya tip
    d.rounded_rectangle([(x_tip - 3.2) * SS, (y - h - 0.2) * SS,
                         (x_tip + 0.6) * SS, (y + h + 0.2) * SS],
                        radius=1.4 * SS, fill=C(pal["metal"]),
                        outline=(8, 8, 12, 255), width=SS // 2)
    # sageo cord loop hanging below near the mouth
    d.arc([27 * SS, (y + 2) * SS, 36 * SS, (y + 12) * SS], start=300, end=190,
          fill=C(pal["wrap"]), width=2 * SS)
    # koiguchi mouth band, hard against the tsuba
    d.rounded_rectangle([(x_mouth - 0.4) * SS, (y - h - 0.3) * SS,
                         (x_mouth + 3.6) * SS, (y + h + 0.3) * SS],
                        radius=1.2 * SS, fill=C(pal["metal"]),
                        outline=(8, 8, 12, 255), width=SS // 2)
    d.line([(x_mouth + 1.6) * SS, (y - h - 0.3) * SS,
            (x_mouth + 1.6) * SS, (y + h + 0.3) * SS],
           fill=C(pal["accent"]), width=SS // 2)
    if onimaru:
        g124.flame(d, 21.0, y)
    g124.draw_handle(d, 2.0, 19.0, y, pal)
    g124.draw_tsuba(d, 21.0, y, pal)
    return im


def make_sheathed(name, pal):
    onimaru = name == "onimaru_kunitsuna"
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    # same diagonal as the cross icon's katana: tip upper-left,
    # handle lower-right, so switching selected<->sheathed keeps pose
    g129.place(im, sheathed_layer(name, pal, onimaru), 180 - 38)
    return im.resize((64, 64), Image.LANCZOS)


def md5(p):
    return hashlib.md5(Path(p).read_bytes()).hexdigest()


def main():
    held_before = {n: md5(TEX / f"{n}_held.png") for n in g119.SWORDS}
    rows = []
    for name, pal in g119.SWORDS.items():
        sheathed = make_sheathed(name, pal)
        sheathed.save(TEX / f"{name}.png", optimize=True)
        cross = g129.make_icon(name, pal)
        cross.save(TEX / f"{name}_cross.png", optimize=True)
        for label, icon in (("sheathed", sheathed), ("cross", cross)):
            bb = icon.getchannel("A").getbbox()
            print(name, label, icon.size, "bbox", bb)
            assert bb and bb[0] >= 0 and bb[1] >= 0 and bb[2] <= 64 and bb[3] <= 64
        # cross flat model (GUI only in practice: held override wins
        # in world, HUD forces held=0 so hotbar shows this)
        cross_model = {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"saomod:item/{name}_cross"},
        }
        (MODELS / f"{name}_cross.json").write_text(
            json.dumps(cross_model, indent=2) + "\n")
        # base model: sheathed icon + selected->cross, held->held blade
        base_path = MODELS / f"{name}.json"
        base = json.loads(base_path.read_text())
        assert base["textures"]["layer0"] == f"saomod:item/{name}"
        base["overrides"] = [
            {"predicate": {"saomod:selected": 1},
             "model": f"saomod:item/{name}_cross"},
            {"predicate": {"saomod:held": 1},
             "model": f"saomod:item/{name}_held"},
        ]
        base_path.write_text(json.dumps(base, indent=2) + "\n")
        rows.append((name, sheathed, cross))
    for n, h in held_before.items():
        assert md5(TEX / f"{n}_held.png") == h, n
    print("held textures unchanged")

    S = 240
    prev = Image.new("RGB", (S * 4, (S + 36) * 4 + 84), (30, 32, 38))
    d = ImageDraw.Draw(prev)
    d.text((10, 12), "fix130 katana display: left = sheathed (inventory / not held),"
           " right = crossed (hotbar selected / held slot)", fill=(255, 230, 150))
    d.text((10, 32), "in-world hand still shows the 1024 held blade (unchanged)",
           fill=(200, 210, 220))
    for i, (name, sheathed, cross) in enumerate(rows):
        x = (i % 2) * S * 2
        y = 60 + (i // 2) * (S + 36)
        for j, icon in enumerate((sheathed, cross)):
            cx = x + j * S
            for yy in range(y, y + S, 24):
                for xx in range(cx, cx + S, 24):
                    if ((xx - cx) // 24 + (yy - y) // 24) % 2 == 0:
                        d.rectangle([xx, yy, xx + 23, yy + 23], fill=(52, 56, 66))
            big = icon.resize((S, S), Image.NEAREST)
            prev.paste(big, (cx, y), big)
            o = icon.resize((72, 72), Image.NEAREST)
            prev.paste(o, (cx + 6, y + 6), o)
            d.rectangle([cx + 6, y + 6, cx + 78, y + 78],
                        outline=(255, 230, 150), width=2)
        d.text((x + 8, y + S + 8), g124.LABELS[name] + "  [sheathed | cross]",
               fill=(255, 255, 170))
    prev.save(ROOT / "preview_fix130_katana_display.png")
    print("preview saved")


if __name__ == "__main__":
    main()
