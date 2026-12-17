#!/usr/bin/env python3
"""fix528: Gosilsa the Bull-Headed Tormentor (floor 71) preview.

Reuses render_view / player_silhouette from render_preview.py (same voxel
art, unchanged) and only swaps the captions to the floor-71 boss.
Usage: render_gosilsa_preview.py <model.voxel.json> <out.png> <cube_count>
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_preview as rp  # noqa: E402

NAME = "Gosilsa the Bull-Headed Tormentor"


def main():
    model_path, out_path = sys.argv[1], sys.argv[2]
    cubes = sys.argv[3] if len(sys.argv) > 3 else "?"
    m, vox = rp.load(model_path)
    vpb = m.get("voxels_per_block", 12)
    ppb = rp.PPV * vpb
    PW, PH = 600, 700
    ground = PH - 70
    views = [("FRONT", 0, 8), ("3/4 VIEW", 38, 14), ("SIDE", 90, 6)]
    hdr, ftr = 132, 110
    W, H = PW * 3 + 40, hdr + PH + ftr
    t = np.linspace(0, 1, H)[:, None]
    bg = np.zeros((H, W, 3), float)
    bg[:] = (np.array([30, 16, 18]) * (1 - t) + np.array([9, 7, 9]) * t)[:, None, :]
    canvas = Image.fromarray(bg.astype(np.uint8))
    d = ImageDraw.Draw(canvas)
    fB = lambda s: ImageFont.truetype(rp.FONT_B, s)
    fR = lambda s: ImageFont.truetype(rp.FONT_R, s)
    height_blocks = m["size"][1] / vpb
    for i, (label, yaw, pitch) in enumerate(views):
        ox, oy = 20 + i * PW, hdr
        yy, xx = np.mgrid[0:PH, 0:PW]
        r = np.sqrt(((xx - PW / 2) / (PW * 0.6)) ** 2 + ((yy - PH * 0.45) / (PH * 0.6)) ** 2)
        k = np.clip(1 - r, 0, 1)
        base = np.stack([30 + 30 * k, 20 + 10 * k, 24 + 8 * k], -1)
        gmask = yy > ground  # graveyard stone floor (floor 71 theme)
        base[gmask] = np.array([34, 32, 36]) * (1 - (yy[gmask] - ground) / (PH - ground) * 0.6)[:, None]
        panel = Image.fromarray(base.astype(np.uint8)).convert("RGBA")
        pd = ImageDraw.Draw(panel)
        for b in range(0, 8):
            yb = ground - b * ppb
            if yb < 10:
                break
            pd.line([(46, yb), (PW - 10, yb)], fill=(60, 48, 56, 255), width=1)
            pd.text((10, yb - 10), f"{b}" if b else "0 blk", font=fR(15), fill=(150, 125, 135))
        sh = Image.new("L", (PW, PH), 0)
        ImageDraw.Draw(sh).ellipse([PW / 2 - 230, ground - 18, PW / 2 + 230, ground + 18], fill=150)
        panel.paste((5, 4, 6, 255), (0, 0), sh.filter(ImageFilter.GaussianBlur(10)))
        img, gl = rp.render_view(m, vox, yaw, pitch, PW, PH, ground)
        bloom = (np.asarray(gl.filter(ImageFilter.GaussianBlur(14)), float) * 1.6
                 + np.asarray(gl.filter(ImageFilter.GaussianBlur(4)), float) * 0.9)
        panel.alpha_composite(img)
        pan = np.asarray(panel.convert("RGB"), float) + bloom
        panel = Image.fromarray(np.clip(pan, 0, 255).astype(np.uint8)).convert("RGBA")
        pd = ImageDraw.Draw(panel)
        px = PW - 62
        rp.player_silhouette(pd, px, ground, ppb, (92, 196, 220, 255))
        pd.text((px - 58, ground + 8), "Player 1.8 blocks", font=fR(14), fill=(140, 205, 225))
        top = ground - height_blocks * ppb
        pd.line([(40, top), (PW - 100, top)], fill=(230, 120, 70, 255), width=1)
        pd.text((50, top - 22), f"{height_blocks:.1f} blocks (horns/banners)", font=fR(15), fill=(235, 150, 90))
        canvas.paste(panel.convert("RGB"), (ox, oy))
        d.rectangle([ox, oy, ox + PW - 1, oy + PH - 1], outline=(90, 60, 66))
        d.text((ox + 14, oy + PH + 8), label, font=fB(22), fill=(225, 200, 200))
    d.text((24, 14), NAME, font=fB(44), fill=(245, 190, 150))
    d.text((26, 72), "Aincrad Floor 71 Boss  ·  entity gosilsa_bull_headed_tormentor  ·  Theme: 墓地 (graveyard)",
           font=fR(22), fill=(215, 195, 200))
    d.text((26, 100), f"Height {m['size_blocks'][1]:.1f} blocks  ·  Width {m['size_blocks'][0]:.1f}  ·  "
           f"GeckoLib {cubes} cubes  ·  HP 3000 / ATK 30 (provisional)", font=fR(18), fill=(170, 155, 165))
    fy = hdr + PH + 46
    d.text((24, fy), "fix528 — original (non-canon) boss, reuses the former floor-2 voxel art unchanged (not floor 2, not Baran). "
           "Replace if a canon look is specified.", font=fR(18), fill=(170, 156, 165))
    d.text((24, fy + 26), "Skills: Horn Charge (wall stun) / Cleaver sweep (rage: double) / Banner Stomp shockwave · "
           "Rage <50% · Parts: head x1.5 (stun x2.0) / chest x0.7 / horns x0.5", font=fR(16), fill=(140, 125, 135))
    canvas.save(out_path)
    print("saved", out_path, canvas.size)


if __name__ == "__main__":
    main()
