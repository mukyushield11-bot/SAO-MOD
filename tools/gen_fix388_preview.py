#!/usr/bin/env python3
"""fix388 preview: shield edge/texture before-after (schematic)."""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
BEFORE = Path.home() / "workspace/.tmp-fix386/before.png"
SHOT = Path.home() / "workspace/user/media_library/image/image-cd33beae.png"

def font(size):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def checker(w, h, cell=16):
    im = Image.new("RGB", (w, h), (200, 200, 200))
    d = ImageDraw.Draw(im)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            if (x // cell + y // cell) % 2:
                d.rectangle([x, y, x + cell, y + cell], fill=(150, 150, 150))
    return im

def main():
    after = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
    held = json.loads((MODEL / "liberator_shield_held.json").read_text())
    blocking = json.loads((MODEL / "liberator_shield_blocking.json").read_text())
    assert held["elements"] == blocking["elements"]
    zs = [e[k][2] for e in held["elements"] for k in ("from", "to")]
    assert abs(min(zs) - 7.84) < 0.01 and abs(max(zs) - 8.16) < 0.01, zs
    side_uvs = {tuple(f["uv"]) for e in held["elements"]
                for fn, f in e["faces"].items()
                if fn in ("west", "east", "up", "down")}
    assert side_uvs == {(4.80, 4.65, 4.90, 4.75)}, side_uvs
    assert held["display"]["firstperson_lefthand"]["rotation"] == [0, 90, 0]
    assert blocking["display"]["firstperson_lefthand"]["translation"][1] == -3.6

    W, H = 1200, 760
    canvas = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(canvas)
    d.text((30, 18), "fix388 Liberator shield texture / edge", font=font(30), fill=(255,255,255))
    d.text((30, 58), "transparent RGB grey burst cleaned / side faces = silver rim / plate depth halved",
           font=font(17), fill=(180,190,205))
    if SHOT.exists():
        shot = Image.open(SHOT).convert("RGB")
        crop = shot.crop((330, 420, 560, 980)).resize((230, 560))
        canvas.paste(crop, (30, 110))
    d.text((30, 680), "before (in game): thick striped slab", font=font(16), fill=(255,200,120))
    panels = []
    if BEFORE.exists():
        panels.append(("before tex @64px", Image.open(BEFORE).convert("RGBA")))
    panels.append(("after tex @64px", after))
    x = 300
    for label, tex in panels:
        small = tex.resize((64,64), Image.LANCZOS).resize((256,256), Image.NEAREST)
        bg = checker(256,256); bg.paste(small, (0,0), small)
        canvas.paste(bg, (x, 110))
        d.text((x, 375), label, font=font(16), fill=(255,255,255))
        x += 290
    d.text((300, 430), "plate edge (side face stretched):", font=font(17), fill=(255,255,255))
    if BEFORE.exists():
        b = Image.open(BEFORE).convert("RGBA")
        col = b.crop((480, 85, 500, 906)).resize((90, 180))
        canvas.paste(col.convert("RGB"), (300, 465))
        d.text((300, 652), "before: interior column stripes", font=font(15), fill=(255,200,120))
    rim = after.crop((307, 297, 314, 304)).resize((45, 180))
    canvas.paste(rim.convert("RGB"), (470, 465))
    d.text((430, 680), "after: silver rim, half depth", font=font(15), fill=(160,255,180))
    bg = checker(256,256)
    t = after.resize((256,256), Image.LANCZOS)
    bg.paste(t, (0,0), t)
    canvas.paste(bg, (900, 110))
    d.text((900, 375), "after texture (alpha same)", font=font(16), fill=(255,255,255))
    d.text((880, 465), "pose unchanged:\nfrontal face (fix154)\nblocking lowered (fix242)\nicon unchanged",
           font=font(17), fill=(180,190,205))
    out = ROOT / "preview_fix388_shield_texture.png"
    canvas.save(out)
    print(out)

if __name__ == "__main__":
    main()
